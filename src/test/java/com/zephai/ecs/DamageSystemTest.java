package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

public class DamageSystemTest {

    private ZephWorld buildWorld() {
        return new ZephWorld(new WorldConfigurationBuilder()
            .alwaysDelayComponentRemoval(true)
            .with(new DamageSystem())
            .build());
    }

    @Test
    void damageIsAppliedThenRemoved() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(Health.class, h -> h.hp = 10)
            .with(Damage.class, d -> d.amount = 3)
            .id();

        zw.tick();

        assertEquals(7, zw.mapperFor(Health.class).get(id).hp);
        assertFalse(zw.mapperFor(Damage.class).has(id));

        zw.dispose();
    }
}
