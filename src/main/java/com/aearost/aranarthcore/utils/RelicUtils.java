package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.RelicDestroyCause;
import com.aearost.aranarthcore.enums.RelicStatus;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.event.listener.grouped.PlayerRespawnEventListener;
import com.aearost.aranarthcore.gui.GuiShulker;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.Relic;
import com.aearost.aranarthcore.objects.RelicProgress;
import com.google.gson.JsonObject;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.BundleContents;
import io.papermc.paper.datacomponent.item.ItemContainerContents;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.AbstractVillager;
import org.bukkit.entity.Allay;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Steerable;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.awt.Color;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_ID;
import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_TYPE;

/**
 * Handles the Avatar relic instances: the network-wide cache, holders, the 60 second ownership transfer and the lock after
 * it, destruction, death drops, duplicate detection and the storage of mission progress.
 */
public class RelicUtils {

    /**
     * A held right-click repeats every 4 ticks, so the player still holds it while their last right-click is at most this
     * many ticks old.
     */
    public static final int HOLD_WINDOW_TICKS = 5;
    private static final long SCAN_INTERVAL_TICKS = 20L;
    private static final long LOOKUP_RETRY_TICKS = 20L * 60;
    /** How deep shulker boxes and bundles are searched for relics. */
    private static final int MAX_NESTING_DEPTH = 4;
    private static final int CURSOR_SLOT = -1;
    /** Crafting grid slots are stored as this offset minus the grid slot, so they never clash with inventory slots. */
    private static final int CRAFTING_GRID_OFFSET = -100;
    private static final Set<String> SURVIVAL_RELIC_WORLDS = Set.of("world", "world_nether", "world_the_end",
            "resource", "resource_nether", "resource_the_end");
    private static final Color TRANSFER_COLOR = new Color(255, 170, 0);
    private static final Color DESTROYED_COLOR = new Color(170, 0, 0);

    private static final Map<UUID, Relic> relics = new HashMap<>();
    private static final Map<UUID, Map<RelicType, RelicProgress>> progressByPlayer = new HashMap<>();
    /** Progress entries changed since they were last written to the database. */
    private static final Set<RelicProgress> dirtyProgress = new HashSet<>();
    /** Relic id - the non-owner holding it and since when. */
    private static final Map<UUID, TransferTimer> transferTimers = new HashMap<>();
    /** Relic id - the player whose inventory held it at the last scan of this server. */
    private static final Map<UUID, UUID> heldAtLastScan = new HashMap<>();
    /** Relic id - the lore last written onto one of its items, so unchanged lore is not rewritten every second. */
    private static final Map<UUID, List<String>> appliedLore = new HashMap<>();
    /** Relic id - the server tick an item entity of it last spawned, to tell spilled container contents from lost ones. */
    private static final Map<UUID, Integer> lastItemSpawnTick = new HashMap<>();
    /** Player UUID - the relics taken out of their inventory as they died, dropped once the death goes through. */
    private static final Map<UUID, List<ItemStack>> pendingDeathDrops = new HashMap<>();
    /** Relic ids this server did not know, being looked up in the database. */
    private static final Set<UUID> pendingLookups = ConcurrentHashMap.newKeySet();
    /** Writes relic rows one at a time, so the database always ends with the latest state of each relic. */
    private static ExecutorService writer;
    private static BukkitTask scanTask;
    private static BukkitTask flushTask;

    /**
     * Loads every relic and every player's mission progress, then starts the inventory scan and the progress flush.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        RelicConfig.load(plugin);
        writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "AranarthCore-Relics");
            thread.setDaemon(true);
            return thread;
        });
        relics.clear();
        progressByPlayer.clear();

        if (DatabaseManager.isActive()) {
            for (Relic relic : DatabaseManager.getInstance().loadAllRelics()) {
                relics.put(relic.getId(), relic);
            }
            for (RelicProgress relicProgress : DatabaseManager.getInstance().loadAllRelicProgress()) {
                progressByPlayer.computeIfAbsent(relicProgress.getUuid(), uuid -> new HashMap<>()).put(relicProgress.getType(), relicProgress);
            }
            AranarthCore.getInstance().getLogger().info("Loaded " + relics.size() + " relic(s) from MySQL");
        } else {
            AranarthCore.getInstance().getLogger().warning("MySQL is not active - relics will not be saved");
        }

        scanTask = Bukkit.getScheduler().runTaskTimer(plugin, RelicUtils::scan, SCAN_INTERVAL_TICKS, SCAN_INTERVAL_TICKS);
        long flushTicks = Math.max(1L, RelicConfig.getLong("Ownership.ProgressFlushSeconds")) * 20L;
        flushTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> flushProgress(false), flushTicks, flushTicks);
    }

    /**
     * Stops the scan, writes all buffered progress and waits for the pending relic writes to finish.
     */
    public static void disable() {
        if (Objects.nonNull(scanTask)) {
            scanTask.cancel();
            scanTask = null;
        }
        if (Objects.nonNull(flushTask)) {
            flushTask.cancel();
            flushTask = null;
        }
        flushProgress(true);
        if (Objects.isNull(writer)) {
            return;
        }

        writer.shutdown();
        try {
            if (!writer.awaitTermination(5, TimeUnit.SECONDS)) {
                AranarthCore.getInstance().getLogger().warning("Timed out waiting for relic writes to finish");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Determines if the item is a relic.
     *
     * @param item The item.
     * @return True if the item is a relic.
     */
    public static boolean isRelic(ItemStack item) {
        return Objects.nonNull(getRelicId(item));
    }

    /**
     * Provides the relic instance id stored on the item.
     *
     * @param item The item.
     * @return The relic id, or null if the item is not a relic.
     */
    public static UUID getRelicId(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return null;
        }
        String id = item.getPersistentDataContainer().get(RELIC_ID, PersistentDataType.STRING);
        if (Objects.isNull(id)) {
            return null;
        }
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException ignored) {
            // A malformed id can only come from an edited item, which is then not treated as a relic
            return null;
        }
    }

    /**
     * Provides the relic type stored on the item.
     *
     * @param item The item.
     * @return The relic type, or null if the item is not a relic.
     */
    public static RelicType getRelicType(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return null;
        }
        return RelicType.fromId(item.getPersistentDataContainer().get(RELIC_TYPE, PersistentDataType.STRING));
    }

