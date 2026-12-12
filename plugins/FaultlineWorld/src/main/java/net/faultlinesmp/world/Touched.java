package net.faultlinesmp.world;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.material.MaterialData;

/**
 * LAG FIX: the chunk our painters draw into, remembering which heights of each column they wrote, so the last pass
 * (WorldGen.settle) only reads those blocks instead of all 150,000 of the chunk.
 */
@SuppressWarnings("deprecation")
final class Touched implements ChunkData {
    final ChunkData d;
    final int[] lo = new int[256], hi = new int[256];
    boolean any;

    Touched(ChunkData d) { this.d = d; java.util.Arrays.fill(lo, Integer.MAX_VALUE); java.util.Arrays.fill(hi, Integer.MIN_VALUE); }

    private void mark(int x, int y, int z) {
        if (x < 0 || x > 15 || z < 0 || z > 15) return;
        int i = x * 16 + z;
        if (y < lo[i]) lo[i] = y;
        if (y > hi[i]) hi[i] = y;
        any = true;
    }
    private void mark(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (y1 <= y0) return;
        for (int x = Math.max(0, x0); x < Math.min(16, x1); x++) for (int z = Math.max(0, z0); z < Math.min(16, z1); z++) { mark(x, y0, z); mark(x, y1 - 1, z); }
    }

    @Override public int getMinHeight() { return d.getMinHeight(); }
    @Override public int getMaxHeight() { return d.getMaxHeight(); }
    @Override public Biome getBiome(int x, int y, int z) { return d.getBiome(x, y, z); }
    @Override public void setBlock(int x, int y, int z, Material m) { mark(x, y, z); d.setBlock(x, y, z, m); }
    @Override public void setBlock(int x, int y, int z, MaterialData m) { mark(x, y, z); d.setBlock(x, y, z, m); }
    @Override public void setBlock(int x, int y, int z, BlockData b) { mark(x, y, z); d.setBlock(x, y, z, b); }
    @Override public void setRegion(int x0, int y0, int z0, int x1, int y1, int z1, Material m) { mark(x0, y0, z0, x1, y1, z1); d.setRegion(x0, y0, z0, x1, y1, z1, m); }
    @Override public void setRegion(int x0, int y0, int z0, int x1, int y1, int z1, MaterialData m) { mark(x0, y0, z0, x1, y1, z1); d.setRegion(x0, y0, z0, x1, y1, z1, m); }
    @Override public void setRegion(int x0, int y0, int z0, int x1, int y1, int z1, BlockData b) { mark(x0, y0, z0, x1, y1, z1); d.setRegion(x0, y0, z0, x1, y1, z1, b); }
    @Override public Material getType(int x, int y, int z) { return d.getType(x, y, z); }
    @Override public MaterialData getTypeAndData(int x, int y, int z) { return d.getTypeAndData(x, y, z); }
    @Override public BlockData getBlockData(int x, int y, int z) { return d.getBlockData(x, y, z); }
    @Override public byte getData(int x, int y, int z) { return d.getData(x, y, z); }
    @Override public int getHeight(HeightMap h, int x, int z) { return d.getHeight(h, x, z); }
}
