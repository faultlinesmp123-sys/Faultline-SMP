package net.faultlinesmp.world;

import java.util.List;

/**
 * Where everything fixed in the Faultline overworld is. The world is a 7500 x 7500 square (border radius 3750) of
 * Great Sea with three big islands: A (north, temperate, spawn), B (south-west, hot), C (south-east, cold), the
 * Farlands round the rim and three holes down to the abyss in the open sea. Pure data: the generator, the biome
 * provider and the plugin all read it, so a position always means the same thing.
 */
final class Layout {
    private Layout() {}

    static final int SEA = 200;          // sea level (the datapack's overworld noise settings say the same)
    static final int BORDER = 10000;     // border radius (20000 x 20000; was 7500 x 7500, then 10000 x 10000)
    static final int OLD_BORDER = 3750;  // the first border: everything inside it was pregenerated on the live server
    static final int RIM = 7000;         // the OUTER RIM: |x| or |z| from 7000 to the border (Chebyshev); its structures only go out here

    /** In the Outer Rim (the ring added when the border went 7500 -> 10000; square, like the border). */
    static boolean outerRim(double x, double z) { return Math.max(Math.abs(x), Math.abs(z)) >= RIM; }
    static final int FARLANDS = 3280;    // the Farlands start this far from 0,0
    static final int SPAWN_X = 250, SPAWN_Z = -1250, SPAWN_Y = 249; // top block; players stand on 250

    /** An island: centre, radius, climate (0 temperate, 1 hot, 2 cold, 3 low green plains: the land under the sky kingdom). */
    record Isle(String id, double x, double z, double r, int climate) {}

    static final List<Isle> ISLES = List.of(
            new Isle("A", 0, -1600, 900, 0),
            new Isle("B", -1450, 950, 900, 1),
            new Isle("C", 1450, 950, 900, 2),
            new Isle("S", 2150, -1000, 420, 3));   // owner: the sky people need land to go down to (low plains under the islands)

    /** 2.0 rework: a mountain range Terraform is pushed to make (centre, radius, push in noise units: x 50 = level, 10.5 = mountains). */
    record Range(String id, double x, double z, double r, double push) {}

    static final List<Range> RANGES = List.of(
            new Range("mountain", -700, -1740, 460, 0.65));  // the Mountain faction's range, island A west
            // (the Ice faction's range is gone: owner, "why is the ice faction in the mountains")

    /** 2.0 rework: the Ocean faction (replaced the Fibers): the deep sea south of island B, before the Farlands. */
    static final int OCEAN_X = -1500, OCEAN_Z = 2200;
    /** The jungle faction's corner of island B (west): Terraform is pushed wet there. */
    static final int JUNGLE_X = -1550, JUNGLE_Z = 1400;

    /** A blob of a custom (or forced vanilla) surface biome. */
    record Blob(B biome, double x, double z, double r) {}

    /** 2.0 rework: the islands' biomes are TerraformGenerator's; only the sky kingdom keeps a biome blob of ours. */
    static final List<Blob> SURFACE = List.of(
            new Blob(B.SKY_ISLES, 2100, -1000, 430));      // the sky faction: islands over the open Great Sea

    static final List<Blob> UNDERGROUND = List.of();

    /** The three holes in the Great Sea down to the abyss; at the bottom of each, the way to the Dark Ocean. */
    static final int[][] HOLES = {{0, 250}, {-2550, -1150}, {2550, -1150}};
    static final int HOLE_R = 46;

    /** The three Deep Desert pyramids (one per island; never anywhere else). */
    static final int[][] PYRAMIDS = {};           // 2.0: gone (Terraform's desert is the deep desert now)

    // ------------------------------------------------------------------ faction sites
    /**
     * How a site sits (2.0 rework: on TerraformGenerator's ground). y means:
     * FLAT = on the ground (y = offset, usually 0: the build's floor on the median ground under it, levelled round it);
     * SEABED = on the sea floor (y = offset; flooded below sea level); SEA = floating on the water (y = the schematic layer
     * that was its sea surface); DOME = on the Ocean faction dome's floor (y = offset); SKY = absolute y.
     * BASIN / CANYON / CAVERN / CRATER are the old shapes (only read by the Farlands' old terrain maths).
     */
    enum Shape { FLAT, BASIN, CANYON, SEABED, CAVERN, SKY, CRATER, SEA, DOME }

    /** A schematic placed by the generator. x/z = the schematic's centre; ruin = abandoned (castles/bases; statues stay whole). */
    record Site(String faction, String file, int x, int y, int z, int r, Shape shape, boolean ruin) {}

