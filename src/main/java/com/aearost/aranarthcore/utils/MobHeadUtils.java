package com.aearost.aranarthcore.utils;

import com.aearost.aranarthcore.AranarthCore;
import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Loads and provides custom mob head ItemStacks for the Beheading essence, and sells them for players.
 */
public class MobHeadUtils {

    /** The version of the UUIDs made by {@link UUID#nameUUIDFromBytes(byte[])}. */
    private static final int TEXTURE_UUID_VERSION = 3;
    // [0] = display name, [1] = texture override, [2] = search-name override
    private static final Map<EntityType, String[]> headData = new EnumMap<>(EntityType.class);
    private static final Map<EntityType, Material> vanillaHeads = new EnumMap<>(EntityType.class);
    private static final Map<EntityType, Double> sellPrices = new EnumMap<>(EntityType.class);
    /** Skin path - mob type, filled in before {@link HeadsDatabaseManager#isLoaded()} turns true. */
    private static final Map<String, EntityType> skinTypes = new HashMap<>();

    static {
        vanillaHeads.put(EntityType.CREEPER, Material.CREEPER_HEAD);
        vanillaHeads.put(EntityType.ZOMBIE, Material.ZOMBIE_HEAD);
        vanillaHeads.put(EntityType.SKELETON, Material.SKELETON_SKULL);
        vanillaHeads.put(EntityType.WITHER_SKELETON, Material.WITHER_SKELETON_SKULL);
        vanillaHeads.put(EntityType.PIGLIN, Material.PIGLIN_HEAD);
        vanillaHeads.put(EntityType.ENDER_DRAGON, Material.DRAGON_HEAD);
    }

    /**
     * Loads mob head data and sell prices from mob_heads.yml.
     *
     * @param plugin The plugin.
     */
    public static void initialize(Plugin plugin) {
        headData.clear();
        sellPrices.clear();

        YamlConfiguration config = ConfigFileUtils.loadMerged(plugin, "mob_heads.yml", false);
        ConfigurationSection section = config.getConfigurationSection("mob-heads");
        if (Objects.isNull(section)) {
            AranarthCore.getInstance().getLogger().warning("mob_heads.yml is missing the 'mob-heads' section");
            return;
        }

        for (String key : section.getKeys(false)) {
            EntityType type;
            try {
                type = EntityType.valueOf(key);
            } catch (IllegalArgumentException e) {
                AranarthCore.getInstance().getLogger().warning(" Unknown entity type '" + key + "' in mob_heads.yml - skipping");
                continue;
            }

            String name = section.getString(key + ".name", "&f" + key + " Head");
            String texture = section.getString(key + ".texture", "");
            String searchName = section.getString(key + ".search-name", "");
            headData.put(type, new String[]{name, texture, searchName});
        }

        AranarthCore.getInstance().getLogger().info("Loaded " + headData.size()
                + " custom mob head entries (textures resolved from API) + "
                + vanillaHeads.size() + " vanilla head types");
        loadSellPrices(config);
    }

    private static void loadSellPrices(YamlConfiguration config) {
        ConfigurationSection section = config.getConfigurationSection("sell-prices");
        if (Objects.isNull(section)) {
            AranarthCore.getInstance().getLogger().warning("mob_heads.yml is missing the 'sell-prices' section");
            return;
        }

        for (String key : section.getKeys(false)) {
            try {
                sellPrices.put(EntityType.valueOf(key), section.getDouble(key));
            } catch (IllegalArgumentException e) {
                AranarthCore.getInstance().getLogger().warning("Unknown entity type '" + key + "' in the sell-prices of mob_heads.yml - skipping");
            }
        }
    }

    /**
     * Links the skin of every custom mob head to its mob, so that heads can be recognized no matter how they were
     * renamed. Called once the textures of the heads database are available.
     */
    public static void loadSkinTypes() {
        skinTypes.clear();
        for (EntityType type : headData.keySet()) {
            String texture = resolveTexture(type);
            if (Objects.isNull(texture) || texture.isEmpty()) {
                continue;
            }
            String skinPath = getSkinPath(createTextureProfile(texture));
            if (Objects.nonNull(skinPath)) {
                skinTypes.putIfAbsent(skinPath, type);
            }
        }
    }

