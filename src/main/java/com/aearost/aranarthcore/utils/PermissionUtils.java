package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.airbending.soundbending.SoundAbility;
import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.event.world.WorldEventManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Avatar;
import com.aearost.aranarthcore.objects.Perk;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.OfflineBendingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachment;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Provides a large variety of utility methods for everything related to items and inventory.
 */
public class PermissionUtils {

    private static final Map<UUID, List<PermissionAttachment>> playerAttachments = new HashMap<>();

    public static PermissionAttachment addTrackedAttachment(Player player) {
        PermissionAttachment attachment = player.addAttachment(AranarthCore.getInstance());
        playerAttachments.computeIfAbsent(player.getUniqueId(), k -> new ArrayList<>()).add(attachment);
        return attachment;
    }

    public static void clearPlayerAttachments(UUID uuid) {
        List<PermissionAttachment> attachments = playerAttachments.remove(uuid);
        if (Objects.nonNull(attachments)) {
            for (PermissionAttachment attachment : attachments) {
                try {
                    attachment.remove();
                } catch (Exception ignored) {
                }
            }
        }
    }

    /**
     * Determines whether the player has the shulker assist perk, even while they are offline or on the other server.
     *
     * @param uuid The player's UUID.
     * @return True if the player has the shulker assist perk.
     */
    public static boolean hasShulkerAssist(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (Objects.nonNull(player)) {
            return player.hasPermission("aranarth.shulker");
        }
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(aranarthPlayer)) {
            return false;
        }
        if (Objects.nonNull(aranarthPlayer.getPerks()) && aranarthPlayer.getPerks().getOrDefault(Perk.SHULKER, 0) == 1) {
            return true;
        }
        // Saint 2 grants the perk, and Council 2 includes Saint 2
        if (aranarthPlayer.getSaintRank() >= 2 || aranarthPlayer.getCouncilRank() >= 2) {
            return true;
        }
        return Bukkit.getOfflinePlayer(uuid).isOp();
    }

    /**
     * Centralizes all permissions logic being set.
     *
     * @param player The player.
     */
    public static void evaluatePlayerPermissions(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        clearPlayerAttachments(player.getUniqueId());
        PermissionAttachment perms = addTrackedAttachment(player);

        setDefaultPermissions(player, perms);
        setRankPermissions(perms, aranarthPlayer.getRank());
        reEvaluateMonthlySaints(player);
        setSaintPermissions(perms, aranarthPlayer.getSaintRank());
        setCouncilPermissions(perms, aranarthPlayer.getCouncilRank());
        setArchitectPermissions(perms, aranarthPlayer.getArchitectRank());
        refreshPlayerPerks(perms, player);

        // Operators receive all non-rank AranarthCore permissions
        if (player.isOp()) {
            setOperatorPermissions(perms);
        }

        // Sitting can be disabled via /toggle sit
        if (aranarthPlayer.isSitDisabled()) {
            perms.setPermission("aranarth.sit", false);
        }

        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
        // If the player is the avatar
        if (Objects.nonNull(currentAvatar) && currentAvatar.getUuid().equals(player.getUniqueId())) {
            // Must be applied before ProjectKorra loads the player on join, otherwise it unbinds their Avatar abilities
            setAvatarPermissions(perms);
            updateAvatarPermissions(player.getUniqueId(), false);
        } else {
            // If elements were removed while the old avatar was offline, only applies to the actual previous avatar
            restoreOldAvatarElement(player);
        }

        // Grant the SMP map link, SMP creative world access and schematic transfers to original players
        if (AranarthUtils.isOriginalPlayer(player.getUniqueId())) {
            perms.setPermission("aranarth.smpmap", true);
            perms.setPermission("aranarth.smpcreative", true);
            // Only /ac schemtransfer, CommandAC limits players without aranarth.ac.council to it
            perms.setPermission("aranarth.ac", true);
            perms.setPermission("aranarth.schemtransfer", true);
        }

        setCreativeWorldEditPermissions(player, perms, aranarthPlayer);
        SmpVisitorUtils.applyVisitorState(player, perms);

        // Limited to their own game mode and the worlds allowed by CommandOverrides
        if (aranarthPlayer.getArchitectRank() >= 1 && aranarthPlayer.isInArchitectMode()) {
            perms.setPermission("minecraft.command.gamemode", true);
        }

        // Must update arena permissions after base permissions apply
        toggleArenaBendingPermissions(player, player.getWorld().getName().equalsIgnoreCase("arena"));
        updateSubElements(player);

        // Re-apply active elemental world event permissions so rank-ups/reloads don't strip them
        WorldEvent activeWorldEvent = AranarthUtils.getActiveWorldEvent();
        if (Objects.nonNull(activeWorldEvent) && activeWorldEvent.isElementalEvent()
                && Objects.nonNull(WorldEventManager.getInstance())) {
            WorldEventManager.getInstance().applyElementalEventToPlayer(player, activeWorldEvent);
        }

        AranarthUtils.updateTab();
        player.updateCommands();
    }

    /**
     * Updates the player's sub-elements based on their current permissions.
     *
     * @param player The player.
     */
    public static void updateSubElements(Player player) {
        // Updates the sub-elements and abilities according to their current rank
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);

        if (Objects.nonNull(bendingPlayer)) {
            for (Element element : bendingPlayer.getElements()) {
                for (Element.SubElement subElement : Element.getSubElements(element)) {
                    if (bendingPlayer.hasSubElementPermission(subElement)) {
                        if (!bendingPlayer.hasSubElement(subElement)) {
                            bendingPlayer.addSubElement(subElement);
                        }
                    } else {
                        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();

                        // Removes sub-elements with the exception of the avatar, who only loses those that always
                        // follow their permission, i.e blood and flight in the arena and blue fire when toggled
                        if (Objects.isNull(currentAvatar) || !currentAvatar.getUuid().equals(player.getUniqueId())
                                || subElement == Element.SubElement.BLOOD || subElement == Element.SubElement.FLIGHT
                                || subElement == Element.SubElement.BLUE_FIRE) {
                            bendingPlayer.getSubElements().remove(subElement);
                        }
                    }
                }
            }

            // SoundAbility.SOUND is a custom addon sub-element not returned by Element.getSubElements,
            // so it must be handled explicitly. The avatar always has access; other airbenders need rank >= Duke.
            if (bendingPlayer.getElements().contains(Element.AIR)) {
                Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
                boolean isAvatar = Objects.nonNull(currentAvatar) && currentAvatar.getUuid().equals(player.getUniqueId());
                if (isAvatar || player.hasPermission("bending.air.sound")) {
                    if (!bendingPlayer.hasSubElement(SoundAbility.SOUND)) {
                        bendingPlayer.addSubElement(SoundAbility.SOUND);
                    }
                } else {
                    bendingPlayer.getSubElements().remove(SoundAbility.SOUND);
                }
            }

            // Custom fire sub-elements (cosmetic) - only the active FireType sub-element should be present
            if (bendingPlayer.getElements().contains(Element.FIRE)) {
                AranarthPlayer apForFire = AranarthUtils.getPlayer(player.getUniqueId());
                FireType activeFireType = Objects.nonNull(apForFire) ? apForFire.getFireType() : FireType.DEFAULT;

                boolean wantWhite = player.hasPermission("aranarth.whitefire") && activeFireType == FireType.WHITE;
                if (wantWhite) {
                    if (!bendingPlayer.hasSubElement(FireParticleRegistry.WHITE_FIRE_SUB)) {
                        bendingPlayer.addSubElement(FireParticleRegistry.WHITE_FIRE_SUB);
                    }
                } else {
                    bendingPlayer.getSubElements().remove(FireParticleRegistry.WHITE_FIRE_SUB);
                }

                boolean wantPrismatic = player.hasPermission("aranarth.prismaticfire") && activeFireType == FireType.PRISMATIC;
                if (wantPrismatic) {
                    if (!bendingPlayer.hasSubElement(FireParticleRegistry.PRISMATIC_FIRE_SUB)) {
                        bendingPlayer.addSubElement(FireParticleRegistry.PRISMATIC_FIRE_SUB);
                    }
                } else {
                    bendingPlayer.getSubElements().remove(FireParticleRegistry.PRISMATIC_FIRE_SUB);
                }
            }

            Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), new Runnable() {
                @Override
                public void run() {
                    // Guard against stale BendingPlayer references from fast reconnects or lag disconnects
                    // If the player is offline, or a new session has replaced this BendingPlayer, skip it
                    // Without this, canBind returns false for !player.isOnline() and clears all abilities.
                    if (!player.isOnline() || BendingPlayer.getBendingPlayer(player) != bendingPlayer) {
                        return;
                    }
                    bendingPlayer.removeUnusableAbilities();
                    bendingPlayer.saveSubElements();
                    bendingPlayer.saveElements();
                }
            }, 100L); // Long delay but to ensure unused abilities aren't unbound too soon
        }
    }

    /**
     * Handles adding and removing all sub-element permissions as players enter and exit the arena world.
     *
     * @param player The player.
     * @param isInArenaWorld Whether the player is actively in the arena world.
     */
    public static void toggleArenaBendingPermissions(Player player, boolean isInArenaWorld) {
        PermissionAttachment perms = addTrackedAttachment(player);
        if (isInArenaWorld) {
            // Enable sub-elements
            perms.setPermission("bending.water.healing", true);
            perms.setPermission("bending.water.plantbending", true);
            perms.setPermission("bending.fire.combustionbending", true);
            perms.setPermission("bending.fire.lightningbending", true);
            perms.setPermission("bending.earth.metalbending", true);
            perms.setPermission("bending.earth.lavabending", true);
            perms.setPermission("bending.earth.sandbending", true);
            perms.setPermission("bending.air.spiritual", true);
            perms.setPermission("bending.air.sound", true);

            // Enable rank-gated abilities for arena
            perms.setPermission("bending.ability.waterarms", true);
            perms.setPermission("bending.ability.firecomet", true);
            perms.setPermission("bending.ability.suffocate", true);
            perms.setPermission("bending.ability.LavaFlux", true);
            perms.setPermission("bending.ability.Fissure", true);
            // JedCore abilities
            perms.setPermission("bending.ability.SandBlast", true);
            perms.setPermission("bending.ability.AcrobatStance", true);
            perms.setPermission("bending.ability.WarriorStance", true);
            perms.setPermission("bending.ability.MetalShred", true);
            perms.setPermission("bending.ability.MagnetShield", true);
            perms.setPermission("bending.ability.MetalFragments", true);
            perms.setPermission("bending.ability.Meditate", true);
            perms.setPermission("bending.ability.LavaThrow", true);
            perms.setPermission("bending.ability.Discharge", true);
            perms.setPermission("bending.ability.Lightning", true);
            perms.setPermission("bending.ability.jolt", true);
            perms.setPermission("bending.ability.electricstrike", true);
            perms.setPermission("bending.ability.jetbolt", true);
            perms.setPermission("bending.ability.static", true);
            perms.setPermission("bending.ability.LavaDisc", true);
            perms.setPermission("bending.ability.MagmaBlast", true);
            perms.setPermission("bending.ability.LightningBurst", true);
            perms.setPermission("bending.ability.Bolt", true);
            perms.setPermission("bending.ability.Combustion", true);
            perms.setPermission("bending.ability.SwiftStream", true);
            // Aranarth abilities now rank-gated
            perms.setPermission("bending.ability.airsnipe", true);
            perms.setPermission("bending.ability.jetstream", true);
            perms.setPermission("bending.ability.aircrush", true);
            perms.setPermission("bending.ability.astralprojection", true);
            perms.setPermission("bending.ability.astralshot", true);
            perms.setPermission("bending.ability.vinewhip", true);
            perms.setPermission("bending.ability.sonicboom", true);
            perms.setPermission("bending.ability.cableslash", true);
            perms.setPermission("bending.ability.sandstorm", true);
            perms.setPermission("bending.ability.iceshards", true);
            perms.setPermission("bending.ability.barrage", true);
            perms.setPermission("bending.ability.angeredspirits", true);
            perms.setPermission("bending.ability.burial", true);
            perms.setPermission("bending.ability.deafeningscream", true);
            perms.setPermission("bending.ability.sonicpulse", true);
            perms.setPermission("bending.ability.spores", true);
            perms.setPermission("bending.ability.leafscythe", true);
            perms.setPermission("bending.ability.rootsnare", true);
            perms.setPermission("bending.ability.rootrush", true);
            perms.setPermission("bending.ability.rootride", true);
            perms.setPermission("bending.ability.leafage", true);
            perms.setPermission("bending.ability.petalrush", true);
            perms.setPermission("bending.ability.petalshots", true);
            perms.setPermission("bending.ability.sapstrike", true);
            perms.setPermission("bending.ability.petalstorm", true);
            perms.setPermission("bending.ability.waterring", true);
            perms.setPermission("bending.ability.sandring", true);
            perms.setPermission("bending.ability.energyburst", true);
            perms.setPermission("bending.ability.magmaglaives", true);
            perms.setPermission("bending.ability.moltenblast", true);
            perms.setPermission("bending.ability.eruption", true);
            perms.setPermission("bending.ability.magmawave", true);
            perms.setPermission("bending.ability.combustivestrike", true);
            perms.setPermission("bending.ability.metalshots", true);
            perms.setPermission("bending.ability.metalstrips", true);
            perms.setPermission("bending.ability.metalshred", true);
            perms.setPermission("bending.ability.metalblade", true);
            perms.setPermission("bending.ability.cablethrash", true);
            perms.setPermission("bending.ability.daggervolley", true);
            perms.setPermission("bending.ability.mendingwaters", true);
            perms.setPermission("bending.ability.healinghelix", true);
            perms.setPermission("bending.ability.corruptinghelix", true);
            perms.setPermission("bending.ability.bloodfreeze", true);
            perms.setPermission("bending.ability.disalignment", true);
            perms.setPermission("bending.ability.liferip", true);

            // Bloodbending is allowed in the arena
            perms.setPermission("bending.water.bloodbending", true);
            perms.setPermission("bending.ability.BloodPuppet", true);
            perms.setPermission("bending.ability.bloodgrip", true);

            // Disable flight bending in the arena
            perms.setPermission("bending.air.flight", false);
            perms.setPermission("bending.ability.SwiftStream", false);
        } else {
            // Disable sub-elements
            perms.setPermission("bending.water.healing", false);
            perms.setPermission("bending.water.plantbending", false);
            perms.setPermission("bending.fire.combustionbending", false);
            perms.setPermission("bending.fire.lightningbending", false);
            perms.setPermission("bending.earth.metalbending", false);
            perms.setPermission("bending.earth.lavabending", false);
            perms.setPermission("bending.earth.sandbending", false);
            perms.setPermission("bending.air.flight", false);
            perms.setPermission("bending.air.spiritual", false);
            perms.setPermission("bending.air.sound", false);

            // Ability permissions are always true (set in setDefaultPermissions/attachment 1).
            // Only sub-element permissions need to be managed here for non-arena.
            // RankCanBindHook enforces rank gates at bind time.
            setRankPermissions(perms, AranarthUtils.getPlayer(player.getUniqueId()).getRank());
        }
    }

    /**
     * Sets the default permissions for all players.
     *
     * @param player The player whose permissions are being evaluated.
     * @param perms The permissions the player will have access to.
     */
    private static void setDefaultPermissions(Player player, PermissionAttachment perms) {
        // Explicitly grant bending.player so that all basic bending ability permissions
        // (bending.ability.FireBlast, etc.) are set via Bukkit's child resolution even on
        // servers using LuckPerms or other managers that don't apply plugin.yml defaults.
        // The subsequent sub-element denials below override the relevant children correctly.
        perms.setPermission("bending.player", true);

        perms.setPermission("bending.command.rechoose", true);

        // Only the current Avatar has the Avatar element, including over the default for operators
        perms.setPermission("bending.avatar", false);

        // Vanilla messaging bypasses mutes and /ac spy through namespaced commands like /minecraft:msg,
        // and the plugin provides its own /msg
        perms.setPermission("minecraft.command.msg", false);
        perms.setPermission("minecraft.command.me", false);
        perms.setPermission("minecraft.command.teammsg", false);
        // Party teleports would move players between worlds without switching their inventory
        perms.setPermission("mcmmo.commands.ptp", false);

        // Disable sub-elements
        perms.setPermission("bending.water.healing", false);
        perms.setPermission("bending.water.plantbending", false);
        perms.setPermission("bending.fire.combustionbending", false);
        perms.setPermission("bending.fire.lightningbending", false);
        perms.setPermission("bending.fire.bluefirebending", false);
        perms.setPermission("bending.earth.metalbending", false);
        perms.setPermission("bending.earth.lavabending", false);
        perms.setPermission("bending.earth.sandbending", false);
        perms.setPermission("bending.air.flight", false);
        perms.setPermission("bending.air.spiritual", false);
        perms.setPermission("bending.air.sound", false);
        perms.setPermission("bending.earth.sandbending", false);
        perms.setPermission("bending.water.bloodbending", false);
        perms.setPermission("bending.water.bloodbending.anytime", false);

        // All ability permissions are set to true so every ability is always visible
        perms.setPermission("bending.ability.waterarms", true);
        perms.setPermission("bending.ability.illumination", true);
        perms.setPermission("bending.ability.firecomet", true);
        perms.setPermission("bending.ability.suffocate", true);
        perms.setPermission("bending.ability.LavaFlux", true);
        perms.setPermission("bending.ability.Fissure", true);

        // Aranarth abilities (all true - rank gates enforced by RankCanBindHook)
        perms.setPermission("bending.ability.razorleaves", true);
        perms.setPermission("bending.ability.icediscs", true);
        perms.setPermission("bending.ability.earthrush", true);
        perms.setPermission("bending.ability.IceSkate", true);
        perms.setPermission("bending.ability.noxiousfumes", true);
        perms.setPermission("bending.ability.sandwave", true);
        perms.setPermission("bending.ability.sandride", true);
        perms.setPermission("bending.ability.crumble", true);
        perms.setPermission("bending.ability.sandring", true);
        perms.setPermission("bending.ability.waterring", true);
        perms.setPermission("bending.ability.amplification", true);
        perms.setPermission("bending.ability.regrowth", true);
        perms.setPermission("bending.ability.sonicclap", true);
        perms.setPermission("bending.ability.jetfumes", true);
        perms.setPermission("bending.ability.cablewhip", true);
        perms.setPermission("bending.ability.bloodgrip", true);
        perms.setPermission("bending.ability.daggerthrow", true);
        perms.setPermission("bending.ability.firebomb", true);
        perms.setPermission("bending.ability.astralprojection", true);
        perms.setPermission("bending.ability.astralshot", true);
        perms.setPermission("bending.ability.vinewhip", true);
        perms.setPermission("bending.ability.sonicboom", true);
        perms.setPermission("bending.ability.cableslash", true);
        perms.setPermission("bending.ability.sandstorm", true);
        perms.setPermission("bending.ability.iceshards", true);
        perms.setPermission("bending.ability.barrage", true);
        perms.setPermission("bending.ability.angeredspirits", true);
        perms.setPermission("bending.ability.burial", true);
        perms.setPermission("bending.ability.deafeningscream", true);
        perms.setPermission("bending.ability.sonicpulse", true);
        perms.setPermission("bending.ability.spores", true);
        perms.setPermission("bending.ability.leafscythe", true);
        perms.setPermission("bending.ability.rootsnare", true);
        perms.setPermission("bending.ability.rootrush", true);
        perms.setPermission("bending.ability.rootride", true);
        perms.setPermission("bending.ability.leafage", true);
        perms.setPermission("bending.ability.petalrush", true);
        perms.setPermission("bending.ability.petalshots", true);
        perms.setPermission("bending.ability.sapstrike", true);
        perms.setPermission("bending.ability.petalstorm", true);
        perms.setPermission("bending.ability.energyburst", true);
        perms.setPermission("bending.ability.magmaglaives", true);
        perms.setPermission("bending.ability.moltenblast", true);
        perms.setPermission("bending.ability.eruption", true);
        perms.setPermission("bending.ability.magmawave", true);
        perms.setPermission("bending.ability.combustivestrike", true);
        perms.setPermission("bending.ability.metalshots", true);
        perms.setPermission("bending.ability.metalstrips", true);
        perms.setPermission("bending.ability.magneticfield", true);
        // PK checks bending.<element>.passive for passives, and metal and plant have none of their own by default
        perms.setPermission("bending.metal.passive", true);
        perms.setPermission("bending.plant.passive", true);
        perms.setPermission("bending.ability.metalblade", true);
        perms.setPermission("bending.ability.cablethrash", true);
        perms.setPermission("bending.ability.daggervolley", true);
        perms.setPermission("bending.ability.airsnipe", true);
        perms.setPermission("bending.ability.jetstream", true);
        perms.setPermission("bending.ability.aircrush", true);
        perms.setPermission("bending.ability.mendingwaters", true);
        perms.setPermission("bending.ability.healinghelix", true);
        perms.setPermission("bending.ability.corruptinghelix", true);
        perms.setPermission("bending.ability.Lightning", true);
        perms.setPermission("bending.ability.jolt", true);
        perms.setPermission("bending.ability.static", true);
        perms.setPermission("bending.ability.electricstrike", true);
        perms.setPermission("bending.ability.jetbolt", true);
        perms.setPermission("bending.ability.bloodfreeze", true);
        perms.setPermission("bending.ability.disalignment", true);
        perms.setPermission("bending.ability.liferip", true);
        perms.setPermission("bending.ability.metalshred", true);

        // JedCore abilities (all true - rank gates enforced by RankCanBindHook)
        perms.setPermission("bending.ability.SandBlast", true);
        perms.setPermission("bending.ability.AcrobatStance", true);
        perms.setPermission("bending.ability.WarriorStance", true);
        perms.setPermission("bending.ability.MetalShred", true);
        perms.setPermission("bending.ability.MagnetShield", true);
        perms.setPermission("bending.ability.MetalFragments", true);
        perms.setPermission("bending.ability.Meditate", true);
        perms.setPermission("bending.ability.LavaThrow", true);
        perms.setPermission("bending.ability.Discharge", true);
        perms.setPermission("bending.ability.BloodPuppet", true);
        perms.setPermission("bending.ability.LavaDisc", true);
        perms.setPermission("bending.ability.MagmaBlast", true);
        perms.setPermission("bending.ability.LightningBurst", true);
        perms.setPermission("bending.ability.Bolt", true);
        perms.setPermission("bending.ability.Combustion", true);
        perms.setPermission("bending.ability.SwiftStream", true);

        // Enable commands available to all players
        perms.setPermission("aranarth.afk", true);
        perms.setPermission("aranarth.aranarthium", true);
        perms.setPermission("aranarth.arena", true);
        perms.setPermission("aranarth.avatar", true);
        perms.setPermission("aranarth.balance", true);
        perms.setPermission("aranarth.balancetop", true);
        perms.setPermission("aranarth.boosts", true);
        perms.setPermission("aranarth.calendar", true);
        perms.setPermission("aranarth.date", true);
        perms.setPermission("aranarth.deaths", true);
        perms.setPermission("aranarth.delhome", true);
        perms.setPermission("aranarth.dominion", true);
        perms.setPermission("aranarth.heads", true);
        perms.setPermission("aranarth.home", true);
        perms.setPermission("aranarth.homepad", true);
        perms.setPermission("aranarth.essences", true);
        perms.setPermission("aranarth.info", true);
        perms.setPermission("aranarth.claim", true);
        perms.setPermission("aranarth.colors", true);
        perms.setPermission("aranarth.kills", true);
        perms.setPermission("aranarth.lock", true);
        perms.setPermission("aranarth.mail", true);
        perms.setPermission("aranarth.message", true);
        perms.setPermission("aranarth.motd", true);
        perms.setPermission("aranarth.particles", true);
        perms.setPermission("aranarth.pay", true);
        perms.setPermission("aranarth.pettransfer", true);
        perms.setPermission("aranarth.ping", true);
        perms.setPermission("aranarth.potions", true);
        perms.setPermission("aranarth.prefix", true);
        perms.setPermission("aranarth.pronouns", true);
        perms.setPermission("aranarth.quests", true);
        perms.setPermission("aranarth.ranks", true);
        perms.setPermission("aranarth.rankup", true);
        perms.setPermission("aranarth.relic", true);
        perms.setPermission("aranarth.reply", true);
        perms.setPermission("aranarth.resource", true);
        perms.setPermission("aranarth.rules", true);
        perms.setPermission("aranarth.sethome", true);
        perms.setPermission("aranarth.ship.sail", true);
        perms.setPermission("aranarth.shop", true);
        perms.setPermission("aranarth.smp", true);
        perms.setPermission("aranarth.sounds", true);
        perms.setPermission("aranarth.spawn", true);
        perms.setPermission("aranarth.store", true);
        perms.setPermission("aranarth.streak", true);
        perms.setPermission("aranarth.survival", true);
        perms.setPermission("aranarth.toggle", true);
        perms.setPermission("aranarth.teleport", true);
        perms.setPermission("aranarth.topkills", true);
        perms.setPermission("aranarth.topdeaths", true);
        perms.setPermission("aranarth.tpaccept", true);
        perms.setPermission("aranarth.tpdeny", true);
        perms.setPermission("aranarth.trade", true);
        perms.setPermission("aranarth.trust", true);
        perms.setPermission("aranarth.unlock", true);
        perms.setPermission("aranarth.untrust", true);
        perms.setPermission("aranarth.voicechat", true);
        perms.setPermission("aranarth.vote", true);
        perms.setPermission("aranarth.votetop", true);
        perms.setPermission("aranarth.voteshop", true);
        perms.setPermission("aranarth.warp", true);
        perms.setPermission("aranarth.mctop", true);
        perms.setPermission("aranarth.mcmmo.enchanting", true);
        perms.setPermission("aranarth.map", true);
        perms.setPermission("aranarth.topguesses", true);
        perms.setPermission("aranarth.brewbook", true);
        perms.setPermission("aranarth.jobs", true);
        perms.setPermission("aranarth.marketvalue", true);
        perms.setPermission("aranarth.creative", true);
        perms.setPermission("aranarth.plot", true);
        perms.setPermission("aranarth.itemupgrade", true);

        // Disable aranarth functionality
        perms.setPermission("aranarth.ac", false);
        perms.setPermission("aranarth.seen", false);
        perms.setPermission("aranarth.back", false);
        perms.setPermission("aranarth.tphere", false);
        perms.setPermission("aranarth.nick", false);
        perms.setPermission("aranarth.nick.color", false);
        perms.setPermission("aranarth.nick.hex", false);
        perms.setPermission("aranarth.nick.gradient", false);
        perms.setPermission("aranarth.chat.color", false);
        perms.setPermission("aranarth.chat.hex", false);
        perms.setPermission("aranarth.toggle.msg", false);
        perms.setPermission("aranarth.toggle.chat", false);
        perms.setPermission("aranarth.toggle.tp", false);
        perms.setPermission("aranarth.hat", false);
        perms.setPermission("aranarth.trash", false);
        perms.setPermission("aranarth.blacklist", false);
        perms.setPermission("aranarth.randomizer", false);
        perms.setPermission("aranarth.tables", false);
        perms.setPermission("aranarth.itemname", false);
        perms.setPermission("aranarth.itemname.gradient", false);
        perms.setPermission("aranarth.compressor", false);
        perms.setPermission("aranarth.mute", false);
        perms.setPermission("aranarth.give", false);
        perms.setPermission("aranarth.whereis", false);
        perms.setPermission("aranarth.ban", false);
        perms.setPermission("aranarth.invsee", false);
        perms.setPermission("aranarth.unmute", false);
        perms.setPermission("aranarth.unban", false);
        perms.setPermission("aranarth.dominion.create", false);
        perms.setPermission("aranarth.give", false);
        perms.setPermission("aranarth.rankset", false);
        perms.setPermission("aranarth.warp.modify", false);
        perms.setPermission("aranarth.warn", false);
        perms.setPermission("aranarth.punishments", false);
        perms.setPermission("aranarth.council.user", false);
        perms.setPermission("aranarth.avatar.set", false);
        perms.setPermission("aranarth.broadcast", false);
        perms.setPermission("aranarth.shulker", false);
        perms.setPermission("aranarth.inventory", false);
        perms.setPermission("aranarth.invisible_item_frame", false);
        perms.setPermission("aranarth.boost.modify", false);
        perms.setPermission("aranarth.vote.test", false);
        perms.setPermission("aranarth.shop.modify", false);
        perms.setPermission("aranarth.time", false);
        perms.setPermission("aranarth.heads.player", false);
        perms.setPermission("aranarth.resetquests", false);
        perms.setPermission("aranarth.sudo", false);
        perms.setPermission("aranarth.ac.council", false);
        perms.setPermission("aranarth.ac.owner", false);
        perms.setPermission("aranarth.adminhome", false);
        perms.setPermission("aranarth.adminmode", false);
        perms.setPermission("aranarth.admintp", false);
        perms.setPermission("aranarth.admintp.free", false);
        perms.setPermission("aranarth.architect", false);
        perms.setPermission("aranarth.balance.others", false);
        perms.setPermission("aranarth.brewbook.unlock", false);
        perms.setPermission("aranarth.councilchat", false);
        perms.setPermission("aranarth.creative.expand", false);
        perms.setPermission("aranarth.dominion.admin", false);
        perms.setPermission("aranarth.element.cooldown", false);
        perms.setPermission("aranarth.enchant", false);
        perms.setPermission("aranarth.give.coupon", false);
        perms.setPermission("aranarth.interactivechat", false);
        perms.setPermission("aranarth.invswap", false);
        perms.setPermission("aranarth.jobs.admin", false);
        perms.setPermission("aranarth.relic.admin", false);
        perms.setPermission("aranarth.mount.harness", false);
        perms.setPermission("aranarth.og", false);
        perms.setPermission("aranarth.plot.spawn", false);
        perms.setPermission("aranarth.questnpc", false);
        perms.setPermission("aranarth.schemtransfer", false);
        perms.setPermission("aranarth.ship", false);
        perms.setPermission("aranarth.shop.biome", false);
        perms.setPermission("aranarth.trees.regen", false);
        perms.setPermission("aranarth.sit.toggle", false);
        perms.setPermission("aranarth.smpcreative", false);
        perms.setPermission("aranarth.speed", false);
        perms.setPermission("aranarth.spy", false);
        perms.setPermission("aranarth.toggle.bypass", false);
        perms.setPermission("aranarth.unscramble", false);
        perms.setPermission("aranarth.vanish", false);
        perms.setPermission("aranarth.vanish.see", false);
        perms.setPermission("aranarth.vpedit", false);
        perms.setPermission("aranarth.weather", false);
        perms.setPermission("aranarth.whisper", false);
        perms.setPermission("aranarth.worldevent", false);
        perms.setPermission("aranarth.trash", false);
        perms.setPermission("aranarth.enderchest", false);
        perms.setPermission("aranarth.chat.gradient", false);
        perms.setPermission("aranarth.chat.gradientbold", false);
        perms.setPermission("aranarth.gate", false);
        perms.setPermission("aranarth.mount", false);
        perms.setPermission("aranarth.sit", false);
        perms.setPermission("aranarth.sit.color", false);
        perms.setPermission("aranarth.whitefire", false);
        perms.setPermission("aranarth.prismaticfire", false);

        // Armor stand
        perms.setPermission("aranarth.armorstand.lock", false);
        perms.setPermission("aranarthcore.armorstand.nopose", false);
        perms.setPermission("aranarthcore.armorstand.solemn", false);
        perms.setPermission("aranarthcore.armorstand.athena", false);
        perms.setPermission("aranarthcore.armorstand.brandish", false);
        perms.setPermission("aranarthcore.armorstand.honor", false);
        perms.setPermission("aranarthcore.armorstand.entertainment", false);
        perms.setPermission("aranarthcore.armorstand.salute", false);
        perms.setPermission("aranarthcore.armorstand.heroic", false);
        perms.setPermission("aranarthcore.armorstand.riposte", false);
        perms.setPermission("aranarthcore.armorstand.zombie", false);
        perms.setPermission("aranarthcore.armorstand.cancan", false);
        perms.setPermission("aranarthcore.armorstand.cancanmirrored", false);
        perms.setPermission("aranarthcore.armorstand.engarde", false);
        perms.setPermission("aranarthcore.armorstand.attention", false);
        perms.setPermission("aranarthcore.armorstand.athenamirrored", false);
        perms.setPermission("aranarthcore.armorstand.brandishmirrored", false);
        perms.setPermission("aranarthcore.armorstand.engardemirrored", false);
        perms.setPermission("aranarthcore.armorstand.ripostemirrored", false);
    }

    /**
     * Restores the original element of the previous Avatar if they still have all the elements, i.e their
     * reign ended while they were moving between servers.
     *
     * @param player The player.
     */
    public static void restoreOldAvatarElement(Player player) {
        Avatar currentAvatar = AvatarUtils.getCurrentAvatar();
        Avatar previousAvatar = AvatarUtils.getPreviousAvatar();
        if (Objects.isNull(previousAvatar) || !previousAvatar.getUuid().equals(player.getUniqueId())
                || (Objects.nonNull(currentAvatar) && currentAvatar.getUuid().equals(player.getUniqueId()))) {
            return;
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
        if (Objects.nonNull(bendingPlayer) && bendingPlayer.getElements().size() > 1) {
            AvatarUtils.logWarning(AvatarUtils.describe(player.getUniqueId()) + " still has all elements after their reign, restoring their element");
            updateAvatarPermissions(player.getUniqueId(), true);
        }
    }

    /**
     * Updates the elements and sub-elements for either removing an avatar or for a new avatar.
     *
     * @param uuid The player's UUID.
     * @param isRemoval Whether the player's reign has ended.
     */
    public static void updateAvatarPermissions(UUID uuid, boolean isRemoval) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        // ProjectKorra's loader fails for them, their element is restored once they join instead
        if (!AvatarUtils.isLoadable(uuid)) {
            AvatarUtils.logWarning("Cannot update the elements of " + uuid + " as this server has no name for them, isRemoval=" + isRemoval);
            return;
        }
        // Read now as a new Avatar may be selected while the player's data is loading
        Avatar previousAvatar = isRemoval ? AvatarUtils.getPreviousAvatar() : null;
        CompletableFuture<OfflineBendingPlayer> future = BendingPlayer.getOrLoadOfflineAsync(player);
        boolean wasLoaded = future.isDone();
        AvatarUtils.logInfo("Updating elements of " + AvatarUtils.describe(uuid) + ", isRemoval=" + isRemoval + ", dataAlreadyLoaded=" + wasLoaded);
        future.thenAccept(bendingPlayer -> {
            if (Objects.isNull(bendingPlayer)) {
                AvatarUtils.logWarning("No bending data was loaded for " + AvatarUtils.describe(uuid) + ", isRemoval=" + isRemoval);
                return;
            }

            // Remove the old avatar's permissions
            if (isRemoval) {
                if (Objects.isNull(previousAvatar)) {
                    AvatarUtils.logWarning("Cannot restore the element of " + AvatarUtils.describe(uuid) + ", there is no previous Avatar");
                    return;
                }
                // Removes all elements and sub-elements
                bendingPlayer.getSubElements().clear();
                bendingPlayer.saveSubElements();
                bendingPlayer.getElements().clear();
                bendingPlayer.saveElements();

                // Adds back their original element
                char element = previousAvatar.getElement();
                Element elementToAdd = null;
                if (element == 'A') {
                    elementToAdd = Element.AIR;
                } else if (element == 'W') {
                    elementToAdd = Element.WATER;
                } else if (element == 'E') {
                    elementToAdd = Element.EARTH;
                } else if (element == 'F') {
                    elementToAdd = Element.FIRE;
                }
                bendingPlayer.addElement(elementToAdd);
                bendingPlayer.saveElements();
                AvatarUtils.logInfo("Restored element " + elementToAdd.getName() + " to " + AvatarUtils.describe(uuid));

                // Permissions will be reloaded once they join back if they are not online
                if (player.isOnline()) {
                    evaluatePlayerPermissions(player.getPlayer());
                }
            } else {
                // A new avatar
                if (!bendingPlayer.getElements().contains(Element.AIR)) {
                    bendingPlayer.addElement(Element.AIR);
                }
                if (!bendingPlayer.getElements().contains(Element.WATER)) {
                    bendingPlayer.addElement(Element.WATER);
                }
                if (!bendingPlayer.getElements().contains(Element.EARTH)) {
                    bendingPlayer.addElement(Element.EARTH);
                }
                if (!bendingPlayer.getElements().contains(Element.FIRE)) {
                    bendingPlayer.addElement(Element.FIRE);
                }

                for (Element.SubElement subElement : Element.SubElement.getSubElements()) {
                    // Skips bloodbending, flight, and blue fire as they follow their permission in updateSubElements()
                    if (subElement != Element.SubElement.BLOOD && subElement != Element.SubElement.FLIGHT
                            && subElement != Element.SubElement.BLUE_FIRE) {
                        if (!bendingPlayer.hasSubElement(subElement)) {
                            bendingPlayer.addSubElement(subElement);
                        }
                    }
                }
                bendingPlayer.saveSubElements();
                bendingPlayer.saveElements();
                AvatarUtils.logInfo("Granted all elements to " + AvatarUtils.describe(uuid) + ": " + AvatarUtils.elementNames(bendingPlayer.getElements()));

                // The player's data was still loading, so their sub-elements could not be updated with their permissions
                if (!wasLoaded && player.isOnline()) {
                    updateSubElements(player.getPlayer());
                }
            }
        }).exceptionally(ex -> {
            // Anything thrown above would otherwise disappear without a trace
            AvatarUtils.logError("FAILED to update the elements of " + uuid + ", isRemoval=" + isRemoval, ex);
            return null;
        });
    }

    /**
     * Adds the permissions of the current Avatar.
     *
     * @param perms The permissions the player will have access to.
     */
    private static void setAvatarPermissions(PermissionAttachment perms) {
        // Do not allow manual element changes for the avatar
        perms.setPermission("bending.command.choose", false);
        perms.setPermission("bending.command.rechoose", false);

        // Enable all sub-elements, with flight remaining locked to its rank
        perms.setPermission("bending.water.healing", true);
        perms.setPermission("bending.water.plantbending", true);
        perms.setPermission("bending.water.bloodbending", true);
        perms.setPermission("bending.fire.combustionbending", true);
        perms.setPermission("bending.fire.lightningbending", true);
        perms.setPermission("bending.earth.metalbending", true);
        perms.setPermission("bending.earth.lavabending", true);
        perms.setPermission("bending.earth.sandbending", true);
        perms.setPermission("bending.air.spiritual", true);
        perms.setPermission("bending.air.sound", true);

        // Enable all rank-gated abilities
        perms.setPermission("bending.ability.waterarms", true);
        perms.setPermission("bending.ability.firecomet", true);
        perms.setPermission("bending.ability.suffocate", true);
        // JedCore abilities
        perms.setPermission("bending.ability.SandBlast", true);
        perms.setPermission("bending.ability.AcrobatStance", true);
        perms.setPermission("bending.ability.WarriorStance", true);
        perms.setPermission("bending.ability.MetalShred", true);
        perms.setPermission("bending.ability.MagnetShield", true);
        perms.setPermission("bending.ability.MetalFragments", true);
        perms.setPermission("bending.ability.Meditate", true);
        perms.setPermission("bending.ability.LavaThrow", true);
        perms.setPermission("bending.ability.Discharge", true);
        perms.setPermission("bending.ability.Lightning", true);
        perms.setPermission("bending.ability.jolt", true);
        perms.setPermission("bending.ability.electricstrike", true);
        perms.setPermission("bending.ability.jetbolt", true);
        perms.setPermission("bending.ability.static", true);
        perms.setPermission("bending.ability.BloodPuppet", true);
        perms.setPermission("bending.ability.LavaDisc", true);
        perms.setPermission("bending.ability.MagmaBlast", true);
        perms.setPermission("bending.ability.LightningBurst", true);
        perms.setPermission("bending.ability.Bolt", true);
        perms.setPermission("bending.ability.Combustion", true);
        perms.setPermission("bending.ability.SwiftStream", true);
        // Aranarth abilities now rank-gated
        perms.setPermission("bending.ability.airsnipe", true);
        perms.setPermission("bending.ability.jetstream", true);
        perms.setPermission("bending.ability.aircrush", true);
        perms.setPermission("bending.ability.astralprojection", true);
        perms.setPermission("bending.ability.astralshot", true);
        perms.setPermission("bending.ability.vinewhip", true);
        perms.setPermission("bending.ability.sonicboom", true);
        perms.setPermission("bending.ability.cableslash", true);
        perms.setPermission("bending.ability.sandstorm", true);
        perms.setPermission("bending.ability.iceshards", true);
        perms.setPermission("bending.ability.barrage", true);
        perms.setPermission("bending.ability.angeredspirits", true);
        perms.setPermission("bending.ability.burial", true);
        perms.setPermission("bending.ability.deafeningscream", true);
        perms.setPermission("bending.ability.sonicpulse", true);
        perms.setPermission("bending.ability.spores", true);
        perms.setPermission("bending.ability.leafscythe", true);
        perms.setPermission("bending.ability.rootsnare", true);
        perms.setPermission("bending.ability.rootrush", true);
        perms.setPermission("bending.ability.rootride", true);
        perms.setPermission("bending.ability.leafage", true);
        perms.setPermission("bending.ability.petalrush", true);
        perms.setPermission("bending.ability.petalshots", true);
        perms.setPermission("bending.ability.sapstrike", true);
        perms.setPermission("bending.ability.petalstorm", true);
        perms.setPermission("bending.ability.energyburst", true);
        perms.setPermission("bending.ability.lightofraava", true);
        perms.setPermission("bending.ability.magmaglaives", true);
        perms.setPermission("bending.ability.moltenblast", true);
        perms.setPermission("bending.ability.eruption", true);
        perms.setPermission("bending.ability.magmawave", true);
        perms.setPermission("bending.ability.combustivestrike", true);
        perms.setPermission("bending.ability.metalshots", true);
        perms.setPermission("bending.ability.metalstrips", true);
        perms.setPermission("bending.ability.metalshred", true);
        perms.setPermission("bending.ability.metalblade", true);
        perms.setPermission("bending.ability.cablethrash", true);
        perms.setPermission("bending.ability.daggervolley", true);
        perms.setPermission("bending.ability.bloodfreeze", true);
        perms.setPermission("bending.ability.disalignment", true);
        perms.setPermission("bending.ability.liferip", true);

        // Adding avatar-exclusive permissions
        perms.setPermission("bending.avatar", true);
        perms.setPermission("bending.ability.avatarstate", true);
        perms.setPermission("bending.ability.elementsphere", true);
        perms.setPermission("bending.ability.spiritbeam", true);
        perms.setPermission("bending.ability.elementsphere.air", true);
        perms.setPermission("bending.ability.elementsphere.earth", true);
        perms.setPermission("bending.ability.elementsphere.fire", true);
        perms.setPermission("bending.ability.elementsphere.water", true);
        perms.setPermission("bending.ability.elementsphere.stream", true);
        perms.setPermission("bending.ability.pastlives", true);
        perms.setPermission("bending.ability.lightofraava", true);
    }

    /**
     * Adds the permissions for a player's additional perks.
     *
     * @param perms The permissions the player will have access to.
     * @param player The player.
     */
    private static void refreshPlayerPerks(PermissionAttachment perms, Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        HashMap<Perk, Integer> perks = aranarthPlayer.getPerks();

        if (Objects.isNull(perks)) {
            perks = new HashMap<>();
            aranarthPlayer.setPerks(perks);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            return;
        }

        for (Perk perk : Perk.values()) {
            if (Objects.isNull(perks.get(perk))) {
                perks.put(perk, 0);
            }
        }

        // Compressor
        if (perks.get(Perk.COMPRESSOR) == 1) {
            perms.setPermission("aranarth.compressor", true);
        }
        // Randomizer
        if (perks.get(Perk.RANDOMIZER) == 1) {
            perms.setPermission("aranarth.randomizer", true);
        }
        // Blacklist
        if (perks.get(Perk.BLACKLIST) == 1) {
            perms.setPermission("aranarth.blacklist", true);
        }
        // Tables
        if (perks.get(Perk.TABLES) == 1) {
            perms.setPermission("aranarth.tables", true);
        }
        // Itemname
        if (perks.get(Perk.ITEMNAME) == 1) {
            perms.setPermission("aranarth.itemname", true);
            perms.setPermission("aranarth.itemname.gradient", true);
        }
        // Chat
        if (perks.get(Perk.CHAT) == 1) {
            perms.setPermission("aranarth.chat.color", true);
            perms.setPermission("aranarth.chat.hex", true);
        }
        // Shulker
        if (perks.get(Perk.SHULKER) == 1) {
            perms.setPermission("aranarth.shulker", true);
        }
        // Inventory
        if (perks.get(Perk.INVENTORY) == 1) {
            perms.setPermission("aranarth.inventory", true);
        }
        // Homes
        if (perks.get(Perk.HOMES) != 0) {
            switch (perks.get(Perk.HOMES)) {
                case 6 -> perms.setPermission("aranarth.extrahomes.6", true);
                case 9 -> perms.setPermission("aranarth.extrahomes.9", true);
                case 12 -> perms.setPermission("aranarth.extrahomes.12", true);
                case 15 -> perms.setPermission("aranarth.extrahomes.15", true);
                default -> perms.setPermission("aranarth.extrahomes.3", true);
            }
        }
        // Item Frame
        if (perks.get(Perk.ITEMFRAME) == 1) {
            perms.setPermission("aranarth.invisible_item_frame", true);
        }
        // Blue Fire
        if (perks.get(Perk.BLUEFIRE) == 1) {
            if (aranarthPlayer.getFireType() != FireType.BLUE) {
                perms.setPermission("bending.fire.bluefirebending", false);
            } else {
                perms.setPermission("bending.fire.bluefirebending", true);
            }
        } else if (perks.get(Perk.BLUEFIRE) == 0) {
            perms.setPermission("bending.fire.bluefirebending", false);
        }
        // White Fire
        perms.setPermission("aranarth.whitefire", perks.get(Perk.WHITEFIRE) == 1);
        // Prismatic Fire
        perms.setPermission("aranarth.prismaticfire", perks.get(Perk.PRISMATICFIRE) == 1);
        // Nickname
        if (perks.getOrDefault(Perk.NICKNAME, 0) == 1) {
            perms.setPermission("aranarth.nick", true);
            perms.setPermission("aranarth.nick.color", true);
            perms.setPermission("aranarth.nick.hex", true);
            perms.setPermission("aranarth.nick.gradient", true);
        }
        // Invisible Armor
        if (perks.getOrDefault(Perk.INVISIBLEARMOR, 0) == 1) {
            perms.setPermission("aranarth.invisiblearmor", true);
        }

        // Reset fireType to DEFAULT if the player no longer has the perk for their active type.
        // This handles cases where a perk was revoked but the stored fireType wasn't cleared.
        FireType currentType = aranarthPlayer.getFireType();
        boolean typeStillValid = switch (currentType) {
            case DEFAULT -> true;
            case BLUE -> perks.get(Perk.BLUEFIRE) == 1;
            case WHITE -> perks.get(Perk.WHITEFIRE) == 1;
            case PRISMATIC -> perks.get(Perk.PRISMATICFIRE) == 1;
        };
        if (!typeStillValid) {
            aranarthPlayer.setFireType(FireType.DEFAULT);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            if (currentType == FireType.BLUE) {
                perms.setPermission("bending.fire.bluefirebending", false);
            }
        }
    }

    /**
     * Sets the permissions for all in-game ranks.
     *
     * @param perms The permissions the player will have access to.
     * @param rank The player's in-game rank.
     */
    private static void setRankPermissions(PermissionAttachment perms, int rank) {
        // Esquire
        if (rank >= 1) {
            perms.setPermission("bending.water.plantbending", true);
            perms.setPermission("bending.ability.vinewhip", true);            // plant
            perms.setPermission("bending.ability.leafscythe", true);          // plant
            perms.setPermission("bending.ability.rootsnare", true);           // plant
            perms.setPermission("bending.ability.rootrush", true); // plant
            perms.setPermission("bending.ability.rootride", true); // plant
            perms.setPermission("bending.ability.leafage", true); // plant
            perms.setPermission("bending.ability.petalshots", true);          // plant
            perms.setPermission("bending.ability.sapstrike", true);           // plant
            perms.setPermission("bending.earth.sandbending", true);
            perms.setPermission("bending.ability.SandBlast", true);          // JedCore sand
            perms.setPermission("aranarth.seen", true);
            perms.setPermission("aranarth.mount", true);
        } else {
            return;
        }

        // Knight
        if (rank >= 2) {
            perms.setPermission("bending.ability.airsnipe", true);              // air combo
            perms.setPermission("bending.water.healing", true);
            perms.setPermission("bending.ability.mendingwaters", true);         // healing
            perms.setPermission("bending.earth.metalbending", true);
            perms.setPermission("bending.ability.MetalShred", true);          // JedCore metal
            perms.setPermission("bending.ability.MagnetShield", true);        // JedCore metal
            perms.setPermission("bending.ability.AcrobatStance", true);       // chi
            perms.setPermission("bending.ability.WarriorStance", true);       // chi
            perms.setPermission("aranarth.back", true);
            perms.setPermission("aranarth.trash", true);
        } else {
            return;
        }

        // Baron
        if (rank >= 3) {
            perms.setPermission("bending.air.spiritual", true);
            perms.setPermission("bending.ability.waterarms", true);
            perms.setPermission("bending.ability.Meditate", true);            // JedCore spiritual
            perms.setPermission("bending.ability.spores", true);              // plant
            perms.setPermission("bending.ability.petalrush", true);           // plant
            perms.setPermission("bending.ability.sandstorm", true);           // sand
            perms.setPermission("bending.ability.burial", true);              // sand
            perms.setPermission("bending.ability.cablethrash", true);         // metal
            perms.setPermission("bending.ability.cableslash", true);          // metal combo
            perms.setPermission("bending.ability.metalblade", true);          // metal
            perms.setPermission("bending.ability.MetalFragments", true);      // JedCore metal
            perms.setPermission("aranarth.dominion.create", true);
            perms.setPermission("aranarth.tphere", true);
            perms.setPermission("bending.command.preset.create.8", true);
            perms.setPermission("aranarthcore.armorstand.nopose", true);
        } else {
            return;
        }

        // Count
        if (rank >= 4) {
            perms.setPermission("bending.ability.healinghelix", true);        // healing
            perms.setPermission("bending.ability.angeredspirits", true);      // spiritual
            perms.setPermission("bending.ability.jetstream", true);           // air combo
            perms.setPermission("bending.ability.iceshards", true);           // ice
            perms.setPermission("bending.ability.daggervolley", true);        // chi
            perms.setPermission("bending.ability.metalshots", true);          // metal
            perms.setPermission("bending.ability.metalstrips", true);         // metal
            perms.setPermission("bending.ability.metalshred", true);          // metal
            perms.setPermission("bending.command.preset.create.10", true);
            perms.setPermission("aranarthcore.armorstand.solemn", true);
        } else {
            return;
        }

        // Duke
        if (rank >= 5) {
            perms.setPermission("bending.air.sound", true);
            perms.setPermission("bending.earth.lavabending", true);
            perms.setPermission("bending.ability.suffocate", true);
            perms.setPermission("bending.ability.aircrush", true);            // air combo
            perms.setPermission("bending.ability.astralprojection", true);    // spiritual
            perms.setPermission("bending.ability.astralshot", true);          // spiritual combo
            perms.setPermission("bending.ability.petalstorm", true);          // plant combo
            perms.setPermission("bending.ability.waterring", true);           // ice combo
            perms.setPermission("bending.ability.sandring", true);            // sand combo
            perms.setPermission("bending.ability.LavaThrow", true);           // JedCore lava
            perms.setPermission("aranarth.nick", true);
            perms.setPermission("bending.command.preset.create.12", true);
            perms.setPermission("aranarthcore.armorstand.attention", true);
        } else {
            return;
        }

        // Prince
        if (rank >= 6) {
            perms.setPermission("bending.fire.lightningbending", true);
            perms.setPermission("bending.water.bloodbending", true);
            perms.setPermission("bending.ability.corruptinghelix", true);     // healing
            perms.setPermission("bending.ability.Discharge", true);           // lightning
            perms.setPermission("bending.ability.Lightning", true);           // lightning
            perms.setPermission("bending.ability.jolt", true);                // lightning
            perms.setPermission("bending.ability.static", true);              // lightning
            perms.setPermission("bending.ability.BloodPuppet", true);         // JedCore blood
            perms.setPermission("bending.ability.energyburst", true);         // spiritual
            perms.setPermission("bending.ability.sonicpulse", true);          // sound
            perms.setPermission("bending.ability.LavaDisc", true);            // JedCore lava
            perms.setPermission("bending.ability.MagmaBlast", true);          // JedCore lava combo
            perms.setPermission("aranarth.toggle.msg", true);
            perms.setPermission("aranarth.toggle.tp", true);
            perms.setPermission("bending.command.preset.create.15", true);
            perms.setPermission("aranarthcore.armorstand.riposte", true);
            perms.setPermission("aranarthcore.armorstand.ripostemirrored", true);
            perms.setPermission("aranarth.gate", true);
        } else {
            return;
        }

        // King
        if (rank >= 7) {
            perms.setPermission("bending.fire.combustionbending", true);
            perms.setPermission("bending.ability.LightningBurst", true);      // JedCore lightning
            perms.setPermission("bending.ability.Bolt", true);                // lightning
            perms.setPermission("bending.ability.electricstrike", true);      // lightning
            perms.setPermission("bending.ability.jetbolt", true);            // lightning combo
            perms.setPermission("bending.ability.bloodfreeze", true);         // blood
            perms.setPermission("bending.ability.sonicboom", true);           // sound
            perms.setPermission("bending.ability.deafeningscream", true);     // sound
            perms.setPermission("bending.ability.LavaFlux", true);            // JedCore lava
            perms.setPermission("bending.ability.magmawave", true);           // lava
            perms.setPermission("bending.ability.magmaglaives", true);        // lava
            perms.setPermission("bending.ability.moltenblast", true);         // lava combo
            perms.setPermission("bending.ability.firecomet", true);
            perms.setPermission("aranarth.toggle.chat", true);
            perms.setPermission("aranarth.nick.color", true);
            perms.setPermission("bending.command.preset.create.20", true);
        } else {
            return;
        }

        // Emperor
        if (rank >= 8) {
            perms.setPermission("bending.air.flight", true);
            perms.setPermission("bending.ability.liferip", true);             // blood
            perms.setPermission("bending.ability.disalignment", true);        // blood
            perms.setPermission("bending.ability.eruption", true);            // lava
            perms.setPermission("bending.ability.Fissure", true);             // JedCore lava
            perms.setPermission("bending.ability.Combustion", true);          // JedCore combustion
            perms.setPermission("bending.ability.combustivestrike", true);    // combustion
            perms.setPermission("bending.ability.barrage", true);             // combustion
            perms.setPermission("bending.ability.SwiftStream", true);         // JedCore flight combo
            perms.setPermission("bending.command.preset.create.25", true);
        } else {
            return;
        }
    }

    /**
     * Re-evaluates the player's temporary saint status.
     *
     * @param player The player.
     * @return True if the player's Saint rank expired, meaning their permissions must be re-evaluated.
     */
    public static boolean reEvaluateMonthlySaints(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (aranarthPlayer.getSaintExpireDate() != 0) {
            Instant now = Instant.now();
            if (now.isAfter(Instant.ofEpochMilli(aranarthPlayer.getSaintExpireDate()))) {
                aranarthPlayer.setSaintExpireDate(0);
                aranarthPlayer.setSaintRank(aranarthPlayer.getPermanentSaintRank());
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "rank.saint_expired")));
                return true;
            }
        }
        return false;
    }

    /**
     * Sets the permissions for the Saint donor ranks.
     *
     * @param perms The permissions the player will have access to.
     * @param saintRank The player's Saint rank.
     */
    private static void setSaintPermissions(PermissionAttachment perms, int saintRank) {
        if (saintRank == 0) {
            return;
        }

        if (saintRank >= 1) {
            perms.setPermission("aranarth.armorstand.lock", true);
            perms.setPermission("aranarth.sit", true);
            perms.setPermission("aranarth.chat.color", true);
            perms.setPermission("aranarth.hat", true);
            perms.setPermission("aranarth.trash", true);
            perms.setPermission("aranarth.back", true);
            perms.setPermission("aranarth.nick", true);
            perms.setPermission("aranarth.nick.color", true);
            perms.setPermission("aranarth.blacklist", true);
            perms.setPermission("aranarth.tables", true);
            perms.setPermission("aranarth.trash", true);
            perms.setPermission("aranarth.element.cooldown", true);
            perms.setPermission("aranarth.mount.harness", true);
            perms.setPermission("aranarth.shop.biome", true);
            perms.setPermission("aranarth.sit.toggle", true);
            perms.setPermission("aranarthcore.armorstand.athena", true);
            perms.setPermission("aranarthcore.armorstand.athenamirrored", true);
            perms.setPermission("aranarthcore.armorstand.brandish", true);
            perms.setPermission("aranarthcore.armorstand.brandishmirrored", true);
            perms.setPermission("aranarthcore.armorstand.honor", true);
            perms.setPermission("aranarthcore.armorstand.entertainment", true);
        } else {
            return;
        }

        if (saintRank >= 2) {
            perms.setPermission("aranarth.enderchest", true);
            perms.setPermission("aranarth.sit.color", true);
            perms.setPermission("aranarth.itemname", true);
            perms.setPermission("aranarth.chat.hex", true);
            perms.setPermission("aranarth.nick.hex", true);
            perms.setPermission("aranarth.shulker", true);
            perms.setPermission("aranarth.chat.gradient", true);
            perms.setPermission("aranarthcore.armorstand.salute", true);
            perms.setPermission("aranarthcore.armorstand.zombie", true);
            perms.setPermission("aranarth.gate", true);
            perms.setPermission("aranarth.interactivechat", true);
            perms.setPermission("aranarth.invisiblearmor", true);
        } else {
            return;
        }

        if (saintRank >= 3) {
            perms.setPermission("aranarth.nick.gradient", true);
            perms.setPermission("aranarth.itemname.gradient", true);
            perms.setPermission("aranarth.compressor", true);
            perms.setPermission("aranarth.randomizer", true);
            perms.setPermission("aranarth.inventory", true);
            perms.setPermission("aranarth.chat.gradientbold", true);
            perms.setPermission("aranarthcore.armorstand.heroic", true);
            perms.setPermission("aranarthcore.armorstand.cancan", true);
            perms.setPermission("aranarthcore.armorstand.cancanmirrored", true);
            perms.setPermission("aranarthcore.armorstand.engarde", true);
            perms.setPermission("aranarthcore.armorstand.engardemirrored", true);
        } else {
            return;
        }
    }

    /**
     * The WorldEdit nodes for saving, loading, listing and deleting schematics, without sharing them online.
     */
    private static final List<String> SCHEMATIC_NODES = List.of(
            "worldedit.schematic.save", "worldedit.schematic.load", "worldedit.schematic.list",
            "worldedit.schematic.delete", "worldedit.schematic.formats",
            "worldedit.clipboard.save", "worldedit.clipboard.load");

    /**
     * Sets the WorldEdit permissions for the player's current world.
     *
     * @param player The player.
     * @param perms The permissions the player will have access to.
     * @param aranarthPlayer The player's AranarthPlayer.
     */
    private static void setCreativeWorldEditPermissions(Player player, PermissionAttachment perms, AranarthPlayer aranarthPlayer) {
        String worldName = player.getWorld().getName();
        // Architects and Council both use /architect, and isInArchitectMode() already requires one of those ranks
        boolean isArchitectEditing = aranarthPlayer.isInArchitectMode();
        boolean isOriginalPlayer = AranarthUtils.isOriginalPlayer(player.getUniqueId());
        if (PlotUtils.isSmpCreativeWorld(worldName)) {
            perms.setPermission("worldedit.*", true);
            if (aranarthPlayer.getCouncilRank() == 0 && !isArchitectEditing) {
                // Nothing that reaches another world, the server's files, or other players' mobs
                for (String node : List.of("worldedit.world", "worldedit.regen", "worldedit.butcher", "worldedit.remove",
                        "worldedit.calc", "worldedit.generation.shape", "worldedit.generation.shape.biome",
                        "worldedit.scripting.execute", "worldedit.scripting.execute.last", "worldedit.snapshots.restore",
                        "worldedit.snapshots.list", "worldedit.schematic.share", "worldedit.clipboard.share")) {
                    perms.setPermission(node, false);
                }
                // OG players can save and load schematics so they can be sent between servers with /ac schemtransfer
                if (!isOriginalPlayer) {
                    for (String node : SCHEMATIC_NODES) {
                        perms.setPermission(node, false);
                    }
                    perms.setPermission("worldedit.schematic.*", false);
                }
            }
            return;
        }
        if (!PlotUtils.isPlotWorld(worldName)) {
            if (isArchitectEditing) {
                perms.setPermission("worldedit.*", true);
            }
            return;
        }

        if (aranarthPlayer.getCouncilRank() > 0 || isArchitectEditing) {
            perms.setPermission("worldedit.*", true);
            return;
        }

        // Negate everything first so that only the permissions below are granted
        perms.setPermission("worldedit.*", false);

        // OG players can create and paste schematics in their plots, which the plot mask keeps them inside of
        if (isOriginalPlayer) {
            for (String node : SCHEMATIC_NODES) {
                perms.setPermission(node, true);
            }
            for (String node : List.of("worldedit.wand", "worldedit.wand.toggle", "worldedit.selection.pos",
                    "worldedit.selection.hpos", "worldedit.clipboard.copy", "worldedit.clipboard.paste",
                    "worldedit.clipboard.rotate", "worldedit.clipboard.flip", "worldedit.clipboard.clear",
                    "worldedit.history.undo", "worldedit.history.redo")) {
                perms.setPermission(node, true);
            }
        }

        int tier = aranarthPlayer.getSaintRank();
        if (tier == 0) {
            return;
        }

        // Saint I - selection and basic edits
        for (String node : List.of(
                "worldedit.wand", "worldedit.wand.toggle", "worldedit.selection.pos", "worldedit.selection.hpos",
                "worldedit.selection.expand", "worldedit.selection.contract", "worldedit.selection.shift",
                "worldedit.selection.size", "worldedit.analysis.sel", "worldedit.analysis.count", "worldedit.analysis.distr",
                "worldedit.region.set", "worldedit.region.replace", "worldedit.region.walls", "worldedit.region.faces",
                "worldedit.history.undo", "worldedit.history.redo",
                "worldedit.clipboard.copy", "worldedit.clipboard.cut", "worldedit.clipboard.paste",
                "worldedit.clipboard.rotate", "worldedit.clipboard.flip", "worldedit.clipboard.clear")) {
            perms.setPermission(node, true);
        }
        if (tier < 2) {
            return;
        }

        // Saint II - shapes and region operations
        for (String node : List.of(
                "worldedit.region.stack", "worldedit.region.move", "worldedit.region.overlay",
                "worldedit.region.naturalize", "worldedit.region.smooth", "worldedit.region.center",
                "worldedit.region.line", "worldedit.region.curve", "worldedit.region.hollow",
                "worldedit.generation.sphere", "worldedit.generation.cylinder", "worldedit.generation.pyramid")) {
            perms.setPermission(node, true);
        }
        if (tier < 3) {
            return;
        }

        // Saint III - brushes and masks
        for (String node : List.of(
                "worldedit.brush.sphere", "worldedit.brush.cylinder", "worldedit.brush.smooth",
                "worldedit.brush.clipboard", "worldedit.brush.gravity",
                "worldedit.brush.options.mask", "worldedit.brush.options.material",
                "worldedit.brush.options.size", "worldedit.brush.options.range",
                "worldedit.global-mask", "worldedit.replacenear",
                "worldedit.region.forest", "worldedit.region.flora", "worldedit.generation.forest")) {
            perms.setPermission(node, true);
        }
    }

    /**
     * Sets the permissions for the Council staff ranks.
     *
     * @param perms The permissions the player will have access to.
     * @param councilRank The player's Council rank.
     */
    private static void setCouncilPermissions(PermissionAttachment perms, int councilRank) {
        if (councilRank == 0) {
            return;
        }

        if (councilRank >= 1) {
            perms.setPermission("aranarth.ac", true);
            perms.setPermission("aranarth.creative", true);
            perms.setPermission("aranarth.mute", true);
            perms.setPermission("aranarth.warn", true);
            perms.setPermission("aranarth.punishments", true);
            perms.setPermission("aranarth.council.user", true);
            perms.setPermission("aranarth.nick", true);
            perms.setPermission("aranarth.nick.color", true);
            perms.setPermission("aranarth.nick.hex", true);
            perms.setPermission("aranarth.nick.gradient", true);
            perms.setPermission("aranarth.ac.council", true);
            perms.setPermission("aranarth.architect", true);
            perms.setPermission("aranarth.councilchat", true);
            perms.setPermission("aranarth.interactivechat", true);
            perms.setPermission("aranarth.smpcreative", true);
            perms.setPermission("aranarth.schemtransfer", true);
            perms.setPermission("aranarth.speed", true);
            perms.setPermission("aranarth.toggle.bypass", true);
            setSaintPermissions(perms, 1);
        } else {
            return;
        }

        if (councilRank >= 2) {
            perms.setPermission("aranarth.ban", true);
            perms.setPermission("aranarth.give", true);
            perms.setPermission("aranarth.invsee", true);
            perms.setPermission("aranarth.unmute", true);
            perms.setPermission("aranarth.whereis", true);
            perms.setPermission("aranarth.broadcast", true);
            perms.setPermission("aranarth.time", true);
            perms.setPermission("aranarth.heads.player", true);
            perms.setPermission("aranarth.resetquests", true);
            perms.setPermission("minecraft.command.gamemode", true);
            perms.setPermission("aranarth.admintp", true);
            perms.setPermission("aranarth.give.coupon", true);
            setSaintPermissions(perms, 2);
        } else {
            return;
        }

        if (councilRank >= 3) {
            perms.setPermission("aranarth.unban", true);
            perms.setPermission("aranarth.give", true);
            perms.setPermission("aranarth.rankset", true);
            perms.setPermission("aranarth.warp.modify", true);
            perms.setPermission("aranarth.avatar.set", true);
            perms.setPermission("aranarth.boosts.modify", true);
            perms.setPermission("aranarth.vote.test", true);
            perms.setPermission("aranarth.sudo", true);
            perms.setPermission("aranarth.shop.modify", true);
            perms.setPermission("worldedit.*", true);
            perms.setPermission("aranarth.ac.owner", true);
            perms.setPermission("aranarth.adminhome", true);
            perms.setPermission("aranarth.adminmode", true);
            perms.setPermission("aranarth.admintp.free", true);
            perms.setPermission("aranarth.balance.others", true);
            perms.setPermission("aranarth.brewbook.unlock", true);
            perms.setPermission("aranarth.creative.expand", true);
            perms.setPermission("aranarth.dominion.admin", true);
            perms.setPermission("aranarth.enchant", true);
            perms.setPermission("aranarth.invswap", true);
            perms.setPermission("aranarth.jobs.admin", true);
            perms.setPermission("aranarth.relic.admin", true);
            perms.setPermission("aranarth.og", true);
            perms.setPermission("aranarth.plot.spawn", true);
            perms.setPermission("aranarth.questnpc", true);
            perms.setPermission("aranarth.ship", true);
            perms.setPermission("aranarth.trees.regen", true);
            perms.setPermission("aranarth.spy", true);
            perms.setPermission("aranarth.unscramble", true);
            perms.setPermission("aranarth.vanish", true);
            perms.setPermission("aranarth.vanish.see", true);
            perms.setPermission("aranarth.vpedit", true);
            perms.setPermission("aranarth.weather", true);
            perms.setPermission("aranarth.whisper", true);
            perms.setPermission("aranarth.worldevent", true);
            setSaintPermissions(perms, 3);
            setArchitectPermissions(perms, 1);
        } else {
            return;
        }
    }

    /**
     * Sets the permissions for server operators.
     * Grants every Saint, Council, Architect, and perk permission, but leaves in-game rank permissions untouched.
     *
     * @param perms The permissions the player will have access to.
     */
    private static void setOperatorPermissions(PermissionAttachment perms) {
        setSaintPermissions(perms, 3);
        setCouncilPermissions(perms, 3);
        setArchitectPermissions(perms, 1);

        // Perks
        perms.setPermission("aranarth.compressor", true);
        perms.setPermission("aranarth.randomizer", true);
        perms.setPermission("aranarth.blacklist", true);
        perms.setPermission("aranarth.tables", true);
        perms.setPermission("aranarth.itemname", true);
        perms.setPermission("aranarth.itemname.gradient", true);
        perms.setPermission("aranarth.chat.color", true);
        perms.setPermission("aranarth.chat.hex", true);
        perms.setPermission("aranarth.shulker", true);
        perms.setPermission("aranarth.inventory", true);
        perms.setPermission("aranarth.invisible_item_frame", true);
        perms.setPermission("aranarth.whitefire", true);
        perms.setPermission("aranarth.prismaticfire", true);
        perms.setPermission("aranarth.nick", true);
        perms.setPermission("aranarth.nick.color", true);
        perms.setPermission("aranarth.nick.hex", true);
        perms.setPermission("aranarth.nick.gradient", true);
        perms.setPermission("aranarth.invisiblearmor", true);

        // Remaining staff and special permissions
        perms.setPermission("aranarth.boost.modify", true);
        perms.setPermission("aranarth.heads.admin", true);
        perms.setPermission("aranarth.perk.modify", true);
        perms.setPermission("aranarth.smpmap", true);
    }

    /**
     * Sets the permissions for the Architect staff ranks.
     *
     * @param perms The permissions the player will have access to.
     * @param architectRank The player's Architect rank.
     */
    private static void setArchitectPermissions(PermissionAttachment perms, int architectRank) {
        if (architectRank == 0) {
            return;
        }

        if (architectRank == 1) {
            perms.setPermission("aranarth.architect", true);
            perms.setPermission("aranarth.councilchat", true);
            perms.setPermission("aranarth.smpcreative", true);
            perms.setPermission("aranarth.speed", true);
            perms.setPermission("aranarth.ac", true);
            perms.setPermission("aranarth.creative", true);
            perms.setPermission("aranarth.heads.player", true);
            perms.setPermission("aranarth.gate", true);
            perms.setPermission("aranarth.nick", true);
        }
    }
}
