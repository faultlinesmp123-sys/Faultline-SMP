package net.faultlinesmp.deep;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * THE SUNKEN HOLD (Deep 2.0, the owner: "they want it in the depths"): the outlaws' base, a sealed dry cavern in the Abyss
 * of the Dark Ocean's west, round HX, HZ. Pure functions of position, painted last by the generator, like Halcyon.
 *  - a superellipse cavern ~360 x 440 with a vaulted roof (high over the builds, low at its edges), its floor top at GF
 *    (y -60), dug into a solid MASSIF of rock that fills the Abyss round it; the Sunlit Sea's floor rises over it (weight())
 *  - the Infernal's CASTLE and the CORPSE BRIDE statue, re-themed for the deep (prismarine, deepslate, sea lanterns,
 *    warped wood, cyan for pink, blue for red; no free valuables), laid out as in the Infernal: the statue facing
 *    the castle's north gate, the road between them
 *  - THE WAY IN is hidden: a heap of bones and rubble on the TRENCH's floor (west side, at z HZ - 45) with a dark shaft
 *    in its top; at the shaft's foot a door into a dry tunnel that runs ~240 blocks west under the Abyss's floor into the
 *    cavern, through an arch of ribs onto the avenue
 *  - two great BLUE PORTALS on the plaza's south side (HoldLife lights them): one up to the Overworld, one to the Nether
 *  - ponds with sea pickles and kelp, amethyst, glow lichen, bone ribs over the avenue, basalt pillars, hanging lanterns
 *    and sea lanterns in the roof
 * No old chunk changes by itself: HoldLife rebuilds the hold's chunks the first time they load if they were made before it.
 */
final class Hold {
    static final int HX = -1900, HZ = -980;      // the middle (the road's axis is HX + PX)
    static final int GF = -60;                   // the cavern's floor top
    static final int UP = 108;                   // the Sunlit Sea's floor over it
    static final double A = 178, B = 218;        // the cavern's half sizes (x, z)
    static final int CZ = -10;                   // the cavern's centre, relative z
    static final int PX = 6;                     // the road's x (relative), the castle gate's
    static final int CASTLE_X0 = -122, CASTLE_Z0 = 10, CASTLE_Y0 = GF - 4;   // the castle's corner (relative); its 4 soil layers sink in
    static final int STATUE_X = PX, STATUE_Z = -120, STATUE_Y = GF + 3;
    static final int AVE_Z = -45;                // the avenue (relative z): from the tunnel to the plaza and on west
    static final int ROOF_MAX = 142;             // the highest the roof gets over GF
    static final double R = 262, BLEND = 90;     // the raised sea floor round it (from the cavern's centre)

    // the two portals (relative): their plane is z = PORTAL_Z (an X-axis portal), inner 11 wide x 15 tall
    static final int PORTAL_Z = -21, PORTAL_W = 5, PORTAL_H = 15;
    static final int[] PORTAL_X = {-58, 70};        // 0 = the Overworld, 1 = the Nether

    static Schematic castle, statue;
    static BlockData[] castlePal, statuePal;
    static volatile boolean ready;

    // the roof (relative to GF) on a grid: dx G0X..G1X, dz G0Z..G1Z
    static final int G0X = -200, G1X = 200, G0Z = -250, G1Z = 240, GW = G1X - G0X + 1, GH = G1Z - G0Z + 1;
    static short[] roof;                         // -1 = no cavern
    static short[] build;                        // the builds' top (relative to GF), -999 = none
    static boolean[] dais;                       // the statue's dais

    // the hidden way in (world coordinates): the heap / shaft (MX, TZ), the door's x, where the tunnel steps up
    static int MX, TZ, DOOR_X, STEP_X, TUN_END, WALL_X;

    private Hold() { }

    // =========================================================================================== loading
    static void load(Logger log) {
        try {
            castle = read("castle"); statue = read("statue");
            castlePal = palette(castle, false); statuePal = palette(statue, true);
            way();
            grids();
            WALL_X = HX;
            for (int dx = 0; dx <= G1X; dx++) if (roofAt(dx, AVE_Z) >= 0) WALL_X = HX + dx;
            ready = true;
        } catch (Throwable t) { log.warning("[Hold] couldn't load the Sunken Hold: " + t); }
    }

    private static Schematic read(String n) throws java.io.IOException {
        try (InputStream in = Hold.class.getResourceAsStream("/hold/" + n + ".litematic")) {
            if (in == null) throw new java.io.IOException("missing /hold/" + n + ".litematic");
            return Schematic.read(n, in);
        }
    }

