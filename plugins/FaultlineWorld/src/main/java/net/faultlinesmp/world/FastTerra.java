package net.faultlinesmp.world;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.generator.ChunkGenerator.ChunkData;
import org.bukkit.generator.WorldInfo;
import org.terraform.biome.BiomeBank;
import org.terraform.biome.BiomeHandler;
import org.terraform.coregen.ChunkCache;
import org.terraform.coregen.HeightMap;
import org.terraform.coregen.bukkit.TerraformGenerator;
import org.terraform.data.CoordPair;
import org.terraform.data.MegaChunk;
import org.terraform.data.TerraformWorld;
import org.terraform.main.TerraformGeneratorPlugin;
import org.terraform.main.config.TConfig;
import org.terraform.utils.GenUtils;
import org.terraform.utils.blockdata.CommonMat;
import org.terraform.utils.noise.FastNoise;
import org.terraform.utils.noise.NoiseCacheHandler;
import org.terraform.utils.noise.NoiseCacheHandler.NoiseCacheEntry;

import java.util.Random;

/**
 * LAG FIX (owner: "joining world and taking a while to load"): TerraformGenerator's generateNoise, the same steps in the same
 * order, but fast. Terraform asks its 3D cave noise (cheese caves, then ravines) for EVERY block from the ground down to the
 * bottom of the world, and with our sea level at 200 that is 300+ noise calls a column, 2 cache lookups each (a ThreadLocal +
 * a ConcurrentHashMap): 80-100 thousand noise calls a chunk, most of a chunk's time. Here the noise is sampled on a grid
 * (cheese every 4 blocks across and up, ravines every 2 across and 8 up: both noises are smooth at those scales, so the
 * caves keep their shape) and blended in between, the per-column filters are worked out once per column, and the "is it
 * still solid" test reads our own array instead of the chunk. Anything going wrong = WorldGen falls back to Terraform's own.
 */
final class FastTerra {
    private FastTerra() {}

    static void noise(WorldInfo info, Random random, int chunkX, int chunkZ, ChunkData data) {
        if (TerraformGeneratorPlugin.watchdogSuppressant != null) TerraformGeneratorPlugin.watchdogSuppressant.tickWatchdog();
        TerraformWorld tw = TerraformWorld.get(info.getName(), info.getSeed());
        ChunkCache cache = TerraformGenerator.getCache(tw, chunkX, chunkZ);
        Random transformRandom = tw.getHashedRand(chunkX, chunkZ, 31278);
        int minY = TerraformGeneratorPlugin.injector.getMinY(), sea = TerraformGenerator.seaLevel;
        boolean caves = TConfig.areCavesEnabled();
        int bx = chunkX << 4, bz = chunkZ << 4;

        double[] heights = new double[256];
        int maxH = minY;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            double h = HeightMap.getPreciseHeight(tw, bx + x, bz + z);
            heights[x * 16 + z] = h;
            maxH = Math.max(maxH, (int) h);
        }

