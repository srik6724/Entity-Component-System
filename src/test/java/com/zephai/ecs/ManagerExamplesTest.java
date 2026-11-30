package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ManagerExamplesTest {

    @Test
    void indexAndMetricsManagersTrackEntitiesAcrossFrames() {
        EntityKeyIndexManager indexManager = new EntityKeyIndexManager();
        MetricsManager metricsManager = new MetricsManager();

        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(indexManager, metricsManager)
            .build());

        int alpha = zw.spawn()
            .with(EntityKey.class, key -> key.value = "alpha")
            .id();

        zw.spawn()
            .with(EntityKey.class, key -> key.value = "beta")
            .id();

        zw.tick();

        assertEquals(alpha, indexManager.getEntityId("alpha"));
        assertTrue(indexManager.contains("beta"));
        assertEquals(2, indexManager.size());
        assertEquals(2, metricsManager.getActiveEntities());
        assertEquals(2L, metricsManager.getTotalAdded());

        zw.raw().delete(alpha);
        zw.tick();

        assertFalse(indexManager.contains("alpha"));
        assertEquals(1, indexManager.size());
        assertEquals(1, metricsManager.getActiveEntities());
        assertEquals(1L, metricsManager.getTotalDeleted());

        zw.dispose();
    }
}