    /** name prefix / whole name ("=") -> the deep's version, first match wins; "a|b" = a for the plain block, b + rest for its family. */
    static final String[][] THEME = {
            {"=grass_block", "moss_block"}, {"=coarse_dirt", "packed_mud"}, {"=sand", "tuff"}, {"=gravel", "cobbled_deepslate"}, {"=stone", "deepslate"},
            {"=poppy", "warped_fungus"}, {"=dandelion", "warped_roots"}, {"=pink_tulip", "blue_orchid"}, {"=oxeye_daisy", "lily_of_the_valley"},
            {"=allium", "blue_orchid"}, {"=glowstone", "sea_lantern"}, {"=shroomlight", "sea_lantern"}, {"=lantern", "soul_lantern"},
            {"=torch", "soul_torch"}, {"=wall_torch", "soul_wall_torch"}, {"=campfire", "soul_campfire"},
            {"=gold_block", "dark_prismarine"}, {"=raw_gold_block", "prismarine"}, {"=diamond_block", "prismarine_bricks"}, {"=emerald_block", "warped_wart_block"},
            {"=netherite_block", "obsidian"}, {"=iron_block", "smooth_quartz"}, {"=beacon", "sea_lantern"}, {"=conduit", "sea_lantern"}, {"=tnt", "dark_prismarine"},
            {"=dragon_head", "skeleton_skull"}, {"=dragon_wall_head", "skeleton_wall_skull"},
            {"=pink_wool", "cyan_wool"}, {"=pink_stained_glass", "cyan_stained_glass"}, {"=pink_stained_glass_pane", "cyan_stained_glass_pane"}, {"=pink_carpet", "cyan_carpet"},
            {"=pink_bed", "cyan_bed"}, {"=red_wool", "blue_wool"}, {"=red_carpet", "blue_carpet"}, {"=red_bed", "blue_bed"}, {"=red_wall_banner", "blue_wall_banner"},
            {"=red_banner", "blue_banner"}, {"=lime_wool", "light_blue_wool"}, {"=white_stained_glass", "light_blue_stained_glass"},
            {"=cut_sandstone", "prismarine_bricks"}, {"=sandstone", "prismarine"}, {"smooth_sandstone", "prismarine"}, {"sandstone", "prismarine"},
            {"=bricks", "mud_bricks"}, {"brick_s", "mud_brick_s"}, {"brick_wall", "mud_brick_wall"},
            {"mossy_stone_brick", "dark_prismarine|dark_prismarine"}, {"cracked_stone_bricks", "cracked_deepslate_bricks"},
            {"chiseled_stone_bricks", "chiseled_deepslate"}, {"stone_brick", "prismarine_brick"}, {"stone_button", "polished_blackstone_button"},
            {"stone_pressure_plate", "polished_blackstone_pressure_plate"}, {"stone_s", "cobbled_deepslate_s"},
            {"=smooth_stone", "smooth_basalt"}, {"smooth_stone_slab", "polished_deepslate_slab"},
            {"=cobblestone", "cobbled_deepslate"}, {"cobblestone_", "cobbled_deepslate_"},
            {"polished_andesite", "polished_deepslate"}, {"=andesite", "tuff"}, {"andesite_", "tuff_"},
            {"spruce_leaves", "spruce_leaves"}, {"oak_leaves", "oak_leaves"}, {"birch_leaves", "pale_oak_leaves"}, {"dark_oak", "dark_oak"},
            {"stripped_spruce_log", "stripped_warped_stem"}, {"stripped_spruce_wood", "stripped_warped_hyphae"}, {"spruce_log", "warped_stem"}, {"spruce_wood", "warped_hyphae"}, {"spruce", "warped"},
            {"stripped_oak_log", "stripped_warped_stem"}, {"stripped_oak_wood", "stripped_warped_hyphae"}, {"oak_log", "warped_stem"}, {"oak_wood", "warped_hyphae"}, {"oak", "warped"},
            {"birch", "pale_oak"},
    };
    /** The Corpse Bride, for the deep: pale prismarine and calcite, deepslate plinths, warped-wart hair and bouquet. */
    static final String[][] STATUE_THEME = {
            {"=polished_andesite", "prismarine_bricks"}, {"=andesite", "prismarine"}, {"=smooth_stone", "calcite"}, {"=polished_diorite", "smooth_quartz"},
            {"=stone_bricks", "deepslate_bricks"}, {"=cracked_stone_bricks", "cracked_deepslate_bricks"}, {"=mossy_stone_bricks", "dark_prismarine"},
            {"dark_oak_leaves", "warped_wart_block"}, {"azalea_leaves", "warped_wart_block"},
    };

    static String theme(String full, String[][] table) {
        String name = full.startsWith("minecraft:") ? full.substring(10) : full, props = "";
        int i = name.indexOf('[');
        if (i >= 0) { props = name.substring(i); name = name.substring(0, i); }
        String out = name;
        for (String[] r : table) {
            String k = r[0], got = null;
            if (k.startsWith("=")) { if (name.equals(k.substring(1))) got = r[1]; }
            else if (name.startsWith(k)) {
                String to = r[1];
                if (to.contains("|")) { String[] p = to.split("\\|"); got = name.equals(k + "s") || name.equals(k) ? p[0] : p[1] + name.substring(k.length()); }
                else got = to + name.substring(k.length());
            }
            if (got != null) { out = got; break; }
        }
        out = mend(out);
        if (out.endsWith("_leaves") && !props.contains("persistent")) props = props.isEmpty() ? "[persistent=true]" : props.substring(0, props.length() - 1) + ",persistent=true]";
        if (out.endsWith("_leaves")) props = props.replace("persistent=false", "persistent=true");
        return "minecraft:" + out + props;
    }

    /** Names a prefix swap gets wrong. */
    static String mend(String s) {
        return switch (s) {
            case "prismarine_brick_wall", "dark_prismarine_wall" -> "prismarine_wall";
            case "prismarine_brick_s" -> "prismarine_bricks";
            case "mud_brick_s" -> "mud_bricks";
            case "warped_log" -> "warped_stem";
            case "warped_wood" -> "warped_hyphae";
            case "stripped_warped_log" -> "stripped_warped_stem";
            case "stripped_warped_wood" -> "stripped_warped_hyphae";
            case "prismarine_brick_fence", "prismarine_fence" -> "prismarine_wall";
            case "cobbled_deepslate_s" -> "cobbled_deepslate";
            default -> s;
        };
    }

    private static BlockData[] palette(Schematic sc, boolean isStatue) {
        BlockData[] out = new BlockData[sc.paletteNames.length];
        for (int i = 0; i < out.length; i++) {
            String n = theme(sc.paletteNames[i], isStatue ? STATUE_THEME : THEME);
            // the statue is NOT turned: its front (the schematic's +z) faces the castle and the road
            n = n.replace("waterlogged=true", "waterlogged=false"); // nothing in the dry hold holds water (it would spill)
            out[i] = state(n);
        }
        return out;
    }

