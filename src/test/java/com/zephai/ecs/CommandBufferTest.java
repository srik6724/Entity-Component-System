package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.annotations.Wire;
import com.artemis.systems.IteratingSystem;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class CommandBufferTest {

    /**
     * A system that injects CommandBuffer via @Wire and queues
     * a delete for every entity it processes.
     */
    public static class DeletingSystem extends IteratingSystem {

        @Wire
        private CommandBuffer commands;

        public DeletingSystem() {
            super(Aspect.all(Position.class, Velocity.class));
        }

        @Override
        protected void process(int entityId) {
            commands.delete(entityId);
        }
    }

    /**
     * A system that injects CommandBuffer and removes the Velocity
     * component from every entity it processes.
     */
    public static class VelocityStripperSystem extends IteratingSystem {

        @Wire
        private CommandBuffer commands;

        public VelocityStripperSystem() {
            super(Aspect.all(Position.class, Velocity.class));
        }

        @Override
        protected void process(int entityId) {
            commands.remove(entityId, Velocity.class);
        }
    }

    @Test
    void bufferedDeleteIsNotAppliedUntilEndOfTick() {
        CommandBuffer buffer = new CommandBuffer();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), buffer)
            .build());

        int id = zw.spawn().with(Position.class, p -> p.x = 1f).id();
        zw.tick(0f); // flush entity into subscriptions

        assertTrue(zw.isAlive(id));

        buffer.delete(id);

        // Entity is still alive — the command has not been applied yet.
        assertTrue(zw.isAlive(id));
        assertEquals(1, buffer.pendingCount());

        zw.tick(0f); // CommandBuffer.processSystem() runs and flushes

        assertFalse(zw.isAlive(id));
        assertEquals(0, buffer.pendingCount());

        zw.dispose();
    }

    @Test
    void bufferedRemoveIsNotAppliedUntilEndOfTick() {
        CommandBuffer buffer = new CommandBuffer();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), buffer)
            .build());

        int id = zw.spawn()
            .with(Position.class, p -> p.x = 5f)
            .with(Velocity.class, v -> v.vx = 1f)
            .id();
        zw.tick(0f);

        assertTrue(zw.mapperFor(Velocity.class).has(id));

        buffer.remove(id, Velocity.class);

        // Component still present — not applied yet.
        assertTrue(zw.mapperFor(Velocity.class).has(id));

        zw.tick(0f);

        assertFalse(zw.mapperFor(Velocity.class).has(id));
        // Position is untouched
        assertEquals(5f, zw.mapperFor(Position.class).get(id).x);

        zw.dispose();
    }

    @Test
    void multipleCommandsAllFlushedInSameTick() {
        CommandBuffer buffer = new CommandBuffer();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), buffer)
            .build());

        int a = zw.spawn().with(Position.class, p -> {}).id();
        int b = zw.spawn().with(Position.class, p -> {}).id();
        int c = zw.spawn().with(Position.class, p -> {}).id();
        zw.tick(0f);

        assertEquals(3, zw.metrics().getActiveEntities());

        buffer.delete(a);
        buffer.delete(b);
        buffer.delete(c);

        assertEquals(3, buffer.pendingCount());

        zw.tick(0f);

        assertFalse(zw.isAlive(a));
        assertFalse(zw.isAlive(b));
        assertFalse(zw.isAlive(c));
        assertEquals(0, zw.metrics().getActiveEntities());

        zw.dispose();
    }

    @Test
    void systemCanInjectAndUseCommandBufferViaWire() {
        CommandBuffer buffer = new CommandBuffer();
        DeletingSystem deleter = new DeletingSystem();

        // CommandBuffer must be registered before systems that @Wire it,
        // so Artemis can resolve the injection.
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), buffer, deleter)
            .build());

        int id = zw.spawn()
            .with(Position.class, p -> {})
            .with(Velocity.class, v -> {})
            .id();
        zw.tick(0f); // entity enters DeletingSystem's subscription

        assertTrue(zw.isAlive(id));

        zw.tick(0f); // DeletingSystem queues delete; CommandBuffer flushes it

        assertFalse(zw.isAlive(id));

        zw.dispose();
    }

    @Test
    void commandBufferDoesNotInterfereWithEntitiesItWasNotAskedToTouch() {
        CommandBuffer buffer = new CommandBuffer();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new MetricsManager(), buffer)
            .build());

        int keep = zw.spawn().with(Position.class, p -> p.x = 99f).id();
        int remove = zw.spawn().with(Position.class, p -> p.x = 0f).id();
        zw.tick(0f);

        buffer.delete(remove);
        zw.tick(0f);

        assertTrue(zw.isAlive(keep));
        assertEquals(99f, zw.mapperFor(Position.class).get(keep).x);
        assertFalse(zw.isAlive(remove));

        zw.dispose();
    }
}
