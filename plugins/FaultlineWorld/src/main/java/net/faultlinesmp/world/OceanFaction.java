package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * 2.0: THE OCEAN faction (replaced the Fibers), in the deep sea south of island B.
 *
 *  - THE FLOOR: inside R of (OCEAN_X, OCEAN_Z) the sea floor is laid at SEABED (eased back into Terraform's over the last
 *    EASE blocks), and dressed: sand, gravel and clay fields, kelp forests, seagrass meadows, coral reefs, sea pickles,
 *    rock stacks with sea lanterns, bubble vents, sunken columns and anchors.
 *  - THE DOME: a flat-topped glass dome (a superellipsoid, so its walls rise steeply and the Ocean Base fits under it) on a
 *    dug floor at FLOOR; prismarine ribs and rings, a sea lantern crown. Its air is only where all six neighbours are
 *    inside, so no air ever touches the sea. The Ocean Base stands inside (Sites, Shape.DOME).
 *  - THE WAYS IN: a glass tube on the sea floor from the dome to Pirate City's underwater town, and the Diving Tower: a
 *    prismarine tower out of the sea at the dome's north edge with a sealed ladder shaft down into the dome.
 * Pure functions of position, like the rest of the generator.
 */
final class OceanFaction {
    private OceanFaction() {}

    static final int R = 480, EASE = 120;               // the faction's area and where its floor eases back to Terraform's
    static final int SEABED = Layout.SEA - 64;          // the faction's sea floor (136): Pirate City's town stands on it
    static final int FLOOR = SEABED - 14;               // the dome's floor (122), dug into the sea floor
    static final int DX = -1800, DZ = 2100;             // the dome (round the Ocean Base)
    static final double DR = 176, DH = 75;              // its radius and height (top y 197, under the surface)
    static final int TOWER_X = DX, TOWER_Z = DZ - (int) DR + 8;   // the Diving Tower, on the dome's north edge

    static boolean near(int x, int z, int pad) { return Math.hypot(x - Layout.OCEAN_X, z - Layout.OCEAN_Z) < R + pad; }

    /** Inside the dome's shell volume (superellipsoid |r/DR|^4 + |dy/DH|^2 <= 1). */
    static double domeF(double x, double y, double z) {
        double r = Math.hypot(x - DX, z - DZ) / DR, h = (y - FLOOR) / DH;
        if (h < 0) return 2;
        return r * r * r * r + h * h;
    }

    static boolean domeIn(int x, int y, int z) { return domeF(x + 0.5, y + 0.5, z + 0.5) <= 1; }

    /** The dome's air: inside AND all six neighbours inside (the outermost layer is the shell). */
    static boolean domeAir(int x, int y, int z) {
        return y > FLOOR && domeIn(x, y, z) && domeIn(x + 1, y, z) && domeIn(x - 1, y, z) && domeIn(x, y + 1, z)
                && domeIn(x, y - 1, z) && domeIn(x, y, z + 1) && domeIn(x, y, z - 1)
                && domeIn(x + 2, y, z) && domeIn(x - 2, y, z) && domeIn(x, y + 2, z) && domeIn(x, y, z + 2) && domeIn(x, y, z - 2);
    }

    /** The faction's floor height at a column (SEABED, eased into Terraform's own floor round the edge). */
    static int floor(Terrain t, int x, int z, int terraform) {
        double d = Math.hypot(x - Layout.OCEAN_X, z - Layout.OCEAN_Z);
        if (d >= R) return terraform;
        double f = Math.max(0, (d - (R - EASE)) / EASE);
        f = f * f * (3 - 2 * f);
        // gentle dunes and a few deeper hollows on the flat floor
        long h = hash(t.seed, x >> 3, z >> 3, 0x0CF);
        double wob = 2.0 * Math.sin(x / 23.0 + z / 41.0) + 1.5 * Math.sin(z / 17.0 - x / 53.0) + ((h & 15) == 0 ? -2 : 0);
        int base = (int) Math.round(SEABED + wob * (1 - f));
        return (int) Math.round(base + (Math.min(terraform, Layout.SEA - 6) - base) * f);
    }

