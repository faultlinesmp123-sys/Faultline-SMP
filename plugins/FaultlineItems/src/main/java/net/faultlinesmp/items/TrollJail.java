package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.io.DataInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.zip.InflaterInputStream;

/**
 * THE TROLL JAIL (config troll-jail:, data troll_jail.yml, /trolljail, perm items.trolljail op).
 * Staff send a player to a sealed bedrock cell high over the main world (one cell per prisoner, `troll-jail.x/z`, spaced 16
 * apart, at `troll-jail.y` 480 or 14 under the build limit) where they stand locked in front of a SCREEN: two glow item frames with maps (128 x 256
 * pixels) playing the "I want a burger hehe" video at `troll-jail.fps` (20, max 20) on a loop, with its sound
 * (`faultline:trolljail.burger` in FaultlineSMP.zip, 20.3 s; played at the prisoner so anyone near the cell hears it too).
 * The video is ours: resources trolljail/video.bin ("FLTX", width, height, fps, frames, then every frame's map-palette bytes
 * XORed with the frame before, zlib), made by tools/trolljail_video.py from the owner's clip. Maps work for Bedrock too.
 * Jailed: adventure mode, can't move (can look around), can't use commands (but troll-jail.allowed-commands), drop items,
 * get hurt or teleport out. For `minutes` or until /trolljail release; they're put back where they were, in their old
 * game mode. Logging off doesn't help: they're back in the cell on join.
 */
final class TrollJail implements Listener, TabExecutor {

    static final String TAG = "faultline_trolljail";
    static final String SOUND = "faultline:trolljail.burger";
    static final double SOUND_SECONDS = 20.3;

    private final FaultlineItems plugin;
    private final File file;
    /** jailed uuid -> their stay */
    private final Map<UUID, Stay> jailed = new HashMap<>();

    static final class Stay {
        UUID id; String name, reason = "", by = "";
        long until; // ms, 0 = until released
        int slot;
        Location back; GameMode mode = GameMode.SURVIVAL;
        long startTick; long soundAt = -1;
    }

    private byte[][] frames;      // decoded frames (W*H bytes each), loaded off the main thread the first time
    private int W = 128, H = 256, srcFps = 20;
    private volatile boolean loading;
    private MapView top, bottom;
    private final Map<UUID, Integer> showing = new HashMap<>();
    private long tick;
    private boolean moving; // our own teleports

