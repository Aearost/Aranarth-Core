package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.gui.GuiHolder;
import com.aearost.aranarthcore.gui.GuiTrade;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Trade;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Manages pending trade invites, active trades, and trade lifecycle tasks.
 */
public class TradeManager {

    public static final int PAY_LEFT = 2;  // My money
    public static final int PAY_RIGHT = 6;  // Their money
    public static final int CONFIRM_SLOT = 47;
    public static final int CANCEL_SLOT = 49;
    public static final int STATUS_OTHER_SLOT = 51;

    private static final Map<UUID, UUID> pendingInvites = new HashMap<>();
    private static final Map<UUID, UUID> pendingCrossServerInvites = new HashMap<>();
    private static final Map<UUID, Trade> activeTrades = new HashMap<>();
    private static final Set<UUID> crossServerTrades = new HashSet<>();
    private static final Set<UUID> awaitingPayInput = new HashSet<>();
    private static final Map<UUID, BukkitTask> animationTasks = new HashMap<>();
    private static final Map<UUID, Boolean> animationToggle = new HashMap<>();
    private static final Map<UUID, List<BukkitTask>> completionTasks = new HashMap<>();
    // Cross-server trades whose initiator side is held in escrow while the target's server commits
    private static final Map<UUID, PendingCommit> pendingCommits = new HashMap<>();
    private static final long COMMIT_TIMEOUT_TICKS = 20L * 60;

    /**
     * The initiator's offer, taken out of their hands while the target's server decides the trade.
     */
    private record PendingCommit(UUID initiatorUuid, UUID targetUuid, ItemStack[] initiatorItems,
            double initiatorMoney, BukkitTask timeout) {
    }

    private TradeManager() {
    }

    public static void addInvite(UUID invitee, UUID inviter) {
        pendingInvites.put(invitee, inviter);
    }

    public static UUID getInviter(UUID invitee) {
        return pendingInvites.get(invitee);
    }

    public static boolean hasInviteFrom(UUID invitee, UUID inviter) {
        return inviter.equals(pendingInvites.get(invitee));
    }

    public static void removeInvite(UUID invitee) {
        pendingInvites.remove(invitee);
    }

    public static void addCrossServerInvite(UUID invitee, UUID inviter) {
        pendingCrossServerInvites.put(invitee, inviter);
    }

    public static boolean hasCrossServerInviteFrom(UUID invitee, UUID inviter) {
        return inviter.equals(pendingCrossServerInvites.get(invitee));
    }

    public static void removeCrossServerInvite(UUID invitee) {
        pendingCrossServerInvites.remove(invitee);
    }

    public static boolean isInTrade(UUID uuid) {
        return activeTrades.containsKey(uuid);
    }

    public static Trade getTrade(UUID uuid) {
        return activeTrades.get(uuid);
    }

    public static void registerTrade(Trade trade) {
        activeTrades.put(trade.getInitiatorUuid(), trade);
        activeTrades.put(trade.getTargetUuid(), trade);
    }

    /**
     * Removes trade from all maps and stops associated tasks.
     */
    public static void unregisterTrade(Trade trade) {
        activeTrades.remove(trade.getInitiatorUuid());
        activeTrades.remove(trade.getTargetUuid());
        crossServerTrades.remove(trade.getInitiatorUuid());
        stopAnimation(trade);
        cancelCompletion(trade);
    }

    /**
     * Marks this trade as spanning two different servers.
     */
    public static void markCrossServer(Trade trade) {
        crossServerTrades.add(trade.getInitiatorUuid());
    }

    /**
     * Returns true if this trade involves a player on a different server.
     */
    public static boolean isCrossServer(Trade trade) {
        return crossServerTrades.contains(trade.getInitiatorUuid());
    }

    public static void setAwaitingPayInput(UUID uuid) {
        awaitingPayInput.add(uuid);
    }

    public static boolean isAwaitingPayInput(UUID uuid) {
        return awaitingPayInput.contains(uuid);
    }

    public static void clearAwaitingPayInput(UUID uuid) {
        awaitingPayInput.remove(uuid);
    }

    public static void startAnimation(Trade trade) {
        UUID key = trade.getInitiatorUuid();
        if (animationTasks.containsKey(key)) {
            return;
        }
        animationToggle.put(key, false);
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(AranarthCore.getInstance(), () -> {
            boolean toggle = animationToggle.getOrDefault(key, false);
            animationToggle.put(key, !toggle);
            refreshPaySlots(trade, toggle);
        }, 0L, 10L);
        animationTasks.put(key, task);
    }

    public static void stopAnimation(Trade trade) {
        UUID key = trade.getInitiatorUuid();
        BukkitTask task = animationTasks.remove(key);
        if (Objects.nonNull(task)) {
            task.cancel();
        }
        animationToggle.remove(key);
    }

    private static void refreshPaySlots(Trade trade, boolean showFilled) {
        AranarthPlayer initiatorAp = AranarthUtils.getPlayer(trade.getInitiatorUuid());
        AranarthPlayer targetAp = AranarthUtils.getPlayer(trade.getTargetUuid());
        String initiatorNick = Objects.nonNull(initiatorAp) ? initiatorAp.getNickname() : "Unknown";
        String targetNick = Objects.nonNull(targetAp) ? targetAp.getNickname() : "Unknown";

        Player initiator = Bukkit.getPlayer(trade.getInitiatorUuid());
        if (isTradeGuiOpen(initiator)) {
            Inventory inv = initiator.getOpenInventory().getTopInventory();
            inv.setItem(PAY_LEFT, buildPayItem(initiator, trade.getMyMoney(trade.getInitiatorUuid()), true, showFilled, null));
            inv.setItem(PAY_RIGHT, buildPayItem(initiator, trade.getMyMoney(trade.getTargetUuid()), false, showFilled, targetNick));
        }
        Player target = Bukkit.getPlayer(trade.getTargetUuid());
        if (isTradeGuiOpen(target)) {
            Inventory inv = target.getOpenInventory().getTopInventory();
            inv.setItem(PAY_LEFT, buildPayItem(target, trade.getMyMoney(trade.getTargetUuid()), true, showFilled, null));
            inv.setItem(PAY_RIGHT, buildPayItem(target, trade.getMyMoney(trade.getInitiatorUuid()), false, showFilled, initiatorNick));
        }
    }

