package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.xiuming.xcore.config.ConfigStore;
import com.xiuming.xcore.config.ListKind;
import com.xiuming.xcore.config.ListValue;
import com.xiuming.xcore.config.OptionKind;
import com.xiuming.xcore.config.OptionSpec;
import com.xiuming.xcore.config.OptionValue;
import com.xiuming.xcore.highlight.HighlightShapes;
import com.xiuming.xcore.highlight.HighlightSpec;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;

public final class HighlightModule
{
    private static final String SCOPE = "xcore.highlight";
    private static final int SCAN_INTERVAL = 20;
    private static final int MAX_HITS = 1024;

    private static final int SCAN_BLOCKS_PER_TICK = 32768;

    private static final long SCAN_SYNC_VOLUME = 160000L;

    private final ConfigStore store;
    private final List<BlockPos> hits = new ArrayList<BlockPos>();
    private final Set<BlockPos> hitSet = new HashSet<BlockPos>();

    private final Map<BlockPos, ListTargets.Style> hitStyles = new HashMap<BlockPos, ListTargets.Style>();

    private final Map<BlockPos, ListTargets.Style> lastBlockStyles = new HashMap<BlockPos, ListTargets.Style>();
    private ListTargets.Style lastEntityStyle;
    private final List<BlockSelector> blockSelectors = new ArrayList<BlockSelector>();

    private final Map<Block, List<BlockSelector>> blockIndex = new HashMap<Block, List<BlockSelector>>();
    private final List<EntitySelector> entitySelectors = new ArrayList<EntitySelector>();

    private static final String ENTITY_SCOPE = SCOPE + "/entity";

    private final List<EntityMark> entityMarks = new ArrayList<EntityMark>();
    private final Map<Integer, EntityMark> entityMarkIndex = new HashMap<Integer, EntityMark>();

    private final List<ScanSection> scanSections = new ArrayList<ScanSection>();
    private final List<BlockPos> pendingHits = new ArrayList<BlockPos>();
    private final Set<BlockPos> pendingHitSet = new HashSet<BlockPos>();
    private final Map<BlockPos, ListTargets.Style> pendingHitStyles = new HashMap<BlockPos, ListTargets.Style>();
    private final MutableBlockPos scanCursor = new MutableBlockPos();
    private boolean scanning;
    private boolean needsRescan = true;
    private int scanSectionIndex;
    private int scanX;
    private int scanY;
    private int scanZ;
    private ListValue lastBlockList = ListValue.empty();
    private ListValue lastEntityList = ListValue.empty();
    private int ticks;
    private int entityHits;
    private BlockPos lastCenter = BlockPos.ZERO;
    private int lastRange = -1;
    private long lastScanMillis;

    private final List<double[]> lastBlockBoxes = new ArrayList<double[]>();
    private int lastBlockBoxCount;

    private final Map<BlockState, List<double[]>> modelBoxCache = new HashMap<BlockState, List<double[]>>();
    private static final int MAX_SPAN = 32;

    public HighlightModule(ConfigStore store)
    {
        this.store = store;
    }

    public int hitCount()
    {
        return this.hits.size();
    }

    public int entityHitCount()
    {
        return this.entityHits;
    }

    public int boxCount()
    {
        return this.lastBlockBoxCount;
    }

    public boolean hasBox(double x, double y, double z, double sx, double sy, double sz)
    {
        for (final double[] box : this.lastBlockBoxes)
        {
            if (Math.abs(box[0] - x) < 1.0E-6D && Math.abs(box[1] - y) < 1.0E-6D && Math.abs(box[2] - z) < 1.0E-6D
                    && Math.abs(box[3] - sx) < 1.0E-6D && Math.abs(box[4] - sy) < 1.0E-6D
                    && Math.abs(box[5] - sz) < 1.0E-6D)
            {
                return true;
            }
        }

        return false;
    }

    public List<double[]> boxes()
    {
        return new ArrayList<double[]>(this.lastBlockBoxes);
    }

    public ListTargets.Style styleAt(int x, int y, int z)
    {
        return this.lastBlockStyles.get(new BlockPos(x, y, z));
    }

    public ListTargets.Style entityStyle()
    {
        return this.lastEntityStyle;
    }

    private static float breathingPulse()
    {
        final double phase = (System.currentTimeMillis() % 3000L) / 3000.0D * Math.PI * 2.0D;
        return (float) (0.5D - 0.5D * Math.cos(phase));
    }

    public void tick(Minecraft minecraft)
    {
        Highlights.INSTANCE.beginFrame();

        if (minecraft == null || minecraft.level == null || minecraft.player == null)
        {
            this.clear();
            return;
        }

        if (!this.bool("highlight.enabled", true))
        {
            this.clear();
            return;
        }

        final Level level = minecraft.level;
        final BlockPos center = minecraft.player.blockPosition();

        final int range = Math.max(4, this.intValue("highlight.range", 24));
        final int chunkRadius = Math.max(1, minecraft.options.getEffectiveRenderDistance() + 2);
        this.syncLists();

        this.ticks++;

        if (this.scanning && (this.needsRescan || range != this.lastRange))
        {
            this.cancelScan();
        }

        if (this.scanning)
        {
            this.continueScan(level, SCAN_BLOCKS_PER_TICK);
        }
        else if (this.needsRescan || this.ticks % SCAN_INTERVAL == 0
                || !center.equals(this.lastCenter) && this.lastCenter.distSqr(center) > 16
                || range != this.lastRange)
        {
            this.startScan(level, center, range, chunkRadius);
        }

        this.submit(minecraft, center);
    }