    /** The state, or the plain block when the re-theme left it properties the new block doesn't have (leaves -> wart block). */
    static BlockData state(String n) {
        try { return org.bukkit.Bukkit.createBlockData(n); }
        catch (RuntimeException e) {
            String plain = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
            try { return org.bukkit.Bukkit.createBlockData(plain); } catch (RuntimeException e2) { return Paint.bd(plain); }
        }
    }

    /** Turned half way round: north <-> south, east <-> west (keys and values), sign / skull rotations + 8. */
    static String turn(String s) {
        s = s.replace("north", "\u0001").replace("south", "north").replace("\u0001", "south").replace("east", "\u0001").replace("west", "east").replace("\u0001", "west");
        int i = s.indexOf("rotation=");
        if (i >= 0) {
            int j = i + 9, e = j;
            while (e < s.length() && Character.isDigit(s.charAt(e))) e++;
            s = s.substring(0, j) + ((Integer.parseInt(s.substring(j, e)) + 8) % 16) + s.substring(e);
        }
        return s;
    }

    /** The hidden way: the Trench's centre line where it crosses z = HZ + AVE_Z; the heap sits 4 west of it. */
    static void way() {
        TZ = HZ + AVE_Z;
        double px = Double.NaN;
        for (int i = 0; i + 1 < Trench.PX.length; i++) {
            double z0 = Trench.PZ[i], z1 = Trench.PZ[i + 1];
            if ((z0 - TZ) * (z1 - TZ) <= 0 && z0 != z1) { px = Trench.PX[i] + (Trench.PX[i + 1] - Trench.PX[i]) * (TZ - z0) / (z1 - z0); break; }
        }
        if (Double.isNaN(px)) px = -1470;
        MX = (int) Math.round(px) - 4;
        DOOR_X = MX - 2;
        STEP_X = HX + 200;
        TUN_END = HX + 150;
    }

    // =========================================================================================== the shape
    /** 0 at the centre, 1 at the cavern's wall (a superellipse, wobbled). */
    static double s(double dx, double dz) {
        double ax = Math.abs(dx) / A, az = Math.abs(dz - CZ) / B;
        double e = Math.sqrt(Math.sqrt(ax * ax * ax * ax + az * az * az * az));
        double a = Math.atan2(dz - CZ, dx);
        return e / (1 + 0.025 * Math.sin(5 * a + 0.9) + 0.015 * Math.sin(11 * a + 2.3));
    }

    /** The sea floor rises over the hold. */
    static double weight(int x, int z) { return Regions.weight(x, z, HX, HZ + CZ, R, BLEND, 8); }

    static boolean near(int x, int z, int extra) {
        if (Regions.near(x, z, HX, HZ + CZ, R + BLEND + 40 + extra)) return true;
        return ready && z > TZ - 10 - extra && z < TZ + 10 + extra && x > HX && x < MX + 12 + extra;
    }

    static int gi(int dx, int dz) { return (dx < G0X || dx > G1X || dz < G0Z || dz > G1Z) ? -1 : (dx - G0X) * GH + (dz - G0Z); }

    /** The roof's height over GF at a relative column, or -1 outside the cavern. */
    static int roofAt(int dx, int dz) { int i = gi(dx, dz); return i < 0 ? -1 : roof[i]; }

    /** World coordinates: inside the cavern's dry air, or the tunnel's. */
    static boolean inside(double x, double y, double z) {
        if (!ready) return false;
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        if (bz >= TZ - 2 && bz <= TZ + 2 && bx >= HX && bx <= DOOR_X + 1) return by >= -62 && by <= -54;   // the tunnel (and its door)
        int r = roofAt(bx - HX, bz - HZ);
        return r >= 0 && by > GF - 1 && by <= GF + r + 1;
    }

    /** The biome: the deep dark in the cavern and the tunnel (nothing spawns there). */
    static boolean biome(int x, int y, int z) {
        if (!ready) return false;
        if (z >= TZ - 2 && z <= TZ + 2 && x >= HX && x <= DOOR_X) return y <= -52;
        int r = roofAt(x - HX, z - HZ);
        return r >= 0 && y <= GF + r + 3;
    }

    /** World coordinates: in the hold's area at all (for the biome / music). */
    static boolean area(int x, int z) { int i = gi(x - HX, z - HZ); return i >= 0 && roof[i] >= 0; }

    private static void grids() {
        roof = new short[GW * GH];
        build = new short[GW * GH];
        dais = new boolean[GW * GH];
        java.util.Arrays.fill(build, (short) -999);
        // the builds' tops
        for (int lx = 0; lx < castle.sx; lx++) for (int lz = 0; lz < castle.sz; lz++) {
            int c = lx * castle.sz + lz; if (castle.colMax[c] < 0) continue;
            int i = gi(CASTLE_X0 + lx, CASTLE_Z0 + lz); if (i >= 0) build[i] = (short) Math.max(build[i], CASTLE_Y0 - GF + castle.colMax[c]);
        }
        int sx0 = STATUE_X - statue.sx / 2, sz0 = STATUE_Z - statue.sz / 2;
        for (int x = 0; x < statue.sx; x++) for (int z = 0; z < statue.sz; z++) {
            int lx = x, lz = z, c = lx * statue.sz + lz;
            if (statue.colMax[c] < 0) continue;
            int i = gi(sx0 + x, sz0 + z); if (i >= 0) build[i] = (short) Math.max(build[i], STATUE_Y - GF + statue.colMax[c]);
            if (statue.colMin[c] <= 2) for (int ox = -3; ox <= 3; ox++) for (int oz = -3; oz <= 3; oz++) { int j = gi(sx0 + x + ox, sz0 + z + oz); if (j >= 0) dais[j] = true; }
        }
        for (int dx = -24; dx <= 24; dx++) for (int dz = -24; dz <= 24; dz++) if (dx * dx + dz * dz <= 24 * 24) { int j = gi(STATUE_X + dx, STATUE_Z + dz); if (j >= 0) dais[j] = true; }
        for (int px : PORTAL_X) for (int dx = -11; dx <= 11; dx++) for (int dz = -7; dz <= 7; dz++) { int i = gi(px + dx, PORTAL_Z + dz); if (i >= 0) build[i] = (short) Math.max(build[i], 26); }
        // need = the builds' tops + 7, then a soft vault: every cell at least (a neighbour's need - 0.55 per block)
        float[] need = new float[GW * GH];
        for (int i = 0; i < need.length; i++) need[i] = build[i] > -999 ? build[i] + 7 : -999;
        chamfer(need, 0.55f, 0.78f);
        for (int dx = G0X; dx <= G1X; dx++) for (int dz = G0Z; dz <= G1Z; dz++) {
            int i = gi(dx, dz);
            double sv = s(dx, dz);
            if (sv >= 1) { roof[i] = -1; continue; }
            double dome = 30 + 106 * (1 - Math.pow(sv, 5));
            double edge = Math.sqrt(Math.max(0, Math.min(1, (1 - sv) / 0.07)));
            double r = Math.max(dome * edge, need[i]);
            r += (Paint.u(HX + dx, 7, HZ + dz, 4401) - 0.5) * 2 + 3 * Math.sin(dx / 23.0) * Math.cos(dz / 31.0);
            roof[i] = (short) Math.max(4, Math.min(ROOF_MAX, Math.round(r)));
        }
    }

