package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.utils.AfkUtils;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Objects;

/**
 * Handles canceling a player's AFK status, or resetting their AFK timer, if they press a movement key or look around.
 */
public class AfkCancelByMove {

    public void execute(PlayerMoveEvent e) {
        Location from = e.getFrom();
        Location to = e.getTo();
        if (Objects.isNull(to)) {
            return;
        }
        boolean hasTurned = from.getYaw() != to.getYaw() || from.getPitch() != to.getPitch();
        // Toggle sneak and toggle sprint can stay on while AFK, so only their key presses count, through PlayerInputEvent
        Input input = e.getPlayer().getCurrentInput();
        boolean isPressingMovement = input.isForward() || input.isBackward() || input.isLeft() || input.isRight()
                || input.isJump();
        if (!hasTurned && !isPressingMovement) {
            return;
        }
        AfkUtils.registerActivity(e.getPlayer());
    }
}
