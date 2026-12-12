package net.faultlinesmp.world;

import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * Generated buildings: the three Deep Desert pyramids (a three-floor maze over an abandoned Egyptian underworld),
 * the rare dungeons (only in the 10 Faultline biomes, mostly trial spawners), the five admin-block cores, the sky
 * isles (+ the stair tower and bridges), the illager cities and the abandoned villages of the Deep Forest.
 * Pure functions of the seed and position, like the rest of the generator.
 */
final class Structures {
    private Structures() {}

    static void paint(Terrain t, int bx, int bz, Terrain.Col[] cols, ChunkData data) {
        Canvas cv = new Canvas(data, bx, bz);
        // 2.0 rework: the pyramids, dungeons, illager cities and abandoned villages are gone (Terraform's own structures)
        skyIsles(cv, t);
        Shrines.paint(cv, t);                    // 2.0 rework: five unique shrines (Shrines.java)
    }

    // ================================================================== PYRAMIDS

    static final int PH = 70;            // half size of the base (141 wide)
    static final int PYR_H = 70;
    static final int[] FLOORS = {1, 9, 17};  // maze floors (y above the base)
    static final int CELL = 4;           // maze cell = 3 corridor + 1 wall

    static int pyramidBase(Terrain t, int i) { return t.column(Layout.PYRAMIDS[i][0], Layout.PYRAMIDS[i][1]).surface; }

    /** The pyramid's whole box incl. the underworld below it (for protection). */
    static int[] pyramidBox(Terrain t, int i) {
        int x = Layout.PYRAMIDS[i][0], z = Layout.PYRAMIDS[i][1], y = pyramidBase(t, i);
        return new int[]{x - PH - 2, y - 70, z - PH - 2, x + PH + 2, y + PYR_H + 2, z + PH + 2};
    }

    /** Maze walls per floor: walls[f][cx][cz] = this cell's east / south walls (bit 1 east, bit 2 south), from a DFS. */
    static int[][][] maze(long seed, int pyr) {
        long key = seed * 31 + pyr;
        return MAZE_CACHE.computeIfAbsent(key, k -> {
            int[][][] out = new int[FLOORS.length][][];
            for (int f = 0; f < FLOORS.length; f++) {
                int half = PH - 4 - FLOORS[f];            // inside the outer wall at that height
                int n = Math.max(3, (2 * half) / CELL);
                int[][] w = new int[n][n];
                for (int[] row : w) Arrays.fill(row, 3);
                boolean[][] seen = new boolean[n][n];
                Random r = new Random(seed ^ (pyr * 7919L) ^ (f * 104729L));
                Deque<int[]> st = new ArrayDeque<>();
                st.push(new int[]{n / 2, n / 2}); seen[n / 2][n / 2] = true;
                while (!st.isEmpty()) {
                    int[] c = st.peek();
                    List<int[]> nb = new ArrayList<>();
                    int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    for (int[] d : dirs) { int a = c[0] + d[0], b = c[1] + d[1]; if (a >= 0 && b >= 0 && a < n && b < n && !seen[a][b]) nb.add(new int[]{a, b}); }
                    if (nb.isEmpty()) { st.pop(); continue; }
                    int[] nx = nb.get(r.nextInt(nb.size()));
                    if (nx[0] > c[0]) w[c[0]][c[1]] &= ~1; else if (nx[0] < c[0]) w[nx[0]][nx[1]] &= ~1;
                    else if (nx[1] > c[1]) w[c[0]][c[1]] &= ~2; else w[nx[0]][nx[1]] &= ~2;
                    seen[nx[0]][nx[1]] = true; st.push(nx);
                }
                // a few extra openings (loops) so it isn't one long corridor
                for (int q = 0; q < n * n / 9; q++) { int a = r.nextInt(n), b = r.nextInt(n); w[a][b] &= ~(1 << r.nextInt(2)); }
                out[f] = w;
            }
            return out;
        });
    }
    private static final Map<Long, int[][][]> MAZE_CACHE = new ConcurrentHashMap<>();

