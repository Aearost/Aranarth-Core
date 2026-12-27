package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.enums.BendingMotion;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.stream.JsonReader;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that every bundled configuration, resource pack and language file can be read.
 */
class ResourceFileTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources").toAbsolutePath();
    // These guide pages are shown in English until they are translated. Never add to this to get a build through
    private static final Pattern UNTRANSLATED = Pattern.compile(
            "perks\\.section_colors_.*|mechanics\\.section_(heads|language|navigation|potions|sounds|toggles|voicechat|voting)_.*");

    private static List<Path> find(String extension) throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            return files.filter(file -> file.toString().endsWith(extension)).toList();
        }
    }

    private static Properties readLanguage(String locale) throws IOException {
        Properties messages = new Properties();
        try (Reader reader = Files.newBufferedReader(RESOURCES.resolve("lang").resolve(locale + ".properties"))) {
            messages.load(reader);
        }
        return messages;
    }

    @TestFactory
    Stream<DynamicTest> yamlFilesCanBeRead() throws IOException {
        return find(".yml").stream().map(file -> DynamicTest.dynamicTest(RESOURCES.relativize(file).toString(),
                () -> new YamlConfiguration().loadFromString(Files.readString(file))));
    }

    @TestFactory
    Stream<DynamicTest> abilityMotionsAreKnown() {
        return Stream.of(DynamicTest.dynamicTest("abilities.yml", () -> {
            YamlConfiguration abilities = new YamlConfiguration();
            abilities.loadFromString(Files.readString(RESOURCES.resolve("abilities.yml")));
            Set<String> known = Stream.of(BendingMotion.values()).map(BendingMotion::name).collect(Collectors.toSet());
            List<String> unknown = new ArrayList<>();
            int motionCount = 0;
            for (String path : abilities.getKeys(true)) {
                if (!path.endsWith(".Motion") && !path.endsWith(".ChannelMotion")) {
                    continue;
                }
                motionCount++;
                String motion = abilities.getString(path);
                if (!known.contains(motion)) {
                    unknown.add(path + ": " + motion);
                }
            }
            assertEquals(List.of(), unknown);
            assertTrue(motionCount > 0);
        }));
    }

    @TestFactory
    Stream<DynamicTest> jsonFilesCanBeRead() {
        return Stream.of(DynamicTest.dynamicTest("All JSON files", () -> {
            List<String> broken = new ArrayList<>();
            for (Path file : find(".json")) {
                try (JsonReader reader = new JsonReader(Files.newBufferedReader(file))) {
                    // Unlike the other ways of parsing, reading through the adapter keeps the reader strict
                    new Gson().getAdapter(JsonElement.class).read(reader);
                } catch (Exception e) {
                    broken.add(RESOURCES.relativize(file) + ": " + e.getMessage());
                }
            }
            assertEquals(List.of(), broken);
        }));
    }

    @TestFactory
    Stream<DynamicTest> languagesMatchEnglish() {
        // The language files are not in version control, so a fresh checkout has none
        Assumptions.assumeTrue(Files.exists(RESOURCES.resolve("lang").resolve("en_US.properties")));
        return Stream.of("de_DE", "es_ES", "fr_FR", "pt_BR").map(locale -> DynamicTest.dynamicTest(locale, () -> {
            Properties english = readLanguage("en_US");
            Properties translated = readLanguage(locale);
            Set<String> missing = new TreeSet<>(english.stringPropertyNames());
            missing.removeAll(translated.stringPropertyNames());
            missing.removeIf(key -> UNTRANSLATED.matcher(key).matches());
            Set<String> unknown = new TreeSet<>(translated.stringPropertyNames());
            unknown.removeAll(english.stringPropertyNames());
            assertEquals("Missing: [], unknown: []", "Missing: " + missing + ", unknown: " + unknown);
        }));
    }
}
