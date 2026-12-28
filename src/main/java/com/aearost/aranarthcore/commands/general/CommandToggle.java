package com.aearost.aranarthcore.commands.general;

import com.aearost.aranarthcore.enums.FireType;
import com.aearost.aranarthcore.enums.RankBoost;
import com.aearost.aranarthcore.event.listener.misc.InvisibleArmorManager;
import com.aearost.aranarthcore.gui.GuiRankBoost;
import com.aearost.aranarthcore.gui.GuiToggle;
import com.aearost.aranarthcore.gui.GuiTrees;
import com.aearost.aranarthcore.objects.AranarthPlayer;
import com.aearost.aranarthcore.objects.Perk;
import com.aearost.aranarthcore.trees.CustomTrees.Variant;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.AranarthiumUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.GateUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.PermissionUtils;
import com.aearost.aranarthcore.utils.RandomizerUtils;
import com.aearost.aranarthcore.utils.RankBoostUtils;
import com.aearost.aranarthcore.utils.SitUtils;
import com.aearost.aranarthcore.utils.SpawnBoostUtils;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Centralizes the logic for toggling different functionality in Aranarth.
 */
public class CommandToggle implements CommandExecutor {

    private static final Map<UUID, Long> pendingBarbarianToggle = new HashMap<>();
    private static final long BARBARIAN_CONFIRM_TIMEOUT_MS = 30_000L;
    private static final long BARBARIAN_COOLDOWN_MS = 72L * 60 * 60 * 1000; // 72 hours

