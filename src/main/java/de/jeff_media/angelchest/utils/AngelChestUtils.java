package de.jeff_media.angelchest.utils;

import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.data.AngelChest;
import de.jeff_media.angelchest.enums.PremiumFeatures;
import de.jeff_media.daddy.Daddy_Stepsister;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

public class AngelChestUtils {

    //private static final int MAX_NETHER_HEIGHT = 128;

    public static ArrayList<AngelChest> getAllAngelChestsFromPlayer(final UUID uuid) {
        return getAllAngelChestsFromPlayer(Bukkit.getOfflinePlayer(uuid));
    }

    public static ArrayList<AngelChest> getAllAngelChestsFromPlayer(final OfflinePlayer p) {
        final ArrayList<AngelChest> angelChests = new ArrayList<>();
        for (final AngelChest angelChest : AngelChestMain.getInstance().angelChests) {
            if (!angelChest.owner.equals(p.getUniqueId())) continue;
            angelChests.add(angelChest);
        }
        angelChests.sort(Comparator.comparingLong(de.jeff_media.angelchest.AngelChest::getCreated));
        return angelChests;
    }

    @SuppressWarnings("MagicNumber")
    public static @NotNull String getCardinalDirection(final Player player) {
        double rotation = player.getLocation().getYaw() % 360;
        if (rotation < 0) {
            rotation += 360.0;
        }
        if (0 <= rotation && rotation < 22.5) {
            return "S";
        }
        if (22.5 <= rotation && rotation < 67.5) {
            return "SW";
        }
        if (67.5 <= rotation && rotation < 112.5) {
            return "W";
        }
        if (112.5 <= rotation && rotation < 157.5) {
            return "NW";
        }
        if (157.5 <= rotation && rotation < 202.5) {
            return "N";
        }
        if (202.5 <= rotation && rotation < 247.5) {
            return "NE";
        }
        if (247.5 <= rotation && rotation < 292.5) {
            return "E";
        }
        if (292.5 <= rotation && rotation < 337.5) {
            return "SE";
        }
        /*if (337.5 <= rotation && rotation < 360.0) {
            return "S";
        }*/
        return "S";

    }

    public static @Nullable Block getChestLocation(final Block playerLoc) {
        return getChestLocation(playerLoc, (Predicate<Block>[]) null);
    }

    @SafeVarargs
    public static @Nullable Block getChestLocation(@NotNull final Block playerLoc, @Nullable final Predicate<Block>... predicates) {
        final AngelChestMain main = AngelChestMain.getInstance();
        final boolean protectBedrock = main.getConfig().getBoolean(Config.NEVER_REPLACE_BEDROCK);
        // Run entity and border checks nearest first, stopping at the first
        // valid candidate instead of invoking hooks throughout the search cube.
        final List<Block> blocksNearby = getPossibleChestLocations(playerLoc.getLocation());
        sortBlocksByDistance(playerLoc, blocksNearby);
        for (Block block : blocksNearby) {
            if (protectBedrock && block.getType() == Material.BEDROCK) continue;
            if (canReplace(main, block) && matches(block, predicates)) return block;
        }

        // Keep the configured fallback to the death location where possible,
        // without overwriting protected bedrock or an existing death chest.
        if (!main.isOutsideOfNormalWorld(playerLoc) && (!protectBedrock || playerLoc.getType() != Material.BEDROCK)
                && canReplace(main, playerLoc) && matches(playerLoc, predicates)) {
            return playerLoc;
        }
        final List<Block> alternatives = getNonBedrockBlocks(playerLoc.getLocation());
        sortBlocksByDistance(playerLoc, alternatives);
        for (Block block : alternatives) {
            if (matches(block, predicates) && canReplace(main, block)) return block;
        }
        return null;
    }

    private static boolean canReplace(AngelChestMain main, Block block) {
        // Restoring block data alone cannot restore a container's inventory.
        return !main.isAngelChest(block) && (block.isEmpty() || !(block.getState() instanceof InventoryHolder));
    }

