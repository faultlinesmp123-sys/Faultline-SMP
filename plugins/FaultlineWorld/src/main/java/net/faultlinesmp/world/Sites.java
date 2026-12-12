package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import java.io.InputStream;
import java.util.*;
import java.util.logging.Logger;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;
import static net.faultlinesmp.world.WorldGen.hash3;

/**
 * The faction builds (the owner's schematics, in the plugin jar under factions/). Castles and bases are left
 * abandoned (cracked, mossy, holes, broken glass, no lights, webs) with an entrance carved into the ground floor;
 * statues stay whole. Loaded once on the main thread before the world generates.
 */
final class Sites {
    private Sites() {}

    static final Map<String, Schematic> LOADED = new HashMap<>();
    /** Per site: local cells (x, y, z packed) carved for the entrance. */
    static final Map<String, Set<Long>> ENTRANCES = new HashMap<>();
    static volatile boolean ready;

    /** Quarter turns clockwise (seen from above) a build is set down with. The tree house faces right (owner, after testing). */
    static final Map<String, Integer> TURNS = Map.of("jungle/tree_house", 2, "mountain/angel_statue", 2);
    /** Layers above this are left out (Pirate City's 55-block mast, so the whole city fits under the water). */
    static final Map<String, Integer> CROP = Map.of("ocean/pirate_city", 211);
    /** Under the sea but DRY inside (owner: "dont get the inside of the structures filled with water, just make it abandoned"):
     *  every empty cell with a solid block of the build above AND below it in its column is air, and where such a cell meets
     *  the open water beside it a pane of glass keeps the sea out. Nothing in there is waterlogged. */
    static final Set<String> DRY = Set.of("ocean/pirate_city", "ocean/ocean_base", "ocean/death_statue", "ocean/kirby_feet");

    /** A dry build's inside: below its highest and above its lowest SOLID block in the column. */
    static boolean interior(Schematic sc, int lx, int ly, int lz) {
        return sc.inside(lx, ly, lz);
    }

