package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.gui.GuiCreativeItems;
import com.aearost.aranarthcore.items.essence.Essence;
import com.aearost.aranarthcore.items.essence.EssenceBeheading;
import com.aearost.aranarthcore.items.essence.EssenceLifesteal;
import com.aearost.aranarthcore.items.essence.EssenceMagnetism;
import com.aearost.aranarthcore.items.essence.EssencePlentiful;
import com.aearost.aranarthcore.items.essence.EssencePreservation;
import com.aearost.aranarthcore.items.essence.EssenceResilience;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.aearost.aranarthcore.objects.CustomKeys.ENCHANTS_GROUND;
import static com.aearost.aranarthcore.objects.CustomKeys.ESSENCE_TYPE;

/**
 * Handles rebuilding custom items made by an older version of the plugin from their current template, while keeping
 * everything the item gained since it was made (enchantments, durability, essences and stored tags). Enchantments the
 * template comes with are added or raised to the template's level.
 */
public class ItemUpgradeUtils {

    /** Every essence that can be applied to an item, used to carry its lore line over. */
    private static final List<Essence> ESSENCES = List.of(new EssenceBeheading(), new EssenceLifesteal(), new EssenceMagnetism(),
            new EssencePlentiful(), new EssencePreservation(), new EssenceResilience());

    /**
     * Rebuilds the item from the current template of the custom item it was made as.
     *
     * @param item The item to upgrade. It is not changed.
     * @param world The world the item is in, used for seasonal lore.
     * @return The upgraded item with the same amount, or null if the item is not a custom item with a template.
     */
    public static ItemStack upgrade(ItemStack item, World world) {
        ItemStack result = findTemplate(item);
        if (Objects.isNull(result)) {
            return null;
        }

        ItemMeta heldMeta = item.getItemMeta();
        ItemMeta resultMeta = result.getItemMeta();
        if (Objects.isNull(resultMeta)) {
            return null;
        }
        boolean isEssenceItem = resultMeta.getPersistentDataContainer().has(ESSENCE_TYPE);
        Map<Enchantment, Integer> templateEnchants = new HashMap<>(resultMeta.getEnchants());

        // Keeps every tag the item gained (imbued XP, essences, counters) and adds any tag new to the template
        heldMeta.getPersistentDataContainer().copyTo(resultMeta.getPersistentDataContainer(), true);

        resultMeta.removeEnchantments();
        for (Map.Entry<Enchantment, Integer> entry : heldMeta.getEnchants().entrySet()) {
            resultMeta.addEnchant(entry.getKey(), entry.getValue(), true);
        }
        // Grinding off the built-in enchantments and upgrading could otherwise be repeated for EXP
        if (!heldMeta.getPersistentDataContainer().has(ENCHANTS_GROUND)) {
            for (Map.Entry<Enchantment, Integer> entry : templateEnchants.entrySet()) {
                if (resultMeta.getEnchantLevel(entry.getKey()) < entry.getValue()) {
                    resultMeta.addEnchant(entry.getKey(), entry.getValue(), true);
                }
            }
        }

        if (heldMeta.hasDisplayName() && !isTemplateName(heldMeta.getDisplayName(), resultMeta)) {
            resultMeta.setDisplayName(heldMeta.getDisplayName());
        }
        if (!isEssenceItem) {
            keepEssenceLore(heldMeta, resultMeta);
        }
        keepDurability(heldMeta, resultMeta, result.getType());

        result.setItemMeta(resultMeta);
        result.setAmount(item.getAmount());

        // Items whose lore is built from their state get it rebuilt from the kept tags
        if (EssenceImbueUtils.isBlankEssence(result)) {
            EssenceImbueUtils.setImbuedXp(result, EssenceImbueUtils.getImbuedXp(result));
        }
        CropUtils.updateSeedLore(result, world);
        return result;
    }

    /**
     * Marks the grindstone result of a custom item whose enchantments were stripped, so that /itemupgrade no longer
     * restores the enchantments its template comes with.
     *
     * @param result The grindstone result.
     * @param inputs The grindstone inputs.
     * @return The marked result, or the same result if nothing was stripped from a custom item.
     */
    public static ItemStack markGround(ItemStack result, ItemStack... inputs) {
        if (Objects.isNull(result) || result.getType() == Material.AIR || !result.hasItemMeta()) {
            return result;
        }
        ItemMeta resultMeta = result.getItemMeta();
        PersistentDataContainer resultContainer = resultMeta.getPersistentDataContainer();
        if (resultContainer.isEmpty() || resultContainer.has(ENCHANTS_GROUND) || !hasStrippableEnchant(inputs)) {
            return result;
        }

        ItemStack marked = result.clone();
        ItemMeta markedMeta = marked.getItemMeta();
        markedMeta.getPersistentDataContainer().set(ENCHANTS_GROUND, PersistentDataType.BYTE, (byte) 1);
        marked.setItemMeta(markedMeta);
        return marked;
    }

