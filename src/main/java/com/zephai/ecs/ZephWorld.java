package com.zephai.ecs;

import com.artemis.Archetype;
import com.artemis.ArchetypeBuilder;
import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.World;
import com.artemis.WorldConfiguration;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.managers.GroupManager;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The primary entry point for ZephAI ECS.
 *
 * <p>ZephWorld wraps Artemis ODB and exposes a clean, stable API for entity
 * lifecycle management, component access, and world simulation. Artemis
 * internals are intentionally hidden — most applications should never need
 * to import {@code com.artemis} directly.
 *
 * <h2>Quick start</h2>
 * <pre>{@code
 *   ZephWorld zw = new ZephWorld();
 *
 *   int id = zw.spawn()
 *       .with(Position.class, p -> { p.x = 0; p.y = 0; })
 *       .with(Velocity.class, v -> { v.vx = 1; v.vy = 0; })
 *       .id();
 *
 *   zw.tick(0.016f); // advance 16 ms
 * }</pre>
 *
 * <h2>Custom systems</h2>
 * <pre>{@code
 *   ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
 *       .with(new MetricsManager(), new MovementSystem(), new DeathSystem())
 *       .build());
 * }</pre>
 *
 * <p><b>Thread safety:</b> ZephWorld is <em>not</em> thread-safe. All calls
 * must be made from the same thread.
 */
public final class ZephWorld {

    private final World world;
    private final MetricsManager metricsManager;
    private final ZephGroups groups;

    // -------------------------------------------------------------------------
    // Construction
    // -------------------------------------------------------------------------

    /**
     * Creates a minimal world with no systems.
     * A {@link MetricsManager} is registered automatically.
     * Safe mid-iteration component removal is enabled by default.
     */
    public ZephWorld() {
        this.world = new World(new WorldConfigurationBuilder()
            .alwaysDelayComponentRemoval(true)
            .with(new MetricsManager(), new GroupManager())
            .build());
        this.metricsManager = world.getSystem(MetricsManager.class);
        this.groups = new ZephGroups(world, world.getSystem(GroupManager.class));
    }

    /**
     * Creates a world from a pre-built {@link WorldConfiguration}.
     *
     * <p>Use this constructor when you need to register systems, managers, or
     * services. Include {@link MetricsManager} in your configuration if you
     * intend to call {@link #metrics()}.
     *
     * <pre>{@code
     *   ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
     *       .with(new MetricsManager(), new MovementSystem())
     *       .build());
     * }</pre>
     */
    public ZephWorld(WorldConfiguration config) {
        WorldConfiguration worldConfig = Objects.requireNonNull(config, "config must not be null");
        try {
            worldConfig.setSystem(new GroupManager());
        } catch (RuntimeException ignored) {
            // Reuse the caller's GroupManager if one was already configured.
        }
        this.world = new World(worldConfig);
        this.metricsManager = world.getSystem(MetricsManager.class);
        this.groups = new ZephGroups(world, world.getSystem(GroupManager.class));
    }

    // -------------------------------------------------------------------------
    // Entity lifecycle
    // -------------------------------------------------------------------------

    /**
     * Begins building a new entity. Call {@link EntityBuilder#id()} to
     * finalise and obtain the entity ID.
     */
    public EntityBuilder spawn() {
        return new EntityBuilder(world, world.create());
    }

    /**
     * Deletes an entity and all of its components.
     * The entity ID may be recycled for a future entity.
     *
     * @param entityId the entity to delete
     */
    public void delete(int entityId) {
        world.delete(entityId);
    }

    /**
     * Removes a single component from an entity without deleting the entity.
     *
     * @param entityId the target entity
     * @param type     the component class to remove; must not be null
     */
    public void remove(int entityId, Class<? extends Component> type) {
        Objects.requireNonNull(type, "component type must not be null");
        world.edit(entityId).remove(type);
    }

    /**
     * Returns true if the entity currently exists in the world.
     *
     * @param entityId the entity to check
     */
    public boolean isAlive(int entityId) {
        return world.getEntityManager().isActive(entityId);
    }

    // -------------------------------------------------------------------------
    // Simulation
    // -------------------------------------------------------------------------

    /**
     * Advances the simulation by one frame with the given elapsed time.
     *
     * @param deltaSeconds seconds elapsed since the last tick; must be &gt;= 0
     * @throws IllegalArgumentException if deltaSeconds is negative
     */
    public void tick(float deltaSeconds) {
        if (deltaSeconds < 0) {
            throw new IllegalArgumentException(
                "deltaSeconds must be >= 0, got: " + deltaSeconds);
        }
        world.setDelta(deltaSeconds);
        world.process();
    }

    /**
     * Advances the simulation by one frame without updating delta time.
     * Equivalent to calling {@code tick(0f)}.
     */
    public void tick() {
        world.process();
    }

    // -------------------------------------------------------------------------
    // Component access
    // -------------------------------------------------------------------------

