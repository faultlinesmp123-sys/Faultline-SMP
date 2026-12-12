package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.WorldInfo;
import java.io.File;
import java.lang.reflect.Proxy;

/** Previews: times chunk generation (generateNoise + generateSurface) over a square of chunks. Args: cx cz radiusChunks */
public final class GenTime {
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); return super.createBlockData(m == null ? Material.STONE : m); }
            }
        });
        TfInit.init(new File(System.getProperty("java.io.tmpdir"), "tftime"));
        long seed = Long.getLong("seed", 12345L);
        TfInit.world("world", seed);
        Sites.load(java.util.logging.Logger.getLogger("prev"));
        WorldGen g = new WorldGen();
        WorldInfo wi = (WorldInfo) Proxy.newProxyInstance(GenTime.class.getClassLoader(), new Class<?>[]{WorldInfo.class}, (o, m, args) -> switch (m.getName()) {
            case "getSeed" -> seed; case "getMinHeight" -> WorldPreview.MINY; case "getMaxHeight" -> WorldPreview.MAXY; case "getName" -> "world"; case "hashCode" -> 1; default -> null;
        });
        int bx = Integer.parseInt(a[0]) >> 4, bz = Integer.parseInt(a[1]) >> 4, R = Integer.parseInt(a[2]);
        WorldPreview.chunk(g, wi, bx + 100, bz + 100);
        long t0 = System.nanoTime(), worst = 0, cave = 0, rock = 0; int n = 0; String worstAt = "";
        for (int qx = bx - R; qx <= bx + R; qx++) for (int qz = bz - R; qz <= bz + R; qz++) {
            long s = System.nanoTime();
            Material[] ch = WorldPreview.chunk(g, wi, qx, qz);
            for (Material m : ch) { if (m == Material.CAVE_AIR) cave++; else if (m == Material.STONE || m == Material.DEEPSLATE) rock++; }
            long d = System.nanoTime() - s; n++;
            if (d > worst) { worst = d; worstAt = qx * 16 + "," + qz * 16; }
        }
        System.out.printf("%d chunks, %.1f ms avg, worst %.1f ms at %s, cave air %d, rock %d%n", n, (System.nanoTime() - t0) / 1e6 / n, worst / 1e6, worstAt, cave, rock);
    }
}
