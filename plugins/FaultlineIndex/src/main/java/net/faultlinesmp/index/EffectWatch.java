package net.faultlinesmp.index;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * 2.0: effect checks. Staff `/effects <player>` = every effect they have (level, time or "forever", where it came from).
 * Logged to the Watch (file + Discord staff logs) when a NON-ADMIN gets an effect by command (/effect, /potion...), or
 * holds a suspicious one: forever / over `effect-watch.long-minutes`, or level `effect-watch.high-level`+. Effects our
 * own plugins keep on players (beacons, conduits, abilities, the Abyss's dark) are ambient and never count.
 */
final class EffectWatch implements Listener, CommandExecutor, TabCompleter {

    static final String PERM = "faultlineindex.watch";

    private static final Set<String> BUFFS = Set.of("strength", "resistance", "regeneration", "speed", "haste", "absorption",
            "health_boost", "fire_resistance", "invisibility", "jump_boost", "saturation", "instant_health", "water_breathing",
            "night_vision", "dolphins_grace", "conduit_power", "luck", "hero_of_the_village", "slow_falling");

    private final FaultlineIndex index;
    /** Where each player's effect last came from: uuid -> effect key -> "cause (by X)". */
    private final Map<UUID, Map<String, String>> source = new HashMap<>();
    /** Logged already this session (uuid|effect|level|forever). */
    private final Set<String> logged = new HashSet<>();
    /** The last effect-giving command and who ran it (attributed to effects that land in the next few ticks). */
    private String lastCmdBy;
    private long lastCmdAt;

    EffectWatch(FaultlineIndex index) {
        this.index = index;
        Bukkit.getScheduler().runTaskTimer(index, this::scan, 200L, 600L);
    }

    private boolean on() { return index.getConfig().getBoolean("effect-watch.enabled", true); }

    static boolean admin(Player p) { return p.isOp() || p.hasPermission(PERM); }

    private static String key(PotionEffectType t) { return t.getKey().getKey(); }

    private static String name(PotionEffectType t) {
        String k = key(t).replace('_', ' ');
        StringBuilder b = new StringBuilder();
        for (String w : k.split(" ")) if (!w.isEmpty()) b.append(b.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return b.toString();
    }

    private static String roman(int amp) {
        int n = amp + 1;
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
    }

    private static String time(PotionEffect e) {
        if (e.isInfinite() || e.getDuration() < 0) return "forever";
        int s = e.getDuration() / 20;
        return s >= 3600 ? (s / 3600) + "h " + (s % 3600 / 60) + "m" : (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** Forever / very long / very strong, and not one of the ambient effects plugins and beacons keep on players. */
    private boolean suspicious(PotionEffect e) {
        if (e.isAmbient()) return false;
        int longTicks = (int) (index.getConfig().getDouble("effect-watch.long-minutes", 30) * 1200);
        int high = index.getConfig().getInt("effect-watch.high-level", 5);
        return e.isInfinite() || e.getDuration() < 0 || e.getDuration() > longTicks || e.getAmplifier() + 1 >= high;
    }

    /** No potion, beacon, conduit, arrow, food or cloud can give an endless effect: an endless one that last came from one is
     *  a potion merged into an effect a plugin keeps on them (an outlaw's ability: vanilla keeps the endless timer and drops
     *  the ambient flag). Only its level can still make it suspicious. */
    private boolean mergedForever(PotionEffect e, String from) {
        if (!(e.isInfinite() || e.getDuration() < 0) || from == null) return false;
        if (from.startsWith("command") || from.startsWith("plugin") || from.startsWith("unknown")) return false;
        return e.getAmplifier() + 1 < index.getConfig().getInt("effect-watch.high-level", 5);
    }

    // ---------------------------------------------------------------- who ran /effect

    private static final Set<String> CMDS = Set.of("effect", "potion", "eff", "potions", "giveeffect");

    private void noteCommand(String by, String line) {
        String l = line.startsWith("/") ? line.substring(1) : line;
        String label = l.split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = label.indexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);
        if (!CMDS.contains(label)) return;
        lastCmdBy = by + ": /" + l;
        lastCmdAt = System.currentTimeMillis();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCmd(PlayerCommandPreprocessEvent e) { noteCommand(e.getPlayer().getName(), e.getMessage()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsoleCmd(ServerCommandEvent e) { noteCommand(e.getSender().getName(), e.getCommand()); }

    // ---------------------------------------------------------------- effects landing

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent e) {
        if (!(((EntityEvent) e).getEntity() instanceof Player p)) return;
        PotionEffect n = e.getNewEffect();
        if (n == null) { // removed / cleared
            Map<String, String> m = source.get(p.getUniqueId());
            if (m != null && e.getModifiedType() != null) m.remove(key(e.getModifiedType()));
            return;
        }
        boolean byCmd = e.getCause() == EntityPotionEffectEvent.Cause.COMMAND;
        String from = e.getCause().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        if (byCmd || System.currentTimeMillis() - lastCmdAt < 1500 && lastCmdBy != null) {
            if (lastCmdBy != null && System.currentTimeMillis() - lastCmdAt < 1500) from += " (" + lastCmdBy + ")";
        }
        source.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>()).put(key(n.getType()), from);
        if (!on() || admin(p) || index.watch == null) return;
        boolean sus = suspicious(n) && !mergedForever(n, from);
        if (!byCmd && !sus) return;
        report(p, n, from, byCmd);
    }

    private void report(Player p, PotionEffect n, String from, boolean byCmd) {
        String k = p.getUniqueId() + "|" + key(n.getType()) + "|" + n.getAmplifier() + "|" + (n.isInfinite() || n.getDuration() > 72000);
        if (!byCmd && !logged.add(k)) return;
        if (byCmd) logged.add(k);
        boolean buff = BUFFS.contains(key(n.getType()));
        boolean big = n.isInfinite() || n.getDuration() < 0 || n.getAmplifier() + 1 >= index.getConfig().getInt("effect-watch.high-level", 5);
        Watch.Sev sev = buff && big ? Watch.Sev.ALERT : Watch.Sev.LOG;
        index.watch.record(p, "effect", sev, Watch.b(p.getName()) + " (not an admin) has " + name(n.getType()) + " " + roman(n.getAmplifier())
                + " for " + time(n) + (n.hasParticles() ? "" : ", hidden particles") + " from " + from
                + " (" + p.getGameMode().name().toLowerCase(Locale.ROOT) + ", " + Math.round(p.getHealth()) + " hp, at " + Discord.where(p.getLocation()) + ")");
    }

    /** Effects players already had (before a restart, or given in a way that fired no event). */
    private void scan() {
        if (!on() || index.watch == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (admin(p)) continue;
            for (PotionEffect e : p.getActivePotionEffects()) {
                if (!suspicious(e)) continue;
                Map<String, String> m = source.get(p.getUniqueId());
                String from = m == null ? null : m.get(key(e.getType()));
                if (from != null && mergedForever(e, from)) continue;
                report(p, e, from == null ? "unknown (they had it already)" : from, false);
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        source.remove(id);
        logged.removeIf(s -> s.startsWith(id.toString()));
    }

    // ---------------------------------------------------------------- /effects

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission(PERM)) { s.sendMessage(ChatColor.RED + "Staff only."); return true; }
        if (a.length < 1) { s.sendMessage(ChatColor.GRAY + "Usage: /" + label + " <player>"); return true; }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null) { s.sendMessage(ChatColor.RED + a[0] + " isn't online."); return true; }
        Collection<PotionEffect> all = t.getActivePotionEffects();
        s.sendMessage(ChatColor.GOLD + "Effects on " + t.getName() + ChatColor.GRAY + " (" + all.size() + ")" + (admin(t) ? ChatColor.DARK_GRAY + " [admin]" : ""));
        if (all.isEmpty()) { s.sendMessage(ChatColor.GRAY + "  none"); return true; }
        Map<String, String> m = source.getOrDefault(t.getUniqueId(), Map.of());
        List<PotionEffect> sorted = new ArrayList<>(all);
        sorted.sort(Comparator.comparing(e -> key(e.getType())));
        for (PotionEffect e : sorted) {
            boolean sus = suspicious(e);
            String from = m.get(key(e.getType()));
            s.sendMessage((sus ? ChatColor.RED + "  ⚠ " : ChatColor.GRAY + "  - ") + ChatColor.WHITE + name(e.getType()) + " " + roman(e.getAmplifier())
                    + ChatColor.GRAY + "  " + time(e)
                    + (e.isAmbient() ? ChatColor.DARK_GRAY + " (plugin/beacon)" : "")
                    + (e.hasParticles() ? "" : ChatColor.DARK_GRAY + " (hidden)")
                    + (from == null ? "" : ChatColor.DARK_GRAY + "  from " + from));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length != 1 || !s.hasPermission(PERM)) return List.of();
        List<String> out = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase(Locale.ROOT).startsWith(a[0].toLowerCase(Locale.ROOT))) out.add(p.getName());
        return out;
    }
}
