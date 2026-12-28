package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.Weather;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.Bukkit;

import java.util.regex.Pattern;

/**
 * Provides the weather and moon phase icons of the tab list, which are drawn by the {@code aranarthcore:tab} font of the resource pack.
 */
public class TabIconUtils {

    private static final Key ICON_FONT = Key.key("aranarthcore", "tab");
    private static final Pattern ICON_PATTERN = Pattern.compile("[\uE000-\uE00B]");
    private static final char SUN = '\uE000';
    private static final char RAIN = '\uE001';
    private static final char THUNDER = '\uE002';
    private static final char SNOW = '\uE003';
    /** The full moon, followed by the other seven phases in the order that they occur. */
    private static final char FULL_MOON = '\uE004';

    /**
     * Provides the icons for the current sky. The moon phase replaces the sun at night, and is shown alongside any storm.
     *
     * @return The icon characters, which must be passed through {@link #applyIconFont(Component)} to be displayed.
     */
    public static String getSkyIcons() {
        Weather weather = AranarthUtils.getWeather();
        if (!DateUtils.isNight()) {
            return String.valueOf(getWeatherIcon(weather));
        }

        // Paper declares the phases in the order that they occur, starting from the full moon
        String moon = String.valueOf((char) (FULL_MOON + Bukkit.getWorlds().getFirst().getMoonPhase().ordinal()));
        return weather == Weather.CLEAR ? moon : moon + " " + getWeatherIcon(weather);
    }

    private static char getWeatherIcon(Weather weather) {
        return switch (weather) {
            case CLEAR -> SUN;
            case RAIN -> RAIN;
            case THUNDER -> THUNDER;
            case SNOW -> SNOW;
        };
    }

    /**
     * Displays every icon character in the component with the icon font, leaving the rest of the text as it is.
     *
     * @param component The component containing the icon characters.
     * @return The component with the icons applied.
     */
    public static Component applyIconFont(Component component) {
        return component.replaceText(TextReplacementConfig.builder()
                .match(ICON_PATTERN)
                .replacement(icon -> icon.font(ICON_FONT).shadowColor(ShadowColor.none()))
                .build());
    }
}
