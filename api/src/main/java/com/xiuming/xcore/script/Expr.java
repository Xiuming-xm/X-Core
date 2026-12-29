package com.xiuming.xcore.script;

import java.util.ArrayList;
import java.util.List;

public final class Expr
{

    public static final class ExprError extends RuntimeException
    {
        private static final long serialVersionUID = 1L;

        public ExprError(String message)
        {
            super(message);
        }
    }

    public interface Host
    {
        Object variable(String name);

        Object call(String name, List<Object> args);
    }

    private interface Node
    {
        Object eval(Host host);
    }

    private final Node root;
    private final String source;

    private Expr(Node root, String source)
    {
        this.root = root;
        this.source = source;
    }

    public static Expr parse(String text)
    {
        final String source = text == null ? "" : text;

        if (source.trim().isEmpty())
        {
            throw new ExprError("表达式为空");
        }

        final Parser parser = new Parser(source);
        final Node node = parser.parseAll();
        return new Expr(node, source);
    }

    public static boolean check(String text)
    {
        try
        {
            parse(text);
            return true;
        }
        catch (RuntimeException ignored)
        {
            return false;
        }
    }

    public String source()
    {
        return this.source;
    }

    public Object eval(Host host)
    {
        try
        {
            return this.root.eval(host);
        }
        catch (ExprError error)
        {
            throw error;
        }
        catch (RuntimeException error)
        {
            throw new ExprError("求值失败: " + error.getMessage());
        }
    }

    private static final class Literal implements Node
    {
        private final Object value;

        private Literal(Object value)
        {
            this.value = value;
        }

        @Override
        public Object eval(Host host)
        {
            return this.value;
        }
    }

    private static final class Variable implements Node
    {
        private final String name;

        private Variable(String name)
        {
            this.name = name;
        }

        @Override
        public Object eval(Host host)
        {
            return host.variable(this.name);
        }
    }

    private static final class Call implements Node
    {
        private final String name;
        private final List<Node> args;

        private Call(String name, List<Node> args)
        {
            this.name = name;
            this.args = args;
        }

        @Override
        public Object eval(Host host)
        {
            final List<Object> values = new ArrayList<Object>(this.args.size());

            for (final Node arg : this.args)
            {
                values.add(arg.eval(host));
            }

            return host.call(this.name, values);
        }
    }

    private static final class Unary implements Node
    {
        private final String op;
        private final Node value;

        private Unary(String op, Node value)
        {
            this.op = op;
            this.value = value;
        }

        @Override
        public Object eval(Host host)
        {
            final Object v = this.value.eval(host);

            if ("!".equals(this.op))
            {
                return Boolean.valueOf(!ScriptValues.truthy(v));
            }

            return Double.valueOf(-ScriptValues.number(v));
        }
    }

    private static final class Binary implements Node
    {
        private final String op;
        private final Node left;
        private final Node right;

        private Binary(String op, Node left, Node right)
        {
            this.op = op;
            this.left = left;
            this.right = right;
        }

        @Override
        public Object eval(Host host)
        {
            if ("&&".equals(this.op))
            {
                return Boolean.valueOf(ScriptValues.truthy(this.left.eval(host)) && ScriptValues.truthy(this.right.eval(host)));
            }

            if ("||".equals(this.op))
            {
                return Boolean.valueOf(ScriptValues.truthy(this.left.eval(host)) || ScriptValues.truthy(this.right.eval(host)));
            }

            final Object a = this.left.eval(host);
            final Object b = this.right.eval(host);

            if ("==".equals(this.op))
            {
                return Boolean.valueOf(ScriptValues.equal(a, b));
            }

            if ("!=".equals(this.op))
            {
                return Boolean.valueOf(!ScriptValues.equal(a, b));
            }

            if ("<".equals(this.op) || "<=".equals(this.op) || ">".equals(this.op) || ">=".equals(this.op))
            {
                final int cmp = ScriptValues.compare(a, b);

                if ("<".equals(this.op))
                {
                    return Boolean.valueOf(cmp < 0);
                }

                if ("<=".equals(this.op))
                {
                    return Boolean.valueOf(cmp <= 0);
                }

                if (">".equals(this.op))
                {
                    return Boolean.valueOf(cmp > 0);
                }

                return Boolean.valueOf(cmp >= 0);
            }

            if ("+".equals(this.op))
            {
                if (ScriptValues.isNumeric(a) && ScriptValues.isNumeric(b))
                {
                    return Double.valueOf(ScriptValues.number(a) + ScriptValues.number(b));
                }

                return ScriptValues.text(a) + ScriptValues.text(b);
            }

            final double x = ScriptValues.number(a);
            final double y = ScriptValues.number(b);

            if ("-".equals(this.op))
            {
                return Double.valueOf(x - y);
            }

            if ("*".equals(this.op))
            {
                return Double.valueOf(x * y);
            }

            if ("/".equals(this.op))
            {
                return Double.valueOf(y == 0.0D ? 0.0D : x / y);
            }

            if ("%".equals(this.op))
            {
                return Double.valueOf(y == 0.0D ? 0.0D : x % y);
            }

            throw new ExprError("未知运算符: " + this.op);
        }
    }