    static void paint(Terrain t, int bx, int bz, ChunkData data) {
        Canvas cv = new Canvas(data, bx, bz);
        if (!cv.touches(Layout.OCEAN_X - R, Layout.OCEAN_Z - R, Layout.OCEAN_X + R, Layout.OCEAN_Z + R)) return;
        BlockData water = WorldGen.Blocks.WATER, air = WorldGen.Blocks.AIR, sand = bd("minecraft:sand"), gravel = bd("minecraft:gravel"),
                clay = bd("minecraft:clay"), stone = WorldGen.Blocks.STONE, sandstone = bd("minecraft:sandstone");
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (!near(x, z, 0)) continue;
            int top = cv.top(x, z);
            int want = floor(t, x, z, top);
            // cut / fill to the faction's floor; water above it up to the sea
            for (int y = Math.max(want + 1, cv.minY); y <= Layout.SEA; y++) cv.set(x, y, z, water);   // (Terraform's sea reaches SEA)
            for (int y = top + 1; y <= want; y++) cv.set(x, y, z, y < want - 2 ? stone : sandstone);
            if (top > Layout.SEA) for (int y = Layout.SEA + 1; y <= top; y++) cv.set(x, y, z, air);   // land poking up: gone
            long h = hash(t.seed, x, z, 0x0C1);
            double patch = Math.sin(x / 31.0) * Math.cos(z / 27.0) + 0.6 * Math.sin((x + z) / 19.0);
            BlockData skin = patch > 0.9 ? gravel : patch < -1.1 ? clay : sand;
            cv.set(x, want, z, skin);
            cv.set(x, want - 1, z, skin == clay ? sand : sandstone);
        }
        dome(cv, t);
        tube(cv, t);
        tower(cv, t);
        dress(cv, t);
    }

    // ------------------------------------------------------------------ the dome

    static void dome(Canvas cv, Terrain t) {
        int r = (int) DR + 3;
        if (!cv.touches(DX - r, DZ - r, DX + r, DZ + r)) return;
        BlockData glass = bd("minecraft:glass"), tint = bd("minecraft:light_blue_stained_glass"), cyan = bd("minecraft:cyan_stained_glass"),
                rib = bd("minecraft:dark_prismarine"), ring = bd("minecraft:prismarine_bricks"), lamp = bd("minecraft:sea_lantern"),
                air = WorldGen.Blocks.AIR, floorB = bd("minecraft:smooth_sandstone"), border = bd("minecraft:cut_sandstone"),
                found = bd("minecraft:prismarine"), stone = WorldGen.Blocks.STONE;
        for (int x = Math.max(cv.bx, DX - r); x <= Math.min(cv.bx + 15, DX + r); x++)
            for (int z = Math.max(cv.bz, DZ - r); z <= Math.min(cv.bz + 15, DZ + r); z++) {
                double rr = Math.hypot(x + 0.5 - DX, z + 0.5 - DZ);
                if (rr > DR + 1.5) continue;
                // the floor: solid under it, a sandy floor with a cut-sandstone ring round the edge
                for (int y = FLOOR - 6; y < FLOOR; y++) cv.set(x, y, z, y < FLOOR - 2 ? stone : found);
                if (rr <= DR) cv.set(x, FLOOR, z, rr > DR - 4 ? border : floorB);
                double ang = Math.toDegrees(Math.atan2(z + 0.5 - DZ, x + 0.5 - DX));
                boolean ribLine = Math.abs(((ang % 15) + 15) % 15 - 7.5) > 6.7;
                for (int y = FLOOR + 1; y <= FLOOR + (int) DH + 2; y++) {
                    if (!domeIn(x, y, z)) continue;
                    if (domeAir(x, y, z)) { cv.set(x, y, z, air); continue; }
                    int dy = y - FLOOR;
                    boolean ringLine = dy % 14 == 0;
                    BlockData b = ribLine ? rib : ringLine ? ring : dy > DH - 6 ? cyan : ((x + y + z) & 7) == 0 ? glass : tint;
                    if (ribLine && dy % 7 == 3) b = lamp;
                    if (rr < 6 && dy > DH - 3) b = lamp;                             // the crown
                    cv.set(x, y, z, b);
                }
            }
    }

    // ------------------------------------------------------------------ the tube to Pirate City

    static int[] city() {
        for (Layout.Site s : Layout.SITES) if (s.file().equals("ocean/pirate_city")) return new int[]{s.x(), s.z()};
        return new int[]{DX + 500, DZ};
    }

    static void tube(Canvas cv, Terrain t) {
        int[] c = city();
        Schematic sc = Sites.LOADED.get("ocean/pirate_city");
        // AUDIT: the tube used to run 30 blocks in under Pirate City and stop open in the sea (a leak, and nowhere to go).
        // It ends 8 short of the city in a shaft up to a landing on the surface.
        int x0 = DX + (int) DR - 6, x1 = c[0] - (sc != null ? sc.sx / 2 : 220) - 8, z = DZ + 20;
        shaft(cv, x1, z);
        if (!cv.touches(x0, z - 4, x1, z + 4)) return;
        BlockData glass = bd("minecraft:light_blue_stained_glass"), frame = bd("minecraft:dark_prismarine"), floorB = bd("minecraft:prismarine_bricks"),
                lamp = bd("minecraft:sea_lantern"), air = WorldGen.Blocks.AIR;
        int y0 = FLOOR + 1;
        for (int x = Math.max(cv.bx, x0); x <= Math.min(cv.bx + 15, x1); x++)
            for (int dz = -3; dz <= 3; dz++) {
                int zz = z + dz;
                if (!cv.inXZ(x, zz)) continue;
                boolean ringX = x % 8 == 0;
                for (int dy = -1; dy <= 5; dy++) {
                    int y = y0 + dy;
                    if (domeAir(x, y, zz)) continue;                                    // inside the dome: open into it
                    boolean edge = Math.abs(dz) == 3 || dy == -1 || dy == 5;
                    if (!edge) cv.set(x, y, zz, air);
                    else if (dy == -1) cv.set(x, y, zz, Math.abs(dz) <= 1 && x % 6 == 0 ? lamp : floorB);
                    else cv.set(x, y, zz, ringX ? frame : glass);
                }
                // supports down into the sea floor
                if (ringX && Math.abs(dz) == 3) for (int y = y0 - 2; y > y0 - 18 && !cv.type(x, y, zz).isSolid(); y--) cv.set(x, y, zz, frame);
            }
    }

    /** The tube's end: a round shaft (r 4) from the tube up through the sea, a ladder, a door out onto a landing. */
    static void shaft(Canvas cv, int x1, int z) {
        int x = x1 + 4;
        if (!cv.touches(x - 9, z - 9, x + 9, z + 9)) return;
        BlockData wall = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine"), glass = bd("minecraft:light_blue_stained_glass"),
                lamp = bd("minecraft:sea_lantern"), air = WorldGen.Blocks.AIR, ladder = bd("minecraft:ladder[facing=west]"),
                floorB = bd("minecraft:prismarine_bricks"), door = bd("minecraft:dark_oak_door[facing=east,half=lower]"),
                doorTop = bd("minecraft:dark_oak_door[facing=east,half=upper]");
        int top = Layout.SEA + 4;
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr > 4.4 || !cv.inXZ(x + dx, z + dz)) continue;
            for (int y = FLOOR; y <= top + 1; y++) {
                boolean shell = rr > 3.4 || y == FLOOR || y == top + 1;
                boolean tubeIn = dx < 0 && Math.abs(dz) <= 2 && y > FLOOR && y <= FLOOR + 5;      // where the tube comes in
                BlockData b = !shell || tubeIn ? air : y == top + 1 ? dark : (y - FLOOR) % 10 == 0 ? dark
                        : y > Layout.SEA && (dx == 0 || dz == 0) ? glass : y == FLOOR + 6 && (dx == 0 || dz == 0) ? lamp : wall;
                if (y == FLOOR && rr <= 3.4) b = floorB;
                cv.set(x + dx, y, z + dz, b);
            }
        }
        for (int y = FLOOR + 1; y <= top; y++) cv.set(x + 3, y, z, ladder);
        // the door out (east wall, above the sea) and a landing
        cv.set(x + 4, Layout.SEA + 1, z + 2, door); cv.set(x + 4, Layout.SEA + 2, z + 2, doorTop);
        for (int dx = 5; dx <= 8; dx++) for (int dz = 0; dz <= 4; dz++) { cv.set(x + dx, Layout.SEA, z + dz, dark); cv.set(x + dx, Layout.SEA - 1, z + dz, wall); }
        for (int y = Layout.SEA + 1; y <= top; y++) cv.set(x + 3, y, z + 2, air);
        for (int dx = 1; dx <= 3; dx++) for (int dz = 1; dz <= 3; dz++) cv.set(x + dx, Layout.SEA, z + dz, floorB);   // a ledge off the ladder
    }

    // ------------------------------------------------------------------ the Diving Tower

    static void tower(Canvas cv, Terrain t) {
        int x = TOWER_X, z = TOWER_Z;
        if (!cv.touches(x - 8, z - 8, x + 8, z + 8)) return;
        BlockData wall = bd("minecraft:prismarine_bricks"), dark = bd("minecraft:dark_prismarine"), glass = bd("minecraft:light_blue_stained_glass"),
                lamp = bd("minecraft:sea_lantern"), air = WorldGen.Blocks.AIR, ladder = bd("minecraft:ladder[facing=north]"),
                slab = bd("minecraft:prismarine_brick_slab[type=bottom]"), door = bd("minecraft:dark_oak_door[facing=north,half=lower]"),
                doorTop = bd("minecraft:dark_oak_door[facing=north,half=upper]"), stairs = bd("minecraft:dark_prismarine_stairs[facing=north]");
        int topY = Layout.SEA + 14;
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double rr = Math.hypot(dx, dz);
            if (rr > 5.4) continue;
            for (int y = FLOOR + 1; y <= topY; y++) {
                if (domeAir(x + dx, y, z + dz) && y < FLOOR + 4) continue;
                boolean shell = rr > 3.6;
                if (shell) {
                    BlockData b = (y - FLOOR) % 12 == 0 ? dark : y > Layout.SEA + 2 && y % 4 == 1 && (dx == 0 || dz == 0) ? glass : wall;
                    if (y == Layout.SEA + 1) b = dark;
                    cv.set(x + dx, y, z + dz, b);
                } else cv.set(x + dx, y, z + dz, air);
            }
            // the cap: a lantern room
            if (rr <= 5.4) cv.set(x + dx, topY + 1, z + dz, rr > 4.6 ? slab : dark);
            if (rr <= 2.4) for (int y = topY + 2; y <= topY + 4; y++) cv.set(x + dx, y, z + dz, rr > 1.4 ? glass : y == topY + 3 ? lamp : air);
            if (rr <= 2.6) cv.set(x + dx, topY + 5, z + dz, dark);
        }
        // the ladder shaft down the north wall, a door out at the top (onto a little landing) and one into the dome
        for (int y = FLOOR + 1; y <= topY; y++) cv.set(x, y, z - 3, ladder);
        cv.set(x, Layout.SEA + 1, z - 4, door); cv.set(x, Layout.SEA + 2, z - 4, doorTop);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -9; dz <= -6; dz++) { cv.set(x + dx, Layout.SEA, z + dz, dark); cv.set(x + dx, Layout.SEA - 1, z + dz, wall); }
        cv.set(x, Layout.SEA, z - 5, stairs);
        for (int y = FLOOR + 1; y <= FLOOR + 3; y++) for (int dz = 3; dz <= 6; dz++) cv.set(x, y, z + dz, domeAir(x, y, z + dz) ? air : y == FLOOR + 3 ? dark : air);
        cv.set(x, FLOOR + 3, z + 4, lamp);
    }

    // ------------------------------------------------------------------ the sea floor

    static void dress(Canvas cv, Terrain t) {
        BlockData kelp = bd("minecraft:kelp_plant"), kelpTop = bd("minecraft:kelp"), grass = bd("minecraft:seagrass"),
                tall = bd("minecraft:tall_seagrass[half=lower]"), tallTop = bd("minecraft:tall_seagrass[half=upper]");
        String[] corals = {"tube", "brain", "bubble", "fire", "horn"};
        for (int x = cv.bx; x < cv.bx + 16; x++) for (int z = cv.bz; z < cv.bz + 16; z++) {
            if (!near(x, z, -40)) continue;
            if (Math.hypot(x - DX, z - DZ) < DR + 6) continue;                        // the dome
            if (Sites.near(x, z, 4) || Shrines.near(x, z, 10)) continue;              // the builds, the shrine
            int y = cv.top(x, z);
            if (y >= Layout.SEA - 3 || cv.type(x, y + 1, z) != Material.WATER) continue;
            long h = hash(t.seed, x, z, 0x0C7);
            double kelpF = Math.sin(x / 47.0 + 1.3) * Math.cos(z / 39.0) + 0.5 * Math.sin((x - z) / 23.0);
            double reefF = Math.sin(x / 29.0 - 2.1) * Math.sin(z / 33.0 + 0.7);
            int r = (int) (h & 1023);
            if (kelpF > 0.55 && r < 260) {                                              // kelp forests, tall to near the surface
                int len = 8 + (int) ((h >>> 10) % 40);
                int yy = y + 1;
                for (; yy < Math.min(Layout.SEA - 2, y + len); yy++) cv.set(x, yy, z, kelp);
                cv.set(x, yy, z, kelpTop);
            } else if (reefF > 0.6 && r < 420) {                                        // coral reefs
                String c = corals[(int) ((h >>> 12) % corals.length)];
                if (r < 140) {
                    int hh = 1 + (int) ((h >>> 16) % 3);
                    for (int k = 1; k <= hh; k++) cv.set(x, y + k, z, bd("minecraft:" + c + "_coral_block"));
                    cv.set(x, y + hh + 1, z, bd("minecraft:" + c + "_coral"));
                } else if (r < 260) cv.set(x, y + 1, z, bd("minecraft:" + c + "_coral_fan"));
                else if (r < 300) cv.set(x, y + 1, z, bd("minecraft:sea_pickle[pickles=" + (1 + (h >>> 20) % 4) + ",waterlogged=true]"));
                else cv.set(x, y + 1, z, bd("minecraft:" + c + "_coral"));
            } else if (r < 220) cv.set(x, y + 1, z, grass);                             // seagrass meadows
            else if (r < 270) { cv.set(x, y + 1, z, tall); cv.set(x, y + 2, z, tallTop); }
            else if (r == 999 || r == 998) {                                            // bubble vents
                cv.set(x, y, z, bd("minecraft:magma_block"));
                for (int yy = y + 1; yy <= Layout.SEA; yy++) cv.set(x, yy, z, bd("minecraft:bubble_column[drag=true]"));
            }
        }
        // bigger things on a grid: rock stacks with lanterns, sunken columns, anchors
        int cell = 34;
        for (int ci = Math.floorDiv(cv.bx - 12, cell); ci <= Math.floorDiv(cv.bx + 27, cell); ci++)
            for (int cj = Math.floorDiv(cv.bz - 12, cell); cj <= Math.floorDiv(cv.bz + 27, cell); cj++) {
                long h = hash(t.seed, ci, cj, 0x0CB);
                if ((h & 3) == 0) continue;
                int x = ci * cell + (int) ((h >>> 4) % cell), z = cj * cell + (int) ((h >>> 12) % cell);
                if (!near(x, z, -60) || Math.hypot(x - DX, z - DZ) < DR + 18 || Sites.near(x, z, 12) || Shrines.near(x, z, 16)) continue;
                int g = floor(t, x, z, SEABED);
                int kind = (int) ((h >>> 20) % 4);
                if (kind == 0) rockStack(cv, t, x, g, z, h);
                else if (kind == 1) sunkenColumns(cv, t, x, g, z, h);
                else if (kind == 2) rockStack(cv, t, x, g, z, h >>> 7);
                else anchor(cv, x, g, z, h);
            }
    }

    static void rockStack(Canvas cv, Terrain t, int x, int g, int z, long h) {
        int ht = 6 + (int) (h % 18);
        BlockData[] mats = {bd("minecraft:stone"), bd("minecraft:andesite"), bd("minecraft:tuff"), bd("minecraft:mossy_cobblestone")};
        for (int dy = 0; dy <= ht; dy++) {
            double rad = (3.4 - dy * 2.4 / ht) + 0.6 * Math.sin(dy * 0.9 + h);
            for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > rad * rad) continue;
                long q = hash3(t.seed, x + dx, g + dy, z + dz, 0x0C8);
                cv.set(x + dx, g + dy, z + dz, (q & 63) == 0 ? bd("minecraft:sea_lantern") : mats[(int) ((q >>> 6) & 3)]);
            }
        }
    }

    static void sunkenColumns(Canvas cv, Terrain t, int x, int g, int z, long h) {
        BlockData pillar = bd("minecraft:quartz_pillar"), base = bd("minecraft:chiseled_quartz_block"), slab = bd("minecraft:smooth_quartz_slab[type=bottom,waterlogged=true]");
        for (int k = 0; k < 4; k++) {
            int px = x + (k % 2) * 7, pz = z + (k / 2) * 7;
            int ht = 3 + (int) ((h >>> (k * 5)) % 8);
            cv.set(px, g + 1, pz, base);
            for (int y = g + 2; y < g + 2 + ht; y++) cv.set(px, y, pz, pillar);
            if (ht > 8) cv.set(px, g + 2 + ht, pz, base);
        }
        for (int dx = 0; dx <= 7; dx++) cv.set(x + dx, g + 1, z + 3, slab);
    }

    static void anchor(Canvas cv, int x, int g, int z, long h) {
        BlockData iron = bd("minecraft:iron_block"), chain = bd("minecraft:iron_chain[axis=y,waterlogged=true]"), bars = bd("minecraft:iron_bars[waterlogged=true]");
        if (chain.getMaterial() == Material.STONE) chain = bd("minecraft:chain[axis=y,waterlogged=true]");
        for (int y = g + 1; y <= g + 7; y++) cv.set(x, y, z, iron);
        for (int d = -3; d <= 3; d++) cv.set(x + d, g + 1, z, iron);
        cv.set(x - 3, g + 2, z, iron); cv.set(x + 3, g + 2, z, iron);
        for (int d = -2; d <= 2; d++) cv.set(x + d, g + 6, z, bars);
        for (int y = g + 8; y < Math.min(Layout.SEA - 4, g + 22); y++) cv.set(x, y, z, chain);
    }
}