    /** Two-pass chamfer: v[i] = max(v[i], v[n] - step) over the 8 neighbours. */
    private static void chamfer(float[] v, float a, float d) {
        for (int pass = 0; pass < 2; pass++) {
            for (int x = 0; x < GW; x++) for (int z = 0; z < GH; z++) {
                int i = x * GH + z; float b = v[i];
                if (x > 0) b = Math.max(b, v[i - GH] - a);
                if (z > 0) b = Math.max(b, v[i - 1] - a);
                if (x > 0 && z > 0) b = Math.max(b, v[i - GH - 1] - d);
                if (x > 0 && z < GH - 1) b = Math.max(b, v[i - GH + 1] - d);
                v[i] = b;
            }
            for (int x = GW - 1; x >= 0; x--) for (int z = GH - 1; z >= 0; z--) {
                int i = x * GH + z; float b = v[i];
                if (x < GW - 1) b = Math.max(b, v[i + GH] - a);
                if (z < GH - 1) b = Math.max(b, v[i + 1] - a);
                if (x < GW - 1 && z < GH - 1) b = Math.max(b, v[i + GH + 1] - d);
                if (x < GW - 1 && z > 0) b = Math.max(b, v[i + GH - 1] - d);
                v[i] = b;
            }
        }
    }

    // =========================================================================================== painting
    static boolean touches(Paint p) {
        return p.touches(HX - 230, HZ + CZ - 275, HX + 230, HZ + CZ + 275) || p.touches(HX, TZ - 8, MX + 10, TZ + 8);
    }

    static void paint(DeepGenerator g, DeepGenerator.Noise n, Paint p) {
        if (!ready || !touches(p)) return;
        massif(g, n, p);
        tunnel(p);
        cavern(p);
        heap(p);
        if (castle != null) {
            paste(p, statue, statuePal, STATUE_X - statue.sx / 2, STATUE_Y, STATUE_Z - statue.sz / 2, false);
            paste(p, castle, castlePal, CASTLE_X0, CASTLE_Y0, CASTLE_Z0, false);
        }
        roads(p);
        for (int i = 0; i < PORTAL_X.length; i++) portal(p, i);
        ribs(p);
        dress(p);
    }

    static String rock(int x, int y, int z) {
        double r = Paint.u(x, y, z, 4410);
        if (r < 0.04) return "tuff";
        if (r < 0.07) return "blackstone";
        return Math.floorMod(y + (int) (Paint.u(x, 0, z, 4411) * 3), 9) < 3 ? "tuff" : "deepslate";
    }

