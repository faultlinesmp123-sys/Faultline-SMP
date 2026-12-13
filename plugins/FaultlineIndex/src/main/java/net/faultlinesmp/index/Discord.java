package net.faultlinesmp.index;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.BroadcastMessageEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/**
 * THE DISCORD BRIDGE (config discord: in the Index's config.yml), two webhooks:
 *  - PUBLIC (discord.webhook-url): chat, joins/leaves, deaths (player kills too), and every server-wide announcement that
 *    matches discord.forward (boss defeats, achievements, firsts, the Caravan, weather, invasions...).
 *  - LOGS (discord.logs-webhook-url, staff only): everything the public channel gets, plus who placed / lit TNT (and the
 *    other discord.logs.blocks: TNT minecarts, end crystals...) with name, place, date and time, whispers (/msg /tell /w
 *    /r ...), commands run by admins (op or faultlineindex.logged) and the console.
 * Each channel is its own queue: lines are batched into one message (up to ~1900 characters) every 2.1 s, which keeps
 * under Discord's 30 a minute per webhook even when chat is busy; a 429 waits as long as Discord says. Player text is
 * markdown-escaped and no message can ping anyone (allowed_mentions empty). Off until a URL is set.
 * The URLs are secrets: they live only in the server's config file, never in the repo (it's public).
 */
final class Discord implements Listener {

    static final List<String> DEFAULT_FORWARD = List.of(
            "(?i)has been defeated", "(?i)has fallen", "(?i)has been laid to rest", "(?i)defeated", "(?i)caravan",
            "(?i)achievement", "(?i)is the first to", "(?i)sandstorm", "(?i)eclipse",
            "(?i)ghost ship|wailing mary", "(?i)invasion", "(?i)boss rush", "(?i)whirlpool has opened");
    static final List<String> DEFAULT_WHISPERS = List.of("msg", "tell", "w", "whisper", "r", "reply", "m", "t", "pm", "dm",
            "emsg", "etell", "ewhisper", "er", "ereply", "message", "teammsg", "tm");
    static final List<String> DEFAULT_TRAVEL = List.of("tpa", "tpahere", "tpaccept", "tpyes", "tpdeny", "home", "homes", "sethome",
            "delhome", "warp", "setwarp", "spawn", "rtp", "wild", "back", "tpr", "randomtp");
    static final List<String> DEFAULT_IGNORED = List.of("login", "l", "log", "register", "reg", "changepassword", "changepass", "cp");
    static final List<String> DEFAULT_BLOCKS = List.of("TNT", "TNT_MINECART", "END_CRYSTAL", "RESPAWN_ANCHOR");
    static final DateTimeFormatter UTC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    /**
     * STAFF LOG CATEGORIES (2.0): every line in the logs channel belongs to one. A batch is posted as EMBEDS, one per
     * category in it (its emoji, title, colour, a count), each line stamped with the time Discord shows in the reader's
     * own time zone. The public channel stays plain text.
     */
    enum Cat {
        ALERT("🚨", "Alerts", 0xED4245),
        PVP("⚔️", "PvP & Totems", 0xE74C3C),
        DEATH("💀", "Deaths", 0x4E5058),
        EXPLOSIVE("🧨", "Explosives", 0xE67E22),
        GRIEF("🪓", "Grief", 0xA84300),
        WATCH("👁️", "Watch", 0x9B59B6),
        CREATIVE("🎨", "Creative & Game Modes", 0x1ABC9C),
        ITEMS("💎", "Valuables", 0x3498DB),
        MODERATION("👢", "Moderation", 0x992D22),
        WHISPER("🤫", "Whispers", 0xEB459E),
        CHAT("💬", "Chat", 0x5865F2),
        SIGN("✏️", "Signs, Books & Names", 0xF1C40F),
        TRAVEL("🧭", "Travel", 0x11806A),
        COMMAND("🛠️", "Staff Commands", 0xFEE75C),
        CONSOLE("🖥️", "Console", 0x2B2D31),
        JOIN("🚪", "Joins & Leaves", 0x57F287),
        SERVER("📢", "Server", 0x95A5A6),
        OTHER("📋", "Other", 0x7F8C8D);
        final String emoji, title; final int color;
        Cat(String emoji, String title, int color) { this.emoji = emoji; this.title = title; this.color = color; }
    }

    /** One queued line: its category, text and when it happened (epoch seconds). */
    record Entry(Cat cat, String text, long sec) { }

    /** A category for an untagged line (older callers), from its first emoji / words. */
    static Cat classify(String t) {
        if (t == null) return Cat.OTHER;
        if (t.startsWith("⚔️") || t.startsWith("🗿")) return Cat.PVP;
        if (t.startsWith("🧨") || t.contains("lit TNT")) return Cat.EXPLOSIVE;
        if (t.startsWith("💬")) return Cat.WHISPER;
        if (t.startsWith("🛠️")) return Cat.COMMAND;
        if (t.startsWith("🖥️")) return Cat.CONSOLE;
        if (t.startsWith("🪓") || t.startsWith("📦") || t.contains("Wither") || t.startsWith("🌋") || t.startsWith("🔥")) return Cat.GRIEF;
        if (t.startsWith("💀")) return Cat.DEATH;
        if (t.startsWith("➕") || t.startsWith("➖")) return Cat.JOIN;
        if (t.startsWith("📢") || t.startsWith("🟢") || t.startsWith("🔴")) return Cat.SERVER;
        return Cat.OTHER;
    }

