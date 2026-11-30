package com.zephai.ecs;

import com.artemis.Entity;
import com.artemis.Manager;

public class MetricsManager extends Manager {

    private int activeEntities;
    private long totalAdded;
    private long totalDeleted;

    @Override
    public void added(Entity e) {
        activeEntities++;
        totalAdded++;
    }

    @Override
    public void deleted(Entity e) {
        activeEntities--;
        totalDeleted++;
    }

    public int getActiveEntities() {
        return activeEntities;
    }

    public long getTotalAdded() {
        return totalAdded;
    }

    public long getTotalDeleted() {
        return totalDeleted;
    }
}
