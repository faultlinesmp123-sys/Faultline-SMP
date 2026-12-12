package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * 2.0 rework: the Great Sea between the islands (TerraformGenerator's deep ocean) gets landmarks of ours, one per CELL of
 * open sea (a jittered grid; a feature's height comes from Terraform's sea floor at its middle, so it's the same in every
 * chunk it crosses):
 *  SEA STACK      a tall rock pillar out of the water with a grassy top, a tree and seabirds' guano streaks;
 *  LIGHTHOUSE     a ruined red-and-white lighthouse on a rock, its lamp room open to the sky;
 *  SUNKEN TOWER   a broken stone tower standing on the sea floor, its top just under the surface, a chest inside;
 *  ARCH           a natural rock arch, its feet on the sea floor and its span through the surface;
 *  WHALE FALL     a great skeleton on the floor (bone blocks), a reef growing on it;
 *  WRECK FIELD    planks, masts and barrels strewn over the floor round a broken hull;
 *  VENT GARDEN    magma vents and bubble columns ringed with sea lanterns, tube coral and sea pickles;
 *  KELP CATHEDRAL a dense, full-height kelp forest round a sunken ring of columns.
 */
final class SeaDetail {
    private SeaDetail() {}

    static final int CELL = 150;

    /** Open sea (not near an island, the factions, the sky kingdom or the Farlands). */
    static boolean open(Terrain t, TerraSteer s, int x, int z) {
        if (s == null || t.farlands(x, z) > 0) return false;
        // AUDIT: a landmark reaching into a chunk with Farlands columns was cut off there (SeaDetail skips those chunks):
        // half a wreck hung in the water at the seam. None within 80 of the Farlands.
        for (int a = 0; a < 8; a++) if (t.farlands(x + 80 * Math.cos(a * Math.PI / 4), z + 80 * Math.sin(a * Math.PI / 4)) > 0) return false;
        if (TerraSteer.land(s.coast, x, z) > -0.18) return false;
        if (OceanFaction.near(x, z, 60) || OceanFaction.pitD(x, z) < OceanFaction.PIT_R + OceanFaction.PIT_E + 60 || Math.hypot(x - 2150, z + 1000) < 640) return false;   // the Ocean faction, the sky kingdom
        return !Sites.near(x, z, 30);
    }

    static int cellX(long h, int ci) { return ci * CELL + 30 + (int) ((h >>> 4) % (CELL - 60)); }
    static int cellZ(long h, int cj) { return cj * CELL + 30 + (int) ((h >>> 16) % (CELL - 60)); }

    /** {kind 0-7, x, z} of the landmark in cell (ci, cj), or null (previews / audits). */
    static int[] feature(Terrain t, int ci, int cj) {
        TerraSteer s = TerraHook.bySeed(t.seed);
        if (s == null) return null;
        s.ready();
        long h = hash(t.seed, ci, cj, 0x5EA);
        if ((h & 3) == 0) return null;
        int x = cellX(h, ci), z = cellZ(h, cj);
        return open(t, s, x, z) ? new int[]{(int) ((h >>> 28) % 8), x, z} : null;
    }

    static void paint(Terrain t, int bx, int bz, ChunkData data) {
        TerraSteer s = TerraHook.bySeed(t.seed);
        if (s == null) return;
        s.ready();
        Canvas cv = new Canvas(data, bx, bz);
        for (int ci = Math.floorDiv(bx - 60, CELL); ci <= Math.floorDiv(bx + 75, CELL); ci++)
            for (int cj = Math.floorDiv(bz - 60, CELL); cj <= Math.floorDiv(bz + 75, CELL); cj++) {
                long h = hash(t.seed, ci, cj, 0x5EA);
                if ((h & 3) == 0) continue;                                              // 3 cells in 4 have something
                int x = cellX(h, ci), z = cellZ(h, cj);
                if (!cv.touches(x - 50, z - 50, x + 50, z + 50) || !open(t, s, x, z)) continue;
                int floor = Math.min(Layout.SEA - 8, TerraHook.height(t.seed, x, z));
                long k = h >>> 28;
                switch ((int) (k % 8)) {
                    case 0 -> seaStack(cv, t, x, floor, z, k, false);
                    case 1 -> seaStack(cv, t, x, floor, z, k, true);
                    case 2 -> sunkenTower(cv, t, x, floor, z, k);
                    case 3 -> arch(cv, t, x, floor, z, k);
                    case 4 -> whaleFall(cv, t, x, floor, z, k);
                    case 5 -> wreckField(cv, t, x, floor, z, k);
                    case 6 -> ventGarden(cv, t, x, floor, z, k);
                    default -> kelpCathedral(cv, t, x, floor, z, k);
                }
            }
    }

    // ------------------------------------------------------------------ features

    static void seaStack(Canvas cv, Terrain t, int x, int floor, int z, long k, boolean lighthouse) {
        int top = Layout.SEA + 8 + (int) (k % 22);
        BlockData[] rock = {bd("minecraft:stone"), bd("minecraft:andesite"), bd("minecraft:tuff"), bd("minecraft:cobblestone")};
        BlockData grass = bd("minecraft:grass_block"), dirt = bd("minecraft:dirt"), calcite = bd("minecraft:calcite");
        for (int y = floor - 4; y <= top; y++) {
            double f = (double) (y - floor) / Math.max(1, top - floor);
            double r = 9.5 - 4.0 * f + 1.4 * Math.sin(y * 0.31 + k) + (y > top - 2 ? -0.6 : 0);
            for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
                double rr = Math.hypot(dx, dz) + 0.8 * Math.sin(Math.atan2(dz, dx) * 3 + k);
                if (rr > r) continue;
                long q = hash3(t.seed, x + dx, y, z + dz, 0x5E1);
                BlockData b = rock[(int) (q & 3)];
                if (y == top) b = grass; else if (y > top - 3) b = dirt;
                else if (y > Layout.SEA && rr > r - 1 && (q >>> 4 & 7) == 0) b = calcite;      // the gulls' streaks
                cv.set(x + dx, y, z + dz, b);
            }
        }
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++)            // AUDIT: roots down a sloping floor
            if (cv.inXZ(x + dx, z + dz) && cv.type(x + dx, floor - 4, z + dz).isSolid()) root(cv, x + dx, floor - 5, z + dz, rock[0]);
        if (lighthouse) lighthouse(cv, x, top + 1, z);
        else {                                                                           // a windswept tree
            for (int y = top + 1; y <= top + 5; y++) cv.set(x + (y - top) / 3, y, z, bd("minecraft:spruce_log"));
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 4; dy <= 7; dy++)
                if (Math.abs(dx) + Math.abs(dz) + Math.abs(dy - 5) <= 3) cv.air(x + 1 + dx, top + dy, z + dz, bd("minecraft:spruce_leaves[persistent=true]"));
        }
    }

    /** Rock from (x, y, z) down to the first solid block (at most 48): a feature's foot on a sloping sea floor. */
    static void root(Canvas cv, int x, int y, int z, BlockData b) {
        for (int k = 0; k < 48 && y > cv.minY && !cv.type(x, y, z).isSolid(); k++, y--) cv.set(x, y, z, b);
    }

    static void lighthouse(Canvas cv, int x, int y0, int z) {
        BlockData red = bd("minecraft:red_terracotta"), white = bd("minecraft:white_terracotta"), air = WorldGen.Blocks.AIR,
                glass = bd("minecraft:glass_pane"), lamp = bd("minecraft:redstone_lamp"), slab = bd("minecraft:stone_brick_slab[type=bottom]");
        int H = 24;
        for (int dy = 0; dy < H; dy++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double r = Math.hypot(dx, dz);
            double R = 3.4 - dy * 0.04;
            if (r > R) continue;
            boolean wall = r > R - 1.2;
            boolean broken = dy > 18 && (dx + dz + dy) % 4 == 0;
            cv.set(x + dx, y0 + dy, z + dz, !wall ? (dy % 6 == 0 ? slab : air) : broken ? air : (dy / 4) % 2 == 0 ? red : white);
        }
        for (int dy = 1; dy < H; dy++) cv.set(x, y0 + dy, z + 1, bd("minecraft:ladder[facing=north]"));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.hypot(dx, dz) > 2.5) continue;
            cv.set(x + dx, y0 + H, z + dz, slab);
            if (Math.abs(dx) == 2 || Math.abs(dz) == 2) cv.set(x + dx, y0 + H + 1, z + dz, glass);
        }
        cv.set(x, y0 + H + 1, z, lamp);
        cv.set(x, y0 + H + 3, z, bd("minecraft:lightning_rod"));
    }

    static void sunkenTower(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        BlockData brick = bd("minecraft:stone_bricks"), mossy = bd("minecraft:mossy_stone_bricks"), crack = bd("minecraft:cracked_stone_bricks"), water = WorldGen.Blocks.WATER;
        int top = Layout.SEA - 3 - (int) (k % 6);
        for (int y = floor - 2; y <= top; y++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 5.4) continue;
            boolean wall = r > 4.0;
            long q = hash3(t.seed, x + dx, y, z + dz, 0x5E3);
            double broken = (double) (y - floor) / Math.max(1, top - floor);
            if (wall && (q & 255) < broken * broken * 140) continue;                    // crumbles toward the top
            cv.set(x + dx, y, z + dz, !wall ? (y == floor ? brick : water) : (q & 3) == 0 ? mossy : (q & 3) == 1 ? crack : brick);
        }
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
            if (Math.hypot(dx, dz) <= 5.4 && cv.inXZ(x + dx, z + dz)) root(cv, x + dx, floor - 3, z + dz, brick);
        cv.set(x, floor + 1, z, bd("minecraft:chest[facing=south,waterlogged=true]"));
        for (int y = floor + 1; y < top - 2; y += 7) cv.set(x + 3, y, z, bd("minecraft:sea_lantern"));
    }

    static void arch(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        double ang = (k % 180) * Math.PI / 180;
        double span = 26 + (k % 12), height = Layout.SEA + 14 - floor;
        BlockData[] rock = {bd("minecraft:stone"), bd("minecraft:andesite"), bd("minecraft:diorite"), bd("minecraft:tuff")};
        for (int i = -80; i <= 80; i++) {
            double a = i / 80.0 * Math.PI / 2;                                           // -90..90 degrees along the arch
            double along = Math.sin(a) * span / 2, up = Math.cos(a) * height;
            double thick = 3.6 + 2.5 * (1 - Math.cos(a));
            int cx = x + (int) Math.round(Math.cos(ang) * along), cz = z + (int) Math.round(Math.sin(ang) * along), cy = floor + (int) Math.round(up);
            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) for (int dy = -4; dy <= 4; dy++) {
                if (dx * dx + dz * dz + dy * dy * 2 > thick * thick) continue;
                long q = hash3(t.seed, cx + dx, cy + dy, cz + dz, 0x5E4);
                cv.set(cx + dx, cy + dy, cz + dz, rock[(int) (q & 3)]);
            }
        }
        for (int dy = 0; dy < 4; dy++) for (int s = -1; s <= 1; s += 2) {               // its feet down into the floor
            int fx = x + (int) Math.round(Math.cos(ang) * span / 2 * s), fz = z + (int) Math.round(Math.sin(ang) * span / 2 * s);
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) if (dx * dx + dz * dz <= 25) {
                cv.set(fx + dx, floor - dy, fz + dz, rock[0]);
                if (dy == 3 && cv.inXZ(fx + dx, fz + dz)) root(cv, fx + dx, floor - 4, fz + dz, rock[0]);
            }
        }
    }

    /** AUDIT: the sea floor under one column (Terraform's ground). Features used the floor at their middle for 50 blocks
     *  round it, so on a slope the whale's spine, the wreck's planks and the corals hung in the water. */
    static int g(Terrain t, int x, int z) { return Math.min(Layout.SEA - 8, TerraHook.height(t.seed, x, z)); }

    static void whaleFall(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        BlockData bone = bd("minecraft:bone_block");
        double ang = (k % 360) * Math.PI / 180;
        double ca = Math.cos(ang), sa = Math.sin(ang);
        for (int i = -24; i <= 24; i++) {                                                // the spine
            int sx = x + (int) Math.round(ca * i), sz = z + (int) Math.round(sa * i);
            if (!cv.touches(sx - 8, sz - 8, sx + 8, sz + 8)) continue;
            int gs = g(t, sx, sz);
            for (int y = gs + 1; y >= gs - 1; y--) cv.set(sx, y, sz, bone);      // laid in the sand (and joined across slopes)
            cv.set(x + (int) Math.round(ca * (i - 1)), gs + 1, sz, bone);
            if (i % 3 == 0 && Math.abs(i) < 16) for (int s = -1; s <= 1; s += 2) {        // ribs curving up and out (rooted at the spine)
                // AUDIT: drawn as a face-connected line (single rounded points only touched at corners: lone bones in the water),
                // and the tip runs down into the sand
                int px = sx, py = gs + 1, pz = sz;
                for (int r = 1; r <= 7; r++) {
                    double up = Math.sin(r / 7.0 * Math.PI) * 6;
                    int qx = sx + (int) Math.round(-sa * r * s), qy = gs + 1 + (int) Math.round(up), qz = sz + (int) Math.round(ca * r * s);
                    while (px != qx || py != qy || pz != qz) {
                        if (px != qx) px += Integer.signum(qx - px); else if (pz != qz) pz += Integer.signum(qz - pz); else py += Integer.signum(qy - py);
                        cv.set(px, py, pz, bone);
                    }
                }
                if (cv.inXZ(px, pz)) for (int y = py - 1; y > py - 8 && y > cv.minY && !cv.type(px, y, pz).isSolid(); y--) cv.set(px, y, pz, bone);
            }
        }
        int kx = x + (int) Math.round(ca * 28), kz = z + (int) Math.round(sa * 28);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -3; dz <= 3; dz++) {                   // the skull, sat in the sand
            if (!cv.inXZ(kx + dx, kz + dz)) continue;
            int gk = g(t, kx + dx, kz + dz);
            for (int dy = -1; dy <= 3; dy++) if (dx * dx / 16.0 + dz * dz / 9.0 + (dy - 1) * (dy - 1) / 4.0 <= 1) cv.set(kx + dx, gk + dy, kz + dz, bone);
        }
        String[] coral = {"tube", "brain", "bubble", "fire", "horn"};
        for (int n = 0; n < 40; n++) {
            long q = hash(t.seed, x + n, z, 0x5E5);
            int px = x + (int) (q % 30) - 15, pz = z + (int) ((q >>> 8) % 30) - 15;
            if (!cv.inXZ(px, pz)) continue;
            int gc = g(t, px, pz);
            cv.set(px, gc + 1, pz, bd("minecraft:" + coral[(int) ((q >>> 16) % 5)] + "_coral_block"));
            cv.set(px, gc + 2, pz, bd("minecraft:" + coral[(int) ((q >>> 20) % 5)] + "_coral_fan"));
        }
    }

    static void wreckField(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        BlockData plank = bd("minecraft:dark_oak_planks"), log = bd("minecraft:stripped_dark_oak_log[axis=y]"), barrel = bd("minecraft:barrel[facing=up]"),
                stairs = bd("minecraft:dark_oak_stairs[facing=east,waterlogged=true]"), slab = bd("minecraft:dark_oak_slab[type=bottom,waterlogged=true]");
        // a broken hull lying on its side: each frame a face-connected ring (lone corner-touching planks floated) on the
        // lowest sand under it, the planks under it run down into the sand
        for (int i = -14; i <= 14; i++) {
            if (!cv.touches(x + i, z - 6, x + i, z + 6)) continue;
            double r = 5 - Math.abs(i) * 0.18;
            int base = Integer.MAX_VALUE;
            for (int dz = -6; dz <= 6; dz++) base = Math.min(base, g(t, x + i, z + dz));
            int pz = z + (int) Math.round(r), py = base + 1;
            for (int a = 0; a <= 180; a += 6) {
                int qy = base + 1 + (int) Math.round(Math.sin(Math.toRadians(a)) * r), qz = z + (int) Math.round(Math.cos(Math.toRadians(a)) * r);
                while (pz != qz || py != qy) {
                    if (py != qy) py += Integer.signum(qy - py); else pz += Integer.signum(qz - pz);
                    long q = hash3(t.seed, x + i, py, pz, 0x5E6);
                    if ((q & 15) == 0 && py > base + 2 && Math.abs(i) > 3) continue;          // a few holes high up only
                    cv.set(x + i, py, pz, plank);
                }
            }
            for (int dz : new int[]{(int) Math.round(r), -(int) Math.round(r)})
                if (cv.inXZ(x + i, z + dz)) for (int y = base; y > base - 8 && y > cv.minY && !cv.type(x + i, y, z + dz).isSolid(); y--) cv.set(x + i, y, z + dz, plank);
        }
        int gm = g(t, x + 3, z + 2);
        for (int y = gm + 1; y < Math.min(Layout.SEA - 2, gm + 18); y++) cv.set(x + 3, y, z + 2, log);   // the broken mast
        for (int n = 0; n < 30; n++) {
            long q = hash(t.seed, x - n, z + n, 0x5E7);
            int px = x + (int) (q % 50) - 25, pz = z + (int) ((q >>> 8) % 50) - 25;
            int kind = (int) ((q >>> 16) % 4);
            if (cv.inXZ(px, pz)) cv.set(px, g(t, px, pz) + 1, pz, kind == 0 ? barrel : kind == 1 ? stairs : slab);
        }
        if (cv.inXZ(x, z)) cv.set(x, g(t, x, z) + 1, z, bd("minecraft:chest[facing=north,waterlogged=true]"));
    }

    static void ventGarden(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        for (int n = 0; n < 9; n++) {
            long q = hash(t.seed, x, z + n, 0x5E8);
            int px = x + (int) (q % 26) - 13, pz = z + (int) ((q >>> 8) % 26) - 13;
            floor = g(t, px, pz);
            cv.set(px, floor, pz, bd("minecraft:magma_block"));
            for (int y = floor + 1; y < Layout.SEA; y++) cv.set(px, y, pz, bd("minecraft:bubble_column[drag=true]"));
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                cv.set(px + o[0], floor, pz + o[1], bd("minecraft:basalt"));
                cv.set(px + o[0], floor + 1, pz + o[1], (q >>> 20 & 1) == 0 ? bd("minecraft:sea_pickle[pickles=3,waterlogged=true]") : bd("minecraft:tube_coral"));
            }
            cv.set(px + 2, floor, pz + 2, bd("minecraft:sea_lantern"));
        }
    }

    static void kelpCathedral(Canvas cv, Terrain t, int x, int floor, int z, long k) {
        BlockData kelp = bd("minecraft:kelp_plant"), kelpTop = bd("minecraft:kelp"), pillar = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine");
        for (int dx = -28; dx <= 28; dx++) for (int dz = -28; dz <= 28; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 28 || r < 9) continue;
            long q = hash(t.seed, x + dx, z + dz, 0x5E9);
            if ((q & 3) != 0) continue;
            int px = x + dx, pz = z + dz;
            if (!cv.inXZ(px, pz)) continue;
            int g = cv.top(px, pz);
            if (g >= Layout.SEA - 3 || cv.type(px, g + 1, pz) != Material.WATER) continue;
            int y = g + 1;
            for (; y < Layout.SEA - 1; y++) cv.set(px, y, pz, kelp);
            cv.set(px, y, pz, kelpTop);
        }
        for (int n = 0; n < 8; n++) {                                                    // the sunken ring of columns in the clearing
            double a = n * Math.PI / 4;
            int px = x + (int) Math.round(Math.cos(a) * 6), pz = z + (int) Math.round(Math.sin(a) * 6);
            int ht = 4 + (int) (hash(t.seed, px, pz, 0x5EA) % 7);
            if (!cv.inXZ(px, pz)) continue;
            int gp = g(t, px, pz);                                                      // AUDIT: on its own sand (they hung on slopes)
            for (int y = gp - 3; y <= gp + ht; y++) cv.set(px, y, pz, y == gp + ht ? dark : pillar);
        }
        if (cv.inXZ(x, z)) { int gc = g(t, x, z); cv.set(x, gc, z, pillar); cv.set(x, gc + 1, z, bd("minecraft:conduit[waterlogged=true]")); }
    }
}
