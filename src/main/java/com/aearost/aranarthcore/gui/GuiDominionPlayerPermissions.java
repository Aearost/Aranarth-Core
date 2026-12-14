package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.DominionRank;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * GUI for managing per-player permission overrides within a Dominion.
 */
public class GuiDominionPlayerPermissions {

    private static final Map<UUID, UUID> activeTargets = new HashMap<>();

    /**
     * Marks this screen, since its title is worded differently in each language.
     */
    public record Screen() {

    }

    private static final Set<UUID> awaitingSearch = new HashSet<>();

    /**
     * Closes the leader's inventory and prompts them to type a username in chat.
     */
    public static void initiateSearch(Player player) {
        awaitingSearch.add(player.getUniqueId());
        player.closeInventory();
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.player_perm_search_prompt")));
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.type_cancel_abort")));
    }

    public static boolean isAwaitingSearch(UUID uuid) {
        return awaitingSearch.contains(uuid);
    }

    /**
     * Processes a chat message from a leader who is awaiting user-search input.
     *
     * @param leader The leader who typed.
     * @param input The raw chat message.
     */
    public static void handleSearchInput(Player leader, String input) {
        awaitingSearch.remove(leader.getUniqueId());

        Dominion dominion = DominionUtils.getPlayerDominion(leader.getUniqueId());
        if (Objects.isNull(dominion)) {
            return;
        }

        if (input.equalsIgnoreCase("cancel")) {
            leader.sendMessage(ChatUtils.chatMessage(Lang.getFor(leader, "general.search_cancelled")));
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(),
                    () -> new GuiDominionPermissions(leader).openGui());
            return;
        }

