package net.faultlinesmp.index;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 2.0: the Watch's client checks (config watch.client / esp / exploits / ...). Everything goes through Watch.record /
 * Watch.violation, so it lands in the watch log file, /watch log and the Discord staff logs (ALERTs also ping staff).
 *  - HACK CLIENTS: the client brand and the plugin channels it registers, matched against known hacked clients / x-ray /
 *    ESP / freecam mods, plus a "vanilla" brand that registers modded channels (a spoofed brand).
 *  - ESP: following a player hidden behind blocks with the crosshair for seconds on end (vanilla can't see them).
 *  - THROUGH WALLS: opening a container / pressing a block whose way from the eyes is blocked (chest ESP + ghost hand),
 *    and block interaction reach.
 *  - MOVEMENT HACKS: timer (too many movement packets a second), ground spoof (says it's on the ground in mid air =
 *    NoFall), Jesus (standing on water), blink (a jump of many blocks in one move).
 *  - FAST BREAK (blocks broken far quicker than the game allows) and AUTOCLICKER (swings a second).
 *  - EXPLOITS (also cancelled): book bombs, huge signs, oversized creative items, too-long anvil names, command floods.
 * Nothing kicks or bans: staff look at the log. Bedrock and exempt players are skipped like the other checks.
 */
final class ClientWatch implements Listener {

    static final String DEFAULT_HACKS = "(?i)(wurst|meteor[-_ ]?client|meteordevelopment|liquid ?bounce|aristois|impact ?client|rusher ?hack"
            + "|inertia|sigma ?(client|jello)?|novoline|vape|raven ?(b\\+|bs|xd)?|bleach ?hack|thunder ?hack|boze|lambda|kami ?blue|salhack|phobos"
            + "|konas|future ?client|futureclient|ares ?client|pyro ?client|w\\+|wolfram|huzuni|nodus|kilo ?client|lunar ?hack|exhibition|rise ?client"
            + "|astolfo|drip ?lite|entropy|tenacity|augustus|zeroday|nightx|bloomware|coffee ?client|catalyst ?client|hypnotic|shoreline|forgehax"
            + "|xaero ?plus|xaeroplus|baritone|sodium ?xray|advanced ?xray|xray|x-ray|chest ?esp|player ?esp|tracers|kill ?aura|freecam|seedcracker"
            + "|nofall|auto ?crystal|crystal ?aura|anchor ?aura|ghost ?client|clicker)";
    static final String MODDED_CHANNELS = "(?i)^(fabric|fabric-[a-z-]+|forge|fml|c|neoforge|quilt|minecraft:register)";

    private final FaultlineIndex index;
    private final Watch watch;
    private final Map<UUID, Set<String>> channels = new HashMap<>();
    private final Map<UUID, String> brands = new HashMap<>();
    private final Set<String> reported = new LinkedHashSet<>();
    private final Map<UUID, State> states = new HashMap<>();
    private Pattern hacks;

    /** Per-player counters for the per-tick / per-second checks. */
    static final class State {
        int moves, timerRun, swings, cpsRun, groundSpoof, jesus, sample;
        long second, lastDig, lastSwingSecond;
        Location lastLook;
        final Map<UUID, Long> seen = new HashMap<>();          // target -> last time they had a clear line to them
        final Map<UUID, Vector> lastDir = new HashMap<>();     // target -> direction to them at the last sample
        final Map<UUID, Deque<Long>> hiddenFollow = new HashMap<>();
        final Deque<Long> commands = new ArrayDeque<>();
        Block digging; long digStart; int digExpected;
    }

    ClientWatch(FaultlineIndex index, Watch watch) {
        this.index = index;
        this.watch = watch;
        reload();
        Bukkit.getScheduler().runTaskTimer(index, this::espTick, 40L, 5L);
        Bukkit.getScheduler().runTaskTimer(index, this::second, 20L, 20L);
    }

    void reload() {
        String s = cfg().getString("hack-clients.pattern", DEFAULT_HACKS);
        try { hacks = Pattern.compile(s == null || s.isBlank() ? DEFAULT_HACKS : s); }
        catch (RuntimeException e) { index.getLogger().warning("[Watch] bad watch.hack-clients.pattern, using the default: " + e.getMessage()); hacks = Pattern.compile(DEFAULT_HACKS); }
    }

    private ConfigurationSection cfg() {
        ConfigurationSection c = watch.cfg();
        return c != null ? c : index.getConfig().createSection("watch");
    }

    private boolean on(String what) { return watch.enabled(what); }

    private State st(Player p) { return states.computeIfAbsent(p.getUniqueId(), k -> new State()); }

    // ---------------------------------------------------------------- hacked clients

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        UUID u = p.getUniqueId();
        // the brand and channels arrive during / just after the login
        for (long d : new long[] {40L, 200L}) Bukkit.getScheduler().runTaskLater(index, () -> { if (p.isOnline()) checkClient(p); }, d);
        states.remove(u);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChannel(PlayerRegisterChannelEvent e) {
        Player p = e.getPlayer();
        channels.computeIfAbsent(p.getUniqueId(), k -> new LinkedHashSet<>()).add(e.getChannel());
        if (p.isOnline() && p.getTicksLived() > 60) Bukkit.getScheduler().runTask(index, () -> checkClient(p));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID u = e.getPlayer().getUniqueId();
        channels.remove(u);
        brands.remove(u);
        states.remove(u);
        for (State s : states.values()) { s.seen.remove(u); s.lastDir.remove(u); s.hiddenFollow.remove(u); }
        reported.removeIf(k -> k.startsWith(u + "|"));
    }

    String brand(Player p) {
        try { String b = p.getClientBrandName(); if (b != null) brands.put(p.getUniqueId(), b); return b; }
        catch (RuntimeException | LinkageError e) { return brands.get(p.getUniqueId()); }
    }

    Set<String> channels(Player p) {
        Set<String> out = new LinkedHashSet<>(channels.getOrDefault(p.getUniqueId(), Set.of()));
        try { out.addAll(p.getListeningPluginChannels()); } catch (RuntimeException | LinkageError ignored) { }
        return out;
    }

    void checkClient(Player p) {
        if (!on("hack-clients") || Edition.bedrock(p) || p.hasPermission("faultlineindex.watch.exempt")) return;
        String brand = brand(p);
        Set<String> chans = channels(p);
        List<String> hits = new ArrayList<>();
        if (brand != null && hacks.matcher(brand).find()) hits.add("brand \"" + brand + "\"");
        for (String c : chans) {
            String ns = c.contains(":") ? c.substring(0, c.indexOf(':')) : c;
            if (ns.equals("minecraft")) continue;
            if (hacks.matcher(ns).find() || hacks.matcher(c).find()) hits.add("channel " + c);
        }
        UUID u = p.getUniqueId();
        if (!hits.isEmpty() && reported.add(u + "|hack|" + String.join(",", hits)))
            watch.record(p, "hack-client", Watch.Sev.ALERT, "💀 **HACKED / CHEAT CLIENT?** " + Watch.b(p.getName()) + " joined with " + String.join(", ", hits)
                    + " (brand " + (brand == null ? "unknown" : "\"" + Discord.esc(brand) + "\"") + ")");
        // a client that calls itself vanilla but talks modded channels hides what it is
        if (brand != null && brand.equalsIgnoreCase("vanilla") && cfg().getBoolean("hack-clients.spoofed-brand", true)) {
            Pattern modded = Pattern.compile(MODDED_CHANNELS);
            List<String> m = new ArrayList<>();
            for (String c : chans) if (modded.matcher(c).find() && !c.startsWith("minecraft:")) m.add(c);
            if (!m.isEmpty() && reported.add(u + "|spoof"))
                watch.record(p, "spoofed-brand", Watch.Sev.LOG, "🎭 " + Watch.b(p.getName()) + " says their game is **vanilla** but it uses modded channels: "
                        + String.join(", ", m.subList(0, Math.min(6, m.size()))) + " (a hidden mod loader / client)");
        }
        if (cfg().getBoolean("hack-clients.log-every-client", true) && brand != null && reported.add(u + "|brand"))
            watch.record(p, "client", Watch.Sev.INFO, Watch.b(p.getName()) + " plays on \"" + Discord.esc(brand) + "\"" + (chans.isEmpty() ? "" : " with " + chans.size() + " channels: "
                    + String.join(", ", new ArrayList<>(chans).subList(0, Math.min(12, chans.size())))));
    }

    /** For /watch client <player>. */
    void show(CommandSender s, Player t) {
        String brand = brand(t);
        Set<String> chans = channels(t);
        s.sendMessage(ChatColor.GOLD + t.getName() + ChatColor.GRAY + " plays on " + ChatColor.WHITE + (brand == null ? "unknown" : brand)
                + (Edition.bedrock(t) ? ChatColor.AQUA + " (Bedrock)" : "") + ChatColor.GRAY + ", ping " + t.getPing());
        s.sendMessage(ChatColor.GRAY + "Channels (" + chans.size() + "): " + ChatColor.WHITE + (chans.isEmpty() ? "none" : String.join(", ", chans)));
        List<String> bad = new ArrayList<>();
        if (brand != null && hacks.matcher(brand).find()) bad.add(brand);
        for (String c : chans) if (hacks.matcher(c).find()) bad.add(c);
        s.sendMessage(bad.isEmpty() ? ChatColor.GREEN + "Nothing known to be a cheat client (a client that hides itself can't be seen this way)."
                : ChatColor.RED + "Matches cheat clients / mods: " + String.join(", ", bad));
    }

    // ---------------------------------------------------------------- ESP: following hidden players through walls

    private boolean tracking(Player p) {
        for (MetadataValue v : p.getMetadata("faultline_tracker")) if (System.currentTimeMillis() - v.asLong() < 3000) return true; // Items' trackers / radar
        return false;
    }

    private static boolean ghost(Player t) {
        return t.isDead() || t.getGameMode() == GameMode.SPECTATOR || t.hasMetadata("vanished") || t.isGlowing() || t.hasPotionEffect(PotionEffectType.GLOWING);
    }

    /** A clear line from the eyes to a spot (passable blocks and fluids don't stop it). */
    private static boolean clear(World w, Location eye, double x, double y, double z) {
        Vector d = new Vector(x - eye.getX(), y - eye.getY(), z - eye.getZ());
        double len = d.length();
        if (len < 0.01) return true;
        try {
            RayTraceResult r = w.rayTraceBlocks(eye, d.multiply(1 / len), len, FluidCollisionMode.NEVER, true);
            return r == null || r.getHitBlock() == null;
        } catch (RuntimeException | LinkageError e) { return true; }
    }

    private static boolean visible(Player p, Player t) {
        Location eye = p.getEyeLocation();
        BoundingBox b = t.getBoundingBox();
        World w = p.getWorld();
        return clear(w, eye, b.getCenterX(), b.getMaxY() - 0.2, b.getCenterZ()) || clear(w, eye, b.getCenterX(), b.getCenterY(), b.getCenterZ())
                || clear(w, eye, b.getCenterX(), b.getMinY() + 0.2, b.getCenterZ());
    }

    void espTick() {
        if (!on("esp")) return;
        long now = System.currentTimeMillis();
        double range = cfg().getDouble("esp.range", 48), minDist = cfg().getDouble("esp.min-distance", 6), maxAngle = cfg().getDouble("esp.max-angle", 7);
        int need = cfg().getInt("esp.follow-samples", 24); // samples are 4 a second: 24 = 6 s of following
        long window = (long) (cfg().getDouble("esp.window-seconds", 120) * 1000);
        double grace = cfg().getDouble("esp.grace-seconds", 3) * 1000;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!watch.judged(p) || p.isSleeping() || tracking(p)) continue;
            State s = st(p);
            Location eye = p.getEyeLocation();
            Vector look = eye.getDirection();
            Location prevLook = s.lastLook;
            s.lastLook = eye.clone();
            boolean turned = prevLook != null && prevLook.getWorld() == eye.getWorld() && Math.toDegrees(prevLook.getDirection().angle(look)) > 0.6;
            for (Player t : p.getWorld().getPlayers()) {
                if (t == p || ghost(t) || !p.canSee(t)) continue;
                Location tl = t.getLocation();
                double d2 = tl.distanceSquared(eye);
                if (d2 > range * range || d2 < minDist * minDist) continue;
                double dist = Math.sqrt(d2);
                UUID tu = t.getUniqueId();
                BoundingBox b = t.getBoundingBox();
                Vector to = new Vector(b.getCenterX() - eye.getX(), b.getCenterY() - eye.getY(), b.getCenterZ() - eye.getZ());
                Vector prevDir = s.lastDir.put(tu, to.clone().normalize());
                double ang = Math.toDegrees(look.angle(to));
                // the body is wider than the crosshair when they're close: allow half its width on top
                double allow = maxAngle + Math.toDegrees(Math.atan2(0.4, dist));
                // (lag: the cheap angle test first; the 3 ray traces only for someone near the crosshair)
                if (ang > allow * 3) continue;
                if (visible(p, t)) { s.seen.put(tu, now); continue; }
                // just went behind a wall: following where you last saw someone is normal
                if (now - s.seen.getOrDefault(tu, 0L) < grace) continue;
                if (ang > allow) continue;
                // following = the target moved across their view AND they turned with it (not staring at one wall spot)
                boolean moved = prevDir != null && Math.toDegrees(prevDir.angle(to)) > 0.8;
                if (!moved || !turned) continue;
                Deque<Long> d = s.hiddenFollow.computeIfAbsent(tu, k -> new ArrayDeque<>());
                d.add(now);
                while (!d.isEmpty() && now - d.peekFirst() > window) d.pollFirst();
                if (d.size() >= need) {
                    d.clear();
                    watch.violation(p, "esp", String.format(Locale.ROOT, "kept their crosshair on %s through blocks for %d s while they moved (%.0f blocks away, never in sight)",
                            t.getName(), need / 4, dist), cfg().getInt("esp.count", 2));
                }
            }
        }
    }

    // ---------------------------------------------------------------- per move / per second

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!on("movement") || !watch.judged(p)) return;
        State s = st(p);
        s.moves++;
        Location from = e.getFrom(), to = e.getTo();
        if (to == null || from.getWorld() != to.getWorld()) return;
        Watch.Mover m = watch.movers.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        boolean excused = p.isFlying() || p.getAllowFlight() || p.isGliding() || p.isRiptiding() || p.isInsideVehicle() || p.isDead() || p.isClimbing() || p.isSwimming()
                || (m != null && (now - m.lastVelocity < 2500 || now - m.lastTeleport < 2500)) || p.hasPotionEffect(PotionEffectType.LEVITATION);
        if (excused) { s.groundSpoof = 0; s.jesus = 0; return; }
        // blink: many blocks in one move packet (the server pulls them back, but it shows a hacked client)
        double jump = Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
        if (on("blink") && jump > cfg().getDouble("blink.blocks", 9.5))
            watch.violation(p, "blink", String.format(Locale.ROOT, "moved %.1f blocks in one move", jump), cfg().getInt("blink.count", 2));
        // ground spoof: the game says "on the ground" while nothing is under them (NoFall / packet fly)
        @SuppressWarnings("deprecation") boolean onGround = p.isOnGround();
        if (on("nofall") && onGround && to.getY() < from.getY() - 0.05 && watch.unsupported(p, to)) {
            if (++s.groundSpoof >= 4) {
                s.groundSpoof = 0;
                watch.violation(p, "nofall", "said they were on the ground while falling through the air (NoFall)", cfg().getInt("nofall.count", 3));
            }
        } else if (!onGround) s.groundSpoof = 0;
        // Jesus: standing on top of water / lava
        if (on("jesus") && onGround && to.getY() - Math.floor(to.getY()) < 0.13 && jump > 0.05) {
            World w = to.getWorld();
            boolean liquid = true;
            double[] off = {-0.3, 0.3};
            for (double ox : off) for (double oz : off) {
                Block under = w.getBlockAt((int) Math.floor(to.getX() + ox), (int) Math.floor(to.getY() - 0.1), (int) Math.floor(to.getZ() + oz));
                Material t = under.getType();
                if (!(t == Material.WATER || t == Material.LAVA) || under.getRelative(BlockFace.UP).getType() != Material.AIR) liquid = false;
            }
            if (liquid && !p.getNearbyEntities(1.2, 1.5, 1.2).stream().anyMatch(x -> !(x instanceof org.bukkit.entity.Item))) {
                if (++s.jesus >= 10) { s.jesus = 0; watch.violation(p, "jesus", "walked on top of the water", cfg().getInt("jesus.count", 3)); }
            } else s.jesus = 0;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwing(PlayerAnimationEvent e) {
        if (e.getAnimationType() != PlayerAnimationType.ARM_SWING) return;
        State s = st(e.getPlayer());
        if (System.currentTimeMillis() - s.lastDig < 1000) return; // mining swings every tick
        s.swings++;
    }

    void second() {
        long now = System.currentTimeMillis();
        int timerMax = cfg().getInt("timer.packets-per-second", 26), cpsMax = cfg().getInt("autoclicker.cps", 22);
        double tps = 20;
        try { tps = Math.min(20, Bukkit.getServer().getTPS()[0]); } catch (RuntimeException | LinkageError ignored) { }
        for (Player p : Bukkit.getOnlinePlayers()) {
            State s = st(p);
            int moves = s.moves, swings = s.swings;
            s.moves = 0; s.swings = 0;
            if (!watch.judged(p)) { s.timerRun = 0; s.cpsRun = 0; continue; }
            // timer: a hacked client speeds its own clock up and sends more than 20 movement packets a second
            // (only judged while the server keeps up: after a lag spike the queued packets arrive all at once)
            if (on("timer") && tps > 19.2 && p.getPing() < 400) {
                if (moves > timerMax) {
                    if (++s.timerRun >= cfg().getInt("timer.seconds", 4)) {
                        s.timerRun = 0;
                        watch.violation(p, "timer", moves + " movement packets a second (the game sends 20)", cfg().getInt("timer.count", 2));
                    }
                } else s.timerRun = 0;
            } else s.timerRun = 0;
            if (on("autoclicker") && swings > cpsMax) {
                if (++s.cpsRun >= cfg().getInt("autoclicker.seconds", 3)) {
                    s.cpsRun = 0;
                    watch.violation(p, "autoclicker", swings + " clicks a second for " + cfg().getInt("autoclicker.seconds", 3) + " s", cfg().getInt("autoclicker.count", 2));
                }
            } else s.cpsRun = 0;
            while (!s.commands.isEmpty() && now - s.commands.peekFirst() > 1000) s.commands.pollFirst();
        }
    }

    // ---------------------------------------------------------------- fast break

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDig(BlockDamageEvent e) {
        Player p = e.getPlayer();
        State s = st(p);
        s.lastDig = System.currentTimeMillis();
        if (e.getInstaBreak()) { s.digging = null; return; }
        s.digging = e.getBlock();
        s.digStart = Bukkit.getCurrentTick();
        int expected = 0;
        try {
            float speed = e.getBlock().getBreakSpeed(p); // progress a tick
            if (speed > 0) expected = (int) Math.ceil(1 / speed);
        } catch (RuntimeException | LinkageError ignored) { }
        s.digExpected = expected;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        State s = st(p);
        s.lastDig = System.currentTimeMillis();
        if (!on("fastbreak") || !watch.judged(p) || s.digging == null || !s.digging.equals(e.getBlock()) || s.digExpected < 6) return;
        int took = (int) (Bukkit.getCurrentTick() - s.digStart);
        s.digging = null;
        double share = cfg().getDouble("fastbreak.min-share", 0.6);
        if (took < s.digExpected * share - 2)
            watch.violation(p, "fastbreak", String.format(Locale.ROOT, "broke %s in %d ticks (the game needs %d)", Discord.pretty(e.getBlock().getType()), took, s.digExpected),
                    cfg().getInt("fastbreak.count", 4));
    }

    // ---------------------------------------------------------------- through walls + reach (ghost hand, chest ESP)

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        if (!on("through-walls") || !watch.judged(p)) return;
        Block b = e.getClickedBlock();
        Location eye = p.getEyeLocation();
        double dist = eye.distance(b.getLocation().add(0.5, 0.5, 0.5));
        double range = 4.5;
        try {
            var a = p.getAttribute(org.bukkit.attribute.Attribute.BLOCK_INTERACTION_RANGE);
            if (a != null) range = a.getValue();
        } catch (RuntimeException | LinkageError ignored) { }
        if (dist > range + cfg().getDouble("block-reach.tolerance", 1.6) + 0.87 && on("block-reach"))
            watch.violation(p, "block-reach", String.format(Locale.ROOT, "used %s %.1f blocks away (allowed %.1f)", Discord.pretty(b.getType()), dist, range), cfg().getInt("block-reach.count", 3));
        if (!(b.getState(false) instanceof Container) && !b.getType().name().contains("DOOR") && !b.getType().name().contains("LEVER") && !b.getType().name().contains("BUTTON"))
            return;
        // is any part of the block in sight? (a hacked "through walls" click opens a chest behind other blocks)
        World w = b.getWorld();
        double[][] spots = {{0.5, 0.5, 0.5}, {0.5, 0.95, 0.5}, {0.5, 0.05, 0.5}, {0.05, 0.5, 0.5}, {0.95, 0.5, 0.5}, {0.5, 0.5, 0.05}, {0.5, 0.5, 0.95}};
        for (double[] sp : spots) {
            double x = b.getX() + sp[0], y = b.getY() + sp[1], z = b.getZ() + sp[2];
            Vector d = new Vector(x - eye.getX(), y - eye.getY(), z - eye.getZ());
            double len = d.length();
            try {
                RayTraceResult r = w.rayTraceBlocks(eye, d.multiply(1 / len), len + 0.2, FluidCollisionMode.NEVER, true);
                if (r == null || r.getHitBlock() == null || r.getHitBlock().equals(b) || r.getHitBlock().getType() == b.getType()) return;
            } catch (RuntimeException | LinkageError ex) { return; }
        }
        watch.violation(p, "through-walls", "used " + Discord.pretty(b.getType()) + " with solid blocks between it and their eyes (ESP / ghost hand)",
                cfg().getInt("through-walls.count", 3));
    }

    // ---------------------------------------------------------------- exploits (cancelled + logged)

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBook(PlayerEditBookEvent e) {
        if (!on("exploits")) return;
        BookMeta m = e.getNewBookMeta();
        int pages = m.getPageCount(), longest = 0, total = 0;
        for (String pg : m.getPages()) { longest = Math.max(longest, pg.length()); total += pg.length(); }
        String title = m.getTitle();
        if (pages > 100 || longest > 1024 || total > 60000 || (title != null && title.length() > 32)) {
            e.setCancelled(true);
            watch.record(e.getPlayer(), "exploit", Watch.Sev.ALERT, "📕 **BOOK EXPLOIT?** " + Watch.b(e.getPlayer().getName()) + " tried to write a book with " + pages
                    + " pages (longest " + longest + " characters, " + total + " in all" + (title != null ? ", title " + title.length() : "") + "): blocked");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onSign(SignChangeEvent e) {
        if (!on("exploits")) return;
        int longest = 0;
        for (String l : e.getLines()) if (l != null) longest = Math.max(longest, l.length());
        if (longest > cfg().getInt("exploits.sign-line-max", 384)) {
            e.setCancelled(true);
            watch.record(e.getPlayer(), "exploit", Watch.Sev.ALERT, "🪧 **SIGN EXPLOIT?** " + Watch.b(e.getPlayer().getName()) + " sent a sign line of " + longest + " characters: blocked");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onAnvil(PrepareAnvilEvent e) {
        if (!on("exploits")) return;
        String name;
        try { name = e.getView().getRenameText(); } catch (RuntimeException | LinkageError ex) { return; }
        if (name != null && name.length() > 50 && e.getView().getPlayer() instanceof Player p) {
            e.setResult(null);
            watch.record(p, "exploit", Watch.Sev.LOG, "🔨 " + Watch.b(p.getName()) + " tried an anvil name of " + name.length() + " characters (the game allows 50): blocked");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCreativeItem(InventoryCreativeEvent e) {
        if (!on("exploits") || !(e.getWhoClicked() instanceof Player p)) return;
        ItemStack it = e.getCursor();
        if (it == null || it.getType().isAir()) return;
        int size;
        try { size = it.serializeAsBytes().length; } catch (RuntimeException | LinkageError ex) { size = Integer.MAX_VALUE; }
        if (size > cfg().getInt("exploits.max-item-bytes", 65536)) {
            e.setCancelled(true);
            watch.record(p, "exploit", Watch.Sev.ALERT, "💣 **CRASH ITEM?** " + Watch.b(p.getName()) + " tried to make a creative " + Discord.pretty(it.getType())
                    + (size == Integer.MAX_VALUE ? " the server can't even save" : " of " + (size / 1024) + " KB") + ": blocked");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!on("exploits")) return;
        Player p = e.getPlayer();
        State s = st(p);
        long now = System.currentTimeMillis();
        s.commands.add(now);
        while (!s.commands.isEmpty() && now - s.commands.peekFirst() > 1000) s.commands.pollFirst();
        int max = cfg().getInt("exploits.commands-per-second", 12);
        if (s.commands.size() > max && !p.hasPermission("faultlineindex.watch.exempt")) {
            e.setCancelled(true);
            if (s.commands.size() == max + 1)
                watch.record(p, "exploit", Watch.Sev.ALERT, "⚡ **COMMAND FLOOD?** " + Watch.b(p.getName()) + " sent over " + max + " commands in one second (spam / crash attempt): the rest blocked");
        }
        if (e.getMessage().length() > cfg().getInt("exploits.command-length-max", 2048)) {
            e.setCancelled(true);
            watch.record(p, "exploit", Watch.Sev.ALERT, "⚡ " + Watch.b(p.getName()) + " sent a command " + e.getMessage().length() + " characters long: blocked");
        }
    }
}
