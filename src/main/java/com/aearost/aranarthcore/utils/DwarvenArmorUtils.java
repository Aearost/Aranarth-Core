package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.LavaAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.event.AbilityStartEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.damage.DamageType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Handles the effects of Dwarven Aranarthium armor, which is paired with lavabending: Smith's strikes, Heat-forged and
 * Autosmelt.
 */
public class DwarvenArmorUtils {

    /** Ores whose drops Autosmelt smelts. Ores that already drop their final item are left out. */
    private static final Set<Material> SMELTED_ORES = Set.of(
            Material.IRON_ORE,
            Material.DEEPSLATE_IRON_ORE,
            Material.GOLD_ORE,
            Material.DEEPSLATE_GOLD_ORE,
            Material.COPPER_ORE,
            Material.DEEPSLATE_COPPER_ORE,
            Material.ANCIENT_DEBRIS
    );
    /** Raw drop - what a furnace smelts it into, one for one. */
    private static final Map<Material, Material> SMELTED_DROPS = Map.of(
            Material.RAW_IRON, Material.IRON_INGOT,
            Material.RAW_GOLD, Material.GOLD_INGOT,
            Material.RAW_COPPER, Material.COPPER_INGOT,
            Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP
    );
    /** Distance from the center of a broken ore, along each axis, within which a spawning item counts as its drop. */
    private static final double DROP_CATCH_RANGE = 1.0;

    private static final Set<UUID> wearers = new HashSet<>();
    /** Player UUID - whether they were underground (below Y 0) at the last ambience check. */
    private static final Map<UUID, Boolean> playerUnderground = new HashMap<>();
    /** Wearer UUID - the server tick their Heat-forged window ends on. */
    private static final Map<UUID, Integer> heatForgedEnds = new HashMap<>();
    /** Ore blocks a sneaking wearer broke this tick - the break, so every drop spawning inside them is smelted. */
    private static final Map<Block, SmeltingBreak> smeltingBreaks = new HashMap<>();
    private static BukkitTask heatForgedTask;

    /**
     * Updates who is wearing Dwarven Aranarthium, and ends the Heat-forged window of anyone who took it off.
     */
    public static void refreshWearers() {
        Set<UUID> current = AranarthiumUtils.findWearers("dwarven");
        for (UUID uuid : List.copyOf(wearers)) {
            if (!current.contains(uuid)) {
                wearers.remove(uuid);
                Player player = Bukkit.getPlayer(uuid);
                if (Objects.nonNull(player)) {
                    endHeatForged(player, true);
                } else {
                    heatForgedEnds.remove(uuid);
                }
            }
        }
        wearers.addAll(current);
    }

    /**
     * Forgets every wearer, Heat-forged window and Autosmelt break, used when the plugin is disabled.
     */
    public static void disable() {
        if (Objects.nonNull(heatForgedTask)) {
            heatForgedTask.cancel();
            heatForgedTask = null;
        }
        wearers.clear();
        heatForgedEnds.clear();
        smeltingBreaks.clear();
    }

    /**
     * Provides whether the player is currently wearing a full set of Dwarven Aranarthium.
     *
     * @param player The player.
     * @return True if the player is wearing Dwarven Aranarthium.
     */
    public static boolean isWearer(Player player) {
        return wearers.contains(player.getUniqueId());
    }

