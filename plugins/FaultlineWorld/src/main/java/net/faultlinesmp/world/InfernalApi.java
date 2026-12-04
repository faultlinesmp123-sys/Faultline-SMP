package net.faultlinesmp.world;

import org.bukkit.World;

/** What other plugins (FaultlineItems' music) ask about the Infernal. */
public final class InfernalApi {
    private InfernalApi() {}

    /** True in the Infernal (the plateau from its crust up, or the lowland biome in the Nether), never in the prison. Block coordinates. */
    public static boolean inInfernal(World w, int x, int y, int z) {
        if (w == null || w.getEnvironment() != World.Environment.NETHER || !Infernal.ready) return false;
        int lx = x - Infernal.CX, lz = z - Infernal.CZ;
        if (InfernalPrison.inside(lx, y, lz)) return false;
        return y >= Infernal.CRUST - 2 && Infernal.out(lx, lz) < Infernal.BLEND - 0.2;
    }

    /** True inside the prison under the castle (FaultlineBosses keeps the Magmaw out of it). Block coordinates. */
    public static boolean inPrison(World w, int x, int y, int z) {
        if (w == null || w.getEnvironment() != World.Environment.NETHER || !Infernal.ready) return false;
        int lx = x - Infernal.CX, lz = z - Infernal.CZ;
        return InfernalPrison.footprint(lx, lz) && y >= 0 && y <= 130;
    }
}
