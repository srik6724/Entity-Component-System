package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.systems.IteratingSystem;

import java.util.Objects;

public class StateSystem extends IteratingSystem {

    private final StateTransitionResolver resolver;

    private ComponentMapper<Cooldown> cooldowns;
    private ComponentMapper<StateMachine> stateMachines;

    public StateSystem(StateTransitionResolver resolver) {
        super(Aspect.all(StateMachine.class, Cooldown.class));
        this.resolver = Objects.requireNonNull(resolver);
    }

    @Override
    protected void process(int entityId) {
        Cooldown cooldown = cooldowns.get(entityId);
        if (!cooldown.ready) {
            return;
        }

        StateMachine stateMachine = stateMachines.get(entityId);
        StateTransition transition = resolver.resolve(world, entityId, stateMachine.current);
        if (transition == null) {
            return;
        }

        stateMachine.current = transition.nextState;
        if (transition.nextDelaySeconds != null) {
            cooldown.remaining = transition.nextDelaySeconds;
            cooldown.ready = false;
        }
    }
}
