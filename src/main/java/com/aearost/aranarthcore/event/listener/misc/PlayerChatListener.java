package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.commands.council.CommandUser;
import com.aearost.aranarthcore.enums.PrefixStyle;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.event.player.GuiDominionResourcesClick;
import com.aearost.aranarthcore.gui.GuiBlacklistEditor;
import com.aearost.aranarthcore.gui.GuiBrewBook;
import com.aearost.aranarthcore.gui.GuiCreativeItems;
import com.aearost.aranarthcore.gui.GuiDominionPlayerPermissions;
import com.aearost.aranarthcore.gui.GuiDominionRegions;
import com.aearost.aranarthcore.gui.GuiHeads;
import com.aearost.aranarthcore.gui.GuiMarketValue;
import com.aearost.aranarthcore.gui.GuiRecipes;
import com.aearost.aranarthcore.gui.GuiShopLocation;
import com.aearost.aranarthcore.gui.GuiTrade;
import com.aearost.aranarthcore.integration.SecurityHook;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.BlacklistPreset;
import com.aearost.aranarthcore.objects.ChatPrefix;
import com.aearost.aranarthcore.objects.Dominion;
import com.aearost.aranarthcore.objects.DominionPermission;
import com.aearost.aranarthcore.objects.Trade;
import com.aearost.aranarthcore.utils.AfkUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.DiscordUtils;
import com.aearost.aranarthcore.utils.DominionUtils;
import com.aearost.aranarthcore.utils.EmojiUtils;
import com.aearost.aranarthcore.utils.InteractiveChatManager;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.RandomizerUtils;
import com.aearost.aranarthcore.utils.TradeManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Handles formatting chat messages.
 * Based on <a href="https://www.spigotmc.org/threads/editing-message-to-player-from-asyncplayerchatevent.362198/">Spigot URL</a>
 */
public class PlayerChatListener implements Listener {

    private final AranarthCore plugin;

    /**
     * The most interactive keywords turned into components in a single message.
     */
    private static final int MAX_INTERACTIVE_KEYWORDS = 3;

    /**
     * Matches [item], [inv], [ec], [coords], [pos] case-insensitively.
     */
    private static final Pattern INTERACTIVE_PATTERN =
            Pattern.compile("\\[item]|\\[inv]|\\[ec]|\\[coords?]|\\[pos]", Pattern.CASE_INSENSITIVE);

