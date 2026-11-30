package com.zephai.ecs;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares which {@link SystemPhase} a system belongs to.
 * Required when registering a system via {@link PhaseScheduler.Builder#system(com.artemis.BaseSystem)}.
 *
 * <pre>{@code
 * @Phase(SystemPhase.MOVEMENT)
 * @Reads(Velocity.class)
 * @Writes(Position.class)
 * public class MovementSystem extends IteratingSystem { ... }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Phase {
    SystemPhase value();
}
