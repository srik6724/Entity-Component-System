package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.PooledComponent;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.systems.IteratingSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class PooledEventTest {

    public static class PulseEvent extends PooledComponent {
        public int strength;

        @Override
        protected void reset() {
            strength = 0;
        }
    }

    public static class PulseEventSystem extends IteratingSystem {

        private ComponentMapper<PulseEvent> pulseEvents;
        private int processedStrength;

        public PulseEventSystem() {
            super(Aspect.all(PulseEvent.class));
        }

        @Override
        protected void process(int entityId) {
            processedStrength += pulseEvents.get(entityId).strength;
            world.edit(entityId).remove(PulseEvent.class);
        }
    }

    @Test
    void pooledOneFrameEventIsConsumedAndRemoved() {
        PulseEventSystem system = new PulseEventSystem();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .alwaysDelayComponentRemoval(true)
            .with(system)
            .build());

        int id = zw.spawn()
            .with(PulseEvent.class, event -> event.strength = 7)
            .id();

        zw.tick();

        assertEquals(7, system.processedStrength);
        assertFalse(zw.mapperFor(PulseEvent.class).has(id));

        PulseEvent recycled = zw.raw().edit(id).create(PulseEvent.class);
        assertEquals(0, recycled.strength);

        zw.dispose();
    }
}
