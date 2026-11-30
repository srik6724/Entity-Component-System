package com.zephai.ecs;

import com.artemis.World;
import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class SpawnerSystemTest {

    @Test
    void readySpawnerCreatesEntitiesAndResetsItsCooldown() {
        SpawnerSystem system = new SpawnerSystem((World world, Integer spawnerId) -> world.create());
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), new CooldownSystem(), system)
            .build());

        int spawnerId = zw.spawn()
            .with(Spawner.class, s -> {
                s.interval = 3f;
                s.burst = 2;
            })
            .with(Cooldown.class, c -> {
                c.remaining = 0f;
                c.ready = true;
            })
            .id();

        zw.tick(1f);

        Spawner spawner = zw.mapperFor(Spawner.class).get(spawnerId);
        Cooldown cooldown = zw.mapperFor(Cooldown.class).get(spawnerId);

        assertEquals(3, zw.metrics().getActiveEntities());
        assertEquals(2, spawner.totalSpawned);
        assertEquals(3f, cooldown.remaining);
        assertFalse(cooldown.ready);

        zw.dispose();
    }
}
