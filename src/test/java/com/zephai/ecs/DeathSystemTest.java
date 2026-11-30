package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DeathSystemTest {

    private ZephWorld buildWorld() {
        return new ZephWorld(new WorldConfigurationBuilder()
            .with(new DeathSystem())
            .build());
    }

    @Test
    void entityStaysAliveWhileHpIsPositive() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Health.class, h -> h.hp = 10)
            .id();

        zw.tick();

        assertTrue(zw.isAlive(id));
        zw.dispose();
    }

    @Test
    void entityIsDeletedAfterAnotherWriteDropsHpToZero() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Health.class, h -> h.hp = 10)
            .id();

        zw.mapperFor(Health.class).get(id).hp -= 10;
        zw.tick();

        assertFalse(zw.isAlive(id));
        zw.dispose();
    }
}
