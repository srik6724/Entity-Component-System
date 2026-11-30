package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.systems.IteratingSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class IteratingSystemExampleTest {

    public static class Position extends Component {
        public int x;
    }

    public static class Velocity extends Component {
        public int vx;
    }

    public static class MovementSystem extends IteratingSystem {

        private ComponentMapper<Position> positions;
        private ComponentMapper<Velocity> velocities;

        public MovementSystem() {
            super(Aspect.all(Position.class, Velocity.class).exclude(Frozen.class));
        }

        @Override
        protected void process(int entityId) {
            positions.get(entityId).x += velocities.get(entityId).vx;
        }
    }

    @Test
    void iteratingSystemProcessesOnlyUnfrozenMovers() {
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MovementSystem())
            .build());

        int moving = zw.spawn()
            .with(Position.class, p -> p.x = 0)
            .with(Velocity.class, v -> v.vx = 2)
            .id();

        int frozen = zw.spawn()
            .with(Position.class, p -> p.x = 10)
            .with(Velocity.class, v -> v.vx = 5)
            .with(Frozen.class, f -> {})
            .id();

        zw.tick();

        assertEquals(2, zw.mapperFor(Position.class).get(moving).x);
        assertEquals(10, zw.mapperFor(Position.class).get(frozen).x);
        zw.dispose();
    }
}
