package net.faultlinesmp.world;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;

/**
 * THE MODERN PORTAL (2.0, the owner's build "Modern_Portal" by abfielder): the ONLY way into the prison. One copy stands in the
 * Overworld's Missing Chunks (Broken Lands, the 54 degree wedge), one at the east end of the prison's lake cavern in the Nether,
 * and each leads only to the other. Half of each is whole, the other half is broken the way the Missing Chunks are: rows torn
 * sideways, cubes gone, missing-texture checker, blocks from the debug world, a floating copy of itself hanging above.
 * No other portal reaches the prison's part of the Nether, and no portal can be lit near it (or near either copy).
 * The Nether copy is drawn with the prison (pure, {@link #paintNether}); the Overworld copy is put in the first time each of its
 * chunks loads (most of the Farlands was generated before it existed).
 */
final class ModernPortal implements Listener {
    static final int SX = 46, SY = 56, SZ = 71;          // the schematic's size
    static final int PLANE = 20, MID = 35;               // the portal's plane (schematic x) and its middle (schematic z)
    // the Nether copy, in prison space (InfernalPrison): schematic x 0 at NX, z 0 at NZ, y 0 at NY (its platform, y 5, at PAD_TOP)
    static final int NX = 214, NZ = 90 - MID, PAD_TOP = 40, NY = PAD_TOP - 4;      // its steps stand ON the land (top block at PAD_TOP)
    // the Overworld copy, in world coordinates (the Missing Chunks, atan2(z, x) = 54 degrees, Chebyshev 6000)
    static final int OX = 4337, OZ = 5965, OY = Broken.FLOOR - 4;
    static final int VERSION = 3;
    static final int CLEAR = 128;                         // the Farlands are rebuilt as Missing Chunks this far round the Overworld copy
    static final int ZONE = 450;                          // no other portal reaches the Nether within this far of the prison

    private static volatile Schematic sch;
    private static BlockData[] pal;
    static volatile boolean ready;
    private static BlockData STAIR_E, STAIR_W, AIR, STONE, DIRT, SANDSTONE, ANDESITE, MAGENTA, BLACK, PURPLE_GLASS, PORTAL;
    /** Schematic cells of the portal's own purple blocks (whole and broken halves both keep it working). */
    private static final List<int[]> PORTAL_CELLS = new ArrayList<>();

    static synchronized void load(Logger log) {
        if (ready) return;
        try (InputStream in = ModernPortal.class.getResourceAsStream("/portal/modern_portal.litematic")) {
            if (in == null) throw new java.io.IOException("missing /portal/modern_portal.litematic");
            Schematic s = Schematic.read("modern_portal", in);
            if (s.sx != SX || s.sy != SY || s.sz != SZ) throw new IllegalStateException("unexpected size " + s.sx + "x" + s.sy + "x" + s.sz);
            STAIR_E = bd("minecraft:polished_deepslate_stairs[facing=east,half=bottom,shape=straight]");
            STAIR_W = bd("minecraft:polished_deepslate_stairs[facing=west,half=bottom,shape=straight]");
            AIR = bd("minecraft:air"); STONE = bd("minecraft:stone"); DIRT = bd("minecraft:dirt"); SANDSTONE = bd("minecraft:sandstone");
            ANDESITE = bd("minecraft:andesite"); MAGENTA = bd("minecraft:magenta_concrete"); BLACK = bd("minecraft:black_concrete");
            PURPLE_GLASS = bd("minecraft:purple_stained_glass"); PORTAL = bd("minecraft:nether_portal[axis=z]");
            BlockData[] p = new BlockData[s.paletteNames.length];
            for (int i = 0; i < p.length; i++) {
                String n = s.paletteNames[i], base = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
                // the build's hidden redstone corner (pistons under the lawn) is made inert
                if (base.endsWith("redstone_wire")) n = "minecraft:air";
                else if (base.endsWith("sticky_piston") || base.endsWith(":target") || base.endsWith(":piston")) n = "minecraft:stone";
                p[i] = bd(n);
            }
            sch = s; pal = p;
            PORTAL_CELLS.clear();
            for (int x = 0; x < SX; x++) for (int z = 0; z < SZ; z++) for (int y = 0; y < SY; y++) {
                int i = s.find(x, y, z);
                if (i >= 0 && p[i].getMaterial() == Material.NETHER_PORTAL) PORTAL_CELLS.add(new int[]{x, y, z});
            }
            ready = true;
            log.info("[ModernPortal] loaded: " + PORTAL_CELLS.size() + " portal blocks; Overworld copy at " + (OX + PLANE) + " " + (OY + 10) + " " + (OZ + MID)
                    + ", Nether copy at the prison (" + netherX(PLANE) + " " + (NY + 10) + " " + netherZ(MID) + ")");
        } catch (Throwable t) { log.warning("[ModernPortal] couldn't load the build: " + t); }
    }

