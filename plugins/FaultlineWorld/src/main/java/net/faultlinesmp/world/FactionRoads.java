package net.faultlinesmp.world;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;

/**
 * Owner: "Paths to every single place for the faction", "a path to the statue", "a path to the giant tower", "floating
 * bridge", "path ends when going to the tree house". Every land faction's places are joined by roads, drawn on a chunk's
 * FIRST LOAD (Life.onChunk, on the real blocks, after Terraform's trees), each chunk drawing only its own part.
 *
 * A road is GRADED: its height comes from a profile worked out once per seed from Terraform's ground (pure, the same for
 * every chunk): eased, never steeper than half a block a block, pinned to the builds' floors where it meets them. Where the
 * ground is lower the road stands on a bank of the faction's rock (a viaduct on piers over a valley); where it is higher it
 * cuts through; over water it is a bridge at least two above the sea on piers down to the bed. Half steps are slabs, so it
 * is walked without jumping. Trees, leaves and plants over it are cleared; lantern posts every 16 blocks.
 */
final class FactionRoads {
    private FactionRoads() {}

    /** A faction's look: surface, its variety, edge, the half-step slab, the bank, the post and the bridge's deck + piers. */
    record Look(String top, String top2, String edge, String slab, String bank, String post, String light, String deck, String deckSlab, String pier) {}

    static final Look JUNGLE = new Look("minecraft:dirt_path", "minecraft:coarse_dirt", "minecraft:mossy_cobblestone", "minecraft:mossy_cobblestone_slab",
            "minecraft:mossy_cobblestone", "minecraft:mossy_cobblestone_wall", "minecraft:lantern", "minecraft:spruce_planks", "minecraft:spruce_slab", "minecraft:spruce_log");
    static final Look MOUNTAIN = new Look("minecraft:cobblestone", "minecraft:andesite", "minecraft:stone_bricks", "minecraft:cobblestone_slab",
            "minecraft:stone_bricks", "minecraft:stone_brick_wall", "minecraft:lantern", "minecraft:stone_bricks", "minecraft:stone_brick_slab", "minecraft:stone_bricks");
    static final Look ICE = new Look("minecraft:gravel", "minecraft:polished_diorite", "minecraft:packed_ice", "minecraft:diorite_slab",
            "minecraft:polished_diorite", "minecraft:spruce_fence", "minecraft:soul_lantern", "minecraft:spruce_planks", "minecraft:spruce_slab", "minecraft:spruce_log");
    static final Look SKY = new Look("minecraft:dirt_path", "minecraft:gravel", "minecraft:cobblestone", "minecraft:cobblestone_slab",
            "minecraft:cobblestone", "minecraft:cobblestone_wall", "minecraft:lantern", "minecraft:oak_planks", "minecraft:oak_slab", "minecraft:oak_log");

    /** One road: its middle line (one point a block) with heights, its look. */
    record Road(double[] xs, double[] zs, double[] hs, Look look, int minX, int minZ, int maxX, int maxZ) {}

    /** An end of a road: a point, the height to pin it to (or MIN_VALUE = the ground), how far in from it the road starts. */
    record End(int x, int z, int y) {}

    private static final Map<Long, List<Road>> ROADS = new ConcurrentHashMap<>();

    static List<Road> roads(Terrain t) {
        return ROADS.computeIfAbsent(t.seed, k -> {
            List<Road> out = new ArrayList<>();
            // jungle: the shrine to the tree house, Himeji and the ghost statue; the tree house to Himeji
            End js = shrineEnd(t, "jungle"), tree = treeDoor(t), him = siteEnd(t, "jungle/himeji_castle"), ghost = siteEnd(t, "jungle/ghost_statue");
            add(out, t, js, tree, JUNGLE); add(out, t, js, him, JUNGLE); add(out, t, js, ghost, JUNGLE); add(out, t, tree, him, JUNGLE);
            // mountain: the shrine to the castle, the castle to the statue and out to the giant tower in the sea
            End ms = shrineEnd(t, "mountain"), castle = siteEnd(t, "mountain/fantasy_castle"), angel = siteEnd(t, "mountain/angel_statue"),
                    tower = siteEnd(t, "mountain/giant_tower");
            add(out, t, ms, castle, MOUNTAIN); add(out, t, castle, angel, MOUNTAIN); add(out, t, castle, tower, MOUNTAIN); add(out, t, ms, angel, MOUNTAIN);
            // ice: the shrine to the cathedral and the sightless angel; the cathedral to the angel
            End is = shrineEnd(t, "ice"), cath = siteEnd(t, "ice/cathedral"), sight = siteEnd(t, "ice/sightless_angel_statue");
            add(out, t, is, cath, ICE); add(out, t, is, sight, ICE); add(out, t, cath, sight, ICE);
            // sky: on the land under the sky kingdom, from the stair tower's door to the waterfall's pool
            add(out, t, new End(Structures.STAIR_X - 14, Structures.STAIR_Z - 2, Integer.MIN_VALUE),
                    new End(Structures.FALL_X + 8, Structures.FALL_Z + 12, Integer.MIN_VALUE), SKY);
            return out;
        });
    }

