package net.faultlinesmp.world;
import org.bukkit.block.data.BlockData;
import java.util.*;
public class Floaters {
    static void run(String[] a) {
        int x0 = Integer.parseInt(a[0]), z0 = Integer.parseInt(a[1]), x1 = Integer.parseInt(a[2]), z1 = Integer.parseInt(a[3]), y0 = Integer.parseInt(a[4]), y1 = Integer.parseInt(a[5]);
        int sx = x1 - x0 + 1, sz = z1 - z0 + 1, sy = y1 - y0 + 1;
        BitSet solid = new BitSet(sx * sz * sy), seen = new BitSet(sx * sz * sy);
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++) {
            BlockData b = InfernalPreview.at(x + x0, y + y0, z + z0);
            // unpainted (null) = the Nether's own rock: counts as solid ground
            if (b == null || !(b.getMaterial().isAir() || b.getMaterial() == org.bukkit.Material.LAVA)) solid.set((x * sz + z) * sy + y);
        }
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++) {
            boolean edge = x == 0 || z == 0 || x == sx - 1 || z == sz - 1 || y == 0 || y == sy - 1;
            int i = (x * sz + z) * sy + y;
            if (edge && solid.get(i) && !seen.get(i)) { seen.set(i); q.add(i); }
        }
        int[][] d = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while (!q.isEmpty()) { int i = q.poll(); int y = i % sy, z = (i / sy) % sz, x = i / sy / sz;
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) { int nx = x + dx, ny = y + dy, nz = z + dz; if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) continue; int j = (nx * sz + nz) * sy + ny; if (solid.get(j) && !seen.get(j)) { seen.set(j); q.add(j); } } }
        // clusters of what's left
        int clusters = 0;
        for (int i = solid.nextSetBit(0); i >= 0; i = solid.nextSetBit(i + 1)) if (!seen.get(i)) {
            int n = 0; Map<String, Integer> mats = new TreeMap<>(); int fx = i / sy / sz + x0, fz = (i / sy) % sz + z0, fy = i % sy + y0;
            seen.set(i); q.add(i);
            while (!q.isEmpty()) { int k = q.poll(); n++; int y = k % sy, z = (k / sy) % sz, x = k / sy / sz;
                BlockData b = InfernalPreview.at(x + x0, y + y0, z + z0); mats.merge(b == null ? "null" : b.getMaterial().name(), 1, Integer::sum);
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) { int nx = x + dx, ny = y + dy, nz = z + dz; if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) continue; int j = (nx * sz + nz) * sy + ny; if (solid.get(j) && !seen.get(j)) { seen.set(j); q.add(j); } } }
            if (clusters++ < 400) System.out.println("FLOAT " + n + " blocks at " + fx + " " + fy + " " + fz + " " + mats);
        }
        System.out.println("floating clusters: " + clusters);
    }
}
