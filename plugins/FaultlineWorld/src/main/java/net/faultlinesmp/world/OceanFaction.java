package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * 2.0: THE OCEAN faction (replaced the Fibers), in the deep sea south of island B. Owner, after testing: no domes at all,
 * every build fully under the water, abandoned but dry inside (Sites.DRY), close together with paths, and lit up a lot.
 *
 *  - THE FLOOR: inside R of (OCEAN_X, OCEAN_Z) the sea floor is laid at SEABED (136, eased back into Terraform's over the
 *    last EASE blocks): sand, gravel and clay fields, kelp forests, seagrass meadows, coral reefs, sea pickles, rock stacks
 *    with sea lanterns, bubble vents, sunken columns, anchors and lamp pillars. The Ocean Base stands on it.
 *  - THE DROWNED PIT: a round pit (flat bottom PIT_R across at PIT_Y, walls eased over PIT_E) south of the base: Pirate City
 *    (211 tall) and the death statue (124) stand on its floor so both are fully under the water. Lights down its walls.
 *  - THE PATHS: prismarine paths with sea lanterns and lamp posts from the base to the shrine, the feet, down the pit wall to
 *    Pirate City, and on to the statue.
 * Pure functions of position, like the rest of the generator.
 */
final class OceanFaction {
    private OceanFaction() {}

    static final int R = 480, EASE = 120;               // the faction's area and where its floor eases back to Terraform's
    static final int SEABED = Layout.SEA - 64;          // the faction's sea floor (136)
    static final int PIT_X = -1450, PIT_Z = 2450, PIT_R = 330, PIT_E = 70, PIT_Y = -20;   // the Drowned Pit
    static final int BASE_X = -1450, BASE_Z = 1935;     // the Ocean Base (Layout's site)

    static boolean near(int x, int z, int pad) { return Math.hypot(x - Layout.OCEAN_X, z - Layout.OCEAN_Z) < R + pad; }
    static double pitD(double x, double z) { return Math.hypot(x - PIT_X, z - PIT_Z); }
    /** The faction's area: the floor round its middle, or the pit. */
    static boolean inFaction(int x, int z) { return near(x, z, 0) || pitD(x, z) < PIT_R + PIT_E; }

    /** The faction's floor height at a column (SEABED, eased into Terraform's own floor round the edge; the pit). */
    static int floor(Terrain t, int x, int z, int terraform) {
        double d = Math.hypot(x - Layout.OCEAN_X, z - Layout.OCEAN_Z);
        int out;
        if (d >= R) out = Math.min(terraform, Layout.SEA - 6);
        else {
            double f = Math.max(0, (d - (R - EASE)) / EASE);
            f = f * f * (3 - 2 * f);
            // gentle dunes and a few deeper hollows on the flat floor
            long h = hash(t.seed, x >> 3, z >> 3, 0x0CF);
            double wob = 2.0 * Math.sin(x / 23.0 + z / 41.0) + 1.5 * Math.sin(z / 17.0 - x / 53.0) + ((h & 15) == 0 ? -2 : 0);
            int base = (int) Math.round(SEABED + wob * (1 - f));
            out = (int) Math.round(base + (Math.min(terraform, Layout.SEA - 6) - base) * f);
        }
        double p = pitD(x, z);
        if (p < PIT_R + PIT_E) {
            double f = Math.max(0, (p - PIT_R) / PIT_E);
            f = f * f * (3 - 2 * f);
            // terraces on the wall, so it reads as rock ledges and not a smooth bowl
            double terr = f > 0.05 && f < 0.95 ? Math.sin(f * 40 + Math.atan2(z - PIT_Z, x - PIT_X) * 3) * 2.5 : 0;
            out = (int) Math.round(PIT_Y + (out - PIT_Y) * f + terr);
        }
        return out;
    }