    static End shrineEnd(Terrain t, String faction) {
        Shrines.Placed p = Shrines.of(t, faction);
        if (p == null) return null;
        return new End(p.x(), p.z() + Shrines.HALF + 6, p.y());      // in front of its stair (south)
    }

    static End siteEnd(Terrain t, String file) {
        Layout.Site s = Sites.site(t, file);
        Schematic sc = s == null ? null : Sites.LOADED.get(file);
        if (sc == null) return null;
        int oy = Sites.oy(t, s, sc);
        int y = s.shape() == Layout.Shape.FLAT ? oy + sc.floorY : s.shape() == Layout.Shape.SEABED || s.shape() == Layout.Shape.SEA ? Layout.SEA + 2 : Integer.MIN_VALUE;
        return new End(s.x(), s.z(), y);
    }

    /** The tree house's door (the trunk's spruce door at layer 14, east side in the schematic; turned with the build). */
    static End treeDoor(Terrain t) {
        Layout.Site s = Sites.site(t, "jungle/tree_house");
        Schematic sc = s == null ? null : Sites.LOADED.get("jungle/tree_house");
        if (sc == null) return null;
        int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, oy = Sites.oy(t, s, sc);
        for (int x = 0; x < sc.sx; x++) for (int z = 0; z < sc.sz; z++) {
            int i = sc.find(x, 14, z);
            if (i >= 0 && sc.paletteNames[i].startsWith("minecraft:spruce_door") && sc.paletteNames[i].contains("half=lower")) {
                String n = sc.paletteNames[i];
                int f = n.contains("facing=west") ? 0 : n.contains("facing=east") ? 1 : n.contains("facing=north") ? 2 : 3;
                // the door faces into the trunk; the way in is from the other side
                int dx = f == 0 ? 1 : f == 1 ? -1 : 0, dz = f == 2 ? 1 : f == 3 ? -1 : 0;
                return new End(ox + x + dx * 3, oz + z + dz * 3, oy + 13);
            }
        }
        return new End(s.x(), s.z(), oy + sc.floorY);
    }

