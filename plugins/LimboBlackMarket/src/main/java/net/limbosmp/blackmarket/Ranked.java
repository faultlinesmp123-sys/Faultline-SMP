package net.limbosmp.blackmarket;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * RANKED TIERS (2.0; config `ranked:`, data `ranked.yml`). Tiers 1-8 are earned in PvP.
 * To climb from tier N to N+1 you must, while at tier N:
 *   1. kill `kills-needed` (3) different tier-N players,
 *   2. kill THE BEST of tier N = the other tier-N player with the most tier kills (kills of same-tier players made at
 *      their current tier; ties all count, so with nobody on the board any tier-N player counts),
 *   3. kill a tier N+1 player.
 * All three (any order) = promoted. To drop: die to someone of YOUR tier `losses-to-drop` (5) times in a row; the run is
 * kept (across logouts, restarts) until you change tier, and a kill of a same-or-higher tier player breaks it
 * (`loss-reset-on-kill`). Tier 1 can't drop, tier 8 can't climb. The same victim only counts once every
 * `same-victim-minutes` (30) for the same killer, either way. Staff `/tier set` still works (and resets the progress).
 */
final class Ranked implements Listener, CommandExecutor, TabCompleter {

    static final class Prog {
        final Set<UUID> victims = new LinkedHashSet<>(); // different tier-N players killed at this tier
        boolean best, up;
        int tierKills, losses;
    }

    private final LimboBlackMarket plugin;
    private final File file;
    private final Map<UUID, Prog> prog = new HashMap<>();
    private final Map<String, Long> credited = new HashMap<>();

    Ranked(LimboBlackMarket plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ranked.yml");
        load();
    }

    boolean on() { return plugin.getConfig().getBoolean("ranked.enabled", true); }
    private int need() { return Math.max(1, plugin.getConfig().getInt("ranked.kills-needed", 3)); }
    private int lossesToDrop() { return Math.max(1, plugin.getConfig().getInt("ranked.losses-to-drop", 5)); }
    private int min() { return 1; }
    private int max() { return Math.max(1, plugin.getConfig().getInt("ranked.max-tier", 8)); }

    int tier(UUID id) {
        try { return Math.max(min(), Math.min(max(), Integer.parseInt(plugin.getTierManager().getTier(id).trim()))); }
        catch (RuntimeException e) { return min(); }
    }

    Prog of(UUID id) { return prog.computeIfAbsent(id, k -> new Prog()); }

    /** The current best of tier `t`, excluding `not`: everyone at that tier with the top tier-kill count (ties). */
    Set<UUID> best(int t, UUID not) {
        Set<UUID> out = new HashSet<>();
        int top = -1;
        for (UUID id : members(t)) {
            if (id.equals(not)) continue;
            int k = prog.containsKey(id) ? prog.get(id).tierKills : 0;
            if (k > top) { top = k; out.clear(); }
            if (k == top) out.add(id);
        }
        return out;
    }

    /** Everyone known to be at tier t: the tier list + online players (unlisted = the default tier). */
    private Set<UUID> members(int t) {
        Set<UUID> s = new HashSet<>();
        for (UUID id : plugin.getTierManager().getAllAssignedTiers().keySet()) if (tier(id) == t) s.add(id);
        for (Player p : Bukkit.getOnlinePlayers()) if (tier(p.getUniqueId()) == t) s.add(p.getUniqueId());
        return s;
    }

    private boolean recent(UUID k, UUID v) {
        long mins = plugin.getConfig().getLong("ranked.same-victim-minutes", 30);
        if (mins <= 0) return false;
        Long t = credited.get(k + ">" + v);
        return t != null && System.currentTimeMillis() - t < mins * 60_000L;
    }

