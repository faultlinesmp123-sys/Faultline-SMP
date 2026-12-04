package net.limbosmp.blackmarket;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.Statistic;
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
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.*;

/**
 * RANKED TIERS (2.0; config `ranked:`, data `ranked.yml`). Tiers 1-8 are earned in PvP.
 *
 * CLIMBING from Tier N to N+1 = three goals, any order:
 *   1. CLIMB POINTS >= `kills-needed` (3). A kill on a DIFFERENT Tier N player = 1 point (each player once per tier);
 *      Tier N+1 = 1, N+2 and up = 1.5. Lower tiers give points ONLY while your tier is THIN (fewer than `thin-below` 3
 *      other ACTIVE players in it) and SLOWLY: `slow.per-gap` (1 below 0.12, 2 below 0.05, further 0.02), x`repeat-factor` 0.6 for
 *      every slow kill of that same player in the last `repeat-days` 7, x`daily-factor` 0.85 for each slow kill in the last 24 h, and at most
 *      `slow.daily-cap` 0.35 points a day.
 *   2. THE BEST OF TIER N: the other active Tier N player with the most tier kills (ties all count). Nobody else active at
 *      Tier N = you already are, it's done.
 *   3. A Tier N+1 kill (or higher). Nobody active at N+1 = it turns into `alone-extra-points` 2 more climb points.
 * DROPPING: die to someone of YOUR tier `losses-to-drop` (5) times in a row (a kill on your tier or higher breaks the run).
 *
 * ANTI-GRIND (a kill that fails any of these counts for NOTHING, either way): the same victim only once every
 * `same-victim-hours` 12 per killer; not the same connection (`same-ip-counts`), not your own faction
 * (`same-faction-counts`), the victim wore at least `min-victim-armor` 2 armour pieces and has played
 * `min-victim-playtime-minutes` 30, and the killer wasn't in creative / spectator. Every reason is told to the killer.
 * "Active" = online, or seen in the last `active-days` 7.
 */
final class Ranked implements Listener, CommandExecutor, TabCompleter {

    static final class Prog {
        final Set<UUID> victims = new LinkedHashSet<>(); // Tier N players that already gave their point at this tier
        final Map<UUID, Deque<Long>> slowBy = new HashMap<>(); // when each lower-tier victim was slow-killed (last `repeat-days`)
        final Deque<Long> slowTimes = new ArrayDeque<>();   // when slow kills were made (last 24 h)
        final Deque<Double> slowPts = new ArrayDeque<>();   // what each gave (parallel)
        double points;
        boolean best, up;
        int tierKills, losses;
        long lastDefend;      // last counted kill on your own tier or higher (the top tiers must keep fighting)
    }

    private final LimboBlackMarket plugin;
    private final File file;
    private final Map<UUID, Prog> prog = new HashMap<>();
    private final Map<String, Long> credited = new HashMap<>(); // "killer>victim" -> last counted (ms)
    long nowOverride = 0; // tests

