package com.aearost.aranarthcore.event.crafting;

import com.aearost.aranarthcore.items.relic.RelicItemFactory;
import com.aearost.aranarthcore.items.relic.RelicItemFactory.AnvilResult;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CustomItemUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.RelicUtils;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;

/**
 * Handles a relic placed in an anvil: books apply only the relic's allowed enchantments, and a relic is never combined
 * with another relic or used as an ingredient.
 */
public class RelicAnvilPrepare {

    /**
     * Builds or blocks the anvil result when a relic is in one of the anvil slots.
     *
     * @param e The event.
     */
    public void execute(PrepareAnvilEvent e) {
        AnvilInventory anvil = e.getInventory();
        ItemStack left = anvil.getItem(0);
        ItemStack right = anvil.getItem(1);
        // Essences, ingots and other custom items are not a relic's raw material, so they never combine with it
        if (!RelicUtils.isRelic(left) || RelicUtils.containsRelic(right) || CustomItemUtils.isCustomItem(right)) {
            block(e);
            return;
        }

        if (Objects.nonNull(right) && right.getType() == Material.ENCHANTED_BOOK) {
            AnvilResult result = RelicItemFactory.applyEnchantedBook(left, right, e.getView().getRenameText());
            if (Objects.isNull(result)) {
                block(e);
                return;
            }
            e.setResult(result.item());
            e.getView().setRepairCost(result.cost());
            return;
        }

        // Renaming and repairing with the raw material are left to vanilla, as long as no other enchantment slips in
        if (Objects.nonNull(e.getResult()) && !RelicItemFactory.hasOnlyAllowedEnchantments(e.getResult())) {
            block(e);
        }
    }

    /**
     * Clears the result, telling the player only if there was a result to block.
     */
    private void block(PrepareAnvilEvent e) {
        boolean hadResult = Objects.nonNull(e.getResult()) && !e.getResult().isEmpty();
        e.setResult(null);
        if (hadResult && e.getView().getPlayer() instanceof Player player) {
            player.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(
                    ChatUtils.translateToColor(Lang.getFor(player, "crafting.cannot_use_ingredient"))));
        }
    }
}
