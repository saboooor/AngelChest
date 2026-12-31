package de.jeff_media.angelchest.gui;

import com.google.common.base.Enums;
import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class GUIUtils {

    /**
     * Checks whether the clicked slot belongs to the spaces reserved for the player's items
     *
     * @param slot slotnumber
     * @return true if it belongs to the player inventory, false if it belongs to the GUI
     */
    public static boolean isLootableInPreview(final int slot) {
        return (slot >= GUI.SLOT_PREVIEW_ARMOR_START && slot < GUI.SLOT_PREVIEW_ARMOR_START + GUI.PREVIEW_ARMOR_SIZE)
                || (slot >= GUI.SLOT_PREVIEW_OFFHAND && slot < GUI.SLOT_PREVIEW_OFFHAND + GUI.PREVIEW_OFFHAND_SIZE)
                || (slot >= GUI.SLOT_PREVIEW_STORAGE_START && slot < GUI.SLOT_PREVIEW_STORAGE_START + GUI.PREVIEW_STORAGE_SIZE)
                || (slot >= GUI.SLOT_PREVIEW_HOTBAR_START && slot < GUI.SLOT_PREVIEW_HOTBAR_START + GUI.PREVIEW_HOTBAR_SIZE)
                || slot == GUI.SLOT_PREVIEW_XP;

    }

    private static ItemStack getPlaceholder() {
        ItemStack placeholder = new ItemStack(Enums.getIfPresent(Material.class, AngelChestMain.getInstance().getConfig().getString(Config.GUI_BUTTON_PREVIEW_PLACEHOLDER)).or(Material.GRAY_STAINED_GLASS_PANE));
        if(placeholder.getType().isAir()) placeholder = new ItemStack(Material.BLACK_STAINED_GLASS_PANE);
        ItemMeta meta = placeholder.getItemMeta();
        meta.setDisplayName("§8");
        meta.getPersistentDataContainer().set(new NamespacedKey(AngelChestMain.getInstance(),"placeholder"), PersistentDataType.BYTE, (byte) 1);
        placeholder.setItemMeta(meta);
        return placeholder;
    }

    public static boolean isPlaceholder(ItemStack item) {
        if(!item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(AngelChestMain.getInstance(),"placeholder"), PersistentDataType.BYTE);
    }

    public static void loadChestIntoPreviewInventory(final AngelChest angelChest, final Inventory inventory) {

        final ItemStack placeholder = getPlaceholder();

        for (int i = 0; i < inventory.getSize(); i++) {
            if (!isLootableInPreview(i) || i == GUI.SLOT_PREVIEW_XP) inventory.setItem(i, placeholder.clone());
        }
        new PreviewSlots(angelChest).render(inventory);
    }

    public static void savePreviewInventoryToChest(final Inventory inventory, final AngelChest angelChest) {
        new PreviewSlots(angelChest).save(inventory);
    }

}
