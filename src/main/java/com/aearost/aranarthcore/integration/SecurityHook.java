package com.aearost.aranarthcore.integration;

import com.aearost.aranarthcore.AranarthCore;
import org.bukkit.entity.Player;

import java.util.Objects;

/**
 * Loads the private security module when the build includes it, and does nothing when it does not.
 */
public class SecurityHook {

    private static final String MODULE_CLASS = "com.aearost.aranarthcore.security.AranarthGuard";

    private static SecurityModule module;

    /**
     * Loads and enables the security module if the build includes it.
     *
     * @param plugin The plugin.
     */
    public static void enable(AranarthCore plugin) {
        try {
            module = (SecurityModule) Class.forName(MODULE_CLASS).getDeclaredConstructor().newInstance();
        } catch (ClassNotFoundException ignored) {
            // Public builds do not include the module
            return;
        } catch (ReflectiveOperationException | ClassCastException e) {
            plugin.getLogger().severe("The security module could not be loaded: " + e);
            return;
        }

        try {
            module.enable(plugin);
        } catch (RuntimeException e) {
            plugin.getLogger().severe("The security module could not be enabled: " + e);
            module = null;
        }
    }

    /**
     * Disables the security module if it was loaded.
     */
    public static void disable() {
        if (Objects.isNull(module)) {
            return;
        }

        module.disable();
        module = null;
    }

    /**
     * Checks a chat message against the security module before it is sent.
     *
     * @param player The player sending the message.
     * @param message The message.
     * @return True if the message must not be sent.
     */
    public static boolean isChatBlocked(Player player, String message) {
        if (Objects.isNull(module)) {
            return false;
        }
        return module.isChatBlocked(player, message);
    }
}
