package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

import static net.faultlinesmp.world.WorldGen.hash;

/**
 * THE INFERNAL: a burning cavern far out in the Nether (a dome 360 across its radius, floor y 100, roof up to y 248) holding
 * the outlaw base: the owner's castle (re-themed for the Nether), the winged statue in front of it, the road between them,
 * and (see {@link InfernalPrison}) the prison under the castle. Pure functions of position: every chunk is painted whole
 * into a {@link Buf} and put into the live Nether by {@link InfernalLife} the first time the chunk loads.
 * All coordinates here are LOCAL (world minus CX / CZ); y is the world's.
 */
final class Infernal {
    private Infernal() {}

    static final int CX = 4900, CZ = -4900;
    static final double GROW = 1.9;                   // how much further the cavern reaches away from the prison
    static final int REACH = 1250;      // (v2 reaches ~H x BLEND = 900 + wobble; old chunks out to 1250 are still repainted)                    // nothing of ours is further than this from the middle (the grown rim + its fringe)
    static final int RZ = -40, R = 480;              // the dome's middle (local) and radius
    static final int FLOOR = 34, LAVA = FLOOR - 3, TOP = 121;       // the Infernal's ground is the Nether's own floor (its lava lakes level with the Nether's sea, y 31)
    static final int YMIN = -1;                     // the Nether is this deep with our datapack: the prison is built under its bedrock floor
    static final int CRUST = FLOOR - 14;              // the Infernal is only this thick: under it the plain Nether is left alone (but for the prison)
    static final int PX = 6;                          // the road's axis (the castle gate's x)
    static final int CASTLE_X0 = -122, CASTLE_Z0 = 10, CASTLE_Y0 = FLOOR - 4;   // the castle's corner (its 4 soil layers sink in)
    static final int STATUE_X = PX, STATUE_Z = -120, STATUE_Y = FLOOR + 3;
    /** THE PRISON IS NOT IN THE INFERNAL ANY MORE (2.0, owner): it stands on its own far out in the Nether, sealed in rock, and the only
     *  way in is the Modern Portal ({@link ModernPortal}). It is drawn this far WEST of where it is written. */
    static final int PRISON_DX = -9000;
    static final int OLD_PRISON_DX = -700;            // where it stood beside the Infernal before: {@link #oldPrison} fills that place in
    /** The road, roof and pillars that joined the Infernal to the old prison: gone (true only while drawing the OLD layout). */
    static final ThreadLocal<Boolean> LEGACY = ThreadLocal.withInitial(() -> false);
    static boolean linked() { return LEGACY.get(); }
    static final int HEAD_X = 280 + OLD_PRISON_DX, HEAD_Z = 90;
    static final int JOIN_X = 262 + OLD_PRISON_DX;         // where the prison's lake cavern runs out into this one (InfernalPrison.CE)       // the Descent (the prison stair's head)
    static final int HARBOR_X = -170, HARBOR_Z = -20, HARBOR_DECK = FLOOR + 30;   // the Ghast Navy's mooring tower
    static final long SEED = 0x1F3A7C5DL;

    static Schematic castle, statue;
    static BlockData[] castlePal, statuePal;
    static volatile boolean ready;

    // ------------------------------------------------------------------ the chunk buffer

