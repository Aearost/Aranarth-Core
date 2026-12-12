package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.PropertyKey;

import java.util.Objects;
import java.util.UUID;

/**
 * Static accessor for player-facing messages defined in lang property files.
 * Every message is resolved for an explicit recipient so it always matches that player's locale.
 */
public class Lang {

    /** Resource bundle that IntelliJ resolves key literals against, for hover previews, navigation and completion. */
    private static final String LANG_BUNDLE = "lang.en_US";

    private Lang() {
    }

    /**
     * Returns the translated message for the given key in the player's preferred locale.
     * Falls back to en_US if their locale is unavailable or a key is missing.
     */
    public static String getFor(Player player, @PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
        String locale = (Objects.nonNull(ap)) ? ap.getLanguage() : "en_US";
        return LangManager.getInstance().get(locale, key, args);
    }

    /**
     * Returns the translated message for the given key in the preferred locale of the player with this UUID,
     * for players who are not online on this server.
     */
    public static String getFor(UUID uuid, @PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        String locale = (Objects.nonNull(ap)) ? ap.getLanguage() : "en_US";
        return LangManager.getInstance().get(locale, key, args);
    }

    /**
     * Returns the translated message for the given key in the sender's preferred locale.
     * Non-player senders such as the console always receive en_US.
     */
    public static String getFor(CommandSender sender, @PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        if (sender instanceof Player player) {
            return getFor(player, key, args);
        }
        return LangManager.getInstance().get(key, args);
    }

    /**
     * Wraps a lang key (and optional placeholder pairs) so it can be passed as a placeholder value and resolved
     * in each recipient's locale, including on the other servers when the message is broadcast.
     */
    public static String key(@PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        StringBuilder nested = new StringBuilder(LangManager.NESTED_PREFIX).append(key);
        // Placeholder values must not be nested keys with arguments of their own, as the separators would collide
        for (Object arg : args) {
            nested.append(LangManager.NESTED_SEPARATOR).append(arg);
        }
        return nested.toString();
    }

    /**
     * Resolves a value that may have been built with key() in the recipient's language, for places that print it
     * without a lang template.
     */
    public static String resolve(CommandSender recipient, String value) {
        String locale = "en_US";
        if (recipient instanceof Player player) {
            AranarthPlayer ap = AranarthUtils.getPlayer(player.getUniqueId());
            if (Objects.nonNull(ap)) {
                locale = ap.getLanguage();
            }
        }
        return LangManager.getInstance().resolveNested(locale, value);
    }

    /**
     * Whether the value was built with key() and must be resolved per recipient.
     */
    public static boolean isNested(String value) {
        return Objects.nonNull(value) && value.startsWith(LangManager.NESTED_PREFIX);
    }

    /**
     * Sends a value that may have been built with key() to every online player in their own language, and to the
     * console in en_US.
     */
    public static void sendToAll(String value) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(ChatUtils.translateToColor(resolve(player, value)));
        }
        Bukkit.getConsoleSender().sendMessage(ChatUtils.translateToColor(plain(value)));
    }

    /**
     * Resolves a value that may have been built with key() to its en_US text, e.g. for console logs.
     */
    public static String plain(String value) {
        return LangManager.getInstance().resolveNested("en_US", value);
    }

    /**
     * Returns the en_US message for the given key.
     * Use this for text that does not go to a player, such as Discord notifications.
     */
    public static String getDefault(@PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        return LangManager.getInstance().get(key, args);
    }

    /**
     * Sends the prefixed message to every online player in their own locale and to the console in en_US,
     * then relays it so players on the other servers also receive it in their own locale.
     */
    public static void broadcast(@PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        broadcastLocal(key, args);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishLangBroadcast(key, args);
        }
    }

    /**
     * Sends the prefixed message to every online player on this server in their own locale and to the console in en_US.
     */
    public static void broadcastLocal(@PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendMessage(ChatUtils.chatMessage(getFor(player, key, args)));
        }
        Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(getDefault(key, args)));
    }

    /**
     * Sends the prefixed message with a player's face after the prefix to every online player in their own locale and
     * to the console in en_US, then relays it so players on the other servers also receive it.
     *
     * @param headUuid The UUID of the player whose face is shown.
     * @param key The lang key.
     * @param args The placeholder pairs.
     */
    public static void broadcastWithHead(UUID headUuid, @PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        broadcastLocalWithHead(headUuid, key, args);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishLangBroadcastWithHead(headUuid, key, args);
        }
    }

    /**
     * Sends the prefixed message with a player's face after the prefix to every online player on this server in their
     * own locale, and to the console in en_US without the face.
     *
     * @param headUuid The UUID of the player whose face is shown.
     * @param key The lang key.
     * @param args The placeholder pairs.
     */
    public static void broadcastLocalWithHead(UUID headUuid, @PropertyKey(resourceBundle = LANG_BUNDLE) String key, Object... args) {
        Component head = Component.object(getHeadContents(headUuid));
        Component prefix = LegacyComponentSerializer.legacySection().deserialize(ChatUtils.chatMessage(""));
        for (Player player : Bukkit.getOnlinePlayers()) {
            Component message = LegacyComponentSerializer.legacySection().deserialize(ChatUtils.translateToColor(getFor(player, key, args)));
            player.sendMessage(prefix.append(head).append(Component.space()).append(message));
        }
        Bukkit.getConsoleSender().sendMessage(ChatUtils.chatMessage(getDefault(key, args)));
    }

    /**
     * Provides the head contents for the player's face. A player online here carries their skin textures so the face
     * shows right away, anyone else is looked up by the client from their UUID.
     */
    private static PlayerHeadObjectContents getHeadContents(UUID headUuid) {
        Player headPlayer = Bukkit.getPlayer(headUuid);
        if (Objects.nonNull(headPlayer)) {
            return ObjectContents.playerHead(headPlayer.getPlayerProfile());
        }
        return ObjectContents.playerHead(headUuid);
    }
}
