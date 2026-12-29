package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.xiuming.xcore.client.path.PathCommandParser;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import org.lwjgl.glfw.GLFW;

public final class ChatSuggestionController
{
    private static ChatScreen lastScreen;
    private static EditBox lastInput;
    private static String lastValue = "";
    private static int lastCursor = -1;
    private static List<PathCommandParser.Suggestion> candidates = Collections.emptyList();
    private static int selected;
    private static boolean ghost;
    private static List<String> blockIds;
    private static TabCycle tab;
    private static int lastPanelWidth;
    private static int lastPanelLeft;

    private static final class TabCycle
    {
        final ChatScreen screen;
        final EditBox input;
        final String base;
        final int start;
        final int end;
        final List<PathCommandParser.Suggestion> options;
        int selected;
        String applied = "";
        int cursor;

        TabCycle(ChatScreen screen, EditBox input, String base, int start, int end,
                List<PathCommandParser.Suggestion> options)
        {
            this.screen = screen;
            this.input = input;
            this.base = base;
            this.start = start;
            this.end = end;
            this.options = options;
        }
    }

    private ChatSuggestionController()
    {
    }

    public static void tick(Minecraft minecraft)
    {
        if (minecraft == null || !(minecraft.screen instanceof ChatScreen))
        {
            clear();
            return;
        }
        final ChatScreen screen = (ChatScreen) minecraft.screen;
        final EditBox input = ChatInputAccess.input(screen);
        if (input == null)
        {
            clear();
            return;
        }
        refresh(screen, input);
    }

    private static void clear()
    {
        if (lastInput != null && ghost)
        {
            try
            {
                lastInput.setSuggestion("");
            }
            catch (RuntimeException ignored)
            {

            }
        }
        lastScreen = null;
        lastInput = null;
        lastValue = "";
        lastCursor = -1;
        candidates = Collections.emptyList();
        selected = 0;
        ghost = false;
        tab = null;
    }

    private static List<String> blockIds()
    {
        if (blockIds == null)
        {
            final List<String> ids = new ArrayList<String>();
            for (Block block : BuiltInRegistries.BLOCK)
            {
                final String id = BuiltInRegistries.BLOCK.getKey(block).toString();
                if (!"minecraft:air".equals(id))
                {
                    ids.add(id);
                }
            }
            ids.sort(String.CASE_INSENSITIVE_ORDER);
            blockIds = ids;
        }
        return blockIds;
    }

    private static void refresh(ChatScreen screen, EditBox input)
    {
        if (lastScreen != screen || lastInput != input)
        {
            if (lastInput != null && lastInput != input && ghost)
            {
                try
                {
                    lastInput.setSuggestion("");
                }
                catch (RuntimeException ignored)
                {
                }
            }
            lastScreen = screen;
            lastInput = input;
            lastValue = "";
            lastCursor = -1;
            tab = null;
        }

        final String value = input.getValue() == null ? "" : input.getValue();
        final int cursor = Math.max(0, Math.min(input.getCursorPosition(), value.length()));

        if (tab != null)
        {
            if (tab.screen == screen && tab.input == input
                    && value.equals(tab.applied) && cursor == tab.cursor)
            {
                candidates = tab.options;
                selected = tab.selected;
                input.setSuggestion("");
                ghost = false;
                lastValue = value;
                lastCursor = cursor;
                return;
            }
            tab = null;
        }

        if (!value.equals(lastValue) || cursor != lastCursor)
        {
            if (!value.startsWith("#"))
            {
                candidates = Collections.emptyList();
            }
            else
            {
                candidates = PathCommandParser.suggest(value, cursor, blockIds());
            }
            selected = 0;
        }
        else if (candidates == null)
        {
            candidates = Collections.emptyList();
        }

        String hint = "";
        if (value.startsWith("#"))
        {
            hint = ghost(value, cursor, candidates);
        }
        input.setSuggestion(hint);
        ghost = !hint.isEmpty();
        lastValue = value;
        lastCursor = cursor;
    }

    private static String ghost(String value, int cursor, List<PathCommandParser.Suggestion> list)
    {
        if (cursor != value.length())
        {
            return "";
        }
        for (int i = 0; i < list.size(); i++)
        {
            final PathCommandParser.Suggestion s = list.get(i);
            if (!s.insertable || s.replaceEnd != value.length() || s.replaceStart > cursor)
            {
                continue;
            }
            final String typed = value.substring(s.replaceStart, cursor).toLowerCase(java.util.Locale.ROOT);
            if (s.text.toLowerCase(java.util.Locale.ROOT).startsWith(typed))
            {
                return s.text.substring(typed.length());
            }
        }
        return "";
    }

