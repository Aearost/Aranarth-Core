package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.attribute.AttributeCache;
import com.projectkorra.projectkorra.attribute.AttributeModification;
import com.projectkorra.projectkorra.event.AbilityDamageEntityEvent;
import com.projectkorra.projectkorra.event.AbilityRecalculateAttributeEvent;
import com.projectkorra.projectkorra.event.PlayerCooldownChangeEvent;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Provides per-world overrides of bending ability attributes, loaded from world-bending.yml, so that a world such as the
 * arena can use different values than the rest of the server without a per-world config plugin.
 */
public class WorldBendingUtils {

    private static final String FILE_NAME = "world-bending.yml";
    private static final String COOLDOWN_ATTRIBUTE = "cooldown";
    private static final String DAMAGE_MULTIPLIER = "damagemultiplier";
    private static final String AVATAR_STATE_DAMAGE_MULTIPLIER = "avatarstatedamagemultiplier";

    /** Applied before every other modification so day factors, Avatar State and blue fire still scale the overridden value. */
    private static final int OVERRIDE_PRIORITY = Integer.MIN_VALUE;

    /** World name - ability name - attribute name - value, all keys lowercase. */
    private static Map<String, Map<String, Map<String, Object>>> overrides = new HashMap<>();
    private static final Set<String> warnedOverrides = new HashSet<>();
    private static NamespacedKey modificationKey;

