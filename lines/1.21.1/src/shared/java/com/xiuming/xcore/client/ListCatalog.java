package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.text.SearchText;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

public final class ListCatalog
{

    public static final class Entry
    {
        private final String id;
        private final String name;
        private final ItemStack icon;
        private final String search;

        private Entry(String id, String name, ItemStack icon)
        {
            this.id = id;
            this.name = name == null || name.isEmpty() ? id : name;
            this.icon = icon == null ? Items.BARRIER.getDefaultInstance() : icon;
            this.search = (id + " " + this.name).toLowerCase(Locale.ROOT);
        }

        public String id()
        {
            return this.id;
        }

        public String name()
        {
            return this.name;
        }

        public ItemStack icon()
        {
            return this.icon;
        }

        public boolean matches(String needle)
        {
            return SearchText.matchesAny(needle, this.id, this.name);
        }
    }

    private static final Map<ListKind, List<Entry>> CACHE = new EnumMap<ListKind, List<Entry>>(ListKind.class);
    private static Object levelKey;
    private static Object serverKey;

    private ListCatalog()
    {
    }

    public static List<Entry> entries(ListKind kind)
    {
        if (kind == null)
        {
            return Collections.emptyList();
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final Object currentLevel = minecraft.level;
        final Object currentServer = minecraft.getSingleplayerServer();

        if (currentLevel != levelKey || currentServer != serverKey)
        {
            levelKey = currentLevel;
            serverKey = currentServer;
            CACHE.remove(ListKind.BIOME);
            CACHE.remove(ListKind.STRUCTURE);
            CACHE.remove(ListKind.ENCHANTMENT);
        }

        List<Entry> list = CACHE.get(kind);

        if (list == null)
        {
            list = build(kind);
            CACHE.put(kind, list);
        }

        return list;
    }

    public static String displayName(ListKind kind, String id)
    {
        final boolean detail = kind != null && kind.supportsDetail();
        final String baseId = detail ? ListTargets.base(kind, id) : id;

        for (final Entry entry : entries(kind))
        {
            if (entry.id.equals(baseId))
            {
                return detail && !ListTargets.detail(kind, id).isEmpty()
                        ? entry.name + " " + ListTargets.detail(kind, id) : entry.name;
            }
        }

        return id == null ? "" : id;
    }

    public static ItemStack icon(ListKind kind, String id)
    {
        final String baseId = kind != null && kind.supportsDetail() ? ListTargets.base(kind, id) : id;

        for (final Entry entry : entries(kind))
        {
            if (entry.id.equals(baseId))
            {
                return entry.icon;
            }
        }

        return Items.BARRIER.getDefaultInstance();
    }

    public static boolean valid(ListKind kind, String id)
    {
        if (id == null || id.isEmpty())
        {
            return false;
        }

        if (kind == null)
        {
            return true;
        }

        if (kind.supportsDetail())
        {
            return ListTargets.valid(kind, id);
        }

        if (id.startsWith("#"))
        {
            if (!kind.acceptsTags())
            {
                return false;
            }

            return kind.acceptsTags() && parse(id.substring(1)) != null;
        }

        final ResourceLocation parsed = parse(id);

        if (parsed == null)
        {
            return false;
        }

        switch (kind)
        {
            case ITEM:
            case ITEM_TAG:
                return BuiltInRegistries.ITEM.keySet().contains(parsed);
            case ENTITY:
                return BuiltInRegistries.ENTITY_TYPE.keySet().contains(parsed);
            case PARTICLE:
                return BuiltInRegistries.PARTICLE_TYPE.keySet().contains(parsed);
            case MOB_EFFECT:
                return BuiltInRegistries.MOB_EFFECT.keySet().contains(parsed);
            case POTION:
                return BuiltInRegistries.POTION.keySet().contains(parsed);
            case ENCHANTMENT:
                return validEnchantment(parsed);
            case SOUND_EVENT:
                return BuiltInRegistries.SOUND_EVENT.keySet().contains(parsed);
            case ATTRIBUTE:
                return BuiltInRegistries.ATTRIBUTE.keySet().contains(parsed);
            case BIOME:
            case STRUCTURE:
                for (final Entry entry : entries(kind))
                {
                    if (entry.id.equals(id))
                    {
                        return true;
                    }
                }

                return false;
            case BLOCK:
            case BLOCK_TAG:
                return BuiltInRegistries.BLOCK.keySet().contains(parsed);
            default:
                return false;
        }
    }

    private static List<Entry> build(ListKind kind)
    {
        final List<Entry> out = new ArrayList<Entry>();

        try
        {
            switch (kind)
            {
                case ITEM:
                case ITEM_TAG:
                    addItems(out, kind.acceptsTags());
                    break;
                case BLOCK:
                case BLOCK_TAG:
                case BLOCK_TARGET:
                    addBlocks(out, kind.acceptsTags());
                    break;
                case ENTITY:
                case ENTITY_TARGET:
                    addEntities(out);
                    break;
                case PARTICLE:
                    for (final ResourceLocation id : BuiltInRegistries.PARTICLE_TYPE.keySet())
                    {
                        out.add(new Entry(id.toString(), particleName(id), Items.BARRIER.getDefaultInstance()));
                    }
                    break;
                case BIOME:
                    addBiomes(out);
                    break;
                case STRUCTURE:
                    addStructures(out);
                    break;
                case MOB_EFFECT:
                    addMobEffects(out);
                    break;
                case POTION:
                    addPotions(out);
                    break;
                case ENCHANTMENT:
                    addEnchantments(out);
                    break;
                case SOUND_EVENT:
                    addSounds(out);
                    break;
                case ATTRIBUTE:
                    addAttributes(out);
                    break;
                default:
                    break;
            }
        }
        catch (Throwable ignored)
        {

        }

        out.sort(Comparator.comparing(entry -> entry.id));
        return out;
    }

    private static void addMobEffects(List<Entry> out)
    {
        for (final ResourceLocation id : BuiltInRegistries.MOB_EFFECT.keySet())
        {
            final MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(id);

            if (effect != null)
            {
                out.add(new Entry(id.toString(), translatedName(effect.getDescriptionId(), id),
                        Items.POTION.getDefaultInstance()));
            }
        }
    }

    private static void addPotions(List<Entry> out)
    {
        for (final ResourceLocation id : BuiltInRegistries.POTION.keySet())
        {
            final Holder<Potion> holder = BuiltInRegistries.POTION.getHolder(id).orElse(null);

            if (holder != null)
            {
                final String name = Potion.getName(Optional.of(holder), "item.minecraft.potion.effect.");
                out.add(new Entry(id.toString(), translatedName(name, id), Items.POTION.getDefaultInstance()));
            }
        }
    }

    private static void addEnchantments(List<Entry> out)
    {
        final Registry<Enchantment> registry = enchantmentRegistry();

        if (registry == null)
        {
            return;
        }

        for (final ResourceLocation id : registry.keySet())
        {
            final Enchantment enchantment = registry.get(id);

            if (enchantment != null)
            {
                out.add(new Entry(id.toString(), fallbackName(enchantment.description().getString(), id),
                        Items.ENCHANTED_BOOK.getDefaultInstance()));
            }
        }
    }

    private static void addSounds(List<Entry> out)
    {
        for (final ResourceLocation id : BuiltInRegistries.SOUND_EVENT.keySet())
        {
            final String key = "subtitles." + id.getNamespace() + "." + id.getPath();
            out.add(new Entry(id.toString(), translatedName(key, id), Items.NOTE_BLOCK.getDefaultInstance()));
        }
    }

    private static void addAttributes(List<Entry> out)
    {
        for (final ResourceLocation id : BuiltInRegistries.ATTRIBUTE.keySet())
        {
            final Attribute attribute = BuiltInRegistries.ATTRIBUTE.get(id);

            if (attribute != null)
            {
                out.add(new Entry(id.toString(), translatedName(attribute.getDescriptionId(), id),
                        Items.IRON_SWORD.getDefaultInstance()));
            }
        }
    }

    private static boolean validEnchantment(ResourceLocation id)
    {
        final Registry<Enchantment> registry = enchantmentRegistry();
        return registry == null || registry.keySet().contains(id);
    }

    private static Registry<Enchantment> enchantmentRegistry()
    {
        final Minecraft minecraft = Minecraft.getInstance();
        RegistryAccess access = minecraft.level == null ? null : minecraft.level.registryAccess();

        if (access == null)
        {
            final net.minecraft.server.MinecraftServer server = minecraft.getSingleplayerServer();
            access = server == null ? null : server.registryAccess();
        }

        return access == null ? null : access.registry(Registries.ENCHANTMENT).orElse(null);
    }

    private static String fallbackName(String name, ResourceLocation id)
    {
        return name == null || name.isEmpty() ? id.getPath() : name;
    }

    private static String translatedName(String key, ResourceLocation id)
    {
        final String translated = Component.translatable(key).getString();
        return key.equals(translated) ? id.getPath() : fallbackName(translated, id);
    }

    private static void addItems(List<Entry> out, boolean tags)
    {
        for (final ResourceLocation id : BuiltInRegistries.ITEM.keySet())
        {
            final Item item = BuiltInRegistries.ITEM.get(id);

            if (item == null)
            {
                continue;
            }

            final ItemStack stack = item.getDefaultInstance();
            out.add(new Entry(id.toString(), stack.getHoverName().getString(), stack));
        }

        if (tags)
        {
            BuiltInRegistries.ITEM.getTagNames().forEach(tag ->
                    out.add(new Entry("#" + tag.location(), "#" + tag.location(), Items.NAME_TAG.getDefaultInstance())));
        }
    }

    private static void addBlocks(List<Entry> out, boolean tags)
    {
        for (final ResourceLocation id : BuiltInRegistries.BLOCK.keySet())
        {
            final Block block = BuiltInRegistries.BLOCK.get(id);

            if (block == null)
            {
                continue;
            }

            final Item item = block.asItem();
            final ItemStack icon = item == Items.AIR ? Items.BARRIER.getDefaultInstance() : item.getDefaultInstance();
            out.add(new Entry(id.toString(), block.getName().getString(), icon));
        }

        if (tags)
        {
            BuiltInRegistries.BLOCK.getTagNames().forEach(tag ->
                    out.add(new Entry("#" + tag.location(), "#" + tag.location(), Items.NAME_TAG.getDefaultInstance())));
        }
    }

    private static void addEntities(List<Entry> out)
    {
        for (final ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet())
        {
            final EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            out.add(new Entry(id.toString(), type == null ? id.toString() : type.getDescription().getString(),
                    eggIcon(id)));
        }
    }

    private static void addBiomes(List<Entry> out)
    {
        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.level == null)
        {
            return;
        }

        final Registry<?> registry = minecraft.level.registryAccess().registryOrThrow(Registries.BIOME);
        registry.keySet().forEach(id ->
        {
            final String key = "biome." + id.getNamespace() + "." + id.getPath();
            final String translated = Component.translatable(key).getString();
            out.add(new Entry(id.toString(), translated.equals(key) ? id.getPath() : translated,
                    Items.BARRIER.getDefaultInstance()));
        });
    }

