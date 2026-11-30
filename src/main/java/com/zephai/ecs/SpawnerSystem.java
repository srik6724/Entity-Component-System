package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.systems.IteratingSystem;

import java.util.function.BiConsumer;

public class SpawnerSystem extends IteratingSystem {

    private final BiConsumer<com.artemis.World, Integer> spawnAction;

    private ComponentMapper<Cooldown> cooldowns;
    private ComponentMapper<Spawner> spawners;

    public SpawnerSystem() {
        this((world, spawnerId) -> {});
    }

    public SpawnerSystem(BiConsumer<com.artemis.World, Integer> spawnAction) {
        super(Aspect.all(Spawner.class, Cooldown.class));
        this.spawnAction = spawnAction;
    }

    @Override
    protected void process(int entityId) {
        Cooldown cooldown = cooldowns.get(entityId);
        if (!cooldown.ready) {
            return;
        }

        Spawner spawner = spawners.get(entityId);
        for (int i = 0; i < spawner.burst; i++) {
            spawnAction.accept(world, entityId);
        }

        spawner.totalSpawned += spawner.burst;
        cooldown.remaining = spawner.interval;
        cooldown.ready = false;
    }
}
