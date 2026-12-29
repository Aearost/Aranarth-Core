package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.abilities.waterbending.bloodbending.LifeRip;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.enums.SpecialDay;
import com.aearost.aranarthcore.enums.WorldEvent;
import com.aearost.aranarthcore.event.world.WorldEventManager;
import com.aearost.aranarthcore.items.HoneyGlazedHam;
import com.aearost.aranarthcore.items.Quiver;
import com.aearost.aranarthcore.items.arrow.ArrowIron;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.network.NetworkTabManager;
import com.aearost.aranarthcore.network.PendingTeleport;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Avatar;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumAppearanceUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.ArrowModelUtils;
import com.aearost.aranarthcore.utils.AvatarUtils;
import com.aearost.aranarthcore.utils.ChatGameDiscordUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DataSafetyUtils;
import com.aearost.aranarthcore.utils.DateUtils;
import com.aearost.aranarthcore.utils.DominionSiegeUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.GodAppleFragmentUtils;
import com.aearost.aranarthcore.utils.ItemUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.LoginStreakUtils;
import com.aearost.aranarthcore.utils.MailUtils;
import com.aearost.aranarthcore.utils.MaskRelicUtils;
import com.aearost.aranarthcore.utils.NametagUtils;
import com.aearost.aranarthcore.utils.PastryUtils;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.PunishmentUtils;
import com.aearost.aranarthcore.utils.RelicMissionUtils;
import com.aearost.aranarthcore.utils.ShipUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.aearost.aranarthcore.utils.SpawnBoostUtils;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.event.BendingPlayerLoadEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.Recipe;
import org.bukkit.scheduler.BukkitRunnable;

import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Adds a new entry to the players HashMap if the player is not being tracked.
 * Additionally, customizes the join/leave server message format.
 */
public class PlayerServerJoinListener implements Listener {

    public PlayerServerJoinListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Refuses a player whose stored data cannot be read, as joining would replace it with that of a new player.
     *
     * @param e The event.
     */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPreLoginDataCheck(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED || PersistenceUtils.isPlayerDataReadable(e.getUniqueId())) {
            return;
        }

