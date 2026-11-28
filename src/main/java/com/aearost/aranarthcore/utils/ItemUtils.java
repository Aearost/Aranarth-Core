package com.aearost.aranarthcore.utils;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;
import org.yaml.snakeyaml.external.biz.base64Coder.Base64Coder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.util.Objects;

/**
 * Provides a large variety of utility methods for everything related to items and inventory.
 */
public class ItemUtils {

    /**
     * Handles giving the target an item.
     *
     * @param itemToAdd The item to be added.
     * @param target The player that the item will be given to.
     * @param sender The one who executed the command.
     */
    public static void giveItem(ItemStack itemToAdd, Player target, CommandSender sender) {
        if (Objects.nonNull(target)) {
            ItemStack copyForHasSpace = itemToAdd.clone();
            int remainder = ItemUtils.addToInventory(target, copyForHasSpace);
            sendMessages(itemToAdd, target, sender, remainder);
        } else {
            sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "player.not_found", "name", "?")));
        }
    }

    /**
     * Sends the respective messages to the respective user based on the remainingAmount.
     *
     * @param itemToGive The item to be added.
     * @param target The player that the item will be given to.
     * @param sender The one who executed the command.
     * @param remainingAmount The remaining amount of addToInventory().
     */
    public static void sendMessages(ItemStack itemToGive, Player target, CommandSender sender, int remainingAmount) {
        if (Objects.nonNull(itemToGive.getItemMeta())) {
            String itemName = itemToGive.getItemMeta().getDisplayName();

            // If the sender gave themselves the item
            if (sender instanceof Player senderAsPlayer) {
                // If the sender is also the target
                if (senderAsPlayer.getName().equals(target.getName())) {
                    // If the whole ItemStack was added
                    if (remainingAmount == 0) {
                        target.sendMessage(ChatUtils
                                .chatMessage(Lang.getFor(target, "item.given_you", "amount", itemToGive.getAmount(), "item", itemName)));
                    } else if (remainingAmount > 0) {
                        // If some but not all was added, and being the quantity that was added
                        int amountGiven = itemToGive.getAmount() - remainingAmount;
                        target.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(target, "item.given_you", "amount", amountGiven, "item", itemName)));
                        target.sendMessage(
                                ChatUtils.chatMessage(Lang.getFor(target, "item.thrown_away", "amount", remainingAmount, "item", itemName)));
                    } else {
                        // If none of the ItemStack was added
                        target.sendMessage(ChatUtils.chatMessage(Lang.getFor(target, "item.no_space")));
                    }
                }
            }

            // If someone else (including console) gave them the item
            if (remainingAmount == 0) {
                target.sendMessage(ChatUtils
                        .chatMessage(Lang.getFor(target, "item.given_you", "amount", itemToGive.getAmount(), "item", itemName)));
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "item.given_other", "player", target.getName(),
                        "amount", itemToGive.getAmount(), "item", itemName)));
            } else if (remainingAmount > 0) {
                int amountGiven = itemToGive.getAmount() - remainingAmount;
                target.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(target, "item.given_you", "amount", amountGiven, "item", itemName)));
                sender.sendMessage(ChatUtils.chatMessage(
                        Lang.getFor(sender, "item.given_other", "player", target.getName(), "amount", amountGiven, "item", itemName)));
                sender.sendMessage(ChatUtils.chatMessage(Lang.getFor(sender, "item.thrown_away", "amount", remainingAmount, "item", itemName)));
            } else {
                sender.sendMessage(
                        ChatUtils.chatMessage(Lang.getFor(sender, "item.no_space_other", "player", target.getName())));
            }
        }
    }

    /**
     * Adds the ItemStack to the player's inventory.
     * Returns 0 if the entire ItemStack was added.
     * Returns -1 if none of the ItemStack was added.
     * If some but not all was added, and being the quantity that was added.
     *
     * @param player The player to have the item added.
     * @param itemToAdd The item to be added.
     * @return A value confirming whether all, some, or none of the inventory was added.
     */
    public static int addToInventory(Player player, ItemStack itemToAdd) {
        int amount = itemToAdd.getAmount();

        // Prioritizes filling up non-full stacks of the item in the player's inventory
        ItemStack[] inventory = player.getInventory().getStorageContents();
        for (ItemStack is : inventory) {
            if (Objects.nonNull(is)) {
                if (amount == 0) {
                    return 0;
                }
                // Fill up an existing stack of the same item until it's full
                if (is.isSimilar(itemToAdd)) {
                    while (amount > 0) {
                        if (is.getAmount() < is.getMaxStackSize()) {
                            is.setAmount(is.getAmount() + 1);
                            amount--;
                        } else {
                            break;
                        }
                    }
                }
            }
        }

        // Prioritizes filling up empty inventory slots
        ItemStack is = itemToAdd.clone();
        while (amount > 0) {
            // When there is inventory space
            if (player.getInventory().firstEmpty() != -1) {
                is = itemToAdd.clone();
                if (amount > 64) {
                    is.setAmount(64);
                    player.getInventory().addItem(is);
                    amount = amount - 64;
                } else {
                    is.setAmount(amount);
                    player.getInventory().addItem(is);
                    return 0;
                }
            } else if (amount < itemToAdd.getAmount()) {
                // Some was placed in the inventory, but not all
                return amount;
            } else {
                // No space in the inventory
                return -1;
            }
        }
        return 0;
    }

    /**
     * Converts the player inventory to a String array of Base64 strings. First string is the content and second string is the armor.
     *
     * @param playerInventory to turn into an array of strings.
     * @return Array of strings: [ main content, armor content ].
     * @throws IllegalStateException Thrown exception when converting to base64.
     * Based on graywolf336's gist: <a href="https://gist.github.com/graywolf336/8153678">graywolf336 GitHub</a>
     */
    public static String[] playerInventoryToBase64(PlayerInventory playerInventory) throws IllegalStateException {
        //get the main content part, this doesn't return the armor
        String content = toBase64(playerInventory);
        String armor = itemStackArrayToBase64(playerInventory.getArmorContents());

        return new String[]{content, armor};
    }

    /**
     * A method to serialize an {@link ItemStack} array to Base64 String.
     * <p/>
     * <p>
     * Based off of {@link #toBase64(Inventory)}.
     *
     * @param items to turn into a Base64 String.
     * @return Base64 string of the items.
     * @throws IllegalStateException Thrown exception when converting to base64.
     * Based on graywolf336's gist: <a href="https://gist.github.com/graywolf336/8153678">graywolf336 GitHub</a>
     */
    public static String itemStackArrayToBase64(ItemStack[] items) throws IllegalStateException {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream);

            // Write the size of the inventory
            dataOutput.writeInt(items.length);

            // Save every element in the list
            for (ItemStack item : items) {
                dataOutput.writeObject(item);
            }

            // Serialize that array
            dataOutput.close();

            String encodedInventory = Base64Coder.encodeLines(outputStream.toByteArray());
            String noNewlineT = encodedInventory.replaceAll("\t", "dEfG1hIjK2LmN3o");
            String noNewlineN = noNewlineT.replaceAll("\n", "9bYnTpRqWs1x2zC");
            return noNewlineN.replaceAll("\r", "8hUjIkLo7pYt6rS");
        } catch (Exception e) {
            throw new IllegalStateException("Unable to save item stacks.", e);
        }
    }

    /**
     * A method to serialize an inventory to Base64 string.
     * <p/>
     * Special thanks to Comphenix in the Bukkit forums or also known
     * as aadnk on GitHub.
     * <a href="https://gist.github.com/aadnk/8138186">Original Source</a>
     *
     * @param inventory to serialize.
     * @return Base64 string of the provided inventory.
     * @throws IllegalStateException Thrown exception when converting to base64.
     * Based on graywolf336's gist: <a href="https://gist.github.com/graywolf336/8153678">graywolf336 GitHub</a>
     */
    public static String toBase64(Inventory inventory) throws IllegalStateException {
        try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            BukkitObjectOutputStream dataOutput = new BukkitObjectOutputStream(outputStream);

            // Write the size of the inventory
            dataOutput.writeInt(inventory.getSize());

            // Save every element in the list
            for (int i = 0; i < inventory.getSize(); i++) {
                dataOutput.writeObject(inventory.getItem(i));
            }

            // Serialize that array
            dataOutput.close();
            String encodedInventory = Base64Coder.encodeLines(outputStream.toByteArray());
            String noNewlineT = encodedInventory.replaceAll("\t", "dEfG1hIjK2LmN3o");
            String noNewlineN = noNewlineT.replaceAll("\n", "9bYnTpRqWs1x2zC");
            return noNewlineN.replaceAll("\r", "8hUjIkLo7pYt6rS");
        } catch (Exception e) {
            throw new IllegalStateException("Unable to save item stacks.", e);
        }
    }

    /**
     * Only the classes that serialized items are made of may be read, so stored or received item data can
     * never load other classes.
     */
    private static final ObjectInputFilter ITEM_DATA_FILTER = ObjectInputFilter.Config.createFilter(
            "maxdepth=64;maxrefs=1000000;maxbytes=67108864;maxarray=100000;"
                    + "java.lang.*;java.util.*;java.math.*;org.bukkit.**;com.google.common.collect.*;!*");

    /**
     * The most items a serialized inventory or list may contain.
     */
    private static final int MAX_ITEM_COUNT = 10_000;

    /**
     * Reads the number of serialized items, refusing counts that could not come from a real inventory.
     */
    private static int readItemCount(BukkitObjectInputStream dataInput) throws IOException {
        int count = dataInput.readInt();
        if (count < 0 || count > MAX_ITEM_COUNT) {
            throw new IOException("Invalid serialized item count: " + count);
        }
        return count;
    }

    /**
     * A method to get an {@link Inventory} from an encoded, Base64, string.
     * <p/>
     * <p>
     * Special thanks to Comphenix in the Bukkit forums or also known
     * as aadnk on GitHub.
     * <a href="https://gist.github.com/aadnk/8138186">Original Source</a>
     *
     * @param data Base64 string of data containing an inventory.
     * @return Inventory created from the Base64 string.
     * @throws IOException Thrown exception when converting from base64.
     * Based on graywolf336's gist: <a href="https://gist.github.com/graywolf336/8153678">graywolf336 GitHub</a>
     */
    public static Inventory fromBase64(String data) throws IOException {
        String noNewlineT = data.replaceAll("dEfG1hIjK2LmN3o", "\t");
        String noNewlineN = noNewlineT.replaceAll("9bYnTpRqWs1x2zC", "\n");
        String noNewlines = noNewlineN.replaceAll("8hUjIkLo7pYt6rS", "\r");

        try {
            ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64Coder.decodeLines(noNewlines));
            BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream);
            dataInput.setObjectInputFilter(ITEM_DATA_FILTER);
            Inventory inventory = Bukkit.getServer().createInventory(null, readItemCount(dataInput));

            // Read the serialized inventory
            for (int i = 0; i < inventory.getSize(); i++) {
                inventory.setItem(i, (ItemStack) dataInput.readObject());
            }

            dataInput.close();
            return inventory;
        } catch (ClassNotFoundException e) {
            throw new IOException("Unable to decode class type.", e);
        }
    }

    /**
     * Gets an array of ItemStacks from Base64 string.
     * <p/>
     * <p>
     * Base off of {@link #fromBase64(String)}.
     *
     * @param data Base64 string to convert to ItemStack array.
     * @return ItemStack array created from the Base64 string.
     * @throws IOException Thrown exception when converting from base64.
     */
    public static ItemStack[] itemStackArrayFromBase64(String data) throws IOException {
        String noNewlineT = data.replaceAll("dEfG1hIjK2LmN3o", "\t");
        String noNewlineN = noNewlineT.replaceAll("9bYnTpRqWs1x2zC", "\n");
        String noNewlines = noNewlineN.replaceAll("8hUjIkLo7pYt6rS", "\r");

        try {
            ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64Coder.decodeLines(noNewlines));
            BukkitObjectInputStream dataInput = new BukkitObjectInputStream(inputStream);
            dataInput.setObjectInputFilter(ITEM_DATA_FILTER);
            ItemStack[] items = new ItemStack[readItemCount(dataInput)];

            // Read the serialized inventory
            for (int i = 0; i < items.length; i++) {
                items[i] = (ItemStack) dataInput.readObject();
            }

            dataInput.close();
            return items;
        } catch (ClassNotFoundException e) {
            throw new IOException("Unable to decode class type.", e);
        }
    }
}
