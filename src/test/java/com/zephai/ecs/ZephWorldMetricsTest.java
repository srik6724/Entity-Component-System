package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

public class ZephWorldMetricsTest {

    @Test
    void metricsManagerIsExposedThroughZephWorld() {
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder().with(new MetricsManager()).build());

        assertNotNull(zw.metrics());
        assertSame(zw.metrics(), zw.raw().getSystem(MetricsManager.class));

        zw.dispose();
    }
}
