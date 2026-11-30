package com.zephai.ecs;

import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.Aspect;
import com.artemis.utils.IntBag;

public class TimedLifeSystem extends com.artemis.BaseSystem {

    // Gives us fast access to the TimedLife component on any entity
    private ComponentMapper<TimedLife> timers;

    // Tracks all entities that currently have a TimedLife component
    private EntitySubscription subscription;

    @Override
    protected void initialize() {
        timers = world.getMapper(TimedLife.class);
        subscription = world.getAspectSubscriptionManager()
            .get(Aspect.all(TimedLife.class));
    }

    @Override
    protected void processSystem() {
        float dt = world.getDelta(); // seconds elapsed since last tick

        IntBag entities = subscription.getEntities();
        int[] ids = entities.getData();
        int size = entities.size();

        for (int i = 0; i < size; i++) {
            int id = ids[i];
            TimedLife t = timers.get(id);
            t.remaining -= dt;

            if (t.remaining <= 0) {
                world.delete(id); // entity is gone, Artemis cleans up its components
            }
        }
    }
}
