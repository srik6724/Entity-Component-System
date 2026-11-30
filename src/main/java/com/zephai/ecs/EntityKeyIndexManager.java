package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.Manager;
import com.artemis.utils.IntBag;

import java.util.HashMap;
import java.util.Map;

public class EntityKeyIndexManager extends Manager {

    private final Map<String, Integer> entityIdsByKey = new HashMap<>();
    private final Map<Integer, String> keysByEntityId = new HashMap<>();

    private ComponentMapper<EntityKey> entityKeys;

    @Override
    protected void initialize() {
        entityKeys = world.getMapper(EntityKey.class);

        EntitySubscription subscription = world.getAspectSubscriptionManager()
            .get(Aspect.all(EntityKey.class));

        subscription.addSubscriptionListener(new EntitySubscription.SubscriptionListener() {
            @Override
            public void inserted(IntBag entities) {
                int[] ids = entities.getData();
                for (int i = 0, size = entities.size(); i < size; i++) {
                    int id = ids[i];
                    String key = entityKeys.get(id).value;
                    entityIdsByKey.put(key, id);
                    keysByEntityId.put(id, key);
                }
            }

            @Override
            public void removed(IntBag entities) {
                int[] ids = entities.getData();
                for (int i = 0, size = entities.size(); i < size; i++) {
                    int id = ids[i];
                    String key = keysByEntityId.remove(id);
                    if (key != null) {
                        entityIdsByKey.remove(key);
                    }
                }
            }
        });
    }

    public Integer getEntityId(String key) {
        return entityIdsByKey.get(key);
    }

    public boolean contains(String key) {
        return entityIdsByKey.containsKey(key);
    }

    public int size() {
        return entityIdsByKey.size();
    }
}
