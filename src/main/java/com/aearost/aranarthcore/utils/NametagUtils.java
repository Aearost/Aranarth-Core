package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.objects.ChatPrefix;
import com.aearost.aranarthcore.objects.Dominion;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.util.LegacyComponent;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

/**
 * Replaces the vanilla nametag of every player with their Dominion, their prefix and nickname, and their hearts.
 * <p>
 * Each line is a text display riding the player that only exists on the screens of the players who see it. The server
 * has no passenger that could block a teleport or a mount, and every viewer sees the prefix in their own prefix styles.
 */
public class NametagUtils {

    /** Ticks between two checks of who sees which nametag, and of the hearts shown on it. */
    private static final int PERIOD_TICKS = 2;
    /** Checks between two refreshes of the prefix, nickname and Dominion: every 5 seconds, like the tab list. */
    private static final int NAME_REFRESH_CHECKS = 50;
    /** The team, known to the clients alone, that hides the vanilla nametag of every player on it. */
    private static final String TEAM_NAME = "aranarth_nametag";

    /** Metadata indexes of a text display, as the client numbers them. */
    private static final int TRANSLATION_INDEX = 11;
    private static final int SCALE_INDEX = 12;
    private static final int BILLBOARD_INDEX = 15;
    private static final int VIEW_RANGE_INDEX = 17;
    private static final int TEXT_INDEX = 23;
    private static final int LINE_WIDTH_INDEX = 24;
    private static final int TEXT_OPACITY_INDEX = 26;
    private static final int STYLE_FLAGS_INDEX = 27;

    private static final byte BILLBOARD_CENTER = 3;
    private static final byte SEE_THROUGH_FLAG = 0x02;
    private static final byte FULL_OPACITY = -1;
    /** Half opacity (128 as a signed byte), as the vanilla nametag of a sneaking player fades too. */
    private static final byte SNEAKING_OPACITY = -128;
    /** The nametag is seen from 64 blocks away, and from 32 while sneaking, like the vanilla one. */
    private static final float VIEW_RANGE = 1.0F;
    private static final float SNEAKING_VIEW_RANGE = 0.5F;
    /** Blocks between the top of the player and the bottom line, which matches the vanilla nametag. */
    private static final float HEIGHT_OFFSET = 0.25F;
    /** Blocks that a line of text takes up at full size, including its background. */
    private static final float LINE_HEIGHT = 0.275F;
    /** Size of the lines with the hearts and the Dominion, compared to the line with the name. */
    private static final float SMALL_SCALE = 0.75F;
    /** Wide enough that a long prefix and nickname never wrap onto a second line. */
    private static final int LINE_WIDTH = 1000;
    /** Position of the line with the prefix and nickname, counted from the bottom. */
    private static final int NAME_LINE = 1;

    /** Player UUID - their nametag. */
    private static final Map<UUID, Nametag> nametags = new HashMap<>();
    /** The queue of packets that Paper has yet to send to a player, or null if this version of Paper has none. */
    private static final Field pendingPacketsField = findPendingPacketsField();
    private static BukkitTask tickTask;
    private static int checksUntilNameRefresh;

    private static Field findPendingPacketsField() {
        try {
            Field field = SpigotReflectionUtil.NETWORK_MANAGER_CLASS.getDeclaredField("pendingActions");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException e) {
            AranarthCore.getInstance().getLogger().warning("Nametags can not wait for queued packets on this version of Paper: " + e);
            return null;
        }
    }

