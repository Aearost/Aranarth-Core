package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import com.projectkorra.projectkorra.region.RegionProtection;
import com.projectkorra.projectkorra.util.DamageHandler;
import io.papermc.paper.persistence.PersistentDataContainerView;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_KNIFE_REFILL;
import static com.aearost.aranarthcore.objects.CustomKeys.RELIC_KNIVES;

/**
 * Handles the powers of Mai's Knives: the knife count and its refill, thrown knives (single, fanned and charged),
 * headshots, pinning what they hit, and the knives DaggerThrow and DaggerVolley throw while the Knives are held.
 */
public class KnivesRelicUtils {

    /** DaggerVolley fires this many daggers for each knife it uses. */
    public static final int DAGGERS_PER_KNIFE = 3;
    /** The base damage of a plain arrow, used when a dagger ability deals the damage of a fully charged bow. */
    private static final double PLAIN_ARROW_DAMAGE = 2.0;
    private static final String THROWN_STATE = "thrown";
    /** How long a throw remembers what it hit, so one throw never hits a target twice (ticks). */
    private static final int VOLLEY_MEMORY_TICKS = 20 * 15;
    private static final int TICKS_PER_SECOND = 20;
    /** How far in front of the eyes a knife starts its flight. */
    private static final double THROW_OFFSET = 0.4;
    /** How far a knife sticking into a block is pulled back out of it. */
    private static final double STUCK_DEPTH = 0.15;
    /** How far behind a knocked back target a wall may be to pin it. */
    private static final double WALL_REACH = 0.2;
    /** How much of the top and bottom of a target is left out of the wall check, so floors and ceilings never pin. */
    private static final double WALL_FLOOR_GAP = 0.1;
    /** How high up a pinned target the knife pinning it sticks into the wall, as a share of its height. */
    private static final double PIN_KNIFE_HEIGHT = 0.6;
    private static final float CHARGED_SOUND_VOLUME = 0.8F;
    private static final float CHARGED_SOUND_PITCH = 1.4F;
    /** How many ticks after a right-click with the Knives no bending ability may start, so the arm swing it sends never bends. */
    private static final int THROW_CLICK_TICKS = 1;

    private static final List<ThrownKnife> thrownKnives = new ArrayList<>();
    /** Throw id - when it was thrown and the targets it already hit. */
    private static final Map<UUID, VolleyHits> volleyHits = new HashMap<>();
    /** Player UUID - the server tick from which they may throw again. */
    private static final Map<UUID, Integer> throwReadyTicks = new HashMap<>();
    /** Player UUID - the server tick of their last right-click that the Knives used. */
    private static final Map<UUID, Integer> throwClickTicks = new HashMap<>();
    /** Player UUID - the knife count last shown on their action bar. */
    private static final Map<UUID, Integer> shownCounts = new HashMap<>();
    /** Entity UUID - its current pin and immunity. */
    private static final Map<UUID, Pin> pins = new HashMap<>();
    /** Entity UUID - a target knocked back by a knife, watched for hitting a wall. */
    private static final Map<UUID, Knockback> knockbacks = new HashMap<>();
    /** Player UUID - the server tick they started sneaking with the Knives in hand. */
    private static final Map<UUID, Integer> chargeStartTicks = new HashMap<>();
    /** Players whose charged throw is ready. */
    private static final Set<UUID> chargedPlayers = new HashSet<>();
    private static BukkitTask tickTask;
    /** Pinning attribute - the key of the transient modifier that holds a pinned target in place. */
    private static final Map<Attribute, NamespacedKey> pinKeys = new HashMap<>();
    /** The entity a knife is damaging right now, so the damage event can confirm the hit went through. */
    private static UUID pendingHitTarget;
    private static boolean isPendingHitLanded;

    /**
     * Starts moving thrown knives, ending pins and keeping the held Knives' model in line with their knife count.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        pinKeys.put(Attribute.MOVEMENT_SPEED, new NamespacedKey(plugin, "relic_knives_pin_speed"));
        pinKeys.put(Attribute.JUMP_STRENGTH, new NamespacedKey(plugin, "relic_knives_pin_jump"));
        pinKeys.put(Attribute.GRAVITY, new NamespacedKey(plugin, "relic_knives_pin_gravity"));
        pinKeys.put(Attribute.KNOCKBACK_RESISTANCE, new NamespacedKey(plugin, "relic_knives_pin_knockback"));
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, KnivesRelicUtils::tick, 1L, 1L);
    }

    /**
     * Removes every thrown knife and frees every pinned entity.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        for (ThrownKnife knife : thrownKnives) {
            knife.display().remove();
        }
        thrownKnives.clear();
        for (Pin pin : pins.values()) {
            releasePin(pin);
        }
        pins.clear();
        knockbacks.clear();
        volleyHits.clear();
        chargeStartTicks.clear();
        chargedPlayers.clear();
        throwClickTicks.clear();
    }

    /**
     * Determines if the item is a set of Mai's Knives.
     *
     * @param item The item.
     * @return True if the item is the Knives relic.
     */
    public static boolean isKnives(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.KNIVES;
    }

