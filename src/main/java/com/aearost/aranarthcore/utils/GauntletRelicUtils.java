package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.RelicType;
import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the powers of the Equalist Gauntlet - holding right-click charges it, and a punch at full charge may stun
 * its target like lightning abilities, freezing all of its movement, its attacks and its bending for a moment,
 * after which the target is temporarily immune.
 */
public class GauntletRelicUtils {

    /** The model state of a fully charged Gauntlet: the stone glows. */
    public static final String READY_STATE = "ready";
    /** The model state of a Gauntlet that is not fully charged, its default: the stone is dim. */
    public static final String CHARGING_STATE = "charging";
    /** The chance each tick of charging that the charging buzz plays, as with Lightning. */
    private static final double CHARGE_SOUND_CHANCE = 0.2;
    /** The sparks on a stunned target play every this many ticks. */
    private static final int SPARK_INTERVAL_TICKS = 4;
    /** Storm blue, the colour of the arcs round a charged Gauntlet. */
    private static final Particle.DustOptions SPARK_DUST = new Particle.DustOptions(Color.fromRGB(0x7C, 0xC8, 0xFF), 0.6F);

    /** Entity UUID - its current stun and immunity. */
    private static final Map<UUID, Stun> stuns = new HashMap<>();
    /** Player UUID - the server tick of their last right-click with the Gauntlet. */
    private static final Map<UUID, Integer> lastRightClickTicks = new HashMap<>();
    /** Player UUID - the ticks of charge in the Gauntlet they hold. */
    private static final Map<UUID, Integer> charges = new HashMap<>();
    /** Players who spent a charge and must let go of right-click before the Gauntlet charges again. */
    private static final Set<UUID> mustRelease = new HashSet<>();
    /** Stunning attribute - the key of the transient modifier that freezes a stunned target. */
    private static final Map<Attribute, NamespacedKey> stunKeys = new HashMap<>();
    /** Marks a mob whose AI a stun paused, so it wakes up again even if the server stops mid-stun. */
    private static NamespacedKey frozenKey;
    private static BukkitTask tickTask;

    /**
     * Starts the tick that holds stunned targets in place, charges held Gauntlets and shows the sparks of a charged one.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        stunKeys.put(Attribute.MOVEMENT_SPEED, new NamespacedKey(plugin, "relic_glove_stun_speed"));
        stunKeys.put(Attribute.FLYING_SPEED, new NamespacedKey(plugin, "relic_glove_stun_flying"));
        stunKeys.put(Attribute.JUMP_STRENGTH, new NamespacedKey(plugin, "relic_glove_stun_jump"));
        stunKeys.put(Attribute.KNOCKBACK_RESISTANCE, new NamespacedKey(plugin, "relic_glove_stun_knockback"));
        frozenKey = new NamespacedKey(plugin, "relic_glove_frozen");
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, GauntletRelicUtils::tick, 1L, 1L);
    }

    /**
     * Frees every stunned target and empties every charge.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        for (Stun stun : stuns.values()) {
            releaseStun(stun);
        }
        stuns.clear();
        lastRightClickTicks.clear();
        charges.clear();
        mustRelease.clear();
    }

    /**
     * Determines if the item is the Equalist Gauntlet relic.
     *
     * @param item The item.
     * @return True if the item is the Gauntlet.
     */
    public static boolean isGauntlet(ItemStack item) {
        return RelicUtils.isRelic(item) && RelicUtils.getRelicType(item) == RelicType.GAUNTLET;
    }

    /**
     * Determines if the player holds the Gauntlet in their main hand.
     *
     * @param player The player.
     * @return True if they hold the Gauntlet.
     */
    public static boolean isHolding(Player player) {
        return isGauntlet(player.getInventory().getItemInMainHand());
    }

    /**
     * Determines if the player can use the powers of the Gauntlet in their main hand right now.
     *
     * @param player The player.
     * @return True if they hold the Gauntlet in a relic world, in Survival or Adventure mode.
     */
    public static boolean canUsePowers(Player player) {
        GameMode gameMode = player.getGameMode();
        if (gameMode != GameMode.SURVIVAL && gameMode != GameMode.ADVENTURE) {
            return false;
        }
        return isHolding(player) && RelicUtils.isRelicWorld(player.getWorld().getName()) && RelicUtils.isInventoryAvailable(player);
    }

    /**
     * Determines if the entity is stunned by a Gauntlet right now.
     *
     * @param uuid The entity's UUID.
     * @return True if it is stunned.
     */
    public static boolean isStunned(UUID uuid) {
        Stun stun = stuns.get(uuid);
        return Objects.nonNull(stun) && !stun.isReleased();
    }

