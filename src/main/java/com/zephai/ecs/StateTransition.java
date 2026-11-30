package com.zephai.ecs;

public final class StateTransition {

    public final String nextState;
    public final Float nextDelaySeconds;

    private StateTransition(String nextState, Float nextDelaySeconds) {
        this.nextState = nextState;
        this.nextDelaySeconds = nextDelaySeconds;
    }

    public static StateTransition to(String nextState) {
        return new StateTransition(nextState, null);
    }

    public static StateTransition to(String nextState, float nextDelaySeconds) {
        return new StateTransition(nextState, nextDelaySeconds);
    }
}
