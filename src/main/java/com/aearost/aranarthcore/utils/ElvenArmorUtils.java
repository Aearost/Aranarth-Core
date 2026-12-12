package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.waterbending.plantbending.Regrowth;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.PlantAbility;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.waterbending.WaterSpout;
import com.projectkorra.projectkorra.waterbending.WaterSpoutWave;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Beehive;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the effects of Elven Aranarthium armor, which is paired with plantbending: Trail of bloom, Ingrained, Vaulting
 * lance and Friend of the bees.
 */
public class ElvenArmorUtils {

    /** Ticks after a Double Jump before landing ends the Vaulting lance window, as the wearer is still on the ground. */
    private static final int VAULT_TAKEOFF_TICKS = 2;
    /** Bound abilities with no mid-air sneak of their own, which only block the Double Jump while active. */
    private static final Set<String> DOUBLE_JUMP_ABILITIES = Set.of("AirSpout", "WaterSpout", "Catapult", "MetalCable");

    private static final Set<UUID> wearers = new HashSet<>();
    /** Wearers who jumped and may still Double Jump before landing. */
    private static final Set<UUID> canDoubleJump = new HashSet<>();
    /** Player UUID - whether they were on the ground at their last move. */
    private static final Map<UUID, Boolean> playerWasOnGround = new HashMap<>();
    /** Plant ability casts - the number of Trail of bloom hits each has sprouted plants for. */
    private static final Map<Ability, Integer> bloomHits = new WeakHashMap<>();
    /** Wearer UUID - their armed Vaulting lance after a Double Jump. */
    private static final Map<UUID, Vault> vaults = new HashMap<>();
    /** Trail of bloom pulses still sweeping outwards. */
    private static final Set<BukkitTask> bloomPulses = new HashSet<>();
    /** Hives a wearer is harvesting this tick, so one harvest only ever rolls the honey bonus once. */
    private static final Set<Block> harvestedHives = new HashSet<>();
    private static BukkitTask vaultTask;

    /**
     * Updates who is wearing Elven Aranarthium, and disarms the Vaulting lance of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = AranarthiumUtils.findWearers("elven");
        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                vaults.remove(uuid);
            }
        }
        wearers.addAll(current);
    }

    /**
     * Stops every Trail of bloom pulse and forgets every wearer, Trail of bloom count, Vaulting lance and hive harvest, used when the plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(vaultTask)) {
            vaultTask.cancel();
            vaultTask = null;
        }
        for (BukkitTask pulse : bloomPulses) {
            pulse.cancel();
        }
        bloomPulses.clear();
        wearers.clear();
        bloomHits.clear();
        vaults.clear();
        harvestedHives.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Elven Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Elven Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Applies the Elven set effects: Speed, Jump Boost and Health Boost.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 320, 2));
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 320, 1));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 9));
    }

    /**
     * Marks a wearer as able to Double Jump when they leave the ground.
     *
     * @param e The event.
     */
    public static void markDoubleJumpReady(PlayerJumpEvent e) {
        Player player = e.getPlayer();
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (!isWearer(player)) {
            return;
        }

        canDoubleJump.add(player.getUniqueId());
    }

    /**
     * Launches an airborne wearer forwards and up with a Double Jump when they press sneak, once per jump. A sneak on
     * a slot with an ability bound never Double Jumps, as many abilities are used by sneaking mid-air, except AirSpout,
     * WaterSpout, Catapult and MetalCable while they are not active.
     *
     * @param e The event.
     */
    public static void tryDoubleJump(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) {
            return;
        }

