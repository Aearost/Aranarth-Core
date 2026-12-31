package com.aearost.aranarthcore.objects;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.MinimapMarkerUtils;
import com.aearost.aranarthcore.utils.PacketDisplayUtils;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.util.Quaternion4f;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPassengers;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

/**
 * Represents the custom body of a creature: animated item displays that ride an invisible mob and only exist on the
 * screens of the players who see it. The mob itself keeps all of its behavior, and the server never has any extra
 * entities to tick or save.
 * <p>
 * Everything is measured from the creature's feet while it looks straight ahead: X is its left, Y is up and Z is its
 * front, in units of an eighth of a block like the models in {@code temp/creature_models}.
 */
public abstract class CreatureBody {

    /** Ticks between two poses, which the client smoothly moves between. */
    protected static final int POSE_TICKS = 3;
    /** Ticks the client takes to turn the body, and how far ahead of the rider's turn it aims to make up for that. */
    private static final int TURN_TICKS = 2;
    private static final int RIDER_LEAD_TICKS = 4;
    /** The share of the way to where the rider looks that a ridden mob turns every tick on the rider's screen. */
    private static final float RIDDEN_TURN_SHARE = 0.08F;

    /** Blocks from which the body is seen, and past which it is taken off the viewer's screen again. */
    private static final double SHOW_DISTANCE = 52;
    private static final double HIDE_DISTANCE = 60;
    /** The drawing distance of 48 blocks, as a share of the client's default of 64. */
    private static final float VIEW_RANGE = 0.75F;

    private static final float UNITS_PER_BLOCK = 8;
    /** Models are drawn at 16 units per block, so they are scaled up to match. */
    private static final float MODEL_SCALE = 16 / UNITS_PER_BLOCK;
    private static final float ANGLE_STEP = 360F / 256;

    private static final int FLASH_TICKS = 10;
    /** Ticks a mob takes to fall over when it dies. */
    private static final float DEATH_TICKS = 12;
    private static final Color FLASH_TINT = Color.fromRGB(255, 120, 120);
    /** Blocks moved in a tick past which the mob was teleported instead of moving on its own. */
    private static final double MAX_STEP = 5;

    protected final LivingEntity mob;
    /** Every piece of the body, with each one after the piece it is attached to. */
    private final List<Piece> pieces = new ArrayList<>();
    /** Empty displays that fill the first seats of the mob, so that every piece always sits on its last seat. */
    private final int[] fillerIds;
    private final int nameId;
    /** The entity ID of the marker that shows the creature on minimaps, for the bodies that have one. */
    private final int markerId;
    /** The place of the mob's last seat, which is where the client puts every piece. */
    private final Vector3f seat;
    private final float nameHeight;
    /** The players who see the body. Read by the network threads too. */
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();

    /** The body whose mob carries the pieces of this one, or null while they sit on its own mob. */
    private volatile CreatureBody host;
    /** The body whose pieces sit on this mob too, or null. */
    private volatile CreatureBody guest;

    protected int age;
    /** The steps it took so far, to notice the next one. */
    private int stepCount;
    /** Blocks the mob moves per tick, evened out over a few ticks. */
    protected double speed;
    protected double climbSpeed;
    /** Where the creature looks, compared to its body. */
    protected float lookYaw;
    protected float lookPitch;
    protected boolean isRidden;
    /** How much wider, taller and longer than usual the whole body is, such as a creeper whose fuse burns. */
    protected final Vector3f stretch = new Vector3f(1);

    private float yaw;
    private float riderYaw;
    private boolean isSteered;
    private float pitch;
    private float sentYaw = Float.NaN;
    private float sentRiderYaw = Float.NaN;
    private float sentPitch = Float.NaN;
    private Location lastLocation;
    private Location lastNameLocation;
    private double lastHealth;
    private int flashTicks;
    private int deathTicks;
    private Color dyeColor = Color.WHITE;
    private Component shownName;

