package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.systems.IteratingSystem;

public class MovementSystem extends IteratingSystem {

    private ComponentMapper<Position> positions;
    private ComponentMapper<Velocity> velocities;

    public MovementSystem() {
        super(Aspect.all(Position.class, Velocity.class).exclude(Frozen.class));
    }

    @Override
    protected void process(int entityId) {
        Position position = positions.get(entityId);
        Velocity velocity = velocities.get(entityId);

        position.x += velocity.vx * world.getDelta();
        position.y += velocity.vy * world.getDelta();
    }
}
