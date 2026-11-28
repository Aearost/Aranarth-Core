package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.Outpost;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.OutpostUtils;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Objects;

/**
 * Handles Dominion enter and exit messages, as well as auto-claim functionality.
 */
public class DominionChunkChange {

    public void execute(PlayerMoveEvent e) {
        if (Objects.isNull(e.getTo())) {
            return;
        }

        String toWorldName = e.getTo().getWorld().getName();
        if (!toWorldName.startsWith("world") && !toWorldName.startsWith("smp")) {
            return;
        }

        Chunk from = e.getFrom().getChunk();
        Chunk to = e.getTo().getChunk();

        if (from.getX() == to.getX() && from.getZ() == to.getZ()
                && from.getWorld().getName().equals(to.getWorld().getName())) {
            return;
        }

        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        // Resolve ownership of both chunks
        Dominion dominionFrom = DominionUtils.getDominionOfChunk(from);
        Outpost outpostFrom = (Objects.isNull(dominionFrom)) ? OutpostUtils.getOutpostOfChunk(from) : null;
        Dominion outpostDominionFrom = (Objects.nonNull(outpostFrom)) ? DominionUtils.getDominionById(outpostFrom.getDominionId()) : null;

        Dominion dominionTo = DominionUtils.getDominionOfChunk(to);
        Outpost outpostTo = (Objects.isNull(dominionTo)) ? OutpostUtils.getOutpostOfChunk(to) : null;
        Dominion outpostDominionTo = (Objects.nonNull(outpostTo)) ? DominionUtils.getDominionById(outpostTo.getDominionId()) : null;

        Dominion effectiveFrom = (Objects.nonNull(dominionFrom)) ? dominionFrom : outpostDominionFrom;
        Dominion effectiveTo = (Objects.nonNull(dominionTo)) ? dominionTo : outpostDominionTo;

        // Action bar for region entry/exit (must run before same-dominion early returns)
        String fromChunkKey = from.getWorld().getName() + ":" + from.getX() + ":" + from.getZ();
        String toChunkKey = to.getWorld().getName() + ":" + to.getX() + ":" + to.getZ();

        // Region auto-claim - adds chunks of the player's own Dominion that are not yet in a region
        String autoClaimRegion = aranarthPlayer.getAutoClaimRegion();
        if (Objects.nonNull(autoClaimRegion) && Objects.nonNull(dominionTo) && !dominionTo.getRegionChunkNames().containsKey(toChunkKey)) {
            Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
            if (Objects.nonNull(playerDominion) && playerDominion.isSameDominion(dominionTo)) {
                if (!dominionTo.getRegionMembers().containsKey(autoClaimRegion)) {
                    aranarthPlayer.setAutoClaimRegion(null);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.autoclaim_region_stopped", "region", autoClaimRegion)));
                } else if (!DominionUtils.hasPermission(player, dominionTo, DominionPermission.MANAGE_REGIONS)) {
                    aranarthPlayer.setAutoClaimRegion(null);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.no_permission_regions")));
                } else {
                    dominionTo.getRegionChunkNames().put(toChunkKey, autoClaimRegion);
                    DominionUtils.updateDominion(dominionTo);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.region_chunk_added", "region", autoClaimRegion)));
                }
            }
        }

        String fromRegionName = (Objects.nonNull(dominionFrom)) ? dominionFrom.getRegionChunkNames().get(fromChunkKey) : null;
        String toRegionName = (Objects.nonNull(dominionTo)) ? dominionTo.getRegionChunkNames().get(toChunkKey) : null;

        // Entering a region shows its name, and leaving one for the rest of the same Dominion shows the Dominion's name
        if (Objects.nonNull(toRegionName) && !toRegionName.equals(fromRegionName)) {
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(Lang.getFor(player, "dominion.region_name", "name", toRegionName)));
        } else if (Objects.nonNull(fromRegionName) && Objects.isNull(toRegionName) && Objects.nonNull(dominionTo) && dominionTo.isSameDominion(dominionFrom)) {
            player.sendActionBar(
                    LegacyComponentSerializer.legacySection().deserialize(Lang.getFor(player, "dominion.region_name", "name", dominionTo.getName())));
        }

        // Determine if moving within the same territory
        if (Objects.nonNull(effectiveFrom) && Objects.nonNull(effectiveTo) && effectiveFrom.isSameDominion(effectiveTo)) {
            if (Objects.isNull(dominionFrom) && Objects.isNull(dominionTo) && Objects.nonNull(outpostFrom) && Objects.nonNull(outpostTo)
                    && outpostFrom.getId().equals(outpostTo.getId())) {
                return; // Same outpost
            }
            if (Objects.nonNull(dominionFrom) && Objects.nonNull(dominionTo)) {
                return; // Same main dominion
            }
            // Show messages
        }

        boolean sameDominionTransition = Objects.nonNull(effectiveFrom) && Objects.nonNull(effectiveTo)
                && effectiveFrom.isSameDominion(effectiveTo);

        // Exit message
        if (Objects.nonNull(effectiveFrom) && !sameDominionTransition) {
            if (Objects.isNull(effectiveTo) && aranarthPlayer.isAutoClaimEnabled()) {
                String result = DominionUtils.claimChunk(player, to);
                player.sendMessage(ChatUtils.chatMessage(result));
                return;
            }
            if (!aranarthPlayer.isTogglingChangeClaim()) {
                if (Objects.nonNull(dominionFrom)) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.exited", "name", dominionFrom.getName())));
                } else if (Objects.nonNull(outpostFrom) && Objects.nonNull(outpostDominionFrom)) {
                    player.sendMessage(ChatUtils.chatMessage(
                            Lang.getFor(player, "dominion.exited_outpost", "outpost", outpostFrom.getName(), "name", outpostDominionFrom.getName())));
                }
            }
        }

        // Enter message
        if (Objects.nonNull(effectiveTo) && !aranarthPlayer.isTogglingChangeClaim()) {
            if (Objects.nonNull(dominionTo)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.entered", "name", dominionTo.getName())));
            } else if (Objects.nonNull(outpostTo) && Objects.nonNull(outpostDominionTo)) {
                player.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(player, "dominion.entered_outpost", "outpost", outpostTo.getName(), "name", outpostDominionTo.getName())));
            }
        }
    }
}
