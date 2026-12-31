package de.jeff_media.angelchest.data;

import com.jeff_media.jefflib.ConfigUtils;
import com.jeff_media.jefflib.ParticleUtils;
import com.jeff_media.jefflib.data.tuples.Pair;
import de.jeff_media.angelchest.AngelChestBuilder;
import de.jeff_media.angelchest.AngelChestMain;
import de.jeff_media.angelchest.Compatibility;
import de.jeff_media.angelchest.config.ChestYaml;
import de.jeff_media.angelchest.config.Config;
import de.jeff_media.angelchest.config.Messages;
import de.jeff_media.angelchest.config.Permissions;
import de.jeff_media.angelchest.enums.EconomyStatus;
import de.jeff_media.angelchest.enums.PremiumFeatures;
import de.jeff_media.angelchest.gui.GUIHolder;
import de.jeff_media.angelchest.handlers.DeathMapManager;
import de.jeff_media.angelchest.handlers.GraveyardManager;
import de.jeff_media.angelchest.listeners.EnderCrystalListener;
import de.jeff_media.angelchest.listeners.GraveyardListener;
import de.jeff_media.angelchest.utils.*;
import de.jeff_media.customblocks.CustomBlock;
import de.jeff_media.customblocks.implentation.VanillaBlock;
import de.jeff_media.daddy.Daddy_Stepsister;
import io.papermc.lib.PaperLib;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;

/**
 * Represents an AngelChest including its content and all other relevant information
 */
public final class AngelChest implements de.jeff_media.angelchest.AngelChest {

    public AngelChest(AngelChestBuilder builder) {
        this.main = AngelChestMain.getInstance();
        this.owner = builder.owner();
        this.block = builder.block();
        this.suspendWhenOffline = builder.suspendWhenOffline();
        this.worldid = block.getWorld().getUID();
        this.uniqueId = UUID.randomUUID();
        this.logfile = builder.logFile() == null ? uniqueId + ".log" : builder.logFile();
        this.openedBy = new ArrayList<>();
        this.price = 0;
        this.isProtected = builder.isProtected();
        this.secondsLeft = builder.secondsLeft();

        this.unlockIn = builder.unlockIn();
        this.deathCause = DeathCause.fromDeathReason(builder.deathReason());
        this.blacklistedItems = new CopyOnWriteArrayList<>();
        this.created = System.currentTimeMillis();
        this.graveyard = GraveyardManager.fromBlock(block);
        //this.originalBlockData = Objects.requireNonNull(block.getBlockData(), "originalBlockData can't be null");


        if (secondsLeft <= 0) infinite = true;

        final String inventoryName = main.messages.ANGELCHEST_INVENTORY_NAME.replace("{player}", builder.ownerName());
        overflowInv = Bukkit.createInventory(null, MAX_INVENTORY_SIZE, inventoryName);


        armorInv = builder.armorInv();
        storageInv = builder.storageInv();
        extraInv = builder.extraInv();

        if(builder.consumer() != null) {
            builder.consumer().accept(this);
        }

    }


    private static final int MAX_INVENTORY_SIZE = 54;
    private static final int STORAGE_INVENTORY_SIZE = 36;
    public ItemStack[] armorInv;
    public boolean suspendWhenOffline = false;
    public List<ItemStack> blacklistedItems;
    public Block block;
    public long created;
    public DeathCause deathCause;
    public int experience = 0;
    public ItemStack[] extraInv;
    public Hologram hologram;
    public boolean infinite = false;
    public boolean isProtected;
    public int levels = 0;
    public String logfile;
    public AngelChestMain main;
    public List<String> openedBy;
    public Inventory overflowInv;
    public UUID owner;
    public UUID killer;
    public @Nullable Graveyard graveyard;
    public Collection<ItemStack> randomlyLostItems = null;
    public int secondsLeft;
    public ItemStack[] storageInv;
    public boolean success = true;
    public int unlockIn;
    public UUID worldid;
    double price = 0;
    public boolean isLooted = false;
    public UUID uniqueId;
    public CustomBlock customBlock;
    //public BlockData originalBlockData;
    //public UUID uuid = UUID.randomUUID();

