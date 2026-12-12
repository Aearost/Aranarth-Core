package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.crops.CropType;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.items.produce.FruitSeason;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Handles updating crop seed item lore to display the current month's
 * grow speed and crop yield modifiers.
 */
public class CropUtils {

    public static final Set<Material> CROP_SEED_MATERIALS = EnumSet.of(
            Material.WHEAT_SEEDS,
            Material.BEETROOT_SEEDS,
            Material.CARROT,
            Material.POTATO,
            Material.NETHER_WART,
            Material.CACTUS,
            Material.COCOA_BEANS,
            Material.SUGAR_CANE,
            Material.MELON_SEEDS,
            Material.PUMPKIN_SEEDS,
            Material.SWEET_BERRIES
    );

    /**
     * Confirms if the input block is at its full maturity.
     *
     * @param block The block.
     * @return True if the crop is fully grown.
     */
    public static boolean getIsMature(Block block) {
        if (block.getBlockData() instanceof Ageable crop) {
            return crop.getMaximumAge() == crop.getAge();
        }
        return false;
    }

    /**
     * Maps a crop block material to the seed item material used as the key in
     * getCropYieldMultiplier and as the replanting item.
     *
     * @param blockType The block material.
     * @return The corresponding seed material.
     */
    public static Material getSeedMaterial(Material blockType) {
        return switch (blockType) {
            case WHEAT -> Material.WHEAT_SEEDS;
            case CARROTS -> Material.CARROT;
            case POTATOES -> Material.POTATO;
            case BEETROOTS -> Material.BEETROOT_SEEDS;
            case NETHER_WART -> Material.NETHER_WART;
            case CACTUS -> Material.CACTUS;
            case COCOA -> Material.COCOA_BEANS;
            case SUGAR_CANE -> Material.SUGAR_CANE;
            case MELON, MELON_STEM -> Material.MELON_SEEDS;
            case PUMPKIN, PUMPKIN_STEM -> Material.PUMPKIN_SEEDS;
            case SWEET_BERRY_BUSH -> Material.SWEET_BERRIES;
            default -> blockType;
        };
    }

    /**
     * Returns whether the given material is a tracked crop seed type.
     *
     * @param material The material to check.
     * @return True if the material is a tracked crop seed.
     */
    public static boolean isCropSeed(Material material) {
        return CROP_SEED_MATERIALS.contains(material);
    }

    /**
     * Displays the current month's crop grow speed and crop yield modifiers.
     *
     * @param item The item.
     * @param world The world that the item is in.
     */
    public static void updateSeedLore(ItemStack item, World world) {
        if (Objects.isNull(item) || item.getType() == Material.AIR) {
            return;
        }

        // Fruit, berries, vegetables and their seeds follow the seasons of sweet berries
        // Produce is checked first, as many are made from a vanilla seed or crop, such as Corn Seeds from Wheat Seeds
        Material source;
        ProduceType produce = Produce.getType(item);
        if (Objects.nonNull(produce)) {
            applyProduceEatSpeed(item);
            if (!produce.hasSeasonalLore()) {
                return;
            }
            if (produce.getKind() == ProduceType.Kind.FRUIT) {
                updateFruitLore(item, FruitSeason.of(produce.getId()));
                return;
            }
            source = CropType.seasonFor(produce);
        } else if (isCropSeed(item.getType())) {
            source = item.getType();
        } else {
            return;
        }

        double growthSpeed = getCropGrowthSpeed(AranarthUtils.getMonth(), source);
        // Speed should not go below 1x in the nether
        if (item.getType() == Material.NETHER_WART && Objects.nonNull(world) && world.getName().endsWith("_nether")) {
            if (growthSpeed < 1) {
                growthSpeed = 1;
            }
        }

        double yieldMultiplier = getCropYieldMultiplier(AranarthUtils.getMonth(), source);
        // Yield should not go below 1x in the nether
        if (item.getType() == Material.NETHER_WART && Objects.nonNull(world) && world.getName().endsWith("_nether")) {
            if (yieldMultiplier < 1) {
                yieldMultiplier = 1;
            }
        }

        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }

