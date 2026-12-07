package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static net.faultlinesmp.world.Infernal.*;

/**
 * THE PRISON under the outlaw castle (local coordinates, see {@link Infernal}).
 * East half: a cavern with a lava lake. The Descent's 130-step stair comes out on a terrace in its east wall; a 140-block
 * bridge lined with spires crosses the lake, between two horned gate towers, into the open jaws of a LEVIATHAN SKULL whose
 * throat is the only door. Two more bridges go left and right from the bridge's roundel to watchtowers, each joined to the
 * prison by a skywalk.
 * West half: the prison itself. The Maw (an airlock), the scanner hall, the lava curtain, the Walk, and then THE PIT: a
 * shaft 145 x 133 and 88 deep, sixteen tiers of cells in all four walls (about 2,000), a round platform in the middle of it
 * on a pillar (the Vault is inside the pillar) with four bridges to the walls. Off the Walk: the library, the armory, the
 * mess hall; over it the gallery, the barracks and the Commander's room, which looks out over the whole Pit.
 * Its machines (gates, the curtain, cell doors, lockdown) are listed by {@link #plan()} and run by {@link InfernalLife}.
 */
final class InfernalPrison {
    private InfernalPrison() {}

    /** THE PRISON LIES UNDER THE NETHER'S BEDROCK. Everything in this class is written in "prison space" (its entry deck at y 55, as
     *  when it stood under the plateau) and drawn PY lower: world y = prison y + PY. The three questions asked from outside
     *  ({@link #inside}, {@link #staffZone}, {@link #door}) take WORLD y; the lists ({@link #GATES}, {@link #CTLS}, {@link #CELLS},
     *  {@link #LAMPS}) and every constant here are prison space ({@link InfernalLife} adds PY when it touches the world). */
    static final int PY = 0, PXS = Infernal.PRISON_DX;      // world y = prison y; world-local x = prison x + PXS
    static final int HX = 280;                             // the stair's head (the gatehouse in the Infernal), prison space
    static final int FLOOR = Infernal.FLOOR - PY;       // the castle's ground, in prison space (the Descent starts there)

    // the whole place
    static final int X0 = -532, X1 = 164, Z0 = -170, Z1 = 282, Y0 = 10, Y1 = 104, LAKE = 44;
    static final int CVR = 334;                       // the lake's cavern is this box cut by a circle round the dome's middle
    static final int TX0 = 164 - 26, TX = X1 - 26;                    // the terrace's west edge = the long bridge's east end
    static final int PIT_LAKE = 14;                   // the Pit's own lava, far below its lowest tier (the lake outside is higher)
    static final int CE = 262;                        // the lake cavern's east end: there it runs straight out into the Infernal's own cavern (no wall, no gate, no building)
    static final int SHORE = TX0 + 19;                // the lava ends here; east of it the land falls from the deck's height to the Infernal's floor
    static final int DECK = 55;                       // the bridge / entry level (the block; you stand on top of it)
    static final int G = DECK + 9;                    // the gallery's floor
    static final int MZ = 90;                         // everything's axis
    // the prison's mass, and the Pit inside it
    static final int BX0 = -526, BX1 = -10, BZ0 = -42, BZ1 = 222;
    static final int DX = -268;                       // CELL BLOCK B is cell block A (the Pit) again, this far west; THE GALLERY joins them
    static final int PX0 = -222, PX1 = -78, PZ0 = -6, PZ1 = 186, PIT_TOP = 100;
    static final int T0 = 20, PITCH = 5, TIERS = 16;
    static final int PCX = -150;                      // the middle platform
    // pieces designed at the old place (x + 34, y - 3) are drawn through this shift
    static final int OX = -34, DY = 3, D0 = 52;
    static final int SF = 76;                         // the staff floor
    static final int[] STAFF = {-68, SF, 14, -14, SF + 6, 166};   // nobody but staff in here (x0, y0, z0, x1, y1, z1)
    static final int OWX = -30, OWZ = 2;              // the outlaws' way: a shaft down from a crypt north of the castle
    static final int STAIR_LEN = DECK - FLOOR;                // the stair climbs from the Infernal's floor up to the deck
    static final boolean OUTLAW_WAY = false;                    // (it ran down from the castle when the prison lay under it)
    // the rooms behind the Pit's north, south and west walls: {wall, the middle of its doorway along the wall}
    static final int[][] SIDE = {{0, PCX - 48}, {0, PCX + 48}, {1, PCX - 48}, {1, PCX + 48}, {2, MZ - 40}, {2, MZ + 40}};
    static final String[] SIDE_NAME = {"chapel", "infirmary", "forge", "yard", "court", "solitary"};
    /** A place behind a wall: u along the wall, d blocks back from its face. */
    static int sideX(int w, int u, int d) { return w < 2 ? u : PX0 - 1 - d; }
    static int sideZ(int w, int u, int d) { return w == 0 ? PZ0 - 1 - d : w == 1 ? PZ1 + 1 + d : u; }

    /** True in the lake's cavern (before its ragged edge). */
    static boolean cave(int x, int z, int m) { return x > BX1 - m && x <= CE + m && z >= Z0 + 2 - m && z <= Z1 - 2 + m && Math.hypot(x, z - RZ) <= CVR + m; }
    /** The columns the prison stands in: rock from the bottom of the world up, so nothing of the Nether opens into it. */
    static boolean footprint(int x, int z) { return footprint0(x - PXS, z); }
    private static boolean footprint0(int x, int z) { return x >= X0 - 8 && x <= BX1 + 8 && z >= BZ0 - 8 && z <= BZ1 + 8 || cave(x, z, 12); }

    static boolean inside(int x, int y, int z) {
        y -= PY; x -= PXS;
        return x >= X0 - 4 && x <= CE + 4 && z >= Z0 - 4 && z <= Z1 + 4 && y >= 5 && y <= Y1 + 6 && footprint0(x, z);
    }

    /** The stair's floor block at x (it starts inside the Descent at x = HX + 5 and drops a block a step). */
    static int stairY(int x) { int k = HX - 8 - x; return k <= 0 ? FLOOR : k >= STAIR_LEN ? DECK : FLOOR + k; }

    // ------------------------------------------------------------------ the machines

    static final class Ctl { final int x, y, z; final String data, role; final boolean pedestal;
        Ctl(int x, int y, int z, String data, String role, boolean pedestal) { this.x = x; this.y = y; this.z = z; this.data = data; this.role = role; this.pedestal = pedestal; } }
    static final class Gate { final String id; final int x0, y0, z0, x1, y1, z1; final String bars;
        Gate(String id, int x0, int y0, int z0, int x1, int y1, int z1, String bars) { this.id = id; this.x0 = x0; this.y0 = y0; this.z0 = z0; this.x1 = x1; this.y1 = y1; this.z1 = z1; this.bars = bars; } }

    static final Map<String, Gate> GATES = new LinkedHashMap<>();
    static final List<Ctl> CTLS = new ArrayList<>();
    static final List<int[]> LAMPS = new ArrayList<>();
    static final List<int[]> CELLS = new ArrayList<>();          // x, y, z where an inmate stands (the last one is the Vault)
    static final String BARS_X = "iron_bars[north=true,south=true]", BARS_Z = "iron_bars[east=true,west=true]";
    static final int CUR_X = -10 + OX, CUR_Y = DECK + 6;
    static final int[] SCAN = {2 + OX, DECK + 1, 88, 5 + OX, DECK + 5, 92};

    static final boolean CHECKPOINTS = false;         // the scanner and the lava curtain no longer exist
    static void plan() {
        if (!GATES.isEmpty()) return;
        // (the airlock, the scanner, the lava curtain and their four gates are gone: the way in is one great hall now)
        gateX("sky_n", -12, 29, 31, G + 1, G + 3);
        gateX("sky_s", -12, 149, 151, G + 1, G + 3);
        gateX("vault", PCX + 2, MZ, MZ, DECK + 1, DECK + 2);
        gateX("armory", -63, 70, 72, DECK + 1, DECK + 3);
        // the outlaws' way: a slab over the shaft's mouth and a piece of wall in the gallery, both moved only by an outlaw's (or staff's) hand
        if (OUTLAW_WAY) GATES.put("outlaw_top", new Gate("outlaw_top", OWX, FLOOR, OWZ, OWX, FLOOR, OWZ, "crying_obsidian"));
        if (OUTLAW_WAY) GATES.put("outlaw_wall", new Gate("outlaw_wall", OWX, G + 1, 28, OWX, G + 2, 28, "polished_blackstone_bricks"));
        pedestal(-8, G, 29, "open:sky_n"); pedestal(-16, G, 29, "open:sky_n");
        pedestal(-8, G, 151, "open:sky_s"); pedestal(-16, G, 151, "open:sky_s");
        lever(-66, G, 82, "lockdown"); lever(-64, G, 82, "gate:vault"); lever(-64, G, 98, "gate:armory");
        for (int w = 0; w < 4; w++) for (int k = 0; k < TIERS; k++) {
            int ty = T0 + k * PITCH, n = w < 2 ? (PX1 - PX0 - 8) / CW : (PZ1 - PZ0 - 8) / CW;
            for (int i = 0; i < n; i++) {
                int u = (w < 2 ? PX0 : PZ0) + 4 + i * CW + 3;
                int x = w == 0 || w == 1 ? u : w == 2 ? PX0 - 4 : PX1 + 4, z = w == 0 ? PZ0 - 4 : w == 1 ? PZ1 + 4 : u;
                if (kind(w, u, ty) == 1) { CELLS.add(new int[]{x, ty + 1, z}); CELLS.add(new int[]{x + DX, ty + 1, z}); }
            }
        }
        CELLS.add(new int[]{PCX + 2, 41, MZ});
        int[][] lamps = {{18 + OX, DECK + 7, MZ}, {8 + OX, DECK + 8, MZ}, {-13 + OX, DECK + 6, MZ}, {-68, G + 6, 90}, {-58, DECK + 5, MZ}, {-70, DECK + 5, MZ},
                {-65, DECK + 5, 75}, {-65, DECK + 5, 105}, {40 + OX, DECK + 10, MZ}, {-44, DECK + 9, 130}, {-44, DECK + 9, 158}, {-57, DECK + 13, 30}};
        for (int[] l : lamps) if (CHECKPOINTS || !(l[2] == MZ && (l[1] <= DECK + 7 && l[0] != 8 + OX || l[0] == 40 + OX))) LAMPS.add(l);      // (the checkpoints' lamps hung in the great hall's air)
    }
    private static void gateX(String id, int x, int z0, int z1, int y0, int y1) { GATES.put(id, new Gate(id, x, y0, z0, x, y1, z1, BARS_X)); }
    private static void pedestal(int x, int y, int z, String role) { CTLS.add(new Ctl(x, y + 2, z, "polished_blackstone_button[face=floor,facing=north,powered=false]", role, true)); }
    private static void lever(int x, int y, int z, String role) { CTLS.add(new Ctl(x, y + 2, z, "lever[face=floor,facing=north,powered=false]", role, true)); }

    // ------------------------------------------------------------------ the cells

    /** What stands in a wall's column at this tier: 0 = solid (corners, the stair cores, rooms behind), 1 = a cell, 2 = a lava light.
     *  w: 0 north, 1 south, 2 west, 3 east. u = the x (north / south) or z (west / east) of the column. */
    static int kind(int w, int u, int ty) {
        int lo = (w < 2 ? PX0 : PZ0) + 4, hi = (w < 2 ? PX1 : PZ1) - 4;
        int i = Math.floorDiv(u - lo, CW), n = (hi - lo) / CW;
        if (u < lo || i >= n) return 0;
        int cc = lo + i * CW + 3;                                                  // the cell's middle: a cell is all there or not at all
        if (w < 2 && Math.abs(cc - PCX) <= 13) return 0;                           // the stair cores
        if (ty == DECK) for (int[] sr : SIDE) if (sr[0] == w && Math.abs(cc - sr[1]) <= 5) return 0;      // a room's passage comes through here
        if (w == 2 && ty == DECK && Math.abs(cc - MZ) <= 7) return 0;              // the Gallery comes through here
        if (w == 3) {
            if (ty == DECK && Math.abs(cc - MZ) <= 6) return 0;                    // the Walk comes through here
            if (ty == DECK + 10 && Math.abs(cc - MZ) <= 15) return 0;              // the Commander's window
        }
        if (w == 3 && Math.abs(cc - MZ) <= 19) return 1;                           // no lava lights beside the rooms cut into this wall
        return Math.floorMod(i, 11) == 5 ? 2 : 1;
    }
    // the four staff rooms off the Gallery: {x0, z0, x1, z1} (their walls included), north pair then south pair
    static final int[][] GROOMS = {{-330, MZ - 34, -306, MZ - 10}, {-300, MZ - 34, -276, MZ - 10}, {-330, MZ + 10, -306, MZ + 34}, {-300, MZ + 10, -276, MZ + 34}};
    static final String[] GROOM_NAME = {"kitchen", "records", "guardroom", "laundry"};
    static final int CW = 6;                               // a cell (five wide inside) and its pier, along the wall
    static final int[] CDEPTH = {7, 7, 7, 4};              // how deep a cell is behind the north, south, west and east walls (rooms lie close behind the east's)
    static final int[] HALL_TIERS = {3, 11, 14};           // the tiers with a staff hallway (and staff rooms) behind the north, south and west cells
    static final int HD = 13;                              // that hallway's depth behind the wall's face (two wide); its rooms are at 16..24

    /** Staff only: the staff floor east of the Pit, and the back hallways with their rooms. */
    static boolean staffZone(int x, int y, int z) {
        y -= PY; x -= PXS;
        if (x >= STAFF[0] && x <= STAFF[3] && z >= STAFF[2] && z <= STAFF[5] && y >= STAFF[1] && y <= STAFF[4]) return true;
        for (int[] g : GROOMS) if (x >= g[0] && x <= g[2] && z >= g[1] && z <= g[3] && y >= DECK && y <= DECK + 8) return true;
        if (x < PX0 - 40) x -= DX;                                                 // cell block B: the same places, moved
        if (x < BX0 - DX || x > PX1 || z < BZ0 || z > BZ1) return false;
        boolean behind = z <= PZ0 - 1 - HD || z >= PZ1 + 1 + HD || x <= PX0 - 1 - HD;
        if (!behind) return false;
        for (int k : HALL_TIERS) { int ty = T0 + k * PITCH; if (y >= ty && y <= ty + 5) return true; }
        return false;
    }

    static final String[] DOOR_FACE = {"north", "south", "west", "east"};      // a shut door stands on the cell's side of its block

    /** The door of the cell a block belongs to (its two halves, or the keystone over them), in either cell block: {x, y of the lower half, z, the wall 0-3 = north south west east}, else null. */
    static int[] door(int x, int y, int z) {
        y -= PY; x -= PXS;                                   // (what comes back is prison space again)
        int[] d = door0(x, y, z);
        if (d == null) { d = door0(x - DX, y, z); if (d != null) d[0] += DX; }
        return d;
    }
    private static int[] door0(int x, int y, int z) {
        int k = Math.floorDiv(y - T0, PITCH), ty = T0 + k * PITCH, dy = y - ty;
        if (k < 0 || k >= TIERS || dy < 1 || dy > 3) return null;
        int w, u;
        if (z == PZ0 - 1) { w = 0; u = x; } else if (z == PZ1 + 1) { w = 1; u = x; } else if (x == PX0 - 1) { w = 2; u = z; } else if (x == PX1 + 1) { w = 3; u = z; } else return null;
        int lo = (w < 2 ? PX0 : PZ0) + 4;
        if (kind(w, u, ty) != 1 || Math.floorMod(u - lo, CW) != 3) return null;
        return new int[]{x, ty + 1, z, w};
    }

    // ------------------------------------------------------------------ painting

    static void paint(Buf f) { paint(f, PXS); }
    /** Draws the prison with its x shift {@code pxs} (pxs = where it is; Infernal.OLD_PRISON_DX = where it stood beside the Infernal). */
    static void paint(Buf f, int pxs) {
        paint0(f, pxs);

    }
    /** THE PRISON IS BURIED: the Nether's own caves round it (it stands alone now, with them on every side) are filled with
     *  netherrack 14-30 blocks out from its walls and up to the bedrock roof, so nothing of it shows from outside. Only into
     *  blocks nothing else of the prison drew. */
    static final int ENC = 30;
    private static void encase(Buf f) {
        int bx0 = f.bx - f.sx;
        BlockData rack = b("netherrack");
        for (int x = bx0; x <= bx0 + 15; x++) for (int z = f.bz; z <= f.bz + 15; z++) {
            double d = Math.min(rect(x, z, X0 - 8, BZ0 - 8, BX1 + 8, BZ1 + 8), Math.max(rect(x, z, BX1 - 12, Z0 - 10, CE + 12, Z1 + 10), Math.hypot(x, z - RZ) - CVR - 12));
            if (d > 14 + 16 * vn(x / 23.0, z / 23.0, 260)) continue;
            for (int y = 5; y <= 122; y++) if (f.get(x, y, z) == null) f.set(x, y, z, ri(x * 7 + y, z, 261, 60) == 0 ? b("nether_quartz_ore") : rack);
        }
    }
    private static double rect(int x, int z, int x0, int z0, int x1, int z1) { return Math.hypot(Math.max(Math.max(x0 - x, x - x1), 0), Math.max(Math.max(z0 - z, z - z1), 0)); }
    private static void paint0(Buf f, int pxs) {
        f.sx = pxs;
        if (!f.touches(X0 - 6, Z0 - 6, HX + 8, Z1 + 6)) { f.sx = 0; return; }
        f.sy = PY;
        try {
            if (!f.touches(X0 - 6, Z0 - 6, CE + 8, Z1 + 6)) return;
            cavern(f, pxs);
            mass(f);
            pit(f);
            cores(f);
            sideRooms(f);
            backHalls(f);
            f.sx = DX + pxs;                                 // CELL BLOCK B
            pit(f); cores(f); sideRooms(f); backHalls(f);
            f.sx = pxs;
            gallery(f);
            f.sx = OX + pxs; f.sy = DY + PY;
            rooms(f);
            skull(f);
            f.sx = pxs; f.sy = PY;
            wing(f);
            staff(f);
            greatHall(f);
            pylons(f);
            bridges(f);
            banners(f);
            f.sy = DY + PY;
            tower(f, 60, 30); tower(f, 60, 150);
            f.sy = PY;
            machines(f);
            f.sx = pxs; f.sy = PY;
            finish(f);
            if (pxs == PXS) ModernPortal.paintNether(f);     // the Modern Portal at the east end: the only way in
        } finally { f.sx = 0; f.sy = 0; }
    }

