package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.gui.GuiTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Objects;

/**
 * If the player steps on a pressure plate that is a home pad, prompt them with
 * the GUI to allow them to accept or decline.
 */
public class HomepadStep {

    public void execute(PlayerMoveEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (SmpVisitorUtils.isVisitor(e.getPlayer())) {
            return;
        }

        Player player = e.getPlayer();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        boolean isStandingOnHomePad = aranarthPlayer.isStandingOnHomePad();

        // When they step on the homepad
        if (e.getTo().getBlock().getType() == Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
            // If they are not on one of the pressure plates
            if (!isStandingOnHomePad) {
                // If the current location is a home pad
                if (Objects.nonNull(AranarthUtils.getHomepad(e.getTo()))) {
                    if (!AranarthUtils.getHomepad(e.getTo()).getName().equals("NEW")) {
                        aranarthPlayer.setStandingOnHomePad(true);
                        aranarthPlayer.setCurrentGuiPageNum(0);
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        GuiTeleport gui = new GuiTeleport(player);
                        gui.openGui();
                    }
                }
            }
        } else if (e.getTo().getBlock().getType() != Material.HEAVY_WEIGHTED_PRESSURE_PLATE) {
            // When they step off the homepad
            if (isStandingOnHomePad) {
                if (Objects.nonNull(AranarthUtils.getHomepad(e.getFrom()))) {
                    aranarthPlayer.setStandingOnHomePad(false);
                    aranarthPlayer.setCurrentGuiPageNum(0);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                }
            }
        }
    }
}