    Ranked(LimboBlackMarket plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "ranked.yml");
        load();
    }

    private long now() { return nowOverride > 0 ? nowOverride : System.currentTimeMillis(); }
    boolean on() { return plugin.getConfig().getBoolean("ranked.enabled", true); }
    private double need() { return Math.max(0.5, plugin.getConfig().getDouble("ranked.kills-needed", 3)); }
    /** KEEPING a tier gets harder the higher it is (`ranked.keep.*`, one number per tier 1..8). */
    private int perTier(String key, int t, List<Integer> def) {
        List<Integer> l = plugin.getConfig().getIntegerList("ranked.keep." + key);
        if (l.isEmpty()) l = def;
        return l.get(Math.max(0, Math.min(l.size() - 1, t - 1)));
    }
    /** Deaths in a row before you drop: 5 low down ... 2 at Tier 8. */
    int lossesToDrop(int t) { return Math.max(1, perTier("losses-to-drop", t, List.of(5, 5, 5, 4, 4, 3, 3, 2))); }
    /** Days you may go without a counted kill on your tier or higher before you drop (0 = never): Tier 6 14, 7 10, 8 7. */
    int inactiveDays(int t) { return Math.max(0, perTier("inactive-days", t, List.of(0, 0, 0, 0, 0, 14, 10, 7))); }
    /** From this tier up, dying to someone up to `lower-death-range` tiers BELOW you also counts toward the drop. */
    private int lowerDeathsFrom() { return plugin.getConfig().getInt("ranked.keep.lower-deaths-from", 6); }
    private int lowerDeathRange() { return plugin.getConfig().getInt("ranked.keep.lower-death-range", 2); }
    boolean countsAsLoss(int vt, int kt) {
        if (kt == vt) return true;
        return kt < vt && vt >= lowerDeathsFrom() && vt - kt <= lowerDeathRange();
    }
    private int max() { return Math.max(1, plugin.getConfig().getInt("ranked.max-tier", 8)); }
    private long cooldownMs() {
        // 1.x key `same-victim-minutes` (30 by default) is replaced by hours; an old 30 never shortens the 12 h lock
        return (long) (plugin.getConfig().getDouble("ranked.same-victim-hours", 12) * 3_600_000L);
    }

    int tier(UUID id) {
        try { return Math.max(1, Math.min(max(), Integer.parseInt(plugin.getTierManager().getTier(id).trim()))); }
        catch (RuntimeException e) { return 1; }
    }

    Prog of(UUID id) { return prog.computeIfAbsent(id, k -> new Prog()); }

    // ---------------------------------------------------------------- who's around

    /** Online, or seen in the last `active-days`. */
    boolean active(UUID id) {
        if (Bukkit.getPlayer(id) != null) return true;
        long last = lastSeen(id);
        return last > 0 && now() - last < plugin.getConfig().getLong("ranked.active-days", 7) * 86_400_000L;
    }

    /** getLastSeen() reads an offline player's save file from disk: cached for 30 minutes (quit updates it). */
    private final Map<UUID, long[]> seen = new HashMap<>();
    private long lastSeen(UUID id) {
        long[] c = seen.get(id);
        long t = System.currentTimeMillis();
        if (c == null || t - c[1] > 1_800_000L) { c = new long[]{Bukkit.getOfflinePlayer(id).getLastSeen(), t}; seen.put(id, c); }
        return c[0];
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) { seen.put(e.getPlayer().getUniqueId(), new long[]{System.currentTimeMillis(), System.currentTimeMillis()}); }

    /** Active players at tier t (the tier list + online players: an unlisted player is the default tier). */
    Set<UUID> members(int t) {
        Set<UUID> s = new HashSet<>();
        for (UUID id : plugin.getTierManager().getAllAssignedTiers().keySet()) if (tier(id) == t && active(id)) s.add(id);
        for (Player p : Bukkit.getOnlinePlayers()) if (tier(p.getUniqueId()) == t) s.add(p.getUniqueId());
        return s;
    }

    private int others(int t, UUID not) { Set<UUID> m = members(t); m.remove(not); return m.size(); }

    /** Fewer than `thin-below` other active players at this tier = lower-tier kills give slow points. */
    boolean thin(int t, UUID me) { return others(t, me) < plugin.getConfig().getInt("ranked.thin-below", 3); }

    /** The best of tier t besides `not`: the active ones with the top tier-kill count (ties). */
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

    /** Points needed: the base, + the extra when nobody's at the tier above to kill. */
    double needed(UUID id) {
        int t = tier(id);
        return need() + (t < max() && members(t + 1).isEmpty() ? plugin.getConfig().getDouble("ranked.alone-extra-points", 2) : 0);
    }
    boolean bestDone(UUID id) { return of(id).best || others(tier(id), id) == 0; }
    boolean upDone(UUID id) { int t = tier(id); return of(id).up || (t < max() && members(t + 1).isEmpty()); }

    // ---------------------------------------------------------------- the kill

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (!on() || e.isCancelled()) return;
        Player victim = e.getEntity(), killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        count(killer, victim);
    }

    /** A kill through every check; false = it didn't count (the killer is told why). */
    boolean count(Player killer, Player victim) {
        String why = refuse(killer, victim);
        if (why != null) { killer.sendMessage(ChatColor.GRAY + "Ranked: this kill doesn't count: " + why); return false; }
        credited.put(killer.getUniqueId() + ">" + victim.getUniqueId(), now());
        kill(killer, victim);
        return true;
    }

    /** Why a kill can't count, or null. */
    String refuse(Player k, Player v) {
        if (k.getGameMode() == GameMode.CREATIVE || k.getGameMode() == GameMode.SPECTATOR) return "you're in " + k.getGameMode().name().toLowerCase() + ".";
        Long t = credited.get(k.getUniqueId() + ">" + v.getUniqueId());
        if (t != null && now() - t < cooldownMs()) return "you already ranked off " + v.getName() + " in the last "
                + fmt(cooldownMs()) + " (" + fmt(cooldownMs() - (now() - t)) + " left). Fight someone else.";
        if (!plugin.getConfig().getBoolean("ranked.same-ip-counts", false) && sameIp(k, v)) return "same connection as " + v.getName() + ".";
        if (!plugin.getConfig().getBoolean("ranked.same-faction-counts", false)) {
            try {
                String a = plugin.getKingdomDataReader().getKingdom(k.getUniqueId());
                if (a != null && a.equals(plugin.getKingdomDataReader().getKingdom(v.getUniqueId()))) return v.getName() + " is in your faction.";
            } catch (RuntimeException ignored) { }
        }
        int pieces = 0;
        for (ItemStack it : v.getInventory().getArmorContents()) if (it != null && !it.getType().isAir()) pieces++;
        int minArmor = plugin.getConfig().getInt("ranked.min-victim-armor", 2);
        if (pieces < minArmor) return v.getName() + " wore " + pieces + " armour piece" + (pieces == 1 ? "" : "s") + " (needs " + minArmor + ").";
        long minPlay = plugin.getConfig().getLong("ranked.min-victim-playtime-minutes", 30);
        try {
            if (minPlay > 0 && v.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200L < minPlay) return v.getName() + " is too new to the server.";
        } catch (RuntimeException ignored) { }
        return null;
    }

    private static boolean sameIp(Player a, Player b) {
        InetSocketAddress x = a.getAddress(), y = b.getAddress();
        if (x == null || y == null || x.getAddress() == null || y.getAddress() == null) return false;
        if (x.getAddress().isLoopbackAddress() || x.getAddress().isSiteLocalAddress()) return false; // Geyser on the box
        return x.getAddress().equals(y.getAddress());
    }

    /** The ranked part of a counted kill. */
    void kill(Player killer, Player victim) {
        UUID k = killer.getUniqueId(), v = victim.getUniqueId();
        int kt = tier(k), vt = tier(v);
        Prog kp = of(k), vp = of(v);

        // decided BEFORE the victim can drop a tier (dropping the best of the tier still counts as killing them)
        boolean wasBest = vt == kt && kt < max() && best(kt, k).contains(v);
        // the victim: a death to their own tier (at the top tiers, also to the tiers just below)
        if (countsAsLoss(vt, kt)) {
            vp.losses++;
            int lim = lossesToDrop(vt);
            if (vt > 1 && vp.losses >= lim) demote(victim, vt, "died " + lim + " time" + (lim == 1 ? "" : "s") + " in a row in ranked fights");
            else if (vt > 1) victim.sendMessage(ChatColor.RED + "Ranked: " + vp.losses + "/" + lim
                    + " deaths in a row. " + ChatColor.GRAY + "At " + lim + " you drop to Tier " + (vt - 1) + ".");
        }

        // the killer
        if (vt >= kt && plugin.getConfig().getBoolean("ranked.loss-reset-on-kill", true)) kp.losses = 0;
        if (vt == kt) kp.tierKills++;
        if (vt >= kt) kp.lastDefend = now();
        if (kt >= max()) { save(); return; }

        List<String> got = new ArrayList<>();
        if (vt == kt) {
            if (kp.victims.add(v)) { kp.points += 1; got.add("+1 point (a Tier " + kt + ")"); }
            else got.add(victim.getName() + " already gave you their point at this tier");
            if (!kp.best && wasBest) { kp.best = true; got.add("killed the best of Tier " + kt); }
        } else if (vt > kt) {
            double pts = vt == kt + 1 ? 1.0 : 1.5;
            kp.points += pts;
            got.add("+" + num(pts) + " (a Tier " + vt + ")");
            if (!kp.up) { kp.up = true; got.add("killed a higher tier"); }
        } else {
            if (kt >= noLowerFrom()) {
                got.add(ChatColor.GRAY + "Tier " + noLowerFrom() + "+ only ranks off Tier " + noLowerFrom() + "+ players: lower tiers give nothing");
            } else if (!thin(kt, k)) {
                got.add(ChatColor.GRAY + "lower tiers only count while Tier " + kt + " has under " + plugin.getConfig().getInt("ranked.thin-below", 3)
                        + " other active players (it has " + others(kt, k) + "): fight your own tier");
            } else {
                double pts = slow(kp, v, kt - vt);
                if (pts <= 0.0001 && capped) got.add(ChatColor.GRAY + "you've hit today's cap for lower-tier points (" + num(dailyCap()) + ")");
                else if (pts <= 0.0001) got.add(ChatColor.GRAY + "you've farmed " + victim.getName() + " too much this week: worth nothing now");
                else { kp.points += pts; got.add("+" + num(pts) + " (slow: a Tier " + vt + ", your tier is short of players)"); }
            }
        }
        if (kp.points >= needed(k) && bestDone(k) && upDone(k)) { promote(killer, kt); save(); return; }
        killer.sendMessage(ChatColor.GOLD + "Ranked: " + ChatColor.YELLOW + String.join(ChatColor.YELLOW + ", ", got) + ChatColor.GRAY + "  (" + line(k) + ChatColor.GRAY + ")");
        killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.4f);
        save();
    }

    /** From this tier up, lower-tier kills never give points (`ranked.no-lower-points-from` 6, 0 = off). */
    int noLowerFrom() { int n = plugin.getConfig().getInt("ranked.no-lower-points-from", 6); return n <= 0 ? Integer.MAX_VALUE : n; }

    /** /tier reset: everyone's progress, kill counts, death runs and ranking locks are wiped. */
    void resetAll() { prog.clear(); credited.clear(); save(); }

    private double dailyCap() { return plugin.getConfig().getDouble("ranked.slow.daily-cap", 0.35); }

    /** Points from a lower-tier kill: by the gap, halved per earlier slow kill of that player at this tier, x0.75 per slow
     *  kill in the last 24 h, never past today's cap. */
    private boolean capped;

    double slow(Prog p, UUID v, int gap) {
        long day = now() - 86_400_000L;
        while (!p.slowTimes.isEmpty() && p.slowTimes.peekFirst() < day) { p.slowTimes.pollFirst(); p.slowPts.pollFirst(); }
        List<Double> per = plugin.getConfig().getDoubleList("ranked.slow.per-gap");
        if (per.isEmpty()) per = List.of(0.12, 0.05, 0.02);
        double base = per.get(Math.min(gap, per.size()) - 1);
        long week = now() - (long) (plugin.getConfig().getDouble("ranked.slow.repeat-days", 7) * 86_400_000L);
        Deque<Long> mine = p.slowBy.computeIfAbsent(v, x -> new ArrayDeque<>());
        while (!mine.isEmpty() && mine.peekFirst() < week) mine.pollFirst();
        int same = mine.size();
        double pts = base * Math.pow(plugin.getConfig().getDouble("ranked.slow.repeat-factor", 0.6), same)
                * Math.pow(plugin.getConfig().getDouble("ranked.slow.daily-factor", 0.85), p.slowTimes.size());
        double used = slowToday(p);
        capped = pts > dailyCap() - used;
        pts = Math.max(0, Math.min(pts, dailyCap() - used));
        if (pts > 0.0001) {
            mine.addLast(now());
            p.slowTimes.addLast(now());
            p.slowPts.addLast(pts);
        }
        return pts;
    }

    /** Slow points earned in the last 24 h (parallel to slowTimes). */
    private double slowToday(Prog p) {
        long day = now() - 86_400_000L;
        while (!p.slowTimes.isEmpty() && p.slowTimes.peekFirst() < day) { p.slowTimes.pollFirst(); p.slowPts.pollFirst(); }
        double s = 0;
        for (double d : p.slowPts) s += d;
        return s;
    }

    private void promote(Player p, int from) {
        int to = from + 1;
        plugin.getTierManager().setTier(p.getUniqueId(), String.valueOf(to));
        Prog np = carry(prog.get(p.getUniqueId()));
        np.lastDefend = now();
        prog.put(p.getUniqueId(), np);
        String d = plugin.getMarketConfig().getDisplayName(String.valueOf(to));
        Bukkit.broadcastMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "RANK UP! " + ChatColor.RESET + p.getName() + ChatColor.GRAY + " climbed to " + d + ChatColor.GRAY + "!");
        p.showTitle(net.kyori.adventure.title.Title.title(
                net.kyori.adventure.text.Component.text("RANK UP", net.kyori.adventure.text.format.NamedTextColor.GOLD),
                net.kyori.adventure.text.Component.text(ChatColor.stripColor(d), net.kyori.adventure.text.format.NamedTextColor.YELLOW)));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        plugin.getLogger().info("[Ranked] " + p.getName() + " " + from + " -> " + to);
    }

    private void demote(Player p, int from, String why) { demote(p.getUniqueId(), from, why); }

    void demote(UUID id, int from, String why) {
        int to = from - 1;
        plugin.getTierManager().setTier(id, String.valueOf(to));
        Prog n = carry(prog.get(id));
        n.lastDefend = now(); // a fresh clock at the new tier
        prog.put(id, n);
        String d = plugin.getMarketConfig().getDisplayName(String.valueOf(to));
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "Ranked: " + ChatColor.RESET + name(id) + ChatColor.GRAY + " " + why + " and dropped to " + d + ChatColor.GRAY + ".");
        Player p = Bukkit.getPlayer(id);
        if (p != null) p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 0.8f);
        plugin.getLogger().info("[Ranked] " + name(id) + " " + from + " -> " + to + " (" + why + ")");
    }

    /** Every 10 minutes: at a tier with `inactive-days`, no counted kill on your tier or higher in that long = down a tier.
     *  Anyone without a clock yet (this update, a new tier) starts it now. */
    void decay() {
        if (!on()) return;
        boolean changed = false;
        for (UUID id : new ArrayList<>(plugin.getTierManager().getAllAssignedTiers().keySet())) {
            int t = tier(id), days = inactiveDays(t);
            if (t <= 1 || days <= 0) continue;
            Prog p = of(id);
            if (p.lastDefend <= 0) { p.lastDefend = now(); changed = true; continue; }
            long left = p.lastDefend + days * 86_400_000L - now();
            if (left <= 0) { demote(id, t, "went " + days + " days without a ranked kill on their tier or higher"); changed = true; }
        }
        if (changed) save();
    }

    /** Time before a top-tier player slips, or -1 when their tier has no clock. */
    long keepLeft(UUID id) {
        int t = tier(id), days = inactiveDays(t);
        if (t <= 1 || days <= 0) return -1;
        long last = of(id).lastDefend;
        if (last <= 0) return days * 86_400_000L;
        return Math.max(0, last + days * 86_400_000L - now());
    }

    @EventHandler
    public void onJoinWarn(org.bukkit.event.player.PlayerJoinEvent e) {
        long left = keepLeft(e.getPlayer().getUniqueId());
        if (left >= 0 && left < 2 * 86_400_000L) e.getPlayer().sendMessage(ChatColor.RED + "Ranked: you drop a tier in " + fmt(left)
                + " unless you get a ranked kill on Tier " + tier(e.getPlayer().getUniqueId()) + " or higher.");
    }

    /** A new tier = a fresh start, but today's slow-point use carries over (no resetting the cap by ranking). */
    private static Prog carry(Prog old) {
        Prog n = new Prog();
        if (old != null) { n.slowTimes.addAll(old.slowTimes); n.slowPts.addAll(old.slowPts); }
        return n;
    }

    void reset(UUID id) { prog.put(id, carry(prog.get(id))); save(); }

    String line(UUID id) {
        int t = tier(id);
        Prog p = of(id);
        if (t >= max()) return ChatColor.GOLD + "Top tier" + ChatColor.GRAY + " · " + p.tierKills + " tier kills";
        double n = needed(id);
        return check(p.points >= n) + " " + num(Math.min(p.points, n)) + "/" + num(n) + " pts  "
                + check(bestDone(id)) + " best of T" + t + "  " + check(upDone(id)) + " a T" + (t + 1) + "+";
    }

    private static String check(boolean b) { return b ? ChatColor.GREEN + "✔" + ChatColor.GRAY : ChatColor.RED + "✘" + ChatColor.GRAY; }
    static String num(double d) { return Math.abs(d - Math.rint(d)) < 1e-6 ? String.valueOf((long) Math.rint(d)) : String.format(Locale.ROOT, "%.2f", d); }
    private static String fmt(long ms) {
        long m = Math.max(1, ms / 60_000L);
        if (m >= 2880) return (m / 1440) + "d" + ((m % 1440) / 60 > 0 ? " " + (m % 1440) / 60 + "h" : "");
        return m >= 60 ? (m / 60) + "h" + (m % 60 > 0 ? " " + (m % 60) + "m" : "") : m + "m";
    }

    // ---------------------------------------------------------------- /rank

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (a.length >= 1 && a[0].equalsIgnoreCase("help")) { help(s); return true; }
        if (a.length >= 1 && a[0].equalsIgnoreCase("guide")) {
            if (s instanceof Player p && Bukkit.getPluginCommand("guide") != null) p.performCommand("guide tiers");
            else help(s);
            return true;
        }
        if (a.length >= 1 && a[0].equalsIgnoreCase("best")) {
            int t = a.length >= 2 ? parse(a[1]) : (s instanceof Player p ? tier(p.getUniqueId()) : 1);
            Set<UUID> b = best(t, null);
            List<String> names = new ArrayList<>();
            int k = 0;
            for (UUID id : b) { if (names.size() < 8) names.add(name(id)); k = prog.containsKey(id) ? prog.get(id).tierKills : 0; }
            s.sendMessage(ChatColor.GOLD + "Best of Tier " + t + ": " + ChatColor.RESET + (b.isEmpty() ? ChatColor.GRAY + "nobody active"
                    : String.join(", ", names) + ChatColor.GRAY + " (" + k + " tier kills" + (b.size() > 1 ? ", tied" : "") + ")"));
            s.sendMessage(ChatColor.GRAY + "Active players at Tier " + t + ": " + members(t).size());
            return true;
        }
        if (a.length >= 1 && a[0].equalsIgnoreCase("tiers")) {
            s.sendMessage(ChatColor.GOLD + "Active players per tier:");
            for (int t = max(); t >= 1; t--) s.sendMessage("  " + plugin.getMarketConfig().getDisplayName(String.valueOf(t)) + ChatColor.GRAY + ": " + members(t).size());
            return true;
        }
        UUID id; String who;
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
            s.sendMessage(ChatColor.GRAY + "Best of Tier " + t + ": " + ChatColor.WHITE + (b.isEmpty() ? "nobody else active (counts as done)" : String.join(", ", n) + (b.size() > 5 ? "..." : "")));
            if (members(t + 1).isEmpty()) s.sendMessage(ChatColor.GRAY + "Nobody active at Tier " + (t + 1) + ": you need " + num(plugin.getConfig().getDouble("ranked.alone-extra-points", 2)) + " extra points instead.");
            if (t >= noLowerFrom()) s.sendMessage(ChatColor.GRAY + "At Tier " + noLowerFrom() + "+ only kills on Tier " + noLowerFrom() + "+ players give points.");
            else if (thin(t, id)) s.sendMessage(ChatColor.AQUA + "Your tier is short of players: lower-tier kills give slow points ("
                    + num(slowToday(p)) + "/" + num(dailyCap()) + " used today).");
        }
        if (t > 1) s.sendMessage(ChatColor.GRAY + "Deaths in a row (to drop): " + (p.losses >= lossesToDrop(t) - 1 ? ChatColor.RED : ChatColor.WHITE) + p.losses + "/" + lossesToDrop(t)
                + (t >= lowerDeathsFrom() ? ChatColor.DARK_GRAY + " (deaths to Tier " + Math.max(1, t - lowerDeathRange()) + "+ count)" : ""));
        long kl = keepLeft(id);
        if (kl >= 0) s.sendMessage(ChatColor.GRAY + "Keep your tier: a ranked kill on Tier " + t + "+ within " + (kl < 2 * 86_400_000L ? ChatColor.RED : ChatColor.WHITE) + fmt(kl));
        if (s instanceof Player me && me.getUniqueId().equals(id)) {
            List<String> locked = new ArrayList<>();
            for (Map.Entry<String, Long> en : credited.entrySet()) {
                if (!en.getKey().startsWith(id + ">")) continue;
                long left = cooldownMs() - (now() - en.getValue());
                if (left <= 0) continue;
                try { locked.add(name(UUID.fromString(en.getKey().substring(37))) + " " + fmt(left)); } catch (RuntimeException ignored) { }
            }
            if (!locked.isEmpty()) s.sendMessage(ChatColor.GRAY + "Can't rank off again yet: " + ChatColor.WHITE + String.join(", ", locked.subList(0, Math.min(8, locked.size()))));
        }
        s.sendMessage(ChatColor.GRAY + "Tier kills: " + ChatColor.WHITE + p.tierKills + ChatColor.DARK_GRAY + "   /rank help · /rank tiers");
        return true;
    }

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.GOLD + "Ranked tiers (1-" + max() + "):");
        s.sendMessage(ChatColor.GRAY + "Climb from Tier N: " + num(need()) + " points (1 per DIFFERENT Tier N player, 1 for a Tier N+1, 1.5 higher), kill the BEST of Tier N (most kills on their own tier) and kill a Tier N+1.");
        s.sendMessage(ChatColor.GRAY + "Same player: once every " + fmt(cooldownMs()) + ". Doesn't count: same connection, your faction, a victim in under "
                + plugin.getConfig().getInt("ranked.min-victim-armor", 2) + " armour pieces, a brand new player.");
        s.sendMessage(ChatColor.GRAY + "Tier short of players (under " + plugin.getConfig().getInt("ranked.thin-below", 3) + " others active): lower-tier kills give SLOW points (tiny, less each time, max "
                + num(dailyCap()) + " a day). Nobody to beat at your tier or above = those goals are waived / cost extra points.");
        if (noLowerFrom() <= max()) s.sendMessage(ChatColor.GRAY + "From Tier " + noLowerFrom() + " up, lower tiers never give points: you rank off Tier " + noLowerFrom() + "+ players only.");
        StringBuilder ld = new StringBuilder();
        for (int t = 2; t <= max(); t++) ld.append(t == 2 ? "" : ", ").append("T").append(t).append(" ").append(lossesToDrop(t));
        s.sendMessage(ChatColor.GRAY + "Keeping a tier is harder the higher it is. Deaths in a row to your own tier before you drop: " + ld + ".");
        s.sendMessage(ChatColor.GRAY + "From Tier " + lowerDeathsFrom() + " up, deaths to players up to " + lowerDeathRange() + " tiers below you count too, and you must get a ranked kill on your tier or higher every "
                + inactiveDays(6) + " / " + inactiveDays(7) + " / " + inactiveDays(8) + " days (Tier 6 / 7 / 8) or you slip a tier.");
        s.sendMessage(ChatColor.GRAY + "/rank [player] · /rank best [tier] · /rank tiers · /rank guide (how to get each tier)");
    }

    private int parse(String s) { try { return Math.max(1, Math.min(max(), Integer.parseInt(s))); } catch (NumberFormatException e) { return 1; } }
    private static String name(UUID id) { String n = Bukkit.getOfflinePlayer(id).getName(); return n != null ? n : id.toString().substring(0, 8); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String x : List.of("best", "tiers", "help", "guide")) if (x.startsWith(a[0].toLowerCase())) out.add(x);
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase().startsWith(a[0].toLowerCase())) out.add(p.getName());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("best")) for (int i = 1; i <= max(); i++) out.add(String.valueOf(i));
        return out;
    }

    // ---------------------------------------------------------------- data

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        ConfigurationSection cr = y.getConfigurationSection("_credited");
        if (cr != null) for (String k : cr.getKeys(false)) credited.put(k, cr.getLong(k));
        for (String key : y.getKeys(false)) {
            if (key.startsWith("_")) continue;
            ConfigurationSection c = y.getConfigurationSection(key);
            if (c == null) continue;
            try {
                Prog p = new Prog();
                for (String v : c.getStringList("victims")) p.victims.add(UUID.fromString(v));
                p.points = c.contains("points") ? c.getDouble("points") : p.victims.size(); // 1st version: 1 point per victim
                p.best = c.getBoolean("best"); p.up = c.getBoolean("up");
                p.tierKills = c.getInt("tier-kills"); p.losses = c.getInt("losses"); p.lastDefend = c.getLong("last-defend");
                ConfigurationSection sb = c.getConfigurationSection("slow-by");
                if (sb != null) for (String v : sb.getKeys(false)) p.slowBy.put(UUID.fromString(v), new ArrayDeque<>(sb.getLongList(v)));
                List<Long> st = c.getLongList("slow-times");
                List<Double> sp = c.getDoubleList("slow-points");
                for (int i = 0; i < st.size() && i < sp.size(); i++) { p.slowTimes.addLast(st.get(i)); p.slowPts.addLast(sp.get(i)); }
                prog.put(UUID.fromString(key), p);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        long cut = now() - cooldownMs();
        credited.values().removeIf(t -> t < cut);
        for (Map.Entry<String, Long> en : credited.entrySet()) y.set("_credited." + en.getKey(), en.getValue());
        long day = now() - 86_400_000L;
        for (Map.Entry<UUID, Prog> en : prog.entrySet()) {
            Prog p = en.getValue();
            while (!p.slowTimes.isEmpty() && p.slowTimes.peekFirst() < day) { p.slowTimes.pollFirst(); p.slowPts.pollFirst(); }
            if (p.victims.isEmpty() && !p.best && !p.up && p.tierKills == 0 && p.losses == 0 && p.points == 0 && p.slowTimes.isEmpty() && p.lastDefend == 0) continue;
            String k = en.getKey().toString();
            List<String> v = new ArrayList<>();
            for (UUID u : p.victims) v.add(u.toString());
            y.set(k + ".victims", v); y.set(k + ".points", p.points); y.set(k + ".best", p.best); y.set(k + ".up", p.up);
            y.set(k + ".tier-kills", p.tierKills); y.set(k + ".losses", p.losses);
            if (p.lastDefend > 0) y.set(k + ".last-defend", p.lastDefend);
            for (Map.Entry<UUID, Deque<Long>> s : p.slowBy.entrySet()) if (!s.getValue().isEmpty()) y.set(k + ".slow-by." + s.getKey(), new ArrayList<>(s.getValue()));
            y.set(k + ".slow-times", new ArrayList<>(p.slowTimes));
            y.set(k + ".slow-points", new ArrayList<>(p.slowPts));
        }
        try { SafeYaml.save(plugin, y, file); } catch (IOException ex) { plugin.getLogger().warning("[Ranked] couldn't save ranked.yml: " + ex.getMessage()); }
    }
}
