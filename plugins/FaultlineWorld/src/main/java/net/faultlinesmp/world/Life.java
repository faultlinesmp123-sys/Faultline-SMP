package net.faultlinesmp.world;

import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.spawner.SpawnerEntry;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityCombustByBlockEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.LootTables;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * The Faultline overworld at runtime: protection (pyramids, admin cores), loot + spawner mobs in freshly generated
 * structures, the pitch-black abyss and its music, the holes down to the Dark Ocean, the Inferno Forest (mobs day and
 * night that never burn), the burning Wasteland and its acid rain (the Umbrella keeps you dry), the Fibers (rare
 * elites, the wild Queen Spider 5%, her servants, the Zombie Giant 1%), the Mire's crowds and the illager cities.
 */
final class Life implements Listener {
    final FaultlineWorld plugin;
    final Random random = new Random();
    final List<BukkitTask> tasks = new ArrayList<>();
    final Set<UUID> abyssMusic = new HashSet<>();
    final Set<UUID> wasteMusic = new HashSet<>();
    final Map<UUID, Long> musicAt = new HashMap<>();
    final NamespacedKey extraKey;
    final NamespacedKey filledKey;
    final Set<UUID> falling = new HashSet<>();
    final Set<UUID> wasteRain = new HashSet<>();
    final Map<Long, Long> cityWaveAt = new HashMap<>(), cityEvokerAt = new HashMap<>();
    final NamespacedKey umbrellaKey = new NamespacedKey("faultlineitems", "umbrella");
    final Giants giants;

