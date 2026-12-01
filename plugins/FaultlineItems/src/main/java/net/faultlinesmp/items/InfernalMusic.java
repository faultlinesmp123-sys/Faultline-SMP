package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * THE INFERNAL's music (the Nether biome FaultlineWorld paints round 4900, -4900: Infernal.java there). Looped to every
 * player inside its dome (`infernal.music`, `music-seconds` 350.2), the game's own Nether tracks stopped while it plays;
 * boss music wins. NEVER in the prison under the castle: down there nothing is played or stopped, so players hear the
 * plain Nether's own music (the prison keeps the nether_wastes biome).
 */
final class InfernalMusic {
    static final String MUSIC = "faultline:infernal.music";
    private static final String[] VANILLA = {"minecraft:music.nether.nether_wastes", "minecraft:music.nether.basalt_deltas", "minecraft:music.nether.crimson_forest",
            "minecraft:music.nether.soul_sand_valley", "minecraft:music.nether.warped_forest", "minecraft:music.game", "minecraft:music.creative"};
    private final FaultlineItems plugin;
    private final Map<UUID, Long> at = new HashMap<>();

    InfernalMusic(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { try { tick(); } catch (RuntimeException ignored) { } }, 60L, 40L);
    }

    private static double cfg(FaultlineItems pl, String k, double def) { return pl.getConfig().getDouble("infernal." + k, def); }

    /** Inside the Infernal's dome (the Nether, by position: it works before the datapack's biome is loaded). */
    static boolean inDome(FaultlineItems pl, Location l) {
        if (l.getWorld() == null || l.getWorld().getEnvironment() != World.Environment.NETHER) return false;
        double dx = l.getX() - cfg(pl, "x", 4900), dz = l.getZ() - cfg(pl, "z", -4940);
        double r = cfg(pl, "radius", 366);
        // the Infernal is only the top of the Nether there (from y 104 up): under it is the plain Nether, and the prison
        return l.getY() >= cfg(pl, "min-y", 104) && dx * dx + dz * dz < r * r;
    }

    /** The prison: everything under the castle's ground, and the stair down to it. */
    static boolean inPrison(FaultlineItems pl, Location l) {
        if (l.getY() >= cfg(pl, "prison-top-y", 113)) return false;
        double x = l.getX() - cfg(pl, "x", 4900), z = l.getZ() - (cfg(pl, "z", -4940) + 40);
        return x > -246 && x < 296 && z > 0 && z < 180;
    }

    private static java.lang.reflect.Method api; private static boolean apiTried;
    /** FaultlineWorld knows the Infernal's real shape (the plateau, the lowland biome, never the prison); without it, the old box. */
    private boolean inInfernal(Location l) {
        if (l.getWorld() == null) return false;
        if (!apiTried || api == null && Bukkit.getCurrentTick() % 600 == 0) {
            apiTried = true;
            try {
                org.bukkit.plugin.Plugin fw = Bukkit.getPluginManager().getPlugin("FaultlineWorld");
                if (fw != null) api = Class.forName("net.faultlinesmp.world.InfernalApi", true, fw.getClass().getClassLoader()).getMethod("inInfernal", World.class, int.class, int.class, int.class);
            } catch (Throwable ignored) { }
        }
        if (api != null) try { return (Boolean) api.invoke(null, l.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ()); } catch (Throwable t) { api = null; }
        return inDome(plugin, l) && !inPrison(plugin, l);
    }

    private void tick() {
        if (!plugin.getConfig().getBoolean("infernal.music", true)) return;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Location l = p.getLocation();
            boolean in = inInfernal(l) && !(plugin.farlands != null && plugin.farlands.bossMusic(p));
            Long t = at.get(p.getUniqueId());
            if (!in) {
                if (t != null) { p.stopSound(MUSIC, SoundCategory.MUSIC); at.remove(p.getUniqueId()); }
                continue;
            }
            for (String k : VANILLA) p.stopSound(k, SoundCategory.MUSIC);
            if (t == null || now - t > cfg(plugin, "music-seconds", 350.2) * 1000) {
                p.playSound(p, MUSIC, SoundCategory.MUSIC, 1f, 1f);
                at.put(p.getUniqueId(), now);
            }
        }
        at.keySet().removeIf(id -> Bukkit.getPlayer(id) == null);
    }
}
