package com.xiuming.xcore.config;

public interface ConfigUi
{
    boolean available();

    void open(ConfigStore store, String titleKey);

    default void open(ConfigStore store)
    {
        open(store, "");
    }

    ConfigUi NONE = new ConfigUi()
    {
        @Override
        public boolean available()
        {
            return false;
        }

        @Override
        public void open(ConfigStore store, String titleKey)
        {

        }
    };
}