    /**
     * Determines if the player's Gauntlet is fully charged.
     *
     * @param player The player.
     * @return True if a punch now would try to stun.
     */
    public static boolean isCharged(Player player) {
        return charges.getOrDefault(player.getUniqueId(), 0) >= RelicConfig.getInt("Glove.ChargeTicks");
    }

    /**
     * Notes a right-click on air or a block with the Gauntlet, so the tick charges it while the click is held.
     *
     * @param e The event.
     */
    public static void handleInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) {
            return;
        }
        if (isGauntlet(e.getItem())) {
            noteRightClick(e.getPlayer());
        }
    }

    /**
     * Notes a right-click on an entity with the Gauntlet, as a held click repeats on whatever the player looks at, which
     * is often the target they mean to punch.
     *
     * @param e The event.
     */
    public static void handleInteractEntity(PlayerInteractEntityEvent e) {
        if (e.getHand() == EquipmentSlot.HAND && isHolding(e.getPlayer())) {
            noteRightClick(e.getPlayer());
        }
    }

    private static void noteRightClick(Player player) {
        if (canUsePowers(player)) {
            lastRightClickTicks.put(player.getUniqueId(), Bukkit.getCurrentTick());
        }
    }

    /**
     * Tries to stun the target of a punch with a fully charged Gauntlet, once the punch is certain to go through: a player
     * is stunned at {@code PlayerStunChance}, a mob at {@code MobStunChance}. The punch empties the charge either way, and
     * the Gauntlet only charges again once right-click has been let go and pressed again.
     *
     * @param e The event.
     */
    public static void handleHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player player) || e.getDamageSource().getDamageType() != DamageType.PLAYER_ATTACK) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target) || target instanceof ArmorStand || target.isDead() || e.getFinalDamage() <= 0) {
            return;
        }
        if (target instanceof Player targetPlayer && (targetPlayer.getGameMode() == GameMode.CREATIVE || targetPlayer.getGameMode() == GameMode.SPECTATOR)) {
            return;
        }
        if (!canUsePowers(player) || !isCharged(player)) {
            return;
        }

        // A charged punch always spends the charge, and right-click must be let go before the next charge starts
        charges.remove(player.getUniqueId());
        mustRelease.add(player.getUniqueId());
        double chance = RelicConfig.getDouble(target instanceof Player ? "Glove.PlayerStunChance" : "Glove.MobStunChance");
        if (isImmune(target) || ThreadLocalRandom.current().nextDouble() >= chance) {
            target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, target.getHeight() / 2, 0), 6,
                    target.getWidth() / 2, target.getHeight() / 3, target.getWidth() / 2, 0.1);
            return;
        }
        stun(target);
    }

    private static boolean isImmune(LivingEntity target) {
        Stun stun = stuns.get(target.getUniqueId());
        return Objects.nonNull(stun) && Bukkit.getCurrentTick() < stun.getImmuneUntilTick();
    }

    /**
     * Stuns the target: it cannot walk, jump, fly, be knocked away, attack or bend until the stun ends, though it can still
     * fall. A player can still look around, while a mob's AI pauses entirely, so it stops turning, swinging and targeting.
     */
    private static void stun(LivingEntity target) {
        int currentTick = Bukkit.getCurrentTick();
        int stunTicks = RelicConfig.getInt("Glove.StunTicks");
        // Transient, so a stun can never be saved onto an entity if the server stops mid-stun
        for (Map.Entry<Attribute, NamespacedKey> entry : stunKeys.entrySet()) {
            addStunModifier(target, entry.getKey(), entry.getValue());
        }
        stuns.put(target.getUniqueId(), new Stun(target, currentTick + stunTicks,
                currentTick + stunTicks + RelicConfig.getInt("Glove.StunImmunityTicks")));
        freeze(target);
        if (target instanceof Mob mob && mob.isAware()) {
            mob.setAware(false);
            mob.getPersistentDataContainer().set(frozenKey, PersistentDataType.BOOLEAN, true);
        }
        if (target instanceof Player player) {
            if (player.isGliding()) {
                player.setGliding(false);
            }
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(
                    ChatUtils.translateToColor("&e" + Lang.getFor(player, "bending.electrocuted"))));
        }

        Location center = target.getLocation().add(0, target.getHeight() / 2, 0);
        target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, center, 20, target.getWidth() / 2, target.getHeight() / 3, target.getWidth() / 2, 0.15);
        target.getWorld().spawnParticle(Particle.DUST, center, 8, target.getWidth() / 2, target.getHeight() / 3, target.getWidth() / 2, 0, SPARK_DUST);
        target.getWorld().playSound(center, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.35F, 2.0F);
    }

    /**
     * Adds one modifier of a stun: full knockback resistance, and no movement speed, flying speed or jump strength.
     */
    private static void addStunModifier(LivingEntity target, Attribute attribute, NamespacedKey key) {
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

    private static void releaseStun(Stun stun) {
        stun.release();
        LivingEntity target = stun.getTarget();
        for (Map.Entry<Attribute, NamespacedKey> entry : stunKeys.entrySet()) {
            AttributeInstance instance = target.getAttribute(entry.getKey());
            if (Objects.nonNull(instance)) {
                instance.removeModifier(entry.getValue());
            }
        }
        wake(target);
    }

    /**
     * Restarts the AI of a mob that a stun paused.
     */
    private static void wake(Entity entity) {
        if (entity instanceof Mob mob && mob.getPersistentDataContainer().has(frozenKey)) {
            mob.getPersistentDataContainer().remove(frozenKey);
            mob.setAware(true);
        }
    }

    /**
     * Restarts the AI of loaded mobs that were still stunned when the server stopped.
     *
     * @param entities The entities that loaded.
     */
    public static void handleEntitiesLoad(List<Entity> entities) {
        if (Objects.isNull(frozenKey)) {
            return;
        }
        for (Entity entity : entities) {
            if (!isStunned(entity.getUniqueId())) {
                wake(entity);
            }
        }
    }

    /**
     * Stops the target where it is, letting it fall but never rise.
     */
    private static void freeze(LivingEntity target) {
        Vector velocity = target.getVelocity();
        target.setVelocity(new Vector(0, Math.min(0, velocity.getY()), 0));
    }

    private static void tick() {
        int currentTick = Bukkit.getCurrentTick();
        boolean isSparkTick = currentTick % SPARK_INTERVAL_TICKS == 0;
        Iterator<Map.Entry<UUID, Stun>> iterator = stuns.entrySet().iterator();
        while (iterator.hasNext()) {
            Stun stun = iterator.next().getValue();
            LivingEntity target = stun.getTarget();
            if (!stun.isReleased()) {
                if (currentTick >= stun.getEndTick() || !target.isValid() || target.isDead()) {
                    releaseStun(stun);
                } else {
                    freeze(target);
                    if (isSparkTick) {
                        target.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, target.getLocation().add(0, target.getHeight() / 2, 0), 3,
                                target.getWidth() / 2, target.getHeight() / 3, target.getWidth() / 2, 0.05);
                    }
                }
            }
            if (currentTick >= stun.getImmuneUntilTick()) {
                iterator.remove();
            }
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            updateHeldGauntlet(player, currentTick);
        }
    }

    /**
     * Charges the held Gauntlet while right-click is held and drains it at the same rate once it is let go, buzzing while
     * it charges like Lightning and chiming when it is full. While the charge is full the stone glows and lightning
     * crackles round the fist, drawn by the item model. After a charged punch, the click must be let go before it charges
     * again.
     */
    private static void updateHeldGauntlet(Player player, int currentTick) {
        UUID uuid = player.getUniqueId();
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isGauntlet(mainHand) || !RelicUtils.isInventoryAvailable(player)) {
            charges.remove(uuid);
            lastRightClickTicks.remove(uuid);
            mustRelease.remove(uuid);
            return;
        }

        int maxCharge = RelicConfig.getInt("Glove.ChargeTicks");
        Integer lastRightClick = lastRightClickTicks.get(uuid);
        boolean isHolding = canUsePowers(player) && Objects.nonNull(lastRightClick) && currentTick - lastRightClick <= RelicUtils.HOLD_WINDOW_TICKS;
        if (!isHolding) {
            mustRelease.remove(uuid);
        } else if (mustRelease.contains(uuid)) {
            // Still holding from the last charged punch, which does not start a new charge
            isHolding = false;
        }
        int charge = Math.max(0, Math.min(maxCharge, charges.getOrDefault(uuid, 0) + (isHolding ? 1 : -1)));
        if (charge == 0) {
            charges.remove(uuid);
        } else {
            charges.put(uuid, charge);
        }
        if (isHolding && charge < maxCharge && !isVanished(player) && ThreadLocalRandom.current().nextDouble() < CHARGE_SOUND_CHANCE) {
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_BEEHIVE_WORK, 2.0F, 0.5F);
        }

        String state = charge >= maxCharge ? READY_STATE : CHARGING_STATE;
        if (!state.equals(RelicItemFactory.getState(mainHand))) {
            setMainHandState(player, state);
            if (READY_STATE.equals(state)) {
                player.playSound(player.getLocation(), Sound.BLOCK_COPPER_BULB_TURN_ON, 0.5F, 1.8F);
            }
        }
    }

    private static boolean isVanished(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isVanished();
    }

    private static void setMainHandState(Player player, String state) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (!isGauntlet(mainHand) || state.equals(RelicItemFactory.getState(mainHand))) {
            return;
        }
        ItemStack updated = mainHand.clone();
        RelicItemFactory.setState(updated, state);
        player.getInventory().setItemInMainHand(updated);
    }

    /**
     * Dims every Gauntlet in the player's inventory except the one in their main hand, as only a held Gauntlet holds a
     * charge. Only Gauntlets whose state changes are rewritten. Called once a second by the relic scan.
     *
     * @param player The player.
     */
    public static void refreshItems(Player player) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getContents();
        int heldSlot = inventory.getHeldItemSlot();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (slot == heldSlot || !isGauntlet(item) || CHARGING_STATE.equals(RelicItemFactory.getState(item))) {
                continue;
            }
            ItemStack updated = item.clone();
            RelicItemFactory.setState(updated, CHARGING_STATE);
            inventory.setItem(slot, updated);
        }
    }

    /**
     * Prevents a stunned player from bending. Passive abilities are always exempt.
     *
     * @param e The event.
     */
    public static void handleAbilityStart(AbilityStartEvent e) {
        if (e.getAbility() instanceof PassiveAbility) {
            return;
        }
        Player player = e.getAbility().getPlayer();
        if (Objects.nonNull(player) && isStunned(player.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents a stunned entity from dealing damage, by its own hand or through anything it caused.
     *
     * @param e The event.
     */
    public static void handleStunnedAttack(EntityDamageByEntityEvent e) {
        Entity causingEntity = e.getDamageSource().getCausingEntity();
        if (Objects.nonNull(causingEntity) && isStunned(causingEntity.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents a stunned entity from shooting a bow or crossbow.
     *
     * @param e The event.
     */
    public static void handleStunnedShoot(EntityShootBowEvent e) {
        if (isStunned(e.getEntity().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents a stunned mob from launching projectiles, such as a ghast's fireball. Players are stopped earlier, when
     * they try to use the item.
     *
     * @param e The event.
     */
    public static void handleStunnedLaunch(ProjectileLaunchEvent e) {
        Projectile projectile = e.getEntity();
        ProjectileSource shooter = projectile.getShooter();
        if (shooter instanceof LivingEntity living && !(shooter instanceof Player) && isStunned(living.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    /**
     * Prevents a stunned player from using items, such as throwing, drawing a bow or placing blocks. Eating and drinking
     * still work.
     *
     * @param e The event.
     * @return True if the interaction was cancelled.
     */
    public static boolean handleStunnedInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return false;
        }
        if (!isStunned(e.getPlayer().getUniqueId())) {
            return false;
        }
        ItemStack item = e.getItem();
        // Custom foods such as God Apple Fragments are made edible through their consumable component
        if (Objects.nonNull(item) && (isConsumable(item.getType()) || item.hasData(DataComponentTypes.CONSUMABLE))) {
            return false;
        }
        e.setCancelled(true);
        return true;
    }

    private static boolean isConsumable(Material material) {
        return material.isEdible() || material == Material.POTION || material == Material.MILK_BUCKET || material == Material.HONEY_BOTTLE;
    }

    /**
     * Frees a player who leaves while stunned and empties their charge.
     *
     * @param player The player.
     */
    public static void handleQuit(Player player) {
        charges.remove(player.getUniqueId());
        mustRelease.remove(player.getUniqueId());
        lastRightClickTicks.remove(player.getUniqueId());
        Stun stun = stuns.remove(player.getUniqueId());
        if (Objects.nonNull(stun) && !stun.isReleased()) {
            releaseStun(stun);
        }
    }

    /**
     * Represents an entity stunned by a Gauntlet: frozen until the end tick, then immune to new stuns until the immunity
     * tick.
     */
    private static class Stun {

        private final LivingEntity target;
        private final int endTick;
        private final int immuneUntilTick;
        private boolean isReleased;

        private Stun(LivingEntity target, int endTick, int immuneUntilTick) {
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
