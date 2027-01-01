package com.aearost.aranarthcore.event.mob;

import com.aearost.aranarthcore.AranarthCore;
import com.aearost.aranarthcore.database.DatabaseManager;
import com.aearost.aranarthcore.enums.QuestTrigger;
import com.aearost.aranarthcore.event.listener.grouped.JobEventListener;
import com.aearost.aranarthcore.event.listener.grouped.QuestEventListener;
import com.aearost.aranarthcore.network.NetworkManager;
import com.aearost.aranarthcore.objects.AranarthMount;
import com.aearost.aranarthcore.objects.BadgerMoleBody;
import com.aearost.aranarthcore.objects.CreatureBody;
import com.aearost.aranarthcore.objects.CustomKeys;
import com.aearost.aranarthcore.objects.FlyingBisonBody;
import com.aearost.aranarthcore.objects.Mount;
import com.aearost.aranarthcore.objects.PolarBearDogBody;
import com.aearost.aranarthcore.utils.AranarthBendingUtils;
import com.aearost.aranarthcore.utils.AranarthUtils;
import com.aearost.aranarthcore.utils.BadgerMoleUtils;
import com.aearost.aranarthcore.utils.ChatUtils;
import com.aearost.aranarthcore.utils.CreatureBodyUtils;
import com.aearost.aranarthcore.utils.CustomMobUtils;
import com.aearost.aranarthcore.utils.FlyingBisonUtils;
import com.aearost.aranarthcore.utils.Lang;
import com.aearost.aranarthcore.utils.MountSwimUtils;
import com.aearost.aranarthcore.utils.MountUtils;
import com.aearost.aranarthcore.utils.PersistenceUtils;
import com.aearost.aranarthcore.utils.PolarBearDogUtils;
import com.aearost.aranarthcore.utils.QuestUtils;
import com.aearost.aranarthcore.utils.SmpVisitorUtils;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HappyGhast;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.PolarBear;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Ravager;
import org.bukkit.entity.Sniffer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Centralised listener for all Aranarth mount events.
 */
public class MountListener implements Listener {

    /**
     * Encapsulates mount-type-specific behaviour triggered by the rider pressing space.
     */
    interface SpecialAction {

        /**
         * Called once when the rider starts holding space.
         */
        void start(LivingEntity mount, Player rider, AranarthMount mountData);

        /**
         * Called once when the rider releases space.
         */
        void stop(UUID mountId);

        /**
         * Called on any cleanup path (dismount, death, logout).
         */
        void cleanup(UUID mountId);

        default boolean isPassive() {
            return false;
        }

        /**
         * Provides whether space also does something that visitors on the SMP may do, in which case the action itself
         * has to deny them the rest.
         *
         * @return True if a visitor pressing space reaches the action.
         */
        default boolean isOpenToVisitors() {
            return false;
        }
    }

    static final class SnifferTunnelAction implements SpecialAction {

        final Map<UUID, SnifferTunnel> activeTunnels = new HashMap<>();
        /** The mounts that already dug a tunnel since their rider last let go of space. */
        private final Set<UUID> heldMounts = new HashSet<>();

        @Override
        public void start(LivingEntity mount, Player rider, AranarthMount mountData) {
            UUID id = mount.getUniqueId();
            if (activeTunnels.containsKey(id) || AranarthBendingUtils.preventAbilityNearDominion(rider)) {
                return;
            }
            int tunnelSpeed = Objects.nonNull(mountData.getThirdAttribute())
                    ? (int) mountData.getThirdAttribute().doubleValue() : 100;
            // Steering with space still held starts the next tunnel too, which is not a second pass on purpose
            boolean canCrushOres = heldMounts.add(id);
            SnifferTunnel tunnel = new SnifferTunnel(rider, (Sniffer) mount, activeTunnels, tunnelSpeed, canCrushOres);
            activeTunnels.put(id, tunnel);
            tunnel.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
            QuestUtils.progress(rider, QuestTrigger.MOUNT_SKILL, "DIG", 1);
        }

        @Override
        public void stop(UUID mountId) {
            heldMounts.remove(mountId);
            SnifferTunnel tunnel = activeTunnels.remove(mountId);
            if (Objects.nonNull(tunnel)) {
                tunnel.cancel();
            }
        }

        @Override
        public void cleanup(UUID mountId) {
            stop(mountId);
        }
    }

    static final class RavagerRamAction implements SpecialAction {

        final Map<UUID, RavagerRam> activeRams = new HashMap<>();

        @Override
        public void start(LivingEntity mount, Player rider, AranarthMount mountData) {
            UUID id = mount.getUniqueId();
            if (activeRams.containsKey(id)) {
                return;
            }
            double maxDamage = Objects.nonNull(mountData.getThirdAttribute())
                    ? mountData.getThirdAttribute()
                    : 14.0;
            RavagerRam ram = new RavagerRam((Ravager) mount, rider, activeRams, maxDamage);
            activeRams.put(id, ram);
            ram.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
        }

        @Override
        public void stop(UUID mountId) {
            // Passive ability - always active while mounted; space-bar release is ignored.
        }

        @Override
        public void cleanup(UUID mountId) {
            RavagerRam ram = activeRams.remove(mountId);
            if (Objects.nonNull(ram)) {
                ram.cancel();
            }
        }

        @Override
        public boolean isPassive() {
            return true;
        }
    }

    /**
     * Configuration for a single mount entity type.
     *
     * @param entityClass Bukkit entity class (used for spawning).
     * @param minHealth Minimum randomised max-health (half-hearts).
     * @param maxHealth Maximum randomised max-health (half-hearts).
     * @param minSpeed Minimum movement speed (blocks/tick).
     * @param maxSpeed Maximum movement speed (blocks/tick).
     * @param minThirdAttr Minimum third-attribute value, or {@code null}.
     * @param maxThirdAttr Maximum third-attribute value, or {@code null}.
     * @param thirdAttrLabel Display name for the third attribute, or {@code null}.
     * @param despawnOnOwnerLogout Whether the mount is removed when its rider logs out.
     * @param specialAction Optional space-bar ability, or {@code null}.
     */
    record MountTypeConfig(
            Class<? extends LivingEntity> entityClass,
            double minHealth, double maxHealth,
            double minSpeed, double maxSpeed,
            Double minThirdAttr, Double maxThirdAttr,
            String thirdAttrLabel,
            boolean despawnOnOwnerLogout,
            SpecialAction specialAction) {
        boolean hasThirdAttr() {
            return Objects.nonNull(thirdAttrLabel) && Objects.nonNull(minThirdAttr);
        }
    }

    static final class FlyingBisonBellowAction implements SpecialAction {

        private final Map<UUID, Long> cooldownEnds = new HashMap<>();
        private static final long COOLDOWN_MS = 5_000L;

