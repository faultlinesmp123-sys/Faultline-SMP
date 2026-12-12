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
    static final int BASE_X = -1450, BASE_Z = 1970;     // the Ocean Base (Layout's site)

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
                {BASE_X, BASE_Z, -1260, 2040, -1150, 2050}};                             // to the feet (hidden: only a short way)
    }

    static void paths(Canvas cv, Terrain t) {
        BlockData bricks = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine"), lamp = bd("minecraft:sea_lantern"),
                wall = bd("minecraft:prismarine_wall[waterlogged=true]"), water = WorldGen.Blocks.WATER;
        for (int[] line : PATHS()) for (int k = 0; k + 3 < line.length; k += 2) {
            int x0 = line[k], z0 = line[k + 1], x1 = line[k + 2], z1 = line[k + 3];
            if (!cv.touches(Math.min(x0, x1) - 6, Math.min(z0, z1) - 6, Math.max(x0, x1) + 6, Math.max(z0, z1) + 6)) continue;
            double len = Math.hypot(x1 - x0, z1 - z0);
            if (len < 1) continue;
            double ux = (x1 - x0) / len, uz = (z1 - z0) / len, px = -uz, pz = ux;
            for (double s = 0; s <= len; s += 0.5) {
                double wob = Math.sin(s / 23.0 + x0) * 2.2;                                // a gentle wander
                double cx = x0 + ux * s + px * wob, cz = z0 + uz * s + pz * wob;
                for (int w = -2; w <= 2; w++) {
                    int x = (int) Math.round(cx + px * w), z = (int) Math.round(cz + pz * w);
                    if (!cv.inXZ(x, z) || Sites.near(x, z, 1) || Shrines.near(x, z, 0)) continue;
                    int g = floor(t, x, z, TerraHook.height(t.seed, x, z));
                    boolean edge = Math.abs(w) == 2;
                    cv.set(x, g, z, edge ? dark : ((int) s) % 6 == 0 && w == 0 ? lamp : bricks);
                    for (int y = g + 1; y <= g + 3; y++) cv.set(x, y, z, water);       // kelp / seagrass off the path
                }
                // lamp posts both sides every 12 blocks
                if (((int) (s * 2)) % 24 == 0) for (int side = -1; side <= 1; side += 2) {
                    int x = (int) Math.round(cx + px * 4 * side), z = (int) Math.round(cz + pz * 4 * side);
                    if (!cv.inXZ(x, z) || Sites.near(x, z, 1)) continue;
                    int g = floor(t, x, z, TerraHook.height(t.seed, x, z));
                    for (int y = g + 1; y <= g + 3; y++) cv.set(x, y, z, wall);
                    cv.set(x, g + 4, z, lamp);
                }
            }
        }
    }

    static void dress(Canvas cv, Terrain t) {
        BlockData kelp = bd("minecraft:kelp_plant"), kelpTop = bd("minecraft:kelp"), grass = bd("minecraft:seagrass"),
                tall = bd("minecraft:tall_seagrass[half=lower]"), tallTop = bd("minecraft:tall_seagrass[half=upper]");
        String[] corals = {"tube", "brain", "bubble", "fire", "horn"};
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (!inFaction(x, z)) continue;
            if (Sites.near(x, z, 4) || Shrines.near(x, z, 10)) continue;              // the builds, the shrine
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
                if (!inFaction(x, z) || Sites.near(x, z, 12) || Shrines.near(x, z, 16)) continue;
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

    static void anchor(Canvas cv, int x, int g, int z, long h) {
        BlockData iron = bd("minecraft:iron_block"), chain = bd("minecraft:iron_chain[axis=y,waterlogged=true]"), bars = bd("minecraft:iron_bars[waterlogged=true]");
        if (chain.getMaterial() == Material.STONE) chain = bd("minecraft:chain[axis=y,waterlogged=true]");
        for (int y = g + 1; y <= g + 7; y++) cv.set(x, y, z, iron);
        for (int d = -3; d <= 3; d++) cv.set(x + d, g + 1, z, iron);
        cv.set(x - 3, g + 2, z, iron); cv.set(x + 3, g + 2, z, iron);
        for (int d = -2; d <= 2; d++) cv.set(x + d, g + 6, z, bars);
        for (int y = g + 8; y < Math.min(Layout.SEA - 4, g + 22); y++) cv.set(x, y, z, chain);
    }
}
