package com.zephai.ecs;

import com.artemis.BaseSystem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class PhaseSchedulerTest {

    // --- Test systems ---

    @Phase(SystemPhase.AI)
    @Reads(Position.class)
    public static class AIDecisionSystem extends BaseSystem {
        final List<String> log;
        AIDecisionSystem(List<String> log) { this.log = log; }
        @Override protected void processSystem() { log.add("AI"); }
    }

    @Phase(SystemPhase.MOVEMENT)
    @Reads(Velocity.class)
    @Writes(Position.class)
    public static class MoveSystem extends BaseSystem {
        final List<String> log;
        MoveSystem(List<String> log) { this.log = log; }
        @Override protected void processSystem() { log.add("MOVEMENT"); }
    }

    @Phase(SystemPhase.MOVEMENT)
    @Writes(Position.class)               // write-write conflict with MoveSystem
    public static class TeleportSystem extends BaseSystem {
        @Override protected void processSystem() {}
    }

    @Phase(SystemPhase.MOVEMENT)
    @Reads(Position.class)                // read-write conflict with MoveSystem
    public static class DebugSystem extends BaseSystem {
        @Override protected void processSystem() {}
    }

    @Phase(SystemPhase.AI)
    @Reads(Health.class)                  // no conflict — different component
    public static class HealthWatcherSystem extends BaseSystem {
        @Override protected void processSystem() {}
    }

    @Phase(SystemPhase.AI)
    @Reads(Position.class)                // read-read with AIDecisionSystem — always safe
    public static class RadarSystem extends BaseSystem {
        @Override protected void processSystem() {}
    }

    // --- Tests ---

    @Test
    void systemsExecuteInPhaseOrderRegardlessOfRegistrationOrder() {
        List<String> log = new ArrayList<>();

        PhaseScheduler scheduler = PhaseScheduler.builder()
            .system(new MoveSystem(log))           // registered first
            .system(new AIDecisionSystem(log))     // registered second — but AI phase runs first
            .build();

        ZephWorld zw = new ZephWorld(scheduler.toConfig());
        zw.tick(0f);

        assertEquals(List.of("AI", "MOVEMENT"), log);
        zw.dispose();
    }

    @Test
    void writeWriteConflictInSamePhaseThrowsAtBuildTime() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            PhaseScheduler.builder()
                .system(new MoveSystem(new ArrayList<>()))
                .system(new TeleportSystem())
                .build()
        );
        assertTrue(ex.getMessage().contains("write-write conflict"), ex.getMessage());
        assertTrue(ex.getMessage().contains("Position"), ex.getMessage());
        assertTrue(ex.getMessage().contains("MOVEMENT"), ex.getMessage());
    }

    @Test
    void readWriteConflictInSamePhaseThrowsAtBuildTime() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
            PhaseScheduler.builder()
                .system(new MoveSystem(new ArrayList<>()))
                .system(new DebugSystem())
                .build()
        );
        assertTrue(ex.getMessage().contains("read-write conflict"), ex.getMessage());
        assertTrue(ex.getMessage().contains("Position"), ex.getMessage());
    }

    @Test
    void readReadOnSameComponentInSamePhaseIsAllowed() {
        // Both AIDecisionSystem and RadarSystem read Position in the AI phase — no conflict.
        assertDoesNotThrow(() ->
            PhaseScheduler.builder()
                .system(new AIDecisionSystem(new ArrayList<>()))
                .system(new RadarSystem())
                .build()
        );
    }

    @Test
    void differentComponentsInSamePhaseDoNotConflict() {
        // AIDecisionSystem reads Position, HealthWatcherSystem reads Health — no overlap.
        assertDoesNotThrow(() ->
            PhaseScheduler.builder()
                .system(new AIDecisionSystem(new ArrayList<>()))
                .system(new HealthWatcherSystem())
                .build()
        );
    }

    @Test
    void systemWithoutPhaseAnnotationThrowsOnRegistration() {
        BaseSystem anonymous = new BaseSystem() {
            @Override protected void processSystem() {}
        };
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
            PhaseScheduler.builder().system(anonymous)
        );
        assertTrue(ex.getMessage().contains("@Phase"), ex.getMessage());
    }

    @Test
    void explicitPhaseOverrideWorksWithoutAnnotation() {
        BaseSystem anonymous = new BaseSystem() {
            @Override protected void processSystem() {}
        };
        // Should not throw — explicit phase bypasses annotation requirement.
        PhaseScheduler scheduler = assertDoesNotThrow(() ->
            PhaseScheduler.builder()
                .system(SystemPhase.CLEANUP, anonymous)
                .build()
        );
        assertEquals(1, scheduler.orderedSystems().size());
    }

    @Test
    void conflictsAreOnlyCheckedWithinTheSamePhase() {
        // MoveSystem writes Position in MOVEMENT, AIDecisionSystem reads Position in AI.
        // Different phases — no conflict.
        assertDoesNotThrow(() ->
            PhaseScheduler.builder()
                .system(new MoveSystem(new ArrayList<>()))
                .system(new AIDecisionSystem(new ArrayList<>()))
                .build()
        );
    }
}
