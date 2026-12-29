package com.xiuming.xcore.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class KeyChordCapture
{
    private final List<Integer> pressed = new ArrayList<Integer>();
    private int[] candidate = new int[0];
    private final Set<Integer> suppressed = new java.util.HashSet<Integer>();
    private boolean finished;

    public void clear()
    {
        this.pressed.clear();
        this.suppressed.clear();
        this.candidate = new int[0];
        this.finished = false;
    }

    public void ignoreHeld(Set<Integer> keys)
    {
        if (this.finished || keys == null)
        {
            return;
        }

        for (Integer key : keys)
        {
            if (key != null && !this.pressed.contains(key))
            {
                this.suppressed.add(key);
            }
        }
    }

    public boolean press(int keyCode)
    {
        if (this.finished || keyCode == 0 || keyCode == -1)
        {
            return false;
        }

        final Integer boxed = Integer.valueOf(keyCode);

        if (this.suppressed.contains(boxed))
        {
            return false;
        }

        if (this.pressed.contains(boxed))
        {
            return false;
        }

        this.pressed.add(boxed);
        this.candidate = toArray(this.pressed);
        return true;
    }

    public boolean release(int keyCode)
    {
        if (this.finished)
        {
            return false;
        }

        final Integer boxed = Integer.valueOf(keyCode);

        if (this.suppressed.remove(boxed))
        {
            return false;
        }

        if (!this.pressed.contains(boxed))
        {
            return false;
        }

        this.finished = true;
        return true;
    }

    public boolean isFinished()
    {
        return this.finished;
    }

    public int[] candidate()
    {
        return this.candidate.clone();
    }

    public boolean hasCandidate()
    {
        return this.candidate.length > 0;
    }

    private static int[] toArray(List<Integer> values)
    {
        final int[] out = new int[values.size()];

        for (int i = 0; i < out.length; i++)
        {
            out[i] = values.get(i).intValue();
        }

        return out;
    }
}