    /**
     * Determines if the item is a relic, or a shulker box or bundle holding one at any depth.
     *
     * @param item The item.
     * @return True if a relic is found.
     */
    public static boolean containsRelic(ItemStack item) {
        return !collectRelicIds(item).isEmpty();
    }

    /**
     * Provides the ids of every relic that is the item or is held inside it at any depth.
     *
     * @param item The item.
     * @return The relic ids, empty if there are none.
     */
    public static List<UUID> collectRelicIds(ItemStack item) {
        List<UUID> ids = new ArrayList<>();
        collectRelicIds(item, ids, 0);
        return ids;
    }

    private static void collectRelicIds(ItemStack item, List<UUID> ids, int depth) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return;
        }
        UUID id = getRelicId(item);
        if (Objects.nonNull(id)) {
            ids.add(id);
            return;
        }
        if (depth >= MAX_NESTING_DEPTH) {
            return;
        }
        for (ItemStack inner : getContents(item)) {
            collectRelicIds(inner, ids, depth + 1);
        }
    }

    /**
     * Determines if relic powers work in the world: the Survival and resource worlds of the Survival server and the SMP
     * survival worlds. Spawn, shops, creative, plots and the arena are excluded.
     *
     * @param worldName The world name.
     * @return True if relic powers work there.
     */
    public static boolean isRelicWorld(String worldName) {
        if (Objects.isNull(worldName)) {
            return false;
        }
        return SURVIVAL_RELIC_WORLDS.contains(worldName) || AranarthUtils.isSmpWorld(worldName);
    }

    /**
     * Determines if a right-click on the target swings a relic-wielder's main-hand sword at it: a player or any mob, the
     * same as a left-click. Villagers, allays, pets, mounts and Dominion Defenders keep their usual right-click unless they
     * are after the player.
     *
     * @param player The player swinging.
     * @param target The entity they right-clicked.
     * @return True if the right-click is a swing at the target.
     */
    public static boolean isStrikeable(Player player, LivingEntity target) {
        if (target.equals(player) || target instanceof ArmorStand || target.isDead() || DefenderUtils.isDefender(target.getUniqueId())) {
            return false;
        }
        if (target instanceof Player targetPlayer) {
            return targetPlayer.getGameMode() != GameMode.CREATIVE && targetPlayer.getGameMode() != GameMode.SPECTATOR;
        }
        if (!(target instanceof Mob mob)) {
            return false;
        }
        if (target instanceof Enemy || player.equals(mob.getTarget())) {
            return true;
        }
        if (target instanceof AbstractVillager || target instanceof Allay || target instanceof AbstractHorse || target instanceof HappyGhast) {
            return false;
        }
        if (target instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !(target instanceof Steerable steerable && steerable.hasSaddle());
    }

    /**
     * Provides the extra damage a weapon's Sharpness, Smite and Bane of Arthropods add to a hit on the target, the same as
     * the game adds to a left-click swing, which a swing dealt by the plugin does not get on its own.
     *
     * @param weapon The weapon swung.
     * @param target The entity hit.
     * @return The extra damage.
     */
    public static double getMeleeEnchantmentDamage(ItemStack weapon, LivingEntity target) {
        double bonus = 0;
        int sharpness = weapon.getEnchantmentLevel(Enchantment.SHARPNESS);
        if (sharpness > 0) {
            bonus += 0.5 * sharpness + 0.5;
        }
        if (Tag.ENTITY_TYPES_SENSITIVE_TO_SMITE.isTagged(target.getType())) {
            bonus += 2.5 * weapon.getEnchantmentLevel(Enchantment.SMITE);
        }
        if (Tag.ENTITY_TYPES_SENSITIVE_TO_BANE_OF_ARTHROPODS.isTagged(target.getType())) {
            bonus += 2.5 * weapon.getEnchantmentLevel(Enchantment.BANE_OF_ARTHROPODS);
        }
        return bonus;
    }

    /**
     * Clears the short immunity a hit leaves on its target, on the next tick, so a swing of the other sword of a pair soon
     * after is not cut down to nothing. Each sword's own cooldown still limits how often it can swing.
     *
     * @param target The entity hit.
     */
    public static void clearHitImmunity(LivingEntity target) {
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            if (target.isValid()) {
                target.setNoDamageTicks(0);
            }
        });
    }

    public static Relic getRelic(UUID id) {
        return relics.get(id);
    }

    /**
     * Provides every relic instance known to this server, destroyed ones included.
     *
     * @return An unmodifiable view of the relics.
     */
    public static Collection<Relic> getRelics() {
        return Collections.unmodifiableCollection(relics.values());
    }

    /**
     * Creates a new relic instance owned by the player, saves it and provides its item.
     *
     * @param type The relic type.
     * @param ownerUuid The player who receives it.
     * @return The new relic's item.
     */
    public static ItemStack createRelic(RelicType type, UUID ownerUuid) {
        Relic relic = new Relic(UUID.randomUUID(), type, ownerUuid, ownerUuid, System.currentTimeMillis());
        relics.put(relic.getId(), relic);
        persist(relic);
        AranarthCore.getInstance().getLogger().info("Created relic " + relic.getId() + " (" + type.getId() + ") for " + ownerUuid);
        return RelicItemFactory.createItem(relic);
    }

    /**
     * Scans the inventories of every online player once a second to track who holds each relic, run the ownership
     * transfer timers, remove duplicates and keep each relic's lore current.
     */
    private static void scan() {
        long now = System.currentTimeMillis();
        Map<UUID, List<SeenRelic>> seen = new HashMap<>();
        Set<UUID> skippedPlayers = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isInventoryUnavailable(player) || isHeldShulkerOpen(player)) {
                skippedPlayers.add(player.getUniqueId());
                continue;
            }
            scanPlayer(player, seen);
        }

        Map<UUID, UUID> heldNow = new HashMap<>();
        for (Map.Entry<UUID, List<SeenRelic>> entry : seen.entrySet()) {
            UUID id = entry.getKey();
            List<SeenRelic> copies = entry.getValue();
            Relic relic = relics.get(id);
            if (Objects.isNull(relic)) {
                lookUp(id, getRelicType(copies.getFirst().item()), copies.getFirst().player());
                continue;
            }
            if (relic.isDestroyed()) {
                for (SeenRelic copy : copies) {
                    removeCopy(id, copy);
                }
                alertCouncil("relic.removed_destroyed", copies.getFirst().player().getName(), relic);
                continue;
            }

            SeenRelic kept = copies.size() > 1 ? resolveDuplicates(relic, copies) : copies.getFirst();
            updateHolder(relic, kept.player());
            rememberItem(relic, kept.item());
            updateTransferTimer(relic, kept.player(), now);
            if (!kept.isNested()) {
                refreshItem(relic, kept);
            }
            heldNow.put(id, kept.player().getUniqueId());
        }

        // Relics that left an online player's inventory on this server were put somewhere else
        for (Map.Entry<UUID, UUID> entry : heldAtLastScan.entrySet()) {
            UUID id = entry.getKey();
            UUID holder = entry.getValue();
            if (heldNow.containsKey(id)) {
                continue;
            }
            if (skippedPlayers.contains(holder)) {
                heldNow.put(id, holder);
                continue;
            }
            Relic relic = relics.get(id);
            if (Objects.nonNull(relic) && relic.getStatus() == RelicStatus.HELD && Objects.nonNull(Bukkit.getPlayer(holder))) {
                relic.setStatus(RelicStatus.STORED);
                persist(relic);
            }
        }
        heldAtLastScan.clear();
        heldAtLastScan.putAll(heldNow);
        transferTimers.keySet().removeIf(id -> !heldNow.containsKey(id));
        RelicMissionUtils.tick();

        // Model states that follow the world rather than the holder
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (skippedPlayers.contains(player.getUniqueId())) {
                continue;
            }
            GliderRelicUtils.refreshItems(player);
            SwordRelicUtils.refreshItems(player);
            GauntletRelicUtils.refreshItems(player);
            HookSwordsRelicUtils.refreshItems(player);
            RelicPairSwingUtils.refreshItems(player);
        }
        MaskRelicUtils.refreshMapHiding();
    }

    /**
     * Stores the item's custom name and enchantments on the relic, so {@code /relic} can show the exact item even after
     * it is lost.
     */
    private static void rememberItem(Relic relic, ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }

        String customName = null;
        String relicName = ChatUtils.translateToColor(Lang.getDefault(relic.getType().getNameKey()));
        Component displayName = meta.displayName();
        if (Objects.nonNull(displayName) && !meta.getDisplayName().equals(relicName)) {
            customName = GsonComponentSerializer.gson().serialize(displayName);
        }
        List<String> enchantmentPairs = new ArrayList<>();
        for (Map.Entry<Enchantment, Integer> entry : meta.getEnchants().entrySet()) {
            enchantmentPairs.add(entry.getKey().getKey() + ":" + entry.getValue());
        }
        Collections.sort(enchantmentPairs);
        String enchantments = enchantmentPairs.isEmpty() ? null : String.join(",", enchantmentPairs);
        if (Objects.equals(customName, relic.getCustomName()) && Objects.equals(enchantments, relic.getEnchantments())) {
            return;
        }

        relic.setCustomName(customName);
        relic.setEnchantments(enchantments);
        persist(relic);
    }

    /**
     * Determines if the player's inventory may receive or give up relics on this server right now. It may not while their
     * survival inventory is swapped out for creative or is being handed over to the other server.
     *
     * @param player The player.
     * @return True if relics may be added to or taken from their inventory.
     */
    public static boolean isInventoryAvailable(Player player) {
        return !isInventoryUnavailable(player);
    }

    /**
     * Determines if the player's inventory must not be scanned, as it is not theirs on this server right now.
     */
    private static boolean isInventoryUnavailable(Player player) {
        UUID uuid = player.getUniqueId();
        if (CreativeSwapUtils.isSwapped(uuid)) {
            return true;
        }
        if (!NetworkManager.isActive()) {
            return false;
        }
        NetworkManager networkManager = NetworkManager.getInstance();
        return networkManager.isNonAuthoritative(uuid) || networkManager.isTransferring(uuid) || networkManager.isLocked(uuid);
    }

    /**
     * Determines if the player has a shulker box from their inventory open. Until it closes, the shulker item still holds
     * its old contents, which would look like duplicates of anything taken out, and changing it would make the GUI
     * discard its changes on close.
     */
    private static boolean isHeldShulkerOpen(Player player) {
        return GuiShulker.isOpen(player.getOpenInventory());
    }

    /**
     * Adds every relic in the player's inventory, cursor and crafting grid to the seen relics, including relics in
     * shulker boxes and bundles. Containers the player has open are not their inventory, so they are skipped.
     */
    private static void scanPlayer(Player player, Map<UUID, List<SeenRelic>> seen) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            collectSeen(contents[slot], player, slot, false, seen, 0);
        }
        collectSeen(player.getItemOnCursor(), player, CURSOR_SLOT, false, seen, 0);

        InventoryView view = player.getOpenInventory();
        if (view.getType() == InventoryType.CRAFTING) {
            Inventory grid = view.getTopInventory();
            // Slot 0 is the crafting result, which is not a real item yet
            for (int gridSlot = 1; gridSlot < grid.getSize(); gridSlot++) {
                collectSeen(grid.getItem(gridSlot), player, CRAFTING_GRID_OFFSET - gridSlot, false, seen, 0);
            }
        }
    }

    private static void collectSeen(ItemStack item, Player player, int slot, boolean isNested, Map<UUID, List<SeenRelic>> seen, int depth) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return;
        }
        UUID id = getRelicId(item);
        if (Objects.nonNull(id)) {
            seen.computeIfAbsent(id, key -> new ArrayList<>()).add(new SeenRelic(player, slot, isNested, item));
            return;
        }
        if (depth >= MAX_NESTING_DEPTH) {
            return;
        }
        for (ItemStack inner : getContents(item)) {
            collectSeen(inner, player, slot, true, seen, depth + 1);
        }
    }

    /**
     * Keeps one copy of a relic that was found more than once and deletes the others, alerting the Council.
     * The copy of the player the database says holds it is kept, preferring one that is not inside a container.
     *
     * @return The copy that was kept.
     */
    private static SeenRelic resolveDuplicates(Relic relic, List<SeenRelic> copies) {
        SeenRelic kept = null;
        for (SeenRelic copy : copies) {
            boolean isHolder = copy.player().getUniqueId().equals(relic.getHolderUuid());
            if (isHolder && !copy.isNested()) {
                kept = copy;
                break;
            }
            if (Objects.isNull(kept) || (isHolder && !kept.player().getUniqueId().equals(relic.getHolderUuid()))) {
                kept = copy;
            }
        }

        for (SeenRelic copy : copies) {
            if (copy == kept) {
                continue;
            }
            removeCopy(relic.getId(), copy);
            AranarthCore.getInstance().getLogger().warning("Removed a duplicate of relic " + relic.getId() + " (" + relic.getType().getId()
                    + ") from " + copy.player().getName() + ", kept the copy of " + kept.player().getName());
            alertCouncil("relic.removed_duplicate", copy.player().getName(), relic);
        }
        return kept;
    }

    /**
     * Deletes one copy of the relic from where it was seen, taking it out of its shulker box or bundle if it is nested.
     */
    private static void removeCopy(UUID id, SeenRelic copy) {
        Player player = copy.player();
        ItemStack current = getSlot(player, copy.slot());
        if (Objects.isNull(current) || current.isEmpty()) {
            return;
        }
        if (copy.isNested()) {
            setSlot(player, copy.slot(), stripRelics(current, id::equals, null, new int[]{1}));
        } else {
            setSlot(player, copy.slot(), null);
        }
    }

    private static ItemStack getSlot(Player player, int slot) {
        if (slot == CURSOR_SLOT) {
            return player.getItemOnCursor();
        }
        if (slot <= CRAFTING_GRID_OFFSET) {
            return player.getOpenInventory().getTopInventory().getItem(CRAFTING_GRID_OFFSET - slot);
        }
        return player.getInventory().getItem(slot);
    }

    private static void setSlot(Player player, int slot, ItemStack item) {
        if (slot == CURSOR_SLOT) {
            player.setItemOnCursor(item);
        } else if (slot <= CRAFTING_GRID_OFFSET) {
            player.getOpenInventory().getTopInventory().setItem(CRAFTING_GRID_OFFSET - slot, item);
        } else {
            player.getInventory().setItem(slot, item);
        }
    }

    /**
     * Records the player as the relic's holder on this server. A relic can only reach another server in its holder's own
     * inventory, so one that turns up with someone else while it is still held on the other server was duplicated (a
     * crash or a rollback), and the Council is told. Neither copy is removed, as this server cannot tell which is real.
     */
    private static void updateHolder(Relic relic, Player player) {
        String server = getThisServer();
        if (player.getUniqueId().equals(relic.getHolderUuid()) && relic.getStatus() == RelicStatus.HELD && server.equals(relic.getHolderServer())) {
            return;
        }

        boolean isHeldElsewhere = relic.getStatus() == RelicStatus.HELD && Objects.nonNull(relic.getHolderServer())
                && !server.equals(relic.getHolderServer());
        if (isHeldElsewhere && Objects.nonNull(relic.getHolderUuid()) && !player.getUniqueId().equals(relic.getHolderUuid())) {
            AranarthCore.getInstance().getLogger().warning("Relic " + relic.getId() + " (" + relic.getType().getId() + ") turned up with "
                    + player.getName() + " while still held by " + relic.getHolderUuid() + " on " + relic.getHolderServer());
            alertCouncil("relic.possible_duplicate", player.getName(), relic);
        }
        relic.setHolderUuid(player.getUniqueId());
        relic.setHolderServer(server);
        relic.setStatus(RelicStatus.HELD);
        persist(relic);
    }

    /**
     * Runs the 60 second timer of a non-owner holding the relic, transferring ownership once it is done. The timer does
     * not run while the ownership lock is active, or for players who are not in Survival or Adventure mode.
     */
    private static void updateTransferTimer(Relic relic, Player player, long now) {
        UUID uuid = player.getUniqueId();
        boolean canBecomeOwner = player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE;
        if (uuid.equals(relic.getOwnerUuid()) || relic.isLocked() || !canBecomeOwner) {
            transferTimers.remove(relic.getId());
            return;
        }

        TransferTimer timer = transferTimers.get(relic.getId());
        if (Objects.isNull(timer) || !timer.holderUuid().equals(uuid)) {
            transferTimers.put(relic.getId(), new TransferTimer(uuid, now));
            return;
        }
        if (now - timer.startedAt() >= RelicConfig.getLong("Ownership.TransferSeconds") * 1000L) {
            transferTimers.remove(relic.getId());
            transferOwnership(relic, player);
        }
    }

    /**
     * Makes the player the owner of the relic, starts the ownership lock and announces it on both servers and Discord.
     *
     * @param relic The relic.
     * @param newOwner The new owner.
     */
    public static void transferOwnership(Relic relic, OfflinePlayer newOwner) {
        UUID previousOwner = relic.getOwnerUuid();
        relic.setOwnerUuid(newOwner.getUniqueId());
        relic.setOwnedSince(System.currentTimeMillis());
        relic.setLockUntil(System.currentTimeMillis() + RelicConfig.getLong("Ownership.LockMinutes") * 60_000L);
        persist(relic);

        String newOwnerName = AranarthUtils.getNickname(newOwner);
        String previousOwnerName = AranarthUtils.getNickname(Bukkit.getOfflinePlayer(previousOwner));
        Lang.broadcast("relic.transferred", "player", newOwnerName, "relic", Lang.key(relic.getType().getNameKey()), "owner", previousOwnerName);
        DiscordUtils.rolesAndLoreMessage(Lang.getDefault("relic.transferred", "player", newOwnerName, "relic",
                Lang.getDefault(relic.getType().getNameKey()), "owner", previousOwnerName), TRANSFER_COLOR);
        AranarthCore.getInstance().getLogger().info("Relic " + relic.getId() + " (" + relic.getType().getId() + ") now belongs to "
                + newOwner.getName() + " (was " + previousOwner + ")");
    }

    /**
     * Makes the player the owner of the relic without a broadcast or a new lock, used by {@code /relic setowner}.
     *
     * @param relic The relic.
     * @param ownerUuid The new owner.
     */
    public static void setOwner(Relic relic, UUID ownerUuid) {
        relic.setOwnerUuid(ownerUuid);
        relic.setOwnedSince(System.currentTimeMillis());
        persist(relic);
    }

    /**
     * Provides the living relic whose id is the given text or starts with it.
     *
     * @param idText The full relic id, or at least its first 4 characters.
     * @return The relic, or null if none or more than one relic matches.
     */
    public static Relic findRelic(String idText) {
        String lowerId = idText.toLowerCase();
        if (lowerId.length() < 4) {
            return null;
        }
        Relic found = null;
        for (Relic relic : relics.values()) {
            if (!relic.getId().toString().startsWith(lowerId)) {
                continue;
            }
            if (Objects.nonNull(found)) {
                return null;
            }
            found = relic;
        }
        return found;
    }

    /**
     * Takes the first relic of the type out of the player's inventory, not counting shulker boxes and bundles.
     *
     * @param player The player.
     * @param type The relic type.
     * @return The relic item that was taken, or null if they hold none of that type.
     */
    public static ItemStack takeRelic(Player player, RelicType type) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            if (isRelic(contents[slot]) && getRelicType(contents[slot]) == type) {
                ItemStack taken = contents[slot].clone();
                inventory.setItem(slot, null);
                heldAtLastScan.remove(getRelicId(taken));
                return taken;
            }
        }
        return null;
    }

    /**
     * Rewrites the relic item's lore when the owner or lock changed, gives it a model state if it has none and makes it
     * wear down if it cannot.
     */
    private static void refreshItem(Relic relic, SeenRelic copy) {
        List<String> lore = RelicItemFactory.buildLore(relic);
        boolean isLoreCurrent = lore.equals(appliedLore.get(relic.getId()));
        boolean isMissingDamage = RelicItemFactory.isMissingDamage(copy.item());
        if (isLoreCurrent && RelicItemFactory.hasState(copy.item()) && !isMissingDamage) {
            return;
        }

        ItemStack item = copy.item().clone();
        RelicItemFactory.applyLore(item, lore);
        if (!RelicItemFactory.hasState(item)) {
            RelicItemFactory.setState(item, RelicItemFactory.getInitialState(relic.getType()));
        }
        if (isMissingDamage) {
            item.setData(DataComponentTypes.DAMAGE, 0);
        }
        setSlot(copy.player(), copy.slot(), item);
        appliedLore.put(relic.getId(), lore);
    }

    /**
     * Loads a relic this server does not know from the database. A relic with no row at all (a failed write, or a
     * database restored from a backup) is adopted by its holder rather than deleted, and the Council is told.
     */
    private static void lookUp(UUID id, RelicType type, Player holder) {
        if (!DatabaseManager.isActive() || Objects.isNull(type) || !pendingLookups.add(id)) {
            return;
        }

        Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
            Relic relic;
            try {
                relic = DatabaseManager.getInstance().loadRelic(id);
            } catch (SQLException e) {
                AranarthCore.getInstance().getLogger().warning("[DB] Failed to look up relic " + id + ", retrying in a minute: " + e.getMessage());
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> pendingLookups.remove(id), LOOKUP_RETRY_TICKS);
                return;
            }
            Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                pendingLookups.remove(id);
                if (Objects.nonNull(relic)) {
                    relics.putIfAbsent(id, relic);
                    return;
                }
                if (relics.containsKey(id)) {
                    return;
                }
                Relic adopted = new Relic(id, type, holder.getUniqueId(), holder.getUniqueId(), System.currentTimeMillis());
                relics.put(id, adopted);
                persist(adopted);
                AranarthCore.getInstance().getLogger().warning("Relic " + id + " (" + type.getId() + ") held by " + holder.getName()
                        + " had no database row, so it was recreated with them as its owner");
                alertCouncil("relic.adopted", holder.getName(), adopted);
            });
        });
    }

    /**
     * Takes every relic out of a dying player's inventory, cursor, crafting grid and the shulker boxes and bundles in it,
     * so they are dropped even with Soulbound or keepInventory and are never captured by the Reaper.
     * Relics stay with the player in the arena, creative worlds, a spar and a 1v1.
     *
     * @param e The event.
     */
    public static void takeDeathDrops(PlayerDeathEvent e) {
        Player player = e.getEntity();
        if (!isDroppedOnDeath(player)) {
            return;
        }

        List<ItemStack> taken = new ArrayList<>();
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            takeRelics(player, slot, taken);
        }
        takeRelics(player, CURSOR_SLOT, taken);
        InventoryView view = player.getOpenInventory();
        if (view.getType() == InventoryType.CRAFTING) {
            for (int gridSlot = 1; gridSlot < view.getTopInventory().getSize(); gridSlot++) {
                takeRelics(player, CRAFTING_GRID_OFFSET - gridSlot, taken);
            }
        }

        // The drops are copies of the inventory, so the relics are taken out of them too
        Set<UUID> takenIds = new HashSet<>();
        for (ItemStack relic : taken) {
            takenIds.add(getRelicId(relic));
        }
        ListIterator<ItemStack> drops = e.getDrops().listIterator();
        while (drops.hasNext()) {
            ItemStack drop = drops.next();
            List<ItemStack> fromDrop = new ArrayList<>();
            ItemStack stripped = isRelic(drop) ? null : stripRelics(drop, id -> true, fromDrop, new int[]{Integer.MAX_VALUE});
            if (isRelic(drop)) {
                fromDrop.add(drop);
            }
            if (fromDrop.isEmpty()) {
                continue;
            }
            if (Objects.isNull(stripped)) {
                drops.remove();
            } else {
                drops.set(stripped);
            }
            // A relic only in the drops, such as one added by another plugin, is still dropped once
            for (ItemStack relic : fromDrop) {
                if (takenIds.add(getRelicId(relic))) {
                    taken.add(relic);
                }
            }
        }

        if (!taken.isEmpty()) {
            pendingDeathDrops.put(player.getUniqueId(), taken);
        }
    }

    /**
     * Drops the relics taken from a dying player at their death location, or gives them back if the death was cancelled.
     *
     * @param e The event.
     */
    public static void dropDeathDrops(PlayerDeathEvent e) {
        Player player = e.getEntity();
        List<ItemStack> taken = pendingDeathDrops.remove(player.getUniqueId());
        if (Objects.isNull(taken)) {
            return;
        }

        Location location = player.getLocation();
        if (e.isCancelled()) {
            for (ItemStack leftover : player.getInventory().addItem(taken.toArray(new ItemStack[0])).values()) {
                player.getWorld().dropItemNaturally(location, leftover);
            }
            return;
        }
        for (ItemStack relic : taken) {
            player.getWorld().dropItemNaturally(location, relic);
            AranarthCore.getInstance().getLogger().info("Dropped relic " + getRelicId(relic) + " on the death of " + player.getName()
                    + " at " + location.getWorld().getName() + " " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
        }
    }

    private static boolean isDroppedOnDeath(Player player) {
        UUID uuid = player.getUniqueId();
        String worldName = player.getWorld().getName();
        if (PlayerRespawnEventListener.isDuplicateDeath(uuid) || CreativeSwapUtils.isSwapped(uuid)) {
            return false;
        }
        if (worldName.equalsIgnoreCase("arena") || worldName.startsWith("creative")) {
            return false;
        }
        // A visitor on the SMP could not pick their relics back up
        if (SmpVisitorUtils.isVisitor(player)) {
            return false;
        }
        return Objects.isNull(SparUtils.getPartner(uuid)) && !DuelUtils.isInDuel(uuid);
    }

    /**
     * Moves the relics in the slot (the relic itself, or the ones inside a shulker box or bundle) into the taken list.
     */
    private static void takeRelics(Player player, int slot, List<ItemStack> taken) {
        ItemStack item = getSlot(player, slot);
        if (Objects.isNull(item) || item.isEmpty()) {
            return;
        }
        if (isRelic(item)) {
            taken.add(item.clone());
            setSlot(player, slot, null);
            return;
        }
        if (containsRelic(item)) {
            setSlot(player, slot, stripRelics(item, id -> true, taken, new int[]{Integer.MAX_VALUE}));
        }
    }

    /**
     * Marks a relic as dropped when an item entity of it spawns, such as a player dropping it or a shulker box spilling.
     *
     * @param item The spawned item entity.
     */
    public static void handleItemSpawn(Item item) {
        UUID id = getRelicId(item.getItemStack());
        if (Objects.isNull(id)) {
            return;
        }

        lastItemSpawnTick.put(id, Bukkit.getCurrentTick());
        Relic relic = relics.get(id);
        if (Objects.nonNull(relic) && !relic.isDestroyed() && relic.getStatus() != RelicStatus.DROPPED) {
            relic.setStatus(RelicStatus.DROPPED);
            persist(relic);
        }
    }

    /**
     * Destroys relics whose item entity burns, touches a cactus, explodes, falls into the void or despawns, including
     * relics inside a shulker box or bundle that is lost the same way. A container that spills its contents instead
     * (vanilla does this when it burns or explodes) leaves the spilled relics to their own fate.
     *
     * @param e The event.
     */
    public static void handleItemRemoved(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof Item itemEntity)) {
            return;
        }

        ItemStack stack = itemEntity.getItemStack();
        RelicDestroyCause cause = switch (e.getCause()) {
            case DEATH -> {
                EntityDamageEvent lastDamage = itemEntity.getLastDamageCause();
                yield RelicDestroyCause.fromDamageCause(Objects.isNull(lastDamage) ? null : lastDamage.getCause());
            }
            case DESPAWN -> RelicDestroyCause.DESPAWN;
            case OUT_OF_WORLD -> RelicDestroyCause.VOID;
            default -> null;
        };

        UUID id = getRelicId(stack);
        if (Objects.nonNull(id)) {
            Relic relic = relics.get(id);
            if (Objects.isNull(relic)) {
                return;
            }
            if (Objects.nonNull(cause)) {
                destroy(relic, cause);
            } else if (e.getCause() == EntityRemoveEvent.Cause.PICKUP && relic.getStatus() == RelicStatus.DROPPED) {
                // A player picking it up is seen by the next scan, anything else (hoppers, mobs) stores it
                relic.setStatus(RelicStatus.STORED);
                persist(relic);
            }
            return;
        }

        if (Objects.isNull(cause)) {
            return;
        }
        List<UUID> nestedIds = collectRelicIds(stack);
        if (nestedIds.isEmpty()) {
            return;
        }
        int removedTick = Bukkit.getCurrentTick();
        // Spilled contents spawn before the container is removed, so they are known by the next tick
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            for (UUID nestedId : nestedIds) {
                Relic relic = relics.get(nestedId);
                Integer spawnTick = lastItemSpawnTick.get(nestedId);
                if (Objects.isNull(relic) || (Objects.nonNull(spawnTick) && spawnTick >= removedTick)) {
                    continue;
                }
                destroy(relic, cause);
            }
        });
    }

    /**
     * Destroys a relic whose durability ran out.
     *
     * @param e The event.
     */
    public static void handleItemBreak(PlayerItemBreakEvent e) {
        UUID id = getRelicId(e.getBrokenItem());
        if (Objects.isNull(id)) {
            return;
        }
        Relic relic = relics.get(id);
        if (Objects.nonNull(relic)) {
            destroy(relic, RelicDestroyCause.BROKEN);
        }
    }

    /**
     * Destroys the relic forever, announcing how on both servers and Discord. Its row is kept for the /relic history.
     *
     * @param relic The relic.
     * @param cause How it was destroyed.
     */
    public static void destroy(Relic relic, RelicDestroyCause cause) {
        if (relic.isDestroyed()) {
            return;
        }

        relic.setStatus(RelicStatus.DESTROYED);
        relic.setDestroyedCause(cause);
        relic.setDestroyedAt(System.currentTimeMillis());
        transferTimers.remove(relic.getId());
        heldAtLastScan.remove(relic.getId());
        appliedLore.remove(relic.getId());
        persist(relic);

        String ownerName = AranarthUtils.getNickname(Bukkit.getOfflinePlayer(relic.getOwnerUuid()));
        Lang.broadcast(cause.getMessageKey(), "owner", ownerName, "relic", Lang.key(relic.getType().getNameKey()));
        DiscordUtils.rolesAndLoreMessage(Lang.getDefault(cause.getMessageKey(), "owner", ownerName, "relic",
                Lang.getDefault(relic.getType().getNameKey())), DESTROYED_COLOR);
        AranarthCore.getInstance().getLogger().info("Relic " + relic.getId() + " (" + relic.getType().getId() + ") of " + ownerName
                + " was destroyed: " + cause.getId());
    }

    /**
     * Replaces this server's copy of a relic with the state sent by the other server.
     *
     * @param relic The relic's new state.
     */
    public static void applyRemoteUpdate(Relic relic) {
        relics.put(relic.getId(), relic);
        if (relic.isDestroyed()) {
            transferTimers.remove(relic.getId());
            heldAtLastScan.remove(relic.getId());
        }
    }

    /**
     * Replaces this server's copy of a player's mission progress with the state sent by the other server. Progress this
     * server has not written yet is kept if it is further along.
     *
     * @param remote The progress sent by the other server.
     * @param isForced True if an admin lowered it, so it replaces this server's copy.
     */
    public static void applyRemoteProgress(RelicProgress remote, boolean isForced) {
        Map<RelicType, RelicProgress> entries = progressByPlayer.computeIfAbsent(remote.getUuid(), uuid -> new HashMap<>());
        RelicProgress local = entries.get(remote.getType());
        if (isForced && Objects.nonNull(local)) {
            // The buffered copy would otherwise be written later and undo the admin's change
            dirtyProgress.remove(local);
        }
        if (Objects.isNull(local) || isForced || !dirtyProgress.contains(local)) {
            entries.put(remote.getType(), remote);
            return;
        }

        local.setProgress(Math.max(local.getProgress(), remote.getProgress()));
        local.setUnlockedAt(Math.max(local.getUnlockedAt(), remote.getUnlockedAt()));
        local.setClaimedAt(Math.max(local.getClaimedAt(), remote.getClaimedAt()));
    }

    /**
     * Writes the relic to the database on the relic writer thread and sends it to the other servers.
     *
     * @param relic The relic.
     */
    private static void persist(Relic relic) {
        if (DatabaseManager.isActive()) {
            // The snapshot is taken on the main thread, as the relic keeps changing while the write waits its turn
            JsonObject snapshot = relic.toJson();
            Runnable write = () -> DatabaseManager.getInstance().saveRelic(Relic.fromJson(snapshot));
            if (Objects.isNull(writer) || writer.isShutdown()) {
                write.run();
            } else {
                writer.execute(write);
            }
        }
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishRelicUpdate(relic);
        }
    }

    private static String getThisServer() {
        if (NetworkManager.isActive()) {
            return NetworkManager.getInstance().getThisServer();
        }
        return AranarthCore.getInstance().getConfig().getString("network.this-server", "survival");
    }

    /**
     * Tells the Council on both servers that a relic item was removed by the scan.
     */
    private static void alertCouncil(String key, String playerName, Relic relic) {
        for (Player council : Bukkit.getOnlinePlayers()) {
            if (council.hasPermission("aranarth.councilchat")) {
                council.sendMessage(ChatUtils.chatMessage(Lang.getFor(council, key, "player", playerName, "relic",
                        Lang.getFor(council, relic.getType().getNameKey()), "id", relic.getId())));
            }
        }
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishCouncilMessage(ChatUtils.chatMessage(Lang.getDefault(key, "player", playerName, "relic",
                    Lang.getDefault(relic.getType().getNameKey()), "id", relic.getId())));
        }
    }

    /**
     * Provides the player's mission progress towards the relic type, creating empty progress if there is none yet.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     * @return The progress.
     */
    public static RelicProgress getProgress(UUID uuid, RelicType type) {
        return progressByPlayer.computeIfAbsent(uuid, key -> new HashMap<>()).computeIfAbsent(type, key -> new RelicProgress(uuid, type));
    }

    /**
     * Adds to the player's mission progress. The change is written with the next flush.
     *
     * @param uuid The player's UUID.
     * @param type The relic type.
     * @param amount The amount to add.
     */
    public static void addProgress(UUID uuid, RelicType type, double amount) {
        RelicProgress relicProgress = getProgress(uuid, type);
        relicProgress.setProgress(relicProgress.getProgress() + amount);
        dirtyProgress.add(relicProgress);
    }

    /**
     * Writes the progress to the database right away and sends it to the other servers, used for unlocks and claims.
     *
     * @param relicProgress The progress.
     */
    public static void saveProgress(RelicProgress relicProgress) {
        dirtyProgress.remove(relicProgress);
        writeProgress(List.of(relicProgress), false);
    }

    /**
     * Writes the progress exactly as it is, even if it went down, and makes the other servers replace their copy.
     * Used by the admin commands that reset or set progress.
     *
     * @param relicProgress The progress.
     */
    public static void overwriteProgress(RelicProgress relicProgress) {
        dirtyProgress.remove(relicProgress);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishRelicProgress(relicProgress, true);
        }
        if (!DatabaseManager.isActive()) {
            return;
        }

        RelicProgress snapshot = RelicProgress.fromJson(relicProgress.toJson());
        Runnable write = () -> DatabaseManager.getInstance().overwriteRelicProgress(snapshot);
        if (Objects.isNull(writer) || writer.isShutdown()) {
            write.run();
        } else {
            writer.execute(write);
        }
    }

    /**
     * Writes the buffered progress of a player who is leaving, so the next server starts from it.
     *
     * @param uuid The player's UUID.
     */
    public static void handleQuit(UUID uuid) {
        List<RelicProgress> entries = new ArrayList<>();
        for (RelicProgress relicProgress : new ArrayList<>(dirtyProgress)) {
            if (relicProgress.getUuid().equals(uuid)) {
                dirtyProgress.remove(relicProgress);
                entries.add(relicProgress);
            }
        }
        writeProgress(entries, false);
    }

    /**
     * Writes all buffered progress to the database and sends it to the other servers.
     *
     * @param isSync True to write on the calling thread, used when the plugin is disabled.
     */
    public static void flushProgress(boolean isSync) {
        if (dirtyProgress.isEmpty()) {
            return;
        }
        List<RelicProgress> entries = new ArrayList<>(dirtyProgress);
        dirtyProgress.clear();
        writeProgress(entries, isSync);
    }

    private static void writeProgress(List<RelicProgress> entries, boolean isSync) {
        if (entries.isEmpty()) {
            return;
        }
        if (NetworkManager.isActive()) {
            for (RelicProgress relicProgress : entries) {
                NetworkManager.getInstance().publishRelicProgress(relicProgress, false);
            }
        }
        if (!DatabaseManager.isActive()) {
            return;
        }

        List<RelicProgress> snapshots = new ArrayList<>();
        for (RelicProgress relicProgress : entries) {
            snapshots.add(RelicProgress.fromJson(relicProgress.toJson()));
        }
        Runnable write = () -> DatabaseManager.getInstance().saveRelicProgress(snapshots);
        if (isSync || Objects.isNull(writer) || writer.isShutdown()) {
            write.run();
        } else {
            writer.execute(write);
        }
    }

    /**
     * Provides every item directly held by a shulker box or bundle.
     */
    private static List<ItemStack> getContents(ItemStack item) {
        List<ItemStack> contents = new ArrayList<>();
        ItemContainerContents container = item.getData(DataComponentTypes.CONTAINER);
        if (Objects.nonNull(container)) {
            contents.addAll(container.contents());
        }
        BundleContents bundle = item.getData(DataComponentTypes.BUNDLE_CONTENTS);
        if (Objects.nonNull(bundle)) {
            contents.addAll(bundle.contents());
        }
        return contents;
    }

    /**
     * Provides a copy of the shulker box or bundle with the matching relics taken out of it at any depth.
     *
     * @param item The shulker box or bundle.
     * @param shouldRemove Which relic ids to take out.
     * @param removed Where the removed relics are added, or null to discard them.
     * @param remaining How many relics may still be removed, shared across the nesting levels.
     * @return The item without the relics, or the item itself if nothing was removed.
     */
    private static ItemStack stripRelics(ItemStack item, Predicate<UUID> shouldRemove, List<ItemStack> removed, int[] remaining) {
        return stripRelics(item, shouldRemove, removed, remaining, 0);
    }

    private static ItemStack stripRelics(ItemStack item, Predicate<UUID> shouldRemove, List<ItemStack> removed, int[] remaining, int depth) {
        if (Objects.isNull(item) || item.isEmpty() || depth >= MAX_NESTING_DEPTH || remaining[0] <= 0) {
            return item;
        }

        ItemStack result = item;
        ItemContainerContents container = item.getData(DataComponentTypes.CONTAINER);
        if (Objects.nonNull(container)) {
            List<ItemStack> contents = new ArrayList<>(container.contents());
            if (stripList(contents, shouldRemove, removed, remaining, depth, true)) {
                result = result.clone();
                result.setData(DataComponentTypes.CONTAINER, ItemContainerContents.containerContents(contents));
            }
        }
        BundleContents bundle = item.getData(DataComponentTypes.BUNDLE_CONTENTS);
        if (Objects.nonNull(bundle)) {
            List<ItemStack> contents = new ArrayList<>(bundle.contents());
            if (stripList(contents, shouldRemove, removed, remaining, depth, false)) {
                result = result == item ? result.clone() : result;
                result.setData(DataComponentTypes.BUNDLE_CONTENTS, BundleContents.bundleContents(contents));
            }
        }
        return result;
    }

    /**
     * Removes the matching relics from the list, keeping each container slot in place with an empty item.
     *
     * @return True if the list changed.
     */
    private static boolean stripList(List<ItemStack> contents, Predicate<UUID> shouldRemove, List<ItemStack> removed, int[] remaining,
            int depth, boolean isKeepingSlots) {
        boolean isChanged = false;
        for (int index = contents.size() - 1; index >= 0 && remaining[0] > 0; index--) {
            ItemStack inner = contents.get(index);
            UUID id = getRelicId(inner);
            if (Objects.nonNull(id)) {
                if (!shouldRemove.test(id)) {
                    continue;
                }
                if (Objects.nonNull(removed)) {
                    removed.add(inner.clone());
                }
                if (isKeepingSlots) {
                    contents.set(index, ItemStack.empty());
                } else {
                    contents.remove(index);
                }
                remaining[0]--;
                isChanged = true;
                continue;
            }

            ItemStack stripped = stripRelics(inner, shouldRemove, removed, remaining, depth + 1);
            if (stripped != inner) {
                contents.set(index, stripped);
                isChanged = true;
            }
        }
        return isChanged;
    }

    /**
     * Stores a relic found in a player's inventory during a scan.
     *
     * @param player The player whose inventory holds it.
     * @param slot The inventory slot, {@code CURSOR_SLOT}, or a crafting grid slot below {@code CRAFTING_GRID_OFFSET}.
     * @param isNested True if it is inside a shulker box or bundle in that slot.
     * @param item The relic item.
     */
    private record SeenRelic(Player player, int slot, boolean isNested, ItemStack item) {
    }

    /**
     * Stores when a non-owner started holding a relic.
     *
     * @param holderUuid The holder.
     * @param startedAt When they started holding it (epoch ms).
     */
    private record TransferTimer(UUID holderUuid, long startedAt) {
    }
}
