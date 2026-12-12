package net.faultlinesmp.world;

import org.bukkit.generator.ChunkGenerator.ChunkData;

import java.lang.reflect.Proxy;

/**
 * 2.0 world rework: a ChunkData that only lets writes through in the columns WE own (the Farlands ring); the rest is
 * TerraformGenerator's land and sea. Our older painters (the Farlands ground, caves, FarGen, RimGen, the Broken Lands) run
 * through this unchanged, so they can never draw into Terraform's islands. A Proxy, so new ChunkData methods in later
 * Paper versions pass straight through.
 */
final class Masked {
    private Masked() {}

    /** ours[lx * 16 + lz] = we own that column. */
    static ChunkData of(ChunkData data, boolean[] ours) {
        return (ChunkData) Proxy.newProxyInstance(ChunkData.class.getClassLoader(), new Class<?>[]{ChunkData.class}, (p, m, a) -> {
            String n = m.getName();
            if (n.equals("setBlock") && a.length == 4) {
                int lx = (Integer) a[0], lz = (Integer) a[2];
                if (lx < 0 || lx > 15 || lz < 0 || lz > 15 || !ours[lx * 16 + lz]) return null;
            } else if (n.equals("setRegion") && a.length == 7) {
                int x0 = Math.max(0, (Integer) a[0]), z0 = Math.max(0, (Integer) a[2]), x1 = Math.min(16, (Integer) a[3]), z1 = Math.min(16, (Integer) a[5]);
                for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++)
                    if (ours[x * 16 + z]) m.invoke(data, x, a[1], z, x + 1, a[4], z + 1, a[6]);
                return null;
            }
            try { return m.invoke(data, a); }
            catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
        });
    }
}
