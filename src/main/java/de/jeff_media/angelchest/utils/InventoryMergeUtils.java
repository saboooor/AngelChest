package de.jeff_media.angelchest.utils;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.BitSet;
import java.util.function.Consumer;

public final class InventoryMergeUtils {

    private InventoryMergeUtils() {}

    static void merge(ItemStack[] source, ItemStack[] destination, boolean equip,
                      Consumer<ItemStack[]> apply, Consumer<ItemStack> taken) {
        if (!equip) return;
        final BitSet moved = new BitSet();
        for (int i = 0; i < Math.min(source.length, destination.length); i++) {
            final ItemStack item = source[i];
            if (Utils.isEmpty(item) || !Utils.isEmpty(destination[i])) continue;
            destination[i] = item;
            moved.set(i);
        }
        if (moved.isEmpty()) return;
        // Commit this section before clearing any of its original slots.
        apply.accept(destination);
        moved.stream().forEach(slot -> source[slot] = null);
        moved.stream().forEach(slot -> taken.accept(destination[slot]));
    }

    static void storeRemaining(ItemStack[] source, Inventory destination, Consumer<ItemStack> taken) {
        for (int i = 0; i < source.length; i++) {
            if (Utils.isEmpty(source[i])) continue;
            final int slot = i;
            transfer(source[i], destination, remaining -> source[slot] = remaining, taken);
        }
    }

    /** Move a stack once, keeping rejected items in their original chest slot. */
    public static boolean transfer(ItemStack source, Inventory destination, Consumer<ItemStack> replace,
                                   Consumer<ItemStack> taken) {
        // Bukkit may mutate the argument of addItem, even for a partial transfer.
        final ItemStack rejected = destination.addItem(source.clone()).get(0);
        final int accepted = source.getAmount() - (Utils.isEmpty(rejected) ? 0 : rejected.getAmount());
        if (accepted <= 0) return false;
        replace.accept(accepted == source.getAmount() ? null : rejected);
        final ItemStack received = source.clone();
        received.setAmount(accepted);
        taken.accept(received);
        return true;
    }
}