    /** One chunk's worth of blocks in local coordinates; null = leave the Nether's own block. */
    static final class Buf {
        final int bx, bz;                // local coords of the chunk's corner
        final BlockData[] a = new BlockData[16 * 16 * (256 - YMIN)];
        static int idx(int lx, int y, int lz) { return ((y - YMIN) * 16 + lz) * 16 + lx; }
        /** Added to every x / y drawn (a piece designed at one place, drawn at another). */
        int sx, sy;
        Buf(int bx, int bz) { this.bx = bx; this.bz = bz; }
        private boolean in0(int x, int y, int z) { return x >= bx && x < bx + 16 && z >= bz && z < bz + 16 && y > YMIN && y < 256; }
        boolean in(int x, int y, int z) { return in0(x + sx, y + sy, z); }
        void set(int x, int y, int z, BlockData b) { x += sx; y += sy; if (in0(x, y, z)) a[idx(x - bx, y, z - bz)] = b; }
        BlockData get(int x, int y, int z) { x += sx; y += sy; return in0(x, y, z) ? a[idx(x - bx, y, z - bz)] : null; }
        boolean air(int x, int y, int z) { BlockData b = get(x, y, z); return b != null && b.getMaterial().isAir(); }
        boolean solid(int x, int y, int z) { BlockData b = get(x, y, z); return b != null && b.getMaterial().isSolid(); }
        /** Only into air. */
        void soft(int x, int y, int z, BlockData b) { if (air(x, y, z)) set(x, y, z, b); }
        boolean touches(int x0, int z0, int x1, int z1) { return x1 + sx >= bx && x0 + sx < bx + 16 && z1 >= bz && z0 < bz + 16; }
        void box(int x0, int y0, int z0, int x1, int y1, int z1, BlockData b) {
            for (int x = Math.max(Math.min(x0, x1), bx - sx); x <= Math.min(Math.max(x0, x1), bx + 15 - sx); x++)
                for (int z = Math.max(Math.min(z0, z1), bz); z <= Math.min(Math.max(z0, z1), bz + 15); z++)
                    for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) set(x, y, z, b);
        }
        /** The walls, floor and roof of a box (its inside is left). */
        void shell(int x0, int y0, int z0, int x1, int y1, int z1, BlockData b) {
            box(x0, y0, z0, x1, y0, z1, b); box(x0, y1, z0, x1, y1, z1, b);
            box(x0, y0, z0, x0, y1, z1, b); box(x1, y0, z0, x1, y1, z1, b);
            box(x0, y0, z0, x1, y1, z0, b); box(x0, y0, z1, x1, y1, z1, b);
        }
    }

    private static final Map<String, BlockData> BD = new HashMap<>();
    static synchronized BlockData b(String s) {
        return BD.computeIfAbsent(s, k -> WorldGen.Blocks.bd(k.contains(":") ? k : "minecraft:" + k));
    }
    static BlockData BEDROCK, AIR, NETHERRACK, BLACKSTONE, BASALT, PBASALT, MAGMA, LAVA_B, NYLIUM, SOUL_SOIL, FIRE, SOUL_FIRE, OBSIDIAN, CRYING,
            NBRICK, RNBRICK, PBB, CPBB, CHISEL, PBLACK, GILDED, SHROOM, BONE, QUARTZ, CHAIN, WART, STEM, HYPHAE, PURPLE, AMETHYST,
            GRATE, SOUL_LANTERN, LANTERN_HANG, GLOW, SMOOTH_BASALT, CNB, CRNB;

    static void blocks() {
        AIR = b("air"); NETHERRACK = b("netherrack"); BLACKSTONE = b("blackstone"); BASALT = b("basalt[axis=y]"); PBASALT = b("polished_basalt[axis=y]");
        MAGMA = b("magma_block"); LAVA_B = b("lava[level=0]"); NYLIUM = b("crimson_nylium"); SOUL_SOIL = b("soul_soil"); FIRE = b("fire");
        SOUL_FIRE = b("soul_fire"); BEDROCK = b("bedrock"); OBSIDIAN = b("obsidian"); CRYING = b("crying_obsidian"); NBRICK = b("nether_bricks"); RNBRICK = b("red_nether_bricks");
        PBB = b("polished_blackstone_bricks"); CPBB = b("cracked_polished_blackstone_bricks"); CHISEL = b("chiseled_polished_blackstone");
        PBLACK = b("polished_blackstone"); GILDED = b("gilded_blackstone"); SHROOM = b("shroomlight"); BONE = b("bone_block[axis=y]");
        QUARTZ = b("quartz_block"); CHAIN = b("iron_chain[axis=y]"); WART = b("nether_wart_block"); STEM = b("crimson_stem[axis=y]");
        HYPHAE = b("crimson_hyphae[axis=y]"); PURPLE = b("purple_terracotta"); AMETHYST = b("amethyst_block"); GRATE = b("waxed_copper_grate");
        SOUL_LANTERN = b("soul_lantern[hanging=false]"); LANTERN_HANG = b("soul_lantern[hanging=true]"); GLOW = b("glowstone");
        SMOOTH_BASALT = b("smooth_basalt"); CNB = b("chiseled_nether_bricks"); CRNB = b("cracked_nether_bricks");
    }
    static BlockData wallX(String m) { return b(m + "_wall[east=low,west=low,north=none,south=none,up=false]"); }
    static BlockData wallZ(String m) { return b(m + "_wall[east=none,west=none,north=low,south=low,up=false]"); }
    static BlockData post(String m) { return b(m + "_wall[east=none,west=none,north=none,south=none,up=true]"); }
    static BlockData stair(String m, String facing) { return b(m + "_stairs[facing=" + facing + ",half=bottom,shape=straight]"); }
    static BlockData stairTop(String m, String facing) { return b(m + "_stairs[facing=" + facing + ",half=top,shape=straight]"); }
    static BlockData slab(String m, boolean top) { return b(m + "_slab[type=" + (top ? "top" : "bottom") + "]"); }

    // ------------------------------------------------------------------ loading the two builds

    static void load(Logger log) {
        try {
            blocks();
            castle = read("castle"); statue = read("statue");
            castlePal = palette(castle, false); statuePal = palette(statue, true);
            InfernalPrison.plan();
            ModernPortal.load(log);
            ready = true;
        } catch (Throwable t) { log.warning("[Infernal] couldn't load the base: " + t); }
    }

    private static Schematic read(String n) throws java.io.IOException {
        try (java.io.InputStream in = Infernal.class.getResourceAsStream("/infernal/" + n + ".litematic")) {
            if (in == null) throw new java.io.IOException("missing /infernal/" + n + ".litematic");
            return Schematic.read(n, in);
        }
    }

    /** name prefix / whole name -> the Nether's version. First match wins; "=" = the whole name. */
    private static final String[][] THEME = {
            {"=dirt", "netherrack"}, {"=coarse_dirt", "soul_soil"}, {"=grass_block", "crimson_nylium"}, {"=dirt_path", "soul_soil"}, {"=farmland", "soul_soil"},
            {"=sand", "soul_sand"}, {"=gravel", "blackstone"}, {"=moss_block", "warped_wart_block"}, {"=stone", "blackstone"},
            {"=grass", "crimson_roots"}, {"=short_grass", "crimson_roots"}, {"=tall_grass", "air"}, {"=moss_carpet", "air"}, {"=vine", "air"}, {"=glow_lichen", "air"},
            {"=dandelion", "crimson_roots"}, {"=poppy", "crimson_fungus"}, {"=oxeye_daisy", "nether_sprouts"}, {"=cornflower", "warped_roots"},
            {"=azure_bluet", "nether_sprouts"}, {"=allium", "warped_fungus"}, {"=pink_tulip", "crimson_fungus"}, {"=lily_of_the_valley", "nether_sprouts"},
            {"=peony", "air"}, {"=sweet_berry_bush", "crimson_roots"}, {"=wheat", "nether_wart[age=3]"}, {"=bamboo", "air"}, {"=spore_blossom", "air"},
            {"=small_dripleaf", "air"}, {"=big_dripleaf", "air"}, {"=big_dripleaf_stem", "air"}, {"=flowering_azalea", "crimson_fungus"},
            {"=kelp", "air"}, {"=kelp_plant", "air"}, {"=sea_pickle", "air"}, {"=pumpkin", "shroomlight"},
            {"=red_mushroom", "crimson_fungus"}, {"=brown_mushroom", "warped_fungus"},
            {"=water", "lava"}, {"=water_cauldron", "cauldron"}, {"=lit_furnace", "furnace"},
            {"=pink_wool", "nether_wart_block"}, {"=pink_stained_glass", "red_stained_glass"}, {"=pink_stained_glass_pane", "red_stained_glass_pane"},
            {"=pink_carpet", "red_carpet"}, {"=white_stained_glass", "orange_stained_glass"}, {"=glass", "tinted_glass"}, {"=glass_pane", "black_stained_glass_pane"},
            {"=sea_lantern", "shroomlight"}, {"=glowstone", "shroomlight"}, {"=lantern", "soul_lantern"}, {"=campfire", "soul_campfire"},
            {"=gold_block", "gilded_blackstone"}, {"=raw_gold_block", "magma_block"}, {"=diamond_block", "crying_obsidian"}, {"=emerald_block", "warped_wart_block"},
            {"=netherite_block", "obsidian"}, {"=iron_block", "chiseled_polished_blackstone"}, {"=beacon", "shroomlight"}, {"=conduit", "soul_lantern"},
            {"=ender_chest", "crying_obsidian"}, {"=enchanting_table", "chiseled_nether_bricks"}, {"=tnt", "red_nether_bricks"}, {"=redstone_block", "red_nether_bricks"},
            {"=dragon_head", "wither_skeleton_skull"}, {"=creeper_head", "wither_skeleton_skull"}, {"=zombie_head", "wither_skeleton_skull"}, {"=skeleton_skull", "wither_skeleton_skull"},
            {"=bookshelf", "chiseled_nether_bricks"}, {"=sticky_piston", "polished_blackstone"},
            {"=light_blue_terracotta", "red_terracotta"}, {"=gray_terracotta", "black_terracotta"}, {"=light_gray_terracotta", "gray_terracotta"},
            {"=cut_sandstone", "quartz_bricks"}, {"smooth_sandstone", "quartz"}, {"=bricks", "red_nether_bricks"}, {"brick_s", "red_nether_brick_s"},
            {"=light_gray_wool", "gray_concrete"}, {"=white_wool", "black_concrete"}, {"=blue_wool", "red_concrete"}, {"=lime_wool", "red_concrete"},
            {"=purple_wool", "black_concrete"}, {"=red_wool", "red_concrete"}, {"=black_wool", "black_concrete"},
            {"flowering_azalea_leaves", "nether_wart_block"}, {"azalea_leaves", "warped_wart_block"}, {"spruce_leaves", "nether_wart_block"},
            {"mossy_stone_brick", "cracked_polished_blackstone_bricks|polished_blackstone_brick"}, {"mossy_cobblestone", "blackstone"},
            {"cracked_stone_bricks", "cracked_polished_blackstone_bricks"}, {"chiseled_stone_bricks", "chiseled_polished_blackstone"},
            {"stone_brick", "polished_blackstone_brick"}, {"stone_button", "polished_blackstone_button"}, {"stone_s", "blackstone_s"},
            {"cobblestone", "blackstone"}, {"cobbled_deepslate", "blackstone"},
            {"cracked_deepslate_tiles", "cracked_nether_bricks"}, {"deepslate_tile", "red_nether_brick"}, {"deepslate_brick", "nether_brick"},
            {"polished_deepslate", "polished_blackstone"}, {"polished_andesite", "polished_blackstone"},
            {"stripped_dark_oak", "stripped_crimson"}, {"dark_oak_wood", "crimson_hyphae"}, {"dark_oak_log", "crimson_stem"}, {"dark_oak", "crimson"},
            {"stripped_spruce", "stripped_crimson"}, {"spruce_wood", "crimson_hyphae"}, {"spruce_log", "crimson_stem"}, {"spruce", "crimson"},
            {"stripped_mangrove", "stripped_crimson"}, {"mangrove_wood", "crimson_hyphae"}, {"mangrove", "crimson"},
            {"stripped_oak", "stripped_warped"}, {"oak", "warped"}, {"birch", "warped"},
            {"dead_", "air"}, {"tube_coral", "air"}, {"brain_coral", "air"}, {"bubble_coral", "air"}, {"fire_coral", "air"}, {"horn_coral", "air"},
            {"potted_", "flower_pot"},
    };
    private static final String[][] STATUE_THEME = {
            {"=polished_andesite", "smooth_quartz"}, {"=andesite", "quartz_bricks"}, {"=smooth_stone", "bone_block"}, {"=polished_diorite", "quartz_block"},
            {"=stone_bricks", "polished_blackstone_bricks"}, {"=cracked_stone_bricks", "cracked_polished_blackstone_bricks"},
            {"=mossy_stone_bricks", "gilded_blackstone"}, {"dark_oak_leaves", "nether_wart_block"}, {"azalea_leaves", "nether_wart_block"},
    };

    static String theme(String full, String[][] table) {
        String name = full.startsWith("minecraft:") ? full.substring(10) : full, props = "";
        int i = name.indexOf('[');
        if (i >= 0) { props = name.substring(i); name = name.substring(0, i); }
        for (String[] r : table) {
            String k = r[0], out = null;
            if (k.startsWith("=")) { if (name.equals(k.substring(1))) out = r[1]; }
            else if (name.startsWith(k)) {
                String to = r[1];
                if (to.contains("|")) { String[] p = to.split("\\|"); out = name.equals(k + "s") || name.equals(k) ? p[0] : p[1] + name.substring(k.length()); }
                else out = to.equals("air") || to.equals("flower_pot") ? to : to + name.substring(k.length());
            }
            if (out != null) {
                if (out.equals("air")) return "minecraft:air";
                if (out.contains("[")) return "minecraft:" + out;
                // the blackstone family's plain names: "polished_blackstone_brick" + "s" exists, but a few results need mending
                if (out.equals("nether_brick")) out = "nether_bricks";
                if (out.equals("red_nether_brick")) out = "red_nether_bricks";
                if (out.equals("red_nether_bricks_slab") || out.equals("red_nether_bricks_stairs")) out = out.replace("bricks_", "brick_");
                if (out.equals("nether_bricks_slab") || out.equals("nether_bricks_stairs") || out.equals("nether_bricks_wall")) out = out.replace("bricks_", "brick_");
                if (out.equals("red_nether_brick_tiles") || out.equals("red_nether_bricks")) out = "red_nether_bricks";
                if (out.equals("nether_brick_s") ) out = "nether_bricks";
                if (out.equals("crimson_wood")) out = "crimson_hyphae";
                if (out.equals("stripped_crimson_wood")) out = "stripped_crimson_hyphae";
                if (out.equals("stripped_crimson_log")) out = "stripped_crimson_stem";
                if (out.equals("stripped_warped_wood")) out = "stripped_warped_hyphae";
                if (out.equals("stripped_warped_log")) out = "stripped_warped_stem";
                return "minecraft:" + out + props.replace("waterlogged=true", "waterlogged=false");
            }
        }
        return "minecraft:" + name + props.replace("waterlogged=true", "waterlogged=false");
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

    private static BlockData[] palette(Schematic sc, boolean isStatue) {
        BlockData[] out = new BlockData[sc.paletteNames.length];
        for (int i = 0; i < out.length; i++) {
            String n = theme(sc.paletteNames[i], isStatue ? STATUE_THEME : THEME);
            if (isStatue) n = turn(n);
            BlockData d = WorldGen.Blocks.bd(n);
            // anything a table missed that would burn, melt or flood down here
            Material m = d.getMaterial();
            if (m == Material.WATER || m.name().endsWith("_LEAVES") || m == Material.STONE) d = m == Material.WATER ? LAVA_B : m == Material.STONE ? BLACKSTONE : WART;
            out[i] = d;
        }
        return out;
    }

    // ------------------------------------------------------------------ noise

    static double rnd(int x, int z, int salt) { return (hash(SEED, x, z, salt) >>> 11) / (double) (1L << 53); }
    static int ri(int x, int z, int salt, int n) { return (int) Math.floorMod(hash(SEED, x, z, salt), (long) n); }
    static double vn(double x, double z, int salt) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0; fx = fx * fx * (3 - 2 * fx); fz = fz * fz * (3 - 2 * fz);
        double a = rnd(x0, z0, salt), b2 = rnd(x0 + 1, z0, salt), c = rnd(x0, z0 + 1, salt), d = rnd(x0 + 1, z0 + 1, salt);
        return a + (b2 - a) * fx + (c - a) * fz + (a - b2 - c + d) * fx * fz;
    }
    static double fbm(double x, double z, int salt) { return vn(x, z, salt) * 0.55 + vn(x * 2.1, z * 2.1, salt + 1) * 0.3 + vn(x * 4.3, z * 4.3, salt + 2) * 0.15; }

    // ------------------------------------------------------------------ the shape of the place

    /** THE INFERNAL v2 (2.0, the owner: "fits like a regular biome in the Nether... about 1000 x 1000"): the Infernal proper is a
     *  rounded square H x 2 across (out() < 1), round its middle; past it, up to out() = BLEND, its ground CLIMBS and its ceiling
     *  comes down until the open space pinches out into the Nether's own rock: from every neighbouring biome you walk DOWN into it,
     *  and its floor rises and falls like the Nether's own (terraces, hills, lava basins), with ledges and hanging rock overhead. */
    static final int H = 500;
    static final double BLEND = 1.8;
    static double edge(int x, int z) {
        double a = Math.atan2(z - RZ, x);
        return H * (1 + 0.05 * Math.sin(3 * a + 0.7) + 0.03 * Math.sin(7 * a + 2.1) + 0.02 * Math.sin(13 * a) + 0.12 * (vn(x / 160.0, z / 160.0, 90) - 0.5));
    }
    /** How far out a column is: 0 = the middle, 1 = the Infernal's edge, BLEND = where its slopes meet the Nether's rock. */
    static double out(int x, int z) {
        double e = edge(x, z), dx = x / e, dz = (z - RZ) / e;
        dx *= dx; dz *= dz;
        return Math.sqrt(Math.sqrt(dx * dx + dz * dz));
    }
    static boolean inside(int x, int z) { return out(x, z) < 1; }

    /** True where the cavern is cut right up through the Nether's roof to the open sky: over the castle and round the statue (both stand taller than the Nether). */
    static boolean skyCut(int x, int z) {
        return x >= CASTLE_X0 - 12 && x <= CASTLE_X0 + 256 && z >= CASTLE_Z0 - 12 && z <= CASTLE_Z0 + 172 || Math.hypot(x - STATUE_X, z - STATUE_Z) < 74;      // 74: the wings are 116 across (54 cut through them)
    }
    /** The bedrock lid over a sky cut (two thick, from this y): nobody walks in off the Nether's roof. Statue 123 tall, castle 105. */
    static int capY(int x, int z) { return Math.hypot(x - STATUE_X, z - STATUE_Z) < 74 ? Math.min(250, FLOOR + 136) : Math.min(250, CASTLE_Y0 + 114); }
    /** Kept for the callers that ask how far out the Infernal's ground reaches. */
    static final double FRINGE = BLEND;
    /** 0 in the Infernal (out <= 0.7), rising to 1 where its slopes meet the Nether (eased). */
    static double climb(double o) { double t = Math.max(0, Math.min(1, (o - 0.7) / (BLEND - 0.7))); return t * t * (3 - 2 * t); }
    /** The cavern's ceiling over a column (0 = no open space here: the Nether's own rock). */
    static int roof(int x, int z) {
        if (skyCut(x, z)) return capY(x, z);
        double o = out(x, z);
        if (o >= BLEND) return 0;
        int g = Math.max(ground(x, z), LAVA);
        double t = climb(o);
        double gap = 9 + Math.pow(1 - t, 1.25) * (48 + 70 * fbm(x / 110.0, z / 110.0, 100)) + 14 * (vn(x / 23.0, z / 23.0, 40) - 0.5) + 16 * (fbm(x / 48.0, z / 48.0, 92) - 0.5);
        if (o > BLEND - 0.3) { double k = (BLEND - o) / 0.3; gap *= k * k * (3 - 2 * k); }       // the last stretch pinches shut, ragged
        int r = Math.min(TOP, g + (int) Math.round(gap));
        // toward the prison the vault rises to meet the lake cavern's roof: one open space, no lintel between them
        if (linked() && x >= JOIN_X - 6 && x < JOIN_X + 130 && z > -230 && z < 250) r = Math.max(r, Math.min(TOP, 103 - (int) (0.55 * Math.max(0, x - JOIN_X)) - Math.max(0, Math.max(-175 - z, z - 175)) * 2));
        return r - g < 3 ? 0 : r;
    }
    /** 3D value noise (for the Nether's ledges, overhangs and hanging rock). */
    static double vn3(double x, double y, double z, int salt) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = x - x0, fy = y - y0, fz = z - z0;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
        double v0 = lerp2(x0, y0, z0, fx, fz, salt), v1 = lerp2(x0, y0 + 1, z0, fx, fz, salt);
        return v0 + (v1 - v0) * fy;
    }
    private static double lerp2(int x0, int y, int z0, double fx, double fz, int salt) {
        int s = salt * 131 + y * 7919;
        double a = rnd(x0, z0, s), b2 = rnd(x0 + 1, z0, s), c = rnd(x0, z0 + 1, s), d = rnd(x0 + 1, z0 + 1, s);
        return a + (b2 - a) * fx + (c - a) * fz + (a - b2 - c + d) * fx * fz;
    }

    private static double rectDist(int x, int z, int x0, int z0, int x1, int z1) {
        double dx = Math.max(Math.max(x0 - x, x - x1), 0), dz = Math.max(Math.max(z0 - z, z - z1), 0);
        return Math.hypot(dx, dz);
    }
    /** Distance to the built-on ground (0 on it): the castle's plot, the road, the statue's plaza, the way to the Descent. */
    static double baseDist(int x, int z) {
        double d = rectDist(x, z, CASTLE_X0 - 8, CASTLE_Z0 - 8, CASTLE_X0 + 252, CASTLE_Z0 + 168);
        d = Math.min(d, rectDist(x, z, PX - 9, RZ - R - 30, PX + 9, CASTLE_Z0));
        d = Math.min(d, Math.max(0, Math.hypot(x - STATUE_X, z - STATUE_Z) - 84));
        if (linked()) {
            d = Math.min(d, rectDist(x, z, HEAD_X - 12, HARBOR_Z - 8, HARBOR_X, HARBOR_Z + 8));
            d = Math.min(d, rectDist(x, z, HEAD_X - 12, HARBOR_Z - 8, HEAD_X + 12, HEAD_Z + 12));
            d = Math.min(d, rectDist(x, z, JOIN_X - 2, HEAD_Z - 10, HEAD_X + 12, HEAD_Z + 10));
        }
        d = Math.min(d, rectDist(x, z, HARBOR_X, HARBOR_Z - 6, PX, HARBOR_Z + 6));
        d = Math.min(d, Math.max(0, Math.hypot(x - HARBOR_X, z - HARBOR_Z) - 36));
        return d;
    }
    /** The castle's own ground and air: its water is lava that never flows (InfernalLife holds it still). */
    static boolean castleBox(int x, int y, int z) { return x >= CASTLE_X0 - 2 && x <= CASTLE_X0 + 247 && z >= CASTLE_Z0 - 2 && z <= CASTLE_Z0 + 163 && y >= CASTLE_Y0 - 1; }

    /** No mobs, no fire, no trees: the base and 32 round it. */
    static boolean baseZone(int x, int z) { return baseDist(x, z) <= 32; }

    static int ground(int x, int z) {
        double bd = baseDist(x, z);
        if (bd <= 0) return FLOOR;
        double m = Math.min(1, bd / 30); m = m * m * (3 - 2 * m);
        double h = (fbm(x / 75.0, z / 75.0, 1) - 0.47) * 44 + (vn(x / 17.0, z / 17.0, 5) - 0.5) * 7;
        double terr = vn(x / 140.0, z / 140.0, 91);                                     // terraced stretches (the Nether's stepped ledges)
        if (terr > 0.5) { double q = Math.floor(h / 6.0) * 6.0; h += (q - h) * Math.min(1, (terr - 0.5) * 3.2); }
        double o = out(x, z);
        double up = climb(o) * (30 + 14 * (fbm(x / 90.0, z / 90.0, 93) - 0.5));          // the slopes climb toward the Nether round it
        int g = Math.max(FLOOR - 9, FLOOR + (int) Math.round(m * h + up));               // never through the crust
        return Math.min(g, TOP - 12);
    }

    static BlockData rock(int x, int y, int z) {
        int band = Math.floorMod(y + (int) (7 * vn(x / 31.0, z / 31.0, 9)), 23);
        if (band < 3) return BLACKSTONE;
        if (band == 11) return BASALT;
        if (band == 17 && ri(x * 31 + y, z, 11, 5) == 0) return MAGMA;
        return ri(x * 13 + y * 7, z, 12, 37) == 0 ? b("nether_quartz_ore") : NETHERRACK;
    }

    // ------------------------------------------------------------------ painting a chunk

    /** True when the chunk (local corner) has anything of ours in it. */
    static boolean touches(int bx, int bz) {
        return near(bx, bz, -REACH - 10, RZ - REACH - 10, REACH + 10, RZ + REACH + 10)
                || near(bx, bz, InfernalPrison.X0 + PRISON_DX - 16, InfernalPrison.Z0 - 16, InfernalPrison.CE + PRISON_DX + 16, InfernalPrison.Z1 + 16);
    }
    private static boolean near(int bx, int bz, int x0, int z0, int x1, int z1) { return bx + 15 >= x0 && bx <= x1 && bz + 15 >= z0 && bz <= z1; }
    /** True when the chunk is (also) part of the prison's own place. */
    static boolean prisonChunk(int bx, int bz) { return near(bx, bz, InfernalPrison.X0 + PRISON_DX - 16, InfernalPrison.Z0 - 16, InfernalPrison.CE + PRISON_DX + 16, InfernalPrison.Z1 + 16); }

    /** What the OLD layout put here (the prison beside the Infernal, its road, pillars and the raised roof that joined them). A repaint
     *  fills every one of those blocks still standing where the new layout draws nothing with the Nether's rock. */
    static boolean oldPrisonChunk(int bx, int bz) { return near(bx, bz, InfernalPrison.X0 + OLD_PRISON_DX - 16, -240, HARBOR_X + 40, InfernalPrison.Z1 + 16); }
    static Buf oldPrison(int bx, int bz) {
        if (!oldPrisonChunk(bx, bz)) return null;
        Buf f = new Buf(bx, bz);
        LEGACY.set(true);
        try {
            for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) {     // the raised roof's air
                if (!(x >= JOIN_X - 6 && x < JOIN_X + 130 && z > -230 && z < 250)) continue;
                double o = out(x, z);
                if (o >= BLEND) continue;
                int c = roof(x, z);
                if (c == 0) continue;
                for (int y = Math.max(ground(x, z), LAVA) + 1; y < c; y++) f.set(x, y, z, AIR);
            }
            road(f);
            roadPillars(f);
            InfernalPrison.paint(f, OLD_PRISON_DX);
        } finally { LEGACY.set(false); }
        return f;
    }

    static Buf paint(int bx, int bz) {
        Buf f = new Buf(bx, bz);
        terrain(f);
        features(f);
        if (PASSES) passes(f);
        road(f);
        roadPillars(f);
        harbor(f);
        plaza(f);
        paste(f, statue, statuePal, STATUE_X - statue.sx / 2, STATUE_Y, STATUE_Z - statue.sz / 2, true, 0);
        paste(f, castle, castlePal, CASTLE_X0, CASTLE_Y0, CASTLE_Z0, false, 0);
        castlePolish(f);
        InfernalPrison.paint(f);
        settle(f);
        return f;
    }

    private static boolean needsFloor(Material m) {
        String n = m.name();
        return n.endsWith("_ROOTS") || n.endsWith("_FUNGUS") || m == Material.NETHER_SPROUTS || m == Material.NETHER_WART || n.endsWith("_CARPET") || n.endsWith("CANDLE") || n.contains("FLOWER_POT")
                || n.endsWith("RAIL") || n.endsWith("PRESSURE_PLATE") || m == Material.REDSTONE_WIRE || m == Material.TORCH || m == Material.SOUL_TORCH || m == Material.REDSTONE_TORCH
                || n.contains("AMETHYST_BUD") || m == Material.AMETHYST_CLUSTER || m == Material.REPEATER || m == Material.COMPARATOR || n.endsWith("_DOOR") || n.endsWith("_BED");
    }

    /** The last pass over a chunk: whatever would go out, pop off, drip or pour once the game touches it is made safe. */
    private static void settle(Buf f) {
        for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) {
            for (int y = YMIN + 2; y <= 254; y++) {
                BlockData d = f.get(x, y, z);
                if (d == null) continue;
                Material m = d.getMaterial();
                if (m.isAir()) continue;
                BlockData below = f.get(x, y - 1, z);
                Material bm = below == null ? Material.NETHERRACK : below.getMaterial();
                if (m == Material.FIRE) { if (bm != Material.NETHERRACK && bm != Material.MAGMA_BLOCK) f.set(x, y, z, AIR); }
                else if (m == Material.SOUL_FIRE) { if (bm != Material.SOUL_SOIL && bm != Material.SOUL_SAND) { if (bm.isSolid()) f.set(x, y - 1, z, SOUL_SOIL); else f.set(x, y, z, AIR); } }
                else if (needsFloor(m)) { if (!bm.isSolid() && !(m.name().endsWith("_DOOR") && bm == m) && !(m.name().endsWith("_BED"))) f.set(x, y, z, AIR); }
                else if (m == Material.POINTED_DRIPSTONE && d instanceof org.bukkit.block.data.type.PointedDripstone pd && pd.getVerticalDirection() == org.bukkit.block.BlockFace.UP) { if (bm.isAir()) f.set(x, y, z, AIR); }
            }
            for (int y = 253; y >= 2; y--) {                        // things that hang: from the top down
                BlockData d = f.get(x, y, z);
                if (d == null) continue;
                Material m = d.getMaterial();
                BlockData above = f.get(x, y + 1, z);
                boolean nothing = above != null && above.getMaterial().isAir();
                if ((m == Material.WEEPING_VINES || m == Material.WEEPING_VINES_PLANT) && nothing) f.set(x, y, z, AIR);
                else if (m == Material.POINTED_DRIPSTONE && d instanceof org.bukkit.block.data.type.PointedDripstone pd && pd.getVerticalDirection() == org.bukkit.block.BlockFace.DOWN && nothing) f.set(x, y, z, AIR);
                else if (d instanceof org.bukkit.block.data.type.Lantern ln && ln.isHanging() && nothing) f.set(x, y, z, AIR);
            }
        }
    }

    private static void terrain(Buf f) {
        for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) {
            double o = out(x, z);
            if (o >= BLEND) continue;
            if (o >= 1 && InfernalPrison.footprint(x, z)) continue;                     // never into the prison's rock
            int c = roof(x, z);
            if (c == 0) continue;                                                        // the Nether's own rock stands here
            int g = ground(x, z);
            boolean core = o < 1;
            for (int y = core ? Math.min(CRUST, g - 6) : g - 6; y < g; y++) f.set(x, y, z, rock(x, y, z));
            double bd = baseDist(x, z);
            // the surface
            double n = vn(x / 9.0, z / 9.0, 30), ridge = Math.abs(vn(x / 26.0, z / 26.0, 31) - 0.5);
            BlockData top;
            if (g <= LAVA) top = g >= LAVA - 1 ? MAGMA : BLACKSTONE;
            else if (bd <= 0) top = NETHERRACK;
            else if (ridge < 0.025) top = ri(x, z, 32, 4) == 0 ? CRYING : ri(x, z, 33, 5) == 0 ? GILDED : b("crimson_hyphae[axis=y]");      // the purple crust's veins
            else if (n > 0.72) top = BLACKSTONE;
            else if (n < 0.2) top = SOUL_SOIL;
            else top = ri(x, z, 33, 3) == 0 ? NETHERRACK : NYLIUM;
            f.set(x, g, z, top);
            if (g < LAVA) for (int y = g + 1; y <= LAVA; y++) f.set(x, y, z, LAVA_B);
            boolean sky = skyCut(x, z);
            int floorTop = Math.max(g, LAVA);
            for (int y = floorTop + 1; y < c; y++) f.set(x, y, z, AIR);
            // THE NETHER'S OWN SHAPES: ledges, overhangs, hanging rock and the odd floor-to-ceiling column, away from the base
            if (!sky && bd > 48 && c - floorTop > 14) {
                double col = vn(x / 13.0, z / 13.0, 94);
                boolean pillar = col > 0.9 && vn(x / 61.0, z / 61.0, 95) > 0.55;
                for (int y = floorTop + 1; y < c; y++) {
                    double above = y - floorTop, below = c - y;
                    double thr = 1.08 - 0.46 * Math.max(0, 1 - above / 9.0) - 0.56 * Math.max(0, 1 - below / 18.0); // only grows off the floor or the ceiling (mid-air blobs floated)
                    double d = vn3(x / 24.0, y / 13.0, z / 24.0, 96) * 0.82 + vn3(x / 8.0, y / 6.0, z / 8.0, 97) * 0.18;
                    if (pillar || d > thr) f.set(x, y, z, y > c - 3 || y < floorTop + 3 ? NETHERRACK : rock(x, y, z));
                }
                if (pillar) for (int y = floorTop + 1; y < c; y += 7) f.set(x, y, z, BASALT);
            }
            if (!sky && c > floorTop + 2) {
                // the ceiling: three blocks of our own rock under the Nether's (so its lava pockets stay shut), glowing seams, teeth
                for (int y = c; y <= Math.min(124, c + 2); y++) f.set(x, y, z, y == c && ri(x, z, 34, 41) == 0 ? SHROOM : y == c && ridge < 0.02 ? MAGMA : (y + x + z) % 11 == 0 ? BASALT : y > c ? BLACKSTONE : NETHERRACK);
                double st = vn(x / 5.0, z / 5.0, 35);
                if (st > 0.74 && c > floorTop + 20) { int len = (int) ((st - 0.74) * 70); for (int y = c - 1; y >= c - len && y > floorTop + 4; y--) f.set(x, y, z, y < c - len + 2 ? BASALT : NETHERRACK); }
                if (ri(x, z, 98, 70) == 0 && c > floorTop + 10) { int vl = 2 + ri(x, z, 99, 9); for (int v = 1; v <= vl; v++) f.set(x, c - v, z, b(v == vl ? "weeping_vines" : "weeping_vines_plant")); }
            } else if (sky && (!skyCut(x + 2, z) || !skyCut(x - 2, z) || !skyCut(x, z + 2) || !skyCut(x, z - 2))) {
                int nc = Math.min(Math.min(roof(x + 2, z), roof(x - 2, z)), Math.min(roof(x, z + 2), roof(x, z - 2)));      // the shaft's lining, from the vault up through the bedrock
                if (nc > 0) for (int y = nc; y <= c + 1; y++) f.set(x, y, z, y >= 123 ? BEDROCK : (y + x + z) % 9 == 0 ? BASALT : BLACKSTONE);
            }
            if (sky) { f.set(x, c, z, BEDROCK); f.set(x, c + 1, z, BEDROCK); }      // the lid
            // what burns on the ground
            if (g > LAVA && bd > 32 && f.air(x, g + 1, z)) {
                int r = ri(x, z, 36, 100);
                if (top == NETHERRACK && r < 22) f.set(x, g + 1, z, FIRE);
                else if (top == SOUL_SOIL && r < 6) f.set(x, g + 1, z, SOUL_FIRE);
                else if (top == NYLIUM && r < 14) f.set(x, g + 1, z, b(r < 8 ? "crimson_roots" : r < 12 ? "nether_sprouts" : "crimson_fungus"));
                else if (top == NYLIUM && r > 96) { f.set(x, g, z, NETHERRACK); f.set(x, g + 1, z, FIRE); }
            }
        }
    }

    /** THE PASSES: eight broad ways out through whatever rock stands at the rim, level with the Nether's floor (a causeway where they cross lava). */
    /** The owner removed the paths out of the Infernal: none are drawn any more, and the ones already built are taken away. */
    static final boolean PASSES = false;
    /** What the passes used to draw in this chunk (for clearing them out of chunks painted before). */
    static Buf oldPasses(int bx, int bz) { Buf f = new Buf(bx, bz); passes(f); return f; }
    static final int PASS = 420;       // long enough that each one runs into the Nether's own caves
    private static void passes(Buf f) {
        for (int k = 0; k < 12; k++) {
            double a = Math.PI / 12 + k * Math.PI / 6, ca = Math.cos(a), sa = Math.sin(a);
            for (int t = R - 60; t <= R + PASS; t++) {
                int cx = (int) Math.round(ca * t), cz = RZ + (int) Math.round(sa * t);
                if (InfernalPrison.footprint(cx + (int) Math.round(ca * 14), cz + (int) Math.round(sa * 14))) break;     // this one ends at the prison's rock
                if (!f.touches(cx - 6, cz - 6, cx + 6, cz + 6)) continue;
                boolean inside = out(cx, cz) < 0.97;
                for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                    double dd = Math.hypot(dx, dz);
                    if (dd > 5.3) continue;
                    if (!inside || dd <= 2.2) { f.set(cx + dx, FLOOR - 1, cz + dz, BLACKSTONE); f.set(cx + dx, FLOOR, cz + dz, dd <= 1.2 ? (t % 6 == 0 ? CHISEL : RNBRICK) : dd <= 2.2 ? PBB : dd > 4.3 ? CPBB : PBB); }
                    if (!inside) for (int y = FLOOR + 1; y <= FLOOR + 9 - (int) (dd * 1.2); y++) f.set(cx + dx, y, cz + dz, AIR);
                    else if (dd <= 2.2) for (int y = FLOOR + 1; y <= FLOOR + 4; y++) f.set(cx + dx, y, cz + dz, AIR);
                }
                if (t % 16 == 0 && !inside) for (int s2 = -1; s2 <= 1; s2 += 2) { int lx2 = cx + (int) Math.round(-sa * 4 * s2), lz2 = cz + (int) Math.round(ca * 4 * s2); f.set(lx2, FLOOR + 1, lz2, PBB); f.set(lx2, FLOOR + 2, lz2, NETHERRACK); f.set(lx2, FLOOR + 3, lz2, FIRE); }
            }
        }
    }

    private static void features(Buf f) {
        // burning trees (cell 13) and flame plumes (cell 41)
        for (int cx = Math.floorDiv(f.bx - 12, 13); cx <= Math.floorDiv(f.bx + 27, 13); cx++) for (int cz = Math.floorDiv(f.bz - 12, 13); cz <= Math.floorDiv(f.bz + 27, 13); cz++) {
            if (ri(cx, cz, 50, 100) >= 46) continue;
            int x = cx * 13 + ri(cx, cz, 51, 13), z = cz * 13 + ri(cx, cz, 52, 13);
            if (out(x, z) > BLEND - 0.35 || baseDist(x, z) < 36 || roof(x, z) == 0) continue;
            int g = ground(x, z);
            if (g <= LAVA) continue;
            tree(f, x, g, z, hash(SEED, cx, cz, 53));
        }
        for (int cx = Math.floorDiv(f.bx - 12, 41); cx <= Math.floorDiv(f.bx + 27, 41); cx++) for (int cz = Math.floorDiv(f.bz - 12, 41); cz <= Math.floorDiv(f.bz + 27, 41); cz++) {
            if (ri(cx, cz, 60, 100) >= 55) continue;
            int x = cx * 41 + ri(cx, cz, 61, 41), z = cz * 41 + ri(cx, cz, 62, 41);
            if (out(x, z) > BLEND - 0.4 || baseDist(x, z) < 40 || roof(x, z) == 0) continue;
            plume(f, x, Math.max(ground(x, z), LAVA), z, hash(SEED, cx, cz, 63));
        }
        // the pillars (cell 96, one each: seven kinds)
        for (int cx = Math.floorDiv(f.bx - 30, 62); cx <= Math.floorDiv(f.bx + 45, 62); cx++) for (int cz = Math.floorDiv(f.bz - 30, 62); cz <= Math.floorDiv(f.bz + 45, 62); cz++) {
            int x = cx * 62 + 14 + ri(cx, cz, 70, 34), z = cz * 62 + 14 + ri(cx, cz, 71, 34);
            if (out(x, z) > 0.84 || baseDist(x, z) < 52) continue;
            if (!f.touches(x - 26, z - 26, x + 26, z + 26)) continue;
            int gm = ground(x, z);                       // the lowest ground under its foot: a foot sunk in a slope, never one hanging over a hollow
            for (int[] o : new int[][]{{9, 0}, {-9, 0}, {0, 9}, {0, -9}, {6, 6}, {-6, 6}, {6, -6}, {-6, -6}}) gm = Math.min(gm, ground(x + o[0], z + o[1]));
            if (skyCut(x, z)) continue;
            int g = Math.max(gm, LAVA - 2), c = roof(x, z), kind = Math.floorMod(cx * 3 + cz * 5 + ri(cx, cz, 72, 2), 7);
            long h = hash(SEED, cx, cz, 73);
            switch (kind) {
                case 0 -> helix(f, x, g, z, c, h);
                case 1 -> rings(f, x, g, z, c, h);
                case 2 -> obelisk(f, x, g, z, h);
                case 3 -> colossus(f, x, g, z, c, h);
                case 4 -> stairTower(f, x, g, z, h ^ 0x5bd1e995L);      // a second kind of slot for towers: there are many of them
                case 5 -> crystals(f, x, g, z, h);
                default -> stairTower(f, x, g, z, h);
            }
        }
        // the avenue: obelisk pairs along the causeway north of the statue
        for (int z = RZ - R + 44; z <= STATUE_Z - 104; z += 32) for (int s = -1; s <= 1; s += 2) {
            int x = PX + s * 17;
            if (!f.touches(x - 3, z - 3, x + 3, z + 3)) continue;
            int hgt = 15 + ri(z, s, 80, 6);
            for (int y = 1; y <= hgt; y++) { int w = y < 3 ? 2 : y < hgt - 3 ? 1 : 0; f.box(x - w, FLOOR + y, z - w, x + w, FLOOR + y, z + w, y % 6 == 0 ? CHISEL : y < 3 ? PBB : PBASALT); }
            f.set(x, FLOOR + hgt + 1, z, NETHERRACK); f.set(x, FLOOR + hgt + 2, z, FIRE);
            f.set(x - s * 2, FLOOR + hgt - 4, z, CHAIN); f.set(x - s * 2, FLOOR + hgt - 5, z, LANTERN_HANG); f.set(x - s * 2, FLOOR + hgt - 3, z, PBASALT);
        }
    }

    /** A dead tree that never stops burning: a charred trunk, bare branches, and coals alight where the leaves were. */
    private static void tree(Buf f, int x, int g, int z, long h) {
        int hgt = 6 + (int) Math.floorMod(h, 9), kind = (int) Math.floorMod(h >> 8, 3);
        BlockData trunk = kind == 0 ? STEM : kind == 1 ? PBASALT : b("stripped_crimson_stem[axis=y]");
        int tx = x, tz = z;
        int[] txs = new int[hgt + 2], tzs = new int[hgt + 2];
        for (int y = 1; y <= hgt; y++) {
            if (y > 3 && Math.floorMod(h >> (y * 3), 5) == 0) { int dir = (int) Math.floorMod(h >> (y * 2), 4); f.set(tx, g + y, tz, trunk); tx += dir == 0 ? 1 : dir == 1 ? -1 : 0; tz += dir == 2 ? 1 : dir == 3 ? -1 : 0; }
            f.set(tx, g + y, tz, trunk);
            txs[y] = tx; tzs[y] = tz;
        }
        f.set(x + 1, g + 1, z, kind == 1 ? BLACKSTONE : HYPHAE); f.set(x, g + 1, z - 1, kind == 1 ? BLACKSTONE : HYPHAE);
        int branches = 2 + (int) Math.floorMod(h >> 20, 3);
        for (int i = 0; i <= branches; i++) {
            int by = g + hgt - (i == 0 ? 0 : 1 + (int) Math.floorMod(h >> (24 + i * 3), Math.max(1, hgt - 4)));
            int dir = (int) Math.floorMod((h >> (30 + i * 2)) + i, 4), len = i == 0 ? 0 : 2 + (int) Math.floorMod(h >> (36 + i), 3);
            int ax = txs[Math.max(1, Math.min(hgt, by - g))], az = tzs[Math.max(1, Math.min(hgt, by - g))], ay = by;       // a branch leaves the trunk where the trunk IS at that height
            for (int s = 0; s < len; s++) {
                ax += dir == 0 ? 1 : dir == 1 ? -1 : 0; az += dir == 2 ? 1 : dir == 3 ? -1 : 0;
                f.soft(ax, ay, az, b((kind == 1 ? "polished_basalt" : "crimson_stem") + "[axis=" + (dir < 2 ? "x" : "z") + "]"));
                if (s % 2 == 1) { ay++; f.soft(ax, ay, az, trunk); }
            }
            // the crown: coals
            int cr = i == 0 ? 2 : 1;
            for (int dx = -cr; dx <= cr; dx++) for (int dz = -cr; dz <= cr; dz++) for (int dy = 0; dy <= 1; dy++) {
                if (Math.abs(dx) + Math.abs(dz) + dy > cr + 1) continue;
                int r = (int) Math.floorMod(hash(h, ax + dx, az + dz, dy + i), 10);
                int px = ax + dx, py = ay + 1 + dy, pz = az + dz;
                if (r < 5) { f.soft(px, py, pz, NETHERRACK); if (r < 4) f.soft(px, py + 1, pz, FIRE); }
                else if (r < 8) f.soft(px, py, pz, WART);
                else if (r == 8) f.soft(px, py, pz, SHROOM);
                if (dy == 0 && r == 6) { int vl = 1 + (int) Math.floorMod(h >> (dx + 7), 4); for (int v = 1; v <= vl; v++) f.soft(px, py - v, pz, b(v == vl ? "weeping_vines" : "weeping_vines_plant")); }
            }
        }
    }

    /** White-hot tendrils rising out of a vent. */
    private static void plume(Buf f, int x, int g, int z, long h) {
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            int d2 = dx * dx + dz * dz;
            if (d2 > 10) continue;
            f.set(x + dx, g, z + dz, d2 <= 2 ? LAVA_B : MAGMA);
            f.set(x + dx, g - 1, z + dz, MAGMA);
            if (d2 > 5 && Math.floorMod(h >> (dx + dz + 8), 3) == 0) f.set(x + dx, g + 1, z + dz, BLACKSTONE);
            else f.set(x + dx, g + 1, z + dz, AIR);
        }
        int n = 3 + (int) Math.floorMod(h, 3);
        for (int i = 0; i < n; i++) {
            double a = i * 2.3 + (h & 7), px = x + Math.cos(a) * 1.6, pz = z + Math.sin(a) * 1.6;
            int len = 9 + (int) Math.floorMod(h >> (i * 5), 13);
            int lbx = (int) Math.round(px), lbz = (int) Math.round(pz);
            for (int y = 1; y <= len; y++) {
                double sway = Math.sin(y * 0.45 + i * 1.7) * (y * 0.16);
                int bx = (int) Math.round(px + Math.cos(a + 1.3) * sway), bz = (int) Math.round(pz + Math.sin(a + 1.3) * sway);
                if (Math.abs(bx - lbx) > 1) bx = lbx + Integer.signum(bx - lbx);        // a tendril never jumps a block: it stays one piece
                if (Math.abs(bz - lbz) > 1) bz = lbz + Integer.signum(bz - lbz);
                lbx = bx; lbz = bz;
                f.set(bx, g + y, bz, y > len - 2 ? b("pearlescent_froglight[axis=y]") : y > len * 0.55 ? b("ochre_froglight[axis=y]") : y > 2 ? SHROOM : MAGMA);
            }
        }
    }

    // --- pillar 0: two strands of basalt wound round each other, magma in their seams, rungs between
    private static void helix(Buf f, int x, int g, int z, int c, long h) {
        int top = c - 1;
        for (int y = g - 2; y <= top; y++) {
            double a = y * 0.11 + (h & 15), r = 5.5 + 1.5 * Math.sin(y * 0.05);
            for (int s = 0; s < 2; s++) {
                double sx = x + Math.cos(a + s * Math.PI) * r, sz = z + Math.sin(a + s * Math.PI) * r;
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    if (dx * dx + dz * dz > 5) continue;
                    int px = (int) Math.round(sx) + dx, pz = (int) Math.round(sz) + dz;
                    f.set(px, y, pz, dx * dx + dz * dz == 0 && y % 3 == 0 ? MAGMA : (y + px + pz) % 7 == 0 ? SMOOTH_BASALT : s == 0 ? BASALT : PBASALT);
                }
            }
            if (y % 9 == 0) for (double t = -1; t <= 1; t += 0.08) f.set((int) Math.round(x + Math.cos(a) * r * t), y, (int) Math.round(z + Math.sin(a) * r * t), Math.abs(t) < 0.1 ? SHROOM : b("iron_chain[axis=" + (Math.abs(Math.cos(a)) > 0.7 ? "x" : "z") + "]"));
        }
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) if (dx * dx + dz * dz <= 81 && dx * dx + dz * dz > 49) f.set(x + dx, g + (ri(dx, dz, 81, 2)), z + dz, BLACKSTONE);
    }

    // --- pillar 1: hollow rings stacked on four posts, lava pouring down through all of them into a pool
    private static void rings(Buf f, int x, int g, int z, int c, long h) {
        int top = Math.min(c - 2, g + 70 + (int) Math.floorMod(h, 30));
        for (int y = g + 1; y <= top; y++) {
            int k = (y - g) % 10;
            double r = k < 3 ? 7.5 : -1;
            if (k < 3) for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                double d = Math.hypot(dx, dz);
                if (d <= r && d > r - (k == 1 ? 2.6 : 1.8)) f.set(x + dx, y, z + dz, k == 1 ? (((dx + dz) & 3) == 0 ? GILDED : PBB) : NBRICK);
            }
            f.set(x + 6, y, z, PBASALT); f.set(x - 6, y, z, PBASALT); f.set(x, y, z + 6, PBASALT); f.set(x, y, z - 6, PBASALT);
            f.set(x, y, z, b("lava[level=8]"));
        }
        f.set(x, top + 1, z, LAVA_B);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) f.set(x + dx, top + 2, z + dz, dx == 0 && dz == 0 ? MAGMA : NBRICK);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) f.set(x + dx, top + 1, z + dz, NBRICK);
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > 7.5) continue;
            f.set(x + dx, g, z + dz, d > 5.5 ? PBB : LAVA_B); f.set(x + dx, g - 1, z + dz, MAGMA);
            if (d > 5.5) for (int y = g - 2; y > g - 8; y--) f.set(x + dx, y, z + dz, BLACKSTONE);
        }
    }

    // --- pillar 2: a bone obelisk under a great skull whose eyes burn blue
    private static void obelisk(Buf f, int x, int g, int z, long h) {
        int hgt = 38 + (int) Math.floorMod(h, 22);
        for (int y = g - 3; y <= g + hgt; y++) {
            int w = y < g + 4 ? 4 : y < g + hgt * 0.5 ? 3 : y < g + hgt * 0.85 ? 2 : 1;
            for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) {
                boolean rim = Math.abs(dx) == w || Math.abs(dz) == w;
                f.set(x + dx, y, z + dz, y < g + 4 ? PBB : rim && (y + dx + dz) % 9 == 0 ? b("bone_block[axis=x]") : rim ? BONE : y % 7 == 0 ? CRYING : OBSIDIAN);
            }
        }
        int sy = g + hgt + 1;                                 // the skull: 9 wide, 9 tall, 9 deep, facing the road
        int face = x > PX ? -1 : 1;
        for (int dx = -4; dx <= 4; dx++) for (int dy = 0; dy <= 8; dy++) for (int dz = -4; dz <= 4; dz++) {
            double e = (dx * dx) / 20.0 + ((dy - 4.5) * (dy - 4.5)) / 22.0 + (dz * dz) / 20.0;
            if (e > 1.05 || dy < 2 && Math.abs(dz) > 2) continue;
            int fx = dx * -face;                              // +4 = the face
            boolean eye = fx >= 3 && dy >= 4 && dy <= 5 && Math.abs(dz) >= 1 && Math.abs(dz) <= 2;
            boolean nose = fx >= 3 && dy == 3 && dz == 0, teeth = fx >= 3 && dy <= 1 && (dz & 1) == 0;
            if (eye) f.set(x + dx, sy + dy, z + dz, fx == 3 ? b("soul_campfire[lit=true]") : AIR);
            else if (nose || teeth) f.set(x + dx, sy + dy, z + dz, AIR);
            else f.set(x + dx, sy + dy, z + dz, (dx + dy + dz) % 6 == 0 ? QUARTZ : BONE);
        }
    }

    // --- pillar 3: a colossal fluted column, snapped: its upper drums hang in the air, chained to the stump
    private static void colossus(Buf f, int x, int g, int z, int c, long h) {
        // one unbroken column, foot to capital (it used to be snapped, its drums floating on chains: the owner wanted it whole)
        int top = c < 190 ? c + 1 : g + 58 + (int) Math.floorMod(h, 14);          // to the ceiling (under the open sky: a tall column)
        for (int y = g - 3; y <= top; y++) {
            boolean base = y < g + 3, cap = y > top - 4, band = !base && !cap && (y - g) % 9 == 0;
            double r = base ? 8 : cap ? 6 + (y - (top - 4)) * 0.7 : band ? 6.6 : 6;
            for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
                double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
                double rr = r - (base || cap || band ? 0 : 0.9 * (0.5 + 0.5 * Math.cos(a * 10)));       // the flutes
                if (d > rr) continue;
                f.set(x + dx, y, z + dz, base ? (y == g + 2 ? CHISEL : PBB) : cap ? (y == top ? CHISEL : d > rr - 1.2 ? PBB : BLACKSTONE) : band ? (d > rr - 1.2 ? (Math.floorMod((int) Math.round(Math.toDegrees(a) / 18), 2) == 0 ? GILDED : CHISEL) : BLACKSTONE)
                        : d > rr - 1.2 ? ((y + dx) % 13 == 0 ? CPBB : PBLACK) : d < 1.5 && y % 4 == 0 ? MAGMA : BLACKSTONE);
            }
        }
        f.set(x, top + 1, z, NETHERRACK); f.set(x, top + 2, z, FIRE);
        for (int i = 0; i < 7; i++) {                           // the rubble it shed
            int rx = x + (int) Math.floorMod(h >> (i * 4), 23) - 11, rz = z + (int) Math.floorMod(h >> (i * 4 + 9), 23) - 11;
            f.soft(rx, ground(rx, rz) + 1, rz, i % 2 == 0 ? PBLACK : CPBB);
        }
    }

    // --- pillar 4: a fang hanging from the roof on four chains, a caged fire at its tip
    private static void hanging(Buf f, int x, int g, int z, int c, long h) {
        int tip = g + 16 + (int) Math.floorMod(h, 14), len = c - tip;
        for (int y = tip; y <= c + 2; y++) {
            double r = 1.2 + 6.5 * Math.pow((y - tip) / (double) len, 0.8);
            for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
                double d = Math.hypot(dx, dz) + 0.6 * Math.sin(Math.atan2(dz, dx) * 5 + y * 0.2);
                if (d <= r) f.set(x + dx, y, z + dz, d > r - 1.1 ? ((y * 3 + dx + dz) % 8 == 0 ? MAGMA : BASALT) : SMOOTH_BASALT);
            }
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -5; dy <= -1; dy++) {
            boolean corner = dx != 0 && dz != 0, mid = dx == 0 && dz == 0;
            f.set(x + dx, tip + dy, z + dz, dy == -5 || dy == -1 ? (mid ? (dy == -5 ? NETHERRACK : PBASALT) : PBB) : mid ? (dy == -4 ? FIRE : AIR) : corner ? post("nether_brick") : b(dx == 0 ? "iron_bars[east=true,west=true]" : "iron_bars[north=true,south=true]"));
        }
        for (int s = 0; s < 4; s++) {
            int cx = x + (s == 0 ? 11 : s == 1 ? -11 : 0), cz = z + (s == 2 ? 11 : s == 3 ? -11 : 0);
            for (int y = tip + len / 2; y < roof(cx, cz); y++) f.soft(cx, y, cz, CHAIN);
            for (int t = 1; t < 11; t++) f.soft(x + (cx - x) * t / 11, tip + len / 2, z + (cz - z) * t / 11, b("iron_chain[axis=" + (s < 2 ? "x" : "z") + "]"));
        }
    }

    // --- pillar 5: a burst of crystal spires, each leaning its own way
    private static void crystals(Buf f, int x, int g, int z, long h) {
        for (int i = 0; i < 6; i++) {
            double a = i * 1.05 + (h & 7), lean = i == 0 ? 0 : 0.22 + 0.05 * Math.floorMod(h >> (i * 3), 5);
            int len = i == 0 ? 46 + (int) Math.floorMod(h, 20) : 18 + (int) Math.floorMod(h >> (i * 6), 22);
            double w0 = i == 0 ? 4.2 : 2.6;
            for (int s = -3; s <= len; s++) {
                double px = x + Math.cos(a) * (lean * s + (i == 0 ? 0 : 4)), pz = z + Math.sin(a) * (lean * s + (i == 0 ? 0 : 4)), w = w0 * (1 - s / (double) (len + 1));
                int wi = (int) Math.ceil(w);
                for (int dx = -wi; dx <= wi; dx++) for (int dz = -wi; dz <= wi; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > w * 1.35) continue;
                    boolean skin = Math.abs(dx) + Math.abs(dz) > w * 1.35 - 1.3;
                    f.set((int) Math.round(px) + dx, g + s, (int) Math.round(pz) + dz, s > len - 3 ? b("red_stained_glass") : skin ? ((s + dx * 2 + dz) % 5 == 0 ? CRYING : (s + dx + dz * 3) % 7 == 0 ? b("respawn_anchor[charges=4]") : OBSIDIAN) : (s % 6 == 0 ? SHROOM : OBSIDIAN));
                }
            }
        }
        for (int i = 0; i < 14; i++) { int bx = x + (int) Math.floorMod(h >> (i * 3), 19) - 9, bz = z + (int) Math.floorMod(h >> (i * 3 + 7), 19) - 9; f.soft(bx, ground(bx, bz) + 1, bz, b(i % 3 == 0 ? "crimson_fungus" : "crimson_roots")); }
    }

    // --- pillar 6: a round tower with a stair wound round its outside, a fire basin on top
    private static void stairTower(Buf f, int x, int g, int z, long h) {
        int hgt = 44 + (int) Math.floorMod(h, 24);
        for (int y = g - 3; y <= g + hgt; y++) for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
            if (d <= 5.4) f.set(x + dx, y, z + dz, d > 4.3 ? ((y % 8 == 0) ? CNB : (y + dx * 3 + dz) % 11 == 0 ? CRNB : NBRICK) : (y % 8 == 4 && d < 1 ? SHROOM : RNBRICK));
            else if (d <= 8.2 && y > g) {
                double want = ((y - g) * 0.19) % (2 * Math.PI), diff = Math.abs(Math.atan2(Math.sin(a - want), Math.cos(a - want)));
                if (diff < 0.2) f.set(x + dx, y, z + dz, d > 7.2 ? PBB : slab("nether_brick", false));
                else if (diff < 0.36 && d > 7.2) f.soft(x + dx, y + 1, z + dz, post("nether_brick"));
            }
        }
        int ty = g + hgt + 1;
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            double d = Math.hypot(dx, dz);
            if (d > 8.3) continue;
            f.set(x + dx, ty, z + dz, d > 7 ? PBB : (dx + dz) % 2 == 0 ? NBRICK : RNBRICK);
            if (d > 7.2 && (dx + dz) % 2 == 0) f.set(x + dx, ty + 1, z + dz, post("nether_brick"));
            if (d < 2.4) { f.set(x + dx, ty + 1, z + dz, d < 1.2 ? NETHERRACK : PBB); if (d < 1.2) f.set(x + dx, ty + 2, z + dz, FIRE); }
        }
    }

    // ------------------------------------------------------------------ the road

    /** True on the paved road (statue to castle gate, the causeway north, and the branch east to the Descent). */
    static boolean onRoad(int x, int z) {
        return Math.abs(x - PX) <= 7 && z <= CASTLE_Z0 + 4 && z >= RZ - R + 26 && Math.hypot(x - STATUE_X, z - STATUE_Z) > 78
                || linked() && (Math.abs(z - HARBOR_Z) <= 4 && x < HARBOR_X - 30 && x >= HEAD_X - 4 || Math.abs(x - HEAD_X) <= 4 && z > HARBOR_Z + 4 && z <= HEAD_Z + 4 || Math.abs(z - HEAD_Z) <= 4 && x <= HEAD_X + 4 && x >= JOIN_X - 2);
    }

    private static void road(Buf f) {
        for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) {
            boolean mainOn = Math.abs(x - PX) <= 7 && z <= CASTLE_Z0 + 4 && z >= RZ - R + 26 && Math.hypot(x - STATUE_X, z - STATUE_Z) > 78;
            boolean lk = linked();
            boolean eastOn = lk && Math.abs(z - HARBOR_Z) <= 4 && x < HARBOR_X - 30 && x >= HEAD_X - 4, southOn = lk && Math.abs(x - HEAD_X) <= 4 && z >= HARBOR_Z - 4 && z <= HEAD_Z + 4, lastOn = lk && Math.abs(z - HEAD_Z) <= 4 && x <= HEAD_X + 4 && x >= JOIN_X - 2;      // "east" = the prison road: on west past the harbor, then south to the gatehouse
            boolean westOn = Math.abs(z - HARBOR_Z) <= 4 && x <= PX && x > HARBOR_X + 30;
            if (!mainOn && !eastOn && !southOn && !westOn && !lastOn) continue;
            // where roads meet, a spot belongs to the road whose middle line is nearest: the patterns turn into each other, no kerb across a junction
            int u = 0, v = 0, best = 99; boolean main = false;
            if (mainOn) { best = Math.abs(x - PX); u = x - PX; v = z; main = true; }
            if (eastOn && Math.abs(z - HARBOR_Z) < best) { best = Math.abs(z - HARBOR_Z); u = z - HARBOR_Z; v = x; main = false; }
            if (westOn && Math.abs(z - HARBOR_Z) < best) { best = Math.abs(z - HARBOR_Z); u = z - HARBOR_Z; v = x; main = false; }
            if (southOn && Math.abs(x - HEAD_X) < best) { best = Math.abs(x - HEAD_X); u = x - HEAD_X; v = z; main = false; }
            if (lastOn && Math.abs(z - HEAD_Z) < best) { best = Math.abs(z - HEAD_Z); u = z - HEAD_Z; v = x; main = false; }
            int au = best;
            BlockData bd;
            boolean near = main && z > STATUE_Z + 78;                      // the grand stretch between the statue and the gate
            if (au == 0) bd = v % 8 == 0 ? CHISEL : PBB;
            else if (au == 1) bd = Math.floorMod(v, 8) == 4 ? GILDED : PBB;
            else if (au <= 3) bd = ((u + v) & 1) == 0 ? NBRICK : RNBRICK;
            else if (au == 4) bd = Math.floorMod(v, 4) == 0 ? CPBB : PBLACK;
            else if (au == 5 && near) { bd = GRATE; f.set(x, FLOOR - 1, z, LAVA_B); f.set(x, FLOOR - 2, z, MAGMA); }   // lava running under grates
            else if (au <= 6) bd = Math.floorMod(v, 5) == 0 ? CPBB : PBB;
            else bd = Math.floorMod(v, 3) == 0 ? BLACKSTONE : PBLACK;
            f.set(x, FLOOR, z, bd);
            if (au == 7) {                                                // the kerb and what stands on it
                int k = Math.floorMod(v, 12);
                if (k == 0) { f.set(x, FLOOR + 1, z, PBB); f.set(x, FLOOR + 2, z, post("polished_blackstone")); f.set(x, FLOOR + 3, z, near ? SOUL_SOIL : NETHERRACK); f.set(x, FLOOR + 4, z, near ? SOUL_FIRE : FIRE); }
                else if (k == 6 && near) { f.set(x, FLOOR + 1, z, CHISEL); f.set(x, FLOOR + 2, z, b("black_candle[candles=3,lit=true]")); }
                else f.set(x, FLOOR + 1, z, slab("polished_blackstone_brick", false));
            }
        }
        if (!f.touches(PX - 16, STATUE_Z + 70, PX + 16, CASTLE_Z0 + 6)) return;
        // ribbed arches over the grand stretch, a hanging fire under each keystone
        for (int z = STATUE_Z + 90; z <= CASTLE_Z0 - 6; z += 24) {
            for (int dx = -9; dx <= 9; dx++) {
                int ax = Math.abs(dx), top = FLOOR + 13 - (ax * ax) / 8;
                if (ax >= 8) { for (int y = FLOOR + 1; y <= FLOOR + 16; y++) f.box(PX + dx, y, z - 1, PX + dx, y, z + 1, y % 4 == 0 ? CHISEL : y == FLOOR + 16 ? PBB : NBRICK); }
                else {
                    // every course of the arch reaches up to the one inside it: no block hangs by a corner
                    int inner = ax == 0 ? top : FLOOR + 13 - ((ax - 1) * (ax - 1)) / 8;
                    for (int y = top + 1; y <= Math.max(top + 2, inner + 1); y++) f.set(PX + dx, y, z, y == top + 1 && ax % 3 == 0 ? RNBRICK : y >= top + 2 && ax < 2 ? CNB : NBRICK);
                    if (ax % 4 == 2) f.set(PX + dx, top, z, stairTop("nether_brick", dx > 0 ? "west" : "east"));
                }
            }
            f.set(PX, FLOOR + 13, z, CHAIN); f.set(PX, FLOOR + 12, z, CHAIN); f.set(PX, FLOOR + 11, z, LANTERN_HANG);
            for (int s2 = -1; s2 <= 1; s2 += 2) { f.set(PX + s2 * 9, FLOOR + 17, z, PBLACK); f.set(PX + s2 * 9, FLOOR + 18, z, PBLACK); f.set(PX + s2 * 10, FLOOR + 18, z, BLACKSTONE); f.set(PX + s2 * 10, FLOOR + 19, z, BLACKSTONE); f.set(PX + s2 * 10, FLOOR + 20, z, BONE); f.set(PX + s2 * 10, FLOOR + 21, z, BONE); }      // horns, joined to their piers
            for (int s = -1; s <= 1; s += 2) { f.set(PX + s * 9, FLOOR + 8, z + 2, b("red_wall_banner[facing=south]")); f.set(PX + s * 9, FLOOR + 8, z - 2, b("red_wall_banner[facing=north]")); }
        }
        // shrines set back from the road, and columns that fell long ago
        for (int z = STATUE_Z + 102; z <= CASTLE_Z0 - 16; z += 24) {
            int s = (z / 24 & 1) == 0 ? 1 : -1, sx = PX + s * 15;
            f.box(sx - 2, FLOOR, z - 2, sx + 2, FLOOR, z + 2, PBB);
            for (int dx = -2; dx <= 2; dx += 4) for (int dz = -2; dz <= 2; dz += 4) { for (int y = 1; y <= 4; y++) f.set(sx + dx, FLOOR + y, z + dz, y == 4 ? CHISEL : PBASALT); }
            f.box(sx - 2, FLOOR + 5, z - 2, sx + 2, FLOOR + 5, z + 2, slab("nether_brick", false)); f.set(sx, FLOOR + 6, z, RNBRICK); f.set(sx, FLOOR + 5, z, NBRICK);
            f.set(sx, FLOOR + 1, z, CRYING); f.set(sx, FLOOR + 2, z, b("wither_skeleton_skull[rotation=" + (s > 0 ? 12 : 4) + "]"));
            f.set(sx, FLOOR + 1, z - 1, b("red_candle[candles=4,lit=true]")); f.set(sx, FLOOR + 1, z + 1, b("black_candle[candles=2,lit=true]"));
            int fx = PX - s * 14;
            for (int i = 0; i < 9; i++) { if (i == 5) continue; for (int d = 0; d < 2; d++) f.set(fx + d, FLOOR + 1, z - 4 + i + (i > 5 ? 1 : 0), b("polished_basalt[axis=z]")); }
            f.set(fx, FLOOR + 2, z - 4, b("polished_basalt[axis=z]")); f.set(fx - 1, FLOOR + 1, z + 2, CPBB);
        }
    }

    /** PILLARS TO THE CEILING down both sides of the prison road (west past the harbor, then south to the gatehouse), every 16. */
    private static void roadPillars(Buf f) {
        if (!linked()) return;
        for (int x = HEAD_X + 8; x <= PX - 24; x += 16) for (int s = -1; s <= 1; s += 2) {
            if (Math.hypot(x - HARBOR_X, 0) < 46) continue;                 // not through the harbor's quay
            greatPillar(f, x, HARBOR_Z + s * 8, x);
        }
        for (int z = HARBOR_Z + 20; z <= HEAD_Z - 16; z += 16) for (int s = -1; s <= 1; s += 2) greatPillar(f, HEAD_X + s * 8, z, z);
    }
    /** One of them: a stepped foot, a banded shaft, a light on each face, a flared head that meets the ceiling. */
    static void greatPillar(Buf f, int x, int z, int n) {
        if (!f.touches(x - 3, z - 3, x + 3, z + 3)) return;
        int g = ground(x, z), c = roof(x, z);
        if (c - g < 10 || skyCut(x, z)) return;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int m = Math.abs(dx) + Math.abs(dz), cheb = Math.max(Math.abs(dx), Math.abs(dz));
            for (int y = g - 2; y <= c + 2; y++) {
                int up = y - g, down = c - y;
                boolean on = m <= 1                                               // the shaft: a plus
                        || up <= 1 && cheb <= 2 || up <= 3 && cheb <= 1 && m <= 2 || up <= 5 && cheb <= 1      // the foot steps in
                        || down <= 1 && cheb <= 2 || down <= 4 && cheb <= 1;                                  // the head flares out
                if (!on) continue;
                BlockData bd = m == 0 ? (up % 16 == 8 ? SHROOM : PBASALT)
                        : up <= 1 || down <= 1 ? PBB : up % 8 == 6 ? CHISEL : up % 8 == 7 ? GILDED : (up + n) % 11 == 0 ? CPBB : m == 1 ? PBASALT : PBLACK;
                f.set(x + dx, y, z + dz, bd);
            }
        }
        for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) { f.set(x + o[0], g + 6, z + o[1], CHISEL); f.soft(x + o[0], g + 5, z + o[1], SOUL_LANTERN_HANG()); }
    }
    private static BlockData SOUL_LANTERN_HANG() { return b("soul_lantern[hanging=true,waterlogged=false]"); }

    /** The Descent: a gatehouse east of the castle over the stair that goes down to the prison. */
    private static void descentRoad(Buf f) {
        if (!f.touches(HEAD_X - 12, HEAD_Z - 12, HEAD_X + 12, HEAD_Z + 12)) return;
        int x0 = HEAD_X - 8, x1 = HEAD_X + 8, z0 = HEAD_Z - 8, z1 = HEAD_Z + 8;
        f.box(x0, FLOOR, z0, x1, FLOOR, z1, PBB);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean wall = x == x0 || x == x1 || z == z0 || z == z1, corner = (x - x0 < 2 || x1 - x < 2) && (z - z0 < 2 || z1 - z < 2);
            boolean door = z == z0 && Math.abs(x - HEAD_X) <= 2;
            for (int y = FLOOR + 1; y <= FLOOR + 12; y++) {
                if (corner) f.set(x, y, z, y % 4 == 0 ? CHISEL : PBASALT);
                else if (wall && !(door && y <= FLOOR + 6)) f.set(x, y, z, y == FLOOR + 5 && (x + z) % 3 == 0 ? b("red_stained_glass") : (y + x + z) % 9 == 0 ? CRNB : NBRICK);
            }
            if (!wall) for (int y = FLOOR + 1; y <= FLOOR + 11; y++) f.set(x, y, z, AIR);
            int roofY = FLOOR + 13 + Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
            f.set(x, roofY, z, RNBRICK); if (corner) for (int y = FLOOR + 13; y <= FLOOR + 17; y++) f.set(x, y, z, y == FLOOR + 17 ? SHROOM : PBASALT);
        }
        f.set(HEAD_X - 3, FLOOR + 7, z0 - 1, b("black_wall_banner[facing=north]")); f.set(HEAD_X + 3, FLOOR + 7, z0 - 1, b("black_wall_banner[facing=north]"));
        f.set(HEAD_X, FLOOR + 8, z0 - 1, b("wither_skeleton_wall_skull[facing=north]"));
        f.set(HEAD_X - 6, FLOOR + 1, HEAD_Z + 6, CHISEL); f.set(HEAD_X - 6, FLOOR + 2, HEAD_Z + 6, SOUL_LANTERN);
        f.set(HEAD_X + 6, FLOOR + 1, HEAD_Z + 6, CHISEL); f.set(HEAD_X + 6, FLOOR + 2, HEAD_Z + 6, SOUL_LANTERN);
    }

    // ------------------------------------------------------------------ the Ghast Navy's harbor

    /** Where the navy's happy ghasts are moored: six boom tips round the tower. */
    static int[] mooring(int i) {
        double a = i * Math.PI / 3 + Math.PI / 6;
        return new int[]{HARBOR_X + (int) Math.round(Math.cos(a) * 27), HARBOR_DECK + 5, HARBOR_Z + (int) Math.round(Math.sin(a) * 27)};
    }

    /** A round quay, a mooring tower with a ladder up its heart, a ring deck thirty blocks up with six booms to board from. */
    private static void harbor(Buf f) {
        if (!f.touches(HARBOR_X - 38, HARBOR_Z - 38, HARBOR_X + 38, HARBOR_Z + 38)) return;
        for (int x = Math.max(HARBOR_X - 36, f.bx); x <= Math.min(HARBOR_X + 36, f.bx + 15); x++) for (int z = Math.max(HARBOR_Z - 36, f.bz); z <= Math.min(HARBOR_Z + 36, f.bz + 15); z++) {
            int dx = x - HARBOR_X, dz = z - HARBOR_Z;
            double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
            if (d > 36) continue;
            // the quay
            boolean gateway = Math.abs(dz) <= 4 && dx > 0;
            f.set(x, FLOOR, z, d > 33 ? PBLACK : d > 30 ? ((int) (a * 20 + 100) % 2 == 0 ? NBRICK : RNBRICK) : d < 8 ? CHISEL : Math.abs(Math.sin(a * 3)) < 0.1 ? GILDED : ((int) (d / 4) & 1) == 0 ? PBB : PBLACK);
            if (d > 33.5 && d <= 35 && !gateway) { f.set(x, FLOOR + 1, z, PBB); if (Math.floorMod((int) (a * 24), 4) == 0) { f.set(x, FLOOR + 2, z, post("polished_blackstone")); f.set(x, FLOOR + 3, z, b("soul_lantern[hanging=false]")); } }
            // the tower: a fluted shaft, a ladder up the inside
            for (int y = FLOOR + 1; y <= HARBOR_DECK + 16; y++) {
                double r = y < FLOOR + 5 ? 6.4 : y > HARBOR_DECK - 4 && y <= HARBOR_DECK ? 4.6 + (y - (HARBOR_DECK - 4)) * 0.6 : y > HARBOR_DECK ? 4.6 - (y - HARBOR_DECK) * 0.28 : 4.6;
                if (d <= r) {
                    boolean door = y <= FLOOR + 3 && dx > 0 && Math.abs(dz) <= 1, door2 = y > HARBOR_DECK && y <= HARBOR_DECK + 3 && dx > 0 && Math.abs(dz) <= 1;
                    boolean hollow = d < 2.6 && y <= HARBOR_DECK + 4;
                    f.set(x, y, z, door || door2 || hollow ? AIR : Math.abs(Math.sin(a * 4)) < 0.2 ? PBASALT : y % 8 == 0 ? CHISEL : (y + dx + dz) % 11 == 0 ? CRYING : PBB);
                }
            }
            // the ring deck and its six booms
            double t = (a - Math.PI / 6) / (Math.PI / 3), fr = Math.abs(t - Math.round(t)) * (Math.PI / 3) * d;     // sideways distance to the nearest boom's line
            boolean ring = d > 4 && d <= 12.4, boom = d > 12 && d <= 29 && fr <= 1.6;
            if (ring || boom) {
                f.set(x, HARBOR_DECK, z, boom && fr <= 0.6 ? RNBRICK : ring && d > 11.2 ? CHISEL : ((x + z) & 1) == 0 ? NBRICK : PBB);
                if (ring && d <= 9) f.set(x, HARBOR_DECK - 1, z, NBRICK);
                if (ring && d > 11.2 && fr > 2.2) f.set(x, HARBOR_DECK + 1, z, post("nether_brick"));
                if (boom && d > 27.6) { for (int y = HARBOR_DECK + 1; y <= HARBOR_DECK + 4; y++) if (fr <= 0.6) f.set(x, y, z, y == HARBOR_DECK + 4 ? b("soul_lantern[hanging=false]") : post("polished_blackstone")); }
                if (boom && fr <= 0.6 && (int) d % 6 == 0) for (int y = HARBOR_DECK - 1; y >= HARBOR_DECK - 3; y--) f.set(x, y, z, CHAIN);
            }
            if (d < 1.2 && false) f.set(x, FLOOR, z, PBB);
        }
        // the ladder, the fire on top, the navy's colours
        for (int y = FLOOR + 1; y <= HARBOR_DECK + 1; y++) { f.set(HARBOR_X - 2, y, HARBOR_Z, b("ladder[facing=east]")); }
        f.set(HARBOR_X - 1, HARBOR_DECK, HARBOR_Z, AIR); f.set(HARBOR_X - 2, HARBOR_DECK, HARBOR_Z, b("ladder[facing=east]")); f.set(HARBOR_X, HARBOR_DECK, HARBOR_Z, PBB); f.set(HARBOR_X + 1, HARBOR_DECK, HARBOR_Z, PBB); f.set(HARBOR_X + 2, HARBOR_DECK, HARBOR_Z, PBB);
        f.set(HARBOR_X, HARBOR_DECK + 17, HARBOR_Z, SOUL_SOIL); f.set(HARBOR_X, HARBOR_DECK + 18, HARBOR_Z, SOUL_FIRE);
        f.set(HARBOR_X + 5, FLOOR + 6, HARBOR_Z - 2, b("light_blue_wall_banner[facing=east]")); f.set(HARBOR_X + 5, FLOOR + 6, HARBOR_Z + 2, b("black_wall_banner[facing=east]"));
    }

    // ------------------------------------------------------------------ the statue's plaza

    private static void plaza(Buf f) {
        if (!f.touches(STATUE_X - 86, STATUE_Z - 86, STATUE_X + 86, STATUE_Z + 86)) return;
        for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) {
            double d = Math.hypot(x - STATUE_X, z - STATUE_Z), a = Math.atan2(z - STATUE_Z, x - STATUE_X);
            if (d > 84) continue;
            boolean bridge = Math.abs(x - STATUE_X) <= 4 || Math.abs(z - STATUE_Z) <= 4;
            int spoke = (int) Math.floor((a + Math.PI) / (Math.PI / 12));
            BlockData bd;
            if (d > 78) bd = (int) d % 2 == 0 ? PBLACK : BLACKSTONE;
            else if (d > 70) bd = ((spoke + (int) d) & 1) == 0 ? NBRICK : RNBRICK;                 // the ring road
            else if (d > 69) bd = CHISEL;
            else if (d > 64 && !bridge) { bd = LAVA_B; f.set(x, FLOOR - 1, z, MAGMA); f.set(x, FLOOR - 2, z, BLACKSTONE); }   // the moat
            else if (d > 64) bd = PBB;
            else if (d > 63) bd = GILDED;
            else bd = Math.abs(Math.sin(a * 12)) < 0.12 ? CRYING : ((int) (d / 5) & 1) == 0 ? PBLACK : PBB;
            if (bd == LAVA_B) { f.set(x, FLOOR, z, AIR); f.set(x, FLOOR - 1, z, LAVA_B); f.set(x, FLOOR - 2, z, MAGMA); }
            else f.set(x, FLOOR, z, bd);
            // the dais under her: three steps
            double e = Math.hypot((x - STATUE_X) / 1.55, z - STATUE_Z);
            for (int s = 1; s <= 3; s++) if (e <= 44 - s * 3) f.set(x, FLOOR + s, z, e > 44 - s * 3 - 1 ? (s == 3 ? CHISEL : PBB) : s == 3 ? PBLACK : BLACKSTONE);
            // twelve braziers on the ring's inner kerb
            if (d > 69 && d < 71.2 && !bridge) {
                double t = (a + Math.PI) / (Math.PI / 6), fr = Math.abs(t - Math.round(t));
                if (fr < 0.035) { f.set(x, FLOOR, z, CHISEL); f.set(x, FLOOR - 1, z, BLACKSTONE); for (int y = 1; y <= 5; y++) f.set(x, FLOOR + y, z, y == 5 ? SOUL_SOIL : y == 4 ? CHISEL : PBASALT); f.set(x, FLOOR + 6, z, SOUL_FIRE); }
            }
        }
    }

    // ------------------------------------------------------------------ pasting a build

    /** Puts a schematic's blocks in; {@code turned} = rotated half way round. Layers under {@code skipBelow} are left out. */
    private static boolean free(Buf f, int x, int y, int z) { BlockData d = f.get(x, y, z); return d != null && d.getMaterial().isAir(); }
    private static void put(Buf f, int x, int y, int z, BlockData d) { if (free(f, x, y, z)) f.set(x, y, z, d); }

    /** The castle after the paste: lights that stuck out under a ceiling become chandeliers, and the great hall (bare in the build) is furnished. */
    private static void castlePolish(Buf f) {
        if (castle == null || !f.touches(CASTLE_X0, CASTLE_Z0, CASTLE_X0 + castle.sx - 1, CASTLE_Z0 + castle.sz - 1)) return;
        for (int x = f.bx; x < f.bx + 16; x++) for (int z = f.bz; z < f.bz + 16; z++) for (int y = CASTLE_Y0 + 2; y < CASTLE_Y0 + castle.sy; y++) {
            BlockData d = f.get(x, y, z);
            if (d == null || d.getMaterial() != Material.SHROOMLIGHT || !free(f, x, y - 1, z) || !f.solid(x, y + 1, z)) continue;
            BlockData up = f.get(x, y + 1, z);
            if (up.getMaterial() == Material.SHROOMLIGHT || !up.getMaterial().isOccluding()) continue;
            if (f.solid(x + 1, y, z) || f.solid(x - 1, y, z) || f.solid(x, y, z + 1) || f.solid(x, y, z - 1)) continue;
            f.set(x, y + 1, z, SHROOM);                                    // the light goes up into the ceiling, a lantern hangs where it was
            if (free(f, x, y - 2, z) && free(f, x, y - 3, z)) { f.set(x, y, z, CHAIN); f.set(x, y - 1, z, LANTERN_HANG); } else f.set(x, y, z, LANTERN_HANG);
        }
        // THE GREAT HALL (schematic x 103..154, z 93..117, floor y 20)
        int x0 = CASTLE_X0 + 103, x1 = CASTLE_X0 + 154, z0 = CASTLE_Z0 + 93, z1 = CASTLE_Z0 + 117, fy = CASTLE_Y0 + 20, zm = (z0 + z1) / 2;
        if (!f.touches(x0, z0, x1, z1)) return;
        for (int x = Math.max(x0, f.bx); x <= Math.min(x1, f.bx + 15); x++) for (int z = Math.max(z0, f.bz); z <= Math.min(z1, f.bz + 15); z++) {
            if (!free(f, x, fy + 1, z) || !f.solid(x, fy, z)) continue;
            int az = Math.abs(z - zm), u = x - x0;
            boolean edge = !free(f, x + 1, fy + 1, z) && f.get(x + 1, fy + 1, z) != null || !free(f, x - 1, fy + 1, z) && f.get(x - 1, fy + 1, z) != null;
            // the floor: a red lane down the middle between gilded lines, dark tiles either side
            f.set(x, fy, z, az <= 1 ? RNBRICK : az == 2 ? (u % 6 == 0 ? GILDED : PBB) : az == 11 ? PBB : ((x + z) & 1) == 0 ? PBLACK : NBRICK);
            if (edge) continue;
            if (az <= 1 && u >= 4 && u <= 44) f.set(x, fy + 1, z, b("red_carpet"));
            // two rows of columns
            if (az == 9 && u % 8 == 4 && u >= 4 && u <= 48) { for (int y = fy + 1; y <= fy + 6; y++) put(f, x, y, z, y == fy + 1 || y == fy + 5 ? CHISEL : PBASALT); put(f, x, fy + 3, z + (z < zm ? 1 : -1), b((u % 16 == 4 ? "red" : "black") + "_wall_banner[facing=" + (z < zm ? "south" : "north") + "]")); continue; }
            // two long tables, benches both sides, candles
            boolean table = (az == 5 || az == 6) && u >= 8 && u <= 40 && u % 17 != 7;
            if (table) { f.set(x, fy + 1, z, slab("crimson", true)); if (az == 5 && u % 4 == 0) f.set(x, fy + 2, z, b((u % 8 == 0 ? "red" : "black") + "_candle[candles=3,lit=true]")); continue; }
            if ((az == 4 || az == 7) && u >= 8 && u <= 40 && u % 17 != 7 && u % 5 != 4) { f.set(x, fy + 1, z, stair("crimson", (z < zm) == (az == 7) ? "north" : "south")); continue; }
            // the high seat at the east end
            if (u >= 46 && az <= 4) {
                if (u == 46) f.set(x, fy + 1, z, slab("polished_blackstone_brick", false));
                else { f.set(x, fy + 1, z, az == 4 ? CHISEL : PBB); if (az == 4 && u == 47) { put(f, x, fy + 2, z, NETHERRACK); put(f, x, fy + 3, z, FIRE); } if (u == 49 && az == 0) { put(f, x, fy + 2, z, stair("red_nether_brick", "east")); } if (u == 50 && az <= 1) for (int y = fy + 2; y <= fy + 4; y++) put(f, x, y, z, az == 0 && y == fy + 4 ? GILDED : PBASALT); }
            }
        }
    }

    static void paste(Buf f, Schematic sc, BlockData[] pal, int ox, int oy, int oz, boolean turned, int skipBelow) {
        if (!f.touches(ox, oz, ox + sc.sx - 1, oz + sc.sz - 1)) return;
        for (int x = Math.max(ox, f.bx); x <= Math.min(ox + sc.sx - 1, f.bx + 15); x++) for (int z = Math.max(oz, f.bz); z <= Math.min(oz + sc.sz - 1, f.bz + 15); z++) {
            int lx = turned ? sc.sx - 1 - (x - ox) : x - ox, lz = turned ? sc.sz - 1 - (z - oz) : z - oz, c = lx * sc.sz + lz;
            for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) {
                int y = sc.ys[i];
                if (y < skipBelow) continue;
                BlockData d = pal[sc.idx[i]];
                if (d.getMaterial().isAir()) continue;
                f.set(x, oy + y, z, d);
            }
        }
    }
}
