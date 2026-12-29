package com.xiuming.xcore.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public interface ConfigStore
{
    ConfigSchema schema();

    OptionValue get(String optionId);

    boolean set(String optionId, OptionValue value);

    default List<String> setWithExclusions(String optionId, OptionValue value)
    {
        final OptionSpec spec = this.schema() == null ? null : this.schema().find(optionId);

        if (spec == null || value == null)
        {
            this.set(optionId, value);
            return Collections.emptyList();
        }

        final boolean turningOn = spec.kind() == OptionKind.BOOLEAN
                && value.asBoolean() && !this.get(optionId).asBoolean();
        final List<String> disabled = new ArrayList<String>();

        if (turningOn && this.schema() != null)
        {
            for (final String partner : this.schema().exclusivePartners(optionId))
            {
                if (this.get(partner).asBoolean()
                        && this.set(partner, OptionValue.ofBoolean(false)))
                {
                    disabled.add(partner);
                }
            }
        }

        this.set(optionId, value);
        return disabled;
    }

    boolean isModified(String optionId);

    void reset(String optionId);

    void flush();

    void addListener(ChangeListener listener);

    void removeListener(ChangeListener listener);

    List<OptionValue> snapshot();

    interface ChangeListener
    {
        void onChanged(String optionId, OptionValue oldValue, OptionValue newValue);
    }
}