    /**
     * Provides how many knives the Knives hold right now, counting the knives refilled since they were last used.
     *
     * @param item The Knives.
     * @return The knife count.
     */
    public static int getKnives(ItemStack item) {
        return readCount(item, System.currentTimeMillis()).knives();
    }

    /**
     * Reads the stored knife count and refill time, and works out the count and refill time as of now. A missing count is a
     * full set; a missing refill time means nothing is refilling.
     */
    private static KnifeCount readCount(ItemStack item, long now) {
        int maxKnives = getMaxKnives();
        PersistentDataContainerView data = item.getPersistentDataContainer();
        int stored = Math.min(maxKnives, data.getOrDefault(RELIC_KNIVES, PersistentDataType.INTEGER, maxKnives));
        long refillFrom = data.getOrDefault(RELIC_KNIFE_REFILL, PersistentDataType.LONG, 0L);
        if (stored >= maxKnives || refillFrom <= 0) {
            return new KnifeCount(stored, now);
        }

        long interval = getRefillMillis();
        long refilled = Math.max(0, (now - refillFrom) / interval);
        int knives = (int) Math.min(maxKnives, stored + refilled);
        // The time already spent on the next knife carries over
        return new KnifeCount(knives, knives >= maxKnives ? now : refillFrom + refilled * interval);
    }

    /**
     * Provides a copy of the Knives holding the given number of knives, with the model that shows it.
     */
    private static ItemStack withKnives(ItemStack item, int knives, long now) {
        KnifeCount current = readCount(item, now);
        ItemStack result = item.clone();
        ItemMeta meta = result.getItemMeta();
        if (Objects.isNull(meta)) {
            return result;
        }

        PersistentDataContainer data = meta.getPersistentDataContainer();
        data.set(RELIC_KNIVES, PersistentDataType.INTEGER, knives);
        if (knives >= getMaxKnives()) {
            data.remove(RELIC_KNIFE_REFILL);
        } else {
            // A full set starts refilling from now, a partial one keeps the time already spent on its next knife
            long refillFrom = current.knives() >= getMaxKnives() ? now : current.refillFrom();
            data.set(RELIC_KNIFE_REFILL, PersistentDataType.LONG, refillFrom);
        }
        result.setItemMeta(meta);
        RelicItemFactory.setState(result, RelicItemFactory.getKnivesState(knives));
        return result;
    }

    private static int getMaxKnives() {
        return Math.max(1, RelicConfig.getInt("Knives.MaxKnives"));
    }

    private static long getRefillMillis() {
        return Math.max(1, RelicConfig.getLong("Knives.RefillSeconds")) * 1000L;
    }

