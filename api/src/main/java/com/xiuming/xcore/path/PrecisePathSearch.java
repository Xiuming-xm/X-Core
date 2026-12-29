package com.xiuming.xcore.path;

import java.util.function.BooleanSupplier;

public final class PrecisePathSearch
{
    private final PrecisePathFinder.Search search;
    private final BooleanSupplier cancelWhen;
    private boolean running;
    private PrecisePathResult result;

    private PrecisePathSearch(PrecisePathFinder.Search search, BooleanSupplier cancelWhen)
    {
        this.search = search;
        this.cancelWhen = cancelWhen;
        this.running = true;
    }

    public static PrecisePathSearch start(MoveSimulation sim, PreciseGoal goal, PrecisePathSettings settings)
    {
        if (sim == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("sim/goal/settings 不能为 null");
        }
        final PrecisePathFinder.Search search = new PrecisePathFinder.Search(sim, goal, settings);
        search.start();
        return new PrecisePathSearch(search, settings.cancelWhen());
    }

    public boolean running()
    {
        return this.running;
    }

    public PrecisePathResult step(long budgetNanos)
    {
        if (this.running)
        {
            if (this.cancelWhen != null && this.cancelWhen.getAsBoolean())
            {
                this.result = this.search.step(0L);
            }
            else
            {
                this.result = this.search.step(budgetNanos);
            }
            if (this.result != null)
            {
                this.running = false;
            }
        }
        return this.result;
    }

    public PrecisePathResult finish()
    {
        PrecisePathResult result = this.result;
        while (result == null)
        {
            result = this.step(Long.MAX_VALUE);
        }
        return result;
    }

    public PrecisePathResult result()
    {
        return this.result;
    }

}
