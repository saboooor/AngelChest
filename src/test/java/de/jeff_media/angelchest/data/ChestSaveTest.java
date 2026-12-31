package de.jeff_media.angelchest.data;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.ChestFileUpdater;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.customblocks.CustomBlock;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Logger;

import static de.jeff_media.angelchest.ChestFixture.chest;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ChestSaveTest {
    @Rule public final TemporaryFolder temp = new TemporaryFolder();
    private final AngelChestMain plugin = mock(AngelChestMain.class, CALLS_REAL_METHODS);
    private final AngelChest chest = chest();
    private final YamlConfiguration settings = new YamlConfiguration();

    @Before
    public void setUp() {
        doReturn(temp.getRoot()).when(plugin).getDataFolder();
        doReturn(settings).when(plugin).getConfig();
        doReturn(mock(Logger.class)).when(plugin).getLogger();
        chest.main = plugin;
        chest.owner = UUID.randomUUID();
        chest.uniqueId = UUID.randomUUID();
        chest.customBlock = mock(CustomBlock.class);
        chest.deathCause = mock(DeathCause.class);
        chest.hologram = mock(Hologram.class);
        chest.block = mock(Block.class);
        World world = mock(World.class);
        when(world.getName()).thenReturn("test");
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(chest.block.getWorld()).thenReturn(world);
        when(chest.block.getLocation()).thenReturn(new Location(world, 0, 0, 0));
        doReturn("chest.yml").when(chest).getFileName();
        chest.experience = 17;
        plugin.angelChests = new CopyOnWriteArrayList<>(List.of(chest));
    }

    @Test
    public void contentsAreOnDiskBeforeTheBlockCanDisappear() {
        File file = new File(temp.getRoot(), "angelchests/chest.yml");
        doAnswer(call -> {
            assertTrue("save is missing when the block is removed", file.isFile());
            YamlConfiguration saved = YamlConfiguration.loadConfiguration(file);
            assertEquals(chest.uniqueId.toString(), saved.getString("uniqueId"));
            assertEquals(17, saved.getInt("experience"));
            assertEquals(54, saved.getList("overflowInv").size());
            return null;
        }).when(chest.customBlock).remove();
        plugin.saveAllAngelChestsToFile(true);
        assertTrue(plugin.angelChests.isEmpty());
        verify(chest.customBlock).remove();
        verify(chest.hologram).destroy();
    }

    @Test
    public void failedWriteKeepsThePhysicalChestAndReportsFailure() throws Exception {
        temp.newFile("angelchests");
        assertThrows(UncheckedIOException.class, () -> chest.saveToFile(true));
        verify(chest.customBlock, never()).remove();
        verify(chest.hologram, never()).destroy();
    }

    @Test
    public void oneFailedSaveDoesNotLoseTheChestOrBlockOtherSaves() {
        AngelChest failed = mock(AngelChest.class);
        when(failed.saveToFile(true)).thenThrow(new IllegalStateException("bad item"));
        plugin.angelChests.add(0, failed);
        chest.hologram = null;
        plugin.saveAllAngelChestsToFile(true);
        assertEquals(List.of(failed), plugin.angelChests);
        assertTrue(new File(temp.getRoot(), "angelchests/chest.yml").isFile());
    }

    @Test
    public void snapshotDoesNotRemoveAChestOrInheritStaleMetadata() throws Exception {
        File file = new File(temp.newFolder("angelchests"), "chest.yml");
        Files.writeString(file.toPath(), "uniqueId: " + chest.uniqueId + "\nkiller: " + UUID.randomUUID() + "\n");
        plugin.saveAllAngelChestsToFile(false);
        assertEquals(List.of(chest), plugin.angelChests);
        verify(chest.customBlock, never()).remove();
        verify(chest.hologram, never()).destroy();
        assertFalse(YamlConfiguration.loadConfiguration(file).contains("killer"));
    }

    @Test
    public void missingOfflineNameCanStillProduceAStableFileName() {
        settings.set(Config.CHEST_FILENAME, "{player}_{world}_{x}_{y}_{z}.yml");
        OfflinePlayer offline = mock(OfflinePlayer.class);
        Server server = mock(Server.class);
        doReturn(server).when(plugin).getServer();
        when(server.getOfflinePlayer(chest.owner)).thenReturn(offline);
        doCallRealMethod().when(chest).getFileName();
        assertEquals(chest.owner + "_test_0_0_0.yml", chest.getFileName());
    }

    @Test
    public void interruptedWriteLeavesThePreviousSnapshotUntouched() throws Exception {
        Path folder = temp.newFolder("angelchests").toPath();
        Path existing = Files.writeString(folder.resolve("chest.yml"), "experience: 12\n");
        YamlConfiguration interrupted = mock(YamlConfiguration.class);
        doAnswer(call -> {
            Files.writeString(call.<File>getArgument(0).toPath(), "partial");
            throw new IOException("interrupted");
        }).when(interrupted).save(any(File.class));
        assertThrows(IOException.class, () -> AngelChest.writeSnapshot(interrupted, existing));
        assertEquals("experience: 12\n", Files.readString(existing));
        try (var entries = Files.walk(folder)) {
            assertEquals(List.of(existing), entries.filter(Files::isRegularFile).toList());
        }
    }

    @Test
    public void failedWorldCleanupDoesNotRegisterTheSavedChestTwice() {
        doThrow(new IllegalStateException("block unavailable")).when(chest.customBlock).remove();
        plugin.saveAllAngelChestsToFile(true);
        verify(chest.hologram).destroy();
        assertTrue(plugin.angelChests.isEmpty());
        assertTrue(new File(temp.getRoot(), "angelchests/chest.yml").isFile());
    }

    @Test
    public void reloadingAnOlderSnapshotCannotOverrideALiveChest() throws Exception {
        File previous = chest.saveToFile(false);
        chest.experience = 5;
        try (MockedStatic<AngelChestMain> main = mockStatic(AngelChestMain.class)) {
            main.when(AngelChestMain::getInstance).thenReturn(plugin);
            plugin.loadAllAngelChestsFromFile();
        }
        assertEquals(List.of(chest), plugin.angelChests);
        assertEquals(5, chest.experience);
        // Once this chest is emptied, the old inventory must not load next restart.
        assertFalse(previous.isFile());
        try (var files = Files.walk(previous.getParentFile().toPath())) {
            List<Path> saved = files.filter(Files::isRegularFile).toList();
            assertEquals(1, saved.size());
            assertEquals(17, YamlConfiguration.loadConfiguration(saved.get(0).toFile()).getInt("experience"));
        }
    }

    @Test
    public void matchingFileNamesCannotOverwriteAnotherChestsInventory() {
        AngelChest other = chest();
        other.main = plugin;
        other.owner = chest.owner;
        other.block = chest.block;
        other.uniqueId = UUID.randomUUID();
        other.deathCause = chest.deathCause;
        other.customBlock = chest.customBlock;
        other.experience = 33;
        doReturn("chest.yml").when(other).getFileName();
        File first = chest.saveToFile(false);
        File second = other.saveToFile(false);
        assertNotEquals(first, second);
        other.experience = 12;
        assertEquals(second, other.saveToFile(false));
        assertEquals(17, YamlConfiguration.loadConfiguration(first).getInt("experience"));
        assertEquals(12, YamlConfiguration.loadConfiguration(second).getInt("experience"));
    }

    @Test
    public void oldSavesWithoutAChestIdArePreserved() throws Exception {
        File previous = new File(temp.newFolder("angelchests"), "chest.yml");
        Files.writeString(previous.toPath(), "experience: 12\n");
        chest.uniqueId = null;
        File saved = chest.saveToFile(false);
        assertNotEquals(previous, saved);
        assertEquals("experience: 12\n", Files.readString(previous.toPath()));
        assertNotNull(chest.uniqueId);
        assertEquals(chest.uniqueId.toString(), YamlConfiguration.loadConfiguration(saved).getString("uniqueId"));
    }

    @Test
    public void invalidSavesCannotOverwriteEarlierRecoveryFiles() throws Exception {
        Path shadow = temp.newFolder("angelchests", "shadow").toPath();
        Path old = Files.writeString(shadow.resolve("chest.yml"), "experience: 12\n");
        String bad = "owner: invalid-uuid\nexperience: 24\n";
        Files.writeString(shadow.getParent().resolve("chest.yml"), bad);
        try (MockedStatic<AngelChestMain> main = mockStatic(AngelChestMain.class)) {
            main.when(AngelChestMain::getInstance).thenReturn(plugin);
            plugin.loadAllAngelChestsFromFile();
        }
        assertEquals("experience: 12\n", Files.readString(old));
        try (var files = Files.list(shadow)) {
            List<Path> incoming = files.filter(file -> !file.equals(old)).toList();
            assertEquals(1, incoming.size());
            assertEquals(bad, Files.readString(incoming.get(0)));
        }
    }

    @Test
    public void startupMigrationOnlyReadsTopLevelChestFiles() throws Exception {
        Path directory = chest.saveToFile(false).toPath().getParent();
        String old = "de.jeff_media.AngelChestPlus.data.DeathCause\n";
        Path legacy = Files.writeString(directory.resolve("legacy.yml"), old);
        Path backup = Files.writeString(Files.createDirectory(directory.resolve(".duplicates")).resolve("backup.yml"), old);
        try (MockedStatic<AngelChestMain> main = mockStatic(AngelChestMain.class)) {
            main.when(AngelChestMain::getInstance).thenReturn(plugin);
            ChestFileUpdater.updateChestFilesToNewDeathCause();
        }
        verify(plugin.getLogger(), never()).severe(anyString());
        assertEquals("de.jeff_media.AngelChest.data.DeathCause\n", Files.readString(legacy));
        assertEquals(old, Files.readString(backup));
    }
}
