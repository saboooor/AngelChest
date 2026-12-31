package de.jeff_media.angelchest.data;

import de.jeff_media.angelchest.AngelChestMain;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.junit.Test;

import static de.jeff_media.angelchest.ChestFixture.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChestContentsTest {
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
