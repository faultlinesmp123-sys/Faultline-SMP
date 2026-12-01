package net.faultlinesmp.world;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.EnumSet;
import java.util.Set;

import static net.faultlinesmp.world.Infernal.*;

/**
 * THE LOWLAND INFERNAL: the biome down in the Nether itself, at the height of every other Nether biome. Nothing is generated:
 * the Nether's own caves, shelves and ceilings stay, and their surfaces are re-skinned (crimson crust, soul soil, blackstone,
 * glowing veins), set alight, and planted with burning trees, flame vents, obelisks, crystal bursts and broken columns; teeth
 * hang from the ceilings. Only natural Nether blocks are ever changed, and things are only put into air, so anything a player
 * built stays. Run once per chunk by {@link InfernalLife}.
 */
final class InfernalLow {
    private InfernalLow() {}

    private static final Set<Material> GROUND = EnumSet.of(Material.NETHERRACK, Material.CRIMSON_NYLIUM, Material.WARPED_NYLIUM, Material.SOUL_SAND,
            Material.SOUL_SOIL, Material.GRAVEL, Material.BASALT);
    private static final Set<Material> SOFT = EnumSet.of(Material.FIRE, Material.SOUL_FIRE, Material.CRIMSON_ROOTS, Material.WARPED_ROOTS,
            Material.NETHER_SPROUTS, Material.CRIMSON_FUNGUS, Material.WARPED_FUNGUS, Material.TWISTING_VINES, Material.TWISTING_VINES_PLANT);

