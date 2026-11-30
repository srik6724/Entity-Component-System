package com.zephai.ecs;

import com.artemis.Component;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WorldJsonSerializerTest {

    public static class ArrayComponent extends Component {
        public int[] ids = new int[0];
        public float[] weights = new float[0];
        public String[] tags = new String[0];
    }

    public static class UnsupportedFieldComponent extends Component {
        public float value = 7f;
        public Object blob = new Object(); // not serializable — should be skipped
    }

    @Test
    void worldSnapshotJsonRoundTripsGenericComponentData() {
        ZephWorld source = new ZephWorld();

        int aliveId = source.spawn()
            .with(Position.class, p -> {
                p.x = 3.5f;
                p.y = -2f;
            })
            .with(Velocity.class, v -> {
                v.vx = 1.25f;
                v.vy = 0.5f;
            })
            .with(StateMachine.class, s -> s.current = "WAITING")
            .with(Health.class, h -> h.hp = 9)
            .id();

        int deletedId = source.spawn()
            .with(TimedLife.class, t -> t.remaining = 1f)
            .id();
        source.raw().delete(deletedId);
        source.tick(0f);

        String json = source.snapshotJson();
        assertTrue(json.contains("\"entities\""));
        assertTrue(json.contains(Position.class.getName()));
        assertFalse(json.contains("\"id\":" + deletedId));

        ZephWorld restored = new ZephWorld();
        Map<Integer, Integer> idMapping = restored.loadSnapshotJson(json);
        int restoredId = idMapping.get(aliveId);

        Position position = restored.mapperFor(Position.class).get(restoredId);
        Velocity velocity = restored.mapperFor(Velocity.class).get(restoredId);
        StateMachine stateMachine = restored.mapperFor(StateMachine.class).get(restoredId);
        Health health = restored.mapperFor(Health.class).get(restoredId);

        assertTrue(restored.isAlive(restoredId));
        assertEquals(3.5f, position.x);
        assertEquals(-2f, position.y);
        assertEquals(1.25f, velocity.vx);
        assertEquals(0.5f, velocity.vy);
        assertEquals("WAITING", stateMachine.current);
        assertEquals(9, health.hp);
        assertEquals(1, restored.metrics().getActiveEntities());

        source.dispose();
        restored.dispose();
    }

    @Test
    void arrayFieldsRoundTripThroughSnapshot() {
        ZephWorld source = new ZephWorld();

        int id = source.spawn()
            .with(ArrayComponent.class, a -> {
                a.ids = new int[]{10, 20, 30};
                a.weights = new float[]{0.5f, 1.0f};
                a.tags = new String[]{"hero", "player"};
            })
            .id();

        source.tick(0f);

        ZephWorld restored = new ZephWorld();
        Map<Integer, Integer> idMapping = restored.loadSnapshotJson(source.snapshotJson());
        ArrayComponent a = restored.mapperFor(ArrayComponent.class).get(idMapping.get(id));

        assertArrayEquals(new int[]{10, 20, 30}, a.ids);
        assertArrayEquals(new float[]{0.5f, 1.0f}, a.weights, 0.0001f);
        assertArrayEquals(new String[]{"hero", "player"}, a.tags);

        source.dispose();
        restored.dispose();
    }

    @Test
    void unsupportedFieldTypesAreSkippedWithoutThrowing() {
        ZephWorld source = new ZephWorld();

        int id = source.spawn()
            .with(UnsupportedFieldComponent.class, c -> c.value = 42f)
            .id();

        source.tick(0f);

        ZephWorld restored = new ZephWorld();
        Map<Integer, Integer> idMapping = restored.loadSnapshotJson(source.snapshotJson());
        UnsupportedFieldComponent c = restored.mapperFor(UnsupportedFieldComponent.class).get(idMapping.get(id));

        // Serializable field is preserved; unsupported field (blob) is silently skipped
        assertEquals(42f, c.value);

        source.dispose();
        restored.dispose();
    }
}
