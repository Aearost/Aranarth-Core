package com.aearost.aranarthcore.abilities.earthbending;

import com.aearost.aranarthcore.utils.AbilityConfig;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.EarthAbility;
import com.projectkorra.projectkorra.ability.ElementalAbility;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.attribute.Attribute;
import com.projectkorra.projectkorra.board.BendingBoardManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Slab;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Represents the Tremorsense earth passive, which lights the earth under the player's feet in dark areas, and on sneak +
 * left-click with an unbound slot reveals hollow spaces underground and makes nearby entities glow for the player alone.
 */
public class Tremorsense extends EarthAbility implements AddonAbility, PassiveAbility {

    /** The glowstone under the player's feet only shows below this light level. */
    private static final byte LIGHT_THRESHOLD = 4;
    /** Blocks the player may stray off earthbendable ground before the glowstone goes out. */
    private static final int STICKY_RANGE = 3;
    private static final int MAX_DEPTH = 5;
    private static final int SMOKE_RADIUS = 10;
    private static final byte GLOWING_FLAG = 0x40;
    /** Covers everyone who could hear the activation sound, as it is audible up to 16 blocks away. */
    private static final double SOUND_STOP_RANGE = 32;

    private static final Map<UUID, Tremorsense> activeInstances = new HashMap<>();
    private static final Map<UUID, Block> passiveGlowBlocks = new HashMap<>();
    /** Player UUID - time of their last smoke reveal, so spam-clicking only reveals once per {@code SmokeInterval}. */
    private static final Map<UUID, Long> lastSmokeReveals = new HashMap<>();

    private final Set<UUID> glowedEntities = new HashSet<>();

    private int radius;
    private long expandDuration;
    @Attribute(Attribute.DURATION)
    private long duration;
    @Attribute(Attribute.COOLDOWN)
    private long cooldown;
    private long startTime;

    /**
     * Starts sensing for the player, expanding the entity glow outward.
     *
     * @param player The player.
     */
    public Tremorsense(Player player) {
        super(player);

        if (Objects.isNull(bPlayer) || !bPlayer.canBendPassive(this) || !bPlayer.canUsePassive(this)) {
            return;
        }
        if (!player.isSneaking()) {
            return;
        }

        cooldown = AbilityConfig.getLong("Tremorsense.Cooldown");
        radius = AbilityConfig.getInt("Tremorsense.Radius");
        expandDuration = AbilityConfig.getLong("Tremorsense.ExpandDuration");
        duration = AbilityConfig.getLong("Tremorsense.Duration");
        startTime = System.currentTimeMillis();
        activeInstances.put(player.getUniqueId(), this);
        player.getWorld().playSound(player, Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 1.0F, 0.5F);
        start();
    }

    /**
     * Reveals hollow spaces below the player at most once per {@code SmokeInterval} and starts the entity glow if it is
     * not already running. Nothing happens while Tremorsense is on cooldown.
     *
     * @param player The player who left-clicked while sneaking.
     */
    public static void onLeftClick(Player player) {
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        CoreAbility abilityDef = CoreAbility.getAbility(Tremorsense.class);
        if (Objects.isNull(bendingPlayer) || Objects.isNull(abilityDef) || !abilityDef.isEnabled()) {
            return;
        }
        if (!bendingPlayer.canBendPassive(abilityDef) || !bendingPlayer.isElementToggled(Element.EARTH) || bendingPlayer.isChiBlocked()) {
            return;
        }
        if (bendingPlayer.isOnCooldown(abilityDef)) {
            return;
        }
        if (!isStandingOnEarth(player)) {
            return;
        }

        long now = System.currentTimeMillis();
        Long lastReveal = lastSmokeReveals.get(player.getUniqueId());
        if (Objects.isNull(lastReveal) || now - lastReveal >= AbilityConfig.getLong("Tremorsense.SmokeInterval")) {
            lastSmokeReveals.put(player.getUniqueId(), now);
            activateSmokeReveal(player);
        }

        if (!activeInstances.containsKey(player.getUniqueId())) {
            new Tremorsense(player);
        }
    }

    /**
     * Checks whether the player is standing on an earthbendable block. The block is sampled just below the feet so
     * that partial blocks such as slabs are read as the block actually stood on.
     *
     * @param player The player.
     * @return True if the block directly under the player's feet is earthbendable.
     */
    private static boolean isStandingOnEarth(Player player) {
        Block standBlock = player.getLocation().subtract(0, 0.1, 0).getBlock();
        return EarthAbility.isEarthbendable(player, standBlock);
    }