    /**
     * Creates the body of a mob, without showing it to anyone yet.
     *
     * @param mob The mob that wears the body.
     * @param seatCount The number of seats the mob has.
     * @param seat The place of the mob's last seat.
     * @param nameHeight The height of the creature's name above its feet.
     */
    protected CreatureBody(LivingEntity mob, int seatCount, Vector3f seat, float nameHeight) {
        this.mob = mob;
        this.seat = seat;
        this.nameHeight = nameHeight;
        this.yaw = mob.getYaw();
        this.lastHealth = mob.getHealth();
        this.lastLocation = mob.getLocation();
        fillerIds = new int[seatCount - 1];
        Arrays.setAll(fillerIds, i -> SpigotReflectionUtil.generateEntityId(mob.getWorld()));
        nameId = SpigotReflectionUtil.generateEntityId(mob.getWorld());
        markerId = SpigotReflectionUtil.generateEntityId(mob.getWorld());
        hideMob();
    }

    /**
     * Hides the mob under its body. Called while the body is still being created.
     */
    protected void hideMob() {
        mob.setInvisible(true);
    }

    /**
     * Makes the mob look like itself again, as it lost its body.
     */
    protected void showMob() {
        mob.setInvisible(false);
    }

    /**
     * Provides the frog variant whose marker shows the creature on minimaps, for a mob that has no see-through skin of
     * its own.
     *
     * @return The name of the variant, or null if the body has no marker.
     */
    protected String getMarkerVariant() {
        return null;
    }

    /**
     * Provides the mob that clients see in place of the real one, for a mob that shows some of itself even while it is
     * invisible. The server and everything the mob does stay the same.
     *
     * @return The stand-in, or null if clients see the real mob.
     */
    public StandIn getStandIn() {
        return null;
    }

    /**
     * Provides how wide the creature is for arrows and other projectiles, for a body that is much wider than its mob. The
     * mob itself stays thin, as it could not follow anyone through a forest otherwise.
     *
     * @return The width in blocks, or 0 if only the mob itself can be hit.
     */
    public double getHitWidth() {
        return 0;
    }

    /**
     * Provides whether clients must not see what the mob holds and wears, which shows even on an invisible mob. The mob
     * still has all of it.
     *
     * @return True if it is hidden.
     */
    public boolean hidesEquipment() {
        return false;
    }

    /**
     * Provides how much of the room for bodies in a chunk and a world this one takes up.
     *
     * @return The share, where 1 is a regular creature.
     */
    public double getRoomShare() {
        return 1;
    }

    /**
     * Handles the mob losing health or dying.
     */
    protected void handleHurt() {

    }

    /**
     * Creates the same kind of body for another mob, used when the mob went to another world.
     *
     * @param newMob The mob that wears the new body.
     * @return The new body.
     */
    public abstract CreatureBody createFor(LivingEntity newMob);

    /**
     * Turns every piece the way it belongs at this moment, by changing its {@link Piece#rotation}.
     */
    protected abstract void pose();

    /**
     * Provides the color of the parts of the body that can be dyed.
     *
     * @return The color.
     */
    protected Color getDyeColor() {
        return Color.WHITE;
    }

    /**
     * Provides how far the body leans forward or back while it climbs or dives.
     *
     * @return The degrees, where a positive number points the nose down.
     */
    protected float getLean() {
        return 0;
    }

    /**
     * Provides how far the body rolls to its side when the mob dies.
     *
     * @return The degrees.
     */
    protected float getDeathRoll() {
        return 90;
    }

    /**
     * Provides how high the body is lifted while it rolls over, as it turns around its feet.
     *
     * @param share How far it has rolled, from 0 to 1.
     * @return The height.
     */
    protected float getDeathLift(float share) {
        return 0;
    }

    /**
     * Provides whether the head turns apart from the body while nobody rides the mob, in which case the body follows the
     * mob's own body. Otherwise the whole creature turns to where the mob looks.
     *
     * @return True if {@link #lookYaw} and {@link #lookPitch} follow the head of the mob.
     */
    protected boolean canTurnHead() {
        return false;
    }

    /**
     * Adds a piece to the body.
     *
     * @param model The path of its item model in the resource pack.
     * @param parent The piece it is attached to, or null if it is attached to the mob itself.
     * @param x The X of the point the piece turns around.
     * @param y The Y of the point the piece turns around.
     * @param z The Z of the point the piece turns around.
     * @return The piece.
     */
    protected Piece addPiece(String model, Piece parent, float x, float y, float z) {
        Piece piece = new Piece(SpigotReflectionUtil.generateEntityId(mob.getWorld()), model, parent, new Vector3f(x, y, z));
        pieces.add(piece);
        return piece;
    }

