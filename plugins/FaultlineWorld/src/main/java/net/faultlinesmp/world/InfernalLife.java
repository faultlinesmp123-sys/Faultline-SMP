package net.faultlinesmp.world;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Powerable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.*;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

import static net.faultlinesmp.world.Infernal.CX;
import static net.faultlinesmp.world.Infernal.CZ;
import static net.faultlinesmp.world.InfernalPrison.*;

/**
 * The Infernal at run time: paints its chunks into the Nether the first time each loads, keeps mobs out of the outlaw
 * base, stops the fires spreading, and runs THE PRISON: its gates, airlock, scanner, lava curtain, the Vault's bridge,
 * lockdown, and its rules (only an iron pickaxe or better breaks anything down there; nobody teleports out; inmates
 * respawn in their cell until someone digs them out).
 */
final class InfernalLife implements Listener, CommandExecutor, TabCompleter {
    private static final int VERSION = 27;   // bump = every chunk is painted again the next time it loads
    private final FaultlineWorld plugin;
    private final NamespacedKey done, lowDone;
    private boolean shallowWarned;
    private final LinkedHashSet<Long> queue = new LinkedHashSet<>();
    private final ArrayDeque<Long> wanted = new ArrayDeque<>();
    private int wantedTotal;
    private CommandSender buildFor;
    private final Map<Long, Ctl> controls = new HashMap<>();
    private final Set<String> open = new HashSet<>(), moving = new HashSet<>();
    private final Map<UUID, Integer> inmates = new LinkedHashMap<>();
    private final Map<UUID, String> inmateNames = new HashMap<>();
    private final Map<UUID, Long> told = new HashMap<>(), scanned = new HashMap<>();
    private final Set<UUID> passing = new HashSet<>();
    private boolean lockdown, curtain;
    private long alarmUntil;
    private String lastAir = "maw_out";
    private final File file;

    InfernalLife(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.done = new NamespacedKey(plugin, "infernal"); this.lowDone = new NamespacedKey(plugin, "infernal_low"); this.dried = new NamespacedKey(plugin, "infernal_dried");
        this.file = new File(plugin.getDataFolder(), "prison.yml");
        Infernal.load(plugin.getLogger());
        for (Ctl c : CTLS) controls.put(key(c.x, c.y, c.z), c);
        loadData();
        World w = world();
        if (w != null) {
            border(w);
            for (Chunk ch : w.getLoadedChunks()) { consider(ch); dryFalls(ch, false); }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 2L, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::second, 40L, 20L);
    }

