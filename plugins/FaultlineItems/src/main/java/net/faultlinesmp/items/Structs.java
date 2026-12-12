package net.faultlinesmp.items;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.generator.structure.Structure;

import java.util.function.Predicate;

/** 2.0: World#locateNearestStructure goes through TerraformGenerator's own structure locator, which searched the whole world on
 *  the main thread and froze the live server. Every lookup here only reads structures already placed in LOADED chunks. */
final class Structs {
    private Structs() {}

    /** The middle of the nearest structure matching `want` within `chunks` chunks of `at`, loaded chunks only; null = none. */
    static Location near(Location at, int chunks, Predicate<Structure> want) {
        World w = at.getWorld();
        if (w == null) return null;
        int cx = at.getBlockX() >> 4, cz = at.getBlockZ() >> 4;
        Location best = null;
        double bd = Double.MAX_VALUE;
        for (int dx = -chunks; dx <= chunks; dx++) for (int dz = -chunks; dz <= chunks; dz++) {
            int x = cx + dx, z = cz + dz;
            if (!w.isChunkLoaded(x, z)) continue;
            try {
                for (GeneratedStructure g : w.getStructures(x, z)) {
                    if (!want.test(g.getStructure())) continue;
                    var b = g.getBoundingBox();
                    Location l = new Location(w, b.getCenterX(), b.getMinY(), b.getCenterZ());
                    double d = l.distanceSquared(at);
                    if (d < bd) { bd = d; best = l; }
                }
            } catch (RuntimeException | LinkageError ignored) { }
        }
        return best;
    }

    static boolean village(Structure s) {
        try { return s.key().value().startsWith("village"); } catch (RuntimeException | LinkageError e) { return false; }
    }
}
