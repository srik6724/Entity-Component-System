package com.zephai.ecs;

import com.artemis.Aspect;
import com.artemis.BaseSystem;
import com.artemis.Component;
import com.artemis.EntitySubscription;
import com.artemis.WorldConfigurationBuilder;
import com.artemis.utils.IntBag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class SubscriptionListenerTest {

    public static class Observed extends Component {}

    public static class TrackingSystem extends BaseSystem {

        private int inserted;
        private int removed;

        @Override
        protected void initialize() {
            EntitySubscription subscription = world.getAspectSubscriptionManager()
                .get(Aspect.all(Observed.class));

            subscription.addSubscriptionListener(new EntitySubscription.SubscriptionListener() {
                @Override
                public void inserted(IntBag entities) {
                    inserted += entities.size();
                }

                @Override
                public void removed(IntBag entities) {
                    removed += entities.size();
                }
            });
        }

        @Override
        protected void processSystem() {}
    }

    @Test
    void subscriptionListenersSeeEntitiesEnterAndLeaveAnAspect() {
        TrackingSystem tracking = new TrackingSystem();
        ZephWorld zw = new ZephWorld(new WorldConfigurationBuilder()
            .with(tracking)
            .build());

        int id = zw.spawn().with(Observed.class, o -> {}).id();
        zw.tick();

        zw.remove(id, Observed.class);
        zw.tick();

        assertEquals(1, tracking.inserted);
        assertEquals(1, tracking.removed);
        zw.dispose();
    }
}
