package com.xiuming.xcore.path;

public interface MoveSimulation
{

    MoveState initialState();

    MoveState step(MoveState state, MoveInput input);

    default MoveProfile profile()
    {
        return null;
    }

    boolean isLoaded(MoveState state);
}
