package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.utils.IntBag;

public class DeathSystem extends BaseSystem {

    private ComponentMapper<Health> health;
    private EntitySubscription subscription;

    @Override
    protected void initialize() {
        health = world.getMapper(Health.class);
        subscription = world.getAspectSubscriptionManager()
            .get(Aspect.all(Health.class));
    }

    @Override
    protected void processSystem() {
        IntBag entities = subscription.getEntities();
        int[] ids = entities.getData();
        int size = entities.size();

        for (int i = 0; i < size; i++) {
            int id = ids[i];
            if (health.get(id).hp <= 0) {
                world.delete(id);
            }
        }
    }
}
