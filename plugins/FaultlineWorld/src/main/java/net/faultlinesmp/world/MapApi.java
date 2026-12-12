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

    /** True once the world's builds are placed (FaultlineItems' Map Board waits for it before drawing the overworld). */
    public static boolean ready(long seed) { return TerraHook.bySeed(seed) == null || TerraHook.READY.contains(seed); }

    private static Terrain terrain;
    private static long terrainSeed;

    /** The overworld at x, z as 0xRRGGBB (biome colour, shaded by height / depth). Call from ONE thread at a time. */
    public static synchronized int overworld(long seed, int x, int z) {
        if (terrain == null || terrainSeed != seed) { terrain = new Terrain(seed); terrainSeed = seed; }
        if (terrain.farlands(x, z) <= 0 && TerraHook.bySeed(seed) != null) return terraform(seed, x, z);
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

    /** 2.0 rework: the islands and the Great Sea are TerraformGenerator's: its biome and height there. */
    static int terraform(long seed, int x, int z) {
        int h = TerraHook.rawHeight(seed, x, z);
        String n;
        try { n = TerraHook.bySeed(seed).getBiomeBank(x, h, z).name(); } catch (Throwable e) { n = h < Layout.SEA ? "OCEAN" : "PLAINS"; }
        int rgb;
        if (h < Layout.SEA && !n.contains("RIVER")) rgb = n.contains("DEEP") ? 0x14306E : n.contains("CORAL") || n.contains("WARM") ? 0x2AA6C2 : n.contains("FROZEN") || n.contains("COLD") ? 0x3A6AA8 : 0x2A58B0;
        else if (n.contains("RIVER")) rgb = 0x3C6EDC;
        else if (n.contains("BEACH") || n.contains("MUDFLATS")) rgb = 0xE6DCA0;
        else if (n.contains("ICE") || n.contains("SNOW") || n.contains("FROZEN") || n.contains("GLACIER")) rgb = 0xEBF0F5;
        else if (n.contains("JAGGED") || n.contains("ROCKY") || n.contains("PEAK")) rgb = 0x969696;
        else if (n.contains("BADLANDS") || n.contains("PAINTED")) rgb = 0xC86432;
        else if (n.contains("DESERT")) rgb = 0xDCC878;
        else if (n.contains("SAVANNA")) rgb = 0xB4AA50;
        else if (n.contains("JUNGLE") || n.contains("BAMBOO")) rgb = 0x1E961E;
        else if (n.contains("TAIGA")) rgb = 0x3C6446;
        else if (n.contains("DARK") || n.contains("PALE")) rgb = 0x2A4A22;
        else if (n.contains("SWAMP") || n.contains("BOG") || n.contains("MANGROVE")) rgb = 0x465A32;
        else if (n.contains("CHERRY")) rgb = 0xF0AAC8;
        else if (n.contains("FOREST") || n.contains("BIRCH") || n.contains("DAPPLED") || n.contains("SCARLET")) rgb = 0x327828;
        else rgb = 0x82B450;
        double shade = h < Layout.SEA ? 0.55 + 0.45 * Math.max(0, Math.min(1, (h - 60) / 140.0)) : 0.72 + 0.28 * Math.max(0, Math.min(1, (h - 200) / 120.0));
        int r = (int) Math.min(255, (rgb >> 16 & 255) * shade), g = (int) Math.min(255, (rgb >> 8 & 255) * shade), b = (int) Math.min(255, (rgb & 255) * shade);
        return r << 16 | g << 8 | b;
    }

    /**
     * 2.0 rework: each faction's home in the main world for FaultlineItems' Faction Compasses (asked by reflection), as
     * {x, y, z}: the builds move with the seed (TerraformGenerator), so the compass asks here. 1 the Mountain's castle,
     * 2 the Jungle's Himeji, 3 the Ice's cathedral, 4 the Ocean's Diving Tower, 5 the sky ladder's dock. null = unknown.
     */
    public static int[] home(int faction) {
        FaultlineWorld pl = FaultlineWorld.INSTANCE;
        if (pl == null || org.bukkit.Bukkit.getWorlds().isEmpty()) return null;
        Terrain t = pl.gen.terrain(org.bukkit.Bukkit.getWorlds().get(0));
        if (!ready(t.seed)) return null; // audit: never work out the builds' places on the main thread (seconds of Terraform maths)
        String file = switch (faction) { case 1 -> "mountain/fantasy_castle"; case 2 -> "jungle/himeji_castle"; case 3 -> "ice/cathedral"; default -> null; };
        if (file != null) {
            Layout.Site s = Sites.site(t, file);
            if (s == null) return null;
            return new int[]{s.x(), Math.max(Layout.SEA, TerraHook.height(t.seed, s.x(), s.z())) + 2, s.z()};
        }
        if (faction == 4) return new int[]{OceanFaction.BASE_X, Layout.SEA + 1, OceanFaction.BASE_Z};
        if (faction == 5) return new int[]{Structures.LADDER_X + 3, Layout.SEA + 1, Structures.LADDER_Z};
        return null;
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
