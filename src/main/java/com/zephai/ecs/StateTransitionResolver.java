package com.zephai.ecs;

import com.artemis.World;

@FunctionalInterface
public interface StateTransitionResolver {
    StateTransition resolve(World world, int entityId, String currentState);
}
