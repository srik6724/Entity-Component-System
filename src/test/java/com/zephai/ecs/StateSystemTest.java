package com.zephai.ecs;

import com.artemis.WorldConfigurationBuilder;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class StateSystemTest {

    @Test
    void stateSystemAdvancesGenericStateMachineUsingCooldown() {
        StateSystem stateSystem = new StateSystem((world, entityId, current) -> switch (current) {
            case "GREEN" -> StateTransition.to("YELLOW", 1.0f);
            case "YELLOW" -> StateTransition.to("RED", 2.0f);
            default -> null;
        });

        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(new CooldownSystem(), stateSystem)
            .build());

        int id = zw.spawn()
            .with(StateMachine.class, state -> state.current = "GREEN")
            .with(Cooldown.class, cooldown -> {
                cooldown.remaining = 0f;
                cooldown.ready = true;
            })
            .id();

        zw.tick(0f);

        StateMachine machine = zw.mapperFor(StateMachine.class).get(id);
        Cooldown cooldown = zw.mapperFor(Cooldown.class).get(id);
        assertEquals("YELLOW", machine.current);
        assertEquals(1.0f, cooldown.remaining);

        cooldown.ready = true;
        zw.tick(0f);

        assertEquals("RED", machine.current);
        assertEquals(2.0f, cooldown.remaining);

        zw.dispose();
    }
}
