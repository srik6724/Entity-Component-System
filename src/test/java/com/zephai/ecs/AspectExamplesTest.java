package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.systems.IteratingSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AspectExamplesTest {

    public static class Position extends Component {}

    public static class Car extends Component {}

    public static class Pedestrian extends Component {}

    public static class Building extends Component {}

    public static class MobileAgentCounterSystem extends IteratingSystem {

        private int processed;
        private ComponentMapper<Position> positions;

        public MobileAgentCounterSystem() {
            super(Aspect.all(Position.class).one(Car.class, Pedestrian.class));
        }

        @Override
        protected void process(int entityId) {
            positions.get(entityId);
            processed++;
        }
    }

    @Test
    void oneAspectMatchesAnyListedComponent() {
        MobileAgentCounterSystem system = new MobileAgentCounterSystem();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(system)
            .build());

        zw.spawn().with(Position.class, p -> {}).with(Car.class, c -> {});
        zw.spawn().with(Position.class, p -> {}).with(Pedestrian.class, p -> {});
        zw.spawn().with(Position.class, p -> {}).with(Building.class, b -> {});

        zw.tick();

        assertEquals(2, system.processed);
        zw.dispose();
    }
}
