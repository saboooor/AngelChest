package de.jeff_media.angelchest;

import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.HashMap;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.*;

/** Small in-memory inventories, with Bukkit's copy-on-read contents array. */
public final class ChestFixture {
    private ChestFixture() {}

    public static AngelChest chest() {
        AngelChest chest = mock(AngelChest.class, CALLS_REAL_METHODS);
        chest.armorInv = new ItemStack[4];
        chest.storageInv = new ItemStack[36];
        chest.extraInv = new ItemStack[1];
        chest.overflowInv = inventory(54);
        return chest;
    }

    public static Inventory inventory(int size) {
        Inventory inventory = mock(Inventory.class);
        ItemStack[] slots = new ItemStack[size];
        when(inventory.getSize()).thenReturn(size);
        when(inventory.getContents()).thenAnswer(call -> slots.clone());
        when(inventory.iterator()).thenAnswer(call -> Arrays.asList(slots).listIterator());
        when(inventory.getItem(anyInt())).thenAnswer(call -> slots[call.<Integer>getArgument(0)]);
        when(inventory.addItem(any(ItemStack[].class))).thenAnswer(call -> {
            ItemStack[] incoming = (ItemStack[]) call.getRawArguments()[0];
            HashMap<Integer, ItemStack> rejected = new HashMap<>();
            for (int i = 0; i < incoming.length; i++) {
                int slot = Arrays.asList(slots).indexOf(null);
                if (slot == -1) rejected.put(i, incoming[i]);
                else slots[slot] = incoming[i];
            }
            return rejected;
        });
        doAnswer(call -> {
            slots[call.<Integer>getArgument(0)] = call.getArgument(1);
            return null;
        }).when(inventory).setItem(anyInt(), nullable(ItemStack.class));
        doAnswer(call -> {
            Arrays.fill(slots, null);
            return null;
        }).when(inventory).clear();
        return inventory;
    }

    public static ItemStack item(Material material, int amount) {
        return new ItemStack() {
            private int count = amount;
            @Override public int getAmount() { return count; }
            @Override public void setAmount(int value) { count = value; }
            @Override public Material getType() { return material; }
            @Override public boolean isSimilar(ItemStack other) { return other != null && material == other.getType(); }
            @Override public String toString() { return count + "x" + material; }
        };
    }
}