    /**
     * Reads the 12 left-offer GUI slots into trade.getMyItems(player).
     */
    public static void syncLeftSlots(Player player, Trade trade) {
        if (!isTradeGuiOpen(player)) {
            return;
        }
        Inventory inv = player.getOpenInventory().getTopInventory();
        ItemStack[] myItems = trade.getMyItems(player.getUniqueId());
        for (int i = 0; i < 12; i++) {
            ItemStack item = inv.getItem(leftIndexToGuiSlot(i));
            myItems[i] = (Objects.nonNull(item) && !item.getType().isAir()) ? item.clone() : null;
        }
    }

    /**
     * Pushes changedPlayer's current offer into the other player's right-side GUI slots.
     */
    public static void updateOtherRightSlots(Trade trade, UUID changedPlayer) {
        UUID otherUuid = trade.getOther(changedPlayer);
        Player other = Bukkit.getPlayer(otherUuid);
        ItemStack[] changedItems = trade.getMyItems(changedPlayer);

        if (isTradeGuiOpen(other)) {
            // Same-server: update the other player's right GUI directly
            Inventory inv = other.getOpenInventory().getTopInventory();
            for (int i = 0; i < 12; i++) {
                inv.setItem(rightIndexToGuiSlot(i), Objects.nonNull(changedItems[i]) ? changedItems[i] : buildRightOfferFillerItem());
            }
        } else if (isCrossServer(trade) && NetworkManager.isActive()) {
            // Cross-server: publish item update to the other server
            NetworkManager.getInstance().publishTradeItems(changedPlayer, trade.getInitiatorUuid(), changedItems);
        }
    }

    /**
     * Updates confirm, cancel/modify, and other-status slots for all local participants.
     */
    public static void updateConfirmButtons(Trade trade) {
        Player initiator = Bukkit.getPlayer(trade.getInitiatorUuid());
        Player target = Bukkit.getPlayer(trade.getTargetUuid());
        if (isTradeGuiOpen(initiator)) {
            Inventory inv = initiator.getOpenInventory().getTopInventory();
            inv.setItem(CONFIRM_SLOT, buildConfirmItem(initiator,
                    trade.isMyConfirmed(trade.getInitiatorUuid()), trade.isCompleting()));
            inv.setItem(CANCEL_SLOT, buildCancelAreaItem(initiator, trade));
            inv.setItem(STATUS_OTHER_SLOT, buildOtherStatusItem(initiator, trade));
        }
        if (isTradeGuiOpen(target)) {
            Inventory inv = target.getOpenInventory().getTopInventory();
            inv.setItem(CONFIRM_SLOT, buildConfirmItem(target,
                    trade.isMyConfirmed(trade.getTargetUuid()), trade.isCompleting()));
            inv.setItem(CANCEL_SLOT, buildCancelAreaItem(target, trade));
            inv.setItem(STATUS_OTHER_SLOT, buildOtherStatusItem(target, trade));
        }
    }