    /** The Watch's kinds -> a category. */
    static Cat watchCat(String kind) {
        if (kind == null) return Cat.WATCH;
        return switch (kind) {
            case "creative", "gamemode" -> Cat.CREATIVE;
            case "value", "pickup", "handoff" -> Cat.ITEMS;
            case "grief", "tnt", "crystal", "pets", "villager", "frames" -> Cat.GRIEF;
            default -> Cat.WATCH;
        };
    }

    /** One webhook: its own queue, one send at a time. */
    final class Channel {
        final String name;
        volatile String url = "";
        final Deque<Entry> queue = new ArrayDeque<>();
        final AtomicBoolean sending = new AtomicBoolean();
        volatile long waitUntil, warned;
        int dropped;

        Channel(String name) { this.name = name; }

        boolean on() { return enabled && url != null && (url.startsWith("https://") || url.startsWith("http://127.0.0.1")); }

        void add(String line) { add(classify(line), line); }

        void add(Cat cat, String line) {
            if (!on() || line == null || line.isBlank()) return;
            if (line.length() > 1500) line = line.substring(0, 1500) + "…";
            synchronized (queue) {
                if (queue.size() >= 600) { queue.poll(); dropped++; }
                queue.add(new Entry(cat == null ? Cat.OTHER : cat, line, Instant.now().getEpochSecond()));
            }
        }

        int size() { synchronized (queue) { return queue.size(); } }

        void pump() {
            if (System.currentTimeMillis() < waitUntil || !sending.compareAndSet(false, true)) return;
            try { sendBatch(); } finally { sending.set(false); }
        }

        private void sendBatch() {
            List<Entry> lines = new ArrayList<>();
            int len = 0, budget = this == logs ? 4800 : 1900; // (Discord: 6000 characters per message, titles + footers included)
            synchronized (queue) {
                if (dropped > 0) { lines.add(new Entry(Cat.SERVER, "*(" + dropped + " lines skipped: too much at once)*", Instant.now().getEpochSecond())); len += 60; dropped = 0; }
                java.util.Set<Cat> cats = new java.util.HashSet<>();
                while (!queue.isEmpty()) {
                    Entry e = queue.peek();
                    int add = e.text().length() + 24;
                    if (len + add > budget) break;
                    if (this == logs && !cats.contains(e.cat()) && cats.size() >= 10) break; // a message holds 10 embeds
                    cats.add(e.cat());
                    lines.add(queue.poll()); len += add;
                }
            }
            if (lines.isEmpty()) return;
            int code;
            if (this == logs) code = sendBody(url, embedsBody(lines, null, null), 10);
            else { List<String> t = new ArrayList<>(); for (Entry e : lines) t.add(e.text()); code = send(url, String.join("\n", t), 10); }
            if (this == logs) { lastCode = code; lastAt = System.currentTimeMillis(); }
            if (code == 429) {
                synchronized (queue) { for (int i = lines.size() - 1; i >= 0; i--) queue.addFirst(lines.get(i)); }
                waitUntil = System.currentTimeMillis() + retryAfter;
            } else if (code != 0 && (code < 200 || code >= 300) && System.currentTimeMillis() - warned > 60000) {
                warned = System.currentTimeMillis();
                index.getLogger().warning("Discord " + name + " webhook answered " + code + lastBody);
            }
        }
    }

    private final FaultlineIndex index;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    final Channel pub = new Channel("public"), logs = new Channel("logs");
    private volatile List<Pattern> patterns = new ArrayList<>();
    private volatile Set<String> whispers = Set.of(), ignored = Set.of(), travel = Set.of();
    private volatile Set<Material> blocks = Set.of();
    private volatile boolean enabled = true, chat = true, joins = true, deaths = true, logMirror = true, logWhispers = true,
            logAdmin = true, logAll = false, logConsole = true, logTnt = true;
    private volatile String username = "Faultline SMP";
    volatile String suggestUrl = "";
    volatile String logsFrom = "discord.logs-webhook-url";
    volatile int lastCode = -1;
    volatile long lastAt;
    private volatile long retryAfter = 2000;
    private volatile String lastBody = "";

    Discord(FaultlineIndex index) {
        this.index = index;
        reload();
        Bukkit.getScheduler().runTaskTimerAsynchronously(index, () -> { pub.pump(); logs.pump(); }, 42L, 42L);
        Bukkit.getScheduler().runTaskTimer(index, Discord::refreshShrouded, 20L, 20L);
    }

