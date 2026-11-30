package com.zephai.ecs;

import com.artemis.BaseSystem;
import com.artemis.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects structural world changes submitted by systems during a tick and
 * applies them all at the end of that tick, after every other system has run.
 *
 * <p>Register {@code CommandBuffer} last (or near-last) in your world configuration
 * so it flushes after all other systems. Systems can inject it via {@code @Wire}.
 *
 * <pre>{@code
 * // World setup — CommandBuffer goes last so it flushes after everything else
 * ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
 *     .with(new MetricsManager(), new CommandBuffer(), new MySystem())
 *     .build());
 *
 * // Inside a system
 * @Wire
 * private CommandBuffer commands;
 *
 * commands.delete(entityId);         // deferred delete
 * commands.remove(entityId, Tag.class); // deferred component remove
 * }</pre>
 *
 * <p>All pending commands are cleared after each flush. This class is
 * not thread-safe — submit commands only from systems running on the main
 * simulation thread.
 */
public final class CommandBuffer extends BaseSystem {

    private final List<Runnable> pending = new ArrayList<>();

    /**
     * Queue an entity deletion. The entity remains alive and visible to all
     * other systems until the end of the current tick.
     */
    public void delete(int entityId) {
        pending.add(() -> world.delete(entityId));
    }

    /**
     * Queue removal of a single component. The component remains visible to
     * all other systems until the end of the current tick.
     */
    public <C extends Component> void remove(int entityId, Class<C> type) {
        pending.add(() -> world.edit(entityId).remove(type));
    }

    /** Returns how many commands are queued but not yet applied. */
    public int pendingCount() {
        return pending.size();
    }

    @Override
    protected void processSystem() {
        for (Runnable command : pending) {
            command.run();
        }
        pending.clear();
    }
}