    /**
     * Determines whether any of the items has an enchantment a grindstone removes.
     *
     * @param items The items.
     * @return True if any item has an enchantment that is not a curse.
     */
    private static boolean hasStrippableEnchant(ItemStack... items) {
        for (ItemStack item : items) {
            if (Objects.isNull(item) || !item.hasItemMeta()) {
                continue;
            }
            for (Enchantment enchantment : item.getItemMeta().getEnchants().keySet()) {
                if (!enchantment.isCursed()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Finds the current template of the custom item that the input item was made as. A template matches when it is
     * the same material and the item has all of its tags, with the same value for every text tag.
     *
     * @param item The item.
     * @return A copy of the template, or null if no template matches.
     */
    private static ItemStack findTemplate(ItemStack item) {
        if (Objects.isNull(item) || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return null;
        }
        PersistentDataContainer heldContainer = item.getItemMeta().getPersistentDataContainer();
        if (heldContainer.isEmpty()) {
            return null;
        }

        // The template matching the most tags wins, so a Soulbound Elytra is never mistaken for a Netherite Elytra
        ItemStack bestTemplate = null;
        int bestScore = 0;
        for (ItemStack template : GuiCreativeItems.getAllItems()) {
            if (template.getType() != item.getType() || !template.hasItemMeta()) {
                continue;
            }
            int score = getMatchScore(template.getItemMeta().getPersistentDataContainer(), heldContainer);
            if (score > bestScore) {
                bestScore = score;
                bestTemplate = template;
            }
        }
        return Objects.isNull(bestTemplate) ? null : bestTemplate.clone();
    }

    /**
     * Provides how closely the item's tags match the template's tags.
     *
     * @param templateContainer The template's tags.
     * @param heldContainer The item's tags.
     * @return The number of template tags matched, or 0 if any of them is missing or different.
     */
    private static int getMatchScore(PersistentDataContainer templateContainer, PersistentDataContainer heldContainer) {
        Set<NamespacedKey> keys = templateContainer.getKeys();
        for (NamespacedKey key : keys) {
            if (!heldContainer.has(key)) {
                return 0;
            }

            // Text tags name the item (its set, arrow type or produce), while number tags are counters that change with use
            if (templateContainer.has(key, PersistentDataType.STRING)) {
                String templateValue = templateContainer.get(key, PersistentDataType.STRING);
                if (!heldContainer.has(key, PersistentDataType.STRING) || !Objects.equals(templateValue, heldContainer.get(key, PersistentDataType.STRING))) {
                    return 0;
                }
            }
        }
        return keys.size();
    }

    /**
     * Determines whether the item's name is the template's name, ignoring colors and case. Any other name was given by
     * the player and is kept.
     *
     * @param displayName The item's name.
     * @param templateMeta The template's meta.
     * @return True if the name is the template's name.
     */
    private static boolean isTemplateName(String displayName, ItemMeta templateMeta) {
        if (!templateMeta.hasDisplayName()) {
            return false;
        }
        return ChatUtils.stripColorFormatting(displayName).equalsIgnoreCase(ChatUtils.stripColorFormatting(templateMeta.getDisplayName()));
    }

    /**
     * Appends the lore line of the essence applied to the item after the template's lore.
     *
     * @param heldMeta The item's meta.
     * @param resultMeta The upgraded item's meta.
     */
    private static void keepEssenceLore(ItemMeta heldMeta, ItemMeta resultMeta) {
        String essenceType = heldMeta.getPersistentDataContainer().get(ESSENCE_TYPE, PersistentDataType.STRING);
        if (Objects.isNull(essenceType) || !heldMeta.hasLore()) {
            return;
        }
        String essenceName = null;
        for (Essence essence : ESSENCES) {
            if (("essence_" + essence.getEssenceName().toLowerCase(Locale.ROOT)).equals(essenceType)) {
                essenceName = essence.getEssenceName();
                break;
            }
        }
        if (Objects.isNull(essenceName)) {
            return;
        }

        List<String> lore = resultMeta.hasLore() ? new ArrayList<>(resultMeta.getLore()) : new ArrayList<>();
        for (String line : heldMeta.getLore()) {
            if (ChatUtils.stripColorFormatting(line).startsWith(essenceName) && !lore.contains(line)) {
                lore.add(line);
            }
        }
        resultMeta.setLore(lore);
    }

    /**
     * Copies the item's damage and anvil repair cost onto the upgraded item.
     *
     * @param heldMeta The item's meta.
     * @param resultMeta The upgraded item's meta.
     * @param type The upgraded item's material.
     */
    private static void keepDurability(ItemMeta heldMeta, ItemMeta resultMeta, Material type) {
        if (heldMeta instanceof Damageable heldDamageable && resultMeta instanceof Damageable resultDamageable && heldDamageable.hasDamage()) {
            int maxDamage = resultDamageable.hasMaxDamage() ? resultDamageable.getMaxDamage() : type.getMaxDurability();
            // Never breaks the item if the template now has less durability
            resultDamageable.setDamage(Math.min(heldDamageable.getDamage(), Math.max(0, maxDamage - 1)));
        }
        if (heldMeta instanceof Repairable heldRepairable && resultMeta instanceof Repairable resultRepairable && heldRepairable.hasRepairCost()) {
            resultRepairable.setRepairCost(heldRepairable.getRepairCost());
        }
    }
}
