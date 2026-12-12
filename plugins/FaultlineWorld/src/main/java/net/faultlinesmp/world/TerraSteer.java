package net.faultlinesmp.world;

import org.bukkit.util.noise.SimplexNoiseGenerator;
import org.terraform.data.TerraformWorld;
import org.terraform.utils.noise.FastNoise;

/**
 * 2.0 world rework: TerraformGenerator makes the land, but WHERE land is and what climate it has comes from here.
 *
 * Terraform picks a biome section (128 x 128 blocks) as ocean / land / mountain from its oceanic and mountainous noise, and
 * picks the biome inside a climate from its temperature and moisture noise. This TerraformWorld returns those four noises
 * bent to our layout: the three islands (Layout.ISLES) are land, everything else is deep ocean (the Great Sea), island B is
 * hot and wet (jungle), C cold, A temperate, and the two mountain factions get mountains. Every one of Terraform's own
 * steps (heights, biomes, trees, structures, caves) then follows the same map, so nothing floats in the sea.
 *
 * The noises are sampled at SECTION coordinates (block >> bitshifts); our maths works in blocks.
 */
public class TerraSteer extends TerraformWorld {

    // not final and made lazily: the preview tool builds this object without running a constructor
    SimplexNoiseGenerator coast;
    int shift;

    public TerraSteer(String name, long seed) {
        super(name, seed);
        ready();
    }

    void ready() {
        if (coast != null) return;
        shift = bitshifts();
        coast = new SimplexNoiseGenerator(getSeed() ^ 0xC0A57L);
    }

    static int bitshifts() {
        try { return org.terraform.main.config.TConfig.c.BIOME_SECTION_BITSHIFTS; } catch (Throwable t) { return 7; }
    }

    // ------------------------------------------------------------------ the map (blocks)

    /** How far inside land (x, z) is: > 0 on an island, 1 at its middle, < 0 at sea. The coast is warped by noise. */
    static double land(SimplexNoiseGenerator coast, double x, double z) {
        double best = -9;
        for (Layout.Isle i : Layout.ISLES) {
            double dx = x - i.x(), dz = z - i.z();
            double d = Math.hypot(dx, dz);
            double ang = Math.atan2(dz, dx);
            double wob = 0.16 * coast.noise(Math.cos(ang) * 1.7 + i.x() * 0.001, Math.sin(ang) * 1.7 + i.z() * 0.001)
                    + 0.07 * coast.noise(x / 260.0, z / 260.0);
            best = Math.max(best, 1 - d / (i.r() * (1 + wob)));
        }
        return best;
    }