    /**
     * Shows or hides Tremorsense in the extras section of the player's bending board. ProjectKorra only strikes out
     * cooldowns of bound abilities, and a passive is never bound, so its cooldown would otherwise be invisible.
     *
     * @param player The player.
     * @param onCooldown True to show Tremorsense as on cooldown, false to remove it.
     */
    public static void updateBoardCooldown(Player player, boolean onCooldown) {
        BendingBoardManager.getBoard(player).ifPresent(board -> board.updateMisc("Tremorsense", Element.EARTH.getColor(), onCooldown));
    }

    /**
     * Checks whether the player's held slot is free for Tremorsense, meaning nothing else is bound to it.
     *
     * @param bendingPlayer The player's bending data.
     * @return True if the held slot has no ability bound, or has Tremorsense bound from before it became a passive.
     */
    public static boolean isSlotFree(BendingPlayer bendingPlayer) {
        CoreAbility bound = bendingPlayer.getBoundAbility();
        return Objects.isNull(bound) || bound instanceof Tremorsense;
    }

    /**
     * Expands the entity glow outward over time, ending with the cooldown once sneak is released or the duration is up.
     */
    @Override
    public void progress() {
        if (!player.isOnline() || player.isDead() || !player.isSneaking()) {
            endWithCooldown();
            return;
        }
        if (!bPlayer.canBendPassive(this) || !bPlayer.isElementToggled(Element.EARTH) || bPlayer.isChiBlocked()) {
            endWithCooldown();
            return;
        }

        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed >= duration) {
            endWithCooldown();
            return;
        }

