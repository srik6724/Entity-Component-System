package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OnSpawnSystemTest {

    @Test
    void onSpawnRunsOnceAndRemovesOnlyTheComponent() {
        AtomicInteger processed = new AtomicInteger();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new OnSpawnSystem(id -> processed.incrementAndGet()))
            .build());

        int id = zw.spawn()
            .with(OnSpawn.class, c -> {})
            .id();

        zw.tick();

        assertEquals(1, processed.get());
        assertTrue(zw.isAlive(id));
        assertFalse(zw.mapperFor(OnSpawn.class).has(id));

        zw.tick();
        assertEquals(1, processed.get());

        zw.dispose();
    }
}
