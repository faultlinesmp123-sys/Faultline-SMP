package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.WorldInfo;
import java.io.File;
import java.lang.reflect.Proxy;

/** Previews: the faction roads for a seed: ends, length, height range, steepest step. */
public final class RoadsCheck {
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); return super.createBlockData(m == null ? Material.STONE : m); }
            }
        });
        TfInit.init(new File(System.getProperty("java.io.tmpdir"), "tfroads"));
        long seed = Long.getLong("seed", 12345L);
        TfInit.world("world", seed);
        Sites.load(java.util.logging.Logger.getLogger("prev"));
        WorldGen g = new WorldGen();
        WorldInfo wi = (WorldInfo) Proxy.newProxyInstance(RoadsCheck.class.getClassLoader(), new Class<?>[]{WorldInfo.class}, (o, m, args) -> switch (m.getName()) {
            case "getSeed" -> seed; case "getMinHeight" -> WorldPreview.MINY; case "getMaxHeight" -> WorldPreview.MAXY; case "getName" -> "world"; case "hashCode" -> 1; default -> null;
        });
        Terrain t = g.terrain(wi);
        Sites.CURRENT = Sites.placed(t);
        for (FactionRoads.Road r : FactionRoads.roads(t)) {
            int n = r.xs().length; double lo = 1e9, hi = -1e9, st = 0;
            for (int i = 0; i < n; i++) { lo = Math.min(lo, r.hs()[i]); hi = Math.max(hi, r.hs()[i]); if (i > 0) st = Math.max(st, Math.abs(r.hs()[i] - r.hs()[i - 1])); }
            System.out.printf("%s (%.0f,%.0f)->(%.0f,%.0f) len %d y %.0f..%.0f steepest %.2f%n", r.look() == FactionRoads.JUNGLE ? "jungle" : r.look() == FactionRoads.MOUNTAIN ? "mountain" : r.look() == FactionRoads.ICE ? "ice" : "sky",
                    r.xs()[0], r.zs()[0], r.xs()[n - 1], r.zs()[n - 1], n, lo, hi, st);
        }
    }
}
