package net.faultlinesmp.world;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * /fworld regen [radius] [confirm]: rebuilds the Farlands round you IN PLACE, no restart: every chunk in the radius is generated
 * again by the Faultline generator and every block that differs is set (the old walls, their snow, anything built there),
 * then the chunk's biome is set to the generator's (no more snow) and its chests / spawners get loot. Only columns that are
 * Farlands (never the islands, spawn or the factions). Containers already there stay (with their items). For chunks saved
 * before the Broken Lands / the datapack existed, where /fworld resetfarlands didn't take.
 */
final class Regen {
    private final FaultlineWorld plugin;
    private BukkitTask task;

    Regen(FaultlineWorld plugin) { this.plugin = plugin; }

    boolean command(Player p, String[] args) {
        if (args.length > 1 && args[1].equalsIgnoreCase("stop")) {
            if (task != null) { task.cancel(); task = null; p.sendMessage("§3[World] §eRegen stopped."); } else p.sendMessage("§7Nothing running.");
            return true;
        }
        World w = p.getWorld();
        if (!(w.getGenerator() instanceof WorldGen)) { p.sendMessage("§cThis world isn't made by FaultlineWorld."); return true; }
        int r = 96;
        boolean confirm = false;
        for (int i = 1; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("confirm")) confirm = true;
            else try { r = Math.max(16, Math.min(256, Integer.parseInt(args[i]))); } catch (NumberFormatException ignored) { }
        }
        Terrain t = plugin.gen.terrain(w);
        int px = p.getLocation().getBlockX(), pz = p.getLocation().getBlockZ();
        if (t.column(px, pz).farlands < 0.5) { p.sendMessage("§cYou're not in the Farlands. Regen only works out there."); return true; }
        Deque<int[]> chunks = new ArrayDeque<>();
        for (int cx = (px - r) >> 4; cx <= (px + r) >> 4; cx++) for (int cz = (pz - r) >> 4; cz <= (pz + r) >> 4; cz++) chunks.add(new int[]{cx, cz});
        chunks = new ArrayDeque<>(chunks.stream().sorted(Comparator.comparingDouble(c -> Math.hypot((c[0] << 4) + 8 - px, (c[1] << 4) + 8 - pz))).toList());
        boolean dp = WorldGen.BiomeMap.lookup("faultline:missing_chunks") != null;
        if (!confirm) {
            p.sendMessage("§3[World] §eRebuilds the Farlands within " + r + " blocks of you (" + chunks.size() + " chunks) from the generator: the old walls, snow and ANYTHING built there in that radius are replaced. Only Farlands columns; containers stay.");
            if (!dp) p.sendMessage("§cThe datapack biomes aren't loaded, so the biome can't be fixed (it would keep snowing). Restart the server first.");
            p.sendMessage("§e/fworld regen " + r + " confirm §7to do it (max 256). §8/fworld regen stop");
            return true;
        }
        if (task != null) { p.sendMessage("§cA regen is already running (/fworld regen stop)."); return true; }
        final int rad = r;
        Map<Long, Boolean> far = new HashMap<>();
        Redraw.Keep keep = (x, y, z) -> Math.hypot(x - px, z - pz) <= rad
                && far.computeIfAbsent(((long) x << 32) | (z & 0xFFFFFFFFL), k -> t.column(x, z).farlands >= 0.5);
        long[] changed = {0};
        int total = chunks.size();
        Deque<int[]> q = chunks;
        p.sendMessage("§3[World] §eRegenerating " + total + " chunks...");
        plugin.getLogger().info("[Regen] " + p.getName() + " regenerates r " + r + " round " + px + " " + pz);
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long t0 = System.nanoTime();
            while (!q.isEmpty() && System.nanoTime() - t0 < 30_000_000L) {
                int[] c = q.poll();
                try {
                    changed[0] += Redraw.chunk(w, c[0], c[1], keep, b -> { if (plugin.life != null) try { plugin.life.fillOne(t, b.getState(false)); } catch (Throwable ignored) { } });
                    if (plugin.life != null) plugin.life.fixFarlandsBiome(w.getChunkAt(c[0], c[1]), true);
                } catch (Throwable err) { plugin.getLogger().warning("[Regen] chunk " + c[0] + "," + c[1] + ": " + err); }
            }
            if (!q.isEmpty()) return;
            task.cancel();
            task = null;
            for (Player o : w.getPlayers()) {
                Location l = o.getLocation();
                if (Math.hypot(l.getX() - px, l.getZ() - pz) > rad + 2 || (l.getBlock().isPassable() && l.getBlock().getRelative(0, 1, 0).isPassable())) continue;
                int y = w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) + 1;
                o.teleport(new Location(w, l.getBlockX() + 0.5, y, l.getBlockZ() + 0.5, l.getYaw(), l.getPitch()));
            }
            plugin.getLogger().info("[Regen] done: " + changed[0] + " blocks");
            if (p.isOnline()) p.sendMessage("§3[World] §aDone: " + changed[0] + " blocks changed. §7(Fly away and back if some chunks still look old: your game may have cached them.)");
        }, 1, 1);
        return true;
    }

    void stop() { if (task != null) { task.cancel(); task = null; } }
}
