package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.ShipSize;
import com.aearost.aranarthcore.enums.ShipState;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.LockedContainer;
import com.aearost.aranarthcore.objects.Ship;
import com.aearost.aranarthcore.objects.ShipBlueprint;
import com.aearost.aranarthcore.objects.ShipRecord;
import com.gmail.nossr50.mcMMO;
import com.sk89q.worldedit.world.block.BaseBlock;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;
import org.bukkit.block.data.type.Fence;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;
import org.joml.Vector3f;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Handles the ships sailing on the server: the staff sloop, and the ships players build from blocks, launch, sail and
 * park back into blocks. A player ship's blocks are saved before they leave the world and stay saved until they are
 * surely back in it, so no crash, shutdown or unloaded chunk can lose or duplicate them.
 */
public class ShipUtils {

    /** How far a player can be from the water they launch or summon a ship on. */
    private static final int LAUNCH_RANGE = 16;
    /** How far a player can be from the ship they remove. */
    private static final double REMOVE_RANGE = 20;
    /** The scoreboard team of every ship shulker and seat, whose collision rule stops them pushing players. */
    private static final String NO_PUSH_TEAM = "aranarth_ships";
    /** The most player ships that may sail on one server at once. */
    private static final int MAX_SAILING = 12;
    /** How long a launch preview can be confirmed, in milliseconds. */
    private static final long LAUNCH_CONFIRM_MILLIS = 30_000;
    /** Ticks a ship must be left alone before it parks itself. */
    private static final int ABANDON_TICKS = 2400;
    /** Ticks between attempts of a left-alone ship to park itself. */
    private static final int ABANDON_RETRY_TICKS = 600;
    /** Ticks after which a left-alone ship that still cannot park goes to its launch spot, or is stored. */
    private static final int ABANDON_STORE_TICKS = 12_000;
    /** How far the owner may be from their empty ship before it counts as left alone. */
    private static final double OWNER_RANGE = 64;
    /** Ticks between saves of where a ship is sailing. */
    private static final int POSE_SAVE_TICKS = 100;
    /** Ticks between updates of the chunks a ship keeps loaded. */
    private static final int TICKET_REFRESH_TICKS = 5;
    /**
     * How long a place a ship's blocks stood in is remembered, in milliseconds. The server saves the world every few
     * minutes, so after this long the world surely knows the blocks left.
     */
    private static final long SPOT_MEMORY_MILLIS = 15 * 60 * 1000;
    /** How often the files of parked ships are checked for being old enough to delete, in ticks. */
    private static final long CLEANUP_TICKS = 600;
    /** How long the server owner is not pinged again about the server being full of ships, in milliseconds. */
    private static final long FULL_PING_COOLDOWN_MILLIS = 10 * 60 * 1000;
    /** How long the dock button is not offered again after a stop, in milliseconds. */
    private static final long DOCK_PROMPT_COOLDOWN_MILLIS = 15_000;
    /** How many blocks a player inside a parked ship's blocks may be lifted to get out. */
    private static final int LIFT_LIMIT = 32;
    /** Ticks between the flashes of a launch preview's outline. */
    private static final long PREVIEW_INTERVAL_TICKS = 10;
    /** How many times a launch preview's outline flashes. */
    private static final int PREVIEW_FLASHES = 6;
    /** Ticks a startup waits before recovering ships, so locks and claims are loaded first. */
    private static final long RECOVERY_DELAY_TICKS = 100;
    /** How far the sloop's deck sits below the top of the water block, so its hull looks like it floats in the water. */
    private static final double SLOOP_DECK_SINK = 0.4;

    private static final List<Ship> ships = new ArrayList<>();
    private static final Map<Ship, ActiveShip> activeShips = new HashMap<>();
    /** Player ships that are parked but not yet surely saved by the world, and ships waiting to be summoned. */
    private static final Map<UUID, ShipRecord> waitingRecords = new HashMap<>();
    /** Player UUID - the launch preview they may confirm. */
    private static final Map<UUID, PendingLaunch> pendingLaunches = new HashMap<>();

    private static ShipBlueprint sloop;
    private static BukkitTask task;
    private static boolean hasClearedNoPushTeam;
    private static long lastFullPing;