        AranarthCore.getInstance().getLogger().severe("[Join] Refused connection for " + e.getName() + ": their stored data could not be read");
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                ChatUtils.translateToColor(Lang.getFor(e.getUniqueId(), "join.data_unavailable")));
    }

    /**
     * Bans are shared by both servers, so a player banned on one server cannot join the other.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPreLoginBanCheck(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED || !DatabaseManager.isActive()) {
            return;
        }
        String[] ban = DatabaseManager.getInstance().loadNetworkBan(e.getUniqueId());
        if (Objects.isNull(ban)) {
            return;
        }
        String kickMessage = PunishmentUtils.getBanKickMessage(e.getUniqueId(), ban);
        if (Objects.isNull(kickMessage)) {
            // The ban has ended
            DatabaseManager.getInstance().deleteNetworkBan(e.getUniqueId());
            return;
        }
        AranarthCore.getInstance().getLogger().info("[Join] Refused connection for " + e.getName() + ": banned");
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, kickMessage);
    }

    /**
     * Displays the MOTD to the player when they join.
     *
     * @param player The player.
     */
    public static void displayMotd(Player player) {
        // Displays the MOTD when the player joins
        int day = AranarthUtils.getDay();
        String weekday = DateUtils.provideWeekdayName(AranarthUtils.getWeekday());
        String month = DateUtils.provideMonthName(AranarthUtils.getMonth());
        int year = AranarthUtils.getYear();

        player.sendMessage(Lang.getFor(player, "motd.divider"));

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        List<String> toggling = new ArrayList<>();
        if (aranarthPlayer.isTogglingChat()) {
            toggling.add(Lang.getFor(player, "motd.toggle_chat"));
        }
        if (aranarthPlayer.isTogglingMessages()) {
            toggling.add(Lang.getFor(player, "motd.toggle_messages"));
        }
        if (aranarthPlayer.isTogglingTp()) {
            toggling.add(Lang.getFor(player, "motd.toggle_tp"));
        }
        if (!aranarthPlayer.isUsingSpawnBoost()) {
            toggling.add(Lang.getFor(player, "motd.toggle_spawn_boost"));
        }
        if (aranarthPlayer.isTogglingChangeClaim()) {
            toggling.add(Lang.getFor(player, "motd.toggle_claim_changes"));
        }
        if (aranarthPlayer.isTogglingInventoryAssist()) {
            toggling.add(Lang.getFor(player, "motd.toggle_inventory_assist"));
        }
        if (!aranarthPlayer.isAddingToShulker()) {
            toggling.add(Lang.getFor(player, "motd.toggle_shulker_assist"));
        }
        if (aranarthPlayer.getBlacklistingMethod() == -1) {
            toggling.add(Lang.getFor(player, "motd.toggle_blacklist"));
        }
        if (!aranarthPlayer.isCompressingItems()) {
            toggling.add(Lang.getFor(player, "motd.toggle_compressor"));
        }
        if (!aranarthPlayer.isAutoLockingChests()) {
            toggling.add(Lang.getFor(player, "motd.toggle_chest_locks"));
        }
        if (aranarthPlayer.getFireType() != FireType.DEFAULT) {
            toggling.add(Lang.getFor(player, "motd.toggle_fire_type", "type", aranarthPlayer.getFireType().getDisplayName()));
        }
        if (aranarthPlayer.isDayMessageDisabled()) {
            toggling.add(Lang.getFor(player, "motd.toggle_day_message"));
        }
        if (aranarthPlayer.isWeatherMessageDisabled()) {
            toggling.add(Lang.getFor(player, "motd.toggle_weather_message"));
        }
        if (aranarthPlayer.isBulkSellShulkerEnabled()) {
            toggling.add(Lang.getFor(player, "motd.toggle_bulk_sell"));
        }

        if (!toggling.isEmpty()) {
            String and = Lang.getFor(player, "motd.toggled_and");
            String toggledFeatures = "  " + Lang.getFor(player, "motd.toggled_prefix") + " ";
            for (int i = 0; i < toggling.size(); i++) {
                toggledFeatures += toggling.get(i);
                if (i < toggling.size() - 2) {
                    toggledFeatures += "&7&o, ";
                } else if (i < toggling.size() - 1) {
                    toggledFeatures += " " + and + " ";
                }
            }
            toggledFeatures += " " + Lang.getFor(player, "motd.toggled_suffix");
            player.sendMessage(ChatUtils.translateToColor(toggledFeatures));
        }

        Avatar avatar = AvatarUtils.getCurrentAvatar();
        if (Objects.isNull(avatar)) {
            player.sendMessage("  " + Lang.getFor(player, "motd.no_avatar"));
        } else if (avatar.getUuid().equals(player.getUniqueId())) {
            player.sendMessage("  " + Lang.getFor(player, "motd.avatar_self"));
        } else {
            String avatarNickname = AranarthUtils.getNickname(Bukkit.getOfflinePlayer(avatar.getUuid()));
            String element = "";
            if (avatar.getElement() == 'W') {
                element = "&b水";
            } else if (avatar.getElement() == 'E') {
                element = "&a土";
            } else if (avatar.getElement() == 'F') {
                element = "&c火";
            } else {
                element = "&7気";
            }
            player.sendMessage("  " + Lang.getFor(player, "motd.avatar", "element", element, "name", avatarNickname));
        }

        NumberFormat formatter = NumberFormat.getCurrencyInstance();

        player.sendMessage("  " + Lang.getFor(player, "motd.balance", "balance", formatter.format(aranarthPlayer.getBalance())));
        HashMap<String, String> activeBoosts = AranarthUtils.getActiveServerBoostsMessages();
        if (activeBoosts.isEmpty()) {
            player.sendMessage("  " + Lang.getFor(player, "motd.no_boosts"));
        } else {
            for (Map.Entry<String, String> boost : activeBoosts.entrySet()) {
                player.sendMessage("  " + Lang.getFor(player, "motd.boost_active", "name", boost.getKey(), "duration", boost.getValue()));
            }
        }

        WorldEvent activeWorldEvent = AranarthUtils.getActiveWorldEvent();
        if (Objects.nonNull(activeWorldEvent)) {
            int eventIntensity = AranarthUtils.getActiveWorldEventIntensity();
            boolean useThe = activeWorldEvent != WorldEvent.SEIKOS_COMET
                    && activeWorldEvent != WorldEvent.HARMONIC_CONVERGENCE_OF_SACHSI
                    && activeWorldEvent != WorldEvent.AEAROSTS_METEORITE;
            String eventKey = useThe ? "motd.world_event" : "motd.world_event_no_the";
            player.sendMessage("  " + Lang.getFor(player, eventKey, "event", activeWorldEvent.getName(eventIntensity)));
        }

        player.sendMessage("  " +
                Lang.getFor(player, "motd.date", "weekday", weekday, "day", DateUtils.getDayNumWithSuffix(player, day), "month", month, "year",
                        String.valueOf(year)));

        int mailCount = MailUtils.getMail(player.getUniqueId()).size();
        if (mailCount > 0) {
            String mailKey = mailCount == 1 ? "motd.mail" : "motd.mail_plural";
            player.sendMessage("  " + Lang.getFor(player, mailKey, "count", String.valueOf(mailCount)));
        }

        // Login streak notification
        boolean streakReset = LoginStreakUtils.ensureStreakValid(player.getUniqueId());
        if (streakReset) {
            player.sendMessage("  " + Lang.getFor(player, "motd.streak_reset"));
        } else if (LoginStreakUtils.canClaim(player.getUniqueId())) {
            player.sendMessage("  " + Lang.getFor(player, "motd.streak_claim"));
        }

        // Pending crate key notification - reload from MySQL first so we display the
        // authoritative count (another server may have received votes or the player may
        // have claimed on another server since this server last loaded from DB).
        UUID uuid = player.getUniqueId();
        PersistenceUtils.reloadVoteKeysForPlayerFromDatabase(uuid);
        int pendingKeys = 0;
        Integer pv = AranarthUtils.getPendingVoteKeys().get(uuid);
        Integer pr = AranarthUtils.getPendingRareKeys().get(uuid);
        Integer pe = AranarthUtils.getPendingEpicKeys().get(uuid);
        Integer pg = AranarthUtils.getPendingGodlyKeys().get(uuid);
        if (Objects.nonNull(pv)) {
            pendingKeys += pv;
        }
        if (Objects.nonNull(pr)) {
            pendingKeys += pr;
        }
        if (Objects.nonNull(pe)) {
            pendingKeys += pe;
        }
        if (Objects.nonNull(pg)) {
            pendingKeys += pg;
        }
        if (pendingKeys > 0) {
            String keyWord = pendingKeys == 1 ? Lang.getFor(player, "motd.pending_key") : Lang.getFor(player, "motd.pending_keys_plural");
            player.sendMessage("  " + Lang.getFor(player, "motd.pending_keys", "count", String.valueOf(pendingKeys), "keys", keyWord));
        }
        int waitingRelics = RelicMissionUtils.getWaitingCount(uuid);
        if (waitingRelics > 0) {
            player.sendMessage("  " + Lang.getFor(player, "motd.pending_relics", "count", waitingRelics));
        }

        player.sendMessage(Lang.getFor(player, "motd.divider"));
        player.sendMessage("");

        // Adds all aranarth recipes
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe recipe = it.next();
            if (recipe instanceof Keyed) {
                NamespacedKey key = ((Keyed) recipe).getKey();
                if (key.getNamespace().equalsIgnoreCase("aranarthcore")) {
                    player.discoverRecipe(key);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();

        RelicMissionUtils.handleJoin(player);
        MaskRelicUtils.handleJoin(player);
        NametagUtils.handleJoin(player);
        ShipUtils.notifyStoredShip(player);
        ArrowModelUtils.hideArrowsFrom(player);
        // Migrate any pre-#420 Incantation items in the player's inventory to Essences.
        AranarthUtils.migrateInventoryEssences(player.getInventory());
        // Give old Aranarthium pieces (including worn ones) their set's new worn look.
        AranarthiumAppearanceUtils.migrateInventory(player.getInventory());
        // Make God Apple Fragments from before they could be eaten edible
        GodAppleFragmentUtils.migrateInventory(player.getInventory());
        // Bring pastries from before their eat speed changed up to date
        PastryUtils.migrateInventory(player.getInventory());

        // Clear any stale BendingPlayer data PK may have cached from a previous session on
        // this server. Without this, players who switch to SMP, change element, then return
        // here would still see their old element because PK skips the DB load when the player
        // is already present in its cache. Clearing here forces PK's own join listener (which
        // fires at NORMAL priority, after this) to do a fresh MySQL read.
        BendingPlayer.getPlayers().remove(player.getUniqueId());
        BendingPlayer.getOfflinePlayers().remove(player.getUniqueId());

        // Load the player's last logout location for login routing and position restoration.
        // Done synchronously here (matching the getPendingTeleport pattern below) so the result
        // is available immediately and can be captured by the delayed-task lambda.
        DatabaseManager.LastLocation lastLoc = DatabaseManager.isActive()
                ? DatabaseManager.getInstance().loadLastLocation(player.getUniqueId())
                : null;

        // Detect cross-server transfers: either a pending TP from a normal cross-server action,
        // or the player logged off on a different server and needs to be routed there on login.
        String thisServerName = NetworkManager.isActive() ? NetworkManager.getInstance().getThisServer() : null;
        boolean needsServerRouting = Objects.nonNull(lastLoc) && Objects.nonNull(thisServerName) && !lastLoc.server.equals(thisServerName);
        boolean hasPendingTp = NetworkManager.isActive() && Objects.nonNull(NetworkManager.getInstance().getPendingTeleport(player.getUniqueId()));
        boolean isCrossServerTransfer = needsServerRouting || hasPendingTp;
        // True when the player's lastLoc points to SMP but no pending TP exists - this means SMP
        // crashed/restarted and Velocity routed them here directly. Treat as a real join arrival.
        boolean isSurvivalFallbackLanding = needsServerRouting && !hasPendingTp && !AranarthCore.isSmpServer();
        AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                + " - lastLoc=" + (Objects.isNull(lastLoc) ? "null" : lastLoc.server + "/" + lastLoc.world
                + " @ (" + String.format("%.1f", lastLoc.x) + "," + String.format("%.1f", lastLoc.y) + "," + String.format("%.1f", lastLoc.z) + ")")
                + " thisServer=" + thisServerName
                + " needsServerRouting=" + needsServerRouting
                + " hasPendingTp=" + hasPendingTp);
        // If the player was offline when the resource world was reset, teleport them to spawn
        long resetTime = AranarthUtils.getLastResourceWorldResetTime();
        if (resetTime > 0 && player.getWorld().getName().startsWith("resource")
                && player.getLastPlayed() < resetTime) {
            player.teleport(new Location(Bukkit.getWorld("spawn"), 0.5, 101, 0.5, 180, 0));
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "teleport.resource_reset_offline")));
        }

        boolean isNewPlayer = false;
        if (!AranarthUtils.hasPlayedBefore(player) || DataSafetyUtils.isPlayerHeld(player.getUniqueId())) {
            // Player is not in this server's memory - try loading from the shared DB first.
            // They may have played on Survival (or the other server) but never joined this one.
            if (!PersistenceUtils.loadJoiningPlayer(player.getUniqueId())) {
                // They are being disconnected, and nothing about them is saved until their data can be read.
                // The blank player only keeps the quit handlers working
                if (!AranarthUtils.hasPlayedBefore(player)) {
                    AranarthUtils.addPlayer(player.getUniqueId(), new AranarthPlayer(player.getName()));
                }
                e.setJoinMessage(null);
                return;
            }
            if (!AranarthUtils.hasPlayedBefore(player)) {
                // Truly new to the network - no data anywhere
                AranarthUtils.addPlayer(player.getUniqueId(), new AranarthPlayer(player.getName()));
                LocalDateTime now = LocalDateTime.now();
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                aranarthPlayer.setFirstJoinDate(now.getMonthValue() + "/" + now.getDayOfMonth() + "/" + now.getYear());
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                player.teleport(new Location(Bukkit.getWorld("spawn"), 0.5, 101, 0.5, 180, 0));
                isNewPlayer = true;
                // Otherwise the other server would not know about this player until they log out
                PersistenceUtils.shareNewPlayer(player.getUniqueId());
            }
        } else if (!player.getName().equals(AranarthUtils.getUsername(player))) {
            // If the player changed their username/it was never resolved
            AranarthUtils.setUsername(player);
        }

        if (Objects.nonNull(AvatarUtils.getCurrentAvatar())) {
            // Called to bind the Avatar's abilities to prevent loss of avatar abilities
            if (AvatarUtils.getCurrentAvatar().getUuid().equals(player.getUniqueId())) {
                // Adds a 2-second delay
                new BukkitRunnable() {
                    @Override
                    public void run() {
                        BendingPlayer bendingPlayer = BendingPlayer.getBendingPlayer(player);
                        if (Objects.nonNull(bendingPlayer)) {
                            player.performCommand("b board");
                            player.performCommand("b board");
                        }
                    }
                }.runTaskLater(AranarthCore.getInstance(), 30);
            }
        }

        // Update conquest/rebellion activity tracking for this player's dominion
        Dominion playerDominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        if (Objects.nonNull(playerDominion)) {
            // Defender logging on during an active conquest, reset their inactivity clock
            if (Objects.nonNull(playerDominion.getConqueredRequest())) {
                playerDominion.setConqueredRequestDefenderLastSeen(System.currentTimeMillis());
                DominionUtils.updateDominion(playerDominion);
            }
            // Conqueror logging on during an active rebellion, reset their inactivity clock
            if (Objects.nonNull(playerDominion.getRebelRequest())) {
                playerDominion.setRebelRequestConquerorLastSeen(System.currentTimeMillis());
                DominionUtils.updateDominion(playerDominion);
            }
            // Besieged or besieger logging on, reset the inactivity clock of their siege
            DominionSiegeUtils.markMemberSeen(playerDominion);
        }

        // Load job data from MySQL for this player
        if (DatabaseManager.isActive()) {
            UUID joinUuid = player.getUniqueId();
            AranarthCore.getInstance().getLogger().info("[Jobs] Dispatching async load for " + player.getName() + " on join");
            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                    () -> PersistenceUtils.loadJobDataForPlayer(joinUuid));
        }

        // Permissions must be applied before nickname check is done
        PermissionUtils.evaluatePlayerPermissions(player);
        // Players who are no longer in architect mode could not change back on their own
        AranarthUtils.removeRevokedGameMode(player);

        if (Objects.nonNull(AvatarUtils.getCurrentAvatar()) && AvatarUtils.getCurrentAvatar().getUuid().equals(player.getUniqueId())) {
            AvatarUtils.logInfo("The Avatar " + AvatarUtils.describe(player.getUniqueId()) + " joined this server");
            PersistenceUtils.applyAvatarBindsOnJoin();
            AvatarUtils.scheduleStateCheck(player.getUniqueId(), "joined the server", null);
        }

        // Clears a player's nickname if they do not have permission for one
        if (!player.hasPermission("aranarth.nick")) {
            if (!AranarthUtils.getNickname(player).equals(player.getName())) {
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                aranarthPlayer.setNickname("");
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "player.nickname_cleared")));
            }
        }

        // Announce this player to the network now that permissions and nickname are finalised.
        if (NetworkManager.isActive()) {
            AranarthPlayer apForNetwork = AranarthUtils.getPlayer(player.getUniqueId());
            NetworkManager.getInstance().publishPlayerJoin(player.getUniqueId(), apForNetwork);
        }
        ChatGameDiscordUtils.payCreditsAfterJoin(player.getUniqueId());
        SmpVisitorUtils.sendWelcome(player);
        // A cross-server arrival teleports afterwards, which applies them again at the destination
        SpawnBoostUtils.applySpawnBoostNextTick(player);
        AranarthiumUtils.applyArmorEffectsNextTick(player);

        if (isCrossServerTransfer && !isSurvivalFallbackLanding) {
            e.setJoinMessage(null);
            PendingTeleport pendingForDiscord = NetworkManager.isActive()
                    ? NetworkManager.getInstance().getPendingTeleport(player.getUniqueId()) : null;
            boolean isLoginRoutingArrival = Objects.nonNull(pendingForDiscord) && pendingForDiscord.isLoginRouting();
            if (!isLoginRoutingArrival) {
                // Suppress DiscordSRV join announcement for server-switch arrivals
                player.addAttachment(AranarthCore.getInstance(), "discordsrv.silentjoin", true);
                if (NetworkManager.isActive()) {
                    NetworkManager.getInstance().markCrossServerJoin(player.getUniqueId());
                }
            } else if (Objects.nonNull(pendingForDiscord) && pendingForDiscord.isJoinAlreadyAnnounced()) {
                // Join was already announced on Survival before routing here; suppress Discord
                // to prevent a duplicate announcement in the chat channel.
                player.addAttachment(AranarthCore.getInstance(), "discordsrv.silentjoin", true);
            }
        } else {
            if (!isNewPlayer) {
                displayMotd(player);
            }
            DateUtils dateUtils = new DateUtils();
            String nameToDisplay;

            if (!AranarthUtils.getNickname(player).isEmpty()) {
                nameToDisplay = "&7" + AranarthUtils.getNickname(player);
            } else {
                nameToDisplay = "&7" + AranarthUtils.getUsername(player);
            }

            String joinMsgStr;
            if (dateUtils.isValentinesDay()) {
                joinMsgStr = ChatUtils.getSpecialJoinMessage(nameToDisplay, SpecialDay.VALENTINES);
            } else if (dateUtils.isEaster()) {
                joinMsgStr = ChatUtils.getSpecialJoinMessage(nameToDisplay, SpecialDay.EASTER);
            } else if (dateUtils.isHalloween()) {
                joinMsgStr = ChatUtils.getSpecialJoinMessage(nameToDisplay, SpecialDay.HALLOWEEN);
            } else if (dateUtils.isChristmas()) {
                joinMsgStr = ChatUtils.getSpecialJoinMessage(nameToDisplay, SpecialDay.CHRISTMAS);
            } else {
                joinMsgStr = ChatUtils.translateToColor("&8[&a+&8] &7" + nameToDisplay);
            }
            if (Lang.isNested(joinMsgStr)) {
                // Holiday messages are rendered per player, so they cannot use the shared join message
                e.setJoinMessage(null);
                Lang.sendToAll(joinMsgStr);
            } else {
                e.setJoinMessage(joinMsgStr);
            }

            // Notify other servers to display the join message and play the join sound
            if (NetworkManager.isActive()) {
                AranarthPlayer apVanishCheck = AranarthUtils.getPlayer(player.getUniqueId());
                if (Objects.isNull(apVanishCheck) || !apVanishCheck.isVanished()) {
                    NetworkManager.getInstance().publishJoinMsg(joinMsgStr, isNewPlayer);
                }
            }
        }

        // Paper has already loaded this server's copy of the inventory, which may not be the player's
        if (NetworkManager.isActive() && isCrossServerTransfer) {
            NetworkManager.getInstance().lockPlayer(player.getUniqueId());
        }

        boolean finalIsNewPlayer = isNewPlayer;
        new BukkitRunnable() {
            @Override
            public void run() {
                // Inject existing remote-server players into this player's tab list.
                NetworkTabManager.syncAllToPlayer(player);

                // Execute any pending cross-server teleport (e.g. player transferred here from SMP
                // to complete a /tp or /tpaccept, or returning from SMP via /survival).
                boolean hadPendingTp = false;
                boolean isLoginRouting = false;
                if (NetworkManager.isActive()) {
                    PendingTeleport pending = NetworkManager.getInstance().getPendingTeleport(player.getUniqueId());
                    if (Objects.nonNull(pending)) {
                        hadPendingTp = true;
                        // The arrival is planned, so the inventory applied below is theirs
                        NetworkManager.getInstance().unlockPlayer(player.getUniqueId());
                        isLoginRouting = pending.isLoginRouting();
                        NetworkManager.getInstance().clearPendingTeleport(player.getUniqueId());

                        // If this transfer requires an inventory swap, reload player data from
                        // the source server (which saved it to MySQL just before transferring)
                        // and apply the stored survival inventory.
                        if (pending.isApplyInventory()) {
                            // Capture this server's balance delta before reloading
                            AranarthPlayer preReloadAp = AranarthUtils.getPlayer(player.getUniqueId());
                            double localDelta = 0.0;
                            if (Objects.nonNull(preReloadAp) && preReloadAp.getBalanceSnapshot() >= 0.0) {
                                localDelta = preReloadAp.getBalance() - preReloadAp.getBalanceSnapshot();
                            }
                            PersistenceUtils.reloadPlayerFromDatabase(player.getUniqueId());
                            PersistenceUtils.reloadPlayerSentinelsFromDatabase(player.getUniqueId());
                            PersistenceUtils.loadPlayerTogglesFromDatabase(player.getUniqueId());
                            // Prevents empty jobs data
                            if (DatabaseManager.isActive()) {
                                AranarthCore.getInstance().getLogger().info("[Jobs] Reloading job data (sync) for "
                                        + player.getName() + " after isApplyInventory reload");
                                PersistenceUtils.loadJobDataForPlayer(player.getUniqueId());
                            }
                            if (localDelta != 0.0) {
                                AranarthPlayer apBalance = AranarthUtils.getPlayer(player.getUniqueId());
                                if (Objects.nonNull(apBalance)) {
                                    double mergedBalance = apBalance.getBalance() + localDelta;
                                    apBalance.setBalance(mergedBalance);
                                    apBalance.setBalanceSnapshot(mergedBalance);
                                }
                            }
                            AranarthPlayer apInv = AranarthUtils.getPlayer(player.getUniqueId());
                            if (Objects.nonNull(apInv) && !apInv.getSurvivalInventory().isEmpty()) {
                                try {
                                    player.getInventory().setContents(
                                            ItemUtils.itemStackArrayFromBase64(apInv.getSurvivalInventory()));
                                } catch (Exception e) {
                                    AranarthCore.getInstance().getLogger().warning(
                                            "[Inv] Failed to apply survival inventory for " + player.getName() + ": " + e.getMessage());
                                    player.getInventory().clear();
                                }
                            } else {
                                // survivaInventory is an empty string, meaning it was never
                                // serialized (default value) or the DB write failed before the
                                // transfer completed (e.g. the player crashed mid-transfer).
                                // Do NOT clear the inventory - doing so would wipe the player's
                                // items (Bukkit's clear() leaves armor slots, producing the
                                // "only armor remained" symptom). Leave Minecraft's native
                                // player data intact and log a warning for diagnosis.
                                AranarthCore.getInstance().getLogger().warning("[Inv] survivaInventory is empty for " + player.getName()
                                        + " on isApplyInventory arrival - skipping clear to protect items (stale pending teleport?)");
                            }
                            if (Objects.nonNull(apInv) && !apInv.getSurvivalEnderChest().isEmpty()) {
                                try {
                                    player.getEnderChest().setContents(
                                            ItemUtils.itemStackArrayFromBase64(apInv.getSurvivalEnderChest()));
                                } catch (Exception e) {
                                    AranarthCore.getInstance().getLogger().warning(
                                            "[Inv] Failed to apply ender chest for " + player.getName() + ": " + e.getMessage());
                                    player.getEnderChest().clear();
                                }
                            }
                            if (Objects.nonNull(apInv)) {
                                // This server's player data has its own maximum health, which may be outdated
                                LifeRip.syncMaxHealth(player);
                                player.setHealth(Math.min(apInv.getSurvivalHealth(), player.getAttribute(Attribute.MAX_HEALTH).getValue()));
                                player.setFoodLevel(apInv.getSurvivalFoodLevel());
                                player.setSaturation(apInv.getSurvivalSaturation());
                                player.setLevel(apInv.getSurvivalExpLevel());
                                player.setExp(apInv.getSurvivalExpProgress());
                                AranarthUtils.applyPotionEffects(player, apInv.getSurvivalEffects());
                            }
                            player.setGameMode(GameMode.SURVIVAL);
                            // If the player's last position on this server was in a non-survival world
                            // (e.g. creative or arena), Minecraft will have restored them there with the
                            // survival inventory we just applied - an inconsistent state. Any pending
                            // teleport to a survival world (e.g. "dominion home") would then trigger
                            // switchInventory(creative-world), wrongly saving the survival items as the
                            // creative inventory. Move the player to survival world spawn via a direct
                            // player.teleport() call (TeleportCause.PLUGIN) so the pending command fires
                            // from a survival-world context. PLUGIN cause is intentional: our
                            // PlayerTeleportBetweenWorldsListener only processes TeleportCause.COMMAND,
                            // so switchInventory is not triggered by this relocation.
                            if (!AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
                                World fallbackWorld = Bukkit.getWorld("spawn");
                                if (Objects.isNull(fallbackWorld)) {
                                    fallbackWorld = Bukkit.getWorld("world");
                                }
                                if (Objects.nonNull(fallbackWorld)) {
                                    player.teleport(new Location(fallbackWorld, 0.5, 101, 0.5, 180, 0));
                                } else {
                                    AranarthCore.getInstance().getLogger().warning("[Inv] Could not find spawn/world to relocate " + player.getName()
                                            + " out of '" + player.getWorld().getName() + "' - pending teleport may corrupt creative/arena inventory");
                                }
                            }
                            // Re-publish with fresh data so remote servers see the correct nickname/rank
                            if (NetworkManager.isActive()) {
                                AranarthPlayer freshAp = AranarthUtils.getPlayer(player.getUniqueId());
                                if (Objects.nonNull(freshAp)) {
                                    NetworkManager.getInstance().publishPlayerJoin(player.getUniqueId(), freshAp);
                                }
                            }
                            // Publish the join announcement when this isApplyInventory transfer was
                            // also a login-routing transfer (player logged off on this server, Velocity
                            // routed them through the other server which suppressed the join message).
                            if (isLoginRouting) {
                                AranarthPlayer apJoin = AranarthUtils.getPlayer(player.getUniqueId());
                                if (Objects.nonNull(apJoin) && !apJoin.isVanished()) {
                                    String routedName = "&7" + AranarthUtils.getNickname(player);
                                    DateUtils routedDateUtils = new DateUtils();
                                    String routedJoinMsg;
                                    if (routedDateUtils.isValentinesDay()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.VALENTINES);
                                    } else if (routedDateUtils.isEaster()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.EASTER);
                                    } else if (routedDateUtils.isHalloween()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.HALLOWEEN);
                                    } else if (routedDateUtils.isChristmas()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.CHRISTMAS);
                                    } else {
                                        routedJoinMsg = ChatUtils.translateToColor("&8[&a+&8] &7" + routedName);
                                    }
                                    for (Player online : Bukkit.getOnlinePlayers()) {
                                        online.sendMessage(ChatUtils.translateToColor(Lang.resolve(online, routedJoinMsg)));
                                    }
                                    if (NetworkManager.isActive()) {
                                        NetworkManager.getInstance().publishJoinMsg(routedJoinMsg, false);
                                    }
                                    PlayerServerJoinListener.this.playJoinSound();
                                }
                            }
                        } else if (hadPendingTp) {
                            // Login routing: player arrived at their final destination via cross-server
                            // routing on login (e.g. last logged off on SMP, routed here from Survival).
                            // No inventory apply needed (Minecraft restores state from player data), but
                            // we DO need to publish a join announcement since the routing server suppressed it.
                            // Skip if joinAlreadyAnnounced: the intermediate server (Survival fallback
                            // landing) already broadcast the join to avoid a duplicate announcement here.
                            if (isLoginRouting && !pending.isJoinAlreadyAnnounced()) {
                                int nonNull = 0;
                                for (ItemStack is : player.getInventory().getContents()) {
                                    if (Objects.nonNull(is)) {
                                        nonNull++;
                                    }
                                }
                                int armorNonNull = 0;
                                for (ItemStack is : player.getInventory().getArmorContents()) {
                                    if (Objects.nonNull(is)) {
                                        armorNonNull++;
                                    }
                                }
                                AranarthCore.getInstance().getLogger().info("[Inv] LoginRouting arrival for "
                                        + player.getName() + " - player.dat inventory: " + nonNull
                                        + " non-null main slot(s), " + armorNonNull + " armor piece(s)."
                                        + (nonNull == 0 ? " WARNING: main inventory is empty - player.dat may be stale." : ""));
                            }
                            if (!pending.isJoinAlreadyAnnounced()) {
                                AranarthPlayer apJoin = AranarthUtils.getPlayer(player.getUniqueId());
                                if (Objects.nonNull(apJoin) && !apJoin.isVanished()) {
                                    String routedName = "&7" + AranarthUtils.getNickname(player);
                                    DateUtils routedDateUtils = new DateUtils();
                                    String routedJoinMsg;
                                    if (routedDateUtils.isValentinesDay()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.VALENTINES);
                                    } else if (routedDateUtils.isEaster()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.EASTER);
                                    } else if (routedDateUtils.isHalloween()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.HALLOWEEN);
                                    } else if (routedDateUtils.isChristmas()) {
                                        routedJoinMsg = ChatUtils.getSpecialJoinMessage(routedName, SpecialDay.CHRISTMAS);
                                    } else {
                                        routedJoinMsg = ChatUtils.translateToColor("&8[&a+&8] &7" + routedName);
                                    }
                                    for (Player online : Bukkit.getOnlinePlayers()) {
                                        if (!online.getUniqueId().equals(player.getUniqueId())) {
                                            online.sendMessage(ChatUtils.translateToColor(Lang.resolve(online, routedJoinMsg)));
                                        }
                                    }
                                    if (NetworkManager.isActive()) {
                                        NetworkManager.getInstance().publishJoinMsg(routedJoinMsg, false);
                                    }
                                    PlayerServerJoinListener.this.playJoinSound();
                                }
                            }
                        }

                        if ("player".equals(pending.getType())) {
                            // TP to wherever the named player currently is
                            Player target = Bukkit.getPlayer(UUID.fromString(pending.getTargetUuid()));
                            if (Objects.nonNull(target)) {
                                AranarthUtils.teleportPlayer(player, player.getLocation(), target.getLocation(),
                                        true, pending.getTitleMain(), pending.getTitleSub(), success -> {
                                        });
                            }
                        } else if ("command".equals(pending.getType())) {
                            // Dispatch a command as if the player ran it on this server. The countdown
                            // already happened on the source server so it is skipped, but every permission
                            // check of the command still applies.
                            AranarthUtils.runWithoutCountdown(player, () -> Bukkit.dispatchCommand(player, pending.getCommand()));
                        } else {
                            // TP to the stored coordinates
                            World w = Bukkit.getWorld(pending.getWorld());
                            if (Objects.nonNull(w)) {
                                Location dest = new Location(w,
                                        pending.getX(), pending.getY(), pending.getZ(),
                                        pending.getYaw(), pending.getPitch());
                                AranarthUtils.teleportPlayer(player, player.getLocation(), dest,
                                        true, pending.getTitleMain(), pending.getTitleSub(), success -> {
                                        });
                            }
                        }
                    }
                }

                // The player logged in to a world that was disabled via /ac disable, or a pending teleport into one was refused
                if (AranarthUtils.isWorldDisabledFor(player, player.getWorld().getName())) {
                    AranarthUtils.evacuateDisabledWorld(player);
                }

                // Reload quest progress from DB so assignments and progress match the source server.
                // Skip when this is a login-routing transfer (player being routed back to the server
                // they last logged off on) - the in-memory data here is already authoritative and
                // the async DB write from the quit event may not have finished yet.
                if (hadPendingTp && !isLoginRouting && DatabaseManager.isActive()) {
                    PersistenceUtils.reloadQuestProgressForPlayer(player.getUniqueId());
                    AranarthCore.getInstance().getLogger().info("[Jobs] Reloading job data (sync) for " + player.getName() + " on cross-server arrival");
                    PersistenceUtils.loadJobDataForPlayer(player.getUniqueId());
                    // Reload the player's dominion in case it was created on the other server
                    PersistenceUtils.reloadDominionForPlayer(player.getUniqueId());
                    // Reload streak and mail so this server has authoritative state from MySQL.
                    // Without this, the source server's claim/clear changes would be invisible here
                    // (stale data from our startup load), and when the player quits from this server,
                    // the stale data would be written back to MySQL - overwriting the correct state.
                    AranarthCore.getInstance().getLogger().info("[XServer] Reloading streak+mail from MySQL for "
                            + player.getName() + " on cross-server arrival");
                    PersistenceUtils.reloadPlayerLoginStreakFromDatabase(player.getUniqueId());
                    PersistenceUtils.reloadPlayerMailFromDatabase(player.getUniqueId());
                }

                // Apply the /back location saved by the source server before transfer.
                if (hadPendingTp && NetworkManager.isActive()) {
                    NetworkManager.getInstance().loadAndApplyCrossServerBack(player.getUniqueId());
                    NetworkManager.getInstance().loadAndApplyCrossServerLastMsg(player.getUniqueId());
                }

                // When arriving via cross-server transfer, force other clients to reload this
                // player's skin and tab entry by briefly hiding then re-showing them.
                if (hadPendingTp) {
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            if (!player.isOnline()) {
                                return;
                            }
                            AranarthPlayer apRefresh = AranarthUtils.getPlayer(player.getUniqueId());
                            boolean isVanished = Objects.nonNull(apRefresh) && apRefresh.isVanished();
                            for (Player other : Bukkit.getOnlinePlayers()) {
                                if (!other.getUniqueId().equals(player.getUniqueId())) {
                                    other.hidePlayer(AranarthCore.getInstance(), player);
                                    // A vanished player stays hidden from anyone who cannot see vanished players
                                    if (!isVanished || other.hasPermission("aranarth.vanish.see")) {
                                        other.showPlayer(AranarthCore.getInstance(), player);
                                    }
                                }
                            }
                            // Also force a tab update for the joining player to see themselves
                            AranarthUtils.updateTab();
                        }
                    }.runTaskLater(AranarthCore.getInstance(), 20L);
                }

                // Restore the player to where they last logged out.
                // If they logged off on this server: teleport them to the saved position.
                // If they logged off on another server: route them there via a pending teleport,
                // which the receiving server will execute on arrival.
                if (!hadPendingTp && Objects.nonNull(lastLoc) && NetworkManager.isActive()) {
                    if (lastLoc.server.equals(NetworkManager.getInstance().getThisServer())) {
                        World w = Bukkit.getWorld(lastLoc.world);
                        if (Objects.nonNull(w)) {
                            Location dest = new Location(
                                    w, lastLoc.x, lastLoc.y, lastLoc.z, lastLoc.yaw, lastLoc.pitch);
                            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                    + " - same-server login; restoring position to " + lastLoc.world
                                    + " @ (" + String.format("%.1f", lastLoc.x) + "," + String.format("%.1f", lastLoc.y) + "," +
                                    String.format("%.1f", lastLoc.z) + ")");
                            new BukkitRunnable() {
                                @Override
                                public void run() {
                                    if (player.isOnline()) {
                                        player.teleport(dest);
                                    }
                                }
                            }.runTaskLater(AranarthCore.getInstance(), 2L);
                        } else {
                            AranarthCore.getInstance().getLogger().warning("[Join] " + player.getName()
                                    + " - same-server login but world '" + lastLoc.world + "' is not loaded; position restore skipped.");
                        }
                    } else {
                        // Unplanned cross-server landing: the player's last known location is on
                        // another server and they arrived here without a pending teleport
                        // (e.g. the source server restarted and Velocity routed them here as a
                        // fallback). Paper loads this server's player.dat before any plugin code
                        // runs, so the player currently holds the wrong inventory.
                        //
                        // The strategy differs by which server we are on:
                        //
                        // On Survival (non-SMP): check MySQL for a fallback snapshot that SMP
                        // writes every 30s. If found, apply it and let the player stay with their
                        // correct SMP items. If not found, route them to SMP if it is online, or
                        // apply the inventory last saved to MySQL if it is not.
                        //
                        // On SMP: the player was last on Survival and Velocity sent them here
                        // instead. Route them back to Survival the same way the original code
                        // did - their last_loc.server = "survival" is authoritative, and
                        // Survival's player.dat holds the correct inventory for that server.
                        // Kicking is NOT safe here: it would leave last_loc.server = "survival"
                        // unchanged, so every reconnect would hit SMP first and loop forever.
                        String sourceServer = lastLoc.server;
                        UUID uuidForAsync = player.getUniqueId();
                        // Until this is resolved the inventory here is not theirs: keep them frozen
                        // and make sure a quit, restart or periodic save never writes it back
                        NetworkManager.getInstance().lockPlayer(uuidForAsync);
                        NetworkManager.getInstance().markNonAuthoritative(uuidForAsync);
                        if (!AranarthCore.isSmpServer()) {
                            // --- Survival side: snapshot check ---
                            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                    + " - unplanned landing from " + sourceServer
                                    + "; checking for fallback snapshot in MySQL.");
                            NetworkManager.getInstance().markFallbackLanding(uuidForAsync);
                            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(), () -> {
                                String loadedSnapJson = DatabaseManager.isActive()
                                        ? DatabaseManager.getInstance().loadTempData(
                                        NetworkManager.KEY_SMP_RESTART_INV + uuidForAsync)
                                        : null;
                                // Read from MySQL rather than relying only on heartbeat messages, which this
                                // server misses if it started up after the source server's last heartbeat
                                boolean sourceOnline = NetworkManager.isActive()
                                        && (DatabaseManager.isActive()
                                        ? NetworkManager.getInstance().isServerOnlineInDatabase(sourceServer)
                                        : NetworkManager.getInstance().isServerOnline(sourceServer));
                                // A snapshot written before SMP's latest startup means SMP has already
                                // come back up since, so route the player there instead of keeping them here.
                                // While SMP is still starting up it cannot be joined, so the snapshot is still needed
                                if (sourceOnline && Objects.nonNull(loadedSnapJson) && isSnapshotFromPreviousRun(loadedSnapJson, sourceServer)) {
                                    DatabaseManager.getInstance().deleteTempData(NetworkManager.KEY_SMP_RESTART_INV + uuidForAsync);
                                    AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                            + " - fallback snapshot predates " + sourceServer + "'s latest startup; discarded.");
                                    loadedSnapJson = null;
                                }
                                String snapJson = loadedSnapJson;
                                Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
                                    if (!player.isOnline()) {
                                        return;
                                    }
                                    if (Objects.nonNull(snapJson)) {
                                        // The player stays here, so this server now holds their inventory
                                        // (the snapshot below, or the existing one if applying it fails)
                                        NetworkManager.getInstance().clearNonAuthoritative(uuidForAsync);
                                        NetworkManager.getInstance().unlockPlayer(uuidForAsync);
                                        // Apply the SMP snapshot so the player has their correct items
                                        try {
                                            JsonObject snap = JsonParser.parseString(snapJson).getAsJsonObject();
                                            // This server's copy of the player is from its own startup load,
                                            // so it is missing anything done on SMP since (homes, balance, etc.).
                                            // Without this, quitting or a restart here writes that stale copy
                                            // back to MySQL and wipes the SMP changes.
                                            boolean rowApplied = snap.has("raw")
                                                    && PersistenceUtils.reloadPlayerFromRow(uuidForAsync, snap.get("raw").getAsString());
                                            reloadFallbackLandingData(uuidForAsync, !rowApplied);
                                            player.getInventory().setContents(
                                                    ItemUtils.itemStackArrayFromBase64(snap.get("inventory").getAsString()));
                                            player.getEnderChest().setContents(
                                                    ItemUtils.itemStackArrayFromBase64(snap.get("enderChest").getAsString()));
                                            LifeRip.syncMaxHealth(player);
                                            if (snap.has("effects")) {
                                                AranarthUtils.applyPotionEffects(player, snap.get("effects").getAsString());
                                            }
                                            if (snap.has("health")) {
                                                double maxHp = player.getAttribute(Attribute.MAX_HEALTH).getValue();
                                                player.setHealth(Math.min(snap.get("health").getAsDouble(), maxHp));
                                            }
                                            if (snap.has("food")) {
                                                player.setFoodLevel(snap.get("food").getAsInt());
                                            }
                                            if (snap.has("saturation")) {
                                                player.setSaturation(snap.get("saturation").getAsFloat());
                                            }
                                            if (snap.has("expLevel")) {
                                                player.setLevel(snap.get("expLevel").getAsInt());
                                            }
                                            if (snap.has("expProgress")) {
                                                player.setExp(snap.get("expProgress").getAsFloat());
                                            }
                                            // Update in-memory AranarthPlayer so the quit listener saves
                                            // the SMP inventory (not the old Survival snapshot) to MySQL.
                                            AranarthPlayer ap = AranarthUtils.getPlayer(uuidForAsync);
                                            if (Objects.nonNull(ap)) {
                                                ap.setSurvivalInventory(snap.get("inventory").getAsString());
                                                ap.setSurvivalEnderChest(snap.get("enderChest").getAsString());
                                                if (snap.has("health")) {
                                                    ap.setSurvivalHealth(player.getHealth());
                                                }
                                                if (snap.has("food")) {
                                                    ap.setSurvivalFoodLevel(player.getFoodLevel());
                                                }
                                                if (snap.has("saturation")) {
                                                    ap.setSurvivalSaturation(player.getSaturation());
                                                }
                                                if (snap.has("expLevel")) {
                                                    ap.setSurvivalExpLevel(player.getLevel());
                                                }
                                                if (snap.has("expProgress")) {
                                                    ap.setSurvivalExpProgress(player.getExp());
                                                }
                                                if (snap.has("effects")) {
                                                    ap.setSurvivalEffects(snap.get("effects").getAsString());
                                                }
                                                AranarthUtils.setPlayer(uuidForAsync, ap);
                                            }
                                            // Paper restored their last position on this server, which may be in a world with another inventory
                                            moveToSurvivalWorld(player);
                                            player.setGameMode(GameMode.SURVIVAL);
                                            // Consume the snapshot (one-use) so it cannot be applied again.
                                            Bukkit.getScheduler().runTaskAsynchronously(AranarthCore.getInstance(),
                                                    () -> DatabaseManager.getInstance().deleteTempData(
                                                            NetworkManager.KEY_SMP_RESTART_INV + uuidForAsync));
                                            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                                    + " - SMP fallback snapshot applied; player landed on "
                                                    + NetworkManager.getInstance().getThisServer()
                                                    + " with SMP inventory.");
                                        } catch (Exception ex) {
                                            // If snapshot application fails, leave the player on Survival
                                            // with the inventory Paper loaded (Survival player.dat). Their
                                            // SMP items remain safe in SMP's player.dat.
                                            AranarthCore.getInstance().getLogger().warning("[Join] " + player.getName()
                                                    + " - failed to apply SMP fallback snapshot: " + ex.getMessage()
                                                    + "; player stays on Survival with existing Survival inventory.");
                                        }
                                    } else {
                                        // No snapshot in MySQL. Two possible causes:
                                        //  a) SMP is healthy - player logged off normally (no shutdown wrote
                                        //     a snapshot). Route them to SMP the same way the original login-
                                        //     routing path did before the snapshot feature was added.
                                        //  b) SMP crashed without writing a snapshot (ungraceful). Routing
                                        //     would fail. Keep the player on Survival.
                                        // Distinguish the two cases using the source server's heartbeat.
                                        if (sourceOnline) {
                                            // SMP is online - route the player there (old behavior).
                                            // Mark joinAlreadyAnnounced so the SMP arrival handler doesn't
                                            // broadcast a second join message.
                                            String velocityTarget = AranarthCore.getInstance().getConfig()
                                                    .getString("network.servers." + sourceServer, sourceServer);
                                            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                                    + " - no snapshot but " + sourceServer + " is online; routing to "
                                                    + velocityTarget + ".");
                                            PendingTeleport pt = new PendingTeleport(
                                                    lastLoc.world, lastLoc.x, lastLoc.y, lastLoc.z,
                                                    lastLoc.yaw, lastLoc.pitch, "", "");
                                            pt.setLoginRouting(true);
                                            pt.setJoinAlreadyAnnounced(true);
                                            NetworkManager.getInstance().setPendingAndTransfer(player, velocityTarget, pt);
                                        } else {
                                            // SMP is offline (crashed or not yet reachable). Keep the player
                                            // on Survival with the inventory last saved to MySQL. The one Paper
                                            // loaded is from their last visit here, and would replace their SMP
                                            // items as soon as they switch servers.
                                            NetworkManager.getInstance().clearNonAuthoritative(uuidForAsync);
                                            NetworkManager.getInstance().unlockPlayer(uuidForAsync);
                                            reloadFallbackLandingData(uuidForAsync, true);
                                            boolean isApplied = applyStoredSurvivalInventory(player);
                                            if (isApplied) {
                                                AranarthUtils.applyPotionEffects(player, AranarthUtils.getPlayer(uuidForAsync).getSurvivalEffects());
                                                moveToSurvivalWorld(player);
                                                player.setGameMode(GameMode.SURVIVAL);
                                            } else {
                                                LifeRip.syncMaxHealth(player);
                                            }
                                            AranarthCore.getInstance().getLogger().warning("[Join] " + player.getName()
                                                    + " - no SMP fallback snapshot found and " + sourceServer + " is offline; player stays on Survival with "
                                                    + (isApplied ? "their inventory from MySQL." : "existing Survival inventory."));
                                        }
                                    }
                                });
                            });
                        } else {
                            // --- SMP side: route back to source server ---
                            // Kicking here would be an infinite loop: last_loc.server = "survival"
                            // means Velocity always tries SMP first, so the player can never land
                            // anywhere else. Route them to their last server instead; from there
                            // they can /smp back once SMP is ready.
                            String velocityTarget = AranarthCore.getInstance().getConfig()
                                    .getString("network.servers." + sourceServer, sourceServer);
                            String locWorld = lastLoc.world;
                            double locX = lastLoc.x, locY = lastLoc.y, locZ = lastLoc.z;
                            float locYaw = lastLoc.yaw, locPitch = lastLoc.pitch;
                            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                    + " - unplanned landing on SMP from " + sourceServer
                                    + "; routing back to " + velocityTarget + " (player.dat on source server is authoritative).");
                            new BukkitRunnable() {
                                @Override
                                public void run() {
                                    if (!player.isOnline()) {
                                        return;
                                    }
                                    if (DatabaseManager.isActive()) {
                                        PersistenceUtils.reloadPlayerFromDatabase(uuidForAsync);
                                        PersistenceUtils.loadPlayerTogglesFromDatabase(uuidForAsync);
                                        PersistenceUtils.loadJobDataForPlayer(uuidForAsync);
                                    }
                                    AranarthCore.getInstance().getLogger().info("[Join] " + player.getName()
                                            + " - routing to " + velocityTarget + " after unplanned SMP landing.");
                                    PendingTeleport pt = new PendingTeleport(
                                            locWorld, locX, locY, locZ, locYaw, locPitch, "", "");
                                    pt.setLoginRouting(true);
                                    NetworkManager.getInstance().setPendingAndTransfer(player, velocityTarget, pt);
                                }
                            }.runTaskLater(AranarthCore.getInstance(), 40L);
                        }
                    }
                }

                // Log survivalInventory state for players arriving from a non-survival world
                // (e.g. creative, arena). These players won't have their survival inventory
                // applied on login, so if it's empty here it will be empty when they /home.
                if (Objects.nonNull(lastLoc) && !AranarthUtils.isSurvivalWorld(lastLoc.world)) {
                    AranarthPlayer apInvCheck = AranarthUtils.getPlayer(player.getUniqueId());
                    if (Objects.nonNull(apInvCheck)) {
                        boolean empty = apInvCheck.getSurvivalInventory().isEmpty();
                        AranarthCore.getInstance().getLogger().info("[Inv] " + player.getName()
                                + " joined from non-survival world '" + lastLoc.world + "': survivalInventory "
                                + (empty ? "EMPTY - will skip clear if they switch to survival"
                                : "set (length=" + apInvCheck.getSurvivalInventory().length() + ")"));
                    }
                }

                // Apply MySQL survival inventory as a recovery fallback for same-server logins.
                // MySQL is kept current by quit-time and periodic snapshots, so it is more
                // reliable than a stale player.dat left by an ungraceful server shutdown.
                if (!hadPendingTp && Objects.nonNull(lastLoc) && NetworkManager.isActive()
                        && lastLoc.server.equals(NetworkManager.getInstance().getThisServer())
                        && AranarthUtils.isSurvivalWorld(lastLoc.world)) {
                    applyStoredSurvivalInventory(player);
                }

                // Anyone not waiting to be routed elsewhere now holds their own inventory
                if (NetworkManager.isActive() && !NetworkManager.getInstance().isNonAuthoritative(player.getUniqueId())) {
                    NetworkManager.getInstance().unlockPlayer(player.getUniqueId());
                }
                // Covers every other arrival, such as joining into a creative or arena world
                if (!NetworkManager.isActive() || !NetworkManager.getInstance().isNonAuthoritative(player.getUniqueId())) {
                    LifeRip.syncMaxHealth(player);
                }

                // Displays a welcome message after the join message
                if (finalIsNewPlayer) {
                    for (Player online : Bukkit.getOnlinePlayers()) {
                        online.sendMessage("");
                        online.sendMessage(ChatUtils.translateToColor("                &6&l-------------------------"));
                        online.sendMessage(ChatUtils.translateToColor(Lang.getFor(online, "join.welcome_1", "player", player.getName())));
                        online.sendMessage(ChatUtils.translateToColor(Lang.getFor(online, "join.welcome_2")));
                        online.sendMessage(ChatUtils.translateToColor("                &6&l-------------------------"));
                        online.sendMessage("");
                    }
                    // Broadcast welcome to other servers in the network
                    if (NetworkManager.isActive()) {
                        NetworkManager.getInstance().publishChat("", "");
                        NetworkManager.getInstance().publishChat("", "                &6&l-------------------------");
                        NetworkManager.getInstance().publishChat("", "                     &7Welcome, &e" + player.getName() + ",");
                        NetworkManager.getInstance().publishChat("", "                    &7to the &6&lRealm of Aranarth!");
                        NetworkManager.getInstance().publishChat("", "                &6&l-------------------------");
                        NetworkManager.getInstance().publishChat("", "");
                    }

                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "join.welcome_rules")));

                    // Give starter kit
                    PlayerInventory inv = player.getInventory();
                    inv.setItem(0, new ItemStack(Material.STONE_SWORD));
                    inv.setItem(1, new ItemStack(Material.STONE_PICKAXE));
                    inv.setItem(2, new ItemStack(Material.STONE_AXE));
                    inv.setItem(3, new ItemStack(Material.STONE_SHOVEL));
                    ItemStack honeyGlazedHam = new HoneyGlazedHam().getItem();
                    honeyGlazedHam.setAmount(16);
                    inv.setItem(4, honeyGlazedHam);
                    inv.setItem(5, new ItemStack(Material.BUNDLE));
                    ItemStack ironArrows = new ArrowIron().getItem();
                    ironArrows.setAmount(16);
                    inv.setItem(6, ironArrows);
                    inv.setItem(7, new Quiver().getItem());
                    inv.setItem(8, new ItemStack(Material.BOW));

                    // Equip leather armor
                    inv.setHelmet(new ItemStack(Material.LEATHER_HELMET));
                    inv.setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
                    inv.setLeggings(new ItemStack(Material.LEATHER_LEGGINGS));
                    inv.setBoots(new ItemStack(Material.LEATHER_BOOTS));
                    inv.setItemInOffHand(new ItemStack(Material.SHIELD));
                }
            }
        }.runTaskLater(AranarthCore.getInstance(), 1L);

        if (finalIsNewPlayer) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                int vol = AranarthUtils.getPlayer(online.getUniqueId()).getJoinSoundVolume();
                if (vol > 0) {
                    online.playSound(online, Sound.UI_TOAST_CHALLENGE_COMPLETE, vol / 100f, 0.8F);
                }
            }
        } else if (!isCrossServerTransfer || isSurvivalFallbackLanding) {
            playJoinSound();
        }
        // Vanish carries over between servers, but being invisible only applies on the server it was set on
        AranarthPlayer apVanished = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.nonNull(apVanished) && apVanished.isVanished()) {
            player.setInvisible(true);
        }
        AranarthUtils.updateTab();
    }

    /**
     * Re-evaluates bending sub-elements once ProjectKorra has finished loading
     * the player's BendingPlayer object. This handles the race condition where
     * evaluatePlayerPermissions runs before the BendingPlayer is available in
     * ONLINE_PLAYERS (either because AranarthCore's listener fires before
     * PKListener's, or because the data was loaded asynchronously from the DB).
     */
    @EventHandler
    public void onBendingPlayerLoad(BendingPlayerLoadEvent e) {
        if (!e.isOnline()) {
            return;
        }
        BendingPlayer bendingPlayer = (BendingPlayer) e.getBendingPlayer();
        Player player = bendingPlayer.getPlayer();
        if (Objects.isNull(player) || !player.isOnline()) {
            return;
        }
        PermissionUtils.restoreOldAvatarElement(player);
        PermissionUtils.updateSubElements(player);

        // Apply active elemental world event permissions now that BendingPlayer is loaded
        WorldEvent activeWorldEvent = AranarthUtils.getActiveWorldEvent();
        if (Objects.nonNull(activeWorldEvent) && activeWorldEvent.isElementalEvent()
                && Objects.nonNull(WorldEventManager.getInstance())) {
            WorldEventManager.getInstance().applyElementalEventToPlayer(player, activeWorldEvent);
        }
    }

    /**
     * Plays a sound effect when a player joins the server.
     */
    private void playJoinSound() {
        new BukkitRunnable() {
            int runs = 0;

            @Override
            public void run() {
                if (runs == 0) {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getJoinSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 1F);
                        }
                    }
                    runs++;
                } else if (runs == 1) {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getJoinSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 1.2F);
                        }
                    }
                    runs++;
                } else {
                    for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                        int vol = AranarthUtils.getPlayer(onlinePlayer.getUniqueId()).getJoinSoundVolume();
                        if (vol > 0) {
                            onlinePlayer.playSound(onlinePlayer, Sound.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE, vol / 100f, 1.6F);
                        }
                    }
                    cancel();
                }
            }
        }.runTaskTimer(AranarthCore.getInstance(), 0, 5); // Runs every 5 ticks
    }

    /**
     * Determines whether the SMP fallback snapshot was written before the source server's most
     * recent startup.
     *
     * @param snapJson The fallback snapshot JSON.
     * @param sourceServer The server the snapshot came from.
     * @return Whether the source server has restarted since the snapshot was written.
     */
    private boolean isSnapshotFromPreviousRun(String snapJson, String sourceServer) {
        try {
            JsonObject snap = JsonParser.parseString(snapJson).getAsJsonObject();
            if (!snap.has("ts")) {
                return false;
            }
            String startedAt = DatabaseManager.getInstance().loadTempData(NetworkManager.KEY_SERVER_STARTED + sourceServer);
            return Objects.nonNull(startedAt) && snap.get("ts").getAsLong() < Long.parseLong(startedAt);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Gives the player the survival inventory, ender chest and stats of their loaded player data.
     *
     * @param player The player.
     * @return True if the stored inventory was applied.
     */
    private boolean applyStoredSurvivalInventory(Player player) {
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        if (Objects.isNull(aranarthPlayer) || aranarthPlayer.getSurvivalInventory().isEmpty()) {
            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName() + " - MySQL inventory restore skipped: snapshot is "
                    + (Objects.isNull(aranarthPlayer) ? "null (no AranarthPlayer)" : "empty"));
            return false;
        }

        boolean isApplied = false;
        try {
            player.getInventory().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getSurvivalInventory()));
            isApplied = true;
            int itemCount = 0;
            for (ItemStack item : player.getInventory().getContents()) {
                if (Objects.nonNull(item)) {
                    itemCount++;
                }
            }
            AranarthCore.getInstance().getLogger().info("[Join] " + player.getName() + " - MySQL inventory restore applied: " + itemCount + " item(s).");
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().warning(
                    "[Inv] Failed to apply survival inventory on login for " + player.getName() + ": " + e.getMessage());
        }

        if (!aranarthPlayer.getSurvivalEnderChest().isEmpty()) {
            try {
                player.getEnderChest().setContents(ItemUtils.itemStackArrayFromBase64(aranarthPlayer.getSurvivalEnderChest()));
            } catch (Exception e) {
                AranarthCore.getInstance().getLogger().warning(
                        "[Inv] Failed to apply ender chest on login for " + player.getName() + ": " + e.getMessage());
            }
        }

        LifeRip.syncMaxHealth(player);
        if (aranarthPlayer.getSurvivalHealth() > 0) {
            player.setHealth(Math.min(aranarthPlayer.getSurvivalHealth(), player.getAttribute(Attribute.MAX_HEALTH).getValue()));
        }
        player.setFoodLevel(aranarthPlayer.getSurvivalFoodLevel());
        player.setSaturation(aranarthPlayer.getSurvivalSaturation());
        player.setLevel(aranarthPlayer.getSurvivalExpLevel());
        player.setExp(aranarthPlayer.getSurvivalExpProgress());
        return isApplied;
    }

    /**
     * Moves the player to spawn if they are in a world with another inventory, such as creative or arena.
     *
     * @param player The player.
     */
    private void moveToSurvivalWorld(Player player) {
        if (AranarthUtils.isSurvivalWorld(player.getWorld().getName())) {
            return;
        }

        World fallbackWorld = Bukkit.getWorld("spawn");
        if (Objects.isNull(fallbackWorld)) {
            fallbackWorld = Bukkit.getWorld("world");
        }
        if (Objects.nonNull(fallbackWorld)) {
            player.teleport(new Location(fallbackWorld, 0.5, 101, 0.5, 180, 0));
        }
    }

    /**
     * Reloads the player's per-player data from MySQL after an unplanned landing on Survival
     * (SMP restarted or crashed), matching what a normal cross-server arrival reloads.
     *
     * @param uuid The UUID of the player.
     * @param reloadPlayerData Whether the AranarthPlayer row itself should also be reloaded from MySQL.
     */
    private void reloadFallbackLandingData(UUID uuid, boolean reloadPlayerData) {
        if (!DatabaseManager.isActive()) {
            return;
        }
        if (reloadPlayerData) {
            PersistenceUtils.reloadPlayerFromDatabase(uuid);
        }
        PersistenceUtils.reloadPlayerSentinelsFromDatabase(uuid);
        PersistenceUtils.loadPlayerTogglesFromDatabase(uuid);
        PersistenceUtils.reloadQuestProgressForPlayer(uuid);
        PersistenceUtils.loadJobDataForPlayer(uuid);
        PersistenceUtils.reloadDominionForPlayer(uuid);
        PersistenceUtils.reloadPlayerLoginStreakFromDatabase(uuid);
        PersistenceUtils.reloadPlayerMailFromDatabase(uuid);
        AranarthCore.getInstance().getLogger().info("[Join] " + uuid
                + " - reloaded player data after unplanned landing (playerRow=" + (reloadPlayerData ? "MySQL" : "snapshot") + ")");
    }
}