        boolean hasNoMultipliers = true;
        List<String> lore = new ArrayList<>();
        if (growthSpeed != 1) {
            hasNoMultipliers = false;
            lore.add(formatMultiplierLine(growthSpeed, "speed"));
        }
        if (yieldMultiplier != 1) {
            hasNoMultipliers = false;
            lore.add(formatMultiplierLine(yieldMultiplier, "yield"));
        }

        if (hasNoMultipliers) {
            lore.add(ChatUtils.translateToColor("&7&oNormal growth"));
        }

        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    /**
     * Displays the current month's season of a tree fruit.
     *
     * @param item The fruit.
     * @param season The fruit's season.
     */
    private static void updateFruitLore(ItemStack item, FruitSeason season) {
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return;
        }
        Month month = AranarthUtils.getMonth();
        List<String> lore = new ArrayList<>();
        int share = (int) Math.round(season.getShare(month) * 100);
        lore.add(ChatUtils.translateToColor((share >= 80 ? "&a" : share >= 50 ? "&e" : "&c") + "&o" + share + "% on trees"));
        double speed = season.getSpeed(month);
        lore.add(speed == 1 ? ChatUtils.translateToColor("&7&oNormal regrowth") : formatMultiplierLine(speed, "regrowth"));
        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    /**
     * Formats a multiplier as a colored lore line showing the percentage change.
     * Positive values are green, and negative values are red.
     *
     * @param multiplier The multiplier value (e.g. 1.5 = +50%).
     * @param multiplierType The type of multiplier to append.
     * @return The formatted line for the lore.
     */
    private static String formatMultiplierLine(double multiplier, String multiplierType) {
        int percent = (int) Math.round((multiplier - 1.0) * 100);
        String sign = percent >= 0 ? "+" : "";
        if (percent > 0) {
            return ChatUtils.translateToColor("&a&o" + sign + percent + "% " + multiplierType);
        } else {
            return ChatUtils.translateToColor("&c&o" + sign + percent + "% " + multiplierType);
        }
    }