    /**
     * Loads an AngelChest from a YAML file
     *
     * @param file File containing the AngelChest data
     */
    public @Nullable AngelChest(final File file) {
        main = AngelChestMain.getInstance();
        if (main.debug) main.debug("Creating AngelChest from file " + file.getName());
        Compatibility.removeOldDeathCause(file);
        final YamlConfiguration yaml;
        try {
            yaml = new YamlConfiguration();
            yaml.load(file);

        } catch (final Throwable t) {
            success = false;
            if (main.debug) {
                main.getLogger().warning("Could not load AngelChest file " + file.getName());
                t.printStackTrace();
            }
            return;
        }

        /*if(!yaml.contains(ChestYaml.OWNER_UUID)) {
            main.getLogger().warning("Could not load AngelChest file " + file.getName());
            success = false;
            return;
        }*/

        this.main = AngelChestMain.getInstance();
        this.owner = UUID.fromString(Objects.requireNonNull(yaml.getString(ChestYaml.OWNER_UUID)));
        this.levels = yaml.getInt(ChestYaml.EXP_LEVELS, 0);
        if(yaml.isSet(Config.SUSPEND_COUNTDOWN_OFFLINE_PLAYERS)) {
            this.suspendWhenOffline = yaml.getBoolean(Config.SUSPEND_COUNTDOWN_OFFLINE_PLAYERS);
        }
        this.isProtected = yaml.getBoolean(ChestYaml.IS_PROTECTED);
        this.secondsLeft = yaml.getInt(ChestYaml.SECONDS_LEFT);
        this.infinite = yaml.getBoolean(ChestYaml.IS_INFINITE, false);
        this.killer = yaml.isSet("killer") ? UUID.fromString(yaml.getString("killer")) : null;
        this.unlockIn = yaml.getInt("unlockIn", -1);
        this.price = yaml.getDouble(ChestYaml.PRICE, main.getConfig().getDouble(Config.PRICE));
        this.logfile = yaml.getString("logfile", null);
        this.created = yaml.getLong("created", 0);
        this.experience = yaml.getInt("experience",0);
        //this.originalBlockData = Bukkit.createBlockData(Objects.requireNonNull(yaml.getString("blockdata"/*, "minecraft:air"*/), "blockdata can't be null"));
        if(yaml.isString("uniqueId")) {
            this.uniqueId = UUID.fromString(yaml.getString("uniqueId"));
            // A failed save can leave both a live chest and an older snapshot.
            // A reload must never resurrect that snapshot over the live chest.
            if (main.angelChests.stream().anyMatch(active -> uniqueId.equals(active.uniqueId))) {
                archiveDuplicate(file.toPath());
                success = false;
                return;
            }
        } else {
            this.uniqueId = UUID.randomUUID();
        }

        if(yaml.isSet("graveyard")) {
            Graveyard yard = GraveyardManager.fromName(yaml.getString("graveyard"));
            if(yard == null) {
                main.getLogger().warning("AngelChest loaded in removed Graveyard " + yaml.getString("graveyard"));
            } else {
                this.graveyard = yard;
            }
        }

        if (yaml.isSet("deathCause")) {
            try {
                this.deathCause = DeathCause.deserialize(ConfigUtils.asMap(yaml.getConfigurationSection("deathCause")));
            } catch (Throwable ignored) {
                this.deathCause = new DeathCause(EntityDamageEvent.DamageCause.CUSTOM, "UNKNOWN");
            }
        } else {
            this.deathCause = new DeathCause(EntityDamageEvent.DamageCause.CUSTOM, "UNKNOWN");
        }

        if (yaml.contains("opened-by")) {
            this.openedBy = yaml.getStringList("opened-by");
        } else {
            openedBy = new ArrayList<>();
        }

        if(yaml.isSet("customblock")) {
            try {
                //this.customBlock = yaml.getObject("customblock", CustomBlock.class);
                ConfigurationSection section = yaml.getConfigurationSection("customblock");
                Map<String,Object> map = ConfigUtils.asMap(section);
                this.customBlock = Objects.requireNonNull(CustomBlock.deserialize(map), "customBlock can't be null");
            } catch (Exception exception) {
                main.getLogger().warning("Could not deserialize custom object used for this AngelChest - falling back to default material.");
                exception.printStackTrace();
                this.customBlock = new VanillaBlock(Material.CHEST); //main.getChestMaterial(this);
            }
        } else {
            main.getLogger().warning("No customblock set for chest " + this);
            this.customBlock = new VanillaBlock(Material.CHEST);
        }


        // Check if this is the current save format
        final int saveVersion = yaml.getInt(ChestYaml.SAVE_VERSION, 1);
        if (saveVersion == 1) {
            try {
                this.block = Objects.requireNonNull(yaml.getLocation(ChestYaml.LEGACY_BLOCK)).getBlock();
                this.worldid = block.getWorld().getUID();
            } catch (final Exception exception) {
                success = false;

                main.getLogger().warning("Failed to create AngelChest from file");
                exception.printStackTrace();

            }
            if (!success) return;
        } else {
            this.worldid = UUID.fromString(Objects.requireNonNull(yaml.getString(ChestYaml.WORLD_UID)));
            if (main.getServer().getWorld(worldid) == null) {
                success = false;
                if (main.debug)
                    main.debug("Failed to create AngelChest because no world with this id (" + worldid.toString() + ") could be found");
                return;
            }
            this.block = Objects.requireNonNull(main.getServer().getWorld(worldid)).getBlockAt(yaml.getInt(ChestYaml.BLOCK_X), yaml.getInt(ChestYaml.BLOCK_Y), yaml.getInt(ChestYaml.BLOCK_Z));
        }

        //String hologramText = String.format(plugin.messages.HOLOGRAM_TEXT, plugin.getServer().getPlayer(owner).getName());
        final String inventoryName = main.messages.ANGELCHEST_INVENTORY_NAME.replace("{player}", ownerName(owner));

        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            if (main.debug) main.debug("Chunk is not loaded, trying to load chunk async...");
            PaperLib.getChunkAtAsync(block.getLocation());
            if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                if (main.debug) main.debug("The chunk is still unloaded... Trying to load chunk synced...");
                block.getChunk().load();
                if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                    if (main.debug) main.debug("The chunk is still unloaded... creating the chest will probably fail.");
                }
            }
        }

        // Load OverflowInv
        final AngelChestHolder holder = new AngelChestHolder();
        overflowInv = Bukkit.createInventory(holder, MAX_INVENTORY_SIZE, inventoryName);
        holder.setInventory(overflowInv);
        loadInventory(yaml);

        createChest(block, owner);

        if (!file.delete()) {
            main.getLogger().severe("Could not remove AngelChest file " + file.getAbsolutePath());
        }

    }

    void loadInventory(final YamlConfiguration yaml) {
        // Pad shorter inventories and retain every slot from larger servers.
        armorInv = Objects.requireNonNull(yaml.getList("armorInv")).toArray(new ItemStack[4]);
        storageInv = Objects.requireNonNull(yaml.getList("storageInv")).toArray(new ItemStack[STORAGE_INVENTORY_SIZE]);
        extraInv = Objects.requireNonNull(yaml.getList("extraInv")).toArray(new ItemStack[1]);

        // Bukkit limits the overflow inventory to 54 slots. The preview and
        // fast loot can both recover additional items from the storage tail.
        ItemStack[] overflow = Objects.requireNonNull(yaml.getList("overflowInv")).toArray(new ItemStack[0]);
        int capacity = overflowInv.getSize();
        for (int i = 0; i < Math.min(capacity, overflow.length); i++) {
            if (overflow[i] != null) overflowInv.setItem(i, overflow[i]);
        }
        if (overflow.length > capacity) {
            int start = storageInv.length;
            storageInv = Arrays.copyOf(storageInv, start + overflow.length - capacity);
            System.arraycopy(overflow, capacity, storageInv, start, overflow.length - capacity);
        }
    }

    /**
     * Creates a new AngelChest
     *
     * @param player  Player that this AngelChest belongs to
     * @param block   Block where the AngelCcest should be created
     * @param logfile Name of the logfile for this AngelChest
     */
    public AngelChest(final Player player, final Block block, final String logfile, final DeathCause deathCause, final PlayerDeathEvent event) {

        main = AngelChestMain.getInstance();
        if (main.debug) main.debug("Creating AngelChest natively for player " + player.getName());

        this.main = AngelChestMain.getInstance();
        this.owner = player.getUniqueId();
        this.block = block;
        this.suspendWhenOffline = main.groupManager.getSuspendWhenOffline(player);
        this.worldid = block.getWorld().getUID();
        this.logfile = logfile;
        this.uniqueId = UUID.randomUUID();
        this.openedBy = new ArrayList<>();
        this.price = main.groupManager.getSpawnPricePerPlayer(player);
        this.isProtected = Objects.requireNonNull(main.getServer().getPlayer(owner)).hasPermission(Permissions.PROTECT);
        this.secondsLeft = main.groupManager.getDurationPerPlayer(main.getServer().getPlayer(owner));

        if(player.getKiller() != null && !player.getKiller().equals(player)) {
            int newDuration = main.groupManager.getPvpDurationPerPlayer(main.getServer().getPlayer(owner));
            main.debug("Adjusting secondsLeft for pvp death from " + secondsLeft + " to " + newDuration);
            this.secondsLeft = newDuration;
        }

        this.unlockIn = main.groupManager.getUnlockDurationPerPlayer(main.getServer().getPlayer(owner));
        this.deathCause = deathCause;
        this.blacklistedItems = new CopyOnWriteArrayList<>();
        this.created = System.currentTimeMillis();
        this.graveyard = GraveyardManager.fromBlock(block);
        //this.originalBlockData = Objects.requireNonNull(block.getBlockData(), "originalBlockData can't be null");

        if (player.getKiller() == null) {
            if (deathCause.isEnderCrystalDeath() && EnderCrystalListener.lastEnderCrystalKiller != null && !EnderCrystalListener.lastEnderCrystalKiller.equals(owner)) {
                this.killer = EnderCrystalListener.lastEnderCrystalKiller;
            } else {
                this.killer = null;
            }
        } else {
            this.killer = player.getKiller().getUniqueId();
        }


        if (secondsLeft <= 0) infinite = true;

        final String inventoryName = main.messages.ANGELCHEST_INVENTORY_NAME.replace("{player}", player.getName());
        overflowInv = Bukkit.createInventory(null, MAX_INVENTORY_SIZE, inventoryName);

        final PlayerInventory playerInventory = player.getInventory();

        // Remove curse of vanishing equipment and Minepacks backpacks
        LogUtils.debugBanner(new String[]{"PLAYER INVENTORY CONTENTS"});
        for (int i = 0; i < playerInventory.getSize(); i++) {
            if (Utils.isEmpty(playerInventory.getItem(i))) {
                continue;
            }
            final Pair<String,Boolean> isBlacklisted = main.isItemBlacklisted(playerInventory.getItem(i), i);
            if (isBlacklisted != null) {
                if (main.debug)
                    main.debug("Slot " + i + ": [BLACKLISTED: \"" + isBlacklisted.getFirst() + "\"] " + playerInventory.getItem(i) + "\n");
                if(isBlacklisted.getSecond()) {
                    main.debug("(The above item will be force-deleted from both inventory and drops list)");
                    int finalI = i;
                    event.getDrops().removeIf(drop -> {
                        if(drop.equals(playerInventory.getItem(finalI))) {
                            main.debug("  (Force delete successful");
                            return true;
                        }
                        return false;
                    });
                } else {
                    blacklistedItems.add(playerInventory.getItem(i));
                }
                playerInventory.clear(i);
            } else {
                if (main.debug) main.debug("Slot " + i + ": " + playerInventory.getItem(i) + "\n");
                if (toBeRemoved(playerInventory.getItem(i))) playerInventory.setItem(i, null);
            }
        }
        LogUtils.debugBanner(new String[]{"PLAYER INVENTORY CONTENTS END"});

        final int randomItemLoss = main.groupManager.getItemLossPerPlayer(player);
        if (randomItemLoss > 0) {
            if (Daddy_Stepsister.allows(PremiumFeatures.RANDOM_ITEM_LOSS)) {
                LogUtils.debugBanner(new String[]{"RANDOM ITEM LOSS"});
                if (main.debug) main.debug("Removed " + randomItemLoss + " item stacks randomly:");
                randomlyLostItems = InventoryUtils.removeRandomItemsFromInventory(playerInventory, randomItemLoss,player.getLocation(), main.getConfig().getBoolean(Config.RANDOM_ITEM_LOSS_SPLIT_STACKS), event.getDrops());
                for (final ItemStack lostItem : randomlyLostItems) {
                    if (main.debug) main.debug("randomly lost: " + lostItem.toString() + " [and dropped=" + main.getConfig().getBoolean(Config.RANDOM_ITEM_LOSS_DROP) + "]");
                }
                LogUtils.debugBanner(new String[]{"RANDOM ITEM LOSS END"});
            } else {
                main.getLogger().warning("You are using random-item-loss, which is only available in AngelChestPlus. See here: " + AngelChestMain.UPDATECHECKER_LINK_DOWNLOAD_PLUS);
            }
        }

        armorInv = playerInventory.getArmorContents();
        storageInv = playerInventory.getStorageContents();
        extraInv = playerInventory.getExtraContents();

        removeKeptItems();

        //this.originalCustomBlock = new PlacedCustomBlock(block); //main.getChestMaterial(this);
    }

    public @Nullable UUID getKiller() {
        return killer;
    }

    public void setKiller(final UUID killer) {
        this.killer = killer;
    }

    public int getNumberOfItems() {
        int items = 0;
        for (final ItemStack[] section : new ItemStack[][]{storageInv, armorInv, extraInv, overflowInv.getContents()}) {
            for (final ItemStack item : section) {
                if (!Utils.isEmpty(item)) items++;
            }
        }
        return items;
    }

    @Nullable
    public Graveyard getGraveyard() {
        return graveyard;
    }

    public void createChest() {
        createChest(block, owner);
    }

    public void createChest(final Block block, final UUID uuid) {
        createChest(block, uuid, true);
    }

    /**
     * Sets the block at the location to the correct material
     *
     * @param block The block where the AngelChest is spawned
     * @param uuid  The owner's UUID (to correctly set player heads)
     */
    public void createChest(final Block block, final UUID uuid, final boolean createHologram) {
//        if(!createHologram) {
//            main.debug(" Warning: createHologram is false, although createChest calls destroyChest first. Ignoring createHologram=false");
//        }
        main.debug("Creating Chest: " + this);
//        try {
//            this.destroyChest(block, false);
//        }catch (Throwable ignored) { }
//        if(this.customBlock != null) {
//            this.customBlock.setBlock(block);
//            main.debug("  Removing old custom block: " + customBlock);
//            this.customBlock.remove();
//        }
        this.customBlock = main.getChestMaterial(this);

        if (main.debug)
            main.debug("  Attempting to create chest with material " + customBlock + " at " + block.getLocation());
        main.debug("Old Blockdata: " + block.getBlockData().getAsString());
        this.customBlock.place(block, Bukkit.getOfflinePlayer(uuid));
        main.debug("New Blockdata: " + block.getBlockData().getAsString());
        if(main.debug)
            main.debug("  Chest created. Original Block Data: " + customBlock.getOriginalBlockData());
        //System.out.println("Chest created: " + originalCustomBlock);
        if (createHologram) {
            createHologram(block, uuid);
        }
        if(graveyard != null) {

            GraveyardListener.update(block);
        }
    }

    /**
     * Creates the hologram above the AngelChest
     *
     * @param block Block where the hologram should be spawned
     * @param uuid  Owner of this AngelChest
     */
    public void createHologram(final Block block, final UUID uuid) {
        String hologramText = main.messages.HOLOGRAM_TEXT;

        Graveyard graveyard = GraveyardManager.fromBlock(block);
        if(graveyard != null) {
            if(graveyard.hasCustomHologram()) {
                hologramText = ChatColor.translateAlternateColorCodes('&',graveyard.getCustomHologram());
            }
        }

        hologramText = hologramText.replace("{player}", ownerName(uuid)).replace("{deathcause}", deathCause.getText());
        hologram = new Hologram(block, hologramText, this);
    }

    public void destroy(boolean refund, boolean expired) {
        destroy(refund, expired, false);
    }
    /**
     * Removes the Block from the world. Attempts to load the chunk first.
     *
     * @param refund Whether the owner should get the price back they paid to have the chest spawned.
     */
    public void destroy(final boolean refund, final boolean expired, boolean preventDrops) {
        if (main.debug) main.debug("Destroying AngelChest");

        // Fix players looting already removed chests
        for(Player viewer : Bukkit.getOnlinePlayers()) {
            if(viewer.getOpenInventory().getTopInventory().getHolder() instanceof GUIHolder) {
                GUIHolder holder = (GUIHolder) viewer.getOpenInventory().getTopInventory().getHolder();
                if(holder.getAngelChest() == this) {
                    viewer.closeInventory();
                }
            }
        }

        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            if (main.debug) main.debug("Chunk is not loaded, trying to load chunk async...");
            PaperLib.getChunkAtAsync(block.getLocation());
            if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                if (main.debug) main.debug("The chunk is still unloaded... Trying to load chunk synced...");
                block.getChunk().load();
                if (main.debug && !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                    main.debug("The chunk is still unloaded... destroying the chest will probably fail.");
                }
            }
        }

        try {
            destroyChest(block);
        } catch (Throwable debug) {
            if (main.verbose) {
                main.verbose("Error while destroying AngelChest");
                debug.printStackTrace();
            }
        }

        try {
            hologram.destroy();
        } catch (Throwable debug) {
            if (main.verbose) {
                main.verbose("Error while destroying hologram");
                debug.printStackTrace();
            }
        }

        try {
            main.angelChests.remove(this);
        } catch (Throwable debug) {
            if (main.verbose) {
                main.verbose("Error while removing AngelChest from list");
                debug.printStackTrace();
            }
        }

