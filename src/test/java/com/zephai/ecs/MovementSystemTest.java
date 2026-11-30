package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MovementSystemTest {

    private ZephWorld buildWorld() {
        return new ZephWorld(new WorldConfigurationBuilder()
            .with(new MovementSystem())
            .build());
    }

    @Test
    void movementAdvancesPositionUsingVelocityAndDelta() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Position.class, p -> {
                p.x = 1f;
                p.y = 2f;
            })
            .with(Velocity.class, v -> {
                v.vx = 3f;
                v.vy = -1f;
            })
            .id();

        zw.tick(2f);

        Position position = zw.mapperFor(Position.class).get(id);
        assertEquals(7f, position.x);
        assertEquals(0f, position.y);

        zw.dispose();
    }

    @Test
    void frozenEntitiesAreSkippedByMovementSystem() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Position.class, p -> p.x = 5f)
            .with(Velocity.class, v -> v.vx = 10f)
            .with(Frozen.class, f -> {})
            .id();

        zw.tick(1f);

        assertEquals(5f, zw.mapperFor(Position.class).get(id).x);
        zw.dispose();
    }
}
