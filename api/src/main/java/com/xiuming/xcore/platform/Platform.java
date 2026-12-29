package com.xiuming.xcore.platform;

public interface Platform
{

    String name();

    String minecraftVersion();

    boolean isModLoaded(String modId);

    String modVersion(String modId);

    default String modName(String modId)
    {
        return modId == null ? "" : modId;
    }

    Platform UNKNOWN = new Platform()
    {
        @Override
        public String name()
        {
            return "unknown";
        }

        @Override
        public String minecraftVersion()
        {
            return "unknown";
        }

        @Override
        public boolean isModLoaded(String modId)
        {
            return false;
        }

        @Override
        public String modVersion(String modId)
        {
            return "";
        }
    };
}
