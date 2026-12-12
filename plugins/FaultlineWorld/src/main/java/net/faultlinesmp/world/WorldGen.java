package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.bukkit.util.noise.SimplexNoiseGenerator;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Faultline overworld (main world). Draws the land, the Great Sea, the abyss and the holes, the custom biomes'
 * own ground, trees and buildings, the faction sites, pyramids and dungeons; vanilla then does the surface (grass,
 * dirt, sand, deepslate, bedrock), vanilla caves, ores and decorations, structures (villages, mansions...) and mobs.
 * Everything here is a pure function of (seed, x, y, z): any chunk can be generated on its own, in any order.
 */
public final class WorldGen extends org.terraform.coregen.bukkit.TerraformGenerator {

    static final int SEA = Layout.SEA;
    private final Map<Long, Terrain> terrains = new ConcurrentHashMap<>();
    private final Map<Long, Caves> caves = new ConcurrentHashMap<>();

    Terrain terrain(WorldInfo info) { return terrains.computeIfAbsent(info.getSeed(), Terrain::new); }
    Caves caves(WorldInfo info) { return caves.computeIfAbsent(info.getSeed(), Caves::new); }

    // ------------------------------------------------------------------ noise caves

    /** 3D noise caves (cheese caverns + spaghetti tunnels), sampled on a 4 x 8 x 4 grid and interpolated. */
    static final class Caves {
        final SimplexNoiseGenerator cheese, spag1, spag2, roof;
        Caves(long seed) {
            Random r = new Random(seed ^ 0x77CA4E5L);
            cheese = new SimplexNoiseGenerator(r.nextLong());
            spag1 = new SimplexNoiseGenerator(r.nextLong());
            spag2 = new SimplexNoiseGenerator(r.nextLong());
            roof = new SimplexNoiseGenerator(r.nextLong());
        }

        /** > 0 = air. bias raises it (bigger caves: Fibers, the Mire). */
        double density(double x, double y, double z, double bias) {
            double c = cheese.noise(x / 70.0, y / 34.0, z / 70.0) - 0.58 + bias;
            double s = 0.075 - Math.abs(spag1.noise(x / 52.0, y / 26.0, z / 52.0)) - Math.abs(spag2.noise(x / 52.0 + 31, y / 26.0, z / 52.0));
            return Math.max(c, s * 1.6);
        }
    }

    // ------------------------------------------------------------------ main

    /**
     * 2.0 world rework: does WE own this column (the Farlands ring and the Broken Lands / Outer Rim past it)? Everything
     * else (the islands and the Great Sea round them) is TerraformGenerator's, steered by TerraSteer.
     */
    static boolean ours(Terrain.Col c) { return c.farlands > 0.0; }

