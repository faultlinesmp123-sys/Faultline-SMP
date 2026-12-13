package net.faultlinesmp.kingdoms;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * NEW-PLAYER GRACE (config newbie-grace:, data newbie_grace.yml, /grace): a new player is asked once whether they want a
 * 3-7 day REAL-TIME grace period (Java: clickable chat buttons, Bedrock: a form). While it runs nobody can hurt them and
 * they can't hurt players (checked in FaultlineKingdoms.blocked). It can be ended early (/grace end), never restarted.
 * Who's asked: a player joining for the first time, or anyone with no answer yet and under eligible-minutes of play
 * time (so this week's newcomers get it too). Re-asked on each join until they choose or pass that play time.
 */
final class NewbieGrace implements Listener, TabExecutor {

    private final FaultlineKingdoms plugin;
    private final File file;
    /** uuid -> grace end (ms); 0 = said no / ended / used; absent = never answered */
    private final Map<UUID, Long> until = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Set<UUID> endAsked = new HashSet<>();
    /** salted SHA-256 of an IP -> the account that took a shield from it (anti-abuse: one shield per connection). */
    private final Map<String, UUID> ipUsed = new HashMap<>();
    private String salt;

    NewbieGrace(FaultlineKingdoms plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "newbie_grace.yml");
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        ConfigurationSection ps = y.getConfigurationSection("players");
        if (ps != null) for (String k : ps.getKeys(false)) {
            try {
                UUID id = UUID.fromString(k);
                until.put(id, ps.getLong(k + ".until", 0));
                names.put(id, ps.getString(k + ".name", k));
            } catch (IllegalArgumentException ignored) { }
        }
        salt = y.getString("salt", null);
        if (salt == null) salt = UUID.randomUUID().toString();
        ConfigurationSection ips = y.getConfigurationSection("ips");
        if (ips != null) for (String k : ips.getKeys(false)) {
            try { ipUsed.put(k, UUID.fromString(ips.getString(k, ""))); } catch (IllegalArgumentException ignored) { }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1200L, 1200L);
    }

    boolean on() { return plugin.getConfig().getBoolean("newbie-grace.enabled", true); }
    int minDays() { return Math.max(1, plugin.getConfig().getInt("newbie-grace.min-days", 3)); }
    int maxDays() { return Math.max(minDays(), plugin.getConfig().getInt("newbie-grace.max-days", 7)); }

    /** True while this player's new-player grace runs. */
    boolean protectedNow(UUID id) {
        Long u = until.get(id);
        return u != null && u > System.currentTimeMillis();
    }

    /** Anyone on grace right now (online or not). */
    boolean anyActive() {
        long now = System.currentTimeMillis();
        for (long u : until.values()) if (u > now) return true;
        return false;
    }

    long left(UUID id) { Long u = until.get(id); return u == null ? 0 : Math.max(0, u - System.currentTimeMillis()); }

    /** Hash of the player's address, or null for loopback / LAN (Geyser players come from the same box). */
    private String ipHash(Player p) {
        try {
            java.net.InetAddress a = p.getAddress() == null ? null : p.getAddress().getAddress();
            if (a == null || a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress()) return null;
            byte[] h = java.security.MessageDigest.getInstance("SHA-256").digest((salt + a.getHostAddress()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(h, 0, 12);
        } catch (Exception e) { return null; }
    }

    /** Another account on this connection already had a shield (newbie-grace.anti-abuse.one-per-ip). */
    private boolean ipTaken(Player p) {
        if (!plugin.getConfig().getBoolean("newbie-grace.anti-abuse.one-per-ip", true)) return false;
        String h = ipHash(p);
        UUID o = h == null ? null : ipUsed.get(h);
        return o != null && !o.equals(p.getUniqueId());
    }

    private boolean eligible(Player p) {
        if (!on() || until.containsKey(p.getUniqueId())) return false;
        if (ipTaken(p)) return false;
        if (!p.hasPlayedBefore()) return true;
        long minutes = 0;
        try { minutes = p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 1200L; } catch (RuntimeException ignored) { }
        return minutes < plugin.getConfig().getLong("newbie-grace.eligible-minutes", 120);
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Long> e : until.entrySet()) {
            String b = "players." + e.getKey() + ".";
            y.set(b + "until", e.getValue());
            y.set(b + "name", names.getOrDefault(e.getKey(), e.getKey().toString()));
        }
        y.set("salt", salt);
        for (Map.Entry<String, UUID> e : ipUsed.entrySet()) y.set("ips." + e.getKey(), e.getValue().toString());
        try { SafeYaml.save(plugin, y, file); } catch (IOException ex) { plugin.getLogger().warning("Couldn't save newbie_grace.yml: " + ex.getMessage()); }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID id = p.getUniqueId();
        if (until.containsKey(id)) names.put(id, p.getName());
        if (protectedNow(id)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (p.isOnline()) p.sendMessage(ChatColor.GREEN + "🛡 New-player grace: " + ChatColor.WHITE + FaultlineKingdoms.duration(left(id))
                        + ChatColor.GREEN + " left. Nobody can hurt you, and you can't hurt players. " + ChatColor.GRAY + "(/grace end to stop early)");
            }, 60L);
            return;
        }
        if (eligible(p)) Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && eligible(p)) offer(p); },
                askAfter() * 20L);
    }

    /** Asked after the welcome title (an old config's 8 s, which landed on top of it, reads as 30). */
    private long askAfter() {
        long v = plugin.getConfig().getLong("newbie-grace.ask-after-seconds", 30);
        return v == 8 ? 30 : Math.max(1, v);
    }

    /** One Yes / No (`newbie-grace.simple`, default true): yes = the most days. The old 3-7 day pick is `simple: false`. */
    private boolean simple() { return plugin.getConfig().getBoolean("newbie-grace.simple", true); }

    /** Ask: Bedrock gets a form, Java clickable buttons. */
    void offer(Player p) {
        int lo = minDays(), hi = maxDays();
        if (simple()) {
            String text = "Want a PvP shield while you settle in? For " + hi + " real days no player can hurt you, and you "
                    + "can't hurt players. Mobs still can. You can end it early with /grace end.";
            if (Edition.bedrock(p)) {
                boolean sent = BedrockForms.menu(plugin, p, "PvP Shield", text, List.of("Yes, protect me (" + hi + " days)", "No thanks"),
                        i -> { if (i == 0) choose(p, hi); else decline(p); },
                        () -> p.sendMessage(ChatColor.GRAY + "Closed. Type /grace any time to choose."));
                if (sent) return;
            }
            p.sendMessage("");
            p.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "\uD83D\uDEE1 PvP Shield");
            p.sendMessage(ChatColor.YELLOW + text);
            TextComponent line = new TextComponent("");
            TextComponent yes = new TextComponent(ChatColor.GREEN + "" + ChatColor.BOLD + "[Yes, protect me]");
            yes.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/grace " + hi));
            yes.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(hi + " real days of no PvP")));
            TextComponent no = new TextComponent(ChatColor.RED + "" + ChatColor.BOLD + "[No thanks]");
            no.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/grace no"));
            no.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("PvP on from the start")));
            line.addExtra(yes); line.addExtra("  "); line.addExtra(no);
            p.spigot().sendMessage(line);
            return;
        }
        String text = "Welcome to Faultline! Want a grace period while you settle in? For the days you pick (real time), "
                + "no player can hurt you, and you can't hurt players. You can end it early, but you only get it once.";
        if (Edition.bedrock(p)) {
            List<String> b = new ArrayList<>();
            for (int d = lo; d <= hi; d++) b.add(d + " days of grace");
            b.add("No thanks");
            boolean sent = BedrockForms.menu(plugin, p, "New-Player Grace", text, b, i -> {
                if (i >= 0 && i <= hi - lo) choose(p, lo + i); else decline(p);
            }, () -> p.sendMessage(ChatColor.GRAY + "Closed. Type /grace to choose later (" + lo + "-" + hi + " days, or /grace no)."));
            if (sent) return;
        }
        p.sendMessage("");
        p.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "🛡 New-Player Grace");
        p.sendMessage(ChatColor.YELLOW + text);
        TextComponent line = new TextComponent(ChatColor.GRAY + "Pick: ");
        for (int d = lo; d <= hi; d++) {
            TextComponent c = new TextComponent(ChatColor.GREEN + "" + ChatColor.BOLD + "[" + d + " days]");
            c.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/grace " + d));
            c.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(d + " real days of no PvP")));
            line.addExtra(c);
            line.addExtra(" ");
        }
        TextComponent no = new TextComponent(ChatColor.RED + "" + ChatColor.BOLD + "[No thanks]");
        no.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/grace no"));
        no.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("PvP on from the start")));
        line.addExtra(no);
        p.spigot().sendMessage(line);
        p.sendMessage(ChatColor.DARK_GRAY + "(or type /grace <" + lo + "-" + hi + "> / /grace no)");
    }

    private void choose(Player p, int days) {
        if (until.containsKey(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "You already made your grace choice."); return; }
        if (ipTaken(p)) { p.sendMessage(ChatColor.RED + "Another account on your connection already had a PvP Shield."); return; }
        String h = ipHash(p);
        if (h != null) ipUsed.put(h, p.getUniqueId());
        long end = System.currentTimeMillis() + days * 86_400_000L;
        until.put(p.getUniqueId(), end);
        names.put(p.getUniqueId(), p.getName());
        save();
        p.sendTitle(ChatColor.GREEN + "🛡 Grace: " + days + " days", ChatColor.GRAY + "Nobody can hurt you. You can't hurt players.", 10, 60, 20);
        p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.3f);
        p.sendMessage(ChatColor.GREEN + "Your new-player grace runs for " + days + " days (real time). " + ChatColor.GRAY + "/grace = time left, /grace end = stop early.");
        plugin.getLogger().info("[Grace] " + p.getName() + " took " + days + " days of new-player grace.");
    }

    private void decline(Player p) {
        if (until.containsKey(p.getUniqueId())) return;
        until.put(p.getUniqueId(), 0L);
        names.put(p.getUniqueId(), p.getName());
        save();
        p.sendMessage(ChatColor.YELLOW + "No grace then: PvP is on for you. Good luck out there.");
    }

    void endNow(UUID id, String why) { end(id, why); }

    private void end(UUID id, String why) {
        if (!protectedNow(id)) return;
        until.put(id, 0L);
        save();
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            p.sendTitle(ChatColor.RED + "Grace over", ChatColor.GRAY + why, 10, 60, 20);
            p.playSound(p.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1f, 1f);
            p.sendMessage(ChatColor.RED + "Your new-player grace is over: " + why);
        }
    }

    /** Every minute: graces that ran out are announced to their player. */
    private void tick() {
        long now = System.currentTimeMillis();
        boolean changed = false;
        for (Map.Entry<UUID, Long> e : until.entrySet()) {
            if (e.getValue() <= 0 || e.getValue() > now) continue;
            e.setValue(0L); changed = true;
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) {
                p.sendTitle(ChatColor.RED + "Grace over", ChatColor.GRAY + "PvP is on for you now", 10, 60, 20);
                p.sendMessage(ChatColor.RED + "Your new-player grace ran out. PvP is on for you now.");
            }
        }
        if (changed) save();
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        boolean admin = s.hasPermission("kingdoms.admin");
        if (a.length >= 1 && admin && List.of("give", "remove", "list", "reset").contains(a[0].toLowerCase(Locale.ROOT))) return staff(s, a);
        if (!(s instanceof Player p)) { s.sendMessage("/grace give <player> <days> | remove <player> | reset <player> | list"); return true; }
        UUID id = p.getUniqueId();
        if (a.length == 0) {
            if (protectedNow(id)) p.sendMessage(ChatColor.GREEN + "🛡 New-player grace: " + FaultlineKingdoms.duration(left(id)) + " left. " + ChatColor.GRAY + "/grace end to stop it early.");
            else if (!until.containsKey(id) && on()) offer(p);
            else p.sendMessage(ChatColor.GRAY + "You have no new-player grace (it's only offered once, to new players).");
            return true;
        }
        String x = a[0].toLowerCase(Locale.ROOT);
        if (x.equals("who")) { // who's on a PvP Shield right now (online)
            List<String> on = new ArrayList<>();
            for (Player o : Bukkit.getOnlinePlayers()) if (protectedNow(o.getUniqueId()) && !o.hasMetadata("vanished")) on.add(o.getName());
            p.sendMessage(on.isEmpty() ? ChatColor.GRAY + "Nobody online is on a PvP Shield." : ChatColor.GREEN + "🛡 On a PvP Shield (" + on.size() + "): " + ChatColor.WHITE + String.join(", ", on));
            return true;
        }
        if (x.equals("no") || x.equals("decline")) {
            if (until.containsKey(id)) p.sendMessage(ChatColor.RED + "You already made your grace choice."); else decline(p);
            return true;
        }
        if (x.equals("end") || x.equals("stop")) {
            if (!protectedNow(id)) { p.sendMessage(ChatColor.GRAY + "You're not on new-player grace."); return true; }
            if (a.length > 1 && a[1].equalsIgnoreCase("confirm") || endAsked.remove(id)) { end(id, "you ended it."); return true; }
            endAsked.add(id);
            Bukkit.getScheduler().runTaskLater(plugin, () -> endAsked.remove(id), 600L);
            p.sendMessage(ChatColor.YELLOW + "End your grace now? It can't be started again. Type " + ChatColor.WHITE + "/grace end" + ChatColor.YELLOW + " again within 30 s.");
            return true;
        }
        try {
            int d = Integer.parseInt(x);
            if (!on()) { p.sendMessage(ChatColor.RED + "New-player grace is off on this server."); return true; }
            if (until.containsKey(id)) { p.sendMessage(ChatColor.RED + "You already made your grace choice."); return true; }
            if (!eligible(p)) { p.sendMessage(ChatColor.RED + "New-player grace is only for new players."); return true; }
            if (d < minDays() || d > maxDays()) { p.sendMessage(ChatColor.RED + "Pick " + minDays() + " to " + maxDays() + " days."); return true; }
            choose(p, d);
        } catch (NumberFormatException ex) {
            p.sendMessage(ChatColor.GRAY + "/grace " + minDays() + "-" + maxDays() + " · /grace no · /grace end · /grace who");
        }
        return true;
    }

    private boolean staff(CommandSender s, String[] a) {
        String x = a[0].toLowerCase(Locale.ROOT);
        if (x.equals("list")) {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<UUID, Long> e : until.entrySet()) if (protectedNow(e.getKey()))
                sb.append(sb.length() == 0 ? "" : ", ").append(names.getOrDefault(e.getKey(), "?")).append(" (").append(FaultlineKingdoms.duration(left(e.getKey()))).append(")");
            s.sendMessage(ChatColor.GREEN + "On new-player grace: " + ChatColor.WHITE + (sb.length() == 0 ? "nobody" : sb));
            return true;
        }
        if (a.length < 2) { s.sendMessage(ChatColor.RED + "/grace " + x + " <player>" + (x.equals("give") ? " <days>" : "")); return true; }
        OfflinePlayer op = Bukkit.getPlayerExact(a[1]);
        if (op == null) op = Bukkit.getOfflinePlayerIfCached(a[1]);
        if (op == null) { s.sendMessage(ChatColor.RED + "Unknown player."); return true; }
        UUID id = op.getUniqueId();
        String name = op.getName() == null ? a[1] : op.getName();
        switch (x) {
            case "give" -> {
                double days;
                try { days = a.length > 2 ? Double.parseDouble(a[2]) : maxDays(); } catch (NumberFormatException ex) { s.sendMessage(ChatColor.RED + "Days must be a number."); return true; }
                until.put(id, System.currentTimeMillis() + (long) (days * 86_400_000L));
                names.put(id, name);
                save();
                s.sendMessage(ChatColor.GREEN + name + " is on new-player grace for " + days + " days.");
                Player p = op.getPlayer();
                if (p != null) p.sendMessage(ChatColor.GREEN + "🛡 Staff gave you " + days + " days of grace: nobody can hurt you, and you can't hurt players.");
            }
            case "remove" -> {
                if (!protectedNow(id)) { s.sendMessage(ChatColor.GRAY + name + " isn't on grace."); return true; }
                end(id, "staff ended it.");
                s.sendMessage(ChatColor.YELLOW + name + "'s grace ended.");
            }
            case "reset" -> {
                until.remove(id); endAsked.remove(id);
                save();
                s.sendMessage(ChatColor.YELLOW + name + " can choose a grace period again (" + minDays() + "-" + maxDays() + " days).");
                Player p = op.getPlayer();
                if (p != null && on()) offer(p);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (a.length == 1) {
            List<String> out = new ArrayList<>();
            for (int d = minDays(); d <= maxDays(); d++) out.add(String.valueOf(d));
            out.addAll(List.of("no", "end", "who"));
            if (s.hasPermission("kingdoms.admin")) out.addAll(List.of("give", "remove", "reset", "list"));
            return out.stream().filter(o -> o.startsWith(a[0].toLowerCase(Locale.ROOT))).toList();
        }
        if (a.length == 2 && s.hasPermission("kingdoms.admin") && List.of("give", "remove", "reset").contains(a[0].toLowerCase(Locale.ROOT)))
            return null;
        return List.of();
    }
}
