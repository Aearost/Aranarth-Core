package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.enums.DartFrogColor;
import com.aearost.aranarthcore.enums.ToucanColor;
import org.bukkit.Bukkit;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Installs the server datapack that changes vanilla data the plugin API cannot reach, such as entity type tags
 * and the variants of animals.
 */
public class DatapackUtils {

    /** The folder name of the datapack inside the main world's {@code datapacks} folder. */
    private static final String DATAPACK_NAME = "aranarthcore";

    /** Data pack format of 26.3, the oldest version the pack is valid for. */
    private static final int MIN_PACK_FORMAT = 121;

    /**
     * Writes the datapack into the main world's {@code datapacks} folder, rewriting any file whose contents changed.
     * Datapacks are only read when the server starts, so a newly installed or changed pack applies after the next
     * restart.
     */
    public static void installDatapack() {
        File datapackFolder = new File(getLevelFolder(), "datapacks" + File.separator + DATAPACK_NAME);

        boolean isChanged = false;
        for (Map.Entry<String, String> entry : getFiles().entrySet()) {
            File file = new File(datapackFolder, entry.getKey());
            try {
                if (file.isFile() && Files.readString(file.toPath(), StandardCharsets.UTF_8).equals(entry.getValue())) {
                    continue;
                }

                File parent = file.getParentFile();
                if (Objects.nonNull(parent)) {
                    Files.createDirectories(parent.toPath());
                }
                try (AtomicFileWriter writer = new AtomicFileWriter(file)) {
                    writer.write(entry.getValue());
                }
                isChanged = true;
            } catch (IOException e) {
                AranarthCore.getInstance().getLogger().severe("Failed to write the datapack file " + file.getPath() + ": " + e.getMessage());
            }
        }

        if (isChanged) {
            AranarthCore.getInstance().getLogger().warning("The AranarthCore datapack was installed or updated - restart the server for it to apply");
        }
    }

    /**
     * Provides the level folder the server reads datapacks from. Since 26.1 the main world's folder is its dimension
     * folder inside {@code dimensions}, so this walks up to the folder that holds {@code level.dat}.
     *
     * @return The level folder.
     */
    private static File getLevelFolder() {
        File worldFolder = Bukkit.getWorlds().getFirst().getWorldFolder();
        File folder = worldFolder;
        while (Objects.nonNull(folder)) {
            if (new File(folder, "level.dat").isFile()) {
                return folder;
            }
            folder = folder.getParentFile();
        }
        return worldFolder;
    }

    /**
     * Provides every file of the datapack.
     *
     * @return The path of each file inside the datapack folder, mapped to its contents.
     */
    private static Map<String, String> getFiles() {
        Map<String, String> files = new LinkedHashMap<>();
        files.put("pack.mcmeta", """
                {
                  "pack": {
                    "description": "AranarthCore vanilla data tweaks",
                    "min_format": %d,
                    "max_format": 999
                  }
                }
                """.formatted(MIN_PACK_FORMAT));
        // Skeleton horses get the armor slot in the horse GUI and can be equipped by hand or dispenser.
        // The client already draws horse armor on every undead horse
        files.put("data/minecraft/tags/entity_type/can_wear_horse_armor.json", """
                {
                  "replace": false,
                  "values": [
                    "minecraft:skeleton_horse"
                  ]
                }
                """);
        // Without spawn conditions the game never picks a variant by itself, so regular frogs keep their own colors
        for (DartFrogColor color : DartFrogColor.values()) {
            addFrogVariant(files, color.getVariantName());
        }
        // The see-through skins of the markers that show Toucans on minimaps
        for (ToucanColor color : ToucanColor.values()) {
            addFrogVariant(files, color.getMarkerName());
        }
        // The same for Monkeys, Broodmothers, Huntsmen, Hulklings, Juggernauts, Nightstalkers and the mounts with a body
        addFrogVariant(files, MonkeyUtils.MARKER_NAME);
        addFrogVariant(files, BroodmotherUtils.MARKER_NAME);
        addFrogVariant(files, HuntsmanUtils.MARKER_NAME);
        addFrogVariant(files, HulklingUtils.MARKER_NAME);
        addFrogVariant(files, JuggernautUtils.MARKER_NAME);
        addFrogVariant(files, NightstalkerUtils.MARKER_NAME);
        addFrogVariant(files, FlyingBisonUtils.MARKER_NAME);
        addFrogVariant(files, PolarBearDogUtils.MARKER_NAME);
        addFrogVariant(files, BadgerMoleUtils.MARKER_NAME);
        // The see-through skins of the pigs under Tapirs and Flying Boars. Only the latter have a baby with a look of its own
        addPigVariant(files, TapirUtils.VARIANT_NAME, TapirUtils.VARIANT_NAME);
        addPigVariant(files, FlyingBoarUtils.VARIANT_NAME, FlyingBoarUtils.VARIANT_NAME + "_baby");
        // The same for the chicken under a Turtle Duck
        files.put("data/aranarthcore/chicken_variant/" + TurtleDuckUtils.VARIANT_NAME + ".json", """
                {
                  "asset_id": "aranarthcore:entity/chicken/%1$s",
                  "baby_asset_id": "aranarthcore:entity/chicken/%1$s_baby",
                  "spawn_conditions": []
                }
                """.formatted(TurtleDuckUtils.VARIANT_NAME));
        return files;
    }

    private static void addPigVariant(Map<String, String> files, String variantName, String babyTexture) {
        files.put("data/aranarthcore/pig_variant/" + variantName + ".json", """
                {
                  "asset_id": "aranarthcore:entity/pig/%s",
                  "baby_asset_id": "aranarthcore:entity/pig/%s",
                  "spawn_conditions": []
                }
                """.formatted(variantName, babyTexture));
    }

    private static void addFrogVariant(Map<String, String> files, String variantName) {
        files.put("data/aranarthcore/frog_variant/" + variantName + ".json", """
                {
                  "asset_id": "aranarthcore:entity/frog/%s",
                  "spawn_conditions": []
                }
                """.formatted(variantName));
    }
}
