package com.xiuming.xcore.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

final class LangJson
{
    private LangJson()
    {
    }

    static Map<String, String> parse(InputStream in) throws IOException
    {
        final StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
        {
            final char[] buf = new char[8192];
            int n;
            while ((n = reader.read(buf)) != -1)
            {
                sb.append(buf, 0, n);
            }
        }

        return new Parser(sb.toString()).parseObject();
    }

    private static final class Parser
    {
        private final String text;
        private int pos;

        Parser(String text)
        {
            this.text = text;
        }

        Map<String, String> parseObject() throws IOException
        {
            final Map<String, String> out = new LinkedHashMap<>();
            skipWs();
            expect('{');
            skipWs();

            if (peek() == '}')
            {
                pos++;
                return out;
            }

            while (true)
            {
                skipWs();
                final String key = parseString();
                skipWs();
                expect(':');
                skipWs();
                final String value = parseString();
                out.put(key, value);
                skipWs();

                final char c = next();
                if (c == '}')
                {
                    return out;
                }
                if (c != ',')
                {
                    throw error("expected ',' or '}'");
                }
            }
        }

        private String parseString() throws IOException
        {
            skipWs();
            expect('"');
            final StringBuilder out = new StringBuilder();
            while (pos < text.length())
            {
                final char c = text.charAt(pos++);
                if (c == '"')
                {
                    return out.toString();
                }
                if (c == '\\')
                {
                    if (pos >= text.length())
                    {
                        throw error("unterminated escape");
                    }
                    final char e = text.charAt(pos++);
                    switch (e)
                    {
                        case '"': out.append('"'); break;
                        case '\\': out.append('\\'); break;
                        case '/': out.append('/'); break;
                        case 'b': out.append('\b'); break;
                        case 'f': out.append('\f'); break;
                        case 'n': out.append('\n'); break;
                        case 'r': out.append('\r'); break;
                        case 't': out.append('\t'); break;
                        case 'u':
                            if (pos + 4 > text.length())
                            {
                                throw error("bad unicode escape");
                            }
                            final String hex = text.substring(pos, pos + 4);
                            try
                            {
                                out.append((char) Integer.parseInt(hex, 16));
                            }
                            catch (NumberFormatException nfe)
                            {
                                throw error("bad unicode escape: " + hex);
                            }
                            pos += 4;
                            break;
                        default:
                            throw error("unknown escape: \\" + e);
                    }
                    continue;
                }
                out.append(c);
            }
            throw error("unterminated string");
        }

        private void skipWs()
        {
            while (pos < text.length())
            {
                final char c = text.charAt(pos);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t')
                {
                    pos++;
                }
                else
                {
                    break;
                }
            }
        }

        private char peek() throws IOException
        {
            if (pos >= text.length())
            {
                throw error("unexpected end");
            }
            return text.charAt(pos);
        }

        private char next() throws IOException
        {
            if (pos >= text.length())
            {
                throw error("unexpected end");
            }
            return text.charAt(pos++);
        }

        private void expect(char c) throws IOException
        {
            final char got = next();
            if (got != c)
            {
                throw error("expected '" + c + "' but got '" + got + "'");
            }
        }

        private IOException error(String msg)
        {
            return new IOException("LangJson at " + pos + ": " + msg);
        }
    }
}