    /**
     * Returns a {@link ComponentMapper} for fast, direct component access.
     * Fetch the mapper once and reuse it — do not call this inside a loop.
     *
     * @param type the component class; must not be null
     */
    public <C extends Component> ComponentMapper<C> mapperFor(Class<C> type) {
        Objects.requireNonNull(type, "component type must not be null");
        return world.getMapper(type);
    }

    // -------------------------------------------------------------------------
    // Batch creation
    // -------------------------------------------------------------------------

    /**
     * Creates {@code count} entities that all share the same component layout,
     * then calls {@code initializer} once per entity for field setup.
     *
     * <p>This is significantly faster than calling {@link #spawn()} in a loop
     * because {@link ArchetypeBuilder} pre-allocates component storage for all
     * entities at once.
     *
     * <pre>{@code
     *   ComponentMapper<Position> pm = zw.mapperFor(Position.class);
     *   zw.spawnBatch(100_000, id -> pm.get(id).x = id, Position.class);
     * }</pre>
     *
     * @param count       number of entities to create; must be &gt;= 0
     * @param initializer called once per entity with its ID; must not be null
     * @param types       component types to attach to every entity; must not be empty
     * @throws IllegalArgumentException if count is negative or types is empty
     */
    @SafeVarargs
    public final void spawnBatch(int count,
                                 Consumer<Integer> initializer,
                                 Class<? extends Component>... types) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        Objects.requireNonNull(initializer, "initializer must not be null");
        if (types == null || types.length == 0) {
            throw new IllegalArgumentException("at least one component type is required");
        }

        ArchetypeBuilder ab = new ArchetypeBuilder();
        for (Class<? extends Component> type : types) {
            ab.add(type);
        }
        Archetype archetype = ab.build(world);

        for (int i = 0; i < count; i++) {
            initializer.accept(world.create(archetype));
        }
    }

    // -------------------------------------------------------------------------
    // Serialization
    // -------------------------------------------------------------------------

    /**
     * Returns a JSON string representing all active entities and their
     * public component fields. Only primitive fields, Strings, and enums
     * are included.
     *
     * @see #loadSnapshotJson(String)
     */
    public String snapshotJson() {
        return WorldJsonSerializer.snapshot(world);
    }

    /**
     * Clears the world and restores its state from a JSON snapshot.
     * Returns a mapping from old entity IDs (in the snapshot) to new entity IDs.
     *
     * @param json a snapshot produced by {@link #snapshotJson()}; must not be null
     * @throws IllegalArgumentException if the JSON is malformed or contains unknown component types
     * @see #snapshotJson()
     */
    public Map<Integer, Integer> loadSnapshotJson(String json) {
        return WorldJsonSerializer.load(world, json);
    }

    // -------------------------------------------------------------------------
    // Diagnostics
    // -------------------------------------------------------------------------

    /**
     * Returns the world-level metrics tracker.
     *
     * @throws IllegalStateException if {@link MetricsManager} was not included
     *                               in the {@link WorldConfiguration} passed to
     *                               the constructor
     */
    public MetricsManager metrics() {
        if (metricsManager == null) {
            throw new IllegalStateException(
                "MetricsManager is not registered. " +
                "Add it to your WorldConfigurationBuilder: .with(new MetricsManager(), ...)");
        }
        return metricsManager;
    }

    /**
     * Returns the int-ID group facade backed by Artemis GroupManager.
     *
     * <p>Useful for dynamic runtime grouping and bulk operations like deleting
     * all entities in a spawned wave without introducing marker components.
     */
    public ZephGroups groups() {
        return groups;
    }

    // -------------------------------------------------------------------------
    // Escape hatch
    // -------------------------------------------------------------------------

    /**
     * Returns the underlying Artemis {@link World} for advanced use cases not
     * covered by this API.
     *
     * <p><b>Caution:</b> direct use of the Artemis world bypasses ZephAI ECS
     * conventions. Prefer adding methods to {@link ZephWorld} over calling
     * this repeatedly in application code.
     */
    public World raw() {
        return world;
    }

    // -------------------------------------------------------------------------
    // Shutdown
    // -------------------------------------------------------------------------

    /** Releases all Artemis world resources. Call once when done. */
    public void dispose() {
        world.dispose();
    }

    // -------------------------------------------------------------------------
    // EntityBuilder
    // -------------------------------------------------------------------------

    /**
     * Fluent builder for constructing an entity with an initial set of components.
     * Obtain an instance via {@link ZephWorld#spawn()}.
     */
    public static final class EntityBuilder {

        private final World world;
        private final int entityId;

        private EntityBuilder(World world, int entityId) {
            this.world = world;
            this.entityId = entityId;
        }

        /**
         * Attaches a component of the given type to this entity and passes it
         * to {@code init} for field initialisation.
         *
         * @param type the component class to attach
         * @param init initialiser lambda; may be null to use default field values
         */
        public <C extends Component> EntityBuilder with(Class<C> type, Consumer<C> init) {
            C c = world.edit(entityId).create(type);
            if (init != null) init.accept(c);
            return this;
        }

        /** Finalises the entity and returns its ID. */
        public int id() {
            return entityId;
        }
    }
}
