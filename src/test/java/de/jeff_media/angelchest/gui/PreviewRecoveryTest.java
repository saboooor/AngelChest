package de.jeff_media.angelchest.gui;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.Logger;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;

import static de.jeff_media.angelchest.ChestFixture.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PreviewRecoveryTest {
    private final AngelChest chest = chest();
    private final AngelChestMain main = mock(AngelChestMain.class);
    private final GUIHolder holder = mock(GUIHolder.class);
    private final Inventory preview = inventory(54);
    private final Player player = mock(Player.class);
    private final PlayerInventory destination = mock(PlayerInventory.class);
    private final InventoryClickEvent click = mock(InventoryClickEvent.class);
    private GUIListener listener;

    @Before
    public void setUp() {
        // Leave XP available so these tests exercise item transfers, not destruction.
        chest.experience = 1;
        main.angelChests = List.of(chest);
        main.logger = mock(Logger.class);
        main.guiManager = mock(GUIManager.class);
        try (MockedStatic<AngelChestMain> plugin = mockStatic(AngelChestMain.class)) {
            plugin.when(AngelChestMain::getInstance).thenReturn(main);
            listener = new GUIListener();
        }
        when(holder.getContext()).thenReturn(GUIContext.PREVIEW_MENU);
        when(holder.getAngelChest()).thenReturn(chest);
        when(preview.getHolder()).thenReturn(holder);
        when(player.getInventory()).thenReturn(destination);
        InventoryView view = mock(InventoryView.class);
        when(view.getTopInventory()).thenReturn(preview);
        when(click.getView()).thenReturn(view);
        when(click.getWhoClicked()).thenReturn(player);
        when(click.getClickedInventory()).thenReturn(preview);
        when(click.getSlot()).thenReturn(GUI.SLOT_PREVIEW_HOTBAR_START);
        when(click.getCurrentItem()).thenAnswer(call -> preview.getItem(click.getSlot()));
    }

    @Test
    public void staleViewCannotGiveAnItemAlreadyTakenByAnotherPlayer() {
        preview.setItem(45, item(Material.DIAMOND, 3));
        listener.onPreviewGUIClick(click);
        verifyNoInteractions(destination);
        assertNull(preview.getItem(45));
        verify(click).setCancelled(true);
    }

    @Test
    public void takingOneSlotDoesNotOverwriteOtherPlayersChanges() {
        chest.storageInv[0] = item(Material.DIAMOND, 3);
        chest.storageInv[1] = item(Material.APPLE, 2);
        preview.setItem(45, chest.storageInv[0]);
        preview.setItem(46, item(Material.APPLE, 20));
        listener.onPreviewGUIClick(click);
        verify(destination).addItem(any(ItemStack.class));
        assertNull(chest.storageInv[0]);
        assertEquals(2, chest.storageInv[1].getAmount());
        assertEquals(2, preview.getItem(46).getAmount());
    }

    @Test
    public void releasedStorageSlotExposesSavedOverflowWithoutMovingItOnRead() {
        chest.storageInv[0] = item(Material.DIAMOND, 3);
        chest.overflowInv.setItem(53, item(Material.IRON_INGOT, 12));
        preview.setItem(45, chest.storageInv[0]);
        listener.onPreviewGUIClick(click);
        assertNotNull(preview.getItem(45));
        assertEquals(Material.IRON_INGOT, preview.getItem(45).getType());
        assertEquals(12, chest.overflowInv.getItem(53).getAmount());
        HashMap<Integer, ItemStack> partial = new HashMap<>();
        partial.put(0, item(Material.IRON_INGOT, 5));
        when(destination.addItem(any(ItemStack[].class))).thenReturn(partial);
        listener.onPreviewGUIClick(click);
        assertEquals(5, chest.overflowInv.getItem(53).getAmount());
        assertEquals(5, preview.getItem(45).getAmount());
    }

    @Test
    public void removedChestDoesNotGrantLootFromAnOldPreview() {
        main.angelChests = List.of();
        chest.storageInv[0] = item(Material.DIAMOND, 3);
        preview.setItem(45, chest.storageInv[0]);
        listener.onPreviewGUIClick(click);
        verifyNoInteractions(destination);
        assertNotNull(chest.storageInv[0]);
        verify(click).setCancelled(true);
    }

    @Test
    public void externalCancellationPreventsTransfers() {
        chest.storageInv[0] = item(Material.DIAMOND, 3);
        preview.setItem(45, chest.storageInv[0]);
        when(click.isCancelled()).thenReturn(true);
        listener.onPreviewGUIClick(click);
        verifyNoInteractions(destination);
        assertNotNull(chest.storageInv[0]);
    }

    @Test
    public void readsAndRefreshesWithoutSharingStacksWithTheView() {
        chest.armorInv[0] = item(Material.DIAMOND_BOOTS, 1);
        chest.armorInv[3] = item(Material.IRON_HELMET, 1);
        chest.extraInv[0] = item(Material.SHIELD, 1);
        chest.storageInv[9] = item(Material.DIAMOND, 3);
        chest.storageInv[35] = item(Material.APPLE, 1);
        chest.storageInv[8] = item(Material.IRON_INGOT, 4);
        preview.setItem(6, item(Material.EXPERIENCE_BOTTLE, 1));
        new PreviewSlots(chest).render(preview);
        assertEquals(Material.DIAMOND_BOOTS, preview.getItem(2).getType());
        assertEquals(Material.IRON_HELMET, preview.getItem(5).getType());
        assertEquals(Material.EXPERIENCE_BOTTLE, preview.getItem(6).getType());
        assertEquals(Material.SHIELD, preview.getItem(7).getType());
        assertEquals(Material.DIAMOND, preview.getItem(9).getType());
        assertEquals(Material.APPLE, preview.getItem(35).getType());
        assertEquals(Material.IRON_INGOT, preview.getItem(53).getType());
        preview.getItem(9).setAmount(40);
        assertEquals(3, chest.storageInv[9].getAmount());
    }

    @Test
    public void oldServerEmptyArraysAndExtraSlotsCanBeLooted() {
        chest.armorInv = new ItemStack[0];
        chest.storageInv = new ItemStack[2];
        chest.extraInv = new ItemStack[]{null, item(Material.DIAMOND, 1), item(Material.SHIELD, 1)};
        new PreviewSlots(chest).render(preview);
        assertEquals(Material.DIAMOND, preview.getItem(45).getType());
        assertNull(preview.getItem(7));
        listener.onPreviewGUIClick(click);
        assertNull(chest.extraInv[1]);
        assertEquals(Material.SHIELD, preview.getItem(45).getType());
        listener.onPreviewGUIClick(click);
        assertEquals(0, chest.getNumberOfItems());
    }

    @Test
    public void cancelledOrReadOnlyViewsCannotChangeExperience() {
        when(click.getSlot()).thenReturn(GUI.SLOT_PREVIEW_XP);
        when(holder.isReadOnlyPreview()).thenReturn(true);
        listener.onPreviewGUIClick(click);
        assertEquals(1, chest.experience);
        when(holder.isReadOnlyPreview()).thenReturn(false);
        when(click.isCancelled()).thenReturn(true);
        listener.onPreviewGUIClick(click);
        assertEquals(1, chest.experience);
        verify(player, never()).giveExp(anyInt());
    }

    @Test
    public void experienceClickDoesNotRestoreAnAlreadyLootedItem() {
        when(click.getSlot()).thenReturn(GUI.SLOT_PREVIEW_XP);
        chest.extraInv[0] = item(Material.SHIELD, 1);
        preview.setItem(45, item(Material.DIAMOND, 3));
        listener.onPreviewGUIClick(click);
        listener.onPreviewGUIClick(click);
        verify(player).giveExp(1);
        assertNull(chest.storageInv[0]);
        assertNotNull(chest.extraInv[0]);
    }
}
