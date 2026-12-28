package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.objects.CustomKeys;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Shows custom arrows with their own model while flying and stuck in blocks. The real arrow keeps every mechanic but is
 * hidden from all players, and an item display showing the arrow's model follows it.
 */
public class ArrowModelUtils {

    /** The arrow types that have a projectile model in the resource pack. */
    private static final Set<String> MODEL_TYPES = Set.of("amethyst", "diamond", "dragon", "explosive", "gold", "grapple", "gust", "homing",
            "iron", "lightning", "obsidian", "rooting", "shifting", "smoke", "tether", "tide");
    /** Scales the model to the length of a vanilla arrow. */
    private static final float MODEL_SCALE = 0.88F;
    /** How far the model is pulled back along the arrow so its tip sits where a vanilla arrow's tip would, in blocks. */
    private static final float TIP_OFFSET = 0.25F;
    /** Below this squared speed the arrow keeps its last direction, as a stuck arrow has no velocity. */
    private static final double MIN_TURN_SPEED_SQUARED = 1.0E-4;

    /** Each custom arrow's UUID - the model following it. */
    private static final Map<UUID, ArrowModel> arrowModels = new HashMap<>();
    private static BukkitTask tickTask;

    /**
     * Starts moving the models with their arrows and gives every custom arrow already in a loaded chunk its model.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, ArrowModelUtils::tick, 1L, 1L);

        for (World world : Bukkit.getWorlds()) {
            for (AbstractArrow arrow : world.getEntitiesByClass(AbstractArrow.class)) {
                attach(arrow);
            }
        }
    }

    /**
     * Removes every model and shows the real arrows again.
     */
    public static void disable() {
        if (Objects.nonNull(tickTask)) {
            tickTask.cancel();
            tickTask = null;
        }
        Plugin plugin = AranarthCore.getInstance();
        for (ArrowModel model : arrowModels.values()) {
            model.getDisplay().remove();
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showEntity(plugin, model.getArrow());
            }
        }
        arrowModels.clear();
    }

    /**
     * Gives a custom arrow its model, hiding the real arrow from every player. Plain arrows and arrows that already have a
     * model are left alone.
     *
     * @param arrow The arrow.
     */
    public static void attach(AbstractArrow arrow) {
        String arrowType = arrow.getPersistentDataContainer().get(CustomKeys.ARROW, PersistentDataType.STRING);
        if (Objects.isNull(arrowType) || !MODEL_TYPES.contains(arrowType) || arrowModels.containsKey(arrow.getUniqueId())) {
            return;
        }

        Plugin plugin = AranarthCore.getInstance();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.hideEntity(plugin, arrow);
        }
        ItemDisplay display = spawnDisplay(arrow, arrowType);
        arrowModels.put(arrow.getUniqueId(), new ArrowModel(arrow, display, arrowType));
    }

    /**
     * Spawns the display that shows the arrow's model, pointing the way the arrow flies.
     */
    private static ItemDisplay spawnDisplay(AbstractArrow arrow, String arrowType) {
        Vector direction = arrow.getVelocity();
        if (direction.lengthSquared() < MIN_TURN_SPEED_SQUARED) {
            direction = arrow.getLocation().getDirection();
        }
        Transformation transformation = pointAlong(direction);
        return arrow.getWorld().spawn(withoutRotation(arrow.getLocation()), ItemDisplay.class, spawned -> {
            spawned.setPersistent(false);
            spawned.setItemStack(createModelItem(arrowType));
            spawned.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            spawned.setTeleportDuration(1);
            spawned.setTransformation(transformation);
        });
    }

    /**
     * Creates the item a model display shows. It is never given to anyone.
     */
    private static ItemStack createModelItem(String arrowType) {
        ItemStack item = new ItemStack(Material.ARROW, 1);
        ItemMeta meta = item.getItemMeta();
        if (Objects.isNull(meta)) {
            return item;
        }

        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), "arrow_" + arrowType + "_projectile"));
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Provides the transformation that turns the model's tip along the given direction, pulled back so the tip sits where
     * a vanilla arrow's would.
     */
    private static Transformation pointAlong(Vector direction) {
        Vector3f tip = new Vector3f((float) direction.getX(), (float) direction.getY(), (float) direction.getZ());
        Quaternionf rotation = new Quaternionf();
        Vector3f translation = new Vector3f();
        if (tip.lengthSquared() > 1.0E-6F) {
            tip.normalize();
            // The model's tip points along +x, but item displays draw their item turned half a circle, so it ends up along -x
            rotation.rotationTo(new Vector3f(-1F, 0F, 0F), tip);
            translation.set(tip).mul(-TIP_OFFSET);
        }
        return new Transformation(translation, rotation, new Vector3f(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE), new Quaternionf());
    }

    /**
     * Provides a copy of the location facing straight ahead, as a display's turn comes from its transformation alone.
     */
    private static Location withoutRotation(Location location) {
        Location copy = location.clone();
        copy.setYaw(0F);
        copy.setPitch(0F);
        return copy;
    }

    /**
     * Removes an arrow's model as soon as the arrow leaves the world, such as when it is picked up, hits an entity,
     * despawns or its chunk unloads.
     *
     * @param e The event.
     */
    public static void handleRemove(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow)) {
            return;
        }

        ArrowModel model = arrowModels.remove(e.getEntity().getUniqueId());
        if (Objects.nonNull(model)) {
            model.getDisplay().remove();
        }
    }

    /**
     * Gives the custom arrows of a chunk that loaded back their model, as the model is never saved with the chunk.
     *
     * @param e The event.
     */
    public static void handleEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity entity : e.getEntities()) {
            if (entity instanceof AbstractArrow arrow) {
                attach(arrow);
            }
        }
    }

    /**
     * Hides every custom arrow from a player who just joined, so they only see the arrows' models.
     *
     * @param player The player.
     */
    public static void hideArrowsFrom(Player player) {
        Plugin plugin = AranarthCore.getInstance();
        for (ArrowModel model : arrowModels.values()) {
            player.hideEntity(plugin, model.getArrow());
        }
    }

    /**
     * Moves each model with its arrow. A model whose arrow is stuck in a block is left where it is.
     */
    private static void tick() {
        Iterator<ArrowModel> iterator = arrowModels.values().iterator();
        while (iterator.hasNext()) {
            ArrowModel model = iterator.next();
            AbstractArrow arrow = model.getArrow();
            if (!arrow.isValid()) {
                model.getDisplay().remove();
                iterator.remove();
                continue;
            }
            // Something other than the arrow removed the display, such as a kill command
            if (!model.getDisplay().isValid()) {
                model.setDisplay(spawnDisplay(arrow, model.getArrowType()));
                model.setSettled(false);
            }
            if (model.isSettled() && arrow.isInBlock()) {
                continue;
            }

            moveModel(model, arrow);
        }
    }

    /**
     * Moves a model to its arrow and turns it the way the arrow flies.
     */
    private static void moveModel(ArrowModel model, AbstractArrow arrow) {
        ItemDisplay display = model.getDisplay();
        display.teleport(withoutRotation(arrow.getLocation()));
        Vector velocity = arrow.getVelocity();
        if (velocity.lengthSquared() >= MIN_TURN_SPEED_SQUARED) {
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(1);
            display.setTransformation(pointAlong(velocity));
        }
        model.setSettled(arrow.isInBlock());
    }

    /**
     * Represents a custom arrow and the display showing its model.
     */
    private static class ArrowModel {

        private final AbstractArrow arrow;
        private final String arrowType;
        private ItemDisplay display;
        /** Whether the model already sits where its stuck arrow is, so it needs no more moving. */
        private boolean isSettled;

        /**
         * Creates the model of an arrow.
         *
         * @param arrow The arrow.
         * @param display The display showing the arrow's model.
         * @param arrowType The arrow's type.
         */
        ArrowModel(AbstractArrow arrow, ItemDisplay display, String arrowType) {
            this.arrow = arrow;
            this.display = display;
            this.arrowType = arrowType;
        }

        public AbstractArrow getArrow() {
            return arrow;
        }

        public String getArrowType() {
            return arrowType;
        }

        public ItemDisplay getDisplay() {
            return display;
        }

        public void setDisplay(ItemDisplay display) {
            this.display = display;
        }

        public boolean isSettled() {
            return isSettled;
        }

        public void setSettled(boolean isSettled) {
            this.isSettled = isSettled;
        }
    }
}
