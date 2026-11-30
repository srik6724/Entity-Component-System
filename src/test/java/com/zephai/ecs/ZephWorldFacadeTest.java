package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ZephWorldFacadeTest {

    @Test
    void facadeExposesTickAliveAndRemoveOperations() {
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new TimedLifeSystem())
            .build());

        int id = zw.spawn()
            .with(Frozen.class, f -> {})
            .with(TimedLife.class, t -> t.remaining = 1f)
            .id();

        assertTrue(zw.isAlive(id));
        zw.remove(id, Frozen.class);
        assertFalse(zw.mapperFor(Frozen.class).has(id));

        zw.tick(1f);
        assertFalse(zw.isAlive(id));

        zw.dispose();
    }
}