        @Override
        public void start(LivingEntity mount, Player rider, AranarthMount mountData) {
            FlyingBisonUtils.pressJump(mount, rider, () -> bellow(mount, rider, mountData));
        }

        private void bellow(LivingEntity mount, Player rider, AranarthMount mountData) {
            if (SmpVisitorUtils.isVisitor(rider)) {
                SmpVisitorUtils.deny(rider, "visitor.mount_ability_disabled");
                return;
            }

            UUID id = mount.getUniqueId();
            long now = System.currentTimeMillis();
            long end = cooldownEnds.getOrDefault(id, 0L);
            if (now < end) {
                // Still on cooldown - give the player a quiet hint via action bar
                long remaining = (end - now + 999) / 1000;
                rider.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(
                        ChatUtils.translateToColor(Lang.getFor(rider, "mount.bellow_ready_in", "seconds", remaining))));
                return;
            }
            double maxDamage = Objects.nonNull(mountData.getThirdAttribute())
                    ? mountData.getThirdAttribute() : 4.0;
            FlyingBisonBellow.trigger((HappyGhast) mount, rider, maxDamage, id);
            cooldownEnds.put(id, now + COOLDOWN_MS);
        }

        @Override
        public void stop(UUID mountId) {
            FlyingBisonUtils.releaseJump(mountId);
        }

        @Override
        public void cleanup(UUID mountId) {
            cooldownEnds.remove(mountId);
            FlyingBisonUtils.endRide(mountId);
        }

