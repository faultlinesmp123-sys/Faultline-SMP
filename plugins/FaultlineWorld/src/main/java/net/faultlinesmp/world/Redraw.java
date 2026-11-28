package net.faultlinesmp.world;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;

import java.util.Random;

/** Redraws generated chunks over the live world (the Outer Rim rebuilds, /fworld restorebase). */
final class Redraw {
    private Redraw() {}

    /** Which blocks (world x, y, z) may be redrawn. */
    interface Keep { boolean test(int x, int y, int z); }

    /**
     * Generates chunk (cx, cz) again with the Faultline generator into memory and puts every block that differs (and that
     * {@code keep} allows) into the world. A block entity already there (a chest, a furnace, a sign) is left alone. Every block
     * entity it PLACES is handed to {@code placedTile} (loot), when given. Returns how many blocks changed.
     */
    static long chunk(World w, int cx, int cz, Keep keep, java.util.function.Consumer<Block> placedTile) {
        Chunk ch = w.getChunkAt(cx, cz);
        int minY = w.getMinHeight(), maxY = w.getMaxHeight(), h = maxY - minY;
        BlockData[] a = new BlockData[16 * 16 * h];
        BlockData air = Bukkit.createBlockData(Material.AIR);
        java.util.Arrays.fill(a, air);
        ChunkData cd = (ChunkData) java.lang.reflect.Proxy.newProxyInstance(Redraw.class.getClassLoader(), new Class<?>[]{ChunkData.class}, (o, m, args) -> {
            switch (m.getName()) {
                case "setBlock" -> {
                    int x = (int) args[0], y = (int) args[1], z = (int) args[2];
                    if (y < minY || y >= maxY || x < 0 || x > 15 || z < 0 || z > 15) return null;
                    a[((y - minY) * 16 + z) * 16 + x] = args[3] instanceof Material mm ? mm.createBlockData() : (BlockData) args[3];
                    return null;
                }
                case "setRegion" -> {
                    int x0 = (int) args[0], y0 = (int) args[1], z0 = (int) args[2], x1 = (int) args[3], y1 = (int) args[4], z1 = (int) args[5];
                    BlockData bd = args[6] instanceof Material mm ? mm.createBlockData() : (BlockData) args[6];
                    for (int x = Math.max(0, x0); x < Math.min(16, x1); x++) for (int z = Math.max(0, z0); z < Math.min(16, z1); z++)
                        for (int y = Math.max(minY, y0); y < Math.min(maxY, y1); y++) a[((y - minY) * 16 + z) * 16 + x] = bd;
                    return null;
                }
                case "getType" -> {
                    int x = (int) args[0], y = (int) args[1], z = (int) args[2];
                    if (y < minY || y >= maxY || x < 0 || x > 15 || z < 0 || z > 15) return Material.AIR;
                    return a[((y - minY) * 16 + z) * 16 + x].getMaterial();
                }
                case "getBlockData" -> {
                    int x = (int) args[0], y = (int) args[1], z = (int) args[2];
                    if (y < minY || y >= maxY || x < 0 || x > 15 || z < 0 || z > 15) return air;
                    return a[((y - minY) * 16 + z) * 16 + x];
                }
                case "getMinHeight" -> { return minY; }
                case "getMaxHeight" -> { return maxY; }
                case "hashCode" -> { return System.identityHashCode(o); }
                case "equals" -> { return o == args[0]; }
                default -> { return null; }
            }
        });
        WorldGen gen = (WorldGen) w.getGenerator();
        gen.generateNoise(w, new Random(w.getSeed() ^ ((long) cx << 32) ^ cz), cx, cz, cd);
        gen.generateSurface(w, new Random(w.getSeed() ^ ((long) cx << 32) ^ cz), cx, cz, cd);
        ChunkSnapshot snap = ch.getChunkSnapshot(false, false, false);
        long n = 0;
        int bx = cx << 4, bz = cz << 4;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            for (int y = minY; y < maxY; y++) {
                if (!keep.test(bx + x, y, bz + z)) continue;
                BlockData want = a[((y - minY) * 16 + z) * 16 + x];
                BlockData have = snap.getBlockData(x, y, z);
                if (have.equals(want)) continue;
                Block b = ch.getBlock(x, y, z);
                if (b.getState(false) instanceof org.bukkit.block.TileState) continue;   // chests / furnaces / signs already there stay
                b.setBlockData(want, false);
                n++;
                if (placedTile != null && b.getState(false) instanceof org.bukkit.block.TileState) placedTile.accept(b);
            }
        }
        return n;
    }
}
