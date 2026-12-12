package net.faultlinesmp.world;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/**
 * /fworld restorebase: puts the faction bases (the owner's builds the generator placed, and each faction's shrine) back the way
 * the world generated them, after griefing. Only the builds' own cells are touched (each schematic column from its lowest to
 * its highest block for the castles and bases, only their own blocks for the statues; the carved doorway; the shrine's box): the land round them, players' bases next door and the rest of the
 * world never change. Inside a build every block that differs from the generated one is put back (blocks players added there
 * are removed, holes are filled); chests / furnaces / signs that are there stay as they are (their items are kept), and a chest
 * or spawner that was broken comes back with fresh loot. Runs a few chunks a tick; players stuck in a wall are lifted out.
 */
final class BaseRestore {
    static final List<String> FACTIONS = List.of("mountain", "jungle", "ice", "fibers", "sky");

    private final FaultlineWorld plugin;
    private BukkitTask task;

    BaseRestore(FaultlineWorld plugin) { this.plugin = plugin; }

    /** One build to restore. */
    private record Target(String name, int x0, int z0, int x1, int z1, Keep keep) {}

    private interface Keep { boolean test(int x, int y, int z); }

    private static String shortName(Layout.Site s) { return s.file().substring(s.file().indexOf('/') + 1); }

    /** Every build / shrine matching a faction name, a site name, "all", or "<faction>core". */
    private List<Target> targets(World w, String what) {
        Terrain t = plugin.gen.terrain(w);
        List<Target> out = new ArrayList<>();
        for (Layout.Site s : Sites.placed(t)) {
            if (!(what.equals("all") || what.equals(s.faction()) || what.equals(shortName(s)))) continue;
            Schematic sc = Sites.LOADED.get(s.file());
            if (sc == null) continue;
            int ox = s.x() - sc.sx / 2, oz = s.z() - sc.sz / 2, oy = Sites.oy(t, s, sc);
            Set<Long> door = Sites.ENTRANCES.getOrDefault(s.file(), Set.of());
            out.add(new Target(s.faction() + "/" + shortName(s), ox, oz, ox + sc.sx - 1, oz + sc.sz - 1, (x, y, z) -> {
                int lx = x - ox, lz = z - oz, ly = y - oy;
                if (lx < 0 || lz < 0 || lx >= sc.sx || lz >= sc.sz) return false;
                int c = lx * sc.sz + lz;
                if (sc.colMin[c] >= 0 && ly >= sc.colMin[c] && ly <= sc.colMax[c]) {
                    if (s.ruin() || s.shape() == Layout.Shape.SEABED) return true;   // castles / bases: the rooms' air too
                    for (int i = sc.colStart[c]; i < sc.colStart[c + 1]; i++) if (sc.ys[i] == ly) return true;   // statues: only their own blocks
                }
                return !door.isEmpty() && door.contains(Sites.pack(lx, ly, lz));
            }));
        }
        for (Shrines.Placed c : Shrines.placed(t)) {
            if (!(what.equals("all") || what.equals(c.faction()) || what.equals(c.faction() + "core"))) continue;
            int b = c.y(), H = Shrines.HALF + 2;
            out.add(new Target(c.faction() + "/shrine", c.x() - H, c.z() - H, c.x() + H, c.z() + H,
                    (x, y, z) -> Math.abs(x - c.x()) <= H && Math.abs(z - c.z()) <= H && y >= b - 4 && y <= b + Shrines.TALL));
        }
        return out;
    }

    List<String> names() {
        List<String> n = new ArrayList<>(FACTIONS);
        n.add("all");
        for (Layout.Site s : Layout.SITES) n.add(shortName(s));
        for (String f : FACTIONS) n.add(f + "core");
        n.add("stop");
        return n;
    }

