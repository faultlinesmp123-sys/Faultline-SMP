package net.faultlinesmp.world;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * OLD FARLANDS CHUNKS ARE REBUILT (2.0): most of the live server's Farlands was generated (flown through, pregenerated) before the
 * Broken Lands, the Outer Rim, the vaults and camps existed, and before the datapack's biomes were loaded: those chunks still show
 * the old snowy walls whatever the title says. The first time such a chunk loads it is generated again from the generator and every
 * Farlands block that differs is put in (Redraw: chests and other block entities already there stay), its biome is fixed, new
 * chests get loot, and a Lost Village's villagers turn up. A chunk players lived in (inhabited time over
 * {@code farlands.rebuild.skip-inhabited-minutes}, 30) is never touched: it's someone's base. Chunks generated new are marked and skipped.
 * {@code farlands.rebuild.enabled} (true), {@code ms-per-tick} (20).
 */
final class FarRebuild implements Listener {
    static final int VERSION = 2;            // 2: the Smear and the Debug Fields got their details
    private final FaultlineWorld plugin;
    private final NamespacedKey key;
    private final ArrayDeque<Long> todo = new ArrayDeque<>();
    private final Set<Long> queued = new HashSet<>();
    long done;

    FarRebuild(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "far_rebuilt");
        Bukkit.getScheduler().runTaskTimer(plugin, this::work, 40L, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { World w = main(); if (w != null) for (Chunk c : w.getLoadedChunks()) consider(c, false); }, 60L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("farlands.rebuild.enabled", true); }
    private World main() { for (World w : Bukkit.getWorlds()) if (w.getGenerator() instanceof WorldGen) return w; return null; }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunk(ChunkLoadEvent e) {
        if (!(e.getWorld().getGenerator() instanceof WorldGen)) return;
        consider(e.getChunk(), e.isNewChunk());
    }

    private void consider(Chunk ch, boolean fresh) {
        var pdc = ch.getPersistentDataContainer();
        Integer v = pdc.get(key, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) { ores(ch); return; }
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        // only the Farlands (the ring starts ~3200 from 0,0; a quick test before any terrain maths)
        if (Math.hypot(Math.max(Math.abs(bx + 8) - 8, 0), Math.max(Math.abs(bz + 8) - 8, 0)) < 3100) return;
        if (fresh) { pdc.set(key, PersistentDataType.INTEGER, VERSION); ores(ch); return; }       // made by today's generator already
        if (!on()) { ores(ch); return; }
        if (nearPortal(bx, bz)) return;                                                   // ModernPortal rebuilds its own ground
        long k = ((long) ch.getX() << 32) ^ (ch.getZ() & 0xffffffffL);
        if (queued.add(k)) todo.add(k);
    }

    /** The ore pass runs once the chunk is final (a redraw would erase it). */
    private void ores(Chunk ch) { if (plugin.farOres != null) try { plugin.farOres.consider(ch); } catch (Throwable ignored) { } }

    private static boolean nearPortal(int bx, int bz) {
        double dx = Math.max(0, Math.max(bx - ModernPortal.CXM, ModernPortal.CXM - bx - 15)), dz = Math.max(0, Math.max(bz - ModernPortal.CZM, ModernPortal.CZM - bz - 15));
        return Math.hypot(dx, dz) <= ModernPortal.CLEAR + 8;
    }

    private void work() {
        if (todo.isEmpty()) return;
        World w = main();
        if (w == null) return;
        long t0 = System.nanoTime(); int cfgMs = plugin.getConfig().getInt("farlands.rebuild.ms-per-tick", 8);
        if (cfgMs == 20) cfgMs = 8; // the old default: 20 ms a tick on top of everything else made slow ticks
        long budget = Math.max(2, Math.min(cfgMs, 15)) * 1_000_000L;
        while (!todo.isEmpty() && System.nanoTime() - t0 < budget) {
            long k = todo.poll(); queued.remove(k);
            int cx = (int) (k >> 32), cz = (int) k;
            if (!w.isChunkLoaded(cx, cz)) continue;          // it comes back the next time it loads
            try { rebuild(w, w.getChunkAt(cx, cz)); } catch (Throwable t) { plugin.getLogger().warning("[FarRebuild] chunk " + cx + "," + cz + ": " + t); }
        }
    }

    private void rebuild(World w, Chunk ch) {
        long lived = ch.getInhabitedTime(), limit = plugin.getConfig().getLong("farlands.rebuild.skip-inhabited-minutes", 240) * 60 * 20;
        var pdc = ch.getPersistentDataContainer();
        if (limit > 0 && lived > limit) { pdc.set(key, PersistentDataType.INTEGER, VERSION); ores(ch); return; }      // someone's base: left as it is
        Terrain t = plugin.gen.terrain(w);
        Map<Long, Boolean> far = new HashMap<>();
        Redraw.Keep keep = (x, y, z) -> far.computeIfAbsent(((long) x << 32) | (z & 0xFFFFFFFFL), kk -> t.column(x, z).farlands >= 0.5);
        long n = Redraw.chunk(w, ch.getX(), ch.getZ(), keep, b -> { if (plugin.life != null) try { plugin.life.fillOne(t, b.getState(false)); } catch (Throwable ignored) { } });
        if (plugin.life != null) plugin.life.fixFarlandsBiome(ch, true);
        settleContainers(ch);
        pdc.set(key, PersistentDataType.INTEGER, VERSION);
        if (plugin.rim != null) try { plugin.rim.villagers(ch); } catch (Throwable ignored) { }
        ores(ch);
        done++;
        if (n > 0) for (Player p : w.getPlayers()) {                     // nobody left inside the new ground
            Location l = p.getLocation();
            if (l.getBlockX() >> 4 != ch.getX() || l.getBlockZ() >> 4 != ch.getZ() || l.getBlock().isPassable() && l.getBlock().getRelative(0, 1, 0).isPassable()) continue;
            p.teleport(new Location(w, l.getX(), w.getHighestBlockYAt(l.getBlockX(), l.getBlockZ()) + 1, l.getZ(), l.getYaw(), l.getPitch()));
        }
    }

    /** Chests, barrels... that stood on the old walls are kept by the rebuild: one left over air is moved down onto the new ground, items and all. */
    private void settleContainers(Chunk ch) {
        World w = ch.getWorld();
        for (org.bukkit.block.BlockState st : ch.getTileEntities()) {
            if (!(st instanceof org.bukkit.block.Container c)) continue;
            org.bukkit.block.Block b = st.getBlock(), under = b.getRelative(0, -1, 0);
            if (!under.isPassable()) continue;
            int y = b.getY() - 1;
            while (y > w.getMinHeight() + 1 && w.getBlockAt(b.getX(), y - 1, b.getZ()).isPassable()) y--;
            org.bukkit.block.Block to = w.getBlockAt(b.getX(), y, b.getZ());
            if (to.getType().isSolid() || y <= w.getMinHeight() + 1) continue;
            org.bukkit.inventory.ItemStack[] items = c.getInventory().getContents().clone();
            org.bukkit.block.data.BlockData data = b.getBlockData().clone();
            c.getInventory().clear();
            b.setType(org.bukkit.Material.AIR, false);
            to.setBlockData(data, false);
            if (to.getState() instanceof org.bukkit.block.Container nc) nc.getInventory().setContents(items);
        }
    }

    int waiting() { return todo.size(); }
}
