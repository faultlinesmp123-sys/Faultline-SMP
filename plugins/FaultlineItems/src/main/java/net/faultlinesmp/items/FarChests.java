package net.faultlinesmp.items;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.data.Directional;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.LootTables;
import org.bukkit.persistence.PersistentDataType;

import java.util.Random;

/**
 * 2.0: Farlands loot chests scattered over the ground between 4000 and 10000 blocks out (Chebyshev, the border is square).
 * Done at runtime on each chunk's FIRST load after this update (chunk PDC faultlineitems:far_chest), so it also fills chunks
 * that were already generated / pregenerated. A chest uses FaultlineWorld's Farlands loot tables (the datapack), so
 * Farlands.onLoot adds its extras; deeper out = better tables. Never in a chunk that already has a block entity (bases,
 * vanilla structures) and never on water, lava or leaves.
 */
final class FarChests implements Listener {
    private final FaultlineItems plugin;
    private final NamespacedKey DONE;

    FarChests(FaultlineItems plugin) { this.plugin = plugin; DONE = new NamespacedKey(plugin, "far_chest"); }

    private double d(String k, double def) { return plugin.getConfig().getDouble("far-chests." + k, def); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent e) {
        if (!plugin.getConfig().getBoolean("far-chests.enabled", true)) return;
        World w = e.getWorld();
        if (w.getEnvironment() != World.Environment.NORMAL || Bukkit.getWorlds().isEmpty() || w != Bukkit.getWorlds().get(0)) return;
        Chunk c = e.getChunk();
        int cx = (c.getX() << 4) + 8, cz = (c.getZ() << 4) + 8, cheb = Math.max(Math.abs(cx), Math.abs(cz));
        int min = (int) d("min-distance", 4000), max = (int) d("max-distance", 10000);
        if (cheb < min || cheb >= max) return;
        if (c.getPersistentDataContainer().has(DONE, PersistentDataType.BYTE)) return;
        int cX = c.getX(), cZ = c.getZ();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!w.isChunkLoaded(cX, cZ)) return;           // try again on its next load
            Chunk ch = w.getChunkAt(cX, cZ);
            if (ch.getPersistentDataContainer().has(DONE, PersistentDataType.BYTE)) return;
            ch.getPersistentDataContainer().set(DONE, PersistentDataType.BYTE, (byte) 1);
            try { place(ch, cheb, min, max); } catch (Throwable t) { plugin.getLogger().warning("[FarChests] " + t); }
        });
    }

    private void place(Chunk ch, int cheb, int min, int max) {
        Random r = new Random(ch.getWorld().getSeed() ^ (ch.getX() * 341873128712L + ch.getZ() * 132897987541L) ^ 0xFA4C4E57L);
        double t = (cheb - min) / (double) Math.max(1, max - min);           // 0 at 4000 .. 1 at 10000
        double chance = d("chance-near", 0.02) + (d("chance-far", 0.05) - d("chance-near", 0.02)) * t;
        if (r.nextDouble() >= chance) return;
        if (ch.getTileEntities().length > 0) return;
        World w = ch.getWorld();
        for (int tries = 0; tries < 6; tries++) {
            int x = (ch.getX() << 4) + 2 + r.nextInt(12), z = (ch.getZ() << 4) + 2 + r.nextInt(12);
            int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            Block g = w.getBlockAt(x, y, z), at = g.getRelative(BlockFace.UP), above = at.getRelative(BlockFace.UP);
            Material m = g.getType();
            if (!m.isSolid() || m == Material.MAGMA_BLOCK || Tag.LEAVES.isTagged(m) || !at.getType().isAir() || !above.getType().isAir()) continue;
            if (y + 2 >= w.getMaxHeight()) continue;
            at.setType(Material.CHEST, false);
            if (at.getBlockData() instanceof Directional dir) {
                BlockFace[] f = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
                dir.setFacing(f[r.nextInt(4)]); at.setBlockData(dir, false);
            }
            if (at.getState() instanceof Chest chest) {
                chest.setLootTable(table(r, t), r.nextLong());
                chest.update(true, false);
            }
            // a marker so they can be spotted: a soul lantern / skull / bones beside it
            Block side = at.getRelative(new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}[r.nextInt(4)]);
            if (side.getType().isAir() && side.getRelative(BlockFace.DOWN).getType().isSolid()) {
                Material deco = switch (r.nextInt(4)) { case 0 -> Material.SOUL_LANTERN; case 1 -> Material.SKELETON_SKULL; case 2 -> Material.BONE_BLOCK; default -> Material.LANTERN; };
                side.setType(deco, false);
            }
            return;
        }
    }

    /** Camp loot near 4000, vaults further out, deep vaults past ~7000. Falls back to a vanilla table without the datapack. */
    private LootTable table(Random r, double t) {
        double roll = r.nextDouble();
        String id = roll < 0.15 + 0.45 * t ? "chests/farlands_vault_deep" : roll < 0.55 + 0.25 * t ? "chests/farlands_vault" : "chests/farlands_camp";
        LootTable lt = Bukkit.getLootTable(new NamespacedKey("faultline", id));
        return lt != null ? lt : (t > 0.5 ? LootTables.BASTION_TREASURE : LootTables.SIMPLE_DUNGEON).getLootTable();
    }
}
