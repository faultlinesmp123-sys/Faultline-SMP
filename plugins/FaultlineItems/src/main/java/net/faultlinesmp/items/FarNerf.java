package net.faultlinesmp.items;

import java.util.HashMap;
import java.util.Map;

/**
 * The Farlands nerf (owner: too much). Every Farlands value here reads its OLD default in a server config as the new one, so
 * live servers get the nerf without editing config.yml; a value the owner picked themself is kept.
 */
final class FarNerf {
    private FarNerf() {}

    private static final Map<String, double[]> T = new HashMap<>();
    private static void n(String path, double old, double now, double... older) { double[] t = new double[2 + older.length]; t[0] = old; t[1] = now; System.arraycopy(older, 0, t, 2, older.length); T.put(path, t); }
    static {
        n("insanity.rise-per-second", 0.6, 0.3);
        n("insanity.fall-per-second", 1.5, 2.5);
        n("insanity.insane-damage", 2, 1);
        n("insanity.insane-damage-seconds", 15, 30);
        n("farlands-dread.stillness.chance", 0.05, 0.02);
        n("farlands-dread.chunk-rot.chance", 0.06, 0.03);
        n("farlands-dread.long-night.chance", 0.02, 0.01);
        n("farlands-dread.long-night.insanity-per-second", 0.4, 0.2);
        n("farlands-dread.long-night.cap", 10, 5);
        n("farlands-dread.echo-storm.chance", 0.03, 0.04, 0.015);     // FARLANDS BUFF (owner: "buff the farlands by a shit ton")
        n("farlands-dread.faceless.chance", 0.03, 0.04, 0.015);
        n("farlands-dread.faceless.damage", 7, 10, 5);
        n("farlands-dread.displace.chance", 0.05, 0.02);
        n("farlands-dread.sleep.chance", 0.35, 0.2);
        n("outer-rim.depth.health", 0.3, 1.5, 0.6);        // BUFFED back (owner: buff the Farlands' mobs): any older default reads as the new one
        n("outer-rim.depth.damage", 0.2, 1.0, 0.4);
        n("outer-rim.storm.chance", 0.15, 0.06);
        n("outer-rim.fakes.chance", 0.08, 0.04);
        n("outer-rim.siege.chance", 0.06, 0.08, 0.03);
        n("farlands-night.blood-rain.chance", 0.08, 0.10, 0.04);
        n("farlands-night.blood-rain.mob-health", 0.3, 1.25, 0.6, 0.5);
        n("farlands-night.blood-rain.mob-damage", 0.15, 0.75, 0.35, 0.3);
        n("farlands-night.collapse.chance", 0.04, 0.02);
        n("farlands.mob-health", 0.25, 1.5, 0.5, 0.15);
        n("farlands.mob-damage", 0.25, 1.0, 0.4, 0.15);
        n("farlands.crawlers.spider-share", 0.3, 0.45, 0.15);
        n("farlands.crawlers.pack-chance", 0.3, 0.45, 0.15);
        n("farlands.crawlers.max-near", 4, 6, 2);
        n("farlands.crawlers.drop-damage", 6, 14, 9);
        n("farlands.ghasts.chance", 0.25, 0.4, 0.12);
        n("farlands.ghasts.max", 2, 3, 1);
        n("mob-spawning.reduce", 0.5, 0.65);
        n("mob-spawning.farlands-reduce", 0.5, 0.0);   // the Farlands: no spawn cut at all any more (was the general cut + half again)
    }

    /** The config value at path, with the nerf applied (def = the caller's old literal default). */
    static double get(FaultlineItems p, String path, double def) {
        double[] t = T.get(path);
        if (t == null) return p.getConfig().getDouble(path, def);
        double v = p.getConfig().getDouble(path, t[1]);
        if (Math.abs(v - t[0]) < 1e-9) return t[1];
        for (int i = 2; i < t.length; i++) if (Math.abs(v - t[i]) < 1e-9) return t[1];
        return v;
    }
}
