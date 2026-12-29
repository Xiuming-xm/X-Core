package com.xiuming.xcore.client.script;

public final class ScriptFailure extends RuntimeException
{
    private static final long serialVersionUID = 1L;

    public ScriptFailure(String message)
    {
        super(message);
    }
}
