package com.xiuming.xcore.highlight;

import java.util.List;

public interface HighlightSink
{
    void beginFrame();

    void submit(HighlightSpec spec);

    default void submitAll(List<HighlightSpec> specs)
    {
        for (int i = 0; i < specs.size(); i++)
        {
            this.submit(specs.get(i));
        }
    }

    void endFrame();

    void clearScope(String scope);

    HighlightSink NONE = new HighlightSink()
    {
        @Override
        public void beginFrame()
        {
        }

        @Override
        public void submit(HighlightSpec spec)
        {
        }

        @Override
        public void endFrame()
        {
        }

        @Override
        public void clearScope(String scope)
        {
        }
    };
}
