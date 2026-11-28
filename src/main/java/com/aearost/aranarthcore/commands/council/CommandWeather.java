package com.aearost.aranarthcore.commands.council;

import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.enums.Weather;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Random;

/**
 * Updates the weather across all survival worlds.
 */
public class CommandWeather {

    /**
     * @param sender The user that entered the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    public static boolean onCommand(CommandSender sender, String[] args) {
        if (sender instanceof Player player) {
            if (!player.hasPermission("aranarth.weather")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                return true;
            }
        }

        if (args.length >= 2) {
            Month month = AranarthUtils.getMonth();
            List<World> syncWorlds = AranarthUtils.getSyncWorlds();
            Random random = new Random();

            if (args[1].equalsIgnoreCase("CLEAR")) {
                int delay = computeClearDelay(month, random);

                // Set duration to 0 before modifying world state to prevent the
                // WeatherChangeListener's storm-ending check from overriding this change
                AranarthUtils.setStormDuration(0);
                AranarthUtils.setWeather(Weather.CLEAR);

                for (World w : syncWorlds) {
                    w.setThunderDuration(0);
                    w.setWeatherDuration(0);
                    w.setThundering(false);
                    w.setStorm(false);
                    w.setClearWeatherDuration(delay);
                }

                // Must match the -100 offset used throughout DateUtils to stay in sync
                AranarthUtils.setStormDelay(delay - 100);

                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishSyncWeather("CLEAR", delay, false, 0, delay - 100);
                }

                String clearKey = AranarthUtils.isRainbowActive() ? "weather.rainbow" : "weather.clear";
                for (Player p : Bukkit.getOnlinePlayers()) {
                    String pWorld = p.getWorld().getName();
                    if (pWorld.equals("arena") || pWorld.startsWith("creative")) {
                        continue;
                    }
                    AranarthPlayer ap = AranarthUtils.getPlayer(p.getUniqueId());
                    if (ap.isWeatherMessageDisabled()) {
                        continue;
                    }
                    p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, clearKey)));
                    int wVol = ap.getWeatherSoundVolume();
                    if (wVol > 0) {
                        DateUtils.playClearSound(p, wVol / 100f);
                    }
                }
            } else if (args[1].equalsIgnoreCase("RAIN") || args[1].equalsIgnoreCase("THUNDER")) {
                boolean isThunder = args[1].equalsIgnoreCase("THUNDER");

                // Pure winter months only support snow; convert RAIN/THUNDER accordingly.
                // Ignivor and Umbravor can naturally rain and snow, so they are excluded.
                boolean isPureWinterMonth = DateUtils.isWinterMonth(month) && month != Month.UMBRAVOR;

                if (isPureWinterMonth) {
                    int duration = computeSnowDuration(month, random);
                    setSnow(syncWorlds, duration);
                } else {
                    // Ignivor, Umbravor, and all non-winter months: honour the requested type
                    Weather type = isThunder ? Weather.THUNDER : Weather.RAIN;
                    // At least 0.5 days, no more than 1.25 days
                    int duration = random.nextInt(18000) + 12000;

                    // Set AranarthUtils state before modifying world state so the
                    // WeatherChangeListener does not cancel the incoming storm event
                    AranarthUtils.setWeather(type);
                    AranarthUtils.setStormDelay(0);

                    for (World w : syncWorlds) {
                        w.setClearWeatherDuration(0);
                        w.setStorm(true);
                        w.setThundering(isThunder);
                        w.setWeatherDuration(duration);
                        if (isThunder) {
                            w.setThunderDuration(duration);
                        }
                    }

                    // Must be set after world state changes to avoid interfering with the
                    // WeatherChangeListener (matches DateUtils convention)
                    AranarthUtils.setStormDuration(duration - 100);

                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishSyncWeather(
                                isThunder ? "THUNDER" : "RAIN", duration, isThunder, duration - 100, 0);
                    }

                    String broadcastKey = isThunder ? "weather.thunder" : "weather.rain";
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        String pWorld = p.getWorld().getName();
                        if (pWorld.equals("arena") || pWorld.startsWith("creative")) {
                            continue;
                        }
                        AranarthPlayer ap = AranarthUtils.getPlayer(p.getUniqueId());
                        if (ap.isWeatherMessageDisabled()) {
                            continue;
                        }
                        p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, broadcastKey)));
                        int wVol = ap.getWeatherSoundVolume();
                        if (wVol > 0) {
                            if (isThunder) {
                                DateUtils.playThunderStartSound(p, wVol / 100f);
                            } else {
                                DateUtils.playRainStartSound(p, wVol / 100f);
                            }
                        }
                    }
                }
            } else if (args[1].equalsIgnoreCase("DURATION") || args[1].equalsIgnoreCase("DELAY")) {
                if (args.length >= 3) {
                    try {
                        int value = Integer.parseInt(args[2]);
                        if (args[1].equalsIgnoreCase("DURATION")) {
                            // Only update the AranarthUtils tracking counter; no world state changes
                            // needed here, as DateUtils manages the storm lifecycle via this counter
                            AranarthUtils.setStormDuration(value);
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "admin.weather_duration_set", "ticks", String.valueOf(value))));
                        } else {
                            // Only update the AranarthUtils tracking counter; no world state changes
                            // needed here, as DateUtils manages the storm delay via this counter
                            AranarthUtils.setStormDelay(value);
                            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "admin.weather_delay_set", "ticks", String.valueOf(value))));
                        }
                    } catch (NumberFormatException ex) {
                        sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "admin.weather_ticks_syntax", "type", args[1].toUpperCase())));
                    }
                } else {
                    sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "admin.weather_ticks_syntax", "type", args[1].toUpperCase())));
                }
            } else {
                sender.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac weather <CLEAR|RAIN|THUNDER|DURATION|DELAY>")));
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.invalid_syntax", "usage", "ac weather <CLEAR|RAIN|THUNDER|DURATION|DELAY>")));
        }
        return true;
    }

    /**
     * Forces snow across all survival worlds, keeping AranarthUtils state in sync with DateUtils.
     * Sets stormDuration to 0 before touching world state to prevent the WeatherChangeListener's
     * storm-ending check from interfering, then restores the correct tracking value afterwards.
     *
     * @param syncWorlds The worlds to apply snow to.
     * @param duration The duration in ticks.
     */
    private static void setSnow(List<World> syncWorlds, int duration) {
        // Set weather type before world changes; zero duration first to block the
        // WeatherChangeListener's storm-ending override when setStorm(false) fires
        AranarthUtils.setWeather(Weather.SNOW);
        AranarthUtils.setStormDuration(0);
        AranarthUtils.setStormDelay(0);

        for (World w : syncWorlds) {
            w.setThunderDuration(0);
            w.setWeatherDuration(0);
            w.setThundering(false);
            w.setStorm(false);
            w.setClearWeatherDuration(duration);
        }

        // Must be set after world state changes to avoid interfering with the
        // WeatherChangeListener (matches DateUtils convention)
        AranarthUtils.setStormDuration(duration - 100);

        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishSyncWeather("SNOW", duration, false, duration - 100, 0);
        }

