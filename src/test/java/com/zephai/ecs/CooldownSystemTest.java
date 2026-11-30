package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CooldownSystemTest {

    private ZephWorld buildWorld() {
        return new ZephWorld(new WorldConfigurationBuilder()
            .with(new CooldownSystem())
            .build());
    }

    @Test
    void cooldownCountsDownWithoutDeletingEntity() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Cooldown.class, c -> {
                c.remaining = 2.0f;
                c.ready = false;
            })
            .id();

        zw.tick(1.0f);

        Cooldown cooldown = zw.mapperFor(Cooldown.class).get(id);
        assertTrue(zw.isAlive(id));
        assertFalse(cooldown.ready);
        assertTrue(cooldown.remaining > 0f);

        zw.dispose();
    }

    @Test
    void cooldownBecomesReadyAtZero() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Cooldown.class, c -> c.remaining = 1.0f)
            .id();

        zw.tick(1.0f);

        Cooldown cooldown = zw.mapperFor(Cooldown.class).get(id);
        assertTrue(zw.isAlive(id));
        assertTrue(cooldown.ready);
        assertTrue(cooldown.remaining == 0f);

        zw.dispose();
    }
}