    // ---------------------------------------------------------------- the kill

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (!on() || e.isCancelled()) return;
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        if (killer.getGameMode() == org.bukkit.GameMode.CREATIVE || killer.getGameMode() == org.bukkit.GameMode.SPECTATOR) return;
        UUID k = killer.getUniqueId(), v = victim.getUniqueId();
        if (recent(k, v)) { killer.sendMessage(ChatColor.GRAY + "Ranked: " + victim.getName() + " was already counted for you in the last "
                + plugin.getConfig().getLong("ranked.same-victim-minutes", 30) + " minutes."); return; }
        credited.put(k + ">" + v, System.currentTimeMillis());
        if (credited.size() > 5000) credited.values().removeIf(t -> System.currentTimeMillis() - t > 86_400_000L);
        kill(killer, victim);
    }

    /** The ranked part of a kill (package-private for tests). */
    void kill(Player killer, Player victim) {
        UUID k = killer.getUniqueId(), v = victim.getUniqueId();
        int kt = tier(k), vt = tier(v);
        Prog kp = of(k), vp = of(v);

        // --- the victim's side: a death to someone of their own tier
        if (vt == kt) {
            vp.losses++;
            if (vt > min() && vp.losses >= lossesToDrop()) demote(victim, vt);
            else if (vt > min()) victim.sendMessage(ChatColor.RED + "Ranked: " + vp.losses + "/" + lossesToDrop()
                    + " deaths in a row to Tier " + vt + " players. " + ChatColor.GRAY + "At " + lossesToDrop() + " you drop a tier.");
        }

        // --- the killer's side
        if (vt >= kt && plugin.getConfig().getBoolean("ranked.loss-reset-on-kill", true) && kp.losses > 0) kp.losses = 0;
        if (kt >= max()) { if (vt == kt) kp.tierKills++; save(); return; }
        List<String> got = new ArrayList<>();
        if (vt == kt) {
            boolean wasBest = best(kt, k).contains(v);
            kp.tierKills++;
            if (kp.victims.add(v) && kp.victims.size() <= need()) got.add("Tier " + kt + " kills " + Math.min(kp.victims.size(), need()) + "/" + need());
            if (!kp.best && wasBest) { kp.best = true; got.add("killed the best of Tier " + kt); }
        } else if (vt == kt + 1 && !kp.up) {
            kp.up = true; got.add("killed a Tier " + (kt + 1));
        }
        if (kp.victims.size() >= need() && kp.best && kp.up) { promote(killer, kt); save(); return; }
        if (!got.isEmpty()) {
            killer.sendMessage(ChatColor.GOLD + "Ranked: " + ChatColor.YELLOW + String.join(", ", got) + ChatColor.GRAY + "  (" + line(k) + ChatColor.GRAY + ")");
            killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        }
        save();
    }

    private void promote(Player p, int from) {
        int to = from + 1;
        plugin.getTierManager().setTier(p.getUniqueId(), String.valueOf(to));
        prog.put(p.getUniqueId(), new Prog());
        String d = plugin.getMarketConfig().getDisplayName(String.valueOf(to));
        Bukkit.broadcastMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "RANK UP! " + ChatColor.RESET + p.getName() + ChatColor.GRAY + " climbed to " + d + ChatColor.GRAY + "!");
        p.showTitle(net.kyori.adventure.title.Title.title(
                net.kyori.adventure.text.Component.text("RANK UP", net.kyori.adventure.text.format.NamedTextColor.GOLD),
                net.kyori.adventure.text.Component.text(ChatColor.stripColor(d), net.kyori.adventure.text.format.NamedTextColor.YELLOW)));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        plugin.getLogger().info("[Ranked] " + p.getName() + " " + from + " -> " + to);
    }

    private void demote(Player p, int from) {
        int to = from - 1;
        plugin.getTierManager().setTier(p.getUniqueId(), String.valueOf(to));
        prog.put(p.getUniqueId(), new Prog());
        String d = plugin.getMarketConfig().getDisplayName(String.valueOf(to));
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "Ranked: " + ChatColor.RESET + p.getName() + ChatColor.GRAY + " died to their own tier "
                + lossesToDrop() + " times in a row and dropped to " + d + ChatColor.GRAY + ".");
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.8f);
        plugin.getLogger().info("[Ranked] " + p.getName() + " " + from + " -> " + to);
    }

    /** Staff changed someone's tier by hand: their progress starts over. */
    void reset(UUID id) { prog.remove(id); save(); }

    String line(UUID id) {
        int t = tier(id);
        Prog p = of(id);
        if (t >= max()) return ChatColor.GOLD + "Top tier" + ChatColor.GRAY + " · " + p.tierKills + " tier kills";
        return check(p.victims.size() >= need()) + " " + Math.min(p.victims.size(), need()) + "/" + need() + " T" + t
                + "  " + check(p.best) + " best of T" + t + "  " + check(p.up) + " a T" + (t + 1);
    }

    private static String check(boolean b) { return b ? ChatColor.GREEN + "✔" + ChatColor.GRAY : ChatColor.RED + "✘" + ChatColor.GRAY; }

    // ---------------------------------------------------------------- /rank

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length >= 1 && a[0].equalsIgnoreCase("best")) {
            int t = a.length >= 2 ? parse(a[1]) : (s instanceof Player p ? tier(p.getUniqueId()) : 1);
            Set<UUID> b = best(t, null);
            List<String> names = new ArrayList<>();
            int k = 0;
            for (UUID id : b) { names.add(name(id)); k = prog.containsKey(id) ? prog.get(id).tierKills : 0; }
            if (names.size() > 8) names = names.subList(0, 8);
            s.sendMessage(ChatColor.GOLD + "Best of Tier " + t + ": " + ChatColor.RESET
                    + (b.isEmpty() ? ChatColor.GRAY + "nobody" : String.join(", ", names) + ChatColor.GRAY + " (" + k + " tier kills" + (b.size() > 1 ? ", tied" : "") + ")"));
            return true;
        }
        if (a.length >= 1 && a[0].equalsIgnoreCase("help")) { help(s); return true; }
        UUID id;
        String who;
        if (a.length >= 1) {
            OfflinePlayer o = Bukkit.getPlayerExact(a[0]);
            if (o == null) o = Bukkit.getOfflinePlayerIfCached(a[0]);
            if (o == null) { s.sendMessage(ChatColor.RED + "No player named " + a[0] + "."); return true; }
            id = o.getUniqueId(); who = o.getName() != null ? o.getName() : a[0];
        } else if (s instanceof Player p) { id = p.getUniqueId(); who = p.getName(); }
        else { help(s); return true; }
        int t = tier(id);
        Prog p = of(id);
        s.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Ranked · " + ChatColor.RESET + who + " " + plugin.getMarketConfig().getDisplayName(String.valueOf(t)));
        s.sendMessage(ChatColor.GRAY + "To climb: " + line(id));
        if (t < max()) {
            Set<UUID> b = best(t, id);
            List<String> n = new ArrayList<>();
            for (UUID x : b) { n.add(name(x)); if (n.size() >= 5) break; }
            s.sendMessage(ChatColor.GRAY + "Best of Tier " + t + " right now: " + ChatColor.WHITE + (b.isEmpty() ? "nobody else at this tier" : String.join(", ", n) + (b.size() > 5 ? "..." : "")));
        }
        if (t > min()) s.sendMessage(ChatColor.GRAY + "Deaths in a row to Tier " + t + ": " + (p.losses >= lossesToDrop() - 1 ? ChatColor.RED : ChatColor.WHITE) + p.losses + "/" + lossesToDrop());
        s.sendMessage(ChatColor.GRAY + "Tier kills: " + ChatColor.WHITE + p.tierKills + ChatColor.DARK_GRAY + "   /rank help");
        return true;
    }

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "Ranked tiers (1-8):");
        s.sendMessage(ChatColor.GRAY + "Climb from Tier N: kill " + need() + " different Tier N players, kill the BEST of Tier N (most tier kills), and kill a Tier N+1.");
        s.sendMessage(ChatColor.GRAY + "Drop: die to your own tier " + lossesToDrop() + " times in a row (kept until you change tier; a kill on your tier or higher breaks the run).");
        s.sendMessage(ChatColor.GRAY + "The same player counts once every " + plugin.getConfig().getLong("ranked.same-victim-minutes", 30) + " minutes.");
        s.sendMessage(ChatColor.GRAY + "/rank [player] · /rank best [tier] · /tierleaderboard");
    }

    private int parse(String s) { try { return Math.max(min(), Math.min(max(), Integer.parseInt(s))); } catch (NumberFormatException e) { return 1; } }

    private static String name(UUID id) { String n = Bukkit.getOfflinePlayer(id).getName(); return n != null ? n : id.toString().substring(0, 8); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String x : List.of("best", "help")) if (x.startsWith(a[0].toLowerCase())) out.add(x);
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase().startsWith(a[0].toLowerCase())) out.add(p.getName());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("best")) for (int i = 1; i <= max(); i++) out.add(String.valueOf(i));
        return out;
    }

    // ---------------------------------------------------------------- data

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        for (String key : y.getKeys(false)) {
            ConfigurationSection c = y.getConfigurationSection(key);
            if (c == null) continue;
            try {
                Prog p = new Prog();
                for (String v : c.getStringList("victims")) p.victims.add(UUID.fromString(v));
                p.best = c.getBoolean("best"); p.up = c.getBoolean("up");
                p.tierKills = c.getInt("tier-kills"); p.losses = c.getInt("losses");
                prog.put(UUID.fromString(key), p);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Prog> en : prog.entrySet()) {
            Prog p = en.getValue();
            if (p.victims.isEmpty() && !p.best && !p.up && p.tierKills == 0 && p.losses == 0) continue;
            String k = en.getKey().toString();
            List<String> v = new ArrayList<>();
            for (UUID u : p.victims) v.add(u.toString());
            y.set(k + ".victims", v); y.set(k + ".best", p.best); y.set(k + ".up", p.up);
            y.set(k + ".tier-kills", p.tierKills); y.set(k + ".losses", p.losses);
        }
        try { SafeYaml.save(plugin, y, file); } catch (IOException ex) { plugin.getLogger().warning("[Ranked] couldn't save ranked.yml: " + ex.getMessage()); }
    }
}