        Player player = e.getPlayer();
        UUID uuid = player.getUniqueId();
        BendingPlayer debugBendingPlayer = BendingPlayer.getBendingPlayer(player);
        CoreAbility debugBound = Objects.nonNull(debugBendingPlayer) ? debugBendingPlayer.getBoundAbility() : null;
        AranarthCore.getInstance().getLogger().info("DEBUG Elven sneak: ready=" + canDoubleJump.contains(uuid)
                + " onGround=" + player.isOnGround() + " climbing=" + player.isClimbing() + " gliding=" + player.isGliding()
                + " flying=" + player.isFlying() + " inWater=" + player.isInWater() + " vehicle=" + player.isInsideVehicle()
                + " bound=" + (Objects.nonNull(debugBound) ? debugBound.getName() + "/" + debugBound.getClass().getSimpleName() : "none")
                + " waterSpout=" + CoreAbility.hasAbility(player, WaterSpout.class)
                + " waterSpoutWave=" + CoreAbility.hasAbility(player, WaterSpoutWave.class)
                + " boundActive=" + (Objects.nonNull(debugBound) && CoreAbility.hasAbility(player, debugBound.getClass()))
                + " reserved=" + isSneakReservedByAbility(player) + " wearer=" + isWearer(player));
        if (!canDoubleJump.contains(uuid)) {
            return;
        }
        if (player.isOnGround() || player.isClimbing() || player.isGliding() || player.isFlying()
                || player.isInWater() || player.isInsideVehicle()) {
            return;
        }
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        if (isSneakReservedByAbility(player)) {
            return;
        }
        if (!isWearer(player)) {
            canDoubleJump.remove(uuid);
            return;
        }

        canDoubleJump.remove(uuid);

        // Horizontal direction from where the player is looking, plus upward boost
        Vector direction = player.getLocation().getDirection().normalize();
        player.setVelocity(new Vector(direction.getX() * 0.5, 0.5, direction.getZ() * 0.5));
        recordDoubleJump(player);