    /**
     * Loads world-bending.yml from the plugin data folder, creating it from the bundled copy if it does not exist yet.
     * The server's copy is never merged with the bundled one, since every override in it is written by hand.
     *
     * @param plugin The plugin instance.
     */
    public static void load(Plugin plugin) {
        File file = new File(plugin.getDataFolder(), FILE_NAME);
        if (!file.exists()) {
            plugin.saveResource(FILE_NAME, false);
        }
        if (Objects.isNull(modificationKey)) {
            modificationKey = new NamespacedKey(plugin, "world_bending");
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        Map<String, Map<String, Map<String, Object>>> loaded = new HashMap<>();
        for (String worldName : config.getKeys(false)) {
            ConfigurationSection worldSection = config.getConfigurationSection(worldName);
            if (Objects.isNull(worldSection)) {
                continue;
            }

            Map<String, Map<String, Object>> worldOverrides = new HashMap<>();
            for (String abilityName : worldSection.getKeys(false)) {
                ConfigurationSection abilitySection = worldSection.getConfigurationSection(abilityName);
                if (Objects.isNull(abilitySection)) {
                    continue;
                }

                Map<String, Object> abilityOverrides = new HashMap<>();
                for (String attributeName : abilitySection.getKeys(false)) {
                    abilityOverrides.put(attributeName.toLowerCase(Locale.ROOT), abilitySection.get(attributeName));
                }
                worldOverrides.put(abilityName.toLowerCase(Locale.ROOT), abilityOverrides);
            }
            loaded.put(worldName.toLowerCase(Locale.ROOT), worldOverrides);
        }

        overrides = loaded;
        warnedOverrides.clear();

        // Addon abilities are only registered once every plugin has enabled, so validation waits a tick
        Bukkit.getScheduler().runTask(plugin, () -> validate(config));
    }

    /**
     * Logs a warning for every ability that is not registered and every attribute that the ability does not declare,
     * listing the attributes it does declare so typos are easy to fix.
     *
     * @param config The loaded world-bending.yml.
     */
    private static void validate(YamlConfiguration config) {
        for (String worldName : config.getKeys(false)) {
            ConfigurationSection worldSection = config.getConfigurationSection(worldName);
            if (Objects.isNull(worldSection)) {
                continue;
            }

            for (String abilityName : worldSection.getKeys(false)) {
                CoreAbility ability = CoreAbility.getAbility(abilityName);
                if (Objects.isNull(ability)) {
                    AranarthCore.getInstance().getLogger().warning(FILE_NAME + ": unknown ability '" + abilityName + "' under '" + worldName + "'");
                    continue;
                }

                ConfigurationSection abilitySection = worldSection.getConfigurationSection(abilityName);
                if (Objects.isNull(abilitySection)) {
                    continue;
                }

                // Some abilities are made of several classes sharing one name (FireBlast and FireBlastCharged,
                // Shockwave and Ripple), and an override applies to whichever of them is running
                Set<String> attributeNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (CoreAbility loadedAbility : CoreAbility.getAbilities()) {
                    Map<String, AttributeCache> attributes = CoreAbility.getAttributeCache(loadedAbility);
                    if (Objects.nonNull(attributes) && loadedAbility.getName().equalsIgnoreCase(ability.getName())) {
                        attributeNames.addAll(attributes.keySet());
                    }
                }

                Set<String> declared = new HashSet<>();
                for (String attribute : attributeNames) {
                    declared.add(attribute.toLowerCase(Locale.ROOT));
                }
                declared.add(DAMAGE_MULTIPLIER);
                declared.add(AVATAR_STATE_DAMAGE_MULTIPLIER);
                for (String attributeName : abilitySection.getKeys(false)) {
                    if (!declared.contains(attributeName.toLowerCase(Locale.ROOT))) {
                        AranarthCore.getInstance().getLogger().warning(FILE_NAME + ": " + ability.getName() + " has no attribute '" + attributeName
                                + "' (available: " + String.join(", ", attributeNames) + ")");
                    }
                }
            }
        }
    }

    /**
     * Replaces the base value of the attribute being calculated when the ability's player is in a world that overrides it.
     *
     * @param e The event.
     */
    public static void applyOverride(AbilityRecalculateAttributeEvent e) {
        if (overrides.isEmpty() || Objects.isNull(modificationKey)) {
            return;
        }

        Player player = e.getAbility().getPlayer();
        if (Objects.isNull(player)) {
            return;
        }

        Map<String, Map<String, Object>> worldOverrides = overrides.get(player.getWorld().getName().toLowerCase(Locale.ROOT));
        if (Objects.isNull(worldOverrides)) {
            return;
        }
        Map<String, Object> abilityOverrides = worldOverrides.get(e.getAbility().getName().toLowerCase(Locale.ROOT));
        if (Objects.isNull(abilityOverrides)) {
            return;
        }
        Object value = abilityOverrides.get(e.getAttribute().toLowerCase(Locale.ROOT));
        if (Objects.isNull(value)) {
            return;
        }

        Object originalValue = e.getOriginalValue();
        if (originalValue instanceof Boolean) {
            if (!(value instanceof Boolean booleanValue)) {
                warnTypeMismatch(e, value, "true or false");
                return;
            }
            e.addModification(AttributeModification.setter(booleanValue, OVERRIDE_PRIORITY, modificationKey));
            return;
        }

        if (!(value instanceof Number number)) {
            warnTypeMismatch(e, value, "a number");
            return;
        }
        Number converted = convertToType(number, originalValue);
        if (Objects.isNull(converted)) {
            warnTypeMismatch(e, value, originalValue.getClass().getSimpleName());
            return;
        }
        e.addModification(AttributeModification.setter(converted, OVERRIDE_PRIORITY, modificationKey));
    }

    /**
     * Scales the damage of an ability by the world's {@code DamageMultiplier}, and by its
     * {@code AvatarStateDamageMultiplier} while the player is in the Avatar State. Used for abilities whose damage
     * is not an attribute, such as those of addons that read their damage straight from their config.
     *
     * @param e The event.
     */
    public static void applyDamageMultiplier(AbilityDamageEntityEvent e) {
        if (overrides.isEmpty() || Objects.isNull(e.getAbility()) || Objects.isNull(e.getSource())) {
            return;
        }

        Map<String, Map<String, Object>> worldOverrides = overrides.get(e.getSource().getWorld().getName().toLowerCase(Locale.ROOT));
        if (Objects.isNull(worldOverrides)) {
            return;
        }
        Map<String, Object> abilityOverrides = worldOverrides.get(e.getAbility().getName().toLowerCase(Locale.ROOT));
        if (Objects.isNull(abilityOverrides)) {
            return;
        }

        double multiplier = 1.0;
        if (abilityOverrides.get(DAMAGE_MULTIPLIER) instanceof Number number) {
            multiplier *= number.doubleValue();
        }
        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(e.getSource());
        if (Objects.nonNull(bendingPlayer) && bendingPlayer.isAvatarState()
                && abilityOverrides.get(AVATAR_STATE_DAMAGE_MULTIPLIER) instanceof Number number) {
            multiplier *= number.doubleValue();
        }
        if (multiplier != 1.0) {
            e.setDamage(e.getDamage() * multiplier);
        }
    }

    /**
     * Replaces a cooldown with the world's {@code Cooldown} override when it was added from the ability's constructor,
     * before {@link #applyOverride(AbilityRecalculateAttributeEvent)} could change the ability's cooldown field.
     * Cooldowns added after the ability started already carry the override and are left alone.
     *
     * @param e The event.
     */
    public static void applyCooldownOverride(PlayerCooldownChangeEvent e) {
        if (overrides.isEmpty() || e.getResult() != PlayerCooldownChangeEvent.Result.ADDED) {
            return;
        }
        if (!(e.getPlayer() instanceof Player player)) {
            return;
        }

        Map<String, Map<String, Object>> worldOverrides = overrides.get(player.getWorld().getName().toLowerCase(Locale.ROOT));
        if (Objects.isNull(worldOverrides)) {
            return;
        }
        Map<String, Object> abilityOverrides = worldOverrides.get(e.getAbility().toLowerCase(Locale.ROOT));
        if (Objects.isNull(abilityOverrides) || !(abilityOverrides.get(COOLDOWN_ATTRIBUTE) instanceof Number cooldown)) {
            return;
        }

        // A started instance whose cooldown matches already went through the attribute override, along with any
        // blue fire or Avatar State factor, so the event's value is kept
        CoreAbility ability = CoreAbility.getAbility(e.getAbility());
        if (Objects.nonNull(ability)) {
            for (CoreAbility instance : CoreAbility.getAbilities(player, ability.getClass())) {
                if (instance.isStarted() && instance.getCooldown() == e.getCooldown()) {
                    return;
                }
            }
        }

        e.setCooldown(cooldown.longValue());
    }

    /**
     * Converts the configured number to the type of the ability's field, since ProjectKorra sets the field by
     * reflection and a {@code Double} cannot be written into a {@code long} field.
     *
     * @param number The configured number.
     * @param originalValue The field's original value.
     * @return The converted number, or null if the field is not a supported number type.
     */
    private static Number convertToType(Number number, Object originalValue) {
        return switch (originalValue) {
            case Integer ignored -> number.intValue();
            case Long ignored -> number.longValue();
            case Double ignored -> number.doubleValue();
            case Float ignored -> number.floatValue();
            case Short ignored -> number.shortValue();
            case Byte ignored -> number.byteValue();
            default -> null;
        };
    }

    /**
     * Logs a single warning for an override whose value does not match the type of the ability's field.
     */
    private static void warnTypeMismatch(AbilityRecalculateAttributeEvent e, Object value, String expected) {
        String key = e.getAbility().getName() + "." + e.getAttribute();
        if (warnedOverrides.add(key)) {
            AranarthCore.getInstance().getLogger().warning(FILE_NAME + ": " + key + " is set to '" + value + "' but must be " + expected);
        }
    }
}