    private static final class Index implements Node
    {
        private final Node list;
        private final Node index;

        private Index(Node list, Node index)
        {
            this.list = list;
            this.index = index;
        }

        @Override
        public Object eval(Host host)
        {
            final Object value = this.list.eval(host);

            if (!(value instanceof List))
            {
                throw new ExprError("不是列表，不能取下标");
            }

            final List<?> items = (List<?>) value;
            final int i = ScriptValues.integer(this.index.eval(host));

            if (i < 0 || i >= items.size())
            {
                return null;
            }

            return items.get(i);
        }
    }

    private static final class Parser
    {
        private final String s;
        private int pos;

        private Parser(String source)
        {
            this.s = source;
        }

        private Node parseAll()
        {
            final Node node = this.or();
            this.skip();
            this.expectEnd();
            return node;
        }

        private void expectEnd()
        {
            if (this.pos < this.s.length())
            {
                throw this.error("多余内容: " + this.s.substring(this.pos));
            }
        }

        private ExprError error(String message)
        {
            return new ExprError(message + "（位置 " + this.pos + "）");
        }

        private void skip()
        {
            while (this.pos < this.s.length() && Character.isWhitespace(this.s.charAt(this.pos)))
            {
                this.pos++;
            }
        }

        private boolean eat(String op)
        {
            this.skip();

            if (this.s.startsWith(op, this.pos))
            {
                this.pos += op.length();
                return true;
            }

            return false;
        }

        private void expect(String op)
        {
            if (!this.eat(op))
            {
                throw this.error("缺少 " + op);
            }
        }

        private Node or()
        {
            Node left = this.and();

            while (this.eat("||"))
            {
                left = new Binary("||", left, this.and());
            }

            return left;
        }

        private Node and()
        {
            Node left = this.equality();

            while (this.eat("&&"))
            {
                left = new Binary("&&", left, this.equality());
            }

            return left;
        }

        private Node equality()
        {
            Node left = this.comparison();

            while (true)
            {
                if (this.eat("=="))
                {
                    left = new Binary("==", left, this.comparison());
                }
                else if (this.eat("!="))
                {
                    left = new Binary("!=", left, this.comparison());
                }
                else
                {
                    return left;
                }
            }
        }

        private Node comparison()
        {
            Node left = this.additive();

            while (true)
            {
                if (this.eat("<="))
                {
                    left = new Binary("<=", left, this.additive());
                }
                else if (this.eat(">="))
                {
                    left = new Binary(">=", left, this.additive());
                }
                else if (this.eat("<"))
                {
                    left = new Binary("<", left, this.additive());
                }
                else if (this.eat(">"))
                {
                    left = new Binary(">", left, this.additive());
                }
                else
                {
                    return left;
                }
            }
        }

        private Node additive()
        {
            Node left = this.multiplicative();

            while (true)
            {
                if (this.eat("+"))
                {
                    left = new Binary("+", left, this.multiplicative());
                }
                else if (this.eat("-"))
                {
                    left = new Binary("-", left, this.multiplicative());
                }
                else
                {
                    return left;
                }
            }
        }

        private Node multiplicative()
        {
            Node left = this.unary();

            while (true)
            {
                if (this.eat("*"))
                {
                    left = new Binary("*", left, this.unary());
                }
                else if (this.eat("/"))
                {
                    left = new Binary("/", left, this.unary());
                }
                else if (this.eat("%"))
                {
                    left = new Binary("%", left, this.unary());
                }
                else
                {
                    return left;
                }
            }
        }

