package net.faultlinesmp.world;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.List;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * Owner, after testing: "make a path to the shrine and to the tree house and the jungle" and "detail the outside of the jungle
 * bases". Done on a chunk's FIRST LOAD (Life.onChunk, after Terraform's trees grew), on the real blocks, so no tree is ever
 * planted on a path afterwards. Everything stays inside the chunk being loaded.
 *
 *  - PATHS: dirt-path roads, 3 wide with coarse dirt / mossy cobble edges, wandering between the jungle shrine, Himeji castle,
 *    the ghost statue and the tree house. Leaves, plants and vines over them are cleared (tree trunks stay: the road goes
 *    round them a block). Plank bridges over water. A mossy lantern post every 16 blocks.
 *  - ROUND THE BASES (4 to 34 blocks out of each jungle build's box): ferns, flowers, leaf bushes, mossy boulders, broken
 *    vine-hung pillars, little ponds with lily pads.
 */
final class JungleDetail {
    private JungleDetail() {}

    static final String[] BASES = {"jungle/himeji_castle", "jungle/ghost_statue", "jungle/tree_house"};
    static final String[] MOUNTAIN_BASES = {"mountain/fantasy_castle", "mountain/angel_statue"};

    /** The road network: {x0, z0, x1, z1} for each road (the builds' middles; a road isn't drawn inside a build's box). */
    static List<int[]> roads(Terrain t) {
        List<int[]> out = new ArrayList<>();
        Shrines.Placed shrine = Shrines.of(t, "jungle");
        Layout.Site himeji = Sites.site(t, BASES[0]), ghost = Sites.site(t, BASES[1]), tree = Sites.site(t, BASES[2]);
        int[] s = shrine == null ? null : new int[]{shrine.x(), shrine.z() + Shrines.HALF + 8};
        if (s != null && tree != null) out.add(new int[]{s[0], s[1], tree.x(), tree.z()});
        if (s != null && himeji != null) out.add(new int[]{s[0], s[1], himeji.x(), himeji.z()});
        if (s != null && ghost != null) out.add(new int[]{s[0], s[1], ghost.x(), ghost.z()});
        if (tree != null && himeji != null) out.add(new int[]{tree.x(), tree.z(), himeji.x(), himeji.z()});
        return out;
    }

    static void paint(Terrain t, Chunk ch) {
        if (!Sites.ready) return;
        World w = ch.getWorld();
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        FactionRoads.paint(t, ch);                       // every faction's roads (they replaced the jungle's own)
        for (String f : BASES) {
            Layout.Site s = Sites.site(t, f);
            Schematic sc = s == null ? null : Sites.LOADED.get(f);
            if (sc != null) surroundings(t, w, bx, bz, s, sc, false);
        }
        // owner: "put nature stuff around the mountain base too"
        for (String f : MOUNTAIN_BASES) {
            Layout.Site s = Sites.site(t, f);
            Schematic sc = s == null ? null : Sites.LOADED.get(f);
            if (sc != null) surroundings(t, w, bx, bz, s, sc, true);
        }
    }

    // ------------------------------------------------------------------ helpers

    static boolean soft(Material m) {
        return m.isAir() || Tag.LEAVES.isTagged(m) || m == Material.VINE || m == Material.SHORT_GRASS || m == Material.TALL_GRASS
                || m == Material.FERN || m == Material.LARGE_FERN || Tag.FLOWERS.isTagged(m) || m == Material.BAMBOO || m == Material.COCOA
                || m == Material.MOSS_CARPET || m == Material.DEAD_BUSH || m == Material.SWEET_BERRY_BUSH || m == Material.SNOW
                || m.name().endsWith("_SAPLING") || m == Material.BROWN_MUSHROOM || m == Material.RED_MUSHROOM;
    }

    /** The ground's top block in a column (under trees, leaves and plants; a log on top = -1: a trunk stands there). */
    static int ground(World w, int x, int z) {
        int y = w.getHighestBlockYAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
        for (int k = 0; k < 40 && y > w.getMinHeight(); k++, y--) {
            Material m = w.getBlockAt(x, y, z).getType();
            if (Tag.LOGS.isTagged(m)) return -1;
            if (!soft(m)) return y;
        }
        return -1;
    }

    static void set(World w, int x, int y, int z, BlockData b) { w.getBlockAt(x, y, z).setBlockData(b, false); }

    static boolean inChunk(int bx, int bz, int x, int z) { return x >= bx && x < bx + 16 && z >= bz && z < bz + 16; }

    // ------------------------------------------------------------------ the roads

    static void road(Terrain t, World w, int bx, int bz, int[] r) {
        int x0 = r[0], z0 = r[1], x1 = r[2], z1 = r[3];
        if (Math.max(x0, x1) + 8 < bx || Math.min(x0, x1) - 8 > bx + 15 || Math.max(z0, z1) + 8 < bz || Math.min(z0, z1) - 8 > bz + 15) return;
        double len = Math.hypot(x1 - x0, z1 - z0);
        if (len < 4) return;
        double ux = (x1 - x0) / len, uz = (z1 - z0) / len, px = -uz, pz = ux;
        BlockData path = bd("minecraft:dirt_path"), coarse = bd("minecraft:coarse_dirt"), cobble = bd("minecraft:mossy_cobblestone"),
                gravel = bd("minecraft:gravel"), plank = bd("minecraft:spruce_planks"), wall = bd("minecraft:mossy_cobblestone_wall"),
                lantern = bd("minecraft:lantern"), air = WorldGen.Blocks.AIR;
        for (double s = 0; s <= len; s += 0.5) {
            // a wandering line, straight at both ends (it meets the builds and the shrine head on)
            double env = Math.sin(Math.PI * s / len);
            double wob = env * (9 * Math.sin(s / 37.0 + x0 * 0.01) + 4 * Math.sin(s / 13.0 + z0 * 0.01));
            double cx = x0 + ux * s + px * wob, cz = z0 + uz * s + pz * wob;
            for (int k = -2; k <= 2; k++) {
                int x = (int) Math.round(cx + px * k), z = (int) Math.round(cz + pz * k);
                if (!inChunk(bx, bz, x, z) || Sites.near(x, z, 1) || Shrines.near(x, z, 2)) continue;
                int g = ground(w, x, z);
                if (g < 0) continue;
                Block top = w.getBlockAt(x, g, z);
                long h = hash3(t.seed, x, g, z, 0x9A7);
                if (top.getType() == Material.WATER || top.getType() == Material.LAVA) {             // a bridge over a stream / lake
                    int surf = g;
                    while (w.getBlockAt(x, surf + 1, z).getType() == Material.WATER) surf++;
                    set(w, x, surf + 1, z, plank);
                    if (Math.abs(k) == 2 && ((int) s) % 4 == 0) { set(w, x, surf + 2, z, bd("minecraft:spruce_fence")); }
                    continue;
                }
                boolean edge = Math.abs(k) == 2;
                set(w, x, g, z, edge ? ((h & 3) == 0 ? cobble : (h & 3) == 1 ? gravel : coarse) : (h & 15) == 0 ? coarse : path);
                for (int y = g + 1; y <= g + 4; y++) {
                    Material m = w.getBlockAt(x, y, z).getType();
                    if (soft(m) && !m.isAir()) set(w, x, y, z, air);
                }
            }
            // a lantern post beside the road every 16 blocks
            if (((int) (s * 2)) % 32 == 0 && s > 6 && s < len - 6) {
                int side = ((int) s / 16) % 2 == 0 ? 1 : -1;
                int x = (int) Math.round(cx + px * 3 * side), z = (int) Math.round(cz + pz * 3 * side);
                if (!inChunk(bx, bz, x, z) || Sites.near(x, z, 1)) continue;
                int g = ground(w, x, z);
                if (g < 0 || w.getBlockAt(x, g, z).isLiquid()) continue;
                set(w, x, g + 1, z, wall); set(w, x, g + 2, z, wall); set(w, x, g + 3, z, lantern);
            }
        }
    }

    // ------------------------------------------------------------------ round the bases

    static void surroundings(Terrain t, World w, int bx, int bz, Layout.Site s, Schematic sc, boolean mountain) {
        int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, x1 = ox + sc.sx - 1, z1 = oz + sc.sz - 1;
        int R = 34;
        if (bx + 15 < ox - R || bx > x1 + R || bz + 15 < oz - R || bz > z1 + R) return;
        BlockData fern = bd("minecraft:fern"), grass = bd("minecraft:short_grass"), moss = bd("minecraft:moss_carpet"),
                leaves = bd("minecraft:jungle_leaves[persistent=true]"), azalea = bd("minecraft:flowering_azalea_leaves[persistent=true]"),
                cobble = bd("minecraft:mossy_cobblestone"), bricks = bd("minecraft:mossy_stone_bricks"), crack = bd("minecraft:cracked_stone_bricks"),
                water = WorldGen.Blocks.WATER, lily = bd("minecraft:lily_pad"), clay = bd("minecraft:clay"), mud = bd("minecraft:mud");
        String[] flowers = {"minecraft:blue_orchid", "minecraft:poppy", "minecraft:allium", "minecraft:azure_bluet", "minecraft:oxeye_daisy", "minecraft:lily_of_the_valley"};
        if (mountain) {                                  // alpine: spruce and oak bushes, mossy stone, meadow flowers, berries
            flowers = new String[]{"minecraft:dandelion", "minecraft:poppy", "minecraft:cornflower", "minecraft:oxeye_daisy", "minecraft:allium", "minecraft:azure_bluet"};
            leaves = bd("minecraft:spruce_leaves[persistent=true]"); azalea = bd("minecraft:oak_leaves[persistent=true]");
            cobble = bd("minecraft:mossy_cobblestone"); bricks = bd("minecraft:cobblestone"); crack = bd("minecraft:mossy_stone_bricks");
            fern = bd("minecraft:fern"); moss = bd("minecraft:sweet_berry_bush[age=1]");
        }
        for (int x = bx; x < bx + 16; x++) for (int z = bz; z < bz + 16; z++) {
            int dx = Math.max(0, Math.max(ox - x, x - x1)), dz = Math.max(0, Math.max(oz - z, z - z1));
            double d = Math.hypot(dx, dz);
            if (d < 4 || d > R || Sites.near(x, z, 1)) continue;
            int g = ground(w, x, z);
            if (g < 0) continue;
            Material top = w.getBlockAt(x, g, z).getType();
            if (top != Material.GRASS_BLOCK && top != Material.DIRT && top != Material.PODZOL && top != Material.COARSE_DIRT && top != Material.MOSS_BLOCK) continue;
            if (top == Material.DIRT_PATH) continue;
            if (!w.getBlockAt(x, g + 1, z).getType().isAir()) continue;
            long h = hash(t.seed, x, z, 0x9B1);
            int r = (int) (h & 1023);
            boolean room = x - bx >= 3 && x - bx <= 12 && z - bz >= 3 && z - bz <= 12;      // big things stay inside the chunk
            if (r < 140) set(w, x, g + 1, z, fern);
            else if (r < 230) set(w, x, g + 1, z, grass);
            else if (r < 270) set(w, x, g + 1, z, bd(flowers[(int) ((h >>> 10) % flowers.length)]));
            else if (r < 300) set(w, x, g + 1, z, moss);
            else if (r < 312 && room) {                                                  // a leaf bush
                for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) for (int ay = 1; ay <= 2; ay++)
                    if (Math.abs(ax) + Math.abs(az) + ay <= 3 && w.getBlockAt(x + ax, g + ay, z + az).getType().isAir())
                        set(w, x + ax, g + ay, z + az, (h >>> 20 & 3) == 0 ? azalea : leaves);
            } else if (r < 318 && room) {                                                // a mossy boulder
                for (int ax = -2; ax <= 2; ax++) for (int az = -2; az <= 2; az++) for (int ay = 0; ay <= 2; ay++)
                    if (ax * ax + az * az + ay * ay * 2 <= 5 + (h >>> 24 & 1)) set(w, x + ax, g + ay, z + az, (hash3(t.seed, x + ax, g + ay, z + az, 1) & 3) == 0 ? bricks : cobble);
            } else if (r < 322 && room) {                                                // a broken pillar, vines down it
                int ht = 2 + (int) (h >>> 26 & 3);
                for (int ay = 1; ay <= ht; ay++) set(w, x, g + ay, z, (hash3(t.seed, x, g + ay, z, 2) & 3) == 0 ? crack : bricks);
                set(w, x + 1, g + ht, z, bd("minecraft:vine[west=true]"));
                if (ht > 2) set(w, x + 1, g + ht - 1, z, bd("minecraft:vine[west=true]"));
            } else if (r == 333 && room) {                                               // a little pond
                pond(t, w, x, g, z, h, water, lily, clay, mud);
            }
        }
    }

    static void pond(Terrain t, World w, int x, int g, int z, long h, BlockData water, BlockData lily, BlockData clay, BlockData mud) {
        int rx = 2 + (int) (h >>> 30 & 1), rz = 2 + (int) (h >>> 31 & 1);
        // the rim must be solid ground at the same height all round, or no pond (water would run off a slope)
        for (int ax = -rx - 1; ax <= rx + 1; ax++) for (int az = -rz - 1; az <= rz + 1; az++) {
            double e = (double) ax * ax / (rx * rx) + (double) az * az / (rz * rz);
            if (e <= 1) continue;
            if (e > 1.9) continue;
            if (!w.getBlockAt(x + ax, g, z + az).getType().isSolid()) return;
        }
        for (int ax = -rx; ax <= rx; ax++) for (int az = -rz; az <= rz; az++) {
            double e = (double) ax * ax / (rx * rx) + (double) az * az / (rz * rz);
            if (e > 1) continue;
            int depth = e < 0.4 ? 2 : 1;
            for (int k = 0; k < depth; k++) set(w, x + ax, g - k, z + az, water);
            set(w, x + ax, g - depth, z + az, (hash3(t.seed, x + ax, g, z + az, 3) & 1) == 0 ? clay : mud);
            for (int y = g + 1; y <= g + 3; y++) if (!w.getBlockAt(x + ax, y, z + az).getType().isAir()) set(w, x + ax, y, z + az, WorldGen.Blocks.AIR);
            if ((hash3(t.seed, x + ax, g, z + az, 4) & 3) == 0) set(w, x + ax, g + 1, z + az, lily);
        }
    }
}
