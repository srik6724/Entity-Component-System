package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.ComponentMapper;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.annotations.Wire;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

public class ParallelSystemTest {

    // A parallel movement system — reads Velocity, writes Position.
    @Phase(SystemPhase.MOVEMENT)
    @Reads(Velocity.class)
    @Writes(Position.class)
    public static class ParallelMovementSystem extends ParallelSystem {

        @Wire private ComponentMapper<Position> positions;
        @Wire private ComponentMapper<Velocity> velocities;

        public ParallelMovementSystem() {
            super(Aspect.all(Position.class, Velocity.class), 4);
        }

        @Override
        protected void process(int entityId) {
            Position p = positions.get(entityId);
            p.x += velocities.get(entityId).vx * world.getDelta();
        }
    }

    // A parallel system with a fixed thread count of 2.
    public static class TwoThreadSystem extends ParallelSystem {

        @Wire private ComponentMapper<Position> positions;
        final AtomicInteger processCount = new AtomicInteger();

        public TwoThreadSystem() {
            super(Aspect.all(Position.class), 2);
        }

        @Override
        protected void process(int entityId) {
            positions.get(entityId).x += 1f;
            processCount.incrementAndGet();
        }
    }

    @Test
    void parallelSystemProducesCorrectResultsAcrossChunks() {
        ParallelMovementSystem movement = new ParallelMovementSystem();

        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), movement)
            .build());

        // Spawn 1000 entities, each with a known starting position and velocity.
        int count = 1000;
        int[] ids = new int[count];
        for (int i = 0; i < count; i++) {
            final int fi = i;
            ids[i] = zw.spawn()
                .with(Position.class, p -> { p.x = fi; p.y = 0f; })
                .with(Velocity.class, v -> { v.vx = 2f; v.vy = 0f; })
                .id();
        }

        zw.tick(1.0f); // dt=1, so each x should increase by vx*dt = 2

        ComponentMapper<Position> pm = zw.mapperFor(Position.class);
        for (int i = 0; i < count; i++) {
            assertEquals(i + 2f, pm.get(ids[i]).x, 0.001f,
                "Entity " + i + " had wrong position after parallel tick");
        }

        zw.dispose();
    }

    @Test
    void everyEntityIsProcessedExactlyOnce() {
        TwoThreadSystem system = new TwoThreadSystem();

        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), system)
            .build());

        int count = 500;
        for (int i = 0; i < count; i++) {
            zw.spawn().with(Position.class, p -> p.x = 0f).id();
        }

        zw.tick(0f);

        assertEquals(count, system.processCount.get());

        zw.dispose();
    }

    @Test
    void threadCountIsReportedCorrectly() {
        ParallelMovementSystem system = new ParallelMovementSystem();
        assertEquals(4, system.threadCount());
    }

    @Test
    void defaultConstructorUsesAvailableProcessors() {
        ParallelSystem system = new ParallelSystem(Aspect.all(Position.class)) {
            @Override protected void process(int entityId) {}
        };
        assertEquals(Runtime.getRuntime().availableProcessors(), system.threadCount());
    }

    @Test
    void systemWithNoMatchingEntitiesDoesNotThrow() {
        ParallelMovementSystem movement = new ParallelMovementSystem();

        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), movement)
            .build());

        // No entities — should complete silently.
        assertDoesNotThrow(() -> zw.tick(1.0f));

        zw.dispose();
    }

    @Test
    void parallelSystemIntegratesWithPhaseScheduler() {
        ParallelMovementSystem movement = new ParallelMovementSystem();

        PhaseScheduler scheduler = PhaseScheduler.builder()
            .system(movement)
            .build();

        ZephWorld zw = new ZephWorld(scheduler.toConfig());

        int id = zw.spawn()
            .with(Position.class, p -> p.x = 0f)
            .with(Velocity.class, v -> v.vx = 10f)
            .id();

        zw.tick(0.5f);

        assertEquals(5f, zw.mapperFor(Position.class).get(id).x, 0.001f);

        zw.dispose();
    }
}