    private static long key(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) y << 26) | (z + 4096); }
    private static long ck(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    World world() {
        String name = plugin.getConfig().getString("infernal.world", "");
        if (!name.isEmpty()) return Bukkit.getWorld(name);
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NETHER) return w;
        return null;
    }
    private boolean ours(World w) { return w != null && w.getEnvironment() == World.Environment.NETHER && w.equals(world()) && plugin.getConfig().getBoolean("infernal.enabled", true); }

    private void border(World w) {
        int size = plugin.getConfig().getInt("nether-border-size", 13000);
        if (size <= 0) return;
        WorldBorder b = w.getWorldBorder();
        if (b.getSize() != size || b.getCenter().getX() != 0 || b.getCenter().getZ() != 0) { b.setCenter(0, 0); b.setSize(size); plugin.getLogger().info("[Infernal] the Nether's border is " + size + " x " + size); }
    }

    // ------------------------------------------------------------------ painting

    @EventHandler
    public void onChunk(ChunkLoadEvent e) { if (ours(e.getWorld())) { consider(e.getChunk()); dryFalls(e.getChunk(), false); } }

    @EventHandler
    public void onWorld(org.bukkit.event.world.WorldLoadEvent e) { if (e.getWorld().getEnvironment() == World.Environment.NETHER && e.getWorld().equals(world())) border(e.getWorld()); }

    private void consider(Chunk ch) {
        int cbx = (ch.getX() << 4) - CX, cbz = (ch.getZ() << 4) - CZ;
        if (!Infernal.ready || !Infernal.touches(cbx, cbz)) return;
        Integer v = ch.getPersistentDataContainer().get(done, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) return;
        // players live here now: an update never redraws what is built (only the OLD prison's place is still filled in, once)
        if (v != null && !plugin.getConfig().getBoolean("infernal.repaint-on-update", true) && (v >= 26 || !Infernal.oldPrisonChunk(cbx, cbz)) && !Infernal.prisonChunk(cbx, cbz)) return;      // (the prison's own place is always redrawn: nobody builds there)
        queue.add(ck(ch.getX(), ch.getZ()));
    }

    // LAG: painting a chunk = working out every block (Infernal.paint, pure) + setting up to ~60k blocks. The working-out runs
    // on a background thread; the main thread only puts the blocks in, a slice at a time within paint-ms-per-tick (8; 1.x's
    // 30 reads as 8), comparing against a snapshot of the chunk (no Block object per position).
    private final java.util.concurrent.ExecutorService painter = java.util.concurrent.Executors.newFixedThreadPool(2, r -> { Thread t = new Thread(r, "Faultline-Infernal-paint"); t.setDaemon(true); return t; });
    private final ArrayDeque<Job> ready = new ArrayDeque<>();
    private final java.util.concurrent.ConcurrentLinkedQueue<Job> done2 = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int inFlight;
    private Job job;                                   // the chunk being put in now
    private static final class Job { int cx, cz; Integer before; Infernal.Buf f, old, gone; ChunkSnapshot snap; int i; Chunk ch; boolean onlyGone; }

    private int budgetMs() {
        int b = plugin.getConfig().getInt("infernal.paint-ms-per-tick", 8);
        return b == 30 ? 8 : Math.max(1, b);
    }

    private void tick() {
        World w = world();
        if (w == null || !Infernal.ready) return;
        long t0 = System.nanoTime(), budget = budgetMs() * 1_000_000L;
        // hand chunks to the background painters (a few at a time)
        while (!queue.isEmpty() && inFlight < 4) {
            long k = queue.iterator().next(); queue.remove(k);
            int cx = (int) (k >> 32), cz = (int) k;
            if (!w.isChunkLoaded(cx, cz)) continue;          // it comes back through onChunk
            Job j = new Job(); j.cx = cx; j.cz = cz;
            j.before = w.getChunkAt(cx, cz).getPersistentDataContainer().get(done, PersistentDataType.INTEGER);
            j.onlyGone = j.before != null && !plugin.getConfig().getBoolean("infernal.repaint-on-update", true) && !Infernal.prisonChunk((cx << 4) - CX, (cz << 4) - CZ);     // only the old prison's own blocks change
            inFlight++;
            int bx = (cx << 4) - CX, bz = (cz << 4) - CZ;
            painter.execute(() -> {
                try { j.f = Infernal.paint(bx, bz); if (j.before != null && j.before < 24 && !Infernal.PASSES) j.old = Infernal.oldPasses(bx, bz);
                      if (j.before != null && j.before < 26) j.gone = Infernal.oldPrison(bx, bz); }
                catch (Throwable t) { plugin.getLogger().warning("[Infernal] couldn't work out chunk " + cx + ", " + cz + ": " + t); }
                done2.add(j);
            });
        }
        for (Job j; (j = done2.poll()) != null; ) { inFlight--; if (j.f != null) ready.add(j); }
        while (System.nanoTime() - t0 < budget) {
            if (job == null) {
                job = ready.poll();
                if (job == null) break;
                if (!w.isChunkLoaded(job.cx, job.cz)) { job = null; continue; }
                job.ch = w.getChunkAt(job.cx, job.cz);
                job.snap = job.ch.getChunkSnapshot(false, false, false);
            }
            try {
                if (apply(job, t0, budget)) { finish(job); job = null; }
            } catch (Throwable t) { plugin.getLogger().warning("[Infernal] couldn't paint chunk " + job.cx + ", " + job.cz + ": " + t); job = null; }
        }
        if (queue.isEmpty() && inFlight == 0 && ready.isEmpty() && job == null && !wanted.isEmpty()) {
            for (int i = 0; i < 2 && !wanted.isEmpty(); i++) { long k = wanted.poll(); w.getChunkAtAsync((int) (k >> 32), (int) k, true).thenAccept(this::consider); }   // a chunk that was already loaded fires no load event
            if (buildFor != null && (wanted.size() % 200 == 0 || wanted.isEmpty()))
                buildFor.sendMessage(ChatColor.GOLD + "[Infernal] " + (wanted.isEmpty() ? "Done: every chunk is built." : (wantedTotal - wanted.size()) + " / " + wantedTotal + " chunks"));
        }
    }

    /** Puts the job's blocks in from where it stopped; true once the whole chunk is done. */
    private boolean apply(Job j, long t0, long budget) {
        Chunk ch = j.ch; World w = ch.getWorld();
        int minY = Math.max(Infernal.YMIN + 1, w.getMinHeight()), maxY = Math.min(256, w.getMaxHeight());
        boolean hadDome = j.before != null && j.before < 15 && !j.onlyGone;
        int total = (maxY - minY) * 256;
        while (j.i < total) {
            int y = minY + j.i / 256, z = (j.i >> 4) & 15, x = j.i & 15;
            j.i++;
            BlockData d = j.f.a[Infernal.Buf.idx(x, y, z)];
            if (j.onlyGone && d != null && (j.gone == null || j.gone.a[Infernal.Buf.idx(x, y, z)] == null)) d = null;    // not the old prison's block: left as it is
            else if (j.onlyGone && d == null && j.gone == null) { if ((j.i & 255) == 0 && System.nanoTime() - t0 >= budget) return false; continue; }
            if (d == null) {
                if (j.old != null && !j.onlyGone) {
                    BlockData od = j.old.a[Infernal.Buf.idx(x, y, z)];
                    if (od != null && !od.getMaterial().isAir() && j.snap.getBlockType(x, y, z) == od.getMaterial())
                        ch.getBlock(x, y, z).setType(y <= Infernal.LAVA ? Material.LAVA : Material.AIR, false);
                }
                if (j.gone != null) {                       // the old prison / its road: filled with the Nether's rock
                    BlockData od = j.gone.a[Infernal.Buf.idx(x, y, z)];
                    if (od != null && j.snap.getBlockType(x, y, z) == od.getMaterial()) ch.getBlock(x, y, z).setBlockData(Infernal.rock((ch.getX() << 4) + x - CX, y, (ch.getZ() << 4) + z - CZ), false);
                }
                if (hadDome && y >= 128 && !j.snap.getBlockType(x, y, z).isAir()) ch.getBlock(x, y, z).setType(Material.AIR, false);
            } else {
                BlockData now = j.snap.getBlockData(x, y, z);
                if (now.getMaterial() != d.getMaterial() || !now.matches(d)) ch.getBlock(x, y, z).setBlockData(d, false);
            }
            if ((j.i & 255) == 0 && System.nanoTime() - t0 >= budget) return false;
        }
        return true;
    }

    private void finish(Job j) {
        Chunk ch = j.ch; World w = ch.getWorld();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (w.isChunkLoaded(ch.getX(), ch.getZ())) dryFalls(ch, true); }, 2L);
        int bx = (ch.getX() << 4) - CX, bz = (ch.getZ() << 4) - CZ, minY = w.getMinHeight(), maxY = w.getMaxHeight();
        org.bukkit.block.Biome inf = biome("faultline:infernal", "minecraft:basalt_deltas");
        for (int x = 0; x < 16; x += 4) for (int z = 0; z < 16; z += 4) {
            int lx = bx + x + 2, lz = bz + z + 2, wx = ch.getX() * 16 + x, wz = ch.getZ() * 16 + z;
            boolean prison = InfernalPrison.cave(lx - InfernalPrison.PXS, lz, 14);      // the prison stands apart now: plain Nether round it
            if (inf == null || !prison && Infernal.out(lx, lz) >= Infernal.BLEND) continue;
            org.bukkit.block.Biome bm = prison ? biome("minecraft:nether_wastes", "minecraft:nether_wastes") : inf;
            if (bm == null) continue;
            for (int y = Math.max(prison ? 0 : Infernal.CRUST - 2, minY); y < Math.min(256, maxY); y += 4) w.setBiome(wx, y, wz, bm);
        }
        ch.getPersistentDataContainer().set(done, PersistentDataType.INTEGER, VERSION);
        if (ch.getX() == (Infernal.HARBOR_X + CX) >> 4 && ch.getZ() == (Infernal.HARBOR_Z + CZ) >> 4) Bukkit.getScheduler().runTaskLater(plugin, () -> navySpawn(w, false), 40L);
        try { w.refreshChunk(ch.getX(), ch.getZ()); } catch (Throwable ignored) { }
        if (j.gone != null) for (Entity en : ch.getEntities()) if (en instanceof Player p && p.getEyeLocation().getBlock().getType().isOccluding()) {
            Location to = new Location(w, Infernal.PX + CX + 0.5, Infernal.FLOOR + 1, Infernal.CASTLE_Z0 - 6 + CZ + 0.5);     // the old prison was filled in round them
            passing.add(p.getUniqueId()); p.teleport(to); Bukkit.getScheduler().runTaskLater(plugin, () -> passing.remove(p.getUniqueId()), 5L);
            p.sendMessage(ChatColor.GOLD + "The old prison here is gone (it moved): you were put by the castle.");
        }
    }

    private final Map<String, org.bukkit.block.Biome> biomes = new HashMap<>();
    private org.bukkit.block.Biome biome(String key, String fallback) {
        return biomes.computeIfAbsent(key, k -> {
            org.bukkit.block.Biome b = lookup(k);
            return b != null ? b : lookup(fallback);
        });
    }
    private static org.bukkit.block.Biome lookup(String key) {
        try { return Registry.BIOME.get(NamespacedKey.fromString(key)); } catch (Throwable t) { return null; }
    }

    // ------------------------------------------------------------------ the Ghast Navy

    static final String NAVY = "faultline_navy";
    private final Set<UUID> navy = new HashSet<>();

    /** Six harnessed happy ghasts, one at each boom of the harbor tower. Spawned once (the tower's chunk remembers). */
    private void navySpawn(World w, boolean again) {
        NamespacedKey k = new NamespacedKey(plugin, "infernal_navy");
        Chunk ch = w.getChunkAt((Infernal.HARBOR_X + CX) >> 4, (Infernal.HARBOR_Z + CZ) >> 4);
        if (!again && ch.getPersistentDataContainer().has(k, PersistentDataType.BYTE)) return;
        org.bukkit.entity.EntityType type;
        try { type = org.bukkit.entity.EntityType.valueOf("HAPPY_GHAST"); } catch (IllegalArgumentException ex) { plugin.getLogger().info("[Infernal] this server has no happy ghasts: the navy's moorings stay empty."); return; }
        if (again) for (UUID id : new ArrayList<>(navy)) { org.bukkit.entity.Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); navy.remove(id); }
        String[] harness = {"LIGHT_BLUE_HARNESS", "BLACK_HARNESS", "RED_HARNESS", "LIGHT_BLUE_HARNESS", "BLACK_HARNESS", "RED_HARNESS"};
        for (int i = 0; i < 6; i++) {
            int[] m = Infernal.mooring(i);
            Location at = new Location(w, m[0] + CX + 0.5, m[1], m[2] + CZ + 0.5);
            try {
                org.bukkit.entity.Entity e = w.spawnEntity(at, type, false);
                e.addScoreboardTag(NAVY); e.addScoreboardTag(NAVY + "_" + i);
                e.setPersistent(true);
                e.customName(net.kyori.adventure.text.Component.text("Navy Ghast " + (i + 1), net.kyori.adventure.text.format.NamedTextColor.AQUA));
                if (e instanceof org.bukkit.entity.LivingEntity le) {
                    le.setRemoveWhenFarAway(false);
                    Material h = Material.matchMaterial(harness[i]);
                    if (h != null && le.getEquipment() != null) try { le.getEquipment().setItem(EquipmentSlot.valueOf("BODY"), new ItemStack(h)); } catch (Throwable ignored) { }
                }
                navy.add(e.getUniqueId());
            } catch (Throwable t) { plugin.getLogger().warning("[Infernal] couldn't spawn a navy ghast: " + t); return; }
        }
        ch.getPersistentDataContainer().set(k, PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler
    public void onEntities(org.bukkit.event.world.EntitiesLoadEvent e) {
        if (!ours(e.getWorld())) return;
        for (org.bukkit.entity.Entity en : e.getEntities()) if (en.getScoreboardTags().contains(NAVY)) navy.add(en.getUniqueId());
    }

    /** A riderless navy ghast that drifted more than 45 blocks from its boom goes back to it. */
    private void navyTether(World w) {
        for (UUID id : new ArrayList<>(navy)) {
            org.bukkit.entity.Entity e = Bukkit.getEntity(id);
            if (e == null) continue;
            if (e.isDead()) { navy.remove(id); continue; }
            if (!e.getPassengers().isEmpty()) continue;
            int i = -1;
            for (String t : e.getScoreboardTags()) if (t.startsWith(NAVY + "_")) try { i = Integer.parseInt(t.substring(NAVY.length() + 1)); } catch (NumberFormatException ignored) { }
            if (i < 0) continue;
            int[] m = Infernal.mooring(i);
            Location home = new Location(w, m[0] + CX + 0.5, m[1], m[2] + CZ + 0.5);
            if (!e.getWorld().equals(w) || e.getLocation().distanceSquared(home) > 45 * 45) e.teleport(home);
        }
    }

    // ------------------------------------------------------------------ where things are

    private static int lx(Location l) { return l.getBlockX() - CX; }
    private static int lz(Location l) { return l.getBlockZ() - CZ; }
    boolean inDome(Location l) { return ours(l.getWorld()) && (InfernalApi.inInfernal(l.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ()) || InfernalPrison.inside(lx(l), l.getBlockY(), lz(l))); }
    boolean inPrison(Location l) { return ours(l.getWorld()) && InfernalPrison.inside(lx(l), l.getBlockY(), lz(l)); }
    /** A block of the prison: local x / z, PRISON-space y (the prison is drawn PY lower than it is written). */
    private static final int QX = CX + InfernalPrison.PXS;      // the prison's x origin in the world
    private Block at(World w, int x, int y, int z) { return w.getBlockAt(x + QX, y + PY, z + CZ); }
    /** Prison staff: the permission, or an outlaw who isn't locked up (the outlaws run this prison). Asked at most every 5 s per player. */
    private boolean staff(Player p) {
        if (p.hasPermission("faultlineworld.prison")) return true;
        if (inmates.containsKey(p.getUniqueId())) return false;
        long now = System.currentTimeMillis();
        long[] c = outlawCache.get(p.getUniqueId());
        if (c == null || now - c[0] > 5000) { c = new long[]{now, outlaw(p) ? 1 : 0}; outlawCache.put(p.getUniqueId(), c); }
        return c[1] == 1;
    }
    private final Map<UUID, long[]> outlawCache = new java.util.HashMap<>();

    // ------------------------------------------------------------------ the base: no mobs, no spreading fire

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        Location l = e.getLocation();
        if (!ours(l.getWorld())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.SPAWNER_EGG || r == CreatureSpawnEvent.SpawnReason.COMMAND || r == CreatureSpawnEvent.SpawnReason.CUSTOM) return;
        int x = lx(l), z = lz(l);
        if (InfernalPrison.inside(x, l.getBlockY(), z) || l.getBlockY() >= Infernal.CRUST && Infernal.out(x, z) < 1 && Infernal.baseZone(x, z)) e.setCancelled(true);
    }

    /** The castle's water is LAVA (no water in the Nether), every drop of it, and it stays exactly where the build had it:
     *  it never flows, spreads or dries up. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        Block b = e.getBlock();
        if (b.getType() == Material.LAVA && ours(b.getWorld()) && Infernal.castleBox(b.getX() - CX, b.getY(), b.getZ() - CZ)) { e.setCancelled(true); return; }
        // no lava falls in the Infernal: lava above the lakes never runs down or off a ledge (it only sits where it is)
        if (b.getType() == Material.LAVA && noFalls() && ours(b.getWorld()) && b.getY() > Infernal.LAVA + 1
                && InfernalApi.inInfernal(b.getWorld(), b.getX(), b.getY(), b.getZ())) e.setCancelled(true);
    }
    private boolean noFalls() { return plugin.getConfig().getBoolean("infernal.no-lava-falls", true); }

    /** Takes out the lava falls already standing in a chunk (the Nether's own springs that the Infernal's cavern opened up, and
     *  older paints' pouring pillar): flowing lava above the lakes goes, a source with air under it or beside it turns to rock.
     *  Read from a snapshot off the main thread, put in on the main thread. */
    void dryFalls(Chunk ch, boolean force) {
        if (!noFalls()) return;
        int cbx = (ch.getX() << 4) - CX, cbz = (ch.getZ() << 4) - CZ;
        if (!Infernal.ready || Infernal.out(cbx + 8, cbz + 8) > Infernal.BLEND + 0.3) return;
        if (!force && ch.getPersistentDataContainer().has(dried, PersistentDataType.BYTE)) return;
        org.bukkit.ChunkSnapshot snap = ch.getChunkSnapshot(false, false, false);
        World w = ch.getWorld(); int cx = ch.getX(), cz = ch.getZ();
        int y0 = Infernal.LAVA + 2, y1 = Math.min(w.getMaxHeight() - 2, 250);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            java.util.List<int[]> out = new ArrayList<>();
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int wx = (cx << 4) + x, wz = (cz << 4) + z;
                if (InfernalPrison.footprint(wx - CX, wz - CZ)) continue;
                for (int y = y0; y <= y1; y++) {
                    if (snap.getBlockType(x, y, z) != Material.LAVA) continue;
                    if (Infernal.castleBox(wx - CX, y, wz - CZ)) continue;
                    BlockData d = snap.getBlockData(x, y, z);
                    int lvl = d instanceof org.bukkit.block.data.Levelled l ? l.getLevel() : 0;
                    if (lvl != 0) { out.add(new int[]{wx, y, wz, 0}); continue; }
                    boolean open = snap.getBlockType(x, y - 1, z).isAir();
                    if (!open) for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int nx = x + o[0], nz = z + o[1];
                        if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
                        Material m = snap.getBlockType(nx, y, nz);
                        if (m.isAir() || m == Material.LAVA && snap.getBlockData(nx, y, nz) instanceof org.bukkit.block.data.Levelled l2 && l2.getLevel() != 0) { open = true; break; }
                    }
                    if (open) out.add(new int[]{wx, y, wz, 1});
                }
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!w.isChunkLoaded(cx, cz)) return;
                for (int[] a : out) {
                    Block b = w.getBlockAt(a[0], a[1], a[2]);
                    if (b.getType() != Material.LAVA) continue;
                    b.setBlockData(a[3] == 0 ? Bukkit.createBlockData(Material.AIR) : Infernal.rock(a[0] - CX, a[1], a[2] - CZ), false);
                }
                w.getChunkAt(cx, cz).getPersistentDataContainer().set(dried, PersistentDataType.BYTE, (byte) 1);
                if (!out.isEmpty()) driedCount += out.size();
            });
        });
    }
    private final NamespacedKey dried;
    int driedCount;

    @EventHandler(ignoreCancelled = true)
    public void onLevel(FluidLevelChangeEvent e) {
        Block b = e.getBlock();
        if (b.getType() == Material.LAVA && ours(b.getWorld()) && Infernal.castleBox(b.getX() - CX, b.getY(), b.getZ() - CZ)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true) public void onBurn(BlockBurnEvent e) { if (inDome(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(ignoreCancelled = true) public void onIgnite(BlockIgniteEvent e) {
        if (e.getCause() != BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL && e.getCause() != BlockIgniteEvent.IgniteCause.FIREBALL && inDome(e.getBlock().getLocation())) e.setCancelled(true);
    }
    @EventHandler(ignoreCancelled = true) public void onSpread(BlockSpreadEvent e) { if (e.getSource().getType() == Material.FIRE && inDome(e.getBlock().getLocation())) e.setCancelled(true); }

    // ------------------------------------------------------------------ the prison's rules

    private static boolean goodPick(ItemStack it) {
        if (it == null) return false;
        Material m = it.getType();
        return m == Material.IRON_PICKAXE || m == Material.DIAMOND_PICKAXE || m == Material.NETHERITE_PICKAXE;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!inPrison(e.getBlock().getLocation())) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE && staff(p)) return;
        // nothing in the prison can be mined (owner). `prison.breakable: true` = the old rule: an iron pickaxe or better
        if (plugin.getConfig().getBoolean("prison.breakable", false) && goodPick(p.getInventory().getItemInMainHand())) return;
        e.setCancelled(true);
        tell(p, ChatColor.RED + "The prison can't be mined.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!inPrison(e.getBlock().getLocation())) return;
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.CREATIVE && staff(p)) return;
        if (inmates.containsKey(p.getUniqueId()) || !plugin.getConfig().getBoolean("prison.breakable", false)) e.setCancelled(true);      // nothing could be mined back out
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) { if (inmates.containsKey(e.getPlayer().getUniqueId()) && inPrison(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) { if (inmates.containsKey(e.getPlayer().getUniqueId()) && inPrison(e.getBlock().getLocation())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { if (ours(e.getLocation().getWorld())) e.blockList().removeIf(b -> InfernalPrison.inside(b.getX() - CX, b.getY(), b.getZ() - CZ)); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { if (ours(e.getBlock().getWorld())) e.blockList().removeIf(b -> InfernalPrison.inside(b.getX() - CX, b.getY(), b.getZ() - CZ)); }
    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (inPrison(b.getLocation())) { e.setCancelled(true); return; } }
    @EventHandler(ignoreCancelled = true)
    public void onPistonBack(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (inPrison(b.getLocation())) { e.setCancelled(true); return; } }

    /** No Nether portal in the Infernal (not its blend ring), the base or the prison: none can be lit there, and none leads there. */
    boolean noPortal(Location l) {
        if (l == null || !ours(l.getWorld())) return false;
        int x = l.getBlockX() - CX, z = l.getBlockZ() - CZ;
        return Infernal.out(x, z) < 1.05 || InfernalPrison.footprint(x, z); // the biome itself (v2: its blend ring is ordinary Nether)
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortalMade(org.bukkit.event.world.PortalCreateEvent e) {
        for (org.bukkit.block.BlockState b : e.getBlocks()) if (noPortal(b.getLocation())) {
            e.setCancelled(true);
            if (e.getEntity() instanceof Player p) tell(p, ChatColor.RED + "Portals don't open in the Infernal.");
            return;
        }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortalTrip(PlayerPortalEvent e) {
        if (!noPortal(e.getTo())) return;
        e.setCancelled(true);
        tell(e.getPlayer(), ChatColor.RED + "This portal would open in the Infernal. It leads nowhere.");
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortalTripEntity(org.bukkit.event.entity.EntityPortalEvent e) { if (noPortal(e.getTo())) e.setCancelled(true); }

    /** Nobody teleports out of the prison (commands, plugins, pearls, chorus fruit, portals): you walk out, or you're dug out. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        if (passing.contains(p.getUniqueId()) || e.getTo() == null || !inPrison(e.getFrom())) return;
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL && !inmates.containsKey(p.getUniqueId())) return;     // the Modern Portal: the way out for visitors
        if (staff(p) && !inmates.containsKey(p.getUniqueId())) return;
        if (inPrison(e.getTo())) {
            // a pearl or fruit can't carry an inmate through their own cell's walls either
            if (inmates.containsKey(p.getUniqueId()) && (e.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || e.getCause() == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)) { e.setCancelled(true); tell(p, ChatColor.RED + "Nothing carries you out of here."); }
            return;
        }
        e.setCancelled(true);
        tell(p, ChatColor.RED + "You can't teleport out of the prison.");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCommandLine(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!inPrison(p.getLocation()) || staff(p) && !inmates.containsKey(p.getUniqueId())) return;
        String label = e.getMessage().substring(1).split("\\s+")[0].toLowerCase(Locale.ROOT);
        if (label.contains(":")) label = label.substring(label.indexOf(':') + 1);
        List<String> blocked = plugin.getConfig().getStringList("prison.blocked-commands");
        if (blocked.isEmpty()) blocked = List.of("tpa", "tpahere", "tpaccept", "tpyes", "tpask", "call", "home", "homes", "spawn", "warp", "warps", "back", "rtp", "wild", "tpr", "den", "dome", "halcyon", "offtp", "lastdeath");
        if (!blocked.contains(label)) return;
        e.setCancelled(true);
        p.sendMessage(ChatColor.RED + "You can't use that in the prison.");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent e) {
        Integer cell = inmates.get(e.getPlayer().getUniqueId());
        World w = world();
        if (cell == null || w == null) return;
        e.setRespawnLocation(cellSpot(w, cell));
    }

    private Location cellSpot(World w, int cell) {
        int[] c = CELLS.get(cell < 0 ? CELLS.size() - 1 : Math.max(0, Math.min(CELLS.size() - 2, cell)));   // -1 = the Vault (always the last one)
        return new Location(w, c[0] + QX + 0.5, c[1] + PY, c[2] + CZ + 0.5);
    }

    private void tell(Player p, String msg) {
        long now = System.currentTimeMillis();
        Long last = told.get(p.getUniqueId());
        if (last != null && now - last < 1500) return;
        told.put(p.getUniqueId(), now);
        p.sendActionBar(net.kyori.adventure.text.Component.text(ChatColor.stripColor(msg), net.kyori.adventure.text.format.NamedTextColor.RED));
    }

    // ------------------------------------------------------------------ the machines

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null) return;
        Block b = e.getClickedBlock();
        if (!ours(b.getWorld())) return;
        Ctl c = controls.get(key(b.getX() - QX, b.getY() - PY, b.getZ() - CZ));
        Player p = e.getPlayer();
        if (c == null) {
            if ((b.getType() == Material.IRON_DOOR || b.getType() == Material.IRON_BARS || b.getType() == Material.CHISELED_POLISHED_BLACKSTONE) && cellDoor(p, b)) { e.setCancelled(true); return; }
            // any other iron door in the prison (the solitary block's): staff open and shut it by hand
            if (b.getType() == Material.IRON_DOOR && !inmates.containsKey(p.getUniqueId()) && !lockdown && b.getBlockData() instanceof org.bukkit.block.data.type.Door dr) {
                Block lower = dr.getHalf() == org.bukkit.block.data.Bisected.Half.TOP ? b.getRelative(0, -1, 0) : b;
                boolean nowOpen = !dr.isOpen();
                for (int i = 0; i < 2; i++) { Block h = lower.getRelative(0, i, 0); if (h.getBlockData() instanceof org.bukkit.block.data.type.Door hd) { hd.setOpen(nowOpen); h.setBlockData(hd, false); } }
                b.getWorld().playSound(b.getLocation(), nowOpen ? org.bukkit.Sound.BLOCK_IRON_DOOR_OPEN : org.bukkit.Sound.BLOCK_IRON_DOOR_CLOSE, 1f, 0.8f);
                e.setCancelled(true); return;
            }
            // the outlaws' way: the slab over the shaft and the false wall move for an outlaw's hand (and staff's)
            for (String id : new String[]{"outlaw_top", "outlaw_wall"}) {
                Gate g = GATES.get(id);
                if (g == null) continue;
                int x = b.getX() - QX, z = b.getZ() - CZ, y = b.getY() - PY;
                if (x < g.x0 || x > g.x1 || z < g.z0 || z > g.z1 || y < g.y0 || y > g.y1) continue;
                if (staff(p)) { gate(b.getWorld(), id, true, 100); e.setCancelled(true); }   // staff() counts free outlaws, never a jailed one
                return;
            }
            return;
        }
        boolean isLever = b.getType() == Material.LEVER;
        if (inmates.containsKey(p.getUniqueId())) { e.setCancelled(true); tell(p, ChatColor.RED + "Inmates don't touch the controls."); return; }
        String role = c.role;
        if ((lockdown || alarm()) && !role.equals("lockdown") && !(staff(p) && p.getGameMode() == GameMode.CREATIVE)) {
            e.setCancelled(true);
            tell(p, ChatColor.RED + (lockdown ? "LOCKDOWN: every control is dead." : "ALARM: the gates are sealed."));
            b.getWorld().playSound(b.getLocation(), Sound.BLOCK_IRON_TRAPDOOR_CLOSE, 0.8f, 0.5f);
            return;
        }
        World w = b.getWorld();
        if (!isLever) {
            if (role.startsWith("open:")) { gate(w, role.substring(5), true, 160); return; }
            switch (role) {
                case "air:out" -> airlock(w, "maw_out", p);
                case "air:in" -> airlock(w, "maw_in", p);
                case "air:mid" -> airlock(w, open.contains("maw_out") ? "maw_in" : open.contains("maw_in") ? "maw_out" : lastAir.equals("maw_out") ? "maw_in" : "maw_out", p);
                default -> { }
            }
            return;
        }
        // a lever: read it once the game has thrown it
        Bukkit.getScheduler().runTask(plugin, () -> {
            boolean on = b.getBlockData() instanceof Powerable pw && pw.isPowered();
            if (role.startsWith("gate:")) gate(w, role.substring(5), on, 0);
            else if (role.equals("curtain")) curtain(w, on);
            else if (role.equals("lockdown")) lockdown(w, on, p.getName());
        });
    }

    /** An outlaw = an ability holder (FaultlineItems' Abilities, asked by reflection: the two plugins don't link). */
    private boolean outlaw(Player p) {
        try {
            org.bukkit.plugin.Plugin items = Bukkit.getPluginManager().getPlugin("FaultlineItems");
            if (items == null) return false;
            java.lang.reflect.Field fa = items.getClass().getDeclaredField("abilities"); fa.setAccessible(true);
            Object ab = fa.get(items);
            if (ab == null) return false;
            java.lang.reflect.Method of = ab.getClass().getDeclaredMethod("of", Player.class); of.setAccessible(true);
            Object kind = of.invoke(ab, p);
            if (kind == null) return false;
            for (java.lang.reflect.Method m : ab.getClass().getDeclaredMethods()) if (m.getName().equals("outlaw") && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(kind)) { m.setAccessible(true); return Boolean.TRUE.equals(m.invoke(ab, kind)); }
            return true;
        } catch (Throwable t) { return false; }
    }

    private boolean alarm() { return System.currentTimeMillis() < alarmUntil; }

    /** The Maw: the two gates never stand open together. */
    private void airlock(World w, String want, Player p) {
        String other = want.equals("maw_out") ? "maw_in" : "maw_out";
        lastAir = want;
        if (open.contains(other) || moving.contains(other)) {
            tell(p, ChatColor.YELLOW + "The other gate is closing first...");
            gate(w, other, false, 0);
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!lockdown && !alarm()) gate(w, want, true, 160); }, 24L);
        } else gate(w, want, true, 160);
    }

    /** Raises (opens) or drops a gate, a row every 2 ticks. {@code autoClose} > 0 = it drops again after that many ticks. */
    private void gate(World w, String id, boolean wantOpen, int autoClose) {
        Gate g = GATES.get(id);
        if (g == null) return;                               // a gate that no longer exists (the old checkpoints')
        if (g == null || moving.contains(id) || open.contains(id) == wantOpen) return;
        moving.add(id);
        BlockData bars = Infernal.b(g.bars), air = Material.AIR.createBlockData();
        int rows = g.y1 - g.y0 + 1;
        Location mid = new Location(w, (g.x0 + g.x1) / 2.0 + QX + 0.5, g.y0 + PY, (g.z0 + g.z1) / 2.0 + CZ + 0.5);
        w.playSound(mid, wantOpen ? Sound.BLOCK_IRON_DOOR_OPEN : Sound.BLOCK_IRON_DOOR_CLOSE, 1.2f, 0.5f);
        for (int i = 0; i < rows; i++) {
            int row = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                int y = wantOpen ? g.y0 + row : g.y1 - row;
                for (int x = g.x0; x <= g.x1; x++) for (int z = g.z0; z <= g.z1; z++) {
                    Block b = at(w, x, y, z);
                    if (b.getChunk().isLoaded()) b.setBlockData(wantOpen ? air : bars, false);
                }
                w.playSound(mid, Sound.BLOCK_CHAIN_PLACE, 0.9f, wantOpen ? 0.7f : 0.5f);
                if (row == rows - 1) {
                    moving.remove(id);
                    if (wantOpen) open.add(id); else { open.remove(id); w.playSound(mid, Sound.BLOCK_ANVIL_LAND, 0.4f, 0.5f); }
                    if (wantOpen && autoClose > 0) Bukkit.getScheduler().runTaskLater(plugin, () -> gate(w, id, false, 0), autoClose);
                }
            }, 2L * i + 1);
        }
    }

    /** The corridor's lava curtain: the drain's grate slides away, then lava drops out of the roof. */
    private void curtain(World w, boolean on) {
        if (!InfernalPrison.CHECKPOINTS) return;             // there is no lava curtain any more
        if (curtain == on) return;
        curtain = on; saveData();
        Location mid = new Location(w, CUR_X + QX + 0.5, DECK + 2 + PY, MZ + CZ + 0.5);
        if (on) {
            w.playSound(mid, Sound.BLOCK_PISTON_CONTRACT, 1f, 0.6f);
            for (int z = MZ - 2; z <= MZ + 2; z++) at(w, CUR_X, DECK, z).setType(Material.AIR, false);
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (!curtain) return; for (int z = MZ - 2; z <= MZ + 2; z++) at(w, CUR_X, CUR_Y, z).setType(Material.LAVA, true); w.playSound(mid, Sound.ITEM_BUCKET_EMPTY_LAVA, 1.2f, 0.6f); }, 12L);
        } else {
            for (int z = MZ - 2; z <= MZ + 2; z++) at(w, CUR_X, CUR_Y, z).setType(Material.AIR, true);
            w.playSound(mid, Sound.BLOCK_LAVA_EXTINGUISH, 1f, 0.7f);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (curtain) return;
                for (int z = MZ - 2; z <= MZ + 2; z++) { for (int y = DECK - 3; y < CUR_Y; y++) { Block b = at(w, CUR_X, y, z); if (b.getType() == Material.LAVA) b.setType(Material.AIR, false); } at(w, CUR_X, DECK, z).setBlockData(Infernal.GRATE, false); }
                w.playSound(mid, Sound.BLOCK_PISTON_EXTEND, 1f, 0.6f);
            }, 100L);
        }
    }

    private final Set<Long> openCells = new HashSet<>();

    /** A cell's door: its two bars, or the keystone over them, clicked = the bars lift / drop. */
    private boolean cellDoor(Player p, Block b) {
        int[] d = InfernalPrison.door(b.getX() - CX, b.getY(), b.getZ() - CZ);
        if (d == null) return false;
        if (inmates.containsKey(p.getUniqueId())) { tell(p, ChatColor.RED + "Inmates don't touch the doors."); return true; }
        if ((lockdown || alarm()) && !(staff(p) && p.getGameMode() == GameMode.CREATIVE)) { tell(p, ChatColor.RED + (lockdown ? "LOCKDOWN: every door is sealed." : "ALARM: the doors are sealed.")); return true; }
        long k = key(d[0], d[1], d[2]);
        World w = b.getWorld();
        Block lower = at(w, d[0], d[1], d[2]);
        boolean open = !(lower.getBlockData() instanceof org.bukkit.block.data.Openable op) || op.isOpen();
        setCell(w, d, open);
        if (open) openCells.remove(k); else openCells.add(k);
        w.playSound(lower.getLocation(), open ? Sound.BLOCK_IRON_DOOR_CLOSE : Sound.BLOCK_IRON_DOOR_OPEN, 1f, 0.7f);
        return true;
    }
    private void setCell(World w, int[] d, boolean shut) {
        String face = DOOR_FACE[d[3]];
        for (int y = d[1]; y <= d[1] + 1; y++) {
            Block c = at(w, d[0], y, d[2]);
            if (!c.getWorld().isChunkLoaded(c.getX() >> 4, c.getZ() >> 4)) continue;
            // an old cell (bars) or a door someone mined: a fresh iron door either way
            c.setBlockData(Infernal.b("iron_door[facing=" + face + ",half=" + (y == d[1] ? "lower" : "upper") + ",hinge=left,open=" + !shut + ",powered=false]"), false);
        }
    }

    private void lockdown(World w, boolean on, String by) {
        if (lockdown == on) return;
        lockdown = on; saveData();
        lamps(w, on);
        if (on) {
            for (String id : new ArrayList<>(open)) gate(w, id, false, 0);
            curtain(w, true);
            for (Long k : new ArrayList<>(openCells)) { int x = (int) (k >> 40) - 4096, y = (int) ((k >> 26) & 0x3FFF), z = (int) (k & 0x3FFFFFF) - 4096; int[] d = InfernalPrison.door(x + InfernalPrison.PXS, y + PY, z); if (d != null) setCell(w, d, true); }
            openCells.clear();
            // the levers that no longer match what they drive are thrown back
            for (Ctl c : CTLS) if (c.role.startsWith("gate:")) lever(w, c, false); else if (c.role.equals("curtain")) lever(w, c, true);
        }
        for (Ctl c : CTLS) if (c.role.equals("lockdown")) lever(w, c, on);
        for (Player p : w.getPlayers()) if (inPrison(p.getLocation())) {
            p.sendTitle(on ? ChatColor.DARK_RED + "LOCKDOWN" : ChatColor.GRAY + "Lockdown lifted", "", 5, 50, 15);
            p.playSound(p.getLocation(), on ? Sound.BLOCK_BELL_RESONATE : Sound.BLOCK_BEACON_DEACTIVATE, 1.5f, 0.5f);
        }
        plugin.getLogger().info("[Prison] lockdown " + (on ? "ON" : "off") + " by " + by);
    }

    private void lever(World w, Ctl c, boolean on) {
        Block b = at(w, c.x, c.y, c.z);
        if (b.getChunk().isLoaded() && b.getBlockData() instanceof Powerable pw && b.getType() == Material.LEVER && pw.isPowered() != on) { pw.setPowered(on); b.setBlockData((BlockData) pw, false); }
    }

    private void lamps(World w, boolean lit) {
        BlockData d = Infernal.b("redstone_lamp[lit=" + lit + "]");
        for (int[] l : LAMPS) { Block b = at(w, l[0], l[1], l[2]); if (b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4) && b.getType() == Material.REDSTONE_LAMP) b.setBlockData(d, false); }
        for (int x = SCAN[0] + 1; x <= SCAN[0] + 2; x++) for (int z = MZ - 2; z <= MZ + 2; z++) for (int y = DECK + 6; y <= DECK + 7; y++) { Block b = at(w, x, y, z); if (b.getWorld().isChunkLoaded(b.getX() >> 4, b.getZ() >> 4) && b.getType() == Material.REDSTONE_LAMP) b.setBlockData(d, false); }
    }

    private static final Set<Material> CONTRABAND = EnumSet.of(Material.ENDER_PEARL, Material.CHORUS_FRUIT, Material.TNT, Material.END_CRYSTAL, Material.TNT_MINECART, Material.WIND_CHARGE);

    /** The scanner: anyone walking through the detector with a pickaxe, pearls, chorus fruit or explosives trips the alarm. */
    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Location t = e.getTo();
        if (t == null || t.getBlockX() == e.getFrom().getBlockX() && t.getBlockZ() == e.getFrom().getBlockZ()) return;
        if (!ours(t.getWorld())) return;
        int x = lx(t), z = lz(t), y = t.getBlockY();
        if (InfernalPrison.staffZone(x, y, z) && !staff(e.getPlayer()) && e.getPlayer().getGameMode() != GameMode.SPECTATOR) {
            Location f = e.getFrom(); int fx = lx(f), fz = lz(f), fy = f.getBlockY();
            boolean wasIn = InfernalPrison.staffZone(fx, fy, fz);
            if (!wasIn) { e.setTo(f); tell(e.getPlayer(), ChatColor.RED + "Staff only."); return; }
        }
        if (!InfernalPrison.CHECKPOINTS) return;
        if (x < SCAN[0] || x > SCAN[3] || z < SCAN[2] || z > SCAN[5] || y - PY < SCAN[1] || y - PY > SCAN[4]) return;
        Player p = e.getPlayer();
        if (staff(p) || p.getGameMode() == GameMode.SPECTATOR || !plugin.getConfig().getBoolean("prison.scanner", true)) return;
        long now = System.currentTimeMillis();
        Long last = scanned.get(p.getUniqueId());
        if (last != null && now - last < 5000) return;
        scanned.put(p.getUniqueId(), now);
        String found = null;
        for (ItemStack it : p.getInventory().getContents()) {
            if (it == null) continue;
            Material m = it.getType();
            if (m.name().endsWith("_PICKAXE") || CONTRABAND.contains(m)) { found = m.name().toLowerCase(Locale.ROOT).replace('_', ' '); break; }
        }
        World w = t.getWorld();
        if (found == null) { w.playSound(t, Sound.BLOCK_NOTE_BLOCK_CHIME, 1f, 1.6f); return; }
        alarmUntil = now + plugin.getConfig().getInt("prison.alarm-seconds", 30) * 1000L;
        for (String id : new String[]{"maw_in", "maw_out", "hall", "pit"}) gate(w, id, false, 0);
        for (Ctl c : CTLS) if (c.role.equals("gate:hall")) lever(w, c, false);
        p.sendTitle(ChatColor.DARK_RED + "CONTRABAND", ChatColor.RED + found + " detected", 5, 50, 15);
        plugin.getLogger().info("[Prison] ALARM: " + p.getName() + " walked into the scanner carrying " + found);
        for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) o.sendMessage(ChatColor.DARK_RED + "[Prison] " + ChatColor.RED + "ALARM: " + p.getName() + " carried " + found + " into the scanner.");
    }

    private boolean flash;
    private int secs;
    private void second() {
        World w = world();
        if (w == null) return;
        if (++secs % 10 == 0) navyTether(w);
        // nobody dies under the world: the prison hangs in the empty space below the Nether's bedrock, and anyone who digs out of it
        // (or falls past it) is set back on its terrace (an inmate: in their cell) long before the void can hurt them
        for (Player p : w.getPlayers()) if (p.getLocation().getY() < InfernalPrison.Y0 + PY - 6 && InfernalPrison.footprint(lx(p.getLocation()), lz(p.getLocation())) && p.getGameMode() != GameMode.SPECTATOR) {
            Integer cell = inmates.get(p.getUniqueId());
            Location to = cell != null ? cellSpot(w, cell) : new Location(w, InfernalPrison.TX + 8 + QX + 0.5, DECK + 1 + PY, MZ + CZ + 0.5, 90, 0);
            p.setFallDistance(0); p.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
            passing.add(p.getUniqueId()); p.teleport(to); passing.remove(p.getUniqueId());
            p.setFallDistance(0);
            tell(p, ChatColor.GRAY + "There is nothing under the prison. You're set back inside.");
        }
        // the alarm: lamps flashing, a bell
        if (alarm() || flash) {
            flash = alarm() && !flash;
            if (!lockdown) lamps(w, flash);
            if (alarm()) w.playSound(new Location(w, SCAN[0] + QX, DECK + 3 + PY, MZ + CZ), Sound.BLOCK_BELL_USE, 3f, 0.6f);
        }
        sentences(w);
        // an inmate who got out of the prison alive is free
        for (UUID id : new ArrayList<>(inmates.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || p.isDead() || passing.contains(id)) continue;
            if (inPrison(p.getLocation())) continue;
            if (pendingCell.contains(id)) continue;
            inmates.remove(id); until.remove(id); since.remove(id); reasons.remove(id); jailers.remove(id); saveData();
            p.sendMessage(ChatColor.GOLD + "You're out of the prison. You're free.");
            plugin.getLogger().info("[Prison] " + p.getName() + " ESCAPED the prison at " + p.getLocation().getBlockX() + " " + p.getLocation().getBlockY() + " " + p.getLocation().getBlockZ());
            for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) o.sendMessage(ChatColor.DARK_RED + "[Prison] " + ChatColor.RED + p.getName() + " escaped the prison.");
        }
    }

    @EventHandler public void onOpJoin(PlayerJoinEvent e) {
        World w = world();
        if (e.getPlayer().isOp() && ours(w) && shallow(w)) Bukkit.getScheduler().runTaskLater(plugin, () -> e.getPlayer().sendMessage(SHALLOW.replace("{y}", String.valueOf(w.getMinHeight()))), 100L);
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { told.remove(e.getPlayer().getUniqueId()); scanned.remove(e.getPlayer().getUniqueId()); }

    // ------------------------------------------------------------------ data

    private void loadData() {
        if (!file.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        try { y.load(file); } catch (Exception ex) { plugin.getLogger().warning("[Prison] prison.yml couldn't be read (" + ex.getMessage() + "); it's kept as prison.yml.broken"); file.renameTo(new File(file.getParentFile(), "prison.yml.broken-" + System.currentTimeMillis())); return; }
        lockdown = y.getBoolean("lockdown"); curtain = y.getBoolean("curtain");
        var s = y.getConfigurationSection("inmates");
        if (s != null) for (String k : s.getKeys(false)) try { UUID id = UUID.fromString(k); inmates.put(id, s.getInt(k + ".cell")); inmateNames.put(id, s.getString(k + ".name", "?"));
            if (s.getLong(k + ".until") > 0) until.put(id, s.getLong(k + ".until"));
            if (s.getLong(k + ".since") > 0) since.put(id, s.getLong(k + ".since"));
            if (s.getString(k + ".reason") != null) reasons.put(id, s.getString(k + ".reason"));
            if (s.getString(k + ".by") != null) jailers.put(id, s.getString(k + ".by"));
            if (s.getBoolean(k + ".pending")) pendingCell.add(id); } catch (IllegalArgumentException ignored) { }
        // 2.0: the prison MOVED (its own place in the Nether, the Modern Portal the only way in): every inmate is put back in their cell
        if (y.getInt("layout", 0) < 2) { pendingCell.addAll(inmates.keySet()); y.set("layout", 2); saveData(); }
    }

    private void saveData() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("lockdown", lockdown); y.set("curtain", curtain); y.set("layout", 2);
        for (Map.Entry<UUID, Integer> e : inmates.entrySet()) { y.set("inmates." + e.getKey() + ".cell", e.getValue()); y.set("inmates." + e.getKey() + ".name", inmateNames.getOrDefault(e.getKey(), "?"));
            UUID id = e.getKey(); String k = "inmates." + id;
            if (until.containsKey(id)) y.set(k + ".until", until.get(id));
            if (since.containsKey(id)) y.set(k + ".since", since.get(id));
            if (reasons.containsKey(id)) y.set(k + ".reason", reasons.get(id));
            if (jailers.containsKey(id)) y.set(k + ".by", jailers.get(id));
            if (pendingCell.contains(id)) y.set(k + ".pending", true); }
        try {
            file.getParentFile().mkdirs();
            File tmp = new File(file.getParentFile(), "prison.yml.tmp");
            Files.writeString(tmp.toPath(), y.saveToString());
            try { Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (Exception ex) { Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
        } catch (Exception ex) { plugin.getLogger().warning("[Prison] couldn't save prison.yml: " + ex.getMessage()); }
    }

    // ------------------------------------------------------------------ commands

    static final String SHALLOW = ChatColor.RED + "" + ChatColor.BOLD + "[Infernal] THE PRISON CAN'T BE BUILT YET: " + ChatColor.RED + "this Nether only goes down to y {y}, and the prison is under the bedrock (down to y -160). The datapack that deepens the Nether isn't loaded: stop the server and start it again (twice after a new jar), then /fworld infernal build.";
    boolean shallow(World w) { return false; }      // the prison is in the Nether's own height again: no deeper Nether needed

    /** /fworld infernal ... */
    boolean infernalCommand(CommandSender s, String[] a) {
        World w = world();
        if (w == null) { s.sendMessage(ChatColor.RED + "There's no Nether world loaded."); return true; }
        String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "status";
        switch (sub) {
            case "tp", "prison", "castle", "statue" -> {
                if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                if (sub.equals("prison") && shallow(w)) { s.sendMessage(SHALLOW.replace("{y}", String.valueOf(w.getMinHeight()))); return true; }
                int x, y, z;
                if (sub.equals("prison")) { x = InfernalPrison.TX + 8 + InfernalPrison.PXS; y = DECK + 1 + PY; z = MZ; }
                else if (sub.equals("castle")) { x = Infernal.PX; y = Infernal.FLOOR + 1; z = Infernal.CASTLE_Z0 - 6; }
                else if (sub.equals("statue")) { x = Infernal.PX; y = Infernal.FLOOR + 1; z = Infernal.STATUE_Z - 74; }
                else { x = Infernal.PX; y = Infernal.FLOOR + 1; z = Infernal.STATUE_Z - 90; }       // on the road north of the statue
                Location to = new Location(w, x + CX + 0.5, y, z + CZ + 0.5, sub.equals("prison") ? 90 : 0, 0);
                passing.add(p.getUniqueId());
                w.getChunkAtAsync(to).thenAccept(c -> { p.teleport(to); Bukkit.getScheduler().runTaskLater(plugin, () -> passing.remove(p.getUniqueId()), 5L); });
                p.sendMessage(ChatColor.GOLD + "[Infernal] " + sub + ": " + to.getBlockX() + " " + to.getBlockY() + " " + to.getBlockZ() + " (chunks you reach before they're built finish a moment later)");
            }
            case "build" -> {
                wanted.clear();
                int far = Infernal.REACH + 16;
                int c0x = (CX - far) >> 4, c1x = (CX + far) >> 4, c0z = (CZ + Infernal.RZ - far) >> 4, c1z = (CZ + Infernal.RZ + far) >> 4;
                c0x -= 8; c1x += 8; c0z -= 8; c1z += 8;
                for (int cx = c0x; cx <= c1x; cx++) for (int cz = c0z; cz <= c1z; cz++) if (Infernal.touches((cx << 4) - CX, (cz << 4) - CZ)) wanted.add(ck(cx, cz));
                for (int cx = (QX + InfernalPrison.X0 - 20) >> 4; cx <= (QX + InfernalPrison.CE + 20) >> 4; cx++)              // the prison's own place, far out
                    for (int cz = (CZ + InfernalPrison.Z0 - 20) >> 4; cz <= (CZ + InfernalPrison.Z1 + 20) >> 4; cz++) wanted.add(ck(cx, cz));
                wantedTotal = wanted.size(); buildFor = s;
                if (shallow(w)) s.sendMessage(SHALLOW.replace("{y}", String.valueOf(w.getMinHeight())));
                s.sendMessage(ChatColor.GOLD + "[Infernal] building " + wantedTotal + " chunks round " + CX + ", " + CZ + " in " + w.getName() + " (a few minutes; chunks already built are skipped).");
            }
            case "nolava", "dry" -> {
                int r = 160;
                if (a.length > 2) try { r = Math.max(16, Math.min(512, Integer.parseInt(a[2]))); } catch (NumberFormatException ignored) { }
                Location c = s instanceof Player p ? p.getLocation() : new Location(w, CX, Infernal.FLOOR, CZ);
                if (!w.equals(c.getWorld())) c = new Location(w, CX, Infernal.FLOOR, CZ);
                int n = 0, before = driedCount;
                for (Chunk ch : w.getLoadedChunks()) {
                    double dx = (ch.getX() << 4) + 8 - c.getX(), dz = (ch.getZ() << 4) + 8 - c.getZ();
                    if (dx * dx + dz * dz <= (double) r * r) { dryFalls(ch, true); n++; }
                }
                int cnt = n, b0 = before;
                s.sendMessage(ChatColor.GOLD + "[Infernal] taking the lava falls out of " + n + " loaded chunks within " + r + " blocks...");
                Bukkit.getScheduler().runTaskLater(plugin, () -> s.sendMessage(ChatColor.GOLD + "[Infernal] done: " + (driedCount - b0) + " lava blocks removed in " + cnt + " chunks."), 60L);
            }
            case "navy" -> { navySpawn(w, true); s.sendMessage(ChatColor.GOLD + "[Infernal] the navy's six ghasts are at their booms (" + (Infernal.HARBOR_X + CX) + ", " + (Infernal.HARBOR_Z + CZ) + ")."); }
            case "harbor" -> {
                if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                Location to = new Location(w, Infernal.HARBOR_X + 20 + CX + 0.5, Infernal.FLOOR + 1, Infernal.HARBOR_Z + CZ + 0.5, 90, 0);
                w.getChunkAtAsync(to).thenAccept(c -> p.teleport(to));
            }
            case "rebuild" -> {
                if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                Chunk ch = p.getLocation().getChunk();
                ch.getPersistentDataContainer().remove(done); consider(ch);
                s.sendMessage(ChatColor.GOLD + "[Infernal] this chunk is being painted again.");
            }
            default -> { if (shallow(w)) s.sendMessage(SHALLOW.replace("{y}", String.valueOf(w.getMinHeight()))); s.sendMessage(ChatColor.GOLD + "[Infernal] " + (Infernal.ready ? "ready" : "NOT loaded (see the console)") + " in " + w.getName() + " at " + CX + ", " + CZ + " (floor y " + Infernal.FLOOR + "). "
                    + queue.size() + " chunks waiting to be painted. /fworld infernal <tp|statue|castle|harbor|prison|build|rebuild|nolava [radius]|navy>. Biome: "
                    + (lookup("faultline:infernal") != null ? "faultline:infernal" : "the datapack's biome isn't loaded yet (restart once more)")); }
        }
        return true;
    }

    // ------------------------------------------------------------------ /prison (2.0 overhaul)

    /** Per inmate: when the sentence ends (ms, 0 = until released), why, who jailed them, when, and whether they still have to be put in the cell (jailed while offline). */
    private final Map<UUID, Long> until = new HashMap<>(), since = new HashMap<>();
    private final Map<UUID, String> reasons = new HashMap<>(), jailers = new HashMap<>();
    private final Set<UUID> pendingCell = new HashSet<>();

    /** "30m", "2h", "1d12h", "90s"; forever / 0 / perm = 0. -1 = not a duration. */
    static long duration(String t) {
        if (t == null) return -1;
        t = t.toLowerCase(Locale.ROOT);
        if (t.equals("forever") || t.equals("perm") || t.equals("0") || t.equals("life")) return 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)([smhdw])").matcher(t);
        long ms = 0; int end = 0;
        while (m.find()) {
            if (m.start() != end) return -1;
            long n = Long.parseLong(m.group(1));
            ms += n * switch (m.group(2)) { case "s" -> 1000L; case "m" -> 60000L; case "h" -> 3600000L; case "d" -> 86400000L; default -> 604800000L; };
            end = m.end();
        }
        return end == t.length() && ms > 0 ? ms : -1;
    }
    static String span(long ms) {
        if (ms <= 0) return "0s";
        long s = ms / 1000, d = s / 86400, h = s % 86400 / 3600, m = s % 3600 / 60;
        return d > 0 ? d + "d " + h + "h" : h > 0 ? h + "h " + m + "m" : m > 0 ? m + "m " + s % 60 + "s" : s + "s";
    }
    private String cellName(int cell) { return cell < 0 ? "the Vault" : "cell " + (cell + 1); }
    private String sentence(UUID id) {
        long u = until.getOrDefault(id, 0L);
        return u <= 0 ? "until released" : span(u - System.currentTimeMillis()) + " left";
    }
    private UUID inmate(String name) {
        for (Map.Entry<UUID, String> e : inmateNames.entrySet()) if (e.getValue().equalsIgnoreCase(name) && inmates.containsKey(e.getKey())) return e.getKey();
        return null;
    }
    private void toCell(World w, Player t, int cell) {
        Location to = cellSpot(w, cell);
        passing.add(t.getUniqueId());
        w.getChunkAtAsync(to).thenAccept(c -> { t.leaveVehicle(); t.teleport(to); Bukkit.getScheduler().runTaskLater(plugin, () -> passing.remove(t.getUniqueId()), 5L); });
    }
    private void free(World w, UUID id, String why) {
        inmates.remove(id); until.remove(id); since.remove(id); reasons.remove(id); jailers.remove(id); pendingCell.remove(id); saveData();
        Player t = Bukkit.getPlayer(id);
        if (t == null) return;
        Location out = t.getRespawnLocation() != null && !inPrison(t.getRespawnLocation()) ? t.getRespawnLocation() : Bukkit.getWorlds().get(0).getSpawnLocation();
        passing.add(id);
        out.getWorld().getChunkAtAsync(out).thenAccept(c -> { t.teleport(out); Bukkit.getScheduler().runTaskLater(plugin, () -> passing.remove(id), 5L); });
        t.sendMessage(ChatColor.GOLD + why);
    }
    /** Every second: sentences that ran out, and inmates jailed while offline who are online now. */
    private void sentences(World w) {
        long now = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(inmates.keySet())) {
            long u = until.getOrDefault(id, 0L);
            Player t = Bukkit.getPlayer(id);
            if (u > 0 && now >= u && t != null) {
                String n = inmateNames.getOrDefault(id, "?");
                free(w, id, "Your sentence is over. You're free.");
                plugin.getLogger().info("[Prison] " + n + "'s sentence ended");
                for (Player o : Bukkit.getOnlinePlayers()) if (staff(o)) o.sendMessage(ChatColor.GOLD + "[Prison] " + ChatColor.GRAY + n + " served their sentence and was let out.");
            } else if (t != null && !t.isDead() && pendingCell.remove(id)) {
                toCell(w, t, inmates.get(id));
                t.sendMessage(ChatColor.DARK_RED + "You were sent to the prison while you were away" + (reasons.containsKey(id) ? ": " + reasons.get(id) : ".") + ChatColor.GRAY + " (" + sentence(id) + ")");
                saveData();
            }
        }
    }
    private static final String[][] HELP = {
            {"/prison", "who's inside, lockdown, alarm"},
            {"/prison jail <player> [cell|vault] [time] [reason]", "lock someone up (30m, 2h, 1d; no time = until released; works on offline players)"},
            {"/prison release <player>", "let them out"},
            {"/prison time <player> <time|forever>", "change a sentence"},
            {"/prison move <player> <cell|vault>", "another cell"},
            {"/prison info <player>", "cell, time left, reason, who jailed them"},
            {"/prison tp [player|cell <n>|vault|gate|pit]", "go there"},
            {"/prison bring <player>", "put an inmate back in their cell"},
            {"/prison lockdown [on|off]", "seal every door"},
            {"/prison alarm [off]", "ring the alarm for 30 s"},
    };

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        World w = world();
        if (w == null) { s.sendMessage(ChatColor.RED + "There's no Nether world loaded."); return true; }
        String sub = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : "list";
        // an inmate asking: their own sentence
        if (s instanceof Player ip && inmates.containsKey(ip.getUniqueId())) {
            UUID id = ip.getUniqueId();
            ip.sendMessage(ChatColor.DARK_RED + "[Prison] " + ChatColor.GRAY + "You're in " + cellName(inmates.get(id)) + " · " + ChatColor.WHITE + sentence(id)
                    + (reasons.containsKey(id) ? ChatColor.GRAY + " · for: " + ChatColor.WHITE + reasons.get(id) : ""));
            return true;
        }
        if (s instanceof Player sp && !staff(sp)) { s.sendMessage(ChatColor.RED + "Only the prison's staff can do that."); return true; }
        switch (sub) {
            case "help", "?" -> { s.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "The Prison"); for (String[] h : HELP) s.sendMessage(ChatColor.YELLOW + h[0] + ChatColor.DARK_GRAY + " - " + ChatColor.GRAY + h[1]); }
            case "jail", "arrest", "lock" -> {
                if (a.length < 2) { s.sendMessage(ChatColor.RED + "/prison jail <player> [cell 1-" + (CELLS.size() - 1) + "|vault] [time] [reason]"); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                org.bukkit.OfflinePlayer off = t != null ? t : Bukkit.getOfflinePlayerIfCached(a[1]);
                if (off == null) { s.sendMessage(ChatColor.RED + "Nobody called " + a[1] + " has played here."); return true; }
                UUID id = off.getUniqueId();
                int cell = Integer.MIN_VALUE, i = 2;
                if (a.length > i && a[i].equalsIgnoreCase("vault")) { cell = -1; i++; }
                else if (a.length > i && a[i].matches("\\d+") ) { cell = Math.max(1, Math.min(CELLS.size() - 1, Integer.parseInt(a[i]))) - 1; i++; }
                long dur = 0;
                if (a.length > i && duration(a[i]) >= 0) { dur = duration(a[i]); i++; }
                String reason = a.length > i ? String.join(" ", java.util.Arrays.copyOfRange(a, i, a.length)) : null;
                if (cell == Integer.MIN_VALUE) {
                    if (inmates.containsKey(id)) cell = inmates.get(id);
                    else { cell = 0; Set<Integer> used = new HashSet<>(inmates.values()); while (used.contains(cell) && cell < CELLS.size() - 2) cell++; }
                }
                String name = off.getName() == null ? a[1] : off.getName();
                inmates.put(id, cell); inmateNames.put(id, name);
                if (dur > 0) until.put(id, System.currentTimeMillis() + dur); else until.remove(id);
                since.put(id, System.currentTimeMillis()); jailers.put(id, s.getName());
                if (reason != null) reasons.put(id, reason); else reasons.remove(id);
                if (t != null) {
                    toCell(w, t, cell);
                    t.sendMessage(ChatColor.DARK_RED + "You've been locked in the prison" + (reason != null ? " for: " + ChatColor.WHITE + reason : ".") + ChatColor.GRAY + " (" + sentence(id) + ") /prison shows your sentence.");
                } else pendingCell.add(id);
                saveData();
                s.sendMessage(ChatColor.GOLD + "[Prison] " + name + " is in " + cellName(cell) + ChatColor.GRAY + " · " + sentence(id) + (t == null ? " · offline: they go to the cell when they join" : "") + (reason != null ? " · " + reason : ""));
                plugin.getLogger().info("[Prison] " + s.getName() + " jailed " + name + " (" + cellName(cell) + ", " + sentence(id) + (reason != null ? ", " + reason : "") + ")");
            }
            case "release", "free", "unjail" -> {
                if (a.length < 2) { s.sendMessage(ChatColor.RED + "/prison release <player>"); return true; }
                UUID id = inmate(a[1]);
                if (id == null) { s.sendMessage(ChatColor.RED + a[1] + " isn't an inmate."); return true; }
                free(w, id, "You've been released.");
                s.sendMessage(ChatColor.GOLD + "[Prison] " + a[1] + " is released.");
                plugin.getLogger().info("[Prison] " + s.getName() + " released " + a[1]);
            }
            case "time", "sentence" -> {
                UUID id = a.length > 2 ? inmate(a[1]) : null;
                long dur = a.length > 2 ? duration(a[2]) : -1;
                if (id == null || dur < 0) { s.sendMessage(ChatColor.RED + "/prison time <inmate> <30m|2h|1d|forever>"); return true; }
                if (dur > 0) until.put(id, System.currentTimeMillis() + dur); else until.remove(id);
                saveData();
                s.sendMessage(ChatColor.GOLD + "[Prison] " + a[1] + ": " + sentence(id) + ".");
                Player t = Bukkit.getPlayer(id);
                if (t != null) t.sendMessage(ChatColor.DARK_RED + "[Prison] " + ChatColor.GRAY + "Your sentence changed: " + ChatColor.WHITE + sentence(id));
            }
            case "move" -> {
                UUID id = a.length > 2 ? inmate(a[1]) : null;
                if (id == null || !(a[2].equalsIgnoreCase("vault") || a[2].matches("\\d+"))) { s.sendMessage(ChatColor.RED + "/prison move <inmate> <cell 1-" + (CELLS.size() - 1) + "|vault>"); return true; }
                int cell = a[2].equalsIgnoreCase("vault") ? -1 : Math.max(1, Math.min(CELLS.size() - 1, Integer.parseInt(a[2]))) - 1;
                inmates.put(id, cell); saveData();
                Player t = Bukkit.getPlayer(id);
                if (t != null) toCell(w, t, cell); else pendingCell.add(id);
                s.sendMessage(ChatColor.GOLD + "[Prison] " + a[1] + " moved to " + cellName(cell) + ".");
            }
            case "bring", "return" -> {
                UUID id = a.length > 1 ? inmate(a[1]) : null;
                Player t = id == null ? null : Bukkit.getPlayer(id);
                if (t == null) { s.sendMessage(ChatColor.RED + "/prison bring <online inmate>"); return true; }
                toCell(w, t, inmates.get(id));
                s.sendMessage(ChatColor.GOLD + "[Prison] " + t.getName() + " is back in " + cellName(inmates.get(id)) + ".");
            }
            case "info", "who" -> {
                UUID id = a.length > 1 ? inmate(a[1]) : null;
                if (id == null) { s.sendMessage(ChatColor.RED + (a.length > 1 ? a[1] + " isn't an inmate." : "/prison info <inmate>")); return true; }
                Player t = Bukkit.getPlayer(id);
                s.sendMessage(ChatColor.GOLD + "[Prison] " + ChatColor.WHITE + inmateNames.get(id) + ChatColor.GRAY + " · " + cellName(inmates.get(id)) + " · " + sentence(id) + (t == null ? " · offline" : inPrison(t.getLocation()) ? " · inside" : " · NOT in the prison right now"));
                s.sendMessage(ChatColor.GRAY + " jailed by " + jailers.getOrDefault(id, "?") + (since.containsKey(id) ? " " + span(System.currentTimeMillis() - since.get(id)) + " ago" : "") + (reasons.containsKey(id) ? " · for: " + ChatColor.WHITE + reasons.get(id) : ""));
            }
            case "tp", "goto" -> {
                if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                Location to;
                String what = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "gate";
                if (what.equals("vault")) to = cellSpot(w, -1);
                else if (what.equals("cell") && a.length > 2 && a[2].matches("\\d+")) to = cellSpot(w, Math.max(1, Math.min(CELLS.size() - 1, Integer.parseInt(a[2]))) - 1);
                else if (what.matches("\\d+")) to = cellSpot(w, Math.max(1, Math.min(CELLS.size() - 1, Integer.parseInt(what))) - 1);
                else if (what.equals("pit")) to = new Location(w, (InfernalPrison.PX0 + InfernalPrison.PX1) / 2 + QX + 0.5, DECK + 1 + PY, MZ + CZ + 0.5, 90, 0);
                else if (what.equals("gate") || what.equals("entrance")) to = new Location(w, InfernalPrison.TX + 8 + QX + 0.5, DECK + 1 + PY, MZ + CZ + 0.5, 90, 0);
                else {
                    UUID id = inmate(a[1]);
                    Player t = id == null ? null : Bukkit.getPlayer(id);
                    if (id == null) { s.sendMessage(ChatColor.RED + "/prison tp [inmate|cell <n>|vault|gate|pit]"); return true; }
                    to = t != null ? t.getLocation() : cellSpot(w, inmates.get(id));
                }
                passing.add(p.getUniqueId());
                Location f = to;
                f.getWorld().getChunkAtAsync(f).thenAccept(c -> { p.teleport(f); Bukkit.getScheduler().runTaskLater(plugin, () -> passing.remove(p.getUniqueId()), 5L); });
            }
            case "lockdown" -> {
                boolean on = a.length > 1 ? a[1].equalsIgnoreCase("on") : !lockdown;
                lockdown(w, on, s.getName());
                s.sendMessage(ChatColor.GOLD + "[Prison] lockdown " + (on ? "ON" : "off") + ".");
            }
            case "alarm" -> { alarmUntil = a.length > 1 && a[1].equalsIgnoreCase("off") ? 0 : System.currentTimeMillis() + 30000; s.sendMessage(ChatColor.GOLD + "[Prison] alarm " + (alarm() ? "ringing for 30 s" : "off") + "."); }
            default -> {
                int page = 1;
                if (a.length > 1 && a[1].matches("\\d+")) page = Integer.parseInt(a[1]); else if (sub.matches("\\d+")) page = Integer.parseInt(sub);
                List<UUID> ids = new ArrayList<>(inmates.keySet());
                int pages = Math.max(1, (ids.size() + 9) / 10);
                page = Math.max(1, Math.min(pages, page));
                s.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "The Prison " + ChatColor.GRAY + "· " + ids.size() + " inmate(s) · " + (CELLS.size() - 1) + " cells + the Vault"
                        + (lockdown ? ChatColor.DARK_RED + " · LOCKDOWN" : "") + (alarm() ? ChatColor.RED + " · ALARM" : ""));
                for (int i = (page - 1) * 10; i < Math.min(ids.size(), page * 10); i++) {
                    UUID id = ids.get(i);
                    Player t = Bukkit.getPlayer(id);
                    s.sendMessage(ChatColor.GRAY + " " + (t == null ? ChatColor.DARK_GRAY + "○ " : ChatColor.GREEN + "● ") + ChatColor.WHITE + inmateNames.getOrDefault(id, "?") + ChatColor.GRAY + " · " + cellName(inmates.get(id)) + " · " + sentence(id)
                            + (reasons.containsKey(id) ? " · " + reasons.get(id) : ""));
                }
                if (pages > 1) s.sendMessage(ChatColor.DARK_GRAY + "page " + page + "/" + pages + " · /prison list <page>");
                s.sendMessage(ChatColor.GRAY + "/prison help " + ChatColor.DARK_GRAY + "for every command");
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (s instanceof Player p && !staff(p)) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(List.of("jail", "release", "time", "move", "info", "tp", "bring", "list", "lockdown", "alarm", "help"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("jail")) { for (Player o : Bukkit.getOnlinePlayers()) out.add(o.getName()); }
        else if (a.length == 2 && List.of("release", "free", "time", "move", "info", "bring").contains(a[0].toLowerCase(Locale.ROOT))) { for (UUID id : inmates.keySet()) out.add(inmateNames.getOrDefault(id, "?")); }
        else if (a.length == 2 && a[0].equalsIgnoreCase("tp")) { out.addAll(List.of("gate", "pit", "vault", "cell")); for (UUID id : inmates.keySet()) out.add(inmateNames.getOrDefault(id, "?")); }
        else if (a.length == 2 && a[0].equalsIgnoreCase("lockdown")) out.addAll(List.of("on", "off"));
        else if (a.length == 3 && (a[0].equalsIgnoreCase("jail") || a[0].equalsIgnoreCase("move"))) out.addAll(List.of("vault", "1"));
        else if (a.length == 3 && a[0].equalsIgnoreCase("time") || a.length == 4 && a[0].equalsIgnoreCase("jail")) out.addAll(List.of("30m", "1h", "6h", "1d", "forever"));
        String pre = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(pre));
        return out;
    }
}
