package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.airbending.spiritual.AstralProjection;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.Dominion;
import com.projectkorra.projectkorra.ability.Ability;
import com.projectkorra.projectkorra.ability.PassiveAbility;
import com.projectkorra.projectkorra.earthbending.Tremorsense;
import com.projectkorra.projectkorra.firebending.Illumination;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.minecart.RideableMinecart;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Handles visitors, the players who are not OG players, while they are in the SMP worlds. Visitors can look around and
 * ride their own mounts and pets, but cannot change anything unless a Dominion added them to one of its regions.
 */
public class SmpVisitorUtils {

    /** How close an OG player must be for a visitor to enter a boat or minecart, in blocks. */
    public static final int OG_NEARBY_RADIUS = 50;
    private static final long DENY_MESSAGE_COOLDOWN_MS = 3000;
    /** Registered names of the commands visitors cannot use in the SMP worlds, which also covers their aliases. */
    private static final Set<String> BLOCKED_COMMANDS = Set.of("dominion", "homepad", "pettransfer", "lock", "unlock");
    /**
     * Permissions taken from visitors for what other plugins do even when the click was cancelled: mcMMO's Blast Mining
     * sets off TNT from afar and its Call of the Wild summons animals.
     */
    private static final List<String> DENIED_PERMISSIONS = List.of("mcmmo.ability.mining.blastmining.detonate",
            "mcmmo.ability.taming.callofthewild", "mcmmo.ability.taming.callofthewild.wolf", "mcmmo.ability.taming.callofthewild.ocelot",
            "mcmmo.ability.taming.callofthewild.horse");
    /** Effects that let a visitor start raids or turn trial spawners ominous just by walking somewhere. */
    private static final Set<PotionEffectType> OMEN_EFFECTS = Set.of(PotionEffectType.BAD_OMEN, PotionEffectType.RAID_OMEN, PotionEffectType.TRIAL_OMEN);

    private static final Map<UUID, Long> lastDenyMessageTimes = new HashMap<>();

    /**
     * Determines whether the player is a visitor, meaning they are in an SMP world without being an OG player. A Council
     * member in admin mode is never a visitor.
     *
     * @param player The player.
     * @return True if the player is a visitor.
     */
    public static boolean isVisitor(Player player) {
        if (AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
            return false;
        }
        if (!isVisitorWorld(player.getWorld().getName())) {
            return false;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.isNull(aranarthPlayer) || !aranarthPlayer.isInAdminMode();
    }

    /**
     * Determines whether players who are not OG players are visitors in the given world.
     *
     * @param worldName The name of the world.
     * @return True if the world is one of the SMP worlds.
     */
    public static boolean isVisitorWorld(String worldName) {
        return AranarthUtils.isSmpWorld(worldName) || PlotUtils.isSmpCreativeWorld(worldName);
    }

    /**
     * Applies the restrictions that live on the player rather than in events: the permissions in
     * {@link #DENIED_PERMISSIONS}, no omen effects, and not being collidable so that a visitor cannot push mobs, villagers
     * or vehicles around. Called whenever the player's permissions are evaluated, which includes joining and changing worlds.
     *
     * @param player The player.
     * @param perms The player's permission attachment.
     */
    public static void applyVisitorState(Player player, PermissionAttachment perms) {
        if (!isVisitor(player)) {
            // Astral Projection turns collisions off for as long as it lasts and turns them back on itself
            if (!AstralProjection.isProjecting(player.getUniqueId())) {
                player.setCollidable(true);
            }
            return;
        }

        player.setCollidable(false);
        for (String node : DENIED_PERMISSIONS) {
            perms.setPermission(node, false);
        }
        for (PotionEffectType omen : OMEN_EFFECTS) {
            player.removePotionEffect(omen);
        }
    }

    /**
     * Determines whether the effect is an omen, which visitors cannot have.
     *
     * @param type The effect type.
     * @return True if the effect is Bad Omen, Raid Omen or Trial Omen.
     */
    public static boolean isOmen(PotionEffectType type) {
        return OMEN_EFFECTS.contains(type);
    }

    /**
     * Provides the visitor behind something an entity does: the entity itself, a visitor riding it, or the visitor who
     * owns it.
     *
     * @param entity The entity.
     * @return The visitor, or null if no visitor is behind the entity.
     */
    public static Player getResponsibleVisitor(Entity entity) {
        if (entity instanceof Player player) {
            return isVisitor(player) ? player : null;
        }
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof Player rider && isVisitor(rider)) {
                return rider;
            }
        }