    TrollJail(FaultlineItems plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "troll_jail.yml");
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::sentences, 40L, 20L);
    }

    private double cfg(String k, double d) { return plugin.getConfig().getDouble("troll-jail." + k, d); }

    // ================================================================= the video

    private void loadVideo() {
        if (frames != null || loading) return;
        loading = true;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try (InputStream raw = plugin.getResource("trolljail/video.bin")) {
                if (raw == null) throw new IllegalStateException("trolljail/video.bin missing from the jar");
                DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw));
                byte[] magic = new byte[4]; in.readFully(magic);
                int w = in.readUnsignedShort(), h = in.readUnsignedShort(), fps = in.readUnsignedShort(), n = in.readUnsignedShort();
                DataInputStream z = new DataInputStream(new java.io.BufferedInputStream(new InflaterInputStream(in), 65536));
                byte[][] f = new byte[n][];
                for (int i = 0; i < n; i++) {
                    byte[] cur = new byte[w * h];
                    z.readFully(cur);
                    if (i > 0) { byte[] prev = f[i - 1]; for (int k = 0; k < cur.length; k++) cur[k] ^= prev[k]; }
                    f[i] = cur;
                }
                int fw = w, fh = h, ff = fps;
                Bukkit.getScheduler().runTask(plugin, () -> { W = fw; H = fh; srcFps = ff; frames = f; loading = false;
                    plugin.getLogger().info("[TrollJail] video loaded: " + f.length + " frames"); });
            } catch (Exception e) {
                plugin.getLogger().warning("[TrollJail] couldn't load the video: " + e);
                Bukkit.getScheduler().runTask(plugin, () -> loading = false);
            }
        });
    }

    /** The two screen maps (ids kept in troll_jail.yml so the world doesn't fill up with new maps). */
    private void maps(World w) {
        if (top != null && bottom != null) return;
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        top = mapById(y.getInt("maps.top", -1), w);
        bottom = mapById(y.getInt("maps.bottom", -1), w);
        top.getRenderers().forEach(top::removeRenderer);
        bottom.getRenderers().forEach(bottom::removeRenderer);
        top.addRenderer(new Screen(0));
        bottom.addRenderer(new Screen(128));
        for (MapView v : List.of(top, bottom)) {
            try { v.setTrackingPosition(false); v.setUnlimitedTracking(false); v.setLocked(true); } catch (RuntimeException ignored) { }
            try { v.setScale(MapView.Scale.CLOSEST); } catch (RuntimeException ignored) { }
        }
        save();
    }

    @SuppressWarnings("deprecation")
    private static MapView mapById(int id, World w) {
        MapView v = id >= 0 ? Bukkit.getMap(id) : null;
        return v != null ? v : Bukkit.createMap(w);
    }

    /** Draws this player's current frame (rows y0..y0+127 of the 128 x 256 video). */
    private final class Screen extends MapRenderer {
        final int y0;
        Screen(int y0) { super(true); this.y0 = y0; }
        @Override
        @SuppressWarnings("deprecation")
        public void render(MapView map, MapCanvas canvas, Player p) {
            byte[][] f = frames;
            Integer i = showing.get(p.getUniqueId());
            if (f == null || i == null) { for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) canvas.setPixel(x, y, (byte) 119); return; }
            byte[] fr = f[Math.floorMod(i, f.length)];
            for (int y = 0; y < 128; y++) {
                int row = (y0 + y) * W;
                for (int x = 0; x < 128; x++) canvas.setPixel(x, y, fr[row + x]);
            }
        }
    }

    // ================================================================= the cell

    World world() {
        String n = plugin.getConfig().getString("troll-jail.world", "");
        World w = n.isEmpty() ? null : Bukkit.getWorld(n);
        if (w != null) return w;
        for (World x : Bukkit.getWorlds()) if (x.getEnvironment() == World.Environment.NORMAL) return x;
        return Bukkit.getWorlds().get(0);
    }

    /** The cell's floor corner for this slot. */
    Location corner(int slot) {
        World w = world();
        int y = Math.min(w.getMaxHeight() - 14, (int) cfg("y", 480)); // under y 511: Bedrock clients can't see higher
        return new Location(w, (int) cfg("x", 0) + slot * 16, y, (int) cfg("z", 0));
    }

    /** Where the prisoner stands: facing the screen (north). */
    Location spot(int slot) {
        Location c = corner(slot);
        return new Location(c.getWorld(), c.getBlockX() + 3.5, c.getBlockY() + 1, c.getBlockZ() + 4.5, 180f, 0f);
    }

    /** A sealed 7 x 6 x 7 bedrock box, black inside, the 1 x 2 map screen on the north wall. */
    private void build(int slot) {
        Location c = corner(slot);
        World w = c.getWorld();
        int x0 = c.getBlockX(), y0 = c.getBlockY(), z0 = c.getBlockZ();
        for (int x = 0; x <= 6; x++) for (int y = 0; y <= 5; y++) for (int z = 0; z <= 6; z++) {
            boolean shell = x == 0 || x == 6 || y == 0 || y == 5 || z == 0 || z == 6;
            Material m = shell ? Material.BEDROCK : Material.AIR;
            if (!shell && y == 1 && (x == 1 || x == 5) && (z == 1 || z == 5)) m = Material.SEA_LANTERN;
            if (w.getBlockAt(x0 + x, y0 + y, z0 + z).getType() != m) w.getBlockAt(x0 + x, y0 + y, z0 + z).setType(m, false);
        }
        // the inside faces: black, so the screen stands out
        for (int x = 1; x <= 5; x++) for (int y = 1; y <= 4; y++) {
            w.getBlockAt(x0 + x, y0 + y, z0).setType(Material.BEDROCK, false);
        }
        for (Entity e : w.getNearbyEntities(new Location(w, x0 + 3.5, y0 + 3, z0 + 3.5), 4, 4, 4))
            if (e.getScoreboardTags().contains(TAG)) e.remove();
        maps(w);
        frame(new Location(w, x0 + 3, y0 + 3, z0 + 1), top);
        frame(new Location(w, x0 + 3, y0 + 2, z0 + 1), bottom);
    }

    private void frame(Location at, MapView view) {
        World w = at.getWorld();
        GlowItemFrame f = w.spawn(at, GlowItemFrame.class, fr -> {
            fr.setFacingDirection(BlockFace.SOUTH, true);
            ItemStack map = new ItemStack(Material.FILLED_MAP);
            MapMeta mm = (MapMeta) map.getItemMeta();
            mm.setMapView(view);
            map.setItemMeta(mm);
            fr.setItem(map, false);
            fr.setVisible(false);
            fr.setFixed(true);
            fr.setInvulnerable(true);
            fr.addScoreboardTag(TAG);
        });
        if (f == null) plugin.getLogger().warning("[TrollJail] couldn't hang the screen at " + at);
    }

    private int freeSlot() {
        for (int s = 0; ; s++) {
            boolean used = false;
            for (Stay st : jailed.values()) if (st.slot == s) { used = true; break; }
            if (!used) return s;
        }
    }

    // ================================================================= jail / release

    void jail(OfflinePlayer target, long minutes, String reason, String by) {
        Stay s = jailed.get(target.getUniqueId());
        if (s == null) {
            s = new Stay();
            s.id = target.getUniqueId();
            s.slot = freeSlot();
            jailed.put(s.id, s);
        }
        s.name = target.getName() == null ? s.id.toString() : target.getName();
        s.reason = reason == null ? "" : reason;
        s.by = by;
        s.until = minutes > 0 ? System.currentTimeMillis() + minutes * 60000L : 0;
        save();
        Player p = target.getPlayer();
        if (p != null) putIn(p, s, true);
        plugin.getLogger().info("[TrollJail] " + by + " troll-jailed " + s.name + (minutes > 0 ? " for " + minutes + " min" : "") + (s.reason.isEmpty() ? "" : ": " + s.reason));
        if (plugin.getConfig().getBoolean("troll-jail.announce", true))
            Bukkit.broadcastMessage(ChatColor.RED + "" + ChatColor.BOLD + "🍔 " + OutlawNames.name(s.id, s.name) + " was sent to TROLL JAIL" + ChatColor.RED
                    + (s.reason.isEmpty() ? "." : ": " + ChatColor.WHITE + s.reason));
    }

    private void putIn(Player p, Stay s, boolean fresh) {
        loadVideo();
        Location c = corner(s.slot);
        java.util.concurrent.CompletableFuture<org.bukkit.Chunk> load;
        try { load = c.getWorld().getChunkAtAsync(c.getBlockX() >> 4, c.getBlockZ() >> 4, true); }
        catch (RuntimeException ex) { load = java.util.concurrent.CompletableFuture.completedFuture(c.getWorld().getChunkAt(c.getBlockX() >> 4, c.getBlockZ() >> 4)); }
        load.thenAccept(ch -> { try {
            if (!p.isOnline() || !jailed.containsKey(p.getUniqueId())) return;
            try { ch.addPluginChunkTicket(plugin); } catch (Throwable ignored) { }
            if (fresh || s.back == null) {
                if (!p.getWorld().equals(c.getWorld()) || p.getLocation().distanceSquared(spot(s.slot)) > 64) s.back = p.getLocation().clone();
                s.mode = p.getGameMode() == GameMode.ADVENTURE && s.mode != null ? s.mode : p.getGameMode();
                save();
            }
            try { build(s.slot); }
            catch (RuntimeException ex) { plugin.getLogger().log(java.util.logging.Level.WARNING, "[TrollJail] couldn't build the cell", ex); }
            moving = true;
            try { p.teleport(spot(s.slot), PlayerTeleportEvent.TeleportCause.PLUGIN); } finally { moving = false; }
            p.setGameMode(GameMode.ADVENTURE);
            p.setFallDistance(0);
            s.startTick = tick;
            s.soundAt = -1;
            p.sendTitle(ChatColor.RED + "" + ChatColor.BOLD + "TROLL JAIL", ChatColor.GOLD + "I want a burger hehe 🍔", 5, 60, 15);
            p.sendMessage(ChatColor.RED + "You're in TROLL JAIL" + (s.until > 0 ? " for " + dur(s.until - System.currentTimeMillis()) : "")
                    + (s.reason.isEmpty() ? "." : ": " + ChatColor.WHITE + s.reason));
        } catch (RuntimeException ex) { plugin.getLogger().log(java.util.logging.Level.WARNING, "[TrollJail] couldn't put " + p.getName() + " in", ex); } });
    }

    void release(UUID id, String by) {
        Stay s = jailed.remove(id);
        if (s == null) return;
        save();
        showing.remove(id);
        Player p = Bukkit.getPlayer(id);
        if (p != null) {
            p.stopSound(SOUND, SoundCategory.RECORDS);
            Location back = s.back != null && s.back.getWorld() != null ? s.back : p.getWorld().getSpawnLocation();
            moving = true;
            try { p.teleport(back, PlayerTeleportEvent.TeleportCause.PLUGIN); } finally { moving = false; }
            p.setGameMode(s.mode == null ? GameMode.SURVIVAL : s.mode);
            p.setFallDistance(0);
            p.sendTitle(ChatColor.GREEN + "Released", ChatColor.GRAY + "No more burgers.", 5, 40, 10);
        }
        Location c = corner(s.slot);
        try { c.getWorld().getChunkAt(c.getBlockX() >> 4, c.getBlockZ() >> 4).removePluginChunkTicket(plugin); } catch (Throwable ignored) { }
        plugin.getLogger().info("[TrollJail] " + s.name + " released" + (by == null ? "" : " by " + by));
    }

    boolean isJailed(Player p) { return jailed.containsKey(p.getUniqueId()); }

    // ================================================================= every tick

    private void tick() {
        tick++;
        if (jailed.isEmpty()) return;
        byte[][] f = frames;
        if (f == null) { loadVideo(); return; }
        int fps = (int) Math.max(1, Math.min(20, cfg("fps", 20)));
        int every = Math.max(1, Math.round(20f / fps));
        for (Stay s : jailed.values()) {
            Player p = Bukkit.getPlayer(s.id);
            if (p == null || top == null) continue;
            long t = tick - s.startTick;
            // the sound: from the start of the loop, again every 20.3 s; played at the prisoner (people near the cell hear it too)
            long loopTicks = Math.round(SOUND_SECONDS * 20);
            long loop = t / loopTicks;
            if (loop != s.soundAt) {
                s.soundAt = loop;
                p.stopSound(SOUND, SoundCategory.RECORDS);
                float vol = (float) cfg("volume", 1.0);
                try { p.getWorld().playSound(p, SOUND, SoundCategory.RECORDS, vol, 1f); }          // follows them; anyone near hears it
                catch (RuntimeException ex) { p.playSound(p.getLocation(), SOUND, SoundCategory.RECORDS, vol, 1f); }
            }
            if (t % every != 0) continue;
            int i = (int) ((t % loopTicks) * srcFps / 20);
            showing.put(s.id, Math.min(f.length - 1, i));
            try { p.sendMap(top); p.sendMap(bottom); } catch (RuntimeException ignored) { }
        }
    }

    /** Every second: sentences that ran out, and anyone who got out of their cell is put back. */
    private void sentences() {
        long now = System.currentTimeMillis();
        for (Stay s : new ArrayList<>(jailed.values())) {
            if (s.until > 0 && now >= s.until) { release(s.id, null); continue; }
            Player p = Bukkit.getPlayer(s.id);
            if (p != null && (!p.getWorld().equals(world()) || p.getLocation().distanceSquared(spot(s.slot)) > 4)) {
                moving = true;
                try { p.teleport(spot(s.slot), PlayerTeleportEvent.TeleportCause.PLUGIN); } finally { moving = false; }
            }
            if (p != null && p.getGameMode() != GameMode.ADVENTURE && p.getGameMode() != GameMode.SPECTATOR) p.setGameMode(GameMode.ADVENTURE);
        }
    }

    // ================================================================= rules

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMove(PlayerMoveEvent e) {
        if (!isJailed(e.getPlayer()) || e.getTo() == null) return;
        Location f = e.getFrom(), t = e.getTo();
        if (f.getX() != t.getX() || f.getY() != t.getY() || f.getZ() != t.getZ()) {
            Location keep = f.clone(); keep.setYaw(t.getYaw()); keep.setPitch(t.getPitch());
            e.setTo(keep);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTeleport(PlayerTeleportEvent e) {
        if (moving || !isJailed(e.getPlayer())) return;
        e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!isJailed(e.getPlayer())) return;
        String label = e.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        int c = label.indexOf(':');
        if (c >= 0) label = label.substring(c + 1);
        List<String> ok = plugin.getConfig().getStringList("troll-jail.allowed-commands");
        if (ok.isEmpty()) ok = List.of("msg", "tell", "w", "r", "reply", "helpop", "report");
        if (ok.contains(label)) return;
        e.setCancelled(true);
        e.getPlayer().sendMessage(ChatColor.RED + "🍔 You can't do that in TROLL JAIL.");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && isJailed(p)) e.setCancelled(true);
        if (e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) { if (isJailed(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent e) { if (isJailed(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent e) { if (isJailed(e.getPlayer())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFrame(PlayerInteractEntityEvent e) {
        if (e.getRightClicked().getScoreboardTags().contains(TAG) || isJailed(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onFrameBreak(HangingBreakEvent e) { if (e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Stay s = jailed.get(e.getPlayer().getUniqueId());
        if (s == null) return;
        s.name = e.getPlayer().getName();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline() && jailed.containsKey(s.id)) putIn(e.getPlayer(), s, false); }, 10L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { showing.remove(e.getPlayer().getUniqueId()); }

    // ================================================================= saving

    private void load() {
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        ConfigurationSection js = y.getConfigurationSection("jailed");
        if (js == null) return;
        for (String k : js.getKeys(false)) {
            try {
                ConfigurationSection c = js.getConfigurationSection(k);
                Stay s = new Stay();
                s.id = UUID.fromString(k);
                s.name = c.getString("name", k);
                s.reason = c.getString("reason", "");
                s.by = c.getString("by", "");
                s.until = c.getLong("until", 0);
                s.slot = c.getInt("slot", 0);
                s.mode = GameMode.valueOf(c.getString("mode", "SURVIVAL"));
                World w = Bukkit.getWorld(c.getString("back.world", ""));
                if (w != null) s.back = new Location(w, c.getDouble("back.x"), c.getDouble("back.y"), c.getDouble("back.z"), (float) c.getDouble("back.yaw"), (float) c.getDouble("back.pitch"));
                jailed.put(s.id, s);
            } catch (RuntimeException ignored) { }
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        if (top != null) y.set("maps.top", top.getId());
        else y.set("maps.top", SafeYaml.load(plugin, file).yaml.getInt("maps.top", -1));
        if (bottom != null) y.set("maps.bottom", bottom.getId());
        else y.set("maps.bottom", SafeYaml.load(plugin, file).yaml.getInt("maps.bottom", -1));
        for (Stay s : jailed.values()) {
            String b = "jailed." + s.id + ".";
            y.set(b + "name", s.name); y.set(b + "reason", s.reason); y.set(b + "by", s.by);
            y.set(b + "until", s.until); y.set(b + "slot", s.slot); y.set(b + "mode", (s.mode == null ? GameMode.SURVIVAL : s.mode).name());
            if (s.back != null && s.back.getWorld() != null) {
                y.set(b + "back.world", s.back.getWorld().getName());
                y.set(b + "back.x", s.back.getX()); y.set(b + "back.y", s.back.getY()); y.set(b + "back.z", s.back.getZ());
                y.set(b + "back.yaw", s.back.getYaw()); y.set(b + "back.pitch", s.back.getPitch());
            }
        }
        SafeYaml.write(plugin, file, y.saveToString());
    }

    // ================================================================= /trolljail

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("items.trolljail")) { s.sendMessage(ChatColor.RED + "Staff only."); return true; }
        if (a.length == 0 || a[0].equalsIgnoreCase("help")) {
            s.sendMessage(ChatColor.GOLD + "/trolljail <player> [minutes] [reason]" + ChatColor.GRAY + " · send someone to troll jail (0 / no minutes = until released)");
            s.sendMessage(ChatColor.GOLD + "/trolljail release <player>" + ChatColor.GRAY + " · let them out    " + ChatColor.GOLD + "/trolljail list");
            return true;
        }
        if (a[0].equalsIgnoreCase("list")) {
            if (jailed.isEmpty()) { s.sendMessage(ChatColor.GRAY + "Nobody is in troll jail."); return true; }
            for (Stay st : jailed.values())
                s.sendMessage(ChatColor.RED + "🍔 " + st.name + ChatColor.GRAY + (st.until > 0 ? " · " + dur(st.until - System.currentTimeMillis()) + " left" : " · until released")
                        + (st.reason.isEmpty() ? "" : " · " + st.reason) + (st.by.isEmpty() ? "" : " (by " + st.by + ")"));
            return true;
        }
        if (a[0].equalsIgnoreCase("release") || a[0].equalsIgnoreCase("free")) {
            if (a.length < 2) { s.sendMessage(ChatColor.YELLOW + "/trolljail release <player>"); return true; }
            for (Stay st : new ArrayList<>(jailed.values())) if (st.name.equalsIgnoreCase(a[1])) {
                release(st.id, s.getName());
                s.sendMessage(ChatColor.GREEN + st.name + " is out of troll jail.");
                return true;
            }
            s.sendMessage(ChatColor.RED + a[1] + " isn't in troll jail.");
            return true;
        }
        OfflinePlayer t = Bukkit.getPlayerExact(a[0]);
        if (t == null) t = Bukkit.getOfflinePlayerIfCached(a[0]);
        if (t == null) { s.sendMessage(ChatColor.RED + "No player called " + a[0] + " has been on this server."); return true; }
        long minutes = 0;
        int from = 1;
        if (a.length > 1) {
            try { minutes = Math.max(0, Long.parseLong(a[1])); from = 2; } catch (NumberFormatException ignored) { }
        }
        String reason = from < a.length ? String.join(" ", java.util.Arrays.copyOfRange(a, from, a.length)) : "";
        jail(t, minutes, reason, s.getName());
        s.sendMessage(ChatColor.GREEN + t.getName() + " is in troll jail" + (minutes > 0 ? " for " + minutes + " min" : "") + (t.isOnline() ? "." : " (they'll go in when they join)."));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("items.trolljail")) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            out.add("release"); out.add("list");
            for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        } else if (a.length == 2 && a[0].equalsIgnoreCase("release")) {
            for (Stay st : jailed.values()) out.add(st.name);
        } else if (a.length == 2) out.addAll(List.of("5", "10", "30", "60", "0"));
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        return out.stream().filter(x -> x.toLowerCase(Locale.ROOT).startsWith(last)).toList();
    }

    static String dur(long ms) {
        long m = Math.max(0, ms) / 60000;
        return m >= 60 ? m / 60 + "h " + m % 60 + "m" : Math.max(1, m) + " min";
    }

    void shutdown() {
        for (Stay s : jailed.values()) { Player p = Bukkit.getPlayer(s.id); if (p != null) p.stopSound(SOUND, SoundCategory.RECORDS); }
        save();
    }

}
