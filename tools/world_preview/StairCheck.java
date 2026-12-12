package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.WorldInfo;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.*;

/** Previews: the sky stair tower: can a walker get from the door to the top floor (no jumps except onto stairs)? Prints side slices. */
public final class StairCheck {
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); return super.createBlockData(m == null ? Material.STONE : m); }
            }
        });
        TfInit.init(new File(System.getProperty("java.io.tmpdir"), "tfstair"));
        long seed = Long.getLong("seed", 12345L);
        TfInit.world("world", seed);
        Sites.load(java.util.logging.Logger.getLogger("prev"));
        WorldGen g = new WorldGen();
        WorldInfo wi = (WorldInfo) Proxy.newProxyInstance(StairCheck.class.getClassLoader(), new Class<?>[]{WorldInfo.class}, (o, m, args) -> switch (m.getName()) {
            case "getSeed" -> seed; case "getMinHeight" -> WorldPreview.MINY; case "getMaxHeight" -> WorldPreview.MAXY; case "getName" -> "world"; case "hashCode" -> 1; default -> null;
        });
        if (Boolean.getBoolean("heights")) {
            for (int dz = -40; dz <= 40; dz += 5) { StringBuilder sb = new StringBuilder();
                for (int dx = -40; dx <= 40; dx += 5) sb.append(String.format("%4d", TerraHook.height(seed, Structures.STAIR_X + dx, Structures.STAIR_Z + dz)));
                System.out.println(sb); }
        }
        int X = Structures.STAIR_X, Z = Structures.STAIR_Z, X0 = X - 16, Z0 = Z - 8;
        Map<Long, Material[]> chunks = new HashMap<>();
        java.util.function.BiFunction<Integer, Integer, Integer> no = (x, z) -> 0;
        Material[][][] w = new Material[24][17][WorldPreview.MAXY - WorldPreview.MINY];
        for (int x = 0; x < 24; x++) for (int z = 0; z < 17; z++) {
            int wx = X0 + x, wz = Z0 + z;
            long k = ((long) (wx >> 4) << 32) ^ ((wz >> 4) & 0xffffffffL);
            Material[] ch = chunks.computeIfAbsent(k, kk -> WorldPreview.chunk(g, wi, wx >> 4, wz >> 4));
            for (int y = 0; y < w[x][z].length; y++) w[x][z][y] = ch[(y * 16 + (wz & 15)) * 16 + (wx & 15)];
        }
        int top = Structures.SKY_FIXED[3][2] + 2 - WorldPreview.MINY;
        // stand cells: block at y solid (or stair/slab), y+1 and y+2 passable
        int sx = X - 4 - X0, sz = Z - 2 - Z0;      // out on the path
        int sy = -1;
        for (int y = Layout.SEA - 2 - WorldPreview.MINY; y < w[sx][sz].length - 3; y++) if (solid(w[sx][sz][y]) && pass(w[sx][sz][y + 1]) && pass(w[sx][sz][y + 2])) { sy = y; break; }
        ArrayDeque<int[]> q = new ArrayDeque<>(); Set<Long> seen = new HashSet<>();
        q.add(new int[]{sx, sy, sz}); seen.add(key(sx, sy, sz));
        int best = sy;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            best = Math.max(best, c[1]);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = -3; dy <= 1; dy++) {
                int nx = c[0] + d[0], nz = c[2] + d[1], ny = c[1] + dy;
                if (nx < 0 || nz < 0 || nx >= 24 || nz >= 17 || ny < 1 || ny + 2 >= w[0][0].length) continue;
                if (!solid(w[nx][nz][ny]) || !pass(w[nx][nz][ny + 1]) || !pass(w[nx][nz][ny + 2])) continue;
                if (dy == 1 && !(stair(w[nx][nz][ny]) || stair(w[c[0]][c[2]][c[1]]))) continue;
                if (dy == 1 && !pass(w[c[0]][c[2]][c[1] + 3])) continue;
                if (seen.add(key(nx, ny, nz))) q.add(new int[]{nx, ny, nz});
            }
        }
        System.out.println("start y " + (sy + WorldPreview.MINY) + " reached y " + (best + WorldPreview.MINY) + " top " + (top + WorldPreview.MINY)
                + (best >= top ? "  OK" : "  FAIL"));
        // print a slice through the tower (x along, y up) at z = Z - 3 and a plan at a few heights
        for (int yy : new int[]{sy + 1, sy + 2, sy + 7, top - 1, top + 1, top + 4}) {
            System.out.println("plan y=" + (yy + WorldPreview.MINY));
            for (int z = 2; z < 15; z++) {
                StringBuilder sb = new StringBuilder();
                for (int x = 5; x < 23; x++) sb.append(ch(w[x][z][yy]));
                System.out.println(sb);
            }
        }
    }
    static long key(int x, int y, int z) { return ((long) x << 40) | ((long) y << 20) | z; }
    static boolean pass(Material m) { return m.isAir() || m == Material.LANTERN || m == Material.VINE || !m.isSolid() && m != Material.WATER && m != Material.LAVA; }
    static boolean solid(Material m) { return m.isSolid(); }
    static boolean stair(Material m) { return m.name().endsWith("_STAIRS") || m.name().endsWith("_SLAB"); }
    static char ch(Material m) {
        if (m.isAir()) return '.';
        String n = m.name();
        if (n.endsWith("STAIRS")) return '/';
        if (n.contains("GLASS")) return 'g';
        if (n.equals("LANTERN")) return 'L';
        if (n.contains("ANDESITE")) return 'a';
        if (n.contains("CHISELED")) return 'c';
        if (n.contains("DEEPSLATE")) return 'D';
        if (n.contains("SLAB")) return '_';
        if (m == Material.WATER) return '~';
        return '#';
    }
}