    /** Each island's share of a spot (for the climate): smooth, 0 far out. */
    static double share(Layout.Isle i, double x, double z) {
        double t = (1.25 - Math.hypot(x - i.x(), z - i.z()) / i.r()) / 0.5;     // 1 out to 0.75 r, 0 past 1.25 r
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** Terraform's "oceanic" noise value (x 50 = ocean level; ocean below -22, deep below -27). */
    double oceanic(double x, double z) {
        if (Math.hypot(x - Layout.OCEAN_X, z - Layout.OCEAN_Z) < 640 || OceanFaction.pitD(x, z) < OceanFaction.PIT_R + OceanFaction.PIT_E + 120) return -0.7;   // the Ocean faction: open deep sea
        double l = land(coast, x, z);
        if (l > 0.08) return 0.3;                       // land (Terraform's level 15: plain land, not ocean)
        if (l > -0.04) return 0.3 - (0.08 - l) / 0.12 * 0.78;   // the shore: down to -0.48 (= -24, ocean)
        return Math.max(-0.75, -0.48 - (-0.04 - l) * 2.0);      // open sea, deeper further out
    }

    /** Extra mountain push (noise units, x 50 = level; mountains from 10.5, high mountains further). */
    double mountain(double x, double z) {
        double m = 0;
        for (Layout.Range r : Layout.RANGES) {
            double d = Math.hypot(x - r.x(), z - r.z()) / r.r();
            if (d < 1) m = Math.max(m, r.push() * (1 - d * d));
        }
        return m;
    }

    /** 0..1: how much a spot is the Mountain faction's range (its climate is forced COLD there: rocky jagged peaks and birch
     *  mountains, never Terraform's jungle-green FORESTED_PEAKS, which players took for a jungle). */
    static double mountainClimate(double x, double z) {
        for (Layout.Range r : Layout.RANGES) {
            if (!r.id().equals("mountain")) continue;
            double d = Math.hypot(x - r.x(), z - r.z()) / r.r();
            double w = Math.max(0, Math.min(1, (1.35 - d) / 0.45));
            return w * w * (3 - 2 * w);
        }
        return 0;
    }

    double tempBias(double x, double z) {
        double t = 0;
        for (Layout.Isle i : Layout.ISLES) {
            double s = share(i, x, z);
            if (i.climate() == 1) t += 0.26 * s;        // hot (7.5 x 0.26 = +2: jungle where wet, desert where dry)
            else if (i.climate() == 2) t -= 0.46 * s;   // cold (-3.4 at the middle: snowy, cold round the coast)
            else t -= 0.12 * s;                         // temperate (was -0.02: Terraform still made jungles on the Mountain island)
        }
        return t;
    }

    double moistBias(double x, double z) {
        double t = 0;
        for (Layout.Isle i : Layout.ISLES) t += (i.climate() == 1 ? 0.05 : i.climate() == 0 ? 0.14 : 0) * share(i, x, z);   // A: wet enough for no badlands
        double d = Math.hypot(x - Layout.JUNGLE_X, z - Layout.JUNGLE_Z) / 520.0;   // the jungle faction's corner is wet
        if (d < 1) t += 0.32 * (1 - d * d);
        return t;
    }

    // ------------------------------------------------------------------ Terraform's noises

    /** One of Terraform's noises, bent. GetNoise(x, z) gets section coordinates. */
    abstract class Bent extends FastNoise {
        FastNoise base;
        abstract float bend(float v, double bx, double bz);
        @Override public float GetNoise(float x, float z) {
            double bx = ((double) x * (1 << shift)) + (1 << (shift - 1)), bz = ((double) z * (1 << shift)) + (1 << (shift - 1));
            return bend(base.GetNoise(x, z), bx, bz);
        }
        @Override public float GetNoise(float x, float y, float z) { return base.GetNoise(x, y, z); }
    }

    /** Per thread: the four bent noises (Terraform's own noises are per thread too). */
    private static final ThreadLocal<java.util.Map<TerraSteer, Bent[]>> BENT = ThreadLocal.withInitial(java.util.IdentityHashMap::new);

    private Bent[] bents() {
        return BENT.get().computeIfAbsent(this, k -> new Bent[]{
                new Bent() { float bend(float v, double bx, double bz) { return (float) oceanic(bx, bz); } },
                new Bent() { float bend(float v, double bx, double bz) {
                    if (land(coast, bx, bz) <= 0.05) return Math.min(v, 0.1f);
                    for (Layout.Isle i : Layout.ISLES) if (i.climate() == 3 && share(i, bx, bz) > 0) return Math.min(v, 0.02f);   // the sky land: low, no mountains under the islands
                    return (float) (v + mountain(bx, bz)); } },
                new Bent() { float bend(float v, double bx, double bz) {
                    double t = v * 0.35 + tempBias(bx, bz), w = mountainClimate(bx, bz);
                    // the Mountain island (A) is COLD-temperate: taiga, birch, cherry, cold peaks; never Terraform's
                    // humid-vegetation pick (which includes jungles and bamboo)
                    for (Layout.Isle i : Layout.ISLES) if (i.climate() == 0) { double sh = share(i, bx, bz); t += (v * 0.08 - 0.16 - t) * sh; }
                    return (float) (t + (-0.22 + v * 0.05 - t) * w);     // x 7.5 = about -1.65: Terraform's COLD climate
                } },
                new Bent() { float bend(float v, double bx, double bz) { return (float) (v * 0.6 + moistBias(bx, bz)); } }});
    }

    private FastNoise wrap(int i, FastNoise base) {
        ready();
        Bent b = bents()[i];
        b.base = base;
        return b;
    }

    @Override public FastNoise getOceanicNoise() { return wrap(0, super.getOceanicNoise()); }
    @Override public FastNoise getMountainousNoise() { return wrap(1, super.getMountainousNoise()); }
    @Override public FastNoise getTemperatureOctave() { return wrap(2, super.getTemperatureOctave()); }
    @Override public FastNoise getMoistureOctave() { return wrap(3, super.getMoistureOctave()); }
}
