package com.xiuming.xcore.keybind;

public interface KeyBindRegistry
{

    void register(KeyBindSpec spec, Runnable onPress);

    boolean isDown(String id);

    KeyBindRegistry NONE = new KeyBindRegistry()
    {
        @Override
        public void register(KeyBindSpec spec, Runnable onPress)
        {

        }

        @Override
        public boolean isDown(String id)
        {
            return false;
        }
    };
}
