package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.crops.CropType;
import com.aearost.aranarthcore.enums.Month;
import com.aearost.aranarthcore.items.produce.FruitSeason;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.FoodProperties;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import org.bukkit.Location;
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

    /** The most berries a single pick of a berry bush can give, with every bonus and the best month. */
    public static final int MAX_BERRY_HARVEST = 32;
    /** The most a crop that grows one item at a time, such as a Pumpkin or Cabbage, can give in a single harvest. */
    public static final int SINGLE_ITEM_MAX_HARVEST = 3;
    /** How many times its vanilla yield a crop can give at most in a single harvest, unless its best month gives more. */
    private static final int MAX_HARVEST_SCALE = 4;
    /** The hunger a whole Cake restores, the same as its 7 slices. */
    private static final int CAKE_NUTRITION = 14;
    /** The saturation a whole Cake gives, the same as its 7 slices. */
    private static final float CAKE_SATURATION = 2.8F;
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
     * Drops produce at a spot, with the current month's seasonal lore, capped at one stack.
     *
     * @param location Where to drop it.
     * @param type The produce.
     * @param amount How many to drop, nothing if 0 or less.
     */
    public static void dropProduce(Location location, ProduceType type, int amount) {
        if (amount <= 0) {
            return;
        }

        ItemStack item = new Produce(type).getItem();
        item.setAmount(Math.min(item.getMaxStackSize(), amount));
        updateSeedLore(item, location.getWorld());
        location.getWorld().dropItemNaturally(location, item);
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
     * Provides the most a single harvest can give with every bonus and in the best month: four times its yield before any
     * bonus, but never less than the best month gives on its own, so the seasonal peaks are kept.
     *
     * @param baseMax The most the crop gives before any bonus or seasonal multiplier.
     * @param season The vanilla crop whose seasonal yield it follows.
     * @return The most a single harvest can give.
     */
    public static int getMaxHarvest(int baseMax, Material season) {
        double peak = 0;
        for (Month month : Month.values()) {
            peak = Math.max(peak, getCropYieldMultiplier(month, season));
        }
        return (int) Math.ceil(Math.max(MAX_HARVEST_SCALE, peak) * baseMax);
    }

    /**
     * Caps the main drop of a vanilla crop harvest at the most a single harvest can give. Seeds are left alone.
     *
     * @param drop The material dropped.
     * @param amount The amount after every bonus and the seasonal multiplier.
     * @return The capped amount.
     */
    public static int capVanillaHarvest(Material drop, int amount) {
        int max = switch (drop) {
            case WHEAT -> getMaxHarvest(1, Material.WHEAT_SEEDS);
            case BEETROOT -> getMaxHarvest(1, Material.BEETROOT_SEEDS);
            case CARROT -> getMaxHarvest(5, Material.CARROT);
            case POTATO -> getMaxHarvest(5, Material.POTATO);
            case NETHER_WART -> getMaxHarvest(4, Material.NETHER_WART);
            case CACTUS -> getMaxHarvest(1, Material.CACTUS);
            case SUGAR_CANE -> getMaxHarvest(1, Material.SUGAR_CANE);
            case COCOA_BEANS -> getMaxHarvest(3, Material.COCOA_BEANS);
            case MELON_SLICE -> getMaxHarvest(7, Material.MELON_SEEDS);
            case PUMPKIN -> SINGLE_ITEM_MAX_HARVEST;
            case SWEET_BERRIES -> MAX_BERRY_HARVEST;
            default -> Integer.MAX_VALUE;
        };
        return Math.min(max, amount);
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
     * Determines if both items are the same vanilla berries, Apple, Melon Slice or Cookie, ignoring whether their eat speed was
     * already sped up.
     *
     * @param first The first item.
     * @param second The second item.
     * @return True if both items are the same food once their eat speed is matched.
     */
    public static boolean isSameSpedUpFood(ItemStack first, ItemStack second) {
        if (Objects.isNull(first) || Objects.isNull(second) || first.getType() != second.getType()) {
            return false;
        }
        if (getVanillaEatSeconds(first.getType()) == 0) {
            return false;
        }

        ItemStack firstClone = first.clone();
        ItemStack secondClone = second.clone();
        applyVanillaEatSpeed(firstClone);
        applyVanillaEatSpeed(secondClone);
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
     * Makes vanilla sweet berries and glow berries eaten as fast as every other berry, the vanilla Apple as fast as every
     * other fruit, and the Melon Slice and Cookie as fast as every other small fruit. A Cake can be eaten whole, as slowly
     * as any whole cake or pie, giving what eating each of its slices would. Stacks already at their speed are left alone,
     * so they keep stacking with each other.
     *
     * @param item The item.
     */
    public static void applyVanillaEatSpeed(ItemStack item) {
        if (Objects.isNull(item) || Objects.nonNull(Produce.getType(item))) {
            return;
        }
        float seconds = getVanillaEatSeconds(item.getType());
        if (seconds == 0) {
            return;
        }

        setEatSeconds(item, seconds);
        if (item.getType() == Material.CAKE && !item.hasData(DataComponentTypes.FOOD)) {
            item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(CAKE_NUTRITION).saturation(CAKE_SATURATION).build());
        }
    }

    /**
     * Determines if the item is a vanilla berry, fruit, Cookie or Cake that is eaten at its own speed instead of the vanilla one.
     *
     * @param item The item.
     * @return True if the item is vanilla Sweet Berries, Glow Berries, an Apple, a Melon Slice, a Cookie or a Cake.
     */
    public static boolean hasVanillaEatSpeed(ItemStack item) {
        return Objects.nonNull(item) && getVanillaEatSeconds(item.getType()) != 0 && Objects.isNull(Produce.getType(item));
    }

    /**
     * Provides how long a vanilla berry, fruit or whole Cake takes to eat on Aranarth.
     *
     * @param material The material.
     * @return The seconds, or 0 if the material keeps its vanilla eat speed.
     */
    private static float getVanillaEatSeconds(Material material) {
        return switch (material) {
            case SWEET_BERRIES, GLOW_BERRIES, MELON_SLICE, COOKIE -> ProduceType.SNACK_EAT_SECONDS;
            case APPLE -> ProduceType.FRUIT_EAT_SECONDS;
            case CAKE -> ProduceType.HEARTY_EAT_SECONDS;
            default -> 0;
        };
    }

    /**
     * Brings edible produce made before its eat speed or food values changed up to date, such as Pineapples from before
     * they were made more filling, so old and new stacks still stack with each other.
     *
     * @param item The item.
     */
    public static void applyProduceEatSpeed(ItemStack item) {
        ProduceType produce = Produce.getType(item);
        if (Objects.isNull(produce) || Objects.isNull(produce.getFood())) {
            return;
        }

        ProduceType.Food food = produce.getFood();
        FoodProperties current = item.getData(DataComponentTypes.FOOD);
        if (Objects.isNull(current) || current.nutrition() != food.nutrition() || current.saturation() != food.saturation()) {
            item.setData(DataComponentTypes.FOOD, FoodProperties.food().nutrition(food.nutrition()).saturation(food.saturation()).build());
        }
        setEatSeconds(item, food.seconds());
    }

    /**
     * Sets how long the item takes to eat, leaving it untouched if it already takes that long so it keeps stacking.
     *
     * @param item The item.
     * @param seconds How long it takes to eat.
     */
    public static void setEatSeconds(ItemStack item, float seconds) {
        Consumable current = item.getData(DataComponentTypes.CONSUMABLE);
        if (Objects.nonNull(current) && current.consumeSeconds() == seconds) {
            return;
        }
        item.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable().consumeSeconds(seconds)
                .animation(ItemUseAnimation.EAT).build());
    }
}
