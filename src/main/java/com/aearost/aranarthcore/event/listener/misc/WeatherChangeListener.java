package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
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
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.weather.WeatherChangeEvent;

import java.util.Objects;
import java.util.Random;

public class WeatherChangeListener implements Listener {

    public WeatherChangeListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Overrides various weather behaviour triggered by a change in the weather.
     *
     * @param e The event.
     */
    @EventHandler
    public void onWeatherChange(WeatherChangeEvent e) {
        // Storm is starting
        if (e.toWeatherState()) {
            // Winter months checks
            if (DateUtils.isWinterMonth(AranarthUtils.getMonth()) || AranarthUtils.getMonth() == Month.IGNIVOR) {
                // Always prevent rain in winter months that are not Ignivor or Umbravor
                if (AranarthUtils.getMonth() != Month.IGNIVOR && AranarthUtils.getMonth() != Month.UMBRAVOR) {
                    e.setCancelled(true);
                    return;
                }

                // Ignivor and Umbravor can only rain if not snowing
                if ((AranarthUtils.getMonth() == Month.IGNIVOR || AranarthUtils.getMonth() == Month.UMBRAVOR)
                        && AranarthUtils.getWeather() == Weather.SNOW) {
                    e.setCancelled(true);
                    return;
                }
            }

            // If there's a storm that is starting before it is supposed to
            if (AranarthUtils.getStormDelay() >= 100 && AranarthUtils.getWeather() == Weather.CLEAR) {
                e.setCancelled(true);
                return;
            }
        } else {
            // Storm is stopping
            // If storm is ending before the duration is over (i.e sleeping in bed)
            if (AranarthUtils.getStormDuration() > 100 && AranarthUtils.getStormDelay() <= 0) {
                // Only sleeping may end a storm early - vanilla's own weather cycle must wait for the planned end
                if (e.getCause() != WeatherChangeEvent.Cause.SLEEP) {
                    e.setCancelled(true);
                    World stormWorld = e.getWorld();
                    int remainingDuration = AranarthUtils.getStormDuration() + 100;
                    // Re-aligns vanilla's rain timer with the remaining storm duration
                    Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> stormWorld.setWeatherDuration(remainingDuration));
                    return;
                }

                if (e.getWorld().getName().equals("world")) {
                    Random random = new Random();
                    AranarthUtils.setWeather(Weather.CLEAR);
                    // At least 0.25 days, no more than 2.25 days
                    int delay = random.nextInt(48000) + 6000;

                    if (AranarthUtils.getMonth() == Month.AQUINVOR) {
                        // At least 0.25 days, no more than 2.25 days
                        delay = random.nextInt(48000) + 6000;
                    }

                    AranarthUtils.setStormDelay(delay);
                    AranarthUtils.setStormDuration(0);

                    World world = Bukkit.getWorld("world");
                    World smp = Bukkit.getWorld(AranarthCore.getSmpMainWorldName());
                    World resource = Bukkit.getWorld("resource");

                    world.setThunderDuration(0);
                    world.setWeatherDuration(0);
                    world.setThundering(false);
                    world.setStorm(false);
                    world.setClearWeatherDuration(delay);

                    smp.setThunderDuration(0);
                    smp.setWeatherDuration(0);
                    smp.setThundering(false);
                    smp.setStorm(false);
                    smp.setClearWeatherDuration(delay);
                    smp.setTime(world.getTime());

                    if (Objects.nonNull(resource)) {
                        resource.setThunderDuration(0);
                        resource.setWeatherDuration(0);
                        resource.setThundering(false);
                        resource.setStorm(false);
                        resource.setClearWeatherDuration(delay);
                        resource.setTime(world.getTime());
                    }

                    // Keeps the SMP weather in sync with the storm ending early
                    if (NetworkManager.isActive() && !AranarthCore.isSmpServer()) {
                        NetworkManager.getInstance().publishSyncWeather("CLEAR", delay, false, 0, delay);
                    }

                    String clearKey = AranarthUtils.isRainbowActive() ? "weather.rainbow" : "weather.clear";
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        String worldName = player.getWorld().getName();
                        if (worldName.equals("arena") || worldName.startsWith("creative")) {
                            continue;
                        }
                        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                        if (aranarthPlayer.isWeatherMessageDisabled()) {
                            continue;
                        }
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, clearKey)));
                    }
                }
            }
        }
    }
}
