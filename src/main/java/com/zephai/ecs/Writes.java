package com.zephai.ecs;

import com.artemis.Component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the component types this system mutates.
 * Used by {@link PhaseScheduler} to detect write-write and read-write conflicts
 * between systems in the same phase.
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
public @interface Writes {
    Class<? extends Component>[] value();
}
