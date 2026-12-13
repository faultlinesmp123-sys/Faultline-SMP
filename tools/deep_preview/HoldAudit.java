package net.faultlinesmp.deep;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.generator.WorldInfo;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.*;

public class HoldAudit {
    static final int Y0 = -64, Y1 = 150, H = Y1 - Y0 + 1;
    static final Map<Long, short[]> CH = new HashMap<>();
    static final List<BlockData> PAL = new ArrayList<>();
    static final Map<BlockData, Short> IDX = new IdentityHashMap<>();
    static final Map<String, Short> BYSTR = new HashMap<>();
    static long seed = 12345;

    static short id(BlockData b) {
        Short s = IDX.get(b);
        if (s != null) return s;
        String k = b.getAsString();
        s = BYSTR.get(k);
        if (s == null) { s = (short) PAL.size(); PAL.add(b); BYSTR.put(k, s); }
        IDX.put(b, s);
        return s;
    }

    static BlockData at(int x, int y, int z) {
        if (y < Y0 || y > Y1) return null;
        short[] c = CH.get(key(x >> 4, z >> 4));
        if (c == null) return null;
        return PAL.get(c[((x & 15) * 16 + (z & 15)) * H + (y - Y0)]);
    }
    static Material m(int x, int y, int z) { BlockData b = at(x, y, z); return b == null ? null : b.getMaterial(); }
    static long key(int cx, int cz) { return ((long) cx << 32) ^ (cz & 0xffffffffL); }

