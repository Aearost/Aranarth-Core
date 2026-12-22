package com.aearost.aranarthcore.event.player;

import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.event.listener.misc.InvisibleArmorManager;
import com.aearost.aranarthcore.gui.GuiRankBoost;
import com.aearost.aranarthcore.gui.GuiToggle;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Perk;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.GateUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.RandomizerUtils;
import com.aearost.aranarthcore.utils.SitUtils;
import com.aearost.aranarthcore.utils.SpawnBoostUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

public class GuiToggleClick {

    public void execute(InventoryClickEvent e) {
        e.setCancelled(true);

        if (Objects.isNull(e.getClickedInventory())) {
            return;
        }

        if (e.getClickedInventory().getType() == InventoryType.PLAYER) {
            return;
        }

        Player player = (Player) e.getWhoClicked();
        AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
        int slot = e.getSlot();

        switch (slot) {
            // Exit
            case 49 -> {
                player.closeInventory();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
            }
            // Rank Boosts
            case GuiToggle.SLOT_RANK_BOOSTS -> {
                new GuiRankBoost(player).openGui();
                player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
            }
            // Blacklist
            case 10 -> {
                if (!player.hasPermission("aranarth.blacklist")) {
                    return;
                }
                int blacklistMethod = AranarthUtils.toggleBlacklist(player);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.LAVA_BUCKET, "&f&lBlacklist", blacklistMethod != -1));
            }
            // Fire Type
            case 11 -> {
                if (!GuiToggle.hasAnyFirePerk(aranarthPlayer)) {
                    return;
                }
                FireType oldType = aranarthPlayer.getFireType();
                FireType newType = nextAvailableType(oldType, aranarthPlayer);
                if (newType == oldType) {
                    return;
                }
                aranarthPlayer.setFireType(newType);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.firetype_applied", "type", newType.getDisplayName())));
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                if (oldType == FireType.BLUE || newType == FireType.BLUE) {
                    PermissionUtils.evaluatePlayerPermissions(player);
                }
                refreshSlot(player, slot, GuiToggle.buildFireTypeItem(player, newType));
            }
            // Bulk Sell Shulker
            case 12 -> {
                if (!player.hasPermission("aranarth.shulker")) {
                    return;
                }
                if (aranarthPlayer.isBulkSellShulkerEnabled()) {
                    aranarthPlayer.setBulkSellShulkerEnabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "bulk sell shulker")));
                } else {
                    aranarthPlayer.setBulkSellShulkerEnabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "bulk sell shulker")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.PURPLE_SHULKER_BOX, "&f&lBulk Sell Shulker", aranarthPlayer.isBulkSellShulkerEnabled()));
            }
            // Dominion Claim Messages
            case 13 -> {
                if (aranarthPlayer.isTogglingChangeClaim()) {
                    aranarthPlayer.setTogglingChangeClaim(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "Dominion claim change messages")));
                } else {
                    aranarthPlayer.setTogglingChangeClaim(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "Dominion claim change messages")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.WHITE_BANNER, "&f&lDominion Claim Messages", !aranarthPlayer.isTogglingChangeClaim()));
            }
            // Chat
            case 14 -> {
                if (!player.hasPermission("aranarth.toggle.chat")) {
                    return;
                }
                if (aranarthPlayer.isTogglingChat()) {
                    aranarthPlayer.setTogglingChat(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "chat messages")));
                } else {
                    aranarthPlayer.setTogglingChat(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "chat messages")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.WRITTEN_BOOK, "&f&lChat", !aranarthPlayer.isTogglingChat()));
            }
            // Chest Lock
            case 15 -> {
                if (aranarthPlayer.isAutoLockingChests()) {
                    aranarthPlayer.setAutoLockingChests(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "automatic chest locking")));
                } else {
                    aranarthPlayer.setAutoLockingChests(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "automatic chest locking")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.TRIAL_KEY, "&f&lChest Lock", aranarthPlayer.isAutoLockingChests()));
            }
            // Compressor
            case 16 -> {
                if (!player.hasPermission("aranarth.compressor")) {
                    return;
                }
                boolean compressing = AranarthUtils.toggleCompressor(player);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.PISTON, "&f&lCompressor", compressing));
            }
            // Day Message
            case 19 -> {
                if (aranarthPlayer.isDayMessageDisabled()) {
                    aranarthPlayer.setDayMessageDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "the new day message")));
                } else {
                    aranarthPlayer.setDayMessageDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "the new day message")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.CLOCK, "&f&lNew Day Message", !aranarthPlayer.isDayMessageDisabled()));
            }
            // Gate Creation
            case 20 -> {
                if (!player.hasPermission("aranarth.gate")) {
                    return;
                }
                boolean enabled = GateUtils.toggleGatePlacementMode(player.getUniqueId());
                if (enabled) {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gate.mode_enabled")));
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gate.mode_disabled")));
                }
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.IRON_BARS, "&f&lGate Creation", enabled));
            }
            // Gradient Chat
            case 21 -> {
                boolean hasAccess = aranarthPlayer.getPerks().containsKey(Perk.CHAT) || aranarthPlayer.getSaintRank() >= 2;
                if (!hasAccess) {
                    return;
                }
                if (aranarthPlayer.isGradientChatEnabled()) {
                    aranarthPlayer.setGradientChatEnabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "gradient chat")));
                } else {
                    if (aranarthPlayer.getGradientChatColors().isEmpty()) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "gradient.no_saved")));
                        return;
                    }
                    aranarthPlayer.setGradientChatEnabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "gradient chat")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.ORANGE_GLAZED_TERRACOTTA, "&f&lGradient Chat", aranarthPlayer.isGradientChatEnabled()));
            }
            // Inventory Assist
            case 22 -> {
                if (!player.hasPermission("aranarth.inventory")) {
                    return;
                }
                if (aranarthPlayer.isTogglingInventoryAssist()) {
                    aranarthPlayer.setTogglingInventoryAssist(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "the inventory assist perk")));
                } else {
                    aranarthPlayer.setTogglingInventoryAssist(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "the inventory assist perk")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.CHEST, "&f&lInventory Assist", !aranarthPlayer.isTogglingInventoryAssist()));
            }
            // Private Messages
            case 23 -> {
                if (!player.hasPermission("aranarth.toggle.msg")) {
                    return;
                }
                if (aranarthPlayer.isTogglingMessages()) {
                    aranarthPlayer.setTogglingMessages(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "private messages")));
                } else {
                    aranarthPlayer.setTogglingMessages(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "private messages")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.PAPER, "&f&lPrivate Messages", !aranarthPlayer.isTogglingMessages()));
            }
            // Pet Hurt
            case 24 -> {
                if (aranarthPlayer.isHurtingOwnPets()) {
                    aranarthPlayer.setHurtingOwnPets(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "the ability to hurt your own pets")));
                } else {
                    aranarthPlayer.setHurtingOwnPets(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "the ability to hurt your own pets")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.NAME_TAG, "&f&lPet Hurt", aranarthPlayer.isHurtingOwnPets()));
            }
            // Shulker Assist
            case 25 -> {
                if (!player.hasPermission("aranarth.shulker")) {
                    return;
                }
                if (aranarthPlayer.isAddingToShulker()) {
                    aranarthPlayer.setAddingToShulker(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "the shulker assist perk")));
                } else {
                    aranarthPlayer.setAddingToShulker(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "the shulker assist perk")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.SHULKER_BOX, "&f&lShulker Assist", aranarthPlayer.isAddingToShulker()));
            }
            // Spawn Boost
            case 28 -> {
                if (aranarthPlayer.isUsingSpawnBoost()) {
                    aranarthPlayer.setUsingSpawnBoost(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "the spawn boost effects")));
                    if (AranarthUtils.isProtectedSpawnLocation(player.getLocation())) {
                        player.clearActivePotionEffects();
                    }
                } else {
                    aranarthPlayer.setUsingSpawnBoost(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "the spawn boost effects")));
                    SpawnBoostUtils.applySpawnBoost(player);
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.FEATHER, "&f&lSpawn Boost", aranarthPlayer.isUsingSpawnBoost()));
            }
            // Teleport Requests
            case 29 -> {
                if (!player.hasPermission("aranarth.toggle.tp")) {
                    return;
                }
                if (aranarthPlayer.isTogglingTp()) {
                    aranarthPlayer.setTogglingTp(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "teleport requests")));
                } else {
                    aranarthPlayer.setTogglingTp(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "teleport requests")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.ENDER_PEARL, "&f&lTeleport Requests", !aranarthPlayer.isTogglingTp()));
            }
            // Weather Messages
            case 30 -> {
                if (aranarthPlayer.isWeatherMessageDisabled()) {
                    aranarthPlayer.setWeatherMessageDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "weather change messages")));
                } else {
                    aranarthPlayer.setWeatherMessageDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "weather change messages")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.WIND_CHARGE, "&f&lWeather Messages", !aranarthPlayer.isWeatherMessageDisabled()));
            }
            // Dominion Msg Compact
            case 31 -> {
                if (aranarthPlayer.isDominionMsgCompact()) {
                    aranarthPlayer.setDominionMsgCompact(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "compact dominion messages")));
                } else {
                    aranarthPlayer.setDominionMsgCompact(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "compact dominion messages")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.COMPASS, "&f&lDominion Msg Compact", aranarthPlayer.isDominionMsgCompact()));
            }
            // Interactive Chat
            case 32 -> {
                boolean hasPerm = player.hasPermission("aranarth.interactivechat");
                if (!hasPerm) {
                    return;
                }
                if (aranarthPlayer.isInteractiveChatEnabled()) {
                    aranarthPlayer.setInteractiveChatEnabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "interactive chat")));
                } else {
                    aranarthPlayer.setInteractiveChatEnabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "interactive chat")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.RECOVERY_COMPASS, "&f&lInteractive Chat", aranarthPlayer.isInteractiveChatEnabled()));
            }
            // Emoji
            case 33 -> {
                if (aranarthPlayer.isEmojiEnabled()) {
                    aranarthPlayer.setEmojiEnabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "emoji translation")));
                } else {
                    aranarthPlayer.setEmojiEnabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "emoji translation")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.HEART_OF_THE_SEA, "&f&lEmoji", aranarthPlayer.isEmojiEnabled()));
            }
            // Invisible Armor
            case 37 -> {
                if (!player.hasPermission("aranarth.invisiblearmor")) {
                    return;
                }
                if (InvisibleArmorManager.isArmorHidden(player.getUniqueId())) {
                    InvisibleArmorManager.showArmor(player);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "armor.visible")));
                } else {
                    InvisibleArmorManager.hideArmor(player);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "armor.hidden")));
                }
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.IRON_CHESTPLATE, "&f&lInvisible Armor",
                        InvisibleArmorManager.isArmorHidden(player.getUniqueId())));
            }
            // Size Scale
            case 34 -> {
                if (aranarthPlayer.isSizeScaleEnabled()) {
                    aranarthPlayer.setSizeScaleEnabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "Aranarthium size scaling")));
                } else {
                    aranarthPlayer.setSizeScaleEnabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "Aranarthium size scaling")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                AranarthiumUtils.applyAranarthiumScale(player);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.POPPED_CHORUS_FRUIT, "&f&lAranarthium Size Scale", aranarthPlayer.isSizeScaleEnabled()));
            }
            // Server Tips
            case 38 -> {
                if (aranarthPlayer.isServerTipsDisabled()) {
                    aranarthPlayer.setServerTipsDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "server tips")));
                } else {
                    aranarthPlayer.setServerTipsDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "server tips")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot,
                        GuiToggle.buildToggleItem(player, Material.KNOWLEDGE_BOOK, "&f&lServer Tips", !aranarthPlayer.isServerTipsDisabled()));
            }
            // Sit
            case 39 -> {
                if (!player.hasPermission("aranarth.sit.toggle")) {
                    return;
                }
                if (aranarthPlayer.isSitDisabled()) {
                    aranarthPlayer.setSitDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.enabled", "feature", "sitting")));
                } else {
                    aranarthPlayer.setSitDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.disabled", "feature", "sitting")));
                    SitUtils.standUp(player);
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                PermissionUtils.evaluatePlayerPermissions(player);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.WHITE_CUSHION, "&f&lSit", !aranarthPlayer.isSitDisabled()));
            }
            // Jobs Earnings Message
            case 40 -> {
                if (aranarthPlayer.isJobsMessageDisabled()) {
                    aranarthPlayer.setJobsMessageDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.jobsmsg_enabled")));
                } else {
                    aranarthPlayer.setJobsMessageDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.jobsmsg_disabled")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.GOLD_INGOT, Lang.getFor(player, "gui.toggle.jobs_message"),
                        !aranarthPlayer.isJobsMessageDisabled()));
            }
            // Big Trees
            case 41 -> {
                if (aranarthPlayer.isBigTreeDisabled()) {
                    aranarthPlayer.setBigTreeDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.bigtree_enabled")));
                } else {
                    aranarthPlayer.setBigTreeDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.bigtree_disabled")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.OAK_SAPLING, Lang.getFor(player, "gui.toggle.big_trees"),
                        !aranarthPlayer.isBigTreeDisabled()));
            }
            // Aranarthium armour particles
            case 42 -> {
                if (aranarthPlayer.isAranarthiumParticlesDisabled()) {
                    aranarthPlayer.setAranarthiumParticlesDisabled(false);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.aranarthium_enabled")));
                } else {
                    aranarthPlayer.setAranarthiumParticlesDisabled(true);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.aranarthium_disabled")));
                }
                AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.BLAZE_POWDER, Lang.getFor(player, "gui.toggle.aranarthium_particles"),
                        !aranarthPlayer.isAranarthiumParticlesDisabled()));
            }
            // Randomizer
            case 43 -> {
                if (!player.hasPermission("aranarth.randomizer")) {
                    return;
                }
                RandomizerUtils.toggle(player);
                refreshSlot(player, slot, GuiToggle.buildToggleItem(player, Material.BRUSH, Lang.getFor(player, "gui.toggle.randomizer"),
                        AranarthUtils.getPlayer(player.getUniqueId()).isRandomizing()));
            }
        }
    }

    private FireType nextAvailableType(FireType current, AranarthPlayer aranarthPlayer) {
        FireType[] values = FireType.values();
        int start = current.ordinal();
        for (int i = 1; i < values.length; i++) {
            FireType candidate = values[(start + i) % values.length];
            if (canUseFireType(candidate, aranarthPlayer)) {
                return candidate;
            }
        }
        return current;
    }

    private boolean canUseFireType(FireType type, AranarthPlayer aranarthPlayer) {
        return switch (type) {
            case DEFAULT -> true;
            case BLUE -> aranarthPlayer.getPerks().getOrDefault(Perk.BLUEFIRE, 0) == 1;
            case WHITE -> aranarthPlayer.getPerks().getOrDefault(Perk.WHITEFIRE, 0) == 1;
            case PRISMATIC -> aranarthPlayer.getPerks().getOrDefault(Perk.PRISMATICFIRE, 0) == 1;
        };
    }

    private void refreshSlot(Player player, int slot, ItemStack item) {
        player.playSound(player, Sound.UI_BUTTON_CLICK, 1F, 0.8F);
        player.getOpenInventory().getTopInventory().setItem(slot, item);
    }
}
