package com.xiuming.xcore.client.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class PathCommandParser
{
    public static final int HELP_PAGE_SIZE = 5;
    public static final int COMMAND_COUNT = 7;
    public static final int HELP_PAGES = (COMMAND_COUNT + HELP_PAGE_SIZE - 1) / HELP_PAGE_SIZE;
    private static final String[] COMMAND_NAMES = { "goto", "mine", "stop", "pause", "resume", "status", "help" };
    private static final String[] COMMAND_USAGES = {
            "<x> <y> <z> | <x> <z>", "<block>", "", "", "", "", "[page]"
    };

    public static final class Suggestion
    {
        public final String text;
        public final String label;
        public final String detail;
        public final int color;
        public final int replaceStart;
        public final int replaceEnd;
        public final boolean insertable;

        public Suggestion(String text, String label, String detail, int color, int replaceStart, int replaceEnd,
                boolean insertable)
        {
            this.text = text;
            this.label = label;
            this.detail = detail == null ? "" : detail;
            this.color = color;
            this.replaceStart = replaceStart;
            this.replaceEnd = replaceEnd;
            this.insertable = insertable;
        }
    }

    public enum Type
    {
        NONE,
        GOTO,
        MINE,
        STOP,
        PAUSE,
        RESUME,
        STATUS,
        HELP
    }

    public enum Error
    {
        NONE,
        USAGE,
        NUMBER
    }

    public static final class Command
    {
        public final Type type;
        public final Error error;
        public final int x;
        public final int y;
        public final int z;
        public final boolean hasY;
        public final String blockId;
        public final int page;
        public final boolean relativeX;
        public final boolean relativeY;
        public final boolean relativeZ;
        public final double offsetX;
        public final double offsetY;
        public final double offsetZ;

        private Command(Type type, Error error, int x, int y, int z, boolean hasY, String blockId, int page)
        {
            this(type, error, x, y, z, hasY, blockId, page, false, false, false, 0.0D, 0.0D, 0.0D);
        }

        private Command(Type type, Error error, int x, int y, int z, boolean hasY, String blockId, int page,
                boolean relativeX, boolean relativeY, boolean relativeZ, double offsetX, double offsetY,
                double offsetZ)
        {
            this.type = type;
            this.error = error;
            this.x = x;
            this.y = y;
            this.z = z;
            this.hasY = hasY;
            this.blockId = blockId;
            this.page = page;
            this.relativeX = relativeX;
            this.relativeY = relativeY;
            this.relativeZ = relativeZ;
            this.offsetX = offsetX;
            this.offsetY = offsetY;
            this.offsetZ = offsetZ;
        }

        public boolean consumed()
        {
            return this.type != Type.NONE;
        }

        public boolean valid()
        {
            return this.error == Error.NONE;
        }
    }

    private PathCommandParser()
    {
    }

    public static Command parse(String message)
    {
        if (message == null)
        {
            return none();
        }

        final String text = message.trim();
        if (!text.startsWith("#"))
        {
            return none();
        }

        final String body = text.substring(1).trim();
        if (body.isEmpty())
        {
            return none();
        }

        final String[] tokens = body.split("\\s+");
        final String name = tokens[0].toLowerCase(Locale.ROOT);

        switch (name)
        {
            case "goto":
                return parseGoto(tokens);
            case "mine":
                return parseMine(tokens);
            case "stop":
            case "cancel":
                return noArgs(Type.STOP, tokens);
            case "pause":
                return noArgs(Type.PAUSE, tokens);
            case "resume":
                return noArgs(Type.RESUME, tokens);
            case "status":
                return noArgs(Type.STATUS, tokens);
            case "help":
                return parseHelp(tokens);
            default:
                return none();
        }
    }

    private static Command parseGoto(String[] tokens)
    {
        if (tokens.length != 3 && tokens.length != 4)
        {
            return new Command(Type.GOTO, Error.USAGE, 0, 0, 0, false, null, 1);
        }

        final Coord x = coordinate(tokens[1]);
        final Coord z;
        final Coord y;
        final boolean hasY = tokens.length == 4;

        if (hasY)
        {
            y = coordinate(tokens[2]);
            z = coordinate(tokens[3]);
        }
        else
        {
            y = null;
            z = coordinate(tokens[2]);
        }

        if (x == null || y == null && hasY || z == null)
        {
            return new Command(Type.GOTO, Error.NUMBER, 0, 0, 0, false, null, 1);
        }

        return new Command(Type.GOTO, Error.NONE, x.absolute, y == null ? 0 : y.absolute, z.absolute, hasY, null, 1,
                x.relative, y != null && y.relative, z.relative, x.offset, y == null ? 0.0D : y.offset, z.offset);
    }

    private static Command parseMine(String[] tokens)
    {
        if (tokens.length != 2)
        {
            return new Command(Type.MINE, Error.USAGE, 0, 0, 0, false, null, 1);
        }

        final String id = tokens[1].toLowerCase(Locale.ROOT);
        if (id.isEmpty() || id.indexOf(' ') >= 0)
        {
            return new Command(Type.MINE, Error.USAGE, 0, 0, 0, false, null, 1);
        }

        return new Command(Type.MINE, Error.NONE, 0, 0, 0, false, id, 1);
    }

    private static Command parseHelp(String[] tokens)
    {
        if (tokens.length > 2)
        {
            return new Command(Type.HELP, Error.USAGE, 0, 0, 0, false, null, 1);
        }

        if (tokens.length == 1)
        {
            return new Command(Type.HELP, Error.NONE, 0, 0, 0, false, null, 1);
        }

        final Integer page = number(tokens[1]);
        if (page == null || page < 1)
        {
            return new Command(Type.HELP, Error.NUMBER, 0, 0, 0, false, null, 1);
        }

        return new Command(Type.HELP, Error.NONE, 0, 0, 0, false, null, page);
    }

    private static Command noArgs(Type type, String[] tokens)
    {
        if (tokens.length != 1)
        {
            return new Command(type, Error.USAGE, 0, 0, 0, false, null, 1);
        }

        return new Command(type, Error.NONE, 0, 0, 0, false, null, 1);
    }

    private static final class Coord
    {
        final boolean relative;
        final double offset;
        final int absolute;

        Coord(boolean relative, double offset, int absolute)
        {
            this.relative = relative;
            this.offset = offset;
            this.absolute = absolute;
        }
    }

    private static Coord coordinate(String token)
    {
        if (token == null || token.isEmpty())
        {
            return null;
        }
        final boolean relative = token.charAt(0) == '~';
        final String raw = relative ? token.substring(1) : token;
        final double value;
        if (raw.isEmpty())
        {
            if (!relative)
            {
                return null;
            }
            value = 0.0D;
        }
        else
        {
            try
            {
                value = Double.parseDouble(raw);
            }
            catch (NumberFormatException ignored)
            {
                return null;
            }
        }
        if (!Double.isFinite(value))
        {
            return null;
        }
        if (relative)
        {
            return Math.abs(value) > 60000000.0D ? null : new Coord(true, value, 0);
        }
        if (Math.abs(value) > 30000000.0D)
        {
            return null;
        }
        return new Coord(false, 0.0D, (int) Math.floor(value));
    }

    private static Integer number(String token)
    {
        try
        {
            return Integer.valueOf(token);
        }
        catch (NumberFormatException ignored)
        {
            return null;
        }
    }

    private static Command none()
    {
        return new Command(Type.NONE, Error.NONE, 0, 0, 0, false, null, 1);
    }

    public static List<Suggestion> suggest(String value, int cursor, List<String> blockIds)
    {
        if (value == null || value.isEmpty() || cursor < 0)
        {
            return Collections.emptyList();
        }
        final int at = Math.min(cursor, value.length());
        final String typed = value.substring(0, at);
        if (!typed.startsWith("#"))
        {
            return Collections.emptyList();
        }

        final int firstSpace = typed.indexOf(' ');
        if (firstSpace < 0)
        {

            if (value.indexOf(' ') >= 0)
            {
                return Collections.emptyList();
            }
            final String prefix = typed.substring(1).toLowerCase(Locale.ROOT);
            final List<Suggestion> out = new ArrayList<Suggestion>();
            for (int i = 0; i < COMMAND_NAMES.length; i++)
            {
                final String name = COMMAND_NAMES[i];
                if (!name.startsWith(prefix))
                {
                    continue;
                }
                final boolean takesArgs = name.equals("goto") || name.equals("mine") || name.equals("help");
                out.add(new Suggestion("#" + name + (takesArgs ? " " : ""), "#" + name,
                        COMMAND_USAGES[i], 0xFFFFD24A, 0, value.length(), true));
            }
            return out;
        }

        final String command = typed.substring(1, firstSpace).toLowerCase(Locale.ROOT);
        final int tokenStart = typed.lastIndexOf(' ') + 1;
        final String token = value.substring(tokenStart, at).toLowerCase(Locale.ROOT);
        int tokenEnd = value.indexOf(' ', at);
        if (tokenEnd < 0)
        {
            tokenEnd = value.length();
        }
        final List<Suggestion> out = new ArrayList<Suggestion>();

        if (command.equals("mine"))
        {
            if (blockIds == null)
            {
                return out;
            }
            int count = 0;
            for (int i = 0; i < blockIds.size() && count < 10; i++)
            {
                final String raw = blockIds.get(i);
                if (raw == null || raw.isEmpty())
                {
                    continue;
                }
                final String id = raw.toLowerCase(Locale.ROOT);
                boolean match = id.startsWith(token);
                if (!match && token.indexOf(':') < 0)
                {
                    final int colon = id.indexOf(':');
                    match = colon >= 0 && id.substring(colon + 1).startsWith(token);
                }
                if (!match)
                {
                    continue;
                }
                out.add(new Suggestion(raw, raw, "", 0xFF55FFFF, tokenStart, tokenEnd, true));
                count++;
            }
            return out;
        }

        if (command.equals("help"))
        {
            for (int i = 1; i <= HELP_PAGES; i++)
            {
                final String page = String.valueOf(i);
                if (page.startsWith(token))
                {
                    out.add(new Suggestion(page, page, "page", 0xFFFFE066, tokenStart, tokenEnd, true));
                }
            }
            return out;
        }

        if (command.equals("goto") && token.isEmpty())
        {
            out.add(new Suggestion("", "goto <x> <y> <z>", "coordinates", 0xFFAAAAAA, tokenStart, tokenEnd, false));
            out.add(new Suggestion("", "goto <x> <z>", "coordinates", 0xFFAAAAAA, tokenStart, tokenEnd, false));
        }
        return out;
    }
}
