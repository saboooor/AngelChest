package de.jeff_media.angelchest.listeners;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.data.AngelChest;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static de.jeff_media.angelchest.ChestFixture.chest;
import static de.jeff_media.angelchest.ChestFixture.item;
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
    public void closingOverflowDestroysOnlyAnEntirelyEmptyChest() {
        AngelChest chest = chest();
        main.angelChests = new ArrayList<>(List.of(chest));
        doNothing().when(chest).destroy(false, false);
        InventoryCloseEvent close = mock(InventoryCloseEvent.class);
        when(close.getInventory()).thenReturn(chest.overflowInv);
        chest.experience = 10;
        listener.onAngelChestClose(close);
        chest.experience = 0;
        chest.storageInv[0] = item(Material.APPLE, 1);
        listener.onAngelChestClose(close);
        chest.storageInv[0] = null;
        chest.overflowInv.setItem(53, item(Material.DIAMOND, 1));
        listener.onAngelChestClose(close);
        verify(chest, never()).destroy(anyBoolean(), anyBoolean());
        chest.overflowInv.clear();
        listener.onAngelChestClose(close);
        verify(chest).destroy(false, false);
    }

    private class Respawns implements AutoCloseable {
        final MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
        final BukkitScheduler scheduler = mock(BukkitScheduler.class);
        final List<Runnable> scheduled = new ArrayList<>();
        final Player.Spigot spigot = mock(Player.Spigot.class);
        final PlayerDeathEvent death = mock(PlayerDeathEvent.class);

        Respawns() {
            config.set(Config.AUTO_RESPAWN, true);
            config.set(Config.AUTO_RESPAWN_DELAY, 2);
            when(death.getEntity()).thenReturn(player);
            when(player.spigot()).thenReturn(spigot);
            when(player.isOnline()).thenReturn(true);
            when(player.isDead()).thenReturn(true);
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            bukkit.when(() -> Bukkit.getPlayer(player.getUniqueId())).thenReturn(player);
            when(scheduler.runTaskLater(eq(main), any(Runnable.class), eq(41L))).thenAnswer(call -> {
                scheduled.add(call.getArgument(1));
                BukkitTask task = mock(BukkitTask.class);
                when(task.getTaskId()).thenReturn(scheduled.size());
                return task;
            });
        }

        @Override public void close() { bukkit.close(); }
    }

    @Test
    public void onlyTheMostRecentDeathCanAutoRespawn() {
        try (Respawns respawns = new Respawns()) {
            listener.autoRespawn(respawns.death);
            listener.autoRespawn(respawns.death);
            verify(respawns.scheduler).cancelTask(1);
            respawns.scheduled.get(0).run();
            verifyNoInteractions(respawns.spigot);
            respawns.scheduled.get(1).run();
            respawns.scheduled.get(1).run();
            verify(respawns.spigot).respawn();
        }
    }

    @Test
    public void quittingOrRespawningManuallyInvalidatesDelayedRespawn() {
        try (Respawns respawns = new Respawns()) {
            listener.autoRespawn(respawns.death);
            PlayerQuitEvent quit = mock(PlayerQuitEvent.class);
            when(quit.getPlayer()).thenReturn(player);
            listener.onQuit(quit);
            listener.autoRespawn(respawns.death);
            PlayerRespawnEvent respawn = mock(PlayerRespawnEvent.class);
            when(respawn.getPlayer()).thenReturn(player);
            listener.onRespawn(respawn);
            verify(respawns.scheduler).cancelTask(1);
            verify(respawns.scheduler).cancelTask(2);
            respawns.scheduled.forEach(Runnable::run);
            verifyNoInteractions(respawns.spigot);
        }
    }

    @Test
    public void delayedRespawnSkipsOfflineOrLivingPlayers() {
        try (Respawns respawns = new Respawns()) {
            listener.autoRespawn(respawns.death);
            when(player.isOnline()).thenReturn(false);
            respawns.scheduled.get(0).run();
            when(player.isOnline()).thenReturn(true);
            listener.autoRespawn(respawns.death);
            when(player.isDead()).thenReturn(false);
            respawns.scheduled.get(1).run();
            verifyNoInteractions(respawns.spigot);
        }
    }

    @Test
    public void delayedRespawnIgnoresAReconnectedPlayer() {
        try (Respawns respawns = new Respawns()) {
            listener.autoRespawn(respawns.death);
            Player reconnected = mock(Player.class);
            respawns.bukkit.when(() -> Bukkit.getPlayer(player.getUniqueId())).thenReturn(reconnected);
            respawns.scheduled.get(0).run();
            verifyNoInteractions(respawns.spigot);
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