    /**
     * @param sender The user that entered the command.
     * @param command The command itself.
     * @param alias The alias of the command.
     * @param args The arguments of the command.
     * @return Confirmation of whether the command was a success or not.
     */
    @Override
    public boolean onCommand(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player player) {
            if (args.length >= 1) {
                AranarthPlayer aranarthPlayer = AranarthUtils.getPlayer(player.getUniqueId());
                if (args[0].equalsIgnoreCase("chat")) {
                    if (player.hasPermission("aranarth.toggle.chat")) {
                        if (aranarthPlayer.isTogglingChat()) {
                            aranarthPlayer.setTogglingChat(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.chat_enabled")));
                        } else {
                            aranarthPlayer.setTogglingChat(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.chat_disabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                } else if (args[0].equalsIgnoreCase("messages")) {
                    if (player.hasPermission("aranarth.toggle.msg")) {
                        if (aranarthPlayer.isTogglingMessages()) {
                            aranarthPlayer.setTogglingMessages(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.messages_enabled")));
                        } else {
                            aranarthPlayer.setTogglingMessages(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.messages_disabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                } else if (args[0].equalsIgnoreCase("teleport")) {
                    if (player.hasPermission("aranarth.toggle.tp")) {
                        if (aranarthPlayer.isTogglingTp()) {
                            aranarthPlayer.setTogglingTp(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.tp_enabled")));
                        } else {
                            aranarthPlayer.setTogglingTp(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.tp_disabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                } else if (args[0].equalsIgnoreCase("spawnboost")) {
                    // Everyone has access
                    if (aranarthPlayer.isUsingSpawnBoost()) {
                        aranarthPlayer.setUsingSpawnBoost(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.spawnboost_disabled")));
                        if (AranarthUtils.isProtectedSpawnLocation(player.getLocation())) {
                            player.clearActivePotionEffects();
                        }
                    } else {
                        aranarthPlayer.setUsingSpawnBoost(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.spawnboost_enabled")));
                        SpawnBoostUtils.applySpawnBoost(player);
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("changeclaim")) {
                    // Everyone has access
                    if (aranarthPlayer.isTogglingChangeClaim()) {
                        aranarthPlayer.setTogglingChangeClaim(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.changeclaim_enabled")));
                    } else {
                        aranarthPlayer.setTogglingChangeClaim(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.changeclaim_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("inventory")) {
                    if (player.hasPermission("aranarth.inventory")) {
                        if (aranarthPlayer.isTogglingInventoryAssist()) {
                            aranarthPlayer.setTogglingInventoryAssist(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.inventory_enabled")));
                        } else {
                            aranarthPlayer.setTogglingInventoryAssist(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.inventory_disabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_inventory_perk")));
                    }
                } else if (args[0].equalsIgnoreCase("shulker")) {
                    if (player.hasPermission("aranarth.shulker")) {
                        if (aranarthPlayer.isAddingToShulker()) {
                            aranarthPlayer.setAddingToShulker(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.shulker_disabled")));
                        } else {
                            aranarthPlayer.setAddingToShulker(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.shulker_enabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_shulker_perk")));
                    }
                } else if (args[0].equalsIgnoreCase("blacklist")) {
                    if (player.hasPermission("aranarth.blacklist")) {
                        if (args.length == 1) {
                            AranarthUtils.toggleBlacklist(player);
                        } else if (args[1].equals("ignore")) {
                            AranarthUtils.setBlacklistMethod(player, 0);
                        } else if (args[1].equals("trash")) {
                            AranarthUtils.setBlacklistMethod(player, 1);
                        } else if (args[1].equals("off")) {
                            AranarthUtils.setBlacklistMethod(player, -1);
                        } else {
                            player.sendMessage(
                                    ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "toggle blacklist [ignore|trash|off]")));
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_blacklist_perk")));
                    }
                } else if (args[0].equalsIgnoreCase("compressor")) {
                    if (player.hasPermission("aranarth.compressor")) {
                        AranarthUtils.toggleCompressor(player);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_compressor_perk")));
                    }
                } else if (args[0].equalsIgnoreCase("chestlock")) {
                    if (aranarthPlayer.isAutoLockingChests()) {
                        aranarthPlayer.setAutoLockingChests(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.chestlock_disabled")));
                    } else {
                        aranarthPlayer.setAutoLockingChests(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.chestlock_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("firetype")) {
                    if (hasAnyFirePerk(aranarthPlayer)) {
                        FireType oldType = aranarthPlayer.getFireType();
                        FireType newType = nextAvailableType(oldType, aranarthPlayer);
                        if (newType == oldType) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.firetype_no_others")));
                            return true;
                        }
                        aranarthPlayer.setFireType(newType);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.firetype_set", "type", newType.getDisplayName())));
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        if (oldType == FireType.BLUE || newType == FireType.BLUE) {
                            PermissionUtils.evaluatePlayerPermissions(player);
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_firetype_perks")));
                    }
                } else if (args[0].equalsIgnoreCase("pethurt")) {
                    if (aranarthPlayer.isHurtingOwnPets()) {
                        aranarthPlayer.setHurtingOwnPets(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.pethurt_disabled")));
                    } else {
                        aranarthPlayer.setHurtingOwnPets(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.pethurt_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("gradientchat")) {
                    if (!aranarthPlayer.getPerks().containsKey(Perk.CHAT) && aranarthPlayer.getSaintRank() < 2) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_gradientchat_perk")));
                        return true;
                    }
                    if (args.length >= 2) {
                        if (args[1].equalsIgnoreCase("get")) {
                            if (aranarthPlayer.getGradientChatColors().isEmpty()) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_gradient_colors")));
                                return true;
                            }
                            player.sendMessage(ChatUtils.chatMessage(ChatUtils.formatGradientColorsDisplay(aranarthPlayer.getGradientChatColors())));
                            return true;
                        } else if (args[1].equalsIgnoreCase("bold")) {
                            if (aranarthPlayer.isGradientChatBold()) {
                                aranarthPlayer.setGradientChatBold(false);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradientchat_bold_disabled")));
                            } else {
                                aranarthPlayer.setGradientChatBold(true);
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradientchat_bold_enabled")));
                            }
                            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                            return true;
                        }
                        // Validate and save new color pattern, then enable
                        String colors = args[1];
                        String[] colorArray = colors.split(",");
                        if (colorArray.length < 2) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradient_min_colors")));
                            return true;
                        }
                        boolean validColors = true;
                        for (String color : colorArray) {
                            if (!ChatUtils.isValidGradientColor(color)) {
                                validColors = false;
                                break;
                            }
                        }
                        if (!validColors) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradient_invalid_color")));
                            return true;
                        }
                        aranarthPlayer.setGradientChatColors(colors);
                        aranarthPlayer.setGradientChatEnabled(true);
                        player.sendMessage(ChatUtils.chatMessage(ChatUtils.translateToGradient(colors, Lang.getFor(player, "toggle.gradient_updated"), false)));
                    } else {
                        // Toggle on/off using the saved pattern
                        if (aranarthPlayer.isGradientChatEnabled()) {
                            aranarthPlayer.setGradientChatEnabled(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradientchat_disabled")));
                        } else {
                            if (aranarthPlayer.getGradientChatColors().isEmpty()) {
                                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_gradient_colors")));
                                return true;
                            }
                            aranarthPlayer.setGradientChatEnabled(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gradientchat_enabled")));
                        }
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("gate")) {
                    if (player.hasPermission("aranarth.gate")) {
                        boolean enabled = GateUtils.toggleGatePlacementMode(player.getUniqueId());
                        if (enabled) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gate_enabled")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.gate_disabled")));
                        }
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                    }
                } else if (args[0].equalsIgnoreCase("daymessage")) {
                    if (aranarthPlayer.isDayMessageDisabled()) {
                        aranarthPlayer.setDayMessageDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.daymessage_enabled")));
                    } else {
                        aranarthPlayer.setDayMessageDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.daymessage_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("weathermessage")) {
                    if (aranarthPlayer.isWeatherMessageDisabled()) {
                        aranarthPlayer.setWeatherMessageDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.weathermessage_enabled")));
                    } else {
                        aranarthPlayer.setWeatherMessageDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.weathermessage_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("shulkerbulk")) {
                    if (player.hasPermission("aranarth.shulker")) {
                        if (aranarthPlayer.isBulkSellShulkerEnabled()) {
                            aranarthPlayer.setBulkSellShulkerEnabled(false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.shulkerbulk_disabled")));
                        } else {
                            aranarthPlayer.setBulkSellShulkerEnabled(true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.shulkerbulk_enabled")));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_shulker_perk")));
                    }
                } else if (args[0].equalsIgnoreCase("dmsgcompact")) {
                    if (aranarthPlayer.isDominionMsgCompact()) {
                        aranarthPlayer.setDominionMsgCompact(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.dmsgcompact_disabled")));
                    } else {
                        aranarthPlayer.setDominionMsgCompact(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.dmsgcompact_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("emoji")) {
                    if (aranarthPlayer.isEmojiEnabled()) {
                        aranarthPlayer.setEmojiEnabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.emoji_disabled")));
                    } else {
                        aranarthPlayer.setEmojiEnabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.emoji_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("interactivechat")) {
                    boolean hasPerm = player.hasPermission("aranarth.interactivechat");
                    if (!hasPerm) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                    if (aranarthPlayer.isInteractiveChatEnabled()) {
                        aranarthPlayer.setInteractiveChatEnabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.interactivechat_disabled")));
                    } else {
                        aranarthPlayer.setInteractiveChatEnabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.interactivechat_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("barbarian")) {
                    long now = System.currentTimeMillis();
                    long cooldownEnd = aranarthPlayer.getBarbarianCooldownEnd();
                    if (cooldownEnd > now) {
                        long remainingMs = cooldownEnd - now;
                        long hours = remainingMs / 3_600_000L;
                        long minutes = (remainingMs % 3_600_000L) / 60_000L;
                        player.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(player, "toggle.barbarian_cooldown", "hours", String.valueOf(hours), "minutes", String.valueOf(minutes))));
                        return true;
                    }
                    boolean becomingBarbarian = !aranarthPlayer.isBarbarian();
                    Long pendingExpiry = pendingBarbarianToggle.get(player.getUniqueId());
                    if (Objects.isNull(pendingExpiry) || now > pendingExpiry) {
                        // First run - show confirmation prompt
                        pendingBarbarianToggle.put(player.getUniqueId(), now + BARBARIAN_CONFIRM_TIMEOUT_MS);
                        if (becomingBarbarian) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_confirm_enable")));
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_confirm_hint")));
                        } else {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_confirm_disable")));
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_confirm_hint")));
                        }
                        return true;
                    }
                    // Second run within window - execute the toggle
                    pendingBarbarianToggle.remove(player.getUniqueId());
                    aranarthPlayer.setBarbarian(becomingBarbarian);
                    aranarthPlayer.setBarbarianCooldownEnd(now + BARBARIAN_COOLDOWN_MS);
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    if (becomingBarbarian) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_enabled")));
                    } else {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.barbarian_disabled")));
                    }
                } else if (args[0].equalsIgnoreCase("invisiblearmor")) {
                    if (!player.hasPermission("aranarth.invisiblearmor")) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.no_invisiblearmor_perk")));
                        return true;
                    }
                    if (InvisibleArmorManager.isArmorHidden(player.getUniqueId())) {
                        InvisibleArmorManager.showArmor(player);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.armor_visible")));
                    } else {
                        InvisibleArmorManager.hideArmor(player);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.armor_hidden")));
                    }
                } else if (args[0].equalsIgnoreCase("reaper")) {
                    if (aranarthPlayer.isReaperDisabled()) {
                        aranarthPlayer.setReaperDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.reaper_enabled")));
                    } else {
                        aranarthPlayer.setReaperDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.reaper_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("size")) {
                    if (!aranarthPlayer.getCombatLogTime().isEmpty()) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.size_combat")));
                        return true;
                    }

                    if (aranarthPlayer.isSizeScaleEnabled()) {
                        aranarthPlayer.setSizeScaleEnabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.size_disabled")));
                    } else {
                        aranarthPlayer.setSizeScaleEnabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.size_enabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    AranarthiumUtils.applyAranarthiumScale(player);
                } else if (args[0].equalsIgnoreCase("servertips")) {
                    if (aranarthPlayer.isServerTipsDisabled()) {
                        aranarthPlayer.setServerTipsDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.servertips_enabled")));
                    } else {
                        aranarthPlayer.setServerTipsDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.servertips_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("aranarthium")) {
                    if (aranarthPlayer.isAranarthiumParticlesDisabled()) {
                        aranarthPlayer.setAranarthiumParticlesDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.aranarthium_enabled")));
                    } else {
                        aranarthPlayer.setAranarthiumParticlesDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.aranarthium_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("randomizer")) {
                    if (!player.hasPermission("aranarth.randomizer")) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                    RandomizerUtils.toggle(player);
                } else if (args[0].equalsIgnoreCase("jobsmsg")) {
                    if (aranarthPlayer.isJobsMessageDisabled()) {
                        aranarthPlayer.setJobsMessageDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.jobsmsg_enabled")));
                    } else {
                        aranarthPlayer.setJobsMessageDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.jobsmsg_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("tree") || args[0].equalsIgnoreCase("bigtree")) {
                    // /toggle tree <tree> turns one custom tree on or off
                    if (args.length >= 2) {
                        Variant variant = null;
                        for (Variant choice : GuiTrees.toggleable()) {
                            if (choice.name().equalsIgnoreCase(args[1])) {
                                variant = choice;
                                break;
                            }
                        }
                        if (Objects.isNull(variant)) {
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.tree_unknown")));
                            return true;
                        }
                        String treeName = Lang.getFor(player, "trees.variant_" + variant.name().toLowerCase());
                        if (aranarthPlayer.isTreeDisabled(variant.name())) {
                            aranarthPlayer.setTreeDisabled(variant.name(), false);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.tree_enabled", "tree", treeName)));
                        } else {
                            aranarthPlayer.setTreeDisabled(variant.name(), true);
                            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.tree_disabled", "tree", treeName)));
                        }
                        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                        return true;
                    }
                    if (aranarthPlayer.isBigTreeDisabled()) {
                        aranarthPlayer.setBigTreeDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.bigtree_enabled")));
                    } else {
                        aranarthPlayer.setBigTreeDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.bigtree_disabled")));
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                } else if (args[0].equalsIgnoreCase("rankboost")) {
                    toggleRankBoost(player, aranarthPlayer, args);
                } else if (args[0].equalsIgnoreCase("sit")) {
                    if (!player.hasPermission("aranarth.sit.toggle")) {
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.no_permission")));
                        return true;
                    }
                    if (aranarthPlayer.isSitDisabled()) {
                        aranarthPlayer.setSitDisabled(false);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.sit_enabled")));
                    } else {
                        aranarthPlayer.setSitDisabled(true);
                        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.sit_disabled")));
                        SitUtils.standUp(player);
                    }
                    AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
                    PermissionUtils.evaluatePlayerPermissions(player);
                } else {
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "general.invalid_syntax", "usage", "toggle <option>")));
                }
                return true;
            } else {
                new GuiToggle(player).openGui();
                return true;
            }
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "general.no_permission_console")));
            return true;
        }
    }

    /**
     * Turns one or all of the player's rank boosts on or off, or opens the rank boosts GUI if none was given.
     */
    private void toggleRankBoost(Player player, AranarthPlayer aranarthPlayer, String[] args) {
        if (args.length == 1) {
            new GuiRankBoost(player).openGui();
            return;
        }

        if (args[1].equalsIgnoreCase("all") || args[1].equalsIgnoreCase("none")) {
            boolean isDisabling = args[1].equalsIgnoreCase("none");
            RankBoostUtils.setAllDisabled(aranarthPlayer, isDisabling);
            AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player,
                    isDisabling ? "toggle.rankboost_all_disabled" : "toggle.rankboost_all_enabled")));
            return;
        }

        RankBoost boost = RankBoost.fromId(args[1]);
        if (Objects.isNull(boost)) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "toggle.rankboost_unknown")));
            return;
        }

        boolean isDisabling = !aranarthPlayer.isRankBoostDisabled(boost);
        aranarthPlayer.setRankBoostDisabled(boost, isDisabling);
        AranarthUtils.setPlayer(player.getUniqueId(), aranarthPlayer);
        String boostName = ChatUtils.stripColorFormatting(ChatUtils.translateToColor(Lang.getFor(player, "gui.rankboost." + boost.getId())));
        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player,
                isDisabling ? "toggle.rankboost_disabled" : "toggle.rankboost_enabled", "boost", boostName)));
    }

    private boolean hasAnyFirePerk(AranarthPlayer aranarthPlayer) {
        return aranarthPlayer.getPerks().getOrDefault(Perk.BLUEFIRE, 0) == 1
                || aranarthPlayer.getPerks().getOrDefault(Perk.WHITEFIRE, 0) == 1
                || aranarthPlayer.getPerks().getOrDefault(Perk.PRISMATICFIRE, 0) == 1
                ;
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
}
