package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.PastryType;
import com.aearost.aranarthcore.items.pastry.Pastry;
import org.bukkit.Material;
import org.bukkit.entity.Villager;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Provides pastries for trades: the Acorn Cookies and small pastries Farmer villagers sell, and the pastries the Wandering
 * Farmer brings.
 */
public class PastryUtils {

    private static final Random RANDOM = new Random();
    private static final int APPRENTICE = 2;
    private static final int JOURNEYMAN = 3;
    private static final int COOKIES_PER_EMERALD = 8;
    private static final int SMALL_PER_EMERALD = 3;
    private static final int MAX_USES = 12;
    private static final int APPRENTICE_XP = 5;
    private static final int JOURNEYMAN_XP = 10;
    private static final float PRICE_MULTIPLIER = 0.05F;

    /**
     * Gives a Farmer villager its pastry trades once it reaches their level: Acorn Cookies from Apprentice and one small
     * pastry from Journeyman. Each is added once, after the trades the villager already has.
     *
     * @param villager The villager.
     */
    public static void ensureFarmerTrades(Villager villager) {
        if (villager.getProfession() != Villager.Profession.FARMER || villager.getRecipeCount() == 0) {
            return;
        }

        boolean hasCookies = false;
        boolean hasSmall = false;
        for (MerchantRecipe recipe : villager.getRecipes()) {
            PastryType type = Pastry.getType(recipe.getResult());
            if (Objects.isNull(type)) {
                continue;
            }
            hasCookies |= type.getFamily() == PastryType.Family.COOKIE;
            hasSmall |= type.getFamily() == PastryType.Family.SMALL;
        }

        List<MerchantRecipe> recipes = new ArrayList<>(villager.getRecipes());
        boolean isChanged = false;
        if (!hasCookies && villager.getVillagerLevel() >= APPRENTICE) {
            recipes.add(createVillagerTrade(PastryType.ACORN_COOKIE, COOKIES_PER_EMERALD, APPRENTICE_XP));
            isChanged = true;
        }
        if (!hasSmall && villager.getVillagerLevel() >= JOURNEYMAN) {
            List<PastryType> small = PastryType.ofFamilies(PastryType.Family.SMALL);
            // The Mushroom Pasty is savoury, so Farmers only sell the sweet ones
            small.remove(PastryType.MUSHROOM_PASTY);
            recipes.add(createVillagerTrade(small.get(RANDOM.nextInt(small.size())), SMALL_PER_EMERALD, JOURNEYMAN_XP));
            isChanged = true;
        }
        if (isChanged) {
            villager.setRecipes(recipes);
        }
    }

    private static MerchantRecipe createVillagerTrade(PastryType type, int amount, int villagerXp) {
        MerchantRecipe recipe = new MerchantRecipe(createPastry(type, amount), 0, MAX_USES, true, villagerXp, PRICE_MULTIPLIER);
        recipe.addIngredient(new ItemStack(Material.EMERALD));
        return recipe;
    }

    /**
     * Picks random pastries of the given families that bake all year, each different.
     *
     * @param count How many to pick.
     * @param families The families to pick from.
     * @return The pastries, fewer if the families hold fewer.
     */
    public static List<PastryType> pickRandom(int count, PastryType.Family... families) {
        List<PastryType> pool = PastryType.ofFamilies(families);
        List<PastryType> picked = new ArrayList<>();
        while (picked.size() < count && !pool.isEmpty()) {
            picked.add(pool.remove(RANDOM.nextInt(pool.size())));
        }
        return picked;
    }

    /**
     * Creates the given amount of a pastry.
     *
     * @param type The pastry.
     * @param amount The amount.
     * @return The pastries.
     */
    public static ItemStack createPastry(PastryType type, int amount) {
        ItemStack item = new Pastry(type).getItem();
        item.setAmount(amount);
        return item;
    }

    /**
     * Brings a pastry made before its eat speed changed up to date, so old and new stacks still stack with each other.
     *
     * @param item The item.
     * @return True if the item was changed.
     */
    public static boolean migrateItem(ItemStack item) {
        PastryType type = Pastry.getType(item);
        if (Objects.isNull(type) || !type.isFood()) {
            return false;
        }

        ItemStack before = item.clone();
        CropUtils.setEatSeconds(item, type.getEatSeconds());
        return !before.equals(item);
    }

    /**
     * Brings every old pastry in the inventory up to date.
     *
     * @param inventory The inventory to scan.
     */
    public static void migrateInventory(Inventory inventory) {
        for (int i = 0; i < inventory.getSize(); i++) {
            ItemStack item = inventory.getItem(i);
            if (migrateItem(item)) {
                inventory.setItem(i, item);
            }
        }
    }
}