    /**
     * Recovers every player ship left in its save files by a shutdown or crash, a few seconds after startup, and starts
     * cleaning up the files of parked ships.
     */
    public static void enable() {
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), ShipUtils::recoverAll, RECOVERY_DELAY_TICKS);
        Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), ShipUtils::cleanUpParked, CLEANUP_TICKS, CLEANUP_TICKS);
    }

    /**
     * Launches a sloop on the water the player is looking at, with its bow facing the way they face.
     *
     * @param player The player launching the ship.
     * @return True if there was enough open water for the ship.
     */
    public static boolean launch(Player player) {
        Block target = getTargetWater(player);
        if (Objects.isNull(target)) {
            return false;
        }

        double centerX = target.getX() + 0.5;
        double centerZ = target.getZ() + 0.5;
        float yaw = player.getLocation().getYaw();
        ShipBlueprint blueprint = getSloop();
        if (!Ship.fits(target.getWorld(), blueprint, target.getY(), centerX, centerZ, yaw, null)) {
            return false;
        }

        addShip(new Ship(target.getWorld(), blueprint, centerX, target.getY(), centerZ, yaw));
        return true;
    }

    /**
     * Provides the top water block the player is looking at.
     *
     * @param player The player.
     * @return The top water block, or null if the player is not looking at water.
     */
    private static Block getTargetWater(Player player) {
        Block target = player.getTargetBlockExact(LAUNCH_RANGE, FluidCollisionMode.ALWAYS);
        if (Objects.isNull(target) || target.getType() != Material.WATER) {
            return null;
        }
        while (target.getRelative(BlockFace.UP).getType() == Material.WATER) {
            target = target.getRelative(BlockFace.UP);
        }
        return target;
    }

    private static void addShip(Ship ship) {
        ships.add(ship);
        if (Objects.isNull(task)) {
            task = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), ShipUtils::tickAll, 1L, 1L);
        }
    }

    /**
     * Removes the ship closest to the location. A player's ship is parked instead, so its blocks are never lost.
     *
     * @param location The location.
     * @return True if a ship was close enough to be removed.
     */
    public static boolean removeNearest(Location location) {
        Ship nearest = null;
        double nearestDistance = REMOVE_RANGE * REMOVE_RANGE;
        for (Ship ship : ships) {
            Location shipLocation = ship.getLocation();
            if (shipLocation.getWorld() != location.getWorld()) {
                continue;
            }
            double distance = shipLocation.distanceSquared(location);
            if (distance <= nearestDistance) {
                nearest = ship;
                nearestDistance = distance;
            }
        }
        if (Objects.isNull(nearest)) {
            return false;
        }

        ActiveShip active = activeShips.get(nearest);
        if (Objects.nonNull(active)) {
            parkOrStore(nearest, active);
        } else {
            nearest.remove();
            ships.remove(nearest);
        }
        stopIfIdle();
        return true;
    }

    /**
     * Parks every player ship and removes every other ship, used when the plugin is disabled. The world is saved after
     * this, so parked ships are safe on disk by the time the server stops.
     */
    public static void removeAll() {
        for (Ship ship : new ArrayList<>(ships)) {
            ActiveShip active = activeShips.get(ship);
            if (Objects.nonNull(active)) {
                parkOrStore(ship, active);
            } else {
                ship.remove();
            }
        }
        ships.clear();
        activeShips.clear();
        stopIfIdle();
    }

    /**
     * Shows a player's build as a ship when they sneak and right-click its helm with an empty hand.
     *
     * @param e The event.
     * @return True if the click was on a helm, so nothing else may react to it.
     */
    public static boolean handleHelmClick(PlayerInteractEvent e) {
        Player player = e.getPlayer();
        Block block = e.getClickedBlock();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || !player.isSneaking() || Objects.isNull(block)) {
            return false;
        }
        if (!(block.getBlockData() instanceof Stairs) || block.getRelative(BlockFace.DOWN).getType() != Material.EMERALD_BLOCK) {
            return false;
        }
        if (!player.getInventory().getItemInMainHand().getType().isAir() || !player.hasPermission("aranarth.ship.sail")) {
            return false;
        }

        e.setCancelled(true);
        previewLaunch(player, block);
        return true;
    }

    /**
     * Checks the build and shows the player its outline: buttons to launch it if it can set sail, or every reason it
     * cannot, with the blocks that are wrong marked in red.
     *
     * @param player The player.
     * @param start Any block of the build.
     */
    public static void previewLaunch(Player player, Block start) {
        ShipBuildUtils.Scan scan = ShipBuildUtils.scan(player, start);
        if (!scan.isValid()) {
            pendingLaunches.remove(player.getUniqueId());
            sendProblems(player, scan);
            return;
        }

        pendingLaunches.put(player.getUniqueId(), new PendingLaunch(start, System.currentTimeMillis() + LAUNCH_CONFIRM_MILLIS));
        showOutline(player, getOutline(scan), Color.WHITE);
        Component launch = ChatUtils.clickableCommand(toComponent(Lang.getFor(player, "ship.launch_button")),
                ChatUtils.translateToColor(Lang.getFor(player, "ship.launch_button_hover")), "/ship launch confirm", false);
        Component cancel = ChatUtils.clickableCommand(toComponent(Lang.getFor(player, "ship.cancel_button")),
                ChatUtils.translateToColor(Lang.getFor(player, "ship.cancel_button_hover")), "/ship launch cancel", false);
        int blockCount = scan.getBlocks().size();
        String sizeName = Lang.getFor(player, ShipSize.of(blockCount).getLangKey());
        player.sendMessage(toComponent(ChatUtils.chatMessage(Lang.getFor(player, "ship.launch_ready", "count", blockCount, "size", sizeName)))
                .append(Component.space()).append(launch).append(Component.space()).append(cancel));
    }

    private static void sendProblems(Player player, ShipBuildUtils.Scan scan) {
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.launch_problems")));
        for (String[] problem : scan.getProblems()) {
            Object[] replacements = new Object[problem.length - 1];
            System.arraycopy(problem, 1, replacements, 0, replacements.length);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, problem[0], replacements)));
        }
        showOutline(player, new ArrayList<>(scan.getProblemBlocks()), Color.RED);
    }

    private static Component toComponent(String text) {
        return LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(text));
    }

    /**
     * Provides the blocks of the build that have a side in the open, which are enough to show its outline.
     */
    private static List<Block> getOutline(ShipBuildUtils.Scan scan) {
        List<Block> outline = new ArrayList<>();
        BlockFace[] sides = {BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
        for (Block block : scan.getBlocks().values()) {
            for (BlockFace face : sides) {
                if (!scan.contains(block.getRelative(face))) {
                    outline.add(block);
                    break;
                }
            }
        }
        return outline;
    }

    /**
     * Flashes dust on the blocks a few times, shown only to the player.
     */
    private static void showOutline(Player player, List<Block> blocks, Color color) {
        if (blocks.isEmpty()) {
            return;
        }
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.2F);
        int[] flashes = {0};
        Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), flashTask -> {
            if (!player.isOnline() || flashes[0]++ >= PREVIEW_FLASHES) {
                flashTask.cancel();
                return;
            }
            for (Block block : blocks) {
                player.spawnParticle(Particle.DUST, block.getLocation().add(0.5, 1.05, 0.5), 2, 0.25, 0, 0.25, 0, dust);
            }
        }, 0L, PREVIEW_INTERVAL_TICKS);
    }

    /**
     * Cancels the player's launch preview.
     *
     * @param player The player.
     */
    public static void cancelLaunch(Player player) {
        pendingLaunches.remove(player.getUniqueId());
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.launch_cancelled")));
    }

    /**
     * Launches the build the player last previewed, checking it all again first.
     *
     * @param player The player.
     */
    public static void confirmLaunch(Player player) {
        PendingLaunch pending = pendingLaunches.remove(player.getUniqueId());
        if (Objects.isNull(pending) || pending.expiresAt() < System.currentTimeMillis()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.launch_expired")));
            return;
        }
        launchBuild(player, pending.start());
    }

    /**
     * Turns the player's build into a sailing ship. The blocks, their contents, the entities aboard and the locks are
     * saved and flushed to disk before anything leaves the world, all in this one tick, so nothing can be changed or
     * taken in between.
     *
     * @param player The player.
     * @param start Any block of the build.
     */
    private static void launchBuild(Player player, Block start) {
        if (!ShipStorageUtils.isAvailable()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.unavailable")));
            return;
        }
        if (hasShip(player.getUniqueId())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.park_first")));
            return;
        }
        if (activeShips.size() >= MAX_SAILING) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.server_full")));
            pingServerFull(player);
            return;
        }
        ShipBuildUtils.Scan scan = ShipBuildUtils.scan(player, start);
        if (!scan.isValid()) {
            sendProblems(player, scan);
            return;
        }

        World world = start.getWorld();
        Block pivot = scan.getPivot();
        int waterBlockY = scan.getWaterBlockY();
        // Nobody may keep a container aboard open, or they could take items out after the ship saved them
        List<BlockState> containers = new ArrayList<>();
        for (Block block : scan.getBlocks().values()) {
            SpecialistFurnaceUtils.release(block);
            BlockState state = block.getState(false);
            if (state instanceof InventoryHolder holder) {
                containers.add(state);
                for (HumanEntity viewer : new ArrayList<>(holder.getInventory().getViewers())) {
                    viewer.closeInventory();
                }
            }
        }

        Block helm = scan.getHelm();
        int[] helmOffset = {helm.getX() - pivot.getX(), helm.getY() - waterBlockY, helm.getZ() - pivot.getZ()};
        ShipRecord record = new ShipRecord(UUID.randomUUID(), player.getUniqueId(), world.getName(), waterBlockY, pivot.getX(), pivot.getZ(),
                scan.getYaw(), scan.getBlocks().size(), helmOffset);
        long now = System.currentTimeMillis();
        record.getSpots().add(new ShipRecord.Spot(pivot.getX(), pivot.getZ(), scan.getYaw(), now));
        inheritSpots(record, helm, pivot, scan.getYaw(), now);

        List<ShipBuildUtils.FramePart> frames = new ArrayList<>();
        for (Entity entity : scan.getEntities()) {
            EntitySnapshot snapshot = entity.createSnapshot();
            if (Objects.isNull(snapshot)) {
                continue;
            }
            Location location = entity.getLocation();
            if (entity instanceof Hanging hanging) {
                Block at = location.getBlock();
                record.getEntities().add(new ShipRecord.StoredEntity(snapshot.getAsString(), at.getX() - pivot.getX(), at.getY() - waterBlockY,
                        at.getZ() - pivot.getZ(), 0F, hanging.getFacing().name()));
                if (entity instanceof ItemFrame frame && !frame.getItem().getType().isAir()) {
                    frames.add(new ShipBuildUtils.FramePart(frame.getItem(), location.getX() - pivot.getX(), location.getY() - waterBlockY,
                            location.getZ() - pivot.getZ(), hanging.getFacing()));
                }
            } else {
                record.getEntities().add(new ShipRecord.StoredEntity(snapshot.getAsString(), location.getX() - pivot.getX(),
                        location.getY() - waterBlockY, location.getZ() - pivot.getZ(), location.getYaw(), null));
            }
        }

        List<LockedContainer> locks = new ArrayList<>();
        for (BlockState container : containers) {
            LockedContainer lock = AranarthUtils.getLockedContainerAtBlock(container.getBlock());
            if (Objects.isNull(lock) || locks.contains(lock)) {
                continue;
            }
            locks.add(lock);
            Location[] locations = lock.getLocations();
            record.getLocks().add(new ShipRecord.StoredLock(lock.getOwner(), new ArrayList<>(lock.getTrusted()),
                    toOffset(locations[0], pivot, waterBlockY), toOffset(locations[1], pivot, waterBlockY)));
        }

        Map<Long, BaseBlock> blocks;
        try {
            List<Block> saved = new ArrayList<>(scan.getBlocks().values());
            saved.addAll(scan.getDryBlocks());
            blocks = ShipStorageUtils.saveBlocks(record.getId(), world, saved, pivot);
            ShipStorageUtils.saveRecord(record);
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().severe("Could not save the ship of " + player.getName() + ", it stayed as blocks: " + e.getMessage());
            ShipStorageUtils.delete(record.getId());
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.launch_failed")));
            return;
        }

        // Everything is safely on disk, so the build can now leave the world
        for (LockedContainer lock : locks) {
            AranarthUtils.removeLockedContainer(lock.getLocations());
        }
        for (Entity entity : scan.getEntities()) {
            entity.remove();
        }
        for (BlockState container : containers) {
            ((InventoryHolder) container).getInventory().clear();
        }
        for (Block block : scan.getBlocks().values()) {
            ShipStorageUtils.clearBlock(world, block.getX(), block.getY(), block.getZ(), block.getY() <= waterBlockY);
        }
        for (Block block : scan.getDryBlocks()) {
            ShipStorageUtils.clearBlock(world, block.getX(), block.getY(), block.getZ(), true);
        }

        ShipBlueprint blueprint = ShipBuildUtils.createBlueprint(toBlockData(blocks), record.getBlockYaw(), frames);
        spawnActive(record, blocks, blueprint, world, pivot.getX() + 0.5, pivot.getZ() + 0.5, scan.getYaw());
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.launched")));
    }

    private static int[] toOffset(Location location, Block pivot, int waterBlockY) {
        if (Objects.isNull(location)) {
            return null;
        }
        return new int[]{location.getBlockX() - pivot.getX(), location.getBlockY() - waterBlockY, location.getBlockZ() - pivot.getZ()};
    }

    /**
     * Takes over the remembered spots of the same build if it was parked only moments ago, so a crash that rolls the
     * world back to before an earlier launch still finds those blocks. The old spots are turned into the new record's
     * offsets, which may start from another pivot and face another way.
     *
     * @param record The new record.
     * @param helm The helm of the build being launched.
     * @param pivot The pivot block of the build being launched.
     * @param yaw The way the build faces now.
     * @param now The current time.
     */
    private static void inheritSpots(ShipRecord record, Block helm, Block pivot, int yaw, long now) {
        Iterator<ShipRecord> iterator = waitingRecords.values().iterator();
        while (iterator.hasNext()) {
            ShipRecord old = iterator.next();
            if (old.getState() != ShipState.PARKED || !old.getWorldName().equals(record.getWorldName())) {
                continue;
            }
            int[] helmCell = ShipBuildUtils.rotateCell(old.getHelm()[0], old.getHelm()[2], old.getParkYaw() - old.getBlockYaw());
            boolean isSameHelm = old.getParkX() + helmCell[0] == helm.getX() && old.getParkZ() + helmCell[1] == helm.getZ()
                    && old.getWaterBlockY() + old.getHelm()[1] == helm.getY();
            if (!isSameHelm) {
                continue;
            }

            for (ShipRecord.Spot spot : old.getSpots()) {
                if (now - spot.time() > SPOT_MEMORY_MILLIS) {
                    continue;
                }
                int turn = spot.yaw() - old.getParkYaw();
                int[] shift = ShipBuildUtils.rotateCell(pivot.getX() - old.getParkX(), pivot.getZ() - old.getParkZ(), turn);
                record.getSpots().add(new ShipRecord.Spot(spot.x() + shift[0], spot.z() + shift[1], ShipBuildUtils.snapYaw(yaw + turn), spot.time()));
            }
            ShipStorageUtils.delete(old.getId());
            iterator.remove();
        }
    }

    /**
     * Puts a player ship on the water and starts tracking it.
     */
    private static void spawnActive(ShipRecord record, Map<Long, BaseBlock> blocks, ShipBlueprint blueprint, World world, double centerX,
            double centerZ, float yaw) {
        Ship ship = new Ship(world, blueprint, centerX, record.getWaterBlockY(), centerZ, yaw);
        ship.setSize(ShipSize.of(record.getBlockCount()), ShipBuildUtils.getTurnFactor(record.getBlockCount()));
        ActiveShip active = new ActiveShip(record, blocks);
        activeShips.put(ship, active);
        addShip(ship);
        refreshTickets(ship, active);
    }

    private static Map<Long, BlockData> toBlockData(Map<Long, BaseBlock> blocks) {
        Map<Long, BlockData> blockData = new HashMap<>();
        for (Map.Entry<Long, BaseBlock> entry : blocks.entrySet()) {
            blockData.put(entry.getKey(), ShipStorageUtils.toBlockData(entry.getValue()));
        }
        return blockData;
    }

    /**
     * Parks the player's ship into blocks where it floats, turned to the nearest 90 degrees and snapped to the grid.
     *
     * @param player The owner of the ship.
     */
    public static void dock(Player player) {
        Ship ship = getActiveShip(player.getUniqueId());
        if (Objects.isNull(ship)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.no_active")));
            return;
        }
        if (player.getWorld() != ship.getWorld() || player.getLocation().distanceSquared(ship.getLocation()) > OWNER_RANGE * OWNER_RANGE) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.dock_too_far")));
            return;
        }
        if (ship.isMoving()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.dock_moving")));
            return;
        }

        ActiveShip active = activeShips.get(ship);
        int yaw = ShipBuildUtils.snapYaw(ship.getYaw());
        int pivotX = (int) Math.floor(ship.getX());
        int pivotZ = (int) Math.floor(ship.getZ());
        String problem = checkParkSpot(active.record, active.blocks, ship.getWorld(), pivotX, pivotZ, yaw, player, true);
        if (Objects.nonNull(problem)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, problem)));
            return;
        }

        park(ship, active, pivotX, pivotZ, yaw);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.docked")));
    }

    /**
     * Checks whether a ship's blocks can be placed at a spot: every block must land in loaded air or water inside the
     * world border, and in land its owner may build in.
     *
     * @param record The ship's record.
     * @param blocks The ship's blocks.
     * @param world The world.
     * @param pivotX The X of the pivot block.
     * @param pivotZ The Z of the pivot block.
     * @param yaw The way the bow would face, a multiple of 90.
     * @param owner The owner, or null if they are offline.
     * @param checkClaims Whether the owner must be allowed to build there.
     * @return The lang key of the problem, or null if the ship can be parked there.
     */
    private static String checkParkSpot(ShipRecord record, Map<Long, BaseBlock> blocks, World world, int pivotX, int pivotZ, int yaw,
            Player owner, boolean checkClaims) {
        int turn = yaw - record.getBlockYaw();
        Map<Chunk, Block> chunks = new HashMap<>();
        for (long key : blocks.keySet()) {
            Block target = getTarget(world, record, key, pivotX, pivotZ, turn);
            if (!world.getWorldBorder().isInside(target.getLocation())) {
                return "ship.dock_border";
            }
            if (!isReplaceable(target)) {
                return "ship.dock_blocked";
            }
            chunks.putIfAbsent(target.getChunk(), target);
        }
        if (!checkClaims) {
            return null;
        }
        for (Map.Entry<Chunk, Block> entry : chunks.entrySet()) {
            boolean canBuild = Objects.nonNull(owner) ? PlacedFoodUtils.canBuild(owner, entry.getValue()) : isOwnerLand(record.getOwner(), entry.getKey());
            if (!canBuild) {
                return "ship.dock_no_permission";
            }
        }
        return null;
    }

    /**
     * Provides the block a saved block of the ship lands in at a spot, loading its chunk if needed.
     */
    private static Block getTarget(World world, ShipRecord record, long key, int pivotX, int pivotZ, int turn) {
        int[] offset = BlockPositionUtils.unpackPosition(key);
        int[] cell = ShipBuildUtils.rotateCell(offset[0], offset[2], turn);
        int x = pivotX + cell[0];
        int z = pivotZ + cell[1];
        if (!world.isChunkLoaded(x >> 4, z >> 4)) {
            world.getChunkAt(x >> 4, z >> 4);
        }
        return world.getBlockAt(x, record.getWaterBlockY() + offset[1], z);
    }

    private static boolean isReplaceable(Block block) {
        return block.getType().isAir() || ShipBuildUtils.isOpenWater(block.getType());
    }

    /**
     * Provides whether an offline owner may build in the chunk: unclaimed land, or land of their own Dominion.
     */
    private static boolean isOwnerLand(UUID owner, Chunk chunk) {
        Dominion dominion = DominionUtils.getDominionOfChunkAnywhere(chunk);
        return Objects.isNull(dominion) || dominion.getMembers().contains(owner);
    }

    /**
     * Parks a ship where it floats if its owner could, otherwise at the spot it was launched or summoned from, and
     * stores it for its owner to summon if neither works.
     *
     * @param ship The ship.
     * @param active The ship's record and blocks.
     */
    private static void parkOrStore(Ship ship, ActiveShip active) {
        Player owner = Bukkit.getPlayer(active.record.getOwner());
        World world = ship.getWorld();
        int yaw = ShipBuildUtils.snapYaw(ship.getYaw());
        int pivotX = (int) Math.floor(ship.getX());
        int pivotZ = (int) Math.floor(ship.getZ());
        ShipRecord record = active.record;
        if (Objects.isNull(checkParkSpot(record, active.blocks, world, pivotX, pivotZ, yaw, owner, true))) {
            park(ship, active, pivotX, pivotZ, yaw);
        } else if (Objects.isNull(checkParkSpot(record, active.blocks, world, record.getFallbackX(), record.getFallbackZ(), record.getFallbackYaw(), owner,
                false))) {
            park(ship, active, record.getFallbackX(), record.getFallbackZ(), record.getFallbackYaw());
        } else {
            store(ship, active);
            return;
        }
        if (Objects.nonNull(owner)) {
            owner.sendMessage(ChatUtils.chatMessage(Lang.getFor(owner, "ship.auto_docked")));
        }
    }

    /**
     * Parks a ship into blocks at a spot already checked, and keeps its files until the world has surely saved them.
     */
    private static void park(Ship ship, ActiveShip active, int pivotX, int pivotZ, int yaw) {
        World world = ship.getWorld();
        ShipRecord record = active.record;
        record.setPose(ship.getX(), ship.getZ(), ship.getYaw());
        unregister(ship, active);
        placeShip(record, active.blocks, world, pivotX, pivotZ, yaw, chunk -> true, false);
        record.setParked(pivotX, pivotZ, yaw, System.currentTimeMillis());
        ShipStorageUtils.trySaveRecord(record);
        waitingRecords.put(record.getId(), record);
    }

    /**
     * Keeps a ship that cannot be parked in its save files, for its owner to summon back onto the water.
     */
    private static void store(Ship ship, ActiveShip active) {
        ShipRecord record = active.record;
        record.setPose(ship.getX(), ship.getZ(), ship.getYaw());
        unregister(ship, active);
        record.setState(ShipState.STORED);
        ShipStorageUtils.trySaveRecord(record);
        waitingRecords.put(record.getId(), record);
        Player owner = Bukkit.getPlayer(record.getOwner());
        if (Objects.nonNull(owner)) {
            owner.sendMessage(ChatUtils.chatMessage(Lang.getFor(owner, "ship.stored")));
        }
    }

    private static void unregister(Ship ship, ActiveShip active) {
        ship.remove();
        ships.remove(ship);
        activeShips.remove(ship);
        releaseTickets(ship.getWorld(), active);
    }

    /**
     * Places a ship's blocks, entities and locks at a spot, turning each block to the way the ship faces. Every block
     * is marked as placed by a player, so mining it again pays no skill or job experience. Players standing where a
     * block lands are lifted out.
     *
     * @param record The ship's record.
     * @param blocks The ship's blocks.
     * @param world The world.
     * @param pivotX The X of the pivot block.
     * @param pivotZ The Z of the pivot block.
     * @param yaw The way the bow faces, a multiple of 90.
     * @param chunkFilter Which chunks to place blocks in.
     * @param isRecovery Whether this is a recovery after a crash, which skips entities and locks that are still there.
     */
    private static void placeShip(ShipRecord record, Map<Long, BaseBlock> blocks, World world, int pivotX, int pivotZ, int yaw,
            Predicate<Chunk> chunkFilter, boolean isRecovery) {
        int turn = yaw - record.getBlockYaw();
        Set<Long> placed = new HashSet<>();
        for (Map.Entry<Long, BaseBlock> entry : blocks.entrySet()) {
            Block target = getTarget(world, record, entry.getKey(), pivotX, pivotZ, turn);
            if (!chunkFilter.test(target.getChunk())) {
                continue;
            }
            if (!isReplaceable(target)) {
                AranarthCore.getInstance().getLogger().warning("A block of ship " + record.getId() + " could not be placed at " + target.getX() + ", "
                        + target.getY() + ", " + target.getZ() + " because " + target.getType().name() + " is there");
                continue;
            }
            if (ShipStorageUtils.setBlock(world, target.getX(), target.getY(), target.getZ(), ShipStorageUtils.rotate(entry.getValue(), turn))) {
                SpecialistFurnaceUtils.wake(target);
                mcMMO.getChunkManager().setIneligible(target);
                placed.add(BlockPositionUtils.pack(target));
            }
        }

        for (ShipRecord.StoredEntity stored : record.getEntities()) {
            placeEntity(record, stored, world, pivotX, pivotZ, turn, isRecovery);
        }
        for (ShipRecord.StoredLock stored : record.getLocks()) {
            Location first = toLocation(world, record, stored.first(), pivotX, pivotZ, turn);
            Location second = toLocation(world, record, stored.second(), pivotX, pivotZ, turn);
            if (isRecovery && Objects.nonNull(AranarthUtils.getLockedContainerAtBlock(first.getBlock()))) {
                continue;
            }
            AranarthUtils.addLockedContainer(new LockedContainer(stored.owner(), new ArrayList<>(stored.trusted()), new Location[]{first, second}));
        }
        liftPlayers(world, placed);
    }

    private static Location toLocation(World world, ShipRecord record, int[] offset, int pivotX, int pivotZ, int turn) {
        if (Objects.isNull(offset)) {
            return null;
        }
        int[] cell = ShipBuildUtils.rotateCell(offset[0], offset[2], turn);
        return new Location(world, pivotX + cell[0], record.getWaterBlockY() + offset[1], pivotZ + cell[1]);
    }

    /**
     * Puts an item frame, painting or armor stand back aboard a parked ship.
     */
    private static void placeEntity(ShipRecord record, ShipRecord.StoredEntity stored, World world, int pivotX, int pivotZ, int turn, boolean isRecovery) {
        Location location;
        BlockFace facing = null;
        if (Objects.nonNull(stored.facing())) {
            int[] cell = ShipBuildUtils.rotateCell((int) stored.x(), (int) stored.z(), turn);
            location = new Location(world, pivotX + cell[0] + 0.5, record.getWaterBlockY() + stored.y() + 0.5, pivotZ + cell[1] + 0.5);
            facing = ShipBuildUtils.rotateFace(BlockFace.valueOf(stored.facing()), turn);
        } else {
            double[] point = ShipBuildUtils.rotatePoint(stored.x(), stored.z(), turn);
            location = new Location(world, pivotX + 0.5 + point[0], record.getWaterBlockY() + stored.y(), pivotZ + 0.5 + point[1], stored.yaw() + turn, 0F);
        }

        try {
            EntitySnapshot snapshot = Bukkit.getEntityFactory().createEntitySnapshot(stored.data());
            if (isRecovery && isEntityPresent(world, location, snapshot)) {
                return;
            }
            Entity entity = snapshot.createEntity(location);
            if (entity instanceof Hanging hanging && Objects.nonNull(facing)) {
                hanging.setFacingDirection(facing, true);
            }
        } catch (IllegalArgumentException e) {
            AranarthCore.getInstance().getLogger().warning("An entity of ship " + record.getId() + " could not be placed back: " + e.getMessage());
        }
    }

    private static boolean isEntityPresent(World world, Location location, EntitySnapshot snapshot) {
        for (Entity nearby : world.getNearbyEntities(location, 0.75, 0.75, 0.75)) {
            if (nearby.getType() == snapshot.getEntityType()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Lifts every player whose feet or head are inside a block that was just placed to the first free space above.
     */
    private static void liftPlayers(World world, Set<Long> placed) {
        for (Player player : world.getPlayers()) {
            Block feet = player.getLocation().getBlock();
            if (!placed.contains(BlockPositionUtils.pack(feet)) && !placed.contains(BlockPositionUtils.pack(feet.getRelative(BlockFace.UP)))) {
                continue;
            }
            Location location = player.getLocation();
            for (int i = 0; i < LIFT_LIMIT; i++) {
                location.add(0, 1, 0);
                Block block = location.getBlock();
                if (block.isPassable() && block.getRelative(BlockFace.UP).isPassable()) {
                    location.setY(block.getY());
                    player.teleport(location);
                    break;
                }
            }
        }
    }

    /**
     * Puts the player's stored ship back on the water they are looking at, as a sailing ship.
     *
     * @param player The owner of the ship.
     */
    public static void summon(Player player) {
        ShipRecord record = null;
        for (ShipRecord waiting : waitingRecords.values()) {
            if (waiting.getState() == ShipState.STORED && waiting.getOwner().equals(player.getUniqueId())) {
                record = waiting;
            }
        }
        if (Objects.isNull(record)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.none_stored")));
            return;
        }
        if (!player.getWorld().getName().equals(record.getWorldName())) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.summon_wrong_world", "world", record.getWorldName())));
            return;
        }
        if (activeShips.size() >= MAX_SAILING) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.server_full")));
            pingServerFull(player);
            return;
        }
        Block target = getTargetWater(player);
        if (Objects.isNull(target)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.no_water")));
            return;
        }

        Map<Long, BaseBlock> blocks;
        try {
            blocks = ShipStorageUtils.loadBlocks(record.getId());
        } catch (IOException e) {
            AranarthCore.getInstance().getLogger().severe("Could not load ship " + record.getId() + ": " + e.getMessage());
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.load_failed")));
            return;
        }
        World world = target.getWorld();
        ShipBlueprint blueprint = ShipBuildUtils.createBlueprint(toBlockData(blocks), record.getBlockYaw(), getFrames(record, world));
        float yaw = player.getLocation().getYaw();
        double centerX = target.getX() + 0.5;
        double centerZ = target.getZ() + 0.5;
        if (!Ship.fits(world, blueprint, target.getY(), centerX, centerZ, yaw, null)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.no_water")));
            return;
        }

        record.setWaterBlockY(target.getY());
        record.setState(ShipState.SAILING);
        record.getSpots().clear();
        record.setFallback(target.getX(), target.getZ(), ShipBuildUtils.snapYaw(yaw));
        record.setPose(centerX, centerZ, yaw);
        try {
            ShipStorageUtils.saveRecord(record);
        } catch (IOException e) {
            record.setState(ShipState.STORED);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.load_failed")));
            return;
        }
        waitingRecords.remove(record.getId());
        spawnActive(record, blocks, blueprint, world, centerX, centerZ, yaw);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.summoned")));
    }

    /**
     * Provides the items in the item frames saved with a ship, to draw them while it sails.
     */
    private static List<ShipBuildUtils.FramePart> getFrames(ShipRecord record, World world) {
        List<ShipBuildUtils.FramePart> frames = new ArrayList<>();
        for (ShipRecord.StoredEntity stored : record.getEntities()) {
            if (Objects.isNull(stored.facing())) {
                continue;
            }
            try {
                Entity entity = Bukkit.getEntityFactory().createEntitySnapshot(stored.data()).createEntity(world);
                if (!(entity instanceof ItemFrame frame) || frame.getItem().getType().isAir()) {
                    continue;
                }
                BlockFace facing = BlockFace.valueOf(stored.facing());
                ItemStack item = frame.getItem();
                // The item sits against the wall the frame hangs on
                frames.add(new ShipBuildUtils.FramePart(item, stored.x() + 0.5 - facing.getModX() * 0.46, stored.y() + 0.5 - facing.getModY() * 0.46,
                        stored.z() + 0.5 - facing.getModZ() * 0.46, facing));
            } catch (IllegalArgumentException ignored) {
                // An unreadable frame is only left undrawn, it is still placed back when the ship parks
            }
        }
        return frames;
    }

    /**
     * Tells a joining player that their ship is waiting to be summoned.
     *
     * @param player The player.
     */
    public static void notifyStoredShip(Player player) {
        for (ShipRecord record : waitingRecords.values()) {
            if (record.getState() == ShipState.STORED && record.getOwner().equals(player.getUniqueId())) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.stored_join")));
                return;
            }
        }
    }

    /**
     * Seats a player who right-clicks a ship's seat, or the deck under it, in that seat. The helm is a seat too, and
     * its wheel takes the helm as well. On a player's ship only its owner takes the helm, and a passenger may only
     * board if the owner could not hurt them in PvP.
     *
     * @param e The event.
     * @return True if the clicked entity is part of a ship, so nothing else may react to the click.
     */
    public static boolean handleInteract(PlayerInteractEntityEvent e) {
        Entity clicked = e.getRightClicked();
        if (!isShipPart(clicked)) {
            return false;
        }

        e.setCancelled(true);
        Player player = e.getPlayer();
        if (e.getHand() != EquipmentSlot.HAND || player.isInsideVehicle()) {
            return true;
        }
        Ship clickedShip = null;
        Cow seat = null;
        boolean isHelm = false;
        for (Ship ship : ships) {
            if (ship.owns(clicked)) {
                clickedShip = ship;
                seat = ship.getSeatFor(clicked);
                isHelm = Objects.nonNull(seat) && ship.isHelm(seat);
                break;
            }
        }
        if (Objects.isNull(seat)) {
            return true;
        }
        if (!seat.getPassengers().isEmpty()) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, isHelm ? "ship.helm_taken" : "ship.seat_taken")));
            return true;
        }
        if (!canSit(player, activeShips.get(clickedShip), isHelm)) {
            return true;
        }

        if (seat.addPassenger(player) && isHelm) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.helm_controls")));
        }
        return true;
    }

    /**
     * Provides whether the player may take the seat, telling them why not.
     */
    private static boolean canSit(Player player, ActiveShip active, boolean isHelm) {
        if (Objects.isNull(active) || active.record.getOwner().equals(player.getUniqueId())) {
            return true;
        }
        if (isHelm) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.helm_owner_only")));
            return false;
        }
        Player owner = Bukkit.getPlayer(active.record.getOwner());
        if (Objects.isNull(owner) || DominionUtils.canAttackPlayer(owner, player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "ship.seat_not_allowed")));
            return false;
        }
        return true;
    }

    /**
     * Provides whether another ship fills any block the ship would fill at the given pose.
     *
     * @param world The world.
     * @param blueprint The shape of the ship.
     * @param waterBlockY The Y of the top water block the ship floats on.
     * @param centerX The X of the ship's center.
     * @param centerZ The Z of the ship's center.
     * @param yaw The direction the bow would face.
     * @param self The ship being moved, or null.
     * @return True if another ship is in the way.
     */
    public static boolean isBlockedByOtherShip(World world, ShipBlueprint blueprint, int waterBlockY, double centerX, double centerZ, float yaw, Ship self) {
        Set<Long> filled = null;
        for (Ship other : ships) {
            if (other == self || other.getWorld() != world) {
                continue;
            }
            double reach = blueprint.getRadius() + other.getBlueprint().getRadius();
            if (Math.hypot(other.getX() - centerX, other.getZ() - centerZ) > reach) {
                continue;
            }
            // A sailing ship meets another ship with its outside first, while a new ship may be placed overlapping one
            if (Objects.isNull(filled)) {
                filled = Objects.nonNull(self) ? Ship.getEdgeBlocks(blueprint, waterBlockY, centerX, centerZ, yaw)
                        : Ship.getFilledBlocks(blueprint, waterBlockY, centerX, centerZ, yaw);
            }
            Set<Long> otherFilled = other.getFilledBlocks();
            for (long block : filled) {
                if (otherFilled.contains(block)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Provides whether the block is filled by a ship or right beside one, where water must not freeze or the ship
     * would be stuck in the new ice.
     *
     * @param block The block.
     * @return True if a ship is in the block or beside it.
     */
    public static boolean isAtShip(Block block) {
        for (Ship ship : ships) {
            if (ship.getWorld() != block.getWorld()) {
                continue;
            }
            Set<Long> filled = ship.getFilledBlocks();
            for (int offsetX = -1; offsetX <= 1; offsetX++) {
                for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
                    if (filled.contains(BlockPositionUtils.pack(block.getX() + offsetX, block.getY(), block.getZ() + offsetZ))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Stops the entity pushing players. A mob pushes the players it overlaps on the server alone, which a player
     * swimming under a ship's deck shulkers gets as knockback their client never takes, and the anti-cheat flags.
     * The team's collision rule skips that pushing while the shulkers stay solid to stand on and can still be clicked.
     *
     * @param entity The ship's shulker or seat.
     */
    public static void joinNoPushTeam(Entity entity) {
        getNoPushTeam().addEntity(entity);
    }

    /**
     * Takes a removed ship piece off the team, so the saved scoreboard does not fill up with entities that are gone.
     *
     * @param entity The ship's shulker or seat.
     */
    public static void leaveNoPushTeam(Entity entity) {
        getNoPushTeam().removeEntity(entity);
    }

    /**
     * Provides the team that stops ship pieces pushing players, creating it the first time. The scoreboard is saved
     * but ship pieces never are, so whatever a crash left on the team is cleared on first use.
     *
     * @return The team.
     */
    private static Team getNoPushTeam() {
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team team = scoreboard.getTeam(NO_PUSH_TEAM);
        if (Objects.isNull(team)) {
            team = scoreboard.registerNewTeam(NO_PUSH_TEAM);
            team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        }
        if (!hasClearedNoPushTeam) {
            hasClearedNoPushTeam = true;
            for (String entry : team.getEntries()) {
                team.removeEntry(entry);
            }
        }
        return team;
    }

    /**
     * Provides whether the entity is one of the pieces a ship is made of.
     *
     * @param entity The entity.
     * @return True if the entity belongs to a ship.
     */
    public static boolean isShipPart(Entity entity) {
        return entity.getPersistentDataContainer().has(CustomKeys.SHIP_PART, PersistentDataType.BYTE);
    }

    /**
     * Provides the players seated on a ship during the last tick, the helmsman included.
     *
     * @return The UUIDs of the players aboard a ship.
     */
    public static Set<UUID> getShipPlayers() {
        Set<UUID> players = new HashSet<>();
        for (Ship ship : ships) {
            players.addAll(ship.getShipPlayers());
        }
        return players;
    }

    /**
     * Provides whether the player has a ship sailing or waiting to be summoned, as each player may only have one.
     */
    private static boolean hasShip(UUID uuid) {
        if (Objects.nonNull(getActiveShip(uuid))) {
            return true;
        }
        for (ShipRecord record : waitingRecords.values()) {
            if (record.getState() == ShipState.STORED && record.getOwner().equals(uuid)) {
                return true;
            }
        }
        return false;
    }

    private static Ship getActiveShip(UUID uuid) {
        for (Map.Entry<Ship, ActiveShip> entry : activeShips.entrySet()) {
            if (entry.getValue().record.getOwner().equals(uuid)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Tells the server owner on Discord that a player could not launch a ship because the server is full of them.
     */
    private static void pingServerFull(Player player) {
        long now = System.currentTimeMillis();
        if (now - lastFullPing < FULL_PING_COOLDOWN_MILLIS) {
            return;
        }
        lastFullPing = now;
        DiscordUtils.createNotification(Lang.getDefault("ship.discord_server_full", "player", player.getName(), "max", MAX_SAILING), player.getUniqueId());
    }

    private static void tickAll() {
        for (Ship ship : new ArrayList<>(ships)) {
            ActiveShip active = activeShips.get(ship);
            // A ship whose pieces were killed cannot sail on, but a player's ship is still parked or stored
            if (!ship.isIntact()) {
                if (Objects.nonNull(active)) {
                    parkOrStore(ship, active);
                } else {
                    ship.remove();
                    ships.remove(ship);
                }
                continue;
            }
            ship.tick();
            if (Objects.nonNull(active)) {
                tickActive(ship, active);
            }
        }
        stopIfIdle();
    }

    /**
     * Saves where a player ship sails, keeps its chunks loaded, offers its owner to dock when it stops, and parks it
     * once it has been left alone.
     */
    private static void tickActive(Ship ship, ActiveShip active) {
        active.ticks++;
        ShipRecord record = active.record;
        if (active.ticks % POSE_SAVE_TICKS == 0 && (record.getX() != ship.getX() || record.getZ() != ship.getZ() || record.getYaw() != ship.getYaw())) {
            record.setPose(ship.getX(), ship.getZ(), ship.getYaw());
            long now = System.currentTimeMillis();
            record.getSpots().removeIf(spot -> now - spot.time() > SPOT_MEMORY_MILLIS);
            ShipStorageUtils.trySaveRecord(record);
        }
        if (active.ticks % TICKET_REFRESH_TICKS == 0) {
            refreshTickets(ship, active);
        }

        Player owner = Bukkit.getPlayer(record.getOwner());
        Player helmsman = ship.getHelmsman();
        long now = System.currentTimeMillis();
        if (ship.hasJustStopped() && Objects.nonNull(helmsman) && helmsman.equals(owner) && now - active.lastDockPrompt > DOCK_PROMPT_COOLDOWN_MILLIS) {
            active.lastDockPrompt = now;
            Component button = ChatUtils.clickableCommand(toComponent(Lang.getFor(owner, "ship.dock_button")),
                    ChatUtils.translateToColor(Lang.getFor(owner, "ship.dock_button_hover")), "/ship dock", false);
            owner.sendMessage(toComponent(ChatUtils.chatMessage(Lang.getFor(owner, "ship.dock_prompt"))).append(Component.space()).append(button));
        }

        boolean isLeftAlone = Objects.isNull(owner) || (ship.getRiders().isEmpty()
                && (owner.getWorld() != ship.getWorld() || owner.getLocation().distanceSquared(ship.getLocation()) > OWNER_RANGE * OWNER_RANGE));
        active.leftAloneTicks = isLeftAlone ? active.leftAloneTicks + 1 : 0;
        if (active.leftAloneTicks < ABANDON_TICKS || (active.leftAloneTicks - ABANDON_TICKS) % ABANDON_RETRY_TICKS != 0 || ship.isMoving()) {
            return;
        }
        if (active.leftAloneTicks >= ABANDON_STORE_TICKS) {
            parkOrStore(ship, active);
            return;
        }
        int yaw = ShipBuildUtils.snapYaw(ship.getYaw());
        int pivotX = (int) Math.floor(ship.getX());
        int pivotZ = (int) Math.floor(ship.getZ());
        if (Objects.isNull(checkParkSpot(record, active.blocks, ship.getWorld(), pivotX, pivotZ, yaw, owner, true))) {
            park(ship, active, pivotX, pivotZ, yaw);
            if (Objects.nonNull(owner)) {
                owner.sendMessage(ChatUtils.chatMessage(Lang.getFor(owner, "ship.auto_docked")));
            }
        }
    }

    /**
     * Keeps the chunks under a sailing ship loaded, so it is never cut off by a chunk unloading.
     */
    private static void refreshTickets(Ship ship, ActiveShip active) {
        World world = ship.getWorld();
        Set<Long> needed = new HashSet<>();
        double radius = ship.getBlueprint().getRadius();
        int minChunkX = (int) Math.floor(ship.getX() - radius) >> 4;
        int maxChunkX = (int) Math.floor(ship.getX() + radius) >> 4;
        int minChunkZ = (int) Math.floor(ship.getZ() - radius) >> 4;
        int maxChunkZ = (int) Math.floor(ship.getZ() + radius) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                needed.add(Chunk.getChunkKey(chunkX, chunkZ));
            }
        }
        for (long chunk : needed) {
            if (active.heldChunks.add(chunk)) {
                world.addPluginChunkTicket((int) chunk, (int) (chunk >> 32), AranarthCore.getInstance());
            }
        }
        Iterator<Long> iterator = active.heldChunks.iterator();
        while (iterator.hasNext()) {
            long chunk = iterator.next();
            if (!needed.contains(chunk)) {
                world.removePluginChunkTicket((int) chunk, (int) (chunk >> 32), AranarthCore.getInstance());
                iterator.remove();
            }
        }
    }

    private static void releaseTickets(World world, ActiveShip active) {
        for (long chunk : active.heldChunks) {
            world.removePluginChunkTicket((int) chunk, (int) (chunk >> 32), AranarthCore.getInstance());
        }
        active.heldChunks.clear();
    }

    private static void stopIfIdle() {
        if (ships.isEmpty() && Objects.nonNull(task)) {
            task.cancel();
            task = null;
        }
    }

    /**
     * Deletes the files of ships parked long enough ago that the world has surely saved their blocks.
     */
    private static void cleanUpParked() {
        long now = System.currentTimeMillis();
        Iterator<ShipRecord> iterator = waitingRecords.values().iterator();
        while (iterator.hasNext()) {
            ShipRecord record = iterator.next();
            if (record.getState() == ShipState.PARKED && now - record.getParkedAt() > SPOT_MEMORY_MILLIS) {
                ShipStorageUtils.delete(record.getId());
                iterator.remove();
            }
        }
    }

    /**
     * Recovers every ship left in its save files. The world may have been saved before or after the ship's blocks
     * moved, chunk by chunk, so each chunk is checked: a chunk that still holds any of the ship's blocks at a spot is
     * left as the world has it, and only chunks holding none get the ship's blocks placed back.
     */
    private static void recoverAll() {
        if (!ShipStorageUtils.isAvailable()) {
            AranarthCore.getInstance().getLogger().warning("WorldEdit is not enabled, so ships in the ships folder were not recovered");
            return;
        }

        for (ShipRecord record : ShipStorageUtils.loadRecords()) {
            World world = Bukkit.getWorld(record.getWorldName());
            if (Objects.isNull(world)) {
                AranarthCore.getInstance().getLogger().warning("Ship " + record.getId() + " is in the missing world " + record.getWorldName());
                continue;
            }
            if (record.getState() == ShipState.STORED) {
                waitingRecords.put(record.getId(), record);
                continue;
            }

            Map<Long, BaseBlock> blocks;
            try {
                blocks = ShipStorageUtils.loadBlocks(record.getId());
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().severe("Could not load the blocks of ship " + record.getId() + ", its files were kept: " + e.getMessage());
                continue;
            }
            recover(record, blocks, world);
        }
    }

    private static void recover(ShipRecord record, Map<Long, BaseBlock> blocks, World world) {
        List<ShipRecord.Spot> spots = new ArrayList<>();
        if (record.getState() == ShipState.PARKED) {
            spots.add(new ShipRecord.Spot(record.getParkX(), record.getParkZ(), record.getParkYaw(), record.getParkedAt()));
        }
        List<ShipRecord.Spot> earlier = new ArrayList<>(record.getSpots());
        earlier.sort(Comparator.comparingLong(ShipRecord.Spot::time).reversed());
        spots.addAll(earlier);

        for (ShipRecord.Spot spot : spots) {
            Set<Chunk> chunksWithBlocks = getChunksWithBlocks(record, blocks, world, spot);
            if (!chunksWithBlocks.isEmpty()) {
                placeShip(record, blocks, world, spot.x(), spot.z(), spot.yaw(), chunk -> !chunksWithBlocks.contains(chunk), true);
                ShipStorageUtils.delete(record.getId());
                AranarthCore.getInstance().getLogger().info("Recovered ship " + record.getId() + " at " + spot.x() + ", " + spot.z());
                return;
            }
        }

        if (record.getState() == ShipState.PARKED) {
            placeShip(record, blocks, world, record.getParkX(), record.getParkZ(), record.getParkYaw(), chunk -> true, true);
            ShipStorageUtils.delete(record.getId());
            return;
        }

        // The ship was sailing when the server went down, so it parks close to where it last was
        int yaw = ShipBuildUtils.snapYaw(record.getYaw());
        int pivotX = (int) Math.floor(record.getX());
        int pivotZ = (int) Math.floor(record.getZ());
        if (Objects.isNull(checkParkSpot(record, blocks, world, pivotX, pivotZ, yaw, null, true))) {
            placeShip(record, blocks, world, pivotX, pivotZ, yaw, chunk -> true, false);
        } else if (Objects.isNull(checkParkSpot(record, blocks, world, record.getFallbackX(), record.getFallbackZ(), record.getFallbackYaw(), null, false))) {
            placeShip(record, blocks, world, record.getFallbackX(), record.getFallbackZ(), record.getFallbackYaw(), chunk -> true, false);
        } else {
            record.setState(ShipState.STORED);
            ShipStorageUtils.trySaveRecord(record);
            waitingRecords.put(record.getId(), record);
            AranarthCore.getInstance().getLogger().info("Ship " + record.getId() + " could not be parked after a restart and is waiting to be summoned");
            return;
        }
        ShipStorageUtils.delete(record.getId());
        AranarthCore.getInstance().getLogger().info("Parked ship " + record.getId() + " after a restart");
    }

    /**
     * Provides the chunks that still hold the ship's blocks at a spot. A chunk is saved all at once, so one the world
     * rolled back holds all of them; at least half must match, so a few look-alike blocks built there later never
     * count.
     */
    private static Set<Chunk> getChunksWithBlocks(ShipRecord record, Map<Long, BaseBlock> blocks, World world, ShipRecord.Spot spot) {
        Map<Chunk, int[]> counts = new HashMap<>();
        int turn = spot.yaw() - record.getBlockYaw();
        for (Map.Entry<Long, BaseBlock> entry : blocks.entrySet()) {
            Block target = getTarget(world, record, entry.getKey(), spot.x(), spot.z(), turn);
            // Expected blocks - matching blocks
            int[] count = counts.computeIfAbsent(target.getChunk(), chunk -> new int[2]);
            count[0]++;
            if (target.getType() == ShipStorageUtils.toBlockData(entry.getValue()).getMaterial()) {
                count[1]++;
            }
        }
        Set<Chunk> chunks = new HashSet<>();
        for (Map.Entry<Chunk, int[]> entry : counts.entrySet()) {
            if (entry.getValue()[1] * 2 >= entry.getValue()[0]) {
                chunks.add(entry.getKey());
            }
        }
        return chunks;
    }

    private static ShipBlueprint getSloop() {
        if (Objects.isNull(sloop)) {
            sloop = createSloop();
        }
        return sloop;
    }

    /**
     * Builds the sloop: a 5 wide, 9 long hull with railings, a mast with a square sail, a helm at the stern and three
     * seats for passengers.
     *
     * @return The sloop's blueprint.
     */
    private static ShipBlueprint createSloop() {
        ShipBlueprint blueprint = new ShipBlueprint();
        blueprint.setDeckSink(SLOOP_DECK_SINK);
        // Row Z - half the width of the hull in that row
        Map<Integer, Integer> halfWidths = new HashMap<>();
        halfWidths.put(4, 0);
        halfWidths.put(3, 1);
        for (int rowZ = -3; rowZ <= 2; rowZ++) {
            halfWidths.put(rowZ, 2);
        }
        halfWidths.put(-4, 1);
        for (Map.Entry<Integer, Integer> row : halfWidths.entrySet()) {
            for (int cellX = -row.getValue(); cellX <= row.getValue(); cellX++) {
                blueprint.addHullCell(cellX, row.getKey());
                // Nothing solid may be in the two blocks above the hull
                blueprint.addBodyCell(cellX, 0, row.getKey());
                blueprint.addBodyCell(cellX, 1, row.getKey());
            }
        }

        // The mast, the barrel and the wheel, which players bump into instead of walking through
        Set<ShipBlueprint.Cell> solidCells = Set.of(new ShipBlueprint.Cell(0, 1), new ShipBlueprint.Cell(1, 2), new ShipBlueprint.Cell(0, -2));
        Vector3f fullBlock = new Vector3f(1, 1, 1);
        for (ShipBlueprint.Cell cell : blueprint.getHullCells()) {
            int cellX = cell.x();
            int cellZ = cell.z();
            blueprint.addPart(Material.DARK_OAK_PLANKS.createBlockData(), new Vector3f(cellX - 0.5F, -1, cellZ - 0.5F), fullBlock);
            blueprint.addCollider(cellX, 0, cellZ);
            if (isEdge(blueprint, cellX, cellZ)) {
                blueprint.addPart(Material.STRIPPED_DARK_OAK_WOOD.createBlockData(), new Vector3f(cellX - 0.5F, 0, cellZ - 0.5F), fullBlock);
                blueprint.addPart(getRailing(blueprint, cellX, cellZ), new Vector3f(cellX - 0.5F, 1, cellZ - 0.5F), fullBlock);
                blueprint.addCollider(cellX, 1, cellZ);
            } else {
                blueprint.addPart(Material.SPRUCE_PLANKS.createBlockData(), new Vector3f(cellX - 0.5F, 0, cellZ - 0.5F), fullBlock);
                if (solidCells.contains(cell)) {
                    blueprint.addCollider(cellX, 1, cellZ);
                }
            }
        }

        // Mast, yard, sail and flag
        blueprint.addCenteredPart(Material.STRIPPED_SPRUCE_LOG.createBlockData(), 0, 1, 1, new Vector3f(0.35F, 6.5F, 0.35F));
        blueprint.addCenteredPart(getLog(Axis.X), 0, 6, 1.3F, new Vector3f(4.6F, 0.25F, 0.25F));
        blueprint.addCenteredPart(Material.WHITE_WOOL.createBlockData(), 0, 1.9F, 1.3F, new Vector3f(4.2F, 4, 0.08F));
        blueprint.addCenteredPart(Material.RED_WOOL.createBlockData(), 0.475F, 7, 1, new Vector3f(0.6F, 0.4F, 0.05F));
        // Bowsprit
        blueprint.addCenteredPart(getLog(Axis.Z), 0, 0.75F, 5.25F, new Vector3f(0.25F, 0.25F, 1.5F));
        // Cargo barrel
        blueprint.addPart(Material.BARREL.createBlockData(), new Vector3f(0.5F, 1, 1.5F), fullBlock);
        // Stern lanterns on the railing
        blueprint.addPart(Material.LANTERN.createBlockData(), new Vector3f(-1.5F, 2, -4.5F), fullBlock);
        blueprint.addPart(Material.LANTERN.createBlockData(), new Vector3f(0.5F, 2, -4.5F), fullBlock);

        // Helm: a seat at the stern facing a wheel on a post
        blueprint.addPart(Material.DARK_OAK_FENCE.createBlockData(), new Vector3f(-0.5F, 1, -2.5F), fullBlock);
        blueprint.addPart(getWheel(), new Vector3f(-0.4F, 1.45F, -2.45F), new Vector3f(0.8F, 0.8F, 0.8F));
        addStairSeat(blueprint, 0, -3, true, Set.of(new ShipBlueprint.Cell(0, -3), new ShipBlueprint.Cell(0, -2)));

        // Passenger seats facing the bow
        addStairSeat(blueprint, -1, -1, false, Set.of(new ShipBlueprint.Cell(-1, -1)));
        addStairSeat(blueprint, 1, -1, false, Set.of(new ShipBlueprint.Cell(1, -1)));
        addStairSeat(blueprint, -1, 2, false, Set.of(new ShipBlueprint.Cell(-1, 2)));
        return blueprint;
    }

    /**
     * Adds an upright stair on the deck facing the bow, and a seat on it.
     *
     * @param blueprint The blueprint.
     * @param cellX The X of the stair's cell.
     * @param cellZ The Z of the stair's cell.
     * @param isHelm Whether whoever sits here steers the ship.
     * @param cells The cells that seat the player who clicks on them.
     */
    private static void addStairSeat(ShipBlueprint blueprint, int cellX, int cellZ, boolean isHelm, Set<ShipBlueprint.Cell> cells) {
        Stairs stairs = (Stairs) Material.SPRUCE_STAIRS.createBlockData();
        // The back of the stair is on its facing side, so the rider faces the bow
        stairs.setFacing(BlockFace.NORTH);
        blueprint.addPart(stairs, new Vector3f(cellX - 0.5F, 1, cellZ - 0.5F), new Vector3f(1, 1, 1));
        blueprint.addSeat(new Vector(cellX, 1.5, cellZ), isHelm, cells);
    }

    /**
     * Provides whether a hull cell is on the outside of the hull, where the railing goes.
     *
     * @param blueprint The blueprint.
     * @param cellX The X of the cell.
     * @param cellZ The Z of the cell.
     * @return True if one of the four cells next to it is not part of the hull.
     */
    private static boolean isEdge(ShipBlueprint blueprint, int cellX, int cellZ) {
        return !blueprint.isHullCell(cellX + 1, cellZ) || !blueprint.isHullCell(cellX - 1, cellZ)
                || !blueprint.isHullCell(cellX, cellZ + 1) || !blueprint.isHullCell(cellX, cellZ - 1);
    }

    /**
     * Provides a railing fence that connects to the railings next to it. The ship's -Z is the block model's north.
     *
     * @param blueprint The blueprint.
     * @param cellX The X of the cell.
     * @param cellZ The Z of the cell.
     * @return The fence.
     */
    private static BlockData getRailing(ShipBlueprint blueprint, int cellX, int cellZ) {
        Fence fence = (Fence) Material.DARK_OAK_FENCE.createBlockData();
        fence.setFace(BlockFace.NORTH, isRailing(blueprint, cellX, cellZ - 1));
        fence.setFace(BlockFace.SOUTH, isRailing(blueprint, cellX, cellZ + 1));
        fence.setFace(BlockFace.EAST, isRailing(blueprint, cellX + 1, cellZ));
        fence.setFace(BlockFace.WEST, isRailing(blueprint, cellX - 1, cellZ));
        return fence;
    }

    private static boolean isRailing(ShipBlueprint blueprint, int cellX, int cellZ) {
        return blueprint.isHullCell(cellX, cellZ) && isEdge(blueprint, cellX, cellZ);
    }

    private static BlockData getLog(Axis axis) {
        Orientable log = (Orientable) Material.STRIPPED_SPRUCE_LOG.createBlockData();
        log.setAxis(axis);
        return log;
    }

    /**
     * Provides the helm's wheel: an open trapdoor standing upright on the side facing the helmsman.
     *
     * @return The wheel.
     */
    private static BlockData getWheel() {
        TrapDoor trapDoor = (TrapDoor) Material.DARK_OAK_TRAPDOOR.createBlockData();
        trapDoor.setFacing(BlockFace.SOUTH);
        trapDoor.setOpen(true);
        return trapDoor;
    }

    /**
     * Represents a player ship that is sailing: its record, its saved blocks, and what the ship tracks while it sails.
     */
    private static class ActiveShip {

        private final ShipRecord record;
        private final Map<Long, BaseBlock> blocks;
        private final Set<Long> heldChunks = new HashSet<>();
        private int ticks;
        private int leftAloneTicks;
        private long lastDockPrompt;

        private ActiveShip(ShipRecord record, Map<Long, BaseBlock> blocks) {
            this.record = record;
            this.blocks = blocks;
        }
    }

    /**
     * Represents a launch preview the player may confirm.
     *
     * @param start The block of the build they clicked.
     * @param expiresAt When the preview can no longer be confirmed, in epoch milliseconds.
     */
    private record PendingLaunch(Block start, long expiresAt) {
    }
}
