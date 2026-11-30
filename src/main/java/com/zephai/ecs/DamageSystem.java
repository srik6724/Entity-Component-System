package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.systems.IteratingSystem;

public class DamageSystem extends IteratingSystem {

    private ComponentMapper<Damage> damage;
    private ComponentMapper<Health> health;

    public DamageSystem() {
        super(Aspect.all(Health.class, Damage.class));
    }

    @Override
    protected void process(int entityId) {
        health.get(entityId).hp -= damage.get(entityId).amount;
        world.edit(entityId).remove(Damage.class);
    }
}
