package com.xiuming.xcore.path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GoalComposite implements PathGoal
{
    private final List<PathGoal> goals;

    public GoalComposite(PathGoal... goals)
    {
        final List<PathGoal> list = new ArrayList<PathGoal>();

        if (goals != null)
        {
            for (final PathGoal goal : goals)
            {
                if (goal != null)
                {
                    list.add(goal);
                }
            }
        }

        if (list.isEmpty())
        {
            throw new IllegalArgumentException("GoalComposite 至少需要一个目标");
        }

        this.goals = Collections.unmodifiableList(list);
    }

    @Override
    public boolean isInGoal(PathPos pos)
    {
        for (final PathGoal goal : this.goals)
        {
            if (goal.isInGoal(pos))
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public double heuristic(PathPos pos)
    {
        double best = Double.POSITIVE_INFINITY;

        for (final PathGoal goal : this.goals)
        {
            best = Math.min(best, goal.heuristic(pos));
        }

        return best;
    }
}
