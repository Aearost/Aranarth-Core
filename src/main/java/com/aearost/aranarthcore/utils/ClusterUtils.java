package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.items.AranarthItem;
import com.aearost.aranarthcore.items.aranarthium.clusters.CopperCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.DiamondCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.EmeraldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.GoldCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.IronCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.LapisCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.QuartzCluster;
import com.aearost.aranarthcore.items.aranarthium.clusters.RedstoneCluster;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;

import static com.aearost.aranarthcore.objects.CustomKeys.CLUSTER;

/**
 * Provides the ore clusters by index, so crates and other rewards can cycle through or roll a random one, and tells
 * clusters apart from other items.
 */
public class ClusterUtils {

    /** The number of cluster types, indexed from 0 to one less than this. */
    public static final int CLUSTER_COUNT = 8;

    /**
     * Provides the cluster item at the given index, where 0 and any index above 7 is the Copper Cluster.
     *
     * @param index The index of the cluster.
     * @return The cluster item.
     */
    public static AranarthItem getClusterItem(int index) {
        return switch (index) {
            case 1 -> new IronCluster();
            case 2 -> new GoldCluster();
            case 3 -> new QuartzCluster();
            case 4 -> new LapisCluster();
            case 5 -> new RedstoneCluster();
            case 6 -> new DiamondCluster();
            case 7 -> new EmeraldCluster();
            default -> new CopperCluster();
        };
    }

    /**
     * Provides the cluster at the given index, where 0 and any index above 7 is the Copper Cluster.
     *
     * @param index The index of the cluster.
     * @return The cluster.
     */
    public static ItemStack getCluster(int index) {
        return getClusterItem(index).getItem();
    }

    /**
     * Provides one of every cluster, in index order.
     *
     * @return The clusters.
     */
    public static List<ItemStack> getAllClusters() {
        List<ItemStack> clusters = new ArrayList<>();
        for (int index = 0; index < CLUSTER_COUNT; index++) {
            clusters.add(getCluster(index));
        }
        return clusters;
    }

    /**
     * Provides the cluster whose item is made of the given material, such as the Diamond Cluster for Prismarine
     * Crystals.
     *
     * @param material The material.
     * @return The cluster item, or null if no cluster is made of that material.
     */
    public static AranarthItem getClusterOf(Material material) {
        for (int index = 0; index < CLUSTER_COUNT; index++) {
            AranarthItem cluster = getClusterItem(index);
            if (cluster.getItem().getType() == material) {
                return cluster;
            }
        }
        return null;
    }

    /**
     * Provides a cluster of a random type, each type being equally likely.
     *
     * @return The cluster.
     */
    public static ItemStack getRandomCluster() {
        return getCluster(ThreadLocalRandom.current().nextInt(CLUSTER_COUNT));
    }

    /**
     * Checks whether the item is an ore cluster.
     *
     * @param item The item, which may be null.
     * @return True if the item is a cluster.
     */
    public static boolean isCluster(ItemStack item) {
        return Objects.nonNull(item) && item.hasItemMeta() && item.getItemMeta().getPersistentDataContainer().has(CLUSTER, PersistentDataType.STRING);
    }
}