    private void clear()
    {
        this.cancelScan();

        if (!this.hits.isEmpty())
        {
            this.hits.clear();
            this.hitSet.clear();
            this.hitStyles.clear();
        }

        this.entityHits = 0;
        this.entityMarks.clear();
        this.entityMarkIndex.clear();
        this.lastBlockBoxes.clear();
        this.lastBlockBoxCount = 0;
        this.modelBoxCache.clear();
        this.needsRescan = true;
        Highlights.INSTANCE.clearScope(SCOPE);
        Highlights.INSTANCE.clearScope(ENTITY_SCOPE);
    }

    private void syncLists()
    {
        final ListValue blocks = this.listValue("highlight.blocks");
        final ListValue entities = this.listValue("highlight.entities");

        if (!blocks.equals(this.lastBlockList))
        {
            this.lastBlockList = blocks;
            this.blockSelectors.clear();

            for (final String entry : blocks.entries())
            {
                final String base = ListTargets.base(ListKind.BLOCK_TARGET, entry);
                final String detail = ListTargets.detail(ListKind.BLOCK_TARGET, entry);
                final ListTargets.Style style = ListTargets.style(entry);

                if (base.startsWith("#"))
                {

                    if (!detail.isEmpty())
                    {
                        continue;
                    }

                    final Identifier id = parse(base.substring(1));

                    if (id != null)
                    {
                        this.blockSelectors.add(new BlockSelector(null, null, null,
                                TagKey.create(net.minecraft.core.registries.Registries.BLOCK, id), style));
                    }
                }
                else
                {
                    final Identifier id = parse(base);
                    final net.minecraft.nbt.CompoundTag nbt = detail.startsWith("{")
                            ? ListTargets.parseEntityNbt(detail) : null;
                    final List<String[]> conditions = nbt != null ? null : ListTargets.blockConditions(detail);
                    final boolean valid = nbt != null || conditions != null;

                    if (id != null && valid)
                    {
                        this.blockSelectors.add(new BlockSelector(id, conditions, nbt, null, style));
                    }
                }
            }

            this.rebuildBlockIndex();
            this.cancelScan();
            this.hits.clear();
            this.hitSet.clear();
            this.hitStyles.clear();
            this.lastCenter = BlockPos.ZERO;
            this.needsRescan = true;
        }

        if (!entities.equals(this.lastEntityList))
        {
            this.lastEntityList = entities;
            this.entitySelectors.clear();

            for (final String entry : entities.entries())
            {
                final String base = ListTargets.base(ListKind.ENTITY_TARGET, entry);
                final String detail = ListTargets.detail(ListKind.ENTITY_TARGET, entry);
                final ListTargets.Style style = ListTargets.style(entry);
                final Identifier id = parse(base);

                if (id == null)
                {
                    continue;
                }

                if (detail.isEmpty())
                {
                    this.entitySelectors.add(new EntitySelector(id, null, style));
                    continue;
                }

                final net.minecraft.nbt.CompoundTag condition = ListTargets.parseEntityNbt(detail);

                if (condition != null)
                {
                    this.entitySelectors.add(new EntitySelector(id, condition, style));
                }
            }

            this.entityMarks.clear();
            this.entityMarkIndex.clear();
            Highlights.INSTANCE.clearScope(ENTITY_SCOPE);
        }
    }

    private void rebuildBlockIndex()
    {
        this.blockIndex.clear();

        for (final BlockSelector selector : this.blockSelectors)
        {
            if (selector.tag != null)
            {
                for (final Holder<Block> holder : BuiltInRegistries.BLOCK.getTagOrEmpty(selector.tag))
                {
                    this.addBlockCandidate(holder.value(), selector);
                }
            }
            else if (selector.id != null)
            {
                final Block block = BuiltInRegistries.BLOCK.getOptional(selector.id).orElse(null);

                if (block != null)
                {
                    this.addBlockCandidate(block, selector);
                }
            }
        }
    }

    private void addBlockCandidate(Block block, BlockSelector selector)
    {
        final List<BlockSelector> candidates = this.blockIndex.computeIfAbsent(block,
                key -> new ArrayList<BlockSelector>());

        if (!candidates.contains(selector))
        {
            candidates.add(selector);
        }
    }

