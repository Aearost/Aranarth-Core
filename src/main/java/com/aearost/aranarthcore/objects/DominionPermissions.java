package com.aearost.aranarthcore.objects;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Holds the configurable permission sets for each DominionRank, including both member ranks
 * (NEWCOMER, CITIZEN, LIEUTENANT, LEADER) and inter-dominion relation ranks
 * (ALLIED, TRUCED, NEUTRAL, WANDERER, ENEMIED).
 */
public class DominionPermissions {

    /** Permissions added after Dominions were first saved, which older saves get at their default setting. */
    private static final List<DominionPermission> ADDED_PERMISSIONS = List.of(DominionPermission.PLACED_FOOD);

    private final Map<DominionRank, Set<DominionPermission>> permissions;

    /**
     * Creates a new DominionPermissions with the given permission map.
     *
     * @param permissions The permissions per rank (covers both member ranks and relation ranks).
     */
    public DominionPermissions(Map<DominionRank, Set<DominionPermission>> permissions) {
        this.permissions = permissions;
    }

    /**
     * Creates a new DominionPermissions with server defaults.
     * Members and allies default to full interaction access.
     * Newcomers, enemies, neutrals, wanderers, and truced have no interaction access.
     *
     * @return A new DominionPermissions instance with default values.
     */
    public static DominionPermissions createDefaults() {
        Map<DominionRank, Set<DominionPermission>> perms = new EnumMap<>(DominionRank.class);

        Set<DominionPermission> fullInteraction = Set.of(
                DominionPermission.DOOR, DominionPermission.BUTTON, DominionPermission.FENCE_GATE,
                DominionPermission.TRAPDOOR, DominionPermission.LEVER, DominionPermission.PRESSURE_PLATE,
                DominionPermission.CONTAINER, DominionPermission.MISC_INTERACT,
                DominionPermission.ARMOR_STAND, DominionPermission.ITEM_FRAME, DominionPermission.VILLAGER,
                DominionPermission.PLACED_FOOD
        );

        // LEADER gets all permissions
        perms.put(DominionRank.LEADER, new HashSet<>(Arrays.asList(DominionPermission.values())));

        // LIEUTENANT gets most permissions - excluded: WITHDRAW
        Set<DominionPermission> lieutenantPerms = new HashSet<>(fullInteraction);
        lieutenantPerms.addAll(Arrays.asList(
                DominionPermission.BUILD, DominionPermission.LOCK_CONTAINER,
                DominionPermission.HOME, DominionPermission.OUTPOST_HOME, DominionPermission.FOOD,
                DominionPermission.RESOURCES, DominionPermission.INVITE, DominionPermission.REMOVE_MEMBER,
                DominionPermission.SURRENDER, DominionPermission.REBEL, DominionPermission.RETREAT,
                DominionPermission.MANAGE_OUTPOSTS, DominionPermission.MANAGE_DEFENDERS,
                DominionPermission.MANAGE_REGIONS
        ));
        perms.put(DominionRank.LIEUTENANT, lieutenantPerms);

        // CITIZEN gets basic permissions
        Set<DominionPermission> citizenPerms = new HashSet<>(fullInteraction);
        citizenPerms.addAll(Arrays.asList(
                DominionPermission.BUILD, DominionPermission.LOCK_CONTAINER,
                DominionPermission.HOME, DominionPermission.OUTPOST_HOME, DominionPermission.FOOD
        ));
        perms.put(DominionRank.CITIZEN, citizenPerms);

        // NEWCOMER gets very restricted permissions - no interaction
        perms.put(DominionRank.NEWCOMER, new HashSet<>(List.of(
                DominionPermission.HOME, DominionPermission.OUTPOST_HOME
        )));

        // ALLIED dominions get full interaction access, building rights, and home access
        Set<DominionPermission> alliedPerms = new HashSet<>(fullInteraction);
        alliedPerms.add(DominionPermission.HOME);
        alliedPerms.add(DominionPermission.OUTPOST_HOME);
        perms.put(DominionRank.ALLIED, alliedPerms);

        // Truced - no access by default
        perms.put(DominionRank.TRUCED, new HashSet<>());

        // Neutral - no access by default
        perms.put(DominionRank.NEUTRAL, new HashSet<>());

        // Wanderer - no access by default
        perms.put(DominionRank.WANDERER, new HashSet<>());

        // Enemied - no access by default (PvP is hardcoded, not permission-based)
        perms.put(DominionRank.ENEMIED, new HashSet<>());

        return new DominionPermissions(perms);
    }

    /**
     * Gives saved permissions that predate a newer permission that permission at its default setting, so existing
     * Dominions get it the way a new Dominion would. The Leader is saved with every permission, so a permission missing
     * from the saved Leader did not exist yet when they were saved.
     *
     * @param saved The permissions per rank as they were saved, before the Leader is given every permission.
     */
    public static void grantAddedPermissions(Map<DominionRank, Set<DominionPermission>> saved) {
        Set<DominionPermission> leader = saved.get(DominionRank.LEADER);
        DominionPermissions defaults = createDefaults();
        for (DominionPermission permission : ADDED_PERMISSIONS) {
            if (Objects.nonNull(leader) && leader.contains(permission)) {
                continue;
            }
            for (Map.Entry<DominionRank, Set<DominionPermission>> entry : saved.entrySet()) {
                if (defaults.hasPermission(entry.getKey(), permission)) {
                    entry.getValue().add(permission);
                }
            }
        }
    }

    /**
     * Checks if the given rank has the given permission.
     *
     * @param rank The rank to check.
     * @param permission The permission to check.
     * @return True if the rank has the permission.
     */
    public boolean hasPermission(DominionRank rank, DominionPermission permission) {
        Set<DominionPermission> perms = permissions.get(rank);
        return Objects.nonNull(perms) && perms.contains(permission);
    }

    /**
     * Toggles a permission for the given rank.
     *
     * @param rank The rank to toggle the permission for.
     * @param permission The permission to toggle.
     */
    public void togglePermission(DominionRank rank, DominionPermission permission) {
        Set<DominionPermission> perms = permissions.computeIfAbsent(rank, k -> new HashSet<>());
        if (perms.contains(permission)) {
            perms.remove(permission);
        } else {
            perms.add(permission);
        }
    }

    /**
     * Provides the permissions for the given rank.
     *
     * @param rank The rank.
     * @return The mutable set of permissions for that rank.
     */
    public Set<DominionPermission> getPermissions(DominionRank rank) {
        return Collections.unmodifiableSet(permissions.getOrDefault(rank, Collections.emptySet()));
    }

    /**
     * Provides the full permissions map.
     *
     * @return The permissions map.
     */
    public Map<DominionRank, Set<DominionPermission>> getPermissionsMap() {
        return permissions;
    }

    /**
     * Resets a single rank's permissions to the server-defined defaults.
     *
     * @param rank The rank to reset.
     */
    public void restoreDefaults(DominionRank rank) {
        DominionPermissions defaults = DominionPermissions.createDefaults();
        permissions.put(rank, new HashSet<>(defaults.getPermissions(rank)));
    }
}