//        if (!main.isAngelChest(block)) {
//            //System.out.println("Couldnt remove chest physically although it should be a chest");
//            return;
//        }

        //System.out.println("Removing chest physically now");

        //System.out.println("Before removal: " + block);
        // remove the physical chest


        //System.out.println("After removal: " + block);

        //main.guiManager.

        // drop contents
        main.debug("Drop Contents: " + main.getConfig().getBoolean(Config.DROP_CONTENTS));
        main.debug("Expired: " + expired);
        main.debug("Prevent drops: " + preventDrops);
        if((main.getConfig().getBoolean(Config.DROP_CONTENTS) || !expired) && !preventDrops) {
            main.debug("That means, dropping contents now");
            dropContents();
        }

        if (refund && main.getConfig().getBoolean(Config.REFUND_EXPIRED_CHESTS) && price > 0) {
            CommandUtils.payMoney(Bukkit.getOfflinePlayer(owner), price, "AngelChest expired");
        }

        final int currentChestId = AngelChestUtils.getAllAngelChestsFromPlayer(Bukkit.getOfflinePlayer(owner)).indexOf(this) + 1;
        final Player player = Bukkit.getPlayer(owner);
        if (player != null && player.isOnline()) {
            Bukkit.getScheduler().scheduleSyncDelayedTask(main, () -> main.guiManager.updateGUI(player, currentChestId), 1L);
        }

    }

    public void dropContents() {
        main.debug("AngelChest " + this + " is dropping its contents now");
        Utils.dropItems(block, armorInv);
        armorInv = new ItemStack[4];
        Utils.dropItems(block, storageInv);
        storageInv = new ItemStack[36];
        Utils.dropItems(block, extraInv);
        extraInv = new ItemStack[1];
        Utils.dropItems(block, overflowInv.getContents());
        overflowInv.clear();

        if (experience > 0) {
            Utils.dropExp(block, experience);
        }
        experience = 0;
    }

    public void destroyChest(Block block) {
        destroyChest(block, true);
    }

    /**
     * Removes the chest block from the world and displays explosion particles.
     *
     * @param block Block where the AngelChest was spawned
     */
    public void destroyChest(final Block block, boolean particles) {
        this.customBlock.setBlock(block);
        if (main.debug) main.debug("Destroying chest at " + block.getLocation() + ": " + this);
        if(particles) {
            Objects.requireNonNull(block.getLocation().getWorld()).spawnParticle(ParticleUtils.PARTICLE_EXPLOSION_NORMAL, block.getLocation(), 1);
        }
        if(hologram != null) {
            hologram.destroy();
        }
        Graveyard graveyard = GraveyardManager.fromBlock(block);

        CustomBlock shouldBe = main.getChestMaterial(this);
        Material shouldBeMat = shouldBe.getMaterial();
        Material isMat = block.getType();

        boolean dontTouchBlock = false;
        if(!isMat.equals(shouldBeMat)) {
            main.debug("AngelChest#destroyChest: Material of this chest is not the expected material. Expected " + shouldBeMat + ", is "+ isMat + ". CustomBlock should be: " + shouldBe);
            if(!main.getConfig().getBoolean(Config.ALWAYS_RESET_BLOCK_TO_ORIGINAL)) {
                dontTouchBlock = true;
            }
        }

        if(customBlock != null) {
            if(!dontTouchBlock) {
                main.debug("AngelChest#destroyChest: Removing custom block: " + customBlock);
                customBlock.remove(false);
                main.debug("AngelChest#destroyChest: After removing custom block: " + customBlock);
            } else {
                main.debug("Not setting block back to original because always-reset-block-to-original is false");
            }
        } else {
            throw new IllegalStateException("CustomBlock is null");
        }
        if(graveyard != null) {

            GraveyardListener.update(block);
        }
    }

    @Override
    public ItemStack[] getArmorInv() {
        return armorInv;
    }

    @Override
    public void setArmorInv(final ItemStack[] armorInv) {
        if (armorInv.length != 4) {
            throw new IllegalArgumentException("Armor inventory must be an array of exactly 4 ItemStacks.");
        }
        this.armorInv = armorInv;
    }

    @Override
    public Block getBlock() {
        return block;
    }

    @Override
    public long getCreated() {
        return created;
    }

    @Override
    public int getExperience() {
        return experience;
    }

    @Override
    public void setExperience(final int experience) {
        this.experience = experience;
    }

    /**
     * Returns the filename where this AngelChest is saved
     *
     * @return filename for this AngelChest
     */
    public String getFileName() {
        String pattern = main.getConfig().getString(Config.CHEST_FILENAME);
        if (pattern.contains("{player}")) pattern = pattern.replace("{player}", ownerName(owner));
        return pattern.replace("{world}", block.getWorld().getName()).replace("{uuid}", owner.toString())
                .replace("{x}", String.valueOf(block.getX())).replace("{y}", String.valueOf(block.getY()))
                .replace("{z}", String.valueOf(block.getZ()));
    }

    private String ownerName(UUID id) {
        return Objects.toString(main.getServer().getOfflinePlayer(id).getName(), id.toString());
    }

    @Override
    public ItemStack getOffhandItem() {
        return extraInv.length == 0 ? null : extraInv[0];
    }

    @Override
    public void setOffhandItem(final ItemStack extraInv) {
        if (this.extraInv.length == 0) this.extraInv = new ItemStack[1];
        this.extraInv[0] = extraInv;
    }

    @Override
    public List<OfflinePlayer> getOpenedBy() {
        final List<OfflinePlayer> players = new ArrayList<>();
        for (final String uuid : openedBy) {
            players.add(Bukkit.getOfflinePlayer(UUID.fromString(uuid)));
        }
        return players;
    }

    @Override
    public OfflinePlayer getPlayer() {
        return Bukkit.getOfflinePlayer(owner);
    }

    @Override
    public int getSecondsLeft() {
        return secondsLeft;
    }

    @Override
    public void setSecondsLeft(final int secondsLeft) {
        this.secondsLeft = secondsLeft;
    }

    @Override
    public ItemStack[] getStorageInv() {
        return storageInv;
    }

    @Override
    public void setStorageInv(final ItemStack[] storageInv) {
        if (storageInv.length != STORAGE_INVENTORY_SIZE) {
            throw new IllegalArgumentException("Storage inventory must be an array of exactly 36 ItemStacks.");
        }
        this.storageInv = storageInv;
    }

    @Override
    public int getUnlockIn() {
        return unlockIn;
    }

    @Override
    public void setUnlockIn(final int unlockIn) {
        this.unlockIn = unlockIn;
    }

    @Override
    public World getWorld() {
        return Bukkit.getWorld(worldid);
    }

    /**
     * Attempts to charge the player for opening the chest. Each player will only be charged once per chest.
     *
     * @param player The player that attempted to open the chest
     * @return true if the player successfully paid now or has already paid, otherwise false
     */
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean hasPaidForOpening(final Player player) {
        if (main.debug) main.debug("Checking whether " + player + " already paid to open this chest...");
        if (openedBy.contains(player.getUniqueId().toString())) {
            if (main.debug) main.debug("Yes, they did!");
            return true;
        }
        final double price = main.groupManager.getOpenPricePerPlayer(player);
        final ItemStack priceItem = main.getItemManager().getItem(main.getConfig().getString(Config.PRICE_OPEN));
        if (main.debug) main.debug("No, they didn't... It will cost " + price);
        main.logger.logPaidForChest(player, price, main.logger.getLogFile(logfile));
        if (CommandUtils.hasEnoughMoney(player, price, priceItem, main.messages.MSG_NOT_ENOUGH_MONEY, main.messages.MSG_HAS_NO_ITEM, "AngelChest opened")) {
            openedBy.add(player.getUniqueId().toString());
            if (main.economyStatus == EconomyStatus.ACTIVE) {
                if (price > 0) {
                    Messages.send(player, main.messages.MSG_PAID_OPEN
                            .replace("{price}", main.getCurrencyFormatter().format(price))
                            .replace("{currency}", CommandUtils.getCurrency(price)));
                }
            }
            return true;
        }
        //Messages.send(player, main.messages.MSG_NOT_ENOUGH_MONEY);
        return false;
    }

    /**
     * Checks whether this AngelChest has been completely looted
     *
     * @return true when AngelChest is empty, otherwise false
     */
    @Override
    public boolean isEmpty() {
        return experience <= 0 && getNumberOfItems() == 0;
    }

    @Override
    public boolean isInfinite() {
        return infinite;
    }

    @Override
    public void setInfinite(final boolean isInfinite) {
        this.infinite = isInfinite;
    }

    @Override
    public boolean isProtected() {
        return isProtected;
    }

    @Override
    public void setProtected(final boolean aProtected) {
        isProtected = aProtected;
    }

    /**
     * Removes this AngelChest from the memory
     */
    public void remove() {
        if (main.debug) main.debug("Removing AngelChest");
        DeathMapManager.removeDeathMap(this);
        main.angelChests.remove(this);
    }

    /**
     * Removes all items that the player kept on death, and all other items that should not
     * appear in the chest (e.g. curse of vanishing, soulbound items, ...)
     */
    private void removeKeptItems() {

        for (int i = 0; i < armorInv.length; i++) {
            if (main.genericHooks.keepOnDeath(armorInv[i]) || main.genericHooks.removeOnDeath(armorInv[i])) {
                armorInv[i] = null;
            }
        }
        for (int i = 0; i < storageInv.length; i++) {
            if (main.genericHooks.keepOnDeath(storageInv[i]) || main.genericHooks.removeOnDeath(storageInv[i])) {
                storageInv[i] = null;
            }
        }
        for (int i = 0; i < extraInv.length; i++) {
            if (main.genericHooks.keepOnDeath(extraInv[i]) || main.genericHooks.removeOnDeath(extraInv[i])) {
                extraInv[i] = null;
            }
        }
    }

    /**
     * Saves the AngelChest to a yaml file.
     *
     * @param removeChest Whether to also remove the AngelChest from the world
     * @return File where the AngelChest has been saved to
     */
    public File saveToFile(final boolean removeChest) {
        if (uniqueId == null) uniqueId = UUID.randomUUID();
        final File yamlFile;
        final YamlConfiguration yaml = new YamlConfiguration();
        yaml.set(ChestYaml.SAVE_VERSION, 2);
        yaml.set("uniqueId", uniqueId.toString());

        yaml.set(Config.SUSPEND_COUNTDOWN_OFFLINE_PLAYERS, suspendWhenOffline);

        // We are not using block objects to avoid problems with unloaded or removed worlds
        yaml.set(ChestYaml.WORLD_UID, Objects.requireNonNull(block.getLocation().getWorld()).getUID().toString());
        yaml.set(ChestYaml.BLOCK_X, block.getX());
        yaml.set(ChestYaml.BLOCK_Y, block.getY());
        yaml.set(ChestYaml.BLOCK_Z, block.getZ());

        yaml.set(ChestYaml.IS_INFINITE, infinite);
        yaml.set(ChestYaml.OWNER_UUID, owner.toString());
        yaml.set(ChestYaml.IS_PROTECTED, isProtected);
        yaml.set(ChestYaml.SECONDS_LEFT, secondsLeft);
        yaml.set("unlockIn", unlockIn);
        yaml.set("created", created);
        if (killer != null) yaml.set("killer", killer.toString());
        yaml.set("experience", experience);
        yaml.set(ChestYaml.EXP_LEVELS, levels);
        yaml.set(ChestYaml.PRICE, price);
        yaml.set("graveyard",graveyard == null ? null : graveyard.getName());

        yaml.set("customblock",customBlock.serialize());


        yaml.set("deathCause", deathCause.serialize());
        yaml.set("opened-by", openedBy);
        yaml.set("logfile", logfile);
        yaml.set("storageInv", storageInv);
        yaml.set("armorInv", armorInv);
        yaml.set("extraInv", extraInv);
        yaml.set("overflowInv", overflowInv.getContents());

        try {
            yamlFile = snapshotFile();
            writeSnapshot(yaml, yamlFile.toPath());
        } catch (final IOException e) {
            throw new UncheckedIOException("Could not save AngelChest " + uniqueId, e);
        }
        if (removeChest) {
            // The snapshot is now authoritative, even if world cleanup fails.
            try {
                customBlock.remove();
            } catch (RuntimeException e) {
                main.getLogger().log(Level.WARNING, "Could not remove saved chest block " + uniqueId, e);
            }
            if (hologram != null) {
                try {
                    hologram.destroy();
                } catch (RuntimeException e) {
                    main.getLogger().log(Level.WARNING, "Could not remove saved chest hologram " + uniqueId, e);
                }
            }
        }
        return yamlFile;
    }

    private File snapshotFile() throws IOException {
        final File directory = new File(main.getDataFolder(), "angelchests");
        final File preferred = new File(directory, getFileName());
        final File alternate = new File(directory, uniqueId + ".yml");
        // A configured filename can omit the coordinates, and an unloaded
        // world's save may already occupy that name. Only replace our own file.
        if (alternate.isFile() && isOwnSnapshot(alternate)) return alternate;
        if (!preferred.exists() || (preferred.isFile() && isOwnSnapshot(preferred))) return preferred;
        if (alternate.exists()) throw new IOException("Conflicting AngelChest files " + preferred + " and " + alternate);
        return alternate;
    }

    private boolean isOwnSnapshot(File file) throws IOException {
        final YamlConfiguration existing = new YamlConfiguration();
        try {
            existing.load(file);
        } catch (InvalidConfigurationException invalid) {
            return false;
        }
        return uniqueId.toString().equals(existing.getString("uniqueId"));
    }

    private void archiveDuplicate(Path file) {
        try {
            Path archive = Files.createDirectories(file.getParent().resolve(".duplicates"));
            Path saved = Files.move(file, archive.resolve(uniqueId + "-" + UUID.randomUUID() + ".yml"));
            main.getLogger().warning("Skipped a duplicate snapshot of an active AngelChest. Preserved it at " + saved);
        } catch (IOException failure) {
            main.getLogger().log(Level.SEVERE, "Could not archive duplicate AngelChest snapshot " + file, failure);
        }
    }

    static void writeSnapshot(YamlConfiguration yaml, Path target) throws IOException {
        // The loader treats every regular file in the chest directory as a
        // chest. Keep incomplete writes out of that directory's file list.
        Path staging = Files.createDirectories(target.getParent().resolve(".pending"));
        Path pending = Files.createTempFile(staging, "chest-", ".tmp");
        try {
            yaml.save(pending.toFile());
            try {
                Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

//    public void scheduleBlockChange() {
//        scheduleBlockChange(true, 0);
//    }

//    public void scheduleBlockChange(final boolean firstTry, int tryCount) {
//        tryCount++;
//        if (firstTry) {
//            if (main.debug) main.debug("scheduleBlockChange: " + block.toString());
//        }
//        // TODO: leftover
//        /*if (main.chestMaterial == main.chestMaterialUnlocked) {
//            if (main.debug) main.debug("scheduleBlockChange abort: matching materials");
//            return;
//        }*/
//        final int x = block.getX();
//        final int z = block.getZ();
//
//        if (!block.getWorld().isChunkLoaded(x >> 4, z >> 4) && tryCount <= 20) {
//            if (firstTry) {
//                if (main.debug)
//                    main.debug("Tried to change block for chest in unloaded chunk because of unlocking, will do so once chunk is loaded.");
//            }
//            int finalTryCount = tryCount;
//            Bukkit.getScheduler().scheduleSyncDelayedTask(main, () -> scheduleBlockChange(false, finalTryCount), 1L);
//        } else {
//            if (main.debug) main.debug("Changed block for chest because of unlocking.");
//            main.debug("1 Old Blockdata: " + customBlock.getOriginalBlockData().getAsString());
//            destroyChest(block, false);
//            main.debug("2 Inbetween Old Blockdata: " + customBlock.getOriginalBlockData().getAsString());
//            createChest(block, owner, true);
//            main.debug("3 New old Blockdata: " + customBlock.getOriginalBlockData().getAsString());
//        }
//
//    }

    /**
     * Checks whether this item should be removed from the inventory
     *
     * @param item The item to check
     * @return true when this item should be removed, otherwise false
     */
    private boolean toBeRemoved(final ItemStack item) {
        if (item == null) return false;
        if (main.getConfig().getBoolean(Config.REMOVE_CURSE_OF_VANISHING) && item.getEnchantments().containsKey(Enchantment.VANISHING_CURSE)) {
            return true;
        }
        if (main.getConfig().getBoolean(Config.REMOVE_CURSE_OF_BINDING) && item.getEnchantments().containsKey(Enchantment.BINDING_CURSE)) {
            return true;
        }
        if (main.minepacksHook.isMinepacksBackpack(item)) {
            return true;
        }

        return false;
    }

    /*@Override
    public String toString() {
        return "AngelChest{block=" + block.toString() + ",owner=" + owner.toString() + "}";
    }*/

    @Override
    public String toString() {
        return "AngelChest{" +
                "block=" + block +
                ", customBlock: " + customBlock +
                ", created=" + created +
                ", deathCause=" + deathCause +
                ", infinite=" + infinite +
                ", isProtected=" + isProtected +
                ", openedBy=" + openedBy +
                ", owner=" + owner +
                ", secondsLeft=" + secondsLeft +
                ", unlockIn=" + unlockIn +
                ", worldid=" + worldid +
                '}';
    }

    /**
     * Unlocks this AngelChest for ALL players.
     */
    public void unlock() {
        destroyChest(block, false);
//        if(customBlock != null) {
//            customBlock.remove();
//        }
        this.isProtected = false;
        createChest();
        //main.getChestMaterial(this).place(block,getPlayer());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AngelChest that = (AngelChest) o;
        return created == that.created && Objects.equals(block.getLocation(), that.block.getLocation()) && Objects.equals(owner, that.owner) && Objects.equals(killer, that.killer) && Objects.equals(worldid, that.worldid);
    }

    @Override
    public int hashCode() {
        return Objects.hash(block.getLocation(), created, owner, killer, worldid);
    }
}
