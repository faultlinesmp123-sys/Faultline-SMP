package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.WorldInfo;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Proxy;

/**
 * An isometric picture of real generated chunks (TerraformGenerator + our builds), for previews:
 * IsoShot <out.png> <x> <z> <radius> <yMin> <yMax> [scale] [noWater]
 * Water is drawn see-through; air not at all.
 */
public class IsoShot {
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); return super.createBlockData(m == null ? Material.STONE : m); }
            }
        });
        TfInit.init(new File(System.getProperty("java.io.tmpdir"), "tfprev"));
        TfInit.world("world", Long.getLong("seed", 12345L));
        Sites.load(java.util.logging.Logger.getLogger("prev"));
        WorldGen g = new WorldGen();
        WorldInfo wi = (WorldInfo) Proxy.newProxyInstance(IsoShot.class.getClassLoader(), new Class<?>[]{WorldInfo.class}, (o, m, args) -> switch (m.getName()) {
            case "getSeed" -> Long.getLong("seed", 12345L); case "getMinHeight" -> WorldPreview.MINY; case "getMaxHeight" -> WorldPreview.MAXY; case "getName" -> "world"; case "hashCode" -> 1; default -> null;
        });
        if (Boolean.getBoolean("list")) {
            Terrain t = g.terrain(wi);
            for (Layout.Site s : Sites.placed(t)) { Schematic sc = Sites.LOADED.get(s.file()); System.out.println("site " + s.file() + " " + s.x() + " " + s.z() + " oy=" + (sc == null ? "?" : Sites.oy(t, s, sc)) + " size=" + (sc == null ? "?" : sc.sx + "x" + sc.sy + "x" + sc.sz)); }
            for (Shrines.Placed p : Shrines.placed(t)) System.out.println("shrine " + p);
            return;
        }
        String out = a[0];
        int cx = Integer.parseInt(a[1]), cz = Integer.parseInt(a[2]), R = Integer.parseInt(a[3]), y0 = Integer.parseInt(a[4]), y1 = Integer.parseInt(a[5]);
        int S = a.length > 6 ? Integer.parseInt(a[6]) : 4;
        boolean noWater = a.length > 7;
        int X0 = cx - R, Z0 = cz - R, N = 2 * R + 1, H = y1 - y0 + 1;
        Material[][][] w = new Material[N][N][H];
        for (int qx = X0 >> 4; qx <= (X0 + N - 1) >> 4; qx++) for (int qz = Z0 >> 4; qz <= (Z0 + N - 1) >> 4; qz++) {
            Material[] ch = WorldPreview.chunk(g, wi, qx, qz);
            for (int lx = 0; lx < 16; lx++) for (int lz = 0; lz < 16; lz++) {
                int x = qx * 16 + lx - X0, z = qz * 16 + lz - Z0;
                if (x < 0 || z < 0 || x >= N || z >= N) continue;
                for (int y = y0; y <= y1; y++) w[x][z][y - y0] = ch[((y - WorldPreview.MINY) * 16 + lz) * 16 + lx];
            }
        }
        // iso: screen u = (x - z) * S, v = (x + z) * S/2 - y * S
        int Wd = 2 * N * S + 20, Hd = N * S + H * S + 20;
        BufferedImage img = new BufferedImage(Wd, Hd, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gr = img.createGraphics();
        gr.setColor(new Color(150, 190, 235)); gr.fillRect(0, 0, Wd, Hd);
        int ox = N * S + 10, oy = 10 + H * S;
        for (int s = 0; s < 2 * N - 1; s++) for (int y = 0; y < H; y++) for (int x = 0; x < N; x++) {
            int z = s - x;
            if (z < 0 || z >= N) continue;
            Material m = w[x][z][y];
            if (m == null || m.isAir() || m == Material.CAVE_AIR || m == Material.VOID_AIR) continue;
            boolean water = m == Material.WATER || m == Material.BUBBLE_COLUMN;
            if (water && noWater) continue;
            // skip hidden blocks (all of top/front faces covered)
            boolean topOpen = y + 1 >= H || open(w[x][z][y + 1]), leftOpen = z + 1 >= N || open(w[x][z + 1][y]), rightOpen = x + 1 >= N || open(w[x + 1][z][y]);
            if (!topOpen && !leftOpen && !rightOpen) continue;
            Color c = WorldPreview.col(m);
            if (c == null) continue;
            int alpha = water ? 70 : 255;
            int u = ox + (x - z) * S, v = oy + (x + z) * S / 2 - y * S;
            if (topOpen) poly(gr, shade(c, 1.0, alpha), u, v - S / 2, u + S, v, u, v + S / 2, u - S, v);
            if (leftOpen) poly(gr, shade(c, 0.72, alpha), u - S, v, u, v + S / 2, u, v + S / 2 + S, u - S, v + S);
            if (rightOpen) poly(gr, shade(c, 0.55, alpha), u, v + S / 2, u + S, v, u + S, v + S, u, v + S / 2 + S);
        }
        ImageIO.write(img, "png", new File(out));
        System.out.println("wrote " + out);
    }

    static boolean open(Material m) { return m == null || m.isAir() || m == Material.WATER || m == Material.CAVE_AIR || !m.isOccluding(); }

    static Color shade(Color c, double f, int a) { return new Color((int) (c.getRed() * f), (int) (c.getGreen() * f), (int) (c.getBlue() * f), a); }

    static void poly(Graphics2D g, Color c, int... p) {
        g.setColor(c);
        g.fillPolygon(new int[]{p[0], p[2], p[4], p[6]}, new int[]{p[1], p[3], p[5], p[7]}, 4);
    }
}
