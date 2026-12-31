package de.jeff_media.angelchest;

import de.jeff_media.angelchest.config.Config;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PositionTrackingTest {
    private final AngelChestMain plugin = mock(AngelChestMain.class, CALLS_REAL_METHODS);
    private final World world = mock(World.class);
    private final Player player = mock(Player.class);
    private final Block feet = mock(Block.class);
    private final Block eye = mock(Block.class);

    @Before
    public void setUp() {
        YamlConfiguration config = new YamlConfiguration();
        config.set(Config.LAVA_DETECTION, true);
        doReturn(config).when(plugin).getConfig();
        doReturn(-64).when(plugin).getWorldMinHeight(world);
        doReturn(320).when(plugin).getWorldMaxHeight(world);
        plugin.lastPlayerPositions = new HashMap<>();
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(player.isOnGround()).thenReturn(true);
        when(player.getLocation()).thenReturn(new Location(world, 0, 50, 0));
        when(player.getEyeLocation()).thenReturn(new Location(world, 0, 51, 0));
        when(world.getBlockAt(any(Location.class))).thenAnswer(call -> {
            int y = call.<Location>getArgument(0).getBlockY();
            assertTrue("invalid block at " + y, y >= -64 && y < 320);
            return y == 51 ? eye : feet;
        });
    }

    private void track() {
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player));
            plugin.trackPlayerPositions();
        }
    }

    @Test
    public void samplesGroundedLivingPlayersOnly() {
        when(player.isDead()).thenReturn(true);
        track();
        assertTrue(plugin.lastPlayerPositions.isEmpty());
        when(player.isDead()).thenReturn(false);
        when(player.isOnGround()).thenReturn(false);
        track();
        assertTrue(plugin.lastPlayerPositions.isEmpty());
        when(player.isOnGround()).thenReturn(true);
        track();
        assertSame(feet, plugin.lastPlayerPositions.get(player.getUniqueId()));
    }

    @Test
    public void ignoresLavaAtEitherHeight() {
        when(feet.getType()).thenReturn(Material.LAVA);
        track();
        when(feet.getType()).thenReturn(Material.AIR);
        when(eye.getType()).thenReturn(Material.LAVA);
        track();
        assertTrue(plugin.lastPlayerPositions.isEmpty());
    }

    @Test
    public void neverLooksUpAnEyeOrFootBlockAboveTheCeiling() {
        when(player.getLocation()).thenReturn(new Location(world, 0, 320, 0));
        when(player.getEyeLocation()).thenReturn(new Location(world, 0, 321, 0));
        track();
        assertTrue(plugin.lastPlayerPositions.isEmpty());
        when(player.getLocation()).thenReturn(new Location(world, 0, 319, 0));
        when(player.getEyeLocation()).thenReturn(new Location(world, 0, 320, 0));
        track();
        assertSame(feet, plugin.lastPlayerPositions.get(player.getUniqueId()));
    }
}
