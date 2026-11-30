package com.zephai.ecs;

import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.artemis.EntityTransmuter;
import com.artemis.EntityTransmuterFactory;
import com.artemis.World;
import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EntityTransmuterTest {

    public static class Pending extends Component {}

    public static class Active extends Component {}

    public static final class AgentStateTransmuters {
        private final EntityTransmuter activate;
        private final EntityTransmuter freeze;
        private final EntityTransmuter thaw;

        public AgentStateTransmuters(World world) {
            activate = new EntityTransmuterFactory(world)
                .add(Active.class)
                .remove(Pending.class)
                .build();

            freeze = new EntityTransmuterFactory(world)
                .add(Frozen.class)
                .build();

            thaw = new EntityTransmuterFactory(world)
                .remove(Frozen.class)
                .build();
        }

        public void activate(int entityId) {
            activate.transmute(entityId);
        }

        public void freeze(int entityId) {
            freeze.transmute(entityId);
        }

        public void thaw(int entityId) {
            thaw.transmute(entityId);
        }
    }

    @Test
    void transmutersApplyCommonStateTransitions() {
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder().build());
        AgentStateTransmuters transmuters = new AgentStateTransmuters(zw.raw());

        int id = zw.spawn()
            .with(Pending.class, p -> {})
            .id();

        transmuters.activate(id);
        transmuters.freeze(id);

        ComponentMapper<Pending> pending = zw.mapperFor(Pending.class);
        ComponentMapper<Active> active = zw.mapperFor(Active.class);
        ComponentMapper<Frozen> frozen = zw.mapperFor(Frozen.class);

        assertFalse(pending.has(id));
        assertTrue(active.has(id));
        assertTrue(frozen.has(id));

        transmuters.thaw(id);
        assertFalse(frozen.has(id));

        zw.dispose();
    }
}
