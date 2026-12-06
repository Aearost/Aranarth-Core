package com.aearost.aranarthcore.objects;

import org.bukkit.Material;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Represents a custom decorative head fetched from the minecraft-heads.com API.
 */
public record HeadEntry(String name, String texture, @Nullable Material material, String category) {

    public boolean isExchangeable() {
        return Objects.nonNull(material);
    }
}
