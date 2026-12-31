package de.jeff_media.angelchest.utils;

import org.junit.Test;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import de.jeff_media.angelchest.gui.GUIUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Regression checks run by Maven Surefire. */
public final class InventoryMergeRegressionTest {
    // Avoid requiring a running Bukkit server to construct the test items.
    private static final class TestItem extends ItemStack {
        private final Material material;
        TestItem(Material material) { this.material = material; }
        @Override public Material getType() { return material; }
        @Override public int getAmount() { return 1; }
    }

    @Test
    public void preservesItemsAndSlotOrder() {
        ItemStack boots = new TestItem(Material.DIAMOND_BOOTS);
        ItemStack helmet = new TestItem(Material.DIAMOND_HELMET);
        ItemStack shield = new TestItem(Material.SHIELD);
        List<ItemStack> overflow = new ArrayList<>();
        List<ItemStack> taken = new ArrayList<>();

        // Old saves can have fewer extra slots than the current server.
        ItemStack[] source = {shield};
        ItemStack[] destination = {null, helmet};
        InventoryMergeUtils.merge(source, destination, true, overflow, taken::add);
        assert destination[0] == shield && destination[1] == helmet;
        assert source[0] == null && overflow.isEmpty() && taken.size() == 1;

        // A smaller destination must retain every unavailable slot as overflow.
        source = new ItemStack[]{boots, null, helmet, shield};
        destination = new ItemStack[]{shield};
        taken.clear();
        InventoryMergeUtils.merge(source, destination, true, overflow, taken::add);
        assert destination[0] == shield && taken.isEmpty();
        assert overflow.equals(Arrays.asList(boots, helmet, shield));
        assert Arrays.stream(source).allMatch(item -> item == null);

        // Armor order is boots through helmet, including empty slots.
        source = new ItemStack[]{boots, null, null, helmet};
        destination = new ItemStack[4];
        overflow.clear();
        InventoryMergeUtils.merge(source, destination, true, overflow, taken::add);
        assert destination[0] == boots && destination[3] == helmet && overflow.isEmpty();

        // Disabling auto-equip keeps equipment available for storage instead.
        source = new ItemStack[]{boots, null, null, helmet};
        destination = new ItemStack[4];
        overflow.clear();
        InventoryMergeUtils.merge(source, destination, false, overflow, taken::add);
        assert Arrays.stream(destination).allMatch(item -> item == null);
        assert overflow.equals(Arrays.asList(boots, helmet));
        for (int slot = 2; slot < 6; slot++) assert GUIUtils.isLootableInPreview(slot);
        assert GUIUtils.isLootableInPreview(6); // Experience button.
        assert !GUIUtils.isLootableInPreview(8);
        assert GUIUtils.isLootableInPreview(7);
        System.out.println("Inventory merge regression checks passed");
    }
}