    @Override
    public void generateNoise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        Blocks.init();
        Terrain t = terrain(info);
        int bx = chunkX << 4, bz = chunkZ << 4;
        int minY = data.getMinHeight(), maxY = data.getMaxHeight();
        Terrain.Col[] cols = cols(t, chunkX, chunkZ);
        boolean any = false, all = true;
        for (Terrain.Col c : cols) { boolean o = ours(c); any |= o; all &= o; }
        if (!all) {
            boolean done = false;
            if (FAST && !fastFailed) {
                try { FastTerra.noise(info, random, chunkX, chunkZ, data); done = true; }
                catch (Throwable e) { fastFailed = true; java.util.logging.Logger.getLogger("FaultlineWorld").warning("[World] the fast terrain step failed, using TerraformGenerator's own from now on: " + e); }
            }
            if (!done) try { super.generateNoise(info, random, chunkX, chunkZ, data); }
            catch (Throwable e) { terraformFailed(e); all = true; any = true; }
        }
        if (!any) return;
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            Terrain.Col c = cols[lx * 16 + lz];
            if (!all && !ours(c)) continue;
            int x = bx + lx, z = bz + lz;
            int top = Math.min(c.surface, maxY - 1);
            // Terraform's ocean is under these columns: clear it, then our rock and water
            data.setRegion(lx, minY, lz, lx + 1, maxY, lz + 1, Blocks.AIR);
            data.setRegion(lx, minY, lz, lx + 1, top + 1, lz + 1, Blocks.STONE);
            // AUDIT: Terraform's sea is water up to y SEA itself; ours stopped one lower (a step of water against air on every seam)
            if ((c.sea || c.river) && !c.dry && top + 1 <= SEA) data.setRegion(lx, top + 1, lz, lx + 1, SEA + 1, lz + 1, Blocks.WATER);
            // what vanilla's surface pass used to do here (Terraform turns it off): deepslate, bedrock, a skin of ground
            data.setRegion(lx, minY, lz, lx + 1, Math.min(top + 1, 0), lz + 1, Blocks.DEEPSLATE);
            long h = hash(t.seed, x, z, 0xBED);
            for (int y = minY; y < minY + 5; y++) if (y == minY || (h >>> (y - minY) & 1) == 0) data.setBlock(lx, y, lz, Blocks.BEDROCK);
            boolean wet = (c.sea || c.river) && !c.dry && top < SEA;
            if (top > minY + 8) {
                BlockData skin = wet ? Blocks.GRAVEL : Blocks.GRASS, under = wet ? Blocks.GRAVEL : Blocks.DIRT;
                data.setBlock(lx, top, lz, skin);
                for (int y = top - 1; y >= top - 3; y--) data.setBlock(lx, y, lz, under);
            }
            // ores (Terraform's ore pass skips the Farlands)
            for (int k = 0; k < 6; k++) {
                long o = hash(t.seed ^ k, x, z, 0x0E5);
                if ((o & 63) != 0) continue;
                int y = minY + 6 + (int) ((o >>> 6) % Math.max(1, top - minY - 10));
                BlockData ore = y < 0 ? ((o >>> 20) % 9 == 0 ? Blocks.DIAMOND : (o >>> 20) % 3 == 0 ? Blocks.DEEP_REDSTONE : Blocks.DEEP_IRON)
                        : (o >>> 20) % 4 == 0 ? Blocks.COAL : (o >>> 20) % 4 == 1 ? Blocks.IRON : (o >>> 20) % 4 == 2 ? Blocks.COPPER : (o >>> 20) % 11 == 3 ? Blocks.GOLD : Blocks.COAL;
                data.setBlock(lx, y, lz, ore);
            }
        }
    }

    /**
     * Terraform's populators skip the chunks round the builds and shrines (so its trees don't grow through them), which left
     * that ground bare. Here: grass, flowers, ferns and now and then a small tree, only on open grass away from the builds.
     */
    static void greenery(Terrain t, Canvas cv) {
        BlockData shortGrass = Blocks.bd("minecraft:short_grass"), fern = Blocks.bd("minecraft:fern"), log = Blocks.bd("minecraft:oak_log"),
                leaves = Blocks.bd("minecraft:oak_leaves[persistent=true]");
        String[] flowers = {"minecraft:dandelion", "minecraft:poppy", "minecraft:oxeye_daisy", "minecraft:cornflower", "minecraft:azure_bluet", "minecraft:allium"};
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (Sites.near(x, z, 3) && Sites.onBuild(t, x >> 4, z >> 4, 0) && onBuildColumn(t, x, z)) continue;
            if (Shrines.near(x, z, 2)) continue;
            int y = cv.top(x, z);
            if (cv.type(x, y, z) != Material.GRASS_BLOCK || !cv.air(x, y + 1, z)) continue;
            long h = hash(t.seed, x, z, 0x6E1);
            int r = (int) (h & 1023);
            if (r < 330) cv.set(x, y + 1, z, shortGrass);
            else if (r < 370) cv.set(x, y + 1, z, fern);
            else if (r < 405) cv.set(x, y + 1, z, Blocks.bd(flowers[(int) ((h >>> 10) % flowers.length)]));
            else if (r < 409 && x - cv.bx > 2 && x - cv.bx < 13 && z - cv.bz > 2 && z - cv.bz < 13) {      // a small oak, inside the chunk
                int ht = 4 + (int) ((h >>> 14) % 3);
                for (int k = 1; k <= ht; k++) cv.set(x, y + k, z, log);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = ht - 2; dy <= ht + 1; dy++) {
                    int rr = dy > ht - 1 ? 1 : 2;
                    if (Math.abs(dx) > rr || Math.abs(dz) > rr || (Math.abs(dx) == 2 && Math.abs(dz) == 2)) continue;
                    cv.air(x + dx, y + dy, z + dz, leaves);
                }
            }
        }
    }

    /** True on a build's own column or right next to it (nothing grows there). */
    static boolean onBuildColumn(Terrain t, int x, int z) {
        for (Layout.Site s : Sites.placed(t)) {
            Schematic sc = Sites.LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2;
            int ix = x - ox + Sites.LEVEL, iz = z - oz + Sites.LEVEL, D = sc.sz + 2 * Sites.LEVEL;
            if (ix < 0 || iz < 0 || ix >= sc.sx + 2 * Sites.LEVEL || iz >= D) continue;
            int lx = x - ox, lz = z - oz;
            if (lx >= 0 && lz >= 0 && lx < sc.sx && lz < sc.sz && sc.colMin[lx * sc.sz + lz] >= 0) return true;
            if (Sites.groundDist(sc)[ix * D + iz] <= 2) return true;
        }
        return false;
    }

    /** LAG FIX: FastTerra instead of Terraform's own generateNoise (-Dfaultline.fastterra=false = Terraform's). */
    static final boolean FAST = !"false".equals(System.getProperty("faultline.fastterra"));
    private static volatile boolean fastFailed;
    private static volatile boolean failedOnce;
    static void terraformFailed(Throwable e) {
        if (failedOnce) return;
        failedOnce = true;
        java.util.logging.Logger.getLogger("FaultlineWorld").severe("[World] TerraformGenerator failed to make a chunk (the islands use our fallback rock): " + e);
    }

    /** A chunk's columns, kept between generateNoise and generateSurface (the terrain maths is the costly part). */
    private final Map<Long, Terrain.Col[]> colCache = new ConcurrentHashMap<>();

    private Terrain.Col[] cols(Terrain t, int chunkX, int chunkZ) {
        long key = ((long) chunkX << 32) ^ (chunkZ & 0xffffffffL) ^ (t.seed * 31);
        if (colCache.size() > 4096) colCache.clear();     // chunks that never reached the surface step
        return colCache.computeIfAbsent(key, k -> {
            Terrain.Col[] cols = new Terrain.Col[256];
            int bx = chunkX << 4, bz = chunkZ << 4;
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) cols[lx * 16 + lz] = t.column(bx + lx, bz + lz);
            return cols;
        });
    }

    /**
     * AUDIT: everything but the bare rock and water happens HERE, after vanilla has laid its surface (grass, dirt, sand,
     * deepslate, bedrock) on our rock. Before, the caves, the faction builds and the custom ground were all there when
     * vanilla's surface pass ran, and that pass turns any plain stone with air above it into grass with dirt under it: grassy
     * cave floors all through the islands, grass and dirt on every stone wall and floor of the castles, ferns on dirt.
     */
    @Override
    public void generateSurface(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        Touched td = new Touched(data);
        data = td;
        Blocks.init();
        Terrain t = terrain(info);
        Caves cv = caves(info);
        int bx = chunkX << 4, bz = chunkZ << 4;
        int minY = data.getMinHeight(), maxY = data.getMaxHeight();
        Terrain.Col[] cols = cols(t, chunkX, chunkZ);
        colCache.remove(((long) chunkX << 32) ^ (chunkZ & 0xffffffffL) ^ (t.seed * 31));
        boolean[] mask = new boolean[256];
        boolean any = false;
        for (int i = 0; i < 256; i++) { mask[i] = ours(cols[i]) || failedOnce; any |= mask[i]; }

        // ---- the Farlands ring (ours): caves, ground, FarGen, the Outer Rim, the Broken Lands
        if (any) {
            ChunkData far = Masked.of(data, mask);
            int gy0 = minY, gyN = (maxY - minY) / 8 + 1;
            double[][][] grid = new double[5][5][gyN];
            for (int gx = 0; gx < 5; gx++) for (int gz = 0; gz < 5; gz++)
                for (int gy = 0; gy < gyN; gy++) grid[gx][gz][gy] = cv.density(bx + gx * 4, gy0 + gy * 8, bz + gz * 4, 0);
            // AUDIT: caves near the Farlands' seam opened sideways into the sea next door (water standing against cave air).
            // Within 2 blocks of a sea column a cave stays 3 under that sea's floor.
            int[] wet = new int[20 * 20];
            for (int ax = 0; ax < 20; ax++) for (int az = 0; az < 20; az++) {
                int wx = bx + ax - 2, wz = bz + az - 2;
                Terrain.Col n = ax >= 2 && ax < 18 && az >= 2 && az < 18 ? cols[(ax - 2) * 16 + az - 2] : t.column(wx, wz);
                wet[ax * 20 + az] = (n.sea || n.river) && !n.dry ? n.surface : Integer.MAX_VALUE;
            }
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                Terrain.Col c = cols[lx * 16 + lz];
                if (!mask[lx * 16 + lz] || c.sea || c.dry) continue;
                int ceil = Math.min(c.surface, maxY - 1) - 14;
                for (int ax = lx; ax <= lx + 4; ax++) for (int az = lz; az <= lz + 4; az++) if (wet[ax * 20 + az] != Integer.MAX_VALUE) ceil = Math.min(ceil, wet[ax * 20 + az] - 3);
                for (int y = minY + 6; y <= ceil; y++)
                    if (interp(grid, lx, lz, (y - gy0) / 8.0, gyN) > 0) data.setBlock(lx, y, lz, y < -54 ? Blocks.LAVA : Blocks.CAVE_AIR);
            }
            Decor.paint(t, bx, bz, cols, far);                  // the Farlands' own ground
            FarGen.paint(t, bx, bz, far);                       // floating chunks, glitch pillars, vaults, camps
            RimGen.paint(t, bx, bz, far);                       // the Outer Rim: the Citadel, glitched patches, lost villages, lighthouses
            Broken.paint(t, bx, bz, cols, far);                 // the Broken Lands
            FarDetail.paint(t, bx, bz, cols, far);              // vines, moss, lichen, ore streaks, springs, scaffolds on the walls
        }

        // ---- on Terraform's land and sea: the faction builds, shrines, the sky kingdom, the Ocean faction
        OceanFaction.paint(t, bx, bz, data);            // (first: it digs the sea floor and the dome the base stands in)
        if (!any) SeaDetail.paint(t, bx, bz, data);     // the Great Sea's landmarks
        Sites.paint(t, bx, bz, data);
        Structures.paint(t, bx, bz, cols, data);
        if (!any && (Sites.onBuild(t, chunkX, chunkZ, 4) || Shrines.near(bx + 8, bz + 8, 30))) greenery(t, new Canvas(data, bx, bz));
        settle(td, minY, maxY);
    }

    /**
     * Round 7 (audit): sand, gravel, concrete powder and anvils left over air or water fall the moment the chunk ticks
     * (pyramids' carved rooms under the desert's sand, a ruin's hole under a build's gravel). The last thing a chunk does:
     * they become their solid cousins.
     */
    private static volatile java.util.Set<Material> FALLS;
    static java.util.Set<Material> falls() {
        java.util.Set<Material> f = FALLS;
        if (f == null) {
            f = java.util.EnumSet.noneOf(Material.class);
            for (Material m : Material.values()) if (!m.isLegacy() && (m.name().endsWith("ANVIL") || m.isBlock() && m.hasGravity())) f.add(m);
            FALLS = f;
        }
        return f;
    }

    /** LAG FIX: only the heights the painters wrote (Touched), a block under them and a few over them. */
    static void settle(Touched td, int minY, int maxY) {
        if (!td.any) return;
        ChunkData data = td.d;
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int i = lx * 16 + lz;
            if (td.lo[i] > td.hi[i]) continue;
            int y0 = Math.max(minY, td.lo[i] - 1), y1 = Math.min(maxY - 1, td.hi[i] + 4);
            Material below = data.getType(lx, y0, lz);
            for (int y = y0 + 1; y <= y1; y++) {
                Material m = data.getType(lx, y, lz);
                if (falls().contains(m) && (below.isAir() || below == Material.WATER || below == Material.LAVA)) {
                    String n = m.name();
                    String to = n.equals("SAND") || n.equals("SUSPICIOUS_SAND") ? "minecraft:sandstone" : n.equals("RED_SAND") ? "minecraft:red_sandstone"
                            : n.endsWith("CONCRETE_POWDER") ? "minecraft:" + n.toLowerCase().replace("_powder", "") : n.endsWith("ANVIL") ? "minecraft:barrel"
                            : n.contains("GRAVEL") ? "minecraft:andesite" : null;
                    if (to != null) { data.setBlock(lx, y, lz, Blocks.bd(to)); m = data.getType(lx, y, lz); }
                }
                below = m;
            }
        }
    }

    static final int[][] NEIGHBOURS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /**
     * Round 7: noise caves stay 12 blocks below a cavern's floor. They used to hollow out under it and leave the cavern
     * floor (and the Fibers' paths, mushrooms, pools) as a thin crust floating over a hole.
     */
    static int cavernCap(int x, int z) {
        int cap = Integer.MAX_VALUE;
        for (Layout.Cavern c : Layout.CAVERNS) if (Layout.dist(x, z, c.x(), c.z()) < c.r() + 14) cap = Math.min(cap, c.floor() - 12);
        return cap;
    }

    private static final Map<Long, Caves> CAVES = new ConcurrentHashMap<>();

    /**
     * True when the noise caves made (x, y, z) air: the same sums the chunk generator does (grid corners every 4 x 8 x 4,
     * interpolated the same way), so a feature drawn across several chunks can find the real cave floor in all of them.
     * (Caverns, the canyon and features carved later aren't included.)
     */
    static boolean caveAt(Terrain t, int x, int y, int z) {
        Terrain.Col c = t.column(x, z);
        if (c.sea || c.dry || c.farlands >= 0.5 || Sites.near(x, z, 6)) return false;
        int minY = -64;
        if (y < minY + 6) return false;
        int bx = Math.floorDiv(x, 16) * 16, bz = Math.floorDiv(z, 16) * 16, lx = x - bx, lz = z - bz;
        int gx = lx / 4, gz = lz / 4;
        double tx = (lx - gx * 4) / 4.0, tz = (lz - gz * 4) / 4.0;
        double b00 = caveBias(t, bx + gx * 4, bz + gz * 4), b10 = caveBias(t, bx + gx * 4 + 4, bz + gz * 4);
        double b01 = caveBias(t, bx + gx * 4, bz + gz * 4 + 4), b11 = caveBias(t, bx + gx * 4 + 4, bz + gz * 4 + 4);
        double fb = (b00 + (b10 - b00) * tx) + ((b01 + (b11 - b01) * tx) - (b00 + (b10 - b00) * tx)) * tz;
        int top = Math.min(c.surface, Layout.MAX_Y);
        int ceil = top - 12 - (fb > 0.2 ? 14 : 0);
        if (c.wetNear) for (int[] o : NEIGHBOURS) {
            Terrain.Col n = t.column(x + o[0], z + o[1]);
            if ((n.sea || n.river) && !n.dry) ceil = Math.min(ceil, n.surface - 3);
        }
        ceil = Math.min(ceil, cavernCap(x, z));
        if (y > ceil) return false;
        Caves cv = CAVES.computeIfAbsent(t.seed, Caves::new);
        double fy = (y - minY) / 8.0;
        int n = (Layout.WORLD_TOP - minY) / 8 + 1, iy = Math.max(0, Math.min(n - 2, (int) fy));
        double ty = fy - iy;
        double[] v = new double[8];
        for (int k = 0; k < 8; k++) v[k] = cv.density(bx + (gx + (k & 1)) * 4, minY + (iy + (k >> 2)) * 8, bz + (gz + (k >> 1 & 1)) * 4, 0);
        double c00 = v[0] + (v[1] - v[0]) * tx, c10 = v[2] + (v[3] - v[2]) * tx, c01 = v[4] + (v[5] - v[4]) * tx, c11 = v[6] + (v[7] - v[6]) * tx;
        double a = c00 + (c10 - c00) * tz, bb = c01 + (c11 - c01) * tz;
        return a + (bb - a) * ty + fb * bandWeight(t, x, y, z, c) > 0;
    }

    /** The cave floor under (x, from, z): the first rock with cave air over it, searching down `depth` blocks, or MIN_VALUE. */
    static int caveFloor(Terrain t, int x, int from, int z, int depth) {
        boolean airAbove = caveAt(t, x, from + 1, z);
        for (int y = from; y > from - depth; y--) {
            boolean air = caveAt(t, x, y, z);
            if (!air && airAbove) return y;
            airAbove = air;
        }
        return Integer.MIN_VALUE;
    }

    /** How much bigger caves get here (Fibers / Mire regions); 0 elsewhere. */
    static double caveBias(Terrain t, int x, int z) {
        double b = 0;
        for (Layout.Blob bl : Layout.UNDERGROUND) {
            double w = t.blob(bl, x, z);
            if (w > 0) b = Math.max(b, w * (bl.biome() == B.FIBERS ? 0.55 : 0.42));
        }
        return b;
    }

    /** The Fibers / Mire bias only applies in their height bands. */
    static double bandWeight(Terrain t, int x, int y, int z, Terrain.Col c) {
        B u = t.underground(x, y, z, c);
        if (u == B.FIBERS) return Terrain.smooth(18, 40, y) * Terrain.smooth(185, 160, y);
        if (u == B.MIRE) return Terrain.smooth(-44, -30, y) * Terrain.smooth(66, 50, y);
        return 0;
    }

    static double interp2(double[][] g, int lx, int lz) {
        double fx = lx / 4.0, fz = lz / 4.0;
        int ix = Math.min(3, (int) fx), iz = Math.min(3, (int) fz);
        double tx = fx - ix, tz = fz - iz;
        double a = g[ix][iz] + (g[ix + 1][iz] - g[ix][iz]) * tx, b = g[ix][iz + 1] + (g[ix + 1][iz + 1] - g[ix][iz + 1]) * tx;
        return a + (b - a) * tz;
    }

    static double interp(double[][][] g, int lx, int lz, double fy, int n) {
        double fx = lx / 4.0, fz = lz / 4.0;
        int ix = Math.min(3, (int) fx), iz = Math.min(3, (int) fz), iy = Math.max(0, Math.min(n - 2, (int) fy));
        double tx = fx - ix, tz = fz - iz, ty = fy - iy;
        double c00 = g[ix][iz][iy] + (g[ix + 1][iz][iy] - g[ix][iz][iy]) * tx;
        double c10 = g[ix][iz + 1][iy] + (g[ix + 1][iz + 1][iy] - g[ix][iz + 1][iy]) * tx;
        double c01 = g[ix][iz][iy + 1] + (g[ix + 1][iz][iy + 1] - g[ix][iz][iy + 1]) * tx;
        double c11 = g[ix][iz + 1][iy + 1] + (g[ix + 1][iz + 1][iy + 1] - g[ix][iz + 1][iy + 1]) * tx;
        double a = c00 + (c10 - c00) * tz, b = c01 + (c11 - c01) * tz;
        return a + (b - a) * ty;
    }

    static long hash(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ ((long) salt * 0x165667B19E3779F9L);
        h ^= h >>> 33; h *= 0xFF51AFD7ED558CCDL; h ^= h >>> 33; h *= 0xC4CEB9FE1A85EC53L; h ^= h >>> 33;
        return h;
    }

    static long hash3(long seed, int x, int y, int z, int salt) { return hash(seed ^ (y * 0x2545F4914F6CDD1DL), x, z, salt); }

    // 2.0: TerraformGenerator's own flags (vanilla noise / surface / caves / decorations off: Terraform does them itself;
    // vanilla structures on). Terraform also answers the ground height (getBaseHeight) at the NMS level.

    /**
     * The server asks for the populators while it makes the world, before WorldInitEvent: our steered TerraformWorld goes
     * into Terraform's map now, so every populator works on our islands. Terraform's populators are skipped in the
     * chunks we own (the Farlands) and under the faction builds.
     */
    @Override
    public List<org.bukkit.generator.BlockPopulator> getDefaultPopulators(org.bukkit.World world) {
        TerraSteer s = TerraHook.steer(world.getName(), world.getSeed());
        List<org.bukkit.generator.BlockPopulator> tf = new ArrayList<>();
        try {
            tf.add(new org.terraform.coregen.TerraformPopulator());
            tf.add(new org.terraform.coregen.bukkit.TerraformBukkitBlockPopulator(s));
        } catch (Throwable e) { terraformFailed(e); }
        return List.of(new Gate(this, tf));
    }

    /** Runs Terraform's populators, except in the chunks we own. */
    static final class Gate extends org.bukkit.generator.BlockPopulator {
        final WorldGen g;
        final List<org.bukkit.generator.BlockPopulator> inner;
        Gate(WorldGen g, List<org.bukkit.generator.BlockPopulator> inner) { this.g = g; this.inner = inner; }

        boolean skip(WorldInfo info, int cx, int cz) {
            Terrain t = g.terrain(info);
            int x = (cx << 4) + 8, z = (cz << 4) + 8;
            if (t.farlands(x, z) > 0 || t.farlands(x - 8, z - 8) > 0 || t.farlands(x + 7, z + 7) > 0
                    || t.farlands(x - 8, z + 7) > 0 || t.farlands(x + 7, z - 8) > 0) return true;
            return Sites.onBuild(t, cx, cz, 14) || OceanFaction.near(x, z, 24) || OceanFaction.pitD(x, z) < OceanFaction.PIT_R + OceanFaction.PIT_E + 24 || Structures.nearCore(x, z, 30)
                    || Math.hypot(x - Structures.STAIR_X, z - Structures.STAIR_Z) < 30;
        }

        @Override
        public void populate(WorldInfo info, Random random, int cx, int cz, org.bukkit.generator.LimitedRegion region) {
            if (skip(info, cx, cz)) return;
            for (org.bukkit.generator.BlockPopulator p : inner) {
                try { p.populate(info, random, cx, cz, region); } catch (Throwable e) { terraformFailed(e); }
            }
        }
    }

    @Override
    public BiomeProvider getDefaultBiomeProvider(WorldInfo info) { return new Biomes(this); }

    @Override
    public org.bukkit.Location getFixedSpawnLocation(org.bukkit.World world, Random random) {
        try { return FaultlineWorld.spawnSpot(world); } catch (Throwable e) { return new org.bukkit.Location(world, Layout.SPAWN_X + 0.5, spawnY(world) + 1, Layout.SPAWN_Z + 0.5); }
    }

    /** The ground at the spawn point (Terraform's height). */
    static int spawnY(org.bukkit.World world) {
        try { return Math.max(Layout.SEA + 1, org.terraform.coregen.HeightMap.getBlockHeight(TerraHook.steer(world.getName(), world.getSeed()), Layout.SPAWN_X, Layout.SPAWN_Z)); }
        catch (Throwable e) { return Layout.SPAWN_Y; }
    }

    // ------------------------------------------------------------------ biomes

    /** Maps our {@link B} ids to registered biomes (custom ones fall back to vanilla when the datapack is missing). */
    static final class BiomeMap {
        static final Map<B, Biome> MAP = new EnumMap<>(B.class);
        static volatile boolean ready;
        static boolean missingDatapack;

        static synchronized void init() {
            if (ready) return;
            for (B b : B.values()) {
                Biome bio = lookup(b.key);
                if (bio == null) { missingDatapack |= b.custom(); bio = lookup(b.fallback); }
                if (bio == null) bio = Biome.PLAINS;
                MAP.put(b, bio);
            }
            ready = true;
        }

        static Biome lookup(String key) {
            try { return Registry.BIOME.get(NamespacedKey.fromString(key)); } catch (Throwable e) { return null; }
        }

        static Biome of(B b) { if (!ready) init(); return MAP.get(b); }
    }

    static final class Biomes extends BiomeProvider {
        final WorldGen g;
        private final ThreadLocal<Map<Long, Terrain.Col>> cache = ThreadLocal.withInitial(() -> new LinkedHashMap<>(512, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Long, Terrain.Col> e) { return size() > 4096; }
        });
        Biomes(WorldGen g) { this.g = g; }

        @Override
        public Biome getBiome(WorldInfo info, int x, int y, int z) {
            Terrain t = g.terrain(info);
            long k = ((long) x << 32) ^ (z & 0xFFFFFFFFL);
            Terrain.Col c = cache.get().get(k);
            if (c == null) { c = t.column(x, z); cache.get().put(k, c); }
            B u = t.underground(x, y, z, c);
            if (u == null && y > SEA + 12 && Structures.skyIsleAt(t, x, y, z)) u = B.SKY_ISLES;
            return BiomeMap.of(u != null ? u : c.biome);
        }

        @Override
        public List<Biome> getBiomes(WorldInfo info) {
            List<Biome> out = new ArrayList<>();
            for (B b : B.values()) { Biome bio = BiomeMap.of(b); if (!out.contains(bio)) out.add(bio); }
            return out;
        }
    }

    // ------------------------------------------------------------------ block data

    /** Block states, made once on the first chunk (several generator threads may arrive at once). */
    static final class Blocks {
        static volatile boolean done;
        static BlockData STONE, WATER, CAVE_AIR, AIR, LAVA, DIAMOND, MAGMA, SEA_LANTERN, DEEPSLATE, BEDROCK, GRASS, DIRT, GRAVEL, COAL, IRON, COPPER, GOLD, DEEP_IRON, DEEP_REDSTONE;

        static void init() {
            if (done) return;
            synchronized (Blocks.class) {
                if (done) return;
                STONE = Material.STONE.createBlockData(); WATER = Material.WATER.createBlockData();
                CAVE_AIR = Material.CAVE_AIR.createBlockData(); AIR = Material.AIR.createBlockData();
                LAVA = Material.LAVA.createBlockData(); DIAMOND = Material.DEEPSLATE_DIAMOND_ORE.createBlockData();
                MAGMA = Material.MAGMA_BLOCK.createBlockData(); SEA_LANTERN = Material.SEA_LANTERN.createBlockData();
                DEEPSLATE = Material.DEEPSLATE.createBlockData(); BEDROCK = Material.BEDROCK.createBlockData();
                GRASS = Material.GRASS_BLOCK.createBlockData(); DIRT = Material.DIRT.createBlockData(); GRAVEL = Material.GRAVEL.createBlockData();
                COAL = Material.COAL_ORE.createBlockData(); IRON = Material.IRON_ORE.createBlockData(); COPPER = Material.COPPER_ORE.createBlockData();
                GOLD = Material.GOLD_ORE.createBlockData(); DEEP_IRON = Material.DEEPSLATE_IRON_ORE.createBlockData();
                DEEP_REDSTONE = Material.DEEPSLATE_REDSTONE_ORE.createBlockData();
                done = true;
            }
        }

        private static final Map<String, BlockData> PARSED = new ConcurrentHashMap<>();

        /** A block state from a string ("minecraft:oak_stairs[facing=east]"), cached; a bad one falls back to its plain block. */
        static BlockData bd(String s) {
            BlockData d = PARSED.get(s);
            if (d != null) return d;
            try { d = org.bukkit.Bukkit.createBlockData(s); }
            catch (Throwable e) {
                Material m = Material.matchMaterial(s.contains("[") ? s.substring(0, s.indexOf('[')) : s);
                d = (m != null && m.isBlock() ? m : Material.STONE).createBlockData();
            }
            PARSED.put(s, d);
            return d;
        }

        static BlockData bd(Material m) { return bd(m.getKey().toString()); }
    }
}
