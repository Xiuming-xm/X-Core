package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.List;

public final class SpecialParkourFinder
{
    private SpecialParkourFinder()
    {
    }

    public static PrecisePathSettings defaultSettings()
    {
        return PrecisePathSettings.builder()
                .maxNodes(30000)
                .maxTicks(80)
                .timeoutMillis(5000L)
                .heuristicWeight(1.8D)
                .speedPerTick(0.45D)
                .allowSprint(true)
                .allowJump(true)
                .allowSneak(true)
                .allowStrafe(false)
                .accelerate(true)

                .yawOffsets(0.0F, 30.0F, -30.0F)
                .jumpYawOffsets(0.0F)
                .build();
    }

    public static PrecisePathResult find(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
    {
        if (sim == null || goal == null)
        {
            throw new IllegalArgumentException("sim/goal 不能为 null");
        }
        final PrecisePathSettings effective = settings == null ? defaultSettings() : settings;

        final long started = System.nanoTime();
        final long rotationBudgetNanos = Math.min(effective.timeoutMillis(), 2000L) * 1000000L;
        final JumpCandidateSolver.Solution rotation = RotationJumpSolver.solve(sim, goal,
                System.nanoTime() + rotationBudgetNanos, Math.max(1, effective.maxTicks()), effective.allowSprint());
        if (rotation != null)
        {
            final MoveState startState = sim.initialState();
            MoveState state = startState;
            final List<PreciseStep> steps = new ArrayList<PreciseStep>(rotation.inputs().size());
            int tick = 1;
            for (final MoveInput input : rotation.inputs())
            {
                state = sim.step(state, input);
                steps.add(new PreciseStep(input, state, tick++));
            }
            if (goal.reached(state))
            {
                return new PrecisePathResult(PrecisePathResult.Status.SUCCESS, steps, steps.size(),
                        Math.max(1, steps.size()), (System.nanoTime() - started) / 1000000L, startState, state);
            }
        }
        return PrecisePathFinder.find(sim, goal, effective);
    }
}
