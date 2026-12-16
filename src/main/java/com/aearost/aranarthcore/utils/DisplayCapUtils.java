package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.crops.Crops;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.persistence.PersistentDataContainer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps the item displays of custom crops, Prickly Pears, placed foods and Plates cheap to draw: each one is only drawn
 * within a short range, and past a set number in one chunk the extra displays are hidden. Hidden displays are never
 * removed, so crops keep growing and being harvested exactly as before, as a crop's state is kept apart from its look.
 */
public class DisplayCapUtils {

    private static final int DEFAULT_VIEW_RANGE = 32;
    private static final int DEFAULT_VISIBLE_PER_CHUNK = 128;
    /** The blocks a view range of 1 covers. */
    private static final float VANILLA_VIEW_BLOCKS = 64F;

    /** Chunks whose displays changed this tick, counted again once at the end of the tick. */
    private static final Set<Chunk> pendingChunks = new HashSet<>();

    /**
     * Gives a newly spawned display its view range and counts its chunk again, hiding it if the chunk already shows as
     * many displays as it may.
     *
     * @param display The display.
     */
    public static void track(Display display) {
        display.setViewRange(getViewRange());
        queueRefresh(display.getChunk());
    }

    /**
     * Counts the displays of a chunk again at the end of this tick, such as after some were removed so hidden ones may
     * show again. Many changes in one tick are counted once.
     *
     * @param chunk The chunk.
     */
    public static void queueRefresh(Chunk chunk) {
        boolean first = pendingChunks.isEmpty();
        pendingChunks.add(chunk);
        if (!first) {
            return;
        }

        Bukkit.getScheduler().runTask(AranarthCore.getInstance(), () -> {
            List<Chunk> chunks = new ArrayList<>(pendingChunks);
            pendingChunks.clear();
            for (Chunk pending : chunks) {
                if (pending.isLoaded()) {
                    refresh(pending);
                }
            }
        });
    }

    /**
     * Applies the view range to every capped display of the chunk and shows the first displays up to the cap, hiding the
     * rest. Placed foods and Plates are shown first, as they are capped on their own and players interact with them,
     * then Prickly Pears, then crops.
     *
     * @param chunk The chunk.
     */
    public static void refresh(Chunk chunk) {
        List<Display> foods = new ArrayList<>();
        List<Display> pears = new ArrayList<>();
        List<Display> crops = new ArrayList<>();
        for (Entity entity : chunk.getEntities()) {
            if (!(entity instanceof ItemDisplay display)) {
                continue;
            }
            PersistentDataContainer container = display.getPersistentDataContainer();
            if (container.has(PlacedFoodUtils.FOOD_KEY) || container.has(PlateUtils.PLATE_KEY)) {
                foods.add(display);
            } else if (container.has(PricklyPearUtils.PEAR_KEY)) {
                pears.add(display);
            } else if (container.has(Crops.DISPLAY_KEY)) {
                crops.add(display);
            }
        }

        float viewRange = getViewRange();
        int cap = AranarthCore.getInstance().getConfig().getInt("displays.visible-per-chunk", DEFAULT_VISIBLE_PER_CHUNK);
        int shown = 0;
        for (List<Display> group : List.of(foods, pears, crops)) {
            for (Display display : group) {
                if (display.getViewRange() != viewRange) {
                    display.setViewRange(viewRange);
                }
                boolean visible = shown < cap;
                if (visible) {
                    shown++;
                }
                if (display.isVisibleByDefault() != visible) {
                    display.setVisibleByDefault(visible);
                }
            }
        }
    }

    /**
     * Provides the configured view range as a display's view range, where 1 is 64 blocks.
     */
    private static float getViewRange() {
        return AranarthCore.getInstance().getConfig().getInt("displays.view-range", DEFAULT_VIEW_RANGE) / VANILLA_VIEW_BLOCKS;
    }
}