    /**
     * Plays the sound of a foot at the moment it lands, which is when the legs are the furthest apart.
     *
     * @param walk How far the legs are in their swing, where a step is half a circle.
     * @param sound The sound of the foot.
     * @param volume The volume.
     * @param pitch The pitch, which varies a little.
     * @return True if a foot landed on the ground.
     */
    protected boolean playStep(double walk, Sound sound, float volume, float pitch) {
        int steps = (int) Math.floor(walk / Math.PI + 0.5);
        if (steps == stepCount) {
            return false;
        }
        stepCount = steps;
        if (!mob.isOnGround() || mob.isInWater() || mob.isDead()) {
            return false;
        }
        CustomMobUtils.playSound(mob.getLocation(), sound, volume, pitch * ThreadLocalRandom.current().nextFloat(0.93F, 1.07F));
        return true;
    }

    /**
     * Adds a piece that shows any item, such as something the creature holds. It is empty until {@link Piece#item} is set.
     *
     * @param parent The piece it is attached to.
     * @param x The X of the middle of the item.
     * @param y The Y of the middle of the item.
     * @param z The Z of the middle of the item.
     * @param scale The size of the item, where 1 is a full block.
     * @return The piece.
     */
    protected Piece addItemPiece(Piece parent, float x, float y, float z, float scale) {
        Piece piece = addPiece(null, parent, x, y, z);
        piece.scale = scale;
        return piece;
    }

    /**
     * Turns the ridden mob gently towards where its rider looks, exactly like the rider's own client does.
     *
     * @param rider The player who steers the mob.
     * @return The yaw the mob has to face.
     */
    public float steer(Player rider) {
        Location view = rider.getLocation();
        float difference = Location.normalizeYaw(view.getYaw() - yaw);
        yaw = Location.normalizeYaw(yaw + difference * RIDDEN_TURN_SHARE);
        difference = Location.normalizeYaw(view.getYaw() - yaw);
        riderYaw = Location.normalizeYaw(yaw + difference * (float) (1 - Math.pow(1 - RIDDEN_TURN_SHARE, RIDER_LEAD_TICKS)));
        lookYaw = difference;
        lookPitch = view.getPitch();
        isSteered = true;
        return yaw;
    }

