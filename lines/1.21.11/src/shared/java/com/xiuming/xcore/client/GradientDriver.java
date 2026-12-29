package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.List;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;

public final class GradientDriver
{
    private static final String ENTRY_PREFIX = "entry:";

    private GradientDriver()
    {
    }

    public static void tick(ConfigStore store)
    {
        if (store == null)
        {
            return;
        }

        final ConfigUiState.State state = ConfigUiState.load(store);

        if (!state.gradient || state.gradientTarget == null || state.gradientTarget.isEmpty())
        {
            return;
        }

        final String target = state.gradientTarget;

        if (target.startsWith(ENTRY_PREFIX))
        {
            tickEntry(store, target, state.gradientSpeed);
        }
        else
        {
            tickOption(store, target, state.gradientSpeed);
        }
    }

    private static void tickOption(ConfigStore store, String optionId, float speed)
    {
        final OptionSpec spec = store.schema().find(optionId);

        if (spec == null || spec.kind() != OptionKind.COLOR)
        {
            return;
        }

        final int current = store.get(optionId).asColor();
        final int next = advanceHue(current, speed);
        store.set(optionId, OptionValue.ofColor(next));
    }

    private static void tickEntry(ConfigStore store, String target, float speed)
    {

        final String rest = target.substring(ENTRY_PREFIX.length());
        final int sep = rest.lastIndexOf(':');

        if (sep <= 0 || sep == rest.length() - 1)
        {
            return;
        }

        final String optionId = rest.substring(0, sep);
        final int index;

        try
        {
            index = Integer.parseInt(rest.substring(sep + 1));
        }
        catch (NumberFormatException ignored)
        {
            return;
        }

        final OptionSpec spec = store.schema().find(optionId);

        if (spec == null || spec.kind() != OptionKind.LIST)
        {
            return;
        }

        final ListValue list = store.get(optionId).asListValue();

        if (list == null || index < 0 || index >= list.entries().size())
        {
            return;
        }

        final String entry = list.entries().get(index);
        final ListTargets.Style style = ListTargets.style(entry);

        if (style == null)
        {
            return;
        }

        final int next = advanceHue(style.color, speed);
        final ListTargets.Style nextStyle = new ListTargets.Style(next, style.through, style.width,
                style.fillOpacity, style.lineOpacity, style.throughInherit, style.renderFaces,
                style.facesInherit);
        final List<String> entries = new ArrayList<String>(list.entries());
        entries.set(index, ListTargets.withStyle(entry, nextStyle));
        store.set(optionId, OptionValue.ofList(ListValue.of(list.mode(), entries)));
    }

    static int advanceHue(int argb, float speed)
    {
        final float[] hsv = ConfigScreenBase.rgbToHsv(argb);
        final float hue = hsv[1] > 0.001F ? hsv[0] : 0.0F;
        final float nextHue = (hue + 3.0F * speed) % 360.0F;
        final float sat = hsv[1] > 0.001F ? hsv[1] : 1.0F;
        final float val = hsv[2] > 0.001F ? hsv[2] : 1.0F;
        final int alpha = (argb >>> 24) & 0xFF;
        return ConfigScreenBase.hsvToArgb(nextHue, sat, val, alpha);
    }
}
