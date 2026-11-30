package com.zephai.ecs;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ZephGroupsTest {

    @Test
    void groupsSupportDynamicWaveMembershipAndBulkCleanup() {
        ZephWorld zw = new ZephWorld();

        int enemyA = zw.spawn().id();
        int enemyB = zw.spawn().id();
        int civilian = zw.spawn().id();

        zw.groups().add(enemyA, "wave-3-enemies", "collidable");
        zw.groups().add(enemyB, "wave-3-enemies");
        zw.groups().add(civilian, "civilians");

        assertTrue(zw.groups().contains(enemyA, "wave-3-enemies"));
        assertTrue(zw.groups().contains(enemyA, "collidable"));
        assertArrayEquals(new String[] {"wave-3-enemies", "collidable"}, zw.groups().groupsFor(enemyA));
        assertArrayEquals(new int[] {enemyA, enemyB}, zw.groups().entityIds("wave-3-enemies"));

        zw.groups().clear("collidable");
        assertFalse(zw.groups().contains(enemyA, "collidable"));
        assertTrue(zw.groups().contains(enemyA, "wave-3-enemies"));

        zw.groups().delete("wave-3-enemies");
        zw.tick();

        assertFalse(zw.isAlive(enemyA));
        assertFalse(zw.isAlive(enemyB));
        assertTrue(zw.isAlive(civilian));
        assertFalse(zw.groups().contains(civilian, "wave-3-enemies"));
        assertArrayEquals(new int[0], zw.groups().entityIds("wave-3-enemies"));

        zw.dispose();
    }
}