    void reload() {
        var c = index.getConfig();
        List<Pattern> p = new ArrayList<>();
        for (String s : c.isList("discord.forward") ? c.getStringList("discord.forward") : DEFAULT_FORWARD) {
            try { p.add(Pattern.compile(s)); } catch (RuntimeException e) { index.getLogger().warning("Bad discord.forward pattern: " + s); }
        }
        patterns = p;
        enabled = c.getBoolean("discord.enabled", true);
        pub.url = "";   // 2.0.0: the public channel (chat mirror) is gone; only the STAFF LOGS webhook is used
        // 2.0.0: one channel. A server config that kept its staff webhook under the old public / suggestions key (the
        // 1.x one-channel setup) still works: the first valid URL of the three is the logs channel.
        logs.url = "";
        logsFrom = "discord.logs-webhook-url";
        for (String k : new String[]{"discord.logs-webhook-url", "discord.webhook-url", "discord.suggestions-webhook-url"}) {
            String u = cleanUrl(c.getString(k, ""));
            if (valid(u)) { logs.url = u; logsFrom = k; break; }
            if (k.equals("discord.logs-webhook-url")) logs.url = u;   // kept for the "isn't valid" warning
        }
        suggestUrl = "";   // 2.0.0: /suggest goes to the staff logs channel
        username = c.getString("discord.username", "Faultline SMP");
        logsName = c.getString("discord.logs.username", "Faultline Staff Logs");
        chat = c.getBoolean("discord.public.chat", true);
        joins = c.getBoolean("discord.public.joins", true);
        deaths = c.getBoolean("discord.public.deaths", true);
        logMirror = c.getBoolean("discord.logs.mirror-public", true);
        logWhispers = c.getBoolean("discord.logs.whispers", true);
        logAdmin = c.getBoolean("discord.logs.admin-commands", true);
        logAll = c.getBoolean("discord.logs.all-commands", false);
        logConsole = c.getBoolean("discord.logs.console-commands", true);
        logTnt = c.getBoolean("discord.logs.tnt", true);
        travel = lower(c.isList("discord.logs.travel-commands") ? c.getStringList("discord.logs.travel-commands") : DEFAULT_TRAVEL);
        whispers = lower(c.isList("discord.logs.whisper-commands") ? c.getStringList("discord.logs.whisper-commands") : DEFAULT_WHISPERS);
        ignored = lower(c.isList("discord.logs.ignore-commands") ? c.getStringList("discord.logs.ignore-commands") : DEFAULT_IGNORED);
        Set<Material> b = new HashSet<>();
        for (String s : c.isList("discord.logs.blocks") ? c.getStringList("discord.logs.blocks") : DEFAULT_BLOCKS) {
            Material m = Material.matchMaterial(s);
            if (m != null) b.add(m); else index.getLogger().warning("Unknown discord.logs.blocks material: " + s);
        }
        blocks = b;
        String w = logsWarning();
        if (w != null) index.getLogger().warning(w);
        if (!on() && new java.io.File(index.getDataFolder(), "config.yml").exists())
            for (String why : diagnose()) index.getLogger().warning("Discord bridge off: " + why);
    }

    /**
     * 1.6.18: why the bridge is off, in plain words: config.yml has a YAML error (Bukkit then silently uses the defaults,
     * empty URLs), or a URL is empty / mistyped (shown up to "/webhooks/", never the token).
     */
    List<String> diagnose() {
        List<String> out = new ArrayList<>();
        java.io.File f = new java.io.File(index.getDataFolder(), "config.yml");
        try {
            new org.bukkit.configuration.file.YamlConfiguration().load(f);
        } catch (org.bukkit.configuration.InvalidConfigurationException e) {
            String m = String.valueOf(e.getMessage());
            java.util.regex.Matcher lm = Pattern.compile("line (\\d+), column (\\d+)").matcher(m);
            String where = lm.find() ? " near line " + lm.group(1) + ", column " + lm.group(2) : "";
            String first = m.split("\n")[0];
            out.add("config.yml is BROKEN" + where + " (" + first + "), so the server ignores the whole file. Fix that line (a stray word, a missing quote or colon, tabs instead of spaces), save, then /discord.");
            return out;
        } catch (Exception e) {
            out.add("Couldn't read config.yml: " + e.getMessage());
            return out;
        }
        if (!enabled) out.add("discord.enabled is false.");
        for (String[] k : new String[][]{{"discord.logs-webhook-url", logs.url}}) {
            String u = k[1] == null ? "" : k[1].trim();
            if (u.isEmpty()) { out.add(k[0] + " is empty."); continue; }
            if (!u.startsWith("https://")) {
                int cut = u.indexOf("/webhooks/");
                String shown = cut > 0 ? u.substring(0, cut + 10) + "..." : u.substring(0, Math.min(u.length(), 12)) + "...";
                out.add(k[0] + " doesn't start with https:// (it starts \"" + shown + "\"). Check for typos.");
            }
        }
        return out;
    }

