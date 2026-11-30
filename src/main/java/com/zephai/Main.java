package com.zephai;

import com.artemis.Component;
import com.artemis.ComponentMapper;
import com.zephai.ecs.ZephWorld;

public class Main {

    // Fields must be public — components are plain data bags.
    // Private fields force getter/setter calls on every access,
    // which adds up badly when touching 100k entities per frame.
    public static class Position extends Component {
        public Position() {}
        public int x;
        public int y;
    }

    public static class Velocity extends Component {
        public Velocity() {}
        public float vx;
        public float vy;
    }

    static final int COUNT = 100_000;

    public static void main(String[] args) {
        ZephWorld zw = new ZephWorld();

        // Get mappers once — reuse them for every entity.
        // Calling getMapper() inside a loop would re-do a lookup each time.
        ComponentMapper<Position> pm = zw.mapperFor(Position.class);
        ComponentMapper<Velocity> vm = zw.mapperFor(Velocity.class);

        long start = System.currentTimeMillis();

        // ArchetypeBuilder pre-allocates storage for Position + Velocity
        // across all 100k entities before the loop starts.
        // Each world.create(archetype) call is then a simple array slot assignment
        // instead of a full edit/create cycle per component.
        zw.spawnBatch(COUNT, id -> {
            pm.get(id).x  = id;       // unique x per entity
            pm.get(id).y  = 0;
            vm.get(id).vx = 1.0f;
            vm.get(id).vy = 0.5f;
        }, Position.class, Velocity.class);

        long ms = System.currentTimeMillis() - start;
        System.out.printf("Spawned %,d entities in %d ms%n", COUNT, ms);

        zw.dispose();
    }
}