    public static boolean onKey(Screen screen, int keyCode, boolean shift)
    {
        if (keyCode != GLFW.GLFW_KEY_TAB || !(screen instanceof ChatScreen))
        {
            return false;
        }
        final ChatScreen chat = (ChatScreen) screen;
        final EditBox input = ChatInputAccess.input(chat);
        if (input == null)
        {
            return false;
        }
        final String value = input.getValue() == null ? "" : input.getValue();
        if (!value.startsWith("#"))
        {
            return false;
        }
        refresh(chat, input);

        final List<PathCommandParser.Suggestion> options;
        final TabCycle cycle;
        if (tab != null && tab.screen == chat && tab.input == input
                && value.equals(tab.applied) && input.getCursorPosition() == tab.cursor)
        {
            cycle = tab;
            options = cycle.options;
        }
        else
        {
            final List<PathCommandParser.Suggestion> insertable = new ArrayList<PathCommandParser.Suggestion>();
            for (int i = 0; i < candidates.size(); i++)
            {
                if (candidates.get(i).insertable)
                {
                    insertable.add(candidates.get(i));
                }
            }
            if (insertable.isEmpty())
            {
                return false;
            }
            final PathCommandParser.Suggestion first = insertable.get(0);
            for (int i = 0; i < insertable.size(); i++)
            {
                if (insertable.get(i).replaceStart != first.replaceStart
                        || insertable.get(i).replaceEnd != first.replaceEnd)
                {

                    return false;
                }
            }
            cycle = new TabCycle(chat, input, value, first.replaceStart, first.replaceEnd, insertable);
            options = insertable;
            cycle.selected = -1;
        }

        final int count = options.size();
        int next = cycle.selected + (shift ? -1 : 1);
        if (cycle.selected < 0)
        {
            next = shift ? count - 1 : 0;
        }
        next = ((next % count) + count) % count;
        final PathCommandParser.Suggestion choice = options.get(next);
        final String replaced = cycle.base.substring(0, cycle.start) + choice.text + cycle.base.substring(cycle.end);
        final int newCursor = cycle.start + choice.text.length();
        input.setValue(replaced);
        input.setCursorPosition(newCursor);
        input.setSuggestion("");
        cycle.selected = next;
        cycle.applied = replaced;
        cycle.cursor = newCursor;
        tab = cycle;
        candidates = options;
        selected = next;
        ghost = false;
        lastValue = replaced;
        lastCursor = newCursor;
        return true;
    }

    public static void render(Screen screen, GuiGraphics graphics, int mouseX, int mouseY)
    {
        if (graphics == null || !(screen instanceof ChatScreen))
        {
            return;
        }
        final ChatScreen chat = (ChatScreen) screen;
        final EditBox input = ChatInputAccess.input(chat);
        if (input == null)
        {
            return;
        }
        refresh(chat, input);
        final List<PathCommandParser.Suggestion> list = candidates;
        if (list == null || list.isEmpty() || !input.getValue().startsWith("#"))
        {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final Font font = minecraft == null ? null : minecraft.font;
        if (font == null)
        {
            return;
        }
        final int rows = Math.min(list.size(), 10);
        final int lineHeight = 12;

        int content = 0;
        for (int i = 0; i < rows; i++)
        {
            final PathCommandParser.Suggestion s = list.get(i);
            int row = font.width(s.label);
            if (!s.detail.isEmpty())
            {
                row += 8 + font.width(s.detail);
            }
            content = Math.max(content, row);
        }
        final int width = Math.max(140, Math.min(280, content + 8));
        int left = input.getX();
        if (left + width > chat.width - 2)
        {
            left = chat.width - width - 2;
        }
        if (left < 2)
        {
            left = 2;
        }
        lastPanelWidth = width;
        lastPanelLeft = left;
        final int height = rows * lineHeight + 6;
        int top = input.getY() - height - 2;
        if (top < 2)
        {
            top = 2;
        }
        final int right = left + width;
        final int bottom = top + height;

        graphics.fill(left, top, right, bottom, 0xE6101018);
        final int border = 0xFF7A7A7A;
        graphics.fill(left, top, right, top + 1, border);
        graphics.fill(left, bottom - 1, right, bottom, border);
        graphics.fill(left, top, left + 1, bottom, border);
        graphics.fill(right - 1, top, right, bottom, border);

        for (int i = 0; i < rows; i++)
        {
            final int y = top + 3 + i * lineHeight;
            final boolean chosen = i == selected;
            if (chosen)
            {
                graphics.fill(left + 1, y - 1, right - 1, y + lineHeight - 1, 0xCC2A4A91);
            }
            final PathCommandParser.Suggestion s = list.get(i);
            final int color = chosen ? 0xFFFFFFFF : s.color;
            graphics.drawString(font, s.label, left + 4, y, color, true);
            if (!s.detail.isEmpty())
            {
                final int dw = font.width(s.detail);
                final int lx = left + 4 + font.width(s.label);
                if (lx + 8 + dw < right - 4)
                {
                    graphics.drawString(font, s.detail, right - dw - 4, y, 0xFFD0D0D0, false);
                }
            }
        }
    }

    public static List<PathCommandParser.Suggestion> currentCandidates()
    {
        return lastScreen == null ? null : candidates;
    }

    public static int selectedIndex()
    {
        return selected;
    }

    public static int lastPanelWidth()
    {
        return lastPanelWidth;
    }

    public static int lastPanelLeft()
    {
        return lastPanelLeft;
    }

    public static EditBox currentInput()
    {
        return lastInput;
    }
}