    /**
     * Starts showing the nametags, including those of the players who are already online.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            createTeam(player);
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, NametagUtils::tick, PERIOD_TICKS, PERIOD_TICKS);
    }

    /**
     * Removes every nametag and gives the vanilla ones back, used when the plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        for (Nametag nametag : nametags.values()) {
            nametag.hideFromAll();
        }
        nametags.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            send(player, new WrapperPlayServerTeams(TEAM_NAME, WrapperPlayServerTeams.TeamMode.REMOVE,
                    Optional.empty(), List.of()));
        }
    }

    /**
     * Hides the vanilla nametags from a joining player, and theirs from everyone else, before anyone comes into view.
     *
     * @param player The player who joined.
     */
    public static void handleJoin(Player player) {
        createTeam(player);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.equals(player)) {
                send(viewer, new WrapperPlayServerTeams(TEAM_NAME, WrapperPlayServerTeams.TeamMode.ADD_ENTITIES,
                        Optional.empty(), List.of(player.getName())));
            }
        }
    }

    /**
     * Removes the nametag of a leaving player.
     *
     * @param player The player who left.
     */
    public static void handleQuit(Player player) {
        Nametag nametag = nametags.remove(player.getUniqueId());
        if (Objects.nonNull(nametag)) {
            nametag.hideFromAll();
        }
    }

    /**
     * Removes the nametag of a player who goes out of a viewer's sight, as their client only removes the player. It is
     * shown again by the next check if the player comes right back, such as when they are hidden and shown at once.
     *
     * @param viewer The player who no longer sees the entity.
     * @param entity The entity that went out of sight.
     */
    public static void handleUntrack(Player viewer, Entity entity) {
        if (!(entity instanceof Player target)) {
            return;
        }

        Nametag nametag = nametags.get(target.getUniqueId());
        if (Objects.nonNull(nametag)) {
            nametag.hideFrom(viewer.getUniqueId());
        }
    }

    /**
     * Sends the viewer the team that hides the vanilla nametags, with every online player on it. It is sent by packet
     * instead of added to the scoreboard, as viewers with a bending board are on a scoreboard of their own.
     */
    private static void createTeam(Player viewer) {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        // Everything but the nametag visibility is what a player without a team has. The names are empty LegacyComponents,
        // as PacketEvents can not convert a Component on Paper's version of Adventure
        WrapperPlayServerTeams.ScoreBoardTeamInfo info = new WrapperPlayServerTeams.ScoreBoardTeamInfo(
                LegacyComponent.empty(), LegacyComponent.empty(), LegacyComponent.empty(),
                WrapperPlayServerTeams.NameTagVisibility.NEVER, WrapperPlayServerTeams.CollisionRule.ALWAYS,
                NamedTextColor.WHITE, WrapperPlayServerTeams.OptionData.FRIENDLY_FIRE);
        send(viewer, new WrapperPlayServerTeams(TEAM_NAME, WrapperPlayServerTeams.TeamMode.CREATE, Optional.of(info), names));
    }

    /**
     * Updates the nametag of every online player for everyone who sees them.
     */
    private static void tick() {
        boolean isRefreshingNames = checksUntilNameRefresh-- <= 0;
        if (isRefreshingNames) {
            checksUntilNameRefresh = NAME_REFRESH_CHECKS - 1;
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Objects.isNull(AranarthUtils.getPlayer(player.getUniqueId()))) {
                continue;
            }

            Nametag nametag = nametags.computeIfAbsent(player.getUniqueId(), k -> new Nametag(player));
            if (isRefreshingNames) {
                nametag.refreshName();
                nametag.reattach();
            }
            nametag.update();
        }
    }

    /**
     * Determines if the player's nametag is hidden from everyone. A Blue Spirit Mask hides it in every world, also where
     * the powers of relics do not work.
     */
    private static boolean isHiddenFromAll(Player target) {
        return target.isDead() || MaskRelicUtils.isMask(target.getInventory().getHelmet());
    }

    /**
     * Determines if the viewer may see the player's nametag, as an invisible player's is only seen by spectators, like the
     * vanilla one.
     */
    private static boolean canSeeNametag(Player viewer, Player target) {
        return !target.isInvisible() || viewer.getGameMode() == GameMode.SPECTATOR;
    }

    /**
     * Formats the player's hearts, followed by any golden hearts.
     */
    private static String formatHearts(Player player) {
        String hearts = "&c❤ &f" + formatHeartCount(player.getHealth());
        if (player.getAbsorptionAmount() > 0) {
            hearts += " &6❤ &f" + formatHeartCount(player.getAbsorptionAmount());
        }
        return ChatUtils.translateToColor(hearts);
    }

    /**
     * Converts health points to hearts, rounded up to half a heart so that a living player never shows 0.
     */
    private static String formatHeartCount(double health) {
        int halfHearts = (int) Math.ceil(health);
        return halfHearts / 2 + (halfHearts % 2 == 0 ? "" : ".5");
    }

    /**
     * Determines if Paper is still holding back packets for the viewer, which it does while a chunk is being hidden by
     * the anti-xray. Nametag packets skip that queue, so they could arrive before the player they have to ride.
     */
    private static boolean hasPendingPackets(Player viewer) {
        if (Objects.isNull(pendingPacketsField)) {
            return false;
        }
        try {
            return pendingPacketsField.get(SpigotReflectionUtil.getNetworkManager(viewer)) instanceof Queue<?> queue && !queue.isEmpty();
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The viewer is disconnecting, so the order no longer matters
            return false;
        }
    }

    private static void send(Player viewer, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }

    /**
     * Represents what a viewer currently sees of a nametag.
     *
     * @param entityIds The IDs of the text displays on the viewer's client, one per line.
     * @param lines The text of each line, from the bottom to the top.
     * @param isSneaking True if the nametag is faded because the player is sneaking.
     */
    private record ShownNametag(int[] entityIds, List<String> lines, boolean isSneaking) {

    }

    /**
     * Represents the nametag of an online player.
     */
    private static class Nametag {

        private final Player player;
        /** Viewer UUID - what they currently see. */
        private final Map<UUID, ShownNametag> shown = new HashMap<>();
        /** Encoded prefix styles - the prefix and nickname in those styles. */
        private final Map<String, String> namesByStyles = new HashMap<>();
        private ChatPrefix prefix;
        /** The line with the player's Dominion, or an empty String if they are not in one. */
        private String dominionLine;

        private Nametag(Player player) {
            this.player = player;
            refreshName();
        }

        private void refreshName() {
            namesByStyles.clear();
            prefix = ChatPrefix.of(player);
            Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
            dominionLine = Objects.isNull(dominion) ? "" : formatDominion(dominion);
        }

        /**
         * Formats the Dominion's name in its own colors, and in yellow wherever it has none.
         */
        private String formatDominion(Dominion dominion) {
            String reset = ChatUtils.translateToColor("&r");
            String defaultColor = ChatUtils.translateToColor("&e");
            return defaultColor + ChatUtils.translateToColor(dominion.getName()).replace(reset, reset + defaultColor);
        }

        private String getName(Player viewer) {
            PrefixStyle[] styles = PrefixUtils.getPrefixStyles(viewer);
            return namesByStyles.computeIfAbsent(PrefixStyle.encode(styles[0], styles[1], styles[2]), k -> prefix.formatName(styles));
        }

        /**
         * Shows, updates or hides the nametag for every player who has this player in view.
         */
        private void update() {
            if (isHiddenFromAll(player)) {
                hideFromAll();
                return;
            }

            Set<Player> viewers = player.getTrackedBy();
            String hearts = formatHearts(player);
            boolean isSneaking = player.isSneaking();
            for (Player viewer : viewers) {
                if (canSeeNametag(viewer, player)) {
                    List<String> lines = dominionLine.isEmpty() ? List.of(hearts, getName(viewer)) : List.of(hearts, getName(viewer), dominionLine);
                    showTo(viewer, lines, isSneaking);
                } else {
                    hideFrom(viewer.getUniqueId());
                }
            }
        }

        private void showTo(Player viewer, List<String> lines, boolean isSneaking) {
            ShownNametag current = shown.get(viewer.getUniqueId());
            if (Objects.nonNull(current) && current.lines().size() != lines.size()) {
                hideFrom(viewer.getUniqueId());
                current = null;
            }
            if (Objects.isNull(current)) {
                // The next check tries again
                if (!hasPendingPackets(viewer)) {
                    spawnFor(viewer, lines, isSneaking);
                }
                return;
            }
            if (current.isSneaking() == isSneaking && current.lines().equals(lines)) {
                return;
            }

            shown.put(viewer.getUniqueId(), new ShownNametag(current.entityIds(), lines, isSneaking));
            for (int i = 0; i < lines.size(); i++) {
                List<EntityData<?>> changes = new ArrayList<>();
                if (!current.lines().get(i).equals(lines.get(i))) {
                    changes.add(getTextData(lines.get(i)));
                }
                if (current.isSneaking() != isSneaking) {
                    changes.addAll(getSneakingData(isSneaking));
                }
                if (!changes.isEmpty()) {
                    send(viewer, new WrapperPlayServerEntityMetadata(current.entityIds()[i], changes));
                }
            }
        }

        /**
         * Shows every line to the viewer, stacked from the bottom to the top, with only the name at full size.
         */
        private void spawnFor(Player viewer, List<String> lines, boolean isSneaking) {
            Location location = player.getLocation();
            Vector3d position = new Vector3d(location.getX(), location.getY() + player.getHeight(), location.getZ());
            int[] entityIds = new int[lines.size()];
            float height = HEIGHT_OFFSET;
            for (int i = 0; i < entityIds.length; i++) {
                // Entity IDs are only unique within a world, so each viewer gets new ones every time it is shown
                entityIds[i] = SpigotReflectionUtil.generateEntityId(player.getWorld());
                float scale = i == NAME_LINE ? 1 : SMALL_SCALE;
                List<EntityData<?>> data = new ArrayList<>();
                data.add(new EntityData<>(TRANSLATION_INDEX, EntityDataTypes.VECTOR3F, new Vector3f(0, height, 0)));
                data.add(new EntityData<>(SCALE_INDEX, EntityDataTypes.VECTOR3F, new Vector3f(scale, scale, scale)));
                data.add(new EntityData<>(BILLBOARD_INDEX, EntityDataTypes.BYTE, BILLBOARD_CENTER));
                data.add(new EntityData<>(LINE_WIDTH_INDEX, EntityDataTypes.INT, LINE_WIDTH));
                data.add(getTextData(lines.get(i)));
                data.addAll(getSneakingData(isSneaking));
                height += LINE_HEIGHT * scale;

                send(viewer, new WrapperPlayServerSpawnEntity(entityIds[i], Optional.of(UUID.randomUUID()), EntityTypes.TEXT_DISPLAY,
                        position, 0, 0, 0, 0, Optional.empty()));
                send(viewer, new WrapperPlayServerEntityMetadata(entityIds[i], data));
            }

            shown.put(viewer.getUniqueId(), new ShownNametag(entityIds, lines, isSneaking));
            send(viewer, new WrapperPlayServerSetPassengers(player.getEntityId(), entityIds));
        }

        private EntityData<?> getTextData(String text) {
            return new EntityData<>(TEXT_INDEX, EntityDataTypes.ADV_COMPONENT, LegacyComponentSerializer.legacySection().deserialize(text));
        }

        /**
         * Provides the look that depends on sneaking: a sneaking player's nametag is faded, seen from half as far and not
         * seen through walls.
         */
        private List<EntityData<?>> getSneakingData(boolean isSneaking) {
            return List.of(
                    new EntityData<>(VIEW_RANGE_INDEX, EntityDataTypes.FLOAT, isSneaking ? SNEAKING_VIEW_RANGE : VIEW_RANGE),
                    new EntityData<>(TEXT_OPACITY_INDEX, EntityDataTypes.BYTE, isSneaking ? SNEAKING_OPACITY : FULL_OPACITY),
                    new EntityData<>(STYLE_FLAGS_INDEX, EntityDataTypes.BYTE, isSneaking ? (byte) 0 : SEE_THROUGH_FLAG));
        }

        /**
         * Puts the nametag back on the player for every viewer, in case something made it fall off on their client.
         */
        private void reattach() {
            for (Map.Entry<UUID, ShownNametag> entry : shown.entrySet()) {
                Player viewer = Bukkit.getPlayer(entry.getKey());
                if (Objects.nonNull(viewer)) {
                    send(viewer, new WrapperPlayServerSetPassengers(player.getEntityId(), entry.getValue().entityIds()));
                }
            }
        }

        private void hideFrom(UUID viewerUuid) {
            ShownNametag current = shown.remove(viewerUuid);
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.nonNull(current) && Objects.nonNull(viewer)) {
                send(viewer, new WrapperPlayServerDestroyEntities(current.entityIds()));
            }
        }

        private void hideFromAll() {
            for (UUID viewerUuid : new ArrayList<>(shown.keySet())) {
                hideFrom(viewerUuid);
            }
        }
    }
}
