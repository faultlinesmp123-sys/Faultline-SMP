package net.faultlinesmp.world;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.ShulkerBox;
import org.bukkit.loot.LootTable;
import org.bukkit.loot.LootTables;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * RICHER ORES THE FURTHER OUT (2.0): every Farlands chunk (new or old) gets an ore pass once, on top of the generator's plain
 * ores. Richness r = 0 at the Farlands' inner edge (Chebyshev 3300 from 0,0) to 1 at the border (10000). The number of veins
 * grows with r (4 at the edge, ~26 at the border), and the mix moves from iron / gold toward emerald and diamond; ancient debris
 * from r 0.25 (~2 veins a chunk at the border), lone diamond blocks from r 0.45 (~1 per 12 chunks at the border), shulker boxes
 * full of Farlands loot standing on cave floors from r 0.55 (~1 per 20), and a netherite block from r 0.8 (~1 per 50 at the border). Half the veins are put in cave walls / floors (`exposed`), so caves show them.
 * Only natural rock is replaced (stone, deepslate, tuff, granite, diorite, andesite, calcite, blackstone, basalt, netherrack...),
 * deepslate ores below y 0 or in deepslate / tuff. A chunk someone lived in (inhabited time over
 * {@code farlands.ores.skip-inhabited-minutes} 240) is left alone. Runs after FarRebuild (its redraw would erase the ores), so
 * FarRebuild calls {@link #consider}. Chunk PDC {@code faultlineworld:far_ores} = done. {@code farlands.ores.enabled} (true),
 * {@code veins-at-edge} 4, {@code veins-at-border} 26, {@code ms-per-tick} 4.
 */
final class FarOres {
    static final int VERSION = 1;
    private final FaultlineWorld plugin;
    private final NamespacedKey key;
    private final ArrayDeque<Long> todo = new ArrayDeque<>();
    private final Set<Long> queued = new HashSet<>();
    long done, placed;

    private static final Set<Material> ROCK = EnumSet.of(Material.STONE, Material.DEEPSLATE, Material.TUFF, Material.GRANITE,
            Material.DIORITE, Material.ANDESITE, Material.CALCITE, Material.BLACKSTONE, Material.BASALT, Material.SMOOTH_BASALT,
            Material.NETHERRACK, Material.COBBLED_DEEPSLATE, Material.MOSSY_COBBLESTONE, Material.DRIPSTONE_BLOCK);

    FarOres(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "far_ores");
        Bukkit.getScheduler().runTaskTimer(plugin, this::work, 45L, 1L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("farlands.ores.enabled", true); }

    /** 0 at the Farlands' inner edge, 1 at the border (Chebyshev). */
    static double richness(double x, double z) {
        double c = Math.max(Math.abs(x), Math.abs(z));
        return Math.max(0, Math.min(1, (c - 3300) / 6700.0));
    }

    /** Called once the chunk is final (FarRebuild marked it). */
    void consider(Chunk ch) {
        if (!on()) return;
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        if (Math.max(Math.abs(bx + 8), Math.abs(bz + 8)) < 3300) return;
        Integer v = ch.getPersistentDataContainer().get(key, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) return;
        long k = ((long) ch.getX() << 32) ^ (ch.getZ() & 0xffffffffL);
        if (queued.add(k)) todo.add(k);
    }

    private void work() {
        if (todo.isEmpty()) return;
        World w = null;
        for (World x : Bukkit.getWorlds()) if (x.getGenerator() instanceof WorldGen) { w = x; break; }
        if (w == null) return;
        long t0 = System.nanoTime();
        long budget = Math.max(1, Math.min(plugin.getConfig().getInt("farlands.ores.ms-per-tick", 4), 10)) * 1_000_000L;
        while (!todo.isEmpty() && System.nanoTime() - t0 < budget) {
            long k = todo.poll(); queued.remove(k);
            int cx = (int) (k >> 32), cz = (int) k;
            if (!w.isChunkLoaded(cx, cz)) continue;          // again next time it loads
            try { ores(w, w.getChunkAt(cx, cz)); } catch (Throwable t) { plugin.getLogger().warning("[FarOres] chunk " + cx + "," + cz + ": " + t); }
        }
    }

    private enum Ore { IRON, GOLD, REDSTONE, LAPIS, EMERALD, DIAMOND, DEBRIS, DIAMOND_BLOCK, NETHERITE_BLOCK, SHULKER }

    private void ores(World w, Chunk ch) {
        var pdc = ch.getPersistentDataContainer();
        pdc.set(key, PersistentDataType.INTEGER, VERSION);
        long limit = plugin.getConfig().getLong("farlands.ores.skip-inhabited-minutes", 240) * 60 * 20;
        if (limit > 0 && ch.getInhabitedTime() > limit) return;                 // someone's base
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        Terrain t = plugin.gen.terrain(w);
        if (t.column(bx + 8, bz + 8).farlands < 0.5) return;                    // the blend ring is Terraform's ground
        double r = richness(bx + 8, bz + 8);
        Random rnd = new Random(WorldGen.hash(w.getSeed(), ch.getX(), ch.getZ(), 0x0E5F));
        ChunkSnapshot s = ch.getChunkSnapshot(true, false, false);
        int minY = w.getMinHeight() + 5;
        double lo = plugin.getConfig().getDouble("farlands.ores.veins-at-edge", 4), hi = plugin.getConfig().getDouble("farlands.ores.veins-at-border", 26);
        int veins = (int) Math.round(lo + (hi - lo) * r);
        for (int i = 0; i < veins; i++) {
            int x = rnd.nextInt(16), z = rnd.nextInt(16);
            int top = s.getHighestBlockYAt(x, z) - 3;
            if (top <= minY + 2) continue;
            Ore ore = pick(rnd, r);
            boolean exposed = ore == Ore.SHULKER || rnd.nextBoolean();
            int y;
            if (exposed) {
                List<Integer> spots = new ArrayList<>();
                for (int yy = top; yy > minY; yy--) {
                    Material m = s.getBlockType(x, yy, z);
                    if (ore == Ore.SHULKER) { if (m.isAir() && ROCK.contains(s.getBlockType(x, yy - 1, z)) && s.getBlockType(x, yy + 1, z).isAir()) spots.add(yy); }
                    else if (ROCK.contains(m) && (s.getBlockType(x, yy + 1, z).isAir() || s.getBlockType(x, yy - 1, z).isAir())) spots.add(yy);
                }
                if (spots.isEmpty()) { if (ore == Ore.SHULKER) continue; y = minY + rnd.nextInt(top - minY); }
                else y = spots.get(rnd.nextInt(spots.size()));
            } else y = minY + rnd.nextInt(top - minY);
            if (ore == Ore.SHULKER) { shulker(w, bx + x, y, bz + z, rnd); continue; }
            int size = switch (ore) {
                case IRON -> 4 + rnd.nextInt(6); case GOLD, REDSTONE, LAPIS -> 3 + rnd.nextInt(5);
                case EMERALD -> 1 + rnd.nextInt(3); case DIAMOND -> 2 + rnd.nextInt(3 + (int) (r * 4));
                case DEBRIS -> 1 + rnd.nextInt(2 + (int) (r * 2)); default -> 1;
            };
            int cx = x, cy = y, cz = z;
            for (int n = 0; n < size; n++) {
                if (cx >= 0 && cx < 16 && cz >= 0 && cz < 16 && cy > minY && cy < w.getMaxHeight()) {
                    Material host = s.getBlockType(cx, cy, cz);
                    if (ROCK.contains(host)) {
                        Material m = material(ore, host == Material.DEEPSLATE || host == Material.TUFF || host == Material.COBBLED_DEEPSLATE || cy < 0);
                        Block b = w.getBlockAt(bx + cx, cy, bz + cz);
                        if (b.getType() == host) { b.setType(m, false); placed++; }
                    }
                }
                switch (rnd.nextInt(6)) { case 0 -> cx++; case 1 -> cx--; case 2 -> cy++; case 3 -> cy--; case 4 -> cz++; default -> cz--; }
            }
        }
        done++;
    }

    private static Ore pick(Random rnd, double r) {
        double[] w = {
                30,                              // iron
                10,                              // gold
                6,                               // redstone
                4,                               // lapis
                2 + 14 * r,                      // emerald
                2 + 22 * r,                      // diamond
                r > 0.25 ? 10 * (r - 0.25) : 0,  // ancient debris
                r > 0.45 ? 0.6 * (r - 0.45) : 0,   // diamond block
                r > 0.8 ? 0.4 * (r - 0.8) : 0,   // netherite block (very rare)
                r > 0.55 ? 0.4 * (r - 0.55) : 0    // shulker box of loot
        };
        double sum = 0; for (double d : w) sum += d;
        double roll = rnd.nextDouble() * sum;
        Ore[] all = Ore.values();
        for (int i = 0; i < w.length; i++) { roll -= w[i]; if (roll < 0) return all[i]; }
        return Ore.IRON;
    }

    private static Material material(Ore o, boolean deep) {
        return switch (o) {
            case IRON -> deep ? Material.DEEPSLATE_IRON_ORE : Material.IRON_ORE;
            case GOLD -> deep ? Material.DEEPSLATE_GOLD_ORE : Material.GOLD_ORE;
            case REDSTONE -> deep ? Material.DEEPSLATE_REDSTONE_ORE : Material.REDSTONE_ORE;
            case LAPIS -> deep ? Material.DEEPSLATE_LAPIS_ORE : Material.LAPIS_ORE;
            case EMERALD -> deep ? Material.DEEPSLATE_EMERALD_ORE : Material.EMERALD_ORE;
            case DIAMOND -> deep ? Material.DEEPSLATE_DIAMOND_ORE : Material.DIAMOND_ORE;
            case DEBRIS -> Material.ANCIENT_DEBRIS;
            case DIAMOND_BLOCK -> Material.DIAMOND_BLOCK;
            case NETHERITE_BLOCK -> Material.NETHERITE_BLOCK;
            case SHULKER -> Material.SHULKER_BOX;
        };
    }

    private static final Material[] BOXES = {Material.SHULKER_BOX, Material.BLACK_SHULKER_BOX, Material.GRAY_SHULKER_BOX,
            Material.PURPLE_SHULKER_BOX, Material.RED_SHULKER_BOX, Material.CYAN_SHULKER_BOX};

    /** A shulker box of Farlands loot standing on a cave floor. */
    private void shulker(World w, int x, int y, int z, Random rnd) {
        Block b = w.getBlockAt(x, y, z);
        if (!b.getType().isAir()) return;
        b.setType(BOXES[rnd.nextInt(BOXES.length)], false);
        if (!(b.getState(false) instanceof ShulkerBox box)) return;
        LootTable lt = Bukkit.getLootTable(NamespacedKey.fromString("faultline:chests/farlands_vault_deep"));
        if (lt == null) lt = LootTables.END_CITY_TREASURE.getLootTable();
        box.setLootTable(lt, rnd.nextLong());
        box.update(true, false);
        placed++;
    }

    int waiting() { return todo.size(); }
}
