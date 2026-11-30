package com.zephai.ecs;

import com.artemis.BaseSystem;
import com.artemis.WorldConfiguration;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.annotations.Wire;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SimulationContextInjectionTest {

    public static class ContextAdvancingSystem extends BaseSystem {

        @Wire
        private SimulationContext context;

        @Override
        protected void processSystem() {
            context.advance(world.getDelta());
        }
    }

    @Test
    void registeredObjectsCanBeInjectedIntoSystems() {
        SimulationContext context = new SimulationContext();
        WorldConfiguration config = new WorldConfigurationBuilder()
            .with(new ContextAdvancingSystem())
            .build()
            .register(context);

        ZephWorld zw = new ZephWorld(config);

        zw.tick(0.25f);
        zw.tick(0.75f);

        assertEquals(2L, context.tick);
        assertEquals(1.0f, context.elapsedSeconds);

        zw.dispose();
    }
}