    private static void addStructures(List<Entry> out)
    {
        final Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.level == null)
        {
            return;
        }

        final net.minecraft.server.MinecraftServer server = minecraft.getSingleplayerServer();
        final RegistryAccess access = server == null ? null : server.registryAccess();

        if (access == null)
        {
            return;
        }

        final Registry<?> registry = access.registry(Registries.STRUCTURE).orElse(null);

        if (registry == null)
        {
            return;
        }

        registry.keySet().forEach(id ->
        {
            final String zh = StructureNames.zh(id.getNamespace(), id.getPath());
            String name = zh;

            if (name == null)
            {
                final String key = "structure." + id.getNamespace() + "." + id.getPath();
                final String translated = Component.translatable(key).getString();
                name = translated.equals(key) ? id.getPath() : translated;
            }

            out.add(new Entry(id.toString(), name, Items.BARRIER.getDefaultInstance()));
        });
    }

    private static ItemStack eggIcon(ResourceLocation id)
    {
        final Item egg = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(id.getPath() + "_spawn_egg"));
        return egg == null ? Items.BARRIER.getDefaultInstance() : egg.getDefaultInstance();
    }

    private static String particleName(ResourceLocation id)
    {
        final String key = "particle." + id.getNamespace() + "." + id.getPath();
        final String translated = Component.translatable(key).getString();
        return translated.equals(key) ? id.getPath() : translated;
    }

    private static ResourceLocation parse(String text)
    {
        try
        {
            return text.indexOf(':') < 0 ? ResourceLocation.withDefaultNamespace(text) : ResourceLocation.parse(text);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }
}
