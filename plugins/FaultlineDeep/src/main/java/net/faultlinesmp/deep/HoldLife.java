package net.faultlinesmp.deep;

import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Levelled;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The Sunken Hold at runtime (Hold.java draws it): its two blue portals (the glowing sheet, the lit frame, the light, and
 * the trip: one up to the Overworld, one to the Nether), its castle's water held still, the sea kept out, `/deep hold`,
 * and the hold's chunks rebuilt the first time they load if they were generated before it existed (an old Dark Ocean).
 */
final class HoldLife implements Listener {
    static final String TAG = "faultline_hold_portal";
    static final int VERSION = 2; // 2 = the statue faces the road (chunks drawn with it turned away are redrawn)
    final FaultlineDeep pl;
    final NamespacedKey doneKey;
    /** Per portal: the sheet / overlay displays while someone is near. */
    final List<List<ItemDisplay>> shown = new ArrayList<>();
    final Map<UUID, Integer> charge = new HashMap<>();
    final Map<UUID, Long> arrived = new HashMap<>();
    final Set<Long> openings = new HashSet<>(), frames = new HashSet<>();
    final ExecutorService gen = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "Faultline-Hold-rebuild"); t.setDaemon(true); return t; });
    final ConcurrentLinkedQueue<Job> ready = new ConcurrentLinkedQueue<>();
    final Set<Long> queued = new HashSet<>();
    Job working;
    int ticks;

    record Job(int cx, int cz, int[] pos, BlockData[] data, int[] biome) { }
    static final class Cursor { int i; }
    final Map<Job, Cursor> cursors = new HashMap<>();

    HoldLife(FaultlineDeep pl) {
        this.pl = pl;
        doneKey = new NamespacedKey(pl, "hold");
        for (int i = 0; i < Hold.PORTAL_X.length; i++) {
            shown.add(new ArrayList<>());
            for (int[] c : Hold.openingRel(i)) openings.add(pack(Hold.HX + c[0], Hold.GF + c[1], Hold.HZ + c[2]));
            for (int[] c : Hold.frameRel(i)) frames.add(pack(Hold.HX + c[0], Hold.GF + c[1], Hold.HZ + c[2]));
        }
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40L, 1L);
        // chunks loaded before we were (the world loads with the plugin)
        Bukkit.getScheduler().runTaskLater(pl, () -> { if (pl.world != null) for (Chunk ch : pl.world.getLoadedChunks()) consider(ch, false); }, 20L);
    }

    static long pack(int x, int y, int z) { return ((long) (x + 30000000) << 26) * 1024 + ((long) (z + 30000000) << 10) + (y + 512); }

    boolean on() { return Hold.ready && pl.getConfig().getBoolean("hold.enabled", true); }

    // =========================================================================================== the portals
    void tick() {
        if (!on() || pl.world == null) return;
        ticks++;
        if (ticks % 20 == 0) for (int i = 0; i < Hold.PORTAL_X.length; i++) upkeep(i);
        if (ticks % 2 == 0) travel();
        if (ticks % 5 == 0) ambient();
        apply();
    }

    Location centre(int i) {
        return new Location(pl.world, Hold.HX + Hold.PORTAL_X[i] + 0.5, Hold.GF + 3 + Hold.PORTAL_H / 2.0, Hold.HZ + Hold.PORTAL_Z + 0.5);
    }

    boolean playerNear(Location c, double r) {
        for (Player p : pl.world.getPlayers()) if (p.getLocation().distanceSquared(c) < r * r) return true;
        return false;
    }

    /** The sheet and the lit frame while anyone is within 80; gone when nobody is within 120. */
    void upkeep(int i) {
        Location c = centre(i);
        List<ItemDisplay> l = shown.get(i);
        l.removeIf(d -> !d.isValid());
        boolean loaded = pl.world.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4);
        if (!loaded || !playerNear(c, 120)) { for (ItemDisplay d : l) d.remove(); l.clear(); return; }
        if (!l.isEmpty() || !playerNear(c, 80)) return;
        for (int[] r : Hold.openingRel(i)) {
            Block b = pl.world.getBlockAt(Hold.HX + r[0], Hold.GF + r[1], Hold.HZ + r[2]);
            if (b.getType().isAir()) {
                BlockData light = Material.LIGHT.createBlockData();
                if (light instanceof Levelled lv) lv.setLevel(13);
                b.setBlockData(light, false);
            }
            l.add(display(b.getLocation().add(0.5, 0.5, 0.5), "blue_portal", 1.001f));
        }
        for (int[] r : Hold.frameRel(i)) {
            Block b = pl.world.getBlockAt(Hold.HX + r[0], Hold.GF + r[1], Hold.HZ + r[2]);
            if (b.getType() != Material.CRYING_OBSIDIAN) continue;
            l.add(display(b.getLocation().add(0.5, 0.5, 0.5), "blue_obsidian_lit", 1.004f));
        }
    }

    ItemDisplay display(Location at, String model, float scale) {
        ItemDisplay d = (ItemDisplay) pl.world.spawnEntity(at, EntityType.ITEM_DISPLAY, false);
        d.addScoreboardTag(TAG);
        d.addScoreboardTag("faultline_no_bedrock_fx");
        d.setPersistent(false);
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("faultline", model));
        it.setItemMeta(m);
        d.setItemStack(it);
        try { d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); } catch (RuntimeException ignored) { }
        try { d.setBrightness(new Display.Brightness(15, 15)); } catch (RuntimeException ignored) { }
        d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(scale, scale, scale), new Quaternionf()));
        return d;
    }

    void ambient() {
        for (int i = 0; i < Hold.PORTAL_X.length; i++) {
            Location c = centre(i);
            if (!pl.world.isChunkLoaded(c.getBlockX() >> 4, c.getBlockZ() >> 4) || !playerNear(c, 48)) continue;
            Random r = new Random();
            for (int k = 0; k < 6; k++) {
                Location at = c.clone().add((r.nextDouble() - 0.5) * (Hold.PORTAL_W * 2 + 1), (r.nextDouble() - 0.5) * Hold.PORTAL_H, (r.nextDouble() - 0.5) * 0.6);
                pl.world.spawnParticle(Particle.GLOW, at, 1, 0, 0, 0, 0.02);
                pl.world.spawnParticle(Particle.DUST, at, 1, 0.1, 0.1, 0.1, 0, new Particle.DustOptions(i == 1 ? Color.fromRGB(150, 110, 255) : Color.fromRGB(120, 220, 255), 1.4f));
            }
            pl.world.spawnParticle(Particle.END_ROD, c.clone().add(0, Hold.PORTAL_H / 2.0 + 3, 0), 2, 1.5, 0.4, 0.4, 0.01);
            if (ticks % 80 == 0) pl.world.playSound(c, Sound.BLOCK_BEACON_AMBIENT, SoundCategory.BLOCKS, 1.2f, i == 1 ? 0.6f : 0.85f);
        }
    }

    /** Standing in an opening charges the trip (1.5 s; creative at once). */
    void travel() {
        long now = System.currentTimeMillis();
        for (Player p : pl.world.getPlayers()) {
            Location l = p.getLocation();
            int portal = which(l.getBlockX(), l.getBlockY(), l.getBlockZ());
            if (portal < 0) portal = which(l.getBlockX(), (int) Math.floor(p.getEyeLocation().getY()), l.getBlockZ());
            if (portal < 0 || now - arrived.getOrDefault(p.getUniqueId(), 0L) < 5000) { charge.remove(p.getUniqueId()); continue; }
            int c = charge.merge(p.getUniqueId(), 2, Integer::sum);
            if (c == 2) pl.world.playSound(l, Sound.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, 0.6f, 1.6f);
            pl.world.spawnParticle(Particle.GLOW, l.clone().add(0, 1, 0), 6, 0.3, 0.6, 0.3, 0.05);
            if (c < 30 && p.getGameMode() != GameMode.CREATIVE) continue;
            charge.remove(p.getUniqueId());
            send(p, portal);
        }
    }

    int which(int x, int y, int z) {
        long k = pack(x, y, z);
        if (!openings.contains(k)) return -1;
        return Math.abs(x - (Hold.HX + Hold.PORTAL_X[0])) <= Hold.PORTAL_W ? 0 : 1;
    }

    void send(Player p, int portal) {
        Location to = portal == 0 ? overworld() : nether();
        if (to == null) { p.sendMessage(ChatColor.RED + "That portal leads nowhere right now."); arrived.put(p.getUniqueId(), System.currentTimeMillis()); return; }
        World w = to.getWorld();
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BEACON_POWER_SELECT, SoundCategory.PLAYERS, 1f, 1.4f);
        w.getChunkAtAsync(to).thenAccept(ch -> {
            if (!p.isOnline()) return;
            Location safe = safe(to);
            p.teleportAsync(safe, org.bukkit.event.player.PlayerTeleportEvent.TeleportCause.PLUGIN).thenAccept(ok -> {
                if (!ok) return;
                arrived.put(p.getUniqueId(), System.currentTimeMillis());
                p.getWorld().playSound(safe, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 0.8f);
                p.getWorld().spawnParticle(Particle.GLOW, safe.clone().add(0, 1, 0), 40, 0.5, 1, 0.5, 0.1);
            });
        });
    }

    Location overworld() {
        String s = pl.getConfig().getString("hold.portals.overworld", "");
        Location l = parse(s);
        if (l != null) return l;
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL && !w.equals(pl.world)) return w.getSpawnLocation();
        return null;
    }

    Location nether() {
        String s = pl.getConfig().getString("hold.portals.nether", "");
        Location l = parse(s);
        if (l != null) return l;
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NETHER) return new Location(w, 4906.5, 35, -4896.5, 180, 0); // the Infernal's castle gate
        return null;
    }

    /** "world;x;y;z[;yaw]" */
    static Location parse(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            String[] p = s.split(";");
            World w = Bukkit.getWorld(p[0].trim());
            if (w == null) return null;
            return new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]), p.length > 4 ? Float.parseFloat(p[4]) : 0, 0);
        } catch (RuntimeException e) { return null; }
    }

    /** Two free blocks over something solid: up out of a wall, or down onto the ground (the Overworld's spawn: its surface). */
    static Location safe(Location to) {
        World w = to.getWorld();
        int x = to.getBlockX(), z = to.getBlockZ(), y = to.getBlockY();
        if (w.getEnvironment() == World.Environment.NORMAL) y = w.getHighestBlockYAt(x, z) + 1;
        for (int k = 0; k < 24; k++) {
            int yy = y + k;
            if (yy >= w.getMaxHeight() - 2) break;
            Block f = w.getBlockAt(x, yy, z), h = w.getBlockAt(x, yy + 1, z);
            if (f.isPassable() && h.isPassable() && !f.isLiquid()) return new Location(w, x + 0.5, yy, z + 0.5, to.getYaw(), 0);
        }
        return to;
    }

    // =========================================================================================== protection
    boolean portalBlock(Block b) {
        if (!b.getWorld().equals(pl.world)) return false;
        long k = pack(b.getX(), b.getY(), b.getZ());
        return openings.contains(k) || frames.contains(k);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (!on() || !portalBlock(e.getBlock())) return;
        if (e.getPlayer().getGameMode() == GameMode.CREATIVE && e.getPlayer().hasPermission("faultlinedeep.admin")) return;
        e.setCancelled(true);
        e.getPlayer().sendActionBar(ChatColor.AQUA + "The portal won't break.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (on() && portalBlock(e.getBlockPlaced()) && !(e.getPlayer().getGameMode() == GameMode.CREATIVE && e.getPlayer().hasPermission("faultlinedeep.admin"))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { if (on()) e.blockList().removeIf(this::portalBlock); }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { if (on()) e.blockList().removeIf(this::portalBlock); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonOut(BlockPistonExtendEvent e) { if (on() && e.getBlocks().stream().anyMatch(this::portalBlock)) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onPistonIn(BlockPistonRetractEvent e) { if (on() && e.getBlocks().stream().anyMatch(this::portalBlock)) e.setCancelled(true); }

    /** The castle's and the statue's water never runs (it would pour across the cavern), and the sea never gets in. */
    @EventHandler(ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (!on() || !e.getBlock().getWorld().equals(pl.world)) return;
        Block from = e.getBlock(), to = e.getToBlock();
        if (still(from.getX(), from.getZ()) && Hold.inside(from.getX(), from.getY(), from.getZ())) { e.setCancelled(true); return; }
        if (Hold.inside(to.getX(), to.getY(), to.getZ()) && !Hold.inside(from.getX(), from.getY(), from.getZ())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLevel(FluidLevelChangeEvent e) {
        Block b = e.getBlock();
        if (on() && b.getWorld().equals(pl.world) && still(b.getX(), b.getZ()) && Hold.inside(b.getX(), b.getY(), b.getZ())) e.setCancelled(true);
    }

    /** Over the castle's or the statue's ground. */
    static boolean still(int x, int z) {
        int dx = x - Hold.HX, dz = z - Hold.HZ;
        if (dx >= Hold.CASTLE_X0 - 2 && dx <= Hold.CASTLE_X0 + 247 && dz >= Hold.CASTLE_Z0 - 2 && dz <= Hold.CASTLE_Z0 + 163) return true;
        return Math.abs(dx - Hold.STATUE_X) <= 62 && Math.abs(dz - Hold.STATUE_Z) <= 34;
    }

    @EventHandler
    public void onEntities(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (en.getScoreboardTags().contains(TAG)) en.remove(); // non-persistent leftovers
    }

    void shutdown() {
        for (List<ItemDisplay> l : shown) { for (ItemDisplay d : l) d.remove(); l.clear(); }
        gen.shutdownNow();
    }

    // =========================================================================================== old chunks
    /** Does a chunk hold anything of the hold (the cavern, its rock, the raised sea floor, the tunnel, the heap)? */
    static boolean touches(int cx, int cz) {
        int x0 = cx << 4, z0 = cz << 4;
        for (int ax = 0; ax <= 16; ax += 8) for (int az = 0; az <= 16; az += 8) if (Hold.weight(x0 + ax, z0 + az) > 0 || Hold.s(x0 + ax - Hold.HX, z0 + az - Hold.HZ) < 1.25) return true;
        return z0 + 15 >= Hold.TZ - 8 && z0 <= Hold.TZ + 8 && x0 + 15 >= Hold.HX && x0 <= Hold.MX + 12;
    }

    @EventHandler
    public void onChunk(ChunkLoadEvent e) { if (e.getWorld().equals(pl.world)) consider(e.getChunk(), e.isNewChunk()); }

    void consider(Chunk ch, boolean fresh) {
        if (!on() || !touches(ch.getX(), ch.getZ())) return;
        var pdc = ch.getPersistentDataContainer();
        Integer v = pdc.get(doneKey, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) return;
        if (fresh) { pdc.set(doneKey, PersistentDataType.INTEGER, VERSION); return; } // made by the new generator: it's there already
        if (!pl.getConfig().getBoolean("hold.rebuild-old-chunks", true)) return;
        if (ch.getInhabitedTime() > pl.getConfig().getLong("hold.skip-inhabited-minutes", 240) * 60L * 20L) { pdc.set(doneKey, PersistentDataType.INTEGER, VERSION); return; }
        long k = ((long) ch.getX() << 32) ^ (ch.getZ() & 0xffffffffL);
        if (!queued.add(k)) return;
        ChunkSnapshot snap = ch.getChunkSnapshot(false, false, false);
        World w = ch.getWorld();
        int cx = ch.getX(), cz = ch.getZ();
        gen.submit(() -> {
            try { ready.add(diff(w, snap, cx, cz)); }
            catch (Throwable t) { pl.getLogger().warning("[Hold] couldn't rebuild chunk " + cx + "," + cz + ": " + t); Bukkit.getScheduler().runTask(pl, () -> queued.remove(k)); }
        });
    }

    /** Off the main thread: the chunk as the generator makes it now, against what's there. */
    Job diff(World w, ChunkSnapshot snap, int cx, int cz) {
        int minY = Math.max(w.getMinHeight(), -64), maxY = w.getMaxHeight(), h = maxY - minY;
        BlockData[] arr = new BlockData[16 * 16 * h];
        BlockData air = Material.AIR.createBlockData();
        ChunkData d = (ChunkData) Proxy.newProxyInstance(HoldLife.class.getClassLoader(), new Class[]{ChunkData.class}, (pr, m, a) -> {
            switch (m.getName()) {
                case "getMinHeight": return minY;
                case "getMaxHeight": return maxY;
                case "setBlock": {
                    int x = (int) a[0], y = (int) a[1], z = (int) a[2];
                    if (y < minY || y >= maxY || x < 0 || x > 15 || z < 0 || z > 15) return null;
                    BlockData b = a[3] instanceof Material mm ? mm.createBlockData() : a[3] instanceof BlockData bd ? bd : air;
                    arr[(x * 16 + z) * h + y - minY] = b; return null;
                }
                case "getType": {
                    int x = (int) a[0], y = (int) a[1], z = (int) a[2];
                    if (y < minY || y >= maxY) return Material.AIR;
                    BlockData b = arr[(x * 16 + z) * h + y - minY]; return b == null ? Material.AIR : b.getMaterial();
                }
                case "getBlockData": {
                    int x = (int) a[0], y = (int) a[1], z = (int) a[2];
                    if (y < minY || y >= maxY) return air;
                    BlockData b = arr[(x * 16 + z) * h + y - minY]; return b == null ? air : b;
                }
                case "hashCode": return System.identityHashCode(pr);
                case "equals": return pr == a[0];
                default: return null;
            }
        });
        pl.generator.generateNoise(w, new Random(), cx, cz, d);
        // only the columns the hold changes (the rest of a chunk at its edge keeps whatever players did there)
        List<Integer> pos = new ArrayList<>(); List<BlockData> data = new ArrayList<>();
        List<Integer> bio = new ArrayList<>();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int wx = (cx << 4) + x, wz = (cz << 4) + z;
            boolean col = Hold.weight(wx, wz) > 0 || Hold.s(wx - Hold.HX, wz - Hold.HZ) < 1.2 || Math.abs(wz - Hold.TZ) <= 9 && wx >= Hold.HX && wx <= Hold.MX + 10;
            if (!col) continue;
            for (int y = minY; y < maxY; y++) {
                BlockData want = arr[(x * 16 + z) * h + y - minY];
                if (want == null) want = air;
                BlockData have = snap.getBlockData(x, y, z);
                if (have.equals(want)) continue;
                pos.add((x << 20) | (z << 16) | (y - minY));
                data.add(want);
            }
            if ((x & 3) == 0 && (z & 3) == 0) for (int y = minY; y < Math.min(maxY, 100); y += 4) if (Hold.biome(wx, y, wz)) bio.add((x << 20) | (z << 16) | (y - minY));
        }
        int[] p = new int[pos.size()];
        for (int i = 0; i < p.length; i++) p[i] = pos.get(i);
        int[] b = new int[bio.size()];
        for (int i = 0; i < b.length; i++) b[i] = bio.get(i);
        return new Job(cx, cz, p, data.toArray(new BlockData[0]), b);
    }

    /** On the main thread, a few milliseconds a tick: the changes go in, then the chunk is marked done. */
    void apply() {
        long until = System.nanoTime() + (long) (pl.getConfig().getDouble("hold.rebuild-ms-per-tick", 8) * 1_000_000);
        while (System.nanoTime() < until) {
            if (working == null) { working = ready.poll(); if (working == null) return; cursors.put(working, new Cursor()); }
            Job j = working;
            World w = pl.world;
            if (w == null || !w.isChunkLoaded(j.cx, j.cz)) { queued.remove(((long) j.cx << 32) ^ (j.cz & 0xffffffffL)); cursors.remove(j); working = null; continue; } // again when it loads
            Cursor c = cursors.get(j);
            int minY = Math.max(w.getMinHeight(), -64);
            int n = 0;
            while (c.i < j.pos.length && (n++ & 63) != 63 || c.i < j.pos.length && System.nanoTime() < until) {
                int v = j.pos[c.i];
                Block b = w.getBlockAt((j.cx << 4) + (v >> 20), (v & 0xFFFF) + minY, (j.cz << 4) + ((v >> 16) & 15));
                if (!(b.getState(false) instanceof TileState) || j.data[c.i].getMaterial() == b.getType()) b.setBlockData(j.data[c.i], false);
                c.i++;
            }
            if (c.i < j.pos.length) return;
            for (int v : j.biome) w.setBiome((j.cx << 4) + (v >> 20), (v & 0xFFFF) + minY, (j.cz << 4) + ((v >> 16) & 15), Biome.DEEP_DARK);
            Chunk ch = w.getChunkAt(j.cx, j.cz);
            ch.getPersistentDataContainer().set(doneKey, PersistentDataType.INTEGER, VERSION);
            // anyone standing in what turned solid goes up to air
            for (Player p : w.getPlayers()) {
                Location l = p.getLocation();
                if (l.getBlockX() >> 4 != j.cx || l.getBlockZ() >> 4 != j.cz) continue;
                if (l.getBlock().isPassable() && l.clone().add(0, 1, 0).getBlock().isPassable()) continue;
                int y = l.getBlockY();
                while (y < w.getMaxHeight() - 2 && !(w.getBlockAt(l.getBlockX(), y, l.getBlockZ()).isPassable() && w.getBlockAt(l.getBlockX(), y + 1, l.getBlockZ()).isPassable())) y++;
                p.teleport(new Location(w, l.getX(), y, l.getZ(), l.getYaw(), l.getPitch()));
            }
            queued.remove(((long) j.cx << 32) ^ (j.cz & 0xffffffffL));
            cursors.remove(j);
            working = null;
            pl.getLogger().info("[Hold] rebuilt chunk " + j.cx + "," + j.cz + " (" + j.pos.length + " blocks)");
        }
    }

    // =========================================================================================== /deep hold
    boolean command(org.bukkit.command.CommandSender s, String[] args) {
        String what = args.length > 1 ? args[1].toLowerCase() : "info";
        Player self = s instanceof Player p ? p : null;
        switch (what) {
            case "tp", "castle", "statue", "pit", "overworld", "nether" -> {
                Player who = args.length > 2 ? Bukkit.getPlayerExact(args[2]) : self;
                if (who == null || pl.world == null) { s.sendMessage(ChatColor.RED + "Who? (or the Dark Ocean isn't loaded)"); return true; }
                Location to = switch (what) {
                    case "castle" -> new Location(pl.world, Hold.HX + Hold.PX + 0.5, Hold.GF + 1, Hold.HZ + Hold.CASTLE_Z0 - 4.5, 180, 0);
                    case "statue" -> new Location(pl.world, Hold.HX + Hold.STATUE_X + 0.5, Hold.GF + 1, Hold.HZ + Hold.STATUE_Z + 40.5, 180, 0);
                    case "pit" -> new Location(pl.world, Hold.MX - 0.5, -40, Hold.TZ + 1, 90, 60);
                    case "overworld" -> new Location(pl.world, Hold.HX + Hold.PORTAL_X[0] + 0.5, Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z - 4.5, 0, 0);
                    case "nether" -> new Location(pl.world, Hold.HX + Hold.PORTAL_X[1] + 0.5, Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z - 4.5, 0, 0);
                    default -> base(pl.world);
                };
                who.teleportAsync(to);
                s.sendMessage(ChatColor.GREEN + "Sent " + who.getName() + " to the Sunken Hold (" + what + ").");
            }
            case "build" -> {
                if (pl.world == null) return true;
                int n = 0;
                for (int cx = (Hold.HX - 360) >> 4; cx <= (Hold.MX + 16) >> 4; cx++) for (int cz = (Hold.HZ - 370) >> 4; cz <= (Hold.HZ + 360) >> 4; cz++) {
                    if (!touches(cx, cz)) continue;
                    n++;
                    pl.world.getChunkAtAsync(cx, cz).thenAccept(ch -> consider(ch, false));
                }
                s.sendMessage(ChatColor.GREEN + "Loading " + n + " chunks of the Sunken Hold; old ones are rebuilt a few a second (see the console).");
            }
            default -> {
                s.sendMessage(ChatColor.AQUA + "The Sunken Hold" + ChatColor.GRAY + " (" + (Hold.ready ? "ready" : "NOT LOADED") + "): the plaza at "
                        + (Hold.HX + Hold.PX) + " " + (Hold.GF + 1) + " " + (Hold.HZ + Hold.AVE_Z) + ", the hidden pit in the Trench at " + Hold.MX + " -46 " + Hold.TZ + ".");
                s.sendMessage(ChatColor.GRAY + "Rebuild queue: " + queued.size() + " chunks. /deep hold <tp|castle|statue|pit|overworld|nether> [player] | build");
            }
        }
        return true;
    }

    /** The plaza, facing the castle: where the Outlaw Mirror's "Outlaws' Base" brings people. */
    static Location base(World w) { return new Location(w, Hold.HX + Hold.PX + 0.5, Hold.GF + 1, Hold.HZ + Hold.AVE_Z + 12.5, 0, 0); }
}