        FastNoise cheeseN = null, ravineN = null, boundN = null;
        float[] cheese = null, ravine = null;
        int cy0 = minY, cyN = 0, ry0 = 0, ryN = 0;
        if (caves) {
            cheeseN = NoiseCacheHandler.getNoise(tw, NoiseCacheEntry.CAVE_CHEESE_NOISE, w -> {
                FastNoise n = new FastNoise((int) (tw.getSeed() + 723891L));
                n.SetNoiseType(FastNoise.NoiseType.SimplexFractal); n.SetFrequency(0.03f); n.SetFractalOctaves(2); return n;
            });
            ravineN = NoiseCacheHandler.getNoise(tw, NoiseCacheEntry.CAVE_XRAVINE_NOISE, w -> {
                FastNoise n = new FastNoise(tw.getHashedRand(458930L, 16328, 54981).nextInt());
                n.SetNoiseType(FastNoise.NoiseType.SimplexFractal); n.SetFrequency(0.007f); n.SetFractalOctaves(3); return n;
            });
            boundN = NoiseCacheHandler.getNoise(tw, NoiseCacheEntry.CAVE_YBARRIER_NOISE, w -> {
                FastNoise n = new FastNoise((int) tw.getSeed() * 5);
                n.SetNoiseType(FastNoise.NoiseType.Simplex); n.SetFrequency(0.01f); return n;
            });
            // the cheese grid: x/z every 4 (5 points), y every 4 from the bottom to above the highest ground
            cyN = (maxH - cy0) / 4 + 2;
            cheese = new float[5 * 5 * cyN];
            for (int gx = 0; gx < 5; gx++) for (int gz = 0; gz < 5; gz++) for (int gy = 0; gy < cyN; gy++)
                cheese[(gx * 5 + gz) * cyN + gy] = cheeseN.GetNoise((bx + gx * 4) * 0.5f, cy0 + gy * 4, (bz + gz * 4) * 0.5f);
            // the ravine grid: only the top 50 blocks of land above the sea can be a ravine
            if (maxH >= sea) {
                ry0 = Math.max(minY, Math.min(sea, maxH) - 52) & ~7;
                ryN = (maxH - ry0) / 8 + 2;
                ravine = new float[9 * 9 * ryN];
                for (int gx = 0; gx < 9; gx++) for (int gz = 0; gz < 9; gz++) for (int gy = 0; gy < ryN; gy++)
                    ravine[(gx * 9 + gz) * ryN + gy] = ravineN.GetNoise(3 * (bx + gx * 2), (ry0 + gy * 8) * 0.4f, 3 * (bz + gz * 2));
            }
        }
        float cheeseT = TConfig.c.CAVES_NOISECAVES_CHEESECAVE_THRESHOLD, ravineT = TConfig.c.CAVES_NOISECAVES_NOISERAVINE_THRESHOLD,
                supp = TConfig.c.CAVES_STRUCTURE_SUPPRESSION_THRESHOLD;
        BlockData stone = CommonMat.STONE, deep = CommonMat.DEEPSLATE, caveAir = CommonMat.CAVE_AIR;
        BlockData[] floorMix = {CommonMat.DEEPSLATE, CommonMat.STONE};
        int span = Math.max(1, maxH - minY + 2);
        boolean[] open = new boolean[span];

        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int rawX = bx + x, rawZ = bz + z;
                double height = heights[x * 16 + z];
                int ih = (int) height;
                cache.writeTransformedHeight(x, z, (short) height);
                data.setRegion(x, 3, z, x + 1, ih + 1, z + 1, stone);
                data.setRegion(x, minY, z, x + 1, 0, z + 1, deep);
                java.util.Arrays.fill(open, false);

                // the per-column parts of Terraform's yBarrier and the cheese cave's structure suppression
                float bnv = 0, suppress = 1;
                if (caves) {
                    bnv = cache.getYBarrierNoise(x, z);
                    if (bnv == ChunkCache.CHUNKCACHE_INVAL) { bnv = 3.0f * boundN.GetNoise(rawX, rawZ); cache.cacheYBarrierNoise(x, z, bnv); }
                    CoordPair c = new MegaChunk(rawX, 0, rawZ).getCenterBiomeSectionBlockCoords();
                    float d2 = (float) c.distanceSquared(rawX, rawZ);
                    if (d2 <= 40000.0f) suppress = 1.0f - supp + supp * (d2 / 40000.0f);
                }
                float fx = (x & 3) / 4f, fz = (z & 3) / 4f;
                int gx = x >> 2, gz = z >> 2;
                for (int y = ih; y >= minY; --y) {
                    if (y >= 0 && y <= 2) data.setBlock(x, y, z, GenUtils.randChoice(random, floorMix));
                    if (caves) {
                        float f = barrier(y, (float) height, 10.0f + bnv, 5.0f) * barrier(y, minY, 20.0f + bnv, 5.0f);
                        if (f != 0) {
                            float n = trilerp(cheese, 5, cyN, gx, gz, fx, fz, (y - cy0) / 4f) * suppress;
                            if (f * n <= cheeseT) {
                                data.setBlock(x, y, z, caveAir);
                                cache.cacheNonSolid(x, y, z);
                                if (y - minY < span) open[y - minY] = true;
                                continue;
                            }
                        }
                    }
                    cache.cacheSolid(x, y, z);
                }
                BiomeBank bank = tw.getBiomeBank(rawX, ih, rawZ);
                Material[] crust = bank.getHandler().getSurfaceCrust(random);
                for (int index = 0; index < crust.length; ++index) {
                    int y = (int) (height - index);
                    data.setBlock(x, y, z, crust[index]);
                    if (y - minY >= 0 && y - minY < span) open[y - minY] = !crust[index].isSolid();
                }
                data.setRegion(x, (int) (height + 1.0), z, x + 1, sea + 1, z + 1, CommonMat.WATER);

