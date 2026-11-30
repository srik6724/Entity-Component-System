package com.zephai.ecs;

public final class SimulationContext {

    public long tick;
    public float elapsedSeconds;

    public void advance(float deltaSeconds) {
        tick++;
        elapsedSeconds += deltaSeconds;
    }
}
