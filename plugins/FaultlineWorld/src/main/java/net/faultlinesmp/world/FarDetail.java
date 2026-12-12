package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * 2.0 rework: more detail on the Farlands' walls (drawn through the Masked ChunkData: only in our columns, chunk-local, so
 * nothing is ever cut at a chunk edge):
 *  - every tall wall face gets life: vines and moss curtains hanging from the wall tops, glow lichen in the shade, hanging
 *    roots and dripstone under overhangs;
 *  - ore streaks where a wall face cuts through them (coal, iron, copper, rare emerald), amethyst pockets;
 *  - springs: water (and, deeper, lava) spilling out of a notch in a wall face;
 *  - abandoned miners' scaffolds: a wooden frame bolted to a wall face with ladders, a rail ledge and a lantern.
 */
final class FarDetail {
    private FarDetail() {}

    static void paint(Terrain t, int bx, int bz, Terrain.Col[] cols, ChunkData data) {
        Canvas cv = new Canvas(data, bx, bz);
        int[] top = new int[256];
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) top[lx * 16 + lz] = cv.top(bx + lx, bz + lz);
        BlockData vine = bd("minecraft:vine"), moss = bd("minecraft:moss_block"), lichen = bd("minecraft:glow_lichen[down=false,up=false,north=false,south=false,east=false,west=false]"),
                roots = bd("minecraft:hanging_roots"), coal = bd("minecraft:coal_ore"), iron = bd("minecraft:iron_ore"), copper = bd("minecraft:copper_ore"),
                emerald = bd("minecraft:emerald_ore"), amethyst = bd("minecraft:amethyst_block"), bud = bd("minecraft:amethyst_cluster");
        int[][] dirs = {{1, 0, 0}, {-1, 0, 1}, {0, 1, 2}, {0, -1, 3}};
        String[] face = {"west", "east", "north", "south"};    // the side of the AIR block that touches the wall (vine/lichen attach)
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            Terrain.Col c = cols[lx * 16 + lz];
            if (!WorldGen.ours(c) || c.farlands < 0.5) continue;
            int x = bx + lx, z = bz + lz, h = top[lx * 16 + lz];
            for (int[] d : dirs) {
                int nx = lx + d[0], nz = lz + d[1];
                if (nx < 0 || nz < 0 || nx > 15 || nz > 15) continue;
                int nh = top[nx * 16 + nz];
                int drop = h - nh;
                if (drop < 6) continue;                                       // a real wall face, seen from the lower column
                long q = hash(t.seed, x * 4 + d[2], z, 0xFD1);
                int ax = x + d[0], az = z + d[1];
                String f = face[d[2]];
                // curtains of vines / moss from the top edge
                if ((q & 15) < 2) {
                    int len = 3 + (int) ((q >>> 3) % Math.min(18, drop));
                    BlockData v = bd("minecraft:vine[" + f + "=true]");
                    for (int y = h; y > h - len && y > nh; y--) if (cv.type(ax, y, az).isAir() && cv.type(x, y, z).isSolid()) cv.set(ax, y, az, v); else break;   // AUDIT: only on real rock
                } else if ((q & 15) == 2) {
                    for (int y = h; y > h - 3; y--) cv.set(x, y, z, moss);
                }
                // glow lichen low down in the shade, ore streaks in the face
                for (int y = nh + 1; y < h; y++) {
                    long r = hash3(t.seed, x, y, z, 0xFD2 + d[2]);
                    if (!cv.type(ax, y, az).isAir()) continue;
                    if (y < nh + 12 && (r & 63) == 0 && cv.type(x, y, z).isSolid()) cv.set(ax, y, az, bd("minecraft:glow_lichen[" + f + "=true]"));   // AUDIT: lichen hung on a cave's air
                    int ore = (int) ((r >>> 8) & 1023);
                    if (cv.type(x, y, z) == Material.STONE) {
                        if (ore < 9) cv.set(x, y, z, coal);
                        else if (ore < 14) cv.set(x, y, z, iron);
                        else if (ore < 18) cv.set(x, y, z, copper);
                        else if (ore == 18) cv.set(x, y, z, emerald);
                        else if (ore == 19 && y < nh + 30) { cv.set(x, y, z, amethyst); cv.set(ax, y, az, bd("minecraft:amethyst_cluster[facing=" + opposite(f) + "]")); }
                    }
                }
                // a spring out of a notch
                if ((q >>> 12 & 511) == 0 && drop > 14) {
                    int y = nh + 6 + (int) ((q >>> 21) % (drop - 8));
                    cv.set(x, y, z, y < Layout.SEA + 20 && (q >>> 30 & 3) == 0 ? WorldGen.Blocks.LAVA : WorldGen.Blocks.WATER);
                    cv.set(x, y + 1, z, WorldGen.Blocks.STONE);
                }
                // a miners' scaffold bolted to the face
                if ((q >>> 40 & 1023) < 3 && drop > 16 && lx > 2 && lx < 13 && lz > 2 && lz < 13) scaffold(cv, ax, nh, az, d, Math.min(drop, 30), f);
            }
            // hanging roots / dripstone under overhangs (air under rock inside the column)
            for (int y = h - 2; y > h - 40 && y > cv.minY + 8; y--) {
                if (cv.type(x, y, z).isAir() && cv.type(x, y + 1, z).isSolid()) {
                    long r = hash3(t.seed, x, y, z, 0xFD3);
                    if ((r & 15) == 0) cv.set(x, y, z, roots);
                    else if ((r & 31) == 1) cv.set(x, y, z, bd("minecraft:pointed_dripstone[vertical_direction=down,thickness=tip]"));
                    break;
                }
            }
        }
    }

    static String opposite(String f) { return switch (f) { case "west" -> "east"; case "east" -> "west"; case "north" -> "south"; default -> "north"; }; }

    static void scaffold(Canvas cv, int x, int ground, int z, int[] d, int height, String f) {
        BlockData post = bd("minecraft:spruce_fence"), plank = bd("minecraft:spruce_planks"), slab = bd("minecraft:spruce_slab[type=top]"),
                ladder = bd("minecraft:ladder[facing=" + opposite(f) + "]"), rail = bd("minecraft:rail"), lantern = bd("minecraft:lantern[hanging=true]");
        int px = d[1] != 0 ? 1 : 0, pz = d[0] != 0 ? 1 : 0;               // along the wall
        for (int y = ground + 1; y <= ground + height; y++) {
            cv.set(x, y, z, ladder);
            cv.set(x + px * 2, y, z + pz * 2, post);
            cv.set(x - px * 2, y, z - pz * 2, post);
            if ((y - ground) % 8 == 0) for (int k = -2; k <= 2; k++) {
                cv.set(x + px * k + d[0], y, z + pz * k + d[1], slab);
                if (k == 0) cv.set(x + d[0], y - 1, z + d[1], lantern);
            }
        }
        for (int k = -2; k <= 2; k++) { cv.set(x + px * k + d[0], ground + height, z + pz * k + d[1], plank); cv.set(x + px * k + d[0], ground + height + 1, z + pz * k + d[1], rail); }
    }
}
