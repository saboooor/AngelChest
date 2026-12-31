package de.jeff_media.angelchest;

import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChestRepairTest {
    private final AngelChestMain main = mock(AngelChestMain.class, CALLS_REAL_METHODS);
    private final World world = mock(World.class);
    private final YamlConfiguration config = new YamlConfiguration();
    private final Block original = mock(Block.class);
    private final Block above = mock(Block.class);
    private final AngelChest broken = mock(AngelChest.class);
    private final AngelChest other = mock(AngelChest.class);

    @Before
    public void setUp() {
        broken.block = original;
        other.block = mock(Block.class);
        main.angelChests = new CopyOnWriteArrayList<>(List.of(broken, other));
        doReturn(config).when(main).getConfig();
        doReturn(320).when(main).getWorldMaxHeight(world);
        doReturn(true).when(main).isBrokenAngelChest(original, broken);
        doReturn(false).when(main).isBrokenAngelChest(other.block, other);
        when(broken.getWorld()).thenReturn(world);
        when(other.getWorld()).thenReturn(world);
        when(world.isChunkLoaded(0, 0)).thenReturn(true);
        when(world.getMaxHeight()).thenReturn(320);
        when(original.getY()).thenReturn(65);
        when(original.getRelative(BlockFace.UP)).thenReturn(above);
        when(above.isEmpty()).thenReturn(true);
        config.set(Config.MOVE_CHEST_WHEN_BLOCK_GETS_CHANGED, true);
    }

    @Test
    public void movingOneChestCannotRegisterItAgainForTheNextEntry() {
        main.fixBrokenAngelChests();
        assertEquals(2, main.angelChests.size());
        assertEquals(List.of(broken, other), main.angelChests);
        assertSame(above, broken.block);
        verify(broken).destroyChest(original, false);
        verify(broken).createChest();
        verify(broken, never()).saveToFile(anyBoolean());
        verify(other, never()).createChest();
    }

    @Test
    public void repairAtBuildCeilingDoesNotLookUpAnInvalidBlock() {
        when(original.getY()).thenReturn(319);
        main.fixBrokenAngelChests();
        verify(world, never()).getBlockAt(anyInt(), eq(320), anyInt());
        verify(original, never()).getRelative(BlockFace.UP);
        assertSame(original, broken.block);
        verify(broken).createChest();
    }

    @Test
    public void occupiedSpaceAboveDoesNotGetOverwritten() {
        when(above.isEmpty()).thenReturn(false);
        main.fixBrokenAngelChests();
        assertSame(original, broken.block);
        verify(broken).createChest();
    }

    @Test
    public void anotherChestAboveIsReservedEvenWhenItsBlockIsMissing() {
        other.block = above;
        doReturn(false).when(main).isBrokenAngelChest(above, other);
        main.fixBrokenAngelChests();
        assertSame(original, broken.block);
    }

    @Test
    public void noMoveWhenDisabledOrAboveConfiguredLimit() {
        config.set(Config.MOVE_CHEST_WHEN_BLOCK_GETS_CHANGED, false);
        main.fixBrokenAngelChests();
        config.set(Config.MOVE_CHEST_WHEN_BLOCK_GETS_CHANGED, true);
        doReturn(66).when(main).getWorldMaxHeight(world);
        main.fixBrokenAngelChests();
        verify(original, never()).getRelative(BlockFace.UP);
        verify(broken, times(2)).createChest();
    }

    @Test
    public void unloadedWorldOrChunkIsLeftAlone() {
        when(broken.getWorld()).thenReturn(null);
        when(world.isChunkLoaded(0, 0)).thenReturn(false);
        main.fixBrokenAngelChests();
        verify(main, never()).isBrokenAngelChest(any(), any());
        verify(broken, never()).destroyChest(any(), anyBoolean());
        verify(other, never()).destroyChest(any(), anyBoolean());
    }
}
