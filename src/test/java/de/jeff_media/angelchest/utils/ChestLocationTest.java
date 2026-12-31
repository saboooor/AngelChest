package de.jeff_media.angelchest.utils;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChestLocationTest {
    private final AngelChestMain main = mock(AngelChestMain.class);
    private final World world = mock(World.class);
    private final YamlConfiguration config = new YamlConfiguration();
    private final Map<Location, Block> blocks = new HashMap<>();
    private MockedStatic<AngelChestMain> plugin;

    @Before
    public void setUp() {
        plugin = mockStatic(AngelChestMain.class);
        plugin.when(AngelChestMain::getInstance).thenReturn(main);
        main.onlySpawnIn = List.of();
        main.dontSpawnOn = List.of();
        when(main.getConfig()).thenReturn(config);
        config.set(Config.MAX_RADIUS, 1);
        config.set(Config.NEVER_REPLACE_BEDROCK, true);
        when(main.getWorldMinHeight(world)).thenReturn(0);
        when(main.getWorldMaxHeight(world)).thenReturn(100);
        when(world.getMaxHeight()).thenReturn(100);
        when(world.getBlockAt(anyInt(), anyInt(), anyInt())).thenAnswer(call -> {
            int y = call.getArgument(1);
            assertTrue("out of bounds Y=" + y, y >= 0 && y < 100);
            return block(call.getArgument(0), y, call.getArgument(2));
        });
    }

    @After
    public void close() {
        plugin.close();
    }

    private Block block(int x, int y, int z) {
        return blocks.computeIfAbsent(new Location(world, x, y, z), location -> {
            Block block = mock(Block.class);
            when(block.getLocation()).thenReturn(location);
            when(block.getWorld()).thenReturn(world);
            when(block.getX()).thenReturn(x);
            when(block.getY()).thenReturn(y);
            when(block.getZ()).thenReturn(z);
            when(block.getType()).thenReturn(Material.BEDROCK);
            when(block.isEmpty()).thenAnswer(call -> block.getType() == Material.AIR);
            return block;
        });
    }

    @Test
    public void usesANonBedrockFallbackWhenThereIsNoFreeAir() {
        Block stone = block(1, 50, 0);
        when(stone.getType()).thenReturn(Material.STONE);
        assertSame(stone, AngelChestUtils.getChestLocation(block(0, 50, 0)));
    }

    @Test
    public void protectedBedrockCannotBeSelectedAsTheLastFallback() {
        Block origin = block(0, 50, 0);
        assertNull(AngelChestUtils.getChestLocation(origin));
        config.set(Config.NEVER_REPLACE_BEDROCK, false);
        assertSame(origin, AngelChestUtils.getChestLocation(origin));
    }

    @Test
    public void keepPredicatesAndActiveChestsOutOfTheFallback() {
        Block blocked = block(1, 50, 0);
        Block chest = block(0, 50, 1);
        Block allowed = block(1, 50, 1);
        when(blocked.getType()).thenReturn(Material.STONE);
        when(chest.getType()).thenReturn(Material.CHEST);
        when(allowed.getType()).thenReturn(Material.STONE);
        when(main.isAngelChest(chest)).thenReturn(true);
        assertSame(allowed, AngelChestUtils.getChestLocation(block(0, 50, 0), candidate -> candidate != blocked));
    }

    @Test
    public void fallbackDoesNotReplaceAnExistingContainer() {
        Block barrel = block(0, 50, 0);
        Block stone = block(1, 50, 0);
        when(barrel.getType()).thenReturn(Material.BARREL);
        when(barrel.getState()).thenReturn(mock(org.bukkit.block.Barrel.class));
        when(stone.getType()).thenReturn(Material.STONE);
        assertSame(stone, AngelChestUtils.getChestLocation(barrel));
        config.set(Config.MAX_RADIUS, 0);
        assertNull(AngelChestUtils.getChestLocation(barrel));
    }

    @Test
    public void disabledBedrockProtectionDoesNotOverrideARejectedCandidate() {
        config.set(Config.NEVER_REPLACE_BEDROCK, false);
        Block origin = block(0, 50, 0);
        assertNull(AngelChestUtils.getChestLocation(origin, candidate -> false));
    }

    @Test
    public void locationChecksStopAtTheNearestEligibleBlock() {
        Block origin = block(0, 50, 0);
        when(origin.getType()).thenReturn(Material.AIR);
        Block neighbor = block(1, 50, 0);
        when(neighbor.getType()).thenReturn(Material.AIR);
        AtomicInteger checks = new AtomicInteger();
        assertSame(origin, AngelChestUtils.getChestLocation(origin, candidate -> {
            checks.incrementAndGet();
            return true;
        }));
        assertEquals(1, checks.get());
    }

    @Test
    public void avoidOutOfBoundsLookupsAtFloorAndCeiling() {
        Block low = block(0, 1, 0);
        when(low.getType()).thenReturn(Material.AIR);
        assertSame(low, AngelChestUtils.getChestLocation(low));
        Block high = block(0, 99, 0);
        when(high.getType()).thenReturn(Material.AIR);
        config.set(Config.MINIMUM_AIR_ABOVE_CHEST, 1);
        assertTrue(AngelChestUtils.getPossibleChestLocations(high.getLocation()).isEmpty());
    }

    @Test
    public void movePublishesTheNewWorldBeforeCreatingTheBlock() {
        AngelChest chest = mock(AngelChest.class);
        chest.block = mock(Block.class);
        chest.worldid = UUID.randomUUID();
        UUID destination = UUID.randomUUID();
        when(world.getUID()).thenReturn(destination);
        Block target = block(0, 60, 0);
        doAnswer(call -> {
            assertSame(target, chest.block);
            assertEquals(destination, chest.worldid);
            return null;
        }).when(chest).createChest(target, chest.owner);
        CommandUtils.moveChest(main, chest, target, null);
        verify(chest).createChest(target, chest.owner);
    }
}