    /** THE LAST PASS over everything indoors (the mass: both cell blocks, every hall, room and stair): worn and cracked floors,
     *  lights and chains from the higher ceilings, torches and the odd banner on bare walls. It reads only what this chunk
     *  holds and decides by position, so it comes out the same whichever chunk is drawn first. Nothing it adds can be walked into. */
    private static void finish(Buf f) {
        int bx0 = f.bx - f.sx;
        if (bx0 > BX1 || bx0 + 15 < X0) return;
        String[] face = {"east", "west", "south", "north"};
        int[][] side = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};                     // the wall is THERE; the torch faces away from it
        for (int x = Math.max(X0, bx0); x <= Math.min(BX1 - 1, bx0 + 15); x++) for (int z = f.bz; z <= f.bz + 15; z++) {
            if (z < BZ0 || z > BZ1) continue;
            for (int y = Y0 + 3; y <= Y1; y++) {
                BlockData here = f.get(x, y, z), under = f.get(x, y - 1, z);
                if (here == null || !here.getMaterial().isAir() || under == null || !under.getMaterial().isOccluding()) continue;
                int h = 1; while (h < 40 && f.air(x, y + h, z)) h++;
                if (h < 2 || h >= 40) { y += h; continue; }                    // (a crawl space; the Pit's own shaft)
                long hs = WorldGen.hash(SEED, x * 31 + y, z * 17 - y, 400);
                int r = (int) Math.floorMod(hs, 1000);
                // the floor: cracked, patched, here and there a gilded stone
                if (under.matches(PBB)) { if (r < 90) f.set(x, y - 1, z, CPBB); else if (r < 112) f.set(x, y - 1, z, BLACKSTONE); else if (r < 118) f.set(x, y - 1, z, GILDED); }
                else if (under.matches(NBRICK) && r < 80) f.set(x, y - 1, z, CRNB);
                // the ceiling: a light on a chain where there's the height for it
                BlockData roof = f.get(x, y + h, z);
                if (roof != null && roof.getMaterial().isOccluding() && plain(roof)) {
                    int r2 = (int) Math.floorMod(hs >> 12, 1000);
                    if (h >= 9 && r2 < 16) { int len = 2 + (int) Math.floorMod(hs >> 24, 3); for (int i = 1; i <= len; i++) f.set(x, y + h - i, z, CHAIN); f.set(x, y + h - len - 1, z, LANTERN_HANG); }
                    else if (h >= 5 && r2 < 22) { f.set(x, y + h - 1, z, CHAIN); f.set(x, y + h - 2, z, LANTERN_HANG); }
                    else if (h >= 4 && r2 >= 990) f.set(x, y + h - 1, z, LANTERN_HANG);
                }
                // the walls: a soul torch at eye height, now and then a banner higher up
                if (h >= 3) {
                    int r3 = (int) Math.floorMod(hs >> 34, 1000), k = (int) Math.floorMod(hs >> 44, 4);
                    for (int t = 0; t < 4; t++) { BlockData c = f.get(x + side[(k + t) & 3][0], y + 1, z + side[(k + t) & 3][1]); if (c != null && plain(c)) { k = (k + t) & 3; break; } }      // whichever wall this spot stands against
                    BlockData wl = f.get(x + side[k][0], y + 1, z + side[k][1]), eye = f.get(x, y + 1, z);
                    if (r3 < 45 && eye != null && eye.getMaterial().isAir() && wl != null && plain(wl) && wl.getMaterial() != Material.CHISELED_POLISHED_BLACKSTONE)
                        f.set(x, y + 1, z, b("soul_wall_torch[facing=" + face[k] + "]"));
                    else if (h >= 5 && r3 >= 975) {
                        BlockData w3 = f.get(x + side[k][0], y + 3, z + side[k][1]), a3 = f.get(x, y + 3, z);
                        if (a3 != null && a3.getMaterial().isAir() && w3 != null && plain(w3)) f.set(x, y + 3, z, b((r3 % 2 == 0 ? "black" : "red") + "_wall_banner[facing=" + face[k] + "]"));
                    }
                }
                y += h;
            }
        }
    }

    private static BlockData wall(int x, int y, int z) {
        int r = ri(x * 7 + y * 13, z * 3 + y, 200, 20);
        return r < 2 ? CPBB : r < 5 ? BLACKSTONE : r == 5 ? PBLACK : y % 8 == 3 && r == 6 ? GILDED : PBB;
    }

    // ------------------------------------------------------------------ the outside: the forecourt and the great wall

    static final int WALL_X = X1 + 11;                 // the great wall's face (it looks east, at the Infernal)
    static final int COURT_W = 66, COURT_L = 74;      // the forecourt: half its width along the wall, how far it reaches out to the cavern
    private static int courtRoof(int x, int z) {
        double a = (z - MZ) / (double) COURT_W, b2 = (x - WALL_X) / (double) COURT_L;
        return FLOOR + 44 - (int) Math.round(12 * a * a + 6 * b2 * b2);
    }
    private static boolean inCourt(int x, int z) {
        double a = (z - MZ) / (double) COURT_W, b2 = (x - WALL_X) / (double) COURT_L;
        return x > WALL_X && a * a * a * a + b2 * b2 < 1;
    }

    /** THE FORECOURT AND THE GREAT WALL: the rock between the cavern and the prison is opened into a hall, and the prison shows
     *  it a built face: a battered plinth, buttresses crowned with horns, lit lancets, courses of chiseled stone, a horned gate. */
    private static void forecourt(Buf f) {
        if (!f.touches(WALL_X - 3, MZ - COURT_W - 4, WALL_X + COURT_L + 2, MZ + COURT_W + 4)) return;
        // the hall (left alone where the cavern or its fringe is already open)
        for (int x = Math.max(WALL_X + 1, (f.bx - f.sx)); x <= Math.min(WALL_X + COURT_L, (f.bx - f.sx) + 15); x++) for (int z = Math.max(MZ - COURT_W, f.bz); z <= Math.min(MZ + COURT_W, f.bz + 15); z++) {
            if (!inCourt(x, z)) continue;
            int c = courtRoof(x, z);
            if (!f.air(x, FLOOR + 4, z)) {
                f.set(x, FLOOR - 2, z, BLACKSTONE); f.set(x, FLOOR - 1, z, BLACKSTONE);
                int dz = Math.abs(z - MZ), r = ri(x, z, 300, 12);
                f.set(x, FLOOR, z, dz <= 9 ? ((x + z) % 2 == 0 ? PBB : PBLACK) : r == 0 ? GILDED : r < 3 ? CPBB : r < 7 ? BLACKSTONE : Infernal.NETHERRACK);
                for (int y = FLOOR + 1; y < c; y++) f.set(x, y, z, AIR);
                if (dz > 12 && r == 11 && ri(x, z, 301, 3) == 0) f.set(x, FLOOR + 1, z, Infernal.FIRE);
            }
            if (!f.air(x, c, z) || f.get(x, c, z) == null) for (int y = c; y <= c + 2; y++) if (f.get(x, y, z) == null || !f.air(x, y, z)) f.set(x, y, z, (x + y + z) % 7 == 0 ? PBASALT : y == c && ri(x, z, 302, 31) == 0 ? Infernal.SHROOM : BLACKSTONE);
            // fangs of basalt from the roof, lights on chains
            int h3 = ri(x, z, 303, 90);
            if (h3 < 3 && Math.abs(z - MZ) > 6) for (int i = 1; i <= 2 + h3 * 2; i++) f.soft(x, c - i, z, PBASALT);
            else if (h3 == 5 && Math.abs(z - MZ) > 6) { int len = 3 + ri(x, z, 304, 6); for (int i = 1; i <= len; i++) f.soft(x, c - i, z, CHAIN); f.soft(x, c - len - 1, z, LANTERN_HANG); }
        }
        // the wall
        for (int z = Math.max(MZ - COURT_W - 2, f.bz); z <= Math.min(MZ + COURT_W + 2, f.bz + 15); z++) {
            int dz = Math.abs(z - MZ), c = courtRoof(WALL_X + 1, Math.max(MZ - COURT_W, Math.min(MZ + COURT_W, z)));
            int bay = Math.floorMod(z - MZ + 7, 14) - 7;                     // -7..6 across a bay; a buttress stands on 0
            boolean butt = Math.abs(bay) <= 1 && dz > 10, gate = dz <= 8;
            for (int y = FLOOR - 2; y <= c + 2; y++) {
                int up = y - FLOOR;
                for (int x = WALL_X - 2; x <= WALL_X; x++) f.set(x, y, z, up % 9 == 8 ? (z % 2 == 0 ? CHISEL : PBB) : up % 9 == 0 ? RNBRICK : wall(x, y, z));
                // the battered plinth and the buttresses stand out of it
                int out = up <= 2 ? 2 : up <= 5 ? 1 : 0;
                if (butt) out = Math.max(out, up <= c - FLOOR - 12 ? (Math.abs(bay) == 0 ? 3 : 2) : up <= c - FLOOR - 6 ? (Math.abs(bay) == 0 ? 2 : 1) : Math.abs(bay) == 0 ? 1 : 0);
                if (gate) out = Math.max(out, dz >= 6 ? 2 : 0);
                for (int o = 1; o <= out; o++) if (y < c) f.set(WALL_X + o, y, z, butt && Math.abs(bay) == 0 && o == out ? (up % 6 == 5 ? GILDED : PBASALT) : up <= 2 ? PBLACK : butt ? (up % 9 == 8 ? CHISEL : PBB) : NBRICK);
            }
            // lancets between the buttresses: red glass with a light behind, two tiers
            if (!butt && !gate && Math.abs(bay) >= 3 && Math.abs(bay) <= 4) for (int tier = 0; tier < 2; tier++) {
                int y0 = FLOOR + 9 + tier * 13;
                if (y0 + 7 >= c - 2) continue;
                for (int y = y0; y <= y0 + 6; y++) { f.set(WALL_X, y, z, b("red_stained_glass")); f.set(WALL_X - 1, y, z, y % 3 == 0 ? Infernal.SHROOM : MAGMA); }
                f.set(WALL_X + 1, y0 - 1, z, Infernal.stairTop("nether_brick", "west")); f.set(WALL_X, y0 + 7, z, CHISEL);
            }
            // a horn on every buttress, curling out over the court
            if (butt && bay == 0) {
                int hy = c - 10;
                for (int i = 0; i <= 7; i++) { int ox = 2 + (int) Math.round(5 * Math.sin(i / 7.0 * 1.3)), oy = hy + (i * i) / 8; for (int xx = WALL_X + 1; xx <= WALL_X + ox; xx++) if (i < 2) f.set(xx, oy, z, PBLACK); f.set(WALL_X + ox, oy, z, i >= 6 ? BONE : i % 3 == 0 ? GILDED : PBLACK); if (i > 0) f.set(WALL_X + ox, oy - 1, z, i >= 6 ? BONE : PBLACK); }
                f.set(WALL_X + 3, FLOOR + 3, z, Infernal.NETHERRACK); f.set(WALL_X + 3, FLOOR + 4, z, Infernal.FIRE);      // and a fire at its foot
            }
        }
        // THE GATE: a horned arch round the way in, a skull over it, banners either side
        if (f.touches(WALL_X - 1, MZ - 16, WALL_X + 8, MZ + 16)) {
            int gy = DECK;
            for (int s = -1; s <= 1; s += 2) {
                for (int y = FLOOR + 1; y <= gy + 14; y++) for (int x = WALL_X + 1; x <= WALL_X + 3; x++) for (int dz = 6; dz <= 8; dz++) f.set(x, y, MZ + s * dz, y % 5 == 0 ? CHISEL : dz == 7 && x == WALL_X + 3 ? (y % 5 == 2 ? GILDED : PBASALT) : PBB);
                for (int i = 0; i <= 12; i++) {                              // the gate's two great horns
                    int dz = 7 + (int) Math.round(7 * Math.sin(i / 12.0 * 1.45)), y = gy + 14 + i - (i > 8 ? (i - 8) : 0) / 2;
                    for (int x = WALL_X + 1; x <= WALL_X + (i < 9 ? 3 : 2); x++) { f.set(x, y, MZ + s * dz, i >= 10 ? BONE : i % 4 == 0 ? GILDED : PBLACK); f.set(x, y - 1, MZ + s * dz, i >= 10 ? BONE : PBLACK); f.set(x, y, MZ + s * (dz - 1), i >= 10 ? BONE : PBLACK); }
                }
                for (int y = gy + 4; y <= gy + 9; y++) f.set(WALL_X + 4, y, MZ + s * 7, b("black_wall_banner[facing=east]"));
                f.set(WALL_X + 4, gy + 2, MZ + s * 7, b("soul_wall_torch[facing=east]"));
            }
            for (int dz = -8; dz <= 8; dz++) for (int y = gy + 10; y <= gy + 14; y++) for (int x = WALL_X + 1; x <= WALL_X + 3; x++) f.set(x, y, MZ + dz, y == gy + 12 ? (Math.abs(dz) % 2 == 0 ? CHISEL : GILDED) : y == gy + 10 && Math.abs(dz) <= 4 ? RNBRICK : PBB);
            for (int dz = -2; dz <= 2; dz++) for (int y = gy + 15; y <= gy + 19; y++) { boolean eye = Math.abs(dz) == 1 && y == gy + 17, on = Math.abs(dz) <= 1 || y <= gy + 18 && y >= gy + 16; if (on) for (int x = WALL_X + 1; x <= WALL_X + 2; x++) f.set(x, y, MZ + dz, eye && x == WALL_X + 2 ? Infernal.SHROOM : BONE); }
            for (int dz = -1; dz <= 1; dz++) f.set(WALL_X + 3, gy + 14, MZ + dz, b("pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]"));
        }
    }

    /** One slice of the causeway across the forecourt: a paved deck with a parapet, lights on posts, piers with pointed arches between. */
    private static void openWay(Buf f, int x, int k, int fy, boolean rib) {
        int m8 = Math.floorMod(x, 8), near = Math.min(m8, 8 - m8);                  // 0 on a pier
        for (int z = MZ - 4; z <= MZ + 4; z++) {
            boolean side = Math.abs(z - MZ) == 4;
            int low = rib ? FLOOR - 1 : fy - 2 - Math.max(0, 3 - near) * 2;       // the arch: deep by the pier, shallow at its crown
            if (side) low = Math.min(low, rib ? FLOOR - 1 : fy - 3 - Math.max(0, 3 - near) * 2);
            for (int y = Math.min(low, fy - 2); y < fy; y++) f.set(x, y, z, rib ? (side ? (y % 4 == 0 ? CHISEL : PBASALT) : NBRICK) : y >= fy - 2 ? PBB : NBRICK);
            f.set(x, fy, z, !side && k > 0 && k <= STAIR_LEN ? Infernal.stair(Math.abs(z - MZ) <= 1 ? "red_nether_brick" : "polished_blackstone_brick", "west") : Math.abs(z - MZ) <= 1 ? RNBRICK : side ? PBLACK : PBB);
            for (int y = fy + 1; y <= fy + 9; y++) f.set(x, y, z, AIR);
            if (side) {
                f.set(x, fy + 1, z, rib ? CHISEL : NBRICK);
                if (rib) { f.set(x, fy + 2, z, post("nether_brick")); f.set(x, fy + 3, z, post("nether_brick")); f.set(x, fy + 4, z, b("soul_lantern[hanging=false,waterlogged=false]")); }
                else if (m8 == 4) f.set(x, fy + 2, z, Infernal.slab("nether_brick", false));
            }
        }
        if (rib) for (int s = -1; s <= 1; s += 2) {                                // each pier's buttress, with a tooth of bone
            for (int y = FLOOR - 1; y <= fy - 1; y++) f.set(x, y, MZ + s * 5, y >= fy - 3 ? PBB : PBASALT);
            f.set(x, fy, MZ + s * 5, Infernal.slab("polished_blackstone_brick", false));
            for (int y = FLOOR - 1; y <= FLOOR + 2; y++) f.set(x, y, MZ + s * 6, PBLACK);
        }
    }

    /** The way in: from the gatehouse on the Infernal's floor, twenty-one steps west and UP to the deck, then a ribbed corridor to the terrace. */
    private static void stair(Buf f) {
        for (int x = Math.max(X1 + 1, (f.bx - f.sx)); x <= Math.min(HX - 8, (f.bx - f.sx) + 15); x++) {
            if (x == HX - 8) {                               // the doorway in the gatehouse's west wall
                for (int z = MZ - 2; z <= MZ + 2; z++) { f.set(x, FLOOR, z, Math.abs(z - MZ) <= 1 ? RNBRICK : PBB); for (int y = FLOOR + 1; y <= FLOOR + 4; y++) f.set(x, y, z, AIR); }
                continue;
            }
            int k = HX - 8 - x, fy = stairY(x), top = fy + 8;
            boolean rib = Math.floorMod(x, 8) == 0;
            if (x > WALL_X + 2) { openWay(f, x, k, fy, rib); continue; }      // across the forecourt it's an open causeway on arches; only through the wall is it a tunnel
            for (int z = MZ - 4; z <= MZ + 4; z++) {
                boolean side = Math.abs(z - MZ) == 4;
                for (int y = FLOOR - 1; y < fy - 2; y++) f.set(x, y, z, side || rib ? PBASALT : NBRICK);        // the ramp stands on masonry, not on air
                for (int y = fy - 2; y <= top + 1; y++) {
                    BlockData bd;
                    if (side || y > top) bd = rib ? (y % 4 == 0 ? CHISEL : PBASALT) : y == fy + 4 ? CNB : (y + x) % 7 == 0 ? CRNB : NBRICK;
                    else if (y < fy) bd = PBB;
                    else if (y == fy) bd = k > 0 && k <= STAIR_LEN ? Infernal.stair(Math.abs(z - MZ) <= 1 ? "red_nether_brick" : "polished_blackstone_brick", "west") : Math.abs(z - MZ) <= 1 ? RNBRICK : PBB;
                    else bd = AIR;
                    f.set(x, y, z, bd);
                }
                if (rib && Math.abs(z - MZ) == 3) for (int y = fy + 1; y <= top; y++) f.set(x, y, z, y == top ? stairTop("nether_brick", z < MZ ? "south" : "north") : y == fy + 1 ? PBB : post("nether_brick"));
            }
            if (Math.floorMod(x, 8) == 4) { f.set(x, top, MZ, CHAIN); f.set(x, top - 1, MZ, LANTERN_HANG); }
            if (Math.floorMod(x, 16) == 12) { f.set(x, fy + 3, MZ - 4, CRYING); f.set(x, fy + 3, MZ + 4, CRYING); f.set(x, fy + 2, MZ - 4, GILDED); f.set(x, fy + 2, MZ + 4, GILDED); }
        }
    }

    /** The lake's cavern (east of the prison's face). */
    /** The land's height east of the lava: the deck's level by the terrace, falling in one long slope to the Infernal's floor. */
    static double landY(int x) {
        if (Infernal.linked()) { double t = Math.max(0, Math.min(1, (x - 172) / 78.0)); t = t * t * (3 - 2 * t); return DECK - (DECK - FLOOR) * t; }   // (the old layout)
        double t = Math.max(0, Math.min(1, (x - 172) / 50.0)); t = t * t * (3 - 2 * t); return DECK - (DECK - ModernPortal.PAD_TOP) * t;      // down to the portal's pad
    }
    /** The Modern Portal's ground at the east end (no pillars, chains or stalactites over it). */
    static boolean portalPad(int x, int z) { return !Infernal.linked() && x >= ModernPortal.NX - 4 && z >= ModernPortal.NZ - 4 && z <= ModernPortal.NZ + ModernPortal.SZ + 3; }
    static int shoreX(int z) { return Math.abs(z - MZ) <= 22 ? SHORE : SHORE - 4 + (int) (12 * vn(z / 19.0, 3.3, 220)); }

    private static void cavern(Buf f, int pxs) {
        for (int x = Math.max(BX1 - 4, (f.bx - f.sx)); x <= Math.min(CE + 5, (f.bx - f.sx) + 15); x++) for (int z = Math.max(Z0 - 3, f.bz); z <= Math.min(Z1 + 3, f.bz + 15); z++) {
            if (!open(x, z)) {
                // the cavern's own wall: dark rock four blocks thick, not the bare netherrack behind it. NONE at the east end where the
                // Infernal's cavern is: the two are one open space there
                boolean near = false;
                for (int dx = -4; dx <= 4 && !near; dx += 2) for (int dz = -4; dz <= 4; dz += 2) if (open(x + dx, z + dz)) { near = true; break; }
                // 2.0 (owner): NO DOME. Out on its own the shell stood in the open Nether like a dome: only a low rim holds the lava in
                int rimTop = Infernal.linked() ? Y1 + 3 : LAKE + 2;
                if (near && x > BX1 && (x <= CE || Infernal.out(x + pxs, z) >= 1)) for (int y = Y0 - 2; y <= rimTop; y++) f.set(x, y, z, cliff(x, y, z));
                continue;
            }
            int top = Y1 - (int) (3 * vn(x / 13.0, z / 13.0, 212));
            if (Infernal.linked()) for (int y = top + 1; y <= Y1 + 3; y++) f.set(x, y, z, cliff(x, y, z));
            double st = vn(x / 4.0, z / 4.0, 213);
            int dzm = Math.abs(z - MZ);
            if (x >= shoreX(z)) {
                // THE SHORE: land, and the path down its middle
                double hr = landY(x) + (dzm > 7 && x > 176 && x < CE - 14 ? (vn(x / 9.0, z / 9.0, 221) - 0.5) * 3.2 : 0);
                int g = (int) Math.floor(hr + 1e-6);
                for (int y = Y0 - 3; y < g; y++) f.set(x, y, z, cliff(x, y, z));
                boolean path = dzm <= 4;
                int r = ri(x, z, 222, 12);
                f.set(x, g, z, path ? (dzm <= 1 ? RNBRICK : dzm == 4 ? PBLACK : (x + z) % 5 == 0 ? CPBB : PBB) : r == 0 ? GILDED : r < 3 ? BLACKSTONE : r < 5 ? SOUL_SOIL : r < 8 ? NETHERRACK : NYLIUM);
                for (int y = g + 1; y <= top; y++) f.set(x, y, z, AIR);
                if (path && dzm <= 3 && hr - g >= 0.5) f.set(x, g + 1, z, Infernal.slab(dzm <= 1 ? "red_nether_brick" : "polished_blackstone_brick", false));      // half steps: the slope is walked, never jumped
                if (!path && dzm > 9) { if (r == 7 && ri(x, z, 223, 3) == 0) f.set(x, g + 1, z, FIRE); else if (r == 4 && ri(x, z, 223, 4) == 0) f.set(x, g + 1, z, SOUL_FIRE); }
                // what lies about the shore: broken columns, braziers, bones, the dead's heads on stakes
                if (dzm > 11 && x > SHORE + 2) {
                    int d2 = ri(x, z, 230, 260);
                    if (d2 == 0) { int hh = 3 + ri(x, z, 231, 8); for (int i = 1; i <= hh; i++) f.set(x, g + i, z, i == hh && hh % 2 == 0 ? CHISEL : i % 4 == 0 ? GILDED : PBASALT); }
                    else if (d2 == 1) { f.set(x, g + 1, z, PBB); f.set(x, g + 2, z, NETHERRACK); f.set(x, g + 3, z, FIRE); }
                    else if (d2 == 2) { int hh = 2 + ri(x, z, 232, 5); for (int i = 1; i <= hh; i++) f.set(x, g + i, z, BONE); f.set(x, g + hh + 1, z, b("pointed_dripstone[thickness=tip,vertical_direction=up,waterlogged=false]")); }
                    else if (d2 == 3) { f.set(x, g + 1, z, post("nether_brick")); f.set(x, g + 2, z, post("nether_brick")); f.set(x, g + 3, z, b("wither_skeleton_skull[rotation=" + ri(x, z, 233, 16) + "]")); }
                    else if (d2 == 4) { f.set(x, g + 1, z, b("bone_block[axis=x]")); }
                    else if (d2 == 5) { f.set(x, g, z, MAGMA); }
                }
                if (x == shoreX(z) && dzm > 22) { f.set(x, g, z, PBLACK); if (Math.floorMod(z, 9) == 0) { f.set(x, g + 1, z, PBASALT); f.set(x, g + 2, z, CHISEL); f.set(x, g + 3, z, b("soul_lantern[hanging=false,waterlogged=false]")); } }
                // lights on chains over the path
                if (Infernal.linked() && dzm == 0 && Math.floorMod(x, 12) == 6 && !portalPad(x - 6, z)) { int len = 8 + ri(x, z, 234, 10); for (int i = 0; i < len; i++) f.set(x, top - i, z, CHAIN); f.set(x, top - len, z, LANTERN_HANG); }
                if (dzm == 6 && Math.floorMod(x, 8) == 0) { f.set(x, g + 1, z, PBB); f.set(x, g + 2, z, post("nether_brick")); f.set(x, g + 3, z, b("soul_lantern[hanging=false,waterlogged=false]")); }
                // pillars to the ceiling down both sides of the path
            } else {
                for (int y = Y0; y <= top; y++) f.set(x, y, z, y <= LAKE ? LAVA_B : AIR);
                f.set(x, Y0 - 1, z, MAGMA); f.set(x, Y0 - 2, z, BLACKSTONE); f.set(x, Y0 - 3, z, BLACKSTONE);      // the lake's bed
                double bs = vn(x / 6.0, z / 6.0, 215);
                if (bs > 0.9 && dzm > 8) for (int y = Y0; y <= LAKE + (int) ((bs - 0.9) * 120); y++) f.set(x, y, z, (x + z) % 2 == 0 ? BASALT : PBASALT);
                if (Infernal.linked() && ri(x, z, 214, 1100) == 0 && dzm > (x < 48 ? 32 : 12) && x > 16 && cave(x, z, -8)) { f.set(x, top + 1, z, LAVA_B); for (int y = top; y > LAKE; y--) if (f.air(x, y, z)) f.set(x, y, z, b("lava[level=8]")); }
            }
            if (Infernal.linked() && st > 0.9 && !portalPad(x, z)) { int len = (int) ((st - 0.9) * 90); for (int y = top; y >= top - len; y--) f.set(x, y, z, y < top - len + 2 ? BASALT : BLACKSTONE); }
        }
        // the path's pillars: a stepped foot, a banded shaft, a head that meets the roof
        for (int px = SHORE + 13; px <= CE - 6; px += 16) for (int s = -1; s <= 1; s += 2) {
            int pz = MZ + s * 9;
            if (!f.touches(px - 2, pz - 2, px + 2, pz + 2) || !open(px, pz) || portalPad(px - 4, pz)) continue;
            int g = (int) Math.floor(landY(px)) - 2, top = Y1 + 1;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int m = Math.abs(dx) + Math.abs(dz), cheb = Math.max(Math.abs(dx), Math.abs(dz));
                for (int y = g; y <= top; y++) {
                    int up = y - g - 2, down = top - y;
                    boolean on = m <= 1 || up <= 2 && cheb <= 2 || up <= 4 && cheb <= 1 || down <= 3 && cheb <= 2 || down <= 6 && cheb <= 1;
                    if (on) f.set(px + dx, y, pz + dz, m == 0 ? (up % 16 == 9 ? Infernal.SHROOM : PBASALT) : up <= 2 || down <= 3 ? PBB : up % 8 == 6 ? CHISEL : up % 8 == 7 ? GILDED : m == 1 ? PBASALT : PBLACK);
                }
            }
        }
    }

    private static boolean open(int x, int z) {
        if (x <= BX1 || x > CE || z < Z0 + 2 || z > Z1 - 2) return false;
        int jx = (int) (4 * vn(z / 9.0, x / 31.0, 210)), jz = (int) (4 * vn(x / 9.0, z / 31.0, 211));
        return !(z < Z0 + 2 + jz || z > Z1 - 2 - jz || Math.hypot(x, z - RZ) > CVR - jx - jz);
    }

    /** The cavern's rock: blackstone in drifts of basalt, a seam of netherrack here and there. */
    private static BlockData cliff(int x, int y, int z) {
        double n = vn(x / 7.0 + y / 9.0, z / 7.0 - y / 11.0, 216);
        int r = ri(x * 3 + y, z * 5 - y, 217, 12);
        double v = vn(x / 5.0 + y / 23.0, z / 5.0 - y / 19.0, 218);                    // seams of fire running through the rock
        if (Math.abs(v - 0.5) < 0.011) return r == 0 ? CRYING : r == 1 ? Infernal.SHROOM : MAGMA;
        return n > 0.8 ? NETHERRACK : n < 0.3 ? (r == 0 ? PBASALT : BASALT) : r == 0 ? GILDED : r < 3 ? BASALT : BLACKSTONE;
    }

    /** The prison's solid mass, and its face over the lake. */
    private static void mass(Buf f) {
        if (!f.touches(BX0, Z0 - 2, BX1 + 3, Z1 + 2)) return;
        for (int x = Math.max(BX0, (f.bx - f.sx)); x <= Math.min(BX1 + 3, (f.bx - f.sx) + 15); x++) for (int z = Math.max(Z0 - 2, f.bz); z <= Math.min(Z1 + 2, f.bz + 15); z++) {
            int o = x - BX1;
            boolean body = z >= BZ0 && z <= BZ1;
            if (!body && o < -5) continue;                   // beyond the prison's own body its FACE carries on, six thick, across the whole cavern: no bare rock beside it
            boolean butt = Math.floorMod(z, 12) < 3 && Math.abs(z - MZ) > 54;
            for (int y = Y0 - 2; y <= Y1 + (body ? 0 : 3); y++) {
                if (o <= 0) f.set(x, y, z, o == 0 ? (Math.floorMod(z, 12) == 6 ? PBASALT : y % 11 == 0 ? CHISEL : ri(z + y, x, 220, 23) == 0 ? CRYING : Math.floorMod(z, 24) == 12 && y > 30 && y < 96 && (y % 11 > 2) && Math.abs(z - MZ) > 60 ? b("red_stained_glass") : wall(x, y, z))
                        : o == -1 && Math.floorMod(z, 24) == 12 && y > 30 && y < 96 && Math.abs(z - MZ) > 60 ? SHROOM : wall(x, y, z));       // tall lit slits between the buttresses
                else if (butt && o <= (y < 34 ? 3 : y < 62 ? 2 : 1) && y <= 92) f.set(x, y, z, y % 6 == 0 ? CHISEL : PBASALT);
            }
        }
    }

    // the prison's sign: a black piglin's face on red, tusks of gold (banners can't carry a pattern in generated blocks, so these are built)
    private static final String[] PIGLIN = {
            "#.......#",
            "##.....##",
            "#########",
            "#########",
            "##.###.##",
            "#########",
            "##.###.##",
            "g#.###.#g",
            "g#######g",
            ".#######."};

    /** Four great banners on the prison's face over the lake, each hung from a beam across two buttresses. */
    private static void banners(Buf f) {
        for (int zc : new int[]{MZ - 110, MZ - 62, MZ + 62, MZ + 110}) {
            if (!f.touches(BX1 + 1, zc - 8, BX1 + 5, zc + 8)) continue;
            int x = BX1 + 4, top = DECK + 40;
            BlockData red = b("red_concrete"), black = b("black_concrete"), gold = GILDED, dark = b("red_nether_bricks");
            for (int dz = -7; dz <= 7; dz++) { for (int o = 1; o <= 4; o++) f.set(BX1 + o, top + 1, zc + dz, Math.abs(dz) == 7 ? CHISEL : PBASALT); if (Math.abs(dz) == 7) for (int o = 1; o <= 4; o++) f.set(BX1 + o, top + 2, zc + dz, o == 4 ? BONE : PBLACK); }
            for (int dz = -6; dz <= 6; dz++) for (int r = 0; r <= 27; r++) {
                int a = Math.abs(dz);
                if (r > 21 && a < r - 21) continue;                         // a swallow tail
                BlockData bd = a == 6 || r == 0 || r == 27 || (r > 21 && a == r - 21) ? gold : r % 9 == 8 && a < 6 ? dark : red;
                int pr = r - 5, pc = dz + 4;                                // the face: 9 x 10, from row 5
                if (pr >= 0 && pr < PIGLIN.length && pc >= 0 && pc < 9) { char ch = PIGLIN[pr].charAt(pc); bd = ch == '#' ? black : ch == 'g' ? gold : red; }
                f.set(x, top - r, zc + dz, bd);
            }
        }
    }

    /** THE GREAT HALL: the one way in. From the skull's throat straight to the Pit, thirteen wide and vaulted, no gate in it
     *  (it is cut through where the airlock, the scanner hall and the lava curtain stood; their side rooms still open off it). */
    private static void greatHall(Buf f) {
        int hx0 = PX1 + 7, hx1 = BX1;                         // (the last six blocks to the Pit are its own arch through the cells)
        if (!f.touches(hx0 - 1, MZ - 8, hx1 + 1, MZ + 8)) return;
        for (int x = Math.max(hx0, (f.bx - f.sx)); x <= Math.min(hx1, (f.bx - f.sx) + 15); x++) {
            boolean rib = Math.floorMod(x, 8) == 0;
            for (int z = MZ - 7; z <= MZ + 7; z++) {
                int az = Math.abs(z - MZ);
                if (az == 7) {                                // its walls: left open wherever a room or passage already opens off it
                    for (int y = DECK + 1; y <= DECK + 8; y++) { BlockData d = f.get(x, y, z); if (d != null && d.getMaterial().isOccluding()) f.set(x, y, z, rib ? (y % 4 == 0 ? CHISEL : PBASALT) : y == DECK + 1 ? PBB : y == DECK + 5 ? CNB : wall(x, y, z)); }
                    continue;
                }
                int ph = Math.floorMod(x, 12), tri = ph < 6 ? ph : 12 - ph, top = DECK + 8 - (az * az) / 12;
                f.set(x, DECK, z, az == 0 ? (ph == 6 ? GILDED : RNBRICK) : az == 1 ? RNBRICK : (tri + az) % 4 == 0 ? CHISEL : az == 6 ? PBB : (tri + az) % 2 == 0 ? PBLACK : PBB);
                f.set(x, DECK - 1, z, PBB);
                for (int y = DECK + 1; y <= top; y++) f.set(x, y, z, AIR);
                BlockData up = f.get(x, top + 1, z);
                if (up == null || up.getMaterial().isOccluding() || up.getMaterial().isAir() && top < DECK + 8) f.set(x, top + 1, z, rib ? PBASALT : az == 0 && Math.floorMod(x, 8) == 4 ? SHROOM : NBRICK);
                // (no posts on the floor along the walls: one stood in front of every door that fell on a rib. The ribs spring from brackets up at the vault instead)
                if (rib && az == 6) { f.set(x, top, z, stairTop("nether_brick", z < MZ ? "south" : "north")); f.set(x, top - 1, z, post("nether_brick")); }
                if (az == 0 && Math.floorMod(x, 8) == 4) { f.set(x, top, z, CHAIN); f.set(x, top - 1, z, CHAIN); f.set(x, top - 2, z, LANTERN_HANG); }
                if (az == 5 && Math.floorMod(x, 8) == 4) { f.set(x, top, z, CHAIN); f.set(x, top - 1, z, LANTERN_HANG); }      // the wall lights hang from the vault (they stood on the floor, in doorways too)
            }
        }
    }

    /** THE GALLERY: the broad hallway between the two cell blocks, and the four staff rooms off it with their own hallways. */
    private static void gallery(Buf f) {
        int gx0 = PX1 + DX + 1, gx1 = PX0 - 1;               // from block B's east wall to block A's west wall
        if (!f.touches(gx0 - 2, MZ - 40, gx1 + 2, MZ + 40)) return;
        for (int x = Math.max(gx0, (f.bx - f.sx)); x <= Math.min(gx1, (f.bx - f.sx) + 15); x++) {
            boolean low = x - gx0 < 8 || gx1 - x < 12;        // through the walls of cells it is only a doorway high
            int hgt = low ? 3 : 9;
            boolean rib = Math.floorMod(x, 8) == 0;
            for (int z = MZ - 5; z <= MZ + 5; z++) {
                int az = Math.abs(z - MZ);
                if (az == 5) { if (!low) for (int y = DECK; y <= DECK + hgt + 1; y++) f.set(x, y, z, rib ? (y % 4 == 0 ? CHISEL : PBASALT) : y == DECK + 1 ? PBB : y == DECK + 5 ? CNB : wall(x, y, z)); continue; }
                if (low && az > 3) continue;
                int ph = Math.floorMod(x, 12), tri = ph < 6 ? ph : 12 - ph;
                f.set(x, DECK, z, az == 0 ? (ph == 6 ? GILDED : RNBRICK) : (tri + az) % 4 == 0 ? RNBRICK : az == 4 ? PBB : PBLACK);
                int top = DECK + hgt - (low ? 0 : (az * az) / 6);
                for (int y = DECK + 1; y <= top; y++) f.set(x, y, z, AIR);
                f.set(x, top + 1, z, rib && !low ? PBASALT : az == 0 && Math.floorMod(x, 8) == 4 ? SHROOM : NBRICK);
                if (!low && rib && az == 4) { f.set(x, top, z, stairTop("nether_brick", z < MZ ? "south" : "north")); f.set(x, top - 1, z, post("nether_brick")); }      // brackets at the vault, no posts on the floor (they stood in doorways)
                if (!low && az == 0 && Math.floorMod(x, 8) == 4) { f.set(x, top, z, CHAIN); f.set(x, top - 1, z, CHAIN); f.set(x, top - 2, z, LANTERN_HANG); }
            }
            if (!low && Math.floorMod(x, 16) == 4) for (int s2 = -1; s2 <= 1; s2 += 2) f.set(x, DECK + 4, MZ + s2 * 4, b((Math.floorMod(x, 32) == 4 ? "red" : "black") + "_wall_banner[facing=" + (s2 < 0 ? "south" : "north") + "]"));
        }
        // the staff rooms: each with a hallway to the Gallery, a hallway to its neighbour, and one round the back to the far side
        for (int i = 0; i < GROOMS.length; i++) {
            int[] g = GROOMS[i];
            int x0 = g[0] + 1, z0 = g[1] + 1, x1 = g[2] - 1, z1 = g[3] - 1, xm = (x0 + x1) / 2, zm = (z0 + z1) / 2, sg = i < 2 ? -1 : 1, zin = i < 2 ? z1 : z0, zback = i < 2 ? z0 : z1;
            if (!f.touches(x0 - 6, z0 - 6, x1 + 6, z1 + 6)) continue;
            room(f, x0, z0, x1, z1, DECK, 7, i % 2 == 0 ? PBLACK : b("crimson_planks"), i == 3 ? b("polished_basalt[axis=y]") : NBRICK);
            dress(f, x0, z0, x1, z1, DECK, 7);
            for (int x = xm - 1; x <= xm + 1; x++) for (int z = MZ + sg * 5; z != zin + sg; z += sg) { f.set(x, DECK, z, x == xm ? RNBRICK : PBB); for (int y = DECK + 1; y <= DECK + 3; y++) f.set(x, y, z, AIR); f.set(x, DECK + 4, z, CHISEL); }     // to the Gallery
            for (int z = zm - 1; z <= zm + 1; z++) for (int x = x1 + 1; x <= x1 + 5 && i % 2 == 0; x++) { f.set(x, DECK, z, PBB); for (int y = DECK + 1; y <= DECK + 3; y++) f.set(x, y, z, AIR); }                                   // to its neighbour
            for (int a = -8; a <= 8; a += 8) for (int c = -6; c <= 6; c += 6) f.set(xm + a, DECK + 7, zm + c, LANTERN_HANG);
            switch (GROOM_NAME[i]) {
                case "kitchen" -> {
                    for (int x = x0; x <= x1; x++) if (Math.abs(x - xm) > 2) { f.set(x, DECK + 1, zback, x % 3 == 0 ? b("smoker[facing=south,lit=false]") : x % 3 == 1 ? b("cauldron") : b("barrel[facing=up,open=false]")); if (x % 3 == 2) f.set(x, DECK + 2, zback, b("red_candle[candles=2,lit=true]")); }
                    for (int x = xm - 6; x <= xm + 6; x++) for (int z = zm - 1; z <= zm; z++) f.set(x, DECK + 1, z, slab("polished_blackstone", true));
                    for (int x = xm - 6; x <= xm + 6; x += 3) f.set(x, DECK + 2, zm, b("black_candle[candles=3,lit=true]"));
                    for (int x = xm - 2; x <= xm + 2; x++) { f.set(x, DECK + 6, zm - 1, NBRICK); f.set(x, DECK + 6, zm, NBRICK); f.set(x, DECK + 5, zm - 1, x % 2 == 0 ? CHAIN : AIR); }
                    f.set(x0, DECK + 1, zm, b("soul_campfire[lit=true]")); f.set(x1, DECK + 1, zm, b("soul_campfire[lit=true]")); f.set(x0, DECK + 1, zm + 2, b("hay_block[axis=y]")); f.set(x1, DECK + 1, zm - 2, b("composter"));
                }
                case "records" -> {
                    for (int x = x0 + 2; x <= x1 - 2; x += 4) for (int z = z0 + 2; z <= z1 - 5; z++) for (int y = 1; y <= 4; y++) if (Math.abs(x - xm) > 1) f.set(x, DECK + y, z, shelf(x, y, z));
                    for (int x = xm - 2; x <= xm + 2; x++) f.set(x, DECK + 1, zin + sg * 3, slab("crimson", true));
                    f.set(xm, DECK + 2, zin + sg * 3, b("red_candle[candles=1,lit=true]")); f.set(xm - 3, DECK + 1, zin + sg * 3, b("lectern[facing=south,has_book=false]")); f.set(xm + 3, DECK + 1, zin + sg * 3, b("cartography_table"));
                    for (int z = z0; z <= z1; z += 4) { f.set(x0, DECK + 1, z, b("barrel[facing=up,open=false]")); f.set(x1, DECK + 1, z, b("barrel[facing=up,open=false]")); }
                }
                case "guardroom" -> {
                    for (int x = x0; x <= x1; x += 3) for (int e = 0; e < 2; e++) { f.set(x, DECK + 1, zback - sg * e, slab("crimson", false)); f.set(x, DECK + 2, zback - sg * e, slab("crimson", true)); }
                    for (int x = xm - 4; x <= xm + 4; x++) for (int z = zm - 1; z <= zm + 1; z++) f.set(x, DECK + 1, z, Math.abs(x - xm) == 4 || z != zm ? slab("crimson", false) : slab("polished_blackstone", true));
                    f.set(xm, DECK + 2, zm, b("red_candle[candles=4,lit=true]"));
                    for (int z = z0 + 2; z <= z1 - 2; z += 4) { f.set(x0, DECK + 1, z, b("grindstone[face=floor,facing=east]")); f.set(x1, DECK + 1, z, b("smithing_table")); f.set(x1, DECK + 1, z + 1, b("target")); }
                }
                default -> {                                               // the laundry: rows of tubs, drying lines of chain
                    for (int x = x0 + 2; x <= x1 - 2; x += 3) for (int z = z0 + 2; z <= z1 - 2; z += 4) { if (Math.abs(x - xm) <= 1) continue; f.set(x, DECK + 1, z, b("cauldron")); f.set(x, DECK + 1, z + 1, b("barrel[facing=up,open=false]")); }
                    for (int z = z0 + 3; z <= z1 - 3; z += 6) for (int x = x0 + 1; x <= x1 - 1; x++) if (Math.abs(x - xm) > 1) f.set(x, DECK + 6, z, b("iron_chain[axis=x]"));
                    for (int z = z0 + 3; z <= z1 - 3; z += 6) for (int x = x0 + 3; x <= x1 - 3; x += 4) if (Math.abs(x - xm) > 1) f.set(x, DECK + 5, z, LANTERN_HANG);
                    for (int z = z0 + 3; z <= z1 - 3; z += 6) for (int x : new int[]{x0 + 1, xm - 2, xm + 2, x1 - 1}) for (int y = DECK + 7; y <= DECK + 12 && !f.solid(x, y, z); y++) f.set(x, y, z, CHAIN);      // each line hangs from the ceiling
                    f.set(x0, DECK + 1, zback, b("soul_campfire[lit=true]")); f.set(x1, DECK + 1, zback, b("soul_campfire[lit=true]"));
                }
            }
        }
        // a back hallway round each pair of rooms, from one end of the Gallery to the other
        for (int sg = -1; sg <= 1; sg += 2) {
            int zb = MZ + sg * 37;
            for (int x = -334; x <= -272; x++) for (int z = zb - 1; z <= zb; z++) { f.set(x, DECK, z, Math.floorMod(x, 4) == 0 ? CPBB : PBB); for (int y = DECK + 1; y <= DECK + 3; y++) f.set(x, y, z, AIR); if (z == zb && Math.floorMod(x, 8) == 4) f.set(x, DECK + 3, z, LANTERN_HANG); }
            for (int xe : new int[]{-334, -272}) for (int x = xe - 1; x <= xe; x++) for (int z = Math.min(MZ + sg * 6, zb); z <= Math.max(MZ + sg * 6, zb); z++) { f.set(x, DECK, z, PBB); for (int y = DECK + 1; y <= DECK + 3; y++) f.set(x, y, z, AIR); }
            for (int xe : new int[]{-335, -273}) for (int z = MZ + sg * 5; z != MZ + sg * 7; z += sg) for (int y = DECK + 1; y <= DECK + 3; y++) { f.set(xe, y, z, AIR); f.set(xe + 1, y, z, AIR); }
            for (int i = 0; i < 2; i++) { int xm = (GROOMS[i][0] + GROOMS[i][2]) / 2, zw = sg < 0 ? GROOMS[i][1] : GROOMS[i + 2][3]; for (int z = Math.min(zw, zb); z <= Math.max(zw, zb); z++) for (int y = DECK + 1; y <= DECK + 2; y++) f.set(xm, y, z, AIR); }     // a back door into each room
        }
    }

    /** Finishes a plain room: pilasters, a plinth course and a cornice in its walls, a border in its floor, beams in its ceiling. Only solid wall is touched, so doors stay doors. */
    private static void dress(Buf f, int x0, int z0, int x1, int z1, int floor, int h) {
        if (!f.touches(x0 - 1, z0 - 1, x1 + 1, z1 + 1)) return;
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean wx = x < x0 || x > x1, wz = z < z0 || z > z1;
            if (wx || wz) {
                int t = wx ? z - z0 : x - x0;
                boolean pil = (wx && wz) || Math.floorMod(t, 4) == 0;
                for (int y = 1; y <= h; y++) {
                    if (!plain(f.get(x, floor + y, z))) continue;
                    f.set(x, floor + y, z, pil ? (y == h ? CHISEL : y == 3 && Math.floorMod(t, 8) == 4 ? SHROOM : PBASALT) : y == 1 ? PBB : y == h ? RNBRICK : y == 2 && Math.floorMod(t, 4) == 2 ? CNB : wall(x, floor + y, z));
                }
            } else {
                boolean edge = x == x0 || x == x1 || z == z0 || z == z1, corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                if (edge && plain(f.get(x, floor, z))) f.set(x, floor, z, corner ? GILDED : PBB);
                if (Math.floorMod(z - z0, 4) == 0 && plain(f.get(x, floor + h + 1, z))) f.set(x, floor + h + 1, z, b("stripped_crimson_hyphae[axis=x]"));
            }
        }
    }

    private static boolean plain(BlockData d) {
        if (d == null) return false;
        Material m = d.getMaterial();
        return m.isOccluding() && m != Material.REDSTONE_LAMP && m != Material.REDSTONE_BLOCK && m != Material.MAGMA_BLOCK && m != Material.SHROOMLIGHT && m != Material.CHEST && m != Material.BARREL;
    }

    private static void room(Buf f, int x0, int z0, int x1, int z1, int floor, int h, BlockData tile, BlockData tile2) {
        if (!f.touches(x0, z0, x1, z1)) return;
        for (int x = Math.max(x0, (f.bx - f.sx)); x <= Math.min(x1, (f.bx - f.sx) + 15); x++) for (int z = Math.max(z0, f.bz); z <= Math.min(z1, f.bz + 15); z++) {
            f.set(x, floor, z, ((x + z) & 1) == 0 ? tile : tile2);
            for (int y = floor + 1; y <= floor + h; y++) f.set(x, y, z, AIR);
        }
    }

    // ------------------------------------------------------------------ THE PIT

    private static void pit(Buf f) {
        if (!f.touches(PX0 - 7, PZ0 - 7, PX1 + 7, PZ1 + 7)) return;
        // the shaft, its lava, and the walks round every tier
        for (int x = Math.max(PX0, (f.bx - f.sx)); x <= Math.min(PX1, (f.bx - f.sx) + 15); x++) for (int z = Math.max(PZ0, f.bz); z <= Math.min(PZ1, f.bz + 15); z++) {
            for (int y = Y0 + 2; y <= PIT_TOP; y++) f.set(x, y, z, y <= PIT_LAKE ? LAVA_B : AIR);
            f.set(x, Y0 + 1, z, MAGMA);
            int d = Math.min(Math.min(x - PX0, PX1 - x), Math.min(z - PZ0, PZ1 - z));
            if (d > 2) { if (ri(x, z, 232, 260) == 0) for (int y = PIT_TOP; y > PIT_TOP - 3 - ri(x, z, 233, 9); y--) f.set(x, y, z, y % 2 == 0 ? BASALT : BLACKSTONE); continue; }
            for (int k = 0; k < TIERS; k++) {
                int ty = T0 + k * PITCH;
                f.set(x, ty, z, d == 2 ? (Math.floorMod(x + z, 5) == 0 ? CHISEL : PBB) : Math.floorMod(x + z, 7) == 0 ? GRATE : ((x + z) & 1) == 0 ? NBRICK : PBLACK);
                if (d == 2) {
                    boolean gap = ty == DECK && (Math.abs(x - PCX) <= 1 || Math.abs(z - MZ) <= 1);      // where the four bridges land
                    boolean corner = (x == PX0 + 2 || x == PX1 - 2) && (z == PZ0 + 2 || z == PZ1 - 2), p = Math.floorMod(x + z, 8) == 0;
                    if (!gap) f.set(x, ty + 1, z, corner || p ? post("nether_brick") : z == PZ0 + 2 || z == PZ1 - 2 ? wallX("nether_brick") : wallZ("nether_brick"));
                    if (p && !gap && k % 2 == 1) f.set(x, ty + 2, z, b("soul_lantern[hanging=false]"));
                    f.set(x, ty - 1, z, stairTop("nether_brick", x == PX0 + 2 ? "west" : x == PX1 - 2 ? "east" : z == PZ0 + 2 ? "north" : "south"));
                }
            }
        }
        // the four walls of cells: each cell five wide (seven deep; four behind the east wall), an iron door with a button beside it
        for (int w = 0; w < 4; w++) {
            int lo = (w < 2 ? PX0 : PZ0) + 4, hi = (w < 2 ? PX1 : PZ1) - 4, D = CDEPTH[w], n = (hi - lo) / CW;
            String bars = w < 2 ? BARS_Z : BARS_X, out = DOOR_FACE[w ^ 1];
            for (int u = lo; u < lo + n * CW + 1 && u <= hi; u++) {
                int cx = w < 2 ? u : w == 2 ? PX0 - 6 : PX1 + 4, cz = w == 0 ? PZ0 - 6 : w == 1 ? PZ1 + 6 : u;
                if (!f.touches(cx - 7, cz - 7, cx + 7, cz + 7)) continue;
                int m = Math.floorMod(u - lo, CW);
                boolean last = u == lo + n * CW;                           // the pier that closes the row
                for (int k = 0; k < TIERS; k++) {
                    int ty = T0 + k * PITCH, kd = last ? (kind(w, u - 1, ty) == 0 ? 0 : 1) : kind(w, u, ty);
                    if (kd == 0) continue;
                    for (int d = 0; d <= D + 1; d++) {
                        int x = w < 2 ? u : w == 2 ? PX0 - 1 - d : PX1 + 1 + d, z = w == 0 ? PZ0 - 1 - d : w == 1 ? PZ1 + 1 + d : u;
                        for (int dy = 0; dy < PITCH; dy++) {
                            BlockData bd;
                            int y = ty + dy;
                            BlockData rock = ri(x * 5 + y, z * 3 + y, 230, 7) == 0 ? CRYING : OBSIDIAN;
                            if (last) bd = d == 0 ? (dy == 2 ? GILDED : PBASALT) : rock;
                            else if (kd == 2) bd = m == 0 ? PBASALT : d == 0 ? b("red_stained_glass") : d == 1 ? LAVA_B : d == 2 ? MAGMA : null;   // a lava light, sealed
                            else if (m == 0 || dy == 4 || d == D + 1) bd = d == 0 && m == 0 ? (dy == 2 ? GILDED : PBASALT) : rock;
                            else if (dy == 0) bd = d == 0 ? rock : m == 3 && d == D - 1 ? GRATE : ((m + d) & 1) == 0 ? PBLACK : OBSIDIAN;        // the floor, a drain in it
                            else if (d == 0) bd = m == 3 ? (dy == 3 ? CHISEL : b("iron_door[facing=" + DOOR_FACE[w] + ",half=" + (dy == 1 ? "lower" : "upper") + ",hinge=left,open=false,powered=false]"))
                                    : m != 4 && dy == 2 ? b(bars) : rock;                                                              // a barred slit either side; the button's block is solid
                            else if (D >= 7) bd = m == 1 && d >= 5 && d <= 6 && dy == 1 ? slab("crimson", false) : m == 1 && d >= 5 && d <= 6 && dy == 2 ? slab("crimson", true)      // a bunk over a bunk
                                    : m == 1 && d == 7 && dy == 1 ? WART : m == 5 && d == 7 && dy == 1 ? b("cauldron") : m == 5 && d == 4 && dy == 1 ? slab("polished_blackstone", true)
                                    : m == 5 && d == 4 && dy == 2 ? b("black_candle[candles=1,lit=true]") : m == 5 && d == 2 && dy >= 2 ? CHAIN : m == 3 && d == 4 && dy == 3 ? LANTERN_HANG
                                    : m == 2 && d == 7 && dy == 1 ? b("barrel[facing=up,open=false]") : AIR;
                            else bd = d == 4 && dy == 1 && m <= 2 ? slab("crimson", false) : d == 4 && dy == 3 && m == 4 ? LANTERN_HANG : d == 4 && dy == 1 && m == 5 ? b("cauldron") : AIR;
                            if (bd != null) f.set(x, y, z, bd);
                        }
                    }
                    if (last || kd != 1) continue;
                    boolean roomBehind = false;                            // (not where one of the side rooms lies behind the cell)
                    if (ty >= DECK - 5 && ty <= DECK + 10) for (int[] sr : SIDE) if (sr[0] == w && Math.abs(u - sr[1]) <= 17) roomBehind = true;
                    if (D >= 7 && m == 3 && !roomBehind) {                 // a slit of lava glowing in the back wall, sealed in the rock
                        f.set(w < 2 ? u : PX0 - 1 - (D + 1), ty + 2, w == 0 ? PZ0 - 1 - (D + 1) : w == 1 ? PZ1 + 1 + D + 1 : u, b("red_stained_glass"));
                        f.set(w < 2 ? u : PX0 - 1 - (D + 2), ty + 2, w == 0 ? PZ0 - 1 - (D + 2) : w == 1 ? PZ1 + 1 + D + 2 : u, LAVA_B);
                        f.set(w < 2 ? u : PX0 - 1 - (D + 3), ty + 2, w == 0 ? PZ0 - 1 - (D + 3) : w == 1 ? PZ1 + 1 + D + 3 : u, MAGMA);
                    }
                    int px = w < 2 ? u : w == 2 ? PX0 : PX1, pz = w == 0 ? PZ0 : w == 1 ? PZ1 : u;      // the walk's cell against the wall
                    if (m == 4) f.set(px, ty + 2, pz, b("lever[face=wall,facing=" + out + ",powered=false]"));   // real redstone: the lever powers its block, the door beside it stands open until it's thrown back
                    if (m == 0 && (k & 1) == 1 && Math.floorMod(Math.floorDiv(u - lo, CW), 3) == 0) f.set(px, ty + 3, pz, b((Math.floorMod(u + k, 8) < 4 ? "red" : "black") + "_wall_banner[facing=" + out + "]"));
                }
            }
        }
        // the Walk's mouth and the Commander's window (east wall)
        for (int z = MZ - 3; z <= MZ + 3; z++) for (int x = PX1 + 1; x <= PX1 + 6; x++) for (int y = DECK; y <= DECK + 4; y++) f.set(x, y, z, y == DECK ? (Math.abs(z - MZ) <= 1 ? RNBRICK : PBB) : AIR);
        for (int z = MZ - 11; z <= MZ + 11; z++) for (int y = G + 2; y <= G + 4; y++) f.set(PX1 + 1, y, z, Math.floorMod(z, 6) == 0 ? PBASALT : b("red_stained_glass"));
        // THE MIDDLE: a round platform on a pillar, four bridges out to the walls, the Vault inside the pillar
        if (f.touches(PX0, MZ - 20, PX1, MZ + 20) || f.touches(PCX - 20, PZ0, PCX + 20, PZ1)) {
            for (int x = Math.max(PX0 + 3, (f.bx - f.sx)); x <= Math.min(PX1 - 3, (f.bx - f.sx) + 15); x++) for (int z = Math.max(PZ0 + 3, f.bz); z <= Math.min(PZ1 - 3, f.bz + 15); z++) {
                double d = Math.hypot(x - PCX, z - MZ), a = Math.atan2(z - MZ, x - PCX);
                int ax = Math.abs(x - PCX), az = Math.abs(z - MZ);
                if (d <= 17.4) {
                    double star = Math.abs(Math.sin(a * 4)) * 11 + 3;
                    f.set(x, DECK, z, d > 16.2 ? CHISEL : d > 14.5 ? PBB : d < 2 ? CRYING : d < star ? (((int) d & 1) == 0 ? RNBRICK : NBRICK) : Math.abs(d - star) < 0.8 ? GILDED : PBLACK);
                    for (int y = DECK - 1; y >= DECK - 3; y--) if (d <= 17.4 - (DECK - y) * 2.2) f.set(x, y, z, NBRICK);
                    if (d > 16.2 && ax > 2 && az > 2) f.set(x, DECK + 1, z, post("nether_brick"));
                    double fa = (Math.toDegrees(a) - 22.5 + 720) % 45.0;                         // eight fangs round the rim, between the bridges
                    if (d > 15.4 && (fa < 5 || fa > 40)) for (int i = 1; i <= 9; i++) { int ox = (int) Math.round(Math.cos(a) * i * i * 0.035), oz = (int) Math.round(Math.sin(a) * i * i * 0.035); if (d > 16.4 - (i > 5 ? 0.9 : 0) || i <= 5) f.set(x + ox, DECK + i, z + oz, i >= 8 ? BONE : i % 4 == 0 ? GILDED : PBLACK); }
                    if (d > 9.5 && ri(x, z, 234, 9) == 0) for (int y = DECK - 1; y > DECK - 3 - ri(x, z, 235, 6); y--) f.set(x, y, z, BASALT);   // spikes under it
                    if (d <= 9.4) for (int y = Y0; y < DECK - 3; y++) {
                        double r = y < PIT_LAKE + 6 ? 9.4 : y > DECK - 12 ? 6.5 + (y - (DECK - 12)) * 0.25 : 6.5;
                        if (d <= r) f.set(x, y, z, d > r - 1.2 ? (Math.abs(Math.sin(a * 6)) < 0.25 ? PBASALT : y % 7 == 0 ? CHISEL : wall(x, y, z)) : OBSIDIAN);
                    }
                } else if (az <= 2 || ax <= 2) {                            // the four bridges
                    int along = az <= 2 ? z - MZ : x - PCX, aa = Math.abs(along);
                    f.set(x, DECK, z, aa == 0 ? (Math.floorMod(x + z, 8) == 0 ? CHISEL : RNBRICK) : aa == 1 ? PBB : NBRICK);
                    f.set(x, DECK - 1, z, aa == 2 ? stairTop("nether_brick", az <= 2 ? (along > 0 ? "north" : "south") : (along > 0 ? "west" : "east")) : slab("nether_brick", true));
                    if (aa == 2) { boolean p = Math.floorMod(x + z, 6) == 0; f.set(x, DECK + 1, z, p ? post("nether_brick") : az <= 2 ? wallX("nether_brick") : wallZ("nether_brick")); if (p) f.set(x, DECK + 2, z, b("soul_lantern[hanging=false]")); }
                    int run = (int) d - 17, toWall = az <= 2 ? Math.min(x - PX0 - 3, PX1 - 3 - x) : Math.min(z - PZ0 - 3, PZ1 - 3 - z), span = Math.floorMod(run, 24);
                    boolean pierHere = run > 12 && toWall > 10 && span == 12;
                    int dp = Math.min(Math.min(run, toWall), run > 12 && toWall > 10 ? Math.abs(span - 12) : 99);      // how far to the nearest support
                    int dep = dp >= 8 ? 0 : (8 - dp) * (8 - dp) / 6;
                    if (aa == 2 || aa == 0) for (int y = DECK - 2; y >= DECK - 2 - dep; y--) f.set(x, y, z, y == DECK - 2 - dep ? PBASALT : aa == 0 ? RNBRICK : NBRICK);
                    if (pierHere && aa <= 1) for (int y = Y0; y < DECK - 2; y++) f.set(x, y, z, y % 9 == 0 ? CHISEL : aa == 0 ? PBASALT : wall(x, y, z));
                    if (aa == 0 && dep == 0 && Math.floorMod(run, 12) == 0) { f.set(x, DECK - 2, z, CHAIN); f.set(x, DECK - 3, z, CHAIN); f.set(x, DECK - 4, z, b("soul_lantern[hanging=true,waterlogged=false]")); }
                    else if (aa == 1 && dep == 0 && Math.floorMod(x + z, 5) == 0) for (int y = DECK - 2; y > DECK - 4 - ri(x, z, 236, 4); y--) f.set(x, y, z, BASALT);
                }
            }
            // the Vault: a hut on the platform, a ladder down the pillar's heart, an obsidian room
            for (int x = PCX - 2; x <= PCX + 2; x++) for (int z = MZ - 2; z <= MZ + 2; z++) {
                boolean skin = Math.abs(x - PCX) == 2 || Math.abs(z - MZ) == 2;
                for (int y = DECK + 1; y <= DECK + 4; y++) f.set(x, y, z, skin || y == DECK + 4 ? (Math.abs(x - PCX) == 2 && Math.abs(z - MZ) == 2 ? PBASALT : y == DECK + 4 && !skin ? CRYING : OBSIDIAN) : AIR);
            }
            for (int x = PCX - 4; x <= PCX + 4; x++) for (int z = MZ - 4; z <= MZ + 4; z++) for (int y = 40; y <= 44; y++) {
                boolean skin = Math.abs(x - PCX) == 4 || Math.abs(z - MZ) == 4 || y == 40 || y == 44;
                f.set(x, y, z, skin ? (ri(x + y, z, 231, 5) == 0 ? CRYING : OBSIDIAN) : AIR);
            }
            for (int y = 41; y <= DECK; y++) { f.set(PCX, y, MZ, b("ladder[facing=east]")); f.set(PCX - 1, y, MZ, OBSIDIAN); }
            f.set(PCX + 3, 43, MZ + 3, LANTERN_HANG); f.set(PCX + 3, 41, MZ - 3, slab("crimson", false)); f.set(PCX + 2, 41, MZ - 3, slab("crimson", false)); f.set(PCX - 3, 41, MZ + 3, b("cauldron"));
            for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) for (int y = DECK + 5; y <= PIT_TOP; y++) f.set(PCX + s * 2, y, MZ + t * 2, CHAIN);
        }
        // THE EYE: four legs up from the platform to a horned crown, and between its horns a great burning eye that looks down both ways
        if (f.touches(PCX - 14, MZ - 14, PCX + 14, MZ + 14)) {
            int ey = DECK + 30;
            for (int s = -1; s <= 1; s += 2) for (int t = -1; t <= 1; t += 2) for (int y = DECK + 1; y <= ey - 8; y++) {
                int in = (y - DECK) / 5, lx = PCX + s * Math.max(2, 7 - in), lz = MZ + t * Math.max(2, 7 - in);
                f.set(lx, y, lz, y % 6 == 0 ? CHISEL : y % 6 == 3 ? GILDED : PBASALT);
            }
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int y = ey - 8; y <= ey - 6; y++) if (Math.abs(dx) == 3 || Math.abs(dz) == 3 || y == ey - 6) f.set(PCX + dx, y, MZ + dz, y == ey - 7 ? CHISEL : PBB);
            for (int t = -1; t <= 1; t += 2) for (int i = 0, phy = ey - 7, phz = MZ + t * 3; i <= 16; i++) {          // the two horns that hold it
                int hz2 = MZ + t * (3 + (int) Math.round(8 * Math.sin(i / 16.0 * Math.PI * 0.62))), hy = ey - 6 + i + (i > 10 ? i - 10 : 0) / 2;
                for (int y = phy + 1; y < hy; y++) f.set(PCX, y, hz2, i > 13 ? BONE : PBLACK);                          // no step of the horn leaves a gap
                for (int z = Math.min(phz, hz2) + 1; z < Math.max(phz, hz2); z++) f.set(PCX, hy, z, i > 13 ? BONE : PBLACK);
                if (hz2 != phz && hy != phy) f.set(PCX, hy, phz, i > 13 ? BONE : PBLACK);
                phy = hy; phz = hz2;
                for (int dx = -1; dx <= 1; dx++) if (i < 12 || dx == 0) f.set(PCX + dx, hy, hz2, i > 13 ? BONE : i % 4 == 0 ? GILDED : PBLACK);
                if (i < 12) for (int dx = -1; dx <= 1; dx++) f.set(PCX + dx, hy, hz2 - t, BLACKSTONE);
            }
            for (int dz = -8; dz <= 8; dz++) for (int dy = -5; dy <= 5; dy++) {
                double e = Math.pow(dz / 8.5, 2) + Math.pow(dy / 5.2, 2), lid = Math.abs(dy) / 5.2 + Math.pow(Math.abs(dz) / 8.5, 1.6);
                if (e > 1 || lid > 1.05) continue;
                boolean pupil = Math.abs(dz) <= (Math.abs(dy) <= 3 ? 1 : 0) && Math.abs(dy) <= 4, rim = e > 0.72 || lid > 0.86;
                BlockData bd = pupil ? (Math.abs(dy) == 4 ? CRYING : OBSIDIAN) : rim ? (ri(dz, dy, 280, 3) == 0 ? MAGMA : NETHERRACK) : e < 0.28 ? b("glowstone") : ri(dz * 3, dy, 281, 4) == 0 ? b("glowstone") : SHROOM;
                for (int dx = -1; dx <= 1; dx++) if (dx == 0 || !rim) f.set(PCX + dx, ey + dy, MZ + dz, dx != 0 && pupil ? OBSIDIAN : bd);
                if (rim && dy > 0 && ri(dz, dy, 282, 2) == 0) f.set(PCX, ey + dy + 1, MZ + dz, FIRE);
            }
        }
        // fires hanging over the shaft
        for (int[] p : new int[][]{{-190, MZ - 34}, {-190, MZ + 34}, {-110, MZ - 34}, {-110, MZ + 34}, {-190, MZ - 74}, {-190, MZ + 74}, {-110, MZ - 74}, {-110, MZ + 74}}) {
            for (int y = 78; y <= PIT_TOP; y++) f.set(p[0], y, p[1], CHAIN);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) { boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2; f.set(p[0] + dx, 76, p[1] + dz, PBB); f.set(p[0] + dx, 77, p[1] + dz, rim ? (Math.abs(dx) == 2 && Math.abs(dz) == 2 ? post("nether_brick") : AIR) : SOUL_SOIL); if (!rim) f.set(p[0] + dx, 78, p[1] + dz, dx == 0 && dz == 0 ? CHAIN : SOUL_FIRE); }
        }
    }

    /** The two stair cores (behind the north and south walls): flights that turn back on themselves, a way out at every tier. */
    private static void cores(Buf f) {
        for (int side = 0; side < 2; side++) {
            int sg = side == 0 ? -1 : 1, edge = side == 0 ? PZ0 - 1 : PZ1 + 1;       // z = edge + sg * depth
            if (!f.touches(PCX - 9, Math.min(edge, edge + sg * 12), PCX + 9, Math.max(edge, edge + sg * 12))) continue;
            for (int k = 0; k < TIERS; k++) {
                int ty = T0 + k * PITCH;
                boolean even = (k & 1) == 0;
                int ex0 = even ? PCX - 7 : PCX + 6, ex1 = ex0 + 1;              // this tier's landing and way out
                for (int x = ex0; x <= ex1; x++) for (int d = 0; d <= 10; d++) flat(f, x, ty, edge + sg * d, d == 0);
                // lane A (depth 9-10): even tiers walk in from the west and climb east; lane B (6-7): odd tiers climb west
                for (int lane = 0; lane < 2; lane++) for (int dd = 0; dd < 2; dd++) {
                    int z = edge + sg * ((lane == 0 ? 9 : 6) + dd);
                    for (int x = PCX - 7; x <= PCX + 7; x++) if (even ? x <= PCX - 3 : x >= PCX + 2) flat(f, x, ty, z, false);
                    if ((lane == 0) == even && k < TIERS - 1) for (int j = 0; j < 4; j++) {
                        int x = lane == 0 ? PCX - 2 + j : PCX + 1 - j;
                        f.set(x, ty + 1 + j, z, Infernal.stair("nether_brick", lane == 0 ? "east" : "west")); f.set(x, ty + j, z, PBB);
                        for (int y = ty + 2 + j; y <= ty + 4 + j; y++) f.set(x, y, z, AIR);
                    }
                }
                f.set(even ? PCX - 7 : PCX + 7, ty + 3, edge + sg * 8, LANTERN_HANG);
                f.set(ex0, ty + 3, edge, CHISEL); f.set(ex1, ty + 3, edge, CHISEL);
            }
        }
    }
    private static void flat(Buf f, int x, int ty, int z, boolean doorway) {
        f.set(x, ty, z, ((x + z) & 1) == 0 ? PBB : NBRICK);
        for (int y = ty + 1; y <= ty + (doorway ? 2 : 3); y++) f.set(x, y, z, AIR);
    }

    /** The rooms behind the north, south and west walls (the east has the Walk's): a passage from the entry tier's walk, then the room. */
    private static void sideRooms(Buf f) {
        for (int i = 0; i < SIDE.length; i++) {
            final int w = SIDE[i][0], uc = SIDE[i][1];
            int ax0 = sideX(w, uc - 14, 10), ax1 = sideX(w, uc + 14, 34), az0 = sideZ(w, uc - 14, 10), az1 = sideZ(w, uc + 14, 34);
            int bx0 = Math.min(ax0, ax1), bx1 = Math.max(ax0, ax1), bz0 = Math.min(az0, az1), bz1 = Math.max(az0, az1);
            if (!f.touches(bx0 - 10, bz0 - 10, bx1 + 10, bz1 + 10)) continue;
            // the passage through the wall of cells
            for (int a = -2; a <= 2; a++) for (int d = 0; d <= 9; d++) {
                int x = sideX(w, uc + a, d), z = sideZ(w, uc + a, d);
                boolean side = Math.abs(a) == 2;
                for (int y = DECK; y <= DECK + 4; y++) f.set(x, y, z, side || y == DECK + 4 ? (d == 0 ? (y == DECK + 4 ? CHISEL : PBASALT) : d % 3 == 1 && y == DECK + 2 && side ? GILDED : PBB) : y == DECK ? (a == 0 ? RNBRICK : PBB) : AIR);
                if (a == 0 && d == 4) f.set(x, DECK + 3, z, LANTERN_HANG);
            }
            // the room
            int rx0 = Math.min(sideX(w, uc - 13, 10), sideX(w, uc + 13, 30)), rx1 = Math.max(sideX(w, uc - 13, 10), sideX(w, uc + 13, 30));
            int rz0 = Math.min(sideZ(w, uc - 13, 10), sideZ(w, uc + 13, 30)), rz1 = Math.max(sideZ(w, uc - 13, 10), sideZ(w, uc + 13, 30));
            BlockData t1 = i == 2 ? PBLACK : i == 3 ? SOUL_SOIL : i == 0 ? RNBRICK : PBLACK, t2 = i == 2 ? b("polished_basalt[axis=y]") : i == 3 ? SOUL_SOIL : NBRICK;
            room(f, rx0, rz0, rx1, rz1, DECK, 7, t1, t2);
            dress(f, rx0, rz0, rx1, rz1, DECK, 7);
            for (int a = -1; a <= 1; a++) for (int y = DECK + 1; y <= DECK + 3; y++) f.set(sideX(w, uc + a, 9), y, sideZ(w, uc + a, 9), AIR);      // dress() never shuts the way in, but its plinth might
            final int wi = i;
            S p = (a, d, y, bd) -> f.set(sideX(w, uc + a, d + 2), DECK + y, sideZ(w, uc + a, d + 2), bd);      // (the furniture below is written for a room starting at depth 8)
            for (int a = -8; a <= 8; a += 8) for (int d = 11; d <= 25; d += 7) if (!(wi == 2 && a == 0 && d == 18) && !(wi == 4 && a == 0 && d == 18)) p.set(a, d, 7, LANTERN_HANG);
            BlockData bars = b("iron_bars"), slabB = slab("crimson", false), slabT = slab("crimson", true), cand = b("red_candle[candles=3,lit=true]"), cand2 = b("black_candle[candles=2,lit=true]");
            switch (SIDE_NAME[i]) {
                case "chapel" -> {
                    for (int d = 9; d <= 23; d++) p.set(0, d, 1, b("red_carpet"));
                    for (int d = 11; d <= 21; d += 2) for (int a = 2; a <= 9; a++) { p.set(a, d, 1, slabB); p.set(-a, d, 1, slabB); }
                    for (int a = -6; a <= 6; a++) for (int d = 24; d <= 27; d++) p.set(a, d, 1, d == 24 ? slab("polished_blackstone_brick", false) : Math.abs(a) == 6 ? CHISEL : PBB);
                    p.set(0, 26, 2, CRYING); p.set(0, 26, 3, b("wither_skeleton_skull[rotation=0]"));
                    for (int a = 2; a <= 4; a += 2) { p.set(a, 26, 2, CHISEL); p.set(-a, 26, 2, CHISEL); p.set(a, 26, 3, cand); p.set(-a, 26, 3, cand2); }
                    for (int s = -1; s <= 1; s += 2) { p.set(s * 6, 25, 2, NETHERRACK); p.set(s * 6, 25, 3, FIRE); }
                    for (int s = -1; s <= 1; s += 2) for (int d = 10; d <= 22; d += 6) for (int y = 1; y <= 7; y++) p.set(s * 11, d, y, y == 1 || y == 7 ? CHISEL : y == 4 ? GILDED : PBASALT);
                    for (int a = -2; a <= 2; a++) for (int y = 2; y <= 6; y++) if (Math.abs(a) + y <= 7) { p.set(a, 29, y, b("red_stained_glass")); p.set(a, 30, y, LAVA_B); p.set(a, 31, y, MAGMA); }      // a lava window behind the altar, sealed
                    for (int a = -3; a <= 3; a++) for (int y = 1; y <= 7; y++) if (Math.abs(a) == 3 || y == 1 || y == 7 || Math.abs(a) + y > 7) p.set(a, 30, y, OBSIDIAN);
                }
                case "infirmary" -> {
                    for (int s = -1; s <= 1; s += 2) for (int d = 10; d <= 26; d += 4) {
                        p.set(s * 12, d, 1, slabB); p.set(s * 11, d, 1, slabB); p.set(s * 10, d, 1, slabB); p.set(s * 12, d, 1, WART);
                        p.set(s * 12, d + 1, 1, b("barrel[facing=up,open=false]")); p.set(s * 12, d + 1, 2, cand2);
                        for (int y = 1; y <= 3; y++) p.set(s * 9, d + 2, y, bars); for (int a = 10; a <= 12; a++) p.set(s * a, d + 2, 3, bars);
                    }
                    for (int a = -2; a <= 2; a++) { p.set(a, 22, 1, slab("polished_blackstone", true)); }
                    p.set(0, 22, 2, b("red_candle[candles=1,lit=true]")); p.set(-3, 22, 1, b("cauldron")); p.set(3, 22, 1, b("brewing_stand")); p.set(4, 22, 1, b("smithing_table"));
                    for (int a = -6; a <= 6; a++) for (int y = 1; y <= 3; y++) if (a != 0) p.set(a, 28, y, y == 2 && a % 3 == 0 ? b("brewing_stand") : y == 2 ? AIR : shelf(a, y, wi));
                    for (int a = -5; a <= 5; a += 5) p.set(a, 16, 1, b("red_carpet"));
                }
                case "forge" -> {
                    for (int a = -2; a <= 2; a++) for (int d = 16; d <= 20; d++) { boolean rim = Math.abs(a) == 2 || d == 16 || d == 20; p.set(a, d, 0, rim ? PBB : MAGMA); p.set(a, d, 1, rim ? (Math.abs(a) == 2 && (d == 16 || d == 20) ? PBASALT : NBRICK) : LAVA_B); p.set(a, d, -1, MAGMA); }
                    for (int a = -2; a <= 2; a += 4) for (int d = 16; d <= 20; d += 4) for (int y = 2; y <= 7; y++) p.set(a, d, y, y == 7 ? CHISEL : y == 2 ? PBASALT : CHAIN);
                    for (int a = -3; a <= 3; a++) for (int d = 15; d <= 21; d++) if (Math.abs(a) == 3 || d == 15 || d == 21) p.set(a, d, 7, NBRICK);                // the hood
                    for (int s = -1; s <= 1; s += 2) for (int d = 10; d <= 26; d += 4) { p.set(s * 12, d, 1, b(d % 8 == 2 ? "blast_furnace[facing=north,lit=false]" : "smithing_table")); p.set(s * 12, d + 1, 1, d % 8 == 2 ? b("anvil[facing=north]") : b("grindstone[face=floor,facing=north]")); p.set(s * 12, d + 2, 1, b("cauldron")); }
                    for (int a = -8; a <= 8; a += 4) if (a != 0) { p.set(a, 27, 1, b("barrel[facing=up,open=false]")); p.set(a, 27, 2, a % 8 == 0 ? b("barrel[facing=up,open=false]") : cand); p.set(a + 1, 27, 1, b("coal_block")); }
                    for (int a = -7; a <= 7; a += 14) for (int d = 12; d <= 24; d += 12) { p.set(a, d, 1, b("anvil[facing=east]")); p.set(a, d + 1, 1, PBASALT); p.set(a, d + 1, 2, b("soul_lantern[hanging=false]")); }
                }
                case "yard" -> {
                    for (int a = -10; a <= 10; a++) for (int d = 11; d <= 25; d++) { double e = Math.hypot(a / 10.0, (d - 18) / 7.0); p.set(a, d, 0, e > 0.82 && e <= 1.02 ? RNBRICK : e <= 0.82 ? ((a + d) % 5 == 0 ? b("soul_sand") : SOUL_SOIL) : PBB); }
                    for (int a = -3; a <= 3; a++) for (int d = 15; d <= 21; d++) { boolean post = Math.abs(a) == 3 && (d == 15 || d == 21), rope = Math.abs(a) == 3 || d == 15 || d == 21; if (post) for (int y = 1; y <= 3; y++) p.set(a, d, y, y == 3 ? CHISEL : PBASALT); else if (rope && !(a == 0 && d == 15)) p.set(a, d, 1, bars); }
                    for (int s = -1; s <= 1; s += 2) for (int d = 10; d <= 26; d += 2) p.set(s * 12, d, 1, d % 8 == 2 ? b("hay_block[axis=y]") : slabB);
                    for (int s = -1; s <= 1; s += 2) for (int d = 12; d <= 24; d += 12) { for (int y = 1; y <= 2; y++) p.set(s * 8, d, y, post("nether_brick")); p.set(s * 8, d, 3, b("hay_block[axis=y]")); p.set(s * 6, d, 1, b("anvil[facing=north]")); }
                    for (int a = -6; a <= 6; a += 3) { p.set(a, 27, 1, b("target")); p.set(a, 27, 2, a % 2 == 0 ? b("target") : AIR); }
                    p.set(-12, 9, 1, b("cauldron")); p.set(12, 9, 1, b("barrel[facing=up,open=false]"));
                }
                case "court" -> {
                    for (int d = 9; d <= 13; d += 2) for (int a = 2; a <= 10; a++) { p.set(a, d, 1, slabB); p.set(-a, d, 1, slabB); }
                    for (int a = -1; a <= 1; a++) for (int d = 16; d <= 18; d++) { boolean rim = Math.abs(a) == 1 || d != 17; if (rim && !(a == 0 && d == 16)) for (int y = 1; y <= 3; y++) p.set(a, d, y, bars); p.set(a, d, 0, CRYING); p.set(a, d, 4, slab("nether_brick", false)); }
                    for (int a = -9; a <= 9; a++) for (int d = 23; d <= 27; d++) { p.set(a, d, 1, d == 23 ? (Math.abs(a) == 9 ? PBASALT : NBRICK) : PBB); if (d == 23 && Math.abs(a) < 9) p.set(a, d, 2, a % 3 == 0 ? CHISEL : slab("nether_brick", false)); }
                    for (int a = -6; a <= 6; a += 6) { p.set(a, 25, 2, slabB); for (int y = 2; y <= (a == 0 ? 5 : 4); y++) p.set(a, 26, y, y >= 4 ? GILDED : PBASALT); p.set(a, 23, 3, a == 0 ? cand : cand2); }
                    for (int s = -1; s <= 1; s += 2) { for (int y = 1; y <= 6; y++) p.set(s * 12, 20, y, y == 6 ? NETHERRACK : PBASALT); p.set(s * 12, 20, 7, FIRE); p.set(s * 4, 15, 1, CHISEL); p.set(s * 4, 15, 2, s < 0 ? cand : cand2); }
                    for (int d = 9; d <= 22; d++) p.set(0, d, 0, d == 17 ? CRYING : RNBRICK);
                }
                default -> {                                               // solitary: a dark passage, six sealed cells either side
                    for (int a = -13; a <= 13; a++) for (int d = 8; d <= 28; d++) {
                        int aa = Math.abs(a);
                        if (aa <= 1) continue;
                        boolean front = aa == 2, wallBetween = (d - 8) % 4 == 0 || d == 28, back = aa >= 8, doorHere = front && (d - 8) % 4 == 2;
                        for (int y = 1; y <= 7; y++) {
                            BlockData bd = back || wallBetween || y >= 4 ? (y == 4 && front && (d - 8) % 4 == 2 ? CHISEL : ri(a * 3 + y, d, 270, 6) == 0 ? CRYING : OBSIDIAN)
                                    : doorHere ? (w == 2 ? b("iron_door[facing=" + (a < 0 ? "north" : "south") + ",half=" + (y == 1 ? "lower" : "upper") + ",hinge=left,open=false,powered=false]") : AIR)
                                    : front ? OBSIDIAN : aa == 7 && y == 1 && (d - 8) % 4 == 1 ? slabB : AIR;
                            if (doorHere && y == 3) bd = OBSIDIAN;
                            p.set(a, d, y, bd);
                        }
                    }
                    for (int d = 10; d <= 26; d += 8) { p.set(0, d, 7, AIR); p.set(0, d, 6, AIR); }
                    for (int d = 9; d <= 27; d += 6) p.set(0, d, 7, LANTERN_HANG);
                }
            }
        }
    }
    /** Behind the north, south and west cells on three tiers: a staff hallway (from both stair cores, round the west corners) and a row of staff rooms off it. */
    private static void backHalls(Buf f) {
        if (!f.touches(BX0, BZ0, PX1 + 2, BZ1)) return;
        for (int k : HALL_TIERS) {
            int ty = T0 + k * PITCH;
            for (int w = 0; w < 3; w++) {
                int u0 = w < 2 ? PX0 - 1 - HD - 1 : PZ0 - 1 - HD - 1, u1 = w < 2 ? PX1 : PZ1 + 1 + HD + 1;
                for (int u = u0; u <= u1; u++) for (int d = HD; d <= HD + 1; d++) {
                    int x = sideX(w, u, d), z = sideZ(w, u, d);
                    f.set(x, ty, z, d == HD ? (Math.floorMod(u, 4) == 0 ? CPBB : PBB) : Math.floorMod(u, 2) == 0 ? RNBRICK : NBRICK);
                    for (int y = ty + 1; y <= ty + 3; y++) f.set(x, y, z, AIR);
                    f.set(x, ty + 4, z, Math.floorMod(u, 8) == 0 ? PBASALT : NBRICK);
                    if (d == HD && Math.floorMod(u, 8) == 4) f.set(x, ty + 3, z, LANTERN_HANG);
                }
                int r0 = (w < 2 ? PX0 : PZ0) + 6, r1 = (w < 2 ? PX1 : PZ1) - 6;
                for (int uc = r0, j = 0; uc <= r1; uc += 11, j++) {
                    int ax = sideX(w, uc, 20), az = sideZ(w, uc, 20);
                    if (!f.touches(ax - 8, az - 8, ax + 8, az + 8)) continue;
                    final int fw = w, fu = uc, fy = ty;
                    S p = (a, d, y, bd) -> f.set(sideX(fw, fu + a, d), fy + y, sideZ(fw, fu + a, d), bd);
                    int type = Math.floorMod(j + k + w * 2, 5);
                    for (int a = -5; a <= 5; a++) for (int d = 15; d <= 25; d++) {
                        boolean wall = Math.abs(a) == 5 || d == 15 || d == 25, corner = Math.abs(a) == 5 && (d == 15 || d == 25);
                        p.set(a, d, 0, wall ? PBB : type == 2 ? (Math.abs(a) <= 1 && d >= 19 && d <= 21 ? RNBRICK : b("crimson_planks")) : ((a + d) & 1) == 0 ? PBLACK : type == 0 ? b("crimson_planks") : NBRICK);
                        for (int y = 1; y <= 4; y++) p.set(a, d, y, !wall ? AIR : corner ? PBASALT : y == 1 ? PBB : y == 4 ? RNBRICK : y == 3 && (a + d) % 4 == 0 ? CNB : wall(ax + a, fy + y, az + d));
                        p.set(a, d, 5, !wall && Math.floorMod(d, 4) == 0 ? b("stripped_crimson_hyphae[axis=y]") : NBRICK);
                    }
                    for (int y = 1; y <= 2; y++) p.set(0, 15, y, AIR);              // the doorway off the hallway
                    p.set(0, 15, 3, CHISEL); p.set(0, 20, 4, LANTERN_HANG);
                    BlockData slabB = slab("crimson", false), barrel = b("barrel[facing=up,open=false]");
                    switch (type) {
                        case 0 -> {                                          // an office
                            for (int a = -1; a <= 1; a++) p.set(a, 21, 1, slab("crimson", true));
                            p.set(0, 21, 2, b("red_candle[candles=2,lit=true]")); p.set(0, 23, 1, slabB);
                            for (int a = -3; a <= 3; a++) for (int y = 1; y <= 3; y++) p.set(a, 24, y, shelf(a + fu, y, j));
                            p.set(-4, 16, 1, barrel); p.set(4, 16, 1, b("cartography_table")); p.set(4, 24, 1, b("lectern[facing=north,has_book=false]"));
                        }
                        case 1 -> {                                          // a bunk room
                            for (int s2 = -1; s2 <= 1; s2 += 2) for (int d = 17; d <= 23; d += 3) for (int e = 0; e < 2; e++) { p.set(s2 * 4, d + e, 1, slabB); p.set(s2 * 4, d + e, 2, slab("crimson", true)); }
                            p.set(0, 24, 1, barrel); p.set(-1, 24, 1, barrel); p.set(1, 24, 1, b("cauldron")); p.set(0, 24, 2, b("black_candle[candles=2,lit=true]"));
                        }
                        case 2 -> {                                          // a lounge
                            for (int d = 19; d <= 21; d++) { p.set(-3, d, 1, slabB); p.set(3, d, 1, slabB); }
                            p.set(0, 20, 1, slab("polished_blackstone", true)); p.set(0, 20, 2, b("red_candle[candles=4,lit=true]"));
                            for (int a = -1; a <= 1; a += 2) for (int d = 19; d <= 21; d += 2) p.set(a, d, 1, b("red_carpet"));
                            p.set(0, 24, 1, b("soul_campfire[lit=true]")); p.set(-4, 24, 1, barrel); p.set(4, 24, 1, barrel); p.set(4, 24, 2, b("black_candle[candles=3,lit=true]"));
                        }
                        case 3 -> {                                          // a store room (empty barrels)
                            for (int s2 = -1; s2 <= 1; s2 += 2) for (int d = 16; d <= 24; d++) if (d != 20) { p.set(s2 * 4, d, 1, barrel); p.set(s2 * 4, d, 2, d % 2 == 0 ? barrel : slab("crimson", true)); if (d % 2 == 1) p.set(s2 * 4, d, 3, barrel); }
                            for (int a = -2; a <= 2; a++) if (a != 0) { p.set(a, 24, 1, barrel); p.set(a, 24, 2, b("coal_block")); }
                        }
                        default -> {                                         // a shrine
                            p.set(0, 23, 1, CRYING); p.set(0, 23, 2, b("wither_skeleton_skull[rotation=" + (fw == 0 ? 0 : fw == 1 ? 8 : 4) + "]"));
                            for (int a = -2; a <= 2; a += 4) { p.set(a, 23, 1, CHISEL); p.set(a, 23, 2, b((a < 0 ? "red" : "black") + "_candle[candles=3,lit=true]")); }
                            for (int a = -4; a <= 4; a += 8) { p.set(a, 24, 1, NETHERRACK); p.set(a, 24, 2, FIRE); }
                            for (int d = 16; d <= 22; d++) p.set(0, d, 0, RNBRICK);
                            for (int a = -3; a <= 3; a += 6) for (int d = 18; d <= 20; d += 2) p.set(a, d, 1, slabB);
                        }
                    }
                }
            }
            // from each stair core's landing on to the hallway
            for (int side = 0; side < 2; side++) {
                int sg = side == 0 ? -1 : 1, edge = side == 0 ? PZ0 - 1 : PZ1 + 1, ex0 = (k & 1) == 0 ? PCX - 7 : PCX + 6;
                for (int x = ex0; x <= ex0 + 1; x++) for (int d = 11; d <= HD - 1; d++) flat(f, x, ty, edge + sg * d, false);
            }
        }
    }

    private interface S { void set(int a, int d, int y, BlockData bd); }

    // ------------------------------------------------------------------ the way in (drawn through the shift: old coordinates)

    private static void rooms(Buf f) {
        if (!f.touches(-30, 20, 60, 160)) return;
        // THE MAW: the airlock behind the skull's throat
        room(f, 12, MZ - 3, 24, MZ + 3, D0, 6, PBLACK, RNBRICK);
        for (int x = 13; x <= 22; x += 3) for (int s = -1; s <= 1; s += 2) { for (int y = D0 + 1; y <= D0 + 6; y++) f.set(x, y, MZ + s * 3, y == D0 + 4 ? SHROOM : BONE); }
        for (int s = -1; s <= 1; s += 2) for (int gx : new int[]{23, 12}) for (int y = D0 + 1; y <= D0 + 6; y++) f.set(gx, y, MZ + s * 3, PBASALT);
        for (int gx : new int[]{23, 12}) for (int z = MZ - 2; z <= MZ + 2; z++) f.set(gx, D0 + 6, z, CHISEL);
        // THE SCANNER HALL
        room(f, -4, 78, 11, 102, D0, 7, PBLACK, PBB);
        for (int z = 78; z <= 102; z++) {                       // the detector wall, one way through
            boolean way = Math.abs(z - MZ) <= 2;
            for (int x = 2; x <= 5; x++) for (int y = D0 + 1; y <= D0 + 7; y++) {
                if (way && y <= D0 + 5) continue;
                f.set(x, y, z, way ? (x == 3 || x == 4 ? b("redstone_lamp[lit=false]") : CHISEL) : Math.abs(z - MZ) == 3 ? (y % 2 == 0 ? GILDED : PBASALT) : (x == 2 || x == 5) && y >= D0 + 3 && y <= D0 + 4 && z % 3 == 0 ? b("red_stained_glass") : wall(x, y, z));
            }
            if (way) for (int x = 2; x <= 5; x++) f.set(x, D0, z, (x + z) % 2 == 0 ? GILDED : CRYING);
        }
        for (int x = -3; x <= 10; x += 13) for (int z = 80; z <= 100; z += 5) { if (Math.abs(z - MZ) <= 3) continue;      /* never in front of a gate */ for (int y = D0 + 1; y <= D0 + 7; y++) f.set(x, y, z, y == D0 + 5 ? b("soul_lantern[hanging=false]") : y > D0 + 5 ? AIR : y == D0 + 4 ? CHISEL : PBASALT); }
        for (int z = 80; z <= 86; z++) { f.set(8, D0 + 1, z, Infernal.stair("crimson", "east")); f.set(-2, D0 + 1, z, Infernal.stair("crimson", "west")); }
        // the guard booth: red glass, the hall's gate lever and the curtain's, a ladder up to the gallery
        for (int x = 6; x <= 11; x++) for (int z = 96; z <= 102; z++) {
            boolean front = z == 96 || x == 6;
            if (front && !(x == 6 && z == 100)) for (int y = D0 + 1; y <= D0 + 7; y++) f.set(x, y, z, y == D0 + 1 || y >= D0 + 5 ? PBB : b("red_stained_glass"));
        }
        for (int y = D0 + 1; y <= D0 + 9; y++) { f.set(11, y, 98, b("ladder[facing=west]")); f.set(12, y, 98, PBB); }
        // the visiting room: bars down the middle, a bench each side
        room(f, -3, 64, 10, 75, D0, 5, RNBRICK, NBRICK);
        for (int z = 76; z <= 77; z++) for (int x = 6; x <= 7; x++) for (int y = D0 + 1; y <= D0 + 3; y++) f.set(x, y, z, AIR);
        for (int z = 64; z <= 75; z++) for (int y = D0 + 1; y <= D0 + 5; y++) f.set(3, y, z, y == D0 + 1 || y == D0 + 5 ? PBB : b(BARS_X));
        for (int z = 66; z <= 73; z += 2) { f.set(5, D0 + 1, z, Infernal.stair("crimson", "west")); f.set(1, D0 + 1, z, Infernal.stair("crimson", "east")); }
        for (int z = 65; z <= 74; z += 9) { f.set(8, D0 + 5, z, LANTERN_HANG); f.set(-1, D0 + 5, z, LANTERN_HANG); }
        for (int z = 76; z <= 77; z++) for (int y = D0 + 1; y <= D0 + 3; y++) f.set(-1, y, z, AIR);
        // the interrogation room
        room(f, -3, 105, 6, 114, D0, 5, PBLACK, PBLACK);
        for (int z = 103; z <= 104; z++) for (int x = 0; x <= 1; x++) for (int y = D0 + 1; y <= D0 + 3; y++) f.set(x, y, z, AIR);
        f.set(1, D0 + 1, 110, Infernal.stair("crimson", "south")); f.set(1, D0 + 6, 110, b("redstone_block")); f.set(1, D0 + 5, 110, b("redstone_lamp[lit=true]"));
        for (int x = -3; x <= 6; x += 9) for (int z = 105; z <= 114; z += 3) f.set(x, D0 + 2, z, CHAIN);
        f.set(4, D0 + 1, 108, CHISEL); f.set(4, D0 + 2, 108, b("black_candle[candles=1,lit=true]"));
        dress(f, -3, 105, 6, 114, D0, 5); dress(f, -3, 64, 10, 75, D0, 5);
        if (f.touches(-3, 105, 6, 114)) {
            for (int x = 0; x <= 2; x++) for (int z = 109; z <= 111; z++) if (!(x == 1 && z == 110)) f.set(x, D0 + 1, z, b("red_carpet"));
            for (int x = 0; x <= 2; x++) f.set(x, D0 + 1, 108, slab("crimson", true));                 // the table, and the questioner's seat
            f.set(1, D0 + 2, 108, b("red_candle[candles=2,lit=true]")); f.set(1, D0 + 1, 106, Infernal.stair("crimson", "north"));
            f.set(4, D0, 112, GRATE); f.set(4, D0 - 1, 112, MAGMA);                                    // a drain
            for (int y = D0 + 1; y <= D0 + 3; y++) { f.set(4, y, 113, b(BARS_X)); f.set(4, y, 114, b(BARS_X)); f.set(5, y, 112, b(BARS_Z)); f.set(6, y, 112, b(BARS_Z)); }
            for (int x = 4; x <= 6; x++) for (int z = 112; z <= 114; z++) f.set(x, D0 + 4, z, slab("nether_brick", false));
            f.set(5, D0 + 1, 114, BONE); f.set(6, D0 + 1, 113, b("skeleton_skull[rotation=6]"));
            for (int z : new int[]{107, 112}) { f.set(-1, D0 + 5, z, CHAIN); f.set(-1, D0 + 4, z, CHAIN); f.set(-1, D0 + 3, z, b("soul_lantern[hanging=true,waterlogged=false]")); }
            f.set(-3, D0 + 1, 114, b("lava_cauldron")); f.set(-3, D0 + 1, 105, b("grindstone[face=floor,facing=east]")); f.set(6, D0 + 1, 105, b("barrel[facing=up,open=false]"));
            f.set(6, D0 + 2, 105, b("black_candle[candles=3,lit=true]")); f.set(5, D0 + 1, 105, b("lectern[facing=south,has_book=false]"));
            f.set(1, D0 + 3, 114, b("wither_skeleton_wall_skull[facing=north]")); f.set(-3, D0 + 1, 109, b("smithing_table")); f.set(-3, D0 + 1, 110, b("cauldron"));
            for (int x = -2; x <= 5; x += 7) f.set(x, D0 + 3, 114, b("black_wall_banner[facing=north]"));
        }
        // THE LAVA CURTAIN's corridor
        room(f, -16, MZ - 3, -5, MZ + 3, D0, 5, RNBRICK, PBLACK);
        for (int z = MZ - 2; z <= MZ + 2; z++) {
            f.set(-10, D0 + 6, z, AIR); f.set(-10, D0 + 7, z, MAGMA);
            f.set(-10, D0, z, GRATE);
            for (int y = D0 - 3; y < D0; y++) f.set(-10, y, z, AIR);
            f.set(-10, D0 - 4, z, MAGMA);
            f.set(-11, D0 + 6, z, CRYING); f.set(-9, D0 + 6, z, CRYING);
        }
        for (int s = -1; s <= 1; s += 2) for (int y = D0 + 1; y <= D0 + 5; y++) { f.set(-10, y, MZ + s * 3, y % 2 == 0 ? MAGMA : PBASALT); f.set(-5, y, MZ + s * 3, PBASALT); f.set(-17, y, MZ + s * 3, PBASALT); }
        // the gallery (one floor up): from the booth's ladder west to the Commander, and to both skywalks
        room(f, -27, 97, 11, 99, D0 + 9, 4, NBRICK, RNBRICK);
        room(f, -3, 29, -1, 151, D0 + 9, 4, NBRICK, PBLACK);
        room(f, -3, 29, 24, 31, D0 + 9, 4, NBRICK, RNBRICK);
        room(f, -3, 149, 24, 151, D0 + 9, 4, NBRICK, RNBRICK);
        f.set(11, D0 + 9, 98, b("ladder[facing=west]"));
        for (int z = 34; z <= 146; z += 7) f.set(-2, D0 + 13, z, LANTERN_HANG);
        for (int x = 2; x <= 20; x += 6) { f.set(x, D0 + 13, 30, LANTERN_HANG); f.set(x, D0 + 13, 150, LANTERN_HANG); }
        // the barracks off the gallery
        room(f, 1, 50, 10, 60, D0 + 9, 4, b("crimson_planks"), b("crimson_planks"));
        for (int y = D0 + 10; y <= D0 + 12; y++) f.set(0, y, 55, AIR);
        for (int z = 51; z <= 59; z += 4) for (int lv = 0; lv < 2; lv++) { f.set(9, D0 + 10 + lv * 2, z, slab("crimson", lv == 1)); f.set(10, D0 + 10 + lv * 2, z, slab("crimson", lv == 1)); f.set(10, D0 + 10, z + 1, post("nether_brick")); f.set(10, D0 + 11, z + 1, post("nether_brick")); }
        f.set(4, D0 + 10, 55, post("polished_blackstone")); f.set(4, D0 + 11, 55, b("polished_blackstone_pressure_plate")); f.set(4, D0 + 13, 55, LANTERN_HANG);
    }

    /** The leviathan's skull (old coordinates): the cranium on the wall, the long upper jaw over the bridge, the lower jaw alongside it. */
    static final double SK = 1.5;            // the skull is this many times its first size (it grows from the gate: the doorway in its throat stays as it was)
    static final int SKL = 58;               // the skull's length in its own measure, from the prison's face to the tips of its jaws
    static final double SKK = 0.68;          // ...and how big it is drawn (1 = the first, far bigger one; the owner asked for smaller)
    private static double jawUp(double u) { return 9 + 0.36 * Math.max(0, u - 8); }       // the palate's height over the deck: the upper jaw gapes upward
    /** A jaw's half width: never narrower than the bridge it closes round (the fangs at its tip stand beside the deck, on the jaw). */
    private static double skW(double u, boolean upper) { return upper ? Math.max(19 - 0.17 * u, 9.6 / SKK) : Math.max(18 - 0.15 * u, 10.6 / SKK); }
    private static double jawLow(double u) { return -4 - 0.12 * Math.max(0, u - 8); }     // the lower jaw's top: it sags to the lava
    /** THE LEVIATHAN'S SKULL: a long head with its jaws wide open, the way in down its throat. A horned cranium against the
     *  prison's face, three sockets a side, a long upper jaw rising to great fangs at its tip, a lower jaw sagging to the lava with
     *  fangs of its own, a full row of teeth along both. Every measure below is the skull's own; SKK scales it to blocks. */
    private static void skull(Buf f) {
        final double K = SKK;
        int xe = 25 + (int) Math.ceil(SKL * K) + 2, zr = (int) Math.ceil(26 * K);
        if (!f.touches(22, MZ - zr - 1, xe + 1, MZ + zr + 1)) return;
        for (int x = 25; x <= xe; x++) for (int z = Math.max(MZ - zr, f.bz); z <= Math.min(MZ + zr, f.bz + 15); z++) {
            if (!f.in(x, 60, z)) continue;
            int ai = Math.abs(z - MZ);
            double a = ai / K, u = (x - 25) / K, pu = jawUp(u), pl = jawLow(u), tu = 9 - 0.075 * u, wu = skW(u, true), tl = 5.5 - 0.035 * u, wl = skW(u, false);
            for (int hi = (int) (-20 * K) - 1; hi <= (int) (50 * K) + 1; hi++) {
                int y = D0 + hi;
                double h = hi / K;
                BlockData bone = ri(x * 3 + y, z + y * 5, 240, 9) == 0 ? b("calcite") : ri(x + y, z, 241, 13) == 0 ? QUARTZ : ri(x * 5 - y, z * 3 + y, 242, 23) == 0 ? b("smooth_quartz") : (x + y) % 5 == 0 ? b("bone_block[axis=x]") : BONE;
                BlockData bd = null;
                double e = Math.pow((u - 6) / 15.0, 2) + Math.pow((h - 13) / 19.0, 2) + Math.pow(a / 21.0, 2);
                boolean throat = ai <= 3 && hi >= 1 && hi <= 6;                                                     // (the doorway keeps its own size)
                boolean mouth = (h > pl && h < pu || hi >= 1 && hi <= 7 && ai <= 8) && u > 5;                       // (and the bridge its head room)
                if (u <= 21 && e <= 1 && !mouth && !throat) bd = bone;                                             // the cranium
                if (u >= 6 && u <= SKL && a <= wu && h >= pu && h <= pu + tu * (1 - 0.45 * Math.pow(a / wu, 2)) && !(hi <= 7 && ai <= 8)) bd = bone;   // the upper jaw
                if (u >= 8 && u <= SKL - 8 && a <= 1 && h > pu + tu * 0.55 && h <= pu + tu + 1.6) bd = bone;         // a ridge down its middle
                if (u >= 4 && u <= SKL - 2 && a <= wl && h <= pl && h >= pl - tl * (1 - 0.4 * Math.pow(a / wl, 2)) && hi < 0) bd = bone;   // the lower jaw
                if (u <= 17 && a >= wu - 4 && a <= wu + 1.5 && Math.pow((u - 9) / 8.0, 2) + Math.pow((h - 2) / 10.0, 2) <= 1 && !(ai <= 8 && hi >= 0 && hi <= 7)) bd = bone;   // the hinge
                // three sockets a side
                if (bd != null && a >= 9) for (double[] so : new double[][]{{15, jawUp(15) + 5.5, 3.4}, {21.5, jawUp(21.5) + 4.5, 2.2}, {27, jawUp(27) + 3.8, 2.7}}) {
                    double d = Math.hypot(u - so[0], h - so[1]);
                    if (d < so[2]) { bd = a >= 11 ? AIR : d < 1.3 ? SHROOM : bd; break; }
                }
                if (bd != null) f.set(x, y, z, bd);
            }
            // the teeth: a full row along both jaws, long and short by turns
            int iu = (int) Math.round((wu - 1) * K), il = (int) Math.round((wl - 1) * K);
            if (u >= 10 && u <= SKL - 12 && Math.floorMod(x, 2) == 0) {
                if (ai == iu) fang(f, x, D0 + (int) (pu * K) - 1, z, false, Math.floorMod(x, 4) == 0 ? 4 : 2);
                if (ai == il && ai >= 9) fang(f, x, D0 + (int) Math.ceil(pl * K) + 1, z, true, Math.floorMod(x, 4) == 0 ? 3 : 2);
            }
            // weeping vines trailing from the palate
            if (u >= 12 && u <= SKL - 4 && a <= wu - 2 && ai >= 9 && ri(x, z, 243, 9) == 0) { int y0 = D0 + (int) Math.floor(pu * K) - 1, len = 2 + ri(x, z, 244, 4); for (int i = 0; i < len; i++) if (f.air(x, y0 - i, z) && (i > 0 || f.solid(x, y0 + 1, z))) f.set(x, y0 - i, z, b(i == len - 1 ? "weeping_vines[age=25]" : "weeping_vines_plant")); else break; }
        }
        // the great fangs: three a side at the upper jaw's tip and a canine behind them; two a side on the lower jaw's tip
        for (int s = -1; s <= 1; s += 2) {
            for (int[] t : new int[][]{{SKL - 2, 14}, {SKL - 6, 12}, {SKL - 11, 9}, {38, 12}}) { int u = t[0]; greatFang(f, 25 + (int) Math.round(u * K), D0 + (int) (jawUp(u) * K) + 1, MZ + s * ((int) Math.round(skW(u, true) * K) - 1), false, (int) Math.round(t[1] * K)); }
            for (int[] t : new int[][]{{SKL - 5, 13}, {SKL - 10, 9}, {34, 7}}) { int u = t[0]; greatFang(f, 25 + (int) Math.round(u * K), D0 + (int) Math.floor(jawLow(u) * K) - 1, MZ + s * ((int) Math.round(skW(u, false) * K) - 1), true, (int) Math.round(t[1] * K)); }
            // two horns a side, sweeping up and out from the back of the head
            for (int[] hn : new int[][]{{7, 29, 9, 16}, {13, 25, 12, 9}}) { int n = (int) Math.round(hn[3] * K); for (int j = 0; j <= n * 3; j++) {      // (three samples a block: no step leaves a gap)
                int i = j / 3;
                double fr = j / (n * 3.0);
                int hx = 25 + (int) Math.round((hn[0] - 3 * fr) * K), hy = D0 + (int) Math.round(hn[1] * K - 1 + j / 3.0 * 0.95), hz = MZ + s * (int) Math.round((hn[2] + 7 * fr * fr) * K);
                int r = fr < 0.45 ? 1 : 0;
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = -1; dy <= 0; dy++) if (Math.abs(dx) + Math.abs(dz) <= 1) f.set(hx + dx, hy + dy, hz + dz, fr > 0.8 ? BLACKSTONE : i % 4 == 0 ? GILDED : PBLACK);
            } }
        }
        for (int s = -1; s <= 1; s += 2) for (int y = D0 + 1; y <= D0 + 7; y++) f.set(24, y, MZ + s * 3, y % 3 == 0 ? CHISEL : PBASALT);
        for (int z = MZ - 3; z <= MZ + 3; z++) f.set(24, D0 + 7, z, z == MZ ? CRYING : CHISEL);
        for (int z = MZ - 2; z <= MZ + 2; z++) for (int y = D0 + 1; y <= D0 + 6; y++) f.set(24, y, z, AIR);
        f.set(26, D0 + 6, MZ - 3, LANTERN_HANG); f.set(26, D0 + 6, MZ + 3, LANTERN_HANG);
    }

    /** A great tooth: a cone of bone three wide at its root, a point of dripstone. */
    private static void greatFang(Buf f, int x, int y, int z, boolean up, int len) {
        int st = up ? 1 : -1;
        for (int i = -2; i < len; i++) {
            int r = i < len * 0.45 ? 1 : 0, yy = y + st * i;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.abs(dx) + Math.abs(dz) <= 1) f.set(x + dx, yy, z + dz, i > len * 0.7 ? b("calcite") : BONE);
        }
        f.set(x, y + st * len, z, b("pointed_dripstone[thickness=tip,vertical_direction=" + (up ? "up" : "down") + ",waterlogged=false]"));
    }

    private static void fang(Buf f, int x, int y, int z, boolean up, int len) {
        String dir = up ? "up" : "down";
        // a tooth grows out of the bone: its root is moved until it touches the jaw (a tooth with no jaw over / under it isn't drawn)
        int step = up ? -1 : 1, tries = 0;
        while (f.solid(x, y, z) && tries++ < 8) y -= step;
        tries = 0;
        while (!f.solid(x, y + step, z) && tries++ < 10) y += step;
        if (!f.solid(x, y + step, z)) return;
        f.set(x, y, z, b("dripstone_block"));
        for (int i = 1; i <= len; i++) {
            String th = i == len ? "tip" : i == len - 1 ? "frustum" : i == 1 ? "base" : "middle";
            f.set(x, up ? y + i : y - i, z, b("pointed_dripstone[thickness=" + th + ",vertical_direction=" + dir + ",waterlogged=false]"));
        }
    }

    // ------------------------------------------------------------------ the wing between the Maw and the Pit

    private static BlockData shelf(int x, int y, int z) { return ri(x + y * 3, z, 250, 5) == 0 ? CNB : b("chiseled_bookshelf[facing=" + (ri(x, z + y, 251, 2) == 0 ? "north" : "south") + "]"); }

    private static void wing(Buf f) {
        if (!f.touches(-78, 10, -10, 172)) return;
        // THE WALK: from the curtain's last gate to the Pit, the service corridors north and south off it
        room(f, -77, MZ - 3, -52, MZ + 3, DECK, 4, PBB, PBLACK);
        for (int x = -76; x <= -54; x += 6) for (int s = -1; s <= 1; s += 2) { if (x >= -67 && x <= -63) continue; for (int y = DECK + 1; y <= DECK + 4; y++) f.set(x, y, MZ + s * 3, y == DECK + 3 ? SHROOM : y % 2 == 0 ? CHISEL : PBASALT); }
        for (int z = MZ - 1; z <= MZ + 1; z++) for (int x = -77; x <= -52; x++) f.set(x, DECK, z, RNBRICK);
        room(f, -66, 57, -64, MZ - 4, DECK, 4, PBB, NBRICK);
        room(f, -66, MZ + 4, -64, 117, DECK, 4, PBB, NBRICK);
        for (int z = 60; z <= 114; z += 6) if (Math.abs(z - MZ) > 4) f.set(-65, DECK + 4, z, LANTERN_HANG);

        // THE LIBRARY (north): two storeys of shelves round a reading floor, a gallery on three sides, a great red window of lava
        int lx0 = -70, lx1 = -40, lz0 = 14, lz1 = 56;
        room(f, lx0, lz0, lx1, lz1, DECK, 12, b("crimson_planks"), b("stripped_crimson_hyphae[axis=y]"));
        if (f.touches(lx0, lz0 - 3, lx1, lz1)) {
            for (int x = lx0; x <= lx1; x++) for (int z = lz0; z <= lz1; z++) {
                boolean edge = x == lx0 || x == lx1 || z == lz0 || z == lz1, ring = x <= lx0 + 4 || x >= lx1 - 4 || z <= lz0 + 4;
                boolean doorway = z == lz1 && x >= -66 && x <= -64;
                if (edge && !doorway) for (int y = DECK + 1; y <= DECK + 11; y++) if (y != DECK + 6) f.set(x, y, z, (x + z) % 7 == 0 ? PBASALT : shelf(x, y, z));
                if (ring && !edge) { f.set(x, DECK + 6, z, b("crimson_planks")); if (x == lx0 + 4 || x == lx1 - 4 || z == lz0 + 4) f.set(x, DECK + 7, z, (x + z) % 4 == 0 ? post("nether_brick") : x == lx0 + 4 || x == lx1 - 4 ? wallZ("nether_brick") : wallX("nether_brick")); }
                if (edge) f.set(x, DECK + 6, z, CNB);
                if (doorway) for (int y = DECK + 5; y <= DECK + 12; y++) f.set(x, y, z, CNB);
                if (!ring && z >= lz0 + 10 && z <= lz1 - 8 && Math.floorMod(z - lz0, 6) == 0 && x >= lx0 + 8 && x <= lx1 - 8 && Math.abs(x - (lx0 + lx1) / 2) > 2) for (int y = DECK + 1; y <= DECK + 4; y++) f.set(x, y, z, shelf(x, y, z));
                if (!edge && Math.floorMod(x - lx0, 8) == 4 && Math.floorMod(z - lz0, 10) == 5) { f.set(x, DECK + 12, z, CHAIN); f.set(x, DECK + 11, z, LANTERN_HANG); }
                if (!ring && !edge && z == 35) f.set(x, DECK, z, RNBRICK);
            }
            for (int x = -62; x <= -52; x++) for (int y = DECK + 2; y <= DECK + 10; y++) { boolean arch = y > DECK + 8 && Math.abs(x + 57) > DECK + 13 - y; f.set(x, y, lz0, arch ? CNB : b("red_stained_glass")); f.set(x, y, lz0 - 1, arch ? PBB : LAVA_B); f.set(x, y, lz0 - 2, MAGMA); }
            for (int x = -63; x <= -51; x++) { f.set(x, DECK + 1, lz0 - 1, PBB); f.set(x, DECK + 11, lz0 - 1, PBB); }
            for (int y = DECK + 1; y <= DECK + 11; y++) { f.set(-63, y, lz0 - 1, PBB); f.set(-51, y, lz0 - 1, PBB); }
            // the stair up to the gallery (along the south wall, climbing west)
            for (int j = 0; j < 6; j++) for (int z = lz1 - 3; z <= lz1 - 2; z++) { f.set(lx1 - 6 - j, DECK + 1 + j, z, Infernal.stair("crimson", "west")); for (int y = DECK + 2 + j; y <= DECK + 9; y++) f.set(lx1 - 6 - j, y, z, AIR); }
            for (int x = lx1 - 13; x <= lx1 - 12; x++) for (int z = lz1 - 4; z <= lz1 - 1; z++) f.set(x, DECK + 6, z, b("crimson_planks"));
            for (int x = lx1 - 13; x >= lx0 + 1; x--) for (int z = lz1 - 4; z <= lz1 - 1; z++) { f.set(x, DECK + 6, z, b("crimson_planks")); if (z == lz1 - 4 && x > lx0 + 4) f.set(x, DECK + 7, z, wallX("nether_brick")); }
            for (int z = lz1 - 4; z <= lz1 - 1; z++) f.set(lx0 + 4, DECK + 7, z, AIR);
            for (int x = lx0 + 1; x <= lx0 + 3; x++) f.set(x, DECK + 7, lz1 - 4, AIR);
            for (int[] t : new int[][]{{-57, 26}, {-57, 32}, {-57, 44}}) {                // reading tables: a lectern, candles, seats
                f.set(t[0], DECK + 1, t[1], post("nether_brick")); f.set(t[0], DECK + 2, t[1], b("crimson_pressure_plate"));
                f.set(t[0] - 1, DECK + 1, t[1], Infernal.stair("crimson", "east")); f.set(t[0] + 1, DECK + 1, t[1], Infernal.stair("crimson", "west"));
                f.set(t[0], DECK + 1, t[1] + 2, b("lectern[facing=south,has_book=false]")); f.set(t[0] + 2, DECK + 1, t[1] + 2, CHISEL); f.set(t[0] + 2, DECK + 2, t[1] + 2, b("red_candle[candles=3,lit=true]"));
            }
        }

        // THE ARMORY (off the north corridor, behind its own gate): skull racks, a forge pit, grindstones, a target lane
        room(f, -62, 62, -42, 82, DECK, 6, PBLACK, b("polished_basalt[axis=y]"));
        for (int z = 70; z <= 72; z++) for (int y = DECK + 1; y <= DECK + 3; y++) f.set(-63, y, z, AIR);
        if (f.touches(-62, 62, -42, 82)) {
            for (int x = -60; x <= -44; x += 4) for (int z : new int[]{63, 81}) {
                f.set(x, DECK + 1, z, CHISEL); f.set(x, DECK + 2, z, b(z == 63 ? "wither_skeleton_skull[rotation=0]" : "wither_skeleton_skull[rotation=8]"));
                f.set(x + 2, DECK + 1, z, PBB); f.set(x + 2, DECK + 2, z, post("nether_brick")); f.set(x + 2, DECK + 3, z, post("nether_brick")); f.set(x + 2, DECK + 4, z == 63 ? 62 : 82, b(z == 63 ? "red_wall_banner[facing=south]" : "black_wall_banner[facing=north]"));
            }
            for (int z = 64; z <= 80; z += 4) { f.set(-43, DECK + 1, z, b("grindstone[face=floor,facing=west]")); f.set(-43, DECK + 1, z + 2, b("smithing_table")); }
            for (int x = -54; x <= -50; x++) for (int z = 74; z <= 78; z++) { boolean rim = x == -54 || x == -50 || z == 74 || z == 78; f.set(x, DECK + 1, z, rim ? PBB : x == -52 && z == 76 ? LAVA_B : MAGMA); }
            f.set(-52, DECK + 6, 76, CHAIN); f.set(-52, DECK + 5, 76, CHAIN); f.set(-52, DECK + 4, 76, b("iron_bars"));
            f.set(-48, DECK + 1, 68, b("anvil[facing=north]")); f.set(-56, DECK + 1, 68, b("anvil[facing=east]"));
            for (int z = 64; z <= 80; z += 8) { f.set(-58, DECK + 6, z, LANTERN_HANG); f.set(-46, DECK + 6, z, LANTERN_HANG); }
            for (int y = DECK + 2; y <= DECK + 3; y++) for (int z = 65; z <= 67; z += 2) f.set(-42, y, z, b("target"));
        }

        // THE MESS HALL (south): pillars, long tables, a serving line with cauldrons over soul fire
        int mx0 = -70, mx1 = -18, mz0 = 118, mz1 = 168;
        room(f, mx0, mz0, mx1, mz1, DECK, 8, PBLACK, NBRICK);
        if (f.touches(mx0 - 1, mz0, mx1 + 1, mz1)) for (int x = mx0; x <= mx1; x++) for (int z = mz0; z <= mz1; z++) {
            int px = Math.floorMod(x - mx0, 9), pz = Math.floorMod(z - mz0, 10);
            if (px == 4 && pz == 5 && x < mx1 - 9) {
                for (int y = DECK + 1; y <= DECK + 8; y++) f.set(x, y, z, y == DECK + 1 || y == DECK + 8 ? CHISEL : PBASALT);
                for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { f.set(x + o[0], DECK + 8, z + o[1], stairTop("polished_blackstone_brick", o[0] == 1 ? "west" : o[0] == -1 ? "east" : o[1] == 1 ? "north" : "south")); f.set(x + o[0], DECK + 5, z + o[1], b("soul_wall_torch[facing=" + (o[0] == 1 ? "east" : o[0] == -1 ? "west" : o[1] == 1 ? "south" : "north") + "]")); }
                continue;
            }
            if (z == mz0 + 25 || z == mz0 + 26) f.set(x, DECK, z, RNBRICK);
            // tables run east-west between the pillar rows, benches on both sides
            if (x >= mx0 + 3 && x <= mx1 - 14 && (px < 3 || px > 5) && z > mz0 + 2 && z < mz1 - 2) {
                if (pz == 0) f.set(x, DECK + 1, z, slab("crimson", true));
                else if (pz == 9) f.set(x, DECK + 1, z, Infernal.stair("crimson", "south"));
                else if (pz == 1) f.set(x, DECK + 1, z, Infernal.stair("crimson", "north"));
            }
            if (x == mx1 - 8 && z >= mz0 + 4 && z <= mz1 - 4 && Math.abs(z - (mz0 + 25)) > 2) { f.set(x, DECK + 1, z, Math.floorMod(z, 4) == 0 ? CHISEL : PBB); if (Math.floorMod(z, 4) == 2) f.set(x, DECK + 2, z, b("polished_blackstone_pressure_plate")); }
            if (x == mx1 - 3 && z >= mz0 + 6 && z <= mz1 - 6 && Math.floorMod(z, 5) == 0) { f.set(x, DECK + 1, z, b("soul_campfire[lit=true]")); f.set(x, DECK + 3, z, b("cauldron")); f.set(x, DECK + 4, z, CHAIN); for (int y = DECK + 5; y <= DECK + 8; y++) f.set(x, y, z, CHAIN); }
        }
        for (int x = mx0 + 8; x <= mx1 - 12; x += 9) for (int z = mz0 + 10; z <= mz1 - 6; z += 10) { f.set(x + 5, DECK + 8, z, CHAIN); f.set(x + 5, DECK + 7, z, LANTERN_HANG); }
        for (int z = mz0 + 6; z <= mz1 - 6; z += 12) { f.set(mx0, DECK + 5, z, b("red_wall_banner[facing=east]")); f.set(mx0, DECK + 5, z + 4, b("black_wall_banner[facing=east]")); }

        // THE COMMANDER'S ROOM (over the Walk): the whole Pit through its window, a war table, a high seat, the prison's levers
        room(f, -76, MZ - 12, -60, MZ + 12, G, 5, b("crimson_planks"), RNBRICK);
        for (int z = 97; z <= 99; z++) for (int y = G + 1; y <= G + 3; y++) f.set(-59, y, z, AIR);
        if (f.touches(-77, MZ - 12, -58, MZ + 12)) {
            for (int z = MZ - 11; z <= MZ + 11; z++) f.set(-76, G + 1, z, slab("polished_blackstone_brick", true));
            for (int x = -72; x <= -68; x++) for (int z = MZ - 3; z <= MZ + 3; z++) {          // the war table
                boolean rim = x == -72 || x == -68 || Math.abs(z - MZ) == 3;
                f.set(x, G + 1, z, rim ? b("stripped_crimson_hyphae[axis=y]") : ((x + z) & 1) == 0 ? b("red_terracotta") : b("black_terracotta"));
                if (!rim && ri(x, z, 252, 3) == 0) f.set(x, G + 2, z, b(ri(x, z, 253, 2) == 0 ? "red_candle[candles=1,lit=true]" : "black_candle[candles=1,lit=false]"));
            }
            f.set(-62, G + 1, MZ, CNB); f.set(-62, G + 1, MZ - 1, CNB); f.set(-62, G + 1, MZ + 1, CNB);                // the dais and the seat
            f.set(-62, G + 2, MZ, Infernal.stair("crimson", "east")); f.set(-61, G + 2, MZ, CNB); f.set(-61, G + 3, MZ, CNB); f.set(-61, G + 4, MZ, b("wither_skeleton_skull[rotation=4]"));
            f.set(-62, G + 2, MZ - 1, CRYING); f.set(-62, G + 2, MZ + 1, CRYING); f.set(-62, G + 3, MZ - 1, b("soul_lantern[hanging=false]")); f.set(-62, G + 3, MZ + 1, b("soul_lantern[hanging=false]"));
            for (int x = -74; x <= -62; x += 3) { f.set(x, G + 4, MZ - 12, b("red_wall_banner[facing=south]")); f.set(x, G + 4, MZ + 12, b("black_wall_banner[facing=north]")); }
            for (int x = -74; x <= -70; x += 2) for (int y = G + 1; y <= G + 2; y++) f.set(x, y, MZ + 12, shelf(x, y, 0));
            f.set(-68, G + 5, MZ - 6, LANTERN_HANG); f.set(-68, G + 5, MZ + 6, LANTERN_HANG); f.set(-62, G + 1, MZ - 11, b("lectern[facing=south,has_book=false]"));
            f.set(-74, G + 1, MZ - 11, b("cartography_table"));
        }
        room(f, -59, 97, -57, 99, G, 4, NBRICK, RNBRICK);       // the gallery reaches the Commander's door
    }

    private static final String[] ROOMS = {"office", "bunks", "lounge", "stores", "shrine"};

    /** The storage room, the staff floor (a long corridor, twenty rooms off it, a stair up from the gallery) and the outlaws' way. */
    private static void staff(Buf f) {
        // THE STORAGE ROOM (off the south service corridor): racks of empty chests and barrels
        room(f, -62, 96, -44, 115, DECK, 5, PBLACK, NBRICK); dress(f, -62, 96, -44, 115, DECK, 5);
        for (int z = 104; z <= 106; z++) for (int y = DECK + 1; y <= DECK + 3; y++) f.set(-63, y, z, AIR);
        if (f.touches(-62, 96, -44, 115)) {
            for (int x = -60; x <= -46; x += 4) for (int z = 97; z <= 114; z++) {
                if (z >= 103 && z <= 107) continue;                        // the aisle from the door
                for (int lv = 0; lv < 3; lv++) {
                    int y = DECK + 1 + lv * 2;
                    if (lv > 0) f.set(x, y - 1, z, slab("crimson", true));
                    f.set(x, y, z, (z + lv) % 3 == 0 ? b("barrel[facing=east,open=false]") : b("chest[facing=east,type=single,waterlogged=false]"));
                }
                f.set(x, DECK + 5, z, AIR);
            }
            for (int z = 99; z <= 113; z += 7) for (int x = -58; x <= -48; x += 4) f.set(x, DECK + 5, z, LANTERN_HANG);
        }
        // THE STAFF FLOOR
        if (f.touches(STAFF[0] - 2, STAFF[2] - 2, STAFF[3] + 2, STAFF[5] + 2)) {
            room(f, -43, 16, -39, 164, SF, 4, NBRICK, RNBRICK);
            for (int z = 20; z <= 160; z += 7) f.set(-41, SF + 4, z, z % 14 == 6 ? SHROOM : LANTERN_HANG);
            // the stair up from the gallery (two wide, climbing south beside the corridor)
            for (int j = 0; j < 12; j++) for (int x = -43; x <= -42; x++) {
                int z = 100 + j, y = G + 1 + j;
                f.set(x, y, z, Infernal.stair("nether_brick", "south")); f.set(x, y - 1, z, PBB);
                for (int yy = y + 1; yy <= SF + 4; yy++) f.set(x, yy, z, AIR);
            }
            for (int z = 100; z <= 111; z++) f.set(-41, SF + 1, z, wallZ("nether_brick"));
            for (int i = 0; i < 20; i++) {
                boolean west = i < 10;
                int k = i % 10, z0 = 18 + k * 14, z1 = z0 + 12, x0 = west ? -66 : -37, x1 = west ? -45 : -16, zm = z0 + 6;
                room(f, x0, z0, x1, z1, SF, 4, i % 2 == 0 ? b("crimson_planks") : PBLACK, i % 3 == 0 ? RNBRICK : b("crimson_planks")); dress(f, x0, z0, x1, z1, SF, 4);
                int dx = west ? -44 : -38, dz0 = i == 6 ? 112 : zm;        // the doorway (room 7's is past the stair's head)
                for (int z = dz0; z <= dz0 + 1; z++) { for (int y = SF + 1; y <= SF + 3; y++) f.set(dx, y, z, AIR); f.set(dx, SF, z, RNBRICK); f.set(dx, SF + 4, z, CHISEL); }
                if (!f.touches(x0, z0, x1, z1)) continue;
                int back = west ? x0 : x1, in = west ? 1 : -1;             // the far wall, and the way back toward the door
                String faceIn = west ? "east" : "west";
                f.set((x0 + x1) / 2, SF + 4, zm, LANTERN_HANG); f.set((x0 + x1) / 2 - 5, SF + 4, zm, LANTERN_HANG); f.set((x0 + x1) / 2 + 5, SF + 4, zm, LANTERN_HANG);
                f.set(back, SF + 3, zm, b((i % 2 == 0 ? "red" : "black") + "_wall_banner[facing=" + faceIn + "]"));
                switch (ROOMS[(i + i / 10) % 5]) {
                    case "office" -> {
                        for (int z = zm - 2; z <= zm + 2; z++) { f.set(back + in * 4, SF + 1, z, Math.abs(z - zm) == 2 ? post("nether_brick") : AIR); f.set(back + in * 4, SF + 2, z, b("crimson_pressure_plate")); if (Math.abs(z - zm) < 2) f.set(back + in * 4, SF + 1, z, slab("crimson", true)); }
                        for (int z = zm - 2; z <= zm + 2; z++) f.set(back + in * 4, SF + 2, z, Math.abs(z - zm) == 2 ? b("crimson_pressure_plate") : AIR);
                        f.set(back + in * 2, SF + 1, zm, Infernal.stair("crimson", west ? "west" : "east"));
                        f.set(back + in * 4, SF + 2, zm, b("red_candle[candles=2,lit=true]"));
                        for (int z = z0; z <= z1; z++) for (int y = SF + 1; y <= SF + 3; y++) if (z != zm) f.set(back, y, z, shelf(back, y, z));
                        f.set(back + in * 8, SF + 1, z0, b("lectern[facing=south,has_book=false]")); f.set(back + in * 8, SF + 1, z1, b("cartography_table"));
                    }
                    case "bunks" -> {
                        for (int z = z0; z <= z1; z += 3) for (int lv = 0; lv < 2; lv++) for (int d = 0; d < 2; d++) f.set(back + in * d, SF + 1 + lv * 2, z, slab("crimson", lv == 1));
                        for (int z = z0 + 1; z <= z1; z += 3) { f.set(back + in * 2, SF + 1, z, b("barrel[facing=up,open=false]")); }
                        f.set(back + in * 10, SF + 1, z0, b("cauldron")); f.set(back + in * 10, SF + 1, z1, CHISEL); f.set(back + in * 10, SF + 2, z1, b("black_candle[candles=1,lit=true]"));
                    }
                    case "lounge" -> {
                        for (int z = zm - 3; z <= zm + 3; z++) { f.set(back + in * 3, SF + 1, z, Infernal.stair("crimson", west ? "west" : "east")); f.set(back + in * 9, SF + 1, z, Infernal.stair("crimson", west ? "east" : "west")); }
                        for (int z = zm - 2; z <= zm + 2; z++) f.set(back + in * 6, SF + 1, z, slab("crimson", true));
                        f.set(back + in * 6, SF + 2, zm, b("red_candle[candles=4,lit=true]"));
                        f.set(back + in, SF + 1, z0 + 1, b("soul_campfire[lit=true]")); f.set(back + in, SF + 1, z1 - 1, b("soul_campfire[lit=true]"));
                        for (int x = x0 + 4; x <= x1 - 4; x++) for (int z = zm - 4; z <= zm + 4; z++) if ((x + z) % 2 == 0) f.set(x, SF, z, RNBRICK);
                    }
                    case "stores" -> {
                        for (int d = 0; d < 12; d += 3) for (int z = z0; z <= z1; z++) { if (Math.abs(z - zm) <= 1 || z == zm + 2) continue; for (int lv = 0; lv < 2; lv++) { if (lv > 0) f.set(back + in * d, SF + 2, z, slab("crimson", true)); f.set(back + in * d, SF + 1 + lv * 2, z, (z + d) % 2 == 0 ? b("barrel[facing=" + faceIn + ",open=false]") : b("chest[facing=" + faceIn + ",type=single,waterlogged=false]")); } }
                    }
                    default -> {
                        f.set(back + in, SF + 1, zm, CRYING); f.set(back + in, SF + 2, zm, b("wither_skeleton_skull[rotation=" + (west ? 4 : 12) + "]"));
                        for (int z = zm - 2; z <= zm + 2; z++) if (z != zm) { f.set(back + in, SF + 1, z, CHISEL); f.set(back + in, SF + 2, z, b((z % 2 == 0 ? "red" : "black") + "_candle[candles=3,lit=true]")); }
                        for (int d = 5; d <= 14; d += 3) for (int z = zm - 3; z <= zm + 3; z += 6) f.set(back + in * d, SF + 1, z, Infernal.stair("crimson", west ? "west" : "east"));
                        for (int x = x0 + 2; x <= x1 - 2; x++) f.set(x, SF, zm, RNBRICK);
                        for (int z = z0; z <= z1; z += 12) for (int y = SF + 1; y <= SF + 3; y++) { f.set(x0 + 5, y, z, PBASALT); f.set(x1 - 5, y, z, PBASALT); }
                    }
                }
            }
        }
        // THE OUTLAWS' WAY: a crypt north of the castle, a ladder down through the rock, a crawl south to a false wall in the gallery
        if (OUTLAW_WAY && f.touches(OWX - 4, OWZ - 4, OWX + 4, 30)) {
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                boolean rim = Math.abs(dx) == 3 || Math.abs(dz) == 3, corner = Math.abs(dx) == 3 && Math.abs(dz) == 3, door = dz == -3 && dx == 0;
                f.set(OWX + dx, FLOOR, OWZ + dz, rim ? PBB : OBSIDIAN);
                for (int y = FLOOR + 1; y <= FLOOR + 5; y++) f.set(OWX + dx, y, OWZ + dz, corner ? PBASALT : y == FLOOR + 5 ? (Math.abs(dx) + Math.abs(dz) <= 1 ? CRYING : OBSIDIAN) : rim && !(door && y <= FLOOR + 2) ? (y == FLOOR + 3 && !corner && (dx + dz) % 2 == 0 ? CRYING : OBSIDIAN) : AIR);
            }
            f.set(OWX, FLOOR + 4, OWZ - 4, b("wither_skeleton_wall_skull[facing=north]")); f.set(OWX + 2, FLOOR + 1, OWZ + 2, CHISEL); f.set(OWX + 2, FLOOR + 2, OWZ + 2, b("black_candle[candles=3,lit=true]"));
            for (int y = G + 1; y < FLOOR; y++) { f.set(OWX, y, OWZ, b("ladder[facing=south]")); f.set(OWX, y, OWZ - 1, OBSIDIAN); for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}}) if (y > G + 3 || o[1] == 0) f.set(OWX + o[0], y, OWZ + o[1], OBSIDIAN); }
            for (int z = OWZ + 1; z <= 27; z++) { f.set(OWX, G, z, PBB); for (int y = G + 1; y <= G + 2; y++) f.set(OWX, y, z, AIR); f.set(OWX, G + 3, z, z % 6 == 0 ? CRYING : PBB); f.set(OWX - 1, G + 1, z, PBB); f.set(OWX + 1, G + 1, z, PBB); f.set(OWX - 1, G + 2, z, PBB); f.set(OWX + 1, G + 2, z, PBB); }
            f.set(OWX, G, OWZ, PBB);
        }
    }

    // ------------------------------------------------------------------ outside: gate towers, bridges, spires

    /** The two horned gate towers either side of the skull. */
    private static void pylons(Buf f) {
        for (int s = -1; s <= 1; s += 2) {
            int zc = MZ + s * 38;
            if (!f.touches(-12, zc - 26, 16, zc + 26)) continue;
            for (int x = -10; x <= 14; x++) for (int dz = -24; dz <= 24; dz++) {
                int z = zc + dz, ax = x - 2, out = dz * s;                    // out > 0 = away from the gate
                for (int y = Y0 - 1; y <= Y1; y++) {
                    BlockData bd = null;
                    double hw = y < 30 ? 11 - (y - 10) * 0.05 : y < 74 ? 9 : 9 + (y - 74) * 0.3;         // it flares at the top
                    if (Math.abs(dz) <= hw && Math.abs(ax) <= Math.min(hw, 11) && y <= 80) {
                        boolean flute = Math.floorMod(dz, 4) == 0 || Math.floorMod(ax, 4) == 0, skin = Math.abs(dz) > hw - 1.2 || Math.abs(ax) > Math.min(hw, 11) - 1.2;
                        bd = !skin ? BLACKSTONE : y % 12 == 0 ? CHISEL : flute ? PBASALT : y > 60 && y < 72 && Math.abs(dz) < 3 && ax > 0 ? b("red_stained_glass") : wall(x, y, z);
                    }
                    if (y > 76 && Math.abs(ax) <= 3) {                         // the horns: a great crescent out, a small one in
                        double t = (y - 76) / 26.0, c = 5 + 17 * t * t, th = 4.5 * (1 - t) + 1;
                        if (out >= c - th && out <= c + th * 0.4 && t <= 1) bd = Math.abs(ax) == 3 || out > c ? PBLACK : (y % 5 == 0 ? CRYING : BLACKSTONE);
                        double c2 = -4 - 9 * t * t, th2 = 3 * (1 - t) + 0.8;
                        if (out <= c2 + th2 && out >= c2 - th2 * 0.4 && t <= 0.7) bd = PBLACK;
                    }
                    if (bd != null) f.set(x, y, z, bd);
                }
            }
            f.set(12, 58, zc, b("red_wall_banner[facing=east]")); f.set(12, 58, zc - 3, b("black_wall_banner[facing=east]")); f.set(12, 58, zc + 3, b("black_wall_banner[facing=east]"));
        }
    }

    private static void deck(Buf f, int x, int z, int along, boolean rail, boolean railIsZ) {
        int a = Math.abs(along);
        f.set(x, DECK, z, a == 0 ? (Math.floorMod(x + z, 8) == 0 ? CHISEL : PBB) : a <= 1 ? RNBRICK : a == 2 ? PBB : NBRICK);
        f.set(x, DECK - 1, z, a == 3 ? stairTop("nether_brick", railIsZ ? (along > 0 ? "west" : "east") : (along > 0 ? "north" : "south")) : NBRICK);
        if (a < 3) f.set(x, DECK - 2, z, slab("nether_brick", true));
        if (rail && a == 3) {
            int v = railIsZ ? z : x;
            boolean p = Math.floorMod(v, 6) == 0;
            f.set(x, DECK + 1, z, p ? PBB : railIsZ ? wallZ("nether_brick") : wallX("nether_brick"));
            if (p) { f.set(x, DECK + 2, z, post("nether_brick")); f.set(x, DECK + 3, z, b("soul_lantern[hanging=false]")); }
        }
    }

    /** A devil's horn: out sideways from (x, z0) and curling up. Round and thick at the root in a gilded collar, tapering, ringed, a long bone tip. */
    private static void horn(Buf f, int x, int z0, int y0, int dir, int reach, int rise) {
        if (!f.touches(x - 4, z0 - reach - 4, x + 4, z0 + reach + 4)) return;
        int n = (reach + rise) * 3;
        double r0 = reach < 5 ? 0.6 : Math.min(2.6, reach / 4.5);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double zf = z0 + dir * (reach * (1 - (1 - t) * (1 - t)) - (t > 0.8 ? (t - 0.8) * reach * 0.8 : 0)), yf = y0 + rise * t * t;
            double r = r0 * (1 - t * 0.92);
            int band = (int) (t * (reach < 5 ? 5 : 14));
            int ri2 = (int) Math.ceil(r);
            for (int dx = -ri2; dx <= ri2; dx++) for (int dq = -ri2; dq <= ri2; dq++) {
                double dd = Math.hypot(dx, dq);
                if (dd > r + 0.35) continue;
                // the cross-section turns with the horn: flat-on while it runs sideways, level once it climbs
                boolean climbing = t > 0.45;
                int bx = x + dx, by = (int) Math.round(yf) + (climbing ? 0 : dq), bz = (int) Math.round(zf) + (climbing ? dq : 0);
                boolean skin = dd > r - 0.8;
                BlockData bd = t > 0.8 ? BONE : t < 0.07 ? (skin ? GILDED : CRYING) : band % 3 == 0 && skin ? CHISEL : !skin ? BLACKSTONE : (dx + dq + i / 3) % 5 == 0 ? CPBB : t > 0.62 ? b("smooth_basalt") : PBLACK;
                f.set(bx, by, bz, bd);
            }
        }
        if (reach >= 5) { f.set(x, y0 - 1, z0, PBASALT); f.set(x, y0 - 1, z0 - dir, CHISEL); }
    }

    private static void pier(Buf f, int x, int z) {
        if (!f.touches(x - 3, z - 3, x + 3, z + 3)) return;
        for (int y = Y0 - 1; y <= DECK - 2; y++) {
            int w = y < LAKE + 3 ? 2 : y > DECK - 6 ? 1 + (y - (DECK - 6)) / 2 : 1;
            for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) if (Math.abs(dx) + Math.abs(dz) <= w + 1) f.set(x + dx, y, z + dz, y % 7 == 0 ? CHISEL : y < LAKE + 3 ? BLACKSTONE : (y + dx + dz) % 13 == 0 ? GILDED : PBASALT);
            if (y == LAKE + 3 || y == DECK - 14) for (int[] o : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) f.set(x + o[0], y, z + o[1], stairTop("polished_blackstone_brick", o[0] > 0 ? "west" : o[0] < 0 ? "east" : o[1] > 0 ? "north" : "south"));
        }
    }

    /** A spire standing in the lake: stepped, toothed where it steps in, a needle and a soul light on top. */
    private static void spire(Buf f, int x, int z, int top) {
        if (!f.touches(x - 6, z - 6, x + 6, z + 6)) return;
        int h = top - Y0;
        for (int y = Y0 - 1; y <= top; y++) {
            double t = (y - Y0) / (double) h;
            int w = t < 0.25 ? 4 : t < 0.5 ? 3 : t < 0.72 ? 2 : t < 0.9 ? 1 : 0;
            double t1 = (y + 1 - Y0) / (double) h;
            int w1 = t1 < 0.25 ? 4 : t1 < 0.5 ? 3 : t1 < 0.72 ? 2 : t1 < 0.9 ? 1 : 0;
            for (int dx = -w; dx <= w; dx++) for (int dz = -w; dz <= w; dz++) {
                boolean corner = Math.abs(dx) == w && Math.abs(dz) == w, skin = Math.abs(dx) == w || Math.abs(dz) == w;
                if (corner && w > 1) continue;
                f.set(x + dx, y, z + dz, w == 0 ? PBASALT : skin ? ((y + dx + dz) % 9 == 0 ? CRYING : Math.floorMod(dx + dz, 2) == 0 ? PBB : PBASALT) : BLACKSTONE);
                if (w1 < w && skin && ((dx + dz) & 1) == 0) f.set(x + dx, y + 1, z + dz, post("nether_brick"));
            }
        }
        f.set(x, top + 1, z, b("soul_lantern[hanging=false]"));
    }

    /** The terrace under the stair's mouth, the long bridge, its roundel, the two bridges out to the towers, the skywalks, the spires. */
    private static void bridges(Buf f) {
        if (f.touches(TX, 68, X1 + 6, 112)) {                           // the vestibule through the wall, and the terrace
            for (int x = TX; x <= TX + 18; x++) for (int z = 70; z <= 110; z++) {      // (east of it: the shore)
                boolean tunnel = false;
                if (tunnel && Math.abs(z - MZ) > 3) continue;
                boolean rim = !tunnel && (x == TX || z == 70 || z == 110) && !(x == TX && Math.abs(z - MZ) <= 7);
                f.set(x, DECK, z, rim ? CHISEL : Math.abs(z - MZ) <= 1 ? RNBRICK : Math.floorMod(x + z, 4) == 0 ? CPBB : PBB);
                f.set(x, DECK - 1, z, NBRICK); f.set(x, DECK - 2, z, tunnel ? NBRICK : slab("nether_brick", true));
                for (int y = DECK + 1; y <= DECK + (tunnel ? 7 : 14); y++) f.set(x, y, z, AIR);
                if (rim) { boolean p = Math.floorMod(x + z, 6) == 0; f.set(x, DECK + 1, z, p ? PBB : x == TX ? wallZ("nether_brick") : wallX("nether_brick")); if (p) { f.set(x, DECK + 2, z, NETHERRACK); f.set(x, DECK + 3, z, FIRE); } }
            }
            pier(f, TX + 2, 73); pier(f, TX + 2, 107); pier(f, TX + 14, 73); pier(f, TX + 14, 107); pier(f, TX + 2, MZ);

        }
        if (f.touches(-9, MZ - 30, TX - 1, MZ + 30)) {                      // THE LONG BRIDGE and the roundel
            for (int x = Math.max(-9, (f.bx - f.sx)); x <= Math.min(TX - 1, (f.bx - f.sx) + 15); x++) for (int z = MZ - 14; z <= MZ + 14; z++) {
                double rd = Math.hypot(x - 60, z - MZ);
                int hw = x >= 48 ? 7 : x >= 40 ? 3 + (x - 40) / 2 : 3, along = z - MZ, a = Math.abs(along);
                if (rd <= 13.3) {
                    boolean open = a <= 7 || Math.abs(x - 60) <= 3;
                    double ang = Math.atan2(z - MZ, x - 60);
                    f.set(x, DECK, z, rd > 12.2 ? CHISEL : rd < 1.5 ? CRYING : Math.abs(Math.sin(ang * 4)) < 0.16 ? GILDED : rd > 8.5 && rd < 9.6 ? RNBRICK : ((int) rd & 1) == 0 ? PBLACK : RNBRICK);
                    f.set(x, DECK - 1, z, NBRICK); if (rd < 11) f.set(x, DECK - 2, z, slab("nether_brick", true));
                    if (rd > 12.2 && !open) { f.set(x, DECK + 1, z, post("nether_brick")); if (Math.floorMod((int) Math.round(Math.toDegrees(ang) / 15), 2) == 0) f.set(x, DECK + 2, z, b("soul_lantern[hanging=false]")); }
                } else if (a <= hw && hw < 7) deck(f, x, z, along, x > 21 && a == hw, false);
                else if (a <= 7) {
                    // the grand deck: a chevron mosaic down the middle, lava running under grates, a parapet with lit piers
                    int ph = Math.floorMod(x, 16), tri = ph < 8 ? ph : 16 - ph;
                    boolean lava = a == 6 && x >= 50 && x <= TX - 3;
                    BlockData top = a <= 4 ? ((tri + a) % 4 == 0 ? RNBRICK : (tri + a) % 4 == 2 && a <= 2 ? (a == 0 && ph == 8 ? GILDED : CHISEL) : a == 0 ? PBB : PBLACK) : a == 5 ? (Math.floorMod(x, 4) == 0 ? CPBB : PBB) : a == 6 ? (lava ? GRATE : NBRICK) : PBB;
                    f.set(x, DECK, z, top);
                    f.set(x, DECK - 1, z, lava ? LAVA_B : NBRICK);
                    f.set(x, DECK - 2, z, a == 7 ? stairTop("nether_brick", along > 0 ? "north" : "south") : a >= 5 ? NBRICK : slab("nether_brick", true));
                    if (a == 7) {
                        int m4 = Math.floorMod(x, 4);
                        f.set(x, DECK + 1, z, m4 == 0 ? PBB : wallX("nether_brick"));
                        if (m4 == 0) { f.set(x, DECK + 2, z, Math.floorMod(x, 8) == 0 ? CHISEL : post("nether_brick")); if (Math.floorMod(x, 8) == 0) f.set(x, DECK + 3, z, b("soul_lantern[hanging=false]")); }
                    }
                }
            }
            for (int x = 4; x <= TX - 4; x += 15) if (Math.abs(x - 60) > 13) {
                pier(f, x, MZ);
                if (x >= 48) { pier(f, x, MZ - 5); pier(f, x, MZ + 5); }
                if (Math.floorMod(x - 4, 30) == 0 && x >= 48) for (int sd = -1; sd <= 1; sd += 2) horn(f, x, MZ + sd * 7, DECK - 9, sd, 9, 22);
            }
            pier(f, 60, MZ - 9); pier(f, 60, MZ + 9); pier(f, 51, MZ); pier(f, 69, MZ);
            // under the deck: pointed ribs springing from every pier, a soul light on a chain at each crown, teeth along the edges
            for (int x = Math.max(-9, (f.bx - f.sx)); x <= Math.min(TX - 1, (f.bx - f.sx) + 15); x++) {
                if (Math.abs(x - 60) <= 14) continue;
                int e = x >= 48 ? 6 : 3;
                int dp = Math.abs(Math.floorMod(x - 4 + 7, 15) - 7), dep = (7 - dp) * (7 - dp) / 5;
                for (int sd = -e; sd <= e; sd += e) for (int y = DECK - 3; y >= DECK - 3 - dep; y--) if (dp > 1) f.set(x, y, MZ + sd, y == DECK - 3 - dep ? PBASALT : sd == 0 ? RNBRICK : NBRICK);
                if (dp == 7) { f.set(x, DECK - 3, MZ, CHAIN); f.set(x, DECK - 4, MZ, CHAIN); f.set(x, DECK - 5, MZ, b("soul_lantern[hanging=true,waterlogged=false]")); }
                if (dp >= 4 && dp <= 6) for (int sd = -(e - 1); sd <= e - 1; sd += 2 * (e - 1)) if (ri(x, sd, 262, 3) == 0) for (int y = DECK - 3; y >= DECK - 4 - ri(x, sd, 263, 3); y--) f.set(x, y, MZ + sd, BASALT);
                if (x > 50 && Math.floorMod(x, 12) == 6) for (int sd = -1; sd <= 1; sd += 2) horn(f, x, MZ + sd * 8, DECK + 1, sd, 3, 6);      // little horns along the parapet
                if (x >= 50) {
                    // a rib cage under the deck: a bone rib every five blocks, drooping at its ends
                    if (Math.floorMod(x, 5) == 0 && dp > 1) for (int sd = -7; sd <= 7; sd++) { int a7 = Math.abs(sd); if (a7 != 0 && a7 != 3) f.set(x, DECK - 3 - (a7 == 7 ? 2 : a7 >= 5 ? 1 : 0), MZ + sd, BONE); if (a7 == 7) f.set(x, DECK - 6, MZ + sd, b("pointed_dripstone[thickness=tip,vertical_direction=down,waterlogged=false]")); }
                    // at each row of piers: a cross-beam tying the three together, lanterns hanging from it
                    if (dp == 0) {
                        for (int sd = -5; sd <= 5; sd++) { f.set(x, DECK - 9, MZ + sd, sd % 5 == 0 ? CHISEL : NBRICK); if (Math.abs(sd) == 1 || Math.abs(sd) == 4) f.set(x, DECK - 10, MZ + sd, stairTop("nether_brick", sd > 0 ? (Math.abs(sd) == 1 ? "north" : "south") : (Math.abs(sd) == 1 ? "south" : "north"))); }
                        for (int sd = -2; sd <= 2; sd += 4) { f.set(x, DECK - 10, MZ + sd, CHAIN); f.set(x, DECK - 11, MZ + sd, CHAIN); f.set(x, DECK - 12, MZ + sd, LANTERN_HANG); }
                    }
                    // between piers: a caged ember on a long chain
                    if (dp == 4 && Math.floorMod(x - 4, 15) < 7) {
                        for (int y = DECK - 3; y >= DECK - 7; y--) f.set(x, y, MZ, CHAIN);
                        f.set(x, DECK - 8, MZ, slab("nether_brick", true)); f.set(x, DECK - 9, MZ, SHROOM); f.set(x, DECK - 10, MZ, slab("nether_brick", false));
                        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) f.set(x + o[0], DECK - 9, MZ + o[1], b("iron_bars"));
                    }
                }
            }
            // great arches over the bridge every thirty blocks, horned, a chained fire under each
            for (int x = 90; x <= TX - 12; x += 30) {
                for (int sd = -1; sd <= 1; sd += 2) { horn(f, x, MZ + sd * 9, DECK + 11, sd, 9, 19); horn(f, x + 1, MZ + sd * 9, DECK + 11, sd, 9, 19); }
                for (int dz = -9; dz <= 9; dz++) {
                    int az = Math.abs(dz), top = DECK + 15 - (az * az) / 6;
                    if (az >= 8) for (int y = DECK - 6; y <= DECK + 9; y++) for (int ex = 0; ex <= 1; ex++) f.set(x + ex, y, MZ + dz, y % 4 == 0 ? CHISEL : y == DECK + 9 ? GILDED : PBASALT);
                    else for (int ex = 0; ex <= 1; ex++) { f.set(x + ex, top + 1, MZ + dz, az % 3 == 0 ? RNBRICK : NBRICK); f.set(x + ex, top + 2, MZ + dz, az == 0 ? CRYING : az < 3 ? CNB : RNBRICK); if (az % 4 == 2 && ex == 0) f.set(x, top, MZ + dz, stairTop("nether_brick", dz > 0 ? "north" : "south")); }
                    if (az == 0) { f.set(x, DECK + 15, MZ, CHAIN); f.set(x, DECK + 14, MZ, CHAIN); f.set(x, DECK + 13, MZ, LANTERN_HANG); f.set(x, DECK + 18, MZ, BONE); f.set(x, DECK + 19, MZ, BONE); f.set(x, DECK + 20, MZ, b("wither_skeleton_skull[rotation=4]")); }
                }
            }
            // two tusks out of the lake either side of the gate, curling in over the bridge
            for (int sd = -1; sd <= 1; sd += 2) for (int ex = 0; ex <= 2; ex++) for (int ez = 0; ez <= 1; ez++) horn(f, 50 + ex, MZ + sd * (27 + ez), LAKE - 3, -sd, 13, 62);
        }
        for (int s = -1; s <= 1; s += 2) {                               // left and right: out to the watchtowers
            int za = s < 0 ? 38 : MZ + 14, zb = s < 0 ? MZ - 14 : 142;
            if (!f.touches(56, za, 64, zb)) continue;
            for (int z = za; z <= zb; z++) for (int x = 57; x <= 63; x++) deck(f, x, z, x - 60, true, true);
            pier(f, 60, s < 0 ? 52 : 128); pier(f, 60, s < 0 ? 66 : 114);
        }
        for (int zc : new int[]{30, 150}) {                              // the skywalks from the towers into the gallery
            if (!f.touches(-10, zc - 3, 53, zc + 3)) continue;
            for (int x = -9; x <= 52; x++) for (int z = zc - 2; z <= zc + 2; z++) {
                boolean side = Math.abs(z - zc) == 2;
                f.set(x, G, z, side ? PBB : Math.floorMod(x, 4) == 0 ? GRATE : NBRICK);
                f.set(x, G - 1, z, side ? stairTop("nether_brick", z < zc ? "south" : "north") : slab("nether_brick", true));
                for (int y = G + 1; y <= G + 4; y++) f.set(x, y, z, side ? (Math.floorMod(x, 4) == 0 ? PBASALT : y == G + 4 ? NBRICK : b(BARS_Z)) : AIR);
                f.set(x, G + 5, z, side ? NBRICK : z == zc ? RNBRICK : slab("nether_brick", false));
            }
            for (int x = 0; x <= 48; x += 8) { for (int y = G + 6; y <= Y1; y++) if (!f.solid(x, y, zc)) f.set(x, y, zc, CHAIN); f.set(x, G + 4, zc, LANTERN_HANG); }
            for (int z = zc - 1; z <= zc + 1; z++) for (int y = G + 1; y <= G + 4; y++) f.set(-10, y, z, AIR);
        }
        // the spires: a row either side of the bridge, a taller row beyond, a scatter past that
        for (int x = 48; x <= TX - 8; x += 24) for (int s = -1; s <= 1; s += 2) {
            if (Math.abs(x - 60) < 18) continue;
            spire(f, x, MZ + s * 22, 60 + ri(x, s, 260, 8));
            if (x % 48 == 0) spire(f, x + 10, MZ + s * 62, 66 + ri(x, s, 261, 12));
        }
        for (int gx = 14; gx <= X1 - 20; gx += 38) for (int gz = Z0 + 24; gz <= Z1 - 24; gz += 46) {      // and far out across the lake
            int x = gx + ri(gx, gz, 264, 17), z = gz + ri(gx, gz, 265, 21);
            if (Math.abs(z - MZ) < 84 || !cave(x, z, -12)) continue;
            spire(f, x, z, 56 + ri(gx, gz, 266, 30));
        }
    }

    /** A watchtower standing in the lake (old heights): a door at the bridge, a door to the skywalk, a lookout with a fire under a spire. */
    private static void tower(Buf f, int cx, int cz) {
        if (!f.touches(cx - 10, cz - 10, cx + 10, cz + 10)) return;
        int toBridge = cz < MZ ? 1 : -1;
        for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
            double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
            int x = cx + dx, z = cz + dz;
            for (int y = 8; y <= 84; y++) {
                BlockData bd = null;
                double r = y < 20 ? 9.5 - (y - 9) * 0.14 : 8;
                if (y <= 68) {
                    if (d <= r && d > 6.2) bd = Math.abs(Math.sin(a * 4)) < 0.13 ? PBASALT : y % 9 == 7 ? CHISEL : wall(x, y, z);
                    else if (d <= 6.2) bd = y <= 20 ? BLACKSTONE : y < 51 ? (dx == 0 && dz == 0 ? PBASALT : AIR) : y == D0 || y == D0 + 9 ? (((dx + dz) & 1) == 0 ? NBRICK : PBLACK) : AIR;
                    if (bd != null && d > 6.2 && (y == 56 || y == 57 || y == 64 || y == 65) && Math.abs(Math.sin(a * 4 + Math.PI / 4)) < 0.1) bd = AIR;
                } else if (y == 69) { if (d <= 9.4) bd = d > 8.3 ? CHISEL : ((dx + dz) & 1) == 0 ? RNBRICK : NBRICK; }
                else if (y <= 73) { if (d > 7.6 && d <= 8.6 && Math.abs(Math.sin(a * 4)) < 0.2) bd = PBASALT; else if (y == 70 && d > 8.4 && d <= 9.4) bd = post("nether_brick"); }
                else { double rr = 9.6 - (y - 74) * 0.95; if (d <= rr && (d > rr - 1.5 || y == 74)) bd = (y + dx + dz) % 4 == 0 ? NBRICK : RNBRICK; if (rr < 1 && d < 0.6) bd = PBASALT; }
                if (bd != null) f.set(x, y, z, bd);
            }
            if (d < 1.5) { f.set(x, 70, z, d < 0.5 ? NETHERRACK : PBB); if (d < 0.5) f.set(x, 71, z, FIRE); }
        }
        for (int y = D0 + 1; y <= 69; y++) { f.set(cx + 6, y, cz, b("ladder[facing=west]")); f.set(cx + 7, y, cz, PBB); }
        for (int dx = -1; dx <= 1; dx++) for (int y = D0 + 1; y <= D0 + 4; y++) for (int k = 6; k <= 9; k++) f.set(cx + dx, y, cz + toBridge * k, AIR);
        for (int dz = -1; dz <= 1; dz++) for (int y = D0 + 10; y <= D0 + 13; y++) for (int k = 6; k <= 9; k++) f.set(cx - k, y, cz + dz, AIR);
        for (int dx = -1; dx <= 1; dx++) for (int k = 7; k <= 9; k++) f.set(cx + dx, D0, cz + toBridge * k, PBB);
        for (int dz = -1; dz <= 1; dz++) for (int k = 7; k <= 9; k++) f.set(cx - k, D0 + 9, cz + dz, PBB);
        f.set(cx - 4, D0 + 8, cz, LANTERN_HANG); f.set(cx, D0 + 16, cz + 4, LANTERN_HANG); f.set(cx - 3, D0 + 1, cz + 3, Infernal.stair("crimson", "north")); f.set(cx + 3, D0 + 10, cz + 3, Infernal.stair("crimson", "north"));
    }

    /** Every gate shut, every control on its pedestal, every lamp dark. */
    private static void machines(Buf f) {
        for (Gate g : GATES.values()) f.box(g.x0, g.y0, g.z0, g.x1, g.y1, g.z1, b(g.bars));
        for (Ctl c : CTLS) {
            if (c.pedestal) f.set(c.x, c.y - 1, c.z, CHISEL);
            f.set(c.x, c.y, c.z, b(c.data));
        }
        for (int[] l : LAMPS) f.set(l[0], l[1], l[2], b("redstone_lamp[lit=false]"));
    }
}