        // Prefer an exact online-player match first (case-insensitive)
        OfflinePlayer target = null;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getName().equalsIgnoreCase(input)) {
                target = online;
                break;
            }
        }

        // Fall back to cached offline player
        if (Objects.isNull(target)) {
            target = Bukkit.getOfflinePlayerIfCached(input);
        }

        if (Objects.isNull(target) || !target.hasPlayedBefore()) {
            leader.sendMessage(ChatUtils.chatMessage(Lang.getFor(leader, "player.not_found", "name", input)));
            return;
        }

        OfflinePlayer finalTarget = target;
        String targetName = Objects.nonNull(finalTarget.getName()) ? finalTarget.getName() : input;

        // Leaders always have all permissions
        if (finalTarget.getUniqueId().equals(dominion.getLeader())) {
            leader.sendMessage(ChatUtils.chatMessage(Lang.getFor(leader, "dominion.leader_all_permissions")));
            return;
        }

        // Load skull profile asynchronously, then open the GUI on the main thread
        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            PlayerProfile profile = Bukkit.createProfile(finalTarget.getUniqueId(), targetName);
            profile.complete(true);
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(),
                    () -> open(leader, dominion, finalTarget.getUniqueId(), targetName, profile));
        });
    }

    /**
     * Opens the player-specific permission GUI for the given target player.
     *
     * @param leader The dominion leader opening the screen.
     * @param dominion The leader's dominion.
     * @param targetUuid UUID of the player whose permissions are being edited.
     * @param targetName Display name of the target player.
     * @param profile Pre-loaded player profile (may be null if unavailable).
     */
    public static void open(Player leader, Dominion dominion, UUID targetUuid, String targetName, PlayerProfile profile) {
        activeTargets.put(leader.getUniqueId(), targetUuid);

        // Determine whether the target is a member or an outsider
        boolean isMember = dominion.getMembers().contains(targetUuid);
        DominionRank effectiveRank;
        boolean isRelation;
        Dominion targetDominion = null;

        if (isMember) {
            effectiveRank = dominion.getMemberRank(targetUuid);
            if (Objects.isNull(effectiveRank)) {
                effectiveRank = DominionRank.NEWCOMER;
            }
            isRelation = false;
        } else {
            targetDominion = DominionUtils.getPlayerDominion(targetUuid);
            effectiveRank = DominionUtils.getRelationKey(targetDominion, dominion);
            isRelation = true;
        }

        Map<Integer, DominionPermission> slotMap = isRelation
                ? GuiDominionPermissions.getRelationSlotPermissions()
                : GuiDominionPermissions.getRankSlotPermissions();

        Set<DominionPermission> inheritedPerms = dominion.getDominionPermissions().getPermissions(effectiveRank);
        Map<DominionPermission, Boolean> overrides =
                dominion.getPlayerPermissionOverrides().getOrDefault(targetUuid, Collections.emptyMap());

        AranarthPlayer aranarthTarget = AranarthUtils.getPlayer(targetUuid);
        String nickname = Objects.nonNull(aranarthTarget) ? aranarthTarget.getNickname() : targetName;
        String title = Lang.getFor(leader, "gui.dominionplayerperms.title", "nickname", nickname);
        Inventory gui = GuiHolder.create(leader, 45, title);
        GuiHolder.of(gui).setData(new Screen());

        // Filler top and bottom rows
        ItemStack filler = buildFiller();
        for (int i = 0; i < 9; i++) {
            gui.setItem(i, filler);
            gui.setItem(36 + i, filler);
        }

        // Skull item at slot 0 showing the player's effective rank or relation
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta) skull.getItemMeta();
        if (Objects.nonNull(profile)) {
            skullMeta.setPlayerProfile(profile);
        }
        skullMeta.setDisplayName(ChatUtils.translateToColor("&f" + nickname));
        List<String> skullLore = new ArrayList<>();
        if (isRelation) {
            if (Objects.isNull(targetDominion)) {
                skullLore.add(Lang.getFor(leader, "gui.dominionplayerperms.relation_wanderer"));
            } else {
                skullLore.add(Lang.getFor(leader, "gui.dominionplayerperms.dominion", "name", targetDominion.getName()));
                skullLore.add(Lang.getFor(leader, "gui.dominionplayerperms.relation", "rank", DominionUtils.getFormattedRankName(leader, effectiveRank)));
            }
        } else {
            skullLore.add(Lang.getFor(leader, "gui.dominionplayerperms.rank", "rank", DominionUtils.getFormattedRankName(leader, effectiveRank)));
        }
        skullMeta.setLore(skullLore);
        skull.setItemMeta(skullMeta);
        gui.setItem(0, skull);

        // Section headers
        gui.setItem(9, buildSectionHeader(Material.LIGHT_BLUE_STAINED_GLASS_PANE, Lang.getFor(leader, "gui.dominionperms.section_interactions")));
        gui.setItem(18, buildSectionHeader(Material.YELLOW_STAINED_GLASS_PANE, Lang.getFor(leader, "gui.dominionperms.section_blocks")));
        gui.setItem(27, buildSectionHeader(Material.RED_STAINED_GLASS_PANE, Lang.getFor(leader, "gui.dominionperms.section_commands")));

        // Permission items
        for (Map.Entry<Integer, DominionPermission> entry : slotMap.entrySet()) {
            DominionPermission perm = entry.getValue();

            // PVP not shown for these relation ranks
            if (isRelation && perm == DominionPermission.PVP
                    && (effectiveRank == DominionRank.NEUTRAL
                    || effectiveRank == DominionRank.ENEMIED
                    || effectiveRank == DominionRank.WANDERER)) {
                continue;
            }

            boolean inherited = inheritedPerms.contains(perm);
            Boolean overrideVal = overrides.get(perm);
            boolean effective = Objects.nonNull(overrideVal) ? overrideVal : inherited;

            gui.setItem(entry.getKey(), buildPlayerPermissionItem(leader, perm, effective, Objects.nonNull(overrideVal)));
        }

        // Restore Defaults at slot 4, Back at slot 40
        gui.setItem(4, GuiDominionPermissions.buildRestoreDefaultsButton(leader,
                Lang.getFor(leader, "gui.dominionperms.restore_player_lore")));
        gui.setItem(40, GuiDominionPermissions.buildBackButton(leader));

        leader.closeInventory();
        leader.openInventory(gui);
    }

    /**
     * Returns the target player UUID for the leader's currently open player-perm screen.
     */
    public static UUID getTarget(UUID leaderUuid) {
        return activeTargets.get(leaderUuid);
    }

    /**
     * Clears the session for the given leader (called on back-navigation or close).
     */
    public static void clearTarget(UUID leaderUuid) {
        activeTargets.remove(leaderUuid);
    }

    /**
     * Builds a permission item showing the effective value.
     */
    public static ItemStack buildPlayerPermissionItem(Player player, DominionPermission permission,
            boolean effective,
            boolean isOverridden) {
        ItemStack item = new ItemStack(getPermissionMaterial(permission));
        ItemMeta meta = item.getItemMeta();

        String status = Lang.getFor(player, effective ? "gui.dominionperms.enabled" : "gui.dominionperms.disabled");
        String overrideTag = isOverridden ? Lang.getFor(player, "gui.dominionplayerperms.override_tag") : "";
        meta.setDisplayName(Lang.getFor(player, "gui.dominionperms.perm_name",
                "name", GuiDominionPermissions.getPermissionName(player, permission),
                "status", status + overrideTag));

        item.setItemMeta(meta);
        return item;
    }

    private static Material getPermissionMaterial(DominionPermission permission) {
        return switch (permission) {
            case BUILD -> Material.CRAFTING_TABLE;
            case DOOR -> Material.OAK_DOOR;
            case BUTTON -> Material.OAK_BUTTON;
            case FENCE_GATE -> Material.OAK_FENCE_GATE;
            case TRAPDOOR -> Material.OAK_TRAPDOOR;
            case LEVER -> Material.LEVER;
            case PRESSURE_PLATE -> Material.OAK_PRESSURE_PLATE;
            case CONTAINER -> Material.CHEST;
            case LOCK_CONTAINER -> Material.TRIAL_KEY;
            case MISC_INTERACT -> Material.MAGENTA_GLAZED_TERRACOTTA;
            case ARMOR_STAND -> Material.ARMOR_STAND;
            case ITEM_FRAME -> Material.ITEM_FRAME;
            case VILLAGER -> Material.EMERALD;
            case PLACED_FOOD -> Material.PUMPKIN_PIE;
            case PVP -> Material.IRON_SWORD;
            case HOME -> Material.RED_BED;
            case OUTPOST_HOME -> Material.GREEN_BED;
            case FOOD -> Material.COOKED_BEEF;
            case RESOURCES -> Material.DIAMOND_PICKAXE;
            case INVITE -> Material.PAPER;
            case REMOVE_MEMBER -> Material.IRON_AXE;
            case SURRENDER -> Material.WHITE_BANNER;
            case REBEL -> Material.CROSSBOW;
            case RETREAT -> Material.FEATHER;
            case MANAGE_OUTPOSTS -> Material.BROWN_BED;
            case MANAGE_DEFENDERS -> Material.SHIELD;
            case MANAGE_REGIONS -> Material.GRASS_BLOCK;
            case WITHDRAW -> Material.GOLD_NUGGET;
        };
    }

    private static ItemStack buildSectionHeader(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Collections.emptyList());
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack buildFiller() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(" ");
        item.setItemMeta(meta);
        return item;
    }
}