    /**
     * Provides whether the texture is the one of a custom mob head.
     *
     * @param texture The base64 texture value.
     * @return True if a mob drops a head with this texture.
     */
    public static boolean isMobHeadTexture(String texture) {
        return skinTypes.containsKey(getSkinPath(createTextureProfile(texture)));
    }

    /**
     * Provides the path of a profile's skin on the texture server, which is the same for http and https textures.
     */
    private static String getSkinPath(PlayerProfile profile) {
        URL skin = profile.getTextures().getSkin();
        return Objects.isNull(skin) ? null : skin.getPath();
    }

    /**
     * Provides the mob that a head belongs to.
     *
     * @param item The item.
     * @return The type of mob, or null if the item is not a mob head.
     */
    public static EntityType getMobType(ItemStack item) {
        if (Objects.isNull(item) || item.isEmpty()) {
            return null;
        }
        for (Map.Entry<EntityType, Material> entry : vanillaHeads.entrySet()) {
            if (entry.getValue() == item.getType()) {
                return entry.getKey();
            }
        }
        if (item.getType() != Material.PLAYER_HEAD || !(item.getItemMeta() instanceof SkullMeta meta)) {
            return null;
        }

        PlayerProfile profile = meta.getPlayerProfile();
        return Objects.isNull(profile) || isPlayerProfile(profile) ? null : skinTypes.get(getSkinPath(profile));
    }

    /**
     * Provides whether the profile belongs to a real player. Equal skins share one texture, so a player who wears a mob
     * head's texture as their skin would otherwise have a head that sells as that mob's.
     */
    private static boolean isPlayerProfile(PlayerProfile profile) {
        if (Objects.nonNull(profile.getName()) && !profile.getName().isEmpty()) {
            return true;
        }
        UUID uuid = profile.getId();
        // Only older mob heads have a random UUID, current ones derive it from their texture
        return Objects.nonNull(uuid) && uuid.version() != TEXTURE_UUID_VERSION && Bukkit.getOfflinePlayer(uuid).hasPlayedBefore();
    }

    /**
     * Provides the name of a mob's head without colors.
     *
     * @param type The type of mob.
     * @return The name of the head.
     */
    public static String getHeadName(EntityType type) {
        if (vanillaHeads.containsKey(type)) {
            return ChatUtils.getFormattedItemName(vanillaHeads.get(type).name());
        }
        return ChatUtils.stripColorFormatting(ChatUtils.translateToColor(headData.get(type)[0]));
    }

    /**
     * Provides the price that a mob's head sells for.
     *
     * @param type The type of mob.
     * @return The price of one head, or 0 if it cannot be sold.
     */
    public static double getSellPrice(EntityType type) {
        return sellPrices.getOrDefault(type, 0.0);
    }

    private static EntityType getSellableType(ItemStack item) {
        EntityType type = getMobType(item);
        return Objects.nonNull(type) && getSellPrice(type) > 0 ? type : null;
    }

    /**
     * Counts the sellable mob heads in the player's inventory. Worn heads and the offhand are left out.
     *
     * @param player The player.
     * @return The amount of heads of each type of mob.
     */
    public static Map<EntityType, Integer> countSellableHeads(Player player) {
        Map<EntityType, Integer> heads = new EnumMap<>(EntityType.class);
        for (ItemStack item : player.getInventory().getStorageContents()) {
            EntityType type = getSellableType(item);
            if (Objects.nonNull(type)) {
                heads.merge(type, item.getAmount(), Integer::sum);
            }
        }
        return heads;
    }