    static void gen(DeepGenerator g, WorldInfo info, int cx, int cz) {
        BlockData[] arr = new BlockData[16 * 16 * 384];
        BlockData air = org.bukkit.Bukkit.createBlockData(Material.AIR);
        ChunkData d = (ChunkData) Proxy.newProxyInstance(HoldAudit.class.getClassLoader(), new Class[]{ChunkData.class}, (pr, mth, a) -> {
            switch (mth.getName()) {
                case "getMinHeight": return -64;
                case "getMaxHeight": return 320;
                case "setBlock": {
                    int x = (int) a[0], y = (int) a[1], z = (int) a[2];
                    if (y < -64 || y >= 320) return null;
                    BlockData b = a[3] instanceof Material mm ? org.bukkit.Bukkit.createBlockData(mm) : a[3] instanceof BlockData bd ? bd : air;
                    arr[(x * 16 + z) * 384 + y + 64] = b; return null;
                }
                case "getType": { int x = (int) a[0], y = (int) a[1], z = (int) a[2]; if (y < -64 || y >= 320) return Material.AIR; BlockData b = arr[(x * 16 + z) * 384 + y + 64]; return b == null ? Material.AIR : b.getMaterial(); }
                case "getBlockData": { int x = (int) a[0], y = (int) a[1], z = (int) a[2]; BlockData b = arr[(x * 16 + z) * 384 + y + 64]; return b == null ? air : b; }
                case "hashCode": return System.identityHashCode(pr);
                case "equals": return pr == a[0];
                default: return null;
            }
        });
        g.generateNoise(info, new Random(1), cx, cz, d);
        short[] s = new short[16 * 16 * H];
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int y = Y0; y <= Y1; y++) {
            BlockData b = arr[(x * 16 + z) * 384 + y + 64];
            s[(x * 16 + z) * H + (y - Y0)] = id(b == null ? air : b);
        }
        CH.put(key(cx, cz), s);
    }

    public static void main(String[] args) throws Exception {
        Set<String> unknown = new TreeSet<>();
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { unknown.add(data); Material mm = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); if (mm == null) throw new IllegalArgumentException(data); return super.createBlockData(mm); }
            } });
        if (args.length > 0) seed = Long.parseLong(args[0]);
        Hold.load(java.util.logging.Logger.getLogger("h"));
        System.out.println("ready " + Hold.ready + " MX " + Hold.MX + " TZ " + Hold.TZ + " DOOR " + Hold.DOOR_X + " WALL_X " + Hold.WALL_X + " castle " + Hold.castle.sx + "x" + Hold.castle.sy + "x" + Hold.castle.sz);
        DeepGenerator g = new DeepGenerator();
        WorldInfo info = (WorldInfo) Proxy.newProxyInstance(HoldAudit.class.getClassLoader(), new Class[]{WorldInfo.class}, (pr, mth, a) -> switch (mth.getName()) {
            case "getSeed" -> seed; case "getMinHeight" -> -64; case "getMaxHeight" -> 320; case "getName" -> "faultline_deep";
            case "getEnvironment" -> org.bukkit.World.Environment.NORMAL; case "getUID" -> new UUID(1, 2); default -> null; });
        int x0 = Hold.HX - 215, x1 = Hold.MX + 14, z0 = Hold.HZ + Hold.CZ - 270, z1 = Hold.HZ + Hold.CZ + 262;
        long t = System.currentTimeMillis(); int n = 0;
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
            int bx = cx * 16, bz = cz * 16;
            boolean need = false;
            for (int ax = 0; ax < 16 && !need; ax += 5) for (int az = 0; az < 16 && !need; az += 5) if (Hold.s(bx + ax - Hold.HX, bz + az - Hold.HZ) < 1.25) need = true;
            if (Math.abs(bz + 8 - Hold.TZ) < 30 && bx + 16 > Hold.HX) need = true;
            if (!need) continue;
            gen(g, info, cx, cz); n++;
        }
        System.out.println("generated " + n + " chunks in " + (System.currentTimeMillis() - t) + " ms (" + (System.currentTimeMillis() - t) / Math.max(1, n) + " ms each)");
        System.out.println("unknown block states: " + unknown);
        for (int y = -63; y <= -38; y++) { StringBuilder sb = new StringBuilder(y + ":"); for (int x = Hold.MX - 6; x <= Hold.MX + 3; x++) { BlockData b = at(x, y, Hold.TZ); sb.append(' ').append(b == null ? "null" : b.getMaterial().name().substring(0, Math.min(6, b.getMaterial().name().length()))); } System.out.println(sb); }
        audit(x0, x1, z0, z1);
        String out = args.length > 1 ? args[1] : ".";
        top(out + "/hold_top.png", x0, z0, x1, z1);
        cut(out + "/hold_cut_x.png", Hold.HX + Hold.PX, true, z0, z1);
        cut(out + "/hold_cut_tunnel.png", Hold.TZ, false, x0, x1);
        cut(out + "/hold_cut_portal.png", Hold.HZ + Hold.PORTAL_Z, false, Hold.HX - 100, Hold.HX + 110);
    }

    static boolean waterish(BlockData b) {
        if (b == null) return false;
        Material m = b.getMaterial();
        if (m == Material.WATER || m == Material.KELP || m == Material.KELP_PLANT || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS || m == Material.BUBBLE_COLUMN) return true;
        return b instanceof org.bukkit.block.data.Waterlogged w && w.isWaterlogged();
    }
    static boolean airish(BlockData b) { return b != null && (b.getMaterial().isAir()); }

    static void audit(int x0, int x1, int z0, int z1) {
        int[][] six = {{1,0,0},{-1,0,0},{0,0,1},{0,0,-1},{0,1,0},{0,-1,0}};
        Map<String, Integer> cnt = new TreeMap<>(); Map<String, String> ex = new HashMap<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int y = -63; y <= 140; y++) {
            BlockData b = at(x, y, z); if (b == null) continue;
            boolean hold = Hold.inside(x, y, z);
            if (airish(b) && hold) {
                for (int[] o : six) {
                    BlockData nb = at(x + o[0], y + o[1], z + o[2]);
                    if (!waterish(nb)) continue;
                    int nx = x + o[0], nz = z + o[2];
                    boolean inner = Hold.roofAt(nx - Hold.HX, nz - Hold.HZ) >= 0;
                    String k = inner ? "hold air next to its own water (ponds / castle)" : "LEAK: hold air next to the sea's water";
                    if (inner && o[1] == -1) continue; // air over a pond's water: fine
                    cnt.merge(k, 1, Integer::sum);
                    String e = ex.getOrDefault(k, ""); if (e.length() < 400) ex.put(k, e + " [" + x + " " + y + " " + z + " -> " + nb.getMaterial() + "]");
                }
            }
            if (hold) {
                Material mm = b.getMaterial();
                if ((mm == Material.SAND || mm == Material.GRAVEL || mm.name().endsWith("CONCRETE_POWDER")) && airish(at(x, y - 1, z))) { cnt.merge("gravity block over air", 1, Integer::sum); ex.merge("gravity block over air", " [" + x + " " + y + " " + z + "]", (a, c) -> a.length() < 300 ? a + c : a); }
            }
        }
        // build cells cut off by the roof
        int cut = 0;
        for (int i = 0; i < 2; i++) {
            Schematic sc = i == 0 ? Hold.castle : Hold.statue;
            for (int lx = 0; lx < sc.sx; lx++) for (int lz = 0; lz < sc.sz; lz++) {
                int c = lx * sc.sz + lz; if (sc.colMax[c] < 0) continue;
                int dx, dz, top;
                if (i == 0) { dx = Hold.CASTLE_X0 + lx; dz = Hold.CASTLE_Z0 + lz; top = Hold.CASTLE_Y0 + sc.colMax[c]; }
                else { dx = Hold.STATUE_X - sc.sx / 2 + (sc.sx - 1 - lx); dz = Hold.STATUE_Z - sc.sz / 2 + (sc.sz - 1 - lz); top = Hold.STATUE_Y + sc.colMax[c]; }
                int r = Hold.roofAt(dx, dz);
                if (r < 0 || top > Hold.GF + r - 2) cut++;
            }
        }
        cnt.put("build columns reaching the roof / outside the cavern", cut);
        // nearest sea water to the cavern (rock thickness)
        int thin = 99;
        for (int x = x0; x <= x1; x += 2) for (int z = z0; z <= z1; z += 2) {
            int r = Hold.roofAt(x - Hold.HX, z - Hold.HZ);
            if (r < 0) continue;
            boolean edge = Hold.roofAt(x - Hold.HX + 2, z - Hold.HZ) < 0 || Hold.roofAt(x - Hold.HX - 2, z - Hold.HZ) < 0 || Hold.roofAt(x - Hold.HX, z - Hold.HZ + 2) < 0 || Hold.roofAt(x - Hold.HX, z - Hold.HZ - 2) < 0;
            if (!edge) continue;
            for (int d = 1; d < 30; d++) {
                boolean w = false;
                for (int[] o : new int[][]{{d,0},{-d,0},{0,d},{0,-d}}) { int rx = x + o[0], rz = z + o[1]; if (Hold.roofAt(rx - Hold.HX, rz - Hold.HZ) >= 0) continue; for (int y = Hold.GF; y <= Hold.GF + r; y += 3) if (waterish(at(rx, y, rz))) w = true; }
                if (w) { thin = Math.min(thin, d); break; }
            }
        }
        cnt.put("thinnest rock between the cavern and sea water (blocks, 99 = none within 30)", thin);
        // the roof over the cavern vs the sea floor above it
        int minCover = 999;
        for (int x = x0; x <= x1; x += 3) for (int z = z0; z <= z1; z += 3) {
            int r = Hold.roofAt(x - Hold.HX, z - Hold.HZ); if (r < 0) continue;
            int y = Hold.GF + r + 1, k = 0;
            while (y + k < Y1 && !waterish(at(x, y + k, z)) && !airish(at(x, y + k, z))) k++;
            minCover = Math.min(minCover, k);
        }
        cnt.put("thinnest roof (blocks of rock over the cavern)", minCover);
        for (var e : cnt.entrySet()) System.out.println(e.getKey() + ": " + e.getValue() + (ex.containsKey(e.getKey()) ? "   e.g." + ex.get(e.getKey()) : ""));
        walk();
    }

    static boolean pass(BlockData b) {
        if (b == null) return false;
        Material m = b.getMaterial();
        if (m.isAir() || waterish(b)) return true;
        String n = m.name();
        return !m.isSolid() || n.endsWith("_DOOR") || n.endsWith("CARPET");
    }
    static boolean water(BlockData b) { return b != null && b.getMaterial() == Material.WATER; }

    /** BFS from the shaft's top down and along to the castle gate, the statue, both portals. */
    static void walk() {
        int sx = Hold.MX - 1, sz = Hold.TZ, sy = -46;
        while (sy < 40 && !water(at(sx, sy, sz))) sy++;
        ArrayDeque<int[]> q = new ArrayDeque<>(); Set<Long> seen = new HashSet<>();
        q.add(new int[]{sx, sy, sz});
        seen.add(pk(sx, sy, sz));
        int[][] hz = {{1,0},{-1,0},{0,1},{0,-1}};
        while (!q.isEmpty()) {
            int[] c = q.poll(); int x = c[0], y = c[1], z = c[2];
            boolean inWater = water(at(x, y, z)) || water(at(x, y + 1, z));
            boolean supported = !pass(at(x, y - 1, z));
            List<int[]> nx = new ArrayList<>();
            for (int[] o : hz) { nx.add(new int[]{x + o[0], y, z + o[1]}); if (supported || inWater) nx.add(new int[]{x + o[0], y + 1, z + o[1]}); }
            nx.add(new int[]{x, y - 1, z});
            if (inWater) nx.add(new int[]{x, y + 1, z});
            for (int[] t : nx) {
                if (Math.abs(t[0] - Hold.HX) > 700 || t[1] < -63 || t[1] > 130) continue;
                if (!pass(at(t[0], t[1], t[2])) || !pass(at(t[0], t[1] + 1, t[2]))) continue;
                if (t[1] > y && !pass(at(x, y + 2, z))) continue;
                if (seen.add(pk(t[0], t[1], t[2]))) q.add(t);
            }
        }
        int[][] goals = {{Hold.HX + Hold.PX, Hold.GF + 1, Hold.HZ + Hold.CASTLE_Z0 - 3}, {Hold.HX + Hold.STATUE_X, Hold.GF + 3, Hold.HZ + Hold.STATUE_Z + 28},
                {Hold.HX + Hold.PORTAL_X[0], Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z - 2}, {Hold.HX + Hold.PORTAL_X[1], Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z - 2},
                {Hold.HX + Hold.PORTAL_X[0], Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z}, {Hold.HX + Hold.PORTAL_X[1], Hold.GF + 3, Hold.HZ + Hold.PORTAL_Z}};
        String[] names = {"castle gate", "statue's dais", "Overworld portal front", "Nether portal front", "Overworld portal opening", "Nether portal opening"};
        System.out.println("walk: from the shaft top " + sx + " " + sy + " " + sz + ", reached " + seen.size() + " cells");
        for (int i = 0; i < goals.length; i++) {
            boolean ok = false;
            for (int dy = -2; dy <= 3 && !ok; dy++) for (int dx = -2; dx <= 2 && !ok; dx++) for (int dz = -2; dz <= 2 && !ok; dz++) if (seen.contains(pk(goals[i][0] + dx, goals[i][1] + dy, goals[i][2] + dz))) ok = true;
            System.out.println("  " + names[i] + ": " + (ok ? "reached" : "NOT REACHED") + " " + Arrays.toString(goals[i]));
        }
    }
    static long pk(int x, int y, int z) { return ((long) (x + 30000) << 36) | ((long) (y + 256) << 26) | (z + 30000); }

    static Color col(BlockData b) {
        if (b == null) return Color.BLACK;
        Material m = b.getMaterial(); String n = m.name();
        if (m.isAir()) return new Color(20, 20, 26);
        if (m == Material.WATER || waterish(b)) return new Color(30, 60, 140);
        if (n.contains("PRISMARINE")) return new Color(60, 150, 140);
        if (m == Material.SEA_LANTERN) return new Color(200, 240, 240);
        if (n.contains("DEEPSLATE")) return new Color(70, 70, 76);
        if (n.contains("TUFF")) return new Color(105, 105, 95);
        if (n.contains("BLACKSTONE") || n.contains("BASALT")) return new Color(45, 40, 45);
        if (n.contains("CRYING")) return new Color(110, 40, 190);
        if (n.contains("BONE") || n.contains("CALCITE") || n.contains("QUARTZ")) return new Color(225, 220, 200);
        if (n.contains("MOSS")) return new Color(80, 110, 40);
        if (n.contains("WARPED")) return new Color(40, 130, 125);
        if (n.contains("SCULK")) return new Color(15, 50, 60);
        if (n.contains("MUD")) return new Color(70, 60, 55);
        if (n.contains("CYAN")) return new Color(30, 140, 150);
        if (n.contains("BLUE")) return new Color(50, 90, 200);
        if (n.contains("AMETHYST")) return new Color(150, 90, 200);
        if (n.contains("SAND")) return new Color(210, 200, 150);
        if (n.contains("DARK_OAK")) return new Color(70, 50, 30);
        if (n.contains("LEAVES")) return new Color(60, 120, 60);
        return new Color(120, 120, 120);
    }

    static void top(String f, int x0, int z0, int x1, int z1) throws Exception {
        BufferedImage im = new BufferedImage(x1 - x0 + 1, z1 - z0 + 1, BufferedImage.TYPE_INT_RGB);
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            Color c = Color.BLACK;
            int r = Hold.roofAt(x - Hold.HX, z - Hold.HZ);
            if (r >= 0) {
                for (int y = Hold.GF + r; y >= -62; y--) { BlockData b = at(x, y, z); if (b != null && !b.getMaterial().isAir()) { double sh = 0.45 + 0.55 * Math.min(1, (y - Hold.GF) / 60.0 + 0.3); Color k = col(b); c = new Color((int) (k.getRed() * sh), (int) (k.getGreen() * sh), (int) (k.getBlue() * sh)); break; } }
            } else {
                // outside: sea floor-ish
                for (int y = 140; y >= -62; y--) { BlockData b = at(x, y, z); if (b != null && !b.getMaterial().isAir() && !waterish(b)) { int v = Math.max(0, Math.min(255, 30 + (y + 64) / 2)); c = new Color(v / 3, v / 3, v / 2); break; } }
                if (Math.abs(z - Hold.TZ) <= 1 && x > Hold.HX && x < Hold.DOOR_X) c = new Color(255, 200, 60);
            }
            im.setRGB(x - x0, z - z0, c.getRGB());
        }
        javax.imageio.ImageIO.write(im, "png", new java.io.File(f)); System.out.println("wrote " + f);
    }

    static void cut(String f, int at, boolean alongZ, int h0, int h1) throws Exception {
        int ya = -64, yb = 140;
        BufferedImage im = new BufferedImage(h1 - h0 + 1, yb - ya + 1, BufferedImage.TYPE_INT_RGB);
        for (int h = h0; h <= h1; h++) for (int y = ya; y <= yb; y++) {
            BlockData b = alongZ ? at(at, y, h) : at(h, y, at);
            im.setRGB(h - h0, yb - y, col(b).getRGB());
        }
        javax.imageio.ImageIO.write(im, "png", new java.io.File(f)); System.out.println("wrote " + f);
    }
}
