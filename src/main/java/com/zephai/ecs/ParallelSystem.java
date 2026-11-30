package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.EntitySubscription;
import com.artemis.utils.IntBag;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * A base system that splits its entity set into equal chunks and processes
 * each chunk on a separate thread, then waits for all threads to finish
 * before returning.
 *
 * <h3>Safety rules — you must follow these or risk data corruption</h3>
 * <ol>
 *   <li><b>Each entity is processed by exactly one thread.</b>
 *       The scheduler guarantees this — never share entity IDs between chunks.</li>
 *   <li><b>Only read/write components on the entity you were given.</b>
 *       Reading another entity's component from a worker thread while the main
 *       thread or another worker may be writing it is a data race.</li>
 *   <li><b>Do not call {@code world.create()}, {@code world.delete()}, or
 *       {@code world.edit()} from inside {@link #process(int)}.</b>
 *       Use {@link CommandBuffer} from the main thread between ticks instead.</li>
 *   <li><b>Declare your access with {@link Reads} and {@link Writes}.</b>
 *       If two {@code ParallelSystem}s write the same component, place them in
 *       different phases and register them through {@link PhaseScheduler}.</li>
 * </ol>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * @Phase(SystemPhase.MOVEMENT)
 * @Reads(Velocity.class)
 * @Writes(Position.class)
 * public class ParallelMovementSystem extends ParallelSystem {
 *
 *     private ComponentMapper<Position> positions;
 *     private ComponentMapper<Velocity> velocities;
 *
 *     public ParallelMovementSystem() {
 *         super(Aspect.all(Position.class, Velocity.class).exclude(Frozen.class));
 *     }
 *
 *     @Override
 *     protected void process(int entityId) {
 *         Position p = positions.get(entityId);
 *         p.x += velocities.get(entityId).vx * world.getDelta();
 *         p.y += velocities.get(entityId).vy * world.getDelta();
 *     }
 * }
 * }</pre>
 *
 * <p>By default, the thread pool size matches {@link Runtime#availableProcessors()}.
 * Pass a custom count to the two-argument constructor to override.
 *
 * <p>The internal {@link ExecutorService} is shut down automatically when
 * {@link #dispose()} is called (i.e. when the world is disposed).
 */
public abstract class ParallelSystem extends BaseSystem {

    private final Aspect.Builder aspect;
    private final int threadCount;
    private final ExecutorService pool;

    private EntitySubscription subscription;

    /**
     * Creates a parallel system using all available CPU cores.
     *
     * @param aspect the component aspect that determines which entities this system processes
     */
    protected ParallelSystem(Aspect.Builder aspect) {
        this(aspect, Runtime.getRuntime().availableProcessors());
    }

    /**
     * Creates a parallel system with an explicit thread count.
     *
     * @param aspect      the component aspect that determines which entities this system processes
     * @param threadCount number of worker threads (clamped to at least 1)
     */
    protected ParallelSystem(Aspect.Builder aspect, int threadCount) {
        this.aspect = Objects.requireNonNull(aspect, "aspect must not be null");
        this.threadCount = Math.max(1, threadCount);
        this.pool = Executors.newFixedThreadPool(this.threadCount);
    }

    @Override
    protected void initialize() {
        subscription = world.getAspectSubscriptionManager().get(aspect);
    }

    @Override
    protected final void processSystem() {
        IntBag entities = subscription.getEntities();
        int size = entities.size();
        if (size == 0) {
            return;
        }

        int[] data = entities.getData();
        int chunkSize = Math.max(1, (size + threadCount - 1) / threadCount);

        List<Future<?>> futures = new ArrayList<>(threadCount);
        for (int start = 0; start < size; start += chunkSize) {
            int end = Math.min(start + chunkSize, size);
            final int s = start;
            final int e = end;
            futures.add(pool.submit(() -> {
                for (int i = s; i < e; i++) {
                    process(data[i]);
                }
            }));
        }

        for (Future<?> future : futures) {
            try {
                future.get();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("ParallelSystem was interrupted", ex);
            } catch (ExecutionException ex) {
                throw new RuntimeException("ParallelSystem task failed: " + ex.getCause().getMessage(), ex.getCause());
            }
        }
    }

    /**
     * Called once per matched entity per tick, from a worker thread.
     * Follow the safety rules documented on the class.
     *
     * @param entityId the entity to process
     */
    protected abstract void process(int entityId);

    /** Returns the number of worker threads this system uses. */
    public int threadCount() {
        return threadCount;
    }

    @Override
    public void dispose() {
        pool.shutdown();
        super.dispose();
    }
}
