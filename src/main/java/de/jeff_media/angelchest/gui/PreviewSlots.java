package de.jeff_media.angelchest.gui;

import de.jeff_media.angelchest.data.AngelChest;
import de.jeff_media.angelchest.utils.InventoryMergeUtils;
import de.jeff_media.angelchest.utils.Utils;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Consumer;

/** Maps one rendering of the preview to the live slots that back it. */
final class PreviewSlots {
    private static final int STORAGE_SIZE = GUI.PREVIEW_HOTBAR_SIZE + GUI.PREVIEW_STORAGE_SIZE;
    private final Slot[] slots = new Slot[54];

    private record Slot(ItemStack item, Consumer<ItemStack> replace) {
        static Slot at(ItemStack[] items, int index) {
            return index < items.length ? new Slot(items[index], value -> items[index] = value) : null;
        }
    }

    PreviewSlots(AngelChest chest) {
        for (int i = 0; i < GUI.PREVIEW_ARMOR_SIZE; i++) {
            slots[GUI.SLOT_PREVIEW_ARMOR_START + i] = Slot.at(chest.armorInv, i);
        }
        slots[GUI.SLOT_PREVIEW_OFFHAND] = Slot.at(chest.extraInv, 0);

        // Older saves may have more equipment slots or a separate overflow
        // inventory. Expose those stacks in gaps without moving them on read.
        Queue<Slot> hidden = new ArrayDeque<>();
        addHidden(hidden, chest.extraInv, GUI.PREVIEW_OFFHAND_SIZE);
        addHidden(hidden, chest.armorInv, GUI.PREVIEW_ARMOR_SIZE);
        addHidden(hidden, chest.storageInv, STORAGE_SIZE);
        ItemStack[] overflow = chest.overflowInv.getContents();
        for (int i = 0; i < overflow.length; i++) {
            final int index = i;
            if (!Utils.isEmpty(overflow[i])) {
                hidden.add(new Slot(overflow[i], value -> chest.overflowInv.setItem(index, value)));
            }
        }
        for (int i = 0; i < STORAGE_SIZE; i++) {
            int visible = i < GUI.PREVIEW_HOTBAR_SIZE ? GUI.SLOT_PREVIEW_HOTBAR_START + i
                    : GUI.SLOT_PREVIEW_STORAGE_START + i - GUI.PREVIEW_HOTBAR_SIZE;
            Slot slot = Slot.at(chest.storageInv, i);
            if (!hidden.isEmpty() && (slot == null || Utils.isEmpty(slot.item()))) slot = hidden.remove();
            slots[visible] = slot;
        }
    }

    private static void addHidden(Queue<Slot> hidden, ItemStack[] items, int start) {
        for (int i = start; i < items.length; i++) {
            if (!Utils.isEmpty(items[i])) hidden.add(Slot.at(items, i));
        }
    }

    void render(Inventory preview) {
        for (int i = 0; i < slots.length; i++) {
            if (i == GUI.SLOT_PREVIEW_XP || !GUIUtils.isLootableInPreview(i)) continue;
            Slot slot = slots[i];
            preview.setItem(i, slot == null || Utils.isEmpty(slot.item()) ? null : slot.item().clone());
        }
    }

    boolean take(int index, ItemStack displayed, Inventory destination, Consumer<ItemStack> taken) {
        Slot slot = slots[index];
        if (slot == null || Utils.isEmpty(slot.item()) || !slot.item().equals(displayed)) return false;
        return InventoryMergeUtils.transfer(slot.item(), destination, slot.replace(), taken);
    }

    void save(Inventory preview) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) slots[i].replace().accept(preview.getItem(i));
        }
    }
}