    /**
     * Sells mob heads from the player's inventory and pays the player for them.
     *
     * @param player The player.
     * @param soldType The type of mob to sell the heads of, or null for every type.
     * @param limit The most heads to sell.
     * @return True if at least one head was sold.
     */
    public static boolean sellHeads(Player player, EntityType soldType, int limit) {
        ItemStack[] contents = player.getInventory().getStorageContents();
        int sold = 0;
        double total = 0;
        for (int slot = 0; slot < contents.length && sold < limit; slot++) {
            ItemStack item = contents[slot];
            EntityType type = getSellableType(item);
            if (Objects.isNull(type) || (Objects.nonNull(soldType) && type != soldType)) {
                continue;
            }

            int amount = Math.min(item.getAmount(), limit - sold);
            player.getInventory().setItem(slot, amount == item.getAmount() ? null : item.asQuantity(item.getAmount() - amount));
            sold += amount;
            total += amount * getSellPrice(type);
        }
        if (sold == 0) {
            player.sendMessage(ChatUtils.chatMessage(Lang.getFor(player, "inventory.not_enough")));
            return false;
        }

        BalanceUtils.adjustBalance(player.getUniqueId(), total);
        String price = NumberFormat.getCurrencyInstance().format(total);
        String message = Objects.isNull(soldType)
                ? Lang.getFor(player, "heads.sold_all", "amount", sold, "price", price)
                : Lang.getFor(player, "shop.sold", "amount", sold, "item", getHeadName(soldType), "price", price);
        player.sendMessage(ChatUtils.chatMessage(message));
        return true;
    }

    /**
     * Returns whether this entity type can drop a head (either vanilla or custom).
     */
    public static boolean hasHead(EntityType type) {
        return vanillaHeads.containsKey(type) || headData.containsKey(type);
    }

    /**
     * Creates a PLAYER_HEAD with an arbitrary texture and display name.
     */
    public static ItemStack createCustomHead(String texture, String displayName) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        meta.setPlayerProfile(createTextureProfile(texture));
        meta.setDisplayName(ChatUtils.translateToColor(displayName));
        skull.setItemMeta(meta);
        return skull;
    }

    /**
     * Creates a profile whose UUID is derived from the texture so that heads with the same texture stack.
     */
    public static PlayerProfile createTextureProfile(String texture) {
        UUID uuid = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
        PlayerProfile profile = Bukkit.createProfile(uuid, "");
        profile.setProperty(new ProfileProperty("textures", texture));
        return profile;
    }

    /**
     * Creates a player's head that stacks with every other head of that player.
     */
    public static ItemStack createPlayerHead(OfflinePlayer owner, String displayName) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();
        PlayerProfile ownerProfile = owner.getPlayerProfile();
        URL skin = ownerProfile.getTextures().getSkin();
        if (Objects.nonNull(skin)) {
            PlayerProfile profile = Bukkit.createProfile(owner.getUniqueId(), ownerProfile.getName());
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + skin + "\"}}}";
            String texture = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
            profile.setProperty(new ProfileProperty("textures", texture));
            meta.setPlayerProfile(profile);
        } else {
            meta.setOwningPlayer(owner);
        }
        meta.setDisplayName(ChatUtils.translateToColor(displayName));
        skull.setItemMeta(meta);
        return skull;
    }

    /**
     * Creates the head ItemStack for the given entity type, or null if unsupported.
     */
    public static ItemStack createHead(EntityType type) {
        // Vanilla head blocks
        if (vanillaHeads.containsKey(type)) {
            return new ItemStack(vanillaHeads.get(type));
        }

        String[] data = headData.get(type);
        if (Objects.isNull(data)) {
            return null;
        }

        String texture = resolveTexture(type);
        if (Objects.isNull(texture) || texture.isEmpty()) {
            return null;
        }

        return createCustomHead(texture, data[0]);
    }

    /**
     * Provides the texture of a custom mob head, looked up in the heads database if mob_heads.yml has none.
     */
    private static String resolveTexture(EntityType type) {
        String[] data = headData.get(type);
        if (!data[1].isEmpty()) {
            return data[1];
        }
        return HeadsDatabaseManager.getMobHeadTexture(data[2].isEmpty() ? toSearchName(type) : data[2]);
    }

    /**
     * Converts an EntityType to a title-case search name for the minecraft-heads.com API.
     * e.g. CAVE_SPIDER - "Cave Spider", SHEEP - "Sheep"
     */
    private static String toSearchName(EntityType type) {
        String[] parts = type.name().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase());
            }
        }
        return sb.toString();
    }
}