    /**
     * Schedules the 3-second completion countdown.
     */
    public static void scheduleCompletion(Trade trade) {
        cancelCompletion(trade);
        UUID key = trade.getInitiatorUuid();
        List<BukkitTask> tasks = Arrays.asList(
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(),
                        () -> playCompletionPing(trade)),
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                    playCompletionPing(trade);
                    setCompletionAnimationSlots(trade, Material.YELLOW_TERRACOTTA);
                }, 20L),
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                    playCompletionPing(trade);
                    setCompletionAnimationSlots(trade, Material.RED_TERRACOTTA);
                }, 40L),
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                        () -> executeTrade(trade), 60L)
        );
        completionTasks.put(key, tasks);
    }

    /**
     * Schedules the visual countdown animation on the non-initiator's server (cross-server trades).
     */
    public static void scheduleCompletionAnimation(Trade trade) {
        cancelCompletion(trade);
        UUID key = trade.getInitiatorUuid();
        List<BukkitTask> tasks = Arrays.asList(
                Bukkit.getScheduler().runTask(AranarthCore.getInstance(),
                        () -> playCompletionPing(trade)),
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                        () -> setCompletionAnimationSlots(trade, Material.YELLOW_TERRACOTTA), 20L),
                Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(),
                        () -> setCompletionAnimationSlots(trade, Material.RED_TERRACOTTA), 40L)
        );
        completionTasks.put(key, tasks);
    }

    /**
     * Swaps slots 47 and 51 to the given terracotta material for all local participants.
     */
    private static void setCompletionAnimationSlots(Trade trade, Material material) {
        for (UUID uuid : List.of(trade.getInitiatorUuid(), trade.getTargetUuid())) {
            Player p = Bukkit.getPlayer(uuid);
            if (!isTradeGuiOpen(p)) {
                continue;
            }
            Inventory inv = p.getOpenInventory().getTopInventory();
            ItemStack confirm = inv.getItem(CONFIRM_SLOT);
            if (Objects.nonNull(confirm) && confirm.getType() != Material.AIR) {
                confirm.setType(material);
                inv.setItem(CONFIRM_SLOT, confirm);
            }
            ItemStack status = inv.getItem(STATUS_OTHER_SLOT);
            if (Objects.nonNull(status) && status.getType() != Material.AIR) {
                status.setType(material);
                inv.setItem(STATUS_OTHER_SLOT, status);
            }
        }
    }

    public static void cancelCompletion(Trade trade) {
        List<BukkitTask> tasks = completionTasks.remove(trade.getInitiatorUuid());
        if (Objects.nonNull(tasks)) {
            tasks.forEach(BukkitTask::cancel);
        }
    }

    private static void playCompletionPing(Trade trade) {
        Player initiator = Bukkit.getPlayer(trade.getInitiatorUuid());
        if (Objects.nonNull(initiator)) {
            initiator.playSound(initiator, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.5F);
        }
        Player target = Bukkit.getPlayer(trade.getTargetUuid());
        if (Objects.nonNull(target)) {
            target.playSound(target, Sound.BLOCK_NOTE_BLOCK_PLING, 1.0F, 1.5F);
        }
    }

    private static void executeTrade(Trade trade) {
        if (!isInTrade(trade.getInitiatorUuid())) {
            return; // Already cancelled
        }

        Player initiator = Bukkit.getPlayer(trade.getInitiatorUuid());
        Player target = Bukkit.getPlayer(trade.getTargetUuid());
        boolean crossServer = isCrossServer(trade);

        // Final sync from GUIs (local players only)
        if (Objects.nonNull(initiator)) {
            syncLeftSlots(initiator, trade);
        }
        if (Objects.nonNull(target)) {
            syncLeftSlots(target, trade);
        }

        double initiatorMoney = trade.getMyMoney(trade.getInitiatorUuid());
        double targetMoney = trade.getMyMoney(trade.getTargetUuid());

        AranarthPlayer initiatorAp = AranarthUtils.getPlayer(trade.getInitiatorUuid());
        AranarthPlayer targetAp = AranarthUtils.getPlayer(trade.getTargetUuid());

        if (!isValidMoney(initiatorMoney) || !isValidMoney(targetMoney)) {
            cancelTrade(trade, trade.getInitiatorUuid());
            return;
        }

        if (crossServer) {
            beginCrossServerCommit(trade, initiator, initiatorAp, initiatorMoney, targetMoney);
            return;
        }

        // Balance validation (both players are on this server)
        if (initiatorMoney > 0 && Objects.nonNull(initiatorAp) && initiatorAp.getBalance() < initiatorMoney) {
            unregisterTrade(trade);
            if (Objects.nonNull(initiator)) {
                initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.not_enough_money")));
                returnItemsToPlayer(initiator, trade.getMyItems(trade.getInitiatorUuid()));
                initiator.closeInventory();
            }
            if (Objects.nonNull(target)) {
                target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "trade.cancelled_money",
                        "player", initiatorAp.getNickname())));
                returnItemsToPlayer(target, trade.getMyItems(trade.getTargetUuid()));
                target.closeInventory();
            } else if (crossServer && NetworkManager.isActive()) {
                String nick = Objects.nonNull(initiatorAp) ? initiatorAp.getNickname() : trade.getInitiatorUuid().toString();
                NetworkManager.getInstance().publishTradeCancel(trade.getInitiatorUuid(),
                        trade.getInitiatorUuid(), nick);
            }
            return;
        }
        if (targetMoney > 0 && Objects.nonNull(targetAp) && targetAp.getBalance() < targetMoney) {
            unregisterTrade(trade);
            if (Objects.nonNull(target)) {
                target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "trade.not_enough_money")));
                returnItemsToPlayer(target, trade.getMyItems(trade.getTargetUuid()));
                target.closeInventory();
            }
            if (Objects.nonNull(initiator)) {
                initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.cancelled_money",
                        "player", targetAp.getNickname())));
                returnItemsToPlayer(initiator, trade.getMyItems(trade.getInitiatorUuid()));
                initiator.closeInventory();
            }
            return;
        }

        // Snapshot items before unregistering
        ItemStack[] toInitiator = cloneItemArray(trade.getOtherItems(trade.getInitiatorUuid()));
        ItemStack[] toTarget = cloneItemArray(trade.getOtherItems(trade.getTargetUuid()));

        // Record market value data from this trade
        boolean initiatorHasItems = !isEmptyOffer(toTarget); // toTarget = initiator's items
        boolean targetHasItems = !isEmptyOffer(toInitiator);  // toInitiator = target's items
        if (targetHasItems) {
            double price = initiatorMoney > 0 ? initiatorMoney : computeFullyKnownValue(toTarget);
            if (price > 0) {
                TradeMarketUtils.recordTradeTransaction(toInitiator, price);
            }
        }
        if (initiatorHasItems) {
            double price = targetMoney > 0 ? targetMoney : computeFullyKnownValue(toInitiator);
            if (price > 0) {
                TradeMarketUtils.recordTradeTransaction(toTarget, price);
            }
        }

        unregisterTrade(trade);

        // Same-server - apply balances for both players
        if (initiatorMoney != 0 || targetMoney != 0) {
            if (Objects.nonNull(initiatorAp)) {
                initiatorAp.setBalance(initiatorAp.getBalance() - initiatorMoney + targetMoney);
            }
            if (Objects.nonNull(targetAp)) {
                targetAp.setBalance(targetAp.getBalance() - targetMoney + initiatorMoney);
            }
            PersistenceUtils.saveAranarthPlayerImmediately(trade.getInitiatorUuid());
            PersistenceUtils.saveAranarthPlayerImmediately(trade.getTargetUuid());
        }
        if (Objects.nonNull(initiator)) {
            giveItems(initiator, toInitiator);
            initiator.closeInventory();
            initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.completed")));
            initiator.playSound(initiator, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.2F);
        }
        if (Objects.nonNull(target)) {
            giveItems(target, toTarget);
            target.closeInventory();
            target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "trade.completed")));
            target.playSound(target, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.2F);
        }
    }

    /**
     * First half of a cross-server trade, run on the initiator's server. The initiator's items and
     * money are taken into escrow, and the target's server is asked to commit the trade only if both
     * offers are still exactly what each player agreed to. Nothing is given to the initiator until
     * the target's server reports back what it actually took from the target.
     */
    private static void beginCrossServerCommit(Trade trade, Player initiator, AranarthPlayer initiatorAp,
            double initiatorMoney, double targetMoney) {
        if (Objects.isNull(initiatorAp) || !isTradeGuiOpen(initiator) || !NetworkManager.isActive()) {
            cancelTrade(trade, trade.getInitiatorUuid());
            return;
        }
        if (initiatorAp.getBalance() < initiatorMoney) {
            cancelTrade(trade, trade.getInitiatorUuid());
            initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.not_enough_money")));
            return;
        }

        ItemStack[] initiatorItems = cloneItemArray(trade.getMyItems(trade.getInitiatorUuid()));
        ItemStack[] expectedTargetItems = cloneItemArray(trade.getMyItems(trade.getTargetUuid()));

        // Take the initiator's side into escrow. The trade is unregistered first so closing the GUI
        // does not hand the offered items back.
        unregisterTrade(trade);
        Inventory inv = initiator.getOpenInventory().getTopInventory();
        for (int i = 0; i < 12; i++) {
            inv.setItem(leftIndexToGuiSlot(i), null);
        }
        initiator.closeInventory();
        if (initiatorMoney > 0) {
            applyBalanceDelta(trade.getInitiatorUuid(), -initiatorMoney);
        }

        UUID commitId = UUID.randomUUID();
        BukkitTask timeout = Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            PendingCommit expired = pendingCommits.remove(commitId);
            if (Objects.nonNull(expired)) {
                AranarthCore.getInstance().getLogger().warning("Cross-server trade " + commitId
                        + " got no reply from the other server, refunding " + expired.initiatorUuid());
                refundEscrow(expired, null);
            }
        }, COMMIT_TIMEOUT_TICKS);
        pendingCommits.put(commitId, new PendingCommit(trade.getInitiatorUuid(), trade.getTargetUuid(),
                initiatorItems, initiatorMoney, timeout));

        NetworkManager.getInstance().publishTradeExecute(commitId, trade.getInitiatorUuid(), initiatorItems,
                initiatorMoney, expectedTargetItems, targetMoney);
    }

    /**
     * Gives the escrowed offer back to the initiator after the target's server refused the trade.
     */
    private static void refundEscrow(PendingCommit pending, String otherNick) {
        if (pending.initiatorMoney() > 0) {
            applyBalanceDelta(pending.initiatorUuid(), pending.initiatorMoney());
        }
        Player initiator = Bukkit.getPlayer(pending.initiatorUuid());
        if (Objects.nonNull(initiator)) {
            giveItems(initiator, pending.initiatorItems());
            String nick = Objects.nonNull(otherNick) ? otherNick : "?";
            initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.cancelled_other", "player", nick)));
        } else {
            logUndeliveredItems(pending.initiatorUuid(), pending.initiatorItems(), "refund");
        }
    }

    /**
     * Second half of a cross-server trade, run on the initiator's server once the target's server
     * has either committed or refused the trade.
     */
    public static void onRemoteTradeResult(UUID commitId, boolean success, ItemStack[] itemsForInitiator,
            double targetMoney, String targetNick) {
        PendingCommit pending = pendingCommits.remove(commitId);
        if (Objects.isNull(pending)) {
            if (success) {
                // The escrow was already refunded after the timeout, so the initiator must not also be paid
                AranarthCore.getInstance().getLogger().severe("Cross-server trade " + commitId
                        + " completed after its timeout, the initiator was already refunded. Check for duplicated items");
            }
            return;
        }
        pending.timeout().cancel();

        if (!success) {
            refundEscrow(pending, targetNick);
            return;
        }

        if (isValidMoney(targetMoney) && targetMoney > 0) {
            applyBalanceDelta(pending.initiatorUuid(), targetMoney);
        }

        // Record market value data from this trade
        if (!isEmptyOffer(itemsForInitiator)) {
            double price = pending.initiatorMoney() > 0 ? pending.initiatorMoney() : computeFullyKnownValue(pending.initiatorItems());
            if (price > 0) {
                TradeMarketUtils.recordTradeTransaction(itemsForInitiator, price);
            }
        }
        if (!isEmptyOffer(pending.initiatorItems())) {
            double price = targetMoney > 0 ? targetMoney : computeFullyKnownValue(itemsForInitiator);
            if (price > 0) {
                TradeMarketUtils.recordTradeTransaction(pending.initiatorItems(), price);
            }
        }

        Player initiator = Bukkit.getPlayer(pending.initiatorUuid());
        if (Objects.nonNull(initiator)) {
            giveItems(initiator, itemsForInitiator);
            initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.completed")));
            initiator.playSound(initiator, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.2F);
        } else {
            logUndeliveredItems(pending.initiatorUuid(), itemsForInitiator, "completed trade");
        }
    }

    /**
     * Logs items that could not be handed to a player who left mid-trade, so staff can restore them.
     */
    private static void logUndeliveredItems(UUID uuid, ItemStack[] items, String reason) {
        if (isEmptyOffer(items)) {
            return;
        }
        try {
            AranarthCore.getInstance().getLogger().severe("Could not deliver " + reason + " items to offline player "
                    + uuid + ", restore manually: " + ItemUtils.itemStackArrayToBase64(items));
        } catch (Exception e) {
            AranarthCore.getInstance().getLogger().severe("Could not deliver " + reason + " items to offline player "
                    + uuid + " and could not serialize them: " + e.getMessage());
        }
    }

    /**
     * Changes a player's balance and keeps the other server's copy in step.
     */
    private static void applyBalanceDelta(UUID uuid, double delta) {
        AranarthPlayer ap = AranarthUtils.getPlayer(uuid);
        if (Objects.isNull(ap)) {
            return;
        }
        ap.setBalance(ap.getBalance() + delta);
        AranarthUtils.setPlayer(uuid, ap);
        PersistenceUtils.saveAranarthPlayerImmediately(uuid);
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishBalanceAdjust(uuid, delta);
        }
    }

    /**
     * Whether a trade money amount is a real, non-negative number.
     */
    public static boolean isValidMoney(double amount) {
        return Double.isFinite(amount) && amount >= 0;
    }

    /**
     * Whether two offers hold exactly the same items in the same slots.
     */
    private static boolean offersMatch(ItemStack[] a, ItemStack[] b) {
        for (int i = 0; i < 12; i++) {
            ItemStack x = i < a.length ? a[i] : null;
            ItemStack y = i < b.length ? b[i] : null;
            boolean xEmpty = Objects.isNull(x) || x.getType().isAir();
            boolean yEmpty = Objects.isNull(y) || y.getType().isAir();
            if (xEmpty != yEmpty) {
                return false;
            }
            if (!xEmpty && !x.equals(y)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Cancels a trade, returns all offered items to each local player, and closes both GUIs.
     */
    public static void cancelTrade(Trade trade, UUID cancellerUuid) {
        boolean wasCrossServer = isCrossServer(trade);
        unregisterTrade(trade);

        Player initiator = Bukkit.getPlayer(trade.getInitiatorUuid());
        Player target = Bukkit.getPlayer(trade.getTargetUuid());

        AranarthPlayer cancellerAp = AranarthUtils.getPlayer(cancellerUuid);
        String cancellerNick = Objects.nonNull(cancellerAp) ? cancellerAp.getNickname() : "Unknown";

        if (Objects.nonNull(initiator)) {
            returnItemsToPlayer(initiator, trade.getMyItems(trade.getInitiatorUuid()));
            if (cancellerUuid.equals(trade.getInitiatorUuid())) {
                initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.cancelled_self")));
            } else {
                initiator.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(initiator, "trade.cancelled_other", "player", cancellerNick)));
            }
            initiator.closeInventory();
        }
        if (Objects.nonNull(target)) {
            returnItemsToPlayer(target, trade.getMyItems(trade.getTargetUuid()));
            if (cancellerUuid.equals(trade.getTargetUuid())) {
                target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "trade.cancelled_self")));
            } else {
                target.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(target, "trade.cancelled_other", "player", cancellerNick)));
            }
            target.closeInventory();
        }

        // Notify the remote server if this was a cross-server trade
        if (wasCrossServer && NetworkManager.isActive()) {
            NetworkManager.getInstance().publishTradeCancel(
                    trade.getInitiatorUuid(), cancellerUuid, cancellerNick);
        }
    }

    /**
     * Called on the invitee's server when a cross-server invite arrives.
     */
    public static void onCrossServerInvite(UUID inviterUuid, String inviterName, String inviterUsername, UUID inviteeUuid) {
        addCrossServerInvite(inviteeUuid, inviterUuid);
        Player invitee = Bukkit.getPlayer(inviteeUuid);
        if (Objects.isNull(invitee)) {
            return;
        }

        Component line1 = LegacyComponentSerializer.legacySection()
                .deserialize(ChatUtils.chatMessage(Lang.getFor(invitee, "trade.invite_received", "player", inviterName)));
        Component line2Pre = LegacyComponentSerializer.legacySection()
                .deserialize(ChatUtils.chatMessage(Lang.getFor(invitee, "trade.invite_line2_pre") + " "));
        Component line2Cmd = ChatUtils.clickableCommand(
                LegacyComponentSerializer.legacySection()
                        .deserialize(ChatUtils.translateToColor("&e/trade " + inviterUsername)),
                ChatUtils.translateToColor(Lang.getFor(invitee, "trade.invite_hover")),
                "/trade " + inviterUsername,
                true);
        Component line2Suf = LegacyComponentSerializer.legacySection()
                .deserialize(ChatUtils.translateToColor(Lang.getFor(invitee, "trade.invite_line2_suf")));
        Component hereLink = LegacyComponentSerializer.legacySection()
                .deserialize(ChatUtils.translateToColor(Lang.getFor(invitee, "trade.invite_here")))
                .clickEvent(ClickEvent.runCommand("/trade " + inviterUsername));
        Component message = line1
                .append(Component.newline())
                .append(line2Pre)
                .append(line2Cmd)
                .append(line2Suf)
                .append(Component.text(" "))
                .append(hereLink);
        invitee.sendMessage(message);
        AranarthUtils.playPingSound(invitee);
    }

    /**
     * Called on the initiator's server when the remote target accepts the trade.
     */
    public static void onCrossServerAccept(UUID initiatorUuid, UUID targetUuid) {
        removeInvite(targetUuid);
        Player initiator = Bukkit.getPlayer(initiatorUuid);
        if (Objects.isNull(initiator)) {
            return;
        }

        // Initiator may have moved to a non-survival world or entered Creative mode since sending the invite
        if (!AranarthUtils.isSurvivalWorld(initiator.getWorld().getName()) || CreativeSwapUtils.isSwapped(initiatorUuid)) {
            AranarthPlayer initiatorAp = AranarthUtils.getPlayer(initiatorUuid);
            String initiatorNick = Objects.nonNull(initiatorAp) ? initiatorAp.getNickname() : initiator.getName();
            initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "general.survival_only")));
            if (NetworkManager.isActive()) {
                NetworkManager.getInstance().publishTradeCancel(initiatorUuid, initiatorUuid, initiatorNick);
            }
            return;
        }

        Trade trade = new Trade(initiatorUuid, targetUuid);
        registerTrade(trade);
        markCrossServer(trade);
        startAnimation(trade);
        new GuiTrade(initiator, trade).openGui();

        AranarthPlayer targetAp = AranarthUtils.getPlayer(targetUuid);
        String targetNick = Objects.nonNull(targetAp) ? targetAp.getNickname() : targetUuid.toString();
        initiator.sendMessage(ChatUtils.chatMessage(Lang.getFor(initiator, "trade.accepted_other", "player", targetNick)));
    }

    /**
     * Called on a server when the remote player's offered items change.
     */
    public static void onRemoteItemUpdate(UUID changerUuid, UUID initiatorUuid, ItemStack[] items) {
        Trade trade = activeTrades.get(initiatorUuid);
        if (Objects.isNull(trade)) {
            return;
        }

        // Copy incoming items into trade state
        ItemStack[] myItems = trade.getMyItems(changerUuid);
        System.arraycopy(items, 0, myItems, 0, Math.min(items.length, 12));

        // Reset confirmations since offer changed
        trade.resetConfirmations();
        trade.setCompleting(false);
        cancelCompletion(trade);
        updateConfirmButtons(trade);

        // Update the local player's right-side display
        UUID localUuid = trade.getOther(changerUuid);
        Player local = Bukkit.getPlayer(localUuid);
        if (!isTradeGuiOpen(local)) {
            return;
        }
        Inventory inv = local.getOpenInventory().getTopInventory();
        for (int i = 0; i < 12; i++) {
            inv.setItem(rightIndexToGuiSlot(i), Objects.nonNull(items[i]) ? items[i] : buildRightOfferFillerItem());
        }
    }

    /**
     * Called on a server when the remote player's money offer changes.
     */
    public static void onRemoteMoneyUpdate(UUID changerUuid, UUID initiatorUuid, double amount) {
        Trade trade = activeTrades.get(initiatorUuid);
        if (Objects.isNull(trade) || !isValidMoney(amount)) {
            return;
        }

        trade.setMyMoney(changerUuid, amount);
        trade.resetConfirmations();
        trade.setCompleting(false);
        cancelCompletion(trade);
        updateConfirmButtons(trade);

        // Restart/stop animation based on whether either side has money
        boolean anyMoney = trade.getMyMoney(trade.getInitiatorUuid()) > 0
                || trade.getMyMoney(trade.getTargetUuid()) > 0;
        if (anyMoney) {
            startAnimation(trade);
        } else {
            stopAnimation(trade);
        }

        // Update the local player's pay-right display
        UUID localUuid = trade.getOther(changerUuid);
        Player local = Bukkit.getPlayer(localUuid);
        if (!isTradeGuiOpen(local)) {
            return;
        }
        AranarthPlayer changerAp = AranarthUtils.getPlayer(changerUuid);
        String changerNick = Objects.nonNull(changerAp) ? changerAp.getNickname() : Lang.getFor(local, "info.unknown");
        Inventory inv = local.getOpenInventory().getTopInventory();
        inv.setItem(PAY_RIGHT, buildPayItem(local, amount, false, false, changerNick));
    }

    /**
     * Called on a server when the remote player toggles their confirm state.
     */
    public static void onRemoteConfirm(UUID confirmerUuid, UUID initiatorUuid, boolean confirmed) {
        Trade trade = activeTrades.get(initiatorUuid);
        if (Objects.isNull(trade)) {
            return;
        }

        trade.setMyConfirmed(confirmerUuid, confirmed);
        updateConfirmButtons(trade);

        if (trade.areBothConfirmed()) {
            // Both confirmed - show completing state everywhere
            trade.setCompleting(true);
            updateConfirmButtons(trade);
            if (Objects.nonNull(Bukkit.getPlayer(initiatorUuid))) {
                scheduleCompletion(trade); // initiator's server: full countdown + execution
            } else {
                scheduleCompletionAnimation(trade); // target's server: visual animation only
            }
        } else if (trade.isCompleting()) {
            // A confirm was revoked while completing - cancel the countdown
            trade.setCompleting(false);
            cancelCompletion(trade);
            updateConfirmButtons(trade);
        }
    }

    /**
     * Called on a server when the remote player (or their server) cancels the trade.
     */
    public static void onRemoteCancel(UUID initiatorUuid, UUID cancellerUuid, String cancellerNick) {
        Trade trade = activeTrades.get(initiatorUuid);
        if (Objects.isNull(trade)) {
            return;
        }

        unregisterTrade(trade);

        UUID localUuid = trade.getOther(cancellerUuid);
        Player local = Bukkit.getPlayer(localUuid);
        if (Objects.isNull(local)) {
            return;
        }

        returnItemsToPlayer(local, trade.getMyItems(localUuid));
        local.sendMessage(ChatUtils.chatMessage(
                Lang.getFor(local, "trade.cancelled_other", "player", cancellerNick)));
        local.closeInventory();
    }

    /**
     * Called on the target's server when the initiator's server has taken its side into escrow. The
     * trade only goes through if both offers are still exactly what each player agreed to and the
     * target can still pay, and the result is always reported back so the initiator is either paid
     * or refunded.
     */
    public static void onRemoteExecute(UUID commitId, UUID initiatorUuid, ItemStack[] itemsForLocal, double initiatorMoney,
            ItemStack[] expectedLocalItems, double targetMoney) {
        Trade trade = activeTrades.get(initiatorUuid);
        if (Objects.isNull(trade)) {
            publishResult(commitId, initiatorUuid, false, new ItemStack[12], 0, null);
            return;
        }

        UUID localUuid = trade.getTargetUuid();
        Player local = Bukkit.getPlayer(localUuid);
        AranarthPlayer localAp = AranarthUtils.getPlayer(localUuid);
        String localNick = Objects.nonNull(localAp) ? localAp.getNickname() : localUuid.toString();

        boolean guiOpen = isTradeGuiOpen(local);
        if (guiOpen) {
            syncLeftSlots(local, trade);
        }

        boolean valid = guiOpen && Objects.nonNull(localAp)
                && trade.areBothConfirmed()
                && isValidMoney(initiatorMoney) && isValidMoney(targetMoney)
                && trade.getMyMoney(localUuid) == targetMoney
                && trade.getMyMoney(initiatorUuid) == initiatorMoney
                && offersMatch(trade.getMyItems(localUuid), expectedLocalItems)
                && offersMatch(trade.getMyItems(initiatorUuid), itemsForLocal)
                && localAp.getBalance() >= targetMoney;

        if (!valid) {
            unregisterTrade(trade);
            if (Objects.nonNull(local)) {
                if (Objects.nonNull(localAp) && localAp.getBalance() < targetMoney) {
                    local.sendMessage(ChatUtils.chatMessage(Lang.getFor(local, "trade.not_enough_money")));
                } else {
                    local.sendMessage(ChatUtils.chatMessage(Lang.getFor(local, "trade.cancelled_self")));
                }
                returnItemsToPlayer(local, trade.getMyItems(localUuid));
                local.closeInventory();
            }
            publishResult(commitId, initiatorUuid, false, new ItemStack[12], 0, localNick);
            return;
        }

        // Commit the target's side. The trade is unregistered first so closing the GUI does not hand
        // the offered items back.
        ItemStack[] itemsForInitiator = cloneItemArray(trade.getMyItems(localUuid));
        unregisterTrade(trade);
        Inventory inv = local.getOpenInventory().getTopInventory();
        for (int i = 0; i < 12; i++) {
            inv.setItem(leftIndexToGuiSlot(i), null);
        }
        if (initiatorMoney != 0 || targetMoney != 0) {
            applyBalanceDelta(localUuid, initiatorMoney - targetMoney);
        }
        giveItems(local, itemsForLocal);
        local.closeInventory();
        local.sendMessage(ChatUtils.chatMessage(Lang.getFor(local, "trade.completed")));
        local.playSound(local, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.2F);

        publishResult(commitId, initiatorUuid, true, itemsForInitiator, targetMoney, localNick);
    }

    private static void publishResult(UUID commitId, UUID initiatorUuid, boolean success, ItemStack[] itemsForInitiator,
            double targetMoney, String targetNick) {
        if (NetworkManager.isActive()) {
            NetworkManager.getInstance().publishTradeResult(commitId, initiatorUuid, success, itemsForInitiator,
                    targetMoney, Objects.nonNull(targetNick) ? targetNick : "?");
        }
    }

    /**
     * Cancels the trade of a player who is leaving this server, so their offered items are returned
     * before their inventory is saved.
     */
    public static void handleQuit(Player player) {
        clearAwaitingPayInput(player.getUniqueId());
        Trade trade = activeTrades.get(player.getUniqueId());
        if (Objects.nonNull(trade)) {
            cancelTrade(trade, player.getUniqueId());
        }
    }

    private static void returnItemsToPlayer(Player player, ItemStack[] items) {
        giveItems(player, items);
    }

    /**
     * Gives the items to the player, dropping whatever does not fit at their feet. What is dropped for an SMP visitor is
     * reserved for them, as visitors cannot pick up any other item.
     *
     * @param player The player.
     * @param items The items, which may contain empty entries.
     */
    public static void giveItems(Player player, ItemStack[] items) {
        for (ItemStack item : items) {
            if (Objects.isNull(item) || item.getType().isAir()) {
                continue;
            }
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(item);
            for (ItemStack leftover : overflow.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), leftover, drop -> {
                    if (SmpVisitorUtils.isVisitor(player)) {
                        drop.setOwner(player.getUniqueId());
                    }
                });
            }
        }
    }

    private static ItemStack[] cloneItemArray(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) {
            copy[i] = (Objects.nonNull(source[i]) && !source[i].getType().isAir()) ? source[i].clone() : null;
        }
        return copy;
    }

    public static boolean isEmptyOffer(ItemStack[] items) {
        if (Objects.isNull(items)) {
            return true;
        }
        for (ItemStack item : items) {
            if (Objects.nonNull(item) && item.getType() != Material.AIR) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns the total known market value of an item array.
     */
    private static double computeFullyKnownValue(ItemStack[] items) {
        double total = 0;
        for (ItemStack item : items) {
            if (Objects.isNull(item) || item.getType() == Material.AIR) {
                continue;
            }
            String key = TradeMarketUtils.getMarketKey(item);
            if (Objects.isNull(key)) {
                return -1;
            }
            Double unitPrice = TradeMarketUtils.getKnownUnitPrice(key, item);
            if (Objects.isNull(unitPrice)) {
                return -1;
            }
            total += unitPrice * item.getAmount();
        }
        return total;
    }

    /**
     * Builds the pay button item.
     *
     * @param otherNick the other player's display name; only used when isMine=false
     */
    public static ItemStack buildPayItem(Player player, double amount, boolean isMine,
            boolean showFilled, String otherNick) {
        NumberFormat nf = NumberFormat.getCurrencyInstance();
        Material mat;
        if (amount <= 0) {
            mat = Material.PAPER;
        } else {
            mat = showFilled ? Material.FILLED_MAP : Material.MAP;
        }
        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        List<String> lore = new ArrayList<>();
        String name;
        if (amount <= 0) {
            if (isMine) {
                name = Lang.getFor(player, "gui.trade.pay_none_mine");
                lore.add(Lang.getFor(player, "gui.trade.pay_click"));
            } else {
                name = Lang.getFor(player, "gui.trade.pay_none_other", "player",
                        Objects.nonNull(otherNick) ? otherNick : "?");
            }
        } else {
            if (isMine) {
                name = Lang.getFor(player, "gui.trade.pay_mine", "amount", nf.format(amount));
                lore.add(Lang.getFor(player, "gui.trade.pay_click_change"));
            } else {
                name = Lang.getFor(player, "gui.trade.pay_other",
                        "player", Objects.nonNull(otherNick) ? otherNick : "?",
                        "amount", nf.format(amount));
            }
        }
        meta.setDisplayName(name);
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack buildConfirmItem(Player player, boolean myConfirmed, boolean completing) {
        if (completing) {
            return namedItem(Material.LIME_TERRACOTTA, Lang.getFor(player, "gui.trade.confirm_completing"));
        } else if (myConfirmed) {
            return namedItem(Material.LIME_DYE, Lang.getFor(player, "gui.trade.confirm_waiting"));
        } else {
            return namedItem(Material.GRAY_DYE, Lang.getFor(player, "gui.trade.confirm_button"));
        }
    }

    /**
     * Builds the slot-49 button with state-dependent appearance.
     */
    public static ItemStack buildCancelAreaItem(Player player, Trade trade) {
        UUID uuid = player.getUniqueId();
        if (trade.isCompleting() || trade.areBothConfirmed()) {
            ItemStack item = new ItemStack(Material.REDSTONE_BLOCK, 1);
            ItemMeta meta = item.getItemMeta();
            meta.setDisplayName(Lang.getFor(player, "gui.trade.in_progress"));
            meta.setLore(List.of(Lang.getFor(player, "gui.trade.in_progress_lore")));
            item.setItemMeta(meta);
            return item;
        } else if (trade.isMyConfirmed(uuid)) {
            return namedItem(Material.RED_DYE, Lang.getFor(player, "gui.trade.modify_button"));
        } else {
            return namedItem(Material.BARRIER, Lang.getFor(player, "gui.trade.cancel_button"));
        }
    }

    /**
     * Shows the other player's confirmation status in slot 51.
     */
    public static ItemStack buildOtherStatusItem(Player player, Trade trade) {
        UUID otherUuid = trade.getOther(player.getUniqueId());
        boolean otherConfirmed = trade.isMyConfirmed(otherUuid);
        AranarthPlayer otherAp = AranarthUtils.getPlayer(otherUuid);
        String otherNick = Objects.nonNull(otherAp) ? otherAp.getNickname() : Lang.getFor(player, "info.unknown");
        if (otherConfirmed && trade.isCompleting()) {
            return namedItem(Material.LIME_TERRACOTTA, Lang.getFor(player, "gui.trade.other_confirmed", "player", otherNick));
        } else if (otherConfirmed) {
            return namedItem(Material.LIME_DYE, Lang.getFor(player, "gui.trade.other_confirmed", "player", otherNick));
        } else {
            return namedItem(Material.GRAY_DYE, Lang.getFor(player, "gui.trade.other_waiting", "player", otherNick));
        }
    }

    /**
     * Gray stained glass pane used for the outer border and center divider column.
     */
    public static ItemStack buildBorderItem() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatUtils.translateToColor("&r"));
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Light gray stained glass pane used as a placeholder for empty right-side offer slots.
     */
    public static ItemStack buildRightOfferFillerItem() {
        ItemStack item = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ChatUtils.translateToColor("&r"));
        item.setItemMeta(meta);
        return item;
    }

    private static ItemStack namedItem(Material mat, String displayName) {
        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(displayName);
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isTradeGuiOpen(Player player) {
        if (Objects.isNull(player) || !player.isOnline()) {
            return false;
        }
        // A chest renamed to the trade title is not a trade
        if (!GuiHolder.isGui(player.getOpenInventory())) {
            return false;
        }
        String stripped = ChatUtils.stripColorFormatting(player.getOpenInventory().getTitle());
        String prefix = ChatUtils.stripColorFormatting(Lang.getFor(player, "gui.trade.title")).split("\\{")[0];
        return stripped.startsWith(prefix);
    }

    public static int leftIndexToGuiSlot(int index) {
        return (index / 3 + 1) * 9 + (index % 3) + 1;
    }

    public static int rightIndexToGuiSlot(int index) {
        return (index / 3 + 1) * 9 + (index % 3) + 5;
    }

    /**
     * Returns true if the given top-inventory slot belongs to the left offer area (rows 1-4, cols 1-3).
     */
    public static boolean isLeftOfferSlot(int slot) {
        int row = slot / 9;
        int col = slot % 9;
        return row >= 1 && row <= 4 && col >= 1 && col <= 3;
    }

    /**
     * Returns true if the given top-inventory slot belongs to the right offer area (rows 1-4, cols 5-7).
     */
    public static boolean isRightOfferSlot(int slot) {
        int row = slot / 9;
        int col = slot % 9;
        return row >= 1 && row <= 4 && col >= 5 && col <= 7;
    }
}