    /** Owner: "Remove the biome": the tree house came with its own 40-tall cliff of jungle ground. Its natural blocks are
     *  STRIPPED (never placed: underground the real ground stays, above it the tree stands free), also its little jungle trees,
     *  bamboo and plants below the canopy. */
    static final Set<String> STRIP_GROUND = Set.of("jungle/tree_house");
    static final Set<String> NATURAL = Set.of("stone", "dirt", "grass_block", "podzol", "coarse_dirt", "rooted_dirt", "coal_ore", "iron_ore",
            "copper_ore", "dripstone_block", "pointed_dripstone", "moss_block", "moss_carpet", "mud", "gravel", "andesite", "granite", "diorite",
            "clay", "tuff", "sand", "bamboo", "short_grass", "tall_grass", "fern", "large_fern", "dead_bush", "sweet_berry_bush", "azalea",
            "flowering_azalea", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf", "cave_vines", "cave_vines_plant", "glow_lichen",
            "dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "oxeye_daisy", "cornflower", "lily_of_the_valley", "water", "seagrass");
    static BlockData STRIPPED;

    static void load(Logger log) {
        long t0 = System.currentTimeMillis();
        for (Layout.Site s : Layout.SITES) {
            if (LOADED.containsKey(s.file())) continue;
            try (InputStream in = Sites.class.getResourceAsStream("/factions/" + s.file() + ".litematic")) {
                if (in == null) { log.warning("[World] missing schematic factions/" + s.file()); continue; }
                Schematic sc = Schematic.read(s.file(), in, TURNS.getOrDefault(s.file(), 0));
                sc.palette = new BlockData[sc.paletteNames.length];
                for (int i = 0; i < sc.palette.length; i++) sc.palette[i] = bd(sc.paletteNames[i].replace("_concrete_powder", "_concrete"));   // round 7: ruined builds dropped their powder
                if (STRIP_GROUND.contains(s.file())) {
                    if (STRIPPED == null) STRIPPED = bd("minecraft:structure_void");
                    for (int i = 0; i < sc.palette.length; i++) {
                        String n = sc.paletteNames[i].replace("minecraft:", "").replaceAll("\\[.*", "");
                        if (NATURAL.contains(n)) sc.palette[i] = STRIPPED;
                    }
                    // owner's screenshot: what sat on the stripped cliff (a stone head, little trees) hung in the air
                    final Schematic f = sc;
                    boolean[] lowTree = new boolean[sc.paletteNames.length];
                    for (int i = 0; i < lowTree.length; i++) {
                        String n = sc.paletteNames[i].replace("minecraft:", "").replaceAll("\\[.*", "");
                        lowTree[i] = n.equals("jungle_log") || n.equals("jungle_leaves") || n.equals("jungle_wood") || n.equals("vine");
                    }
                    int gone = sc.dropFloating(i -> f.palette[f.idx[i]] != STRIPPED && !(f.ys[i] < 45 && lowTree[f.idx[i]]), 2);
                    log.info("[World] " + s.file() + ": " + gone + " floating blocks left out");
                }
                sc.findPlugs();
                // DRY builds: their rooms; FLAT builds: the air under their floor (cellars, tunnels) is cleared of real ground
                if (DRY.contains(s.file()) || s.shape() == Layout.Shape.FLAT) sc.solidRange(CROP.getOrDefault(s.file(), Integer.MAX_VALUE));
                if (DRY.contains(s.file())) sc.enclose(CROP.getOrDefault(s.file(), Integer.MAX_VALUE));
                LOADED.put(s.file(), sc);
                if (s.ruin()) ENTRANCES.put(s.file(), entrance(sc));
            } catch (Throwable e) {
                log.warning("[World] couldn't read " + s.file() + ": " + e);
            }
        }
        ready = true;
        log.info("[World] faction builds loaded: " + LOADED.size() + " in " + (System.currentTimeMillis() - t0) + " ms");
    }

    /** True when a column is within reach of a faction build (keeps trees / caves / dungeons off them). */
    static boolean near(int x, int z, int pad) {
        for (Layout.Site s : CURRENT) {
            Schematic sc = LOADED.get(s.file());
            int hx = sc != null ? sc.sx / 2 : Math.max(20, s.r()), hz = sc != null ? sc.sz / 2 : Math.max(20, s.r());
            if (Math.abs(x - s.x()) <= hx + pad && Math.abs(z - s.z()) <= hz + pad) return true;
        }
        if (Shrines.near(x, z, pad)) return true;
        return false;
    }

    private static final Map<Long, List<Layout.Site>> PLACED = new java.util.concurrent.ConcurrentHashMap<>();
    /** The sites as placed for the main world's seed (before the first chunk: Layout's nominal spots). */
    static volatile List<Layout.Site> CURRENT = Layout.SITES;

    /**
     * 2.0 rework: the seed is random, and TerraformGenerator's hills, lakes and rivers move with it, so a fixed spot could
     * put a castle in a lake. Every build on land (FLAT) looks round its spot in Layout (within SEARCH blocks) for the
     * flattest dry ground and goes there; the others (sea, sea floor, dome, sky) stay where Layout says. Builds never
     * overlap. Decided once per seed (TerraformGenerator heights, cached).
     */
    static boolean mainThread() {
        try { return org.bukkit.Bukkit.isPrimaryThread(); } catch (Throwable e) { return false; }
    }

    static List<Layout.Site> placed(Terrain t) {
        List<Layout.Site> got = PLACED.get(t.seed);
        if (got != null) return got;
        // CRASH (watchdog dump: KingdomCompass -> MapApi.home -> here, BLOCKED on this lock while the placement thread worked):
        // the server thread never waits for, or does, the placement; until TerraHook.warm is done the answer is "nothing yet"
        if (mainThread()) return List.of();
        synchronized (PLACED) {
            got = PLACED.get(t.seed);
            if (got != null) return got;
            got = resolve(t);
            PLACED.put(t.seed, got);
            CURRENT = got;
            return got;
        }
    }

    static final int SEARCH = 260, STEP = 20;

    static List<Layout.Site> resolve(Terrain t) {
        List<Layout.Site> out = new ArrayList<>();
        List<int[]> taken = new ArrayList<>();          // x0, z0, x1, z1 of the builds placed so far
        for (Layout.Site s : Layout.SITES) {
            Schematic sc = LOADED.get(s.file());
            if (s.shape() != Layout.Shape.FLAT || sc == null || TerraHook.bySeed(t.seed) == null) {
                out.add(s);
                if (sc != null) taken.add(new int[]{s.x() - sc.sx / 2, s.z() - sc.sz / 2, s.x() + sc.sx / 2, s.z() + sc.sz / 2});
                continue;
            }
            double best = Double.MAX_VALUE; int bx = s.x(), bz = s.z();
            for (int dx = -SEARCH; dx <= SEARCH; dx += STEP) for (int dz = -SEARCH; dz <= SEARCH; dz += STEP) {
                if (dx * dx + dz * dz > SEARCH * SEARCH) continue;
                int cx = s.x() + dx, cz = s.z() + dz;
                int x0 = cx - sc.sx / 2, z0 = cz - sc.sz / 2, x1 = x0 + sc.sx, z1 = z0 + sc.sz;
                boolean clash = false;
                for (int[] k : taken) if (x1 + 24 > k[0] && x0 - 24 < k[2] && z1 + 24 > k[1] && z0 - 24 < k[3]) { clash = true; break; }
                if (clash) continue;
                double sum = 0, sq = 0; int wet = 0, n = 0;
                for (int i = 0; i < 5; i++) for (int j = 0; j < 5; j++) {
                    int h = TerraHook.height(t.seed, x0 + i * (sc.sx - 1) / 4, z0 + j * (sc.sz - 1) / 4);
                    if (h < Layout.SEA + 1) wet++;
                    sum += h; sq += (double) h * h; n++;
                }
                double mean = sum / n, sd = Math.sqrt(Math.max(0, sq / n - mean * mean));
                double score = wet * 60 + sd * 2 + Math.hypot(dx, dz) * 0.03 + Math.max(0, mean + sc.sy - Layout.MAX_Y) * 5;
                if (score < best) { best = score; bx = cx; bz = cz; }
            }
            Layout.Site r = new Layout.Site(s.faction(), s.file(), bx, s.y(), bz, s.r(), s.shape(), s.ruin());
            out.add(r);
            taken.add(new int[]{bx - sc.sx / 2, bz - sc.sz / 2, bx + sc.sx / 2, bz + sc.sz / 2});
        }
        return List.copyOf(out);
    }

    /** A placed site by file (e.g. "ice/cathedral"), or null. */
    static Layout.Site site(Terrain t, String file) {
        for (Layout.Site s : placed(t)) if (s.file().equals(file)) return s;
        return null;
    }

    /** True when (x, y, z) is inside a DRY ocean build's rooms (the sea must never flow in there). */
    static boolean dryAt(Terrain t, int x, int y, int z) {
        if (y > Layout.SEA + 1) return false;
        for (Layout.Site s : placed(t)) {
            if (!DRY.contains(s.file())) continue;
            Schematic sc = LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2;
            if (x < ox || z < oz || x >= ox + sc.sx || z >= oz + sc.sz) continue;
            if (interior(sc, x - ox, y - oy(t, s, sc), z - oz)) return true;
        }
        return false;
    }

    /** 2.0 fix (owner: "water in the base"): water / kelp / seagrass left inside a DRY build's rooms goes, waterlogged blocks
     *  there dry out. Once per chunk. Returns the number of blocks changed. */
    static int dryFix(Terrain t, org.bukkit.Chunk ch) {
        int bx = ch.getX() << 4, bz = ch.getZ() << 4, n = 0;
        for (Layout.Site s : placed(t)) {
            if (!DRY.contains(s.file())) continue;
            Schematic sc = LOADED.get(s.file());
            if (sc == null || sc.solLo == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2;
            if (bx + 15 < ox || bz + 15 < oz || bx > ox + sc.sx - 1 || bz > oz + sc.sz - 1) continue;
            int oy = oy(t, s, sc);
            for (int x = Math.max(bx, ox); x <= Math.min(bx + 15, ox + sc.sx - 1); x++)
                for (int z = Math.max(bz, oz); z <= Math.min(bz + 15, oz + sc.sz - 1); z++) {
                    int lx = x - ox, lz = z - oz, c = lx * sc.sz + lz;
                    if (sc.solLo[c] < 0) continue;
                    for (int ly = sc.solLo[c] + 1; ly < sc.solHi[c]; ly++) {
                        if (!sc.inside(lx, ly, lz)) continue;
                        org.bukkit.block.Block b = ch.getBlock(x & 15, oy + ly, z & 15);
                        Material m = b.getType();
                        if (m == Material.WATER || m == Material.KELP || m == Material.KELP_PLANT || m == Material.SEAGRASS
                                || m == Material.TALL_SEAGRASS || m == Material.BUBBLE_COLUMN) { b.setType(Material.AIR, false); n++; }
                        else if (b.getBlockData() instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged()) { w.setWaterlogged(false); b.setBlockData(w, false); n++; }
                    }
                }
        }
        return n;
    }

    private static final Map<String, Integer> OY = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * 2.0 rework: where a build's layer 0 goes (see Layout.Shape). The ground under a FLAT build is the median of
     * TerraformGenerator's heights over its footprint, never below sea level, and the whole build stays under the world top.
     */
    static int oy(Terrain t, Layout.Site s, Schematic sc) {
        return OY.computeIfAbsent(t.seed + "|" + s.file(), k -> switch (s.shape()) {
            case SKY -> s.y();
            case SEA -> Layout.SEA - 1 - s.y();
            case DOME -> OceanFaction.SEABED - sc.floorY + s.y();
            case SEABED -> (s.faction().equals("ocean") ? OceanFaction.SEABED : median(t, s, sc)) - sc.floorY + s.y();
            default -> {
                int g = Math.max(Layout.SEA + 2, median(t, s, sc));
                yield Math.min(g - sc.floorY + s.y(), Layout.MAX_Y - sc.sy);
            }
        });
    }

    /** The median of Terraform's ground over a build's footprint (7 x 7 samples). */
    static int median(Terrain t, Layout.Site s, Schematic sc) {
        int[] h = new int[49];
        int n = 0;
        for (int i = 0; i < 7; i++) for (int j = 0; j < 7; j++)
            h[n++] = TerraHook.height(t.seed, s.x() - sc.sx / 2 + i * (sc.sx - 1) / 6, s.z() - sc.sz / 2 + j * (sc.sz - 1) / 6);
        Arrays.sort(h);
        return h[24];
    }

    static final int LEVEL = 48;   // how far round a FLAT build the ground can be eased to its floor (the most; see ease())

    /** How far the ground eases back for a given height difference: a gentle slope, not a wall (owner: "it just goes straight
     *  down" under the tree house). 14 blocks for a small step, up to LEVEL for a cliff. */
    static double ease(int drop) { return Math.max(14, Math.min(LEVEL, 10 + Math.abs(drop) * 1.1)); }

    /** Natural-looking fill: tilted bands of stone, andesite, tuff, granite, diorite (never one plain grey). */
    static BlockData strata(long seed, int x, int y, int z) {
        long h = hash3(seed, x >> 3, (y + ((x + z) >> 4)) / 3, z >> 3, 0x57A);
        return switch ((int) (h % 9)) {
            case 0, 1 -> bd("minecraft:andesite");
            case 2 -> bd("minecraft:tuff");
            case 3 -> bd("minecraft:granite");
            case 4 -> bd("minecraft:diorite");
            case 5 -> bd("minecraft:cobblestone");
            default -> WorldGen.Blocks.STONE;
        };
    }

    /**
     * 2.0 rework: TerraformGenerator's land isn't flat. Under a FLAT build the ground is cut or filled to its floor, and
     * eased back to Terraform's round it (smooth, no cliff walls), in this chunk's columns. The ease is wider the bigger the
     * height difference, and it runs into water too (a build on a cliff over a lake gets a slope down into it, not a wall).
     */
    static boolean natural(Material m) {
        String n = m.name();
        return m == Material.STONE || m == Material.GRANITE || m == Material.DIORITE || m == Material.ANDESITE || m == Material.TUFF
                || m == Material.DEEPSLATE || m == Material.CALCITE || m == Material.DIRT || m == Material.GRASS_BLOCK || m == Material.COARSE_DIRT
                || m == Material.PODZOL || m == Material.ROOTED_DIRT || m == Material.GRAVEL || m == Material.SNOW_BLOCK || m == Material.PACKED_ICE
                || m == Material.ICE || m == Material.BLUE_ICE || m == Material.MOSS_BLOCK || m == Material.MUD || m == Material.CLAY || m == Material.SAND
                || m == Material.SANDSTONE || m == Material.POWDER_SNOW || m == Material.DRIPSTONE_BLOCK || m == Material.COBBLESTONE
                || m == Material.MOSSY_COBBLESTONE || m == Material.SMOOTH_BASALT || m == Material.MYCELIUM || n.endsWith("_ORE") || n.endsWith("TERRACOTTA");
    }

    /** Thin rock (up to 12 thick) with open air under it and ground further down: a ledge or a floating slab. It goes. */
    static void unhang(Canvas cv, int x, int z, int floor) {
        if (!cv.inXZ(x, z)) return;
        int y = cv.top(x, z);
        for (int k = 0; k < 6 && y > floor - 40; k++) {
            int b = y;
            while (b > cv.minY + 1 && cv.type(x, b - 1, z).isSolid()) b--;
            int gap = 0;
            while (b - 1 - gap > cv.minY + 1 && !cv.type(x, b - 1 - gap, z).isSolid() && cv.type(x, b - 1 - gap, z) != Material.WATER) gap++;
            if (gap == 0 || b - 1 - gap <= cv.minY + 1 || !cv.type(x, b - 1 - gap, z).isSolid()) return;    // solid to the ground: done
            if (y - b + 1 > 12) return;                                                                       // a real cliff
            boolean all = true;
            for (int yy = b; yy <= y; yy++) if (!natural(cv.type(x, yy, z)) && !cv.type(x, yy, z).isAir()) { all = false; break; }
            if (!all) return;
            for (int yy = b; yy <= y + 3; yy++) if (!cv.type(x, yy, z).isAir()) cv.set(x, yy, z, WorldGen.Blocks.AIR);   // (+ plants on it)
            y = b - 1 - gap;
        }
    }

    static void level(Canvas cv, Layout.Site s, Schematic sc, int ox, int oy, int oz) {
        int floor = oy + sc.floorY;
        long seed = s.file().hashCode() * 31L + ox;
        BlockData grass = bd("minecraft:grass_block"), dirt = bd("minecraft:dirt"), air = WorldGen.Blocks.AIR, sand = bd("minecraft:sand"),
                coarse = bd("minecraft:coarse_dirt"), moss = bd("minecraft:moss_block"), podzol = bd("minecraft:podzol");
        int[] dist = groundDist(sc);
        int D = sc.sz + 2 * LEVEL;
        for (int x = Math.max(cv.bx, ox - LEVEL); x <= Math.min(cv.bx + 15, ox + sc.sx - 1 + LEVEL); x++)
            for (int z = Math.max(cv.bz, oz - LEVEL); z <= Math.min(cv.bz + 15, oz + sc.sz - 1 + LEVEL); z++) {
                double d = dist[(x - ox + LEVEL) * D + (z - oz + LEVEL)];
                // owner: "blocks floating due to the structures": thin overhangs and hanging slabs of rock round a build (cut
                // under, or left on a cliff the build was set into) go, down to the solid ground under them
                if (d > 0) unhang(cv, x, z, floor);
                int top = cv.top(x, z);
                double e = ease(floor - top);
                if (d > e) continue;
                // owner: "grass covers up the water": water standing over this column's ground (a stream the slope runs
                // into) is filled up to the new ground, never left as holes under the grass
                int wtop = top;
                while (wtop < top + 12 && cv.type(x, wtop + 1, z) == Material.WATER) wtop++;
                double f = d / e; f = f * f * (3 - 2 * f);
                // a little noise on the slope so the edge isn't a perfect cone
                double wob = (hash3(seed, x >> 2, 0, z >> 2, 0x5B1) & 7) / 7.0 - 0.5;
                int want = (int) Math.round(floor + (top - floor) * f + wob * Math.min(2, d / 6));
                if (want == top && wtop == top) continue;
                if (wtop > top && want >= top && top >= Layout.SEA - 1) {
                    for (int y = top + 1; y < want; y++) cv.set(x, y, z, y < want - 3 ? strata(seed, x, y, z) : dirt);
                    for (int y = Math.max(want + 1, top + 1); y <= wtop; y++) cv.set(x, y, z, air);
                } else if (want == top) continue;
                if (want < top) for (int y = top; y > want; y--) cv.set(x, y, z, cv.type(x, y, z) == Material.WATER && y < Layout.SEA ? WorldGen.Blocks.WATER : air);
                else for (int y = top + 1; y < want; y++) cv.set(x, y, z, y < want - 3 ? strata(seed, x, y, z) : dirt);
                boolean wet = want < Layout.SEA && cv.type(x, want + 1, z) == Material.WATER;
                long q = hash3(seed, x, want, z, 0x5B2);
                cv.set(x, want, z, wet ? sand : (q & 15) == 0 ? coarse : (q & 15) == 1 ? podzol : (q & 31) == 2 ? moss : grass);
                // the cut can land in one of Terraform's caves: close its roof under the new ground
                for (int y = want - 1; y > want - 14 && y > cv.minY && !cv.type(x, y, z).isSolid(); y--) cv.set(x, y, z, y < want - 3 ? strata(seed, x, y, z) : dirt);
            }
    }

    private static final Map<String, int[]> DIST = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * How far each column round a build (its box + LEVEL) is from the build's own ground floor (a column with a block at or
     * just over its floor layer), in blocks; 0 under it. The ground is only levelled near the build's real shape, not its box.
     */
    static int[] groundDist(Schematic sc) {
        return DIST.computeIfAbsent(sc.name, k -> {
            int W = sc.sx + 2 * LEVEL, D = sc.sz + 2 * LEVEL;
            int[] d = new int[W * D];
            Arrays.fill(d, 9999);
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int x = 0; x < sc.sx; x++) for (int z = 0; z < sc.sz; z++) {
                int c = x * sc.sz + z;
                if (sc.colMin[c] >= 0 && sc.colMin[c] <= sc.floorY + 1) { int i = (x + LEVEL) * D + z + LEVEL; d[i] = 0; q.add(i); }
            }
            while (!q.isEmpty()) {                                       // a chamfer BFS (8 ways, 10 straight / 14 diagonal), in tenths
                int i = q.poll(), x = i / D, z = i % D;
                for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) {
                    if (ax == 0 && az == 0) continue;
                    int nx = x + ax, nz = z + az;
                    if (nx < 0 || nz < 0 || nx >= W || nz >= D) continue;
                    int nd = d[i] + (ax != 0 && az != 0 ? 14 : 10), j = nx * D + nz;
                    if (nd < d[j] && nd <= LEVEL * 10 + 14) { d[j] = nd; q.add(j); }
                }
            }
            for (int i = 0; i < d.length; i++) d[i] = d[i] >= 9999 ? 9999 : d[i] / 10;
            return d;
        });
    }

    /** True when a chunk has a column on a build or within `pad` of its ground (Terraform's trees and structures stay out). */
    static boolean onBuild(Terrain t, int cx, int cz, int pad) {
        if (!ready) return false;
        int bx = cx << 4, bz = cz << 4;
        for (Layout.Site s : placed(t)) {
            Schematic sc = LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2;
            if (bx + 15 < ox - pad || bx > ox + sc.sx + pad || bz + 15 < oz - pad || bz > oz + sc.sz + pad) continue;
            if (s.shape() != Layout.Shape.FLAT) return true;
            int[] dist = groundDist(sc);
            int D = sc.sz + 2 * LEVEL;
            for (int x = bx; x < bx + 16; x++) for (int z = bz; z < bz + 16; z++) {
                int ix = x - ox + LEVEL, iz = z - oz + LEVEL;
                if (ix < 0 || iz < 0 || ix >= sc.sx + 2 * LEVEL || iz >= D) continue;
                if (dist[ix * D + iz] <= pad) return true;
                int lx = x - ox, lz = z - oz;
                if (lx >= 0 && lz >= 0 && lx < sc.sx && lz < sc.sz && sc.colMin[lx * sc.sz + lz] >= 0) return true;
            }
        }
        return false;
    }

    static void paint(Terrain t, int bx, int bz, ChunkData data) {
        if (!ready) return;
        Canvas cv = new Canvas(data, bx, bz);
        for (Layout.Site s : placed(t)) {
            Schematic sc = LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2;
            if (!cv.touches(ox - LEVEL, oz - LEVEL, ox + sc.sx - 1 + LEVEL, oz + sc.sz - 1 + LEVEL)) continue;
            int oy = oy(t, s, sc);
            if (s.shape() == Layout.Shape.FLAT) level(cv, s, sc, ox, oy, oz);
            if (!cv.touches(ox, oz, ox + sc.sx - 1, oz + sc.sz - 1)) continue;
            Set<Long> door = ENTRANCES.getOrDefault(s.file(), Set.of());
            boolean fillAir = s.ruin() || s.shape() == Layout.Shape.SEABED || s.shape() == Layout.Shape.SEA || s.shape() == Layout.Shape.DOME;
            boolean dry = DRY.contains(s.file()) && sc.solLo != null;
            for (int x = Math.max(cv.bx, ox); x <= Math.min(cv.bx + 15, ox + sc.sx - 1); x++)
                for (int z = Math.max(cv.bz, oz); z <= Math.min(cv.bz + 15, oz + sc.sz - 1); z++) {
                    int lx = x - ox, lz = z - oz, c = lx * sc.sz + lz;
                    if (sc.colMin[c] < 0) continue;
                    // inside the build's span the ground / sea goes (rooms are air, not rock or water)
                    // AUDIT: a build standing in the sea (the Giant Tower) is FLOODED below sea level: its rooms used to be
                    // cut out as air inside the water, a curtain of 260,000 water-next-to-air faces that all start flowing.
                    boolean sunk = s.shape() == Layout.Shape.SEABED || s.shape() == Layout.Shape.SEA;
                    if (fillAir) for (int y = sc.colMin[c]; y <= sc.colMax[c]; y++) if (!sunk || oy + y > Layout.SEA) cv.set(x, oy + y, z, WorldGen.Blocks.AIR);
                    // a dry build under the sea: its inside is air (abandoned, not flooded)
                    if (dry && sc.solLo[c] >= 0) for (int ly = sc.solLo[c] + 1; ly < sc.solHi[c]; ly++) if (sc.find(lx, ly, lz) < 0 && sc.inside(lx, ly, lz)) cv.set(x, oy + ly, z, WorldGen.Blocks.AIR);
                    // owner: "the world generation colliding with the buildings": Terraform's hills, rocks and trees inside a
                    // standing build's span (a statue's wings, an arch) go; only cells the build leaves empty, above its floor
                    if (!fillAir && s.shape() == Layout.Shape.FLAT)
                        for (int ly = Math.max(sc.colMin[c], sc.floorY + 1); ly <= sc.colMax[c]; ly++) { int i0 = sc.find(lx, ly, lz); if (i0 < 0 || sc.palette[i0] == STRIPPED) cv.set(x, oy + ly, z, WorldGen.Blocks.AIR); }
                    // owner: "biome colliding with the structures underground": a build's cellars, tunnels and mines under its
                    // floor (empty cells with build blocks above and below) are cleared of the real ground
                    if (!fillAir && s.shape() == Layout.Shape.FLAT && sc.solLo != null)
                        for (int ly = Math.max(0, sc.colMin[c]); ly <= sc.floorY; ly++) if (sc.find(lx, ly, lz) < 0 && sc.room(lx, ly, lz)) cv.set(x, oy + ly, z, WorldGen.Blocks.AIR);
                    for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) {
                        int ly = sc.ys[i], y = oy + ly;
                        BlockData b = finalBlock(t, s, sc, x, y, z, lx, ly, lz, sc.palette[sc.idx[i]]);
                        if (b != null) cv.set(x, y, z, b);
                    }
                    // a foundation so nothing floats (castles / statues on the ground)
                    // AUDIT: only under the build's FOOT. It used to hang a 40-block stone column under every overhang too (a
                    // statue's arms and wings, the great ring, balconies, roof eaves).
                    if (sc.colMin[c] <= sc.floorY + 2 && (s.shape() == Layout.Shape.FLAT || s.shape() == Layout.Shape.BASIN || s.shape() == Layout.Shape.CRATER || s.shape() == Layout.Shape.CANYON
                            || s.shape() == Layout.Shape.SEABED && s.faction().equals("ocean"))) {
                        int base = oy + sc.colMin[c] - 1;
                        for (int y = base; y > base - 60 && !cv.type(x, y, z).isSolid(); y--) cv.set(x, y, z, strata(s.file().hashCode() * 31L + ox, x, y, z));
                    }
                    // AUDIT: a build floating on the sea (Pirate City) reaches down 60 blocks under the water, and its lowest rock
                    // hung 10-45 blocks over the sea floor. Under the column's lowest SOLID block, rock down to the sea floor.
                    if (s.shape() == Layout.Shape.SEA) {
                        int lowest = -1;
                        for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) {
                            BlockData r = sc.palette[sc.idx[i]];
                            if (r != null && r.getMaterial().isSolid() && !r.getMaterial().isAir()) { lowest = sc.ys[i]; break; }
                        }
                        if (lowest >= 0 && oy + lowest < Layout.SEA) {
                            BlockData deep = bd("minecraft:deepslate"), tuffB = bd("minecraft:tuff");
                            for (int y = oy + lowest - 1, n = 0; y > cv.minY && n < 120 && !cv.type(x, y, z).isSolid() && !cv.type(x, y, z).isAir(); y--, n++)   // (air = the glass tube: kept)
                                cv.set(x, y, z, (hash3(t.seed, x, y, z, 0x5EA) & 7) == 0 ? tuffB : deep);
                        }
                    }
                    // cobwebs in the abandoned rooms
                    if (s.ruin()) for (int y = sc.colMin[c] + 1; y < sc.colMax[c]; y++) {
                        int wy = oy + y;
                        if (cv.type(x, wy, z).isAir() && cv.type(x, wy + 1, z).isSolid() && (hash3(t.seed, x, wy, z, 0x5EB) & 63) == 0) cv.set(x, wy, z, bd("minecraft:cobweb"));
                    }
                }
            // (owner: no glass round the dry builds: their insides are air, the sea stands still at the openings)
            // the entrance (under the sea it stays water)
            if (!dry) for (long k : door) {
                int lx = (int) (k >> 40), ly = (int) ((k >> 20) & 0xFFFFF), lz = (int) (k & 0xFFFFF);
                if ((s.shape() == Layout.Shape.SEABED || s.shape() == Layout.Shape.SEA) && oy + ly <= Layout.SEA) cv.set(ox + lx, oy + ly, oz + lz, WorldGen.Blocks.WATER);
                else if (!sc.besideSource(lx, ly, lz)) cv.set(ox + lx, oy + ly, oz + lz, WorldGen.Blocks.AIR);
            }
            // AUDIT: the builds' own water (moats, ponds, fountains) ran out wherever the cell beside or under a source was
            // open: at the edge of the schematic, or where the builder left a gap. Those cells get a block.
            if (!sc.plugs.isEmpty() && s.shape() != Layout.Shape.SEABED && s.shape() != Layout.Shape.SEA) {
                BlockData plug = bd(s.ruin() ? "minecraft:mossy_cobblestone" : "minecraft:stone_bricks");
                for (long k : sc.plugs) {
                    int x = ox + (int) (k >> 40) - 1, y = oy + (int) ((k >> 20) & 0xFFFFF) - 1, z = oz + (int) (k & 0xFFFFF) - 1;
                    if (cv.in(x, y, z) && cv.type(x, y, z).isAir()) cv.set(x, y, z, plug);
                }
            }
        }
    }

    /**
     * AUDIT: vanilla's decoration step runs AFTER we draw the builds, and it treats their plain stone like any rock: ore, gravel,
     * dirt, granite blobs in the walls, water springs out of them (the Himeji castle is 19% plain stone, the Giant Tower 38%,
     * the Ghost statue 19%). So once a chunk is fully generated, every cell of a build that isn't what the build says is put
     * back. Returns how many blocks it fixed. Only cells the build owns (never the air round it: snow, vines, trees stay).
     */
    static int heal(Terrain t, org.bukkit.Chunk ch) {
        if (!ready) return 0;
        int bx = ch.getX() << 4, bz = ch.getZ() << 4, fixed = 0;
        int minY = ch.getWorld().getMinHeight(), maxY = ch.getWorld().getMaxHeight();
        for (Layout.Site s : placed(t)) {
            Schematic sc = LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, oy = oy(t, s, sc);
            if (ox > bx + 15 || ox + sc.sx - 1 < bx || oz > bz + 15 || oz + sc.sz - 1 < bz) continue;
            Set<Long> door = ENTRANCES.getOrDefault(s.file(), Set.of());
            for (int x = Math.max(bx, ox); x <= Math.min(bx + 15, ox + sc.sx - 1); x++)
                for (int z = Math.max(bz, oz); z <= Math.min(bz + 15, oz + sc.sz - 1); z++) {
                    int lx = x - ox, lz = z - oz, c = lx * sc.sz + lz;
                    if (sc.colMin[c] < 0) continue;
                    for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) {
                        int ly = sc.ys[i], y = oy + ly;
                        if (y < minY || y >= maxY) continue;
                        BlockData b = finalBlock(t, s, sc, x, y, z, lx, ly, lz, sc.palette[sc.idx[i]]);
                        if (b == null || door.contains(pack(lx, ly, lz))) continue;
                        org.bukkit.block.Block at = ch.getBlock(x & 15, y, z & 15);
                        Material want = b.getMaterial(), have = at.getType();
                        if (have == want) continue;
                        if (want.hasGravity() || want.name().endsWith("ANVIL")) continue;   // round 7: see WorldGen.settle
                        if (want.isAir() && !(have == Material.WATER || have == Material.LAVA)) continue;   // a hole in a ruin: only springs are undone
                        at.setBlockData(b, false);
                        fixed++;
                    }
                    // Terraform's trees from the chunks round a build grew through it (a jungle inside the ghost statue): wood,
                    // leaves and vines in a build column's open cells (from its bottom to 6 over its top) go
                    if (s.shape() == Layout.Shape.FLAT || s.shape() == Layout.Shape.BASIN || s.shape() == Layout.Shape.CRATER)
                        for (int ly = sc.colMin[c]; ly <= sc.colMax[c] + 6; ly++) {
                            int y = oy + ly;
                            if (y < minY || y >= maxY || sc.find(lx, ly, lz) >= 0) continue;
                            org.bukkit.block.Block at = ch.getBlock(x & 15, y, z & 15);
                            if (!tree(at.getType())) continue;
                            at.setType(Material.AIR, false);
                            fixed++;
                        }
                }
        }
        return fixed;
    }

    static BlockData dryOf(BlockData b) {
        if (!(b instanceof org.bukkit.block.data.Waterlogged w) || !w.isWaterlogged()) return b;
        org.bukkit.block.data.Waterlogged c = (org.bukkit.block.data.Waterlogged) b.clone();
        c.setWaterlogged(false);
        return c;
    }

    static boolean tree(Material m) {
        return org.bukkit.Tag.LEAVES.isTagged(m) || org.bukkit.Tag.LOGS.isTagged(m) || m == Material.VINE || m == Material.COCOA
                || m == Material.BAMBOO || m == Material.MANGROVE_ROOTS || m == Material.MOSS_CARPET || m == Material.PALE_HANGING_MOSS;
    }

    private static final Map<BlockData, BlockData> WET = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * What a build's cell really becomes in the world (the same answer for {@link #paint} and {@link #heal}); null = leave
     * what's there. Ruins decay, but never where that would let the build's own water out. Under the sea (a sunk build) holes
     * stay water, waterloggable blocks are waterlogged, and things water would wash away aren't placed.
     */
    static BlockData finalBlock(Terrain t, Layout.Site s, Schematic sc, int x, int y, int z, int lx, int ly, int lz, BlockData raw) {
        BlockData b = raw;
        if (raw == STRIPPED && STRIPPED != null) return null;
        if (sc.floatingAt(lx, ly, lz)) return null;
        if (STRIP_GROUND.contains(s.file()) && ly < 45) {                  // the cliff's own little jungle trees and vines
            Material m0 = raw.getMaterial();
            if (m0 == Material.JUNGLE_LOG || m0 == Material.JUNGLE_LEAVES || m0 == Material.JUNGLE_WOOD || m0 == Material.VINE) return null;
        }
        Integer crop = CROP.get(s.file());
        if (crop != null && ly > crop) return null;
        Material rm = raw.getMaterial();
        // owner: "why is there grown potatoes? make it little to no food" / "why is the nether portal lit up?"
        if (rm == Material.NETHER_PORTAL || rm == Material.END_PORTAL || rm == Material.END_GATEWAY) return WorldGen.Blocks.AIR;
        if (FOOD.contains(rm)) return WorldGen.Blocks.AIR;
        if (rm == Material.FARMLAND) return bd((hash3(t.seed, x, y, z, 0xF0D) & 1) == 0 ? "minecraft:coarse_dirt" : "minecraft:rooted_dirt");
        // owner: "random torches floating": a wall torch / lantern / sign whose wall isn't there (ruined, or the builder's gap)
        if (raw instanceof org.bukkit.block.data.Directional dir && WALL_HUNG.contains(rm)) {
            org.bukkit.block.BlockFace f = dir.getFacing();
            int bi = sc.find(lx - f.getModX(), ly, lz - f.getModZ());
            BlockData wall = bi < 0 ? null : s.ruin() ? ruin(t, s, sc, x - f.getModX(), y, z - f.getModZ(), ly, sc.palette[bi]) : sc.palette[bi];
            if (wall == null || !wall.getMaterial().isSolid()) return null;
        }
        if (s.ruin()) {
            b = ruin(t, s, sc, x, y, z, ly, raw);
            if (b != raw && (b == null || b.getMaterial().isAir()) && sc.besideSource(lx, ly, lz)) b = raw;
            // AUDIT: holes punched under the sea filled with water and left hundreds of lone blocks floating (Pirate City's
            // lower town, the Giant Tower): below the water a ruin is cracked and mossy, but whole
            if ((b == null || b.getMaterial().isAir()) && y <= Layout.SEA && (s.shape() == Layout.Shape.SEA || s.shape() == Layout.Shape.SEABED)) b = raw;
        }
        if (b == null) return null;
        if (needsGround(b.getMaterial()) && ly > 0) {
            // round 7 (audit): grass, flowers, carpets, snow and rails stood on nothing where the ruin had taken the block under them
            int bi = sc.find(lx, ly - 1, lz);
            BlockData under = bi < 0 ? null : (s.ruin() ? ruin(t, s, sc, x, y - 1, z, ly - 1, sc.palette[bi]) : sc.palette[bi]);
            if (under == null || !under.getMaterial().isSolid() && under.getMaterial() != b.getMaterial()) return null;
        }
        if (s.shape() == Layout.Shape.DOME && ly <= sc.floorY && b.getMaterial() == Material.WATER) return bd("minecraft:sand");   // the base's sea = the dome's sandy floor
        if (DRY.contains(s.file()) && interior(sc, lx, ly, lz)) return b.getMaterial() == Material.WATER || b.getMaterial() == Material.KELP
                || b.getMaterial() == Material.KELP_PLANT || b.getMaterial() == Material.SEAGRASS || b.getMaterial() == Material.TALL_SEAGRASS ? WorldGen.Blocks.AIR : dryOf(b);   // a dry build's inside: as built, nothing wet
        if ((s.shape() == Layout.Shape.SEABED || s.shape() == Layout.Shape.SEA) && y <= Layout.SEA) {   // (the sea surface is y SEA itself)
            Material m = b.getMaterial();
            if (m.isAir() || m == Material.WATER) return null;
            if (b instanceof org.bukkit.block.data.Waterlogged) {
                return WET.computeIfAbsent(b, k -> { try { org.bukkit.block.data.Waterlogged w = (org.bukkit.block.data.Waterlogged) k.clone(); w.setWaterlogged(true); return w; } catch (Throwable e) { return k; } });
            }
            if (!m.isSolid() || DRY_ONLY.contains(m)) return null;   // audit: cactus / cane / bamboo stood under the sea (pirate city)
        }
        return b;
    }

    static final Set<Material> DRY_ONLY = EnumSet.of(Material.CACTUS, Material.SUGAR_CANE, Material.BAMBOO, Material.BAMBOO_SAPLING,
            Material.FIRE, Material.SOUL_FIRE, Material.CAMPFIRE, Material.SOUL_CAMPFIRE, Material.FARMLAND);

    static final Set<Material> LIGHTS = EnumSet.of(Material.TORCH, Material.WALL_TORCH, Material.LANTERN, Material.SOUL_LANTERN,
            Material.SOUL_TORCH, Material.SOUL_WALL_TORCH, Material.GLOWSTONE, Material.SEA_LANTERN, Material.SHROOMLIGHT, Material.REDSTONE_LAMP,
            Material.CANDLE, Material.END_ROD, Material.JACK_O_LANTERN);

    /** The abandoned look: holes (more toward the top), cracked / mossy stone, broken glass, no lights. null = leave air. */
    static BlockData ruin(Terrain t, Layout.Site s, Schematic sc, int x, int y, int z, int ly, BlockData b) {
        Material m = b.getMaterial();
        if (ly <= sc.floorY + 1) return b;                                   // keep the floor whole
        double f = (double) ly / Math.max(1, sc.sy);
        long cl = hash3(t.seed ^ s.file().hashCode(), x >> 2, y >> 2, z >> 2, 0x2A1);   // 4x4x4 clusters
        long one = hash3(t.seed, x, y, z, 0x2A2);
        double hole = 0.03 + 0.20 * f * f;
        if ((cl & 1023) / 1024.0 < hole && (one & 3) != 0) return WorldGen.Blocks.AIR;
        String n = m.name();
        int r = (int) (one >>> 8 & 255);
        if (LIGHTS.contains(m) || n.endsWith("_CANDLE")) return r < 200 ? WorldGen.Blocks.AIR : b;
        if (n.contains("GLASS")) return r < 110 ? WorldGen.Blocks.AIR : b;
        if (n.endsWith("_BED")) return WorldGen.Blocks.AIR;
        if (n.endsWith("_CARPET")) return r < 120 ? WorldGen.Blocks.AIR : b;
        if (m == Material.STONE_BRICKS) return r < 70 ? bd("minecraft:cracked_stone_bricks") : r < 130 ? bd("minecraft:mossy_stone_bricks") : b;
        if (m == Material.COBBLESTONE) return r < 90 ? bd("minecraft:mossy_cobblestone") : b;
        if (m == Material.DEEPSLATE_BRICKS) return r < 80 ? bd("minecraft:cracked_deepslate_bricks") : b;
        if (m == Material.DEEPSLATE_TILES) return r < 80 ? bd("minecraft:cracked_deepslate_tiles") : b;
        if (m == Material.POLISHED_BLACKSTONE_BRICKS) return r < 80 ? bd("minecraft:cracked_polished_blackstone_bricks") : b;
        if (m == Material.NETHER_BRICKS) return r < 80 ? bd("minecraft:cracked_nether_bricks") : b;
        if (n.endsWith("_PLANKS") && r < 25) return WorldGen.Blocks.AIR;
        return b;
    }

    /**
     * A doorway 3 wide and 4 tall into the ground floor, from the south (+z) side: from the build's outside edge,
     * straight in through its walls until there's room inside. Pure function of the schematic.
     */
    static Set<Long> entrance(Schematic sc) {
        int gy = sc.floorY + 1;
        int cx = sc.sx / 2;
        List<Long> best = null;
        // the middle, then offsets, from the south and the north side: the SHORTEST way in wins. A way that is already open
        // (no wall at all before the inside) means the build needs no doorway.
        for (int side : new int[]{1, -1}) for (int off : new int[]{0, 6, -6, 12, -12, 20, -20, 30, -30}) {
            int x = cx + off;
            if (x < 2 || x > sc.sx - 3) continue;
            List<Long> cut = new ArrayList<>();
            boolean hitWall = false, inside = false;
            int start = side == 1 ? sc.sz - 1 : 0, open = 0;
            for (int k = 0; k < Math.min(70, sc.sz); k++) {
                int z = start - side * k;
                boolean solid = false;
                for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy < 4; dy++) if (solidAt(sc, x + dx, gy + dy, z)) solid = true;
                if (solid) { hitWall = true; open = 0; for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy < 4; dy++) cut.add(pack(x + dx, gy + dy, z)); }
                else if (hitWall && ++open >= 3) { inside = true; break; }       // 3 clear blocks in a row = a room, not a crack
            }
            if (hitWall && inside && cut.size() <= 3 * 4 * 14 && (best == null || cut.size() < best.size())) best = cut;   // deeper than 14 = not a doorway, a tunnel through the build (the ship)
        }
        return best == null ? new HashSet<>() : new HashSet<>(best);
    }

    static boolean solidAt(Schematic sc, int x, int y, int z) {
        if (x < 0 || z < 0 || x >= sc.sx || z >= sc.sz) return false;
        int c = x * sc.sz + z;
        for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) if (sc.ys[i] == y) return true;
        return false;
    }

    static long pack(int x, int y, int z) { return ((long) x << 40) | ((long) y << 20) | (z & 0xFFFFF); }

    static final Set<Material> GROUND_PLANTS = EnumSet.noneOf(Material.class);
    static final Set<Material> FOOD = EnumSet.of(Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.MELON_STEM,
            Material.PUMPKIN_STEM, Material.ATTACHED_MELON_STEM, Material.ATTACHED_PUMPKIN_STEM, Material.MELON, Material.SWEET_BERRY_BUSH,
            Material.CAKE, Material.COCOA, Material.HAY_BLOCK, Material.CAVE_VINES, Material.CAVE_VINES_PLANT);
    static final Set<Material> WALL_HUNG = EnumSet.of(Material.WALL_TORCH, Material.SOUL_WALL_TORCH, Material.REDSTONE_WALL_TORCH, Material.LADDER,
            Material.OAK_WALL_SIGN, Material.SPRUCE_WALL_SIGN, Material.BIRCH_WALL_SIGN, Material.JUNGLE_WALL_SIGN, Material.DARK_OAK_WALL_SIGN,
            Material.TRIPWIRE_HOOK, Material.LEVER, Material.STONE_BUTTON, Material.OAK_BUTTON, Material.JUNGLE_BUTTON);

    static boolean needsGround(Material m) {
        if (GROUND_PLANTS.isEmpty()) synchronized (GROUND_PLANTS) {
            if (GROUND_PLANTS.isEmpty()) for (String n : new String[]{"SHORT_GRASS", "TALL_GRASS", "FERN", "LARGE_FERN", "DEAD_BUSH", "DANDELION", "POPPY",
                    "BLUE_ORCHID", "ALLIUM", "AZURE_BLUET", "OXEYE_DAISY", "CORNFLOWER", "LILY_OF_THE_VALLEY", "PINK_PETALS", "SNOW", "SWEET_BERRY_BUSH",
                    "SUNFLOWER", "LILAC", "ROSE_BUSH", "PEONY", "RAIL", "POWERED_RAIL", "DETECTOR_RAIL", "ACTIVATOR_RAIL", "TORCHFLOWER", "BROWN_MUSHROOM", "RED_MUSHROOM",
                    "RED_TULIP", "ORANGE_TULIP", "WHITE_TULIP", "PINK_TULIP", "AZALEA", "FLOWERING_AZALEA", "TORCH", "SOUL_TORCH", "REDSTONE_TORCH"}) {
                Material mm = Material.getMaterial(n);
                if (mm != null) GROUND_PLANTS.add(mm);
            }
        }
        return GROUND_PLANTS.contains(m) || m.name().endsWith("_CARPET") || m.name().endsWith("_SAPLING");
    }

    /** The world box of a site (for protection of statues / loot), or null when its schematic didn't load. */
    static int[] box(Terrain t, Layout.Site s) {
        Schematic sc = LOADED.get(s.file());
        if (sc == null) return null;
        int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, oy = oy(t, s, sc);
        return new int[]{ox, oy, oz, ox + sc.sx - 1, oy + sc.sy - 1, oz + sc.sz - 1};
    }
}