    // ------------------------------------------------------------------ the look (pure: the same on every server, both copies)

    private static BlockData raw(int sx, int sy, int sz) { int i = sch.find(sx, sy, sz); return i < 0 ? null : pal[i]; }
    private static long h(int a, int b, int c, int salt) { return WorldGen.hash3(0x60D7A1L, a, b, c, salt); }
    /** The broken half: everything south of a wavy line through the portal's middle. */
    static boolean broken(int sx, int sy, int sz) { return sz > MID + 2 + 3 * Math.sin(sy / 4.0) + 2 * Math.sin(sx / 3.0 + 1); }
    /** The portal's own plane is never broken: it has to work. */
    private static boolean spine(int sx) { return sx == PLANE; }
    /** The A-frame round it (its faces break, but never slide: the frame stays in one piece). */
    private static boolean frame(int sx) { return Math.abs(sx - PLANE) <= 2; }

    /** Only the portal itself: the build's ground, water, kelp, end stone, chorus, torches and lights are left out (the land under it is the world's own). */
    private static boolean keep(int sy, Material m) {
        if (sy < 5) return false;
        String n = m.name();
        return !(m == Material.WATER || n.startsWith("KELP") || m == Material.END_STONE || n.startsWith("CHORUS") || m == Material.DIRT || m == Material.GRASS_BLOCK
                || m == Material.SAND || m == Material.GRAVEL || m == Material.STONE || n.endsWith("TORCH") || m == Material.BIRCH_PLANKS || m == Material.GLOWSTONE && sy < 9
                || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS);
    }
    /** THE STAIRS: a flight up each side of the stepped base, in line with the path, to the portal's sill (the base climbs a block
     *  every two: the half-step on each level's edge is a stair). */
    private static BlockData steps(int sx, int sy, int sz) {
        if (Math.abs(sz - MID) > 2 || sy < 6 || sy > 9) return null;
        if (sx == 2 * (sy - 5) + 9) return STAIR_E;                // west side, climbing east
        if (sx == 2 * PLANE - (2 * (sy - 5) + 9)) return STAIR_W;  // east side, climbing west
        return null;
    }
    /** What stands at a schematic cell (null = nothing). {@code glitch}: the Overworld's copy, its south half broken (texture only: nothing moves or floats). */
    static BlockData cell(int sx, int sy, int sz, boolean glitch) {
        if (sx < 0 || sz < 0 || sx >= SX || sz >= SZ || sy < 0 || sy >= SY) return null;
        BlockData st = steps(sx, sy, sz);
        if (st != null) return st;
        BlockData d = raw(sx, sy, sz);
        if (d == null || d.getMaterial().isAir() || !keep(sy, d.getMaterial())) return null;
        if (!glitch || !broken(sx, sy, sz) || spine(sx)) return d;
        Material m = d.getMaterial();
        if (m == Material.NETHER_PORTAL || m == Material.OBSIDIAN || !m.isSolid()) return d;
        long c = frame(sx) ? h(sx >> 1, sy >> 1, sz >> 1, 5) : h(sx >> 2, sy >> 2, sz >> 2, 2);
        boolean a = ((sx + sy + sz) & 1) == 0;
        if (((c >>> 4) & (frame(sx) ? 1 : 3)) == 0) return a ? MAGENTA : BLACK;                       // missing texture
        if (!frame(sx) && ((c >>> 8) & 15) == 1 && Broken.DEBUG_BLOCKS.length > 0)
            return Broken.DEBUG_BLOCKS[(int) Math.floorMod(h(sx, sy, sz, 3), Broken.DEBUG_BLOCKS.length)];     // the wrong block
        return d;
    }