        AranarthiumUtils.playWearerSound(player, player.getLocation(), Sound.ENTITY_BREEZE_LAND, 0.2f, 1.2f);
        AranarthiumUtils.spawn(player, Particle.CLOUD, player.getLocation(), 8, 0.2, 0.1, 0.2, 0.02, null);
    }

    /**
     * Provides whether the player's sneak belongs to their bound ability rather than the Double Jump. The abilities in
     * {@code DOUBLE_JUMP_ABILITIES} have no mid-air sneak of their own, so they only block the Double Jump while active.
     *
     * @param player The player.
     * @return True if the player's current slot has an ability bound that may use the sneak.
     */
    private static boolean isSneakReservedByAbility(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer)) {
            return false;
        }

        CoreAbility boundAbility = bendingPlayer.getBoundAbility();
        if (Objects.isNull(boundAbility)) {
            return false;
        }

        if (!DOUBLE_JUMP_ABILITIES.contains(boundAbility.getName())) {
            return true;
        }
        // WaterSpoutWave shares the WaterSpout name and uses sneak while active, so both are checked by class
        if (boundAbility.getName().equals("WaterSpout")) {
            return CoreAbility.hasAbility(player, WaterSpout.class) || CoreAbility.hasAbility(player, WaterSpoutWave.class);
        }
        return CoreAbility.hasAbility(player, boundAbility.getClass());
    }

    /**
     * Plays the jump sound when a wearer leaves the ground, and clears an unused Double Jump once they land.
     *
     * @param e The event.
     */
    public static void handleMove(PlayerMoveEvent e) {
        Player player = e.getPlayer();
        if (!isWearer(player)) {
            return;
        }

        boolean onGround = player.isOnGround();
        Boolean wasOnGround = playerWasOnGround.get(player.getUniqueId());
        if (Objects.nonNull(wasOnGround) && wasOnGround && !onGround
                && Objects.nonNull(e.getTo()) && e.getTo().getY() > e.getFrom().getY()) {
            AranarthiumUtils.playWearerSound(player, player.getLocation(), Sound.ENTITY_BREEZE_LAND, 0.2f, 1.2f);
        }
        playerWasOnGround.put(player.getUniqueId(), onGround);

        if (onGround) {
            canDoubleJump.remove(player.getUniqueId());
        }
    }

    /**
     * Forgets a player's Double Jump when they leave the server.
     *
     * @param player The player who left.
     */
    public static void clearDoubleJump(Player player) {
        canDoubleJump.remove(player.getUniqueId());
    }

    /**
     * Adds the Elven bonus of 2 to 6 hearts to a wearer's bow arrow or spear hit, then multiplies a charged spear hit
     * with Vaulting lance. Crossbow bolts are Ardent's and get no Elven bonus.
     *
     * @param e The event.
     * @param attacker The wearer.
     */
    public static void applyWeaponDamage(EntityDamageEvent e, Player attacker) {
        DamageType damageType = e.getDamageSource().getDamageType();
        if (damageType == DamageType.ARROW) {
            if (ArdentArmorUtils.isCrossbowBolt(e.getDamageSource().getDirectEntity())) {
                return;
            }
            e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
        } else if (damageType == DamageType.SPEAR) {
            e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
            // Multiplies the whole hit, flat bonus included
            applyVaultingLance(e, attacker);
        }
    }

    /**
     * Provides the extra crop, berry or fruit a wearer's harvest gives: one on a 50% roll.
     *
     * @param player The player harvesting.
     * @return 1 if the player is a wearer and the roll succeeds, otherwise 0.
     */
    public static int getHarvestBonus(Player player) {
        return isWearer(player) && ThreadLocalRandom.current().nextBoolean() ? 1 : 0;
    }

    /**
     * Sends one Regrowth growing pulse out from where a plantbending wearer's Plant ability hits, sprouting grass and
     * flowers as it sweeps outwards. The first hit of a cast sprouts the most, each later hit fewer, and nothing after
     * the last counted hit. Plants only grow where the caster may bend, never in the Arena.
     *
     * @param e The event, already known to go through.
     */
    public static void applyTrailOfBloom(AbilityDamageEntityEvent e) {
        Ability ability = e.getAbility();
        if (Objects.isNull(ability) || !(ability instanceof PlantAbility || Element.PLANT.equals(ability.getElement()))) {
            return;
        }
        Player caster = ability.getPlayer();
        Entity target = e.getEntity();
        if (Objects.isNull(caster) || !isWearer(caster) || !AranarthiumUtils.hasSubElement(caster, Element.PLANT) || target.equals(caster)) {
            return;
        }
        if (AranarthiumUtils.isInArena(caster)) {
            return;
        }

        int maxHits = AbilityConfig.getInt("ElvenArmor.BloomTrailMaxHits");
        int hit = bloomHits.merge(ability, 1, Integer::sum);
        if (hit > maxHits) {
            return;
        }

        // Linear falloff, so the last counted hit still has a fifth of the first hit's chance
        double chance = AbilityConfig.getDouble("ElvenArmor.BloomPulseChance") * (maxHits - hit + 1) / maxHits;
        startBloomPulse(caster, target.getLocation(), AbilityConfig.getDouble("ElvenArmor.BloomPulseRadius"), chance);
    }

    /**
     * Sweeps one Regrowth growing ring out from the center until it reaches the radius, sprouting plants as it goes.
     */
    private static void startBloomPulse(Player caster, Location center, double radius, double chance) {
        Location pulseCenter = center.clone();
        BukkitTask[] task = new BukkitTask[1];
        double[] ringRadius = {0};
        task[0] = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), () -> {
            if (!caster.isOnline() || !pulseCenter.isChunkLoaded() || ringRadius[0] >= radius) {
                task[0].cancel();
                bloomPulses.remove(task[0]);
                return;
            }

            double previous = ringRadius[0];
            ringRadius[0] = Math.min(radius, previous + Regrowth.GROWING_RING_RATE);
            Regrowth.spawnGrowingRing(pulseCenter, ringRadius[0]);
            for (Block plant : Regrowth.growPlantsInBand(caster, pulseCenter, previous, ringRadius[0], chance)) {
                AranarthiumUtils.playSound(caster, plant.getLocation().add(0.5, 0.3, 0.5), Sound.BLOCK_GRASS_PLACE, 0.3f, 1.2f);
            }
        }, 0, 1);
        bloomPulses.add(task[0]);
    }

    /**
     * Provides whether a player can use Ingrained right now: a plantbending wearer with Regrowth bound to some slot and
     * no ability bound to the selected slot, so it never takes a click or sneak from another ability.
     *
     * @param player The player.
     * @return True if the player can use Regrowth from the selected slot with Ingrained.
     */
    public static boolean canUseIngrained(Player player) {
        if (!isWearer(player)) {
            return false;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.isNull(bendingPlayer) || !bendingPlayer.hasSubElement(Element.PLANT)) {
            return false;
        }
        return Objects.isNull(bendingPlayer.getBoundAbility()) && bendingPlayer.getAbilities().containsValue("Regrowth");
    }

    /**
     * Provides whether a sneak press should start Regrowth with Ingrained. The wearer must also be on the ground and not
     * riding anything, so it never takes a mid-air sneak from Double Jump or a sneak that dismounts, and follows the
     * rule against bending Regrowth's element while holding a weapon.
     *
     * @param player The player who started sneaking.
     * @return True if Regrowth should be started with Ingrained.
     */
    public static boolean shouldStartIngrained(Player player) {
        if (!player.isOnGround() || player.isInsideVehicle() || player.isFlying() || !canUseIngrained(player)) {
            return false;
        }

        CoreAbility regrowth = CoreAbility.getAbility("Regrowth");
        if (Objects.isNull(regrowth)) {
            return false;
        }
        boolean isHoldingWeapon = GeneralMethods.isWeapon(player.getInventory().getItemInMainHand().getType());
        return !isHoldingWeapon || !GeneralMethods.getElementsWithNoWeaponBending().contains(regrowth.getElement());
    }

    /**
     * Arms a wearer's Vaulting lance when they Double Jump, so their next charged spear hit before landing deals more
     * damage.
     *
     * @param player The wearer.
     */
    public static void recordDoubleJump(Player player) {
        if (!isWearer(player)) {
            return;
        }

        vaults.put(player.getUniqueId(), new Vault(System.currentTimeMillis(), Bukkit.getCurrentTick()));
        if (Objects.isNull(vaultTask)) {
            vaultTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), ElvenArmorUtils::tickVaults, 1, 1);
        }
    }

    /**
     * Multiplies a wearer's charged spear hit with Vaulting lance if it lands after a Double Jump and before they land,
     * then disarms it so one Double Jump only ever boosts one hit. A charged hit is the one dealt while the spear is held
     * in use, and a jab is dealt without it. Applied after the flat Elven spear bonus.
     *
     * @param e The event.
     * @param attacker The wearer.
     */
    public static void applyVaultingLance(EntityDamageEvent e, Player attacker) {
        if (e.getDamageSource().getDamageType() != DamageType.SPEAR || !isVaultArmed(attacker)) {
            return;
        }
        // Both a jab and a charge deal spear damage, but only a charge is dealt while the spear is in use
        ItemStack activeItem = attacker.getActiveItem();
        if (!attacker.hasActiveItem() || !activeItem.getType().name().endsWith("_SPEAR")) {
            return;
        }

        vaults.remove(attacker.getUniqueId());
        e.setDamage(e.getDamage() * AbilityConfig.getDouble("ElvenArmor.VaultingLanceMultiplier"));

        Entity target = e.getEntity();
        Location hit = target.getLocation().add(0, target.getHeight() * 0.6, 0);
        AranarthiumUtils.spawn(attacker, Particle.CRIT, hit, 12, 0.25, 0.25, 0.25, 0.3, null);
        AranarthiumUtils.spawn(attacker, Particle.HAPPY_VILLAGER, hit, 4, 0.3, 0.3, 0.3, 0, null);
        AranarthiumUtils.playWearerSound(attacker, hit, Sound.ITEM_TRIDENT_HIT, 0.6f, 1.4f);
    }

    /**
     * Provides whether the wearer's Vaulting lance is armed and still inside its window.
     */
    private static boolean isVaultArmed(Player player) {
        Vault vault = vaults.get(player.getUniqueId());
        if (Objects.isNull(vault)) {
            return false;
        }
        if (System.currentTimeMillis() - vault.armedAt > AbilityConfig.getLong("ElvenArmor.VaultingLanceWindow")) {
            vaults.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    /**
     * Disarms each Vaulting lance whose wearer has landed or whose window ran out, and stops itself once none is left.
     */
    private static void tickVaults() {
        int now = Bukkit.getCurrentTick();
        long window = AbilityConfig.getLong("ElvenArmor.VaultingLanceWindow");
        for (Map.Entry<UUID, Vault> entry : List.copyOf(vaults.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Vault vault = entry.getValue();
            boolean hasLanded = Objects.nonNull(player) && now - vault.armedTick >= VAULT_TAKEOFF_TICKS
                    && (player.isOnGround() || player.isInWater() || player.isClimbing());
            if (Objects.isNull(player) || hasLanded || System.currentTimeMillis() - vault.armedAt > window) {
                vaults.remove(entry.getKey());
            }
        }

        if (vaults.isEmpty() && Objects.nonNull(vaultTask)) {
            vaultTask.cancel();
            vaultTask = null;
        }
    }

    /**
     * Stops a bee from targeting a wearer with Friend of the bees, and calms its anger at them. Bees angry at anyone
     * else still are.
     *
     * @param e The event.
     */
    public static void preventBeeTarget(EntityTargetEvent e) {
        if (!(e.getEntity() instanceof Bee bee) || !(e.getTarget() instanceof Player player) || !isWearer(player)) {
            return;
        }

        e.setCancelled(true);
        bee.setAnger(0);
    }

    /**
     * Stops a bee that was already chasing a player from stinging them once they are a wearer.
     *
     * @param e The event.
     */
    public static void preventBeeSting(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Bee bee) || !(e.getEntity() instanceof Player player) || !isWearer(player)) {
            return;
        }

        e.setCancelled(true);
        bee.setTarget(null);
        bee.setAnger(0);
    }

    /**
     * Watches a wearer harvesting a full hive with a glass bottle or shears, and with Friend of the bees gives a chance
     * of one extra honey bottle or honeycomb once the hive has really been emptied. Quests and jobs count the harvest,
     * not the items, so the extra is not counted for them.
     *
     * @param e The event.
     */
    public static void markHoneyHarvest(PlayerInteractEvent e) {
        Block block = e.getClickedBlock();
        ItemStack item = e.getItem();
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || Objects.isNull(block) || Objects.isNull(item)) {
            return;
        }
        Material held = item.getType();
        if (held != Material.GLASS_BOTTLE && held != Material.SHEARS) {
            return;
        }
        if (!(block.getBlockData() instanceof Beehive hive) || hive.getHoneyLevel() < hive.getMaximumHoneyLevel()) {
            return;
        }
        Player player = e.getPlayer();
        if (!isWearer(player) || e.useInteractedBlock() == Event.Result.DENY || e.useItemInHand() == Event.Result.DENY) {
            return;
        }
        if (player.getGameMode() == GameMode.SPECTATOR || block.getWorld().getName().startsWith("creative")) {
            return;
        }
        if (!harvestedHives.add(block)) {
            return;
        }

        // The hive is only emptied after every handler has seen the click, so the harvest is checked a tick later
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            harvestedHives.remove(block);
            if (!(block.getBlockData() instanceof Beehive emptied) || emptied.getHoneyLevel() != 0) {
                return;
            }
            if (ThreadLocalRandom.current().nextDouble() >= AbilityConfig.getDouble("ElvenArmor.HoneyBonusChance")) {
                return;
            }
            giveHoneyBonus(player, block, held);
        });
    }

    /**
     * Gives the Friend of the bees extra: a honey bottle into the wearer's inventory, or a honeycomb dropped from the
     * hive like the sheared ones.
     */
    private static void giveHoneyBonus(Player player, Block hive, Material held) {
        Location center = hive.getLocation().add(0.5, 0.5, 0.5);
        if (held == Material.GLASS_BOTTLE) {
            if (!player.isOnline()) {
                return;
            }
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(Material.HONEY_BOTTLE));
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItem(player.getLocation(), drop);
            }
        } else {
            hive.getWorld().dropItemNaturally(center, new ItemStack(Material.HONEYCOMB));
        }

        AranarthiumUtils.spawn(player, Particle.WAX_ON, center, 6, 0.4, 0.4, 0.4, 0, null);
        AranarthiumUtils.playWearerSound(player, center, Sound.BLOCK_BEEHIVE_WORK, 0.8f, 1.2f);
    }

    /**
     * Represents a wearer's armed Vaulting lance.
     *
     * @param armedAt When the Double Jump armed it, in epoch milliseconds.
     * @param armedTick The server tick the Double Jump armed it on.
     */
    private record Vault(long armedAt, int armedTick) {
    }
}