    boolean command(CommandSender s, String[] args) {
        World w = mainWorld();
        if (w == null || !(w.getGenerator() instanceof WorldGen)) { s.sendMessage("§cThe main world isn't a Faultline world."); return true; }
        if (!Sites.ready) { s.sendMessage("§cThe faction builds aren't loaded yet; try again in a moment."); return true; }
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (what.equals("stop")) {
            if (task == null) s.sendMessage("§7Nothing is being restored.");
            else { task.cancel(); task = null; s.sendMessage("§3[World] §eRestore stopped (what was done stays done)."); }
            return true;
        }
        List<Target> ts = what.isEmpty() ? List.of() : targets(w, what);
        if (ts.isEmpty()) {
            s.sendMessage("§3[World] §7/fworld restorebase <" + String.join("|", FACTIONS) + "|all|<build>|<faction>core> [confirm]");
            s.sendMessage("§8Builds: " + String.join(", ", Layout.SITES.stream().map(BaseRestore::shortName).toList()));
            return true;
        }
        Set<Long> chunks = new LinkedHashSet<>();
        for (Target t : ts) for (int cx = t.x0 >> 4; cx <= t.x1 >> 4; cx++) for (int cz = t.z0 >> 4; cz <= t.z1 >> 4; cz++) chunks.add(((long) cx << 32) | (cz & 0xFFFFFFFFL));
        if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
            s.sendMessage("§3[World] §eThis puts back: §f" + String.join(", ", ts.stream().map(Target::name).toList()));
            s.sendMessage("§7" + chunks.size() + " chunks. Inside those builds every block goes back to how it generated: blocks players placed IN them are removed, holes are filled. Chests and other containers there keep their items. Nothing outside the builds changes.");
            s.sendMessage("§e/fworld restorebase " + what + " confirm §7to do it.");
            return true;
        }
        if (task != null) { s.sendMessage("§cA restore is already running (/fworld restorebase stop)."); return true; }
        Deque<long[]> queue = new ArrayDeque<>();
        for (long k : chunks) queue.add(new long[]{k >> 32, (int) k});
        long[] changed = {0};
        int total = queue.size();
        Terrain terrain = plugin.gen.terrain(w);
        Redraw.Keep keep = (x, y, z) -> { for (Target t : ts) if (t.keep.test(x, y, z)) return true; return false; };
        s.sendMessage("§3[World] §eRestoring " + ts.size() + " build(s), " + total + " chunks...");
        plugin.getLogger().info("[Restore] " + s.getName() + " restores " + what + " (" + total + " chunks)");
        long[] lastNote = {System.currentTimeMillis()};
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            long t0 = System.nanoTime();
            while (!queue.isEmpty() && System.nanoTime() - t0 < 25_000_000L) {
                long[] c = queue.poll();
                try {
                    changed[0] += Redraw.chunk(w, (int) c[0], (int) c[1], keep, b -> {
                        if (plugin.life != null) try { plugin.life.fillOne(terrain, b.getState(false)); } catch (Throwable ignored) { }
                    });
                } catch (Throwable err) { plugin.getLogger().warning("[Restore] chunk " + c[0] + "," + c[1] + ": " + err); }
            }
            if (!queue.isEmpty()) {
                if (System.currentTimeMillis() - lastNote[0] > 10000) {
                    lastNote[0] = System.currentTimeMillis();
                    s.sendMessage("§3[World] §7Restoring... " + (total - queue.size()) + "/" + total + " chunks");
                }
                return;
            }
            task.cancel();
            task = null;
            int lifted = 0;
            for (Player p : w.getPlayers()) {
                Location l = p.getLocation();
                boolean inside = false;
                for (Target t : ts) if (l.getBlockX() >= t.x0 && l.getBlockX() <= t.x1 && l.getBlockZ() >= t.z0 && l.getBlockZ() <= t.z1) inside = true;
                if (!inside) continue;
                Block feet = l.getBlock(), head = feet.getRelative(0, 1, 0);
                if (feet.isPassable() && head.isPassable()) continue;
                for (int y = l.getBlockY() + 1; y < w.getMaxHeight() - 2; y++) {
                    Block a = w.getBlockAt(l.getBlockX(), y, l.getBlockZ());
                    if (a.isPassable() && a.getRelative(0, 1, 0).isPassable() && !a.getRelative(0, -1, 0).isPassable()) {
                        p.teleport(new Location(w, l.getBlockX() + 0.5, y, l.getBlockZ() + 0.5, l.getYaw(), l.getPitch()));
                        lifted++;
                        break;
                    }
                }
            }
            plugin.getLogger().info("[Restore] " + what + " done: " + changed[0] + " blocks put back");
            s.sendMessage("§3[World] §aDone: " + changed[0] + " blocks put back" + (lifted > 0 ? " (" + lifted + " player(s) lifted out of the walls)" : "") + ".");
        }, 1, 1);
        return true;
    }

    private World mainWorld() {
        for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL && w.getGenerator() instanceof WorldGen) return w;
        return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
    }

    void stop() { if (task != null) { task.cancel(); task = null; } }
}