    public PlayerChatListener(AranarthCore plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void chatEvent(AsyncPlayerChatEvent e) {
        Player player = e.getPlayer();
        String message = e.getMessage();

        // Remove a leading period when the message starts with "./" followed by a letter (e.g. "./calendar" - "/calendar")
        boolean isCommandMessage = false;
        if (message.length() >= 3 && message.charAt(0) == '.' && message.charAt(1) == '/' && Character.isLetter(message.charAt(2))) {
            message = message.substring(1);
            isCommandMessage = true;
        }
        // The command is captured before emojis are translated so clicking it types exactly what was sent
        String typedCommand = message.strip();

        // If a Council member is typing a reason in /ac user, handle it first
        if (CommandUser.isAwaitingInput(player.getUniqueId())) {
            e.setCancelled(true);
            CommandUser.handleInput(player, message);
            return;
        }

        // If the player is awaiting a trade money amount, handle it first
        if (TradeManager.isAwaitingPayInput(player.getUniqueId())) {
            e.setCancelled(true);
            TradeManager.clearAwaitingPayInput(player.getUniqueId());
            Trade trade = TradeManager.getTrade(player.getUniqueId());
            if (Objects.isNull(trade)) {
                return;
            }

            if (message.equalsIgnoreCase("cancel")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.cancelled")));
                // Reopen the GUI
                Bukkit.getScheduler().runTask(plugin, () -> new GuiTrade(player, trade).openGui());
                return;
            }

            double amount;
            try {
                amount = Double.parseDouble(message);
            } catch (NumberFormatException ex) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
                Bukkit.getScheduler().runTask(plugin, () -> new GuiTrade(player, trade).openGui());
                return;
            }

            // NaN and Infinity parse fine but would corrupt both balances
            if (!Double.isFinite(amount)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_number")));
                Bukkit.getScheduler().runTask(plugin, () -> new GuiTrade(player, trade).openGui());
                return;
            }
            amount = Math.round(amount * 100) / 100.0;

            if (amount < 0) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "economy.pay_negative")));
                Bukkit.getScheduler().runTask(plugin, () -> new GuiTrade(player, trade).openGui());
                return;
            }

            double finalAmount = amount;
            Bukkit.getScheduler().runTask(plugin, () -> {
                UUID playerUuid = player.getUniqueId();
                trade.setMyMoney(playerUuid, finalAmount);
                trade.resetConfirmations();
                trade.setCompleting(false);
                TradeManager.cancelCompletion(trade);
                if (finalAmount > 0) {
                    TradeManager.startAnimation(trade); // no-op if already running
                } else {
                    TradeManager.stopAnimation(trade);
                }
                TradeManager.updateConfirmButtons(trade);
                new GuiTrade(player, trade).openGui();
                if (TradeManager.isCrossServer(trade) && NetworkManager.isActive()) {
                    NetworkManager.getInstance().publishTradeMoney(playerUuid, trade.getInitiatorUuid(), finalAmount);
                }
            });
            return;
        }

        // If the player is awaiting a brew book search input, handle it first
        if (GuiBrewBook.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiBrewBook.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting a recipes guide search input, handle it first
        if (GuiRecipes.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiRecipes.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting a Creative custom items search input, handle it first
        if (GuiCreativeItems.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiCreativeItems.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting an admin heads search input, handle it first
        if (GuiHeads.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiHeads.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting a market value search input, handle it first
        if (GuiMarketValue.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiMarketValue.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting a shop item search input, handle it first
        if (GuiShopLocation.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiShopLocation.handleSearchInput(player, message);
            return;
        }

        // If the player is awaiting a user-search input for the player permission GUI, handle it first
        if (GuiDominionPlayerPermissions.isAwaitingSearch(player.getUniqueId())) {
            e.setCancelled(true);
            GuiDominionPlayerPermissions.handleSearchInput(player, message);
            return;
        }

        // If the player is typing a hex code for a region's map color, handle it first
        if (GuiDominionRegions.isAwaitingHex(player.getUniqueId())) {
            e.setCancelled(true);
            GuiDominionRegions.handleHexInput(player, message);
            return;
        }

        // If the player is awaiting a blacklist preset rename, handle it
        if (GuiBlacklistEditor.isAwaitingRename(player.getUniqueId())) {
            e.setCancelled(true);
            UUID uuid = player.getUniqueId();
            int renameIndex = GuiBlacklistEditor.getAwaitingRenameIndex(uuid);
            GuiBlacklistEditor.clearAwaitingRename(uuid);

            if (message.equalsIgnoreCase("cancel")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.cancelled")));
                return;
            }

            if (message.contains("&") && !player.hasPermission("aranarth.nick.color")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission_color")));
                GuiBlacklistEditor.setAwaitingRename(uuid, renameIndex);
                return;
            }
            if (message.contains("#") && !player.hasPermission("aranarth.nick.hex")) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission_hex")));
                GuiBlacklistEditor.setAwaitingRename(uuid, renameIndex);
                return;
            }
            if (ChatUtils.stripColorFormatting(message).length() > 30) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gradient.name_too_long")));
                GuiBlacklistEditor.setAwaitingRename(uuid, renameIndex);
                return;
            }
            if (ChatUtils.stripColorFormatting(message).isEmpty()) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gradient.name_empty")));
                GuiBlacklistEditor.setAwaitingRename(uuid, renameIndex);
                return;
            }

            String presetName = message;
            Bukkit.getScheduler().runTask(plugin, () -> {
                AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
                while (ap.getBlacklistPresets().size() <= renameIndex) {
                    ap.getBlacklistPresets().add(new BlacklistPreset("", new ArrayList<>()));
                }
                ap.getBlacklistPresets().get(renameIndex).setName(presetName);
                PersistenceUtils.saveBlacklistPresetsAsync(uuid);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gradient.preset_renamed", "name", ChatUtils.translateToColor(presetName))));
                new GuiBlacklistEditor(player, renameIndex).openGui();
            });
            return;
        }

        // If the player is naming a randomizer preset from the /randomizer GUI, handle it
        if (RandomizerUtils.isAwaitingPresetName(player.getUniqueId())) {
            e.setCancelled(true);
            String presetName = message;
            Bukkit.getScheduler().runTask(plugin, () -> RandomizerUtils.handlePresetNameInput(player, presetName));
            return;
        }

        Dominion dominion = DominionUtils.getPlayerDominion(player.getUniqueId());
        // If resources are actively being claimed by the Dominion, prioritize this above all other chat functionality
        if (Objects.nonNull(dominion)) {
            if (Objects.nonNull(dominion.getBiomeResourcesBeingClaimed())) {
                if (DominionUtils.hasPermission(player, dominion, DominionPermission.RESOURCES)) {
                    e.setCancelled(true);
                    try {
                        int enteredNumber = Integer.parseInt(message);
                        if (enteredNumber <= 0) {
                            throw new NumberFormatException();
                        }

                        if (enteredNumber > dominion.getClaimableResources()) {
                            enteredNumber = dominion.getClaimableResources();
                        }

                        int count = enteredNumber;
                        Biome capturedBiome = dominion.getBiomeResourcesBeingClaimed();
                        // Fallback in case the chunk is unclaimed, or the claim was started on the server
                        // that does not host the dominion
                        if (!DominionUtils.isHostedHere(dominion) || !DominionUtils.getResourceClaimTypes(dominion).contains(capturedBiome)) {
                            throw new NumberFormatException();
                        }

                        // Compute the average yield
                        List<Double> yields = dominion.getClaimFoodYields();
                        int stored = Math.min(count, yields.size());
                        double yieldSum = 0;
                        for (int i = 0; i < stored; i++) {
                            yieldSum += yields.get(i);
                        }
                        yieldSum += (count - stored) * 1.0; // Missing entries default to 100%
                        double avgYield = yieldSum / count;
                        if (stored > 0) {
                            yields.subList(0, stored).clear();
                        }

                        // Deduct and clear state immediately on this thread to prevent a second claim
                        // being started while the main-thread task is still queued.
                        dominion.setClaimableResources(dominion.getClaimableResources() - count);
                        dominion.setBiomeResourcesBeingClaimed(null);
                        DominionUtils.updateDominion(dominion);
                        // Cancel the 10-second auto-cancel timer now that a valid response was received
                        BukkitTask timer = GuiDominionResourcesClick.claimTimerTasks.remove(dominion.getId());
                        if (Objects.nonNull(timer)) {
                            timer.cancel();
                        }
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            QuestUtils.progress(player, QuestTrigger.RESOURCE_CLAIM, "RESOURCE", count);
                            for (int i = 0; i < count; i++) {
                                claimDominionResources(dominion, player, capturedBiome, avgYield);
                            }
                            player.playSound(player, Sound.ENTITY_PLAYER_LEVELUP, 0.5F, 1F);
                        });
                    } catch (NumberFormatException ex) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_invalid_number")));
                        dominion.setBiomeResourcesBeingClaimed(null);
                        BukkitTask timer = GuiDominionResourcesClick.claimTimerTasks.remove(dominion.getId());
                        if (Objects.nonNull(timer)) {
                            timer.cancel();
                        }
                    }
                    return;
                }
            }
        }

        // If another listener already cancelled this event, don't send it to chat
        if (e.isCancelled()) {
            return;
        }

        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());

        // Prevents chat messages from going through if the receiving user has toggled their chat
        List<Player> toRemove = new ArrayList<>();
        Iterator<Player> recipientIterator = e.getRecipients().iterator();
        for (int i = 0; i < e.getRecipients().size(); i++) {
            Player recipient = recipientIterator.next();
            AranarthPlayer recipientAranarthPlayer = AranarthUtils.getPlayer(recipient.getUniqueId());
            if (recipientAranarthPlayer.isTogglingChat()) {
                // Only block non-council messages
                if (!player.hasPermission("aranarth.toggle.bypass")) {
                    toRemove.add(recipient);
                    continue;
                }
            }

            boolean isSenderTheRecipient = player.getDisplayName().equals(recipient.getDisplayName());
            String strippedNickname = ChatUtils.stripColorFormatting(recipientAranarthPlayer.getNickname());
            if (!isSenderTheRecipient && (message.toLowerCase().contains(recipient.getDisplayName().toLowerCase())
                    || message.toLowerCase().contains(strippedNickname.toLowerCase()))) {
                AranarthUtils.playPingSound(recipient);
            }
        }
        e.getRecipients().removeAll(toRemove);

        // Automatically un-afk the player or reset their AFK timer if they type a message
        // Done on the main thread as chat is async and the AFK sampler runs sync
        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> AfkUtils.registerActivity(player));

        if (ChatUtils.isPlayerMuted(player)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.muted")));
            e.setCancelled(true);
            return;
        }

        // Checked after the mute so a muted player is never punished again for messages that are not sent
        if (SecurityHook.isChatBlocked(player, message)) {
            e.setCancelled(true);
            return;
        }

        if (aranarthPlayer.isEmojiEnabled()) {
            message = EmojiUtils.translateEmojis(message);
        }

        // Each recipient sees the prefix in their own prefix styles, while the console, logs, and Discord use the defaults
        ChatPrefix chatPrefix = ChatPrefix.of(player);
        String prefix = chatPrefix.format(PrefixStyle.defaults());
        String chatMessage = ChatUtils.formatChatMessage(player, message);
        // preserve unescaped form for council routing

        e.setCancelled(true);

        // Build the message component, injecting interactive chat keywords where applicable.
        List<UUID> createdSnapshotIds = new ArrayList<>();
        boolean canUseInteractiveChat = player.hasPermission("aranarth.interactivechat")
                && aranarthPlayer.isInteractiveChatEnabled();
        AtomicInteger keywordsUsed = new AtomicInteger();
        boolean isPublicChat = !aranarthPlayer.isInCouncilChat() && !aranarthPlayer.isInDominionChat();
        Component messageComponent;
        if (isPublicChat && ChatUtils.containsSpoiler(message)) {
            messageComponent = buildSpoilerChatComponent(player, aranarthPlayer, message, canUseInteractiveChat,
                    keywordsUsed, createdSnapshotIds);
        } else {
            messageComponent = buildMessageComponent(player, aranarthPlayer, message, "", canUseInteractiveChat,
                    keywordsUsed, createdSnapshotIds);
        }

        // A message that is only a command can be clicked to type that command into the chat box
        if (isCommandMessage) {
            messageComponent = ChatUtils.clickableCommand(messageComponent,
                    ChatUtils.translateToColor("&7Click to type &e" + ChatUtils.stripColorFormatting(typedCommand)), typedCommand, true);
        }

        if (aranarthPlayer.isInCouncilChat()) {
            // Council chat toggle is on - route to council chat once (evaluateCouncilMessage sends to all council members)
            // Pass raw message (no gradient) since council chat is not public chat
            ChatUtils.evaluateCouncilMessage(player, message.split(" "), false);
        } else if (aranarthPlayer.isInDominionChat()) {
            // Dominion chat toggle is on - route to dominion chat
            ChatUtils.evaluateDominionMessage(player, message.split(" "), false);
        } else {
            ChatUtils.sendChatToViewers(e.getRecipients(), chatPrefix, messageComponent);
        }

        if (!aranarthPlayer.isInCouncilChat() && !aranarthPlayer.isInDominionChat()) {
            Bukkit.getConsoleSender().sendMessage(LegacyComponentSerializer.legacySection().deserialize(
                    ChatUtils.translateToColor(prefix + chatMessage)));
        }

        if (!aranarthPlayer.isInCouncilChat() && !aranarthPlayer.isInDominionChat()) {
            DiscordUtils.sendChatMessage(prefix + ChatUtils.formatCodesToDiscordMarkdown(chatMessage));
            // Relay to the other server so its players see public chat
            if (NetworkManager.isActive()) {
                if (!createdSnapshotIds.isEmpty()) {
                    List<InteractiveChatManager.Snapshot> snapshots = createdSnapshotIds.stream()
                            .map(InteractiveChatManager::getSnapshot)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());
                    NetworkManager.getInstance().publishInteractiveChat(chatPrefix, chatMessage, messageComponent, snapshots);
                } else {
                    NetworkManager.getInstance().publishChat(chatPrefix, chatMessage, messageComponent);
                }
            }
        }
    }

    /**
     * Builds a Component for a part of the player's message, using interactive keywords, the player's gradient,
     * or their regular chat formatting.
     *
     * @param rawSegment The part of the message as typed by the player.
     * @param activeCodes The § codes still active from the text before this part, for regular chat formatting.
     */
    private Component buildMessageComponent(Player player, AranarthPlayer ap, String rawSegment, String activeCodes,
            boolean canUseInteractiveChat, AtomicInteger keywordsUsed,
            List<UUID> createdSnapshotIds) {
        if (canUseInteractiveChat && keywordsUsed.get() < MAX_INTERACTIVE_KEYWORDS
                && INTERACTIVE_PATTERN.matcher(rawSegment).find()) {
            return buildInteractiveChatComponent(player, ap, rawSegment, keywordsUsed, createdSnapshotIds);
        }
        // Fall back to standard gradient or plain message building.
        if (ap.isGradientChatEnabled() && !ap.getGradientChatColors().isEmpty()) {
            Component gradient = ChatUtils.buildGradientMessageWithUrls(player, ap.getGradientChatColors(), rawSegment, ap.isGradientChatBold());
            if (Objects.nonNull(gradient)) {
                return gradient;
            }
        }
        return ChatUtils.buildMessageWithUrls(activeCodes + ChatUtils.formatChatMessage(player, rawSegment));
    }

    /**
     * Builds a Component for a message containing ||spoilers||, replacing each one with a placeholder that
     * shows the hidden text when hovered over.
     */
    private Component buildSpoilerChatComponent(Player player, AranarthPlayer ap, String rawMessage,
            boolean canUseInteractiveChat, AtomicInteger keywordsUsed,
            List<UUID> createdSnapshotIds) {
        Component result = Component.empty();
        // The visible text so far, so the colors typed before a spoiler carry on after it
        StringBuilder visibleText = new StringBuilder();

        Matcher matcher = ChatUtils.SPOILER_PATTERN.matcher(rawMessage);
        int lastEnd = 0;
        int spoilerCount = 0;
        // Only the first few spoilers are hidden, the rest are left as typed
        while (spoilerCount < ChatUtils.MAX_SPOILERS_PER_MESSAGE && matcher.find()) {
            spoilerCount++;
            if (matcher.start() > lastEnd) {
                String rawSegment = rawMessage.substring(lastEnd, matcher.start());
                result = result.append(buildMessageComponent(player, ap, rawSegment, activeCodesAfter(player, visibleText),
                        canUseInteractiveChat, keywordsUsed, createdSnapshotIds));
                visibleText.append(rawSegment);
            }
            result = result.append(ChatUtils.buildSpoilerPlaceholder(ChatUtils.formatChatMessage(player, matcher.group(1))));
            lastEnd = matcher.end();
        }

        // Append any remaining text after the last spoiler
        if (lastEnd < rawMessage.length()) {
            result = result.append(buildMessageComponent(player, ap, rawMessage.substring(lastEnd),
                    activeCodesAfter(player, visibleText), canUseInteractiveChat, keywordsUsed, createdSnapshotIds));
        }
        return result;
    }

    /**
     * Provides the § codes still active at the end of the visible text, once formatted with the player's permissions.
     */
    private String activeCodesAfter(Player player, StringBuilder visibleText) {
        if (visibleText.isEmpty()) {
            return "";
        }
        return ChatUtils.getActiveCodes(ChatUtils.formatChatMessage(player, visibleText.toString()));
    }

    /**
     * Builds a Component for the player's message.
     * Snapshot IDs created for interactive keywords are added to {@code createdSnapshotIds}.
     */
    private Component buildInteractiveChatComponent(Player player, AranarthPlayer ap, String rawMessage,
            AtomicInteger keywordsUsed, List<UUID> createdSnapshotIds) {
        String nickname = ap.getNickname().isEmpty() ? player.getName() : ChatUtils.stripColorFormatting(ap.getNickname());
        Location loc = player.getLocation();
        Component result = Component.empty();

        Matcher matcher = INTERACTIVE_PATTERN.matcher(rawMessage);
        int lastEnd = 0;

        // Only the first few keywords become interactive, so one message cannot store dozens of snapshots
        while (keywordsUsed.get() < MAX_INTERACTIVE_KEYWORDS && matcher.find()) {
            keywordsUsed.incrementAndGet();
            // Append the text segment before this keyword
            if (matcher.start() > lastEnd) {
                String rawSegment = rawMessage.substring(lastEnd, matcher.start());
                result = result.append(buildSegment(player, ap, rawSegment));
            }

            String keyword = matcher.group().toLowerCase();
            Component interactiveComp = buildKeywordComponent(player, ap, nickname, loc, keyword, createdSnapshotIds);
            result = result.append(interactiveComp);
            lastEnd = matcher.end();
        }

        // Append any remaining text after the last keyword
        if (lastEnd < rawMessage.length()) {
            String rawSegment = rawMessage.substring(lastEnd);
            result = result.append(buildSegment(player, ap, rawSegment));
        }

        return result;
    }

    /**
     * Formats a plain text segment using the player's chat permissions (gradient or color).
     */
    private Component buildSegment(Player player, AranarthPlayer ap, String rawSegment) {
        if (rawSegment.isEmpty()) {
            return Component.empty();
        }

        if (ap.isGradientChatEnabled() && !ap.getGradientChatColors().isEmpty()) {
            Component gradComp = ChatUtils.buildGradientMessageWithUrls(player, ap.getGradientChatColors(), rawSegment, ap.isGradientChatBold());
            if (Objects.nonNull(gradComp)) {
                return gradComp;
            }
        }

        // Non-gradient
        String formattedSegment = applySegmentFormatting(player, rawSegment);
        return ChatUtils.buildMessageWithUrls(formattedSegment);
    }

    private String applySegmentFormatting(Player player, String segment) {
        if (player.hasPermission("aranarth.chat.hex")) {
            return ChatUtils.translateHexPlayerColor(player, segment, "aranarth.chat.gradient");
        } else if (player.hasPermission("aranarth.chat.color")) {
            String result = ChatUtils.playerColorChat(segment);
            return Objects.nonNull(result) ? result : segment;
        }
        return segment;
    }

    /**
     * Builds the interactive Component for a single keyword ([item], [inv], [ec], [coords]/[pos]).
     * Snapshot IDs created here are added to {@code createdSnapshotIds}.
     */
    private Component buildKeywordComponent(Player player, AranarthPlayer ap, String nickname, Location loc,
            String keyword, List<UUID> createdSnapshotIds) {
        return switch (keyword) {
            case "[item]" -> buildItemComponent(player, nickname, createdSnapshotIds);
            case "[inv]" -> buildInvComponent(player, nickname, createdSnapshotIds);
            case "[ec]" -> buildEcComponent(player, nickname, createdSnapshotIds);
            default -> buildCoordsComponent(nickname, loc); // [coords], [coord], [pos]
        };
    }

    private Component buildItemComponent(Player player, String nickname, List<UUID> createdSnapshotIds) {
        ItemStack held = player.getInventory().getItemInMainHand().clone();
        ItemStack[] items = new ItemStack[]{held.getType().isAir() ? null : held};
        UUID snapshotId = InteractiveChatManager.storeSnapshot(
                player.getUniqueId(), nickname, InteractiveChatManager.SnapshotType.ITEM, items);
        createdSnapshotIds.add(snapshotId);

        String displayName = ChatUtils.translateToColor("&6&l[" + nickname + "'s Item]");
        Component display = LegacyComponentSerializer.legacySection().deserialize(displayName);
        String hoverMsg = ChatUtils.translateToColor("&7Click to view &e" + nickname + "&7's held item");
        return ChatUtils.clickableCommand(display, hoverMsg, "/ichat view " + snapshotId, true);
    }

    private Component buildInvComponent(Player player, String nickname, List<UUID> createdSnapshotIds) {
        ItemStack[] invItems = new ItemStack[41];
        invItems[0] = cloneOrNull(player.getInventory().getHelmet());
        invItems[1] = cloneOrNull(player.getInventory().getChestplate());
        invItems[2] = cloneOrNull(player.getInventory().getLeggings());
        invItems[3] = cloneOrNull(player.getInventory().getBoots());
        invItems[4] = cloneOrNull(player.getInventory().getItemInOffHand());
        for (int i = 0; i < 27; i++) {
            invItems[5 + i] = cloneOrNull(player.getInventory().getItem(9 + i));
        }
        for (int i = 0; i < 9; i++) {
            invItems[32 + i] = cloneOrNull(player.getInventory().getItem(i));
        }
        UUID snapshotId = InteractiveChatManager.storeSnapshot(
                player.getUniqueId(), nickname, InteractiveChatManager.SnapshotType.INV, invItems);
        createdSnapshotIds.add(snapshotId);

        String displayName = ChatUtils.translateToColor("&6&l[" + nickname + "'s Inventory]");
        Component display = LegacyComponentSerializer.legacySection().deserialize(displayName);
        String hoverMsg = ChatUtils.translateToColor("&7Click to view &e" + nickname + "&7's inventory");
        return ChatUtils.clickableCommand(display, hoverMsg, "/ichat view " + snapshotId, true);
    }

    private Component buildEcComponent(Player player, String nickname, List<UUID> createdSnapshotIds) {
        ItemStack[] ecItems = new ItemStack[27];
        for (int i = 0; i < 27; i++) {
            ecItems[i] = cloneOrNull(player.getEnderChest().getItem(i));
        }
        UUID snapshotId = InteractiveChatManager.storeSnapshot(
                player.getUniqueId(), nickname, InteractiveChatManager.SnapshotType.EC, ecItems);
        createdSnapshotIds.add(snapshotId);

        String displayName = ChatUtils.translateToColor("&6&l[" + nickname + "'s Ender Chest]");
        Component display = LegacyComponentSerializer.legacySection().deserialize(displayName);
        String hoverMsg = ChatUtils.translateToColor("&7Click to view &e" + nickname + "&7's ender chest");
        return ChatUtils.clickableCommand(display, hoverMsg, "/ichat view " + snapshotId, true);
    }

    private Component buildCoordsComponent(String nickname, Location loc) {
        String worldName = Objects.nonNull(loc.getWorld()) ? loc.getWorld().getName() : "unknown";
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();

        String displayName = ChatUtils.translateToColor("&b&l[" + nickname + "'s Coords]");
        Component display = LegacyComponentSerializer.legacySection().deserialize(displayName);

        String hoverMsg = ChatUtils.translateToColor(
                "&7X: &e" + x + " &7Y: &e" + y + " &7Z: &e" + z + "\n&7World: &e" + worldName);
        Component hover = LegacyComponentSerializer.legacySection().deserialize(hoverMsg);

        return display
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.suggestCommand("/tp " + x + " " + y + " " + z));
    }

    private static ItemStack cloneOrNull(ItemStack item) {
        return (Objects.nonNull(item) && !item.getType().isAir()) ? item.clone() : null;
    }

    /**
     * Claims the resources of the Dominion for the given biome.
     *
     * @param dominion The Dominion.
     * @param player The player claiming the resources.
     * @param biome The biome whose resources should be distributed.
     */
    private void claimDominionResources(Dominion dominion, Player player, Biome biome, double yieldMultiplier) {
        List<ItemStack> resourcesToClaim = DominionUtils.getResourcesByDominionAndBiome(dominion, biome, yieldMultiplier);
        Location loc = player.getLocation();
        for (ItemStack resource : resourcesToClaim) {
            HashMap<Integer, ItemStack> remainder = player.getInventory().addItem(resource);
            if (!remainder.isEmpty()) {
                loc.getWorld().dropItemNaturally(loc, remainder.get(0));
            }
        }
        int yieldPct = (int) Math.round(yieldMultiplier * 100);
        String yieldColor = yieldPct >= 80 ? "&a" : yieldPct >= 50 ? "&e" : "&c";
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "dominion.resources_added", "color", yieldColor, "yield", yieldPct)));
    }
}