    /**
     * Takes knives from the Knives in the player's main hand, using one durability per knife.
     *
     * @return How many knives were taken, fewer than asked if the Knives ran low.
     */
    private static int takeKnives(Player player, int amount) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isKnives(mainHand) || amount <= 0) {
            return 0;
        }

        long now = System.currentTimeMillis();
        int knives = readCount(mainHand, now).knives();
        int taken = Math.min(amount, knives);
        if (taken <= 0) {
            return 0;
        }
        player.getInventory().setItemInMainHand(withKnives(mainHand, knives - taken, now));
        player.damageItemStack(EquipmentSlot.HAND, taken);
        return taken;
    }

    /**
     * Keeps the model of every set of Knives in the players' inventories in line with its knife count as knives refill,
     * and shows a holder their new count.
     */
    private static void refreshCounts() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!RelicUtils.isInventoryAvailable(player)) {
                continue;
            }
            PlayerInventory inventory = player.getInventory();
            ItemStack[] contents = inventory.getContents();
            for (int slot = 0; slot < contents.length; slot++) {
                ItemStack item = contents[slot];
                if (!isKnives(item)) {
                    continue;
                }
                int knives = readCount(item, now).knives();
                if (!RelicItemFactory.getKnivesState(knives).equals(RelicItemFactory.getState(item))) {
                    inventory.setItem(slot, withKnives(item, knives, now));
                }
            }

            ItemStack mainHand = inventory.getItemInMainHand();
            if (isKnives(mainHand)) {
                int knives = readCount(mainHand, now).knives();
                if (!Objects.equals(shownCounts.get(player.getUniqueId()), knives)) {
                    showCount(player, knives);
                }
            } else {
                shownCounts.remove(player.getUniqueId());
            }
        }
    }

    private static void showCount(Player player, int knives) {
        shownCounts.put(player.getUniqueId(), knives);
        player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                Lang.getFor(player, "relic.knives_count", "count", knives, "max", getMaxKnives()))));
    }

    /**
     * Shows the player their knife count when they select the Knives.
     *
     * @param e The event.
     */
    public static void handleHeldChange(PlayerItemHeldEvent e) {
        Player player = e.getPlayer();
        ItemStack selected = player.getInventory().getItem(e.getNewSlot());
        if (isKnives(selected)) {
            showCount(player, getKnives(selected));
        } else {
            shownCounts.remove(player.getUniqueId());
        }
    }

    /**
     * Determines if the player can use the powers of the Knives in their main hand right now.
     *
     * @param player The player.
     * @return True if they hold the Knives in a relic world, in Survival or Adventure mode.
     */
    public static boolean canUsePowers(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        return isKnives(player.getInventory().getItemInMainHand()) && RelicUtils.isRelicWorld(player.getWorld().getName())
                && RelicUtils.isInventoryAvailable(player);
    }

    /**
     * Throws a knife when the player right-clicks with the Knives, a fan of knives while sneaking, or the charged throw
     * once sneaking has charged it. Clicking a block that can be used (a door, a chest) without sneaking uses the block
     * instead.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isKnives(e.getItem())) {
            return;
        }
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = e.getPlayer();
        Block clicked = e.getClickedBlock();
        if (Objects.nonNull(clicked) && clicked.getType().isInteractable() && !AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }
        if (!canUsePowers(player)) {
            return;
        }

        e.setCancelled(true);
        throwClickTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
        throwKnives(player, AranarthUtils.isPhysicallySneaking(player.getUniqueId()));
    }

    /**
     * Determines if the player right-clicked with the Knives just now. The client follows that right-click with an arm
     * swing, which would otherwise count as a left-click for bending.
     *
     * @param player The player.
     * @return True if the Knives used a right-click of the player this tick or the one before.
     */
    public static boolean isThrowClick(Player player) {
        Integer clickTick = throwClickTicks.get(player.getUniqueId());
        return Objects.nonNull(clickTick) && Bukkit.getCurrentTick() - clickTick <= THROW_CLICK_TICKS;
    }

    /**
     * Prevents a right-click with the Knives, or the arm swing that follows it, from also starting a bending ability.
     *
     * @param e The event.
     */
    public static void handleAbilityStart(AbilityStartEvent e) {
        if (!(e.getAbility() instanceof CoreAbility ability) || ability instanceof PassiveAbility) {
            return;
        }
        Player player = ability.getPlayer();
        if (Objects.isNull(player) || !isThrowClick(player)) {
            return;
        }

        e.setCancelled(true);
        // Some abilities apply their cooldown before starting, and the ability could not have started while already on cooldown
        ability.getBendingPlayer().removeCooldown(ability.getName());
    }

    private static void throwKnives(Player player, boolean isSneaking) {
        UUID uuid = player.getUniqueId();
        int currentTick = Bukkit.getCurrentTick();
        Integer readyTick = throwReadyTicks.get(uuid);
        if (Objects.nonNull(readyTick) && currentTick < readyTick) {
            return;
        }

        ItemStack mainHand = player.getInventory().getItemInMainHand();
        long now = System.currentTimeMillis();
        KnifeCount count = readCount(mainHand, now);
        if (count.knives() <= 0) {
            long secondsLeft = Math.max(1, (count.refillFrom() + getRefillMillis() - now + 999) / 1000);
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(
                    Lang.getFor(player, "relic.knives_empty", "seconds", secondsLeft))));
            return;
        }

        boolean isCharged = isSneaking && chargedPlayers.contains(uuid) && count.knives() >= getChargedKnives();
        int wanted = 1;
        if (isCharged) {
            wanted = getChargedKnives();
        } else if (isSneaking) {
            wanted = Math.max(1, RelicConfig.getInt("Knives.FanKnives"));
        }
        int thrown = takeKnives(player, wanted);
        if (thrown <= 0) {
            return;
        }
        throwReadyTicks.put(uuid, currentTick + RelicConfig.getInt("Knives.ThrowCooldownTicks"));
        // Any sneaking throw uses up the charge, so the next charged throw needs a full charge of its own
        if (isSneaking) {
            chargedPlayers.remove(uuid);
            chargeStartTicks.put(uuid, currentTick);
        }

        Location eye = player.getEyeLocation();
        Vector forward = eye.getDirection().normalize();
        Vector right = forward.clone().crossProduct(new Vector(0, 1, 0));
        if (right.lengthSquared() < 1.0E-6) {
            right = new Vector(1, 0, 0);
        }
        // Cross products change the vector they are called on, so up is built from a copy of right
        Vector up = right.normalize().clone().crossProduct(forward).normalize();
        double spread = Math.toRadians(RelicConfig.getDouble("Knives.FanSpreadDegrees"));
        double speed = RelicConfig.getDouble("Knives.ThrowSpeed");
        UUID throwId = UUID.randomUUID();
        volleyHits.put(throwId, new VolleyHits(currentTick, new HashSet<>()));
        if (isCharged) {
            throwChargedKnives(player, eye, forward, right, up, thrown, speed, throwId);
        } else {
            for (int i = 0; i < thrown; i++) {
                Vector direction = forward.clone().rotateAroundAxis(up, (i - (thrown - 1) / 2.0) * spread);
                spawnKnife(player, eye.toVector().add(direction.clone().multiply(THROW_OFFSET)), direction.multiply(speed), throwId, null, 0, false);
            }
        }

        float pitch = isCharged ? 0.9F : 1.4F + ThreadLocalRandom.current().nextFloat() * 0.3F;
        player.getWorld().playSound(eye, Sound.ITEM_TRIDENT_THROW, isCharged ? 0.9F : 0.6F, pitch);
        showCount(player, getKnives(player.getInventory().getItemInMainHand()));
    }

    /**
     * Throws the knives of a charged throw side by side in a tight ring around the line of sight (a triangle for 3), all
     * flying parallel so they stay together and land as one hit.
     */
    private static void throwChargedKnives(Player player, Location eye, Vector forward, Vector right, Vector up, int thrown, double speed,
            UUID throwId) {
        double spacing = RelicConfig.getDouble("Knives.Charged.Spacing");
        Vector center = eye.toVector().add(forward.clone().multiply(THROW_OFFSET));
        for (int i = 0; i < thrown; i++) {
            // The first knife sits on top, the rest spread evenly around the ring
            double angle = Math.PI / 2 + 2 * Math.PI * i / thrown;
            Vector offset = right.clone().multiply(Math.cos(angle) * spacing).add(up.clone().multiply(Math.sin(angle) * spacing));
            spawnKnife(player, center.clone().add(offset), forward.clone().multiply(speed), throwId, null, 0, true);
        }
    }

    private static int getChargedKnives() {
        return Math.max(1, RelicConfig.getInt("Knives.Charged.Knives"));
    }

    /**
     * Charges the throw of every player sneaking with the Knives in hand: once they have sneaked for
     * {@code Knives.Charged.Ticks} with enough knives left, the charge is ready and a sound tells them. Letting go of sneak
     * or of the Knives loses the charge.
     */
    private static void updateCharges(int currentTick) {
        int chargeTicks = RelicConfig.getInt("Knives.Charged.Ticks");
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            if (!AranarthUtils.isPhysicallySneaking(uuid) || !canUsePowers(player)) {
                chargeStartTicks.remove(uuid);
                chargedPlayers.remove(uuid);
                continue;
            }
            Integer startTick = chargeStartTicks.putIfAbsent(uuid, currentTick);
            if (Objects.isNull(startTick) || chargedPlayers.contains(uuid) || currentTick - startTick < chargeTicks) {
                continue;
            }
            if (getKnives(player.getInventory().getItemInMainHand()) >= getChargedKnives()) {
                chargedPlayers.add(uuid);
                playChargedSound(player);
            }
        }
    }

    /**
     * Plays the sound of a ready charged throw to the thrower alone, at their Relic sound volume.
     */
    private static void playChargedSound(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int percent = Objects.isNull(aranarthPlayer) ? 100 : aranarthPlayer.getRelicSoundVolume();
        if (percent > 0) {
            player.playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, CHARGED_SOUND_VOLUME * (percent / 100F), CHARGED_SOUND_PITCH);
        }
    }

    /**
     * Spawns a knife in flight. A knife from DaggerThrow or DaggerVolley carries its ability and the ability's damage.
     */
    private static void spawnKnife(Player thrower, Vector start, Vector velocity, UUID throwId, CoreAbility daggerAbility, double daggerDamage,
            boolean isCharged) {
        ItemDisplay display = spawnKnifeDisplay(thrower.getWorld(), start, velocity);
        thrownKnives.add(new ThrownKnife(thrower.getUniqueId(), throwId, display, start.clone(), velocity.clone(), daggerAbility, daggerDamage,
                isCharged));
    }

    /**
     * Spawns the display entity that shows a knife, pointing along the given direction.
     */
    private static ItemDisplay spawnKnifeDisplay(World world, Vector position, Vector direction) {
        // Display entities turn with their location, so the knife's turn comes from its transformation alone
        Location location = new Location(world, position.getX(), position.getY(), position.getZ(), 0F, 0F);
        return world.spawn(location, ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setItemStack(createThrownItem());
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            spawned.setTeleportDuration(1);
            spawned.setTransformation(pointAlong(direction));
        });
    }

    /**
     * Creates the item a thrown knife shows. It is never given to anyone.
     */
    private static ItemStack createThrownItem() {
        ItemStack item = new ItemStack(Material.STICK, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "relic_" + RelicType.KNIVES.getId()));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setStrings(List.of(THROWN_STATE));
        meta.setCustomModelDataComponent(modelData);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Provides the transformation that turns the knife model's tip (pointing up) along the direction of flight.
     */
    private static Transformation pointAlong(Vector direction) {
        Vector3f tip = new Vector3f((float) direction.getX(), (float) direction.getY(), (float) direction.getZ());
        Quaternionf rotation = new Quaternionf();
        if (tip.lengthSquared() > 1.0E-6F) {
            rotation.rotationTo(new Vector3f(0F, 1F, 0F), tip.normalize());
        }
        return new Transformation(new Vector3f(), rotation, new Vector3f(1F, 1F, 1F), new Quaternionf());
    }

    private static void tick() {
        int currentTick = Bukkit.getCurrentTick();
        updateCharges(currentTick);
        Iterator<ThrownKnife> iterator = thrownKnives.iterator();
        while (iterator.hasNext()) {
            ThrownKnife knife = iterator.next();
            if (!moveKnife(knife)) {
                knife.display().remove();
                iterator.remove();
            }
        }

        Iterator<Knockback> knockbackIterator = knockbacks.values().iterator();
        while (knockbackIterator.hasNext()) {
            Knockback knockback = knockbackIterator.next();
            LivingEntity target = knockback.target();
            if (!target.isValid() || target.isDead() || currentTick > knockback.untilTick()) {
                knockbackIterator.remove();
            } else if (isAgainstWall(target, knockback.direction())) {
                knockbackIterator.remove();
                pin(target, knockback.direction());
            }
        }

        Iterator<Map.Entry<UUID, Pin>> pinIterator = pins.entrySet().iterator();
        while (pinIterator.hasNext()) {
            Pin pin = pinIterator.next().getValue();
            if (!pin.isReleased() && currentTick >= pin.getEndTick()) {
                releasePin(pin);
            }
            if (currentTick >= pin.getImmuneUntilTick()) {
                pinIterator.remove();
            }
        }

        if (currentTick % TICKS_PER_SECOND == 0) {
            volleyHits.values().removeIf(hits -> currentTick - hits.thrownTick() > VOLLEY_MEMORY_TICKS);
            throwReadyTicks.values().removeIf(readyTick -> readyTick < currentTick);
            refreshCounts();
        }
    }

    /**
     * Moves a thrown knife one tick along its path, hitting the first entity or block in the way.
     *
     * @return False if the knife is done and must be removed.
     */
    private static boolean moveKnife(ThrownKnife knife) {
        ItemDisplay display = knife.display();
        if (!display.isValid()) {
            return false;
        }
        if (knife.isStuck()) {
            knife.addTick();
            return knife.getTicks() <= RelicConfig.getInt("Knives.StuckTicks");
        }
        // The rest of a charged throw vanishes into the hit its first knife landed
        if (knife.isCharged() && hasThrowHit(knife.throwId())) {
            return false;
        }
        knife.addTick();
        Player thrower = Bukkit.getPlayer(knife.throwerUuid());
        if (knife.getTicks() > RelicConfig.getInt("Knives.LifetimeTicks") || Objects.isNull(thrower) || !thrower.getWorld().equals(display.getWorld())) {
            return false;
        }

        World world = display.getWorld();
        Vector position = knife.position();
        Vector velocity = knife.velocity();
        if (!world.isChunkLoaded(position.getBlockX() >> 4, position.getBlockZ() >> 4)) {
            return false;
        }

        Location start = position.toLocation(world);
        double distance = velocity.length();
        RayTraceResult result = distance <= 0 ? null : world.rayTrace(start, velocity.clone().normalize(), distance, FluidCollisionMode.NEVER, true,
                RelicConfig.getDouble("Knives.HitRadius"), entity -> isTarget(thrower, entity, knife));
        if (Objects.nonNull(result) && result.getHitEntity() instanceof LivingEntity target) {
            if (Objects.nonNull(knife.daggerAbility())) {
                hitWithDagger(thrower, target, result.getHitPosition(), knife);
            } else {
                hitEntity(thrower, target, result.getHitPosition(), velocity, knife.throwId(), knife.isCharged());
            }
            return false;
        }
        if (Objects.nonNull(result) && Objects.nonNull(result.getHitBlock())) {
            Vector stuckAt = result.getHitPosition().subtract(velocity.clone().normalize().multiply(STUCK_DEPTH));
            position.copy(stuckAt);
            knife.stick();
            display.teleport(stuckAt.toLocation(world));
            world.playSound(stuckAt.toLocation(world), Sound.ITEM_TRIDENT_HIT_GROUND, 0.5F, 1.6F);
            return true;
        }

        position.add(velocity);
        velocity.setY(velocity.getY() - RelicConfig.getDouble("Knives.Gravity"));
        display.teleport(position.toLocation(world));
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(1);
        display.setTransformation(pointAlong(velocity));
        return true;
    }

    private static boolean hasThrowHit(UUID throwId) {
        VolleyHits hits = volleyHits.get(throwId);
        return Objects.nonNull(hits) && !hits.targets().isEmpty();
    }

    /**
     * Determines if a thrown knife can hit the entity: a living entity other than its thrower, what they ride and their own
     * pets. A knife thrown by hand never hits a target its throw already hit; every dagger of a volley can.
     */
    private static boolean isTarget(Player thrower, Entity entity, ThrownKnife knife) {
        if (!(entity instanceof LivingEntity living) || entity.equals(thrower) || entity instanceof ArmorStand || living.isDead()) {
            return false;
        }
        if (entity instanceof Player player && (player.getGameMode() == GameMode.SPECTATOR || player.getGameMode() == GameMode.CREATIVE)) {
            return false;
        }
        if (entity.equals(thrower.getVehicle())) {
            return false;
        }
        if (entity instanceof Tameable pet && pet.isTamed() && thrower.getUniqueId().equals(pet.getOwnerUniqueId())) {
            return false;
        }
        if (Objects.nonNull(knife.daggerAbility())) {
            return true;
        }
        VolleyHits hits = volleyHits.get(knife.throwId());
        return Objects.isNull(hits) || !hits.targets().contains(entity.getUniqueId());
    }

    /**
     * Deals a thrown knife's damage (doubled on a headshot), times {@code Knives.Charged.Multiplier} for a charged throw,
     * and pins the target if the hit went through.
     */
    private static void hitEntity(Player thrower, LivingEntity target, Vector hitPosition, Vector velocity, UUID throwId, boolean isCharged) {
        VolleyHits hits = volleyHits.get(throwId);
        if (Objects.nonNull(hits)) {
            hits.targets().add(target.getUniqueId());
        }
        boolean isHeadshot = RelicMissionUtils.isHeadHit(target, hitPosition);
        double damage = getKnifeDamage(thrower, isHeadshot);
        if (isCharged) {
            damage = Math.min(damage * RelicConfig.getDouble("Knives.Charged.Multiplier"), RelicConfig.getDouble("Knives.Charged.MaxDamage"));
        } else {
            damage = Math.min(damage, getMaxDamage());
        }
        Location hitLocation = hitPosition.toLocation(target.getWorld());
        if (!dealDamage(thrower, target, damage, isHeadshot, hitLocation)) {
            return;
        }

        applyHitEffects(thrower, target, hitLocation, isHeadshot);
        knockBack(target, velocity);
    }

    /**
     * Plays the effects of a knife hit that went through. A headshot also blinds the target for a moment.
     */
    private static void applyHitEffects(Player thrower, LivingEntity target, Location hitLocation, boolean isHeadshot) {
        if (isHeadshot) {
            target.getWorld().spawnParticle(Particle.CRIT, hitLocation, 8, 0.1, 0.1, 0.1, 0.2);
            RelicMissionUtils.playHeadshotSound(thrower, target);
            int blindnessTicks = RelicConfig.getInt("Knives.HeadshotBlindnessTicks");
            if (blindnessTicks > 0 && target.isValid() && !target.isDead()) {
                target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, blindnessTicks, 0));
            }
        } else {
            target.getWorld().playSound(hitLocation, Sound.ENTITY_ARROW_HIT, 0.8F, 1.3F);
        }
    }

    /**
     * Deals the damage of a knife thrown by DaggerThrow or DaggerVolley through its ability, like the ability's arrows: the
     * ability's dagger damage, plus the knife's damage (doubled on a headshot) on the first hit of the throw or volley on
     * each target. That first hit also knocks the target back, like a knife thrown by hand. The whole hit never deals more
     * than {@code Knives.MaxDamage}.
     */
    private static void hitWithDagger(Player thrower, LivingEntity target, Vector hitPosition, ThrownKnife knife) {
        CoreAbility ability = knife.daggerAbility();
        Location hitLocation = hitPosition.toLocation(target.getWorld());
        if (RegionProtection.isRegionProtected(thrower, hitLocation, ability.getName())) {
            return;
        }

        boolean isHeadshot = RelicMissionUtils.isHeadHit(target, hitPosition);
        double damage = knife.daggerDamage() < 0 ? SpecialArrowUtils.getFullBowDamage(PLAIN_ARROW_DAMAGE) : knife.daggerDamage();
        VolleyHits hits = volleyHits.computeIfAbsent(knife.throwId(), id -> new VolleyHits(Bukkit.getCurrentTick(), new HashSet<>()));
        boolean isFirstHit = hits.targets().add(target.getUniqueId());
        if (isFirstHit) {
            damage += getKnifeDamage(thrower, isHeadshot);
        }
        damage = Math.min(damage, getMaxDamage());
        if (damage <= 0) {
            return;
        }

        // Recorded first, as a lethal hit kills the target inside the damage call
        RelicMissionUtils.recordKnifeHit(thrower, target, isHeadshot);
        pendingHitTarget = target.getUniqueId();
        isPendingHitLanded = false;
        target.setNoDamageTicks(0);
        DamageHandler.damageEntity(target, damage, ability);
        pendingHitTarget = null;
        // A protected target takes neither the damage nor the knockback
        if (!isPendingHitLanded) {
            return;
        }
        applyHitEffects(thrower, target, hitLocation, isHeadshot);
        if (isFirstHit) {
            knockBack(target, knife.velocity());
        }
    }

    /**
     * Provides the damage of one knife for the thrower's rank, doubled on a headshot, before the cap of
     * {@code Knives.MaxDamage}.
     */
    private static double getKnifeDamage(Player thrower, boolean isHeadshot) {
        double headshotMultiplier = isHeadshot ? RelicConfig.getDouble("Knives.HeadshotMultiplier") : 1.0;
        return RelicConfig.getDouble("Knives.Damage") * getRankMultiplier(thrower) * headshotMultiplier;
    }

    /**
     * Provides the thrower's knife damage multiplier from {@code Knives.RankMultipliers}. Ranks past the end of the list
     * use its last entry.
     */
    private static double getRankMultiplier(Player thrower) {
        List<Double> multipliers = RelicConfig.getDoubleList("Knives.RankMultipliers");
        if (multipliers.isEmpty()) {
            return 1.0;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getAranarthPlayers().get(thrower.getUniqueId());
        int rank = Objects.isNull(aranarthPlayer) ? 0 : Math.max(0, aranarthPlayer.getRank());
        return multipliers.get(Math.min(rank, multipliers.size() - 1));
    }

    private static double getMaxDamage() {
        return RelicConfig.getDouble("Knives.MaxDamage");
    }

    /**
     * Damages the target as the thrower, so every protection rule for the thrower's attacks applies.
     *
     * @return True if the damage went through.
     */
    private static boolean dealDamage(Player thrower, LivingEntity target, double damage, boolean isHeadshot, Location hitLocation) {
        // Recorded first, as a lethal hit kills the target inside the damage call
        RelicMissionUtils.recordKnifeHit(thrower, target, isHeadshot);
        DamageSource source = DamageSource.builder(DamageType.THROWN).withCausingEntity(thrower).withDirectEntity(thrower)
                .withDamageLocation(hitLocation).build();
        pendingHitTarget = target.getUniqueId();
        isPendingHitLanded = false;
        // Like DaggerThrow, a knife ignores the target's hurt cooldown so every knife of a quick series counts
        target.setNoDamageTicks(0);
        target.damage(damage, source);
        pendingHitTarget = null;
        return isPendingHitLanded;
    }

    /**
     * Confirms that a knife's damage went through, as it is only known once every protection has seen it.
     *
     * @param e The event.
     */
    public static void handleDamageMonitor(EntityDamageByEntityEvent e) {
        if (Objects.nonNull(pendingHitTarget) && pendingHitTarget.equals(e.getEntity().getUniqueId())) {
            isPendingHitLanded = true;
        }
    }

    /**
     * Pushes the target back along the knife's path, then watches it for a moment: a target that hits a wall is pinned.
     */
    private static void knockBack(LivingEntity target, Vector direction) {
        Vector push = direction.clone().setY(0);
        if (!target.isValid() || target.isDead() || push.lengthSquared() < 1.0E-6) {
            return;
        }

        push.normalize();
        target.setVelocity(target.getVelocity().add(push.clone().multiply(RelicConfig.getDouble("Knives.PinKnockback")).setY(0.1)));
        knockbacks.put(target.getUniqueId(), new Knockback(target, push, Bukkit.getCurrentTick() + RelicConfig.getInt("Knives.PinWallTicks")));
    }

    /**
     * Determines if the target is up against a solid block on the side it is being pushed towards.
     */
    private static boolean isAgainstWall(LivingEntity target, Vector direction) {
        BoundingBox box = target.getBoundingBox().clone().expand(0, -WALL_FLOOR_GAP, 0)
                .shift(direction.getX() * WALL_REACH, 0, direction.getZ() * WALL_REACH);
        return target.getWorld().hasCollisionsIn(box);
    }

    /**
     * Pins a target against a wall: a knife sticks into the wall beside it, and for a moment it cannot walk, jump, fall or be
     * knocked away, though it can still look around. A target that was pinned recently is immune.
     */
    private static void pin(LivingEntity target, Vector direction) {
        int currentTick = Bukkit.getCurrentTick();
        Pin existing = pins.get(target.getUniqueId());
        if (Objects.nonNull(existing) && currentTick < existing.getImmuneUntilTick()) {
            return;
        }

        target.setVelocity(new Vector());
        target.getWorld().playSound(target.getLocation(), Sound.ITEM_TRIDENT_HIT_GROUND, 0.8F, 0.8F);
        Vector knifePosition = target.getLocation().toVector().add(direction.clone().multiply(target.getWidth() / 2))
                .add(new Vector(0, target.getHeight() * PIN_KNIFE_HEIGHT, 0));
        ThrownKnife wallKnife = new ThrownKnife(null, null, spawnKnifeDisplay(target.getWorld(), knifePosition, direction), knifePosition, direction,
                null, 0, false);
        wallKnife.stick();
        thrownKnives.add(wallKnife);
        // Transient, so a pin can never be saved onto an entity if the server stops mid-pin
        for (Map.Entry<Attribute, NamespacedKey> entry : pinKeys.entrySet()) {
            addPinModifier(target, entry.getKey(), entry.getValue());
        }
        int pinTicks = RelicConfig.getInt("Knives.PinTicks");
        pins.put(target.getUniqueId(), new Pin(target, currentTick + pinTicks, currentTick + pinTicks + RelicConfig.getInt("Knives.PinImmunityTicks")));
    }

    /**
     * Adds one modifier of a pin: full knockback resistance, and no movement speed, jump strength or gravity.
     */
    private static void addPinModifier(LivingEntity target, Attribute attribute, NamespacedKey key) {
        AttributeInstance instance = target.getAttribute(attribute);
        if (Objects.isNull(instance)) {
            return;
        }
        instance.removeModifier(key);
        AttributeModifier modifier = attribute == Attribute.KNOCKBACK_RESISTANCE
                ? new AttributeModifier(key, 1.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.ANY)
                : new AttributeModifier(key, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY);
        instance.addTransientModifier(modifier);
    }

    private static void releasePin(Pin pin) {
        pin.release();
        LivingEntity target = pin.getTarget();
        for (Map.Entry<Attribute, NamespacedKey> entry : pinKeys.entrySet()) {
            AttributeInstance instance = target.getAttribute(entry.getKey());
            if (Objects.nonNull(instance)) {
                instance.removeModifier(entry.getValue());
            }
        }
    }

    /**
     * Frees a player who leaves while pinned and forgets their throw cooldown.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        Pin pin = pins.remove(uuid);
        if (Objects.nonNull(pin) && !pin.isReleased()) {
            releasePin(pin);
        }
        knockbacks.remove(uuid);
        throwReadyTicks.remove(uuid);
        throwClickTicks.remove(uuid);
        shownCounts.remove(uuid);
        chargeStartTicks.remove(uuid);
        chargedPlayers.remove(uuid);
    }

    /**
     * Provides how many knives the Knives in the player's main hand can give DaggerThrow and DaggerVolley right now.
     *
     * @param player The player.
     * @return The knife count, 0 if the player cannot use the Knives' powers.
     */
    public static int getSuppliableKnives(Player player) {
        if (!canUsePowers(player)) {
            return 0;
        }
        return getKnives(player.getInventory().getItemInMainHand());
    }

    /**
     * Takes knives from the held Knives for DaggerThrow or DaggerVolley, instead of the arrows they normally use.
     *
     * @param player The player.
     * @param amount How many knives to take.
     * @return How many knives were taken, 0 if the player cannot use the Knives' powers.
     */
    public static int takeDaggerKnives(Player player, int amount) {
        if (!canUsePowers(player)) {
            return 0;
        }
        int taken = takeKnives(player, amount);
        if (taken > 0) {
            showCount(player, getKnives(player.getInventory().getItemInMainHand()));
        }
        return taken;
    }

    /**
     * Throws one knife for DaggerThrow or DaggerVolley in place of an arrow. Its hits deal the ability's damage through the
     * ability, and the first hit of each throw or volley on a target adds the knife's damage.
     *
     * @param player The player throwing it.
     * @param velocity The knife's starting velocity (blocks per tick).
     * @param throwId The throw or volley it belongs to.
     * @param ability The DaggerThrow or DaggerVolley throwing it.
     * @param damage The ability's damage per dagger, or below 0 for the damage of an arrow from a fully charged bow.
     */
    public static void throwDaggerKnife(Player player, Vector velocity, UUID throwId, CoreAbility ability, double damage) {
        volleyHits.putIfAbsent(throwId, new VolleyHits(Bukkit.getCurrentTick(), new HashSet<>()));
        Location eye = player.getEyeLocation();
        Vector start = eye.toVector().add(eye.getDirection().normalize().multiply(THROW_OFFSET));
        spawnKnife(player, start, velocity.clone(), throwId, ability, damage, false);
    }

    /**
     * Stores a target knocked back by a knife, watched for hitting a wall.
     *
     * @param target The target.
     * @param direction The horizontal direction it was pushed (normalized).
     * @param untilTick The last server tick a wall still pins it.
     */
    private record Knockback(LivingEntity target, Vector direction, int untilTick) {
    }

    /**
     * Stores the knife count of a set of Knives as of a moment.
     *
     * @param knives The knives held.
     * @param refillFrom When the next knife started refilling (epoch ms).
     */
    private record KnifeCount(int knives, long refillFrom) {
    }

    /**
     * Stores when a throw happened and the targets it hit.
     *
     * @param thrownTick The server tick of the throw.
     * @param targets The UUIDs of the entities it hit.
     */
    private record VolleyHits(int thrownTick, Set<UUID> targets) {
    }

    /**
     * Represents one knife in flight or stuck in a block.
     */
    private static class ThrownKnife {

        private final UUID throwerUuid;
        private final UUID throwId;
        private final ItemDisplay display;
        private final Vector position;
        private final Vector velocity;
        /** The DaggerThrow or DaggerVolley that threw the knife, or null for a knife thrown by hand or pinning a target. */
        private final CoreAbility daggerAbility;
        private final double daggerDamage;
        /** True for a knife of a charged throw, which hits as one with the other knives of its throw. */
        private final boolean isCharged;
        private int ticks;
        private boolean isStuck;

        private ThrownKnife(UUID throwerUuid, UUID throwId, ItemDisplay display, Vector position, Vector velocity, CoreAbility daggerAbility,
                double daggerDamage, boolean isCharged) {
            this.throwerUuid = throwerUuid;
            this.throwId = throwId;
            this.display = display;
            this.position = position;
            this.velocity = velocity;
            this.daggerAbility = daggerAbility;
            this.daggerDamage = daggerDamage;
            this.isCharged = isCharged;
        }

        /**
         * Starts the knife's time stuck in a block.
         */
        private void stick() {
            isStuck = true;
            ticks = 0;
        }

        private void addTick() {
            ticks++;
        }

        private UUID throwerUuid() {
            return throwerUuid;
        }

        private UUID throwId() {
            return throwId;
        }

        private ItemDisplay display() {
            return display;
        }

        private Vector position() {
            return position;
        }

        private Vector velocity() {
            return velocity;
        }

        private CoreAbility daggerAbility() {
            return daggerAbility;
        }

        private double daggerDamage() {
            return daggerDamage;
        }

        private int getTicks() {
            return ticks;
        }

        private boolean isStuck() {
            return isStuck;
        }

        private boolean isCharged() {
            return isCharged;
        }
    }

    /**
     * Represents an entity pinned by a knife: held in place until the end tick, then immune to new pins until the immunity
     * ends.
     */
    private static class Pin {

        private final LivingEntity target;
        private final int endTick;
        private final int immuneUntilTick;
        private boolean isReleased;

        private Pin(LivingEntity target, int endTick, int immuneUntilTick) {
            this.target = target;
            this.endTick = endTick;
            this.immuneUntilTick = immuneUntilTick;
        }

        private void release() {
            isReleased = true;
        }

        private LivingEntity getTarget() {
            return target;
        }

        private int getEndTick() {
            return endTick;
        }

        private int getImmuneUntilTick() {
            return immuneUntilTick;
        }

        private boolean isReleased() {
            return isReleased;
        }
    }
}