    static void add(List<Road> out, Terrain t, End a, End b, Look look) {
        if (a == null || b == null) return;
        double len = Math.hypot(b.x() - a.x(), b.z() - a.z());
        if (len < 8) return;
        int n = (int) Math.ceil(len) + 1;
        double ux = (b.x() - a.x()) / len, uz = (b.z() - a.z()) / len, px = -uz, pz = ux;
        double[] xs = new double[n], zs = new double[n], hs = new double[n];
        for (int i = 0; i < n; i++) {
            double s = Math.min(i, len);
            double env = Math.sin(Math.PI * s / len);
            double wob = env * env * (11 * Math.sin(s / 41.0 + a.x() * 0.01) + 4 * Math.sin(s / 15.0 + a.z() * 0.01));
            xs[i] = a.x() + ux * s + px * wob;
            zs[i] = a.z() + uz * s + pz * wob;
            int h = TerraHook.height(t.seed, (int) Math.round(xs[i]), (int) Math.round(zs[i]));
            hs[i] = Math.max(h, Layout.SEA + 2);                        // over water: a bridge two above the sea
        }
        // pinned ends: inside a build / shrine the road takes its floor's height (and eases out from it over 40 blocks)
        pin(hs, a.y(), xs, zs, true);
        pin(hs, b.y(), xs, zs, false);
        // ease, then no steeper than half a block a block either way
        double[] e = new double[n];
        for (int i = 0; i < n; i++) { double sum = 0; int c = 0; for (int d = -6; d <= 6; d++) if (i + d >= 0 && i + d < n) { sum += hs[i + d]; c++; } e[i] = sum / c; }
        if (a.y() != Integer.MIN_VALUE) e[0] = a.y();
        if (b.y() != Integer.MIN_VALUE) e[n - 1] = b.y();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 1; i < n; i++) e[i] = Math.max(e[i - 1] - 0.5, Math.min(e[i - 1] + 0.5, e[i]));
            for (int i = n - 2; i >= 0; i--) e[i] = Math.max(e[i + 1] - 0.5, Math.min(e[i + 1] + 0.5, e[i]));
        }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            minX = Math.min(minX, (int) xs[i]); maxX = Math.max(maxX, (int) xs[i]);
            minZ = Math.min(minZ, (int) zs[i]); maxZ = Math.max(maxZ, (int) zs[i]);
        }
        out.add(new Road(xs, zs, e, look, minX - 8, minZ - 8, maxX + 8, maxZ + 8));
    }

    /** From an end, while the road is on a build or a shrine, it is at the end's height; then it eases to the ground. */
    static void pin(double[] hs, int y, double[] xs, double[] zs, boolean fromStart) {
        if (y == Integer.MIN_VALUE) return;
        int n = hs.length;
        int inside = 0;
        for (int k = 0; k < n; k++) {
            int i = fromStart ? k : n - 1 - k;
            if (Sites.near((int) xs[i], (int) zs[i], 2) || Shrines.near((int) xs[i], (int) zs[i], 4)) inside = k; else if (k > inside + 2) break;
        }
        for (int k = 0; k < n; k++) {
            int i = fromStart ? k : n - 1 - k;
            if (k <= inside) hs[i] = y;
            else if (k <= inside + 40) { double f = (k - inside) / 40.0; f = f * f * (3 - 2 * f); hs[i] = y + (hs[i] - y) * f; }
        }
    }

    // ------------------------------------------------------------------ drawing

    static void paint(Terrain t, Chunk ch) {
        if (!Sites.ready) return;
        World w = ch.getWorld();
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        for (Road r : roads(t)) {
            if (r.maxX() < bx || r.minX() > bx + 15 || r.maxZ() < bz || r.minZ() > bz + 15) continue;
            draw(t, w, bx, bz, r);
        }
    }

    static boolean soft(Material m) {
        return m.isAir() || Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m) || m == Material.VINE || m == Material.SHORT_GRASS || m == Material.TALL_GRASS
                || m == Material.FERN || m == Material.LARGE_FERN || Tag.FLOWERS.isTagged(m) || m == Material.BAMBOO || m == Material.COCOA
                || m == Material.MOSS_CARPET || m == Material.DEAD_BUSH || m == Material.SWEET_BERRY_BUSH || m == Material.SNOW
                || m.name().endsWith("_SAPLING") || m == Material.BROWN_MUSHROOM || m == Material.RED_MUSHROOM || m == Material.POWDER_SNOW
                || m == Material.PALE_HANGING_MOSS || m == Material.MANGROVE_ROOTS || m == Material.HANGING_ROOTS;
    }

    /** True where a build's own blocks stand (the road stops there; the tree house's open ground isn't one). */
    static boolean blocked(Terrain t, int x, int z) {
        if (Shrines.near(x, z, 1)) return true;
        if (!Sites.near(x, z, 1)) return false;
        for (Layout.Site s : Sites.placed(t)) {
            Schematic sc = Sites.LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, lx = x - ox, lz = z - oz;
            if (lx < -1 || lz < -1 || lx > sc.sx || lz > sc.sz) continue;
            if (!Sites.STRIP_GROUND.contains(s.file())) return true;
            // the tree house: only where something of the tree stands within 4 of its floor
            for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) {
                int cx = lx + ax, cz = lz + az;
                if (cx < 0 || cz < 0 || cx >= sc.sx || cz >= sc.sz) continue;
                for (int ly = sc.floorY - 1; ly <= sc.floorY + 4; ly++) {
                    int i = sc.find(cx, ly, cz);
                    if (i >= 0 && sc.palette[i] != Sites.STRIPPED) return true;
                }
            }
        }
        return false;
    }

    static void draw(Terrain t, World w, int bx, int bz, Road r) {
        Look L = r.look();
        BlockData top = bd(L.top()), top2 = bd(L.top2()), edge = bd(L.edge()), slab = bd(L.slab() + "[type=bottom]"), bank = bd(L.bank()),
                post = bd(L.post()), light = bd(L.light()), deck = bd(L.deck()), deckSlab = bd(L.deckSlab() + "[type=bottom]"), pier = bd(L.pier()),
                air = WorldGen.Blocks.AIR;
        int n = r.xs().length;
        for (int x = bx; x < bx + 16; x++) for (int z = bz; z < bz + 16; z++) {
            // the nearest point of the middle line
            int best = -1; double bd2 = 30;
            for (int i = 0; i < n; i++) {
                double dx = x - r.xs()[i], dz = z - r.zs()[i];
                if (Math.abs(dx) > 6 || Math.abs(dz) > 6) continue;
                double d2 = dx * dx + dz * dz;
                if (d2 < bd2) { bd2 = d2; best = i; }
            }
            if (best < 0) continue;
            double d = Math.sqrt(bd2);
            if (d > 3.6 || blocked(t, x, z)) continue;
            double hh = r.hs()[best];
            int y = (int) Math.floor(hh);
            boolean half = hh - y >= 0.5;
            // the real ground under it (through plants, leaves, logs: trees on the road go)
            int g = w.getHighestBlockYAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Material gm = w.getBlockAt(x, g, z).getType();
            while (g > y - 40 && (soft(gm))) { g--; gm = w.getBlockAt(x, g, z).getType(); }
            boolean wet = gm == Material.WATER || w.getBlockAt(x, g + 1, z).getType() == Material.WATER || gm == Material.ICE;
            int bed = g;
            if (wet) { while (bed > y - 80 && (w.getBlockAt(x, bed, z).isLiquid() || w.getBlockAt(x, bed, z).getType() == Material.ICE)) bed--; }
            boolean bridge = wet || y - g > 6;
            long q = hash(t.seed, x, z, 0x7A3);
            boolean rim = d > 2.5;
            if (d <= 2.6) {
                // the deck / the road's top
                BlockData b = bridge ? deck : rim ? edge : (q & 7) == 0 ? top2 : top;
                set(w, x, y, z, b);
                if (half) set(w, x, y + 1, z, bridge ? deckSlab : slab);
                // clear over it: cut through rises, trees and plants
                for (int yy = y + (half ? 2 : 1); yy <= y + 5; yy++) if (!w.getBlockAt(x, yy, z).getType().isAir()) set(w, x, yy, z, air);
                for (int yy = y + 6; yy <= y + 14; yy++) { Material m = w.getBlockAt(x, yy, z).getType(); if (Tag.LEAVES.isTagged(m) || Tag.LOGS.isTagged(m) || m == Material.VINE) set(w, x, yy, z, air); else break; }
                // under it
                if (!bridge) for (int yy = y - 1; yy > g; yy--) set(w, x, yy, z, bank);
                else {
                    set(w, x, y - 1, z, bridge && !wet ? bank : pier);
                    // piers every 8 blocks along it, under both sides and the middle, down to the ground / the sea bed
                    if (best % 8 == 0 && (d < 0.6 || d > 1.6)) for (int yy = y - 2; yy > bed; yy--) set(w, x, yy, z, pier);
                }
            } else {
                // the shoulder: railings on a bridge, a grassy bank beside a raised road, cut back over a cutting
                if (bridge) {
                    set(w, x, y, z, deck);
                    set(w, x, y + 1, z, bd(L.post()));
                    if (best % 8 == 0) for (int yy = y - 1; yy > bed; yy--) set(w, x, yy, z, pier);
                } else {
                    for (int yy = y + 2; yy <= y + 5; yy++) { Block bl = w.getBlockAt(x, yy, z); if (!bl.getType().isAir()) set(w, x, yy, z, air); }
                    if (g < y) { for (int yy = y - 1; yy > g; yy--) set(w, x, yy, z, bank); set(w, x, y, z, edge); }
                    else if (g >= y + 1) set(w, x, y + 1, z, air);
                    // a lantern post every 16 blocks, alternating sides
                    if (best % 16 == 8 && (((best / 16) & 1) == 0) == (Math.sin(Math.atan2(z - r.zs()[best], x - r.xs()[best])) >= 0)) {
                        int gy = Math.max(y, g);
                        set(w, x, gy + 1, z, post); set(w, x, gy + 2, z, post); set(w, x, gy + 3, z, light);
                    }
                }
            }
        }
    }

    static void set(World w, int x, int y, int z, BlockData b) {
        if (y <= w.getMinHeight() || y >= w.getMaxHeight()) return;
        w.getBlockAt(x, y, z).setBlockData(b, false);
    }
}
