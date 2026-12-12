package net.faultlinesmp.world;

import org.bukkit.block.data.BlockData;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * 2.0 rework: the five faction SHRINES, each its own building (the old one was one temple re-coloured five times). Each
 * holds THE faction's admin block (one command block) in its sanctum.
 *
 *  MOUNTAIN  The Forge of the Mountain King: a stepped deepslate hall on a granite terrace, two stone guardians with axes
 *            either side of a great arched gate, lava channels down the hall, a forge, chains and anvils, a snow-capped roof.
 *  JUNGLE    The Temple of the Serpent: a five-tier mossy step pyramid with a stair up the front, serpent heads on its
 *            corners, vines, a leaf-roofed sanctum on top and a jaguar statue by the stair.
 *  ICE       The Frost Spire: a hexagonal snow terrace, a ring of packed / blue ice crystals, one great ice spire over a
 *            sunken sanctum with a frozen altar, a glowing core and icicles.
 *  OCEAN     The Temple of the Tides: on the sea floor, a ring of prismarine columns round a sealed glass bubble (air inside)
 *            with a conduit on its crown, coral gardens, a dark oak door airlock (water never flows into a door).
 *  SKY       The Celestial Observatory: on its own floating island, a white quartz rotunda with a copper dome, a great gold
 *            armillary ring round it, a telescope, cloud banks and hanging lanterns.
 *
 * Placed like the land builds: near Layout.CORES' spot on the flattest dry ground, clear of the builds.
 */
final class Shrines {
    private Shrines() {}

    static final int HALF = 22;                         // every shrine fits a 45 x 45 box round its middle
    static final int TALL = 44;                         // and goes at most this high over its floor

    /** A placed shrine: faction, middle, floor y. */
    record Placed(String faction, int x, int z, int y) {}

    private static final Map<Long, List<Placed>> PLACED = new ConcurrentHashMap<>();

    static List<Placed> placed(Terrain t) {
        List<Placed> got = PLACED.get(t.seed);
        if (got != null) return got;
        if (Sites.mainThread()) return List.of(); // crash audit: the server thread never waits for (or does) placement
        synchronized (PLACED) {
            got = PLACED.get(t.seed);
            if (got == null) { got = resolve(t); PLACED.put(t.seed, got); }
            return got;
        }
    }

    static Placed of(Terrain t, String faction) {
        for (Placed p : placed(t)) if (p.faction().equals(faction)) return p;
        return null;
    }