    static void pyramid(Canvas cv, Terrain t, int i) {
        int px = Layout.PYRAMIDS[i][0], pz = Layout.PYRAMIDS[i][1];
        if (!cv.touches(px - PH - 4, pz - PH - 4, px + PH + 4, pz + PH + 4)) return;
        int y0 = pyramidBase(t, i);
        int[][][] mz = maze(t.seed, i);
        BlockData smooth = bd("minecraft:smooth_sandstone"), cut = bd("minecraft:cut_sandstone"), chis = bd("minecraft:chiseled_sandstone"),
                ss = bd("minecraft:sandstone"), air = WorldGen.Blocks.CAVE_AIR, terra = bd("minecraft:orange_terracotta"),
                gold = bd("minecraft:gold_block"), floorB = bd("minecraft:smooth_sandstone"), lamp = bd("minecraft:sea_lantern");
        String[] glyph = {"minecraft:orange_glazed_terracotta", "minecraft:blue_glazed_terracotta", "minecraft:cyan_glazed_terracotta", "minecraft:light_blue_glazed_terracotta"};
        for (int x = Math.max(cv.bx, px - PH - 3); x <= Math.min(cv.bx + 15, px + PH + 3); x++)
            for (int z = Math.max(cv.bz, pz - PH - 3); z <= Math.min(cv.bz + 15, pz + PH + 3); z++) {
                int dx = x - px, dz = z - pz, e = Math.max(Math.abs(dx), Math.abs(dz));
                if (e > PH) continue;
                int ground = t.column(x, z).surface;
                // foundation down to the ground, the whole body solid first, then hollowed out
                cv.column(x, z, Math.min(ground, y0) - 3, y0, ss);
                int top = y0 + (PH - e);                           // a stepped pyramid: 1 up per 1 in
                if (top > y0 + PYR_H) top = y0 + PYR_H;
                for (int y = y0 + 1; y <= top; y++) {
                    BlockData b = (y - y0) % 10 == 0 ? cut : (y - y0) % 10 == 5 && e == PH - (y - y0) ? terra : smooth;
                    cv.set(x, y, z, b);
                }
                if (e == PH - (top - y0) && (top - y0) % 10 == 0) cv.set(x, top, z, chis);
                if (top >= y0 + PYR_H - 1 && e <= 1) cv.set(x, top, z, gold);   // the gold capstone
                // the maze floors
                for (int f = 0; f < FLOORS.length; f++) {
                    int fy = y0 + FLOORS[f];
                    int half = PH - 4 - FLOORS[f];
                    if (e > half) continue;
                    int n = mz[f].length, ox = px - (n * CELL) / 2, oz = pz - (n * CELL) / 2;
                    int gx = x - ox, gz = z - oz;
                    if (gx < 0 || gz < 0 || gx >= n * CELL || gz >= n * CELL) continue;
                    int cxi = gx / CELL, czi = gz / CELL, ix = gx % CELL, iz = gz % CELL;
                    boolean wall = ix == CELL - 1 && ((mz[f][cxi][czi] & 1) != 0 || iz == CELL - 1)
                            || iz == CELL - 1 && ((mz[f][cxi][czi] & 2) != 0 || ix == CELL - 1);
                    cv.set(x, fy, z, floorB);
                    for (int y = fy + 1; y <= fy + 5; y++) {
                        if (y == fy + 5) { cv.set(x, y, z, cut); continue; }
                        if (wall) {
                            long hh = hash3(t.seed, x, y, z, 0x9A1);
                            cv.set(x, y, z, y == fy + 3 && (hh & 7) == 0 ? bd(glyph[(int) ((hh >>> 3) & 3)]) : y == fy + 2 && (hh & 31) == 1 ? chis : cut);
                        } else cv.set(x, y, z, air);
                    }
                    if (!wall && ix == 1 && iz == 1) {
                        long hh = hash(t.seed ^ f, cxi, czi, 0x9A2 + i);
                        int r = (int) (hh & 255);
                        if (r < 6) cv.set(x, fy + 1, z, bd("minecraft:chest[facing=north]"));
                        else if (r < 9) cv.set(x, fy + 1, z, bd("minecraft:spawner"));
                        else if (r < 22) cv.set(x, fy + 1, z, bd("minecraft:decorated_pot"));
                        else if (r < 30) cv.set(x, fy + 1, z, bd("minecraft:skeleton_skull[rotation=" + (hh >>> 8 & 15) + "]"));
                        else if (r < 34) cv.set(x, fy + 4, z, lamp);
                        else if (r < 40) cv.set(x, fy + 1, z, bd("minecraft:cobweb"));
                    }
                    // stairs up / down in the middle cell (the centre is always open)
                    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) for (int y = fy + 1; y <= fy + 5; y++) cv.set(x, y, z, air);
                }
                // the entrance: a grand doorway in the north face down a corridor to the first floor
                if (Math.abs(dx) <= 2 && dz < 0 && dz >= -PH) {
                    for (int y = y0 + 2; y <= y0 + 6; y++) cv.set(x, y, z, (Math.abs(dx) == 2 || y == y0 + 6) && dz < -PH + 5 ? chis : air);
                    if (dz >= -PH + 5 && dz < -(PH - 4 - FLOORS[0])) for (int y = y0 + 2; y <= y0 + 5; y++) cv.set(x, y, z, Math.abs(dx) == 2 ? cut : air);
                    cv.set(x, y0 + 1, z, floorB);
                }
                // the stairwell in the centre between floors and down to the underworld
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    for (int y = y0 - 52; y <= y0 + FLOORS[FLOORS.length - 1] + 4; y++) cv.set(x, y, z, air);
                    // a ladder on the north side of the well all the way down
                    if (dz == -1 && dx == 0) for (int y = y0 - 52; y <= y0 + FLOORS[FLOORS.length - 1] + 4; y++) cv.set(x, y, z, bd("minecraft:ladder[facing=south]"));
                }
                if (Math.abs(dx) == 2 && Math.abs(dz) <= 2 || Math.abs(dz) == 2 && Math.abs(dx) <= 2)
                    for (int y = y0 - 52; y <= y0; y++) cv.set(x, y, z, cut);              // the well's lining
                if (dx == 0 && dz == -2) for (int y = y0; y <= y0 + FLOORS[FLOORS.length - 1] + 4; y++) cv.set(x, y, z, cut);   // round 7: the ladder's wall through the rooms
            }
        underworld(cv, t, i, px, pz, y0 - 55);
    }

    /** Under each pyramid: a great dark chamber with abandoned Egyptian houses, spawners, trial spawners and vaults. */
    static void underworld(Canvas cv, Terrain t, int i, int px, int pz, int fy) {
        int R = 56, H = 26;
        if (!cv.touches(px - R, pz - R, px + R, pz + R)) return;
        BlockData air = WorldGen.Blocks.CAVE_AIR, sand = bd("minecraft:smooth_sandstone"), cut = bd("minecraft:cut_sandstone");
        for (int x = Math.max(cv.bx, px - R); x <= Math.min(cv.bx + 15, px + R); x++)
            for (int z = Math.max(cv.bz, pz - R); z <= Math.min(cv.bz + 15, pz + R); z++) {
                double d = Layout.dist(x, z, px, pz) / R;
                if (d > 1) continue;
                int ceil = fy + (int) (H * Math.sqrt(1 - d * d)) + 2;
                cv.set(x, fy, z, sand);
                for (int y = fy + 1; y <= ceil; y++) cv.set(x, y, z, air);
                cv.set(x, ceil + 1, z, bd("minecraft:sandstone"));
                if (d > 0.96) for (int y = fy; y <= ceil; y++) cv.set(x, y, z, cut);
                // pillars in a ring
                double a = Math.atan2(z - pz, x - px);
                if (Math.abs(d - 0.8) < 0.035 && Math.abs(Math.sin(a * 6)) < 0.08) for (int y = fy + 1; y <= ceil; y++) cv.set(x, y, z, bd("minecraft:chiseled_sandstone"));
            }
        // abandoned houses round the edge
        for (int k = 0; k < 8; k++) {
            double a = k / 8.0 * Math.PI * 2 + 0.3;
            int hx = px + (int) (Math.cos(a) * 34) - 4, hz = pz + (int) (Math.sin(a) * 34) - 4;
            egyptHouse(cv, t, hx, fy + 1, hz, hash(t.seed, i, k, 0xE91));
        }
        // the obelisk in the middle, trial spawners and vaults round it
        for (int y = fy + 1; y < fy + 18; y++) {
            int w = y < fy + 3 ? 2 : 1;
            for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) cv.set(px + dx + 6, y, pz + dz, bd(y > fy + 15 ? "minecraft:gold_block" : "minecraft:chiseled_sandstone"));
        }
        int[][] ts = {{-14, -14}, {14, -14}, {-14, 14}, {14, 14}, {0, -22}, {0, 22}};
        for (int[] p : ts) { cv.set(px + p[0], fy + 1, pz + p[1], bd("minecraft:trial_spawner")); cv.set(px + p[0], fy, pz + p[1], bd("minecraft:chiseled_tuff")); }
        cv.set(px - 4, fy + 1, pz, bd("minecraft:vault[facing=east]"));
        cv.set(px + 16, fy + 1, pz, bd("minecraft:vault[facing=west]"));
        cv.set(px - 20, fy + 1, pz - 6, bd("minecraft:spawner"));
        cv.set(px + 20, fy + 1, pz + 6, bd("minecraft:spawner"));
    }

    static void egyptHouse(Canvas cv, Terrain t, int x, int y, int z, long h) {
        int w = 8, l = 8, H = 5;
        for (int dx = 0; dx < w; dx++) for (int dz = 0; dz < l; dz++) for (int dy = 0; dy <= H; dy++) {
            boolean edge = dx == 0 || dz == 0 || dx == w - 1 || dz == l - 1;
            long hh = hash3(h, x + dx, y + dy, z + dz, 0xE92);
            BlockData b;
            if (dy == H) b = (hh & 7) == 0 ? WorldGen.Blocks.CAVE_AIR : bd("minecraft:smooth_sandstone_slab");
            else if (edge) b = (hh & 15) == 0 && dy > 1 ? WorldGen.Blocks.CAVE_AIR : bd(dy == 0 ? "minecraft:cut_sandstone" : "minecraft:sandstone");
            else b = WorldGen.Blocks.CAVE_AIR;
            cv.set(x + dx, y + dy, z + dz, b);
        }
        for (int dy = 0; dy < 3; dy++) cv.set(x + w / 2, y + dy, z, WorldGen.Blocks.CAVE_AIR);
        cv.set(x + 1, y, z + l - 2, bd("minecraft:chest[facing=north]"));
        cv.set(x + w - 2, y, z + 1, bd("minecraft:decorated_pot"));
        cv.set(x + w - 2, y, z + l - 2, bd("minecraft:cobweb"));
    }

    static boolean inPyramid(Terrain t, int x, int y, int z) {
        for (int i = 0; i < Layout.PYRAMIDS.length; i++) {
            // the cheap x/z test first: this runs for every block broken / placed / blown up on the server
            if (Math.abs(x - Layout.PYRAMIDS[i][0]) > PH + 2 || Math.abs(z - Layout.PYRAMIDS[i][1]) > PH + 2) continue;
            int[] b = pyramidBox(t, i);
            if (y >= b[1] && y <= b[4]) return true;
        }
        return false;
    }

    // ================================================================== DUNGEONS

    static final int DUNGEON_CELL = 336;

    /** A dungeon's anchor (x, y, z) in its cell, or null. Only in the 10 Faultline biomes; about 1 in 3 cells. */
    static int[] dungeonAt(Terrain t, int ci, int cj) {
        long h = hash(t.seed, ci, cj, 0xD6E);
        if ((h & 255) > 85) return null;
        int x = ci * DUNGEON_CELL + 40 + (int) ((h >>> 8) % (DUNGEON_CELL - 80)), z = cj * DUNGEON_CELL + 40 + (int) ((h >>> 20) % (DUNGEON_CELL - 80));
        if (Math.hypot(x, z) > Layout.BORDER - 60) return null;
        Terrain.Col c = t.column(x, z);
        if (!c.biome.faultlineTen()) return null;
        if (Sites.near(x, z, 80)) return null;
        for (int[] p : Layout.PYRAMIDS) if (Layout.dist(x, z, p[0], p[1]) < 140) return null;
        int y;
        if (c.sea) {
            if (c.abyssTop == Integer.MIN_VALUE || c.surface - c.abyssTop < 40) return null;
            y = c.abyssTop + 12;                      // in the crust between the abyss and the sea floor
        } else y = c.surface - 38 - (int) ((h >>> 32) % 30);
        return new int[]{x, y, z, (int) ((h >>> 40) & 0xFFFF)};
    }

    static void dungeons(Canvas cv, Terrain t) {
        int R = 30;
        int c0 = Math.floorDiv(cv.bx - R, DUNGEON_CELL), c1 = Math.floorDiv(cv.bx + 15 + R, DUNGEON_CELL);
        int d0 = Math.floorDiv(cv.bz - R, DUNGEON_CELL), d1 = Math.floorDiv(cv.bz + 15 + R, DUNGEON_CELL);
        for (int ci = c0; ci <= c1; ci++) for (int cj = d0; cj <= d1; cj++) {
            int[] p = dungeonAt(t, ci, cj);
            if (p == null || !cv.touches(p[0] - R, p[2] - R, p[0] + R, p[2] + R)) continue;
            dungeon(cv, t, p[0], p[1], p[2], p[3]);
        }
    }

    /** Spawner spots of a dungeon (relative), the same list the runtime uses to set their mobs. */
    static final int[][] DUNGEON_TRIALS = {{0, 0}, {-17, 0}, {17, 0}, {0, -17}};
    static final int[][] DUNGEON_SPAWNERS = {{0, 17}};

    static void dungeon(Canvas cv, Terrain t, int x, int y, int z, int v) {
        BlockData air = WorldGen.Blocks.CAVE_AIR, wall = bd("minecraft:tuff_bricks"), floor = bd("minecraft:polished_tuff"),
                trim = bd("minecraft:chiseled_tuff_bricks"), copper = bd("minecraft:waxed_oxidized_cut_copper"), bulb = bd("minecraft:waxed_copper_bulb[lit=true]");
        // the hall + four rooms joined by corridors (a plus shape)
        int[][] rooms = {{0, 0, 8}, {-17, 0, 5}, {17, 0, 5}, {0, -17, 5}, {0, 17, 5}};
        for (int[] r : rooms) {
            int rx = x + r[0], rz = z + r[1], s = r[2], H = s == 8 ? 8 : 6;
            for (int dx = -s - 1; dx <= s + 1; dx++) for (int dz = -s - 1; dz <= s + 1; dz++) for (int dy = -1; dy <= H + 1; dy++) {
                boolean shell = Math.abs(dx) == s + 1 || Math.abs(dz) == s + 1 || dy == -1 || dy == H + 1;
                BlockData b = shell ? (dy == -1 ? floor : (dy == H + 1 ? copper : (Math.abs(dx) == s + 1 && Math.abs(dz) == s + 1 ? trim : wall))) : air;
                cv.set(rx + dx, y + dy, rz + dz, b);
            }
            for (int k : new int[]{-s + 1, s - 1}) for (int k2 : new int[]{-s + 1, s - 1}) cv.set(rx + k, y + H, rz + k2, bulb);
        }
        for (int a = -12; a <= 12; a++) for (int w = -1; w <= 1; w++) for (int dy = 0; dy <= 3; dy++) {
            cv.set(x + a, y + dy, z + w, air); cv.set(x + w, y + dy, z + a, air);
        }
        for (int[] p : DUNGEON_TRIALS) { cv.set(x + p[0], y, z + p[1], bd("minecraft:trial_spawner")); }
        for (int[] p : DUNGEON_SPAWNERS) cv.set(x + p[0], y, z + p[1], bd("minecraft:spawner"));
        cv.set(x + 3, y, z + 3, bd("minecraft:vault[facing=north]"));
        cv.set(x - 3, y, z - 3, bd("minecraft:chest[facing=south]"));
        cv.set(x + 17 + 3, y, z + 3, bd("minecraft:chest[facing=west]"));
        cv.set(x - 3, y, z + 17 - 3, bd("minecraft:decorated_pot"));
        // a shaft up to the surface so it can be found (a cracked well head with a ladder)
        if ((v & 1) == 0) {
            int sx = x + 17, sz = z;
            int top = t.column(sx, sz).surface;
            for (int yy = y; yy <= top + 1; yy++) {
                cv.set(sx, yy, sz + 2, bd("minecraft:ladder[facing=north]"));
                cv.set(sx, yy, sz + 3, wall);
                cv.set(sx + 1, yy, sz + 2, wall); cv.set(sx - 1, yy, sz + 2, wall);
            }
            cv.set(sx, top + 1, sz + 1, bd("minecraft:mossy_stone_bricks"));
        }
    }

    // ================================================================== ADMIN CORES

    static int coreBase(Terrain t, Layout.Core c) { Shrines.Placed p = Shrines.of(t, c.faction()); return p != null ? p.y() : c.y(); }

    /**
     * A faction's SHRINE: an open temple of the faction's own stone on a stepped plinth, a colonnade, four corner towers,
     * a rose window, a stepped roof with a lantern, and on the altar in the middle THE admin block: one command block,
     * nothing else (2.0 round 7: the old shrine was a bedrock cube full of command / jigsaw / structure blocks).
     */
    static void core(Canvas cv, Terrain t, Layout.Core c) {
        int O = 11;
        if (!cv.touches(c.x() - O - 8, c.z() - O - 8, c.x() + O + 8, c.z() + O + 8)) return;
        int y = coreBase(t, c), F = y + 2;
        String[] th = theme(c.faction());
        BlockData wall = bd(th[0]), trim = bd(th[1]), roof = bd(th[2]), lamp = bd(th[4]), glass = bd(th[5]), cloth = bd(th[6]), air = WorldGen.Blocks.AIR;
        BlockData stairN = bd(th[3] + "[facing=north]"), hang = bd(th[4] + "[hanging=true]"), glow = bd("minecraft:sea_lantern");
        boolean cold = c.faction().equals("ice") || c.faction().equals("fibers");
        if (c.y() != 0 && c.faction().equals("sky")) skyIsland(cv, t, c.x(), c.z(), y - 1, O + 9, 0x51C);
        for (int dx = -O - 4; dx <= O + 4; dx++) for (int dz = -O - 4; dz <= O + 4; dz++) {
            int x = c.x() + dx, z = c.z() + dz;
            if (!cv.inXZ(x, z)) continue;
            int ax = Math.abs(dx), az = Math.abs(dz), r = Math.max(ax, az);
            boolean door = ax <= 2 && dz > 0;
            cv.column(x, z, y, F + 24, air);
            if (c.y() == 0) cv.column(x, z, y - 9, y - 1, wall);                       // footing down into the slope
            else cv.column(x, z, y - 2, y - 1, wall);
            // ---- the plinth: three steps up, real stairs in front of the doorway
            if (r == O + 4) { if (door) cv.set(x, y, z, stairN); continue; }
            if (r == O + 3) {
                cv.set(x, y, z, trim);
                if (door) cv.set(x, y + 1, z, stairN);
                else if (ax == 4 && dz > 0) { cv.set(x, y + 1, z, trim); cv.set(x, y + 2, z, bd(cold ? "minecraft:soul_campfire" : "minecraft:campfire")); }   // braziers
                continue;
            }
            cv.set(x, y, z, wall); cv.set(x, y + 1, z, r == O + 2 ? trim : wall);
            if (r == O + 2) { if (door) cv.set(x, F, z, stairN); else if ((ax + az) % 5 == 0) cv.set(x, F, z, lamp); continue; }
            // ---- the floor: a ring of the faction's glass lit from below, diagonals of trim
            boolean ring = Math.abs(Math.hypot(dx, dz) - 7.5) < 0.6;
            if (ring) { cv.set(x, F - 1, z, glow); cv.set(x, F, z, glass); }
            else cv.set(x, F, z, r == O + 1 || ax == az || r == O ? trim : (dx + dz & 1) == 0 ? wall : roof);
            // ---- corner towers
            if (ax >= O - 1 && az >= O - 1) {
                for (int dy = 1; dy <= 15; dy++) cv.set(x, F + dy, z, dy % 5 == 0 ? trim : ax == O && az == O && dy % 5 == 3 ? glass : wall);
                if (ax == O && az == O) { cv.set(x, F + 16, z, trim); cv.set(x, F + 17, z, lamp); }
                else if ((ax + az & 1) == 1) cv.set(x, F + 16, z, trim);              // battlements
                continue;
            }
            if (r == O + 1) continue;                                                    // the walk round the colonnade
            if (r == O) {
                int along = ax == O ? az : ax;
                boolean column = along % 4 == 3;
                if (column) { for (int dy = 1; dy <= 9; dy++) cv.set(x, F + dy, z, dy == 1 || dy == 9 ? trim : wall); }
                else if (dz == -O) {                                                    // the back wall and its rose window
                    for (int dy = 1; dy <= 9; dy++) cv.set(x, F + dy, z, Math.hypot(dx, dy - 5.5) < 3.2 ? (Math.hypot(dx, dy - 5.5) < 1 ? glow : glass) : dy == 9 ? trim : wall);
                } else if (!door) {
                    cv.set(x, F + 1, z, wall);                                          // a low wall between the columns
                    cv.set(x, F + 9, z, trim);
                    if (along % 4 != 1) cv.set(x, F + 8, z, trim);                      // the arch's shoulders
                } else { cv.set(x, F + 9, z, trim); if (ax == 2) cv.set(x, F + 8, z, trim); }
            }
            // ---- inside: four pillars, hanging lamps
            if (ax == 5 && az == 5) for (int dy = 1; dy <= 10; dy++) cv.set(x, F + dy, z, dy == 1 || dy == 10 ? trim : dy == 5 ? glass : wall);
            if (r < O && (ax == 5 && az == 0 || ax == 0 && az == 5)) cv.set(x, F + 10, z, hang);
            // ---- the entablature and the ceiling
            if (r == O) { cv.set(x, F + 10, z, trim); cv.set(x, F + 11, z, wall); }
            else cv.set(x, F + 11, z, roof);
        }
        // the entablature overhangs the walk
        for (int dx = -O - 1; dx <= O + 1; dx++) for (int dz = -O - 1; dz <= O + 1; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            if (Math.max(ax, az) == O + 1 && !(ax >= O - 1 && az >= O - 1)) cv.set(c.x() + dx, F + 11, c.z() + dz, trim);
        }
        // the stepped roof and its lantern
        int top = F + 11;
        for (int k = 0; k <= 6; k++) {
            int hs = O - 1 - k * 2;
            if (hs < 1) break;
            top = F + 12 + k;
            for (int dx = -hs; dx <= hs; dx++) for (int dz = -hs; dz <= hs; dz++) {
                boolean rim = Math.abs(dx) == hs || Math.abs(dz) == hs;
                cv.set(c.x() + dx, top, c.z() + dz, rim && (dx + dz & 3) == 0 ? trim : roof);
            }
        }
        for (int dy = 1; dy <= 3; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            boolean mid = dx == 0 && dz == 0, corner = dx != 0 && dz != 0;
            cv.set(c.x() + dx, top + dy, c.z() + dz, mid ? (dy == 3 ? trim : glow) : corner ? trim : dy == 3 ? trim : glass);
        }
        cv.set(c.x(), top + 4, c.z(), trim); cv.set(c.x(), top + 5, c.z(), bd("minecraft:lightning_rod"));
        // the faction's colours down the towers beside the door
        for (int side = -1; side <= 1; side += 2) for (int dy = 6; dy <= 13; dy++) cv.set(c.x() + side * O, F + dy, c.z() + O + 2, dy == 13 ? trim : cloth);
        // ---- the altar: a dais, four lamps, and THE admin block
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            String f = dz == 2 ? "north" : dz == -2 ? "south" : dx == 2 ? "west" : "east";
            cv.set(c.x() + dx, F + 1, c.z() + dz, Math.max(ax, az) == 2 && ax != az ? bd(th[3] + "[facing=" + f + "]") : trim);
            if (Math.max(ax, az) <= 1) cv.set(c.x() + dx, F + 2, c.z() + dz, ax == 1 && az == 1 ? trim : roof);
            if (ax == 1 && az == 1) cv.set(c.x() + dx, F + 3, c.z() + dz, lamp);
        }
        cv.set(c.x(), F + 3, c.z(), bd("minecraft:command_block[facing=up]"));
        // a pendant of light over it
        cv.set(c.x(), F + 10, c.z(), trim); cv.set(c.x(), F + 9, c.z(), trim); cv.set(c.x(), F + 8, c.z(), glow);
        for (int[] n : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) cv.set(c.x() + n[0], F + 8, c.z() + n[1], glass);
    }

    static boolean inCore(Terrain t, int x, int y, int z) { return Shrines.in(t, x, y, z); }

    static boolean nearCore(int x, int z, int pad) { return Shrines.near(x, z, pad); }

    /** Per faction: wall, trim, roof, stair, lamp, the glass of its colour. */
    static String[] theme(String faction) {
        return switch (faction) {
            case "mountain" -> new String[]{"minecraft:stone_bricks", "minecraft:polished_deepslate", "minecraft:deepslate_tiles", "minecraft:stone_brick_stairs", "minecraft:lantern", "minecraft:red_stained_glass", "minecraft:red_wool"};
            case "jungle" -> new String[]{"minecraft:mossy_stone_bricks", "minecraft:stripped_jungle_log", "minecraft:jungle_planks", "minecraft:mossy_stone_brick_stairs", "minecraft:lantern", "minecraft:lime_stained_glass", "minecraft:green_wool"};
            case "ice" -> new String[]{"minecraft:packed_ice", "minecraft:blue_ice", "minecraft:snow_block", "minecraft:quartz_stairs", "minecraft:soul_lantern", "minecraft:light_blue_stained_glass", "minecraft:light_blue_wool"};
            case "fibers" -> new String[]{"minecraft:mud_bricks", "minecraft:stripped_mangrove_log", "minecraft:mangrove_planks", "minecraft:mud_brick_stairs", "minecraft:soul_lantern", "minecraft:purple_stained_glass", "minecraft:purple_wool"};
            default -> new String[]{"minecraft:quartz_bricks", "minecraft:chiseled_quartz_block", "minecraft:smooth_quartz", "minecraft:quartz_stairs", "minecraft:lantern", "minecraft:yellow_stained_glass", "minecraft:yellow_wool"};
        };
    }

    // ================================================================== SKY ISLES

    record Isle(int x, int z, int top, int r, long h) {}   // also used by SkyCity

    /** The designated islands (under the sky faction's builds): castle, ballroom, the ship's mooring. Then the random ones. */
    static final int[][] SKY_FIXED = {{2320, -1110, 420, 60}, {1940, -1160, 448, 38}, {2240, -850, 430, 24}, {2100, -1000, 298, 118}};   // owner: "the sky islands higher" (+25..40; the statue's can't: it reaches 511)   // [3] = the statue's island;
    /** The core's island (drawn by core()). */
    static final int[] SKY_CORE = {2010, -830, 465, 20};
    /** The bridges: a ring round the statue, island to island. Each {from isle, to isle} by index (3 = the core's). */
    static final int[][] SKY_BRIDGES = {{1, 0}, {0, 2}, {2, 4}, {4, 1}};
    /** Owner: "Remove this and put a waterfall flowing down": the ladder pillar is gone; a waterfall pours off the castle island's east rim. */
    static final int LADDER_X = 2320 + 81, LADDER_Z = -1110, FALL_X = 2320 + 62, FALL_Z = -1110;

    static int[] skyIsle(int i) { return i == 4 ? SKY_CORE : SKY_FIXED[i]; }

    /** Where a bridge from island a toward island b leaves a: on its turf, 0.62 of the way out. */
    static int[] bridgeEnd(int a, int b) {
        int[] A = skyIsle(a), B2 = skyIsle(b);
        double d = Layout.dist(A[0], A[1], B2[0], B2[1]), f = A[3] * 0.62 / d;
        return new int[]{(int) Math.round(A[0] + (B2[0] - A[0]) * f), (int) Math.round(A[1] + (B2[1] - A[1]) * f), A[2] + 2};
    }

    static List<Isle> isles(Terrain t, int x0, int z0, int x1, int z1) {
        List<Isle> out = new ArrayList<>();
        for (int[] f : SKY_FIXED) out.add(new Isle(f[0], f[1], f[2], f[3], hash(t.seed, f[0], f[1], 0x5F0)));
        int size = 64;
        for (int ci = Math.floorDiv(x0 - 40, size); ci <= Math.floorDiv(x1 + 40, size); ci++)
            for (int cj = Math.floorDiv(z0 - 40, size); cj <= Math.floorDiv(z1 + 40, size); cj++) {
                long h = hash(t.seed, ci, cj, 0x5F1);
                if ((h & 255) > 190) continue;
                int x = ci * size + (int) ((h >>> 8) % size), z = cj * size + (int) ((h >>> 20) % size);
                if (t.surfaceWeight(B.SKY_ISLES, x, z) < 0.6) continue;
                int r = 9 + (int) ((h >>> 40) % 22);
                boolean clash = false;
                for (int[] f : SKY_FIXED) if (Layout.dist(x, z, f[0], f[1]) < f[3] + r + 12) clash = true;
                for (Layout.Site s : Layout.SITES) if (s.faction().equals("sky") && Math.abs(x - s.x()) < 120 + r && Math.abs(z - s.z()) < 125 + r
                        && (s.file().equals("sky/greek_statue") || Layout.dist(x, z, s.x(), s.z()) < 50 + r)) clash = true;
                if (Layout.dist(x, z, SKY_CORE[0], SKY_CORE[1]) < 34 + r) clash = true;
                if (Layout.dist(x, z, FALL_X, FALL_Z) < 24 + r) clash = true;              // the waterfall
                if (Layout.dist(x, z, 2300, -1230) < 30 + r || Layout.dist(x, z, 1880, -900) < 30 + r) clash = true;   // SkyCity's airships
                for (int[] br : SKY_BRIDGES) { int[] a = skyIsle(br[0]), b = skyIsle(br[1]); if (Layout.segDist(x, z, a[0], a[1], b[0], b[1], null) < r + 10) clash = true; }
                int[] m = SKY_FIXED[2];
                if (Layout.segDist(x, z, m[0], m[1], 2150, -790, null) < r + 10) clash = true;      // the ship's gangway
                if (clash) continue;
                out.add(new Isle(x, z, 390 + (int) ((h >>> 32) % 90), r, h));    // y 390-479 (owner: higher; buildings on them stay under 511)
            }
        return out;
    }

    static boolean skyIsleAt(Terrain t, int x, int y, int z) {
        if (t.surfaceWeight(B.SKY_ISLES, x, z) < 0.3) return false;
        for (Isle i : isles(t, x, z, x, z)) {
            if (Layout.dist(x, z, i.x(), i.z()) <= i.r() + 4 && y >= i.top() - i.r() * 1.3 && y <= i.top() + 40) return true;
        }
        return false;
    }

    static void skyIsles(Canvas cv, Terrain t) {
        if (t.surfaceWeight(B.SKY_ISLES, cv.bx + 8, cv.bz + 8) < 0.2 && !cv.touches(1860, -1250, 2440, -740)) return;
        for (Isle i : isles(t, cv.bx, cv.bz, cv.bx + 15, cv.bz + 15)) {
            if (!cv.touches(i.x() - i.r() - 8, i.z() - i.r() - 8, i.x() + i.r() + 8, i.z() + i.r() + 8)) continue;
            skyIsland(cv, t, i.x(), i.z(), i.top(), i.r(), i.h());
        }
        // the old rope bridges: a ring round the statue, each one from the turf of one island to the turf of the next
        for (int[] br : SKY_BRIDGES) {
            int[] a = bridgeEnd(br[0], br[1]), b = bridgeEnd(br[1], br[0]);
            bridge(cv, t, a[0], a[1], a[2], b[0], b[1], b[2]);
        }
        // the gangway from the mooring island to the ship's deck
        for (Layout.Site s : Layout.SITES) if (s.file().equals("sky/ship")) {
            int[] box = Sites.box(t, s); Schematic sc = Sites.LOADED.get(s.file());
            if (box == null || sc == null) continue;
            int[] m = SKY_FIXED[2];
            bridge(cv, t, m[0] - 14, m[1] + 4, m[2] + 2, box[3] + 1, s.z(), s.y() + sc.floorY + 1);
        }
        waterfall(cv, t);
        stairTower(cv, t);
        SkyCity.paint(cv, t);   // round 7: the abandoned steam city on every island, all joined by bridges
    }

    /** A spring in a mossy basin on the castle island, a channel to the east rim and a curtain of falling water down to a
     *  plunge pool on the land (or into the sea), mossy rocks and spray plants round it. */
    static void waterfall(Canvas cv, Terrain t) {
        int[] isle = SKY_FIXED[0];
        int cx = isle[0], cz = isle[1], top = isle[2];
        if (!cv.touches(cx + 20, FALL_Z - 12, cx + 100, FALL_Z + 12)) return;
        BlockData water = WorldGen.Blocks.WATER, fall = bd("minecraft:water[level=8]"), moss = bd("minecraft:mossy_cobblestone"),
                mossB = bd("minecraft:moss_block"), stone = bd("minecraft:mossy_stone_bricks");
        // the island's real east rim (skyIsland's wobble at angle 0) and its surface along the channel: top + 2(1 - d^2)
        long ih = hash(t.seed, isle[0], isle[1], 0x5F0);
        double rimR = isle[3] * (1 + 0.18 * Math.sin(ih & 7) + 0.08 * Math.sin(ih >>> 3 & 7));
        int lipX = cx + (int) Math.floor(rimR) - 1;
        java.util.function.IntUnaryOperator surf = x -> top + (int) Math.round(2 * (1 - Math.pow((x - cx) / rimR, 2)));
        // the basin (round, 3 deep) with a mossy rim
        int bxC = lipX - 18;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > 5.4) continue;
            int x = bxC + dx, z = FALL_Z + dz, sy = surf.applyAsInt(x);
            if (d > 4.2) { cv.set(x, sy, z, mossB); if (((x + z) & 3) == 0) cv.set(x, sy + 1, z, moss); continue; }
            for (int y = sy - 2; y <= sy; y++) cv.set(x, y, z, water);
            cv.set(x, sy - 3, z, stone);
            for (int y = sy + 1; y <= sy + 3; y++) cv.set(x, y, z, WorldGen.Blocks.AIR);
        }
        // the channel to the rim, 2 wide
        for (int x = bxC + 4; x <= lipX; x++) for (int dz = -1; dz <= 2; dz++) {
            int sy = surf.applyAsInt(x), z = FALL_Z + dz;
            cv.set(x, sy, z, water); cv.set(x, sy - 1, z, stone);
            if (dz == -1 || dz == 2) cv.set(x, sy, z + (dz == -1 ? -1 : 1), ((x + dz) & 1) == 0 ? moss : stone);
            for (int y = sy + 1; y <= sy + 3; y++) cv.set(x, y, z, WorldGen.Blocks.AIR);
        }
        int lip = surf.applyAsInt(lipX);
        // the curtain: falling water from the lip down to the ground / the sea, 2 wide (plus a thin outer sheet)
        int gx = lipX + 1;
        int ground = Math.max(Layout.SEA, TerraHook.height(t.seed, gx, FALL_Z));
        for (int dz = -1; dz <= 2; dz++) for (int y = lip; y > ground; y--) cv.set(gx, y, FALL_Z + dz, fall);
        // the plunge pool
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 5; dz++) {
            double d = Math.hypot(dx, dz - 0.5);
            if (d > 5.2) continue;
            int x = gx + dx, z = FALL_Z + dz;
            if (!cv.inXZ(x, z)) continue;
            int g = cv.top(x, z);
            if (g < Layout.SEA) continue;                                       // it falls into the sea there
            if (d > 3.8) { cv.set(x, g, z, mossB); if ((hash(t.seed, x, z, 0xFA1) & 3) == 0) cv.set(x, g + 1, z, moss); else cv.set(x, g + 1, z, bd("minecraft:fern")); continue; }
            for (int y = g - 2; y <= ground; y++) cv.set(x, y, z, water);
            for (int y = Math.max(g, ground) + 1; y <= ground + 4; y++) if (!(dx == 0 && dz >= -1 && dz <= 2)) cv.set(x, y, z, WorldGen.Blocks.AIR);
            cv.set(x, g - 3, z, stone);
        }
    }

    /** The way up from the sea: a stone pillar standing in the water beside the castle island, a ladder up its east face,
     *  a landing at the top and a short bridge onto the island. A little dock at its foot. */
    static void ladderPillar(Canvas cv, Terrain t) {
        int x = LADDER_X, z = LADDER_Z, top = SKY_FIXED[0][2] + 2;
        if (!cv.touches(x - 30, z - 6, x + 8, z + 6)) return;
        BlockData brick = bd("minecraft:stone_bricks"), mossy = bd("minecraft:mossy_stone_bricks"), cracked = bd("minecraft:cracked_stone_bricks");
        int bed = TerraHook.height(t.seed, x, z);      // the land under the sky kingdom (Terraform's), or the sea floor
        boolean land = bed >= Layout.SEA;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int y = bed - 2; y <= top; y++) {
            long h = hash3(t.seed, x + dx, y, z + dz, 0x1AD);
            cv.set(x + dx, y, z + dz, y < Layout.SEA + 6 && (h & 3) == 0 ? mossy : (h & 15) == 1 ? cracked : y % 16 == 0 ? bd("minecraft:chiseled_stone_bricks") : brick);
        }
        for (int y = Math.max(Layout.SEA, bed) + 1; y <= top; y++) cv.set(x + 2, y, z, bd("minecraft:ladder[facing=east]"));
        // rest ledges every 24 rungs (a slab beside the ladder), lanterns on the pillar's corners
        for (int y = Layout.SEA + 24; y < top - 6; y += 24) {
            cv.set(x + 2, y, z - 1, bd("minecraft:stone_brick_slab[type=top]")); cv.set(x + 2, y, z + 1, bd("minecraft:stone_brick_slab[type=top]"));
            cv.set(x + 3, y, z - 1, bd("minecraft:stone_brick_slab[type=top]")); cv.set(x + 3, y, z + 1, bd("minecraft:stone_brick_slab[type=top]"));
            cv.set(x + 2, y + 1, z - 1, bd("minecraft:lantern"));
        }
        // the dock at the water (on land: a door-step of stone instead)
        if (land) for (int dx = 2; dx <= 4; dx++) for (int dz = -1; dz <= 1; dz++) cv.set(x + dx, bed, z + dz, bd("minecraft:stone_bricks"));
        else for (int dx = 2; dx <= 7; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx == 2 && dz == 0) continue;
            cv.set(x + dx, Layout.SEA, z + dz, bd("minecraft:spruce_planks"));
            if ((dx == 7) && Math.abs(dz) == 2) { cv.column(x + dx, z + dz, bed, Layout.SEA + 1, bd("minecraft:spruce_log")); cv.set(x + dx, Layout.SEA + 2, z + dz, bd("minecraft:lantern")); }
        }
        if (!land) cv.set(x + 2, Layout.SEA, z, bd("minecraft:spruce_planks"));
        // the landing and the bridge onto the island
        for (int dx = -2; dx <= 3; dx++) for (int dz = -2; dz <= 2; dz++) if (!(dx == 2 && dz == 0)) cv.set(x + dx, top, z + dz, bd("minecraft:stone_brick_slab[type=top]"));
        for (int dz = -2; dz <= 2; dz += 4) { cv.set(x + 3, top + 1, z + dz, brick); cv.set(x + 3, top + 2, z + dz, bd("minecraft:lantern")); }
        int[] isle = SKY_FIXED[0];
        bridge(cv, t, x - 3, z, top, isle[0] + (int) (isle[3] * 0.62), isle[1], isle[2] + 2);
    }

    /** Owner: "make it more accessible so the sky people can go on land as well", then "Detail the staircase". A 9-wide stone
     *  tower from the land under the sky kingdom up to the statue's island. Inside: a 2-wide stair round a 3x3 core, in
     *  flights of 3 steps with a 2x2 landing at every corner (12 blocks a turn: walked without jumping, 10 of head room), the
     *  undersides of the flights finished with upside-down stairs, a lantern on every other landing, a chiseled band at every
     *  turn, windows beside every flight. Outside: chamfered corners with quoins, a mossy plinth with a stepped skirt, vines,
     *  a door with steps, a gravel path. On top: a room with 4 arches (the west one onto the bridge), corbelled eaves and a
     *  deepslate-tile pyramid roof with a lightning rod, a lantern hanging inside. */
    static final int STAIR_X = 2212, STAIR_Z = -1000;

    /** A ring cell's height in its turn (1..12) and which flight it belongs to: {rel, j, corner 1/0}; null = not on the ring. */
    static int[] stairCell(int dx, int dz) {
        int ax = Math.abs(dx), az = Math.abs(dz);
        if (ax > 3 || az > 3 || (ax <= 1 && az <= 1)) return null;
        if (dx <= -2 && dz >= -1 && dz <= 1) return new int[]{1 + (dz + 1), 0, 0};       // west flight, climbing south
        if (dx <= -2 && dz >= 2) return new int[]{3, 0, 1};                              // SW landing
        if (dz >= 2 && dx >= -1 && dx <= 1) return new int[]{4 + (dx + 1), 1, 0};        // south flight, climbing east
        if (dx >= 2 && dz >= 2) return new int[]{6, 1, 1};                               // SE landing
        if (dx >= 2 && dz >= -1 && dz <= 1) return new int[]{7 + (1 - dz), 2, 0};        // east flight, climbing north
        if (dx >= 2 && dz <= -2) return new int[]{9, 2, 1};                              // NE landing
        if (dz <= -2 && dx >= -1 && dx <= 1) return new int[]{10 + (1 - dx), 3, 0};      // north flight, climbing west
        return new int[]{12, 3, 1};                                                       // NW landing (the turn's start)
    }

    static final String[] FLIGHT = {"south", "east", "north", "west"};

    static void stairTower(Canvas cv, Terrain t) {
        int x = STAIR_X, z = STAIR_Z, top = SKY_FIXED[3][2] + 2;
        if (!cv.touches(x - 60, z - 8, x + 8, z + 8)) return;
        int bed = Math.max(Layout.SEA, TerraHook.height(t.seed, x, z));
        int floor = bed + Math.floorMod(top - bed, 3);           // a landing lines up with the top
        BlockData brick = bd("minecraft:stone_bricks"), mossy = bd("minecraft:mossy_stone_bricks"), cracked = bd("minecraft:cracked_stone_bricks"),
                chis = bd("minecraft:chiseled_stone_bricks"), cobble = bd("minecraft:cobblestone"), mcobble = bd("minecraft:mossy_cobblestone"),
                andesite = bd("minecraft:polished_andesite"), air = WorldGen.Blocks.AIR, glass = bd("minecraft:light_gray_stained_glass"),
                tiles = bd("minecraft:deepslate_tiles");
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz), wx = x + dx, wz = z + dz;
            if (!cv.inXZ(wx, wz)) continue;
            boolean inside = ax <= 3 && az <= 3, wall = !inside && ax <= 4 && az <= 4 && !(ax == 4 && az == 4);
            boolean core = ax <= 1 && az <= 1, quoin = wall && (ax == 4 && az == 3 || ax == 3 && az == 4);
            // the plinth's skirt and foundation round the foot (radius 5)
            if (!inside && !wall) {
                if (ax == 5 && az == 5) continue;
                for (int y = bed - 5; y <= bed; y++) cv.set(wx, y, wz, ((hash3(t.seed, wx, y, wz, 0x5A1) & 3) == 0 ? mcobble : cobble));
                if (dz == -2 && dx < 0) continue;            // the door's steps
                String in = ax >= az ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                cv.set(wx, bed + 1, wz, bd("minecraft:mossy_stone_brick_stairs[facing=" + in + "]"));
                // vines hanging down the faces
                long hv = hash(t.seed, wx, wz, 0x7E1);
                if ((ax == 5) != (az == 5) && (hv & 3) == 0) {
                    String face = ax == 5 ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                    int y1 = bed + 8 + (int) (hv >>> 4) % 22, y0 = Math.max(bed + 3, y1 - 3 - (int) (hv >>> 12) % 9);
                    for (int y = y0; y <= y1; y++) cv.air(wx, y, wz, bd("minecraft:vine[" + face + "=true]"));
                }
                continue;
            }
            int[] st = inside && !core ? stairCell(dx, dz) : null;
            for (int y = bed - 5; y <= top + 4; y++) {
                long h = hash3(t.seed, wx, y, wz, 0x5A7);
                if (wall) {
                    BlockData b = y <= floor + 2 ? ((h & 1) == 0 ? mossy : (h & 2) == 0 ? mcobble : brick)
                            : (y - floor) % 12 == 0 || y == top + 4 ? chis : quoin ? andesite
                            : y < bed + 14 && (h & 3) == 0 ? mossy : (h & 15) == 0 ? cracked : (h & 15) == 1 ? mossy : brick;
                    cv.set(wx, y, wz, b);
                    continue;
                }
                if (y < floor) { cv.set(wx, y, wz, brick); continue; }
                if (y == floor) { cv.set(wx, y, wz, ((dx + dz) & 1) == 0 ? andesite : brick); continue; }
                if (y > top) { cv.set(wx, y, wz, air); continue; }
                if (core) { cv.set(wx, y, wz, (y - floor) % 12 == 0 ? chis : y == top ? brick : andesite); continue; }
                int k = Math.floorMod(y - floor - 1, 12) + 1, kUp = Math.floorMod(y - floor, 12) + 1;
                BlockData b = air;
                if (st[0] == k) b = st[2] == 1 ? brick : bd("minecraft:stone_brick_stairs[facing=" + FLIGHT[st[1]] + "]");
                else if (st[0] == kUp && st[2] == 0 && y + 1 <= top) {                       // under the next step: its underside
                    String back = FLIGHT[(st[1] + 2) % 4];
                    b = bd("minecraft:stone_brick_stairs[facing=" + back + ",half=top]");
                } else if (y == top) {
                    // the top floor, open over the last flight and the landing before it (head room going up)
                    int last = top - floor;                                                    // a multiple of 3: a landing
                    boolean opening = false;
                    for (int d = 1; d <= 3; d++) opening |= st[0] == Math.floorMod(last - d - 1, 12) + 1;
                    b = opening ? air : ((dx + dz) & 1) == 0 ? andesite : brick;
                }
                cv.set(wx, y, wz, b);
            }
            // lanterns on every other landing (in the outer corner, out of the way)
            if (st != null && st[2] == 1 && ax == 3 && az == 3 && (st[1] & 1) == 0)
                for (int y = floor + st[0]; y < top; y += 12) cv.set(wx, y + 1, wz, bd("minecraft:lantern"));
        }
        // windows beside the middle step of every flight
        int[][] win = {{-4, 0}, {0, 4}, {4, 0}, {0, -4}};
        for (int j = 0; j < 4; j++) for (int y = floor + 2 + 3 * j; y + 3 < top; y += 12) {
            cv.set(x + win[j][0], y + 2, z + win[j][1], glass);
            cv.set(x + win[j][0], y + 3, z + win[j][1], glass);
        }
        // the door at the bottom (west, into the first landing) and its steps
        cv.set(x - 4, floor + 1, z - 2, air); cv.set(x - 4, floor + 2, z - 2, air); cv.set(x - 4, floor + 3, z - 2, chis);
        cv.set(x - 4, floor, z - 2, andesite);
        for (int k2 = 1; k2 <= floor - bed; k2++) {
            int sy = floor - k2 + 1;
            cv.set(x - 4 - k2, sy, z - 2, bd("minecraft:stone_brick_stairs[facing=east]"));
            for (int y = bed - 2; y < sy; y++) cv.set(x - 4 - k2, y, z - 2, brick);
        }
        cv.set(x - 5, floor + 3, z - 1, bd("minecraft:lantern")); cv.set(x - 5, floor + 2, z - 1, brick); cv.set(x - 5, floor + 1, z - 1, brick);
        cv.set(x - 5, floor + 3, z - 3, bd("minecraft:lantern")); cv.set(x - 5, floor + 2, z - 3, brick); cv.set(x - 5, floor + 1, z - 3, brick);
        // a barrel and a lantern under the stairs on the ground floor
        cv.set(x + 3, floor + 1, z + 3, bd("minecraft:barrel[facing=up]"));
        cv.set(x + 2, floor + 1, z + 3, bd("minecraft:lantern"));
        // the room at the top: arches on all four sides (the west one is the way onto the bridge)
        for (int j = 0; j < 4; j++) for (int w = -1; w <= 1; w++) {
            int ox = j == 0 ? -4 : j == 2 ? 4 : w, oz = j == 1 ? 4 : j == 3 ? -4 : w;
            int from = j == 0 ? top + 1 : top + 2;
            for (int y = from; y <= top + 2; y++) cv.set(x + ox, y, z + oz, air);
            if (w == 0) cv.set(x + ox, top + 3, z + oz, air);
            else cv.set(x + ox, top + 3, z + oz, bd("minecraft:stone_brick_stairs[facing=" + (j == 0 || j == 2 ? (w < 0 ? "north" : "south") : (w < 0 ? "west" : "east")) + ",half=top]"));
        }
        cv.set(x, top + 4, z, bd("minecraft:lantern[hanging=true]"));
        // corbels under the eaves, then the roof
        for (int L = -1; L <= 5; L++) {
            int R = L < 0 ? 5 : 5 - L, y = top + 5 + L;
            for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (R > 0 && ax + az > 2 * R - 1) continue;
                String in = ax >= az ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                if (L < 0) {                                              // corbels: only outside the wall
                    if (ax <= 4 && az <= 4 && !(ax == 4 && az == 4)) continue;
                    cv.set(x + dx, top + 4, z + dz, bd("minecraft:stone_brick_stairs[facing=" + in + ",half=top]"));
                    continue;
                }
                boolean rim = R > 0 && (ax == R || az == R || ax + az == 2 * R - 1);
                cv.set(x + dx, y, z + dz, rim ? bd("minecraft:deepslate_tile_stairs[facing=" + in + "]") : tiles);
            }
        }
        cv.set(x, top + 11, z, bd("minecraft:lightning_rod"));
        bridge(cv, t, x - 5, z, top, SKY_FIXED[3][0] + 70, z, SKY_FIXED[3][2] + 2);
        // a path of gravel out from the door
        for (int dx = 6; dx <= 14; dx++) for (int dz = -3; dz <= -1; dz++) if (cv.inXZ(x - dx, z + dz)) {
            int g = cv.top(x - dx, z + dz);
            if (g >= Layout.SEA) cv.set(x - dx, g, z + dz, bd(((dx + dz) & 3) == 0 ? "minecraft:cobblestone" : "minecraft:gravel"));
        }
    }

    static void skyIsland(Canvas cv, Terrain t, int x, int z, int top, int r, long h) {
        BlockData grass = bd("minecraft:grass_block"), dirt = bd("minecraft:dirt"), stone = bd("minecraft:stone"), moss = bd("minecraft:moss_block");
        int R = r + 4;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            int wx = x + dx, wz = z + dz;
            if (!cv.inXZ(wx, wz)) continue;
            double wob = 0.18 * Math.sin(Math.atan2(dz, dx) * 5 + (h & 7)) + 0.08 * Math.sin(Math.atan2(dz, dx) * 13 + (h >>> 3 & 7));
            double d = Math.hypot(dx, dz) / (r * (1 + wob));
            if (d > 1) continue;
            int surf = top + (int) Math.round(2 * (1 - d * d));
            int bottom = top - (int) Math.round(Math.min(r * 1.25, 56) * Math.pow(1 - d, 0.8)) - 2;   // the statue's wide island stays clear of the land under it
            for (int y = bottom; y <= surf; y++) cv.set(wx, y, wz, y == surf ? grass : y > surf - 3 ? dirt : ((hash3(h, wx, y, wz, 1) & 15) == 0 ? moss : stone));
            long hh = hash(h, wx, wz, 0x5F2);
            if ((hh & 63) == 0 && d < 0.8 && (r < 12 || d > 0.62) && r < 100) smallTree(cv, wx, surf + 1, wz, hh);
            else if ((hh & 7) == 1) cv.air(wx, surf + 1, wz, bd("minecraft:short_grass"));
            else if ((hh & 31) == 2) cv.air(wx, surf + 1, wz, bd((hh >>> 8 & 1) == 0 ? "minecraft:cornflower" : "minecraft:oxeye_daisy"));
            if (d > 0.85 && (hh >>> 12 & 7) == 0) for (int k = 1; k <= 1 + (hh >>> 16 & 7); k++) cv.air(wx, bottom - k, wz, bd("minecraft:hanging_roots"));
        }
    }

    static void smallTree(Canvas cv, int x, int y, int z, long h) {
        int H = 4 + (int) (h >>> 20 & 3);
        String log = (h >>> 24 & 1) == 0 ? "minecraft:birch_log" : "minecraft:oak_log", lv = log.replace("_log", "_leaves[persistent=true]");
        for (int dy = 0; dy < H; dy++) cv.set(x, y + dy, z, bd(log));
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = H - 2; dy <= H + 1; dy++) {
            if (Math.abs(dx) + Math.abs(dz) + Math.max(0, dy - H + 1) > 3) continue;
            cv.air(x + dx, y + dy, z + dz, bd(lv));
        }
    }

    /**
     * An old plank bridge, 3 wide, sagging in the middle. Half-slab steps, so it is walked without jumping whatever the
     * climb; log posts with lanterns along both sides (no fences: at world generation they don't join up).
     */
    static void bridge(Canvas cv, Terrain t, int x0, int z0, int y0, int x1, int z1, int y1) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        int n = (int) Math.ceil(len * 1.5);
        int minX = Math.min(x0, x1) - 3, maxX = Math.max(x0, x1) + 3, minZ = Math.min(z0, z1) - 3, maxZ = Math.max(z0, z1) + 3;
        if (!cv.touches(minX, minZ, maxX, maxZ) || n == 0) return;
        double ux = (x1 - x0) / len, uz = (z1 - z0) / len, sag = Math.min(4, len / 40);
        for (int i = 0; i <= n; i++) {
            double f = i / (double) n;
            double px = x0 + (x1 - x0) * f, pz = z0 + (z1 - z0) * f, py = y0 + (y1 - y0) * f - sag * Math.sin(f * Math.PI);
            int yb = (int) Math.floor(py);
            boolean upper = py - yb >= 0.5;
            for (int w = -2; w <= 2; w++) {
                int bx = (int) Math.round(px - uz * w * 0.9), bz = (int) Math.round(pz + ux * w * 0.9);
                if (!cv.in(bx, yb, bz)) continue;
                long h = hash(t.seed, bx, bz, 0xB21D);
                cv.set(bx, yb, bz, bd(((h & 7) == 0 ? "minecraft:dark_oak_slab" : "minecraft:spruce_slab") + (upper ? "[type=top]" : "[type=bottom]")));
                for (int dy = 1; dy <= 3; dy++) if (!cv.air(bx, yb + dy, bz) && Math.abs(w) < 2) cv.set(bx, yb + dy, bz, WorldGen.Blocks.AIR);   // through an island's lip
            }
            if (i % 18 == 0) for (int side = -1; side <= 1; side += 2) {
                int bx = (int) Math.round(px - uz * side * 2.2), bz = (int) Math.round(pz + ux * side * 2.2);
                cv.set(bx, yb, bz, bd("minecraft:spruce_log")); cv.set(bx, yb + 1, bz, bd("minecraft:spruce_log"));
                if (i % 36 == 0) cv.set(bx, yb + 2, bz, bd("minecraft:lantern"));
            }
        }
    }

    // ================================================================== ILLAGER CITIES (Deep Forest)

    static int[][] cities() {
        List<int[]> out = new ArrayList<>();
        for (Layout.Blob b : Layout.SURFACE) if (b.biome() == B.DEEP_FOREST) out.add(new int[]{(int) b.x() + 40, (int) b.z() + 30});
        return out.toArray(new int[0][]);
    }

    /** Round 9: the cities are dark fortresses in a ring of crags (IllagerCity); this is the ring's outer radius. */
    static final int CITY_R = 72;

    static void illagerCities(Canvas cv, Terrain t) { IllagerCity.paint(cv, t); }

    // ================================================================== ABANDONED VILLAGES (Deep Forest)

    static void abandonedVillages(Canvas cv, Terrain t) {
        int size = 260, R = 40;
        for (int ci = Math.floorDiv(cv.bx - R, size); ci <= Math.floorDiv(cv.bx + 15 + R, size); ci++)
            for (int cj = Math.floorDiv(cv.bz - R, size); cj <= Math.floorDiv(cv.bz + 15 + R, size); cj++) {
                long h = hash(t.seed, ci, cj, 0xAB1);
                if ((h & 255) > 150) continue;
                int x = ci * size + 50 + (int) ((h >>> 8) % (size - 100)), z = cj * size + 50 + (int) ((h >>> 20) % (size - 100));
                if (!cv.touches(x - R, z - R, x + R, z + R)) continue;
                Terrain.Col c = t.column(x, z);
                if (c.biome != B.DEEP_FOREST || c.sea) continue;
                boolean nearCity = false;
                for (int[] city : cities()) if (Layout.dist(x, z, city[0], city[1]) < 120) nearCity = true;
                if (nearCity) continue;
                // a well and 5 huts round it
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    boolean e = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    int yy = t.column(x + dx, z + dz).surface;
                    cv.set(x + dx, yy, z + dz, e ? bd("minecraft:mossy_cobblestone") : bd("minecraft:water"));
                }
                for (int k = 0; k < 5; k++) {
                    double a = k / 5.0 * Math.PI * 2 + (h & 7);
                    int hx = x + (int) (Math.cos(a) * 22) - 3, hz = z + (int) (Math.sin(a) * 22) - 3;
                    int yy = t.column(hx + 3, hz + 3).surface + 1;
                    for (int dx = -1; dx <= 7; dx++) for (int dz = -1; dz <= 6; dz++) { cv.column(hx + dx, hz + dz, yy - 3, yy - 1, bd("minecraft:dirt")); cv.box(hx + dx, yy, hz + dz, hx + dx, yy + 18, hz + dz, WorldGen.Blocks.AIR); }
                    Decor.hut(cv, hx, yy, hz, hash(h, k, 0, 0xAB2));
                }
            }
    }
}
