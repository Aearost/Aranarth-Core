package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.objects.AranarthPlayer;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.Objects;
import java.util.function.ToIntFunction;

/**
 * Plays sounds to players at the volume that they picked in {@code /sounds}.
 */
public class SoundUtils {

    /** Blocks from which a sound can be heard, which is further for one that is louder than normal. */
    private static final double HEARING_RANGE = 16;

    /**
     * Provides how loud a player wants to hear a kind of sound.
     *
     * @param listener The player hearing the sound.
     * @param setting The volume setting the sound belongs to.
     * @return The share of the full volume to play the sound at, where 0 is muted.
     */
    public static float getVolumeShare(Player listener, ToIntFunction<AranarthPlayer> setting) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(listener.getUniqueId());
        return Objects.isNull(aranarthPlayer) ? 1F : setting.applyAsInt(aranarthPlayer) / 100F;
    }

    /**
     * Plays a sound to a single player at their own volume.
     *
     * @param listener The player hearing the sound.
     * @param at Where the sound plays.
     * @param sound The sound.
     * @param volume The volume before the player's own setting.
     * @param pitch The pitch.
     * @param setting The volume setting the sound belongs to.
     */
    public static void playScaledSound(Player listener, Location at, Sound sound, float volume, float pitch, ToIntFunction<AranarthPlayer> setting) {
        float share = getVolumeShare(listener, setting);
        if (share > 0) {
            listener.playSound(at, sound, volume * share, pitch);
        }
    }

    /**
     * Plays a sound to every player in earshot, each at their own volume.
     *
     * @param at Where the sound plays.
     * @param sound The sound.
     * @param volume The volume before the players' own setting.
     * @param pitch The pitch.
     * @param setting The volume setting the sound belongs to.
     */
    public static void playNearbySound(Location at, Sound sound, float volume, float pitch, ToIntFunction<AranarthPlayer> setting) {
        double range = getHearingRange(volume);
        for (Player listener : at.getWorld().getPlayers()) {
            if (listener.getLocation().distanceSquared(at) <= range * range) {
                playScaledSound(listener, at, sound, volume, pitch, setting);
            }
        }
    }

    /**
     * Provides how far away a sound can be heard.
     *
     * @param volume The volume of the sound.
     * @return The distance in blocks.
     */
    public static double getHearingRange(float volume) {
        return HEARING_RANGE * Math.max(1, volume);
    }
}
