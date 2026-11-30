package com.zephai.ecs;

import com.artemis.BaseSystem;
import com.artemis.WorldConfiguration;
import com.artemis.WorldConfigurationBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Organizes systems into named {@link SystemPhase}s, enforces component access
 * rules between them, and produces a correctly ordered {@link WorldConfiguration}.
 *
 * <h3>Conflict rules (within a single phase)</h3>
 * <ul>
 *   <li><b>Write-write:</b> two systems both declare {@code @Writes(X.class)} → always illegal.</li>
 *   <li><b>Read-write:</b> one system declares {@code @Reads(X.class)} while another
 *       declares {@code @Writes(X.class)} → illegal; move one to a different phase.</li>
 *   <li><b>Read-read:</b> any number of systems declare {@code @Reads(X.class)} → always safe.</li>
 * </ul>
 *
 * <p>Systems without {@code @Reads} or {@code @Writes} annotations are treated as
 * having unknown access and are excluded from conflict checking.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * PhaseScheduler scheduler = PhaseScheduler.builder()
 *     .system(new InputSystem())       // @Phase(SystemPhase.INPUT)
 *     .system(new AISystem())          // @Phase(SystemPhase.AI)
 *     .system(new MovementSystem())    // @Phase(SystemPhase.MOVEMENT)
 *     .system(new CommandBuffer())     // @Phase(SystemPhase.CLEANUP)
 *     .build();                        // throws if any conflict is detected
 *
 * ZephWorld zw = new ZephWorld(scheduler.toConfig());
 * }</pre>
 */
public final class PhaseScheduler {

    private final List<BaseSystem> orderedSystems;

    private PhaseScheduler(List<BaseSystem> orderedSystems) {
        this.orderedSystems = Collections.unmodifiableList(orderedSystems);
    }

    /**
     * Returns a {@link WorldConfiguration} with all systems registered in
     * phase order (INPUT → AI → MOVEMENT → PHYSICS → RESOLUTION → RENDER → CLEANUP).
     */
    public WorldConfiguration toConfig() {
        WorldConfigurationBuilder builder = new WorldConfigurationBuilder();
        for (BaseSystem system : orderedSystems) {
            builder.with(system);
        }
        return builder.build();
    }

    /** Returns the systems in their resolved phase order. */
    public List<BaseSystem> orderedSystems() {
        return orderedSystems;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private final Map<SystemPhase, List<BaseSystem>> phaseMap = new EnumMap<>(SystemPhase.class);

        /**
         * Register a system using its {@link Phase} annotation to determine the phase.
         *
         * @throws IllegalArgumentException if the system has no {@code @Phase} annotation
         */
        public Builder system(BaseSystem system) {
            Phase annotation = system.getClass().getAnnotation(Phase.class);
            if (annotation == null) {
                throw new IllegalArgumentException(
                    system.getClass().getSimpleName() + " has no @Phase annotation. " +
                    "Add @Phase(SystemPhase.X) to the class, or use system(SystemPhase, BaseSystem)."
                );
            }
            return system(annotation.value(), system);
        }

        /**
         * Register a system in an explicit phase, ignoring any {@link Phase} annotation on the class.
         */
        public Builder system(SystemPhase phase, BaseSystem system) {
            phaseMap.computeIfAbsent(phase, k -> new ArrayList<>()).add(system);
            return this;
        }

        /**
         * Validate all registered phases for access conflicts, then build the scheduler.
         *
         * @throws IllegalStateException if a write-write or read-write conflict is detected
         */
        public PhaseScheduler build() {
            for (Map.Entry<SystemPhase, List<BaseSystem>> entry : phaseMap.entrySet()) {
                validatePhase(entry.getKey(), entry.getValue());
            }

            List<BaseSystem> ordered = new ArrayList<>();
            for (SystemPhase phase : SystemPhase.values()) {
                ordered.addAll(phaseMap.getOrDefault(phase, List.of()));
            }

            return new PhaseScheduler(ordered);
        }

        private static void validatePhase(SystemPhase phase, List<BaseSystem> systems) {
            Map<Class<?>, List<String>> readers = new LinkedHashMap<>();
            Map<Class<?>, List<String>> writers = new LinkedHashMap<>();

            for (BaseSystem system : systems) {
                Class<?> cls = system.getClass();
                String name = cls.getSimpleName();

                Reads reads = cls.getAnnotation(Reads.class);
                if (reads != null) {
                    for (Class<?> component : reads.value()) {
                        readers.computeIfAbsent(component, k -> new ArrayList<>()).add(name);
                    }
                }

                Writes writes = cls.getAnnotation(Writes.class);
                if (writes != null) {
                    for (Class<?> component : writes.value()) {
                        writers.computeIfAbsent(component, k -> new ArrayList<>()).add(name);
                    }
                }
            }

            // Write-write: two systems in the same phase both mutate the same component.
            for (Map.Entry<Class<?>, List<String>> entry : writers.entrySet()) {
                if (entry.getValue().size() > 1) {
                    throw new IllegalStateException(String.format(
                        "[PhaseScheduler] %s phase: write-write conflict on '%s' between %s. " +
                        "Move one of these systems to a different phase.",
                        phase, entry.getKey().getSimpleName(), entry.getValue()
                    ));
                }
            }

            // Read-write: one system reads while another writes the same component.
            for (Class<?> component : writers.keySet()) {
                if (readers.containsKey(component)) {
                    throw new IllegalStateException(String.format(
                        "[PhaseScheduler] %s phase: read-write conflict on '%s' — " +
                        "writer(s): %s, reader(s): %s. " +
                        "Move the reader or writer to a separate phase.",
                        phase, component.getSimpleName(),
                        writers.get(component), readers.get(component)
                    ));
                }
            }
        }
    }
}
