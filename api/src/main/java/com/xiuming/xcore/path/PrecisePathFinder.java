package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class PrecisePathFinder
{
    private static final double POS_QUANT = 16.0D;
    private static final double VEL_QUANT = 20.0D;

    private PrecisePathFinder()
    {
    }

    public static PrecisePathResult find(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
    {
        if (sim == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("sim/goal/settings 不能为 null");
        }

        final Search search = new Search(sim, goal, settings);
        search.start();
        PrecisePathResult result;
        while ((result = search.step(Long.MAX_VALUE)) == null)
        {

        }
        return result;
    }

    static final class Search
    {
        private final MoveSimulation sim;
        private final PreciseGoal goal;
        private final PrecisePathSettings settings;
        private final PriorityQueue<Node> open;
        private final Map<Key, Double> best = new HashMap<Key, Double>();
        private final Set<Key> closed = new HashSet<Key>();
        private final double speed;
        private final double weight;
        private final long timeoutNanos;
        private final long wallBudgetNanos;
        private final double maxFall;
        private MoveState start;
        private Node found;
        private Node bestPartial;
        private double bestPartialH;
        private int expanded;
        private long activeNanos;
        private long order = 1L;
        private boolean depthLimited;
        private boolean started;
        private PrecisePathResult finished;

        Search(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
        {
            this.sim = sim;
            this.goal = goal;
            this.settings = settings;
            this.speed = settings.speedPerTick();
            this.weight = settings.heuristicWeight();
            this.timeoutNanos = settings.timeoutMillis() * 1000000L;
            this.wallBudgetNanos = settings.wallTimeoutMillis() * 1000000L;
            this.maxFall = settings.maxFall();
            this.open = new PriorityQueue<Node>(new Comparator<Node>()
            {
                @Override
                public int compare(Node a, Node b)
                {
                    int c = Double.compare(a.f, b.f);
                    if (c != 0)
                    {
                        return c;
                    }
                    c = Double.compare(a.h, b.h);
                    if (c != 0)
                    {
                        return c;
                    }
                    return a.order < b.order ? -1 : (a.order > b.order ? 1 : 0);
                }
            });
        }

        void start()
        {
            if (this.started)
            {
                throw new IllegalStateException("precise search already started");
            }
            this.start = this.sim.initialState();
            final Key startKey = Key.of(this.start);
            final double h0 = Math.max(0.0D, this.goal.heuristic(this.start)) / this.speed;
            final Node root = new Node(this.start, null, null, 0, 0.0D, h0, h0 * this.weight, 0L);
            this.open.add(root);
            this.best.put(startKey, Double.valueOf(0.0D));
            this.bestPartial = root;
            this.bestPartialH = h0;
            this.started = true;
        }

        PrecisePathResult step(long budgetNanos)
        {
            if (!this.started)
            {
                throw new IllegalStateException("precise search not started");
            }
            if (this.finished != null)
            {
                return this.finished;
            }
            if (this.settings.cancelWhen().getAsBoolean())
            {
                return this.complete(PrecisePathResult.Status.CANCELLED);
            }
            if (this.activeNanos >= this.timeoutNanos || this.wallExpired())
            {
                return this.complete(PrecisePathResult.Status.TIMEOUT);
            }

            final long begin = System.nanoTime();
            final long budget = Math.max(0L, budgetNanos);
            int processed = 0;
            PrecisePathResult.Status terminal = null;

            while (!this.open.isEmpty())
            {
                final long spent = System.nanoTime() - begin;
                if (processed > 0 && spent >= budget)
                {
                    break;
                }
                if (processed > 0 && this.wallExpired())
                {
                    terminal = PrecisePathResult.Status.TIMEOUT;
                    break;
                }
                if ((this.expanded & 15) == 0)
                {
                    if (this.settings.cancelWhen().getAsBoolean())
                    {
                        terminal = PrecisePathResult.Status.CANCELLED;
                        break;
                    }
                    if (this.activeNanos + spent >= this.timeoutNanos || this.wallExpired())
                    {
                        terminal = PrecisePathResult.Status.TIMEOUT;
                        break;
                    }
                }

                final Node current = this.open.poll();
                processed++;
                if (current == null)
                {
                    break;
                }

                final Key currentKey = Key.of(current.state);
                if (this.closed.contains(currentKey))
                {
                    continue;
                }
                this.closed.add(currentKey);
                this.expanded++;

                if (current.h < this.bestPartialH)
                {
                    this.bestPartialH = current.h;
                    this.bestPartial = current;
                }

                if (this.goal.reached(current.state)
                        && FallSafety.isSafeLanding(current.state, this.settings.maxFall()))
                {
                    this.found = current;
                    terminal = PrecisePathResult.Status.SUCCESS;
                    break;
                }

                if (this.expanded >= this.settings.maxNodes())
                {
                    terminal = PrecisePathResult.Status.MAX_NODES;
                    break;
                }

                if (current.depth >= this.settings.maxTicks())
                {
                    this.depthLimited = true;
                    continue;
                }

                final float baseYaw = baseYaw(this.goal, current.state);
                final List<MoveInput> actions = new ArrayList<MoveInput>(32);
                addActions(actions, current.state, baseYaw, this.settings);
                final Set<Key> childKeys = new HashSet<Key>();
                for (int i = 0; i < actions.size(); i++)
                {
                    final MoveInput input = actions.get(i);
                    final MoveState child;
                    try
                    {
                        child = this.sim.step(current.state, input);
                    }
                    catch (RuntimeException ex)
                    {
                        continue;
                    }
                    if (child == null || !this.sim.isLoaded(child) || !FallSafety.isSafeStep(child, this.maxFall))
                    {
                        continue;
                    }

                    final Key key = Key.of(child);
                    if (this.closed.contains(key) || !childKeys.add(key))
                    {
                        continue;
                    }

                    final double g = current.g + 1.0D;
                    final Double prev = this.best.get(key);
                    if (prev != null && prev.doubleValue() <= g)
                    {
                        continue;
                    }

                    final double h = Math.max(0.0D, this.goal.heuristic(child)) / this.speed;
                    this.best.put(key, Double.valueOf(g));
                    this.open.add(new Node(child, current, input, current.depth + 1, g, h, g + h * this.weight, this.order++));
                }
            }

            this.activeNanos += System.nanoTime() - begin;

            if (terminal == null)
            {
                if (!this.open.isEmpty())
                {
                    return null;
                }
                terminal = PrecisePathResult.Status.NO_PATH;
            }
            if (terminal == PrecisePathResult.Status.NO_PATH && this.depthLimited)
            {
                terminal = PrecisePathResult.Status.MAX_TICKS;
            }
            if (terminal != PrecisePathResult.Status.SUCCESS
                    && terminal != PrecisePathResult.Status.CANCELLED
                    && (this.activeNanos >= this.timeoutNanos || this.wallExpired()))
            {
                terminal = PrecisePathResult.Status.TIMEOUT;
            }
            if (this.settings.cancelWhen().getAsBoolean())
            {
                terminal = PrecisePathResult.Status.CANCELLED;
            }
            return this.complete(terminal);
        }

        private boolean wallExpired()
        {
            return this.wallBudgetNanos > 0L && this.activeNanos >= this.wallBudgetNanos;
        }

        private PrecisePathResult complete(PrecisePathResult.Status status)
        {
            final Node target = status == PrecisePathResult.Status.SUCCESS && this.found != null
                    ? this.found : this.bestPartial;
            final List<PreciseStep> steps = reconstruct(target);
            final MoveState finalState = steps.isEmpty() ? this.start : steps.get(steps.size() - 1).stateAfter();
            this.finished = new PrecisePathResult(status, steps, steps.isEmpty() ? 0.0D : (double) steps.size(),
                    this.expanded, this.activeNanos / 1000000L, this.start, finalState);
            return this.finished;
        }
    }

    private static List<PreciseStep> reconstruct(Node node)
    {
        final List<PreciseStep> reversed = new ArrayList<PreciseStep>();
        Node current = node;
        while (current != null && current.parent != null)
        {
            reversed.add(new PreciseStep(current.input, current.state, current.depth));
            current = current.parent;
        }
        final List<PreciseStep> steps = new ArrayList<PreciseStep>(reversed.size());
        for (int i = reversed.size() - 1; i >= 0; i--)
        {
            final PreciseStep s = reversed.get(i);
            steps.add(new PreciseStep(s.input(), s.stateAfter(), steps.size() + 1));
        }
        return steps;
    }

    private static float baseYaw(PreciseGoal goal, MoveState state)
    {
        final double[] aim = goal.aimPoint(state);
        if (aim == null)
        {
            return state.yaw();
        }

        final double dx = aim[0] - state.x();
        final double dz = aim[2] - state.z();
        if (dx * dx + dz * dz < 1.0E-6D)
        {
            return state.yaw();
        }
        return AngleUtil.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)));
    }

    private static void addActions(List<MoveInput> out, MoveState s, float baseYaw, PrecisePathSettings st)
    {
        final float[] offs = st.yawOffsets();
        final boolean fluid = s.inWater() || s.inLava();
        final boolean ground = s.onGround() && !fluid;

        if (ground)
        {
            for (int i = 0; i < offs.length; i++)
            {
                final float yaw = normalizeYaw(baseYaw + offs[i]);
                out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, false));
                if (st.allowSprint())
                {
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, true));
                }
            }

            if (st.allowJump())
            {
                final float[] jumpOffs = st.jumpYawOffsets();
                for (int i = 0; i < jumpOffs.length; i++)
                {
                    final float yaw = normalizeYaw(baseYaw + jumpOffs[i]);
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, false));
                    if (st.allowSprint())
                    {
                        out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, true));
                    }
                }
            }

            if (st.allowStrafe())
            {
                for (int i = 0; i < offs.length; i++)
                {
                    final float yaw = normalizeYaw(baseYaw + offs[i]);
                    out.add(new MoveInput(yaw, 0.0F, 0.0F, 1.0F, false, false, false));
                    out.add(new MoveInput(yaw, 0.0F, 0.0F, -1.0F, false, false, false));
                    if (st.allowSprint())
                    {
                        out.add(new MoveInput(yaw, 0.0F, 0.0F, 1.0F, false, false, true));
                        out.add(new MoveInput(yaw, 0.0F, 0.0F, -1.0F, false, false, true));
                    }
                }
            }

            if (st.accelerate())
            {

                out.add(new MoveInput(normalizeYaw(baseYaw - 45.0F), 0.0F, 1.0F, -1.0F, false, false,
                        st.allowSprint()));
                out.add(new MoveInput(normalizeYaw(baseYaw + 45.0F), 0.0F, 1.0F, 1.0F, false, false,
                        st.allowSprint()));
            }

            if (st.allowSneak())
            {
                final float[] sneakOffs = new float[] {0.0F, 45.0F, -45.0F};
                for (int i = 0; i < sneakOffs.length; i++)
                {
                    out.add(new MoveInput(normalizeYaw(baseYaw + sneakOffs[i]), 0.0F, 1.0F, 0.0F, false, true, false));
                }
            }

            out.add(new MoveInput(s.yaw(), 0.0F, 0.0F, 0.0F, false, false, false));
        }
        else
        {
            for (int i = 0; i < offs.length; i++)
            {
                final float yaw = normalizeYaw(baseYaw + offs[i]);
                out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, false, s.sprinting()));
                if (st.allowJump() && (fluid || s.onClimbable()))
                {
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, true, false, s.sprinting()));
                }
                if (st.allowSneak() && fluid)
                {
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, 0.0F, false, true, false));
                }
                if (st.allowStrafe())
                {
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, 1.0F, false, false, st.allowSprint() || s.sprinting()));
                    out.add(new MoveInput(yaw, 0.0F, 1.0F, -1.0F, false, false, st.allowSprint() || s.sprinting()));
                }
            }

            if (st.accelerate())
            {
                final boolean spr = s.sprinting();
                out.add(new MoveInput(normalizeYaw(baseYaw - 45.0F), 0.0F, 1.0F, -1.0F, false, false, spr));
                out.add(new MoveInput(normalizeYaw(baseYaw + 45.0F), 0.0F, 1.0F, 1.0F, false, false, spr));
            }

            if (st.allowJump() && s.onClimbable())
            {
                final float[] jumpOffs = st.jumpYawOffsets();
                for (int i = 0; i < jumpOffs.length; i++)
                {
                    out.add(new MoveInput(normalizeYaw(baseYaw + jumpOffs[i]), 0.0F, 1.0F, 0.0F, true, false, s.sprinting()));
                }
            }

            out.add(new MoveInput(s.yaw(), 0.0F, 0.0F, 0.0F, false, false, s.sprinting()));
        }
    }

    private static float normalizeYaw(float yaw)
    {
        return AngleUtil.wrapDegrees(yaw);
    }

    private static final class Node
    {
        final MoveState state;
        final Node parent;
        final MoveInput input;
        final int depth;
        final double g;
        final double h;
        final double f;
        final long order;

        Node(MoveState state, Node parent, MoveInput input, int depth, double g, double h, double f, long order)
        {
            this.state = state;
            this.parent = parent;
            this.input = input;
            this.depth = depth;
            this.g = g;
            this.h = h;
            this.f = f;
            this.order = order;
        }
    }

    private static final class Key
    {
        final int qx;
        final int qy;
        final int qz;
        final int qvx;
        final int qvy;
        final int qvz;
        final int qyaw;
        final int flags;

        Key(int qx, int qy, int qz, int qvx, int qvy, int qvz, int qyaw, int flags)
        {
            this.qx = qx;
            this.qy = qy;
            this.qz = qz;
            this.qvx = qvx;
            this.qvy = qvy;
            this.qvz = qvz;
            this.qyaw = qyaw;
            this.flags = flags;
        }

        static Key of(MoveState s)
        {
            int flags = 0;
            if (s.onGround()) flags |= 1;
            if (s.sprinting()) flags |= 2;
            if (s.crouching()) flags |= 4;
            if (s.swimming()) flags |= 8;
            if (s.shiftDown()) flags |= 16;
            if (s.inWater()) flags |= 32;
            if (s.inLava()) flags |= 64;
            if (s.horizontalCollision()) flags |= 128;
            if (s.horizontalCollisionMinor()) flags |= 256;
            if (s.stuckX() != 0.0D || s.stuckY() != 0.0D || s.stuckZ() != 0.0D) flags |= 512;
            if (s.noJumpDelay() > 0) flags |= 1024;

            final int qyaw = (int) Math.floor((AngleUtil.wrapDegrees(s.yaw()) + 180.0F) / 8.0F);
            return new Key(
                    (int) Math.round(s.x() * POS_QUANT),
                    (int) Math.round(s.y() * POS_QUANT),
                    (int) Math.round(s.z() * POS_QUANT),
                    (int) Math.round(s.vx() * VEL_QUANT),
                    (int) Math.round(s.vy() * VEL_QUANT),
                    (int) Math.round(s.vz() * VEL_QUANT),
                    qyaw,
                    flags);
        }

        @Override
        public boolean equals(Object other)
        {
            if (this == other)
            {
                return true;
            }
            if (!(other instanceof Key))
            {
                return false;
            }
            final Key k = (Key) other;
            return this.qx == k.qx && this.qy == k.qy && this.qz == k.qz
                    && this.qvx == k.qvx && this.qvy == k.qvy && this.qvz == k.qvz
                    && this.qyaw == k.qyaw && this.flags == k.flags;
        }

        @Override
        public int hashCode()
        {
            int h = this.qx;
            h = 31 * h + this.qy;
            h = 31 * h + this.qz;
            h = 31 * h + this.qvx;
            h = 31 * h + this.qvy;
            h = 31 * h + this.qvz;
            h = 31 * h + this.qyaw;
            h = 31 * h + this.flags;
            return h;
        }
    }
}
