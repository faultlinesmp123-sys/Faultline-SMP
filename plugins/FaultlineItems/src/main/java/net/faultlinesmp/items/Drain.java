package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFromToEvent;

import java.io.File;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * /drain [radius] (op): every drop of water in a sphere round you goes (still + flowing water, kelp, seagrass, bubble columns,
 * waterlogged blocks dried), a slice a tick. The sphere is remembered (drained.yml), and water flowing INTO it from outside is
 * cancelled for good, so the sea can't refill it (water a player pours inside still flows). /drain list, /drain undo (forgets
 * your last area: water can flow back in), /drain clear (forgets all).
 */
final class Drain implements TabExecutor, Listener {
    static final String PERM = "items.drain";
    static final int MAX_RADIUS = 96;
    private static final Set<Material> WET = EnumSet.of(Material.WATER, Material.KELP, Material.KELP_PLANT, Material.SEAGRASS,
            Material.TALL_SEAGRASS, Material.BUBBLE_COLUMN);

    private record Area(String world, int x, int y, int z, int r) {
        boolean in(World w, int bx, int by, int bz) {
            if (!w.getName().equals(world)) return false;
            long dx = bx - x, dy = by - y, dz = bz - z;
            return dx * dx + dy * dy + dz * dz <= (long) r * r;
        }
    }

    private final FaultlineItems plugin;
    private final File file;
    private final List<Area> areas = new ArrayList<>();

    Drain(FaultlineItems plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "drained.yml");
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        ConfigurationSection s = y.getConfigurationSection("areas");
        if (s != null) for (String k : s.getKeys(false)) {
            ConfigurationSection a = s.getConfigurationSection(k);
            if (a != null) areas.add(new Area(a.getString("world", ""), a.getInt("x"), a.getInt("y"), a.getInt("z"), a.getInt("r")));
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (int i = 0; i < areas.size(); i++) {
            Area a = areas.get(i);
            String k = "areas." + i + ".";
            y.set(k + "world", a.world); y.set(k + "x", a.x); y.set(k + "y", a.y); y.set(k + "z", a.z); y.set(k + "r", a.r);
        }
        SafeYaml.write(plugin, file, y.saveToString());
    }

    private boolean inAny(World w, int x, int y, int z) {
        for (Area a : areas) if (a.in(w, x, y, z)) return true;
        return false;
    }

    /** The sea never flows into a drained area (water poured inside it still flows inside). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) {
        if (areas.isEmpty()) return;
        Block to = e.getToBlock(), from = e.getBlock();
        World w = to.getWorld();
        if (inAny(w, to.getX(), to.getY(), to.getZ()) && !inAny(w, from.getX(), from.getY(), from.getZ())) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission(PERM)) { s.sendMessage(ChatColor.RED + "Only admins can drain water."); return true; }
        String sub = a.length > 0 ? a[0].toLowerCase() : "";
        if (sub.equals("list")) {
            if (areas.isEmpty()) { s.sendMessage(ChatColor.GRAY + "No drained areas."); return true; }
            for (int i = 0; i < areas.size(); i++) { Area x = areas.get(i);
                s.sendMessage(ChatColor.AQUA + "#" + (i + 1) + ChatColor.GRAY + " " + x.world + " " + x.x + " " + x.y + " " + x.z + " r " + x.r); }
            return true;
        }
        if (sub.equals("clear")) { areas.clear(); save(); s.sendMessage(ChatColor.YELLOW + "Forgot every drained area (water can flow back in)."); return true; }
        if (sub.equals("undo")) {
            if (areas.isEmpty()) { s.sendMessage(ChatColor.GRAY + "No drained areas."); return true; }
            areas.remove(areas.size() - 1); save();
            s.sendMessage(ChatColor.YELLOW + "Forgot the last drained area (water can flow back in)."); return true;
        }
        if (!(s instanceof Player p)) { s.sendMessage("Run it in game: /drain [radius]"); return true; }
        int r = 32;
        if (!sub.isEmpty()) {
            try { r = Integer.parseInt(sub); } catch (NumberFormatException ex) { s.sendMessage(ChatColor.RED + "/drain [radius 1-" + MAX_RADIUS + "] | list | undo | clear"); return true; }
        }
        r = Math.max(1, Math.min(MAX_RADIUS, r));
        World w = p.getWorld();
        int cx = p.getLocation().getBlockX(), cy = p.getLocation().getBlockY(), cz = p.getLocation().getBlockZ();
        Area area = new Area(w.getName(), cx, cy, cz, r);
        areas.add(area); save();   // guard first, so nothing pours in while it drains
        s.sendMessage(ChatColor.AQUA + "Draining a sphere of radius " + r + " round you...");
        final int rr = r;
        new org.bukkit.scheduler.BukkitRunnable() {
            int x = -rr, removed = 0, skipped = 0;
            @Override public void run() {
                long end = System.nanoTime() + 15_000_000L;
                int minY = w.getMinHeight(), maxY = w.getMaxHeight() - 1;
                while (x <= rr && System.nanoTime() < end) {
                    for (int z = -rr; z <= rr; z++) {
                        int bx = cx + x, bz = cz + z;
                        long d2 = (long) x * x + (long) z * z;
                        if (d2 > (long) rr * rr) continue;
                        if (!w.isChunkLoaded(bx >> 4, bz >> 4)) { skipped++; continue; }
                        int h = (int) Math.sqrt((long) rr * rr - d2);
                        for (int y = Math.max(minY, cy - h); y <= Math.min(maxY, cy + h); y++) {
                            Block b = w.getBlockAt(bx, y, bz);
                            Material m = b.getType();
                            if (WET.contains(m)) { b.setType(Material.AIR, false); removed++; continue; }
                            BlockData d = b.getBlockData();
                            if (d instanceof Waterlogged wl && wl.isWaterlogged()) { wl.setWaterlogged(false); b.setBlockData(wl, false); removed++; }
                        }
                    }
                    x++;
                }
                if (x > rr) {
                    cancel();
                    s.sendMessage(ChatColor.GREEN + "Drained " + removed + " blocks of water. The sea can't flow back in here."
                            + (skipped > 0 ? ChatColor.GRAY + " (" + skipped + " columns were in unloaded chunks: stand closer and run it again)" : ""));
                    plugin.getLogger().info("[Drain] " + s.getName() + " drained " + removed + " blocks, r " + rr + " at " + w.getName() + " " + cx + " " + cy + " " + cz);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String l, String[] a) {
        if (a.length == 1) return List.of("16", "32", "64", "list", "undo", "clear");
        return List.of();
    }
}
