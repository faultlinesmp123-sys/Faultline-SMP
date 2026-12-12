package net.faultlinesmp.world;

import java.io.File;

/**
 * Previews: makes TerraformGenerator work outside a server (MockBukkit): its config, logger, caches, a stub NMS injector
 * and a stand-in plugin instance. Run with a REMAPPED Terraform jar (tools/world_preview/tf_remap.sh: Paper normally
 * rewrites its old enum names and Biome calls when it loads the plugin).
 */
public final class TfInit {
    private TfInit() {}

    static final class Inj extends org.terraform.coregen.NMSInjectorAbstract {
        public boolean attemptInject(org.bukkit.World w) { return false; }
        public org.terraform.coregen.populatordata.PopulatorDataICAAbstract getICAData(org.bukkit.Chunk c) { return null; }
        public org.terraform.coregen.populatordata.PopulatorDataICAAbstract getICAData(org.terraform.coregen.populatordata.PopulatorDataAbstract c) { return null; }
        public void storeBee(org.bukkit.block.Beehive b) {}
        public int getMinY() { return -64; }
        public int getMaxY() { return 528; }
    }

    /** Call after MockBukkit.mock(). */
    public static void init(File dir) throws Exception {
        java.lang.reflect.Field uf = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); uf.setAccessible(true);
        sun.misc.Unsafe U = (sun.misc.Unsafe) uf.get(null);
        Object inst = U.allocateInstance(org.terraform.main.TerraformGeneratorPlugin.class);
        java.lang.reflect.Field ifd = org.terraform.main.TerraformGeneratorPlugin.class.getDeclaredField("instance"); ifd.setAccessible(true); ifd.set(null, inst);
        Object mp = org.mockbukkit.mockbukkit.MockBukkit.createMockPlugin();
        for (Class<?> k = org.bukkit.plugin.java.JavaPlugin.class; k != Object.class; k = k.getSuperclass())
            for (java.lang.reflect.Field f : k.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                if (!f.getType().isPrimitive()) U.putObject(inst, U.objectFieldOffset(f), f.get(mp));
                else if (f.getType() == boolean.class) U.putBoolean(inst, U.objectFieldOffset(f), f.getBoolean(mp));
            }
        new File(dir, "plugins/TerraformGenerator").mkdirs();
        org.terraform.main.config.TConfig.init(new File(dir, "tfconfig.yml"));
        org.terraform.main.TerraformGeneratorPlugin.logger = new org.terraform.main.TLogger();
        org.terraform.main.TerraformGeneratorPlugin.injector = new Inj();
        try { org.terraform.main.TerraformGeneratorPlugin.watchdogSuppressant = new org.terraform.watchdog.TfgWatchdogSuppressant(); } catch (Throwable t) { System.out.println("[tf] watchdog: " + t); }
        try { org.terraform.utils.GenUtils.initGenUtils(); } catch (Throwable t) { System.out.println("[tf] genutils: " + t); }
        try { org.terraform.utils.BlockUtils.initBlockUtils(); } catch (Throwable t) { System.out.println("[tf] blockutils: " + t); }
        org.terraform.main.config.TConfig c = org.terraform.main.config.TConfig.c;
        c.HEIGHT_MAP_SEA_LEVEL = Layout.SEA;
        c.BIOME_MUSHROOM_ISLAND_WEIGHT = 0;
        org.terraform.coregen.bukkit.TerraformGenerator.updateSeaLevelFromConfig();
        org.terraform.coregen.HeightMap.spawnFlatRadiusSquared = -1;
        org.terraform.biome.BiomeBank.initSinglesConfig();
        org.terraform.coregen.bukkit.TerraformGenerator.CHUNK_CACHE = new org.terraform.utils.datastructs.ConcurrentLRUCache<>("CC", 2000,
                p -> new org.terraform.coregen.ChunkCache(p.tw(), p.x(), p.z()));
    }

    /** Our steered TerraformWorld for a world name + seed (also the one heights are read from). */
    public static TerraSteer world(String name, long seed) {
        TerraSteer s = TerraHook.steer(name, seed);
        s.minY = -64; s.maxY = 528;
        TerraHook.PREVIEW = s;
        return s;
    }
}
