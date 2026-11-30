package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.EntitySubscription;
import com.artemis.utils.IntBag;

import java.util.function.IntConsumer;

public class OnSpawnSystem extends BaseSystem {

    private final IntConsumer onSpawnAction;
    private EntitySubscription subscription;

    public OnSpawnSystem() {
        this(id -> {});
    }

    public OnSpawnSystem(IntConsumer onSpawnAction) {
        this.onSpawnAction = onSpawnAction;
    }

    @Override
    protected void initialize() {
        subscription = world.getAspectSubscriptionManager()
            .get(Aspect.all(OnSpawn.class));
    }

    @Override
    protected void processSystem() {
        IntBag entities = subscription.getEntities();
        int[] ids = entities.getData();
        int size = entities.size();

        for (int i = 0; i < size; i++) {
            int id = ids[i];
            onSpawnAction.accept(id);
            world.edit(id).remove(OnSpawn.class);
        }
    }
}
