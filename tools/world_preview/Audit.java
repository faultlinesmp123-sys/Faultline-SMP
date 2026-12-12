package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.generator.WorldInfo;
import java.lang.reflect.Proxy;
import java.util.*;

/**
 * A deeper look than Scan: for every place worth checking (sites, shrines, the sky city, the canyon, every biome, random
 * spots) it generates a square of chunks and reports
 *   FLOAT   clusters of blocks touching nothing that holds them up (not the floor of the world, not the edge of the square),
 *           by size, with what they are made of (the sky islands are expected to float: they are listed under SKY)
 *   FALL    sand / gravel / concrete powder / anvils over air or water
 *   PLANT   plants, carpets, snow, saplings, flowers on something they can't stand on
 *   LADDER  ladders with nothing behind them
 *   TORCH   standing torches / campfires with nothing under them
 *   WATER / LAVA  a fluid next to air it would flow into
 * Usage: Audit <seed> [nameFilter]
 */
public class Audit {
    static final int MINY = -64, MAXY = 528, H = MAXY - MINY;

    static boolean empty(Material m) {
        return m == null || m.isAir() || m == Material.WATER || m == Material.LAVA || m == Material.LIGHT || m == Material.BUBBLE_COLUMN;
    }

    static final Set<Material> NEEDS_GROUND = EnumSet.noneOf(Material.class);
    static void initPlants() {
        for (Material m : Material.values()) {
            if (m.name().startsWith("LEGACY_")) continue;
            String n = m.name();
            if (n.endsWith("_SAPLING") || n.endsWith("_CARPET") || n.endsWith("_TULIP") || n.endsWith("_MUSHROOM") && !n.contains("BLOCK") && !n.contains("STEM")
                    || n.equals("SHORT_GRASS") || n.equals("TALL_GRASS") || n.equals("FERN") || n.equals("LARGE_FERN") || n.equals("DEAD_BUSH")
                    || n.equals("DANDELION") || n.equals("POPPY") || n.equals("BLUE_ORCHID") || n.equals("ALLIUM") || n.equals("AZURE_BLUET")
                    || n.equals("OXEYE_DAISY") || n.equals("CORNFLOWER") || n.equals("LILY_OF_THE_VALLEY") || n.equals("PINK_PETALS")
                    || n.equals("SNOW") || n.equals("SWEET_BERRY_BUSH") || n.equals("SUGAR_CANE") || n.equals("CACTUS") || n.equals("BAMBOO")
                    || n.equals("CRIMSON_ROOTS") || n.equals("WARPED_ROOTS") || n.equals("NETHER_SPROUTS") || n.equals("AZALEA") || n.equals("FLOWERING_AZALEA")
                    || n.equals("SUNFLOWER") || n.equals("LILAC") || n.equals("ROSE_BUSH") || n.equals("PEONY") || n.equals("RAIL") || n.equals("TORCHFLOWER")
                    || n.equals("WITHER_ROSE") || n.equals("SHORT_DRY_GRASS") || n.equals("TALL_DRY_GRASS") || n.equals("BUSH") || n.equals("FIREFLY_BUSH")
                    || n.equals("LEAF_LITTER") || n.equals("WILDFLOWERS") || n.equals("CAMPFIRE") || n.equals("SOUL_CAMPFIRE") || n.equals("TORCH") || n.equals("SOUL_TORCH"))
                NEEDS_GROUND.add(m);
        }
    }

    /** What may hold a plant up: anything solid, or more of the same tall plant (cane, cactus, bamboo, doubles). */
    static boolean holds(Material below, Material m) {
        if (below == null) return true;
        if (below == m) return true;
        String bn = below.name(), mn = m.name();
        if (mn.equals("SNOW")) return below.isSolid() || below.name().endsWith("_LEAVES");
        if (mn.endsWith("_CARPET")) return !below.isAir();
        if (bn.endsWith("_LEAVES") && (mn.equals("SNOW"))) return true;
        return below.isSolid() || bn.equals("FARMLAND") || bn.equals("DIRT_PATH") || bn.equals("MUD") || bn.endsWith("_SLAB") || bn.endsWith("_STAIRS");
    }

