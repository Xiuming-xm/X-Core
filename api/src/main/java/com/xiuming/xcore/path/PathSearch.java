package com.xiuming.xcore.path;

public final class PathSearch
{
    private final PathFinder.Search search;
    private PathResult result;

    private PathSearch(PathFinder.Search search)
    {
        this.search = search;
    }

    public static PathSearch start(PathWorld world, PathPos start, PathGoal goal, PathSettings settings)
    {
        if (world == null || start == null || goal == null || settings == null)
        {
            throw new IllegalArgumentException("world/start/goal/settings 不能为 null");
        }
        final PathFinder.Search search = new PathFinder.Search(world, goal, settings);
        search.start(start);
        return new PathSearch(search);
    }

    public boolean running()
    {
        return this.result == null;
    }

    public PathResult step(long budgetNanos)
    {
        if (this.result == null)
        {
            this.result = this.search.step(budgetNanos);
        }
        return this.result;
    }

    public PathResult finish()
    {
        PathResult result = this.result;
        while (result == null)
        {
            result = this.step(Long.MAX_VALUE);
        }
        return result;
    }

    public PathResult result()
    {
        return this.result;
    }
}
