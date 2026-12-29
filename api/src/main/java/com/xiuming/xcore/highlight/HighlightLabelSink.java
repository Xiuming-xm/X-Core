package com.xiuming.xcore.highlight;

import java.util.List;

public interface HighlightLabelSink
{
    void submit(HighlightLabelSpec spec);

    default void submitAll(List<HighlightLabelSpec> specs)
    {
        if (specs == null)
        {
            return;
        }
        for (int i = 0; i < specs.size(); i++)
        {
            final HighlightLabelSpec spec = specs.get(i);
            if (spec != null)
            {
                this.submit(spec);
            }
        }
    }

    void clear();

    void clearScope(String scope);

    HighlightLabelSink NOOP = new HighlightLabelSink()
    {
        @Override
        public void submit(HighlightLabelSpec spec)
        {
        }

        @Override
        public void clear()
        {
        }

        @Override
        public void clearScope(String scope)
        {
        }
    };
}
