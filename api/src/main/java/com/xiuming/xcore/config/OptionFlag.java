package com.xiuming.xcore.config;

import java.util.EnumSet;
import java.util.Set;

public enum OptionFlag
{

    DEBUG_ONLY,

    REQUIRES_RESTART,

    REQUIRES_WORLD,

    DANGEROUS,

    HIDDEN,
    ;
    public static Set<OptionFlag> set(OptionFlag... flags)
    {
        final Set<OptionFlag> out = EnumSet.noneOf(OptionFlag.class);

        for (final OptionFlag flag : flags)
        {
            out.add(flag);
        }

        return out;
    }
}
