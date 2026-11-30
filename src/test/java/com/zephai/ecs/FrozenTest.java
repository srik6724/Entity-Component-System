package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.utils.IntBag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class FrozenTest {

    public static class Position extends Component {
        public int x;
    }

    public static class Velocity extends Component {
        public int vx;
    }

    public static class MovementSystem extends BaseSystem {

        private ComponentMapper<Position> positions;
        private ComponentMapper<Velocity> velocities;
        private ComponentMapper<Frozen> frozen;
        private EntitySubscription subscription;

        @Override
        protected void initialize() {
            positions = world.getMapper(Position.class);
            velocities = world.getMapper(Velocity.class);
            frozen = world.getMapper(Frozen.class);
            subscription = world.getAspectSubscriptionManager()
                .get(Aspect.all(Position.class, Velocity.class));
        }

        @Override
        protected void processSystem() {
            IntBag entities = subscription.getEntities();
            int[] ids = entities.getData();
            int size = entities.size();

            for (int i = 0; i < size; i++) {
                int id = ids[i];
                if (frozen.has(id)) {
                    continue;
                }

                positions.get(id).x += velocities.get(id).vx;
            }
        }
    }

    private ZephWorld buildWorld() {
        return new ZephWorld(new WorldConfigurationBuilder()
            .with(new MovementSystem())
            .build());
    }

    @Test
    void frozenTagStopsMovementUntilRemoved() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Position.class, p -> p.x = 0)
            .with(Velocity.class, v -> v.vx = 3)
            .with(Frozen.class, f -> {})
            .id();

        zw.tick();
        assertEquals(0, zw.mapperFor(Position.class).get(id).x);

        zw.remove(id, Frozen.class);
        zw.tick();
        assertEquals(3, zw.mapperFor(Position.class).get(id).x);

        zw.dispose();
    }
}