    Life(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.extraKey = new NamespacedKey(plugin, "extra_spawn");
        this.filledKey = new NamespacedKey(plugin, "filled");
        this.giants = new Giants(plugin);
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::second, 40, 20));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::spawns, 100, 100));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, this::rare, 1200, 1200));
        tasks.add(Bukkit.getScheduler().runTaskTimer(plugin, giants::tick, 1, 1));
        Bukkit.getPluginManager().registerEvents(giants, plugin);
    }

    void stop() { for (BukkitTask t : tasks) t.cancel(); giants.removeAll(); }

    World main() { return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0); }

    boolean ours(World w) { return w != null && w.getGenerator() instanceof WorldGen; }

    Terrain terrain(World w) { return plugin.gen.terrain(w); }

    /** Where a player is: the surface biome or the underground one. */
    B where(Location l) {
        Terrain t = terrain(l.getWorld());
        Terrain.Col c = t.column(l.getBlockX(), l.getBlockZ());
        B u = t.underground(l.getBlockX(), l.getBlockY(), l.getBlockZ(), c);
        if (u == null && l.getBlockY() < c.surface - 14 && !c.sea) return null;   // ordinary caves
        return u != null ? u : c.biome;
    }

    static boolean survival(Player p) { return p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE; }

    // ------------------------------------------------------------------ protection

    /** Pyramids are open to everyone (owner's call): only `protect.pyramids-locked: true` locks them again. The old
     *  `protect.pyramids` key (true in every server config) is ignored on purpose. */
    boolean protectedAt(Block b) {
        if (!ours(b.getWorld())) return false;
        Terrain t = terrain(b.getWorld());
        return plugin.getConfig().getBoolean("protect.pyramids-locked", false) && Structures.inPyramid(t, b.getX(), b.getY(), b.getZ())
                || plugin.getConfig().getBoolean("protect.cores", true) && Structures.inCore(t, b.getX(), b.getY(), b.getZ());
    }

    boolean exempt(Player p) { return p.getGameMode() == GameMode.CREATIVE && p.hasPermission("faultlineworld.build"); }

    // ---------------------------------------------------------------- vanilla structure searches
    /** Crash audit: vanilla searches the world for a structure in several places, and on this world that goes through
     *  TerraformGenerator's own locator, which can run 30+ s on the main thread (the watchdog dump). Each one is stopped here:
     *  a fed dolphin swimming to treasure, a thrown eye of ender, /locate structure|biome. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onFeedDolphin(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Dolphin) || !ours(e.getRightClicked().getWorld())) return;
        org.bukkit.inventory.ItemStack it = e.getPlayer().getInventory().getItem(e.getHand());
        if (it == null || !Tag.ITEMS_FISHES.isTagged(it.getType())) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Dolphins here don't lead you to treasure.", net.kyori.adventure.text.format.NamedTextColor.GRAY));
    }

    /** Until the new datapack is loaded (one more restart), a cartographer levelling up rolls an explorer-map trade = the same
     *  world search. Nobody trades with cartographers until then. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCartographer(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        if (!FaultlineWorld.DATAPACK_PENDING || !(e.getRightClicked() instanceof Villager v) || v.getProfession() != Villager.Profession.CARTOGRAPHER) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("§7Cartographers are closed until the server restarts once more (a world update).");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDolphinsLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
        if (!ours(e.getWorld())) return;
        for (Entity en : e.getEntities()) if (en instanceof Dolphin d) {
            try { if (d.hasFish()) d.setHasFish(false); } catch (RuntimeException | LinkageError ignored) { }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onEnderEye(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getItem() == null || e.getItem().getType() != Material.ENDER_EYE || !ours(e.getPlayer().getWorld())) return;
        var a = e.getAction();
        if (a != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && a != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        if (e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.END_PORTAL_FRAME) return; // filling a frame is fine
        e.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        if (a == org.bukkit.event.block.Action.RIGHT_CLICK_AIR) e.setCancelled(true);
        e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("The eye won't fly in this world.", net.kyori.adventure.text.format.NamedTextColor.GRAY));
    }

    private static boolean locateCommand(String line) {
        String l = line.trim().toLowerCase(Locale.ROOT);
        if (l.startsWith("/")) l = l.substring(1);
        String[] w = l.split("\\s+");
        if (w.length < 2) return false;
        String cmd = w[0].replace("minecraft:", "");
        if (cmd.equals("execute")) return l.contains(" run locate ") || l.contains(" run minecraft:locate ");
        return cmd.equals("locate") && (w[1].equals("structure") || w[1].equals("biome"));
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onLocate(org.bukkit.event.player.PlayerCommandPreprocessEvent e) {
        if (!locateCommand(e.getMessage()) || !ours(e.getPlayer().getWorld())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage("§c/locate structure|biome is off in this world: it freezes the server (TerraformGenerator searches the whole world). Use /fworld tp for our places.");
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onLocateConsole(org.bukkit.event.server.ServerCommandEvent e) {
        if (!locateCommand("/" + e.getCommand())) return;
        e.setCancelled(true);
        e.getSender().sendMessage("/locate structure|biome is off: it freezes the server on the TerraformGenerator world.");
    }

    // ---------------------------------------------------------------- no explorer maps
    /** The live server froze: an explorer / treasure map (shipwreck, ocean ruin, abandoned camp chests) made TerraformGenerator
     *  search the whole world for its structure on the main thread. The datapack drops those maps from the vanilla tables; until it
     *  is loaded (and for chests already in old chunks) their loot table is swapped for one with no map, before anything opens them. */
    private static final Map<String, LootTables> MAP_TABLES = Map.of(
            "chests/shipwreck_map", LootTables.SHIPWRECK_SUPPLY,
            "chests/underwater_ruin_big", LootTables.SHIPWRECK_SUPPLY,
            "chests/underwater_ruin_small", LootTables.SHIPWRECK_SUPPLY,
            "chests/abandoned_camp_common_chest", LootTables.SHIPWRECK_SUPPLY,
            "chests/abandoned_camp_secret_chest", LootTables.SHIPWRECK_TREASURE);

    private static boolean noMap(BlockState st) {
        if (!(st instanceof org.bukkit.loot.Lootable l)) return false;
        LootTable t = l.getLootTable();
        if (t == null || !"minecraft".equals(t.getKey().getNamespace())) return false;
        LootTables to = MAP_TABLES.get(t.getKey().getKey());
        if (to == null) return false;
        long seed = l.getSeed();
        l.setLootTable(to.getLootTable(), seed);
        st.update(true, false);
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMapChunk(ChunkLoadEvent e) {
        try {
            for (BlockState st : e.getChunk().getTileEntities(b -> {
                Material m = b.getType();
                return m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL;
            }, true)) noMap(st);
        } catch (RuntimeException | LinkageError ignored) { }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMapOpen(org.bukkit.event.player.PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null || e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Material m = b.getType();
        if (m != Material.CHEST && m != Material.TRAPPED_CHEST && m != Material.BARREL) return;
        try { noMap(b.getState()); } catch (RuntimeException | LinkageError ignored) { }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMapBreak(BlockBreakEvent e) {
        Material m = e.getBlock().getType();
        if (m != Material.CHEST && m != Material.TRAPPED_CHEST && m != Material.BARREL) return;
        try { noMap(e.getBlock().getState()); } catch (RuntimeException | LinkageError ignored) { }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (exempt(e.getPlayer()) || !protectedAt(e.getBlock())) return;
        Material m = e.getBlock().getType();
        // the loot inside can be taken; the building can't be broken
        if (m == Material.CHEST || m == Material.DECORATED_POT || m == Material.COBWEB || m == Material.SPAWNER || m == Material.TRIAL_SPAWNER) {
            if (m == Material.CHEST || m == Material.DECORATED_POT || m == Material.COBWEB) return;
        }
        e.setCancelled(true);
        e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("The ancient stone won't break.", net.kyori.adventure.text.format.NamedTextColor.GOLD));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (exempt(e.getPlayer()) || !protectedAt(e.getBlock())) return;
        if (e.getBlock().getType() == Material.TORCH || e.getBlock().getType() == Material.WALL_TORCH) return;  // light your way through the maze
        e.setCancelled(true);
    }

    /** AUDIT: buckets (flooding the maze, lava) and mobs that change blocks (Withers, endermen, ravagers) were missed. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(org.bukkit.event.player.PlayerBucketEmptyEvent e) {
        if (!exempt(e.getPlayer()) && protectedAt(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(org.bukkit.event.player.PlayerBucketFillEvent e) {
        if (!exempt(e.getPlayer()) && protectedAt(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMobChange(org.bukkit.event.entity.EntityChangeBlockEvent e) {
        if (e.getEntity() instanceof Player || e.getEntity() instanceof FallingBlock) return;
        if (protectedAt(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(this::protectedAt); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(this::protectedAt); }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (protectedAt(b)) { e.setCancelled(true); return; } }

    @EventHandler(ignoreCancelled = true)
    public void onPistonBack(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (protectedAt(b)) { e.setCancelled(true); return; } }

    /**
     * AUDIT: vanilla structures (villages, mineshafts, strongholds, trial chambers, ancient cities...) don't know our builds are
     * there. One whose box touches a faction build, a pyramid (incl. its underworld) or an admin core isn't generated, so no
     * mineshaft cuts a way through the maze and no village lands in a castle. Async event: only pure maths here.
     */
    @EventHandler(ignoreCancelled = true)
    public void onStructure(org.bukkit.event.world.AsyncStructureSpawnEvent e) {
        try {
            if (!ours(e.getWorld())) return;
            org.bukkit.util.BoundingBox bb = e.getBoundingBox();
            if (bb == null) return;
            Terrain t = terrain(e.getWorld());
            // by FOOTPRINT, at any height (a jungle temple had landed on a shrine's roof: vanilla sets a structure down on
            // whatever is there), with a wide margin
            int pad = 12;
            for (Layout.Site s : Sites.placed(t)) {
                int[] b = Sites.box(t, s);
                if (b != null && bb.getMaxX() >= b[0] - pad && bb.getMinX() <= b[3] + pad && bb.getMaxZ() >= b[2] - pad && bb.getMinZ() <= b[5] + pad) { e.setCancelled(true); return; }
            }
            for (int[] p : Layout.PYRAMIDS)
                if (bb.getMaxX() >= p[0] - Structures.PH - pad && bb.getMinX() <= p[0] + Structures.PH + pad && bb.getMaxZ() >= p[1] - Structures.PH - pad && bb.getMinZ() <= p[1] + Structures.PH + pad) { e.setCancelled(true); return; }
            for (Shrines.Placed c : Shrines.placed(t))
                if (bb.getMaxX() >= c.x() - 34 && bb.getMinX() <= c.x() + 34 && bb.getMaxZ() >= c.z() - 34 && bb.getMinZ() <= c.z() + 34) { e.setCancelled(true); return; }
            if (OceanFaction.near((int) bb.getCenterX(), (int) bb.getCenterZ(), (int) Math.max(bb.getWidthX(), bb.getWidthZ()) / 2 + 20)
                    || OceanFaction.pitD(bb.getCenterX(), bb.getCenterZ()) < OceanFaction.PIT_R + OceanFaction.PIT_E + Math.max(bb.getWidthX(), bb.getWidthZ()) / 2 + 20) { e.setCancelled(true); return; }
            // 2.0 rework audit: vanilla structures are placed at TERRAFORM's height, which in the Farlands (our columns) is
            // the sea floor Terraform would have drawn: shipwrecks / ruins / monuments came out buried inside our walls
            for (double fx : new double[]{bb.getMinX() - pad, bb.getCenterX(), bb.getMaxX() + pad})
                for (double fz : new double[]{bb.getMinZ() - pad, bb.getCenterZ(), bb.getMaxZ() + pad})
                    if (t.farlands(fx, fz) > 0) { e.setCancelled(true); return; }
            for (int[] c : Structures.cities())
                if (bb.getMaxX() >= c[0] - Structures.CITY_R - pad && bb.getMinX() <= c[0] + Structures.CITY_R + pad && bb.getMaxZ() >= c[1] - Structures.CITY_R - pad && bb.getMinZ() <= c[1] + Structures.CITY_R + pad) { e.setCancelled(true); return; }
            for (Layout.Cavern c : Layout.CAVERNS)
                if (bb.getMaxX() >= c.x() - c.r() && bb.getMinX() <= c.x() + c.r() && bb.getMaxZ() >= c.z() - c.r() && bb.getMinZ() <= c.z() + c.r() && bb.getMaxY() >= c.floor() - 10 && bb.getMinY() <= c.ceil() + 10) { e.setCancelled(true); return; }
            for (Layout.Road r : Layout.ROADS) {
                double cx = (bb.getMinX() + bb.getMaxX()) / 2, cz = (bb.getMinZ() + bb.getMaxZ()) / 2, half = Math.max(bb.getWidthX(), bb.getWidthZ()) / 2;
                if (Layout.segDist(cx, cz, r.x0(), r.z0(), r.x1(), r.z1(), null) < half + 6) { e.setCancelled(true); return; }
            }
            // round 7: vanilla structures landing IN each other (ancient cities through trial chambers through mineshafts;
            // the deep underground here is 260 blocks tall and everything vanilla aims at the same few levels). The first
            // one to claim a spot keeps it; anything whose box then touches it isn't built.
            double[] box = {bb.getMinX() - 6, bb.getMinY() - 4, bb.getMinZ() - 6, bb.getMaxX() + 6, bb.getMaxY() + 4, bb.getMaxZ() + 6};
            synchronized (claimed) {
                for (double[] o : claimed)
                    if (box[3] >= o[0] && box[0] <= o[3] && box[4] >= o[1] && box[1] <= o[4] && box[5] >= o[2] && box[2] <= o[5]) { e.setCancelled(true); return; }
                claimed.add(box);
            }
        } catch (Throwable ignored) { }
    }

    /** Boxes of the vanilla structures let through since the server started (see onStructure). */
    private final java.util.List<double[]> claimed = new java.util.ArrayList<>();

    static boolean hits(org.bukkit.util.BoundingBox bb, int x0, int y0, int z0, int x1, int y1, int z1) {
        return bb.getMaxX() >= x0 && bb.getMinX() <= x1 && bb.getMaxY() >= y0 && bb.getMinY() <= y1 && bb.getMaxZ() >= z0 && bb.getMinZ() <= z1;
    }

    // ------------------------------------------------------------------ fresh chunks: loot and spawner mobs

    @EventHandler
    public void onChunk(ChunkLoadEvent e) {
        // AUDIT: this used to wait a tick and skip the chunk if it had unloaded again, which is exactly what a pregenerator
        // (Chunky) does: every chest stayed empty and every spawner blank. Now: right away, once per chunk (a PDC mark),
        // on ANY load of a chunk that hasn't been done yet.
        if (!ours(e.getWorld())) return;
        Chunk ch = e.getChunk();
        try { fixFarlandsBiome(ch); } catch (Throwable err) { if (!biomeWarned) { biomeWarned = true; plugin.getLogger().warning("[World] couldn't fix a Farlands chunk's biome: " + err); } }
        if (MapApi.ready(ch.getWorld().getSeed())) dryFix(ch);
        if (ch.getPersistentDataContainer().has(filledKey, PersistentDataType.BYTE)) return;
        // 2.0: the builds / roads aren't worked out yet (TerraHook.warm, a minute or two on a fresh world): doing it here froze
        // the main thread (the watchdog caught Sites.heal -> Terraform heights, then FactionRoads waiting on the placement
        // thread). Such chunks wait in a list and are done a few a tick once it's ready.
        if (!MapApi.ready(ch.getWorld().getSeed())) { deferred.add(new Object[]{ch.getWorld(), ch.getX(), ch.getZ()}); startDeferred(); return; }
        finishChunk(ch);
    }

    private final java.util.ArrayDeque<Object[]> deferred = new java.util.ArrayDeque<>();
    private org.bukkit.scheduler.BukkitTask deferredTask;

    private void startDeferred() {
        if (deferredTask != null) return;
        deferredTask = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            long end = System.nanoTime() + 8_000_000L;
            while (!deferred.isEmpty() && System.nanoTime() < end) {
                Object[] d = deferred.peek();
                World w = (World) d[0];
                if (!MapApi.ready(w.getSeed())) return;
                deferred.poll();
                int cx = (Integer) d[1], cz = (Integer) d[2];
                if (!w.isChunkLoaded(cx, cz)) continue;          // done on its next load (no PDC mark yet)
                Chunk c = w.getChunkAt(cx, cz);
                if (c.getPersistentDataContainer().has(filledKey, PersistentDataType.BYTE)) continue;
                finishChunk(c);
            }
            if (deferred.isEmpty()) { deferredTask.cancel(); deferredTask = null; }
        }, 20L, 1L);
    }

    private final NamespacedKey dryKey = new NamespacedKey("faultlineworld", "dry_fix");

    /** Once per chunk: water left inside the dry ocean builds' rooms goes (Sites.dryFix). */
    private void dryFix(Chunk ch) {
        if (ch.getPersistentDataContainer().has(dryKey, PersistentDataType.BYTE)) return;
        try { int n = Sites.dryFix(terrain(ch.getWorld()), ch); if (n > 0) plugin.getLogger().info("[World] dried " + n + " blocks in an ocean build (chunk " + ch.getX() + "," + ch.getZ() + ")"); }
        catch (Throwable err) { plugin.getLogger().warning("[World] drying chunk " + ch.getX() + "," + ch.getZ() + ": " + err); }
        ch.getPersistentDataContainer().set(dryKey, PersistentDataType.BYTE, (byte) 1);
    }

    /** The sea never flows into the dry ocean builds' rooms (through doorways, windows, broken walls). */
    @EventHandler(ignoreCancelled = true)
    public void onDryFlow(org.bukkit.event.block.BlockFromToEvent e) {
        Block to = e.getToBlock();
        if (to.getY() > Layout.SEA + 1 || !ours(to.getWorld()) || !MapApi.ready(to.getWorld().getSeed())) return;
        Terrain t = terrain(to.getWorld());
        Block from = e.getBlock();   // water a player pours inside still flows inside
        if (Sites.dryAt(t, to.getX(), to.getY(), to.getZ()) && !Sites.dryAt(t, from.getX(), from.getY(), from.getZ())) e.setCancelled(true);
    }

    private void finishChunk(Chunk ch) {
        dryFix(ch);
        try { Sites.heal(terrain(ch.getWorld()), ch); } catch (Throwable err) { plugin.getLogger().warning("[World] healing builds in chunk " + ch.getX() + "," + ch.getZ() + ": " + err); }
        try { JungleDetail.paint(terrain(ch.getWorld()), ch); } catch (Throwable err) { plugin.getLogger().warning("[World] jungle paths in chunk " + ch.getX() + "," + ch.getZ() + ": " + err); }
        try { fillChunk(ch); } catch (Throwable err) { plugin.getLogger().warning("[World] filling chunk " + ch.getX() + "," + ch.getZ() + ": " + err); }
        ch.getPersistentDataContainer().set(filledKey, PersistentDataType.BYTE, (byte) 1);
    }

    private boolean biomeWarned;

    /**
     * 2.0: SNOW IN THE FARLANDS. A Farlands chunk made while the datapack wasn't loaded saved the vanilla fallback biome
     * (windswept hills: cold, so the high walls SNOW). The weather the client draws comes from that saved biome, whatever the
     * datapack says now. When such a chunk loads, every 4x4x4 biome cell is set to what the generator gives there now
     * (faultline:farlands or a Broken Lands biome: warm, rain) and the chunk is re-sent. One biome read when it's already right.
     */
    void fixFarlandsBiome(Chunk ch) { fixFarlandsBiome(ch, false); }

    /** force: check every column (a regen), not just the chunk's middle. */
    void fixFarlandsBiome(Chunk ch, boolean force) {
        if (WorldGen.BiomeMap.lookup("faultline:farlands") == null) return;           // the datapack isn't loaded: nothing to set
        World w = ch.getWorld();
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        Terrain t = terrain(w);
        Terrain.Col c = t.column(bx + 8, bz + 8);
        // 2.0 rework: TerraformGenerator gives every chunk its own (ocean) biome; ours go back in the Farlands and round the
        // sky kingdom's floating islands (once per chunk there: chunk PDC faultlineworld:sky_biome)
        boolean sky = Math.hypot(bx + 8 - 2100, bz + 8 + 1000) < 520;
        org.bukkit.NamespacedKey skyKey = new org.bukkit.NamespacedKey(plugin, "sky_biome");
        if (sky && !force && ch.getPersistentDataContainer().has(skyKey, org.bukkit.persistence.PersistentDataType.BYTE)) return;
        if (c.farlands < 0.5 && !force && !sky) return;
        int y = Math.max(w.getMinHeight(), Math.min(w.getMaxHeight() - 1, c.surface + 2));
        String key = w.getBiome(bx + 8, y, bz + 8).getKey().toString();
        if (key.startsWith("faultline:") && !force && !sky) return;
        if (sky) ch.getPersistentDataContainer().set(skyKey, org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1);
        WorldGen.Biomes prov = new WorldGen.Biomes(plugin.gen);
        int changed = 0;
        for (int x = 0; x < 16; x += 4) for (int z = 0; z < 16; z += 4) for (int yy = w.getMinHeight(); yy < w.getMaxHeight(); yy += 4) {
            org.bukkit.block.Biome want = prov.getBiome(w, bx + x, yy, bz + z);
            if (want == null || !want.getKey().getNamespace().equals("faultline")) continue;
            if (!w.getBiome(bx + x, yy, bz + z).equals(want)) { w.setBiome(bx + x, yy, bz + z, want); changed++; }
        }
        if (changed > 0) {
            int cx = ch.getX(), cz = ch.getZ();
            Bukkit.getScheduler().runTask(plugin, () -> { if (w.isChunkLoaded(cx, cz)) w.refreshChunk(cx, cz); });
            if (++biomeFixes % 200 == 1) plugin.getLogger().info("[World] fixed the biome of " + biomeFixes + " Farlands chunk(s) saved with a fallback biome (they snowed)");
        }
    }

    private int biomeFixes;

    void fillChunk(Chunk ch) {
        Terrain t = terrain(ch.getWorld());
        for (BlockState st : ch.getTileEntities(b -> {
            Material m = b.getType();
            return m == Material.CHEST || m == Material.BARREL || m == Material.SPAWNER || m == Material.TRIAL_SPAWNER || m == Material.VAULT;
        }, false)) fillOne(t, st);
    }

    /** Loot / a mob for one chest, barrel or blank spawner (only empty, unset ones). */
    void fillOne(Terrain t, BlockState st) {
        {
            Block b = st.getBlock();
            Context ctx = context(t, b);
            if (ctx == null) return;
            try {
                if (st instanceof Chest chest && chest.getLootTable() == null && chest.getBlockInventory().isEmpty()) {
                    chest.setLootTable(ctx.loot, random.nextLong()); chest.update(true, false);
                } else if (st instanceof Barrel barrel && barrel.getLootTable() == null && barrel.getInventory().isEmpty()) {
                    barrel.setLootTable(ctx.loot, random.nextLong()); barrel.update(true, false);
                } else if (st instanceof CreatureSpawner sp && sp.getSpawnedType() == null) {
                    sp.setSpawnedType(ctx.mobs[random.nextInt(ctx.mobs.length)]); sp.update(true, false);
                } else if (st instanceof TrialSpawner ts && ts.getNormalConfiguration().getSpawnedType() == null) {
                    trial(ts, ctx);   // AUDIT: only blank ones (ours); a vanilla Trial Chamber's spawners keep their own setup
                }
            } catch (Throwable err) {
                plugin.getLogger().fine("[World] couldn't set up " + b.getType() + " at " + b.getLocation() + ": " + err);
            }
        }
    }

    void trial(TrialSpawner ts, Context ctx) {
        EntityType type = ctx.mobs[random.nextInt(ctx.mobs.length)];
        for (var conf : List.of(ts.getNormalConfiguration(), ts.getOminousConfiguration())) {
            conf.setSpawnedType(type);
            conf.setBaseSpawnsBeforeCooldown(6);
            conf.setBaseSimultaneousEntities(3);
            Map<LootTable, Integer> rewards = new HashMap<>();
            rewards.put(LootTables.TRIAL_CHAMBER_KEY.getLootTable(), 2);
            rewards.put(LootTables.TRIAL_CHAMBER_CONSUMABLES.getLootTable(), 1);
            conf.setPossibleRewards(rewards);
        }
        ts.update(true, false);
    }

    record Context(LootTable loot, EntityType... mobs) {}

    /** What kind of place a container / spawner is in (only our structures; vanilla ones keep theirs). */
    Context context(Terrain t, Block b) {
        int x = b.getX(), y = b.getY(), z = b.getZ();
        if (Structures.inPyramid(t, x, y, z)) {
                return new Context(LootTables.DESERT_PYRAMID.getLootTable(), EntityType.HUSK, EntityType.SKELETON, EntityType.BOGGED, EntityType.CAVE_SPIDER);
        }
        for (Layout.Site s : Sites.placed(t)) {
            int[] bx = Sites.box(t, s);
            if (bx != null && x >= bx[0] && x <= bx[3] && z >= bx[2] && z <= bx[5] && y >= bx[1] && y <= bx[4])
                return new Context(LootTables.STRONGHOLD_CORRIDOR.getLootTable(), EntityType.ZOMBIE, EntityType.SKELETON);
        }
        Terrain.Col c = t.column(x, z);
        if (c.farlands > 0.5 && Layout.outerRim(x, z)) {
            // the Outer Rim: the Citadel is all deep-vault loot and harder spawners; the lighthouses' barrels are camp loot
            if (RimGen.citadelDist(x, z) < 95) {
                LootTable lt = Bukkit.getLootTable(new NamespacedKey("faultline", "chests/farlands_vault_deep"));
                return new Context(lt != null ? lt : LootTables.BASTION_TREASURE.getLootTable(), EntityType.WITHER_SKELETON, EntityType.SKELETON, EntityType.ZOMBIE);
            }
            if (!RimGen.lightsNear(t.seed, x, z, 6).isEmpty() || !RimGen.villagesNear(t.seed, x, z).isEmpty()) {
                LootTable lt = Bukkit.getLootTable(new NamespacedKey("faultline", "chests/farlands_camp"));
                return new Context(lt != null ? lt : LootTables.VILLAGE_PLAINS_HOUSE.getLootTable(), EntityType.ZOMBIE, EntityType.SKELETON);
            }
        }
        if (c.farlands > 0.5) {
            // round 10: the Farlands' vaults (inside the walls / floating chunks) and the lost explorers' camps
            boolean floating = y > c.surface + 4, inWall = y < c.surface - 3;
            String key = floating || inWall && Math.hypot(x, z) > FarGen.DEEP ? "chests/farlands_vault_deep" : inWall ? "chests/farlands_vault" : "chests/farlands_camp";
            LootTable lt = Bukkit.getLootTable(new NamespacedKey("faultline", key));
            if (lt == null) lt = (inWall || floating ? LootTables.BURIED_TREASURE : LootTables.SIMPLE_DUNGEON).getLootTable();
            return new Context(lt, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.HUSK, EntityType.STRAY);
        }
        B here = t.underground(x, y, z, c);
        if (here == null) here = c.biome;
        if (b.getType() == Material.TRIAL_SPAWNER || b.getType() == Material.VAULT || y < c.surface - 20 && here.faultlineTen()) {
            EntityType[] mobs = switch (here) {
                case DEEP_DESERT -> new EntityType[]{EntityType.HUSK, EntityType.SKELETON};
                case INFERNO_FOREST -> new EntityType[]{EntityType.BLAZE, EntityType.MAGMA_CUBE, EntityType.WITHER_SKELETON};
                case WASTELAND -> new EntityType[]{EntityType.BOGGED, EntityType.SLIME, EntityType.DROWNED};
                case GREAT_SEA, ABYSS -> new EntityType[]{EntityType.DROWNED, EntityType.GUARDIAN};
                case SPIDER, SPIDER_CAVES -> new EntityType[]{EntityType.SPIDER, EntityType.CAVE_SPIDER};
                case MIRE -> new EntityType[]{EntityType.ZOMBIE, EntityType.BOGGED, EntityType.SLIME};
                case FIBERS -> new EntityType[]{EntityType.STRAY, EntityType.ZOMBIE, EntityType.CAVE_SPIDER, EntityType.BREEZE};
                default -> new EntityType[]{EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.BREEZE};
            };
            LootTable loot = b.getType() == Material.CHEST ? LootTables.TRIAL_CHAMBERS_CORRIDOR.getLootTable() : LootTables.SIMPLE_DUNGEON.getLootTable();
            return new Context(loot, mobs);
        }
        if (here == B.SKY_ISLES) return new Context(b.getType() == Material.CHEST ? LootTables.VILLAGE_TOOLSMITH.getLootTable() : LootTables.VILLAGE_WEAPONSMITH.getLootTable(), EntityType.ZOMBIE, EntityType.SKELETON);   // the abandoned steam city
        if (here == B.JAGGED_PEAKS || here == B.STONY_PEAKS || here == B.WINDSWEPT_HILLS || here == B.FROZEN_PEAKS || here == B.SNOWY_SLOPES)
            return new Context(LootTables.ABANDONED_MINESHAFT.getLootTable(), EntityType.SKELETON, EntityType.STRAY);   // the ruined watchtowers
        if (here == B.JUNGLE || here == B.BAMBOO_JUNGLE) return new Context(LootTables.JUNGLE_TEMPLE.getLootTable(), EntityType.ZOMBIE, EntityType.SKELETON);   // the huts in the kapoks
        if (here == B.SPIDER) return new Context(LootTables.SIMPLE_DUNGEON.getLootTable(), EntityType.SPIDER, EntityType.CAVE_SPIDER);   // the brood mounds
        if (here == B.DEEP_FOREST) return new Context(LootTables.PILLAGER_OUTPOST.getLootTable(), EntityType.VINDICATOR, EntityType.PILLAGER);
        if (here == B.MIRE || here == B.INFERNO_FOREST) return new Context(LootTables.ABANDONED_MINESHAFT.getLootTable(), EntityType.ZOMBIE, EntityType.SKELETON);
        if (Structures.inCore(t, x, y, z)) return null;
        return null;
    }

    // ------------------------------------------------------------------ every second

    void second() {
        World w = main();
        if (!ours(w)) return;
        Terrain t = terrain(w);
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            Terrain.Col c = t.column(l.getBlockX(), l.getBlockZ());
            boolean inAbyss = c.abyssTop != Integer.MIN_VALUE && l.getY() <= c.abyssTop + 1 && l.getY() >= c.abyssBottom - 2;
            abyss(p, inAbyss);
            if (c.hole && l.getY() < c.abyssBottom + 8) toTheDeep(p);
            boolean waste = c.biome == B.WASTELAND && l.getY() > c.surface - 6;
            wasteland(p, waste, c);
        }
    }

    /** The abyss: pitch black (hidden Darkness), its own music while you're in it (and only then). */
    void abyss(Player p, boolean in) {
        if (in) {
            // FaultlineItems' diving gear / Mining Helmet hold their Night Vision off while this is set (else it flickers)
            if (!p.hasMetadata("faultline_abyss_dark")) p.setMetadata("faultline_abyss_dark", new org.bukkit.metadata.FixedMetadataValue(plugin, true));
            if (plugin.getConfig().getBoolean("abyss.darkness", true)) {
                PotionEffect cur = p.getPotionEffect(PotionEffectType.DARKNESS);
                if (cur == null || cur.getDuration() < 60) p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 220, 0, true, false, false));
                if (p.hasPotionEffect(PotionEffectType.NIGHT_VISION) && plugin.getConfig().getBoolean("abyss.no-night-vision", true)) p.removePotionEffect(PotionEffectType.NIGHT_VISION);
            }
            music(p, abyssMusic, plugin.getConfig().getString("abyss.music", "faultline:deep.abyss"), plugin.getConfig().getInt("abyss.music-seconds", 286));
        } else if (abyssMusic.remove(p.getUniqueId())) {
            p.removeMetadata("faultline_abyss_dark", plugin);
            p.stopSound(plugin.getConfig().getString("abyss.music", "faultline:deep.abyss"), SoundCategory.MUSIC);
            PotionEffect cur = p.getPotionEffect(PotionEffectType.DARKNESS);
            if (cur != null && cur.isAmbient()) p.removePotionEffect(PotionEffectType.DARKNESS);
        }
    }

    void music(Player p, Set<UUID> set, String sound, int seconds) {
        long now = System.currentTimeMillis();
        if (set.add(p.getUniqueId()) || now - musicAt.getOrDefault(p.getUniqueId(), 0L) > seconds * 1000L) {
            p.stopSound(SoundCategory.MUSIC);
            p.playSound(p, sound, SoundCategory.MUSIC, 1f, 1f);
            musicAt.put(p.getUniqueId(), now);
        }
    }

    /** The bottom of each hole: the way down into the Dark Ocean. */
    void toTheDeep(Player p) {
        World deep = Bukkit.getWorld(plugin.getConfig().getString("holes.world", "faultline_deep"));
        if (deep == null || !falling.add(p.getUniqueId())) return;   // one trip at a time
        Bukkit.getScheduler().runTaskLater(plugin, () -> falling.remove(p.getUniqueId()), 100);
        if (p.isInsideVehicle()) p.leaveVehicle();                    // a boat / horse would make the teleport fail
        p.eject();
        Location to = new Location(deep, 0.5, plugin.getConfig().getInt("holes.arrive-y", 300), 0.5);
        p.teleportAsync(to).thenAccept(ok -> {
            if (!ok) return;
            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0, true, false, false));
            p.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, 400, 0, true, false, true));
            p.sendTitle("§3The Dark Ocean", "§7the hole pulled you down", 10, 50, 20);
            p.playSound(p, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 0.8f, 0.6f);
        });
    }

    boolean umbrella(Player p) {
        if (plugin.getConfig().getBoolean("wasteland.umbrella-protects", true)) {
            if (p.getPersistentDataContainer().has(umbrellaKey, PersistentDataType.BYTE)) return true;     // set by FaultlineItems while worn
            for (ItemStack i : new ItemStack[]{p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand(), p.getInventory().getHelmet()})
                if (i != null && !i.isEmpty() && i.getPersistentDataContainer().has(umbrellaKey)) return true;
        }
        return false;
    }

    /** The Wasteland burns: exposed to its sky you smoulder, in its acid rain you burn more (the Umbrella keeps you dry). */
    void wasteland(Player p, boolean in, Terrain.Col c) {
        String track = plugin.getConfig().getString("wasteland.music", "faultline:deep.acid");
        if (!in) {
            if (wasteMusic.remove(p.getUniqueId())) { p.stopSound(track, SoundCategory.MUSIC); if (wasteRain.remove(p.getUniqueId())) p.resetPlayerWeather(); }
            return;
        }
        music(p, wasteMusic, track, plugin.getConfig().getInt("wasteland.music-seconds", 105));
        boolean rain = acidRainNow(p.getWorld());
        // only on a change: resetting every second would wipe another plugin's weather for this player
        if (rain) { if (wasteRain.add(p.getUniqueId())) p.setPlayerWeather(WeatherType.DOWNFALL); }
        else if (wasteRain.remove(p.getUniqueId())) p.resetPlayerWeather();
        if (!survival(p) || p.hasPotionEffect(PotionEffectType.FIRE_RESISTANCE)) return;
        Block above = p.getWorld().getHighestBlockAt(p.getLocation());
        boolean exposed = above.getY() <= p.getLocation().getBlockY() + 1;
        if (!exposed) return;
        boolean dry = umbrella(p);
        if (rain && !dry) {
            p.damage(plugin.getConfig().getDouble("wasteland.acid-rain-damage", 2.0));
            p.getWorld().spawnParticle(Particle.FALLING_DUST, p.getLocation().add(0, 2, 0), 6, 0.4, 0.5, 0.4, Material.LIME_CONCRETE_POWDER.createBlockData());
        }
        if (random.nextDouble() < plugin.getConfig().getDouble("wasteland.burn-chance", 0.18) && !(dry && plugin.getConfig().getBoolean("wasteland.umbrella-stops-burning", false))) {
            p.setFireTicks(Math.max(p.getFireTicks(), 40));
        }
    }

    long rainUntil, nextRain;

    boolean acidRainNow(World w) {
        long now = System.currentTimeMillis();
        if (Quiet.off()) { rainUntil = 0; return false; } // FaultlineItems' /allevents off
        if (now < rainUntil) return true;
        if (nextRain == 0) nextRain = now + 1000L * 60 * plugin.getConfig().getInt("wasteland.acid-rain-every-minutes", 25);
        if (now > nextRain) {
            rainUntil = now + 1000L * 60 * plugin.getConfig().getInt("wasteland.acid-rain-minutes", 5);
            nextRain = rainUntil + 1000L * 60 * (plugin.getConfig().getInt("wasteland.acid-rain-every-minutes", 25) + random.nextInt(15));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ mobs

    /** Inferno Forest mobs never burn in daylight. */
    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        if (e instanceof EntityCombustByBlockEvent || e instanceof EntityCombustByEntityEvent) return;
        if (!(e.getEntity() instanceof Monster) || !ours(e.getEntity().getWorld())) return;
        B b = where(e.getEntity().getLocation());
        if (b == B.INFERNO_FOREST || b != null && b.farlands()) e.setCancelled(true);
    }

    /** The elites' biome rules are in FaultlineRaids; here: extra spawns for the busy places (every 5 s). */
    /** A safety net for water mobs: no more than this many glow squids / squids near one player (the datapack once listed
     *  glow squids in the wrong category, the game's cap never counted them, and hundreds piled up). */
    void cullSquids(World w) {
        int max = plugin.getConfig().getInt("spawns.squid-cap", 8);
        for (Player p : w.getPlayers()) {
            int n = 0;
            for (Entity e : p.getNearbyEntities(72, 96, 72)) {
                if (!(e instanceof Squid) || e.customName() != null) continue;
                if (++n > max) e.remove();
            }
        }
    }

    void spawns() {
        World w = main();
        if (!ours(w)) return;
        cullSquids(w);
        if (w.getDifficulty() == Difficulty.PEACEFUL) return;
        for (Player p : w.getPlayers()) {
            if (!survival(p)) continue;
            B b = where(p.getLocation());
            if (b == null) continue;
            if (b.farlands()) b = B.FARLANDS;   // (the Broken Lands spawn like the Farlands)
            String key = switch (b) { case INFERNO_FOREST -> "inferno"; case MIRE -> "mire"; case FARLANDS -> "farlands"; case FIBERS -> "fibers"; case SPIDER -> "spider"; default -> null; };
            if (key == null) continue;
            int cap = plugin.getConfig().getInt("spawns." + key + ".cap", key.equals("mire") || key.equals("farlands") ? 14 : 8);
            int near = 0;
            for (Entity e : p.getNearbyEntities(40, 24, 40)) if (e instanceof Monster) near++;
            if (near >= cap) continue;
            int n = plugin.getConfig().getInt("spawns." + key + ".per-wave", key.equals("mire") || key.equals("farlands") ? 4 : 2);
            for (int i = 0; i < n; i++) {
                Location at = spot(p.getLocation(), b);
                if (at == null) continue;
                EntityType type = pick(b);
                spawnNatural(w, at, type);
            }
        }
        illagers(w);
    }

    /** By entity type (the rule for 26.x: never spawn by class), as a NATURAL spawn so FaultlineRaids' elite rules apply. */
    void spawnNatural(World w, Location at, EntityType type) {
        w.spawnEntity(at, type, CreatureSpawnEvent.SpawnReason.NATURAL, ent -> ent.getPersistentDataContainer().set(extraKey, PersistentDataType.BYTE, (byte) 1));
    }

    EntityType pick(B b) {
        EntityType[] pool = switch (b) {
            case INFERNO_FOREST -> new EntityType[]{EntityType.ZOMBIE, EntityType.SKELETON, EntityType.HUSK, EntityType.BLAZE, EntityType.MAGMA_CUBE, EntityType.CREEPER};
            case MIRE -> new EntityType[]{EntityType.ZOMBIE, EntityType.ZOMBIE, EntityType.SKELETON, EntityType.BOGGED, EntityType.SLIME, EntityType.SPIDER, EntityType.CREEPER, EntityType.WITCH};
            case FARLANDS -> new EntityType[]{EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER, EntityType.HUSK, EntityType.STRAY, EntityType.VINDICATOR};
            case FIBERS -> new EntityType[]{EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CAVE_SPIDER, EntityType.SPIDER, EntityType.CREEPER};
            case SPIDER -> new EntityType[]{EntityType.SPIDER, EntityType.SPIDER, EntityType.CAVE_SPIDER};
            default -> new EntityType[]{EntityType.ZOMBIE};
        };
        return pool[random.nextInt(pool.length)];
    }

    /** A free spot 12-30 blocks away, out of sight-ish, on solid ground with 2 blocks of room. */
    Location spot(Location c, B want) {
        World w = c.getWorld();
        for (int k = 0; k < 12; k++) {
            double a = random.nextDouble() * Math.PI * 2, d = 12 + random.nextDouble() * 18;
            int x = c.getBlockX() + (int) (Math.cos(a) * d), z = c.getBlockZ() + (int) (Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            for (int dy = -8; dy <= 8; dy++) {
                int y = c.getBlockY() + dy;
                Block f = w.getBlockAt(x, y - 1, z), b1 = w.getBlockAt(x, y, z), b2 = w.getBlockAt(x, y + 1, z);
                if (f.getType().isSolid() && b1.isPassable() && !b1.isLiquid() && b2.isPassable() && !b2.isLiquid()) {
                    Location l = new Location(w, x + 0.5, y, z + 0.5);
                    if (want == null || where(l) == want || want == B.FARLANDS && where(l) != null && where(l).farlands()) return l;
                }
            }
        }
        return null;
    }

    /** Illager cities keep a garrison while someone's near. */
    void illagers(World w) {
        Terrain t = terrain(w);
        for (int[] c : Structures.cities()) {
            Location center = new Location(w, c[0] + 0.5, t.column(c[0], c[1]).surface + 1, c[1] + 0.5);
            if (!w.isChunkLoaded(c[0] >> 4, c[1] >> 4)) continue;
            boolean someone = false;
            for (Player p : w.getPlayers()) if (survival(p) && p.getLocation().distanceSquared(center) < 90 * 90) someone = true;
            if (!someone) continue;
            int have = 0;
            for (Entity e : w.getNearbyEntities(center, Structures.CITY_R, 30, Structures.CITY_R)) if (e instanceof Illager) have++;
            int cap = plugin.getConfig().getInt("illager-city.garrison", 12);
            if (have >= cap) continue;
            // AUDIT: it refilled every 5 s, Evokers included = an endless Totem farm. Now one wave a minute, and one
            // Evoker per city every 20 minutes.
            long key = ((long) c[0] << 32) ^ (c[1] & 0xffffffffL), now = System.currentTimeMillis();
            if (now < cityWaveAt.getOrDefault(key, 0L)) continue;
            cityWaveAt.put(key, now + 1000L * plugin.getConfig().getInt("illager-city.wave-seconds", 60));
            boolean evokerOk = now >= cityEvokerAt.getOrDefault(key, 0L);
            EntityType[] pool = {EntityType.PILLAGER, EntityType.PILLAGER, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.VINDICATOR, EntityType.EVOKER};
            for (int i = 0; i < Math.min(3, cap - have); i++) {
                int sr = Structures.CITY_R - 24;                                  // round 9: inside the crag ring, never on the crags
                int x = c[0] + random.nextInt(sr * 2) - sr, z = c[1] + random.nextInt(sr * 2) - sr;
                Location at = w.getHighestBlockAt(x, z).getLocation().add(0.5, 1, 0.5);
                EntityType type = pool[random.nextInt(pool.length)];
                if (type == EntityType.EVOKER) {
                    if (!evokerOk) type = EntityType.VINDICATOR;
                    else { evokerOk = false; cityEvokerAt.put(key, now + 60_000L * plugin.getConfig().getInt("illager-city.evoker-minutes", 20)); }
                }
                Entity e = w.spawnEntity(at, type);
                if (e instanceof Raider r) r.setPatrolLeader(false);
                if (e instanceof Mob m) m.setPersistent(false);
            }
        }
    }

    /**
     * Every minute: the Zombie Giant's rare visit (2.0 rework: the Fibers are gone; it walks the deep caves under the
     * islands now): a survival player at least 20 blocks under the ground there, with no sky light, rolls `giant.chance`
     * (1%) every 10 minutes.
     */
    int minute;

    void rare() {
        World w = main();
        if (!ours(w) || w.getDifficulty() == Difficulty.PEACEFUL) return;
        minute++;
        if (minute % 10 != 0) return;
        Terrain t = terrain(w);
        for (Player p : w.getPlayers()) {
            Location l = p.getLocation();
            if (!survival(p) || t.farlands(l.getX(), l.getZ()) > 0 || l.getBlock().getLightFromSky() > 0) continue;
            if (w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) - l.getBlockY() < 20) continue;
            if (random.nextDouble() < plugin.getConfig().getDouble("giant.chance", plugin.getConfig().getDouble("fibers.giant-chance", 0.01))) giants.spawnNear(p);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        abyssMusic.remove(e.getPlayer().getUniqueId());
        wasteMusic.remove(e.getPlayer().getUniqueId());
        musicAt.remove(e.getPlayer().getUniqueId());
        wasteRain.remove(e.getPlayer().getUniqueId());
        e.getPlayer().removeMetadata("faultline_abyss_dark", plugin);
    }
}