    /** 1.6.17: why the staff logs (TNT, whispers, grief, x-ray, alerts) aren't being sent, or null when they are. */
    String logsWarning() {
        if (!enabled) return null;
        String u = logs.url == null ? "" : logs.url.trim();
        if (u.isEmpty())
            return "Discord: discord.logs-webhook-url is EMPTY, so the staff logs (TNT, whispers, grief, x-ray, alerts, reports) go nowhere. "
                    + "Put your staff channel's webhook URL in plugins/FaultlineIndex/config.yml under discord: logs-webhook-url: \"...\", then /discord test.";
        if (lastCode == 401 || lastCode == 403 || lastCode == 404)
            return "Discord: the staff logs webhook answered " + lastCode + " (deleted or wrong URL). Make a new webhook in the channel, paste it in discord.logs-webhook-url, then /discord test.";
        if (u.isEmpty() && pub.on())
            return "Discord: discord.logs-webhook-url is EMPTY, so TNT, whispers, grief, x-ray and Watch alerts go nowhere (only chat/joins/deaths go to discord.webhook-url). "
                    + "Put your staff channel's webhook in discord.logs-webhook-url (and empty webhook-url if it's the same channel), then /discord.";
        if (!u.isEmpty() && !logs.on()) return "Discord: discord.logs-webhook-url isn't a valid https:// webhook URL (check for spaces or missing quotes).";
        return null;
    }

    /** Spaces, <angle brackets> Discord adds when copying, and an upper-case scheme are forgiven. */
    static boolean valid(String u) { return u != null && (u.startsWith("https://") || u.startsWith("http://127.0.0.1")); }

    static String cleanUrl(String u) {
        if (u == null) return "";
        u = u.trim();
        if (u.startsWith("<") && u.endsWith(">")) u = u.substring(1, u.length() - 1).trim();
        if (u.regionMatches(true, 0, "https://", 0, 8)) u = "https://" + u.substring(8);
        return u;
    }

    private static Set<String> lower(List<String> l) {
        Set<String> s = new HashSet<>();
        for (String x : l) s.add(x.toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
        return s;
    }

    boolean on() { return pub.on() || logs.on(); }

    // ---------------------------------------------------------------- posting

    /** A line for the public channel (and the logs, which mirror it). */
    void post(String text) { post(classify(text), text); }

    void post(Cat cat, String text) {
        text = unname(text);
        pub.add(cat, text);
        if (logMirror) logs.add(cat, text);
    }

    /** A line for the logs channel only (its time goes in the embed). */
    void log(String text) { log(classify(text), text); }

    void log(Cat cat, String text) { logs.add(cat, unname(text)); }

    /** The logs channel's webhook name (`discord.logs.username`). */
    private volatile String logsName = "Faultline Staff Logs";

    /**
     * The JSON body for a batch of log lines: one embed per category (in the order they first came), its lines stamped
     * `<t:sec:T>`. `content` (a role ping) and its allowed mentions are optional.
     */
    String embedsBody(List<Entry> lines, String content, String allowed) {
        java.util.LinkedHashMap<Cat, List<Entry>> by = new java.util.LinkedHashMap<>();
        for (Entry e : lines) by.computeIfAbsent(e.cat(), k -> new ArrayList<>()).add(e);
        StringBuilder embeds = new StringBuilder();
        for (var g : by.entrySet()) {
            Cat c = g.getKey();
            StringBuilder d = new StringBuilder();
            long last = 0;
            for (Entry e : g.getValue()) {
                String line = "<t:" + e.sec() + ":T> " + e.text();
                if (d.length() + line.length() + 1 > 4000) break;
                if (d.length() > 0) d.append('\n');
                d.append(line);
                last = Math.max(last, e.sec());
            }
            int n = g.getValue().size();
            if (embeds.length() > 0) embeds.append(',');
            embeds.append("{\"title\":").append(json(c.emoji + "  " + c.title + (n > 1 ? "  ·  " + n : "")))
                  .append(",\"color\":").append(c.color)
                  .append(",\"description\":").append(json(d.toString()))
                  .append(",\"footer\":{\"text\":").append(json("Faultline SMP · Staff Logs")).append('}')
                  .append(",\"timestamp\":").append(json(Instant.ofEpochSecond(last == 0 ? Instant.now().getEpochSecond() : last).toString()))
                  .append('}');
        }
        return "{\"username\":" + json(logsName) + (content != null && !content.isEmpty() ? ",\"content\":" + json(content) : "")
                + ",\"allowed_mentions\":" + (allowed == null ? "{\"parse\":[]}" : allowed) + ",\"embeds\":[" + embeds + "]}";
    }

    /** One embed with fields ({name, value, inline "1"}), for alerts, reports and the test. */
    String cardBody(String title, String description, int color, List<String[]> fields, String content, String allowed) {
        StringBuilder f = new StringBuilder();
        if (fields != null) for (String[] x : fields) {
            if (x[1] == null || x[1].isEmpty()) continue;
            if (f.length() > 0) f.append(',');
            String v = x[1].length() > 1000 ? x[1].substring(0, 1000) : x[1];
            f.append("{\"name\":").append(json(x[0])).append(",\"value\":").append(json(v)).append(",\"inline\":").append(x.length > 2 ? "true" : "false").append('}');
        }
        String desc = description == null ? "" : description.length() > 3900 ? description.substring(0, 3900) : description;
        return "{\"username\":" + json(logsName) + (content != null && !content.isEmpty() ? ",\"content\":" + json(content) : "")
                + ",\"allowed_mentions\":" + (allowed == null ? "{\"parse\":[]}" : allowed)
                + ",\"embeds\":[{\"title\":" + json(title) + ",\"color\":" + color + ",\"description\":" + json(desc)
                + ",\"fields\":[" + f + "],\"footer\":{\"text\":" + json("Faultline SMP · Staff Logs") + "}"
                + ",\"timestamp\":" + json(Instant.now().toString()) + "}]}";
    }

    /** Names of SHROUDED outlaws (FaultlineItems /shroud sets the "faultline_shrouded" metadata), refreshed every second on
     *  the main thread so async chat can read it. Every Discord line has their name replaced with ???. */
    private static volatile List<Pattern> shroudedNames = List.of();

    static boolean shrouded(Player p) {
        for (var v : p.getMetadata("faultline_shrouded")) if (v.asBoolean()) return true;
        return false;
    }

    static void refreshShrouded() {
        List<Pattern> l = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) if (shrouded(p)) {
            l.add(namePattern(p.getName()));
            if (!esc(p.getName()).equals(p.getName())) l.add(namePattern(esc(p.getName()))); // markdown-escaped (_ -> \_)
        }
        shroudedNames = l;
    }