    static List<Placed> resolve(Terrain t) {
        List<Placed> out = new ArrayList<>();
        List<Layout.Site> sites = Sites.placed(t);
        for (Layout.Core c : Layout.CORES) {
            switch (c.faction()) {
                case "sky" -> out.add(new Placed("sky", c.x(), c.z(), c.y()));
                case "ocean" -> out.add(new Placed("ocean", c.x(), c.z(), OceanFaction.SEABED + 1));
                default -> {
                    double best = Double.MAX_VALUE; int bx = c.x(), bz = c.z(), by = Layout.SEA + 4;
                    for (int dx = -200; dx <= 200; dx += 16) for (int dz = -200; dz <= 200; dz += 16) {
                        if (dx * dx + dz * dz > 200 * 200) continue;
                        int x = c.x() + dx, z = c.z() + dz;
                        boolean clash = false;
                        for (Layout.Site s : sites) {
                            Schematic sc = Sites.LOADED.get(s.file());
                            int hx = (sc != null ? sc.sx / 2 : 40) + HALF + 20, hz = (sc != null ? sc.sz / 2 : 40) + HALF + 20;
                            if (Math.abs(x - s.x()) < hx && Math.abs(z - s.z()) < hz) { clash = true; break; }
                        }
                        if (clash) continue;
                        double sum = 0, sq = 0; int wet = 0, n = 0;
                        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
                            int h = TerraHook.height(t.seed, x + i * 10, z + j * 10);
                            if (h < Layout.SEA + 1) wet++;
                            sum += h; sq += (double) h * h; n++;
                        }
                        double mean = sum / n, sd = Math.sqrt(Math.max(0, sq / n - mean * mean));
                        double score = wet * 80 + sd * 3 + Math.hypot(dx, dz) * 0.05 + Math.max(0, mean + TALL - Layout.BEDROCK_TOP) * 5;
                        if (score < best) { best = score; bx = x; bz = z; by = (int) Math.round(mean) + 1; }
                    }
                    out.add(new Placed(c.faction(), bx, bz, Math.max(Layout.SEA + 2, Math.min(by, Layout.BEDROCK_TOP - TALL))));
                }
            }
        }
        return List.copyOf(out);
    }

    /** Inside a shrine's box (protected). */
    static boolean in(Terrain t, int x, int y, int z) {
        for (Placed p : placed(t)) {
            if (Math.abs(x - p.x()) > HALF + 2 || Math.abs(z - p.z()) > HALF + 2) continue;
            if (y >= p.y() - 8 && y <= p.y() + TALL + 2) return true;
        }
        return false;
    }

    static boolean near(int x, int z, int pad) {
        List<Placed> l = PLACED.isEmpty() ? null : PLACED.values().iterator().next();
        if (l == null) { for (Layout.Core c : Layout.CORES) if (Math.abs(x - c.x()) <= HALF + pad && Math.abs(z - c.z()) <= HALF + pad) return true; return false; }
        for (Placed p : l) if (Math.abs(x - p.x()) <= HALF + pad && Math.abs(z - p.z()) <= HALF + pad) return true;
        return false;
    }

    static void paint(Canvas cv, Terrain t) {
        for (Placed p : placed(t)) {
            if (!cv.touches(p.x() - HALF - 14, p.z() - HALF - 14, p.x() + HALF + 14, p.z() + HALF + 14)) continue;
            Pen g = new Pen(cv, t, p.x(), p.y(), p.z());
            switch (p.faction()) {
                case "mountain" -> mountain(g);
                case "jungle" -> jungle(g);
                case "ice" -> ice(g);
                case "ocean" -> ocean(g);
                case "sky" -> sky(g);
                default -> {}
            }
        }
    }

    /** Drawing relative to a shrine's middle (x, z) and floor (y). */
    static final class Pen {
        final Canvas cv; final Terrain t; final int x, y, z;
        Pen(Canvas cv, Terrain t, int x, int y, int z) { this.cv = cv; this.t = t; this.x = x; this.y = y; this.z = z; }
        void set(int dx, int dy, int dz, BlockData b) { if (b != null) cv.set(x + dx, y + dy, z + dz, b); }
        void set(int dx, int dy, int dz, String b) { cv.set(x + dx, y + dy, z + dz, bd(b)); }
        void col(int dx, int dz, int y0, int y1, BlockData b) { for (int k = y0; k <= y1; k++) set(dx, k, dz, b); }
        long h(int dx, int dy, int dz, int salt) { return hash3(t.seed, x + dx, y + dy, z + dz, salt); }
        boolean inXZ(int dx, int dz) { return cv.inXZ(x + dx, z + dz); }
        /** The ground's top under (dx, dz), relative to the shrine's floor height y (0 = level with it). */
        int ground(int dx, int dz) { return cv.top(x + dx, z + dz) - y; }
        /** The ground under the shrine's terrace: cut to the floor, filled under it, eased round it over `ease` blocks. */
        void pad(int half, int ease, BlockData top, BlockData fill) {
            for (int dx = -half - ease; dx <= half + ease; dx++) for (int dz = -half - ease; dz <= half + ease; dz++) {
                if (!inXZ(dx, dz)) continue;
                double d = Math.max(0, Math.max(Math.abs(dx), Math.abs(dz)) - half);
                if (d > ease) continue;
                int g = cv.top(x + dx, z + dz);
                double f = d / ease; f = f * f * (3 - 2 * f);
                int want = (int) Math.round((y - 1) + (g - (y - 1)) * f);
                for (int k = g; k > want; k--) cv.set(x + dx, k, z + dz, WorldGen.Blocks.AIR);
                for (int k = Math.min(g + 1, want); k < want; k++) cv.set(x + dx, k, z + dz, fill);
                for (int k = want - 1; k > want - 10 && !cv.type(x + dx, k, z + dz).isSolid(); k--) cv.set(x + dx, k, z + dz, fill);
                // AUDIT: under the eased ground Terraform's overhangs / caves left rock hanging (the mountain forge's ring):
                // any air pocket in the 48 blocks under the new ground is filled
                if (d > 0) for (int k = want - 10; k > want - 48 && k > cv.minY; k--) if (!cv.type(x + dx, k, z + dz).isSolid()) cv.set(x + dx, k, z + dz, fill);
                cv.set(x + dx, want, z + dz, d == 0 ? fill : top);
                for (int k = want + 1; k <= y + TALL; k++) if (!cv.type(x + dx, k, z + dz).isAir() && d == 0) cv.set(x + dx, k, z + dz, WorldGen.Blocks.AIR);
            }
            // AUDIT: cutting the ring took the footing from cliff overhangs just past it (stone hung in mid-air beside the
            // mountain forge). In a band of 6 beyond the ring, rock with air under it (an overhang) above the floor goes.
            for (int dx = -half - ease - 6; dx <= half + ease + 6; dx++) for (int dz = -half - ease - 6; dz <= half + ease + 6; dz++) {
                if (!inXZ(dx, dz)) continue;
                double d = Math.max(0, Math.max(Math.abs(dx), Math.abs(dz)) - half);
                if (d <= ease || d > ease + 6) continue;
                int g = cv.top(x + dx, z + dz), ground = -1;
                for (int k = y - 1; k <= g; k++) if (cv.type(x + dx, k, z + dz).isSolid()) ground = k; else break;
                for (int k = Math.max(ground + 1, y); k <= g; k++) {
                    if (!cv.type(x + dx, k, z + dz).isSolid()) continue;
                    int k0 = k; while (k <= g && cv.type(x + dx, k, z + dz).isSolid()) k++;
                    if (!cv.type(x + dx, k0 - 1, z + dz).isSolid()) for (int q = k0; q < k; q++) cv.set(x + dx, q, z + dz, WorldGen.Blocks.AIR);
                }
            }
        }
    }

    static String facing(int dx, int dz) { return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south"); }

    // ================================================================== MOUNTAIN: the Forge of the Mountain King

    static void mountain(Pen g) {
        g.pad(HALF, 14, bd("minecraft:stone"), bd("minecraft:granite"));
        BlockData deep = bd("minecraft:polished_deepslate"), brick = bd("minecraft:deepslate_bricks"), tile = bd("minecraft:deepslate_tiles"),
                cracked = bd("minecraft:cracked_deepslate_bricks"), granite = bd("minecraft:polished_granite"), basalt = bd("minecraft:polished_basalt"),
                air = WorldGen.Blocks.AIR, lava = bd("minecraft:lava"), iron = bd("minecraft:iron_block"), snow = bd("minecraft:snow_block"),
                chain = bd("minecraft:iron_chain[axis=y]");
        if (chain.getMaterial() == org.bukkit.Material.STONE) chain = bd("minecraft:chain[axis=y]");
        // the granite terrace, two steps
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            int r = Math.max(Math.abs(dx), Math.abs(dz));
            g.set(dx, 0, dz, r >= HALF - 1 ? granite : (dx + dz & 1) == 0 ? tile : deep);
            if (r <= HALF - 3) g.set(dx, 1, dz, (Math.abs(dx) == Math.abs(dz)) ? granite : tile);
        }
        // the hall: a stepped deepslate block 27 wide, 31 deep, its walls leaning in as they rise
        int W = 13, D = 15;
        for (int dy = 2; dy <= 22; dy++) {
            int in = Math.max(0, (dy - 12) / 2);
            int w = W - in, d = D - in;
            for (int dx = -w; dx <= w; dx++) for (int dz = -d; dz <= d; dz++) {
                boolean edge = Math.abs(dx) == w || Math.abs(dz) == d;
                boolean inside = Math.abs(dx) < w - 1 && Math.abs(dz) < d - 1 && dy < 21;
                if (inside) { g.set(dx, dy, dz, air); continue; }
                BlockData b = dy % 6 == 2 ? tile : (g.h(dx, dy, dz, 0x1A) & 15) == 0 ? cracked : brick;
                if (edge && dy == 21) b = basalt;
                if (dy >= 21) b = (Math.abs(dx) + Math.abs(dz) & 3) == 0 ? snow : tile;   // the snowy roof
                g.set(dx, dy, dz, b);
            }
        }
        // the great arched gate (south) and buttresses
        for (int dx = -3; dx <= 3; dx++) for (int dy = 2; dy <= 11; dy++) {
            boolean arch = dy <= 8 || Math.hypot(dx, dy - 8) <= 3.2;
            for (int dz = D - 1; dz <= D; dz++) if (arch) g.set(dx, dy, dz, air);
            if (!arch && Math.hypot(dx, dy - 8) <= 4.3) g.set(dx, dy, D, basalt);
        }
        for (int s : new int[]{-1, 1}) for (int k = 0; k < 4; k++) {
            int bx = s * (W + 1), bz = -D + 3 + k * 9;
            for (int dy = 2; dy <= 14 - k; dy++) { g.set(bx, dy, bz, basalt); g.set(bx + s, dy, bz, dy < 8 ? basalt : air); }
        }
        // the guardians: stone giants with axes, either side of the gate
        for (int s : new int[]{-1, 1}) guardian(g, s * 8, D + 4, s);
        // inside: lava channels down the hall under iron grates, the forge at the back, anvils, chains
        for (int dz = -D + 3; dz <= D - 3; dz++) for (int s : new int[]{-1, 1}) {
            g.set(s * 5, 1, dz, lava); g.set(s * 5, 2, dz, bd("minecraft:iron_bars"));
            g.set(s * 5, 0, dz, deep);
        }
        for (int dx = -4; dx <= 4; dx++) for (int dy = 2; dy <= 8; dy++) {                    // the forge: a furnace wall with a firebox
            int dz = -D + 2;
            BlockData b = dy == 8 ? basalt : Math.abs(dx) <= 1 && dy <= 4 ? (dy == 2 ? lava : air) : dy % 3 == 0 ? bd("minecraft:blast_furnace[facing=south]") : brick;
            g.set(dx, dy, dz, b);
            if (Math.abs(dx) <= 1 && dy == 2) g.set(dx, dy, dz + 1, "minecraft:iron_bars");   // audit: the firebox's lava poured into the hall
        }
        g.set(-3, 2, -D + 5, "minecraft:anvil[facing=east]"); g.set(3, 2, -D + 5, "minecraft:chipped_anvil[facing=west]");
        g.set(-2, 2, -D + 5, "minecraft:smithing_table"); g.set(2, 2, -D + 5, "minecraft:grindstone[face=floor,facing=north]");
        for (int s : new int[]{-1, 1}) for (int k = -9; k <= 9; k += 6) {
            for (int dy = 14; dy <= 20; dy++) g.set(s * 3, dy, k, chain);
            g.set(s * 3, 13, k, "minecraft:lantern[hanging=true]");
        }
        // THE throne-altar: a dais of polished granite, an anvil-shaped iron pedestal, the command block
        for (int dx = -2; dx <= 2; dx++) for (int dz = -9; dz <= -5; dz++) g.set(dx, 2, dz, granite);
        g.set(0, 3, -7, iron); g.set(0, 4, -7, "minecraft:command_block[facing=up]");
        g.set(-2, 3, -9, "minecraft:soul_campfire"); g.set(2, 3, -9, "minecraft:soul_campfire");
        // braziers along the terrace
        for (int k = -18; k <= 18; k += 12) for (int s : new int[]{-1, 1}) { g.set(s * 19, 2, k, basalt); g.set(s * 19, 3, k, "minecraft:campfire"); }
    }

    static void guardian(Pen g, int cx, int cz, int s) {
        BlockData stone = bd("minecraft:polished_andesite"), dark = bd("minecraft:polished_deepslate"), eye = bd("minecraft:redstone_lamp[lit=true]"),
                iron = bd("minecraft:iron_block"), gold = bd("minecraft:gold_block");
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) g.col(cx + dx, cz + dz, 2, 3, dark);   // plinth
        for (int dy = 4; dy <= 9; dy++) { g.set(cx - 1, dy, cz, stone); g.set(cx + 1, dy, cz, stone); }          // legs
        for (int dx = -2; dx <= 2; dx++) for (int dy = 10; dy <= 15; dy++) g.set(cx + dx, dy, cz, Math.abs(dx) == 2 && dy < 12 ? null : dy == 12 ? gold : stone);
        for (int dx = -1; dx <= 1; dx++) for (int dy = 16; dy <= 18; dy++) g.set(cx + dx, dy, cz, dy == 17 && dx != 0 ? eye : stone);   // head
        g.set(cx, 19, cz, dark);
        for (int dy = 9; dy <= 15; dy++) g.set(cx + 3 * s, dy, cz, stone);                                    // the arm holding the axe
        for (int dy = 6; dy <= 20; dy++) g.set(cx + 3 * s, dy, cz + 1, bd("minecraft:stripped_dark_oak_log"));  // haft
        for (int dy = 17; dy <= 21; dy++) for (int k = 1; k <= 2; k++) g.set(cx + 3 * s, dy, cz + 1 + k, dy == 17 || dy == 21 ? iron : iron); // blade
    }

    // ================================================================== JUNGLE: the Temple of the Serpent

    static void jungle(Pen g) {
        g.pad(HALF, 12, bd("minecraft:grass_block"), bd("minecraft:mossy_cobblestone"));
        BlockData moss = bd("minecraft:mossy_stone_bricks"), cob = bd("minecraft:mossy_cobblestone"), chis = bd("minecraft:chiseled_stone_bricks"),
                crack = bd("minecraft:cracked_stone_bricks"), air = WorldGen.Blocks.AIR, green = bd("minecraft:green_terracotta"),
                lime = bd("minecraft:lime_terracotta"), gold = bd("minecraft:gold_block"), vine = bd("minecraft:vine[north=true]");   // (hangs on the wall north of it)
        // five tiers, 4 high, stepping in by 3; a stair up the south face
        for (int tier = 0; tier < 5; tier++) {
            int hs = HALF - 1 - tier * 3, y0 = 1 + tier * 4;
            for (int dx = -hs; dx <= hs; dx++) for (int dz = -hs; dz <= hs; dz++) {
                for (int dy = y0; dy < y0 + 4; dy++) {
                    boolean shell = Math.abs(dx) >= hs - 1 || Math.abs(dz) >= hs - 1 || dy == y0 + 3;
                    if (!shell) { g.set(dx, dy, dz, tier == 0 && dy > y0 ? air : cob); continue; }
                    long q = g.h(dx, dy, dz, 0x2B);
                    BlockData b = dy == y0 + 3 && (Math.abs(dx) == hs || Math.abs(dz) == hs) ? chis : (q & 7) == 0 ? crack : (q & 7) == 1 ? cob : moss;
                    if (dy == y0 + 1 && (Math.abs(dx) == hs || Math.abs(dz) == hs) && (dx + dz & 3) == 0) b = green;       // a carved band
                    g.set(dx, dy, dz, b);
                }
            }
            // vines down the walls
            for (int dx = -hs; dx <= hs; dx++) if ((g.h(dx, tier, hs, 0x2C) & 3) == 0) for (int dy = y0 + 2; dy >= y0; dy--) g.set(dx, dy, hs + 1, vine);
            // serpent heads on the corners of each tier (owner: they floated, touching the corner only at an edge, with
            // torches hanging under them on nothing): a neck out of both walls, the head, red eyes on top
            for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
                g.set(sx * (hs + 1), y0 + 3, sz * hs, green); g.set(sx * hs, y0 + 3, sz * (hs + 1), green);
                g.set(sx * (hs + 1), y0 + 3, sz * (hs + 1), green);
                g.set(sx * (hs + 2), y0 + 3, sz * (hs + 1), lime); g.set(sx * (hs + 1), y0 + 3, sz * (hs + 2), lime);
                g.set(sx * (hs + 2), y0 + 3, sz * (hs + 2), lime);
                g.set(sx * (hs + 2), y0 + 4, sz * (hs + 1), bd("minecraft:redstone_torch")); g.set(sx * (hs + 1), y0 + 4, sz * (hs + 2), bd("minecraft:redstone_torch"));
                // owner (again): "shrine floating": the heads jutted out over nothing. Now each stands on a corner buttress down to
                // the tier below (or the ground): carved green stone with a coiled band
                for (int dy = tier == 0 ? -5 : y0; dy <= y0 + 2; dy++) for (int ex = 1; ex <= 2; ex++) for (int ez = 1; ez <= 2; ez++) {
                    BlockData b = dy == y0 + 1 ? (ex == ez ? lime : green) : (g.h(sx * ex, dy, sz * ez, 0x2D) & 3) == 0 ? cob : moss;
                    g.set(sx * (hs + ex), dy, sz * (hs + ez), b);
                }
            }
        }
        // the grand stair up the south face
        for (int k = 0; k <= 20; k++) for (int dx = -2; dx <= 2; dx++) {
            int dy = 1 + k, dz = HALF - 1 - (int) Math.floor(k * 0.75);
            g.set(dx, dy, dz, bd(Math.abs(dx) == 2 ? "minecraft:mossy_stone_brick_wall" : "minecraft:mossy_stone_brick_stairs[facing=north]"));
            g.set(dx, dy - 1, dz, moss);
            for (int c = 1; c <= 3; c++) g.set(dx, dy + c, dz, air);
        }
        // the sanctum on top: a columned hut with a leaf roof (owner: "its floating": it stood a block over the top tier, y 20)
        int top = 20;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            for (int dy = 1; dy <= 5; dy++) g.set(dx, top + dy, dz, ax == 4 && az == 4 ? chis : (ax == 4 || az == 4) && dy == 5 ? moss : air);
            g.set(dx, top + 6, dz, bd("minecraft:jungle_leaves[persistent=true]"));
            if (ax <= 2 && az <= 2) g.set(dx, top + 7, dz, bd("minecraft:jungle_leaves[persistent=true]"));
        }
        g.set(0, top + 1, 0, gold); g.set(0, top + 2, 0, "minecraft:command_block[facing=up]");
        for (int sx : new int[]{-2, 2}) for (int sz : new int[]{-2, 2}) g.set(sx, top + 1, sz, "minecraft:lantern");
        // THE MOAT (owner: "where is the water?"): a 2-wide channel round the temple, mossy banks, lily pads, a stone bridge
        // at the stair. Its outer bank is built up to the floor so the water can't run out.
        for (int dx = -HALF - 3; dx <= HALF + 3; dx++) for (int dz = -HALF - 3; dz <= HALF + 3; dz++) {
            int r = Math.max(Math.abs(dx), Math.abs(dz));
            if (r < HALF || r > HALF + 3 || !g.inXZ(dx, dz)) continue;
            if (Math.abs(dx) >= HALF && Math.abs(dx) <= HALF + 1 && Math.abs(dz) >= HALF && Math.abs(dz) <= HALF + 1) continue;   // the corner buttresses stand in the moat
            boolean bridge = Math.abs(dx) <= 3 && dz > 0;
            // (the ground here is y - 1: the water's surface is level with it)
            if (r == HALF + 3) { g.col(dx, dz, -5, -1, cob); continue; }              // the outer bank, solid down into the ground
            if (r == HALF) { g.col(dx, dz, -5, -1, moss); continue; }                    // the inner bank
            g.set(dx, -5, dz, cob);
            for (int dy = -4; dy <= -1; dy++) g.set(dx, dy, dz, bridge ? (dy == -1 ? moss : cob) : WorldGen.Blocks.WATER);
            for (int dy = 0; dy <= 4; dy++) g.set(dx, dy, dz, !bridge && dy == 0 && (g.h(dx, 0, dz, 0x2D) & 7) == 0 ? bd("minecraft:lily_pad") : WorldGen.Blocks.AIR);
        }
        for (int s : new int[]{-1, 1}) { g.set(s * 4, 0, HALF + 1, "minecraft:mossy_stone_brick_wall"); g.set(s * 4, 0, HALF + 2, "minecraft:mossy_stone_brick_wall");
            g.set(s * 4, 1, HALF + 1, "minecraft:lantern"); }
        // the jaguars beside the stair, on the real ground
        for (int s : new int[]{-1, 1}) jaguar(g, s * 8, HALF + 8);
        // a ring of torches in the grass round the base, each on the ground under it
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI / 8;
            int dx = (int) Math.round(Math.cos(a) * (HALF + 6)), dz = (int) Math.round(Math.sin(a) * (HALF + 6));
            if (Math.abs(dx) <= 5 && dz > 0 || !g.inXZ(dx, dz)) continue;
            int gy = g.ground(dx, dz);
            g.set(dx, gy + 1, dz, "minecraft:mossy_cobblestone_wall"); g.set(dx, gy + 2, dz, "minecraft:torch");
        }
    }

    static void jaguar(Pen g, int cx0, int cz0) {
        if (!g.inXZ(cx0, cz0)) return;
        int base = g.ground(cx0, cz0);                                      // stands on the ground, not in the air
        Pen p = new Pen(g.cv, g.t, g.x, g.y + base, g.z);
        for (int dz = -4; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) if (p.inXZ(cx0 + dx, cz0 + dz)) p.col(cx0 + dx, cz0 + dz, p.ground(cx0 + dx, cz0 + dz) + 1, 0, bd("minecraft:mossy_cobblestone"));
        jaguarBody(p, cx0, cz0);
    }

    static void jaguarBody(Pen g, int cx, int cz) {
        BlockData body = bd("minecraft:yellow_terracotta"), spot = bd("minecraft:black_terracotta"), eye = bd("minecraft:emerald_block");
        for (int dz = -3; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) for (int dy = 1; dy <= 2; dy++) g.set(cx + dx, dy, cz + dz, ((dx + dz + dy) & 3) == 0 ? spot : body);
        for (int dx = -1; dx <= 1; dx++) for (int dy = 2; dy <= 4; dy++) g.set(cx + dx, dy, cz + 2, dy == 3 && dx != 0 ? eye : body);
        g.set(cx - 1, 5, cz + 2, spot); g.set(cx + 1, 5, cz + 2, spot);
        for (int dy = 2; dy <= 5; dy++) g.set(cx, dy, cz - 4, body);
    }

    // ================================================================== ICE: the Frost Spire

    static void ice(Pen g) {
        g.pad(HALF, 12, bd("minecraft:snow_block"), bd("minecraft:packed_ice"));
        BlockData snow = bd("minecraft:snow_block"), packed = bd("minecraft:packed_ice"), blue = bd("minecraft:blue_ice"),
                ice = bd("minecraft:ice"), glow = bd("minecraft:sea_lantern"), air = WorldGen.Blocks.AIR,
                quartz = bd("minecraft:smooth_quartz"), diorite = bd("minecraft:polished_diorite"), tint = bd("minecraft:light_blue_stained_glass");
        // the hexagonal terrace (a hexagon is: |dz| <= R*0.866 and |dx| + |dz|/sqrt3 <= R)
        double R = HALF - 1;
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            boolean hex = Math.abs(dz) <= R * 0.866 && Math.abs(dx) + Math.abs(dz) / 1.732 <= R;
            if (!hex) continue;
            boolean rim = !(Math.abs(dz) <= (R - 2) * 0.866 && Math.abs(dx) + Math.abs(dz) / 1.732 <= R - 2);
            g.set(dx, 0, dz, rim ? diorite : (Math.hypot(dx, dz) % 4 < 1 ? blue : snow));
            if (rim) g.set(dx, 1, dz, (dx + dz & 1) == 0 ? "minecraft:diorite_wall" : "minecraft:snow[layers=3]");
        }
        // a ring of crystal shards
        for (int k = 0; k < 9; k++) {
            double a = k * Math.PI * 2 / 9 + 0.3;
            int cx = (int) Math.round(Math.cos(a) * 13), cz = (int) Math.round(Math.sin(a) * 13);
            int ht = 6 + (int) (g.h(cx, 0, cz, 0x3C) % 7);
            crystal(g, cx, cz, ht, a, (k & 1) == 0 ? blue : packed);
        }
        // the sunken sanctum: a round chamber 4 down, walls of packed ice, a glass ring to look in
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 7.5) continue;
            for (int dy = -4; dy <= 0; dy++) g.set(dx, dy, dz, r > 6.5 ? packed : dy == -4 ? (r < 2 ? glow : quartz) : air);
            if (r > 6.5 && r <= 7.5) g.set(dx, 1, dz, (Math.round(Math.atan2(dz, dx) * 4) & 1) == 0 ? tint : packed);
        }
        // steps down into it from the south
        for (int k = 0; k < 4; k++) for (int dx = -1; dx <= 1; dx++) { g.set(dx, -k, 7 - k, "minecraft:quartz_stairs[facing=north]"); for (int c = 1; c <= 3; c++) g.set(dx, -k + c, 7 - k, air); }
        // the great spire over it: a twisted crystal rising 38 blocks, a hollow glowing core
        for (int dy = 2; dy <= 40; dy++) {
            double f = dy / 40.0, rad = 5.2 * (1 - f) + 0.6, tw = dy * 0.18;
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                double rx = dx * Math.cos(tw) - dz * Math.sin(tw), rz = dx * Math.sin(tw) + dz * Math.cos(tw);
                double star = Math.max(Math.abs(rx), Math.abs(rz)) * 0.7 + Math.hypot(rx, rz) * 0.4;   // a four-pointed star section
                if (star > rad) continue;
                boolean core = star < rad - 1.6 && dy < 30;
                g.set(dx, dy, dz, core ? (dy % 6 == 0 ? glow : air) : (dy + dx + dz) % 9 == 0 ? glow : dy > 30 ? ice : (star > rad - 1 ? packed : blue));
            }
        }
        // pillars carry the spire over the sanctum's open middle
        for (int sx : new int[]{-4, 4}) for (int sz : new int[]{-4, 4}) g.col(sx, sz, -3, 4, blue);
        // the frozen altar and THE admin block, icicles hanging round it
        g.set(0, -3, 0, packed); g.set(0, -2, 0, blue); g.set(0, -1, 0, "minecraft:command_block[facing=up]");
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) g.set(o[0], -3, o[1], "minecraft:light_blue_glazed_terracotta");
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5;
            int dx = (int) Math.round(Math.cos(a) * 4), dz = (int) Math.round(Math.sin(a) * 4);
            g.set(dx, 1, dz, ice); if ((k & 1) == 0) g.set(dx, 0, dz, ice);
        }
    }

    static void crystal(Pen g, int cx, int cz, int ht, double lean, BlockData b) {
        double lx = Math.cos(lean) * 0.18, lz = Math.sin(lean) * 0.18;
        for (int dy = 1; dy <= ht; dy++) {
            double rad = 1.6 * (1 - dy / (double) (ht + 1)) + 0.4;
            int ox = (int) Math.round(lx * dy), oz = (int) Math.round(lz * dy);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                if (Math.hypot(dx, dz) <= rad) g.set(cx + ox + dx, dy, cz + oz + dz, b);
        }
    }

    // ================================================================== OCEAN: the Temple of the Tides

    static void ocean(Pen g) {
        BlockData pris = bd("minecraft:prismarine"), bricks = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine"),
                glass = bd("minecraft:light_blue_stained_glass"), clear = bd("minecraft:glass"), lamp = bd("minecraft:sea_lantern"),
                air = WorldGen.Blocks.AIR, sand = bd("minecraft:sand"), water = WorldGen.Blocks.WATER;
        // the floor: a round dais of dark prismarine with a bricks ring
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > HALF) continue;
            for (int dy = -4; dy < 0; dy++) g.set(dx, dy, dz, pris);
            g.set(dx, 0, dz, r > HALF - 2 ? bricks : r < 10 ? dark : (Math.round(Math.atan2(dz, dx) * 6) & 1) == 0 ? pris : bricks);
        }
        // the colonnade: 12 columns with lamp capitals, an architrave ring on top
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6;
            int cx = (int) Math.round(Math.cos(a) * 17), cz = (int) Math.round(Math.sin(a) * 17);
            for (int dy = 1; dy <= 12; dy++) g.set(cx, dy, cz, dy == 12 ? lamp : dy % 4 == 0 ? dark : bricks);
        }
        for (int k = 0; k < 360; k += 2) {
            double a = Math.toRadians(k);
            g.set((int) Math.round(Math.cos(a) * 17), 13, (int) Math.round(Math.sin(a) * 17), dark);
        }
        // the sanctum: a sealed prismarine hall (air inside) round the altar, glass windows between its pilasters (owner: no
        // domes, so not a bubble any more)
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) for (int dy = 1; dy <= 10; dy++) {
            boolean shell = Math.abs(dx) == 9 || Math.abs(dz) == 9 || dy == 10;
            boolean pilaster = (Math.abs(dx) == 9 || Math.abs(dz) == 9) && ((dx + dz) & 3) == 0;
            boolean window = shell && !pilaster && dy >= 3 && dy <= 7 && dy != 10;
            g.set(dx, dy, dz, !shell ? air : dy == 10 ? (Math.abs(dx) % 4 == 0 && Math.abs(dz) % 4 == 0 ? lamp : bricks) : pilaster ? dark : window ? glass : bricks);
        }
        // the airlock: a short prismarine passage south with a door at each end (doors stop water)
        for (int dz = 9; dz <= 12; dz++) for (int dx = -2; dx <= 2; dx++) for (int dy = 1; dy <= 4; dy++) {
            boolean shell = Math.abs(dx) == 2 || dy == 4;
            g.set(dx, dy, dz, shell ? bricks : air);
        }
        for (int dz : new int[]{9, 12}) {
            g.set(0, 1, dz, "minecraft:dark_oak_door[facing=north,half=lower,hinge=left]");
            g.set(0, 2, dz, "minecraft:dark_oak_door[facing=north,half=upper,hinge=left]");
            g.set(-1, 1, dz, bricks); g.set(1, 1, dz, bricks); g.set(-1, 2, dz, bricks); g.set(1, 2, dz, bricks);
        }
        // THE altar, under a conduit at the crown
        g.set(0, 1, 0, dark); g.set(0, 2, 0, "minecraft:command_block[facing=up]");
        for (int[] o : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) { g.set(o[0], 1, o[1], lamp); }
        g.set(0, 12, 0, dark); g.set(0, 13, 0, "minecraft:conduit[waterlogged=true]");
        for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) g.set(o[0], 13, o[1], pris);
        // coral gardens round the dais
        String[] corals = {"tube", "brain", "bubble", "fire", "horn"};
        for (int dx = -HALF - 8; dx <= HALF + 8; dx++) for (int dz = -HALF - 8; dz <= HALF + 8; dz++) {
            double r = Math.hypot(dx, dz);
            if (r < HALF + 1 || r > HALF + 8) continue;
            long q = g.h(dx, 0, dz, 0x4D);
            if ((q & 3) != 0) continue;
            String c = corals[(int) ((q >>> 3) % 5)];
            g.set(dx, -1, dz, sand);
            g.set(dx, 0, dz, bd("minecraft:" + c + "_coral_block"));
            g.set(dx, 1, dz, bd("minecraft:" + c + ((q >>> 6 & 1) == 0 ? "_coral" : "_coral_fan")));
        }
        // keep water over everything that isn't the temple (the bubble and the airlock hold the only air)
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) for (int dy = 1; dy <= 16; dy++) {
            org.bukkit.Material m = g.cv.type(g.x + dx, g.y + dy, g.z + dz);
            if (m.isAir() && !insideTemple(dx, dy, dz, 0)) g.set(dx, dy, dz, water);
        }
    }

    static boolean insideTemple(int dx, int dy, int dz, double BR) {
        if (Math.abs(dx) <= 9 && Math.abs(dz) <= 9 && dy >= 1 && dy <= 10) return true;   // the hall (and its walls)
        return dz >= 9 && dz <= 12 && Math.abs(dx) <= 2 && dy >= 1 && dy <= 4;
    }

    // ================================================================== SKY: the Celestial Observatory

    static void sky(Pen g) {
        Structures.skyIsland(g.cv, g.t, g.x, g.z, g.y - 1, HALF + 6, 0x51C);
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++)       // the island's own trees off the terrace
            if (Math.hypot(dx, dz) <= HALF - 1) for (int dy = 0; dy <= TALL; dy++) g.set(dx, dy, dz, WorldGen.Blocks.AIR);
        BlockData quartz = bd("minecraft:smooth_quartz"), pillar = bd("minecraft:quartz_pillar"), bricks = bd("minecraft:quartz_bricks"),
                copper = bd("minecraft:waxed_cut_copper"), oxid = bd("minecraft:waxed_oxidized_cut_copper"), gold = bd("minecraft:gold_block"),
                glass = bd("minecraft:white_stained_glass"), air = WorldGen.Blocks.AIR, lamp = bd("minecraft:sea_lantern"),
                cloud = bd("minecraft:white_wool"), end = bd("minecraft:end_stone_bricks");
        // the round terrace
        for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > HALF - 2) continue;
            g.set(dx, 0, dz, r > HALF - 4 ? end : (Math.round(r) % 3 == 0 ? bricks : quartz));
            if (r > HALF - 3) g.set(dx, 1, dz, "minecraft:quartz_slab[type=bottom]");
        }
        // the rotunda: 16 pillars round a drum, the dome on top (copper, a slot to the sky)
        double RR = 10;
        for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
            double r = Math.hypot(dx, dz);
            double ang = Math.toDegrees(Math.atan2(dz, dx));
            boolean pil = Math.abs(r - RR) < 0.6 && Math.abs(((ang % 22.5) + 22.5) % 22.5 - 11.25) > 8.5;
            for (int dy = 1; dy <= 10; dy++) {
                if (r < RR - 0.6) g.set(dx, dy, dz, air);
                else if (pil) g.set(dx, dy, dz, dy == 10 ? bricks : pillar);
                else if (Math.abs(r - RR) < 0.6 && (dy == 10 || dy == 1)) g.set(dx, dy, dz, bricks);
                else if (Math.abs(r - RR) < 0.6 && dz < -6 && dy > 1 && dy < 10) g.set(dx, dy, dz, glass);   // the back half glazed
            }
            if (r <= RR + 0.6) {                                                                   // the dome
                for (int dy = 11; dy <= 22; dy++) {
                    double dr = Math.sqrt(dx * dx + dz * dz + (dy - 11) * (dy - 11) * 0.85);
                    if (dr > RR + 0.5) continue;
                    boolean shell = dr > RR - 0.7;
                    boolean slot = Math.abs(dx) <= 1 && dz > 0;
                    g.set(dx, dy, dz, !shell ? air : slot ? air : ((dy + Math.round(ang / 20)) & 1) == 0 ? oxid : copper);
                }
            }
        }
        // the telescope: a great brass tube on a stand, aimed out of the slot
        for (int dy = 1; dy <= 5; dy++) g.set(0, dy, 0, "minecraft:polished_blackstone_wall");
        for (int k = 0; k <= 9; k++) {
            int ty = 6 + (int) Math.round(k * 0.8), tz = k;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) if (a == 0 || b == 0) g.set(a, ty + b, tz, k == 9 ? glass : gold);
        }
        g.set(0, 5, -2, "minecraft:command_block[facing=up]");
        g.set(0, 4, -2, gold);
        g.set(-1, 5, -2, "minecraft:lectern[facing=north]"); g.set(1, 5, -2, "minecraft:cartography_table");
        for (int dz = -3; dz <= -1; dz++) for (int dx = -1; dx <= 1; dx++) if (g.cv.type(g.x + dx, g.y + 4, g.z + dz).isAir()) g.set(dx, 4, dz, quartz);
        for (int dz = -3; dz <= -1; dz++) for (int dx = -1; dx <= 1; dx++) g.col(dx, dz, 1, 3, bricks);
        // the armillary ring: a tilted gold circle round the dome, and a second one crossing it
        for (int k = 0; k < 360; k++) {
            double a = Math.toRadians(k);
            double rx = Math.cos(a) * 15, ry = Math.sin(a) * 15;
            g.set((int) Math.round(rx), 14 + (int) Math.round(ry * 0.35), (int) Math.round(ry * 0.94), gold);
            g.set((int) Math.round(ry * 0.94), 14 + (int) Math.round(rx * 0.35), (int) Math.round(rx), (k & 31) == 0 ? lamp : bd("minecraft:waxed_copper_block"));
        }
        // clouds banked round the island's edge, lanterns hanging from the rim
        for (int k = 0; k < 40; k++) {
            double a = k * Math.PI / 20;
            int cx = (int) Math.round(Math.cos(a) * (HALF + 2)), cz = (int) Math.round(Math.sin(a) * (HALF + 2));
            long q = g.h(cx, 0, cz, 0x5E);
            int rr = 2 + (int) (q % 3);
            for (int dx = -rr; dx <= rr; dx++) for (int dz = -rr; dz <= rr; dz++) for (int dy = -1; dy <= 1; dy++)
                if (dx * dx + dz * dz + dy * dy * 3 <= rr * rr && g.cv.type(g.x + cx + dx, g.y + dy - 2, g.z + cz + dz).isAir()) g.set(cx + dx, dy - 2, cz + dz, cloud);
            if ((k & 3) == 0) { g.set((int) (Math.cos(a) * (HALF - 3)), -1, (int) (Math.sin(a) * (HALF - 3)), "minecraft:iron_chain[axis=y]"); g.set((int) (Math.cos(a) * (HALF - 3)), -2, (int) (Math.sin(a) * (HALF - 3)), "minecraft:lantern[hanging=true]"); }
        }
    }
}
