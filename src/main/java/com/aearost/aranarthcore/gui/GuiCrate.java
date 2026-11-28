package com.aearost.aranarthcore.gui;

import com.aearost.aranarthcore.items.GodAppleFragment;
import com.aearost.aranarthcore.items.HoneyGlazedHam;
import com.aearost.aranarthcore.items.aranarthium.clusters.CopperCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.DiamondCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.EmeraldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.GoldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.IronCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.LapisCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.QuartzCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.RedstoneCluster;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumAquatic;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumArdent;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumDwarven;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumEcho;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumElven;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumFae;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumIngot;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumScorched;
import com.aearost.aranarthcore.items.aranarthium.ingots.AranarthiumSoulbound;
import com.aearost.aranarthcore.items.essence.EssenceBeheading;
import com.aearost.aranarthcore.items.essence.EssenceBlank;
import com.aearost.aranarthcore.items.essence.EssenceLifesteal;
import com.aearost.aranarthcore.items.essence.EssenceMagnetism;
import com.aearost.aranarthcore.items.essence.EssencePlentiful;
import com.aearost.aranarthcore.items.essence.EssencePreservation;
import com.aearost.aranarthcore.items.essence.EssenceResilience;
import com.aearost.aranarthcore.items.key.KeyEpic;
import com.aearost.aranarthcore.items.key.KeyGodly;
import com.aearost.aranarthcore.items.key.KeyRare;
import com.aearost.aranarthcore.items.produce.Produce;
import com.aearost.aranarthcore.items.produce.ProduceType;
import com.aearost.aranarthcore.objects.CrateType;
import com.aearost.aranarthcore.utils.BrewRecipeUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.Lang;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class GuiCrate {

    private final Player player;
    private final Inventory initializedGui;

    public GuiCrate(Player player, CrateType type, List<Integer> indexes) {
        this.player = player;

        if (type == CrateType.RARE) {
            this.initializedGui = initializeRareCrate(player);
            // Updating the armor trims, cluster, and essence items here to allow for dynamic updates
            updateRareCrateItems(indexes.get(0), indexes.get(1), indexes.get(2));
        } else if (type == CrateType.EPIC) {
            this.initializedGui = initializeEpicCrate(player);
            // Updating the weapons, spawn eggs, clusters, essence, and ham/sniffer/shulker here to allow for dynamic updates
            updateEpicCrateItems(indexes.get(0), indexes.get(1), indexes.get(2), indexes.get(3), indexes.get(4));
        } else if (type == CrateType.GODLY) {
            this.initializedGui = initializeGodlyCrate(player);
            // Updating the enhanced aranarthium, spawn eggs, and alternating items to allow for dynamic updates
            updateGodlyCrateItems(indexes.get(0), indexes.get(1), indexes.get(2));
        } else {
            this.initializedGui = initializeVoteCrate(player);
            if (Objects.nonNull(indexes)) {
                updateVoteCrateItems(indexes.get(0), indexes.get(1), indexes.get(2));
            }
        }
    }

    public void openGui() {
        player.closeInventory();
        player.openInventory(initializedGui);
    }

    /**
     * Initializes the GUI of the Vote Crate.
     *
     * @param player The player viewing the contents of a Vote Crate.
     * @return The initialized inventory of the Vote Crate.
     */
    private Inventory initializeVoteCrate(Player player) {
        Inventory gui = GuiHolder.create(player, 27, Lang.getFor(player, "gui.crate.title_vote"));

        ItemStack money250 = new ItemStack(Material.GOLD_INGOT);
        ItemMeta money250Meta = money250.getItemMeta();
        money250Meta.setDisplayName(Lang.getFor(player, "gui.crate.money_vote"));
        List<String> money250Lore = new ArrayList<>();
        money250Lore.add(Lang.getFor(player, "gui.crate.chance_12"));
        money250Meta.setLore(money250Lore);
        money250.setItemMeta(money250Meta);
        gui.setItem(2, money250);

        gui.setItem(3, createVoteCrateFruit(player, 0));

        ItemStack iron = new ItemStack(Material.IRON_INGOT, 16);
        ItemMeta ironMeta = iron.getItemMeta();
        ironMeta.setDisplayName(Lang.getFor(player, "gui.crate.iron_ingot"));
        List<String> ironLore = new ArrayList<>();
        ironLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        ironMeta.setLore(ironLore);
        iron.setItemMeta(ironMeta);
        gui.setItem(5, iron);

        ItemStack gold = new ItemStack(Material.GOLD_INGOT, 16);
        ItemMeta goldMeta = gold.getItemMeta();
        goldMeta.setDisplayName(Lang.getFor(player, "gui.crate.gold_ingot"));
        List<String> goldLore = new ArrayList<>();
        goldLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        goldMeta.setLore(goldLore);
        gold.setItemMeta(goldMeta);
        gui.setItem(6, gold);

        ItemStack diamond = new ItemStack(Material.DIAMOND, 4);
        ItemMeta diamondMeta = diamond.getItemMeta();
        diamondMeta.setDisplayName(Lang.getFor(player, "gui.crate.diamond"));
        List<String> diamondLore = new ArrayList<>();
        diamondLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        diamondMeta.setLore(diamondLore);
        diamond.setItemMeta(diamondMeta);
        gui.setItem(10, diamond);

        ItemStack exp = new ItemStack(Material.EXPERIENCE_BOTTLE, 16);
        ItemMeta expMeta = exp.getItemMeta();
        expMeta.setDisplayName(Lang.getFor(player, "gui.crate.exp_bottle"));
        List<String> expLore = new ArrayList<>();
        expLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        expMeta.setLore(expLore);
        exp.setItemMeta(expMeta);
        gui.setItem(11, exp);

        ItemStack godAppleFragment = new GodAppleFragment().getItem();
        godAppleFragment.setAmount(4);
        ItemMeta godAppleFragmentMeta = godAppleFragment.getItemMeta();
        godAppleFragmentMeta.setDisplayName(Lang.getFor(player, "gui.crate.god_apple_fragment"));
        List<String> godAppleFragmentLore = new ArrayList<>();
        godAppleFragmentLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        godAppleFragmentMeta.setLore(godAppleFragmentLore);
        godAppleFragment.setItemMeta(godAppleFragmentMeta);
        gui.setItem(15, godAppleFragment);

        ItemStack emerald = new ItemStack(Material.EMERALD, 8);
        ItemMeta emeraldMeta = emerald.getItemMeta();
        emeraldMeta.setDisplayName(Lang.getFor(player, "gui.crate.emerald"));
        List<String> emeraldLore = new ArrayList<>();
        emeraldLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        emeraldMeta.setLore(emeraldLore);
        emerald.setItemMeta(emeraldMeta);
        gui.setItem(16, emerald);

        ItemStack votePoints10 = new ItemStack(Material.PAPER, 1);
        ItemMeta votePoints10Meta = votePoints10.getItemMeta();
        votePoints10Meta.setDisplayName(Lang.getFor(player, "gui.crate.vote_points_10"));
        List<String> votePoints10Lore = new ArrayList<>();
        votePoints10Lore.add(Lang.getFor(player, "gui.crate.chance_5"));
        votePoints10Meta.setLore(votePoints10Lore);
        votePoints10.setItemMeta(votePoints10Meta);
        gui.setItem(20, votePoints10);

        ItemStack rods = new ItemStack(Material.BLAZE_ROD, 8);
        ItemMeta rodsMeta = rods.getItemMeta();
        rodsMeta.setDisplayName(Lang.getFor(player, "gui.crate.blaze_rod"));
        List<String> rodsLore = new ArrayList<>();
        rodsLore.add(Lang.getFor(player, "gui.crate.chance_5_alt"));
        rodsMeta.setLore(rodsLore);
        rods.setItemMeta(rodsMeta);
        gui.setItem(21, rods);

        ItemStack defaultRecipeMap = BrewRecipeUtils.createCyclingRecipeMapDisplay(player, 0);
        List<String> recipeMapLore = new ArrayList<>();
        ItemMeta defaultRecipeMapMeta = defaultRecipeMap.getItemMeta();
        recipeMapLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        defaultRecipeMapMeta.setLore(recipeMapLore);
        defaultRecipeMap.setItemMeta(defaultRecipeMapMeta);
        gui.setItem(23, defaultRecipeMap);

        ItemStack rareKey = new KeyRare().getItem();
        ItemMeta rareKeyMeta = rareKey.getItemMeta();
        rareKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.rare_key"));
        List<String> rareKeyLore = new ArrayList<>();
        rareKeyLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        rareKeyMeta.setLore(rareKeyLore);
        rareKey.setItemMeta(rareKeyMeta);
        gui.setItem(24, rareKey);

        // Fill empty slots with the blank item
        ItemStack blank = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
        blank.setItemMeta(blankMeta);
        for (int i = 0; i < gui.getSize(); i++) {
            if (Objects.isNull(gui.getItem(i))) {
                gui.setItem(i, blank);
            }
        }
        return gui;
    }

    /**
     * Initializes the GUI of the Rare Crate.
     *
     * @param player The player viewing the contents of a Rare Crate.
     * @return The initialized inventory of the Rare Crate.
     */
    private Inventory initializeRareCrate(Player player) {
        Inventory gui = GuiHolder.create(player, 27, Lang.getFor(player, "gui.crate.title_rare"));

        ItemStack money1000 = new ItemStack(Material.GOLD_INGOT);
        ItemMeta money1000Meta = money1000.getItemMeta();
        money1000Meta.setDisplayName(Lang.getFor(player, "gui.crate.money_rare"));
        List<String> money1000Lore = new ArrayList<>();
        money1000Lore.add(Lang.getFor(player, "gui.crate.chance_12"));
        money1000Meta.setLore(money1000Lore);
        money1000.setItemMeta(money1000Meta);
        gui.setItem(2, money1000);

        ItemStack mending = new ItemStack(Material.ENCHANTED_BOOK, 16);
        EnchantmentStorageMeta mendingMeta = (EnchantmentStorageMeta) mending.getItemMeta();
        mendingMeta.addStoredEnchant(Enchantment.MENDING, 0, true);
        mendingMeta.setDisplayName(Lang.getFor(player, "gui.crate.mending_book"));
        List<String> mendingLore = new ArrayList<>();
        mendingLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        mendingMeta.setLore(mendingLore);
        mending.setItemMeta(mendingMeta);
        gui.setItem(3, mending);

        ItemStack honeyGlazedHamRare = new HoneyGlazedHam().getItem();
        honeyGlazedHamRare.setAmount(32);
        ItemMeta honeyGlazedHamRareMeta = honeyGlazedHamRare.getItemMeta();
        List<String> honeyGlazedHamRareLore = new ArrayList<>();
        honeyGlazedHamRareLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        honeyGlazedHamRareMeta.setLore(honeyGlazedHamRareLore);
        honeyGlazedHamRare.setItemMeta(honeyGlazedHamRareMeta);
        gui.setItem(5, honeyGlazedHamRare);

        ItemStack diamond = new ItemStack(Material.DIAMOND, 16);
        ItemMeta diamondMeta = diamond.getItemMeta();
        diamondMeta.setDisplayName(Lang.getFor(player, "gui.crate.diamond"));
        List<String> diamondLore = new ArrayList<>();
        diamondLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        diamondMeta.setLore(diamondLore);
        diamond.setItemMeta(diamondMeta);
        gui.setItem(6, diamond);

        ItemStack enchantedGoldenApple = new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 4);
        ItemMeta enchantedGoldenAppleMeta = enchantedGoldenApple.getItemMeta();
        enchantedGoldenAppleMeta.setDisplayName(Lang.getFor(player, "gui.crate.enchanted_apple"));
        List<String> enchantedGoldenAppleLore = new ArrayList<>();
        enchantedGoldenAppleLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        enchantedGoldenAppleMeta.setLore(enchantedGoldenAppleLore);
        enchantedGoldenApple.setItemMeta(enchantedGoldenAppleMeta);
        gui.setItem(10, enchantedGoldenApple);

        ItemStack ominousTrialKey = new ItemStack(Material.OMINOUS_TRIAL_KEY, 1);
        ItemMeta ominousTrialKeyMeta = ominousTrialKey.getItemMeta();
        ominousTrialKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.ominous_key"));
        List<String> ominousTrialKeyLore = new ArrayList<>();
        ominousTrialKeyLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        ominousTrialKeyMeta.setLore(ominousTrialKeyLore);
        ominousTrialKey.setItemMeta(ominousTrialKeyMeta);
        gui.setItem(11, ominousTrialKey);

        ItemStack totem = new ItemStack(Material.TOTEM_OF_UNDYING, 1);
        ItemMeta totemMeta = totem.getItemMeta();
        totemMeta.setDisplayName(Lang.getFor(player, "gui.crate.totem"));
        List<String> totemLore = new ArrayList<>();
        totemLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        totemMeta.setLore(totemLore);
        totem.setItemMeta(totemMeta);
        gui.setItem(16, totem);

        ItemStack netherite2 = new ItemStack(Material.NETHERITE_INGOT, 2);
        ItemMeta netherite2Meta = netherite2.getItemMeta();
        netherite2Meta.setDisplayName(Lang.getFor(player, "gui.crate.netherite_ingot"));
        List<String> netherite2Lore = new ArrayList<>();
        netherite2Lore.add(Lang.getFor(player, "gui.crate.chance_5"));
        netherite2Meta.setLore(netherite2Lore);
        netherite2.setItemMeta(netherite2Meta);
        gui.setItem(21, netherite2);

        ItemStack epicKey = new KeyEpic().getItem();
        ItemMeta epicKeyMeta = epicKey.getItemMeta();
        epicKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.epic_key"));
        List<String> epicKeyLore = new ArrayList<>();
        epicKeyLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        epicKeyMeta.setLore(epicKeyLore);
        epicKey.setItemMeta(epicKeyMeta);
        gui.setItem(24, epicKey);

        // Fill empty slots with the blank item
        ItemStack blank = new ItemStack(Material.ORANGE_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
        blank.setItemMeta(blankMeta);
        for (int i = 0; i < gui.getSize(); i++) {
            if (Objects.isNull(gui.getItem(i))) {
                gui.setItem(i, blank);
            }
        }
        return gui;
    }

    /**
     * Initializes the GUI of the Epic Crate.
     *
     * @param player The player viewing the contents of a Epic Crate.
     * @return The initialized inventory of the Epic Crate.
     */
    private Inventory initializeEpicCrate(Player player) {
        Inventory gui = GuiHolder.create(player, 27, Lang.getFor(player, "gui.crate.title_epic"));

        ItemStack money5000 = new ItemStack(Material.GOLD_INGOT);
        ItemMeta money5000Meta = money5000.getItemMeta();
        money5000Meta.setDisplayName(Lang.getFor(player, "gui.crate.money_epic"));
        List<String> money5000Lore = new ArrayList<>();
        money5000Lore.add(Lang.getFor(player, "gui.crate.chance_12"));
        money5000Meta.setLore(money5000Lore);
        money5000.setItemMeta(money5000Meta);
        gui.setItem(2, money5000);

        ItemStack netherite = new ItemStack(Material.NETHERITE_INGOT, 4);
        ItemMeta netheriteMeta = netherite.getItemMeta();
        netheriteMeta.setDisplayName(Lang.getFor(player, "gui.crate.netherite_ingot"));
        List<String> netheriteLore = new ArrayList<>();
        netheriteLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        netheriteMeta.setLore(netheriteLore);
        netherite.setItemMeta(netheriteMeta);
        gui.setItem(5, netherite);

        ItemStack diamond = new ItemStack(Material.DIAMOND, 64);
        ItemMeta diamondMeta = diamond.getItemMeta();
        diamondMeta.setDisplayName(Lang.getFor(player, "gui.crate.diamond"));
        List<String> diamondLore = new ArrayList<>();
        diamondLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        diamondMeta.setLore(diamondLore);
        diamond.setItemMeta(diamondMeta);
        gui.setItem(6, diamond);

        ItemStack mcmmo10 = new ItemStack(Material.PAPER, 1);
        ItemMeta mcmmo10Meta = mcmmo10.getItemMeta();
        mcmmo10Meta.setDisplayName(Lang.getFor(player, "gui.crate.mcmmo_10"));
        List<String> mcmmo10Lore = new ArrayList<>();
        mcmmo10Lore.add(Lang.getFor(player, "gui.crate.chance_8"));
        mcmmo10Meta.setLore(mcmmo10Lore);
        mcmmo10.setItemMeta(mcmmo10Meta);
        gui.setItem(16, mcmmo10);

        ItemStack rareKey3 = new KeyRare().getItem();
        rareKey3.setAmount(3);
        ItemMeta rareKey3Meta = rareKey3.getItemMeta();
        rareKey3Meta.setDisplayName(Lang.getFor(player, "gui.crate.rare_key"));
        List<String> rareKey3Lore = new ArrayList<>();
        rareKey3Lore.add(Lang.getFor(player, "gui.crate.chance_5"));
        rareKey3Meta.setLore(rareKey3Lore);
        rareKey3.setItemMeta(rareKey3Meta);
        gui.setItem(20, rareKey3);

        ItemStack epicKey2 = new KeyEpic().getItem();
        epicKey2.setAmount(2);
        ItemMeta epicKey2Meta = epicKey2.getItemMeta();
        epicKey2Meta.setDisplayName(Lang.getFor(player, "gui.crate.epic_key"));
        List<String> epicKey2Lore = new ArrayList<>();
        epicKey2Lore.add(Lang.getFor(player, "gui.crate.chance_5"));
        epicKey2Meta.setLore(epicKey2Lore);
        epicKey2.setItemMeta(epicKey2Meta);
        gui.setItem(21, epicKey2);

        ItemStack godlyKey = new KeyGodly().getItem();
        ItemMeta godlyKeyMeta = godlyKey.getItemMeta();
        godlyKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.godly_key"));
        List<String> godlyKeyLore = new ArrayList<>();
        godlyKeyLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        godlyKeyMeta.setLore(godlyKeyLore);
        godlyKey.setItemMeta(godlyKeyMeta);
        gui.setItem(24, godlyKey);

        // Fill empty slots with the blank item
        ItemStack blank = new ItemStack(Material.CYAN_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
        blank.setItemMeta(blankMeta);
        for (int i = 0; i < gui.getSize(); i++) {
            if (Objects.isNull(gui.getItem(i))) {
                gui.setItem(i, blank);
            }
        }
        return gui;
    }

    /**
     * Initializes the GUI of the Godly Crate.
     *
     * @param player The player viewing the contents of a Godly Crate.
     * @return The initialized inventory of the Godly Crate.
     */
    private Inventory initializeGodlyCrate(Player player) {
        Inventory gui = GuiHolder.create(player, 27, Lang.getFor(player, "gui.crate.title_godly"));

        ItemStack aranarthium = new AranarthiumIngot().getItem();
        ItemMeta aranarthiumMeta = aranarthium.getItemMeta();
        List<String> aranarthiumLore = new ArrayList<>();
        aranarthiumLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        aranarthiumMeta.setLore(aranarthiumLore);
        aranarthium.setItemMeta(aranarthiumMeta);
        gui.setItem(2, aranarthium);

        ItemStack mcmmo30 = new ItemStack(Material.PAPER, 1);
        ItemMeta mcmmo30Meta = mcmmo30.getItemMeta();
        mcmmo30Meta.setDisplayName(Lang.getFor(player, "gui.crate.mcmmo_30"));
        List<String> mcmmo30Lore = new ArrayList<>();
        mcmmo30Lore.add(Lang.getFor(player, "gui.crate.chance_8"));
        mcmmo30Meta.setLore(mcmmo30Lore);
        mcmmo30.setItemMeta(mcmmo30Meta);
        gui.setItem(10, mcmmo30);

        ItemStack netherStar = new ItemStack(Material.NETHER_STAR, 1);
        ItemMeta netherStarMeta = netherStar.getItemMeta();
        netherStarMeta.setDisplayName(Lang.getFor(player, "gui.crate.nether_star"));
        List<String> netherStarLore = new ArrayList<>();
        netherStarLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        netherStarMeta.setLore(netherStarLore);
        netherStar.setItemMeta(netherStarMeta);
        gui.setItem(6, netherStar);

        ItemStack plentiful = new EssencePlentiful().getItem();
        ItemMeta plentifulMeta = plentiful.getItemMeta();
        List<String> plentifulLore = new ArrayList<>();
        plentifulLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        plentifulMeta.setLore(plentifulLore);
        plentiful.setItemMeta(plentifulMeta);
        gui.setItem(23, plentiful);

        ItemStack lifesteal = new EssenceLifesteal().getItem();
        ItemMeta lifestealMeta = lifesteal.getItemMeta();
        List<String> lifestealLore = new ArrayList<>();
        lifestealLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        lifestealMeta.setLore(lifestealLore);
        lifesteal.setItemMeta(lifestealMeta);
        gui.setItem(15, lifesteal);

        ItemStack preservation = new EssencePreservation().getItem();
        ItemMeta preservationMeta = preservation.getItemMeta();
        List<String> preservationLore = new ArrayList<>();
        preservationLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        preservationMeta.setLore(preservationLore);
        preservation.setItemMeta(preservationMeta);
        gui.setItem(16, preservation);

        ItemStack epicKey = new KeyEpic().getItem();
        epicKey.setAmount(3);
        ItemMeta epicKeyMeta = epicKey.getItemMeta();
        epicKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.epic_key"));
        List<String> epicKeyLore = new ArrayList<>();
        epicKeyLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        epicKeyMeta.setLore(epicKeyLore);
        epicKey.setItemMeta(epicKeyMeta);
        gui.setItem(20, epicKey);

        ItemStack discount30 = new ItemStack(Material.PAPER, 1);
        ItemMeta discount30Meta = discount30.getItemMeta();
        discount30Meta.setDisplayName(Lang.getFor(player, "gui.crate.discount_30"));
        List<String> discount30Lore = new ArrayList<>();
        discount30Lore.add(Lang.getFor(player, "gui.crate.chance_5"));
        discount30Meta.setLore(discount30Lore);
        discount30.setItemMeta(discount30Meta);
        gui.setItem(21, discount30);

        ItemStack godlyKey = new KeyGodly().getItem();
        godlyKey.setAmount(2);
        ItemMeta godlyKeyMeta = godlyKey.getItemMeta();
        godlyKeyMeta.setDisplayName(Lang.getFor(player, "gui.crate.godly_key"));
        List<String> godlyKeyLore = new ArrayList<>();
        godlyKeyLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        godlyKeyMeta.setLore(godlyKeyLore);
        godlyKey.setItemMeta(godlyKeyMeta);
        gui.setItem(24, godlyKey);

        // Fill empty slots with the blank item
        ItemStack blank = new ItemStack(Material.PURPLE_STAINED_GLASS_PANE);
        ItemMeta blankMeta = blank.getItemMeta();
        blankMeta.setDisplayName(ChatUtils.translateToColor("&f"));
        blank.setItemMeta(blankMeta);
        for (int i = 0; i < gui.getSize(); i++) {
            if (Objects.isNull(gui.getItem(i))) {
                gui.setItem(i, blank);
            }
        }
        return gui;
    }

    /**
     * Updates the cycling items in the Vote Crate GUI.
     *
     * @param rodIndex 0 = Blaze Rod, 1 = Breeze Rod
     * @param recipeMapIndex Index into the list of MIDDLE-tier recipes.
     * @param fruitIndex Index into the fruit that can be rolled, starting from the Pear.
     */
    public void updateVoteCrateItems(int rodIndex, int recipeMapIndex, int fruitIndex) {
        initializedGui.setItem(3, createVoteCrateFruit(player, fruitIndex));

        ItemStack rod;
        String rodName;
        String rodColor;
        if (rodIndex == 0) {
            rod = new ItemStack(Material.BLAZE_ROD, 8);
            rodName = Lang.getFor(player, "gui.crate.blaze_rod");
            rodColor = Lang.getFor(player, "gui.crate.chance_5");
        } else {
            rod = new ItemStack(Material.BREEZE_ROD, 8);
            rodName = Lang.getFor(player, "gui.crate.breeze_rod");
            rodColor = Lang.getFor(player, "gui.crate.chance_5");
        }
        ItemMeta rodMeta = rod.getItemMeta();
        rodMeta.setDisplayName(ChatUtils.translateToColor(rodName));
        List<String> rodLore = new ArrayList<>();
        rodLore.add(ChatUtils.translateToColor(rodColor));
        rodMeta.setLore(rodLore);
        rod.setItemMeta(rodMeta);
        initializedGui.setItem(21, rod);

        ItemStack recipeMap = BrewRecipeUtils.createCyclingRecipeMapDisplay(player, recipeMapIndex);
        ItemMeta recipeMapMeta = recipeMap.getItemMeta();
        List<String> recipeMapLore = new ArrayList<>();
        recipeMapLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        recipeMapMeta.setLore(recipeMapLore);
        recipeMap.setItemMeta(recipeMapMeta);
        initializedGui.setItem(23, recipeMap);
    }

    /**
     * Provides the display of a fruit that can be rolled from a Vote Crate, named after the fruit itself.
     *
     * @param player The player viewing the Vote Crate.
     * @param fruitIndex Index into the fruit that can be rolled, where 0 is the Pear. Wraps around.
     * @return The fruit display item.
     */
    private static ItemStack createVoteCrateFruit(Player player, int fruitIndex) {
        List<ItemStack> fruits = Produce.getVoteCrateFruitItems();
        int pearIndex = ProduceType.getVoteCrateFruit().indexOf(ProduceType.PEAR);
        ItemStack fruit = fruits.get(Math.floorMod(fruitIndex + Math.max(pearIndex, 0), fruits.size()));
        fruit.setAmount(8);
        ItemMeta fruitMeta = fruit.getItemMeta();
        fruitMeta.setDisplayName(boldAfterColor(Lang.getFor(player, Produce.getLangKey(fruit))));
        List<String> fruitLore = new ArrayList<>();
        fruitLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        fruitMeta.setLore(fruitLore);
        fruit.setItemMeta(fruitMeta);
        return fruit;
    }

    /**
     * Makes a translated name bold, keeping its leading colour so it matches the other crate rewards.
     *
     * @param name The translated name.
     * @return The bold name.
     */
    private static String boldAfterColor(String name) {
        int i = 0;
        while (i + 1 < name.length() && name.charAt(i) == ChatColor.COLOR_CHAR) {
            i += 2;
        }
        return name.substring(0, i) + ChatColor.BOLD + name.substring(i);
    }

    /**
     * Provides the armor trim, cluster, and essence that are associated to the input indexes for a Rare Crate.
     *
     * @param armorTrimIndex The index of the armor trim.
     * @param clusterIndex The index of the cluster.
     * @param essenceIndex The index of the essence.
     */
    public void updateRareCrateItems(int armorTrimIndex, int clusterIndex, int essenceIndex) {
        // Cycle through the Armor Trims
        ItemStack trim = null;
        switch (armorTrimIndex) {
            case 1 -> trim = new ItemStack(Material.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 2 -> trim = new ItemStack(Material.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 3 -> trim = new ItemStack(Material.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 4 -> trim = new ItemStack(Material.COAST_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 5 -> trim = new ItemStack(Material.VEX_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 6 -> trim = new ItemStack(Material.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 7 -> trim = new ItemStack(Material.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 8 -> trim = new ItemStack(Material.EYE_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 9 -> trim = new ItemStack(Material.HOST_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 10 -> trim = new ItemStack(Material.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 11 -> trim = new ItemStack(Material.WILD_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 12 -> trim = new ItemStack(Material.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 13 -> trim = new ItemStack(Material.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 14 -> trim = new ItemStack(Material.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 15 -> trim = new ItemStack(Material.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 16 -> trim = new ItemStack(Material.WARD_ARMOR_TRIM_SMITHING_TEMPLATE);
            case 17 -> trim = new ItemStack(Material.RIB_ARMOR_TRIM_SMITHING_TEMPLATE);
            default -> trim = new ItemStack(Material.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE);
        }
        ItemMeta cycledArmorTrimMeta = trim.getItemMeta();
        String trimName = trim.getType().name().split("_")[0].toLowerCase();
        trimName = trimName.substring(0, 1).toUpperCase() + trimName.substring(1) + " Armor Trim";
        if (trimName.startsWith("Ward") || trimName.startsWith("Spire") || trimName.startsWith("Eye") || trimName.startsWith("Vex")) {
            trimName = "&b&l" + trimName;
        } else if (trimName.startsWith("Silence")) {
            trimName = "&d&l" + trimName;
        } else {
            trimName = "&e&l" + trimName;
        }
        cycledArmorTrimMeta.setDisplayName(ChatUtils.translateToColor(trimName));
        List<String> cycledArmorTrimLore = new ArrayList<>();
        cycledArmorTrimLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        cycledArmorTrimMeta.setLore(cycledArmorTrimLore);
        trim.setItemMeta(cycledArmorTrimMeta);
        initializedGui.setItem(15, trim);

        ItemStack cluster = null;
        switch (clusterIndex) {
            case 1 -> cluster = new IronCluster().getItem();
            case 2 -> cluster = new GoldCluster().getItem();
            case 3 -> cluster = new QuartzCluster().getItem();
            case 4 -> cluster = new LapisCluster().getItem();
            case 5 -> cluster = new RedstoneCluster().getItem();
            case 6 -> cluster = new DiamondCluster().getItem();
            case 7 -> cluster = new EmeraldCluster().getItem();
            default -> cluster = new CopperCluster().getItem();
        }
        ItemMeta cycledClusterMeta = cluster.getItemMeta();
        List<String> cycledClusterLore = new ArrayList<>();
        cycledClusterLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        cycledClusterMeta.setLore(cycledClusterLore);
        cluster.setItemMeta(cycledClusterMeta);
        initializedGui.setItem(23, cluster);

        // Cycle through the essences (Beheading, Blank)
        ItemStack essence = essenceIndex == 1 ? new EssenceBlank().getItem() : new EssenceBeheading().getItem();
        ItemMeta cycledEssenceMeta = essence.getItemMeta();
        List<String> cycledEssenceLore = new ArrayList<>();
        cycledEssenceLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        cycledEssenceMeta.setLore(cycledEssenceLore);
        essence.setItemMeta(cycledEssenceMeta);
        initializedGui.setItem(20, essence);
    }

    /**
     * Provides the weapon, spawn egg, cluster, essence, and ham/sniffer/shulker that are associated to the input indexes for an Epic Crate.
     *
     * @param eggIndex The index of the spawn egg.
     * @param clusterIndex The index of the cluster.
     * @param essenceIndex The index of the essence.
     * @param weaponIndex The index of the cycling weapon.
     * @param hamSnifferShulkerIndex The index of the ham/sniffer egg/shulker shell rotation.
     */
    public void updateEpicCrateItems(int eggIndex, int clusterIndex, int essenceIndex, int weaponIndex, int hamSnifferShulkerIndex) {
        // Cycle through weapons (trident, elytra, conduit, heavy core)
        ItemStack weapon = null;
        String weaponName = "";
        switch (weaponIndex) {
            case 1 -> {
                weapon = new ItemStack(Material.ELYTRA, 1);
                weaponName = Lang.getFor(player, "gui.crate.elytra");
            }
            case 2 -> {
                weapon = new ItemStack(Material.CONDUIT, 1);
                weaponName = Lang.getFor(player, "gui.crate.conduit");
            }
            case 3 -> {
                weapon = new ItemStack(Material.HEAVY_CORE, 1);
                weaponName = Lang.getFor(player, "gui.crate.heavy_core");
            }
            default -> {
                weapon = new ItemStack(Material.TRIDENT, 1);
                weaponName = Lang.getFor(player, "gui.crate.trident");
            }
        }
        ItemMeta cycledWeaponMeta = weapon.getItemMeta();
        cycledWeaponMeta.setDisplayName(ChatUtils.translateToColor(weaponName));
        List<String> cycledWeaponLore = new ArrayList<>();
        cycledWeaponLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        cycledWeaponMeta.setLore(cycledWeaponLore);
        weapon.setItemMeta(cycledWeaponMeta);
        initializedGui.setItem(10, weapon);

        // Cycle through the spawn eggs
        ItemStack egg = null;
        switch (eggIndex) {
            case 1 -> egg = new ItemStack(Material.SPIDER_SPAWN_EGG);
            case 2 -> egg = new ItemStack(Material.SKELETON_SPAWN_EGG);
            case 3 -> egg = new ItemStack(Material.CAVE_SPIDER_SPAWN_EGG);
            default -> egg = new ItemStack(Material.ZOMBIE_SPAWN_EGG);
        }
        egg.setAmount(1);
        ItemMeta cycledEggMeta = egg.getItemMeta();
        if (egg.getType() == Material.SPIDER_SPAWN_EGG) {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.spider_egg"));
        } else if (egg.getType() == Material.SKELETON_SPAWN_EGG) {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.skeleton_egg"));
        } else if (egg.getType() == Material.CAVE_SPIDER_SPAWN_EGG) {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.cave_spider_egg"));
        } else {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.zombie_egg"));
        }
        List<String> cycledEggLore = new ArrayList<>();
        cycledEggLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        cycledEggMeta.setLore(cycledEggLore);
        egg.setItemMeta(cycledEggMeta);
        initializedGui.setItem(11, egg);

        // Cycle through the Clusters
        ItemStack cluster = null;
        switch (clusterIndex) {
            case 1 -> cluster = new IronCluster().getItem();
            case 2 -> cluster = new GoldCluster().getItem();
            case 3 -> cluster = new QuartzCluster().getItem();
            case 4 -> cluster = new LapisCluster().getItem();
            case 5 -> cluster = new RedstoneCluster().getItem();
            case 6 -> cluster = new DiamondCluster().getItem();
            case 7 -> cluster = new EmeraldCluster().getItem();
            default -> cluster = new CopperCluster().getItem();
        }
        cluster.setAmount(4);
        ItemMeta cycledClusterMeta = cluster.getItemMeta();
        cycledClusterMeta.setDisplayName(cycledClusterMeta.getDisplayName() + Lang.getFor(player, "gui.crate_mix_suffix"));
        List<String> cycledClusterLore = new ArrayList<>();
        cycledClusterLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        cycledClusterMeta.setLore(cycledClusterLore);
        cluster.setItemMeta(cycledClusterMeta);
        initializedGui.setItem(15, cluster);

        // Cycle through the essences (Magnetism, Resilience)
        ItemStack essence = essenceIndex == 1 ? new EssenceResilience().getItem() : new EssenceMagnetism().getItem();
        ItemMeta cycledEssenceMeta = essence.getItemMeta();
        List<String> cycledEssenceLore = new ArrayList<>();
        cycledEssenceLore.add(Lang.getFor(player, "gui.crate.chance_5"));
        cycledEssenceMeta.setLore(cycledEssenceLore);
        essence.setItemMeta(cycledEssenceMeta);
        initializedGui.setItem(23, essence);

        // Cycle through ham/sniffer egg/shulker shells
        ItemStack hamSnifferShulker = null;
        String hamSnifferShulkerName = "";
        if (hamSnifferShulkerIndex == 1) {
            hamSnifferShulker = new ItemStack(Material.SNIFFER_EGG, 1);
            hamSnifferShulkerName = Lang.getFor(player, "gui.crate.sniffer_egg");
        } else if (hamSnifferShulkerIndex == 2) {
            hamSnifferShulker = new ItemStack(Material.SHULKER_SHELL, 8);
            hamSnifferShulkerName = Lang.getFor(player, "gui.crate.shulker_shell");
        } else {
            hamSnifferShulker = new HoneyGlazedHam().getItem();
            hamSnifferShulker.setAmount(64);
            hamSnifferShulkerName = Lang.getFor(player, "gui.crate.ham");
        }
        ItemMeta hamSnifferShulkerMeta = hamSnifferShulker.getItemMeta();
        hamSnifferShulkerMeta.setDisplayName(ChatUtils.translateToColor(hamSnifferShulkerName));
        List<String> hamSnifferShulkerLore = new ArrayList<>();
        hamSnifferShulkerLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        hamSnifferShulkerMeta.setLore(hamSnifferShulkerLore);
        hamSnifferShulker.setItemMeta(hamSnifferShulkerMeta);
        initializedGui.setItem(3, hamSnifferShulker);
    }

    /**
     * Provides the Aranarthium Ingot that is associated to the input index for a Godly Crate.
     *
     * @param ingotIndex The index of the cluster.
     * @param eggIndex The index of the spawn egg.
     * @param blockShulkerIndex The index of the diamond blocks/netherite block/shulker shells rotation.
     */
    public void updateGodlyCrateItems(int ingotIndex, int eggIndex, int blockShulkerIndex) {
        ItemStack ingot = null;
        switch (ingotIndex) {
            case 1 -> ingot = new AranarthiumAquatic().getItem();
            case 2 -> ingot = new AranarthiumArdent().getItem();
            case 3 -> ingot = new AranarthiumDwarven().getItem();
            case 4 -> ingot = new AranarthiumEcho().getItem();
            case 5 -> ingot = new AranarthiumElven().getItem();
            case 6 -> ingot = new AranarthiumFae().getItem();
            case 7 -> ingot = new AranarthiumScorched().getItem();
            default -> ingot = new AranarthiumSoulbound().getItem();
        }
        ItemMeta cycledIngotMeta = ingot.getItemMeta();
        List<String> cycledIngotLore = new ArrayList<>();
        cycledIngotLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        cycledIngotMeta.setLore(cycledIngotLore);
        ingot.setItemMeta(cycledIngotMeta);
        initializedGui.setItem(3, ingot);

        ItemStack egg = null;
        switch (eggIndex) {
            case 1 -> egg = new ItemStack(Material.BLAZE_SPAWN_EGG);
            case 2 -> egg = new ItemStack(Material.SLIME_SPAWN_EGG);
            default -> egg = new ItemStack(Material.MAGMA_CUBE_SPAWN_EGG);
        }

        ItemMeta cycledEggMeta = egg.getItemMeta();
        if (egg.getType() == Material.MAGMA_CUBE_SPAWN_EGG) {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.magma_cube_egg"));
        } else if (egg.getType() == Material.BLAZE_SPAWN_EGG) {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.blaze_egg"));
        } else {
            cycledEggMeta.setDisplayName(Lang.getFor(player, "gui.crate.slime_egg"));
        }
        List<String> cycledEggLore = new ArrayList<>();
        cycledEggLore.add(Lang.getFor(player, "gui.crate.chance_8"));
        cycledEggMeta.setLore(cycledEggLore);
        egg.setItemMeta(cycledEggMeta);
        initializedGui.setItem(11, egg);

        // Cycle through Diamond Block x64, Netherite Block x1 and Shulker Shells x32
        ItemStack blockShulker = null;
        String blockShulkerName = "";
        if (blockShulkerIndex == 1) {
            blockShulker = new ItemStack(Material.NETHERITE_BLOCK, 1);
            blockShulkerName = Lang.getFor(player, "gui.crate.netherite_block");
        } else if (blockShulkerIndex == 2) {
            blockShulker = new ItemStack(Material.SHULKER_SHELL, 32);
            blockShulkerName = Lang.getFor(player, "gui.crate.shulker_shells");
        } else {
            blockShulker = new ItemStack(Material.DIAMOND_BLOCK, 64);
            blockShulkerName = Lang.getFor(player, "gui.crate.diamond_block");
        }
        ItemMeta blockShulkerMeta = blockShulker.getItemMeta();
        blockShulkerMeta.setDisplayName(blockShulkerName);
        List<String> blockShulkerLore = new ArrayList<>();
        blockShulkerLore.add(Lang.getFor(player, "gui.crate.chance_12"));
        blockShulkerMeta.setLore(blockShulkerLore);
        blockShulker.setItemMeta(blockShulkerMeta);
        initializedGui.setItem(5, blockShulker);
    }
}