        UUID ownerUuid = getOwnerUuid(entity);
        if (Objects.isNull(ownerUuid)) {
            return null;
        }
        Player owner = Bukkit.getPlayer(ownerUuid);
        return Objects.nonNull(owner) && isVisitor(owner) ? owner : null;
    }

    /**
     * Determines whether the online player with the given UUID is a visitor.
     *
     * @param uuid The player's UUID.
     * @return True if the player is online and a visitor.
     */
    public static boolean isVisitor(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        return Objects.nonNull(player) && isVisitor(player);
    }

    /**
     * Determines whether the visitor may pick up the item, which is only the case for one reserved for them, such as what
     * did not fit in their inventory after a trade.
     *
     * @param player The visitor.
     * @param item The item on the ground.
     * @return True if the item is reserved for the visitor.
     */
    public static boolean canPickUp(Player player, Item item) {
        return player.getUniqueId().equals(item.getOwner());
    }

    /**
     * Determines whether the player may enter the given world. Only OG players and Council members in admin mode may
     * enter the SMP creative world.
     *
     * @param player The player.
     * @param worldName The name of the world being entered.
     * @return True if the player may enter the world.
     */
    public static boolean canEnterWorld(Player player, String worldName) {
        if (!PlotUtils.isSmpCreativeWorld(worldName) || AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
            return true;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        return Objects.nonNull(aranarthPlayer) && aranarthPlayer.isInAdminMode();
    }

    /**
     * Determines whether the interaction was blocked because a visitor made it. Interaction handlers that do not skip
     * cancelled events call this first so that they do not react to it anyway.
     *
     * @param e The event.
     * @return True if a visitor made the interaction and it may not use the block.
     */
    public static boolean isBlockedInteraction(PlayerInteractEvent e) {
        return isVisitor(e.getPlayer()) && e.useInteractedBlock() == Event.Result.DENY;
    }

    /**
     * Determines whether a visitor is on either side of the damage, or owns the pet or mount dealing it. All such damage
     * is cancelled, so damage handlers that do not skip cancelled events call this first.
     *
     * @param e The event.
     * @return True if a visitor is involved in the damage.
     */
    public static boolean involvesVisitor(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player victim && isVisitor(victim)) {
            return true;
        }
        Player attacker = getResponsiblePlayer(e.getDamager());
        if (Objects.nonNull(attacker) && isVisitor(attacker)) {
            return true;
        }

        UUID ownerUuid = getOwnerUuid(e.getDamager());
        return Objects.nonNull(ownerUuid) && isVisitor(ownerUuid);
    }

    /**
     * Provides the player responsible for an entity, such as the shooter of a projectile or the igniter of TNT.
     *
     * @param entity The entity.
     * @return The responsible player, or null if no player is responsible for it.
     */
    public static Player getResponsiblePlayer(Entity entity) {
        if (entity instanceof Player player) {
            return player;
        }
        if (entity instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return shooter;
        }
        if (entity instanceof TNTPrimed tnt && tnt.getSource() instanceof Player igniter) {
            return igniter;
        }
        return null;
    }

    /**
     * Provides the owner of a tamed pet, a transferred mount or a mount summoned with {@code /mount}.
     *
     * @param entity The entity.
     * @return The owner's UUID, or null if the entity has no owner.
     */
    public static UUID getOwnerUuid(Entity entity) {
        if (entity instanceof Tameable tameable && tameable.isTamed()) {
            return tameable.getOwnerUniqueId();
        }

        String storedOwner = entity.getPersistentDataContainer().get(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING);
        if (Objects.nonNull(storedOwner)) {
            try {
                return UUID.fromString(storedOwner);
            } catch (IllegalArgumentException ignored) {
                // A malformed owner falls back to the active mount registry below
            }
        }

        String[] mountInfo = MountUtils.getActiveMountInfo(entity.getUniqueId());
        if (Objects.nonNull(mountInfo)) {
            try {
                return UUID.fromString(mountInfo[0]);
            } catch (IllegalArgumentException ignored) {
                // A malformed owner means the mount has no usable owner
            }
        }
        return null;
    }

    /**
     * Determines whether the visitor's right-click on the entity may go through, which is only the case for something
     * they could ride: their own pets and mounts (unless they are trying to breed them), boats and minecarts. Whether
     * they may actually get on is decided when they mount it.
     *
     * @param player The visitor.
     * @param entity The entity being clicked.
     * @param item The item in the hand used for the click.
     * @return True if the click may go through.
     */
    public static boolean canClickToRide(Player player, Entity entity, ItemStack item) {
        if (isUnownedVehicle(entity)) {
            return true;
        }
        if (!player.getUniqueId().equals(getOwnerUuid(entity))) {
            return false;
        }

        boolean isBreedItem = entity instanceof Animals animals && Objects.nonNull(item) && animals.isBreedItem(item);
        return !isBreedItem;
    }

    /**
     * Determines whether the entity is a boat or minecart that anyone may ride.
     *
     * @param entity The entity.
     * @return True if the entity is a boat or a rideable minecart.
     */
    public static boolean isUnownedVehicle(Entity entity) {
        return entity instanceof Boat || entity instanceof RideableMinecart;
    }

    /**
     * Determines whether an OG player is close enough to the location for a visitor to enter a boat or minecart there.
     *
     * @param location The location of the boat or minecart.
     * @return True if an OG player is within {@link #OG_NEARBY_RADIUS} blocks.
     */
    public static boolean isOriginalPlayerNearby(Location location) {
        double maxDistanceSquared = (double) OG_NEARBY_RADIUS * OG_NEARBY_RADIUS;
        for (Player nearby : location.getWorld().getPlayers()) {
            if (AranarthUtils.isOriginalPlayer(nearby.getUniqueId()) && nearby.getLocation().distanceSquared(location) <= maxDistanceSquared) {
                return true;
            }
        }
        return false;
    }

    /**
     * Determines whether the visitor may use the block, which is only the case for doors, trapdoors, fence gates,
     * buttons, levers, pressure plates and tripwires in a Dominion region that they were added to.
     *
     * @param player The visitor.
     * @param block The block.
     * @return True if the visitor may use the block.
     */
    public static boolean canUseBlock(Player player, Block block) {
        return isGuestUsableBlock(block.getType()) && isRegionGuestAt(player, block);
    }

    private static boolean isGuestUsableBlock(Material type) {
        String name = type.name();
        return name.endsWith("_DOOR")
                || name.endsWith("_TRAPDOOR")
                || name.endsWith("_FENCE_GATE")
                || name.endsWith("_BUTTON")
                || name.endsWith("_PRESSURE_PLATE")
                || type == Material.LEVER
                || type == Material.TRIPWIRE;
    }

    private static boolean isRegionGuestAt(Player player, Block block) {
        Dominion dominion = DominionUtils.getDominionOfChunk(block.getChunk());
        if (Objects.isNull(dominion)) {
            return false;
        }
        String regionName = dominion.getRegionChunkNames().get(DominionUtils.getChunkKey(block.getChunk()));
        if (Objects.isNull(regionName)) {
            return false;
        }

        Set<UUID> regionMembers = dominion.getRegionMembers().get(regionName);
        return Objects.nonNull(regionMembers) && regionMembers.contains(player.getUniqueId());
    }

    /**
     * Determines whether a visitor may use the item in their hand, which is only the case for items that change nothing
     * but their own state: food, drinks, shields, spyglasses and anything that is worn.
     *
     * @param item The item.
     * @param clickedBlock The block that was clicked, or null if none was.
     * @return True if the item may be used.
     */
    public static boolean isAllowedItemUse(ItemStack item, Block clickedBlock) {
        if (Objects.isNull(item)) {
            return false;
        }

        Material type = item.getType();
        // A water bottle used on dirt turns it into mud
        if (type == Material.POTION && Objects.nonNull(clickedBlock) && Tag.CONVERTIBLE_TO_MUD.isTagged(clickedBlock.getType())) {
            return false;
        }
        if (type.isEdible() || type == Material.POTION || type == Material.MILK_BUCKET || type == Material.SHIELD || type == Material.SPYGLASS) {
            return true;
        }
        EquipmentSlot slot = type.getEquipmentSlot();
        return slot != EquipmentSlot.HAND && slot != EquipmentSlot.OFF_HAND;
    }

    /**
     * Determines whether the command is one that visitors cannot use in the SMP worlds.
     *
     * @param message The full command message, including the leading slash.
     * @return True if the command is blocked for visitors.
     */
    public static boolean isBlockedCommand(String message) {
        String label = message.substring(1).split(" ")[0].toLowerCase();
        int namespaceEnd = label.indexOf(':');
        if (namespaceEnd >= 0) {
            label = label.substring(namespaceEnd + 1);
        }
        if (label.isEmpty()) {
            return false;
        }

        PluginCommand command = Bukkit.getPluginCommand(label);
        return Objects.nonNull(command) && command.getPlugin() == AranarthCore.getInstance() && BLOCKED_COMMANDS.contains(command.getName());
    }

    /**
     * Tells the visitor why they cannot do something, at most once every few seconds so that held clicks do not flood
     * the chat.
     *
     * @param player The visitor.
     * @param langKey The lang key of the message.
     * @param args The placeholder names and values of the message.
     */
    public static void deny(Player player, String langKey, Object... args) {
        long now = System.currentTimeMillis();
        Long lastMessageTime = lastDenyMessageTimes.get(player.getUniqueId());
        if (Objects.nonNull(lastMessageTime) && now - lastMessageTime < DENY_MESSAGE_COOLDOWN_MS) {
            return;
        }

        lastDenyMessageTimes.put(player.getUniqueId(), now);
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, langKey, args)));
    }

    /**
     * Determines whether the ability starts on its own rather than from a click or sneak. ProjectKorra restarts these
     * every tick or every block moved, so denying them with a message would flood the visitor's chat. Illumination and
     * Tremorsense are not passives, but firebenders and earthbenders start them automatically in the dark.
     *
     * @param ability The ability being started.
     * @return True if the ability starts without the player doing anything.
     */
    public static boolean isAutoStartedAbility(Ability ability) {
        return ability instanceof PassiveAbility || ability instanceof Illumination || ability instanceof Tremorsense;
    }

    /**
     * Tells a visitor who just joined what they can and cannot do on the SMP.
     *
     * @param player The player who joined.
     */
    public static void sendWelcome(Player player) {
        if (isVisitor(player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "visitor.welcome")));
        }
    }

    /**
     * Forgets the player's message cooldown once they leave.
     *
     * @param uuid The player's UUID.
     */
    public static void clearPlayer(UUID uuid) {
        lastDenyMessageTimes.remove(uuid);
    }
}
