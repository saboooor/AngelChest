package de.jeff_media.angelchest.utils;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.Logger;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.HashMap;

import static de.jeff_media.angelchest.ChestFixture.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class FastLootRecoveryTest {
    private final AngelChest chest = chest();
    private final PlayerInventory player = mock(PlayerInventory.class);
    private final AngelChestMain main = mock(AngelChestMain.class);
    private int room;
    private int received;

    @Before
    public void setUp() {
        main.logger = mock(Logger.class);
        when(main.getConfig()).thenReturn(new YamlConfiguration());
        when(player.getArmorContents()).thenReturn(full(4));
        when(player.getStorageContents()).thenReturn(full(36));
        when(player.getExtraContents()).thenReturn(full(1));
        when(player.addItem(any(ItemStack[].class))).thenAnswer(call -> {
            ItemStack[] stacks = (ItemStack[]) call.getRawArguments()[0];
            HashMap<Integer, ItemStack> rejected = new HashMap<>();
            for (int i = 0; i < stacks.length; i++) {
                ItemStack stack = stacks[i];
                int accepted = Math.min(room, stack.getAmount());
                room -= accepted;
                received += accepted;
                // Bukkit permits addItem to mutate the stack passed in.
                stack.setAmount(stack.getAmount() - accepted);
                if (stack.getAmount() > 0) rejected.put(i, stack);
            }
            return rejected;
        });
    }

    private static ItemStack[] full(int size) {
        ItemStack[] items = new ItemStack[size];
        Arrays.setAll(items, i -> item(Material.SHIELD, 1));
        return items;
    }

    private boolean loot() {
        return AngelChestUtils.tryToMergeInventories(main, chest, player);
    }

    @Test
    public void fullInventoryCanRetryAllFortyOneSlots() {
        chest.storageInv = full(36);
        chest.armorInv = full(4);
        chest.extraInv = full(1);
        assertFalse(loot());
        assertEquals(41, chest.getNumberOfItems());
        room = 41;
        assertTrue(loot());
        assertTrue(chest.isEmpty());
        assertEquals(41, received);
    }

    @Test
    public void savedOverflowCanBeRecoveredInParts() {
        chest.overflowInv.setItem(51, item(Material.DIAMOND, 12));
        room = 5;
        assertFalse(loot());
        assertEquals(5, received);
        assertEquals(7, chest.overflowInv.getItem(51).getAmount());
        ArgumentCaptor<ItemStack> taken = ArgumentCaptor.forClass(ItemStack.class);
        verify(main.logger).logItemTaken(isNull(), taken.capture(), isNull());
        assertEquals(5, taken.getValue().getAmount());
        room = 10;
        assertTrue(loot());
        assertEquals(12, received);
        assertTrue(chest.isEmpty());
    }

    @Test
    public void firstAttemptRestoresOriginalSlotsBeforeUsingGeneralStorage() {
        chest.storageInv[2] = item(Material.DIAMOND, 4);
        chest.storageInv[30] = item(Material.IRON_INGOT, 8);
        ItemStack[] current = full(36);
        current[30] = null;
        when(player.getStorageContents()).thenReturn(current);
        when(player.addItem(any(ItemStack[].class))).thenAnswer(call -> {
            assertEquals(Material.IRON_INGOT, current[30].getType());
            return new HashMap<>();
        });
        assertTrue(loot());
        verify(player).setStorageContents(current);
        assertTrue(chest.isEmpty());
    }

    @Test
    public void rejectedSectionUpdateLeavesSourceIntact() {
        chest.extraInv[0] = item(Material.SHIELD, 1);
        when(player.getExtraContents()).thenReturn(new ItemStack[1]);
        doThrow(new IllegalArgumentException("incompatible inventory")).when(player).setExtraContents(any());
        assertThrows(IllegalArgumentException.class, this::loot);
        assertEquals(Material.SHIELD, chest.extraInv[0].getType());
    }

    @Test
    public void loggingFailureCannotLeaveAlreadyEquippedItemsInTheChest() {
        chest.armorInv[0] = item(Material.DIAMOND_BOOTS, 1);
        chest.armorInv[3] = item(Material.DIAMOND_HELMET, 1);
        ItemStack[] worn = new ItemStack[4];
        when(player.getArmorContents()).thenReturn(worn);
        doThrow(new IllegalStateException("log unavailable")).when(main.logger).logItemTaken(isNull(), any(), isNull());
        assertThrows(IllegalStateException.class, this::loot);
        assertEquals(Material.DIAMOND_HELMET, worn[3].getType());
        assertTrue(chest.isEmpty());
    }

    @Test
    public void failedAttemptRetainsEquipmentSlotsAndEveryOverflowStack() {
        chest.storageInv = full(36);
        chest.armorInv[2] = item(Material.DIAMOND_CHESTPLATE, 1);
        chest.extraInv = full(3);
        for (int i = 0; i < 54; i++) chest.overflowInv.setItem(i, item(Material.APPLE, 1));
        assertFalse(loot());
        assertEquals(94, chest.getNumberOfItems());
        assertEquals(Material.DIAMOND_CHESTPLATE, chest.armorInv[2].getType());
        room = 94;
        assertTrue(loot());
        assertEquals(94, received);
    }
}