    private void startScan(Level level, BlockPos center, int range, int chunkRadius)
    {
        this.lastCenter = center;
        this.lastRange = range;
        this.lastScanMillis = System.currentTimeMillis();
        this.needsRescan = false;
        this.pendingHits.clear();
        this.pendingHitSet.clear();
        this.pendingHitStyles.clear();
        this.buildScanSections(level, center, range, chunkRadius);
        this.scanning = true;
        this.scanSectionIndex = 0;
        this.initScanCursor();

        final int minY = Math.max(level.getMinY(), center.getY() - range);
        final int maxY = Math.min((level.getMaxY() + 1) - 1, center.getY() + range);
        final long width = range * 2L + 1L;
        final long height = Math.max(1, maxY - minY + 1);
        final long volume = width * width * height;
        this.continueScan(level, volume <= SCAN_SYNC_VOLUME ? Integer.MAX_VALUE : SCAN_BLOCKS_PER_TICK);
    }

    private void buildScanSections(Level level, BlockPos center, int range, int chunkRadius)
    {
        this.scanSections.clear();
        final ListValue list = this.lastBlockList;
        final boolean whitelist = list.mode() == ListValue.Mode.WHITELIST;

        if (whitelist && this.blockIndex.isEmpty())
        {
            return;
        }

        final int minX = center.getX() - range;
        final int maxX = center.getX() + range;
        final int minZ = center.getZ() - range;
        final int maxZ = center.getZ() + range;
        final int minY = Math.max(level.getMinY(), center.getY() - range);
        final int maxY = Math.min((level.getMaxY() + 1) - 1, center.getY() + range);

        final int centerChunkX = center.getX() >> 4;
        final int centerChunkZ = center.getZ() >> 4;
        final int minChunkX = Math.max(minX >> 4, centerChunkX - chunkRadius);
        final int maxChunkX = Math.min(maxX >> 4, centerChunkX + chunkRadius);
        final int minChunkZ = Math.max(minZ >> 4, centerChunkZ - chunkRadius);
        final int maxChunkZ = Math.min(maxZ >> 4, centerChunkZ + chunkRadius);
        final int minSection = (minY - level.getMinY()) >> 4;
        final int maxSection = (maxY - level.getMinY()) >> 4;
        final Predicate<BlockState> interesting = whitelist
                ? state -> this.blockIndex.containsKey(state.getBlock()) : state -> !state.isAir();

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++)
        {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++)
            {
                if (!level.getChunkSource().hasChunk(chunkX, chunkZ))
                {
                    continue;
                }

                final LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                final int baseX = chunkX << 4;
                final int baseZ = chunkZ << 4;
                final int boundMinX = Math.max(minX, baseX);
                final int boundMaxX = Math.min(maxX, baseX + 15);
                final int boundMinZ = Math.max(minZ, baseZ);
                final int boundMaxZ = Math.min(maxZ, baseZ + 15);

                for (int sectionIndex = minSection; sectionIndex <= maxSection; sectionIndex++)
                {
                    final LevelChunkSection section = chunk.getSection(sectionIndex);

                    if (section == null || section.hasOnlyAir() || !section.maybeHas(interesting))
                    {
                        continue;
                    }

                    final int baseY = level.getMinY() + (sectionIndex << 4);
                    final int boundMinY = Math.max(minY, baseY);
                    final int boundMaxY = Math.min(maxY, baseY + 15);

                    if (boundMinY > boundMaxY)
                    {
                        continue;
                    }

                    final long dx = (boundMinX + boundMaxX) / 2L - center.getX();
                    final long dy = (boundMinY + boundMaxY) / 2L - center.getY();
                    final long dz = (boundMinZ + boundMaxZ) / 2L - center.getZ();
                    this.scanSections.add(new ScanSection(boundMinX, boundMaxX, boundMinY, boundMaxY,
                            boundMinZ, boundMaxZ, dx * dx + dy * dy + dz * dz));
                }
            }
        }

        Collections.sort(this.scanSections, Comparator.comparingLong(section -> section.distanceSq));
    }

    private void initScanCursor()
    {
        if (this.scanSectionIndex < this.scanSections.size())
        {
            final ScanSection section = this.scanSections.get(this.scanSectionIndex);
            this.scanX = section.minX;
            this.scanY = section.minY;
            this.scanZ = section.minZ;
        }
        else
        {
            this.scanX = 0;
            this.scanY = 0;
            this.scanZ = 0;
        }
    }

    private void continueScan(Level level, int budget)
    {
        final boolean whitelist = this.lastBlockList.mode() == ListValue.Mode.WHITELIST;
        int remaining = budget;

        while (this.scanning && remaining > 0)
        {
            if (this.scanSectionIndex >= this.scanSections.size())
            {
                this.finishScan(level);
                return;
            }

            final ScanSection section = this.scanSections.get(this.scanSectionIndex);

            while (remaining > 0)
            {
                if (this.pendingHits.size() >= MAX_HITS)
                {
                    this.finishScan(level);
                    return;
                }

                this.scanCursor.set(this.scanX, this.scanY, this.scanZ);
                final BlockState state = level.getBlockState(this.scanCursor);

                if (!state.isAir())
                {
                    final BlockSelector matched = this.matchBlock(level, this.scanCursor, state);
                    final boolean listed = matched != null;

                    if (whitelist ? listed : !listed)
                    {
                        final BlockPos immutable = this.scanCursor.immutable();

                        if (this.pendingHitSet.add(immutable))
                        {
                            this.pendingHits.add(immutable);
                            this.pendingHitStyles.put(immutable, listed ? matched.style : null);
                        }
                    }
                }

                remaining--;
                this.scanY++;

                if (this.scanY > section.maxY)
                {
                    this.scanY = section.minY;
                    this.scanZ++;

                    if (this.scanZ > section.maxZ)
                    {
                        this.scanZ = section.minZ;
                        this.scanX++;

                        if (this.scanX > section.maxX)
                        {
                            this.scanSectionIndex++;
                            this.initScanCursor();
                            break;
                        }
                    }
                }
            }
        }
    }

    private void finishScan(Level level)
    {
        this.scanning = false;
        this.scanSections.clear();

        final int range = Math.max(0, this.lastRange);
        final BlockPos center = this.lastCenter;
        final int minX = center.getX() - range;
        final int maxX = center.getX() + range;
        final int minZ = center.getZ() - range;
        final int maxZ = center.getZ() + range;
        final int minY = Math.max(level.getMinY(), center.getY() - range);
        final int maxY = Math.min((level.getMaxY() + 1) - 1, center.getY() + range);
        final List<BlockPos> merged = new ArrayList<BlockPos>(this.pendingHits);
        final Set<BlockPos> mergedSet = new HashSet<BlockPos>(this.pendingHitSet);
        final Map<BlockPos, ListTargets.Style> mergedStyles = new HashMap<BlockPos, ListTargets.Style>(this.pendingHitStyles);

        for (final BlockPos old : this.hits)
        {
            if (mergedSet.contains(old) || old.getX() < minX || old.getX() > maxX
                    || old.getZ() < minZ || old.getZ() > maxZ || old.getY() < minY || old.getY() > maxY)
            {
                continue;
            }

            if (level.getChunkSource().hasChunk(old.getX() >> 4, old.getZ() >> 4))
            {

                continue;
            }

            merged.add(old);
            mergedSet.add(old);
            mergedStyles.put(old, this.hitStyles.get(old));
        }

        this.hits.clear();
        this.hits.addAll(merged);
        this.hitSet.clear();
        this.hitSet.addAll(mergedSet);
        this.hitStyles.clear();
        this.hitStyles.putAll(mergedStyles);
        this.pendingHits.clear();
        this.pendingHitSet.clear();
        this.pendingHitStyles.clear();
    }

    private void cancelScan()
    {
        this.scanning = false;
        this.scanSections.clear();
        this.pendingHits.clear();
        this.pendingHitSet.clear();
        this.pendingHitStyles.clear();
    }

    private static final class ScanSection
    {
        final int minX;
        final int maxX;
        final int minY;
        final int maxY;
        final int minZ;
        final int maxZ;
        final long distanceSq;

        ScanSection(int minX, int maxX, int minY, int maxY, int minZ, int maxZ, long distanceSq)
        {
            this.minX = minX;
            this.maxX = maxX;
            this.minY = minY;
            this.maxY = maxY;
            this.minZ = minZ;
            this.maxZ = maxZ;
            this.distanceSq = distanceSq;
        }
    }

    private BlockSelector matchBlock(net.minecraft.world.level.Level level, BlockPos pos, BlockState state)
    {
        final List<BlockSelector> candidates = this.blockIndex.get(state.getBlock());

        if (candidates == null)
        {
            return null;
        }

        for (final BlockSelector selector : candidates)
        {
            if (selector.tag != null)
            {

                return selector;
            }

            if (selector.nbt != null)
            {

                if (blockEntityMatches(level, pos, selector.nbt))
                {
                    return selector;
                }
            }
            else if (ListTargets.blockConditionsMatch(state, selector.conditions))
            {
                return selector;
            }
        }

        return null;
    }

    private static boolean blockEntityMatches(net.minecraft.world.level.Level level, BlockPos pos,
            net.minecraft.nbt.CompoundTag required)
    {
        try
        {
            final net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);

            if (be == null)
            {
                return false;
            }

            final net.minecraft.nbt.CompoundTag actual = be.saveWithoutMetadata(level.registryAccess());
            return NbtMatcher.matches(required, actual);
        }
        catch (Throwable ignored)
        {
            return false;
        }
    }

    private EntitySelector matchEntity(Entity entity)
    {
        final Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());

        if (id == null)
        {
            return null;
        }

        for (final EntitySelector selector : this.entitySelectors)
        {
            if (!selector.id.equals(id))
            {
                continue;
            }

            if (selector.nbt == null)
            {
                return selector;
            }

            try
            {
                final net.minecraft.world.level.storage.TagValueOutput out =
                        net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                                net.minecraft.util.ProblemReporter.DISCARDING, entity.registryAccess());
                entity.saveWithoutId(out);
                final net.minecraft.nbt.CompoundTag actual = out.buildResult();

                if (NbtMatcher.matches(selector.nbt, actual))
                {
                    return selector;
                }
            }
            catch (Throwable ignored)
            {

            }
        }

        return null;
    }

    private static final class BlockSelector
    {
        final Identifier id;
        final List<String[]> conditions;

        final net.minecraft.nbt.CompoundTag nbt;
        final TagKey<Block> tag;
        final ListTargets.Style style;

        BlockSelector(Identifier id, List<String[]> conditions, net.minecraft.nbt.CompoundTag nbt,
                TagKey<Block> tag, ListTargets.Style style)
        {
            this.id = id;
            this.conditions = conditions;
            this.nbt = nbt;
            this.tag = tag;
            this.style = style;
        }
    }

    private static final class EntitySelector
    {
        final Identifier id;
        final net.minecraft.nbt.CompoundTag nbt;
        final ListTargets.Style style;

        EntitySelector(Identifier id, net.minecraft.nbt.CompoundTag nbt, ListTargets.Style style)
        {
            this.id = id;
            this.nbt = nbt;
            this.style = style;
        }
    }

    private static final class EntityMark
    {
        final int id;
        Entity entity;
        ListTargets.Style style;
        double minX;
        double minY;
        double minZ;
        float sx;
        float sy;
        float sz;
        boolean seen;

        EntityMark(int id)
        {
            this.id = id;
        }

        void capture(Entity entity)
        {
            final AABB box = entity.getBoundingBox();
            this.minX = box.minX;
            this.minY = box.minY;
            this.minZ = box.minZ;
            this.sx = (float) (box.maxX - box.minX);
            this.sy = (float) (box.maxY - box.minY);
            this.sz = (float) (box.maxZ - box.minZ);
        }
    }

    private void submit(Minecraft minecraft, BlockPos center)
    {
        this.entityHits = 0;
        this.lastEntityStyle = null;
        final int color = this.color("highlight.color", 0xFF37D67A);
        final float width = this.intValue("highlight.width", 2);
        final boolean through = this.bool("highlight.through_walls", true);
        final float fillAlpha = this.intValue("highlight.fill_opacity", 22) / 100.0F;
        final float lineAlpha = this.intValue("highlight.line_opacity", 100) / 100.0F;
        final float pulse = breathingPulse();
        final boolean connect = this.bool("highlight.connect", true);
        final ListTargets.Style global = ListTargets.Style.of(color, through, (int) width,
                Math.round(fillAlpha * 100.0F), Math.round(lineAlpha * 100.0F));

        this.lastBlockBoxes.clear();
        this.lastBlockBoxCount = 0;
        this.lastBlockStyles.clear();

        for (final BlockPos pos : this.hits)
        {
            this.lastBlockStyles.put(pos, this.resolveStyle(pos, global));
        }

        if (this.modelShapeMode())
        {

            this.submitModelShapes(minecraft.level, global, pulse, connect);
        }
        else if (connect)
        {

            this.submitMerged(minecraft.level, global, pulse);
        }
        else
        {
            for (final BlockPos pos : this.hits)
            {
                final ListTargets.Style style = this.resolveStyle(pos, global);
                this.submitBox(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, style, pulse);
            }
        }

        this.submitEntities(minecraft, center, pulse, global);
    }

    private void submitEntities(Minecraft minecraft, BlockPos center, float pulse, ListTargets.Style global)
    {
        if (this.entitySelectors.isEmpty())
        {
            this.entityMarks.clear();
            this.entityMarkIndex.clear();
            this.entityHits = 0;
            this.lastEntityStyle = null;
            return;
        }

        final Vec3 eye = minecraft.player.position();
        final int range = Math.max(4, this.intValue("highlight.range", 24));
        final boolean hideSelf = this.bool("highlight.hide_self", true);

        final double loadedRadius = Math.min((double) range,
                (double) (Math.max(1, minecraft.options.getEffectiveRenderDistance()) + 2) * 16.0D);
        final AABB area = new AABB(eye.x - loadedRadius, eye.y - loadedRadius, eye.z - loadedRadius,
                eye.x + loadedRadius, eye.y + loadedRadius, eye.z + loadedRadius);

        for (final EntityMark mark : this.entityMarks)
        {
            mark.seen = false;
        }

        try
        {
            final List<Entity> entities = minecraft.level.getEntities((Entity) null, area,
                    entity -> entity != null && entity.isAlive() && (!hideSelf || entity != minecraft.player));

            for (final Entity entity : entities)
            {
                final EntitySelector selector = this.matchEntity(entity);

                if (selector == null)
                {
                    continue;
                }

                final ListTargets.Style style = selector.style == null ? global
                        : selector.style.inheritThrough(global);
                EntityMark mark = this.entityMarkIndex.get(Integer.valueOf(entity.getId()));

                if (mark == null)
                {
                    mark = new EntityMark(entity.getId());
                    this.entityMarks.add(mark);
                    this.entityMarkIndex.put(Integer.valueOf(entity.getId()), mark);
                }

                mark.entity = entity;
                mark.style = style;
                mark.seen = true;
                mark.capture(entity);
                this.lastEntityStyle = style;
            }
        }
        catch (Throwable ignored)
        {

        }

        final Iterator<EntityMark> it = this.entityMarks.iterator();

        while (it.hasNext())
        {
            final EntityMark mark = it.next();

            if (mark.seen)
            {
                continue;
            }

            final double cx = mark.minX + mark.sx * 0.5D;
            final double cz = mark.minZ + mark.sz * 0.5D;
            final boolean inRange = Math.abs(cx - eye.x) <= range + 1.0D
                    && Math.abs(cz - eye.z) <= range + 1.0D;
            final int bx = (int) Math.floor(cx);
            final int bz = (int) Math.floor(cz);

            if (!inRange || minecraft.level.getChunkSource().hasChunk(bx >> 4, bz >> 4))
            {

                it.remove();
                this.entityMarkIndex.remove(Integer.valueOf(mark.id));
            }
            else
            {

                mark.entity = null;
            }
        }

        this.entityHits = 0;
        this.lastEntityStyle = null;

        for (final EntityMark mark : this.entityMarks)
        {
            final ListTargets.Style style = mark.style;
            final HighlightSpec spec = HighlightSpec.box(mark.minX, mark.minY, mark.minZ, mark.sx, mark.sy, mark.sz)
                    .scope(ENTITY_SCOPE).color(style.color).lineWidth(style.width).throughWalls(style.through)
                    .fill(style.renderFaces ? style.fillOpacity / 100.0F : 0.0F)
                    .lineOpacity(style.lineOpacity / 100.0F).pulse(pulse).build();

            if (mark.entity != null && !mark.entity.isRemoved() && mark.entity.level() != null)
            {

                Highlights.INSTANCE.submitEntity(ENTITY_SCOPE, mark.entity, spec);
            }
            else
            {
                Highlights.INSTANCE.submit(spec);
            }

            this.entityHits++;
            this.lastEntityStyle = style;
        }
    }

    private ListTargets.Style resolveStyle(BlockPos pos, ListTargets.Style global)
    {
        final ListTargets.Style style = this.hitStyles.get(pos);
        return style == null ? global : style.inheritThrough(global);
    }

    private void submitMerged(Level level, ListTargets.Style global, float pulse)
    {
        final Map<ListTargets.Style, List<BlockPos>> groups = new LinkedHashMap<ListTargets.Style, List<BlockPos>>();

        for (final BlockPos pos : this.hits)
        {
            groups.computeIfAbsent(this.resolveStyle(pos, global), key -> new ArrayList<BlockPos>()).add(pos);
        }

        for (final Map.Entry<ListTargets.Style, List<BlockPos>> entry : groups.entrySet())
        {
            this.submitMergedGroup(level, entry.getKey(), entry.getValue(), pulse);
        }
    }

    private void submitMergedGroup(Level level, ListTargets.Style style, List<BlockPos> positions, float pulse)
    {
        final Set<BlockPos> groupSet = new HashSet<BlockPos>(positions);
        final Set<BlockPos> visited = new HashSet<BlockPos>();
        final List<BlockPos> queue = new ArrayList<BlockPos>();
        final List<BlockPos> component = new ArrayList<BlockPos>();
        final int[] offs = {1, 0, 0, -1, 0, 0, 0, 1, 0, 0, -1, 0, 0, 0, 1, 0, 0, -1};

        for (final BlockPos start : positions)
        {
            if (!visited.add(start))
            {
                continue;
            }

            if (!level.getChunkSource().hasChunk(start.getX() >> 4, start.getZ() >> 4))
            {

                this.submitBox(start.getX(), start.getY(), start.getZ(), 1, 1, 1, style, pulse);
                continue;
            }

            queue.clear();
            component.clear();
            queue.add(start);

            for (int qi = 0; qi < queue.size(); qi++)
            {
                final BlockPos current = queue.get(qi);
                component.add(current);
                final BlockState currentState = level.getBlockState(current);

                for (int d = 0; d < 6; d++)
                {
                    final BlockPos neighbor = current.offset(offs[d * 3], offs[d * 3 + 1], offs[d * 3 + 2]);

                    if (!groupSet.contains(neighbor) || visited.contains(neighbor))
                    {
                        continue;
                    }

                    if (!level.getChunkSource().hasChunk(neighbor.getX() >> 4, neighbor.getZ() >> 4))
                    {
                        continue;
                    }

                    if (!connects(currentState, current, level.getBlockState(neighbor), neighbor))
                    {
                        continue;
                    }

                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }

            int minX = Integer.MAX_VALUE;
            int minY = Integer.MAX_VALUE;
            int minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int maxY = Integer.MIN_VALUE;
            int maxZ = Integer.MIN_VALUE;

            for (final BlockPos pos : component)
            {
                minX = Math.min(minX, pos.getX());
                minY = Math.min(minY, pos.getY());
                minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX());
                maxY = Math.max(maxY, pos.getY());
                maxZ = Math.max(maxZ, pos.getZ());
            }

            final int sx = maxX - minX + 1;
            final int sy = maxY - minY + 1;
            final int sz = maxZ - minZ + 1;
            final boolean solid = component.size() == sx * sy * sz
                    && sx <= MAX_SPAN && sy <= MAX_SPAN && sz <= MAX_SPAN;

            if (component.size() > 1 && solid)
            {
                this.submitBox(minX, minY, minZ, sx, sy, sz, style, pulse);
            }
            else
            {
                for (final BlockPos pos : component)
                {
                    this.submitBox(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, style, pulse);
                }
            }
        }
    }

    private boolean modelShapeMode()
    {
        final OptionValue value = this.store.get("highlight.block_shape_mode");
        return value != null && value.asEnumIndex() == 1;
    }

    private List<double[]> modelLocalBoxes(BlockState state, Level level, BlockPos pos)
    {
        final boolean cacheable = !(state.getBlock() instanceof net.minecraft.world.level.block.CrossCollisionBlock)
                && !(state.getBlock() instanceof net.minecraft.world.level.block.PipeBlock);
        if (cacheable)
        {
            final List<double[]> cached = this.modelBoxCache.get(state);
            if (cached != null)
            {
                return cached;
            }
        }
        final List<double[]> out = new ArrayList<double[]>();
        try
        {
            final VoxelShape shape = state.getShape(level, pos);
            if (shape != null && !shape.isEmpty())
            {
                for (final AABB a : shape.toAabbs())
                {
                    out.add(new double[] {a.minX, a.minY, a.minZ, a.maxX - a.minX, a.maxY - a.minY, a.maxZ - a.minZ});
                }
            }
        }
        catch (Throwable ignored)
        {

        }
        if (out.isEmpty())
        {
            out.add(new double[] {0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D});
        }
        if (cacheable)
        {
            this.modelBoxCache.put(state, out);
        }
        return out;
    }

    private static boolean isFullCubeBoxes(List<double[]> boxes)
    {
        if (boxes.size() != 1)
        {
            return false;
        }
        final double[] b = boxes.get(0);
        return Math.abs(b[0]) < 1.0E-4D && Math.abs(b[1]) < 1.0E-4D && Math.abs(b[2]) < 1.0E-4D
                && Math.abs(b[3] - 1.0D) < 1.0E-4D && Math.abs(b[4] - 1.0D) < 1.0E-4D && Math.abs(b[5] - 1.0D) < 1.0E-4D;
    }

    private static double[] boundsOf(List<double[]> boxes)
    {
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        for (final double[] b : boxes)
        {
            minX = Math.min(minX, b[0]); minY = Math.min(minY, b[1]); minZ = Math.min(minZ, b[2]);
            maxX = Math.max(maxX, b[0] + b[3]); maxY = Math.max(maxY, b[1] + b[4]); maxZ = Math.max(maxZ, b[2] + b[5]);
        }
        return new double[] {minX, minY, minZ, maxX - minX, maxY - minY, maxZ - minZ};
    }

    private void submitModelShapes(Level level, ListTargets.Style global, float pulse, boolean connect)
    {
        final Map<ListTargets.Style, List<BlockPos>> fullCubeGroups = new LinkedHashMap<ListTargets.Style, List<BlockPos>>();
        for (final BlockPos pos : this.hits)
        {
            final ListTargets.Style style = this.resolveStyle(pos, global);
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4))
            {
                this.submitBox(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, style, pulse);
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            final List<double[]> local = this.modelLocalBoxes(state, level, pos);
            if (isFullCubeBoxes(local))
            {
                if (connect)
                {
                    List<BlockPos> group = fullCubeGroups.get(style);
                    if (group == null)
                    {
                        group = new ArrayList<BlockPos>();
                        fullCubeGroups.put(style, group);
                    }
                    group.add(pos);
                }
                else
                {
                    this.submitBox(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, style, pulse);
                }
                continue;
            }
            final List<double[]> world = HighlightShapes.mergeBoxes(
                    HighlightShapes.offset(local, pos.getX(), pos.getY(), pos.getZ()));
            if (world.isEmpty())
            {
                this.submitBox(pos.getX(), pos.getY(), pos.getZ(), 1, 1, 1, style, pulse);
                continue;
            }
            Highlights.INSTANCE.submit(HighlightSpec.shapes(world).scope(SCOPE).color(style.color)
                    .lineWidth(style.width).throughWalls(style.through)
                    .fill(style.renderFaces ? style.fillOpacity / 100.0F : 0.0F)
                    .lineOpacity(style.lineOpacity / 100.0F).pulse(pulse).build());
            this.lastBlockBoxes.add(boundsOf(world));
            this.lastBlockBoxCount++;
        }
        for (final Map.Entry<ListTargets.Style, List<BlockPos>> entry : fullCubeGroups.entrySet())
        {
            this.submitMergedGroup(level, entry.getKey(), entry.getValue(), pulse);
        }
    }

    private void submitBox(int x, int y, int z, int sx, int sy, int sz, ListTargets.Style style, float pulse)
    {
        Highlights.INSTANCE.submit(HighlightSpec.box(x, y, z, sx, sy, sz).scope(SCOPE).color(style.color)
                .lineWidth(style.width).throughWalls(style.through).fill(style.renderFaces ? style.fillOpacity / 100.0F : 0.0F)
                .lineOpacity(style.lineOpacity / 100.0F).pulse(pulse).build());
        this.lastBlockBoxes.add(new double[] {x, y, z, sx, sy, sz});
        this.lastBlockBoxCount++;
    }

    private static boolean connects(BlockState a, BlockPos pa, BlockState b, BlockPos pb)
    {
        final Block ba = a.getBlock();
        final Block bb = b.getBlock();
        final int dx = pb.getX() - pa.getX();
        final int dy = pb.getY() - pa.getY();
        final int dz = pb.getZ() - pa.getZ();

        if (a.hasProperty(BlockStateProperties.BED_PART) && b.hasProperty(BlockStateProperties.BED_PART))
        {
            if (ba != bb || a.getValue(BlockStateProperties.HORIZONTAL_FACING) != b.getValue(BlockStateProperties.HORIZONTAL_FACING))
            {
                return false;
            }

            final BedPart partA = a.getValue(BlockStateProperties.BED_PART);
            final BedPart partB = b.getValue(BlockStateProperties.BED_PART);

            if (partA == partB)
            {
                return false;
            }

            final Direction facing = a.getValue(BlockStateProperties.HORIZONTAL_FACING);

            if (partA == BedPart.FOOT)
            {
                return pa.relative(facing).equals(pb);
            }

            return pb.relative(facing).equals(pa);
        }

        if (a.hasProperty(BlockStateProperties.CHEST_TYPE) && b.hasProperty(BlockStateProperties.CHEST_TYPE))
        {
            if (ba != bb || a.getValue(BlockStateProperties.HORIZONTAL_FACING) != b.getValue(BlockStateProperties.HORIZONTAL_FACING))
            {
                return false;
            }

            final ChestType typeA = a.getValue(BlockStateProperties.CHEST_TYPE);
            final ChestType typeB = b.getValue(BlockStateProperties.CHEST_TYPE);

            return typeA != ChestType.SINGLE && typeB != ChestType.SINGLE && typeA != typeB
                    && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1;
        }

        if (a.hasProperty(BlockStateProperties.DOOR_HINGE) && b.hasProperty(BlockStateProperties.DOOR_HINGE))
        {
            if (ba != bb || a.getValue(BlockStateProperties.HORIZONTAL_FACING) != b.getValue(BlockStateProperties.HORIZONTAL_FACING)
                    || a.getValue(BlockStateProperties.DOOR_HINGE) != b.getValue(BlockStateProperties.DOOR_HINGE))
            {
                return false;
            }

            return a.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != b.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
                    && dx == 0 && dz == 0 && Math.abs(dy) == 1;
        }

        if (a.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && b.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF))
        {
            if (ba != bb)
            {
                return false;
            }

            final DoubleBlockHalf halfA = a.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
            final DoubleBlockHalf halfB = b.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
            return halfA != halfB && dx == 0 && dz == 0 && Math.abs(dy) == 1;
        }

        if (a.hasProperty(BlockStateProperties.EXTENDED) || b.hasProperty(BlockStateProperties.EXTENDED))
        {
            return connectsPiston(a, pa, b, pb);
        }

        return ba == bb;
    }

    private static boolean connectsPiston(BlockState a, BlockPos pa, BlockState b, BlockPos pb)
    {
        final boolean aBase = a.hasProperty(BlockStateProperties.EXTENDED);
        final boolean bBase = b.hasProperty(BlockStateProperties.EXTENDED);

        if (aBase == bBase)
        {
            return false;
        }

        final BlockState base = aBase ? a : b;
        final BlockState head = aBase ? b : a;
        final BlockPos basePos = aBase ? pa : pb;
        final BlockPos headPos = aBase ? pb : pa;

        if (!base.getValue(BlockStateProperties.EXTENDED)
                || !(head.getBlock() instanceof PistonHeadBlock)
                || !head.hasProperty(BlockStateProperties.FACING))
        {
            return false;
        }

        final Direction facing = base.getValue(BlockStateProperties.FACING);
        return head.getValue(BlockStateProperties.FACING) == facing && basePos.relative(facing).equals(headPos);
    }

    private boolean has(String id)
    {
        return this.store.schema().find(id) != null;
    }

    private boolean bool(String id, boolean fallback)
    {
        return this.has(id) ? this.store.get(id).asBoolean() : fallback;
    }

    private int intValue(String id, int fallback)
    {
        return this.has(id) ? this.store.get(id).asInt() : fallback;
    }

    private int color(String id, int fallback)
    {
        if (!this.has(id))
        {
            return fallback;
        }

        final OptionSpec spec = this.store.schema().find(id);
        return spec != null && spec.kind() == OptionKind.COLOR ? this.store.get(id).asColor() : fallback;
    }

    private ListValue listValue(String id)
    {
        if (!this.has(id))
        {
            return ListValue.empty();
        }

        final OptionSpec spec = this.store.schema().find(id);

        if (spec == null || spec.kind() != OptionKind.LIST)
        {
            return ListValue.empty();
        }

        return this.store.get(id).asListValue();
    }

    private static Identifier parse(String text)
    {
        try
        {
            return text.indexOf(':') < 0 ? Identifier.withDefaultNamespace(text) : Identifier.parse(text);
        }
        catch (Throwable ignored)
        {
            return null;
        }
    }
}
