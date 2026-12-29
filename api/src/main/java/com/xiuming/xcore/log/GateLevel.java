package com.xiuming.xcore.log;

public enum GateLevel
{

    QUIET(0),

    NORMAL(1),

    VERBOSE(2),

    TRACE(3)
    ;
    private final int rank;

    GateLevel(int rank)
    {
        this.rank = rank;
    }

    public int rank()
    {
        return this.rank;
    }

    public boolean allows(LogLevel level)
    {
        switch (level)
        {
            case WARN:
            case ERROR:
                return true;
            case INFO:
                return this.rank >= 1;
            case DEBUG:
                return this.rank >= 2;
            case TRACE:
                return this.rank >= 3;
            default:
                return false;
        }
    }
}