    public static void main(String[] args) throws Exception {
        long seed = Long.parseLong(args[0]);
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public org.bukkit.block.data.BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); return super.createBlockData(m == null ? Material.STONE : m); }
            }
        });
        WorldInfo wi = (WorldInfo) Proxy.newProxyInstance(Audit.class.getClassLoader(), new Class<?>[]{WorldInfo.class}, (o, m, a) -> switch (m.getName()) {
            case "getSeed" -> seed; case "getMinHeight" -> MINY; case "getMaxHeight" -> MAXY; case "getName" -> "world"; case "hashCode" -> 1; default -> null; });
        initPlants();
        TfInit.init(new java.io.File(System.getProperty("java.io.tmpdir"), "tfaudit"));
        TfInit.world("world", seed);
        Sites.load(java.util.logging.Logger.getLogger("audit"));
        WorldGen g = new WorldGen();
        Terrain t = g.terrain(wi);
        List<Object[]> spots = new ArrayList<>();
        // 2.0 rework: builds and shrines move with the seed
        for (Layout.Site s : Sites.placed(t)) spots.add(new Object[]{s.file(), s.x(), s.z(), 4});
        for (Shrines.Placed p : Shrines.placed(t)) spots.add(new Object[]{"shrine:" + p.faction(), p.x(), p.z(), 2});
        spots.add(new Object[]{"ocean:dome", OceanFaction.DX, OceanFaction.DZ, 5});
        spots.add(new Object[]{"ocean:dome-edge", OceanFaction.DX + OceanFaction.DR, OceanFaction.DZ, 3});
        spots.add(new Object[]{"ocean:tower", OceanFaction.TOWER_X, OceanFaction.TOWER_Z, 2});
        spots.add(new Object[]{"ocean:tube", (OceanFaction.DX + Layout.OCEAN_X + 200) / 2, OceanFaction.DZ + 20, 3});
        spots.add(new Object[]{"ocean:rim", Layout.OCEAN_X + OceanFaction.R, Layout.OCEAN_Z, 3});
        spots.add(new Object[]{"sky:ladder", Structures.LADDER_X, Structures.LADDER_Z, 3});
        spots.add(new Object[]{"sky:north", 2100, -1300, 4});
        spots.add(new Object[]{"sky:south", 2100, -700, 4});
        spots.add(new Object[]{"spawn", Layout.SPAWN_X, Layout.SPAWN_Z, 3});
        for (int i = 0; i < Layout.ISLES.size(); i++) {           // each island's middle and its shore
            Layout.Isle is = Layout.ISLES.get(i);
            spots.add(new Object[]{"isle" + i + ":mid", (int) is.x(), (int) is.z(), 3});
            spots.add(new Object[]{"isle" + i + ":shore", (int) (is.x() + is.r() * 0.95), (int) is.z(), 3});
        }
        int sd = 0;                                                // sea landmarks
        for (int ci = -20; ci <= 20 && sd < 6; ci++) for (int cj = -20; cj <= 20 && sd < 6; cj++) {
            int[] f = SeaDetail.feature(t, ci, cj);
            if (f != null) { spots.add(new Object[]{"sea:" + f[0], f[1], f[2], 2}); sd++; }
        }
        // the seam where Terraform's world meets our Farlands
        for (int a = 0; a < 8; a++) {
            double an = a * Math.PI / 4 + 0.3;
            for (int r = 2800; r < 4200; r += 8) {
                int x = (int) (Math.cos(an) * r), z = (int) (Math.sin(an) * r);
                if (t.farlands(x, z) > 0) { spots.add(new Object[]{"seam" + a, x, z, 3}); break; }
            }
        }
        // round 10: the Farlands' vaults and camps (floating chunks are SUPPOSED to float)
        int nv = 0, nc = 0;
        for (int ci = -95; ci <= 95 && (nv < 3 || nc < 3); ci++) for (int cj = -95; cj <= 95; cj++) {
            int[] f = FarGen.feature(t, ci, cj);
            if (f == null) continue;
            if (f[0] == FarGen.Kind.VAULT.ordinal() && nv < 3 && FarGen.vaultSpot(t, f[1], f[2]) != null) { spots.add(new Object[]{"far:vault", f[1], f[2], 1}); nv++; }
            if (f[0] == FarGen.Kind.CAMP.ordinal() && nc < 3) { spots.add(new Object[]{"far:camp", f[1], f[2], 1}); nc++; }
        }
        // the Outer Rim: the Citadel, villages, lighthouses, glitched patches (the patches' floating bits are meant to float)
        spots.add(new Object[]{"rim:citadel", RimGen.CITADEL[0], RimGen.CITADEL[1], 6});
        int rv = 0, rl = 0;
        for (int ci = -25; ci <= 25 && (rv < 2 || rl < 2); ci++) for (int cj = -25; cj <= 25; cj++) {
            int[] v = RimGen.villageAt(t.seed, ci, cj);
            if (v != null && rv < 2) { spots.add(new Object[]{"rim:village", v[0], v[1], 3}); rv++; }
            int[] gl = RimGen.glitchAt(t.seed, ci, cj);
            if (gl != null && spots.stream().filter(o -> "rim:glitch".equals(o[0])).count() < 2) spots.add(new Object[]{"rim:glitch", gl[0], gl[1], 3});
            int[] l = RimGen.lightAt(t.seed, ci, cj);
            if (l != null && rl < 2) { spots.add(new Object[]{"rim:lighthouse", l[0], l[1], 1}); rl++; }
        }
        Random rnd = new Random(seed ^ 99);
        for (int i = 0; i < 10; i++) spots.add(new Object[]{"random", rnd.nextInt(6400) - 3200, rnd.nextInt(6400) - 3200, 3});
        for (int i = 0; i < Broken.CENTERS.length; i++) for (int r : new int[]{5600, 7600, 9400}) {     // the Broken Lands (Chebyshev r along each wedge)
            double an = Math.toRadians(Broken.CENTERS[i]), c = Math.cos(an), sn = Math.sin(an), k = r / Math.max(Math.abs(c), Math.abs(sn));
            spots.add(new Object[]{"broken:" + Broken.Kind.values()[i].name().toLowerCase() + "@" + r, (int) (c * k), (int) (sn * k), 3});
        }
        for (int i = 0; i < 6; i++) { double an = rnd.nextDouble() * Math.PI * 2; int r = 3400 + rnd.nextInt(1400); spots.add(new Object[]{"far:walls", (int) (Math.cos(an) * r), (int) (Math.sin(an) * r), 3}); }

        int problems = 0;
        for (Object[] sp : spots) {
            String name = (String) sp[0];
            if (args.length > 1 && !name.contains(args[1])) continue;
            int cx = ((Number) sp[1]).intValue() >> 4, cz = ((Number) sp[2]).intValue() >> 4, R = ((Number) sp[3]).intValue();
            int W = (2 * R + 1) * 16, X0 = (cx - R) * 16, Z0 = (cz - R) * 16;
            Material[] vol = new Material[W * W * H];
            for (int i = -R; i <= R; i++) for (int j = -R; j <= R; j++) {
                Material[] c = WorldPreview.chunk(g, wi, cx + i, cz + j);
                int ox = (i + R) * 16, oz = (j + R) * 16;
                for (int y = 0; y < H; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++)
                    vol[(y * W + (oz + z)) * W + ox + x] = c[(y * 16 + z) * 16 + x];
            }
            // ---- floating clusters: flood from the world floor and the square's sides, what's left floats
            boolean[] seen = new boolean[vol.length];
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int y = 0; y < H; y++) for (int a = 0; a < W; a++) for (int idx : new int[]{(y * W + a) * W, (y * W + a) * W + W - 1, (y * W) * W + a, (y * W + W - 1) * W + a})
                if (!seen[idx] && !empty(vol[idx]) && (y == 0 || true)) { seen[idx] = true; q.add(idx); }
            for (int z = 0; z < W; z++) for (int x = 0; x < W; x++) { int idx = z * W + x; if (!seen[idx] && !empty(vol[idx])) { seen[idx] = true; q.add(idx); } }
            flood(vol, seen, q, W);
            Map<String, Integer> floatMat = new TreeMap<>();
            List<String> floats = new ArrayList<>();
            int floatBlocks = 0, skyBlocks = 0, clusters = 0, buildBlocks = 0;
            for (int i = 0; i < vol.length; i++) {
                if (seen[i] || empty(vol[i])) continue;
                seen[i] = true; q.add(i);
                List<Integer> comp = flood(vol, seen, q, W);
                int y = i / (W * W), z = (i / W) % W, x = i % W;
                int wx = X0 + x, wy = y + MINY, wz = Z0 + z;
                Map<Material, Integer> mats = new HashMap<>();
                for (int k : comp) mats.merge(vol[k], 1, Integer::sum);
                Material top = mats.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
                boolean sky = wy > Layout.SEA + 10 && t.surfaceWeight(B.SKY_ISLES, wx, wz) > 0.15;
                if (sky && comp.size() > 40) { skyBlocks += comp.size(); continue; }
                // 2.0 rework: a build's own details (lanterns, banners, chains, floating lights) are the owner's design;
                // only TERRAIN floating in or round a build is ours to fix
                if (!NATURAL.contains(top) && inBuild(t, wx, wy, wz)) { buildBlocks += comp.size(); continue; }
                clusters++; floatBlocks += comp.size();
                for (var e : mats.entrySet()) floatMat.merge(e.getKey().name(), e.getValue(), Integer::sum);
                if (floats.size() < 6) floats.add(comp.size() + "x" + top + "@" + wx + "," + wy + "," + wz);
            }
            // ---- local checks
            int fall = 0, plant = 0, ladder = 0, water = 0, lava = 0;
            String eFall = "", ePlant = "", eLadder = "", eWater = "", eLava = "";
            int inB = 0;
            for (int y = 1; y < H - 1; y++) for (int z = 1; z < W - 1; z++) for (int x = 1; x < W - 1; x++) {
                int i = (y * W + z) * W + x;
                Material m = vol[i];
                if (m == null || m.isAir()) continue;
                Material below = vol[i - W * W];
                String n = m.name();
                boolean quiet = (NEEDS_GROUND.contains(m) || m == Material.LADDER || m == Material.WATER || m == Material.LAVA) && !NATURAL.contains(below)
                        && inBuild(t, X0 + x, y + MINY, Z0 + z);
                if (quiet) { inB++; continue; }
                if ((m == Material.SAND || m == Material.GRAVEL || m == Material.RED_SAND || m == Material.SUSPICIOUS_SAND || m == Material.SUSPICIOUS_GRAVEL || n.endsWith("CONCRETE_POWDER") || n.endsWith("ANVIL"))
                        && (below.isAir() || below == Material.WATER || below == Material.LAVA)) { if (fall++ == 0) eFall = n + "@" + (X0 + x) + "," + (y + MINY) + "," + (Z0 + z); }
                else if (NEEDS_GROUND.contains(m) && !holds(below, m)) { if (plant++ < 1) ePlant = n + " on " + below + "@" + (X0 + x) + "," + (y + MINY) + "," + (Z0 + z); }
                else if (m == Material.LADDER) {
                    boolean back = vol[i + 1].isSolid() || vol[i - 1].isSolid() || vol[i + W].isSolid() || vol[i - W].isSolid();
                    if (!back && ladder++ == 0) eLadder = (X0 + x) + "," + (y + MINY) + "," + (Z0 + z);
                } else if (m == Material.WATER || m == Material.LAVA) {
                    boolean leak = below.isAir() || vol[i + 1].isAir() || vol[i - 1].isAir() || vol[i + W].isAir() || vol[i - W].isAir();
                    if (leak) { if (m == Material.WATER) { if (water++ == 0) eWater = (X0 + x) + "," + (y + MINY) + "," + (Z0 + z); } else if (lava++ == 0) eLava = (X0 + x) + "," + (y + MINY) + "," + (Z0 + z); }
                }
            }
            boolean bad = clusters > 0 || fall > 0 || plant > 0 || ladder > 0 || water > 0 || lava > 0;
            if (bad) problems++;
            StringBuilder sb = new StringBuilder(String.format("%-30s", name));
            if (clusters > 0) sb.append(" FLOAT ").append(clusters).append(" clusters/").append(floatBlocks).append(" blocks ").append(top(floatMat)).append(" e.g. ").append(floats);
            if (buildBlocks > 0) sb.append(" (build details ").append(buildBlocks).append(")");
            if (skyBlocks > 0) sb.append(" (sky islands ").append(skyBlocks).append(")");
            if (fall > 0) sb.append(" FALL ").append(fall).append(" ").append(eFall);
            if (plant > 0) sb.append(" PLANT ").append(plant).append(" ").append(ePlant);
            if (ladder > 0) sb.append(" LADDER ").append(ladder).append(" ").append(eLadder);
            if (water > 0) sb.append(" WATER ").append(water).append(" ").append(eWater);
            if (lava > 0) sb.append(" LAVA ").append(lava).append(" ").append(eLava);
            if (inB > 0) sb.append(" (in builds: ").append(inB).append(" plant/fluid/ladder cells)");
            if (!bad) sb.append(" ok");
            System.out.println(sb);
        }
        System.out.println("AREAS WITH PROBLEMS: " + problems);
        Runtime.getRuntime().halt(0);
    }

    static final Set<Material> NATURAL = EnumSet.noneOf(Material.class);
    static {
        for (String n : new String[]{"GRASS_BLOCK", "DIRT", "COARSE_DIRT", "PODZOL", "MYCELIUM", "STONE", "DEEPSLATE", "TUFF", "ANDESITE", "DIORITE", "GRANITE",
                "SAND", "RED_SAND", "SANDSTONE", "RED_SANDSTONE", "GRAVEL", "CLAY", "MUD", "SNOW_BLOCK", "CALCITE", "TERRACOTTA", "MOSS_BLOCK", "ROOTED_DIRT"})
            NATURAL.add(Material.valueOf(n));
    }

    static boolean inBuild(Terrain t, int x, int y, int z) {
        for (Layout.Site s : Sites.placed(t)) {
            int[] b = Sites.box(t, s);
            if (b != null && x >= b[0] - 2 && x <= b[3] + 2 && z >= b[2] - 2 && z <= b[5] + 2 && y >= b[1] - 2 && y <= b[4] + 2) return true;
        }
        for (Shrines.Placed p : Shrines.placed(t)) if (Math.abs(x - p.x()) <= Shrines.HALF + 2 && Math.abs(z - p.z()) <= Shrines.HALF + 2) return true;
        return OceanFaction.near(x, z, 0) && y < Layout.SEA;
    }

    static String top(Map<String, Integer> m) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        l.sort((a, b) -> b.getValue() - a.getValue());
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < Math.min(5, l.size()); i++) sb.append(i > 0 ? " " : "").append(l.get(i).getKey()).append("=").append(l.get(i).getValue());
        return sb.append("]").toString();
    }

    static List<Integer> flood(Material[] vol, boolean[] seen, ArrayDeque<Integer> q, int W) {
        List<Integer> comp = new ArrayList<>();
        int plane = W * W;
        while (!q.isEmpty()) {
            int i = q.poll();
            comp.add(i);
            int x = i % W, z = (i / W) % W, y = i / plane;
            if (x > 0) push(vol, seen, q, i - 1);
            if (x < W - 1) push(vol, seen, q, i + 1);
            if (z > 0) push(vol, seen, q, i - W);
            if (z < W - 1) push(vol, seen, q, i + W);
            if (y > 0) push(vol, seen, q, i - plane);
            if (y < H - 1) push(vol, seen, q, i + plane);
        }
        return comp;
    }

    static void push(Material[] vol, boolean[] seen, ArrayDeque<Integer> q, int i) {
        if (!seen[i] && !empty(vol[i])) { seen[i] = true; q.add(i); }
    }
}