    /** Where to stand at a schematic column (the schematic y of the feet), for arrivals. */
    static int stand(int sx, int sz) {
        for (int y = 30; y >= 6; y--) {
            BlockData u = cell(sx, y - 1, sz, false), a = cell(sx, y, sz, false), b = cell(sx, y + 1, sz, false);
            if (u != null && u.getMaterial().isSolid() && u.getMaterial() != Material.NETHER_PORTAL && (a == null || a.getMaterial().isAir()) && (b == null || b.getMaterial().isAir())) return y;
        }
        return 5;                                            // (beside the steps: on the ground)
    }

    // ------------------------------------------------------------------ the Nether copy (drawn with the prison)

    static int netherX(int sx) { return Infernal.CX + InfernalPrison.PXS + NX + sx; }
    static int netherZ(int sz) { return Infernal.CZ + NZ + sz; }

    /** Called from InfernalPrison.paint with f.sx = the prison's shift (prison space). */
    static void paintNether(Infernal.Buf f) {
        if (!ready || !f.touches(NX, NZ, NX + SX - 1, NZ + SZ - 1)) return;
        int bx0 = f.bx - f.sx;
        for (int x = Math.max(NX, bx0); x <= Math.min(NX + SX - 1, bx0 + 15); x++) for (int z = Math.max(NZ, f.bz); z <= Math.min(NZ + SZ - 1, f.bz + 15); z++) {
            int sx = x - NX, sz = z - NZ;
            for (int sy = 5; sy < SY; sy++) {                    // the original build (no glitch in the Nether), on the cavern's own land
                BlockData d = cell(sx, sy, sz, false);
                if (d != null) f.set(x, NY + sy, z, d);
            }
        }
    }

    // ------------------------------------------------------------------ the live side

    private final FaultlineWorld plugin;
    private final NamespacedKey placed;
    private final Map<UUID, Long> lastTrip = new HashMap<>();

    ModernPortal(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.placed = new NamespacedKey(plugin, "modern_portal");
        load(plugin.getLogger());
        Bukkit.getScheduler().runTaskLater(plugin, () -> { World w = over(); if (w != null) for (Chunk c : w.getLoadedChunks()) consider(c); }, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::upkeep, 100L, 40L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::work, 40L, 1L);
    }

    World over() { for (World w : Bukkit.getWorlds()) if (w.getGenerator() instanceof WorldGen) return w; return null; }
    World nether() { return plugin.infernal != null ? plugin.infernal.world() : null; }

