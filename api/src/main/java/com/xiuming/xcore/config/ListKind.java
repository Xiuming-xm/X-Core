package com.xiuming.xcore.config;

public enum ListKind
{

    ITEM,

    BLOCK,

    ITEM_TAG,

    BLOCK_TAG,

    ENTITY,

    PARTICLE,

    BIOME,

    STRUCTURE,

    BLOCK_TARGET,

    ENTITY_TARGET,

    MOB_EFFECT,

    POTION,

    ENCHANTMENT,

    SOUND_EVENT,

    ATTRIBUTE;

    public boolean acceptsTags()
    {
        return this == ITEM_TAG || this == BLOCK_TAG || this == BLOCK_TARGET;
    }

    public boolean supportsDetail()
    {
        return this == BLOCK_TARGET || this == ENTITY_TARGET;
    }

    public boolean isItemLike()
    {
        return this == ITEM || this == ITEM_TAG;
    }
}