    /**
     * Puts the pieces of this body on the mob of another one, or back on its own mob. The client shows two mobs that move
     * together a little apart, so this is the only way for one creature to stay exactly in its place on another.
     *
     * @param host The body to put the pieces on, or null for its own mob.
     */
    protected void setHost(CreatureBody host) {
        CreatureBody previous = this.host;
        if (previous == host) {
            return;
        }
        this.host = host;
        if (Objects.nonNull(previous)) {
            previous.guest = null;
        }
        if (Objects.nonNull(host)) {
            host.guest = this;
        }

        for (Piece piece : pieces) {
            // The seat is another one, so every place has to be sent again
            piece.sentPlace.set(Float.POSITIVE_INFINITY);
        }
        for (UUID viewerUuid : viewers) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.isNull(viewer)) {
                continue;
            }
            // Whoever the pieces go to comes last
            List<PacketWrapper<?>> packets = new ArrayList<>();
            if (Objects.nonNull(host)) {
                packets.add(createPassengerPacket(viewerUuid));
            }
            if (Objects.nonNull(previous) && previous.viewers.contains(viewerUuid)) {
                packets.add(previous.createPassengerPacket(viewerUuid));
            }
            packets.add(Objects.isNull(host) ? createPassengerPacket(viewerUuid) : host.createPassengerPacket(viewerUuid));
            PacketDisplayUtils.sendAll(viewer, packets);
        }
    }

    private WrapperPlayServerSetPassengers createPassengerPacket(UUID viewerUuid) {
        int[] passengers = mob.getPassengers().stream().mapToInt(Entity::getEntityId).toArray();
        int[] extended = extendPassengers(viewerUuid, mob.getEntityId(), passengers);
        return new WrapperPlayServerSetPassengers(mob.getEntityId(), Objects.isNull(extended) ? passengers : extended);
    }

    /**
     * Moves the body along with its mob, and shows or hides it for the players who come and go.
     */
    public void tick() {
        age++;
        updateMotion();
        updateViewers();
        updateFlash();
        if (viewers.isEmpty()) {
            return;
        }

        List<PieceUpdate> updates = new ArrayList<>();
        if (age % POSE_TICKS == 0) {
            dyeColor = getDyeColor();
            pose();
            placePieces();
            for (Piece piece : pieces) {
                addPoseUpdate(piece, updates);
            }
        }
        for (Piece piece : pieces) {
            addItemUpdate(piece, updates);
        }
        sendUpdates(updates);
        updateName();
    }

    private void updateMotion() {
        Location location = mob.getLocation();
        double step = location.getWorld().equals(lastLocation.getWorld()) ? location.distance(lastLocation) : 0;
        if (step < MAX_STEP) {
            speed += (step - speed) * 0.2;
            climbSpeed += (location.getY() - lastLocation.getY() - climbSpeed) * 0.2;
        }
        lastLocation = location;
        isRidden = !mob.getPassengers().isEmpty();
        pitch += (getLean() - pitch) * 0.15F;

        if (!isSteered) {
            // The yaw of a mob's location is that of its head
            yaw = canTurnHead() ? mob.getBodyYaw() : location.getYaw();
            riderYaw = yaw;
            lookYaw = canTurnHead() ? Location.normalizeYaw(location.getYaw() - yaw) : 0;
            lookPitch = canTurnHead() ? location.getPitch() : 0;
        }
        if (Objects.nonNull(host)) {
            yaw = host.mob.getBodyYaw();
            riderYaw = yaw;
            // Looks at the same place as before, and leans along
            lookYaw = canTurnHead() ? Location.normalizeYaw(location.getYaw() - yaw) : 0;
            pitch = host.pitch;
        }
        isSteered = false;
    }

    /**
     * Reddens the body for a moment when the mob gets hurt, and for good when it dies, like a vanilla mob.
     */
    private void updateFlash() {
        double health = mob.getHealth();
        if (mob.isDead()) {
            deathTicks++;
        }
        if (health < lastHealth) {
            handleHurt();
        }
        if (health < lastHealth || mob.isDead()) {
            flashTicks = FLASH_TICKS;
        } else if (flashTicks > 0) {
            flashTicks--;
        }
        lastHealth = health;
    }

    private void updateViewers() {
        Set<Player> trackers = mob.getTrackedBy();
        for (UUID viewerUuid : viewers) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.isNull(viewer)) {
                viewers.remove(viewerUuid);
            } else if (!trackers.contains(viewer) || !isWithin(viewer, HIDE_DISTANCE)) {
                hideFrom(viewer);
            }
        }

        for (Player viewer : trackers) {
            // A viewer whose packets are still held back is tried again next tick
            if (!viewers.contains(viewer.getUniqueId()) && isWithin(viewer, SHOW_DISTANCE) && !PacketDisplayUtils.hasPendingPackets(viewer)) {
                showTo(viewer);
            }
        }
    }

    private boolean isWithin(Player viewer, double distance) {
        return viewer.getWorld().equals(mob.getWorld()) && viewer.getLocation().distanceSquared(lastLocation) < distance * distance;
    }

    private void showTo(Player viewer) {
        if (viewers.isEmpty()) {
            // Nobody was watching, so the pose may be out of date
            dyeColor = getDyeColor();
            pose();
            placePieces();
            for (Piece piece : pieces) {
                piece.markSent();
                refreshItem(piece);
            }
        }

        Vector3d position = new Vector3d(lastLocation.getX(), lastLocation.getY() + seat.y / UNITS_PER_BLOCK, lastLocation.getZ());
        List<PacketWrapper<?>> packets = new ArrayList<>();
        for (int fillerId : fillerIds) {
            packets.add(createSpawnPacket(fillerId, position, 0, 0));
        }
        for (Piece piece : pieces) {
            packets.add(createSpawnPacket(piece.entityId, position, pitch, yaw));
            packets.add(new WrapperPlayServerEntityMetadata(piece.entityId, List.of(
                    new EntityData<>(PacketDisplayUtils.INTERPOLATION_DURATION_INDEX, EntityDataTypes.INT, POSE_TICKS),
                    new EntityData<>(PacketDisplayUtils.TELEPORT_DURATION_INDEX, EntityDataTypes.INT, TURN_TICKS),
                    getScaleData(piece),
                    new EntityData<>(PacketDisplayUtils.VIEW_RANGE_INDEX, EntityDataTypes.FLOAT, VIEW_RANGE),
                    getTranslationData(piece), getRotationData(piece), piece.itemData)));
        }

        String markerVariant = getMarkerVariant();
        if (Objects.nonNull(markerVariant)) {
            packets.addAll(MinimapMarkerUtils.createSpawnPackets(markerId, markerVariant, lastLocation));
        }

        viewers.add(viewer.getUniqueId());
        packets.add(createPassengerPacket(viewer.getUniqueId()));
        if (Objects.nonNull(host)) {
            packets.add(host.createPassengerPacket(viewer.getUniqueId()));
        }
        PacketDisplayUtils.sendAll(viewer, packets);
        if (Objects.nonNull(shownName)) {
            showName(viewer);
        }
    }

    private WrapperPlayServerSpawnEntity createSpawnPacket(int entityId, Vector3d position, float entityPitch, float entityYaw) {
        return new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), EntityTypes.ITEM_DISPLAY, position,
                entityPitch, entityYaw, 0, 0, Optional.empty());
    }

    /**
     * Adds the pieces to a list of the mob's passengers that is on its way to a player. Called by the network threads.
     *
     * @param viewerUuid The UUID of the player the list is sent to.
     * @param entityId The entity ID of the vehicle in the list.
     * @param passengers The passengers in the list.
     * @return The passengers followed by every piece, or null if the list has to stay as it is.
     */
    public int[] extendPassengers(UUID viewerUuid, int entityId, int[] passengers) {
        if (entityId != mob.getEntityId() || !viewers.contains(viewerUuid)) {
            return null;
        }
        // The list this body sends itself already has them
        for (int passenger : passengers) {
            if (passenger == markerId) {
                return null;
            }
        }

        IntStream.Builder extended = IntStream.builder();
        Arrays.stream(passengers).forEach(extended);
        Arrays.stream(fillerIds).forEach(extended);
        if (Objects.isNull(host)) {
            pieces.forEach(piece -> extended.add(piece.entityId));
        }
        CreatureBody currentGuest = guest;
        if (Objects.nonNull(currentGuest) && currentGuest.viewers.contains(viewerUuid)) {
            currentGuest.pieces.forEach(piece -> extended.add(piece.entityId));
        }
        // The client skips the marker if the body has none
        extended.add(markerId);
        return extended.build().toArray();
    }

    /**
     * Checks whether a player clicked the minimap marker instead of the mob it belongs to. Called by the network threads.
     *
     * @param viewerUuid The UUID of the player.
     * @param entityId The entity ID of what the player clicked.
     * @return True if the click was meant for the mob.
     */
    public boolean isMarker(UUID viewerUuid, int entityId) {
        return entityId == markerId && viewers.contains(viewerUuid);
    }

    /**
     * Takes the body off the viewer's screen.
     *
     * @param viewer The player who no longer sees it.
     */
    public void hideFrom(Player viewer) {
        // The client already dropped the body when its player went to another world, where the IDs may mean something else
        if (!viewers.remove(viewer.getUniqueId()) || !viewer.getWorld().equals(mob.getWorld())) {
            return;
        }

        int[] entityIds = Arrays.copyOf(fillerIds, fillerIds.length + pieces.size() + 2);
        for (int i = 0; i < pieces.size(); i++) {
            entityIds[fillerIds.length + i] = pieces.get(i).entityId;
        }
        entityIds[entityIds.length - 2] = markerId;
        entityIds[entityIds.length - 1] = nameId;
        PacketDisplayUtils.send(viewer, new WrapperPlayServerDestroyEntities(entityIds));
    }

    /**
     * Takes the body off every screen and makes the mob itself visible again, unless it is dead.
     */
    public void remove() {
        for (UUID viewerUuid : viewers) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.nonNull(viewer)) {
                hideFrom(viewer);
            }
        }
        viewers.clear();
        if (!mob.isDead()) {
            showMob();
        }
    }

    /**
     * Works out where every piece is and how it is turned, each one following the piece it is attached to. The whole
     * body falls on its side when the mob dies.
     */
    private void placePieces() {
        float deathShare = Math.min(1, deathTicks / DEATH_TICKS);
        float lift = deathTicks > 0 ? getDeathLift(deathShare) : 0;
        Quaternionf fall = new Quaternionf().rotationZ((float) Math.toRadians(getDeathRoll() * deathShare));
        for (Piece piece : pieces) {
            if (Objects.isNull(piece.parent)) {
                fall.transform(piece.pivot.add(piece.offset, piece.place)).add(0, lift, 0);
                fall.mul(piece.rotation, piece.turn);
            } else {
                piece.pivot.sub(piece.parent.pivot, piece.place).add(piece.offset).rotate(piece.parent.turn).add(piece.parent.place);
                piece.parent.turn.mul(piece.rotation, piece.turn);
            }
        }
        for (Piece piece : pieces) {
            piece.place.mul(stretch);
            piece.stretch.set(stretch);
        }
    }

    private void addPoseUpdate(Piece piece, List<PieceUpdate> updates) {
        boolean hasMoved = piece.place.distanceSquared(piece.sentPlace) > 0.0004F;
        boolean hasTurned = Math.abs(piece.turn.dot(piece.sentTurn)) < 0.99999F;
        boolean hasStretched = piece.stretch.distanceSquared(piece.sentStretch) > 0.00001F;
        if (!hasMoved && !hasTurned && !hasStretched) {
            return;
        }

        List<EntityData<?>> data = new ArrayList<>();
        data.add(new EntityData<>(PacketDisplayUtils.INTERPOLATION_DELAY_INDEX, EntityDataTypes.INT, 0));
        if (hasMoved) {
            data.add(getTranslationData(piece));
        }
        if (hasTurned) {
            data.add(getRotationData(piece));
        }
        if (hasStretched) {
            data.add(getScaleData(piece));
        }
        piece.markSent();
        updates.add(new PieceUpdate(piece.entityId, data));
    }

    private void addItemUpdate(Piece piece, List<PieceUpdate> updates) {
        if (refreshItem(piece)) {
            updates.add(new PieceUpdate(piece.entityId, List.of(piece.itemData)));
        }
    }

    /**
     * Rebuilds the item of a piece if its variant or its colors changed.
     *
     * @return True if the item changed.
     */
    private boolean refreshItem(Piece piece) {
        if (Objects.isNull(piece.model)) {
            if (Objects.nonNull(piece.itemData) && piece.item.equals(piece.sentItem)) {
                return false;
            }
            piece.sentItem = piece.item;
            piece.itemData = new EntityData<>(PacketDisplayUtils.ITEM_INDEX, EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(piece.item));
            return true;
        }

        Color tint = flashTicks > 0 ? FLASH_TINT : Color.WHITE;
        if (Objects.nonNull(piece.itemData) && tint.equals(piece.sentTint) && dyeColor.equals(piece.sentDye)
                && Objects.equals(piece.variant, piece.sentVariant)) {
            return false;
        }

        piece.sentTint = tint;
        piece.sentDye = dyeColor;
        piece.sentVariant = piece.variant;
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey(AranarthCore.getInstance(), piece.model));
        CustomModelDataComponent modelData = meta.getCustomModelDataComponent();
        modelData.setColors(List.of(tint, multiply(dyeColor, tint)));
        if (Objects.nonNull(piece.variant)) {
            modelData.setStrings(List.of(piece.variant));
        }
        meta.setCustomModelDataComponent(modelData);
        item.setItemMeta(meta);
        piece.itemData = new EntityData<>(PacketDisplayUtils.ITEM_INDEX, EntityDataTypes.ITEMSTACK, SpigotConversionUtil.fromBukkitItemStack(item));
        return true;
    }

    private static Color multiply(Color color, Color tint) {
        return Color.fromRGB(color.getRed() * tint.getRed() / 255, color.getGreen() * tint.getGreen() / 255, color.getBlue() * tint.getBlue() / 255);
    }

    private EntityData<?> getTranslationData(Piece piece) {
        Vector3f seat = Objects.isNull(host) ? this.seat : host.seat;
        return new EntityData<>(PacketDisplayUtils.TRANSLATION_INDEX, EntityDataTypes.VECTOR3F, new com.github.retrooper.packetevents.util.Vector3f(
                (piece.place.x - seat.x) / UNITS_PER_BLOCK, (piece.place.y - seat.y) / UNITS_PER_BLOCK, (piece.place.z - seat.z) / UNITS_PER_BLOCK));
    }

    private EntityData<?> getScaleData(Piece piece) {
        return new EntityData<>(PacketDisplayUtils.SCALE_INDEX, EntityDataTypes.VECTOR3F, new com.github.retrooper.packetevents.util.Vector3f(
                piece.scale * piece.stretch.x, piece.scale * piece.stretch.y, piece.scale * piece.stretch.z));
    }

    private EntityData<?> getRotationData(Piece piece) {
        return new EntityData<>(PacketDisplayUtils.LEFT_ROTATION_INDEX, EntityDataTypes.QUATERNION,
                new Quaternion4f(piece.turn.x, piece.turn.y, piece.turn.z, piece.turn.w));
    }

    /**
     * Sends everything that changed this tick to every viewer. The rider's client turns the mob by itself, ahead of
     * everyone else's, so the rider gets a yaw of their own.
     */
    private void sendUpdates(List<PieceUpdate> updates) {
        // Angles are sent in steps, so a smaller change would do nothing
        boolean hasPitched = isNewAngle(pitch, sentPitch);
        boolean hasTurned = hasPitched || isNewAngle(yaw, sentYaw);
        boolean hasTurnedForRider = hasPitched || isNewAngle(riderYaw, sentRiderYaw);
        if (hasPitched) {
            sentPitch = pitch;
        }
        if (hasTurned) {
            sentYaw = yaw;
        }
        if (hasTurnedForRider) {
            sentRiderYaw = riderYaw;
        }

        Entity rider = isRidden ? mob.getPassengers().getFirst() : null;
        for (UUID viewerUuid : viewers) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.isNull(viewer)) {
                continue;
            }

            List<PacketWrapper<?>> packets = new ArrayList<>();
            boolean isRider = viewer.equals(rider);
            if (isRider ? hasTurnedForRider : hasTurned) {
                for (Piece piece : pieces) {
                    packets.add(new WrapperPlayServerEntityRotation(piece.entityId, isRider ? riderYaw : yaw, pitch, false));
                }
            }
            for (PieceUpdate update : updates) {
                packets.add(new WrapperPlayServerEntityMetadata(update.entityId(), update.data()));
            }
            PacketDisplayUtils.sendAll(viewer, packets);
        }
    }

    private static boolean isNewAngle(float angle, float sentAngle) {
        return Float.isNaN(sentAngle) || Math.abs(Location.normalizeYaw(angle - sentAngle)) >= ANGLE_STEP;
    }

    /**
     * Shows the mob's name above it while nobody rides it, as the client hides the name of an invisible mob.
     */
    private void updateName() {
        Component name = isRidden || !mob.isInvisible() || !mob.isCustomNameVisible() ? null : mob.customName();
        if (!Objects.equals(name, shownName)) {
            boolean wasShown = Objects.nonNull(shownName);
            shownName = name;
            lastNameLocation = lastLocation;
            for (UUID viewerUuid : viewers) {
                Player viewer = Bukkit.getPlayer(viewerUuid);
                if (Objects.isNull(viewer)) {
                    continue;
                }
                if (wasShown) {
                    PacketDisplayUtils.send(viewer, new WrapperPlayServerDestroyEntities(nameId));
                }
                if (Objects.nonNull(name)) {
                    showName(viewer);
                }
            }
            return;
        }

        if (Objects.isNull(name) || lastLocation.distanceSquared(lastNameLocation) < 0.0001) {
            return;
        }
        lastNameLocation = lastLocation;
        for (UUID viewerUuid : viewers) {
            Player viewer = Bukkit.getPlayer(viewerUuid);
            if (Objects.nonNull(viewer)) {
                PacketDisplayUtils.send(viewer, new WrapperPlayServerEntityTeleport(nameId, getNamePosition(), 0, 0, false));
            }
        }
    }

    private void showName(Player viewer) {
        PacketDisplayUtils.spawn(viewer, nameId, EntityTypes.TEXT_DISPLAY, getNamePosition(), List.of(
                // A mob slides to its next place over 3 ticks too
                new EntityData<>(PacketDisplayUtils.TELEPORT_DURATION_INDEX, EntityDataTypes.INT, 3),
                new EntityData<>(PacketDisplayUtils.BILLBOARD_INDEX, EntityDataTypes.BYTE, PacketDisplayUtils.BILLBOARD_CENTER),
                new EntityData<>(PacketDisplayUtils.VIEW_RANGE_INDEX, EntityDataTypes.FLOAT, VIEW_RANGE),
                PacketDisplayUtils.getTextData(shownName),
                new EntityData<>(PacketDisplayUtils.STYLE_FLAGS_INDEX, EntityDataTypes.BYTE, PacketDisplayUtils.SEE_THROUGH_FLAG)));
    }

    private Vector3d getNamePosition() {
        return new Vector3d(lastLocation.getX(), lastLocation.getY() + nameHeight / UNITS_PER_BLOCK, lastLocation.getZ());
    }

    public LivingEntity getMob() {
        return mob;
    }

    /**
     * Represents the mob that clients see in place of the real one.
     *
     * @param type The type of mob, whose hitbox is the one that players can click.
     * @param scale Its size.
     */
    public record StandIn(EntityType type, double scale) {

    }

    /**
     * Represents a change of a piece that every viewer has to be told about.
     *
     * @param entityId The entity ID of the piece.
     * @param data The metadata that changed.
     */
    private record PieceUpdate(int entityId, List<EntityData<?>> data) {

    }

    /**
     * Represents one moving piece of the body, such as a leg.
     */
    protected static class Piece {

        /** How the piece is turned compared to the piece it is attached to. */
        protected final Quaternionf rotation = new Quaternionf();
        /** The variant of the model to show, or null for the usual one. */
        protected String variant;
        /** How far the piece is moved from its usual place on the piece it is attached to. */
        protected final Vector3f offset = new Vector3f();
        /** The item that a piece without a model shows. */
        protected ItemStack item = ItemStack.empty();
        private final int entityId;
        private final String model;
        private final Piece parent;
        private final Vector3f pivot;
        private final Vector3f place = new Vector3f();
        private final Quaternionf turn = new Quaternionf();
        private final Vector3f sentPlace = new Vector3f();
        private final Quaternionf sentTurn = new Quaternionf();
        private final Vector3f stretch = new Vector3f(1);
        private final Vector3f sentStretch = new Vector3f(1);
        private float scale = MODEL_SCALE;
        private EntityData<?> itemData;
        private ItemStack sentItem;
        private Color sentTint;
        private Color sentDye;
        private String sentVariant;

        private Piece(int entityId, String model, Piece parent, Vector3f pivot) {
            this.entityId = entityId;
            this.model = model;
            this.parent = parent;
            this.pivot = pivot;
        }

        /**
         * Turns the piece, first sideways around its own length, then up or down, then left or right.
         *
         * @param pitchDegrees The degrees to turn down.
         * @param yawDegrees The degrees to turn to the creature's left.
         * @param rollDegrees The degrees to roll its left side up.
         */
        protected void turn(double pitchDegrees, double yawDegrees, double rollDegrees) {
            rotation.rotationYXZ((float) Math.toRadians(yawDegrees), (float) Math.toRadians(pitchDegrees), (float) Math.toRadians(rollDegrees));
        }

        private void markSent() {
            sentPlace.set(place);
            sentTurn.set(turn);
            sentStretch.set(stretch);
        }
    }

    /**
     * Represents a piece that gradually turns to where it is aimed, in degrees.
     */
    protected static class Joint {

        protected final Piece piece;
        private double pitch;
        private double yaw;
        private double roll;
        protected double wantedPitch;
        protected double wantedYaw;
        protected double wantedRoll;

        protected Joint(Piece piece) {
            this.piece = piece;
        }

        /**
         * Sets where the piece turns to from now on.
         *
         * @param pitch The degrees to turn down.
         * @param yaw The degrees to turn to the creature's left.
         * @param roll The degrees to roll its left side up.
         */
        protected void aim(double pitch, double yaw, double roll) {
            wantedPitch = pitch;
            wantedYaw = yaw;
            wantedRoll = roll;
        }

        /**
         * Turns the piece a share of the way.
         *
         * @param share The share, where 1 is all of it.
         */
        protected void move(double share) {
            pitch += (wantedPitch - pitch) * share;
            yaw += (wantedYaw - yaw) * share;
            roll += (wantedRoll - roll) * share;
            piece.turn(pitch, yaw, roll);
        }
    }
}