    static final List<Site> SITES = List.of(
            // MOUNTAIN (island A, the west range) + the Giant Tower out of the sea off the west coast
            new Site("mountain", "mountain/fantasy_castle", -800, 0, -1800, 80, Shape.FLAT, true),
            new Site("mountain", "mountain/angel_statue", -560, 0, -1660, 60, Shape.FLAT, false),
            new Site("mountain", "mountain/giant_tower", -1180, 0, -1820, 150, Shape.SEABED, true),   // in the sea just off the range (was 1,000 away)
            // JUNGLE (island B, the wet west)
            new Site("jungle", "jungle/himeji_castle", -1650, 0, 1410, 150, Shape.FLAT, true),
            new Site("jungle", "jungle/ghost_statue", -1360, 0, 1230, 50, Shape.FLAT, false),
            new Site("jungle", "jungle/tree_house", -1480, 0, 1650, 50, Shape.FLAT, false),          // the Manepear tree house
            // ICE (island C, the south-east peaks)
            new Site("ice", "ice/cathedral", 1700, 0, 1500, 175, Shape.FLAT, true),               // 316 tall: capped under the world top
            new Site("ice", "ice/sightless_angel_statue", 1440, 0, 1720, 60, Shape.FLAT, false),
            // OCEAN (owner, after testing: no domes, everything fully under the water, abandoned but dry inside, close
            // together with paths, lit up): the base on the sea floor (~y 136), Pirate City and the death statue at the
            // bottom of THE DROWNED PIT (OceanFaction.PIT, floor y PIT_Y) since they're 211 / 124 tall, a pair of pink feet
            // hidden on the floor. SEABED y here = the offset from the faction's floor (OceanFaction.SEABED, 136).
            new Site("ocean", "ocean/ocean_base", -1450, -3, 1935, 0, Shape.SEABED, false),
            new Site("ocean", "ocean/pirate_city", -1450, -156, 2450, 0, Shape.SEABED, false),
            new Site("ocean", "ocean/death_statue", -1450, -156, 2735, 0, Shape.SEABED, false),
            new Site("ocean", "ocean/kirby_feet", -1150, -6, 2050, 0, Shape.SEABED, false),
            // SKY (over the open Great Sea: the statue stands in the water, the islands ring it high above)
            new Site("sky", "sky/greek_statue", 2100, 280, -1000, 0, Shape.SKY, false),     // on its own floating island (top y 300; its model starts 20 layers up)
            new Site("sky", "sky/factory_castle", 2320, 423, -1110, 0, Shape.SKY, true),
            new Site("sky", "sky/ship", 2150, 428, -790, 0, Shape.SKY, true),
            new Site("sky", "sky/yellow_ballroom", 1940, 451, -1160, 0, Shape.SKY, true));

    /** Each faction's admin-block hall (bedrock + command/structure/jigsaw blocks, lit by light blocks). */
    /** A faction road: a straight path between two of its places (x0, z0) -> (x1, z1). */
    record Road(String faction, int x0, int z0, int x1, int z1) {}

    /** 2.0 (the owner: "all the paths have to connect to the statue and everything for each faction"). */
    static final List<Road> ROADS = List.of();     // 2.0 rework: Terraform's land; the old faction roads are gone           // spawn - the way down to the Fibers

    /** Paths on the floor of the Fibers' great cavern (y 41): the way down, the base, the hall, the statue, the shrine. */
    static final int[][] FIBER_PATHS = {};          // 2.0: the Fibers are gone

    /** Distance from (x, z) to a segment, and how far along it (out[0] = 0..1). */
    static double segDist(double x, double z, double x0, double z0, double x1, double z1, double[] out) {
        double vx = x1 - x0, vz = z1 - z0, l2 = vx * vx + vz * vz;
        double s = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((x - x0) * vx + (z - z0) * vz) / l2));
        if (out != null) out[0] = s;
        return Math.hypot(x - (x0 + vx * s), z - (z0 + vz * s));
    }

    /** 2.0: the owner took the abyss and its three holes back out of the overworld ("just the Great Sea, with the whirlpool"):
     *  the way down to the Dark Ocean is FaultlineDeep's whirlpool. true brings the abyss layer and the holes back. */
    static final boolean ABYSS = false;

    record Core(String faction, int x, int z, int y) {}

    static final List<Core> CORES = List.of(
            new Core("mountain", -960, -1660, 0),   // y 0 = on the ground there
            new Core("ocean", -1720, 2080, 0),       // on the sea floor west of the base (its own temple)
            new Core("jungle", -1860, 1300, 0),
            new Core("ice", 1460, 1470, 0),
            new Core("sky", 2010, -830, 440));        // floats over the crater

    /** Big caverns carved for the Fibers sites and the arena (centre, floor y, ceiling y, radius). */
    record Cavern(int x, int z, int floor, int ceil, int r) {}

    static final List<Cavern> CAVERNS = List.of();   // 2.0: the Fibers' cavern and the arena's are gone

    /** The cathedral canyon: centre x/z, half sizes, floor y. */
    /** Round 7: the world is 640 tall (the datapack's overworld dimension type): y -64..575. */
    static final int WORLD_TOP = 528, MAX_Y = WORLD_TOP - 1;
    /** Geyser (since its Oct 2024 builds) shows Bedrock players the Overworld up to y 511: everything that matters stays under it. */
    static final int BEDROCK_TOP = 511;
    /** The cathedral moved onto a mountain: the canyon it stood in is gone (false). */
    static final boolean CANYON = false;
    static final int CANYON_X = 1560, CANYON_Z = 1450, CANYON_HX = 200, CANYON_HZ = 112, CANYON_FLOOR = 2;

    static double dist(double ax, double az, double bx, double bz) { return Math.hypot(ax - bx, az - bz); }
}