    /** Is (world x, y, z) inside one of the two copies? 0 = no, 1 = the Overworld's, 2 = the Nether's. */
    int site(World w, int x, int y, int z, int m) {
        if (w == null) return 0;
        if (w.equals(over()) && x >= OX - m && x < OX + SX + m && z >= OZ - m && z < OZ + SZ + m && y >= OY - m && y < OY + SY + m) return 1;
        if (w.equals(nether()) && x >= netherX(0) - m && x < netherX(SX) + m && z >= netherZ(0) - m && z < netherZ(SZ) + m && y >= NY - m && y < NY + SY + m) return 2;
        return 0;
    }
    int site(Location l, int m) { return l == null ? 0 : site(l.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), m); }

    /** In the Nether, near the prison (no portal but ours leads here, none can be lit here). */
    boolean prisonZone(Location l) {
        if (l == null || l.getWorld() == null || !l.getWorld().equals(nether())) return false;
        int x = l.getBlockX() - Infernal.CX - InfernalPrison.PXS, z = l.getBlockZ() - Infernal.CZ;
        return x >= InfernalPrison.X0 - ZONE && x <= InfernalPrison.CE + ZONE && z >= InfernalPrison.Z0 - ZONE && z <= InfernalPrison.Z1 + ZONE;
    }

    Location arrival(boolean toNether) {
        if (toNether) {
            World w = nether(); if (w == null) return null;
            int sx = PLANE - 5, sz = MID - 6;
            return new Location(w, netherX(sx) + 0.5, NY + stand(sx, sz), netherZ(sz) + 0.5, 90f, 0f);       // facing west, toward the prison
        }
        World w = over(); if (w == null) return null;
        int sx = PLANE + 5, sz = MID - 6;
        int y = stand(sx, sz);
        return new Location(w, OX + sx + 0.5, y <= 5 ? w.getHighestBlockYAt(OX + sx, OZ + sz) + 1 : OY + y, OZ + sz + 0.5, -90f, 0f);
    }

    // ---- putting the Overworld copy in: its land is rebuilt first (the Farlands out there were generated before the Broken Lands
    //      existed: snowy walls stood round it), then the portal goes on it

    static final int CXM = OX + SX / 2, CZM = OZ + SZ / 2;
    private final java.util.ArrayDeque<Long> todo = new java.util.ArrayDeque<>();
    private final java.util.Set<Long> queued = new java.util.HashSet<>();

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunk(ChunkLoadEvent e) { if (e.getWorld().equals(over())) consider(e.getChunk()); }

    private void consider(Chunk ch) {
        if (!ready) return;
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        double dx = Math.max(0, Math.max(bx - CXM, CXM - bx - 15)), dz = Math.max(0, Math.max(bz - CZM, CZM - bz - 15));
        if (Math.hypot(dx, dz) > CLEAR) return;
        Integer v = ch.getPersistentDataContainer().get(placed, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) return;
        long k = ((long) ch.getX() << 32) ^ (ch.getZ() & 0xffffffffL);
        if (queued.add(k)) todo.add(k);
    }

    // ---- the plaza round the Overworld copy: grass, paths out from both flights of stairs with lantern posts, four obelisks in the
    //      portal's colours, crying obsidian and amethyst in the grass; on its BROKEN (south) side the ground breaks like the
    //      portal: missing-texture squares, debug blocks, chunk borders drawn in glass, whole chunks gone to the bedrock, and its two
    //      obelisks in checker, their tops slipped a block sideways. Nothing floats.

    static final int PLAZA = 56;
    private static final int[][] OBELISKS = {{-26, -22}, {26, -22}, {-26, 24}, {26, 24}};       // from the middle (x, z); the last two are on the broken side
    private BlockData bdc(String s) { return bd(s); }
    private void put(World w, int x, int y, int z, BlockData d) { Block b = w.getBlockAt(x, y, z); if (!b.getBlockData().matches(d)) b.setBlockData(d, false); }

    private void surround(World w, int x, int z) {
        double cx = OX + SX / 2.0, cz = OZ + SZ / 2.0, dx = x - cx, dz = z - cz, r = Math.hypot(dx, dz);
        if (r > PLAZA) return;
        int g = Broken.FLOOR, pz = OZ + MID;
        boolean inBox = x >= OX && x < OX + SX && z >= OZ && z < OZ + SZ;
        boolean south = z > pz + 2 + 3 * Math.sin(x / 9.0);
        long h = WorldGen.hash(0x5EEDL, x, z, 21);
        boolean path = Math.abs(z - pz) <= 2 && !inBox, edge = Math.abs(z - pz) == 2;
        // a missing chunk: gone to the bedrock, its sides showing the layers (never by the portal or under a path)
        int ccx = Math.floorDiv(x, 16), ccz = Math.floorDiv(z, 16);
        double cd = Math.hypot((ccx << 4) + 8 - cx, (ccz << 4) + 8 - cz);
        boolean nearObelisk = false;
        for (int[] o : OBELISKS) { int ox = (int) Math.round(cx) + o[0], oz = (int) Math.round(cz) + o[1]; if (ox >= (ccx << 4) - 4 && ox <= (ccx << 4) + 19 && oz >= (ccz << 4) - 4 && oz <= (ccz << 4) + 19) nearObelisk = true; }
        if (south && cd > 34 && !nearObelisk && (WorldGen.hash(0x6013L, ccx, ccz, 22) & 3) == 0 && Math.abs(z - pz) > 6 && Math.abs((ccz << 4) + 8 - pz) > 14) {
            for (int y = g; y > g - 12; y--) put(w, x, y, z, AIR);
            put(w, x, g - 12, z, bdc("minecraft:bedrock"));
            return;
        }
        if (inBox) { put(w, x, g, z, bdc("minecraft:grass_block")); put(w, x, g - 1, z, bdc("minecraft:dirt")); }      // under the portal's base
        if (!inBox) {
            BlockData top = bdc("minecraft:grass_block");
            if (path) top = bdc(edge ? "minecraft:quartz_block" : (Math.floorMod(x, 4) == 0 ? "minecraft:magma_block" : "minecraft:polished_deepslate"));
            else if (south) {
                long c = WorldGen.hash(0x7E5L, Math.floorDiv(x, 4), Math.floorDiv(z, 4), 23);
                if ((c & 7) == 0) top = bdc(((x + z) & 1) == 0 ? "minecraft:magenta_concrete" : "minecraft:black_concrete");        // missing texture
                else if ((c & 31) == 1 && Broken.DEBUG_BLOCKS.length > 0) top = Broken.DEBUG_BLOCKS[(int) Math.floorMod(h, Broken.DEBUG_BLOCKS.length)];
                else if ((Math.floorMod(x, 16) == 0 || Math.floorMod(z, 16) == 0) && (h & 1) == 0) top = bdc("minecraft:light_blue_stained_glass");      // F3 + G
            } else if ((h & 255) == 3) top = bdc("minecraft:crying_obsidian");
            put(w, x, g, z, top);
            put(w, x, g - 1, z, bdc("minecraft:dirt")); put(w, x, g - 2, z, bdc("minecraft:dirt"));
            for (int y = g + 1; y <= g + 3; y++) put(w, x, y, z, AIR);
            if (!path && top.getMaterial() == Material.GRASS_BLOCK) {
                if ((h & 15) == 4) put(w, x, g + 1, z, bdc("minecraft:short_grass"));
                else if ((h & 511) == 5) put(w, x, g + 1, z, bdc("minecraft:amethyst_cluster[facing=up]"));
            } else if (top.getMaterial() == Material.CRYING_OBSIDIAN && (h & 256) != 0) put(w, x, g + 1, z, bdc("minecraft:amethyst_cluster[facing=up]"));
            // lantern posts down both sides of the paths
            if (Math.abs(z - pz) == 3 && Math.floorMod(x - OX, 6) == 0) {
                put(w, x, g, z, bdc("minecraft:polished_deepslate"));
                put(w, x, g + 1, z, bdc("minecraft:polished_deepslate_wall[up=true]")); put(w, x, g + 2, z, bdc("minecraft:polished_deepslate_wall[up=true]"));
                put(w, x, g + 3, z, bdc(south ? "minecraft:soul_lantern" : "minecraft:lantern"));
            }
        }
        // the obelisks: a 3x3 quartz shaft with magma inlay, a 1x1 tip and an end rod; the broken side's in checker, their tips slipped
        for (int i = 0; i < OBELISKS.length; i++) {
            int ox = (int) Math.round(cx) + OBELISKS[i][0], oz = (int) Math.round(cz) + OBELISKS[i][1];
            boolean broke = i >= 2;
            int sx = broke ? (i == 2 ? 1 : -1) : 0;                        // the tip's slip
            int ax = x - ox, az = z - oz;
            if (Math.abs(ax) <= 2 && Math.abs(az) <= 2) {
                boolean base = Math.abs(ax) <= 2 && Math.abs(az) <= 2;
                if (base) { put(w, x, g + 1, z, bdc("minecraft:polished_deepslate")); }
                if (Math.abs(ax) <= 1 && Math.abs(az) <= 1)
                    for (int y = g + 2; y <= g + 12; y++) {
                        boolean inlay = (ax == 0 || az == 0) && !(ax == 0 && az == 0) && y % 3 == 0;
                        String m = inlay ? "minecraft:magma_block" : (y == g + 2 || y == g + 12) ? "minecraft:polished_deepslate" : "minecraft:quartz_block";
                        if (broke && y > g + 6 && ((x + y + z) & 1) == 0 && (WorldGen.hash(0xB0CL, x, y, z) & 1) == 0) m = ((x + y + z) & 2) == 0 ? "minecraft:magenta_concrete" : "minecraft:black_concrete";
                        put(w, x, y, z, bdc(m));
                    }
            }
            if (ax == sx && az == 0) {                                     // the tip (above the middle, or a block over on the broken side)
                for (int y = g + 13; y <= g + 16; y++) put(w, x, y, z, bdc(broke && y == g + 15 ? "minecraft:magenta_concrete" : "minecraft:quartz_block"));
                put(w, x, g + 17, z, bdc("minecraft:end_rod[facing=up]"));
            }
        }
    }

    /** A few chunks a tick (25 ms). */
    private void work() {
        World w = over();
        if (w == null || todo.isEmpty()) return;
        long t0 = System.nanoTime();
        while (!todo.isEmpty() && System.nanoTime() - t0 < 25_000_000L) {
            long k = todo.poll(); queued.remove(k);
            int cx = (int) (k >> 32), cz = (int) k;
            if (!w.isChunkLoaded(cx, cz)) continue;                 // it comes back when it loads
            try { build(w, w.getChunkAt(cx, cz)); } catch (Throwable t) { plugin.getLogger().warning("[ModernPortal] chunk " + cx + "," + cz + ": " + t); }
        }
    }

    private void build(World w, Chunk ch) {
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        Terrain t = plugin.gen.terrain(w);
        Map<Long, Boolean> far = new HashMap<>();
        Redraw.Keep keep = (x, y, z) -> Math.hypot(x - CXM, z - CZM) <= CLEAR
                && far.computeIfAbsent(((long) x << 32) | (z & 0xFFFFFFFFL), kk -> t.column(x, z).farlands >= 0.5);
        Redraw.chunk(w, ch.getX(), ch.getZ(), keep, b -> { if (plugin.life != null) try { plugin.life.fillOne(t, b.getState(false)); } catch (Throwable ignored) { } });
        if (plugin.life != null) plugin.life.fixFarlandsBiome(ch, true);
        for (int x = bx; x < bx + 16; x++) for (int z = bz; z < bz + 16; z++) surround(w, x, z);
        if (!(bx + 15 < OX || bx > OX + SX - 1 || bz + 15 < OZ || bz > OZ + SZ - 1))
            for (int x = Math.max(OX, bx); x <= Math.min(OX + SX - 1, bx + 15); x++) for (int z = Math.max(OZ, bz); z <= Math.min(OZ + SZ - 1, bz + 15); z++)
                for (int sy = 5; sy < SY; sy++) {
                    BlockData d = cell(x - OX, sy, z - OZ, true);
                    if (d == null) continue;
                    Block b = w.getBlockAt(x, OY + sy, z);
                    if (!b.getBlockData().matches(d)) b.setBlockData(d, false);
                }
        ch.getPersistentDataContainer().set(placed, PersistentDataType.INTEGER, VERSION);
        for (Player p : w.getPlayers()) {                              // nobody left inside the rebuilt ground
            Location l = p.getLocation();
            if (l.getBlockX() >> 4 != ch.getX() || l.getBlockZ() >> 4 != ch.getZ() || l.getBlock().isPassable() && l.getBlock().getRelative(0, 1, 0).isPassable()) continue;
            p.teleport(new Location(w, l.getX(), w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) + 1, l.getZ(), l.getYaw(), l.getPitch()));
        }
    }

    // ---- the only way in, the only way out

    @EventHandler(priority = EventPriority.LOW)
    public void onPortal(PlayerPortalEvent e) {
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) return;
        Player p = e.getPlayer();
        int s = site(p.getLocation(), 1);
        if (s != 0) {                                     // (the event only fires from portal blocks: ours, here)
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            if (now - lastTrip.getOrDefault(p.getUniqueId(), 0L) < 3000) return;
            lastTrip.put(p.getUniqueId(), now);
            Location to = arrival(s == 1);
            if (to == null) { p.sendMessage(ChatColor.RED + "The portal flickers. Nothing is on the other side right now."); return; }
            p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.1);
            p.teleportAsync(to, PlayerTeleportEvent.TeleportCause.NETHER_PORTAL).thenAccept(ok -> {
                if (!ok) return;
                p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.35f, s == 1 ? 0.7f : 1.3f);
                if (s == 1) p.sendTitle(ChatColor.DARK_RED + "The Prison", ChatColor.GRAY + "the only way in, the only way out", 10, 50, 20);
            });
            return;
        }
        // every other portal: never to the prison
        if (prisonZone(e.getTo()) || prisonZone(e.getFrom())) {
            e.setCancelled(true);
            p.sendMessage(ChatColor.RED + "This portal can't reach there. Only the Modern Portal leads to the prison.");
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onEntityPortal(EntityPortalEvent e) {
        if (site(e.getFrom(), 1) != 0 || prisonZone(e.getTo()) || prisonZone(e.getFrom())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortalMade(PortalCreateEvent e) {
        for (org.bukkit.block.BlockState b : e.getBlocks()) if (prisonZone(b.getLocation()) || site(b.getLocation(), 24) != 0) {
            e.setCancelled(true);
            if (e.getEntity() instanceof Player p) p.sendMessage(ChatColor.RED + "No portal can be opened here.");
            return;
        }
    }

    // ---- it never falls apart

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent e) { Block b = e.getBlock(); if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 0) != 0) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { Block b = e.getBlock(), t = e.getToBlock(); if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 0) != 0 || site(t.getWorld(), t.getX(), t.getY(), t.getZ(), 0) != 0) e.setCancelled(true); }

    /** The Overworld copy can't be broken (the Nether's is the prison's: protected there). Creative players may. */
    private boolean guarded(Player p, Block b) { return p.getGameMode() != GameMode.CREATIVE && site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) == 1; }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (guarded(e.getPlayer(), e.getBlock())) { e.setCancelled(true); e.getPlayer().sendMessage(ChatColor.RED + "The Modern Portal can't be broken."); } }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(b -> site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(b -> site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0) { e.setCancelled(true); return; } }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonBack(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0) { e.setCancelled(true); return; } }

    /** Every 2 s with someone near: any of the portal's own blocks that went missing are put back (only into air). */
    private void upkeep() {
        if (!ready) return;
        lastTrip.values().removeIf(t -> System.currentTimeMillis() - t > 60_000);
        mend(over(), OX, OY, OZ);
        World n = nether();
        if (n != null) mend(n, netherX(0), NY, netherZ(0));
    }
    private void mend(World w, int x0, int y0, int z0) {
        if (w == null || !w.isChunkLoaded((x0 + PLANE) >> 4, (z0 + MID) >> 4)) return;
        Location mid = new Location(w, x0 + PLANE, y0 + 15, z0 + MID);
        boolean near = false;
        for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(mid) < 80 * 80) { near = true; break; }
        if (!near) return;
        for (int[] c : PORTAL_CELLS) {
            if (!w.isChunkLoaded((x0 + c[0]) >> 4, (z0 + c[2]) >> 4)) continue;
            Block b = w.getBlockAt(x0 + c[0], y0 + c[1], z0 + c[2]);
            if (b.getType() != Material.NETHER_PORTAL && b.getType().isAir()) b.setBlockData(PORTAL, false);
        }
    }

    // ---- /fworld portal

    boolean command(CommandSender s, String[] a) {
        if (!s.hasPermission("faultlineworld.admin") && !(s instanceof org.bukkit.command.ConsoleCommandSender)) { s.sendMessage(ChatColor.RED + "Admins only."); return true; }
        String what = a.length > 1 ? a[1].toLowerCase(java.util.Locale.ROOT) : "";
        if (what.equals("over") || what.equals("overworld") || what.equals("nether")) {
            if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
            Location to = arrival(what.equals("nether"));
            if (to == null) { s.sendMessage(ChatColor.RED + "That world isn't loaded."); return true; }
            p.teleportAsync(to);
            s.sendMessage(ChatColor.GOLD + "[ModernPortal] " + to.getWorld().getName() + " " + to.getBlockX() + " " + to.getBlockY() + " " + to.getBlockZ());
            return true;
        }
        s.sendMessage(ChatColor.GOLD + "[ModernPortal] " + (ready ? "loaded" : "NOT loaded (see the console)") + ". Overworld copy: " + (OX + PLANE) + " " + (OY + 10) + " " + (OZ + MID)
                + " (Missing Chunks). Nether copy: " + netherX(PLANE) + " " + (NY + 10) + " " + netherZ(MID) + " (the prison's east end). /fworld portal <over|nether>");
        return true;
    }
}
