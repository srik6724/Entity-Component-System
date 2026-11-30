package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TimedLifeTest {

    private ZephWorld buildWorld() {
        var config = new WorldConfigurationBuilder()
            .with(new TimedLifeSystem())
            .build();
        return new ZephWorld(config);
    }

    @Test
    void entityIsAliveBeforeTimeExpires() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(TimedLife.class, t -> t.remaining = 2.0f)
            .id();

        // 1 second passes — entity should still be alive
        zw.tick(1.0f);

        assertTrue(zw.isAlive(id));
        zw.dispose();
    }

    @Test
    void entityIsDeletedWhenTimeExpires() {
        ZephWorld zw = buildWorld();

        int id = zw.spawn()
            .with(TimedLife.class, t -> t.remaining = 1.0f)
            .id();

        // 1 second passes — exactly at the limit, should be deleted
        zw.tick(1.0f);

        assertFalse(zw.isAlive(id));
        zw.dispose();
    }

    @Test
    void multipleEntitiesExpireAtDifferentTimes() {
        ZephWorld zw = buildWorld();

        zw.spawn().with(TimedLife.class, t -> t.remaining = 1.0f).id(); // dies frame 1
        zw.spawn().with(TimedLife.class, t -> t.remaining = 2.0f).id(); // dies frame 2
        zw.spawn().with(TimedLife.class, t -> t.remaining = 3.0f).id(); // dies frame 3

        var sub = zw.raw().getAspectSubscriptionManager()
            .get(com.artemis.Aspect.all(TimedLife.class));

        zw.tick(1.0f);
        assertEquals(2, sub.getEntities().size()); // 1 dead

        zw.tick(1.0f);
        assertEquals(1, sub.getEntities().size()); // 2 dead

        zw.tick(1.0f);
        assertEquals(0, sub.getEntities().size()); // all dead

        zw.dispose();
    }

    @Test
    void entityWithoutTimedLifeIsUnaffected() {
        ZephWorld zw = buildWorld();

        // This entity has no TimedLife — TimedLifeSystem should ignore it
        int id = zw.spawn().id();

        zw.tick(10.0f);

        assertTrue(zw.isAlive(id));
        zw.dispose();
    }
}
