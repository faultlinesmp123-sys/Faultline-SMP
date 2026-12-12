package net.faultlinesmp.world;

import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.plugin.Plugin;
import org.terraform.data.TerraformWorld;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 2.0 world rework: makes TerraformGenerator use OUR TerraformWorld (TerraSteer: our islands, climates, ranges).
 *
 * Terraform keeps one TerraformWorld per world name in a static map and, at WorldInitEvent, makes a fresh plain one and
 * builds its NMS chunk generator round it. Here, before that (getDefaultPopulators, which the server asks while it makes
 * the world) our TerraSteer goes into the map, and right after Terraform's own WorldInitEvent handler (MONITOR) it goes
 * back in and every field of Terraform's NMS generator that holds a TerraformWorld (or a biome source made from one) is
 * pointed at it. Every later TerraformWorld.get(...) returns it.
 */
final class TerraHook implements Listener {

    private static final Map<String, TerraSteer> STEERS = new ConcurrentHashMap<>();
    static volatile String status = "not hooked yet";

    private final Plugin plugin;

    TerraHook(Plugin plugin) { this.plugin = plugin; }

    /** The steered world for this name (made once). Also puts it in Terraform's own map. */
    static TerraSteer steer(String name, long seed) {
        TerraSteer s = STEERS.compute(name, (k, old) -> old != null && old.getSeed() == seed ? old : new TerraSteer(name, seed));
        worlds().put(name, s);
        return s;
    }

    static TerraSteer of(String name) { return STEERS.get(name); }

    /** The steered world with this seed (the main world), or null before it exists (previews: set by the tool). */
    static TerraSteer bySeed(long seed) {
        for (TerraSteer s : STEERS.values()) if (s.getSeed() == seed) return s;
        return PREVIEW;
    }
    static volatile TerraSteer PREVIEW;

    private static final Map<Long, Integer> HEIGHTS = new ConcurrentHashMap<>();

    /**
     * Terraform's ground height at (x, z): the top solid block (may be under the sea). Cached (sites, shrines and the
     * Ocean faction ask the same spots from every chunk they touch). Without Terraform: sea level.
     */
    static int height(long seed, int x, int z) {
        long k = (((long) x) << 32) ^ (z & 0xFFFFFFFFL) ^ (seed * 0x9E3779B97F4A7C15L);
        Integer v = HEIGHTS.get(k);
        if (v != null) return v;
        TerraSteer s = bySeed(seed);
        int h;
        try { h = s == null ? Layout.SEA : org.terraform.coregen.HeightMap.getBlockHeight(s, x, z); }
        catch (Throwable e) { h = Layout.SEA; }
        if (HEIGHTS.size() > 200_000) HEIGHTS.clear();
        HEIGHTS.put(k, h);
        return h;
    }

    /** Terraform's ground height at (x, z) WITHOUT our cache (the Map Board: it would wipe the builds' cached heights). */
    static int rawHeight(long seed, int x, int z) {
        TerraSteer s = bySeed(seed);
        try { return s == null ? Layout.SEA : org.terraform.coregen.HeightMap.getBlockHeight(s, x, z); }
        catch (Throwable e) { return Layout.SEA; }
    }

    /** Seeds whose builds, shrines, roads and ocean paths are worked out (see warm). */
    static final java.util.Set<Long> READY = ConcurrentHashMap.newKeySet();

    /**
     * Works out where every build, shrine, road and ocean path goes for this world's seed, on its own thread, the moment the
     * world is hooked: chunk generation needs it for its first chunk, and done there it held every generation thread up.
     */
    void warm(World w) {
        long seed = w.getSeed();
        Terrain t = FaultlineWorld.INSTANCE != null ? FaultlineWorld.INSTANCE.gen.terrain(w) : new Terrain(seed);
        Thread th = new Thread(() -> {
            long t0 = System.currentTimeMillis();
            try {
                Sites.placed(t); Shrines.placed(t); FactionRoads.roads(t); OceanFaction.runs(t); JungleDetail.roads(t);
                // every build's floor height too: Sites.heal asks for it on the main thread (a cold Terraform height froze it)
                for (Layout.Site s : Sites.placed(t)) { Schematic sc = Sites.LOADED.get(s.file()); if (sc != null) Sites.oy(t, s, sc); }
                plugin.getLogger().info("[World] builds, shrines and roads placed in " + (System.currentTimeMillis() - t0) + " ms");
            } catch (Throwable e) { plugin.getLogger().warning("[World] working out the builds failed (they'll be worked out on the first chunk): " + e); }
            READY.add(seed);
        }, "FaultlineWorld-placement");
        th.setDaemon(true);
        th.start();
    }

    @SuppressWarnings("unchecked")
    static Map<String, TerraformWorld> worlds() {
        try {
            Field f = TerraformWorld.class.getDeclaredField("WORLDS");
            f.setAccessible(true);
            return (Map<String, TerraformWorld>) f.get(null);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException("TerraformGenerator changed: no WORLDS map", e); }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInit(WorldInitEvent e) {
        World w = e.getWorld();
        if (!(w.getGenerator() instanceof WorldGen)) return;
        try {
            TerraformWorld plain = worlds().get(w.getName());
            TerraSteer s = steer(w.getName(), w.getSeed());
            if (plain != null && plain != s) { s.minY = plain.minY; s.maxY = plain.maxY; }
            else { s.minY = w.getMinHeight(); s.maxY = w.getMaxHeight(); }
            Object handle = w.getClass().getMethod("getHandle").invoke(w);
            Object source = handle.getClass().getMethod("getChunkSource").invoke(handle);
            Object gen = source.getClass().getMethod("getGenerator").invoke(source);
            int n = repoint(gen, s);
            status = "hooked into " + gen.getClass().getSimpleName() + " (" + n + " fields)";
            plugin.getLogger().info("[Terraform] " + w.getName() + ": our island layout " + status);
            warm(w);
        } catch (Throwable t) {
            status = "FAILED: " + t;
            plugin.getLogger().severe("[Terraform] couldn't steer " + w.getName() + "'s terrain (it will be Terraform's own world, not our islands): " + t);
        }
    }

    /** Points every TerraformWorld field (and biome source built from one) of Terraform's NMS generator at ours. */
    static int repoint(Object gen, TerraSteer s) throws ReflectiveOperationException {
        int n = 0;
        for (Class<?> k = gen.getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
            if (!k.getName().startsWith("org.terraform")) continue;
            for (Field f : k.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (TerraformWorld.class.isAssignableFrom(f.getType())) { f.set(gen, s); n++; continue; }
                if (!f.getType().getName().startsWith("org.terraform")) continue;
                Constructor<?> c;
                try { c = f.getType().getDeclaredConstructor(TerraformWorld.class); } catch (NoSuchMethodException none) { continue; }
                c.setAccessible(true);
                f.set(gen, c.newInstance(s));
                n++;
            }
        }
        if (n == 0) throw new IllegalStateException("no TerraformWorld fields in " + gen.getClass().getName());
        return n;
    }
}
