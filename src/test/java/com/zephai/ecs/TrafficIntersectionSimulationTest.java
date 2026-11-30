package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.EntitySubscription;
import com.artemis.EntityTransmuter;
import com.artemis.EntityTransmuterFactory;
import com.artemis.PooledComponent;
import com.artemis.World;
import com.artemis.WorldConfiguration;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.annotations.Wire;
import com.artemis.systems.IteratingSystem;
import com.artemis.utils.IntBag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TrafficIntersectionSimulationTest {

    private static final float STOP_LINE_X = 10f;
    private static final float EXIT_X = 15f;
    private static final int EVENT_LIGHT_CHANGED = 1;
    private static final int EVENT_VEHICLE_PASSED = 2;

    public static class Position extends Component {
        public float x;
    }

    public static class Velocity extends Component {
        public float vx;
    }

    public static class Vehicle extends Component {}

    public static class TrafficLight extends Component {}

    public static class GreenSignal extends Component {}

    public static class RedSignal extends Component {}

    public static class ApproachingIntersection extends Component {}

    public static class PassedIntersection extends Component {}

    public static class WaitingAtRed extends Component {}

    public static class TrafficEvent extends PooledComponent {
        public int code;

        @Override
        protected void reset() {
            code = 0;
        }
    }

    public static final class TrafficStateTransmuters {
        private final EntityTransmuter lightToRed;
        private final EntityTransmuter lightToGreen;
        private final EntityTransmuter stopVehicle;
        private final EntityTransmuter releaseVehicle;
        private final EntityTransmuter markPassed;

        public TrafficStateTransmuters(World world) {
            lightToRed = new EntityTransmuterFactory(world)
                .add(RedSignal.class)
                .remove(GreenSignal.class)
                .build();

            lightToGreen = new EntityTransmuterFactory(world)
                .add(GreenSignal.class)
                .remove(RedSignal.class)
                .build();

            stopVehicle = new EntityTransmuterFactory(world)
                .add(Frozen.class)
                .add(WaitingAtRed.class)
                .build();

            releaseVehicle = new EntityTransmuterFactory(world)
                .remove(Frozen.class)
                .remove(WaitingAtRed.class)
                .build();

            markPassed = new EntityTransmuterFactory(world)
                .add(PassedIntersection.class)
                .remove(ApproachingIntersection.class)
                .remove(Frozen.class)
                .remove(WaitingAtRed.class)
                .build();
        }

        public void switchToRed(int entityId) {
            lightToRed.transmute(entityId);
        }

        public void switchToGreen(int entityId) {
            lightToGreen.transmute(entityId);
        }

        public void stopVehicle(int entityId) {
            stopVehicle.transmute(entityId);
        }

        public void releaseVehicle(int entityId) {
            releaseVehicle.transmute(entityId);
        }

        public void markPassed(int entityId) {
            markPassed.transmute(entityId);
        }
    }

    public static class ContextAdvancingSystem extends BaseSystem {

        @Wire
        private SimulationContext context;

        @Override
        protected void processSystem() {
            context.advance(world.getDelta());
        }
    }

    public static class VehicleSpawnSystem extends IteratingSystem {

        public VehicleSpawnSystem() {
            super(Aspect.all(Vehicle.class, OnSpawn.class));
        }

        @Override
        protected void process(int entityId) {
            world.edit(entityId).create(ApproachingIntersection.class);
            world.edit(entityId).remove(OnSpawn.class);
        }
    }

    public static class TrafficLightSystem extends IteratingSystem {

        private ComponentMapper<Cooldown> cooldowns;
        private ComponentMapper<GreenSignal> greenSignals;
        private ComponentMapper<TrafficEvent> trafficEvents;
        private TrafficStateTransmuters transmuters;

        public TrafficLightSystem() {
            super(Aspect.all(TrafficLight.class, Cooldown.class).one(GreenSignal.class, RedSignal.class));
        }

        @Override
        protected void initialize() {
            transmuters = new TrafficStateTransmuters(world);
        }

        @Override
        protected void process(int entityId) {
            Cooldown cooldown = cooldowns.get(entityId);
            if (!cooldown.ready) {
                return;
            }

            if (greenSignals.has(entityId)) {
                transmuters.switchToRed(entityId);
                cooldown.remaining = 2.0f;
            } else {
                transmuters.switchToGreen(entityId);
                cooldown.remaining = 2.0f;
            }

            cooldown.ready = false;
            trafficEvents.create(entityId).code = EVENT_LIGHT_CHANGED;
        }
    }

    public static class VehicleSignalControlSystem extends IteratingSystem {

        private ComponentMapper<Position> positions;
        private ComponentMapper<RedSignal> redSignals;
        private EntityKeyIndexManager keyIndex;
        private TrafficStateTransmuters transmuters;

        public VehicleSignalControlSystem() {
            super(Aspect.all(Vehicle.class, ApproachingIntersection.class, Position.class));
        }

        @Override
        protected void initialize() {
            keyIndex = world.getSystem(EntityKeyIndexManager.class);
            transmuters = new TrafficStateTransmuters(world);
        }

        @Override
        protected void process(int entityId) {
            Integer lightId = keyIndex.getEntityId("main-light");
            if (lightId == null) {
                return;
            }

            if (redSignals.has(lightId) && positions.get(entityId).x < STOP_LINE_X) {
                transmuters.stopVehicle(entityId);
            } else {
                transmuters.releaseVehicle(entityId);
            }
        }
    }

    public static class VehicleMovementSystem extends IteratingSystem {

        private ComponentMapper<Position> positions;
        private ComponentMapper<Velocity> velocities;
        private ComponentMapper<ApproachingIntersection> approaching;
        private ComponentMapper<TrafficEvent> trafficEvents;
        private TrafficStateTransmuters transmuters;

        public VehicleMovementSystem() {
            super(Aspect.all(Vehicle.class, Position.class, Velocity.class).exclude(Frozen.class));
        }

        @Override
        protected void initialize() {
            transmuters = new TrafficStateTransmuters(world);
        }

        @Override
        protected void process(int entityId) {
            Position position = positions.get(entityId);
            position.x += velocities.get(entityId).vx * world.getDelta();

            if (approaching.has(entityId) && position.x >= EXIT_X) {
                transmuters.markPassed(entityId);
                trafficEvents.create(entityId).code = EVENT_VEHICLE_PASSED;
            }
        }
    }

    public static class TrafficEventCollectorSystem extends IteratingSystem {

        private ComponentMapper<TrafficEvent> trafficEvents;
        private int lightChanges;
        private int vehiclesPassed;

        public TrafficEventCollectorSystem() {
            super(Aspect.all(TrafficEvent.class));
        }

        @Override
        protected void process(int entityId) {
            TrafficEvent event = trafficEvents.get(entityId);
            if (event.code == EVENT_LIGHT_CHANGED) {
                lightChanges++;
            } else if (event.code == EVENT_VEHICLE_PASSED) {
                vehiclesPassed++;
            }

            world.edit(entityId).remove(TrafficEvent.class);
        }
    }

    public static class QueueTrackingSystem extends BaseSystem {

        private int currentQueue;
        private int maxQueue;

        @Override
        protected void initialize() {
            EntitySubscription subscription = world.getAspectSubscriptionManager()
                .get(Aspect.all(Vehicle.class, WaitingAtRed.class));

            subscription.addSubscriptionListener(new EntitySubscription.SubscriptionListener() {
                @Override
                public void inserted(IntBag entities) {
                    currentQueue += entities.size();
                    maxQueue = Math.max(maxQueue, currentQueue);
                }

                @Override
                public void removed(IntBag entities) {
                    currentQueue -= entities.size();
                }
            });
        }

        @Override
        protected void processSystem() {}
    }

    @Test
    void trafficIntersectionUsesCoreEcsPatternsTogether() {
        SimulationContext context = new SimulationContext();
        EntityKeyIndexManager indexManager = new EntityKeyIndexManager();
        MetricsManager metricsManager = new MetricsManager();
        TrafficEventCollectorSystem eventCollector = new TrafficEventCollectorSystem();
        QueueTrackingSystem queueTracker = new QueueTrackingSystem();

        WorldConfiguration config = new WorldConfigurationBuilder()
            .alwaysDelayComponentRemoval(true)
            .with(
                indexManager,
                metricsManager,
                new ContextAdvancingSystem(),
                new CooldownSystem(),
                new VehicleSpawnSystem(),
                new TrafficLightSystem(),
                new VehicleSignalControlSystem(),
                new VehicleMovementSystem(),
                eventCollector,
                queueTracker,
                new TimedLifeSystem()
            )
            .build()
            .register(context);

        ZephWorld zw = new ZephWorld(config);

        int lightId = zw.spawn()
            .with(EntityKey.class, key -> key.value = "main-light")
            .with(TrafficLight.class, light -> {})
            .with(GreenSignal.class, green -> {})
            .with(Cooldown.class, cooldown -> {
                cooldown.remaining = 1.0f;
                cooldown.ready = false;
            })
            .id();

        int vehicleId = zw.spawn()
            .with(EntityKey.class, key -> key.value = "car-1")
            .with(Vehicle.class, vehicle -> {})
            .with(Position.class, position -> position.x = 0f)
            .with(Velocity.class, velocity -> velocity.vx = 10f)
            .with(OnSpawn.class, onSpawn -> {})
            .id();

        int alertId = zw.spawn()
            .with(TimedLife.class, timedLife -> timedLife.remaining = 0.5f)
            .id();

        zw.tick(0.5f);

        assertEquals(lightId, indexManager.getEntityId("main-light"));
        assertFalse(zw.mapperFor(OnSpawn.class).has(vehicleId));
        assertTrue(zw.mapperFor(ApproachingIntersection.class).has(vehicleId));
        assertEquals(5f, zw.mapperFor(Position.class).get(vehicleId).x);
        assertFalse(zw.isAlive(alertId));

        zw.tick(0.5f);

        assertTrue(zw.mapperFor(RedSignal.class).has(lightId));
        assertTrue(zw.mapperFor(Frozen.class).has(vehicleId));
        assertTrue(zw.mapperFor(WaitingAtRed.class).has(vehicleId));
        assertEquals(5f, zw.mapperFor(Position.class).get(vehicleId).x);

        zw.tick(1.0f);

        assertEquals(5f, zw.mapperFor(Position.class).get(vehicleId).x);
        assertEquals(1, queueTracker.maxQueue);

        zw.tick(1.0f);

        assertTrue(zw.mapperFor(GreenSignal.class).has(lightId));
        assertFalse(zw.mapperFor(Frozen.class).has(vehicleId));
        assertFalse(zw.mapperFor(WaitingAtRed.class).has(vehicleId));
        assertEquals(15f, zw.mapperFor(Position.class).get(vehicleId).x);
        assertTrue(zw.mapperFor(PassedIntersection.class).has(vehicleId));

        assertEquals(2, eventCollector.lightChanges);
        assertEquals(1, eventCollector.vehiclesPassed);
        assertEquals(4L, context.tick);
        assertEquals(3.0f, context.elapsedSeconds);
        assertEquals(2, metricsManager.getActiveEntities());
        assertEquals(3L, metricsManager.getTotalAdded());
        assertEquals(1L, metricsManager.getTotalDeleted());

        zw.dispose();
    }
}
