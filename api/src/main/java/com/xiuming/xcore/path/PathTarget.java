package com.xiuming.xcore.path;

@FunctionalInterface
public interface PathTarget
{
    PathPos current();

    static PathTarget fixed(final PathPos pos)
    {
        return () -> pos;
    }

    static PathTarget fixed(int x, int y, int z)
    {
        return fixed(new PathPos(x, y, z));
    }
}