        double currentRadius = Math.min(radius, (double) elapsed / expandDuration * radius);
        double radiusSquared = currentRadius * currentRadius;
        for (Entity entity : player.getNearbyEntities(currentRadius, currentRadius, currentRadius)) {
            if (!(entity instanceof LivingEntity)) {
                continue;
            }
            if (glowedEntities.contains(entity.getUniqueId())) {
                continue;
            }
            if (entity.getLocation().distanceSquared(player.getLocation()) > radiusSquared) {
                continue;
            }
            if (entity instanceof Player target && !DominionUtils.canAttackPlayer(player, target)) {
                continue;
            }

            glowedEntities.add(entity.getUniqueId());
            sendGlowPacket(entity, true);
        }
    }

    private void endWithCooldown() {
        bPlayer.addCooldown(this);
        remove();
    }

    @Override
    public void remove() {
        super.remove();
        activeInstances.remove(player.getUniqueId());
        // Cuts the activation sound short if sneak was released before it finished
        for (Player nearby : player.getLocation().getNearbyPlayers(SOUND_STOP_RANGE)) {
            nearby.stopSound(Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS);
        }
        player.getWorld().playSound(player, Sound.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 1.0F, 0.5F);
        for (UUID uuid : glowedEntities) {
            Entity entity = player.getServer().getEntity(uuid);
            if (Objects.nonNull(entity) && entity.isValid()) {
                sendGlowPacket(entity, false);
            }
        }
        glowedEntities.clear();
    }

    /**
     * Shows or hides the glowing outline of the entity for the caster only.
     *
     * @param entity The entity.
     * @param glow True to show the outline, false to hide it.
     */
    private void sendGlowPacket(Entity entity, boolean glow) {
        byte flags = buildEntityFlags(entity);
        if (glow) {
            flags |= GLOWING_FLAG;
        } else {
            flags &= (byte) ~GLOWING_FLAG;
        }

        List<EntityData<?>> data = Collections.singletonList(new EntityData<>(0, EntityDataTypes.BYTE, flags));
        WrapperPlayServerEntityMetadata packet = new WrapperPlayServerEntityMetadata(entity.getEntityId(), data);
        PacketEvents.getAPI().getPlayerManager().sendPacket(player, packet);
    }

    /**
     * Rebuilds the entity's flags byte from its real state so that only the glow bit is changed.
     *
     * @param entity The entity.
     * @return The entity's flags byte.
     */
    private byte buildEntityFlags(Entity entity) {
        byte flags = 0;
        if (entity.getFireTicks() > 0) {
            flags |= 0x01;
        }
        if (entity instanceof Player targetPlayer) {
            if (targetPlayer.isSneaking()) {
                flags |= 0x02;
            }
            if (targetPlayer.isSprinting()) {
                flags |= 0x08;
            }
        }
        if (entity.isGlowing()) {
            flags |= GLOWING_FLAG;
        }
        return flags;
    }

    /**
     * Manages the client-side glowstone block shown under eligible players' feet in dark areas.
     *
     * @param server The server.
     */
    public static void managePassiveGlow(Server server) {
        CoreAbility abilityDef = CoreAbility.getAbility("Tremorsense");
        if (Objects.isNull(abilityDef) || !abilityDef.isEnabled()) {
            return;
        }

        for (Player player : server.getOnlinePlayers()) {
            BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
            if (Objects.isNull(bPlayer) || !bPlayer.canBendPassive(abilityDef) || !bPlayer.isElementToggled(Element.EARTH) || bPlayer.isChiBlocked()) {
                clearPassiveGlow(player);
                continue;
            }

            if (player.getLocation().getBlock().getLightLevel() >= LIGHT_THRESHOLD) {
                clearPassiveGlow(player);
                continue;
            }

            Block standBlock = player.getLocation().getBlock().getRelative(BlockFace.DOWN);
            if (standBlock.getBlockData() instanceof Slab) {
                continue;
            }

            if (!EarthAbility.isEarthbendable(player, standBlock)) {
                // Only clear if outside sticky range
                Block current = passiveGlowBlocks.get(player.getUniqueId());
                if (Objects.nonNull(current) && STICKY_RANGE > 0
                        && standBlock.getLocation().distanceSquared(current.getLocation()) > (double) STICKY_RANGE * STICKY_RANGE) {
                    clearPassiveGlow(player);
                } else if (Objects.nonNull(current) && STICKY_RANGE <= 0) {
                    clearPassiveGlow(player);
                }
                continue;
            }

            if (!player.getWorld().equals(standBlock.getWorld())) {
                clearPassiveGlow(player);
                continue;
            }

            Block current = passiveGlowBlocks.get(player.getUniqueId());
            if (Objects.isNull(current)) {
                passiveGlowBlocks.put(player.getUniqueId(), standBlock);
                player.sendBlockChange(standBlock.getLocation(), Material.GLOWSTONE.createBlockData());
            } else if (!current.equals(standBlock)) {
                player.sendBlockChange(current.getLocation(), current.getBlockData());
                passiveGlowBlocks.put(player.getUniqueId(), standBlock);
                player.sendBlockChange(standBlock.getLocation(), Material.GLOWSTONE.createBlockData());
            }
        }
    }

    /**
     * Reverts the client-side glow block for a player and removes them from the map.
     *
     * @param player The player.
     */
    public static void clearPassiveGlow(Player player) {
        Block glow = passiveGlowBlocks.remove(player.getUniqueId());
        if (Objects.nonNull(glow)) {
            player.sendBlockChange(glow.getLocation(), glow.getBlockData());
        }
    }

    /**
     * Scans nearby ground for underground hollow spaces and emits smoke particles above them.
     *
     * @param player The player.
     */
    private static void activateSmokeReveal(Player player) {
        Block base = player.getLocation().getBlock().getRelative(BlockFace.DOWN);
        for (int offsetX = -SMOKE_RADIUS; offsetX <= SMOKE_RADIUS; offsetX++) {
            for (int offsetZ = -SMOKE_RADIUS; offsetZ <= SMOKE_RADIUS; offsetZ++) {
                boolean earth = false;
                boolean foundAir = false;
                Block smokeBlock = null;

                for (int depth = 0; depth <= MAX_DEPTH; depth++) {
                    Block block = base.getRelative(BlockFace.EAST, offsetX).getRelative(BlockFace.NORTH, offsetZ).getRelative(BlockFace.DOWN, depth);
                    boolean earthbendable = EarthAbility.isEarthbendable(player, block);
                    if (earthbendable && !earth) {
                        earth = true;
                        smokeBlock = block;
                    } else if (!earthbendable && earth) {
                        foundAir = true;
                        break;
                    } else if (!earthbendable && !ElementalAbility.isAir(block.getType())) {
                        break;
                    }
                }

                if (foundAir && Objects.nonNull(smokeBlock)) {
                    AranarthBendingUtils.spawnParticle(smokeBlock.getWorld(), Particle.LARGE_SMOKE,
                            smokeBlock.getRelative(BlockFace.UP).getLocation().add(0.5, 0.5, 0.5), 3, 0.3, 0.3, 0.3, 0);
                }
            }
        }
    }

    @Override
    public boolean isInstantiable() {
        return false;
    }

    @Override
    public boolean isProgressable() {
        return true;
    }

    @Override
    public boolean isSneakAbility() {
        return true;
    }

    @Override
    public boolean isHarmlessAbility() {
        return true;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public Location getLocation() {
        return player.getLocation();
    }

    @Override
    public String getName() {
        return "Tremorsense";
    }

    @Override
    public void load() {
    }

    @Override
    public void stop() {
    }

    @Override
    public String getAuthor() {
        return "Aearost";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "Channel your awareness through the earth. In dark areas the ground glows beneath your feet. While sneaking " +
                "on earthbendable ground, left-click with an unbound slot to reveal underground hollow spaces through rising smoke and sense all " +
                "enemies nearby, causing them to glow outward up to 50 blocks - visible only to you. Sensing lasts while you " +
                "hold sneak, and you can keep clicking to refresh the smoke. Once sensing ends, Tremorsense goes on cooldown.";
    }
}
