package com.zephai.ecs;

import com.artemis.Component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares the component types this system reads but does not modify.
 * Used by {@link PhaseScheduler} to detect read-write conflicts between
 * systems in the same phase.
 *
 * <pre>{@code
 * @Phase(SystemPhase.AI)
 * @Reads({Position.class, Health.class})
 * public class AISystem extends IteratingSystem { ... }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Reads {
    Class<? extends Component>[] value();
}