        @Override
        public boolean isOpenToVisitors() {
            return true;
        }
    }

    static final class PolarBearBiteAction implements SpecialAction {

        private final Map<UUID, Long> cooldownEnds = new HashMap<>();
        private final Map<UUID, PolarBearBite> activeLunges = new HashMap<>();
        private static final long COOLDOWN_MS = 1_000L;

        @Override
        public void start(LivingEntity mount, Player rider, AranarthMount mountData) {
            UUID id = mount.getUniqueId();
            long now = System.currentTimeMillis();
            long end = cooldownEnds.getOrDefault(id, 0L);
            if (now < end) {
                long remaining = (end - now + 999) / 1000;
                rider.sendActionBar(LegacyComponentSerializer.legacySection().deserialize(
                        ChatUtils.translateToColor(Lang.getFor(rider, "mount.bite_ready_in", "seconds", remaining))));
                return;
            }
            if (activeLunges.containsKey(id)) {
                return; // Already mid-lunge
            }
            double maxDamage = Objects.nonNull(mountData.getThirdAttribute())
                    ? mountData.getThirdAttribute() : 10.0;
            PolarBearBite lunge = new PolarBearBite((PolarBear) mount, rider, activeLunges, maxDamage);
            activeLunges.put(id, lunge);
            lunge.runTaskTimer(AranarthCore.getInstance(), 0L, 1L);
            cooldownEnds.put(id, now + COOLDOWN_MS);
        }

        @Override
        public void stop(UUID mountId) {
            // Cooldown-based ability so the space-bar release is ignored
        }

        @Override
        public void cleanup(UUID mountId) {
            PolarBearBite lunge = activeLunges.remove(mountId);
            if (Objects.nonNull(lunge)) {
                lunge.cancel();
            }
            PolarBearBite.LUNGING_MOUNTS.remove(mountId);
            cooldownEnds.remove(mountId);
        }
    }

    private static final SnifferTunnelAction SNIFFER_TUNNEL = new SnifferTunnelAction();
    private static final RavagerRamAction RAVAGER_RAM = new RavagerRamAction();
    private static final FlyingBisonBellowAction FLYING_BISON_BELLOW = new FlyingBisonBellowAction();
    private static final PolarBearBiteAction POLAR_BEAR_BITE = new PolarBearBiteAction();

    /**
     * Foods accepted by all mounts (mirrors vanilla horse diet).
     */
    private static final Map<Material, Double> BASE_MOUNT_FOODS = Map.of(
            Material.WHEAT, 2.0,
            Material.HAY_BLOCK, 20.0,
            Material.APPLE, 5.0,
            Material.GOLDEN_APPLE, 10.0,
            Material.ENCHANTED_GOLDEN_APPLE, 50.0,
            Material.GOLDEN_CARROT, 5.0
    );

    /**
     * Extra foods accepted only by the Sniffer (Earth mount).
     */
    private static final Map<Material, Double> SNIFFER_EXTRA_FOODS = Map.of(
            Material.BROWN_MUSHROOM, 20.0,
            Material.RED_MUSHROOM, 20.0,
            Material.MELON_SLICE, 25.0,
            Material.PUMPKIN, 25.0
    );

    /**
     * Extra foods accepted only by the Ravager (Fire mount).
     */
    private static final Map<Material, Double> RAVAGER_EXTRA_FOODS = Map.of(
            Material.BEEF, 15.0,
            Material.PORKCHOP, 15.0,
            Material.CHICKEN, 15.0,
            Material.MUTTON, 20.0,
            Material.RABBIT, 20.0
    );

    /**
     * Extra foods accepted only by the future Polar Bear (Water mount).
     */
    private static final Map<Material, Double> POLAR_BEAR_EXTRA_FOODS = Map.of(
            Material.COD, 20.0,
            Material.SALMON, 20.0
    );

    /**
     * Extra foods accepted only by the future Happy Ghast (Air mount).
     */
    private static final Map<Material, Double> GHAST_EXTRA_FOODS = Map.of(
            Material.CARROT, 20.0,
            Material.POTATO, 20.0,
            Material.BEETROOT, 20.0
    );

    static final Map<Class<? extends LivingEntity>, MountTypeConfig> MOUNT_CONFIGS = new LinkedHashMap<>();

    static {
        // Badger Mole - high health, low speed, tunneling utility (no combat damage)
        MOUNT_CONFIGS.put(Sniffer.class, new MountTypeConfig(
                Sniffer.class,
                25, 65, // Health HIGH
                0.25, 0.65, // Speed LOW (5-13 m/s)
                50.0, 200.0, // Dig Speed (blocks/tick at Lv1/Lv10)
                "Dig Speed",
                true,
                SNIFFER_TUNNEL
        ));

        // Komodo Rhino - medium health, medium speed, medium damage
        MOUNT_CONFIGS.put(Ravager.class, new MountTypeConfig(
                Ravager.class,
                15, 45, // Health MEDIUM
                0.45, 1.10, // Speed MEDIUM (9-22 m/s)
                6.0, 18.0, // Ram Damage MEDIUM
                "Ram Damage",
                true,
                RAVAGER_RAM
        ));

        // Flying Bison - high health, high speed, low damage bellow
        MOUNT_CONFIGS.put(HappyGhast.class, new MountTypeConfig(
                HappyGhast.class,
                35, 90, // Health HIGH
                0.75, 1.50, // Speed HIGH (15-30 m/s)
                4.0, 15.0, // Bellow Power
                "Bellow Power",
                true,
                FLYING_BISON_BELLOW
        ));

        // Polar Bear Dog - low health, high speed, high damage bite lunge
        MOUNT_CONFIGS.put(PolarBear.class, new MountTypeConfig(
                PolarBear.class,
                16, 25,   // Health LOW
                0.70, 1.40, // Speed HIGH (14-28 m/s)
                10.0, 22.0, // Bite Damage HIGH
                "Bite Strength",
                true,
                POLAR_BEAR_BITE
        ));
    }

    private static final double STEP_UP_VELOCITY = 0.42;
    private static final int TETHER_DISTANCE = 32;
    private static final Map<UUID, AranarthMount> activeMounts = new HashMap<>();
    private static final Map<UUID, double[]> playerInputs = new HashMap<>();
    private static final Map<UUID, SpecialAction> activeSpecialActions = new HashMap<>();
    private static final Map<UUID, Double> originalSpeeds = new HashMap<>();
    private static final Map<UUID, Double> originalFlyingSpeeds = new HashMap<>();
    private static final Map<UUID, Location> mountPrevLocations = new HashMap<>();
    /**
     * Tracks dismounted mounts that are alive in the world: mount UUID - owner UUID.
     */
    private static final Map<UUID, UUID> wanderingMounts = new HashMap<>();
    private final Random random = new Random();
    private static MountListener instance;

    public static MountListener getInstance() {
        return instance;
    }

    public MountListener(AranarthCore plugin) {
        instance = this;
        Bukkit.getPluginManager().registerEvents(this, plugin);

        new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID id : new HashSet<>(activeMounts.keySet())) {
                    Entity e = Bukkit.getEntity(id);
                    if (!(e instanceof LivingEntity mount) || mount.isDead()) {
                        cleanupMount(id);
                        continue;
                    }
                    List<Entity> passengers = mount.getPassengers();
                    if (passengers.isEmpty()) {
                        // Mounts stay in the world when dismounted
                        if (mount.getPersistentDataContainer()
                                .has(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)) {
                            releaseMountControl(id);
                        } else {
                            cleanupMount(id);
                        }
                        continue;
                    }
                    if (!(passengers.get(0) instanceof Player rider)) {
                        continue;
                    }
                    applyMovement(mount, rider);
                    double[] in = playerInputs.getOrDefault(rider.getUniqueId(), new double[]{0, 0});
                    JobEventListener.trackMountTravel(rider, mount, in[0] != 0 || in[1] != 0);
                    QuestEventListener.onMountTick(rider, mount, in[0] != 0 || in[1] != 0);
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);

        // Tether task: pathfind wandering mounts back to their owner if they stray too far.
        new BukkitRunnable() {
            @Override
            public void run() {
                for (UUID mountId : new HashSet<>(wanderingMounts.keySet())) {
                    UUID ownerUUID = wanderingMounts.get(mountId);
                    Entity e = Bukkit.getEntity(mountId);
                    if (!(e instanceof Mob mount) || mount.isDead()) {
                        wanderingMounts.remove(mountId);
                        continue;
                    }
                    Player owner = Bukkit.getPlayer(ownerUUID);
                    if (Objects.isNull(owner) || !owner.isOnline() || owner.getWorld() != mount.getWorld()) {
                        continue;
                    }
                    if (mount.getLocation().distance(owner.getLocation()) > TETHER_DISTANCE) {
                        // Wakes up a Flying Bison that was left standing on the ground
                        mount.setAware(true);
                        mount.getPathfinder().moveTo(owner, 1.0);
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 40L);
    }

    private MountTypeConfig getConfig(LivingEntity entity) {
        for (Map.Entry<Class<? extends LivingEntity>, MountTypeConfig> entry : MOUNT_CONFIGS.entrySet()) {
            if (entry.getKey().isInstance(entity)) {
                return entry.getValue();
            }
        }
        return null;
    }

    @EventHandler
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof LivingEntity clickedEntity)) {
            return;
        }
        MountTypeConfig config = getConfig(clickedEntity);
        if (Objects.isNull(config)) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Player player = event.getPlayer();
        ItemStack mainHand = player.getInventory().getItemInMainHand();

        // Block leads on Flying Bison mounts; allow them on normal Happy Ghasts
        if (mainHand.getType() == Material.LEAD) {
            if (clickedEntity instanceof HappyGhast
                    && clickedEntity.getPersistentDataContainer()
                    .has(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)) {
                event.setCancelled(true);
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.cannot_lead_bison")));
                return;
            }
            return;
        }

        // Ignore wild vanilla mobs, only consider actual mounts summoned by /mount
        if (!clickedEntity.getPersistentDataContainer()
                .has(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)) {
            return;
        }

        event.setCancelled(true);

        // Sneaking shows stats (handled by MountStats), never attempt to mount
        if (AranarthUtils.isPhysicallySneaking(player.getUniqueId())) {
            return;
        }

        String mountElement = clickedEntity.getPersistentDataContainer()
                .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
        UUID ownerUUID = readOwner(clickedEntity);
        boolean isOwner = Objects.isNull(ownerUUID) || ownerUUID.equals(player.getUniqueId());

        if (!isOwner) {
            if (!"AIR".equals(mountElement)) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.cannot_ride_bison_no_owner")));
                return;
            }
            // Flying Bison: non-owners may join when the owner is already riding
            List<Entity> passengers = clickedEntity.getPassengers();
            boolean ownerIsRiding = !passengers.isEmpty()
                    && passengers.get(0) instanceof Player firstRider
                    && firstRider.getUniqueId().equals(ownerUUID);
            if (!ownerIsRiding) {
                player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.cannot_ride_bison_not_riding")));
                return;
            }
            if (!passengers.contains(player)) {
                clickedEntity.addPassenger(player);
            }
            return;
        }

        // Owner-only interactions: feeding, dyeing, mounting

        // You can only feed your own mount
        if (Objects.nonNull(ownerUUID)) {
            Double healAmount = getFoodHealAmount(mountElement, mainHand.getType());
            if (Objects.nonNull(healAmount)) {
                feedMount(clickedEntity, player, mainHand, healAmount);
                return;
            }
        }

        // Change harness color with dye
        if (clickedEntity instanceof HappyGhast happyGhast && Objects.nonNull(ownerUUID)) {
            Material harnessMaterial = getHarnessMaterialFromDye(mainHand.getType());
            if (Objects.nonNull(harnessMaterial)) {
                if (player.hasPermission("aranarth.mount.harness")) {
                    happyGhast.getEquipment().setItem(EquipmentSlot.BODY, createHarness(harnessMaterial));
                    String colorName = mainHand.getType().name().replace("_DYE", "");
                    Mount mountData = MountUtils.get(ownerUUID, "AIR");
                    if (Objects.nonNull(mountData)) {
                        mountData.setHarnessColor(colorName);
                        PersistenceUtils.saveMountsForPlayer(ownerUUID);
                    }
                    mainHand.setAmount(mainHand.getAmount() - 1);
                    player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "pet.harness_updated")));
                }
                return;
            }
        }

        List<Entity> passengers = clickedEntity.getPassengers();
        if (!passengers.contains(player)) {
            mountEntity(clickedEntity, player, config);
        }
    }

    /**
     * Provides whether the player is steering a mount, rather than only sitting on one as a passenger.
     *
     * @param player The player.
     * @return True if the player is the first passenger of an active mount.
     */
    public static boolean isSteering(Player player) {
        Entity mount = player.getVehicle();
        if (Objects.isNull(mount) || !activeMounts.containsKey(mount.getUniqueId())) {
            return false;
        }

        List<Entity> passengers = mount.getPassengers();
        return !passengers.isEmpty() && passengers.getFirst().equals(player);
    }

    @EventHandler
    public void onPlayerInput(PlayerInputEvent event) {
        Player player = event.getPlayer();
        if (!(player.getVehicle() instanceof LivingEntity mount) || !isSteering(player)) {
            return;
        }

        Input input = event.getInput();
        double forward = (input.isForward() ? 1 : 0) - (input.isBackward() ? 1 : 0);
        double strafe = (input.isLeft() ? 1 : 0) - (input.isRight() ? 1 : 0);
        playerInputs.put(player.getUniqueId(), new double[]{forward, strafe});

        UUID mountId = mount.getUniqueId();
        SpecialAction action = activeSpecialActions.get(mountId);
        if (Objects.nonNull(action)) {
            // Visitors on the SMP can ride their mount, but not tunnel, ram, bite or bellow with it
            if (input.isJump() && !action.isOpenToVisitors() && SmpVisitorUtils.isVisitor(player)) {
                SmpVisitorUtils.deny(player, "visitor.mount_ability_disabled");
                return;
            }
            if (input.isJump()) {
                action.start(mount, player, activeMounts.get(mountId));
            } else {
                action.stop(mountId);
            }
        }
    }

    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (!(event.getDismounted() instanceof LivingEntity mount)) {
            return;
        }
        if (Objects.isNull(getConfig(mount))) {
            return;
        }
        if (!activeMounts.containsKey(mount.getUniqueId())) {
            return;
        }

        playerInputs.remove(player.getUniqueId());

        UUID mountId = mount.getUniqueId();

        // Owner dismounting from AIR mount - eject any remaining passengers
        AranarthMount aMount = activeMounts.get(mountId);
        if (Objects.nonNull(aMount) && player.getUniqueId().equals(aMount.getOwnerUUID())) {
            Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
                Entity e = Bukkit.getEntity(mountId);
                if (Objects.nonNull(e)) {
                    for (Entity passenger : new ArrayList<>(e.getPassengers())) {
                        passenger.leaveVehicle();
                    }
                }
            }, 1L);
        }

        Bukkit.getScheduler().runTaskLater(AranarthCore.getInstance(), () -> {
            Entity e = Bukkit.getEntity(mountId);
            if (!(e instanceof LivingEntity m) || !m.getPassengers().isEmpty()) {
                return; // Other passengers still present, do not clean up yet
            }

            // Mounts stay alive in the world with passive AI
            if (!m.isDead() && m.getPersistentDataContainer().has(
                    CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)) {
                releaseMountControl(mountId); // Stop movement loop, restore AI, save HP
                return;
            }

            cleanupMount(mountId);
        }, 1L);
    }

    @EventHandler
    public void onMountDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof LivingEntity mount)) {
            return;
        }
        if (!MountUtils.isActiveMount(mount.getUniqueId())) {
            return;
        }
        // Prevent the owner from damaging their own mount
        if (event instanceof EntityDamageByEntityEvent edbe) {
            Entity damager = edbe.getDamager();
            if (damager instanceof Projectile proj && proj.getShooter() instanceof Entity shooter) {
                damager = shooter;
            }
            String[] info = MountUtils.getActiveMountInfo(mount.getUniqueId());
            if (Objects.nonNull(info) && damager.getUniqueId().toString().equals(info[0])) {
                event.setCancelled(true);
                return;
            }
        }
        // Award health XP for damage absorbed by the mount (skip cancelled events)
        if (!event.isCancelled()) {
            MountUtils.addHealthXp(mount.getUniqueId(), event.getFinalDamage());
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity mount = event.getEntity();
        MountTypeConfig config = getConfig(mount);
        // Wild mobs of the same types keep their drops
        if (Objects.isNull(config) || !mount.getPersistentDataContainer().has(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING)) {
            return;
        }
        UUID id = mount.getUniqueId();
        event.getDrops().clear();
        event.setDroppedExp(0);

        // Start recharge instead of normal drop/auto-respawn behaviour
        String mountElement = mount.getPersistentDataContainer()
                .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
        if (Objects.nonNull(mountElement)) {
            String ownerStr = mount.getPersistentDataContainer()
                    .get(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING);
            if (Objects.nonNull(ownerStr)) {
                try {
                    UUID ownerUUID = UUID.fromString(ownerStr);
                    Mount mountData = MountUtils.getOrCreate(ownerUUID, mountElement);
                    mountData.startRecharge();
                    PersistenceUtils.saveMountsForPlayer(ownerUUID);
                    Player owner = Bukkit.getPlayer(ownerUUID);
                    if (Objects.nonNull(owner)) {
                        String mountDisplayName = MountUtils.getDisplayName(ownerUUID, mountElement);
                        owner.sendMessage(ChatUtils.chatMessage(
                                Lang.getFor(owner, "mount.needs_recovery", "mount", MountUtils.getElementColor(mountElement) + mountDisplayName)));
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            cleanupMount(id);
            CreatureBody body = CreatureBodyUtils.getBody(mount);
            if (body instanceof PolarBearDogBody || body instanceof BadgerMoleBody) {
                // Its body falls over before it disappears by itself, which nobody should be sitting on
                mount.eject();
            } else {
                mount.remove();
            }
            return;
        }

        cleanupMount(id);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        MountUtils.cleanupPlayerBars(player.getUniqueId());
        JobEventListener.clearMountTravel(player.getUniqueId());
        despawnMountOnQuit(player);

        // Persist this player's mounts now and tell the other server to reload them
        if (DatabaseManager.isActive()) {
            PersistenceUtils.saveMountsForPlayerSync(player.getUniqueId());
            NetworkManager nm = NetworkManager.getInstance();
            if (Objects.nonNull(nm)) {
                nm.publishMountUpdate(player.getUniqueId());
            }
        }
    }

    /**
     * Refreshes the player's mount progress from MySQL on join, picking up any progress
     * made on the other server since this server last loaded it.
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        PersistenceUtils.loadMountsForPlayer(event.getPlayer().getUniqueId());
    }

    /**
     * Saves the HP of the quitting player's mount and removes the entity.
     */
    private void despawnMountOnQuit(Player player) {
        // If the mount is dismounted but alive in the world, save its HP and remove it
        UUID wanderingId = MountUtils.getActiveMountEntityUUID(player.getUniqueId());
        if (Objects.nonNull(wanderingId)) {
            if (Bukkit.getEntity(wanderingId) instanceof LivingEntity wandering && wandering.getPassengers().isEmpty()) {
                String mountElem = wandering.getPersistentDataContainer()
                        .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
                if (Objects.nonNull(mountElem)) {
                    Mount mountData = MountUtils.get(player.getUniqueId(), mountElem);
                    if (Objects.nonNull(mountData)) {
                        mountData.setCurrentHealth(wandering.getHealth());
                    }
                    cleanupMount(wanderingId);
                    wandering.remove();
                    return;
                }
            }
        }

        if (!(player.getVehicle() instanceof LivingEntity mount)) {
            return;
        }
        MountTypeConfig config = getConfig(mount);
        if (Objects.isNull(config) || !config.despawnOnOwnerLogout()) {
            return;
        }

        String mountElement = mount.getPersistentDataContainer()
                .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
        if (Objects.nonNull(mountElement)) {
            Mount mountData = MountUtils.getOrCreate(player.getUniqueId(), mountElement);
            mountData.setCurrentHealth(mount.getHealth());
            cleanupMount(mount.getUniqueId());
            mount.remove();
        }
    }

    private void applyMovement(LivingEntity mount, Player rider) {
        float riderYaw = rider.getLocation().getYaw();
        // EnderDragon rotation is handled exclusively by the teleport location below
        if (!(mount instanceof EnderDragon)) {
            // Only the client of a Flying Bison's rider turns the mount by itself, any other one faces where the rider looks
            float mountYaw = CreatureBodyUtils.getBody(mount) instanceof FlyingBisonBody body ? body.steer(rider) : riderYaw;
            mount.setRotation(mountYaw, 0);
            if (mount instanceof Mob mob) {
                mob.setBodyYaw(mountYaw);
            }
        }

        // While the Polar Bear Dog is lunging, the PolarBearBite runnable controls velocity
        if (PolarBearBite.LUNGING_MOUNTS.contains(mount.getUniqueId())) {
            return;
        }

        double[] in = playerInputs.getOrDefault(rider.getUniqueId(), new double[]{0, 0});
        double forward = in[0];
        double strafe = in[1];
        double speed = activeMounts.get(mount.getUniqueId()).getSpeed();
        if (MountUtils.isMountInWater(mount.getUniqueId())) {
            // Komodo Rhinos should be extremely slow swimmers
            if (mount instanceof PolarBear) {
                speed *= 0.4;
            } else {
                speed *= 0.1;
            }
        }
        // Compute actual distance moved since last tick for speed XP
        UUID mountId = mount.getUniqueId();
        Location currentLocation = mount.getLocation();
        Location prevLocation = mountPrevLocations.get(mountId);
        double distanceMoved = 0;
        if (Objects.nonNull(prevLocation) && prevLocation.getWorld() == currentLocation.getWorld()) {
            distanceMoved = prevLocation.distance(currentLocation);
        }
        mountPrevLocations.put(mountId, currentLocation);

        double yaw = Math.toRadians(riderYaw);
        double vx = -Math.sin(yaw) * forward + Math.cos(yaw) * strafe;
        double vz = Math.cos(yaw) * forward + Math.sin(yaw) * strafe;
        double len = Math.sqrt(vx * vx + vz * vz);
        if (len > 0.001) {
            vx = (vx / len) * speed;
            vz = (vz / len) * speed;
        }

        double vertY;

        if (mount instanceof EnderDragon dragon) {
            // EnderDragon's NMS movement system ignores setVelocity
            Vector lookDir = rider.getEyeLocation().getDirection();
            Vector strafeDir = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
            Vector moveVec = lookDir.clone().multiply(forward)
                    .add(strafeDir.clone().multiply(strafe));
            double moveLen = moveVec.length();
            if (moveLen > 0.001) {
                moveVec.multiply(speed / moveLen);
                Location newLoc = dragon.getLocation().clone().add(moveVec);
                if (!newLoc.getBlock().isPassable()) {
                    // 3D target is blocked - try horizontal-only (ground-skim when looking down)
                    Location horizontal = dragon.getLocation().clone().add(moveVec.getX(), 0, moveVec.getZ());
                    if (horizontal.getBlock().isPassable()) {
                        newLoc = horizontal;
                    } else {
                        // Horizontal is also blocked - try stepping up 1 then 2 blocks
                        Location up1 = horizontal.clone().add(0, 1, 0);
                        Location up2 = horizontal.clone().add(0, 2, 0);
                        if (up1.getBlock().isPassable()) {
                            newLoc = up1;
                        } else if (up2.getBlock().isPassable()) {
                            newLoc = up2;
                        } else {
                            // Fully blocked - don't move
                            if (distanceMoved > 0.05) {
                                MountUtils.accumulateSpeedXp(mountId, distanceMoved);
                            }
                            return;
                        }
                    }
                }
                newLoc.setYaw(riderYaw + 180); // EnderDragon model is rotated 180 degrees relative to standard yaw
                newLoc.setPitch(0);
                dragon.teleport(newLoc);
            }
            if (distanceMoved > 0.05) {
                MountUtils.accumulateSpeedXp(mountId, distanceMoved);
            }
            return;
        } else if (mount instanceof HappyGhast) {
            // Full 3D directional flight following the rider's look direction
            Vector lookDir = rider.getEyeLocation().getDirection();
            // Horizontal-only strafe vector (90 degrees clockwise from yaw in XZ)
            Vector strafeDir = new Vector(Math.cos(yaw), 0, Math.sin(yaw));

            Vector moveVec = lookDir.clone().multiply(forward)
                    .add(strafeDir.clone().multiply(strafe));
            double moveLen = moveVec.length();
            if (moveLen > 0.001) {
                moveVec.multiply(speed / moveLen);
            }
            // Hovers when idle in flight, and is pulled down to the ground when walking
            Vector velocity = FlyingBisonUtils.getVelocity(mount, moveVec, new Vector(vx, 0, vz));
            vx = velocity.getX();
            vz = velocity.getZ();
            vertY = velocity.getY();
        } else {
            // Use 0 when grounded to avoid fighting Minecraft's gravity simulation (jitter)
            vertY = mount.isOnGround() ? 0.0 : mount.getVelocity().getY();
            boolean isBadgerMole = mount instanceof Sniffer;
            if ((mount instanceof PolarBear || isBadgerMole) && MountUtils.isMountInWater(mountId)) {
                Vector heading = len > 0.001 ? new Vector(vx / speed, 0, vz / speed) : new Vector();
                double swimSpeed = MountSwimUtils.getVerticalSpeed(mount, heading, isBadgerMole ? BadgerMoleUtils.SWIM_DRAUGHT : PolarBearDogUtils.SWIM_DRAUGHT);
                // Wades through water that is too shallow to swim in
                if (!mount.isOnGround() || swimSpeed > 0) {
                    vertY = swimSpeed;
                }
            }

            // Auto step-up over 1-block solid obstacles (not fences/walls), which the other mounts do by their step height
            if (mount instanceof Ravager && mount.isOnGround() && len > 0.001) {
                double nx = vx / speed;
                double nz = vz / speed;
                Location loc = mount.getLocation();
                int iy = (int) Math.floor(loc.getY());

                for (double ld : new double[]{1.3, 1.6, 1.9}) {
                    int cx = (int) Math.floor(loc.getX() + nx * ld);
                    int cz = (int) Math.floor(loc.getZ() + nz * ld);
                    Block foot = mount.getWorld().getBlockAt(cx, iy, cz);
                    Block clear1 = mount.getWorld().getBlockAt(cx, iy + 1, cz);
                    Block clear2 = mount.getWorld().getBlockAt(cx, iy + 2, cz);
                    double stepNeeded = foot.getBoundingBox().getMaxY() - loc.getY();
                    if (isSteppableObstacle(foot) && isClearForPassage(clear1) && isClearForPassage(clear2)
                            && stepNeeded >= 0.6) {
                        vertY = STEP_UP_VELOCITY;
                        break;
                    }
                }
            }
        }

        // Zeroing horizontal velocity when idle suppresses AI wandering
        mount.setVelocity(new Vector(vx, vertY, vz));

        // Award speed XP only when the mount actually moved (not just pressing into a wall)
        if (distanceMoved > 0.05) {
            MountUtils.accumulateSpeedXp(mountId, distanceMoved);
        }
    }

    private boolean isSteppableObstacle(Block block) {
        if (block.isPassable()) {
            return false;
        }
        double h = block.getBoundingBox().getHeight();
        return h > 0 && h <= 1.0;
    }

    private boolean isClearForPassage(Block block) {
        if (block.isPassable()) {
            return true;
        }
        return block.getType() == Material.SNOW && block.getBoundingBox().getHeight() < 0.5;
    }

    private void mountEntity(LivingEntity mount, Player player, MountTypeConfig config) {
        UUID ownerUUID = readOwner(mount);
        if (Objects.isNull(ownerUUID)) {
            ownerUUID = player.getUniqueId();
            mount.getPersistentDataContainer()
                    .set(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING, ownerUUID.toString());
        }

        double speed = readSpeed(mount);
        Double thirdAttr = config.hasThirdAttr() ? readThirdAttr(mount, config) : null;
        AranarthMount aMount = new AranarthMount(ownerUUID, speed, thirdAttr, config.thirdAttrLabel());

        mount.addPassenger(player);
        activeMounts.put(mount.getUniqueId(), aMount);

        if (Objects.nonNull(config.specialAction())) {
            activeSpecialActions.put(mount.getUniqueId(), config.specialAction());
            // The Ravager's ram is always on while ridden, which a visitor on the SMP cannot use
            if (config.specialAction().isPassive() && !SmpVisitorUtils.isVisitor(player)) {
                config.specialAction().start(mount, player, aMount);
            }
        }

        // Register mounts in MountUtils for XP tracking
        String mountElement = mount.getPersistentDataContainer()
                .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
        if (Objects.nonNull(mountElement)) {
            MountUtils.registerActive(mount.getUniqueId(), ownerUUID, mountElement);
        }

        // Clear any existing target so the mount doesn't continue aggro on mount
        if (mount instanceof Mob mob) {
            mob.setTarget(null);
        }

        // Zero the AI speed so the mob's goal selector cannot override our velocity control.
        AttributeInstance speedAttr = mount.getAttribute(Attribute.MOVEMENT_SPEED);
        if (Objects.nonNull(speedAttr)) {
            originalSpeeds.put(mount.getUniqueId(), speedAttr.getBaseValue());
            speedAttr.setBaseValue(0.0);
        }

        // Flying mounts also have a FLYING_SPEED attribute that must be suppressed.
        if (mount instanceof HappyGhast bison) {
            FlyingBisonUtils.startRide(bison, player);
            AttributeInstance flyAttr = mount.getAttribute(Attribute.FLYING_SPEED);
            if (Objects.nonNull(flyAttr)) {
                originalFlyingSpeeds.put(mount.getUniqueId(), flyAttr.getBaseValue());
                flyAttr.setBaseValue(0.0);
            }
        }
    }

    /**
     * Stops movement-loop control of a mount and saves its current HP when its rider dismounts.
     */
    private void releaseMountControl(UUID id) {
        AranarthMount activeMount = activeMounts.remove(id);
        if (Objects.nonNull(activeMount)) {
            // The next mount would run off by itself if this one died while its rider held a key
            playerInputs.remove(activeMount.getOwnerUUID());
        }
        mountPrevLocations.remove(id);
        SpecialAction action = activeSpecialActions.remove(id);
        if (Objects.nonNull(action)) {
            action.cleanup(id);
        }

        Entity e = Bukkit.getEntity(id);
        if (e instanceof LivingEntity living && !living.isDead()) {
            // Only restore if we actually saved a value
            if (originalSpeeds.containsKey(id)) {
                AttributeInstance speedAttr = living.getAttribute(Attribute.MOVEMENT_SPEED);
                if (Objects.nonNull(speedAttr)) {
                    speedAttr.setBaseValue(originalSpeeds.remove(id));
                } else {
                    originalSpeeds.remove(id);
                }
            }

            // Restore flying speed for any flying mount (HappyGhast, Fang, etc.)
            if (originalFlyingSpeeds.containsKey(id)) {
                AttributeInstance flyAttr = living.getAttribute(Attribute.FLYING_SPEED);
                if (Objects.nonNull(flyAttr)) {
                    flyAttr.setBaseValue(originalFlyingSpeeds.remove(id));
                } else {
                    originalFlyingSpeeds.remove(id);
                }
            }

            // Zero ALL residual velocity from the movement loop
            living.setVelocity(new Vector(0, 0, 0));

            String mountElement = living.getPersistentDataContainer()
                    .get(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING);
            if (Objects.nonNull(mountElement)) {
                String ownerStr = living.getPersistentDataContainer()
                        .get(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING);
                if (Objects.nonNull(ownerStr)) {
                    try {
                        UUID ownerUUID = UUID.fromString(ownerStr);
                        Mount mountData = MountUtils.get(ownerUUID, mountElement);
                        if (Objects.nonNull(mountData)) {
                            mountData.setCurrentHealth(living.getHealth());
                        }
                        wanderingMounts.put(id, ownerUUID);
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
        }
    }

    private void cleanupMount(UUID id) {
        releaseMountControl(id);
        wanderingMounts.remove(id);
        MountUtils.unregisterActive(id);
    }

    public void cleanupMountPublic(UUID id) {
        cleanupMount(id);
    }

    /**
     * Registers Roku's dragon, Fang, in the movement loop so it receives look-direction flight.
     */
    public void registerFang(EnderDragon dragon, Player rider, double initialSpeed) {
        UUID id = dragon.getUniqueId();
        activeMounts.put(id, new AranarthMount(rider.getUniqueId(), initialSpeed, null, null));

        // Zero movement attributes to limit how far the AI can drift Fang
        AttributeInstance speedAttr = dragon.getAttribute(Attribute.MOVEMENT_SPEED);
        if (Objects.nonNull(speedAttr)) {
            originalSpeeds.put(id, speedAttr.getBaseValue());
            speedAttr.setBaseValue(0.0);
        }
        AttributeInstance flyAttr = dragon.getAttribute(Attribute.FLYING_SPEED);
        if (Objects.nonNull(flyAttr)) {
            originalFlyingSpeeds.put(id, flyAttr.getBaseValue());
            flyAttr.setBaseValue(0.0);
        }

        // Disable gravity while riding
        dragon.setGravity(false);
    }

    /**
     * Updates Fang's flight speed in the movement loop.
     * Called every tick by PastLives to apply the speed ramp and direction-change throttle.
     */
    public void updateFangSpeed(UUID dragonId, double speed) {
        AranarthMount aMount = activeMounts.get(dragonId);
        if (Objects.nonNull(aMount)) {
            aMount.setSpeed(speed);
        }
    }

    /**
     * Returns how many half-hearts the given food item heals the element's mount.
     */
    private Double getFoodHealAmount(String element, Material item) {
        Double base = BASE_MOUNT_FOODS.get(item);
        if (Objects.nonNull(base)) {
            return base;
        }

        return switch (element) {
            case "FIRE" -> RAVAGER_EXTRA_FOODS.get(item);
            case "EARTH" -> SNIFFER_EXTRA_FOODS.get(item);
            case "WATER" -> POLAR_BEAR_EXTRA_FOODS.get(item);
            case "AIR" -> GHAST_EXTRA_FOODS.get(item);
            default -> null;
        };
    }

    /**
     * Heals a mount and increases their Health skill XP.
     */
    private void feedMount(LivingEntity mount, Player player, ItemStack food, double baseHeal) {
        AttributeInstance maxHpAttr = mount.getAttribute(Attribute.MAX_HEALTH);
        double maxHp = Objects.nonNull(maxHpAttr) ? maxHpAttr.getValue() : mount.getHealth();
        double currentHp = mount.getHealth();

        double actualHeal = Math.min(baseHeal, maxHp - currentHp);

        if (actualHeal <= 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mount.already_full_health")));
            return;
        }
        mount.setHealth(currentHp + actualHeal);

        // Award health XP proportional to HP actually recovered
        MountUtils.addHealthXp(mount.getUniqueId(), actualHeal);

        // Consume one item
        food.setAmount(food.getAmount() - 1);

        // Feedback
        mount.getWorld().spawnParticle(Particle.HEART,
                mount.getLocation().add(0, mount.getHeight() + 0.3, 0),
                3, 0.4, 0.3, 0.4, 0);
        player.playSound(mount.getLocation(), Sound.ENTITY_HORSE_EAT, 1.0f, 1.0f);
    }

    /**
     * Spawns and mounts the player's elemental mount.
     *
     * @param player The player summoning their mount.
     * @param element The player/mount's element name as a string.
     * @param mountData The mount's current level/XP data.
     */
    public void summonMount(Player player, String element, Mount mountData) {
        Class<? extends LivingEntity> entityClass = MountUtils.getEntityClassForElement(element);
        if (Objects.isNull(entityClass)) {
            return;
        }

        MountTypeConfig config = getConfig(entityClass);
        if (Objects.isNull(config)) {
            return;
        }

        // Calculate stats from skill levels
        double maxHealth = Mount.statForLevel(config.minHealth(), config.maxHealth(),
                mountData.getHealthLevel());
        double speed = Mount.statForLevel(config.minSpeed(), config.maxSpeed(),
                mountData.getSpeedLevel());
        double thirdAttr = config.hasThirdAttr()
                ? Mount.statForLevel(config.minThirdAttr(), config.maxThirdAttr(),
                mountData.getThirdLevel())
                : 0;

        // Restore last saved health
        double spawnHealth = mountData.getCurrentHealth() > 0
                ? Math.min(mountData.getCurrentHealth(), maxHealth) : maxHealth;

        UUID playerUUID = player.getUniqueId();

        LivingEntity mount = player.getWorld().spawn(
                player.getLocation(), entityClass, entity -> {
                    // If the server restarts while the pet is out, the entity simply disappears
                    entity.setPersistent(false);

                    AttributeInstance maxHpAttr = entity.getAttribute(Attribute.MAX_HEALTH);
                    if (Objects.nonNull(maxHpAttr)) {
                        maxHpAttr.setBaseValue(maxHealth);
                    }
                    entity.setHealth(spawnHealth);

                    if (entity instanceof PolarBear || entity instanceof Sniffer) {
                        entity.getAttribute(Attribute.SCALE).setBaseValue(entity instanceof Sniffer ? BadgerMoleBody.SCALE : PolarBearDogBody.SCALE);
                        // Walks up blocks without slowing down
                        entity.getAttribute(Attribute.STEP_HEIGHT).setBaseValue(CustomMobUtils.STEP_HEIGHT);
                    }

                    PersistentDataContainer pdc = entity.getPersistentDataContainer();
                    pdc.set(CustomKeys.MOUNT_SPEED, PersistentDataType.DOUBLE, speed);
                    pdc.set(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING, playerUUID.toString());
                    pdc.set(CustomKeys.MOUNT_ELEMENT, PersistentDataType.STRING, element);
                    if (config.hasThirdAttr()) {
                        pdc.set(CustomKeys.MOUNT_THIRD_ATTR, PersistentDataType.DOUBLE, thirdAttr);
                    }
                });

        // Give the Flying Bison its own body and saved harness color (defaults to brown), and mute its Happy Ghast sounds
        if (mount instanceof HappyGhast happyGhast) {
            happyGhast.setSilent(true);
            Material harnessMaterial = getHarnessMaterialFromColorName(mountData.getHarnessColor());
            happyGhast.getEquipment().setItem(EquipmentSlot.BODY, createHarness(harnessMaterial));
            CreatureBodyUtils.attach(new FlyingBisonBody(happyGhast));
        } else if (mount instanceof PolarBear) {
            CreatureBodyUtils.attach(new PolarBearDogBody(mount));
        } else if (mount instanceof Sniffer) {
            CreatureBodyUtils.attach(new BadgerMoleBody(mount));
        }

        mountEntity(mount, player, config);

        // Apply the player's display name (nickname or species name) as the entity nametag
        String displayName = MountUtils.getDisplayName(playerUUID, element);
        mount.setCustomName(displayName);
        mount.setCustomNameVisible(true);

        player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "mount.summoned", "mount", MountUtils.getElementColor(element) + displayName)));
    }

    /**
     * Updates a mount's stats when they are already out in the world.
     *
     * @param mountEntityUUID UUID of the active mount entity.
     */
    public void updateMountStats(UUID mountEntityUUID) {
        AranarthMount aMount = activeMounts.get(mountEntityUUID);
        if (Objects.isNull(aMount)) {
            return;
        }

        Entity entity = Bukkit.getEntity(mountEntityUUID);
        if (!(entity instanceof LivingEntity mount)) {
            return;
        }

        String[] info = MountUtils.getActiveMountInfo(mountEntityUUID);
        if (Objects.isNull(info)) {
            return;
        }

        UUID ownerUUID;
        try {
            ownerUUID = UUID.fromString(info[0]);
        } catch (IllegalArgumentException e) {
            return;
        }

        Mount mountData = MountUtils.get(ownerUUID, info[1]);
        if (Objects.isNull(mountData)) {
            return;
        }

        MountTypeConfig config = getConfig(mount.getClass());
        if (Objects.isNull(config)) {
            return;
        }

        double newMaxHealth = Mount.statForLevel(config.minHealth(), config.maxHealth(),
                mountData.getHealthLevel());
        double newSpeed = Mount.statForLevel(config.minSpeed(), config.maxSpeed(),
                mountData.getSpeedLevel());
        double newThirdAttr = config.hasThirdAttr()
                ? Mount.statForLevel(config.minThirdAttr(), config.maxThirdAttr(),
                mountData.getThirdLevel())
                : 0;

        // Health ability
        AttributeInstance maxHpAttr = mount.getAttribute(Attribute.MAX_HEALTH);
        if (Objects.nonNull(maxHpAttr)) {
            maxHpAttr.setBaseValue(newMaxHealth);
            if (mount.getHealth() > newMaxHealth) {
                mount.setHealth(newMaxHealth);
            }
        }

        // Speed ability
        PersistentDataContainer pdc = mount.getPersistentDataContainer();
        pdc.set(CustomKeys.MOUNT_SPEED, PersistentDataType.DOUBLE, newSpeed);
        if (config.hasThirdAttr()) {
            pdc.set(CustomKeys.MOUNT_THIRD_ATTR, PersistentDataType.DOUBLE, newThirdAttr);
        }

        // Extra ability
        aMount.setSpeed(newSpeed);
        if (config.hasThirdAttr()) {
            aMount.setThirdAttribute(newThirdAttr);
        }
    }

    private MountTypeConfig getConfig(Class<? extends LivingEntity> entityClass) {
        for (Map.Entry<Class<? extends LivingEntity>, MountTypeConfig> entry : MOUNT_CONFIGS.entrySet()) {
            if (entry.getKey().isAssignableFrom(entityClass)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private void randomizeStats(LivingEntity mount, MountTypeConfig config) {
        double health = config.minHealth()
                + random.nextInt((int) (config.maxHealth() - config.minHealth() + 1));
        AttributeInstance maxHp = mount.getAttribute(Attribute.MAX_HEALTH);
        if (Objects.nonNull(maxHp)) {
            maxHp.setBaseValue(health);
            mount.setHealth(health);
        }

        double speed = config.minSpeed() + random.nextDouble() * (config.maxSpeed() - config.minSpeed());
        mount.getPersistentDataContainer().set(CustomKeys.MOUNT_SPEED, PersistentDataType.DOUBLE, speed);

        if (config.hasThirdAttr()) {
            double thirdAttr = config.minThirdAttr()
                    + random.nextDouble() * (config.maxThirdAttr() - config.minThirdAttr());
            mount.getPersistentDataContainer().set(CustomKeys.MOUNT_THIRD_ATTR, PersistentDataType.DOUBLE, thirdAttr);
        }
    }

    private double readSpeed(LivingEntity mount) {
        PersistentDataContainer pdc = mount.getPersistentDataContainer();
        if (pdc.has(CustomKeys.MOUNT_SPEED, PersistentDataType.DOUBLE)) {
            return pdc.get(CustomKeys.MOUNT_SPEED, PersistentDataType.DOUBLE);
        }
        return 0.70;
    }

    private double readThirdAttr(LivingEntity mount, MountTypeConfig config) {
        PersistentDataContainer pdc = mount.getPersistentDataContainer();
        if (pdc.has(CustomKeys.MOUNT_THIRD_ATTR, PersistentDataType.DOUBLE)) {
            return pdc.get(CustomKeys.MOUNT_THIRD_ATTR, PersistentDataType.DOUBLE);
        }
        // Fallback to midpoint of the configured range
        return (config.minThirdAttr() + config.maxThirdAttr()) / 2.0;
    }

    /**
     * Returns the harness {@link Material} corresponding to the given dye material,
     * or {@code null} if the material is not a dye or has no matching harness.
     */
    private Material getHarnessMaterialFromDye(Material dye) {
        String name = dye.name();
        if (!name.endsWith("_DYE")) {
            return null;
        }
        try {
            return Material.valueOf(name.substring(0, name.length() - 4) + "_HARNESS");
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Returns the harness Material for a stored color.
     */
    private Material getHarnessMaterialFromColorName(String colorName) {
        try {
            return Material.valueOf(colorName + "_HARNESS");
        } catch (IllegalArgumentException e) {
            return Material.BROWN_HARNESS;
        }
    }

    /**
     * Creates a harness that lets the rider steer the Flying Bison but is not drawn, as the bison's body has its own
     * saddle in the same color.
     */
    private ItemStack createHarness(Material harnessMaterial) {
        ItemStack harness = new ItemStack(harnessMaterial);
        harness.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.BODY).canBeSheared(false));
        return harness;
    }

    private UUID readOwner(LivingEntity mount) {
        PersistentDataContainer pdc = mount.getPersistentDataContainer();
        if (pdc.has(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING)) {
            try {
                return UUID.fromString(pdc.get(CustomKeys.MOUNT_OWNER, PersistentDataType.STRING));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }
}