    static Pattern namePattern(String name) { return Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])"); }

    static String unname(String text) {
        List<Pattern> l = shroudedNames;
        if (text == null || l.isEmpty()) return text;
        for (Pattern p : l) text = p.matcher(text).replaceAll("???");
        return text;
    }

    /** Discord shows {@code <t:..:f>} in each reader's own time zone; the UTC text stays readable in a copy-paste. */
    static String stamp() {
        Instant now = Instant.now();
        return "<t:" + now.getEpochSecond() + ":f> (" + UTC.format(now) + ")";
    }

    int queued() { return pub.size(); }

    String status() {
        String sg = suggestUrl != null && (suggestUrl.startsWith("https://") || suggestUrl.startsWith("http://127.0.0.1")) ? "own channel"
                : pub.on() ? "public channel" : logs.on() ? "logs channel" : "off";
        String last = lastCode < 0 ? "nothing sent yet" : lastCode == 0 ? "last send FAILED (no connection)"
                : "last answer " + lastCode + (lastCode >= 200 && lastCode < 300 ? " ok" : " ERROR") + " " + ((System.currentTimeMillis() - lastAt) / 1000) + " s ago";
        return "staff logs " + (logs.on() ? "on (" + logs.size() + " queued, from " + logsFrom + ", " + last + ")" : "OFF") + ", suggestions " + sg;
    }

    // ---------------------------------------------------------------- public

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBroadcast(BroadcastMessageEvent e) {
        if (!on()) return;
        String text = plain(e.message());
        if (text.isEmpty()) return;
        for (Pattern p : patterns) if (p.matcher(text).find()) { post(Cat.SERVER, "📢 " + esc(text)); return; }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        if (!chat || !on()) return;
        String msg = plain(e.message());
        if (msg.isEmpty()) return;
        post(Cat.CHAT, "**" + esc(e.getPlayer().getName()) + "**: " + esc(msg)); // unname() turns a shrouded outlaw's name into ???
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        String w = e.getPlayer().isOp() ? logsWarning() : null;
        if (w != null) Bukkit.getScheduler().runTaskLater(index, () -> e.getPlayer().sendMessage(ChatColor.RED + "[Faultline] " + w), 60L);
        if (!joins || !on() || vanished(e.getPlayer()) || shrouded(e.getPlayer())) return;
        post(Cat.JOIN, "➕ **" + esc(e.getPlayer().getName()) + "** joined (" + visible(null) + " online)");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        if (!joins || !on() || vanished(e.getPlayer()) || shrouded(e.getPlayer())) return;
        post(Cat.JOIN, "➖ **" + esc(e.getPlayer().getName()) + "** left (" + visible(e.getPlayer()) + " online)");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent e) {
        if (!deaths || !on() || shrouded(e.getEntity())) return;
        Component dm = e.deathMessage();
        String text = dm == null ? "" : plain(dm);
        if (text.isEmpty()) text = e.getEntity().getName() + " died";
        Player killer = e.getEntity().getKiller();
        post(killer != null && killer != e.getEntity() ? Cat.PVP : Cat.DEATH, (killer != null && killer != e.getEntity() ? "⚔️ " : "💀 ") + esc(text) + " · " + where(e.getEntity().getLocation()));
        if (killer != null && killer != e.getEntity()) {
            Location l = e.getEntity().getLocation();
            ItemStack w = killer.getInventory().getItemInMainHand();
            log(Cat.PVP, "🗡️ **" + esc(killer.getName()) + "** (" + (int) Math.ceil(killer.getHealth()) + "❤) killed **" + esc(e.getEntity().getName()) + "** with "
                    + (w == null || w.getType().isAir() ? "their fists" : pretty(w.getType())) + " at " + where(l));
        }
    }

    // ---------------------------------------------------------------- logs

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!logTnt || !logs.on() || !blocks.contains(e.getBlockPlaced().getType())) return;
        log(Cat.EXPLOSIVE, "🧨 **" + esc(e.getPlayer().getName()) + "** placed " + pretty(e.getBlockPlaced().getType()) + " at " + where(e.getBlockPlaced().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceEntity(EntityPlaceEvent e) {
        if (!logTnt || !logs.on() || e.getPlayer() == null) return;
        Material as = switch (e.getEntity().getType().name()) {
            case "TNT_MINECART" -> Material.TNT_MINECART;
            case "END_CRYSTAL" -> Material.END_CRYSTAL;
            default -> null;
        };
        if (as == null || !blocks.contains(as)) return;
        log(Cat.EXPLOSIVE, "🧨 **" + esc(e.getPlayer().getName()) + "** placed " + pretty(as) + " at " + where(e.getEntity().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPrime(TNTPrimeEvent e) {
        if (!logTnt || !logs.on() || !blocks.contains(Material.TNT)) return;
        Entity by = e.getPrimingEntity();
        if (by instanceof Projectile pr && pr.getShooter() instanceof Player shooter) by = shooter;
        if (!(by instanceof Player p)) return;
        log(Cat.EXPLOSIVE, "🔥 **" + esc(p.getName()) + "** lit TNT at " + where(e.getBlock().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!logs.on()) return;
        String line = e.getMessage().startsWith("/") ? e.getMessage().substring(1) : e.getMessage();
        String label = label(line);
        if (label.isEmpty() || ignored.contains(label)) return;
        Player p = e.getPlayer();
        if (whispers.contains(label)) {
            if (logWhispers) log(Cat.WHISPER, whisper(p.getName(), label, line));
            return;
        }
        if (travel.contains(label)) { log(Cat.TRAVEL, "🧭 **" + esc(p.getName()) + "** ran `/" + code(line) + "` at " + where(p.getLocation())); return; }
        if (logAll || (logAdmin && admin(p))) log(Cat.COMMAND, "🛠️ **" + esc(p.getName()) + "** ran `/" + code(line) + "`");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsole(ServerCommandEvent e) {
        if (!logConsole || !logs.on()) return;
        CommandSender s = e.getSender();
        // the console and RCON (a panel, a remote tool); never command blocks / command minecarts (they'd flood it)
        if (s instanceof org.bukkit.command.BlockCommandSender || s instanceof org.bukkit.entity.minecart.CommandMinecart) return;
        if (!(s instanceof ConsoleCommandSender) && !(s instanceof org.bukkit.command.RemoteConsoleCommandSender)) return;
        String line = e.getCommand().startsWith("/") ? e.getCommand().substring(1) : e.getCommand();
        String label = label(line);
        if (label.isEmpty() || ignored.contains(label)) return;
        log(Cat.CONSOLE, "🖥️ " + (s instanceof org.bukkit.command.RemoteConsoleCommandSender ? "RCON" : "CONSOLE") + " ran `/" + code(line) + "`");
    }

    /** Replies (/r) go to whoever they last whispered with: remembered here so the log can name them. */
    private final java.util.Map<String, String> lastWhisper = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Set<String> REPLY = Set.of("r", "reply", "er", "ereply");

    /** "💬 Alice → Bob: hi there" (who to whom, what), from a whisper command line. */
    String whisper(String from, String label, String line) {
        String[] a = line.trim().split("\\s+", 3);
        String to, msg;
        if (REPLY.contains(label)) {
            to = lastWhisper.getOrDefault(from.toLowerCase(Locale.ROOT), "(their last whisper)");
            msg = line.trim().contains(" ") ? line.trim().substring(line.trim().indexOf(' ') + 1) : "";
        } else if (label.equals("teammsg") || label.equals("tm")) {
            to = "their team";
            msg = line.trim().contains(" ") ? line.trim().substring(line.trim().indexOf(' ') + 1) : "";
        } else {
            to = a.length > 1 ? a[1] : "?";
            msg = a.length > 2 ? a[2] : "";
            lastWhisper.put(from.toLowerCase(Locale.ROOT), to);
            lastWhisper.put(to.toLowerCase(Locale.ROOT), from);
        }
        return "💬 **" + esc(from) + "** → **" + esc(to) + "**: " + esc(msg);
    }

    /** Vanished staff (FaultlineItems /vanish, EssentialsX, SuperVanish all set this metadata). */
    static boolean vanished(Player p) {
        for (var v : p.getMetadata("vanished")) if (v.asBoolean()) return true;
        return false;
    }

    /**
     * A player report: its own message straight to the logs channel (not batched), pinging discord.logs.report-role
     * when set (the only mention this bridge ever allows). Returns false when the logs channel is off.
     */
    boolean report(String text) {
        if (!logs.on()) return false;
        String role = index.getConfig().getString("discord.logs.report-role", "");
        boolean ping = role != null && role.matches("\\d{5,25}");
        String allowed = ping ? "{\"roles\":[\"" + role + "\"]}" : "{\"parse\":[]}";
        String body = cardBody("🚩  Player Report", unname(text), 0xF39C12, null, ping ? "<@&" + role + ">" : null, allowed);
        String url = logs.url;
        Bukkit.getScheduler().runTaskAsynchronously(index, () -> sendRaw(url, body));
        return true;
    }

    private volatile long lastAlertPing;

    /**
     * A Watch ALERT (1.6.15: x-ray, reach, killaura, fly, nuker, illegal items, banned alts...): its own message in the
     * logs channel straight away, pinging discord.logs.alert-role when set, at most one ping a minute (later alerts in
     * that minute are posted without the ping). Returns false when the logs channel is off.
     */
    boolean alert(String text) {
        if (!logs.on()) return false;
        String role = index.getConfig().getString("discord.logs.alert-role", "");
        long now = System.currentTimeMillis();
        boolean ping = role != null && role.matches("\\d{5,25}") && now - lastAlertPing > 60000;
        if (ping) lastAlertPing = now;
        String allowed = ping ? "{\"roles\":[\"" + role + "\"]}" : "{\"parse\":[]}";
        String t = unname(text).replaceFirst("^🚨\\s*", "");
        String body = cardBody("🚨  Watch Alert", t, Cat.ALERT.color, null, ping ? "<@&" + role + ">" : null, allowed);
        String url = logs.url;
        Bukkit.getScheduler().runTaskAsynchronously(index, () -> sendRaw(url, body));
        return true;
    }

    /**
     * 1.6.20: an embed (the daily stats) to the public channel, or the logs channel when there's none. Fields are
     * {name, value} pairs. False = nowhere to post.
     */
    boolean embed(String title, List<String[]> fields, int color) {
        String url = pub.on() ? pub.url : logs.on() ? logs.url : null;
        if (!enabled || url == null) return false;
        StringBuilder f = new StringBuilder();
        for (String[] x : fields) {
            if (f.length() > 0) f.append(',');
            String v = x[1].length() > 1000 ? x[1].substring(0, 1000) : x[1];
            f.append("{\"name\":").append(json(x[0])).append(",\"value\":").append(json(v)).append(",\"inline\":false}");
        }
        String body = "{\"username\":" + json(username) + ",\"allowed_mentions\":{\"parse\":[]},\"embeds\":[{\"title\":" + json(title)
                + ",\"color\":" + color + ",\"fields\":[" + f + "],\"timestamp\":" + json(Instant.now().toString()) + "}]}";
        Bukkit.getScheduler().runTaskAsynchronously(index, () -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 300) index.getLogger().warning("Discord daily stats answered " + res.statusCode() + ": " + res.body());
            } catch (Exception ex) { index.getLogger().warning("Discord daily stats failed: " + ex.getMessage()); }
        });
        return true;
    }

    /** Where /suggest posts: its own webhook, else the public channel (null = nowhere). */
    String suggestTarget() {
        if (!enabled) return null;
        String u = suggestUrl;
        if (u != null && (u.startsWith("https://") || u.startsWith("http://127.0.0.1"))) return u;
        if (pub.on()) return pub.url;
        return logs.on() ? logs.url : null; // 1.6.16: one-channel setups (only the logs webhook) still get suggestions
    }

    /** A /suggest as its own embed (number, text, who, their head), so people can react to vote on it. */
    boolean suggest(int n, String player, String text) {
        String url = suggestTarget();
        if (url == null) return false;
        String head = "https://mc-heads.net/avatar/" + player.replaceAll("[^A-Za-z0-9_]", "") + "/64";
        String body = "{\"username\":" + json(username) + ",\"allowed_mentions\":{\"parse\":[]},\"embeds\":[{"
                + "\"title\":" + json("💡 Suggestion #" + n) + ",\"description\":" + json(esc(text))
                + ",\"color\":16761095,\"author\":{\"name\":" + json(player) + ",\"icon_url\":" + json(head) + "}"
                + ",\"footer\":{\"text\":\"/suggest in game · react to vote\"}"
                + ",\"timestamp\":" + json(java.time.Instant.now().toString()) + "}]}";
        Bukkit.getScheduler().runTaskAsynchronously(index, () -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 300) index.getLogger().warning("Discord suggestion answered " + res.statusCode() + ": " + res.body());
            } catch (Exception ex) { index.getLogger().warning("Discord suggestion failed: " + ex.getMessage()); }
        });
        return true;
    }

    /** /discord test: one message straight to the logs webhook; the answer goes back to whoever asked. */
    void test(String msg, org.bukkit.command.CommandSender to) {
        if (!logs.on()) { to.sendMessage(ChatColor.RED + "The staff logs channel is off: " + (enabled ? logsWarning() : "discord.enabled is false.")); return; }
        String url = logs.url;
        String body = cardBody("✅  Staff Logs Test", esc(msg), 0x57F287, List.of(new String[]{"Sent by", esc(to.getName()), "1"},
                new String[]{"Online", String.valueOf(visible(null)), "1"}, new String[]{"Categories", String.valueOf(Cat.values().length), "1"}), null, null);
        Bukkit.getScheduler().runTaskAsynchronously(index, () -> {
            int code = sendBody(url, body, 10);
            lastCode = code; lastAt = System.currentTimeMillis();
            String answer = lastBody;
            Bukkit.getScheduler().runTask(index, () -> {
                if (code >= 200 && code < 300) to.sendMessage(ChatColor.GREEN + "Discord got it (" + code + "). Check the staff logs channel.");
                else if (code == 0) to.sendMessage(ChatColor.RED + "Couldn't reach Discord at all (network / firewall / DNS on the server). See the console.");
                else if (code == 401 || code == 403 || code == 404) to.sendMessage(ChatColor.RED + "Discord answered " + code + ": that webhook was deleted or the URL is wrong. Make a new webhook in the channel and paste it in discord.logs-webhook-url.");
                else to.sendMessage(ChatColor.RED + "Discord answered " + code + answer);
            });
        });
    }

    private void sendRaw(String url, String body) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            lastCode = res.statusCode(); lastAt = System.currentTimeMillis();
            if (res.statusCode() >= 300) index.getLogger().warning("Discord report/alert answered " + res.statusCode());
        } catch (Exception ex) { index.getLogger().warning("Discord report failed: " + ex.getMessage()); }
    }

    /** Players online that everyone can see (vanished staff don't count), leaving one out. */
    static int visible(Player leaving) {
        int n = 0;
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(leaving) && !vanished(o) && !shrouded(o)) n++;
        return n;
    }

    static boolean admin(Player p) { return p.isOp() || p.hasPermission("faultlineindex.logged"); }

    /** The command's name, lowercase, without a namespace ("minecraft:msg" = "msg"). */
    static String label(String line) {
        String l = line.trim();
        int sp = l.indexOf(' ');
        if (sp >= 0) l = l.substring(0, sp);
        int colon = l.indexOf(':');
        if (colon >= 0) l = l.substring(colon + 1);
        return l.toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------- server

    /** Posted straight away (the scheduler won't run again during shutdown). */
    void serverStopping() {
        String text = "🔴 The server is stopping.";
        for (Channel c : List.of(pub, logs)) {
            if (!c.on()) continue;
            List<Entry> rest = new ArrayList<>();
            synchronized (c.queue) { rest.addAll(c.queue); c.queue.clear(); }
            rest.add(new Entry(Cat.SERVER, text, Instant.now().getEpochSecond()));
            if (c == logs) {
                while (rest.size() > 40) rest.remove(0); // keep the newest (one message)
                sendBody(c.url, embedsBody(rest, null, null), 3);
            } else {
                List<String> t = new ArrayList<>(); for (Entry e : rest) t.add(e.text());
                String all = String.join("\n", t);
                send(c.url, all.length() > 1900 ? all.substring(all.length() - 1900) : all, 3);
            }
        }
    }

    void serverStarted() {
        post(Cat.SERVER, "🟢 The server is online (" + Bukkit.getVersion().replaceAll(".*MC: ", "MC ").replace(")", "") + ").");
    }

    // ---------------------------------------------------------------- helpers

    static String plain(Component c) {
        return ChatColor.stripColor(PlainTextComponentSerializer.plainText().serialize(c)).trim();
    }

    /** Markdown-escaped: a player can't bold, strike, spoiler or quote their way around the format. */
    static String esc(String s) {
        StringBuilder b = new StringBuilder(s.length() + 8);
        for (char c : s.toCharArray()) {
            if ("\\*_~`|>#[]".indexOf(c) >= 0) b.append('\\');
            if (c == '\n' || c == '\r') { b.append(' '); continue; }
            b.append(c);
        }
        return b.toString();
    }

    /** Inside a `code span`: backticks would end it. */
    static String code(String s) { return s.replace('`', '\'').replace('\n', ' '); }

    static String where(Location l) {
        return (l.getWorld() == null ? "?" : l.getWorld().getName()) + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
    }

    static String pretty(Material m) {
        String s = m.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        return s.startsWith("tnt") ? "TNT" + s.substring(3) : s;
    }

    /** Sends one message; returns the HTTP code (0 = failed to send). */
    private int send(String url, String content, int timeoutSeconds) {
        return sendBody(url, "{\"username\":" + json(username) + ",\"content\":" + json(content) + ",\"allowed_mentions\":{\"parse\":[]}}", timeoutSeconds);
    }

    /** POSTs a JSON body; returns the HTTP code (0 = failed to send). */
    private int sendBody(String url, String body, int timeoutSeconds) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 429) {
                long wait = 2000;
                try { wait = (long) (Double.parseDouble(res.headers().firstValue("Retry-After").orElse("2")) * 1000); } catch (RuntimeException ignored) { }
                retryAfter = Math.max(500, Math.min(60000, wait));
            }
            String b = res.body() == null ? "" : res.body();
            lastBody = b.isEmpty() ? "" : ": " + (b.length() > 200 ? b.substring(0, 200) : b);
            return res.statusCode();
        } catch (Exception ex) {
            if (url.equals(logs.url)) { lastCode = 0; lastAt = System.currentTimeMillis(); }
            if (System.currentTimeMillis() - pub.warned > 60000) {
                pub.warned = System.currentTimeMillis();
                index.getLogger().warning("Discord webhook failed: " + ex.getClass().getSimpleName() + " " + ex.getMessage());
            }
            return 0;
        }
    }

    static String json(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> { }
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }
}