    /**
     * Applies the Dwarven set effects: Night Vision and Health Boost.
     *
     * @param player The wearer.
     */
    public static void applySetEffects(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 320, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.HEALTH_BOOST, 320, 4));
    }

    /**
     * Plays a rumble of deepslate to a wearer going below Y 0, and soft grass steps when they come back up.
     *
     * @param player The player.
     */
    public static void playAmbience(Player player) {
        if (!isWearer(player)) {
            return;
        }
        Location location = player.getLocation();
        boolean isUnderground = location.getY() < 0;
        Boolean wasUnderground = playerUnderground.get(player.getUniqueId());
        if (Objects.nonNull(wasUnderground) && wasUnderground == isUnderground) {
            return;
        }

        playerUnderground.put(player.getUniqueId(), isUnderground);
        if (isUnderground) {
            playDelayedSound(player, location, Sound.BLOCK_DEEPSLATE_BREAK, 0.7f, 1.0f, 0);
            playDelayedSound(player, location, Sound.BLOCK_DEEPSLATE_BREAK, 0.4f, 0.9f, 2);
            playDelayedSound(player, location, Sound.BLOCK_DEEPSLATE_BREAK, 0.2f, 0.85f, 5);
        } else if (Objects.nonNull(wasUnderground)) {
            playDelayedSound(player, location, Sound.BLOCK_GRASS_STEP, 0.6f, 1.1f, 0);
            playDelayedSound(player, location, Sound.BLOCK_GRASS_STEP, 0.4f, 1.0f, 3);
            playDelayedSound(player, location, Sound.BLOCK_GRASS_STEP, 0.25f, 1.2f, 6);
        }
    }

    /**
     * Plays a wearer-only sound now, or after the given delay in ticks.
     */
    private static void playDelayedSound(Player player, Location location, Sound sound, float volume, float pitch, long delay) {
        if (delay == 0) {
            AranarthiumUtils.playWearerSound(player, location, sound, volume, pitch);
            return;
        }
        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                () -> AranarthiumUtils.playWearerSound(player, location, sound, volume, pitch), delay);
    }

    /**
     * Provides the multiplier a wearer gets on the extra ore drop roll, where lower is better: 0.67 5% of the time,
     * 0.75 20% of the time and 0.9 otherwise.
     *
     * @param player The player mining.
     * @return The multiplier, or 1 if the player is not a wearer.
     */
    public static double getOreDropChanceMultiplier(Player player) {
        if (!isWearer(player)) {
            return 1;
        }
        int dwarvenChance = ThreadLocalRandom.current().nextInt(100);
        if (dwarvenChance < 5) {
            return 0.666666666;
        } else if (dwarvenChance < 25) {
            return 0.75;
        }
        return 0.9;
    }

    /**
     * Provides the multiplier a wearer gets on the ore cluster roll, where lower is better.
     *
     * @param player The player mining.
     * @return 0.9 for a wearer, otherwise 1.
     */
    public static double getClusterChanceMultiplier(Player player) {
        return isWearer(player) ? 0.9 : 1;
    }

    /**
     * Plays an anvil clink to a wearer when an ore gives them extra drops.
     *
     * @param player The player who mined the ore.
     * @param location The ore's location.
     */
    public static void playOreDropSound(Player player, Location location) {
        if (isWearer(player)) {
            AranarthiumUtils.playWearerSound(player, location, Sound.BLOCK_ANVIL_USE, 0.25f, 0.7f);
        }
    }

    /**
     * Adds the Dwarven bonus of 2 to 6 hearts to a wearer's melee axe or mace hit.
     *
     * @param e The event.
     * @param attacker The wearer.
     */
    public static void applyWeaponDamage(EntityDamageEvent e, Player attacker) {
        if (e.getDamageSource().getDamageType() != DamageType.PLAYER_ATTACK) {
            return;
        }
        Material weaponType = attacker.getInventory().getItemInMainHand().getType();
        if (weaponType.name().endsWith("_AXE") || weaponType == Material.MACE) {
            e.setDamage(e.getDamage() + ThreadLocalRandom.current().nextInt(6) + 4);
        }
    }

    /**
     * Takes time off a lavabending wearer's Lava cooldowns with Smith's strikes when they land a mace smash attack or
     * an axe critical hit on a hostile mob or a player. Passive mobs and armor stands never count, so a pen of animals
     * cannot be used to reset cooldowns. It never applies in the Arena.
     *
     * @param e The event, already known to go through.
     */
    public static void applySmithsStrikes(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player player) || !isWearer(player)) {
            return;
        }
        if (!(e.getEntity() instanceof LivingEntity target) || target.equals(player) || e.getFinalDamage() <= 0) {
            return;
        }
        if (!(target instanceof Enemy || target instanceof Player)) {
            return;
        }
        if (!isSmithsStrike(e, player) || !AranarthiumUtils.hasSubElement(player, Element.LAVA) || AranarthiumUtils.isInArena(player)) {
            return;
        }

        long reduction = AbilityConfig.getLong("DwarvenArmor.SmithsStrikesReduction");
        if (!AranarthBendingUtils.shortenCooldowns(player, Element.LAVA, reduction, null)) {
            return;
        }

        Location hit = target.getLocation().add(0, target.getHeight() * 0.6, 0);
        AranarthiumUtils.spawn(player, Particle.CRIT, hit, 10, 0.2, 0.2, 0.2, 0.25, null);
        AranarthiumUtils.spawn(player, Particle.LAVA, hit, 3, 0.15, 0.15, 0.15, 0, null);
        AranarthiumUtils.playWearerSound(player, hit, Sound.BLOCK_ANVIL_LAND, 0.2f, 1.9f);
    }

    /**
     * Provides whether a hit is a mace smash attack or an axe critical hit. A mace smash is exactly vanilla's: the hit
     * is given the {@code mace_smash} damage type only when the attacker has fallen more than 1.5 blocks.
     */
    private static boolean isSmithsStrike(EntityDamageByEntityEvent e, Player player) {
        Material weapon = player.getInventory().getItemInMainHand().getType();
        DamageType damageType = e.getDamageSource().getDamageType();
        if (weapon == Material.MACE) {
            return damageType == DamageType.MACE_SMASH;
        }
        return weapon.name().endsWith("_AXE") && damageType == DamageType.PLAYER_ATTACK && e.isCritical();
    }

    /**
     * Gives a lavabending wearer Fire Resistance with Heat-forged when they start any Lava ability, and keeps them from
     * catching fire until it runs out. Using another Lava ability restarts the window rather than stacking it, and a
     * longer Fire Resistance the wearer already has is never shortened. It never applies in the Arena.
     *
     * @param e The event.
     */
    public static void applyHeatForged(AbilityStartEvent e) {
        Ability ability = e.getAbility();
        if (Objects.isNull(ability) || ability instanceof PassiveAbility) {
            return;
        }
        if (!(ability instanceof LavaAbility || Element.LAVA.equals(ability.getElement()))) {
            return;
        }
        Player player = ability.getPlayer();
        if (Objects.isNull(player) || !isWearer(player) || !AranarthiumUtils.hasSubElement(player, Element.LAVA)
                || AranarthiumUtils.isInArena(player)) {
            return;
        }

        int durationTicks = (int) Math.max(1, AbilityConfig.getLong("DwarvenArmor.HeatForgedDuration") / 50);
        PotionEffect current = player.getPotionEffect(PotionEffectType.FIRE_RESISTANCE);
        if (Objects.isNull(current) || (!current.isInfinite() && current.getDuration() < durationTicks)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, durationTicks, 0, true, false, true));
        }
        heatForgedEnds.put(player.getUniqueId(), Bukkit.getCurrentTick() + durationTicks);
        if (player.getFireTicks() > 0) {
            player.setFireTicks(0);
        }
        startHeatForgedTask();
    }

    /**
     * Stops a wearer inside their Heat-forged window from catching fire, from lava, fire blocks or anything else that
     * ignites them.
     *
     * @param e The event.
     */
    public static void preventHeatForgedCombust(EntityCombustEvent e) {
        if (e.getEntity() instanceof Player player && heatForgedEnds.containsKey(player.getUniqueId())) {
            e.setCancelled(true);
            player.setFireTicks(0);
        }
    }

    private static void startHeatForgedTask() {
        if (Objects.isNull(heatForgedTask)) {
            heatForgedTask = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), DwarvenArmorUtils::tickHeatForged, 1, 1);
        }
    }

    /**
     * Puts out every wearer inside their Heat-forged window each tick, since some fire, such as from abilities and
     * Scorched strikes, is set directly without a combust event. Ends each window when it runs out, and stops itself
     * once no window is left.
     */
    private static void tickHeatForged() {
        int now = Bukkit.getCurrentTick();
        for (Map.Entry<UUID, Integer> entry : List.copyOf(heatForgedEnds.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (Objects.isNull(player)) {
                heatForgedEnds.remove(entry.getKey());
                continue;
            }
            if (now >= entry.getValue()) {
                endHeatForged(player, false);
                continue;
            }
            if (player.getFireTicks() > 0) {
                player.setFireTicks(0);
            }
        }

        if (heatForgedEnds.isEmpty() && Objects.nonNull(heatForgedTask)) {
            heatForgedTask.cancel();
            heatForgedTask = null;
        }
    }

    /**
     * Ends a wearer's Heat-forged window, putting them out so no burning is left over.
     *
     * @param player The wearer.
     * @param removeEffect True to also take away the Fire Resistance Heat-forged gave, used when the armor is taken off.
     */
    private static void endHeatForged(Player player, boolean removeEffect) {
        Integer end = heatForgedEnds.remove(player.getUniqueId());
        if (Objects.isNull(end)) {
            return;
        }
        if (player.getFireTicks() > 0) {
            player.setFireTicks(0);
        }
        if (!removeEffect) {
            return;
        }

        // Only the Fire Resistance Heat-forged gave, never a longer one from a potion
        PotionEffect current = player.getPotionEffect(PotionEffectType.FIRE_RESISTANCE);
        if (Objects.nonNull(current) && !current.isInfinite() && current.getDuration() <= end - Bukkit.getCurrentTick() + 1) {
            player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
        }
    }

    /**
     * Marks an ore broken by a sneaking wearer for Autosmelt, so every drop of the break is smelted: the vanilla drops
     * with Fortune, Dwarven's extra ore drops and mcMMO's bonus drops alike. Silk Touch is skipped, as it keeps the ore
     * block, and no furnace experience is given.
     *
     * @param e The event.
     */
    public static void markAutosmelt(BlockBreakEvent e) {
        Player player = e.getPlayer();
        Block block = e.getBlock();
        if (!SMELTED_ORES.contains(block.getType()) || !isWearer(player) || !AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }
        if (player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH)) {
            return;
        }

        SmeltingBreak smeltingBreak = new SmeltingBreak(player.getUniqueId());
        smeltingBreaks.put(block, smeltingBreak);
        // Every drop of a break should spawn on the tick it is broken, so one tick later the break is swept once for
        // anything that spawned some other way, then forgotten
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            sweepDrops(block, smeltingBreak);
            smeltingBreaks.remove(block);
        });
    }

    /**
     * Smelts a raw drop spawning around an ore a wearer just broke for Autosmelt, keeping its amount.
     *
     * @param e The event.
     */
    public static void smeltDrop(ItemSpawnEvent e) {
        if (smeltingBreaks.isEmpty()) {
            return;
        }

        Location location = e.getLocation();
        for (Map.Entry<Block, SmeltingBreak> entry : smeltingBreaks.entrySet()) {
            if (isAroundBlock(location, entry.getKey())) {
                smelt(e.getEntity(), entry.getKey(), entry.getValue());
                return;
            }
        }
    }

    /**
     * Smelts any raw drop around the broken ore that spawned in the last couple of ticks without going through
     * {@link #smeltDrop}.
     */
    private static void sweepDrops(Block block, SmeltingBreak smeltingBreak) {
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return;
        }

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        for (Entity entity : block.getWorld().getNearbyEntities(center, DROP_CATCH_RANGE, DROP_CATCH_RANGE, DROP_CATCH_RANGE)) {
            // Only drops of this break, never items that were already lying there
            if (entity instanceof Item item && item.getTicksLived() <= 2) {
                smelt(item, block, smeltingBreak);
            }
        }
    }

    /**
     * Provides whether a location is close enough to a broken ore to be one of its drops. Drops are not always inside
     * the block: {@code dropItemNaturally} scatters items around the corner of the block it is given.
     */
    private static boolean isAroundBlock(Location location, Block block) {
        if (!block.getWorld().equals(location.getWorld())) {
            return false;
        }
        return Math.abs(location.getX() - (block.getX() + 0.5)) <= DROP_CATCH_RANGE
                && Math.abs(location.getY() - (block.getY() + 0.5)) <= DROP_CATCH_RANGE
                && Math.abs(location.getZ() - (block.getZ() + 0.5)) <= DROP_CATCH_RANGE;
    }

    /**
     * Smelts an item if it is a raw drop, keeping its amount, and plays the smelting cue once per break.
     */
    private static void smelt(Item item, Block block, SmeltingBreak smeltingBreak) {
        Material smelted = SMELTED_DROPS.get(item.getItemStack().getType());
        if (Objects.isNull(smelted)) {
            return;
        }

        item.setItemStack(new ItemStack(smelted, item.getItemStack().getAmount()));
        if (smeltingBreak.isCued) {
            return;
        }
        smeltingBreak.isCued = true;
        Player wearer = Bukkit.getPlayer(smeltingBreak.wearer);
        if (Objects.isNull(wearer)) {
            return;
        }
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        AranarthiumUtils.spawn(wearer, Particle.FLAME, center, 5, 0.2, 0.2, 0.2, 0.01, null);
        AranarthiumUtils.spawn(wearer, Particle.SMOKE, center, 4, 0.2, 0.2, 0.2, 0.02, null);
        AranarthiumUtils.playWearerSound(wearer, center, Sound.BLOCK_FURNACE_FIRE_CRACKLE, 0.8f, 1.0f);
    }

    /**
     * Represents an ore broken by a wearer for Autosmelt.
     */
    private static class SmeltingBreak {

        private final UUID wearer;
        /** True once the smelting cue has played, so a break with many drops only plays it once. */
        private boolean isCued;

        /**
         * Creates the break of an ore.
         *
         * @param wearer The UUID of the wearer who broke it.
         */
        private SmeltingBreak(UUID wearer) {
            this.wearer = wearer;
        }
    }
}
