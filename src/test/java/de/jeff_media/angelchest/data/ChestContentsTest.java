package de.jeff_media.angelchest.data;

import de.jeff_media.angelchest.AngelChestMain;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static de.jeff_media.angelchest.ChestFixture.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChestContentsTest {
    private YamlConfiguration snapshot() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (String section : List.of("storageInv", "armorInv", "extraInv", "overflowInv")) {
            yaml.set(section, List.of());
        }
        return yaml;
    }

    @Test
    public void shorterSavesStillHaveTheStandardSlots() {
        AngelChest chest = chest();
        chest.loadInventory(snapshot());
        assertEquals(36, chest.storageInv.length);
        assertEquals(4, chest.armorInv.length);
        assertNull(chest.getOffhandItem());
        assertTrue(chest.isEmpty());
    }

    @Test
    public void largerSavedEquipmentAndStorageKeepTheirSlotPositions() {
        AngelChest chest = chest();
        YamlConfiguration yaml = snapshot();
        ItemStack[] armor = new ItemStack[6];
        armor[5] = item(Material.DIAMOND_HELMET, 1);
        ItemStack[] storage = new ItemStack[42];
        storage[41] = item(Material.GOLD_INGOT, 9);
        yaml.set("armorInv", Arrays.asList(armor));
        yaml.set("storageInv", Arrays.asList(storage));
        chest.loadInventory(yaml);
        assertArrayEquals(armor, chest.armorInv);
        assertArrayEquals(storage, chest.storageInv);
        assertEquals(2, chest.getNumberOfItems());
    }

    @Test
    public void overflowBeyondBukkitCapacitySurvivesAnotherSaveAndLoad() {
        AngelChest chest = chest();
        YamlConfiguration yaml = snapshot();
        ItemStack[] overflow = new ItemStack[57];
        overflow[53] = item(Material.DIAMOND, 2);
        overflow[56] = item(Material.EMERALD, 3);
        yaml.set("overflowInv", Arrays.asList(overflow));
        yaml.set("storageInv", List.of(item(Material.APPLE, 4)));
        chest.loadInventory(yaml);
        yaml.set("overflowInv", Arrays.asList(chest.overflowInv.getContents()));
        yaml.set("storageInv", Arrays.asList(chest.storageInv));

        AngelChest loaded = chest();
        loaded.loadInventory(yaml);
        assertEquals(3, loaded.getNumberOfItems());
        assertSame(overflow[53], loaded.overflowInv.getItem(53));
        assertSame(overflow[56], loaded.storageInv[loaded.storageInv.length - 1]);
        assertEquals(Material.APPLE, loaded.storageInv[0].getType());
    }

    @Test
    public void offhandAccessAlsoWorksWithNoNativeExtraSlots() {
        AngelChest chest = chest();
        chest.extraInv = new ItemStack[0];
        assertNull(chest.getOffhandItem());
        ItemStack shield = item(Material.SHIELD, 1);
        chest.setOffhandItem(shield);
        assertSame(shield, chest.getOffhandItem());
    }

    @Test
    public void countIncludesOverflowAndSkipsEmptySlots() {
        AngelChest chest = chest();
        chest.storageInv[0] = item(Material.APPLE, 1);
        chest.overflowInv.setItem(53, item(Material.DIAMOND, 12));
        assertEquals(2, chest.getNumberOfItems());
        chest.extraInv[0] = item(Material.AIR, 1);
        assertEquals(2, chest.getNumberOfItems());
    }

    @Test
    public void droppingContentsReleasesOverflowExactlyOnce() {
        AngelChest chest = chest();
        chest.main = mock(AngelChestMain.class);
        chest.block = mock(Block.class);
        World world = mock(World.class);
        Location location = new Location(world, 0, 100, 0);
        when(chest.block.getLocation()).thenReturn(location);
        when(chest.block.getWorld()).thenReturn(world);
        ItemStack normal = item(Material.SHIELD, 1);
        ItemStack overflow = item(Material.DIAMOND, 12);
        chest.extraInv[0] = normal;
        chest.overflowInv.setItem(53, overflow);
        chest.dropContents();
        chest.dropContents();
        verify(world).dropItem(location, normal);
        verify(world).dropItem(location, overflow);
        assertTrue(chest.isEmpty());
    }
}
