package de.jeff_media.angelchest.utils;

import org.bukkit.inventory.ItemStack;

import java.util.Collection;
import java.util.function.Consumer;

final class InventoryMergeUtils {

    private InventoryMergeUtils() {}

    static void merge(ItemStack[] source, ItemStack[] destination, boolean equip,
                      Collection<ItemStack> overflow, Consumer<ItemStack> taken) {
        for (int i = 0; i < source.length; i++) {
            final ItemStack item = source[i];
            if (Utils.isEmpty(item)) continue;
            if (equip && i < destination.length && Utils.isEmpty(destination[i])) {
                destination[i] = item;
                taken.accept(item);
            } else {
                overflow.add(item);
            }
            source[i] = null;
        }
    }
}
