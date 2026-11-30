package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.utils.IntBag;

public class CooldownSystem extends BaseSystem {

    private ComponentMapper<Cooldown> cooldowns;
    private EntitySubscription subscription;

    @Override
    protected void initialize() {
        cooldowns = world.getMapper(Cooldown.class);
        subscription = world.getAspectSubscriptionManager()
            .get(Aspect.all(Cooldown.class));
    }

    @Override
    protected void processSystem() {
        float dt = world.getDelta();
        IntBag entities = subscription.getEntities();
        int[] ids = entities.getData();
        int size = entities.size();

        for (int i = 0; i < size; i++) {
            Cooldown cooldown = cooldowns.get(ids[i]);
            if (cooldown.ready) {
                continue;
            }

            cooldown.remaining -= dt;
            if (cooldown.remaining <= 0f) {
                cooldown.remaining = 0f;
                cooldown.ready = true;
            }
        }
    }
}
