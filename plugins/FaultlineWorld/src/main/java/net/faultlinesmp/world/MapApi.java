package net.faultlinesmp.world;

import java.util.HashMap;
import java.util.Map;

/** Map colours for FaultlineItems' Map Board (asked by reflection). Pure functions: safe off the main thread. */
public final class MapApi {
    private MapApi() {}

    private static final Map<String, Integer> C = new HashMap<>();
    private static void c(int rgb, String... names) { for (String n : names) C.put(n, rgb); }
    static {
        c(0x14286E, "GREAT_SEA"); c(0x2850AA, "OCEAN"); c(0x284696, "COLD_OCEAN"); c(0x288CBE, "WARM_OCEAN"); c(0x286EB4, "LUKEWARM_OCEAN"); c(0x7896C8, "FROZEN_OCEAN");
        c(0xE6DCA0, "BEACH"); c(0xEBEBDC, "SNOWY_BEACH"); c(0x8C8C8C, "STONY_SHORE"); c(0x3C6EDC, "RIVER"); c(0xA0BEF0, "FROZEN_RIVER");
        c(0x82B450, "PLAINS"); c(0xAABE46, "SUNFLOWER_PLAINS"); c(0x327828, "FOREST"); c(0x5A9646, "BIRCH_FOREST"); c(0x6EA03C, "FLOWER_FOREST"); c(0x96C86E, "MEADOW");
        c(0x3C6446, "TAIGA"); c(0x32503C, "OLD_GROWTH_SPRUCE"); c(0x6E826E, "WINDSWEPT_HILLS"); c(0xDCDCE6, "JAGGED_PEAKS"); c(0x969696, "STONY_PEAKS"); c(0xF0AAC8, "CHERRY_GROVE");
        c(0x465A32, "SWAMP"); c(0xDCC878, "DESERT"); c(0xB4AA50, "SAVANNA"); c(0xA09646, "SAVANNA_PLATEAU"); c(0xC86432, "BADLANDS"); c(0xD25028, "ERODED_BADLANDS"); c(0xA06E3C, "WOODED_BADLANDS");
        c(0x1E961E, "JUNGLE"); c(0x50AA28, "BAMBOO_JUNGLE"); c(0x46963C, "SPARSE_JUNGLE"); c(0x3C6E46, "MANGROVE_SWAMP");
        c(0xEBF0F5, "SNOWY_PLAINS"); c(0xBED2D2, "SNOWY_TAIGA"); c(0xAAD2F0, "ICE_SPIKES"); c(0xC8DCD2, "GROVE"); c(0xE1E6F0, "SNOWY_SLOPES"); c(0xC8DCFA, "FROZEN_PEAKS");
        c(0x96AA1E, "WASTELAND"); c(0xFADC5A, "DEEP_DESERT"); c(0x0A461E, "DEEP_FOREST"); c(0xAA2814, "INFERNO_FOREST"); c(0x143228, "DARK_FOREST"); c(0xD21E32, "WARTSFIELD");
        c(0x5A505A, "SPIDER"); c(0x785A3C, "FARLANDS"); c(0xFAFAFF, "SKY_ISLES");
    }

    private static Terrain terrain;
    private static long terrainSeed;

    /** The overworld at x, z as 0xRRGGBB (biome colour, shaded by height / depth). Call from ONE thread at a time. */
    public static synchronized int overworld(long seed, int x, int z) {
        if (terrain == null || terrainSeed != seed) { terrain = new Terrain(seed); terrainSeed = seed; }
        Terrain.Col c = terrain.column(x, z);
        String n = c.biome == null ? "" : c.biome.name();
        Integer rgb = C.get(n);
        if (rgb == null) rgb = n.contains("MISSING_TEX") ? ((Math.floorDiv(x, 64) + Math.floorDiv(z, 64)) & 1) == 0 ? 0xC81EC8 : 0x141414
                : n.contains("SMEAR") ? 0x8C6E8C : n.contains("UPSIDE") ? 0x3C2832 : n.contains("DEBUG") ? 0x50A0A0 : n.contains("MISSING") ? 0x5A7846
                : n.contains("FIBER") ? 0x504664 : n.contains("MIRE") ? 0x3C5046 : n.contains("OCEAN") || n.contains("SEA") ? 0x2850AA : 0x785A3C;
        double shade = c.sea ? 0.55 + 0.45 * Math.max(0, Math.min(1, (c.surface + 60) / 260.0)) : 0.72 + 0.28 * Math.max(0, Math.min(1, (c.surface - 200) / 110.0));
        int r = (int) Math.min(255, (rgb >> 16 & 255) * shade), g = (int) Math.min(255, (rgb >> 8 & 255) * shade), b = (int) Math.min(255, (rgb & 255) * shade);
        return r << 16 | g << 8 | b;
    }

    /** The Infernal (and its prison) in the Nether at x, z as 0xRRGGBB, or -1 where the plain Nether is. */
    public static int nether(int x, int z) {
        if (!Infernal.ready) return -1;
        int lx = x - Infernal.CX, lz = z - Infernal.CZ;
        try {
            if (InfernalPrison.footprint(lx, lz)) return InfernalPrison.cave(lx - InfernalPrison.PXS, lz, 0) ? 0xE66414 : 0x28232D;
            if (Infernal.out(lx, lz) >= Infernal.BLEND || Infernal.roof(lx, lz) == 0) return -1;
            if (Infernal.castleBox(lx, Infernal.FLOOR + 4, lz)) return 0x50141E;
            if (Math.hypot(lx - Infernal.PX, lz - Infernal.STATUE_Z) < 40) return 0xDCB43C;
            return Infernal.ground(lx, lz) <= Infernal.LAVA ? 0xF07814 : ((lx ^ lz) & 7) == 0 ? 0x8C1E1E : 0x781414;
        } catch (RuntimeException e) { return -1; }
    }
}