        for (Player p : Bukkit.getOnlinePlayers()) {
            String pWorld = p.getWorld().getName();
            if (pWorld.equals("arena") || pWorld.startsWith("creative")) {
                continue;
            }
            AranarthPlayer ap = AranarthUtils.getPlayer(p.getUniqueId());
            if (ap.isWeatherMessageDisabled()) {
                continue;
            }
            p.sendMessage(ChatUtils.chatMessage(Lang.getFor(p, "weather.snow")));
            int wVol = ap.getWeatherSoundVolume();
            if (wVol > 0) {
                DateUtils.playSnowStartSound(p, wVol / 100f);
            }
        }
    }

    /**
     * Computes the delay before the next storm after clearing the weather. Uses the same
     * random ranges DateUtils applies naturally when a storm ends for the given month.
     *
     * @param month The current month.
     * @param random A Random instance.
     * @return The delay in ticks.
     */
    private static int computeClearDelay(Month month, Random random) {
        if (month == Month.IGNIVOR) {
            // At least 2 days, no more than 10 days
            return random.nextInt(240000) + 48000;
        } else if (month == Month.AQUINVOR) {
            // At least 0.25 days, no more than 2.25 days
            return random.nextInt(48000) + 6000;
        } else if (DateUtils.isWinterMonth(month)) {
            return switch (month) {
                case UMBRAVOR -> random.nextInt(102000) + 18000;  // At least 0.75 days, no more than 5 days
                case GLACIVOR -> random.nextInt(48000) + 12000;   // At least 0.5 days, no more than 2 days
                case FRIGORVOR -> random.nextInt(18000) + 6000;   // At least 0.25 days, no more than 1 day
                case OBSCURVOR -> random.nextInt(36000) + 12000;  // At least 0.5 days, no more than 1.5 days
                default -> random.nextInt(108000) + 12000;
            };
        } else {
            // At least 0.5 days, no more than 5 days
            return random.nextInt(108000) + 12000;
        }
    }

    /**
     * Computes the snow duration for a snow-only month. Uses the same random ranges
     * DateUtils applies naturally for snowstorms.
     *
     * @param month The current month.
     * @param random A Random instance.
     * @return The duration in ticks.
     */
    private static int computeSnowDuration(Month month, Random random) {
        return switch (month) {
            case GLACIVOR -> random.nextInt(24000) + 12000;   // At least 0.5 days, no more than 1.5 days
            case FRIGORVOR -> random.nextInt(30000) + 18000;  // At least 0.75 days, no more than 2 days
            case OBSCURVOR -> random.nextInt(18000) + 6000;   // At least 0.25 days, no more than 1 day
            default -> random.nextInt(18000) + 12000;
        };
    }
}