    /** @return how many blocks were changed */
    static int apply(Chunk ch, int bx, int bz, int yLo, int yHi) {
        int changed = 0;
        Material[] col = new Material[128];
        // up to three things stand in a chunk: where, decided by its place in the world
        int[] fx = new int[3], fz = new int[3]; boolean[] used = new boolean[3];
        for (int i = 0; i < 3; i++) { fx[i] = 3 + ri(bx + i * 7, bz, 320, 10); fz[i] = 3 + ri(bx, bz + i * 7, 321, 10); }
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            int lx = bx + x, lz = bz + z;
            double lo = lowOut(lx, lz);
            if (lo >= 1 || InfernalPrison.footprint(lx, lz)) continue;
            if (lo > 0.88 && ri(lx, lz, 310, 100) < (lo - 0.88) * 830) continue;        // a ragged edge: it thins out into its neighbours
            if (Math.abs(lx - PX) <= 9 && lz <= ASC_Z0 + 2 && lz >= FOOT_Z) continue;         // the Ascent is its own
            if (Math.hypot(lx - PX, lz - (FOOT_Z - 24)) <= 30) continue;                       // and the rotunda at its foot
            int top = Math.min(yHi, out(lx, lz) < 1 ? CRUST - 1 : 122);                 // under the plateau only up to its crust
            for (int y = Math.max(4, yLo - 6); y <= Math.min(127, top + 3); y++) col[y] = ch.getBlock(x, y, z).getType();
            for (int y = top; y >= yLo; y--) {
                Material m = col[y];
                // warped things turn crimson: one biome, one colour
                BlockData swap = switch (m) {
                    case WARPED_STEM -> b("crimson_stem[axis=y]"); case WARPED_HYPHAE -> b("crimson_hyphae[axis=y]");
                    case WARPED_WART_BLOCK -> WART; case WARPED_NYLIUM -> NYLIUM; default -> null; };
                if (swap != null && m != Material.WARPED_NYLIUM) { ch.getBlock(x, y, z).setBlockData(swap, false); changed++; continue; }
                Material a1 = col[y + 1], a2 = col[y + 2];
                boolean open1 = a1.isAir() || SOFT.contains(a1);
                if (GROUND.contains(m) && open1 && (a2.isAir() || SOFT.contains(a2))) {
                    // the ground
                    double n = vn(lx / 9.0, lz / 9.0, 30), ridge = Math.abs(vn(lx / 26.0, lz / 26.0, 31) - 0.5);
                    BlockData topB = ridge < 0.025 ? (ri(lx, lz, 32, 4) == 0 ? CRYING : ri(lx, lz, 33, 5) == 0 ? GILDED : b("crimson_hyphae[axis=y]"))
                            : n > 0.72 ? BLACKSTONE : n < 0.2 ? SOUL_SOIL : ri(lx, lz + y, 33, 3) == 0 ? NETHERRACK : NYLIUM;
                    Block g = ch.getBlock(x, y, z);
                    if (g.getType() != topB.getMaterial()) { g.setBlockData(topB, false); changed++; }
                    int r = ri(lx * 31 + y, lz, 36, 100);
                    BlockData deco = topB == NETHERRACK && r < 22 ? FIRE : topB == SOUL_SOIL && r < 6 ? SOUL_FIRE
                            : topB == NYLIUM && r < 14 ? b(r < 8 ? "crimson_roots" : r < 12 ? "nether_sprouts" : "crimson_fungus") : AIR;
                    // something standing here?
                    int head = 0; while (head < 26 && y + 1 + head < 127 && (head < 2 || ch.getBlock(x, y + 1 + head, z).getType().isAir())) head++;      // 26 = no ceiling in reach
                    boolean built = false;
                    for (int i = 0; i < 3 && !built; i++) if (!used[i] && fx[i] == x && fz[i] == z && head >= 8 && ri(bx + i, bz - i, 322, 100) < 55) {
                        used[i] = true; built = true;
                        changed += feature(ch, x, y, z, head, ri(bx * 3 + i, bz * 5 + y, 323, 10));
                    }
                    if (!built) { Block d1 = ch.getBlock(x, y + 1, z); if (d1.getType() != deco.getMaterial()) { d1.setBlockData(deco, false); changed++; } }
                } else if (m.isAir() && (a1 == Material.NETHERRACK || a1 == Material.BASALT || a1 == Material.BLACKSTONE) && ri(lx * 7 + y, lz, 311, 26) == 0) {
                    // a tooth from the ceiling, where there's room to walk under it
                    int len = 1 + ri(lx, lz * 3 + y, 312, 4);
                    boolean room = y - len - 3 >= Math.max(4, yLo - 6);
                    for (int i = 1; room && i <= len + 3; i++) if (!col[y - i].isAir()) room = false;
                    if (room) for (int i = 0; i < len; i++) { ch.getBlock(x, y - i, z).setBlockData(i == len - 1 ? BASALT : ri(lx + i, lz, 313, 3) == 0 ? BLACKSTONE : NETHERRACK, false); col[y - i] = Material.BASALT; changed++; }
                }
            }
        }
        return changed;
    }

    private static int put(Chunk ch, int x, int y, int z, BlockData d) {
        if (x < 0 || x > 15 || z < 0 || z > 15 || y < 6 || y > 126) return 0;
        Block b = ch.getBlock(x, y, z);
        if (!b.getType().isAir() && !SOFT.contains(b.getType())) return 0;
        b.setBlockData(d, false);
        return 1;
    }

    /** One thing on the ground at (x, y + 1, z), never taller than the room over it. */
    private static int feature(Chunk ch, int x, int y, int z, int head, int kind) {
        int n = 0, max = head - 2;
        switch (kind) {
            case 0, 1, 2, 3 -> {                                       // a burning tree: a charred trunk, boughs, a crown of fire
                int h = Math.min(max, 5 + ri(x + y, z, 330, 5));
                for (int i = 1; i <= h; i++) n += put(ch, x, y + i, z, i > h - 2 && kind == 0 ? b("basalt[axis=y]") : STEM);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 1; dy++) {
                    int d = Math.abs(dx) + Math.abs(dz) + Math.abs(dy) * 2;
                    if (d == 0 || d > 3 || ri(x * 5 + dx + dy, z * 3 + dz, 331, 4) == 0) continue;
                    n += put(ch, x + dx, y + h + dy, z + dz, d == 1 && dy == 0 ? HYPHAE : NETHERRACK);
                    if (dy == 1 || d == 3) n += put(ch, x + dx, y + h + dy + 1, z + dz, FIRE);
                }
                n += put(ch, x, y + h + 1, z, NETHERRACK); n += put(ch, x, y + h + 2, z, FIRE);
                if (kind == 3) n += put(ch, x + 1, y + h - 1, z, SHROOM);
            }
            case 4, 5 -> {                                             // a flame vent: a magma mound, fire round a soul flame
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    int d = Math.abs(dx) + Math.abs(dz);
                    if (d > 3) continue;
                    if (d <= 1) { n += put(ch, x + dx, y + 1, z + dz, d == 0 ? SOUL_SOIL : MAGMA); if (d == 0) n += put(ch, x, y + 2, z, SOUL_FIRE); }
                    else { n += put(ch, x + dx, y + 1, z + dz, d == 2 ? NETHERRACK : AIR); if (d == 2) n += put(ch, x + dx, y + 2, z + dz, FIRE); }
                }
            }
            case 7 -> {                                                // a pillar from the floor to the ceiling (an obelisk where there is no ceiling in reach)
                if (head >= 26) { n += feature(ch, x, y, z, head, 6); break; }
                for (int i = 1; i <= head + 1; i++) {
                    boolean end = i <= 2 || i >= head - 1, ring = i % 6 == 0;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        int d = Math.abs(dx) + Math.abs(dz);
                        if (d == 2 && !end) continue;
                        if (d == 1 && !end && !ring && i % 6 != 3) { n += put(ch, x + dx, y + i, z + dz, PBLACK); continue; }
                        n += put(ch, x + dx, y + i, z + dz, d == 0 ? (i % 4 == 0 ? MAGMA : BLACKSTONE) : end ? (d == 2 ? PBB : CHISEL) : ring ? GILDED : PBASALT);
                    }
                }
            }
            case 6 -> {                                                // an obelisk: a stepped foot, a basalt shaft, a skull or a soul light
                int h = Math.min(max, 7 + ri(x, z + y, 332, 8));
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) n += put(ch, x + dx, y + 1, z + dz, dx == 0 && dz == 0 ? PBASALT : Math.abs(dx) + Math.abs(dz) == 1 ? PBB : slab("polished_blackstone_brick", false));
                for (int i = 2; i <= h; i++) n += put(ch, x, y + i, z, i % 5 == 0 ? CHISEL : i == h ? GILDED : PBASALT);
                n += put(ch, x, y + h + 1, z, kind == 6 ? b("wither_skeleton_skull[rotation=" + ri(x, z, 333, 16) + "]") : b("soul_lantern[hanging=false]"));
            }
            case 8 -> {                                                // a burst of obsidian shards
                for (int i = 0; i < 5; i++) {
                    int dx = ri(x + i, z, 334, 5) - 2, dz = ri(x, z + i, 335, 5) - 2, h = Math.min(max, 2 + ri(x * 3 + i, z * 7, 336, 6));
                    for (int j = 1; j <= h; j++) n += put(ch, x + dx, y + j, z + dz, j == h ? CRYING : (i + j) % 4 == 0 ? CRYING : OBSIDIAN);
                }
            }
            default -> {                                               // a column that fell long ago: its stump, its drums on the ground
                for (int i = 1; i <= Math.min(max, 3); i++) for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) n += put(ch, x + dx, y + i, z + dz, i == 1 ? CHISEL : PBASALT);
                for (int i = 0; i <= 5; i++) if (i != 2) n += put(ch, x - 2 + i, y + 1, z - 2, b("polished_basalt[axis=x]"));
            }
        }
        return n;
    }
}