                // ravines (Terraform's canGenerateCarve; its sea filter is the same for the whole column)
                float filterSea = caves ? barrier(ih, sea, 5.0f + bnv, 1.0f) : 0;
                boolean ravines = caves && ravine != null && height >= sea;
                boolean mustUpdateHeight = true;
                float rfx = (x & 1) / 2f, rfz = (z & 1) / 2f;
                int rgx = x >> 1, rgz = z >> 1;
                for (int y = ih; y > minY; --y) {
                    boolean carve = false;
                    if (ravines && y >= height - 50.0 && y >= ry0) {
                        float r = trilerp(ravine, 9, ryN, rgx, rgz, rfx, rfz, (y - ry0) / 8f);
                        r *= (float) (filterSea * 0.5885 * Math.log(51.0 - (height - y)));
                        carve = r <= ravineT;
                    }
                    if (carve || (y - minY < span && open[y - minY])) {
                        data.setBlock(x, y, z, caveAir);
                        cache.cacheNonSolid(x, y, z);
                        if (!mustUpdateHeight) continue;
                        cache.writeTransformedHeight(x, z, (short) (y - 1));
                        continue;
                    }
                    mustUpdateHeight = false;
                }
                BiomeHandler transformHandler = bank.getHandler().getTransformHandler();
                if (transformHandler != null) transformHandler.transformTerrain(cache, tw, transformRandom, data, x, z, chunkX, chunkZ);
                for (int i = 1; i < TConfig.c.HEIGHT_MAP_BEDROCK_HEIGHT && GenUtils.chance(random, TConfig.c.HEIGHT_MAP_BEDROCK_DENSITY, 100); ++i)
                    data.setBlock(x, minY + i, z, CommonMat.BEDROCK);
            }
        }
        data.setRegion(0, minY, 0, 16, minY + 1, 16, CommonMat.BEDROCK);
    }

    /** Terraform's NoiseCaveRegistry.yBarrier, without the noise lookup (bnv is already in barrier). */
    static float barrier(int y, float v, float barrier, float limit) {
        float abs = Math.abs(y - v);
        if (abs <= limit) return 0.0f;
        if (abs < barrier + limit) return (abs - limit) / barrier;
        return 1.0f;
    }

    static float trilerp(float[] g, int n, int ny, int gx, int gz, float fx, float fz, float fy) {
        int gy = (int) Math.floor(fy);
        if (gy < 0) { gy = 0; fy = 0; }
        if (gy >= ny - 1) { gy = ny - 2; fy = gy + 1; }
        float ty = fy - gy;
        int a = (gx * n + gz) * ny + gy, b = ((gx + 1) * n + gz) * ny + gy, c = (gx * n + gz + 1) * ny + gy, d = ((gx + 1) * n + gz + 1) * ny + gy;
        float v0 = lerp(lerp(g[a], g[b], fx), lerp(g[c], g[d], fx), fz);
        float v1 = lerp(lerp(g[a + 1], g[b + 1], fx), lerp(g[c + 1], g[d + 1], fx), fz);
        return lerp(v0, v1, ty);
    }

    static float lerp(float a, float b, float t) { return a + (b - a) * t; }
}
