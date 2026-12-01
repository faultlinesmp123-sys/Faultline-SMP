package net.faultlinesmp.world;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;
/**
 * Pictures of the Infernal (local coordinates): InfernalPreview <mode> <args...> <out.png> [scale]
 *   top  x0 z0 x1 z1 yMax      looking down from yMax (height-shaded)
 *   plan x0 z0 x1 z1 y         the blocks AT y (a floor plan); air shows what's under it, dimmed
 *   cutz z x0 x1 y0 y1 depth   a section at z, looking north (+depth blocks behind it, dimmed)
 *   cutx x z0 z1 y0 y1 depth   a section at x, looking west
 *   stats                       counts blocks, checks lava next to air in the prison
 */
public class InfernalPreview {
    static final Map<Long, Infernal.Buf> cache = new HashMap<>();
    static BlockData at(int x, int y, int z) {
        if (y < 1 || y > 255) return null;
        int bx = Math.floorDiv(x + Infernal.CX, 16) * 16 - Infernal.CX, bz = Math.floorDiv(z + Infernal.CZ, 16) * 16 - Infernal.CZ;
        long k = ((long) bx << 32) ^ (bz & 0xffffffffL);
        Infernal.Buf f = cache.get(k);
        if (f == null) { if (cache.size() > 1500) cache.clear(); f = Infernal.paint(bx, bz); cache.put(k, f); }
        return f.get(x, y, z);
    }
    static Color col(Material m) {
        String n = m.name();
        if (m == Material.LAVA) return new Color(255, 120, 10);
        if (m == Material.FIRE) return new Color(255, 200, 40);
        if (m == Material.SOUL_FIRE || n.contains("SOUL_LANTERN") || n.contains("SOUL_CAMPFIRE")) return new Color(60, 220, 230);
        if (m == Material.NETHERRACK) return new Color(110, 40, 40);
        if (m == Material.CRIMSON_NYLIUM) return new Color(150, 30, 35);
        if (n.contains("NETHER_WART")) return new Color(120, 5, 10);
        if (n.contains("RED_NETHER")) return new Color(75, 10, 12);
        if (n.contains("NETHER_BRICK")) return new Color(50, 24, 28);
        if (n.contains("BLACKSTONE")) return n.contains("GILDED") ? new Color(120, 95, 40) : n.contains("CHISELED") ? new Color(70, 62, 78) : new Color(44, 40, 50);
        if (n.contains("BASALT")) return new Color(82, 82, 88);
        if (m == Material.MAGMA_BLOCK) return new Color(190, 80, 20);
        if (m == Material.OBSIDIAN) return new Color(22, 16, 34);
        if (m == Material.CRYING_OBSIDIAN) return new Color(70, 20, 150);
        if (n.contains("AMETHYST") || n.contains("PURPLE")) return new Color(150, 90, 200);
        if (m == Material.SHROOMLIGHT || n.contains("FROGLIGHT") || m == Material.GLOWSTONE) return new Color(255, 190, 110);
        if (n.contains("BONE") || n.contains("QUARTZ") || m == Material.CALCITE) return new Color(232, 226, 205);
        if (n.contains("DRIPSTONE")) return new Color(150, 115, 90);
        if (n.contains("CRIMSON")) return new Color(120, 50, 75);
        if (n.contains("WARPED")) return new Color(40, 130, 125);
        if (n.contains("IRON_BARS") || n.contains("CHAIN")) return new Color(150, 155, 165);
        if (n.contains("COPPER_GRATE")) return new Color(200, 120, 80);
        if (n.contains("RED_STAINED") || n.contains("RED_CONCRETE") || n.contains("RED_WALL_BANNER") || n.contains("RED_CARPET")) return new Color(200, 40, 40);
        if (m == Material.LEVER || n.contains("BUTTON")) return new Color(60, 255, 60);
        if (m == Material.REDSTONE_LAMP) return new Color(255, 255, 0);
        if (m == Material.SOUL_SOIL || m == Material.SOUL_SAND) return new Color(80, 62, 50);
        if (m == Material.LADDER) return new Color(170, 130, 70);
        Color c = Side.col(m); return c == null ? new Color(110, 110, 110) : c;
    }
    static Color dim(Color c, double f) { return new Color((int) (c.getRed() * f), (int) (c.getGreen() * f), (int) (c.getBlue() * f)); }
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); if (m == null) System.err.println("UNKNOWN BLOCK " + data); return super.createBlockData(m == null ? Material.STONE : m); }
            } });
        Infernal.load(java.util.logging.Logger.getLogger("i"));
        if (!Infernal.ready) { System.out.println("NOT READY"); return; }
        String mode = a[0];
        if (mode.equals("stats")) { stats(); return; }
        int[] v = new int[6]; for (int i = 0; i < 6 && i + 1 < a.length && !a[i + 1].endsWith(".png"); i++) v[i] = Integer.parseInt(a[i + 1]);
        String out = a[a.length - 2].endsWith(".png") ? a[a.length - 2] : a[a.length - 1];
        int sc = a[a.length - 2].endsWith(".png") ? Integer.parseInt(a[a.length - 1]) : 2;
        BufferedImage im;
        if (mode.equals("top") || mode.equals("plan")) {
            int x0 = v[0], z0 = v[1], x1 = v[2], z1 = v[3], yy = v[4];
            im = new BufferedImage((x1 - x0 + 1) * sc, (z1 - z0 + 1) * sc, BufferedImage.TYPE_INT_RGB);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                Color c = new Color(0, 0, 0);
                boolean seenAir = mode.equals("plan") || yy < 200;
                for (int y = yy; y > Math.max(1, yy - (mode.equals("plan") ? 14 : 250)); y--) {
                    BlockData b = at(x, y, z);
                    if (b == null) { if (mode.equals("top") && y < 128) { c = new Color(30, 12, 12); break; } continue; }
                    if (b.getMaterial().isAir()) { seenAir = true; continue; }
                    if (!seenAir) continue;
                    double f = mode.equals("plan") ? (y == yy ? 1 : 0.5 - (yy - y) * 0.025) : 0.35 + 0.65 * Math.max(0, Math.min(1, (y - 92) / 60.0));
                    c = dim(col(b.getMaterial()), Math.max(0.12, f)); break;
                }
                for (int i = 0; i < sc; i++) for (int j = 0; j < sc; j++) im.setRGB((x - x0) * sc + i, (z - z0) * sc + j, c.getRGB());
            }
        } else {
            boolean cz = mode.equals("cutz");
            int p = v[0], h0 = v[1], h1 = v[2], y0 = v[3], y1 = v[4], depth = v[5];
            im = new BufferedImage((h1 - h0 + 1) * sc, (y1 - y0 + 1) * sc, BufferedImage.TYPE_INT_RGB);
            for (int h = h0; h <= h1; h++) for (int y = y0; y <= y1; y++) {
                Color c = new Color(8, 8, 14);
                for (int d = 0; d <= depth; d++) {
                    BlockData b = cz ? at(h, y, p - d) : at(p - d, y, h);
                    if (b == null) { if (d == 0) c = new Color(40, 16, 16); if (d == 0) break; continue; }
                    if (b.getMaterial().isAir()) continue;
                    c = dim(col(b.getMaterial()), d == 0 ? 1 : Math.max(0.15, 0.6 - 0.45 * d / (double) depth)); break;
                }
                for (int i = 0; i < sc; i++) for (int j = 0; j < sc; j++) im.setRGB((h - h0) * sc + i, (y1 - y) * sc + j, c.getRGB());
            }
        }
        javax.imageio.ImageIO.write(im, "png", new java.io.File(out));
        System.out.println("wrote " + out);
    }
    static boolean gateCell(int x, int y, int z) {
        for (InfernalPrison.Gate g : InfernalPrison.GATES.values()) if (x >= g.x0 && x <= g.x1 && y >= g.y0 && y <= g.y1 && z >= g.z0 && z <= g.z1) return true;
        return false;
    }
    static boolean bridgeCell(int x, int y, int z) { return false; }
    static boolean doorCell(int x, int y, int z) { int[] d = InfernalPrison.door(x, y, z); return d != null && y <= d[1] + 1; }
    static boolean open(int x, int y, int z) {
        if (gateCell(x, y, z) || doorCell(x, y, z)) return true;
        if (bridgeCell(x, y, z)) return false;
        BlockData b = at(x, y, z); if (b == null) return false;
        Material m = b.getMaterial();
        return m.isAir() || !m.isSolid() || m == Material.LADDER;
    }
    static boolean floor(int x, int y, int z) {
        if (bridgeCell(x, y, z)) return true;
        if (gateCell(x, y, z) || doorCell(x, y, z)) return false;
        BlockData b = at(x, y, z); if (b == null) return false;
        Material m = b.getMaterial();
        return m.isSolid() && m != Material.LADDER && !m.name().endsWith("_WALL") && m != Material.IRON_BARS && m != Material.LAVA;
    }
    static boolean ladder(int x, int y, int z) { BlockData b = at(x, y, z); return b != null && b.getMaterial() == Material.LADDER; }
    static boolean stand(int x, int y, int z) { return open(x, y, z) && open(x, y + 1, z) && (floor(x, y - 1, z) || ladder(x, y, z)); }
    /** Walks from the Descent's door: which of the named places can be reached on foot (gates open, the Vault's bridge out). */
    static void walk() {
        Set<Long> seen = new HashSet<>(); ArrayDeque<int[]> q = new ArrayDeque<>();
        int[] start = {Infernal.HEAD_X, Infernal.FLOOR + 1, Infernal.HEAD_Z - 10};
        q.add(start); seen.add(key(start[0], start[1], start[2]));
        int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] o : d) for (int dy = 1; dy >= -3; dy--) {
                int x = c[0] + o[0], y = c[1] + dy, z = c[2] + o[1];
                if (x < -245 || x > 300 || z < 0 || z > 180 || y < 12 || y > Infernal.FLOOR + 4) continue;
                if (!stand(x, y, z)) continue;
                if (dy == 1 && !open(c[0], c[1] + 2, c[2])) continue;
                if (dy < 0 && !(open(x, c[1], z) && open(x, c[1] + 1, z))) continue;
                if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                break;
            }
            for (int dy = -1; dy <= 1; dy += 2) if (ladder(c[0], c[1], c[2]) || ladder(c[0], c[1] + dy, c[2])) { int y = c[1] + dy; if ((ladder(c[0], y, c[2]) || open(c[0], y, c[2])) && open(c[0], y + 1, c[2]) && seen.add(key(c[0], y, c[2]))) q.add(new int[]{c[0], y, c[2]}); }
        }
        int D = InfernalPrison.DECK, GG = InfernalPrison.G, OX = InfernalPrison.OX;
        Map<String, int[]> want = new LinkedHashMap<>();
        want.put("terrace", new int[]{140, D + 1, 90}); want.put("roundel", new int[]{60, D + 1, 90}); want.put("the Maw", new int[]{17 + OX, D + 1, 90}); want.put("scanner hall", new int[]{9 + OX, D + 1, 90});
        want.put("guard booth", new int[]{8 + OX, D + 1, 100}); want.put("visiting room", new int[]{7 + OX, D + 1, 70}); want.put("interrogation", new int[]{2 + OX, D + 1, 110}); want.put("curtain corridor", new int[]{-13 + OX, D + 1, 90});
        want.put("the Walk", new int[]{-70, D + 1, 90}); want.put("library", new int[]{-57, D + 1, 30}); want.put("library gallery", new int[]{-68, D + 7, 30}); want.put("armory", new int[]{-50, D + 1, 66}); want.put("mess hall", new int[]{-40, D + 1, 145});
        want.put("pit middle", new int[]{InfernalPrison.PCX + 8, D + 1, 90}); want.put("vault", new int[]{InfernalPrison.PCX + 2, 41, 90});
        for (int k = 0; k < InfernalPrison.TIERS; k++) { int ty = InfernalPrison.T0 + k * 5; want.put("tier " + ty + " west walk", new int[]{InfernalPrison.PX0 + 1, ty + 1, 100}); }
        want.put("gallery", new int[]{-2 + OX, GG + 1, 80}); want.put("commander", new int[]{-66, GG + 1, 90}); want.put("barracks", new int[]{5 + OX, GG + 1, 55}); want.put("skywalk N", new int[]{20, GG + 1, 30}); want.put("skywalk S", new int[]{20, GG + 1, 150});
        want.put("tower N deck", new int[]{60, D + 1, 30}); want.put("tower N lookout", new int[]{60, 73, 33}); want.put("tower S deck", new int[]{60, D + 1, 150}); want.put("tower S lookout", new int[]{60, 73, 147});
        int bad = 0;
        for (Map.Entry<String, int[]> e : want.entrySet()) if (!seen.contains(key(e.getValue()[0], e.getValue()[1], e.getValue()[2]))) { bad++; System.out.println("CAN'T REACH " + e.getKey() + " " + Arrays.toString(e.getValue()) + " stand=" + stand(e.getValue()[0], e.getValue()[1], e.getValue()[2])); }
        int cells = 0;
        for (int[] c : InfernalPrison.CELLS) if (seen.contains(key(c[0], c[1], c[2]))) cells++; else if (bad++ < 12) System.out.println("CAN'T REACH cell " + Arrays.toString(c));
        System.out.println("walk: " + seen.size() + " standable spots reached, " + cells + " / " + InfernalPrison.CELLS.size() + " cells, " + bad + " problems");
        // every control can be clicked from somewhere you can stand
        for (InfernalPrison.Ctl c : InfernalPrison.CTLS) { boolean ok = false; for (int dx = -2; dx <= 2 && !ok; dx++) for (int dz = -2; dz <= 2 && !ok; dz++) for (int dy = -2; dy <= 1; dy++) if (seen.contains(key(c.x + dx, c.y + dy, c.z + dz))) { ok = true; break; } if (!ok) System.out.println("control out of reach: " + c.role + " " + c.x + " " + c.y + " " + c.z); }
    }
    static long key(int x, int y, int z) { return ((long) (x + 2048) << 40) | ((long) y << 20) | (z + 2048); }

    static void stats() {
        walk();
        // the prison: lava sources / falls with open air beside them at walking levels, floating gravity-less checks
        int leaks = 0, n = 0; Map<Material, Integer> count = new TreeMap<>();
        for (int x = InfernalPrison.X0; x <= InfernalPrison.X1; x++) for (int z = InfernalPrison.Z0; z <= InfernalPrison.Z1; z++) for (int y = 8; y <= 90; y++) {
            BlockData b = at(x, y, z); if (b == null) continue; n++;
            count.merge(b.getMaterial(), 1, Integer::sum);
            if (b.getMaterial() == Material.LAVA && y > InfernalPrison.LAKE + 1 && x >= InfernalPrison.BX0 && x <= InfernalPrison.BX1 && z >= InfernalPrison.BZ0 && z <= InfernalPrison.BZ1 && !(x >= -80 && x <= -26 && z >= 62 && z <= 118)) { leaks++; if (leaks < 10) System.out.println("lava inside the block at " + x + " " + y + " " + z); }
        }
        System.out.println("prison blocks " + n + ", lava inside the block: " + leaks);
        StringBuilder sb = new StringBuilder(); count.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(40).forEach(e -> sb.append(e.getKey()).append(':').append(e.getValue()).append(' '));
        System.out.println(sb);
        // walk test: gates' cells and controls stand where they should
        for (InfernalPrison.Ctl c : InfernalPrison.CTLS) { BlockData b = at(c.x, c.y, c.z), under = at(c.x, c.y - 1, c.z); if (b == null || b.getMaterial().isAir() || (c.pedestal && (under == null || !under.getMaterial().isSolid()))) System.out.println("BAD control " + c.role + " at " + c.x + " " + c.y + " " + c.z + " = " + b); 
            if (c.pedestal) { BlockData ab = at(c.x, c.y + 1, c.z); if (ab != null && !ab.getMaterial().isAir()) System.out.println("control " + c.role + " is covered by " + ab.getMaterial()); } }
        for (int[] c : InfernalPrison.CELLS) { BlockData f1 = at(c[0], c[1], c[2]), f2 = at(c[0], c[1] + 1, c[2]), fl = at(c[0], c[1] - 1, c[2]); if (f1 == null || !f1.getMaterial().isAir() || f2 == null || !f2.getMaterial().isAir() || fl == null || !fl.getMaterial().isSolid()) System.out.println("BAD cell spot " + Arrays.toString(c) + " " + f1 + " " + fl); }
    }
}
