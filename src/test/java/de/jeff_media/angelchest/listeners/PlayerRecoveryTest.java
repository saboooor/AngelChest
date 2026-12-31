package de.jeff_media.angelchest.listeners;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.Config;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.HashMap;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class PlayerRecoveryTest {
    private static final AngelChestMain main = mock(AngelChestMain.class);
    private final Player player = mock(Player.class);
    private final World world = mock(World.class);
    private final Block last = mock(Block.class);
    private final Block fallback = mock(Block.class);
    private final YamlConfiguration config = new YamlConfiguration();
    private PlayerListener listener;

    @Before
    public void setUp() {
        reset(main);
        main.lastPlayerPositions = new HashMap<>();
        when(main.getConfig()).thenReturn(config);
        config.set(Config.VOID_DETECTION, true);
        config.set(Config.LAVA_DETECTION, true);
        when(main.getWorldMinHeight(world)).thenReturn(-64);
        when(main.getWorldMaxHeight(world)).thenReturn(320);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(player.getLocation()).thenAnswer(call -> new Location(world, 5, -100, 7));
        when(last.getWorld()).thenReturn(world);
        when(last.getY()).thenReturn(50);
        when(world.getBlockAt(any(Location.class))).thenAnswer(call -> {
            Location location = call.getArgument(0);
            assertTrue("out of bounds Y=" + location.getBlockY(),
                    location.getBlockY() >= -64 && location.getBlockY() < 320);
            return fallback;
        });
        main.lastPlayerPositions.put(player.getUniqueId(), last);
        try (MockedStatic<AngelChestMain> plugin = mockStatic(AngelChestMain.class)) {
            plugin.when(AngelChestMain::getInstance).thenReturn(main);
            listener = new PlayerListener();
        }
    }

    @Test
    public void voidDeathAfterWorldSwitchStaysInTheNewWorld() {
        when(last.getWorld()).thenReturn(mock(World.class));
        assertSame(fallback, listener.deathChestOrigin(player));
        verify(world).getBlockAt(new Location(world, 5, -63, 7));
    }

    @Test
    public void lavaDeathAfterWorldSwitchStaysInTheNewWorld() {
        when(last.getWorld()).thenReturn(mock(World.class));
        when(player.getLocation()).thenReturn(new Location(world, 5, 42, 7));
        when(fallback.getType()).thenReturn(Material.LAVA);
        assertSame(fallback, listener.deathChestOrigin(player));
    }

    @Test
    public void lastGroundPositionStillWorksForBothDetectors() {
        assertSame(last, listener.deathChestOrigin(player));
        when(player.getLocation()).thenReturn(new Location(world, 5, 42, 7));
        when(fallback.getType()).thenReturn(Material.LAVA);
        assertSame(last, listener.deathChestOrigin(player));
    }

    @Test
    public void respawnDiscardsThePreviousLifePosition() {
        PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
        when(respawn.getPlayer()).thenReturn(player);
        listener.onRespawn(respawn);
        assertFalse(main.lastPlayerPositions.containsKey(player.getUniqueId()));
        assertSame(fallback, listener.deathChestOrigin(player));
    }

    @Test
    public void disconnectDiscardsThePreviousSessionPosition() {
        PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
        when(quit.getPlayer()).thenReturn(player);
        listener.onQuit(quit);
        assertFalse(main.lastPlayerPositions.containsKey(player.getUniqueId()));
    }

    @Test
    public void switchingWorldsAndBackCannotReuseAnOldPosition() {
        PlayerChangedWorldEvent change = mock(PlayerChangedWorldEvent.class);
        when(change.getPlayer()).thenReturn(player);
        listener.onWorldChange(change);
        assertSame(fallback, listener.deathChestOrigin(player));
    }

    @Test
    public void staleOutOfBoundsPositionIsIgnored() {
        when(last.getY()).thenReturn(-65);
        assertSame(fallback, listener.deathChestOrigin(player));
    }

    @Test
    public void disablingDetectionUsesTheLocalFloorOrLavaPosition() {
        config.set(Config.VOID_DETECTION, false);
        config.set(Config.LAVA_DETECTION, false);
        assertSame(fallback, listener.deathChestOrigin(player));
        when(player.getLocation()).thenReturn(new Location(world, 5, 42, 7));
        when(fallback.getType()).thenReturn(Material.LAVA);
        assertSame(fallback, listener.deathChestOrigin(player));
    }

    @Test
    public void aboveBuildLimitIsClampedBeforeAccessingTheBlock() {
        when(player.getLocation()).thenReturn(new Location(world, 5, 400, 7));
        assertSame(fallback, listener.deathChestOrigin(player));
        verify(world).getBlockAt(new Location(world, 5, 319, 7));
    }
}