    /**
     * Provides the multiplier of the crop growth speed in the given month for the input crop.
     *
     * @param month The month.
     * @param type The crop.
     * @return The multiplier of the crop growth speed in the given month for the input crop.
     */
    public static double getCropGrowthSpeed(Month month, Material type) {
        if (type == Material.WHEAT_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 1.0;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.25;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.25;
                case CALORVOR -> 1.5;
                case ARDORVOR -> 1.5;
                case SOLARVOR -> 1.5;
                case FOLLIVOR -> 1.5;
                case STRIGAVOR -> 1.25;
                case FAUNIVOR -> 1.0;
                case UMBRAVOR -> 0.75;
                case GLACIVOR -> 0.75;
                case FRIGORVOR -> 0.75;
                case OBSCURVOR -> 0.75;
            };
        } else if (type == Material.BEETROOT_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 0.5;
                case AQUINVOR -> 0.75;
                case VENTIVOR -> 0.75;
                case FLORIVOR -> 1.0;
                case AESTIVOR -> 1.0;
                case CALORVOR -> 1.25;
                case ARDORVOR -> 1.25;
                case SOLARVOR -> 1.5;
                case FOLLIVOR -> 1.5;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 2.0;
                case GLACIVOR -> 2.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 0.75;
            };
        } else if (type == Material.CARROT) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.5;
                case FLORIVOR -> 1.5;
                case AESTIVOR -> 2.0;
                case CALORVOR -> 2.5;
                case ARDORVOR -> 3.0;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 3.0;
                case UMBRAVOR -> 2.0;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.POTATO) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.25;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.5;
                case CALORVOR -> 1.75;
                case ARDORVOR -> 2.0;
                case SOLARVOR -> 2.0;
                case FOLLIVOR -> 2.0;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 1.25;
                case GLACIVOR -> 0.75;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.NETHER_WART) {
            return switch (month) {
                case IGNIVOR -> 0.25;
                case AQUINVOR -> 0.25;
                case VENTIVOR -> 0.25;
                case FLORIVOR -> 0.25;
                case AESTIVOR -> 0.25;
                case CALORVOR -> 0.25;
                case ARDORVOR -> 0.25;
                case SOLARVOR -> 0.25;
                case FOLLIVOR -> 0.25;
                case STRIGAVOR -> 0.25;
                case FAUNIVOR -> 0.25;
                case UMBRAVOR -> 1.0;
                case GLACIVOR -> 1.75;
                case FRIGORVOR -> 2.5;
                case OBSCURVOR -> 1.25;
            };
        } else if (type == Material.CACTUS) {
            return switch (month) {
                case IGNIVOR -> 1.0;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.0;
                case FLORIVOR -> 1.0;
                case AESTIVOR -> 1.0;
                case CALORVOR -> 1.0;
                case ARDORVOR -> 1.25;
                case SOLARVOR -> 1.25;
                case FOLLIVOR -> 1.25;
                case STRIGAVOR -> 1.5;
                case FAUNIVOR -> 1.25;
                case UMBRAVOR -> 1.0;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.COCOA_BEANS) {
            return switch (month) {
                case IGNIVOR -> 1.5;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 0.75;
                case FLORIVOR -> 0.5;
                case AESTIVOR -> 0.5;
                case CALORVOR -> 0.5;
                case ARDORVOR -> 0.75;
                case SOLARVOR -> 1.0;
                case FOLLIVOR -> 1.25;
                case STRIGAVOR -> 1.5;
                case FAUNIVOR -> 1.75;
                case UMBRAVOR -> 2.0;
                case GLACIVOR -> 2.0;
                case FRIGORVOR -> 2.0;
                case OBSCURVOR -> 2.0;
            };
        } else if (type == Material.SUGAR_CANE) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.0;
                case FLORIVOR -> 1.0;
                case AESTIVOR -> 1.0;
                case CALORVOR -> 1.0;
                case ARDORVOR -> 1.0;
                case SOLARVOR -> 1.0;
                case FOLLIVOR -> 0.75;
                case STRIGAVOR -> 0.75;
                case FAUNIVOR -> 0.5;
                case UMBRAVOR -> 0.5;
                case GLACIVOR -> 0.5;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.MELON_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.5;
                case FLORIVOR -> 1.5;
                case AESTIVOR -> 2.0;
                case CALORVOR -> 2.5;
                case ARDORVOR -> 3.0;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 1.0;
                case UMBRAVOR -> 0.75;
                case GLACIVOR -> 0.5;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.PUMPKIN_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.5;
                case FLORIVOR -> 1.5;
                case AESTIVOR -> 2.0;
                case CALORVOR -> 2.5;
                case ARDORVOR -> 3.0;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 1.0;
                case GLACIVOR -> 0.5;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.SWEET_BERRIES) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 1.75;
                case VENTIVOR -> 2.5;
                case FLORIVOR -> 3.5;
                case AESTIVOR -> 4.5;
                case CALORVOR -> 5.0;
                case ARDORVOR -> 5.0;
                case SOLARVOR -> 5.0;
                case FOLLIVOR -> 4.0;
                case STRIGAVOR -> 2.5;
                case FAUNIVOR -> 1.5;
                case UMBRAVOR -> 1.0;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        }
        return 1;
    }

    /**
     * Provides the multiplier of the crop yield in the given month for the input crop.
     *
     * @param month The month.
     * @param type The crop.
     * @return The multiplier of the crop yield in the given month for the input crop.
     */
    public static double getCropYieldMultiplier(Month month, Material type) {
        if (type == Material.WHEAT_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.25;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.5;
                case CALORVOR -> 1.75;
                case ARDORVOR -> 2.0;
                case SOLARVOR -> 2.0;
                case FOLLIVOR -> 2.0;
                case STRIGAVOR -> 1.5;
                case FAUNIVOR -> 1.0;
                case UMBRAVOR -> 0.75;
                case GLACIVOR -> 0.5;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.BEETROOT_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 0.75;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.25;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.75;
                case CALORVOR -> 2.25;
                case ARDORVOR -> 2.75;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 3.0;
                case UMBRAVOR -> 3.0;
                case GLACIVOR -> 0.75;
                case FRIGORVOR -> 0.5;
                case OBSCURVOR -> 0.5;
            };
        } else if (type == Material.CARROT) {
            return switch (month) {
                case IGNIVOR -> 1.0;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.25;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.5;
                case CALORVOR -> 1.75;
                case ARDORVOR -> 2.0;
                case SOLARVOR -> 2.0;
                case FOLLIVOR -> 2.0;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 1.25;
                case GLACIVOR -> 0.75;
                case FRIGORVOR -> 0.75;
                case OBSCURVOR -> 0.75;
            };
        } else if (type == Material.POTATO) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 1.5;
                case VENTIVOR -> 1.75;
                case FLORIVOR -> 1.75;
                case AESTIVOR -> 2.25;
                case CALORVOR -> 2.75;
                case ARDORVOR -> 3.0;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 3.0;
                case UMBRAVOR -> 2.0;
                case GLACIVOR -> 1.25;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.NETHER_WART) {
            return switch (month) {
                case IGNIVOR -> 1.5;
                case AQUINVOR -> 0.5;
                case VENTIVOR -> 0.25;
                case FLORIVOR -> 0.25;
                case AESTIVOR -> 0.25;
                case CALORVOR -> 0.25;
                case ARDORVOR -> 0.25;
                case SOLARVOR -> 0.25;
                case FOLLIVOR -> 0.25;
                case STRIGAVOR -> 0.25;
                case FAUNIVOR -> 0.5;
                case UMBRAVOR -> 2.0;
                case GLACIVOR -> 3.0;
                case FRIGORVOR -> 5.0;
                case OBSCURVOR -> 3.5;
            };
        } else if (type == Material.CACTUS) {
            return switch (month) {
                case IGNIVOR -> 1.0;
                case AQUINVOR -> 1.0;
                case VENTIVOR -> 1.0;
                case FLORIVOR -> 1.0;
                case AESTIVOR -> 1.25;
                case CALORVOR -> 1.75;
                case ARDORVOR -> 2.25;
                case SOLARVOR -> 2.75;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 1.25;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.COCOA_BEANS) {
            return switch (month) {
                case IGNIVOR -> 2.5;
                case AQUINVOR -> 2.0;
                case VENTIVOR -> 1.5;
                case FLORIVOR -> 1.25;
                case AESTIVOR -> 1.0;
                case CALORVOR -> 1.0;
                case ARDORVOR -> 1.25;
                case SOLARVOR -> 1.5;
                case FOLLIVOR -> 1.75;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 2.5;
                case UMBRAVOR -> 3.0;
                case GLACIVOR -> 3.0;
                case FRIGORVOR -> 3.0;
                case OBSCURVOR -> 3.0;
            };
        } else if (type == Material.SUGAR_CANE) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 2.0;
                case VENTIVOR -> 2.75;
                case FLORIVOR -> 3.5;
                case AESTIVOR -> 4.25;
                case CALORVOR -> 4.75;
                case ARDORVOR -> 5.0;
                case SOLARVOR -> 4.25;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 1.5;
                case UMBRAVOR -> 1.25;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.MELON_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 1.5;
                case VENTIVOR -> 2.0;
                case FLORIVOR -> 2.0;
                case AESTIVOR -> 2.25;
                case CALORVOR -> 2.5;
                case ARDORVOR -> 2.75;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 2.0;
                case FAUNIVOR -> 1.5;
                case UMBRAVOR -> 1.25;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.PUMPKIN_SEEDS) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 1.5;
                case VENTIVOR -> 1.75;
                case FLORIVOR -> 1.75;
                case AESTIVOR -> 2.25;
                case CALORVOR -> 2.75;
                case ARDORVOR -> 3.0;
                case SOLARVOR -> 3.0;
                case FOLLIVOR -> 3.0;
                case STRIGAVOR -> 3.0;
                case FAUNIVOR -> 2.0;
                case UMBRAVOR -> 1.5;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        } else if (type == Material.SWEET_BERRIES) {
            return switch (month) {
                case IGNIVOR -> 1.25;
                case AQUINVOR -> 1.75;
                case VENTIVOR -> 2.5;
                case FLORIVOR -> 3.0;
                case AESTIVOR -> 3.75;
                case CALORVOR -> 4.0;
                case ARDORVOR -> 4.0;
                case SOLARVOR -> 4.0;
                case FOLLIVOR -> 3.25;
                case STRIGAVOR -> 2.25;
                case FAUNIVOR -> 1.5;
                case UMBRAVOR -> 1.0;
                case GLACIVOR -> 1.0;
                case FRIGORVOR -> 1.0;
                case OBSCURVOR -> 1.0;
            };
        }
        return 1;
    }

    /**
     * Determines if the item shows how the season changes its growth and yield.
     */
    public static boolean hasSeasonalLore(ItemStack item) {
        if (Objects.isNull(item)) {
            return false;
        }
        ProduceType produce = Produce.getType(item);
        if (Objects.nonNull(produce)) {
            return produce.hasSeasonalLore();
        }
        return isCropSeed(item.getType());
    }

    /**
     * Determines if both items are the same seed or produce, ignoring the seasonal lore that changes every month.
     *
     * @param first The first item.
     * @param second The second item.
     * @return Confirmation of whether both items are the same seed or produce.
     */
    public static boolean isSameSeasonalItem(ItemStack first, ItemStack second) {
        if (Objects.isNull(first) || Objects.isNull(second) || first.getType() != second.getType()) {
            return false;
        }
        ProduceType firstProduce = Produce.getType(first);
        ProduceType secondProduce = Produce.getType(second);
        if (Objects.nonNull(firstProduce) || Objects.nonNull(secondProduce)) {
            return firstProduce == secondProduce;
        }
        return isCropSeed(first.getType());
    }

    /**
     * Determines if both items are the same vanilla sweet berries or glow berries, ignoring whether their eat speed was
     * already sped up.
     *
     * @param first The first item.
     * @param second The second item.
     * @return True if both items are the same berries once their eat speed is matched.
     */
    public static boolean isSameBerry(ItemStack first, ItemStack second) {
        if (Objects.isNull(first) || Objects.isNull(second) || first.getType() != second.getType()) {
            return false;
        }
        if (first.getType() != Material.SWEET_BERRIES && first.getType() != Material.GLOW_BERRIES) {
            return false;
        }

        ItemStack firstClone = first.clone();
        ItemStack secondClone = second.clone();
        applyBerryEatSpeed(firstClone);
        applyBerryEatSpeed(secondClone);
        return firstClone.isSimilar(secondClone);
    }

    public static void refreshInventory(Inventory inventory, World world) {
        ItemStack[] contents = inventory.getContents();
        for (int i = 0; i < contents.length; i++) {
            if (Objects.nonNull(contents[i]) && hasSeasonalLore(contents[i])) {
                CropUtils.updateSeedLore(contents[i], world);
                inventory.setItem(i, contents[i]);
            }
        }
    }

    /**
     * Makes vanilla sweet berries and glow berries eaten four times as fast, like every other berry. Stacks already sped
     * up are left alone, so they keep stacking with each other.
     *
     * @param item The item.
     */
    public static void applyBerryEatSpeed(ItemStack item) {
        if (Objects.isNull(item) || (item.getType() != Material.SWEET_BERRIES && item.getType() != Material.GLOW_BERRIES)
                || Objects.nonNull(Produce.getType(item))) {
            return;
        }

        setEatSeconds(item, ProduceType.BERRY_EAT_SECONDS);
    }

    /**
     * Brings edible produce made before its eat speed changed up to the current speed, so old and new stacks still
     * stack with each other.
     *
     * @param item The item.
     */
    public static void applyProduceEatSpeed(ItemStack item) {
        ProduceType produce = Produce.getType(item);
        if (Objects.isNull(produce) || Objects.isNull(produce.getFood())) {
            return;
        }

        setEatSeconds(item, produce.getFood().seconds());
    }

    private static void setEatSeconds(ItemStack item, float seconds) {
        Consumable current = item.getData(DataComponentTypes.CONSUMABLE);
        if (Objects.nonNull(current) && current.consumeSeconds() == seconds) {
            return;
        }
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(seconds)
                .animation(ItemUseAnimation.EAT).build());
    }
}