    static void paint(Terrain t, int bx, int bz, ChunkData data) {
        Canvas cv = new Canvas(data, bx, bz);
        if (!cv.touches(Layout.OCEAN_X - R, Layout.OCEAN_Z - R, Layout.OCEAN_X + R, Layout.OCEAN_Z + R)
                && !cv.touches(PIT_X - PIT_R - PIT_E, PIT_Z - PIT_R - PIT_E, PIT_X + PIT_R + PIT_E, PIT_Z + PIT_R + PIT_E)) return;
        BlockData water = WorldGen.Blocks.WATER, air = WorldGen.Blocks.AIR, sand = bd("minecraft:sand"), gravel = bd("minecraft:gravel"),
                clay = bd("minecraft:clay"), stone = WorldGen.Blocks.STONE, sandstone = bd("minecraft:sandstone"), deep = bd("minecraft:deepslate"),
                tuff = bd("minecraft:tuff"), lamp = bd("minecraft:sea_lantern"), lichen = bd("minecraft:glow_lichen[down=true,waterlogged=true]");
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (!inFaction(x, z)) continue;
            int top = cv.top(x, z);
            int want = floor(t, x, z, top);
            boolean pit = pitD(x, z) < PIT_R + PIT_E;
            // cut / fill to the faction's floor; water above it up to the sea
            for (int y = Math.max(want + 1, cv.minY); y <= Layout.SEA; y++) cv.set(x, y, z, water);
            for (int y = top + 1; y <= want; y++) cv.set(x, y, z, y < want - 2 ? (y < 0 ? deep : stone) : sandstone);
            if (top > Layout.SEA) for (int y = Layout.SEA + 1; y <= top; y++) cv.set(x, y, z, air);   // land poking up: gone
            // the sea must not pour into caves under the new floor (water next to cave air): close them
            for (int y = want - 1; y > want - 14 && y > cv.minY + 5; y--) if (!cv.type(x, y, z).isSolid()) cv.set(x, y, z, y < 0 ? deep : stone);
            long h = hash(t.seed, x, z, 0x0C1);
            double patch = Math.sin(x / 31.0) * Math.cos(z / 27.0) + 0.6 * Math.sin((x + z) / 19.0);
            BlockData skin = pit && want < 60 ? ((h & 3) == 0 ? tuff : gravel) : patch > 0.9 ? gravel : patch < -1.1 ? clay : sand;
            cv.set(x, want, z, skin);
            cv.set(x, want - 1, z, skin == clay ? sand : want < 0 ? deep : sandstone);
            // the pit's walls glow: sea lanterns set in the rock and glow lichen on the ledges
            double pd = pitD(x, z);
            if (pd > PIT_R - 4 && pd < PIT_R + PIT_E) {
                if ((h >>> 10 & 31) == 0) cv.set(x, want, z, lamp);
                else if ((h >>> 10 & 7) == 1) cv.set(x, want + 1, z, lichen);
            }
        }
        dress(cv, t);
        paths(cv, t);
    }

    // ------------------------------------------------------------------ paths and lamps

    /** The paths, as polylines {x0, z0, x1, z1, ...} (each runs into the builds' footprints, which it doesn't draw in). */
    static int[][] PATHS() {
        int[] shrine = {-1720, 2080};
        return new int[][]{
                {BASE_X, BASE_Z, BASE_X, PIT_Z},                                          // the base down into the pit to Pirate City
                {BASE_X, PIT_Z, BASE_X, 2735},                                            // Pirate City to the death statue
                {BASE_X, BASE_Z, shrine[0] + 30, shrine[1], shrine[0], shrine[1]},       // to the shrine
                {BASE_X, BASE_Z, -1260, 2040, -1150, 2050}};                             // to the feet
    }

    /**
     * Owner: "make a better path than this" (it followed every terrace of the pit wall in little steps) and "kelp floating on
     * the path". Now each path has its own smooth height (the floor along it, eased, never steeper than 0.6 a block): a
     * causeway of prismarine with half-slab steps, railings, lamp posts, a raised spine; where it runs over the floor it sits
     * on it, where the floor drops away (down the pit) it is a viaduct on piers with a beam under it, where the floor rises it
     * cuts through. Nothing grows on it or hangs over it.
     */
    record Run(double x0, double z0, double ux, double uz, double len, double[] h) {}

    private static final java.util.Map<Long, java.util.List<Run>> RUNS = new java.util.concurrent.ConcurrentHashMap<>();

    static java.util.List<Run> runs(Terrain t) {
        return RUNS.computeIfAbsent(t.seed, k -> {
            java.util.List<Run> out = new java.util.ArrayList<>();
            for (int[] line : PATHS()) for (int i = 0; i + 3 < line.length; i += 2) {
                double x0 = line[i], z0 = line[i + 1], x1 = line[i + 2], z1 = line[i + 3], len = Math.hypot(x1 - x0, z1 - z0);
                if (len < 2) continue;
                double ux = (x1 - x0) / len, uz = (z1 - z0) / len;
                int n = (int) Math.ceil(len) + 1;
                double[] h = new double[n];
                for (int s = 0; s < n; s++) {
                    int x = (int) Math.round(x0 + ux * s), z = (int) Math.round(z0 + uz * s);
                    h[s] = floorSmooth(t, x, z) + 1;
                }
                // ease (moving average), then no steeper than 0.6 a block either way
                double[] e = new double[n];
                for (int s = 0; s < n; s++) { double sum = 0; int c = 0; for (int d = -8; d <= 8; d++) if (s + d >= 0 && s + d < n) { sum += h[s + d]; c++; } e[s] = sum / c; }
                for (int s = 1; s < n; s++) e[s] = Math.max(e[s - 1] - 0.8, Math.min(e[s - 1] + 0.8, e[s]));
                for (int s = n - 2; s >= 0; s--) e[s] = Math.max(e[s + 1] - 0.8, Math.min(e[s + 1] + 0.8, e[s]));
                out.add(new Run(x0, z0, ux, uz, len, e));
            }
            return out;
        });
    }

    /** The floor without the pit's terraces (what a path follows). */
    static int floorSmooth(Terrain t, int x, int z) {
        double p = pitD(x, z);
        if (p >= PIT_R + PIT_E) return floor(t, x, z, TerraHook.height(t.seed, x, z));
        double f = Math.max(0, (p - PIT_R) / PIT_E);
        f = f * f * (3 - 2 * f);
        return (int) Math.round(PIT_Y + (SEABED - PIT_Y) * f);
    }

    /** True within d blocks of a path's middle line. */
    static boolean nearPath(Terrain t, int x, int z, double d) {
        for (Run r : runs(t)) {
            double s = (x - r.x0) * r.ux + (z - r.z0) * r.uz;
            if (s < -d || s > r.len + d) continue;
            double off = Math.abs(-(x - r.x0) * r.uz + (z - r.z0) * r.ux);
            if (off <= d) return true;
        }
        return false;
    }

    static boolean plant(Material m) {
        return m == Material.KELP || m == Material.KELP_PLANT || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS || m == Material.SEA_PICKLE
                || m.name().endsWith("_CORAL") || m.name().endsWith("_CORAL_FAN") || m.name().endsWith("_CORAL_WALL_FAN");
    }

    static void paths(Canvas cv, Terrain t) {
        BlockData bricks = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine"), prism = bd("minecraft:prismarine"),
                lamp = bd("minecraft:sea_lantern"), slab = bd("minecraft:prismarine_brick_slab[type=bottom,waterlogged=true]"),
                darkSlab = bd("minecraft:dark_prismarine_slab[type=bottom,waterlogged=true]"),
                wall = bd("minecraft:prismarine_wall[waterlogged=true]"), water = WorldGen.Blocks.WATER;
        for (Run r : runs(t)) {
            double px = -r.uz, pz = r.ux;
            double x1 = r.x0 + r.ux * r.len, z1 = r.z0 + r.uz * r.len;
            if (!cv.touches((int) Math.min(r.x0, x1) - 8, (int) Math.min(r.z0, z1) - 8, (int) Math.max(r.x0, x1) + 8, (int) Math.max(r.z0, z1) + 8)) continue;
            for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
                double s = (x - r.x0) * r.ux + (z - r.z0) * r.uz;
                if (s < 0 || s > r.len) continue;
                double w = -(x - r.x0) * r.uz + (z - r.z0) * r.ux;
                double aw = Math.abs(w);
                if (aw > 3.5 || Sites.near(x, z, 1) || Shrines.near(x, z, 0)) continue;
                int si = (int) Math.round(s);
                double hh = r.h[Math.min(si, r.h.length - 1)];
                int y = (int) Math.floor(hh);
                boolean half = hh - y >= 0.5;
                int ground = cv.top(x, z);
                // over it: open water (cut through a rise, and no kelp / coral / seagrass hanging over the path)
                for (int yy = y + 1; yy <= Math.min(Layout.SEA, y + 6); yy++) cv.set(x, yy, z, water);
                for (int yy = y + 7; yy <= Layout.SEA && plant(cv.type(x, yy, z)); yy++) cv.set(x, yy, z, water);
                boolean edge = aw > 2.5;
                long q = hash(t.seed, x, z, 0x0D2);
                BlockData top = edge ? dark : Math.abs(w) < 0.5 && si % 8 == 0 ? lamp : aw < 1.5 ? ((q & 7) == 0 ? prism : bricks) : bricks;
                cv.set(x, y, z, top);
                if (half && !(top == lamp)) cv.set(x, y + 1, z, edge ? darkSlab : slab);
                else if (edge) cv.set(x, y + 1, z, wall);                                   // the railing
                if (edge && half) cv.set(x, y + 2, z, wall);
                // under it: on the floor = filled; over a drop = a viaduct (a beam, and a pier every 14 blocks)
                int gap = y - 1 - ground;
                if (gap <= 4) for (int yy = y - 1; yy > ground; yy--) cv.set(x, yy, z, yy == y - 1 ? dark : prism);
                else {
                    cv.set(x, y - 1, z, dark);
                    if (aw <= 2.5 && si % 14 < 3) for (int yy = y - 2; yy > ground - 1; yy--) cv.set(x, yy, z, (yy & 3) == 0 ? dark : bricks);
                    else if (aw <= 2.5 && si % 14 == 3 || aw <= 2.5 && si % 14 == 13) cv.set(x, y - 2, z, bd("minecraft:prismarine_brick_slab[type=top,waterlogged=true]"));
                }
            }
            // lamp posts on both rails every 12 blocks
            for (int si = 6; si < r.len; si += 12) for (int side = -1; side <= 1; side += 2) {
                int x = (int) Math.round(r.x0 + r.ux * si + px * 3 * side), z = (int) Math.round(r.z0 + r.uz * si + pz * 3 * side);
                if (!cv.inXZ(x, z) || Sites.near(x, z, 1) || Shrines.near(x, z, 0)) continue;
                double hh = r.h[Math.min(si, r.h.length - 1)];
                int y = (int) Math.floor(hh) + 1;
                for (int yy = y; yy <= y + 3; yy++) cv.set(x, yy, z, wall);
                cv.set(x, y + 4, z, lamp);
                cv.set(x, y + 5, z, bd("minecraft:prismarine_brick_slab[type=bottom,waterlogged=true]"));
            }
        }
    }

    static void dress(Canvas cv, Terrain t) {
        BlockData kelp = bd("minecraft:kelp_plant"), kelpTop = bd("minecraft:kelp"), grass = bd("minecraft:seagrass"),
                tall = bd("minecraft:tall_seagrass[half=lower]"), tallTop = bd("minecraft:tall_seagrass[half=upper]");
        String[] corals = {"tube", "brain", "bubble", "fire", "horn"};
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (!inFaction(x, z)) continue;
            if (Sites.near(x, z, 4) || Shrines.near(x, z, 10) || nearPath(t, x, z, 6)) continue;   // the builds, the shrine, the paths
            int y = cv.top(x, z);
            if (y >= Layout.SEA - 3 || cv.type(x, y + 1, z) != Material.WATER) continue;
            long h = hash(t.seed, x, z, 0x0C7);
            double kelpF = Math.sin(x / 47.0 + 1.3) * Math.cos(z / 39.0) + 0.5 * Math.sin((x - z) / 23.0);
            double reefF = Math.sin(x / 29.0 - 2.1) * Math.sin(z / 33.0 + 0.7);
            int r = (int) (h & 1023);
            if (kelpF > 0.55 && r < 260) {                                              // kelp forests, tall to near the surface
                int len = 8 + (int) ((h >>> 10) % 40);
                int yy = y + 1;
                for (; yy < Math.min(Layout.SEA - 2, y + len); yy++) cv.set(x, yy, z, kelp);
                cv.set(x, yy, z, kelpTop);
            } else if (reefF > 0.6 && r < 420) {                                        // coral reefs
                String c = corals[(int) ((h >>> 12) % corals.length)];
                if (r < 140) {
                    int hh = 1 + (int) ((h >>> 16) % 3);
                    for (int k = 1; k <= hh; k++) cv.set(x, y + k, z, bd("minecraft:" + c + "_coral_block"));
                    cv.set(x, y + hh + 1, z, bd("minecraft:" + c + "_coral"));
                } else if (r < 260) cv.set(x, y + 1, z, bd("minecraft:" + c + "_coral_fan"));
                else if (r < 300) cv.set(x, y + 1, z, bd("minecraft:sea_pickle[pickles=" + (1 + (h >>> 20) % 4) + ",waterlogged=true]"));
                else cv.set(x, y + 1, z, bd("minecraft:" + c + "_coral"));
            } else if (r < 40) cv.set(x, y + 1, z, bd("minecraft:sea_pickle[pickles=4,waterlogged=true]"));   // owner: "light it up a lot"
            else if (r < 220) cv.set(x, y + 1, z, grass);                             // seagrass meadows
            else if (r < 270) { cv.set(x, y + 1, z, tall); cv.set(x, y + 2, z, tallTop); }
            else if (r == 999 || r == 998) {                                            // bubble vents
                cv.set(x, y, z, bd("minecraft:magma_block"));
                for (int yy = y + 1; yy <= Layout.SEA; yy++) cv.set(x, yy, z, bd("minecraft:bubble_column[drag=true]"));
            }
        }
        // bigger things on a grid: rock stacks with lanterns, sunken columns, anchors
        int cell = 34;
        for (int ci = Math.floorDiv(cv.bx - 12, cell); ci <= Math.floorDiv(cv.bx + 27, cell); ci++)
            for (int cj = Math.floorDiv(cv.bz - 12, cell); cj <= Math.floorDiv(cv.bz + 27, cell); cj++) {
                long h = hash(t.seed, ci, cj, 0x0CB);
                if ((h & 3) == 0) continue;
                int x = ci * cell + (int) ((h >>> 4) % cell), z = cj * cell + (int) ((h >>> 12) % cell);
                if (!inFaction(x, z) || Sites.near(x, z, 12) || Shrines.near(x, z, 16) || nearPath(t, x, z, 12)) continue;
                int g = floor(t, x, z, SEABED);
                int kind = (int) ((h >>> 20) % 5);
                if (kind == 4 || pitD(x, z) < PIT_R) lampPillar(cv, x, g, z, h, pitD(x, z) < PIT_R ? 14 : 5);   // lights everywhere, tall ones in the pit
                else if (kind == 0) rockStack(cv, t, x, g, z, h);
                else if (kind == 1) sunkenColumns(cv, t, x, g, z, h);
                else if (kind == 2) rockStack(cv, t, x, g, z, h >>> 7);
                else anchor(cv, x, g, z, h);
            }
    }

    /** A dark prismarine pillar with a sea lantern crown (and lanterns down its sides when tall). */
    static void lampPillar(Canvas cv, int x, int g, int z, long h, int base) {
        int ht = base + (int) (h >>> 30 & 3);
        BlockData dark = bd("minecraft:dark_prismarine"), lamp = bd("minecraft:sea_lantern");
        for (int y = g + 1; y <= g + ht; y++) cv.set(x, y, z, y == g + ht || (ht > 8 && (y - g) % 5 == 0) ? lamp : dark);
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) cv.set(x + o[0], g + 1, z + o[1], dark);
    }

    static void rockStack(Canvas cv, Terrain t, int x, int g, int z, long h) {
        int ht = 6 + (int) (h % 18);
        BlockData[] mats = {bd("minecraft:stone"), bd("minecraft:andesite"), bd("minecraft:tuff"), bd("minecraft:mossy_cobblestone")};
        for (int dy = 0; dy <= ht; dy++) {
            double rad = (3.4 - dy * 2.4 / ht) + 0.6 * Math.sin(dy * 0.9 + h);
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > rad * rad) continue;
                long q = hash3(t.seed, x + dx, g + dy, z + dz, 0x0C8);
                cv.set(x + dx, g + dy, z + dz, (q & 63) == 0 ? bd("minecraft:sea_lantern") : mats[(int) ((q >>> 6) & 3)]);
            }
        }
    }

    static void sunkenColumns(Canvas cv, Terrain t, int x, int g, int z, long h) {
        BlockData pillar = bd("minecraft:quartz_pillar"), base = bd("minecraft:chiseled_quartz_block"), slab = bd("minecraft:smooth_quartz_slab[type=bottom,waterlogged=true]");
        for (int k = 0; k < 4; k++) {
            int px = x + (k % 2) * 7, pz = z + (k / 2) * 7;
            int ht = 3 + (int) ((h >>> (k * 5)) % 8);
            cv.set(px, g + 1, pz, base);
            for (int y = g + 2; y < g + 2 + ht; y++) cv.set(px, y, pz, pillar);
            if (ht > 8) cv.set(px, g + 2 + ht, pz, base);
        }
        for (int dx = 0; dx <= 7; dx++) cv.set(x + dx, g + 1, z + 3, slab);
    }

    /**
     * Owner: "Detail the anchor" (it was a stone post with loose bars round it). A great iron anchor half sunk in the sand:
     * curved arms with flukes, a shank with rust and barnacles, a stock across the top, a ring, and its chain lying out
     * over the floor; coral and sea pickles growing on it.
     */
    static void anchor(Canvas cv, int x, int g, int z, long h) {
        boolean alongX = (h >>> 33 & 1) == 0;
        BlockData iron = bd("minecraft:iron_block"), rust = bd("minecraft:oxidized_cut_copper"), rust2 = bd("minecraft:weathered_cut_copper"),
                dark = bd("minecraft:polished_deepslate"), water = WorldGen.Blocks.WATER;
        String chainName = bd("minecraft:iron_chain[axis=x]").getMaterial() == Material.STONE ? "minecraft:chain" : "minecraft:iron_chain";
        int sink = 1;                                                // the crown is buried a block
        java.util.function.IntBinaryOperator ax = (a, b) -> 0;
        // place(a along the arms, dy, b across): the arms lie in one plane (along x or z)
        java.util.function.BiConsumer<int[], BlockData> put = (c, b) -> cv.set(x + (alongX ? c[0] : c[2]), g + c[1], z + (alongX ? c[2] : c[0]), b);
        java.util.function.IntFunction<BlockData> metal = i -> {
            long q = (h >>> (i % 40)) ^ (i * 0x9E37L);
            return (q & 7) == 0 ? rust : (q & 7) == 1 ? rust2 : iron;
        };
        // the crown and arms: a U, rising at the ends
        int[][] arm = {{0, 1 - sink}, {1, 1 - sink}, {2, 1 - sink}, {3, 2 - sink}, {4, 3 - sink}, {4, 4 - sink}, {5, 5 - sink}};
        int i = 0;
        for (int[] a2 : arm) for (int sd = -1; sd <= 1; sd += 2) put.accept(new int[]{a2[0] * sd, a2[1], 0}, metal.apply(i++));
        // flukes: broad plates at the arm tips, pointing out and up
        for (int sd = -1; sd <= 1; sd += 2) {
            put.accept(new int[]{4 * sd, 2 - sink + 3, 1}, dark); put.accept(new int[]{4 * sd, 2 - sink + 3, -1}, dark);
            put.accept(new int[]{5 * sd, 2 - sink + 3, 0}, dark);
            String out = alongX ? (sd > 0 ? "east" : "west") : (sd > 0 ? "south" : "north");
            put.accept(new int[]{6 * sd, 5 - sink, 0}, bd("minecraft:polished_deepslate_stairs[facing=" + out + ",half=top,waterlogged=true]"));
        }
        // the shank
        int ht = 11;
        for (int dy = 1 - sink; dy <= ht; dy++) put.accept(new int[]{0, dy, 0}, metal.apply(100 + dy));
        put.accept(new int[]{0, 1, 1}, dark); put.accept(new int[]{0, 1, -1}, dark);        // a collar where the arms meet
        // the stock: a bar across the top, at right angles to the arms, with round ends
        for (int d = -3; d <= 3; d++) put.accept(new int[]{0, ht - 1, d}, d == 0 ? metal.apply(7) : dark);
        put.accept(new int[]{0, ht - 1, 4}, bd("minecraft:polished_deepslate_wall[waterlogged=true]"));
        put.accept(new int[]{0, ht - 1, -4}, bd("minecraft:polished_deepslate_wall[waterlogged=true]"));
        // the ring on top (hollow middle)
        for (int[] c : new int[][]{{-1, ht + 1}, {1, ht + 1}, {-1, ht + 2}, {1, ht + 2}, {0, ht + 3}}) put.accept(new int[]{c[0], c[1], 0}, iron);
        put.accept(new int[]{0, ht + 1, 0}, water); put.accept(new int[]{0, ht + 2, 0}, water);
        // the chain: from the ring down the far side and out along the floor
        int cd = (h >>> 34 & 1) == 0 ? 1 : -1;
        for (int dy = ht; dy >= 1; dy--) put.accept(new int[]{0, dy, cd}, bd(chainName + "[axis=y,waterlogged=true]"));
        int len = 9 + (int) (h >>> 36 & 7);
        for (int k = 1; k <= len; k++) {
            int wx = x + (alongX ? 0 : cd * k), wz = z + (alongX ? cd * k : 0);
            int gy = cv.inXZ(wx, wz) ? cv.top(wx, wz) : g;
            cv.set(wx, gy + 1, wz, bd(chainName + "[axis=" + (alongX ? "z" : "x") + ",waterlogged=true]"));
        }
        // growth: coral, pickles, barnacles
        String[] corals = {"tube", "brain", "bubble", "fire", "horn"};
        put.accept(new int[]{5, 6 - sink, 0}, bd("minecraft:" + corals[(int) (h >>> 40 & 3)] + "_coral_fan"));
        put.accept(new int[]{-5, 6 - sink, 0}, bd("minecraft:sea_pickle[pickles=3,waterlogged=true]"));
        put.accept(new int[]{0, ht + 4, 0}, bd("minecraft:" + corals[(int) (h >>> 44 & 3)] + "_coral"));
        put.accept(new int[]{2, 2 - sink, 0}, bd("minecraft:sea_pickle[pickles=2,waterlogged=true]"));
    }
}
