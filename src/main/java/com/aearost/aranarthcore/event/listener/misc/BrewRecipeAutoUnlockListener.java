package com.aearost.aranarthcore.event.listener.misc;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.items.brew.BrewRecipe;
import com.aearost.aranarthcore.utils.BrewRecipeUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import com.dre.brewery.Brew;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.Objects;
import java.util.UUID;

import static com.aearost.aranarthcore.objects.CustomKeys.BREW_BREWER;

/**
 * Automatically unlocks a brew recipe in the brew book when a player picks up a perfect-quality brew,
 * whether from an inventory GUI click or from the ground.
 */
public class BrewRecipeAutoUnlockListener implements Listener {

    /**
     * BreweryX quality required to trigger a recipe unlock - 10 means every criterion was met exactly.
     */
    private static final int PERFECT_QUALITY = 10;

    public BrewRecipeAutoUnlockListener(AranarthCore plugin) {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack item = e.getCurrentItem();
        if (Objects.isNull(item)) {
            return;
        }
        checkAndUnlock(player, item);
    }

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent e) {
        // SmpVisitorListener already stopped this for a visitor, so nothing may react to it
        if (e.getEntity() instanceof Player visitor && SmpVisitorUtils.isVisitor(visitor)) {
            return;
        }

        if (!(e.getEntity() instanceof Player player)) {
            return;
        }
        checkAndUnlock(player, e.getItem().getItemStack());
    }

    private void checkAndUnlock(Player player, ItemStack item) {
        if (item.getType() != Material.POTION) {
            return;
        }

        // Only the player who originally filled this brew from the cauldron can unlock the recipe
        if (!item.hasItemMeta()) {
            return;
        }
        String brewerStr = item.getItemMeta().getPersistentDataContainer().get(BREW_BREWER, PersistentDataType.STRING);
        if (Objects.isNull(brewerStr) || !brewerStr.equals(player.getUniqueId().toString())) {
            return;
        }

        Brew brew = Brew.get(item);
        if (Objects.isNull(brew) || !brew.hasRecipe()) {
            return;
        }
        if (brew.getQuality() != PERFECT_QUALITY) {
            return;
        }

        String recipeId = brew.getCurrentRecipe().getId();
        BrewRecipe recipe = BrewRecipe.fromId(recipeId);
        if (Objects.isNull(recipe)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        if (BrewRecipeUtils.isMastered(uuid, recipe)) {
            return; // Already mastered - nothing new to do
        }

        boolean wasAlreadyUnlocked = BrewRecipeUtils.isUnlocked(uuid, recipe);
        boolean hasSecret = recipe.getSecretIngredientIndex() >= 0 && recipe.getTier() == BrewRecipe.Tier.LEGENDARY;

        BrewRecipeUtils.master(uuid, recipeId);

        if (!wasAlreadyUnlocked) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.recipe_mastered_added", "recipe", recipe.getDisplayName())));
        } else if (hasSecret) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "brew.recipe_mastered_secret", "recipe", recipe.getDisplayName())));
        }
    }
}
