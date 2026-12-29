package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class PathFinder
{
    private static final double INF = 1.0E9D;
    private static final long CHECK_INTERVAL = 64L;

    private PathFinder()
    {
    }

    public static PathResult find(PathWorld world, PathPos start, PathGoal goal, PathSettings settings)
    {
        if (world == null || start == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("world/start/goal/settings 不能为 null");
        }

        final Search search = new Search(world, goal, settings);
        search.start(start);
        PathResult result;
        while ((result = search.step(Long.MAX_VALUE)) == null)
        {

        }
        return result;
    }

    private static final class Node
    {
        final PathPos pos;
        final double g;
        final double f;
        final double h;
        final Node parent;
        final PathAction action;
        final List<PathPos> mined;

        Node(PathPos pos, double g, double h, double f, Node parent, PathAction action, List<PathPos> mined)
        {
            this.pos = pos;
            this.g = g;
            this.h = h;
            this.f = f;
            this.parent = parent;
            this.action = action;
            this.mined = mined;
        }
    }

    static final class Search
    {
        private final PathWorld world;
        private final PathGoal goal;
        private final PathSettings settings;
        private final Map<PathPos, Node> best = new HashMap<PathPos, Node>();
        private final Set<PathPos> closed = new HashSet<PathPos>();
        private final PriorityQueue<Node> open = new PriorityQueue<Node>(
                Comparator.comparingDouble((Node node) -> node.f).thenComparingDouble((Node node) -> node.h));
        private final double heuristicScale;
        private final boolean canFly;
        private final long wallBudgetNanos;
        private long activeNanos;
        private boolean started;
        private PathResult finished;
        private int visited;
        private Node bestPartial;
        private double bestPartialH = Double.POSITIVE_INFINITY;
        private Node found;

        Search(PathWorld world, PathGoal goal, PathSettings settings)
        {
            this.world = world;
            this.goal = goal;
            this.settings = settings;
            this.heuristicScale = settings.minimumHorizontalCost() * settings.heuristicWeight();
            this.canFly = settings.allowFlight() && world.playerCanFly();
            this.wallBudgetNanos = settings.wallTimeoutMillis() * 1000000L;
        }

        void start(PathPos start)
        {
            if (this.started)
            {
                throw new IllegalStateException("search already started");
            }
            final double startH = this.safeHeuristic(start);
            final Node startNode = new Node(start, 0.0D, startH, startH * this.heuristicScale,
                    null, PathAction.START, Collections.<PathPos>emptyList());
            this.best.put(start, startNode);
            this.open.add(startNode);
            this.bestPartial = startNode;
            this.bestPartialH = startH;
            this.started = true;
        }

        PathResult step(long budgetNanos)
        {
            if (!this.started)
            {
                throw new IllegalStateException("search not started");
            }
            if (this.finished != null)
            {
                return this.finished;
            }

            if (this.settings.cancelled())
            {
                return this.complete(PathResult.Status.CANCELLED);
            }
            if (this.activeNanos / 1000000L >= this.settings.timeoutMillis() || this.wallExpired())
            {
                return this.complete(PathResult.Status.TIMEOUT);
            }

            final long begin = System.nanoTime();
            final long budget = Math.max(0L, budgetNanos);
            int processed = 0;
            PathResult.Status terminal = null;

            while (!this.open.isEmpty())
            {
                final long spent = System.nanoTime() - begin;
                if (processed > 0 && spent >= budget)
                {
                    break;
                }

                if (processed > 0 && this.wallExpired())
                {
                    terminal = PathResult.Status.TIMEOUT;
                    break;
                }

                final Node current = this.open.poll();
                processed++;

                if (current == null)
                {
                    break;
                }

                if (this.best.get(current.pos) != current || !this.closed.add(current.pos))
                {
                    continue;
                }

                this.visited++;

                if (current.h < this.bestPartialH)
                {
                    this.bestPartialH = current.h;
                    this.bestPartial = current;
                }

                if (this.goal.isInGoal(current.pos))
                {
                    this.found = current;
                    terminal = PathResult.Status.SUCCESS;
                    break;
                }

                if (this.visited >= this.settings.maxNodes())
                {
                    terminal = PathResult.Status.MAX_NODES;
                    break;
                }

                if ((this.visited & (CHECK_INTERVAL - 1L)) == 0L)
                {
                    if (this.settings.cancelled())
                    {
                        terminal = PathResult.Status.CANCELLED;
                        break;
                    }

                    if ((this.activeNanos + System.nanoTime() - begin) / 1000000L
                            >= this.settings.timeoutMillis() || this.wallExpired())
                    {
                        terminal = PathResult.Status.TIMEOUT;
                        break;
                    }
                }

                this.expand(current);
            }

            this.activeNanos += System.nanoTime() - begin;

            if (terminal == null && this.open.isEmpty())
            {
                terminal = this.settings.cancelled() ? PathResult.Status.CANCELLED
                        : (this.activeNanos / 1000000L >= this.settings.timeoutMillis() || this.wallExpired()
                                ? PathResult.Status.TIMEOUT : PathResult.Status.NO_PATH);
            }
            if (terminal != null)
            {
                return this.complete(terminal);
            }
            return null;
        }

        private PathResult complete(PathResult.Status status)
        {
            final Node end;
            if (status == PathResult.Status.SUCCESS && this.found != null)
            {
                end = this.found;
            }
            else
            {
                PathResult.Status finalStatus = status;
                if (endCancelled(finalStatus))
                {
                    finalStatus = PathResult.Status.CANCELLED;
                }
                else if (this.activeNanos / 1000000L >= this.settings.timeoutMillis() || this.wallExpired())
                {
                    finalStatus = PathResult.Status.TIMEOUT;
                }
                this.finished = this.result(this.settings.allowPartial() ? this.bestPartial : null, finalStatus);
                return this.finished;
            }
            this.finished = this.result(end, status);
            return this.finished;
        }

        private boolean endCancelled(PathResult.Status status)
        {
            return this.settings.cancelled() || status == PathResult.Status.CANCELLED;
        }

        private void expand(Node current)
        {
            if (this.settings.allowWalk())
            {
                this.expandWalk(current);
            }

            if (this.canFly)
            {
                this.expandFlight(current);
            }
        }

        private void expandWalk(Node current)
        {
            final int x = current.pos.x();
            final int y = current.pos.y();
            final int z = current.pos.z();

            for (int i = 0; i < 4; i++)
            {
                final int dx = i == 0 ? 1 : (i == 1 ? -1 : 0);
                final int dz = i == 2 ? 1 : (i == 3 ? -1 : 0);
                this.walkFlat(current, x + dx, y, z + dz, PathAction.WALK, this.settings.walkCost());
                this.walkStepUp(current, x + dx, y, z + dz);
                this.walkDown(current, x + dx, y, z + dz);
            }

            if (this.settings.allowDiagonal())
            {
                for (int sx = -1; sx <= 1; sx += 2)
                {
                    for (int sz = -1; sz <= 1; sz += 2)
                    {
                        this.walkDiagonal(current, x + sx, y, z + sz, sx, sz);
                    }
                }
            }

            this.expandSwim(current);

            if (this.settings.allowGapJump())
            {
                this.expandGapJumps(current);
                if (this.settings.allowTechniqueGapJump())
                {
                    this.expandTechniqueGapJumps(current);
                }
            }
        }

        private void expandTechniqueGapJumps(Node current)
        {
            final int x = current.pos.x();
            final int y = current.pos.y();
            final int z = current.pos.z();
            if (!this.world.isPassable(x, y, z) || !this.world.isPassable(x, y + 1, z)
                    || !this.world.isPassable(x, y + 2, z))
            {
                return;
            }
            if (this.world.isLiquid(x, y, z) || this.world.isLiquid(x, y + 1, z))
            {
                return;
            }

            final int max = Math.min(8, this.settings.maxJumpDistance());
            final int down = Math.min(3, this.settings.maxFall());
            int offered = 0;

            for (int sx = -1; sx <= 1; sx++)
            {
                for (int sz = -1; sz <= 1; sz++)
                {
                    if (sx == 0 && sz == 0)
                    {
                        continue;
                    }
                    final boolean diagonal = sx != 0 && sz != 0;

                    for (int dy = -down; dy <= 1; dy++)
                    {
                        if (dy == 0 && !diagonal)
                        {

                            continue;
                        }
                        final int ty = y + dy;
                        for (int dist = 2; dist <= max; dist++)
                        {
                            if (offered >= 64)
                            {
                                return;
                            }
                            final int tx = x + sx * dist;
                            final int tz = z + sz * dist;
                            if (!this.world.isLoaded(tx >> 4, tz >> 4) || !this.loadedAndInBounds(tx, ty, tz))
                            {
                                break;
                            }
                            if (!this.world.isStandSurface(tx, ty - 1, tz)
                                    || this.world.isLiquid(tx, ty, tz)
                                    || !this.world.isPassable(tx, ty, tz)
                                    || !this.world.isPassable(tx, ty + 1, tz))
                            {
                                continue;
                            }

                            final int lo = Math.min(y, ty);
                            final int hi = Math.max(y + 2, ty + 2);
                            boolean blocked = false;
                            boolean gap = false;
                            for (int k = 1; k < dist; k++)
                            {
                                final int gx = x + sx * k;
                                final int gz = z + sz * k;
                                if (!this.world.isLoaded(gx >> 4, gz >> 4)
                                        || lo < this.world.minY() || hi + 1 >= this.world.maxY())
                                {
                                    blocked = true;
                                    break;
                                }
                                for (int gy = lo; gy <= hi; gy++)
                                {
                                    if (!this.world.isPassable(gx, gy, gz))
                                    {
                                        blocked = true;
                                        break;
                                    }
                                }
                                if (blocked)
                                {
                                    break;
                                }

                                if (diagonal && !this.world.isPassable(gx, y, z + sz * k)
                                        && !this.world.isPassable(x + sx * k, y, gz))
                                {
                                    blocked = true;
                                    break;
                                }
                                if (!this.world.isStandSurface(gx, y - 1, gz)
                                        && !this.world.isStandSurface(gx, ty - 1, gz))
                                {
                                    gap = true;
                                }
                            }
                            if (blocked || !gap)
                            {
                                if (blocked)
                                {
                                    break;
                                }
                                continue;
                            }

                            if (dy > 0)
                            {
                                final int bx = tx - sx;
                                final int bz = tz - sz;
                                boolean wall = false;
                                for (int by = y + 1; by <= ty; by++)
                                {
                                    if (!this.world.isPassable(bx, by, bz))
                                    {
                                        wall = true;
                                        break;
                                    }
                                }
                                if (wall)
                                {
                                    break;
                                }
                            }

                            final double cost = this.settings.jumpCost()
                                    + this.settings.walkCost() * PathCosts.DIAGONAL_MULTIPLIER * (dist - 1)
                                    + Math.abs(dy) * this.settings.walkCost() * 0.6D
                                    + (diagonal ? this.settings.walkCost() * 0.3D : 0.0D);
                            this.offer(current, new PathPos(tx, ty, tz), PathAction.JUMP, cost,
                                    Collections.<PathPos>emptyList());
                            offered++;

                            break;
                        }
                    }
                }
            }
        }

        private void expandSwim(Node current)
        {
            final int x = current.pos.x();
            final int y = current.pos.y();
            final int z = current.pos.z();
            final boolean sourceLiquid = this.world.isLiquid(x, y, z) || this.world.isLiquid(x, y + 1, z);

            for (int sx = -1; sx <= 1; sx++)
            {
                for (int sz = -1; sz <= 1; sz++)
                {
                    if (sx == 0 && sz == 0)
                    {
                        continue;
                    }
                    final boolean diagonal = sx != 0 && sz != 0;
                    if (diagonal && !this.settings.allowDiagonal())
                    {
                        continue;
                    }

                    final int minDy = sourceLiquid || !this.settings.allowFall()
                            ? -1 : -Math.max(1, this.settings.maxFall());
                    final int maxDy = sourceLiquid ? 1 : 0;
                    for (int dy = minDy; dy <= maxDy; dy++)
                    {
                        final int tx = x + sx;
                        final int ty = y + dy;
                        final int tz = z + sz;
                        if (!this.loadedAndInBounds(tx, ty, tz) || !this.loadedAndInBounds(tx, ty + 1, tz))
                        {
                            continue;
                        }
                        if (!this.world.isLiquid(tx, ty, tz) || !this.world.isPassable(tx, ty, tz)
                                || !this.world.isPassable(tx, ty + 1, tz))
                        {
                            continue;
                        }
                        if (dy == 0 && this.world.isStandSurface(tx, ty - 1, tz))
                        {

                            continue;
                        }
                        if (dy < -1)
                        {

                            if (this.world.isLiquid(tx, ty + 1, tz))
                            {
                                continue;
                            }

                            boolean clear = true;
                            for (int cy = ty + 2; cy <= y + 1; cy++)
                            {
                                if (!this.world.isPassable(tx, cy, tz))
                                {
                                    clear = false;
                                    break;
                                }
                            }
                            if (!clear)
                            {
                                continue;
                            }
                        }
                        if (diagonal)
                        {

                            final int sideY = dy < -1 ? y : ty;
                            final int sideHead = sideY + 1;
                            if (!this.world.isPassable(tx, sideY, z) && !this.world.isPassable(x, sideY, tz))
                            {
                                continue;
                            }
                            if (!this.world.isPassable(tx, sideHead, z)
                                    && !this.world.isPassable(x, sideHead, tz))
                            {
                                continue;
                            }
                        }

                        double cost = this.settings.walkCost() * (diagonal ? PathCosts.DIAGONAL_MULTIPLIER : 1.0D);
                        if (dy < -1)
                        {
                            cost += this.settings.fallCost() * (-dy);
                        }
                        else if (dy != 0)
                        {
                            cost += this.settings.walkCost() * 0.6D;
                        }
                        cost += this.waterExtra(tx, ty, tz);
                        this.offer(current, new PathPos(tx, ty, tz),
                                dy < -1 ? PathAction.FALL : PathAction.WALK, cost,
                                Collections.<PathPos>emptyList());
                    }
                }
            }
        }

        private void expandGapJumps(Node current)
        {
            final int x = current.pos.x();
            final int y = current.pos.y();
            final int z = current.pos.z();
            if (!this.world.isPassable(x, y, z) || !this.world.isPassable(x, y + 1, z))
            {
                return;
            }
            if (this.world.isLiquid(x, y, z) || this.world.isLiquid(x, y + 1, z))
            {

                return;
            }

            final int max = Math.min(8, this.settings.maxJumpDistance());
            for (int i = 0; i < 4; i++)
            {
                final int dx = i == 0 ? 1 : (i == 1 ? -1 : 0);
                final int dz = i == 2 ? 1 : (i == 3 ? -1 : 0);

                final int ax = x + dx;
                final int az = z + dz;
                if (!this.world.isLoaded(ax >> 4, az >> 4) || !this.loadedAndInBounds(ax, y, az)
                        || this.world.isStandSurface(ax, y - 1, az))
                {
                    continue;
                }
                for (int dist = 2; dist <= max; dist++)
                {
                    final int tx = x + dx * dist;
                    final int tz = z + dz * dist;
                    if (!this.world.isLoaded(tx >> 4, tz >> 4))
                    {
                        break;
                    }
                    if (!this.loadedAndInBounds(tx, y, tz))
                    {
                        break;
                    }
                    if (!this.world.isStandSurface(tx, y - 1, tz))
                    {
                        continue;
                    }
                    if (this.world.isLiquid(tx, y, tz))
                    {

                        continue;
                    }
                    if (!this.world.isPassable(tx, y, tz) || !this.world.isPassable(tx, y + 1, tz))
                    {
                        break;
                    }

                    boolean gap = false;
                    boolean blocked = false;
                    for (int k = 1; k < dist; k++)
                    {
                        final int gx = x + dx * k;
                        final int gz = z + dz * k;
                        if (!this.world.isLoaded(gx >> 4, gz >> 4)
                                || !this.world.isPassable(gx, y, gz)
                                || !this.world.isPassable(gx, y + 1, gz))
                        {
                            blocked = true;
                            break;
                        }
                        if (!this.world.isStandSurface(gx, y - 1, gz))
                        {
                            gap = true;
                        }
                    }
                    if (blocked)
                    {
                        break;
                    }
                    if (!gap)
                    {
                        continue;
                    }

                    final double cost = this.settings.jumpCost() + this.settings.walkCost() * (dist - 1)
                            + this.waterExtra(tx, y, tz);
                    this.offer(current, new PathPos(tx, y, tz), PathAction.JUMP, cost,
                            Collections.<PathPos>emptyList());

                    break;
                }
            }
        }

        private void walkFlat(Node current, int x, int y, int z, PathAction action, double baseCost)
        {
            if (!this.loadedAndInBounds(x, y, z) || !this.world.isStandSurface(x, y - 1, z))
            {
                return;
            }

            final List<PathPos> mined = new ArrayList<PathPos>(2);
            final double mine = this.clearanceCost(x, z, y, y + 1, mined);

            if (mine >= INF)
            {
                return;
            }

            final double cost = baseCost + mine + this.waterExtra(x, y, z);
            this.offer(current, new PathPos(x, y, z), action, cost, mined);
        }

        private void walkStepUp(Node current, int x, int y, int z)
        {
            if (!this.settings.allowStepUp() || !this.loadedAndInBounds(x, y + 1, z)
                    || !this.world.isStandSurface(x, y, z))
            {
                return;
            }

            final List<PathPos> mined = new ArrayList<PathPos>(3);
            final double mine = this.clearanceCost(x, z, y + 1, y + 2, mined);

            if (mine >= INF)
            {
                return;
            }

            final double cost = this.settings.walkCost() + this.settings.jumpCost() + mine
                    + this.waterExtra(x, y + 1, z);
            this.offer(current, new PathPos(x, y + 1, z), PathAction.STEP_UP, cost, mined);
        }

        private void walkDown(Node current, int x, int y, int z)
        {
            if (!this.settings.allowFall())
            {
                return;
            }

            for (int drop = 1; drop <= this.settings.maxFall(); drop++)
            {
                final int ty = y - drop;

                if (!this.loadedAndInBounds(x, ty, z) || !this.world.isStandSurface(x, ty - 1, z))
                {
                    continue;
                }

                final List<PathPos> mined = new ArrayList<PathPos>(drop + 1);

                final double mine = this.clearanceCost(x, z, ty, y, mined);

                if (mine >= INF)
                {
                    continue;
                }

                final double cost = this.settings.walkCost() + this.settings.fallCost() * drop + mine
                        + this.waterExtra(x, ty, z);
                final PathAction action = drop == 1 ? PathAction.DESCEND : PathAction.FALL;
                this.offer(current, new PathPos(x, ty, z), action, cost, mined);
            }
        }

        private void walkDiagonal(Node current, int x, int y, int z, int sx, int sz)
        {
            if (!this.loadedAndInBounds(x, y, z) || !this.world.isStandSurface(x, y - 1, z))
            {
                return;
            }

            final List<PathPos> mined = new ArrayList<PathPos>(4);
            final double targetMine = this.clearanceCost(x, z, y, y + 1, mined);

            if (targetMine >= INF)
            {
                return;
            }

            final double sideA = this.clearanceCost(x, current.pos.z(), y, y + 1, mined);
            final double sideB = this.clearanceCost(current.pos.x(), z, y, y + 1, mined);

            if (sideA >= INF || sideB >= INF)
            {
                return;
            }

            final double cost = this.settings.walkCost() * PathCosts.DIAGONAL_MULTIPLIER
                    + targetMine + sideA + sideB + this.waterExtra(x, y, z);
            this.offer(current, new PathPos(x, y, z), PathAction.WALK, cost, mined);
        }

        private void expandFlight(Node current)
        {
            for (int dx = -1; dx <= 1; dx++)
            {
                for (int dy = -1; dy <= 1; dy++)
                {
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        if (dx == 0 && dy == 0 && dz == 0)
                        {
                            continue;
                        }

                        final int x = current.pos.x() + dx;
                        final int y = current.pos.y() + dy;
                        final int z = current.pos.z() + dz;

                        if (!this.loadedAndInBounds(x, y, z))
                        {
                            continue;
                        }

                        final List<PathPos> mined = new ArrayList<PathPos>(8);
                        double mine = this.clearanceCost(x, z, y, y + 1, mined);

                        if (mine >= INF)
                        {
                            continue;
                        }

                        boolean blocked = false;

                        for (int mask = 1; mask < 7 && !blocked; mask++)
                        {
                            final int ix = current.pos.x() + (((mask & 1) != 0) ? dx : 0);
                            final int iy = current.pos.y() + (((mask & 2) != 0) ? dy : 0);
                            final int iz = current.pos.z() + (((mask & 4) != 0) ? dz : 0);

                            if (ix == x && iy == y && iz == z)
                            {
                                continue;
                            }

                            final double extra = this.clearanceCost(ix, iz, iy, iy + 1, mined);

                            if (extra >= INF)
                            {
                                blocked = true;
                                break;
                            }

                            mine += extra;
                        }

                        if (blocked)
                        {
                            continue;
                        }

                        final double distance = Math.sqrt((double) (dx * dx + dy * dy + dz * dz));
                        final double cost = distance * this.settings.flyCost() + mine + this.waterExtra(x, y, z);
                        this.offer(current, new PathPos(x, y, z), PathAction.FLY, cost, mined);
                    }
                }
            }
        }

        private boolean loadedAndInBounds(int x, int y, int z)
        {
            return y >= this.world.minY() && y + 1 < this.world.maxY()
                    && this.world.isLoaded(x >> 4, z >> 4);
        }

        private double waterExtra(int x, int y, int z)
        {
            return this.world.isLiquid(x, y, z) || this.world.isLiquid(x, y + 1, z)
                    ? this.settings.waterExtraCost() : 0.0D;
        }

        private double clearanceCost(int x, int z, int y0, int y1, List<PathPos> mined)
        {
            if (y0 > y1)
            {
                return 0.0D;
            }

            if (!this.world.isLoaded(x >> 4, z >> 4))
            {
                return INF;
            }

            double cost = 0.0D;

            for (int y = y0; y <= y1; y++)
            {
                final boolean passable;

                try
                {
                    passable = this.world.isPassable(x, y, z);
                }
                catch (Throwable ignored)
                {
                    return INF;
                }

                if (passable)
                {
                    continue;
                }

                if (!this.settings.allowMining() || !this.world.canMine(x, y, z))
                {
                    return INF;
                }

                final PathPos pos = new PathPos(x, y, z);

                if (mined.contains(pos))
                {
                    continue;
                }

                final double blockCost = this.world.miningCost(x, y, z);

                if (!(blockCost > 0.0D) || Double.isNaN(blockCost) || Double.isInfinite(blockCost))
                {
                    return INF;
                }

                mined.add(pos);
                cost += this.settings.miningWeight() * blockCost;
            }

            return cost;
        }

        private void offer(Node current, PathPos target, PathAction action, double stepCost, List<PathPos> mined)
        {
            if (target.equals(current.pos) || this.closed.contains(target))
            {
                return;
            }

            final double nextG = current.g + stepCost;
            final Node known = this.best.get(target);

            if (known != null && known.g <= nextG)
            {
                return;
            }

            final double h = this.safeHeuristic(target);
            final Node node = new Node(target, nextG, h, nextG + h * this.heuristicScale,
                    current, action, new ArrayList<PathPos>(mined));
            this.best.put(target, node);
            this.open.add(node);
        }

        private double safeHeuristic(PathPos pos)
        {
            final double value = this.goal.heuristic(pos);
            return value < 0.0D || Double.isNaN(value) ? 0.0D : value;
        }

        private boolean wallExpired()
        {

            return this.wallBudgetNanos > 0L && this.activeNanos >= this.wallBudgetNanos;
        }

        private long elapsedMillis()
        {
            return this.activeNanos / 1000000L;
        }

        private PathResult result(Node end, PathResult.Status status)
        {
            final List<PathStep> steps = new ArrayList<PathStep>();

            if (end != null)
            {
                Node node = end;

                while (node != null)
                {
                    final double stepCost = node.parent == null ? 0.0D : node.g - node.parent.g;
                    steps.add(new PathStep(node.pos, node.action, stepCost, node.g, node.mined));
                    node = node.parent;
                }

                Collections.reverse(steps);
            }

            final double cost = end == null ? 0.0D : end.g;
            return new PathResult(status, steps, cost, this.visited, this.elapsedMillis());
        }
    }
}
