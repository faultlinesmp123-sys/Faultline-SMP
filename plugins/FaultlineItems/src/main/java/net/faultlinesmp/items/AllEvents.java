package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/**
 * /allevents off|on|status: one switch for every weather and event on the server.
 * The flag lives on the main world (PDC faultlineitems:events_off), so it survives restarts and every Faultline plugin reads it
 * (FaultlineEvents, FaultlineDeep and FaultlineWorld each have a tiny Quiet.off() reading the same key).
 * While OFF: vanilla rain / thunder are cleared in every world, pillager patrols, wandering traders and raids don't start;
 * nothing of ours starts and anything running is stopped within a second (admin starts included).
 */
final class AllEvents implements TabExecutor, Listener {
    static final NamespacedKey KEY = NamespacedKey.fromString("faultlineitems:events_off");
    static final String PERM = "items.allevents";
    private final FaultlineItems plugin;

    AllEvents(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    private static boolean cached;
    private static long readAt = Long.MIN_VALUE;

    /** Read at most once a second (asked on every spawn and on several per-tick checks); set() updates it at once. */
    static boolean off() {
        long now = System.nanoTime();
        if (now - readAt < 1_000_000_000L) return cached;
        readAt = now;
        try {
            List<World> ws = Bukkit.getWorlds();
            if (ws.isEmpty()) return cached = false;
            Byte v = ws.get(0).getPersistentDataContainer().get(KEY, PersistentDataType.BYTE);
            return cached = v != null && v != 0;
        } catch (RuntimeException e) { return cached = false; }
    }

    private static void set(boolean off) {
        if (Bukkit.getWorlds().isEmpty()) return;
        var pdc = Bukkit.getWorlds().get(0).getPersistentDataContainer();
        if (off) pdc.set(KEY, PersistentDataType.BYTE, (byte) 1); else pdc.remove(KEY);
        cached = off; readAt = System.nanoTime();
    }

    /** Every second while off: keep the sky clear and stop anything of ours that's running. */
    private void tick() {
        if (!off()) return;
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() != World.Environment.NORMAL) continue;
            try {
                if (w.hasStorm() || w.isThundering()) { w.setStorm(false); w.setThundering(false); }
                if (w.getClearWeatherDuration() < 6000) w.setClearWeatherDuration(20 * 60 * 60 * 24);
            } catch (RuntimeException ignored) { }
        }
        quietly(() -> { if (plugin.weather != null) for (Weather.Event e : new ArrayList<>(plugin.weather.active.values())) plugin.weather.end(e, false); });
        quietly(() -> { if (plugin.farlandsNight != null && plugin.farlandsNight.bloodRain()) plugin.farlandsNight.stopBlood(false); });
        quietly(() -> { if (plugin.farlandsDread != null && plugin.farlandsDread.longNight()) plugin.farlandsDread.stopLongNight(); });
        quietly(() -> { if (plugin.farlands != null && plugin.farlands.echoStorm()) plugin.farlands.stopEchoStorm(); });
        quietly(() -> { if (plugin.caravan != null && plugin.caravan.camp() != null) plugin.caravan.leave(true); });
        quietly(() -> { if (plugin.outerRim != null) plugin.outerRim.quiet(); });
        quietly(() -> { if (plugin.haunted != null && plugin.haunted.haunt != null) plugin.haunted.stop(false); });
        quietly(() -> { if (plugin.krampus != null && plugin.krampus.fight != null) plugin.krampus.leave(plugin.krampus.fight, false); });
    }

    private void quietly(Runnable r) {
        try { r.run(); } catch (RuntimeException e) { plugin.getLogger().warning("[AllEvents] " + e); }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!off()) return;
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r == CreatureSpawnEvent.SpawnReason.PATROL) { e.setCancelled(true); return; }
        EntityType t = e.getEntityType();
        if ((t == EntityType.WANDERING_TRADER || t == EntityType.TRADER_LLAMA) && r == CreatureSpawnEvent.SpawnReason.NATURAL) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onRaid(RaidTriggerEvent e) {
        if (off()) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "status" : a[0].toLowerCase();
        if (!sub.equals("status") && !s.hasPermission(PERM)) { s.sendMessage(ChatColor.RED + "You can't do that."); return true; }
        switch (sub) {
            case "off", "disable" -> {
                set(true);
                tick();
                s.sendMessage(ChatColor.GREEN + "All weather and events are OFF. " + ChatColor.GRAY
                        + "No rain or thunder, no patrols / wandering traders / raids, and no Faultline events (sky events, weather, Farlands, Dark Ocean, holidays, the Caravan). Running ones were stopped.");
                plugin.getLogger().info("[AllEvents] off (by " + s.getName() + ")");
            }
            case "on", "enable" -> {
                set(false);
                for (World w : Bukkit.getWorlds()) if (w.getEnvironment() == World.Environment.NORMAL) try { w.setClearWeatherDuration(0); } catch (RuntimeException ignored) { }
                s.sendMessage(ChatColor.GREEN + "Weather and events are back ON.");
                plugin.getLogger().info("[AllEvents] on (by " + s.getName() + ")");
            }
            case "status" -> s.sendMessage(off() ? ChatColor.RED + "All weather and events are OFF." + ChatColor.GRAY + " (/allevents on)"
                    : ChatColor.GREEN + "Weather and events are ON." + ChatColor.GRAY + " (/allevents off)");
            default -> s.sendMessage(ChatColor.YELLOW + "/allevents [off|on|status]");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) for (String k : List.of("off", "on", "status")) if (k.startsWith(a[0].toLowerCase())) out.add(k);
        return out;
    }
}
