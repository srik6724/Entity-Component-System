package com.zephai.ecs;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a system as one that performs structural changes to the world:
 * creating or deleting entities, or adding/removing components.
 *
 * <p>Structural changes are the most dangerous operations in a concurrent
 * context because they invalidate entity subscriptions and component storage
 * mid-iteration. Systems annotated with {@code @StructuralChange} should use
 * {@link CommandBuffer} to queue changes and apply them safely at the end of
 * the tick, rather than modifying the world directly during iteration.
 *
 * <pre>{@code
 * @Phase(SystemPhase.CLEANUP)
 * @StructuralChange
 * public class ProjectileSystem extends IteratingSystem {
 *
 *     @Wire
 *     private CommandBuffer commands;
 *
 *     protected void process(int id) {
 *         if (hitTarget) {
 *             commands.delete(id);   // safe — applied after all systems finish
 *         }
 *     }
 * }
 * }</pre>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface StructuralChange {
}