    /** Solid rock round the cavern: nothing of the Abyss or the crust's caves within reach of its air. */
    private static void massif(DeepGenerator g, DeepGenerator.Noise n, Paint p) {
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = p.x0 + lx, z = p.z0 + lz;
            double sv = s(x - HX, z - HZ);
            if (sv >= 1.2) continue;
            int up = g.upperFloor(n, x, z);
            int top = Math.min(up - 7, GF + ROOF_MAX + 30);
            for (int y = -61; y <= top; y++) {
                Material m = p.get(x, y, z);
                if (sv < 1.12 || !m.isSolid() || m == Material.BLACK_CONCRETE_POWDER) p.set(x, y, z, rock(x, y, z));
            }
        }
    }

    // ---------------------------------------------------------------- the hidden way in
    static boolean tunnelAir(int x, int y, int z) {
        if (z < TZ - 1 || z > TZ + 1 || x > DOOR_X - 1 || x < TUN_END) return false;
        int fl = x >= STEP_X ? -61 : -60;
        return y > fl && y <= fl + 3;
    }

    private static void tunnel(Paint p) {
        if (!p.touches(TUN_END - 4, TZ - 5, MX + 8, TZ + 5)) return;
        // the sleeve: rock round it (the Abyss's water, the Trench's floor water by the heap), never the shaft
        for (int x = Math.max(p.x0, TUN_END - 4); x <= Math.min(p.x0 + 15, DOOR_X); x++) for (int z = Math.max(p.z0, TZ - 4); z <= Math.min(p.z0 + 15, TZ + 4); z++)
            for (int y = -61; y <= -53; y++) {
                Material m = p.get(x, y, z);
                if (!m.isSolid() || m == Material.BLACK_CONCRETE_POWDER || x == DOOR_X) p.set(x, y, z, Paint.u(x, y, z, 4420) < 0.25 ? "tuff" : "deepslate");
            }
        for (int x = Math.max(p.x0, TUN_END); x <= Math.min(p.x0 + 15, DOOR_X - 1); x++) for (int z = Math.max(p.z0, TZ - 1); z <= Math.min(p.z0 + 15, TZ + 1); z++) {
            int fl = x >= STEP_X ? -61 : -60;
            p.set(x, fl, z, x == STEP_X - 1 ? "deepslate_tiles" : Paint.u(x, fl, z, 4421) < 0.3 ? "cracked_deepslate_tiles" : "deepslate_tiles");
            for (int y = fl + 1; y <= fl + 3; y++) p.set(x, y, z, "air");
            if (x == STEP_X) p.set(x, -60, z, "deepslate_tile_slab[type=bottom]"); // a half step: walked up without a jump
            // walls: a lantern now and then, a hidden way stays mostly dark
            if (z == TZ && Math.floorMod(x - DOOR_X, 24) == 12) p.set(x, fl + 1, TZ + 1, "soul_lantern");
            if (Paint.u(x, 0, z, 4422) < 0.06 && z != TZ) p.set(x, fl + 1, z, Paint.u(x, 1, z, 4423) < 0.5 ? "bone_block[axis=x]" : "skeleton_skull[rotation=" + (int) (Paint.u(x, 2, z, 1) * 16) + "]");
        }
        // the door at the shaft's foot, in a wall across the tunnel
        if (p.in(DOOR_X, -60, TZ)) {
            p.set(DOOR_X, -60, TZ, "dark_oak_door[facing=west,half=lower,hinge=left,open=false,powered=false]");
            p.set(DOOR_X, -59, TZ, "dark_oak_door[facing=west,half=upper,hinge=left,open=false,powered=false]");
        }
    }

    /** The heap on the Trench's floor and the shaft through it. */
    private static void heap(Paint p) {
        if (!p.touches(MX - 9, TZ - 9, MX + 9, TZ + 9)) return;
        for (int x = Math.max(p.x0, MX - 9); x <= Math.min(p.x0 + 15, MX + 9); x++) for (int z = Math.max(p.z0, TZ - 9); z <= Math.min(p.z0 + 15, TZ + 9); z++) {
            double r = Math.hypot(x - MX, (z - TZ - 0.5) * 1.2) + (Paint.u(x, 0, z, 4430) - 0.5) * 2.2;
            if (r > 8) continue;
            int h = (int) Math.round(-47 - (r / 8) * (r / 8) * 13 + (Paint.u(x, 1, z, 4431) - 0.5) * 2);
            boolean shaft = (x == MX - 1 || x == MX) && (z == TZ || z == TZ + 1);
            for (int y = -61; y <= h; y++) {
                if (shaft && y >= -60) { p.set(x, y, z, "water"); continue; }
                Material m = p.get(x, y, z);
                if (m != Material.WATER && m != Material.SEAGRASS && m != Material.TALL_SEAGRASS && m != Material.BUBBLE_COLUMN && m != Material.KELP && m != Material.KELP_PLANT && y > -61) continue;
                double q = Paint.u(x, y, z, 4432);
                p.set(x, y, z, q < 0.32 ? "bone_block[axis=" + (q < 0.1 ? "x" : q < 0.2 ? "z" : "y") + "]" : q < 0.6 ? "blackstone" : q < 0.75 ? "basalt" : q < 0.82 ? "sculk" : "deepslate");
            }
            if (!shaft && r < 7 && Paint.u(x, 2, z, 4433) < 0.12 && p.get(x, h + 1, z) == Material.WATER)
                p.set(x, h + 1, z, Paint.u(x, 3, z, 4434) < 0.5 ? "skeleton_skull[rotation=" + (int) (Paint.u(x, 4, z, 1) * 16) + ",waterlogged=true]" : "sculk_vein[down=true,waterlogged=true]");
        }
        // a broken rib leans over the mouth (it hides it from above)
        for (int t = 0; t <= 9; t++) {
            int x = MX - 4 + t, y = -45 + (int) Math.round(Math.sin(t / 9.0 * Math.PI) * 4);
            for (int z = TZ; z <= TZ + 1; z++) if (p.get(x, y, z) == Material.WATER) p.set(x, y, z, "bone_block[axis=x]");
        }
    }

    // ---------------------------------------------------------------- the cavern
    static boolean cavernAir(int x, int y, int z) {
        int r = roofAt(x - HX, z - HZ);
        return r >= 0 && y > GF && y <= GF + r;
    }

    private static void cavern(Paint p) {
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = p.x0 + lx, z = p.z0 + lz, dx = x - HX, dz = z - HZ, r = roofAt(dx, dz);
            if (r < 0) continue;
            // the floor and what's under it
            for (int y = -61; y <= GF; y++) p.set(x, y, z, y == GF ? ground(x, z) : rock(x, y, z));
            for (int y = GF + 1; y <= GF + r; y++) p.set(x, y, z, "air");
            // the roof's own face: sea lanterns set in it, lanterns hanging, stalactites over open ground
            int ry = GF + r + 1;
            p.set(x, ry, z, Paint.u(x, ry, z, 4440) < 0.012 ? "sea_lantern" : Paint.u(x, ry, z, 4441) < 0.05 ? "blackstone" : rock(x, ry, z));
            int bi = gi(dx, dz);
            int clear = r - Math.max(0, build[bi] > -999 ? build[bi] : 0);
            double u = Paint.u(x, 9, z, 4442);
            if (clear > 30 && u < 0.004) p.set(x, ry - 1, z, "soul_lantern[hanging=true]");
            else if (clear > 30 && u < 0.03 && !road(dx, dz)) {
                int len = 2 + (int) (Paint.u(x, 10, z, 4443) * 7);
                for (int k = 0; k < len; k++) {
                    String th = k == len - 1 ? "tip" : k == len - 2 ? "frustum" : k == 0 ? "base" : "middle";
                    p.set(x, ry - 1 - k, z, "pointed_dripstone[thickness=" + th + ",vertical_direction=down]");
                }
            }
        }
    }

    /** The cavern's floor top. */
    static String ground(int x, int z) {
        int dx = x - HX, dz = z - HZ;
        double v = Paint.u(x >> 3, 0, z >> 3, 4450) * 0.6 + Paint.u(x, 0, z, 4451) * 0.4;
        double sv = s(dx, dz);
        if (sv > 0.9) return v < 0.4 ? "tuff" : v < 0.7 ? "deepslate" : "sculk";
        if (v < 0.3) return "moss_block";
        if (v < 0.48) return "mud";
        if (v < 0.62) return "tuff";
        if (v < 0.72) return "sculk";
        return "deepslate";
    }

    // ---------------------------------------------------------------- the roads, the plaza, the dais
    static boolean road(int dx, int dz) {
        if (Math.abs(dx - PX) <= 4 && dz >= STATUE_Z + 26 && dz <= CASTLE_Z0 + 2) return true;            // the main road: statue to gate
        if (Math.abs(dz - AVE_Z) <= 4 && dx >= -78 && dx <= 190) return true;                              // the avenue
        for (int px : PORTAL_X) if (Math.abs(dx - px) <= 2 && dz > AVE_Z && dz <= PORTAL_Z - 6) return true; // to each portal
        return Math.hypot(dx - PX, dz - AVE_Z) <= 17;                                                      // the plaza
    }

    private static void roads(Paint p) {
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = p.x0 + lx, z = p.z0 + lz, dx = x - HX, dz = z - HZ;
            if (roofAt(dx, dz) < 0) continue;
            int bi = gi(dx, dz);
            if (dais[bi]) {
                double d = Math.hypot(dx - STATUE_X, dz - STATUE_Z);
                boolean edge = !dais[gi(dx + 1, dz)] || !dais[gi(dx - 1, dz)] || !dais[gi(dx, dz + 1)] || !dais[gi(dx, dz - 1)];
                p.set(x, GF + 1, z, edge ? "dark_prismarine" : "prismarine_bricks");
                if (p.get(x, GF + 2, z).isAir()) p.set(x, GF + 2, z, edge ? "dark_prismarine_slab[type=bottom]" : ((int) d) % 6 == 0 ? "sea_lantern" : "prismarine_bricks");
                continue;
            }
            if (!road(dx, dz) || build[bi] > -999 && !p.get(x, GF + 1, z).isAir()) continue;
            boolean plaza = Math.hypot(dx - PX, dz - AVE_Z) <= 17;
            String s;
            if (plaza) {
                double d = Math.hypot(dx - PX, dz - AVE_Z), a = Math.atan2(dz - AVE_Z, dx - PX);
                s = d < 3 ? "sea_lantern" : d < 4 ? "dark_prismarine" : ((int) (a / (Math.PI / 8)) & 1) == 0 && d < 15 ? "prismarine_bricks" : d > 15.5 ? "polished_deepslate" : "dark_prismarine";
            } else {
                boolean main = Math.abs(dx - PX) <= 4 && dz >= STATUE_Z + 26 && dz <= CASTLE_Z0 + 2;
                int across = main ? Math.abs(dx - PX) : Math.abs(dz - AVE_Z), along = main ? dz : dx;
                if (across >= 4) s = "polished_deepslate";
                else if (across == 0 && Math.floorMod(along, 8) == 0) s = "sea_lantern";
                else s = across <= 1 ? "dark_prismarine" : Paint.u(x, 1, z, 4460) < 0.15 ? "cracked_deepslate_tiles" : "deepslate_tiles";
            }
            p.set(x, GF, z, s);
            // lamp posts along both edges every 14
            boolean main = Math.abs(dx - PX) == 5 && Math.floorMod(dz, 14) == 0 && dz > STATUE_Z + 30 && dz < CASTLE_Z0 - 4;
            boolean ave = Math.abs(dz - AVE_Z) == 5 && Math.floorMod(dx, 14) == 0 && (dx < -24 || dx > 24) && dx < 176;
            if (main || ave) lamp(p, x, z);
        }
        // the plaza's centre: a basin with a column of sea lanterns
        int cx = HX + PX, cz = HZ + AVE_Z;
        if (p.touches(cx - 3, cz - 3, cx + 3, cz + 3)) {
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
                boolean rim = Math.abs(a) == 2 || Math.abs(b) == 2;
                p.set(cx + a, GF + 1, cz + b, rim ? "dark_prismarine_slab[type=bottom]" : "air");
                if (!rim) { p.set(cx + a, GF, cz + b, "water"); p.set(cx + a, GF - 1, cz + b, "sea_lantern"); }
            }
            p.set(cx, GF, cz, "sea_pickle[pickles=4,waterlogged=true]");
        }
    }

    static void lamp(Paint p, int x, int z) {
        p.set(x, GF + 1, z, "polished_deepslate");
        p.set(x, GF + 2, z, "polished_deepslate_wall[up=true]");
        p.set(x, GF + 3, z, "polished_deepslate_wall[up=true]");
        p.set(x, GF + 4, z, "sea_lantern");
        p.set(x, GF + 5, z, "dark_prismarine_slab[type=bottom]");
    }

    // ---------------------------------------------------------------- the portals
    /** Relative cells of portal i's opening (y relative to GF). */
    static List<int[]> openingRel(int i) {
        List<int[]> l = new ArrayList<>();
        for (int u = -PORTAL_W; u <= PORTAL_W; u++) for (int v = 3; v < 3 + PORTAL_H; v++) l.add(new int[]{PORTAL_X[i] + u, v, PORTAL_Z});
        return l;
    }

    /** Relative cells of portal i's crying obsidian frame. */
    static List<int[]> frameRel(int i) {
        List<int[]> l = new ArrayList<>();
        int w = PORTAL_W + 1, top = 3 + PORTAL_H;
        for (int u = -w; u <= w; u++) { l.add(new int[]{PORTAL_X[i] + u, 2, PORTAL_Z}); l.add(new int[]{PORTAL_X[i] + u, top, PORTAL_Z}); }
        for (int v = 3; v < top; v++) { l.add(new int[]{PORTAL_X[i] - w, v, PORTAL_Z}); l.add(new int[]{PORTAL_X[i] + w, v, PORTAL_Z}); }
        return l;
    }

    private static void portal(Paint p, int i) {
        int cx = HX + PORTAL_X[i], cz = HZ + PORTAL_Z;
        if (!p.touches(cx - 13, cz - 8, cx + 13, cz + 8)) return;
        boolean nether = i == 1;
        String main = nether ? "polished_blackstone_bricks" : "dark_prismarine", trim = nether ? "gilded_blackstone" : "prismarine_bricks",
                stair = nether ? "polished_blackstone_brick_stairs" : "dark_prismarine_stairs", slab = nether ? "polished_blackstone_brick_slab" : "dark_prismarine_slab",
                glow = nether ? "crying_obsidian" : "sea_lantern", crown = nether ? "magma_block" : "sea_lantern";
        int w = PORTAL_W + 1, top = 3 + PORTAL_H;
        // the platform (two steps up), steps front and back
        for (int u = -10; u <= 10; u++) for (int t = -5; t <= 5; t++) {
            int x = cx + u, z = cz + t;
            boolean stepF = t == -5 || t == 5, edge = Math.abs(u) == 10;
            if (stepF && !edge) { p.set(x, GF + 1, z, stair + "[facing=" + (t < 0 ? "south" : "north") + ",half=bottom,shape=straight]"); continue; }
            p.set(x, GF + 1, z, main);
            p.set(x, GF + 2, z, Math.abs(t) == 4 && !edge ? stair + "[facing=" + (t < 0 ? "south" : "north") + ",half=bottom,shape=straight]"
                    : edge || Math.abs(t) == 4 ? slab + "[type=bottom]" : (Math.abs(u) + Math.abs(t)) % 4 == 0 ? glow : "polished_deepslate");
        }
        // the crying obsidian ring (HoldLife lays the glowing overlays and the sheet)
        for (int[] c : frameRel(i)) p.set(HX + c[0], GF + c[1], HZ + c[2], "crying_obsidian");
        for (int[] c : openingRel(i)) p.set(HX + c[0], GF + c[1], HZ + c[2], "air");
        // the pillars either side, banded with light, a capital on each
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t++) for (int v = 2; v <= top + 2; v++) {
            int x = cx + s * (w + 1), z = cz + t;
            String b = v % 6 == 0 && t != 0 ? glow : v >= top + 1 ? "chiseled_deepslate" : t == 0 ? trim : main;
            p.set(x, GF + v, z, b);
            if (t == 0) p.set(cx + s * (w + 2), GF + v, z, v % 6 == 3 ? glow : main);
        }
        // the arch over it: stepped courses, stairs on the faces
        int[][] course = {{top + 1, w + 2}, {top + 2, w + 1}, {top + 3, w - 1}, {top + 4, w - 3}, {top + 5, w - 5}};
        for (int[] c : course) for (int u = -c[1]; u <= c[1]; u++) for (int t = -1; t <= 1; t++) {
            int x = cx + u, y = GF + c[0], z = cz + t;
            if (t == 0) p.set(x, y, z, Math.abs(u) == c[1] ? trim : main);
            else p.set(x, y, z, Math.abs(u) == c[1] ? stair + "[facing=" + (u < 0 ? "east" : "west") + ",half=bottom,shape=straight]" : stair + "[facing=" + (t < 0 ? "south" : "north") + ",half=bottom,shape=straight]");
        }
        // the crown: a lantern stone with amethyst / fire on top, end rods either side
        p.set(cx, GF + top + 6, cz, crown);
        p.set(cx, GF + top + 7, cz, nether ? "soul_campfire[lit=true,signal_fire=false,facing=north,waterlogged=false]" : "amethyst_cluster[facing=up]");
        for (int s = -1; s <= 1; s += 2) p.set(cx + s * 2, GF + top + 6, cz, "end_rod[facing=up]");
        // braziers out front
        for (int s = -1; s <= 1; s += 2) {
            int x = cx + s * 12, z = cz - 3;
            p.set(x, GF + 1, z, main); p.set(x, GF + 2, z, trim); p.set(x, GF + 3, z, glow);
            p.set(x, GF + 4, z, nether ? "soul_campfire[lit=true,signal_fire=false,facing=north,waterlogged=false]" : "amethyst_cluster[facing=up]");
        }
        // hanging lights under the arch, inside the frame's corners
        for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) p.set(cx + s * (w - 1), GF + top + 1 - 1, cz + t, "soul_lantern[hanging=true]");
    }

    // ---------------------------------------------------------------- the ribs over the avenue
    private static void ribs(Paint p) {
        for (int k = 0; k < 6; k++) {
            int rx = HX + 70 + k * 18, rz = HZ + AVE_Z;
            if (!p.touches(rx - 2, rz - 11, rx + 2, rz + 11)) continue;
            for (double a = 0; a <= Math.PI; a += 0.02) {
                int z = rz + (int) Math.round(Math.cos(a) * 9), y = GF + 1 + (int) Math.round(Math.sin(a) * 15);
                for (int th = 0; th <= 1; th++) {
                    int x = rx + th;
                    if (!cavernAir(x, y, z) && !p.get(x, y, z).isAir()) continue;
                    p.set(x, y, z, "bone_block[axis=y]");
                }
            }
        }
        // the tunnel's mouth: a ring of bone, the way in
        int mx = WALL_X;
        for (double a = 0; a <= Math.PI; a += 0.03) {
            int z = TZ + (int) Math.round(Math.cos(a) * 3), y = GF + (int) Math.round(Math.sin(a) * 5);
            if (y > GF) p.set(mx, y, z, "bone_block[axis=x]");
        }
    }

    // ---------------------------------------------------------------- dressing: ponds, pillars, amethyst, lichen
    private static void dress(Paint p) {
        // a pond fills the middle of a chunk, and only where nothing is built within 2 of the chunk
        boolean pondOk = Paint.u(p.x0 >> 4, 0, p.z0 >> 4, 4470) < 0.35 && s(p.x0 + 8 - HX, p.z0 + 8 - HZ) < 0.82;
        for (int ax = -2; ax < 18 && pondOk; ax++) for (int az = -2; az < 18 && pondOk; az++) {
            int dx = p.x0 + ax - HX, dz = p.z0 + az - HZ, bi = gi(dx, dz);
            if (bi < 0 || roof[bi] < 0 || build[bi] > -999 || dais[bi] || road(dx, dz) || nearFeature(dx, dz, 2)) pondOk = false;
        }
        for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
            int x = p.x0 + lx, z = p.z0 + lz, dx = x - HX, dz = z - HZ, r = roofAt(dx, dz);
            if (r < 0) continue;
            int bi = gi(dx, dz);
            if (build[bi] > -999 || dais[bi] || road(dx, dz) || nearFeature(dx, dz, 3)) continue;
            double sv = s(dx, dz);
            // ponds
            double pond = pondOk ? Math.hypot((x & 15) - 7.5, (z & 15) - 7.5) + (Paint.u(x, 0, z, 4471) - 0.5) * 2 : 99;
            if (pond < 5.5 && p.get(x, GF + 1, z).isAir()) {
                if (pond < 4.5) {
                    p.set(x, GF - 1, z, "sand");
                    double q = Paint.u(x, 1, z, 4472);
                    p.set(x, GF, z, q < 0.12 ? "sea_pickle[pickles=" + (1 + (int) (q * 30)) + ",waterlogged=true]" : q < 0.3 ? "seagrass" : "water");
                } else p.set(x, GF, z, "dark_prismarine");
                continue;
            }
            if (!p.get(x, GF + 1, z).isAir()) continue;
            double u = Paint.u(x, 3, z, 4480);
            // basalt pillars near the walls, floor to roof, with bands of light
            if (sv > 0.78 && sv < 0.95 && Paint.u(x >> 3, 5, z >> 3, 4481) < 0.12 && Math.hypot((x & 7) - 3.5, (z & 7) - 3.5) < 1.9) {
                for (int y = GF + 1; y <= GF + r; y++) p.set(x, y, z, Math.floorMod(y, 11) == 0 ? "sea_lantern" : "polished_basalt[axis=y]");
                continue;
            }
            if (u < 0.012) p.set(x, GF + 1, z, "amethyst_cluster[facing=up]");
            else if (u < 0.03) p.set(x, GF + 1, z, "glow_lichen[down=true]");
            else if (u < 0.036) p.set(x, GF + 1, z, "skeleton_skull[rotation=" + (int) (Paint.u(x, 4, z, 1) * 16) + "]");
            else if (u < 0.05 && p.get(x, GF, z) == Material.MOSS_BLOCK) p.set(x, GF + 1, z, "moss_carpet");
            else if (u < 0.06 && p.get(x, GF, z) == Material.MOSS_BLOCK) p.set(x, GF + 1, z, "short_grass");
            else if (u < 0.064) {
                int len = 2 + (int) (Paint.u(x, 6, z, 4482) * 4);
                for (int k = 0; k < len; k++) p.set(x, GF + 1 + k, z, "pointed_dripstone[thickness=" + (k == len - 1 ? "tip" : k == len - 2 ? "frustum" : k == 0 ? "base" : "middle") + ",vertical_direction=up]");
            }
            // glow lichen on the walls
            if (sv > 0.93) for (int y = GF + 1; y <= GF + Math.min(r, 30); y++) {
                if (Paint.u(x, y, z, 4483) > 0.06 || !p.get(x, y, z).isAir()) continue;
                String face = !cavernAir(x + 1, y, z) ? "east" : !cavernAir(x - 1, y, z) ? "west" : !cavernAir(x, y, z + 1) ? "south" : !cavernAir(x, y, z - 1) ? "north" : null;
                if (face != null) p.set(x, y, z, "glow_lichen[" + face + "=true]");
            }
        }
    }

    /** Relative: within d of a portal's platform or the plaza's basin (dressing keeps off). */
    static boolean nearFeature(int dx, int dz, int d) {
        for (int px : PORTAL_X) if (Math.abs(dx - px) <= 13 + d && Math.abs(dz - PORTAL_Z) <= 6 + d) return true;
        return dz > TZ - HZ - 6 && dz < TZ - HZ + 6 && dx > TUN_END - HX - 2;
    }

    static void paste(Paint p, Schematic sc, BlockData[] pal, int rx, int y0, int rz, boolean turned) {
        int ox = HX + rx, oz = HZ + rz;
        if (!p.touches(ox, oz, ox + sc.sx - 1, oz + sc.sz - 1)) return;
        for (int x = Math.max(ox, p.x0); x <= Math.min(ox + sc.sx - 1, p.x0 + 15); x++) for (int z = Math.max(oz, p.z0); z <= Math.min(oz + sc.sz - 1, p.z0 + 15); z++) {
            int lx = turned ? sc.sx - 1 - (x - ox) : x - ox, lz = turned ? sc.sz - 1 - (z - oz) : z - oz, c = lx * sc.sz + lz;
            for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) {
                int y = y0 + sc.ys[i];
                if (y <= -62) continue;                       // the bedrock stays
                BlockData d = pal[sc.idx[i]];
                if (d.getMaterial().isAir()) continue;
                p.set(x, y, z, d);
            }
        }
    }
}
