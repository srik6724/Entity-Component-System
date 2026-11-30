package com.zephai.ecs;

/**
 * Standard execution phases for the {@link PhaseScheduler}.
 * Systems registered in earlier phases always execute before later phases.
 * Within a phase, {@link PhaseScheduler} enforces that no two systems have
 * conflicting read/write access on the same component.
 */
public enum SystemPhase {
    /** Read player or external input, update intent components. */
    INPUT,
    /** Decision-making: pathfinding, behaviour trees, state transitions. */
    AI,
    /** Apply velocity, forces, and positional changes. */
    MOVEMENT,
    /** Collision detection and resolution. */
    PHYSICS,
    /** Combine results: damage application, health checks, scoring. */
    RESOLUTION,
    /** Render or emit data for an external renderer. */
    RENDER,
    /** Remove expired entities, flush command buffers, reset per-frame state. */
    CLEANUP
}
