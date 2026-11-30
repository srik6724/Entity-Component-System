package com.zephai.ecs;

import com.artemis.World;
import com.artemis.managers.GroupManager;
import com.artemis.utils.ImmutableBag;
import com.artemis.utils.ImmutableIntBag;

import java.util.Objects;

public final class ZephGroups {

    private final World world;
    private final GroupManager groupManager;

    ZephGroups(World world, GroupManager groupManager) {
        this.world = world;
        this.groupManager = groupManager;
    }

    public void add(int entityId, String... groups) {
        requireGroups(groups);
        groupManager.add(entityId, groups);
    }

    public void remove(int entityId, String... groups) {
        requireGroups(groups);
        groupManager.remove(entityId, groups);
    }

    public void removeFromAll(int entityId) {
        groupManager.removeFromAllGroups(entityId);
    }

    public boolean contains(int entityId, String group) {
        Objects.requireNonNull(group, "group must not be null");
        return groupManager.isInGroup(entityId, group);
    }

    public boolean hasAny(int entityId) {
        return groupManager.isInAnyGroup(entityId);
    }

    public String[] groupsFor(int entityId) {
        ImmutableBag<String> groups = groupManager.getGroups(entityId);
        String[] values = new String[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            values[i] = groups.get(i);
        }
        return values;
    }

    public int[] entityIds(String group) {
        Objects.requireNonNull(group, "group must not be null");
        ImmutableIntBag ids = groupManager.getEntityIds(group);
        int[] values = new int[ids.size()];
        for (int i = 0; i < ids.size(); i++) {
            values[i] = ids.get(i);
        }
        return values;
    }

    public int size(String group) {
        return entityIds(group).length;
    }

    public void clear(String group) {
        for (int entityId : entityIds(group)) {
            groupManager.remove(entityId, group);
        }
    }

    public void delete(String group) {
        for (int entityId : entityIds(group)) {
            world.delete(entityId);
        }
    }

    private static void requireGroups(String[] groups) {
        if (groups == null || groups.length == 0) {
            throw new IllegalArgumentException("at least one group is required");
        }
        for (String group : groups) {
            Objects.requireNonNull(group, "group must not be null");
        }
    }
}