    private static boolean matches(Block block, Predicate<Block>[] predicates) {
        if (predicates == null) return true;
        for (Predicate<Block> predicate : predicates) {
            if (predicate != null && !predicate.test(block)) return false;
        }
        return true;
    }

    public static List<Block> getNonBedrockBlocks(final Location location) {
        final AngelChestMain main = AngelChestMain.getInstance();
        final int radius = main.getConfig().getInt(Config.MAX_RADIUS);
        final World world = location.getWorld();
        final int minY = Math.max(location.getBlockY() - radius, main.getWorldMinHeight(world) + 1);
        final int maxY = Math.min(location.getBlockY() + radius, main.getWorldMaxHeight(world) - 1);
        final List<Block> blocks = new ArrayList<>();
        for (int x = location.getBlockX() - radius; x <= location.getBlockX() + radius; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = location.getBlockZ() - radius; z <= location.getBlockZ() + radius; z++) {
                    final Block block = world.getBlockAt(x, y, z);
                    if (block.getType() != Material.BEDROCK) blocks.add(block);
                }
            }
        }
        return blocks;
    }

    @SafeVarargs
    public static List<Block> getPossibleChestLocations(final Location location, @Nullable final Predicate<Block>... predicates) {
        final AngelChestMain main = AngelChestMain.getInstance();
        final int radius = main.getConfig().getInt(Config.MAX_RADIUS);
        final World world = location.getWorld();
        final int headroom = Math.max(0, main.getConfig().getInt(Config.MINIMUM_AIR_ABOVE_CHEST));
        // Check the floor and headroom before looking up any blocks.
        final int minY = Math.max(location.getBlockY() - radius, main.getWorldMinHeight(world) + 1);
        final int maxY = Math.min(location.getBlockY() + radius, main.getWorldMaxHeight(world) - 1 - headroom);
        final List<Block> blocks = new ArrayList<>();
        // TODO: Start with death location. Continue if a location has been found.
        // Fixes problems with too high max-radius values and also avoids having to sort the list
        for (int x = location.getBlockX() - radius; x <= location.getBlockX() + radius; x++) {
            for (int y = minY; y <= maxY; y++) {
                zloop:
                for (int z = location.getBlockZ() - radius; z <= location.getBlockZ() + radius; z++) {
                    final Block block = world.getBlockAt(x, y, z);
                    if (!block.isEmpty() && !main.onlySpawnIn.contains(block.getType())) continue;
                    if (main.dontSpawnOn.contains(world.getBlockAt(x, y - 1, z).getType())) continue;
                    for (int i = 1; i <= headroom; i++) {
                        if (!world.getBlockAt(x, y + i, z).isEmpty()) continue zloop;
                    }
                    if (matches(block, predicates)) blocks.add(block);
                }
            }
        }
        return blocks;
    }

    public static List<Block> getPossibleTPLocations(final Location location, int radius) {
        if(main.debug) {
            main.debug("#### Getting Possible TP locations for " + location + " with radius " + radius);
            main.debug("  Original Block: " + location.getBlock());
        }
        if(radius > 50) radius = 50;
        final List<Block> blocks = new ArrayList<>();
        for (int x = location.getBlockX() - radius; x <= location.getBlockX() + radius; x++) {
            for (int y = location.getBlockY() - radius; y <= location.getBlockY() + radius; y++) {
                for (int z = location.getBlockZ() - radius; z <= location.getBlockZ() + radius; z++) {
                    final Block block = location.getWorld().getBlockAt(x, y, z);
                    if (isSafeSpot(block)) blocks.add(block);
                }
            }
        }
        return blocks;
    }

    @SuppressWarnings("SameParameterValue")
    static boolean isAboveLava(final Block block, final int height) {
        for (int i = 0; i < height; i++) {
            Material mat = block.getRelative(0, -i, 0).getType();
            if (mat == Material.LAVA) return true;

            // TODO: Does this work?
            if (mat.isSolid()) return false;
        }
        return false;
    }

    public static boolean isEmpty(final ItemStack[] items) {
        if (items == null) return true;
        return (items.length == 0);
    }

    private static final AngelChestMain main = AngelChestMain.getInstance();

    public static boolean isSafeSpot(final Block block) {

        //Block block = location.getBlock();

        /*if (location.getWorld().getEnvironment() == World.Environment.NETHER) {
            if (location.getBlockY() >= MAX_NETHER_HEIGHT) return false;
        }*/
        if (isAboveLava(block, 10)) {
            return false;
        }

        if (block.getY() <= AngelChestMain.getInstance().getWorldMinHeight(block.getWorld())) {
            return false;
        }

        if (block.getType().isOccluding()) {
            return false;
        }

        if (block.getType().isSolid()) {
            return false;
        }

        if (block.getRelative(0, -1, 0).getType().isSolid() || block.getRelative(0, -1, 0).getType() == Material.WATER) {
            return true;
        }

        return false;
    }

    public static void sortBlocksByDistance(final Block angelChestBlock, final List<Block> blocksNearby) {
        blocksNearby.sort((b1, b2) -> {
            if(b1.getLocation().getWorld() != angelChestBlock.getLocation().getWorld()) return 0;
            if(b2.getLocation().getWorld() != angelChestBlock.getLocation().getWorld()) return 0;

            final double dist1 = b1.getLocation().distanceSquared(angelChestBlock.getLocation());
            final double dist2 = b2.getLocation().distanceSquared(angelChestBlock.getLocation());
            return Double.compare(dist1, dist2);
        });
    }

    public static boolean spawnChance(final double chance) {
        final AngelChestMain main = AngelChestMain.getInstance();

        if (!Daddy_Stepsister.allows(PremiumFeatures.SPAWN_CHANCE)) {
            return true;
        }

        if (main.debug) main.debug("spawn chance = " + chance);
        if (chance >= 1.0) {
            if (main.debug) main.debug("chance >= 1.0, return true");
            return true;
        }
        final int chancePercent = (int) (chance * 100);
        final int random = new Random().nextInt(100); //Returns value between 0 and 99
        if (main.debug) main.debug("chancePercent = " + chancePercent);
        if (main.debug) main.debug("random = " + random);
        if (main.debug) main.debug("(random must be smaller or equal to chancePercent to succeed)");
        if (main.debug) main.debug("return " + (random <= chancePercent));
        return random <= chancePercent;
    }

    public static boolean tryToMergeInventories(final AngelChestMain main, final AngelChest source, final PlayerInventory dest) {
        final File file = main.logger.getLogFile(source.logfile);
        final Player player = (Player) dest.getHolder();
        final Consumer<ItemStack> taken = item -> main.logger.logItemTaken(player, item, file);

        final boolean autoEquip = !main.getConfig().getBoolean(Config.PROHIBIT_AUTO_EQUIP)
                || !Daddy_Stepsister.allows(PremiumFeatures.PROHIBIT_FAST_EQUIP);
        InventoryMergeUtils.merge(source.armorInv, dest.getArmorContents(), autoEquip, dest::setArmorContents, taken);
        InventoryMergeUtils.merge(source.storageInv, dest.getStorageContents(), true, dest::setStorageContents, taken);
        InventoryMergeUtils.merge(source.extraInv, dest.getExtraContents(), true, dest::setExtraContents, taken);

        // Only try general storage after reserving the player's original slots.
        InventoryMergeUtils.storeRemaining(source.armorInv, dest, taken);
        InventoryMergeUtils.storeRemaining(source.storageInv, dest, taken);
        InventoryMergeUtils.storeRemaining(source.extraInv, dest, taken);
        final ItemStack[] overflow = source.overflowInv.getContents();
        for (int i = 0; i < overflow.length; i++) {
            if (Utils.isEmpty(overflow[i])) continue;
            final int slot = i;
            InventoryMergeUtils.transfer(overflow[i], dest, remaining -> source.overflowInv.setItem(slot, remaining), taken);
        }
        if (!source.isEmpty()) return false;
        main.logger.logLastItemTaken(player, file);
        return true;
    }
}