        private Node unary()
        {
            if (this.eat("!"))
            {
                return new Unary("!", this.unary());
            }

            if (this.eat("-"))
            {
                return new Unary("-", this.unary());
            }

            Node node = this.primary();

            while (this.eat("["))
            {
                final Node index = this.or();
                this.expect("]");
                node = new Index(node, index);
            }

            return node;
        }

        private Node primary()
        {
            this.skip();

            if (this.pos >= this.s.length())
            {
                throw this.error("表达式不完整");
            }

            final char c = this.s.charAt(this.pos);

            if (c == '(')
            {
                this.pos++;
                final Node inner = this.or();
                this.expect(")");
                return inner;
            }

            if (c == '"')
            {
                return new Literal(this.string());
            }

            if (c == '#')
            {
                final int start = this.pos;
                this.pos++;

                while (this.pos < this.s.length() && isTagChar(this.s.charAt(this.pos)))
                {
                    this.pos++;
                }

                return new Literal(this.s.substring(start, this.pos));
            }

            if (c == '$')
            {
                this.pos++;
                final String name = this.identifier();

                if (name.isEmpty())
                {
                    throw this.error("$ 后需要变量名");
                }

                return new Variable(name);
            }

            if (Character.isDigit(c))
            {
                return new Literal(Double.valueOf(this.number()));
            }

            if (isIdentStart(c))
            {
                final String word = this.identifier();
                this.skip();

                if ("true".equalsIgnoreCase(word))
                {
                    return new Literal(Boolean.TRUE);
                }

                if ("false".equalsIgnoreCase(word))
                {
                    return new Literal(Boolean.FALSE);
                }

                if ("null".equalsIgnoreCase(word))
                {
                    return new Literal(null);
                }

                if (this.pos < this.s.length() && this.s.charAt(this.pos) == '(')
                {
                    this.pos++;
                    final List<Node> args = new ArrayList<Node>();
                    this.skip();

                    if (!this.eat(")"))
                    {
                        while (true)
                        {
                            args.add(this.or());

                            if (this.eat(")"))
                            {
                                break;
                            }

                            this.expect(",");
                        }
                    }

                    return new Call(word.toLowerCase(), args);
                }

                return new Literal(word);
            }

            throw this.error("无法识别的字符: " + c);
        }

        private String string()
        {
            this.pos++;
            final StringBuilder out = new StringBuilder();

            while (this.pos < this.s.length())
            {
                final char c = this.s.charAt(this.pos++);

                if (c == '"')
                {
                    return out.toString();
                }

                if (c == '\\' && this.pos < this.s.length())
                {
                    final char esc = this.s.charAt(this.pos++);

                    if (esc == 'n')
                    {
                        out.append('\n');
                    }
                    else if (esc == 't')
                    {
                        out.append('\t');
                    }
                    else
                    {
                        out.append(esc);
                    }

                    continue;
                }

                out.append(c);
            }

            throw this.error("字符串没有结束引号");
        }

        private double number()
        {
            final int start = this.pos;

            while (this.pos < this.s.length() && Character.isDigit(this.s.charAt(this.pos)))
            {
                this.pos++;
            }

            if (this.pos < this.s.length() && this.s.charAt(this.pos) == '.')
            {
                this.pos++;

                while (this.pos < this.s.length() && Character.isDigit(this.s.charAt(this.pos)))
                {
                    this.pos++;
                }
            }

            try
            {
                return Double.parseDouble(this.s.substring(start, this.pos));
            }
            catch (NumberFormatException error)
            {
                throw this.error("数字格式不对");
            }
        }

        private String identifier()
        {
            final int start = this.pos;

            while (this.pos < this.s.length() && isIdentPart(this.s.charAt(this.pos)))
            {
                this.pos++;
            }

            return this.s.substring(start, this.pos);
        }

        private static boolean isIdentStart(char c)
        {
            return Character.isLetter(c) || c == '_';
        }

        private static boolean isIdentPart(char c)
        {
            return Character.isLetterOrDigit(c) || c == '_';
        }

        private static boolean isTagChar(char c)
        {
            return Character.isLetterOrDigit(c) || c == '_' || c == ':' || c == '/' || c == '.' || c == '-';
        }
    }
}
