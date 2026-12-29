package com.xiuming.xcore.path;

public interface PathInteraction
{

    boolean beginBreak(PathPos pos);

    boolean tickBreak(PathPos pos);

    void stopBreak();
}
