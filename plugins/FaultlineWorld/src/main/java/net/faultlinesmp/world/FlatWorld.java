package net.faultlinesmp.world;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;

import java.util.List;
import java.util.Random;

/**
 * FAULTLINE_FLAT: the builders' world. Flat grass at y 64 (bedrock, stone, three of dirt, grass), plains everywhere, no
 * structures, no caves, no mobs; a border at x / z +-2500; its spawn at 0, 65, 0. Only admins ({@code faultlineworld.flat},
 * op) can be there: anyone else who arrives (a teleport, a portal, logging in there) is put at the main world's spawn.
 */
final class FlatWorld implements Listener {
    static final String NAME = "Faultline_flat";
    static final int GROUND = 64, HALF = 2500;
    private final FaultlineWorld plugin;
    private World world;

    FlatWorld(FaultlineWorld plugin) {
        this.plugin = plugin;
        if (!plugin.getConfig().getBoolean("flat-world.enabled", true)) return;
        world = Bukkit.getWorld(NAME);
        if (world == null) world = new WorldCreator(NAME).environment(World.Environment.NORMAL).generateStructures(false).generator(new Gen()).biomeProvider(new Plains()).createWorld();
        if (world == null) { plugin.getLogger().warning("[Flat] couldn't make the world " + NAME); return; }
        world.getWorldBorder().setCenter(0.5, 0.5);
        world.getWorldBorder().setSize(plugin.getConfig().getDouble("flat-world.border-size", HALF * 2.0));
        world.setSpawnLocation(0, GROUND + 1, 0);
        // NO setSpawnFlags(false, false) here: on 26.x it reached EVERY world (no mobs spawned in the Overworld). onSpawn
        // below already stops natural spawns in this world; spawning is switched back on everywhere it was cut off.
        respawnMobs(world);
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL && !w.equals(world)) respawnMobs(w);
        plugin.getLogger().info("[Flat] " + NAME + " is up: flat at y " + GROUND + ", border +-" + HALF + ", admins only (/fworld flat).");
    }

    /** Monster + animal spawning on, and the mob spawning game rule back on, if something switched them off. */
    @SuppressWarnings({"deprecation", "removal"})
    private void respawnMobs(World w) {
        try {
            if (!w.getAllowMonsters() || !w.getAllowAnimals()) {
                w.setSpawnFlags(true, true);
                plugin.getLogger().warning("[Flat] mob spawning was OFF in " + w.getName() + ": switched back on");
            }
        } catch (Throwable ignored) { }
        try {
            Boolean rule = w.getGameRuleValue(org.bukkit.GameRule.DO_MOB_SPAWNING);
            if (Boolean.FALSE.equals(rule)) {
                w.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, true);
                plugin.getLogger().warning("[Flat] the mob spawning game rule was OFF in " + w.getName() + ": switched back on");
            }
        } catch (Throwable ignored) { }
    }

    World world() { return world; }
    Location spawn() { return world == null ? null : new Location(world, 0.5, GROUND + 1, 0.5); }
    static boolean allowed(Player p) { return p.hasPermission("faultlineworld.flat"); }

    private void sendOut(Player p) {
        World main = Bukkit.getWorlds().get(0);
        p.teleport(main.getSpawnLocation());
        p.sendMessage(ChatColor.RED + "That world is for the builders only.");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (world == null || e.getTo() == null || !world.equals(e.getTo().getWorld()) || allowed(e.getPlayer())) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage(ChatColor.RED + "That world is for the builders only.");
    }

    @EventHandler public void onWorld(PlayerChangedWorldEvent e) { if (world != null && world.equals(e.getPlayer().getWorld()) && !allowed(e.getPlayer())) Bukkit.getScheduler().runTask(plugin, () -> sendOut(e.getPlayer())); }
    @EventHandler public void onJoin(PlayerJoinEvent e) { if (world != null && world.equals(e.getPlayer().getWorld()) && !allowed(e.getPlayer())) Bukkit.getScheduler().runTask(plugin, () -> sendOut(e.getPlayer())); }

    @EventHandler(ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (world == null || !world.equals(e.getLocation().getWorld())) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.NATURAL || r == CreatureSpawnEvent.SpawnReason.PATROL || r == CreatureSpawnEvent.SpawnReason.REINFORCEMENTS || r == CreatureSpawnEvent.SpawnReason.VILLAGE_INVASION) e.setCancelled(true);
    }

    static final class Gen extends ChunkGenerator {
        @Override public void generateNoise(WorldInfo info, Random random, int cx, int cz, ChunkData data) {
            int min = data.getMinHeight();
            data.setRegion(0, min, 0, 16, min + 1, 16, Material.BEDROCK);
            data.setRegion(0, min + 1, 0, 16, GROUND - 3, 16, Material.STONE);
            data.setRegion(0, GROUND - 3, 0, 16, GROUND, 16, Material.DIRT);
            data.setRegion(0, GROUND, 0, 16, GROUND + 1, 16, Material.GRASS_BLOCK);
        }
        @Override public boolean shouldGenerateNoise() { return false; }
        @Override public boolean shouldGenerateSurface() { return false; }
        @Override public boolean shouldGenerateCaves() { return false; }
        @Override public boolean shouldGenerateDecorations() { return false; }
        @Override public boolean shouldGenerateMobs() { return false; }
        @Override public boolean shouldGenerateStructures() { return false; }
        @Override public Location getFixedSpawnLocation(World w, Random r) { return new Location(w, 0.5, GROUND + 1, 0.5); }
    }

    static final class Plains extends BiomeProvider {
        @Override public Biome getBiome(WorldInfo info, int x, int y, int z) { return Biome.PLAINS; }
        @Override public List<Biome> getBiomes(WorldInfo info) { return List.of(Biome.PLAINS); }
    }
}
