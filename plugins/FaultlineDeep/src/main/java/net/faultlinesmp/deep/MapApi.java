package net.faultlinesmp.deep;

/** The Dark Ocean's map colours for FaultlineItems' Map Board (asked by reflection). Pure functions of the seed. */
public final class MapApi {
    private MapApi() {}

    /** 0xRRGGBB at x, z of the Dark Ocean, or -1 when the world isn't there. */
    public static int rgb(int x, int z) {
        FaultlineDeep pl = FaultlineDeep.instance;
        if (pl == null || pl.world == null) return -1;
        try {
            java.awt.Color c = AbyssMap.colour(pl.generator, pl.world.getSeed(), x, z, 3000);
            return c == null ? -1 : c.getRGB() & 0xFFFFFF;
        } catch (RuntimeException e) { return -1; }
    }
}
