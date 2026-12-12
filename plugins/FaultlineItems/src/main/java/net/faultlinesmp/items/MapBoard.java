package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.GlowItemFrame;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * THE MAP BOARD (2.0; config `map-board:`, data `map_boards.yml`; items only from /adminmenu). A wall of maps (4 x 4 item
 * frames = 512 x 512 pixels) showing a WHOLE world: the Overworld (drawn from FaultlineWorld's terrain functions), the
 * Nether (the Infernal + its prison from FaultlineWorld; the rest is filled in from the chunks that exist, a few a tick)
 * and the Depths (FaultlineDeep's own chart colours). Everyone can look at it. Every `update-seconds` 5 each player in
 * that world is drawn on it as their skin's FACE (8 x 8, no name) where they stand; outlaws, vanished staff, spectators
 * and invisible players are never shown.
 * Place: right-click a wall with the item (the block you click is the board's bottom-left corner). Remove: sneak + punch
 * it (admins), or /mapboard remove <id>.
 */
final class MapBoard implements Listener, CommandExecutor, TabCompleter {

    static final String[] KINDS = {"overworld", "nether", "depths"};
    static final String TAG = "faultline_map_board";
    static final String PERM = "items.mapboard";

    private final FaultlineItems plugin;
    private final NamespacedKey itemKey, boardKey;
    private final File file;
    private final Map<String, Layer> layers = new HashMap<>();
    private final Map<Integer, Board> boards = new HashMap<>();
    private final Map<UUID, byte[]> faces = new ConcurrentHashMap<>();
    private final Set<UUID> fetching = ConcurrentHashMap.newKeySet();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(6)).build();
    private int nextId = 1;
    private boolean removing;

    /** One world's picture: W x W pixels, shared by every board of that kind. */
    final class Layer {
        final String kind;
        final int w;
        int[] rgb;              // the terrain
        byte[] base;            // the same in map palette
        byte[] frame;           // base + the faces, what the tiles draw
        int version;
        boolean ready;
        int scanAt;             // nether: next sample
        Layer(String kind, int w) { this.kind = kind; this.w = w; }
    }

    static final class Board {
        int id; String kind; String world; int x, y, z; BlockFace face; int size;
        final List<Integer> maps = new ArrayList<>();
    }

    MapBoard(FaultlineItems plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "map_board");
        this.boardKey = new NamespacedKey(plugin, "map_board_id");
        this.file = new File(plugin.getDataFolder(), "map_boards.yml");
        Bukkit.getScheduler().runTaskLater(plugin, this::start, 100L); // after the other plugins made their worlds
    }

    private int tiles() { return Math.max(2, Math.min(6, plugin.getConfig().getInt("map-board.size", 4))); }
    private boolean on() { return plugin.getConfig().getBoolean("map-board.enabled", true); }

    // ================================================================= the item

    ItemStack item(String kind) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Map Board: " + ChatColor.YELLOW + title(kind));
        m.setLore(List.of(ChatColor.GRAY + "A wall of maps showing the whole " + title(kind) + ",", ChatColor.GRAY + "with everyone's face moving on it.",
                ChatColor.YELLOW + "Right-click a wall: " + ChatColor.GRAY + "the block you click is", ChatColor.GRAY + "its bottom-left corner (" + tiles() + " x " + tiles() + " blocks).",
                ChatColor.DARK_GRAY + "Sneak + punch it to take it down."));
        try { m.setItemModel(NamespacedKey.minecraft("filled_map")); } catch (Throwable ignored) { }
        m.setEnchantmentGlintOverride(true);
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, kind);
        it.setItemMeta(m);
        return it;
    }

    static String title(String kind) { return kind.equals("nether") ? "Nether" : kind.equals("depths") ? "Depths" : "Overworld"; }

    private boolean admin(CommandSender s) { return OwnerOnly.is(plugin, s, PERM); }

    // ================================================================= worlds

    World world(String kind) {
        String n = plugin.getConfig().getString("map-board." + kind + ".world", "");
        World w = n == null || n.isBlank() ? null : Bukkit.getWorld(n);
        if (w != null) return w;
        if (kind.equals("depths")) return Bukkit.getWorld("faultline_deep");
        if (kind.equals("nether")) { for (World o : Bukkit.getWorlds()) if (o.getEnvironment() == World.Environment.NETHER) return o; return null; }
        return Bukkit.getWorlds().get(0);
    }
    /** Blocks across the whole picture. */
    double span(String kind) { return plugin.getConfig().getDouble("map-board." + kind + ".size", kind.equals("depths") ? 6144 : kind.equals("nether") ? 13000 : 20000); }
    double cx(String kind) { return plugin.getConfig().getDouble("map-board." + kind + ".center-x", 0); }
    double cz(String kind) { return plugin.getConfig().getDouble("map-board." + kind + ".center-z", 0); }

    // ================================================================= start / data

    private void start() {
        if (file.exists()) {
            YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
            nextId = Math.max(1, y.getInt("next", 1));
            ConfigurationSection s = y.getConfigurationSection("boards");
            if (s != null) for (String k : s.getKeys(false)) {
                try {
                    Board b = new Board();
                    b.id = Integer.parseInt(k); b.kind = s.getString(k + ".kind", "overworld"); b.world = s.getString(k + ".world", "");
                    b.x = s.getInt(k + ".x"); b.y = s.getInt(k + ".y"); b.z = s.getInt(k + ".z");
                    b.face = BlockFace.valueOf(s.getString(k + ".face", "NORTH")); b.size = s.getInt(k + ".size", 4);
                    b.maps.addAll(s.getIntegerList(k + ".maps"));
                    boards.put(b.id, b);
                    attach(b);
                } catch (RuntimeException ex) { plugin.getLogger().warning("[MapBoard] board " + k + ": " + ex); }
            }
        }
        for (World w : Bukkit.getWorlds()) for (ItemFrame f : w.getEntitiesByClass(ItemFrame.class)) if (f.getScoreboardTags().contains(TAG)) dress(f); // once, at start
        rebuildWalls();
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 60L, Math.max(20L, plugin.getConfig().getLong("map-board.update-seconds", 5) * 20L));
        Bukkit.getScheduler().runTaskTimer(plugin, this::scan, 200L, 1L);
    }

    private void save() {
        rebuildWalls();
        YamlConfiguration y = new YamlConfiguration();
        y.set("next", nextId);
        for (Board b : boards.values()) {
            String k = "boards." + b.id;
            y.set(k + ".kind", b.kind); y.set(k + ".world", b.world); y.set(k + ".x", b.x); y.set(k + ".y", b.y); y.set(k + ".z", b.z);
            y.set(k + ".face", b.face.name()); y.set(k + ".size", b.size); y.set(k + ".maps", b.maps);
        }
        SafeYaml.write(plugin, file, y.saveToString());
    }

    // ================================================================= the picture

    private Layer layer(String kind, int size) {
        String key = kind + size;
        Layer l = layers.get(key);
        if (l != null) return l;
        Layer n = new Layer(kind, size * 128);
        layers.put(key, n);
        n.rgb = new int[n.w * n.w];
        n.base = new byte[n.w * n.w];
        n.frame = new byte[n.w * n.w];
        World w = world(kind);
        long seed = w == null ? 0 : w.getSeed();
        double span = span(kind), cx = cx(kind), cz = cz(kind);
        File cache = new File(plugin.getDataFolder(), "mapboard_" + key + (kind.equals("overworld") ? "_" + Long.toHexString(seed) : "") + ".png");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Thread me = Thread.currentThread(); int pri = me.getPriority();
            try { me.setPriority(Thread.MIN_PRIORITY); paint(n, seed, span, cx, cz, cache); }
            catch (Throwable t) { plugin.getLogger().warning("[MapBoard] couldn't draw the " + kind + ": " + t); }
            finally { me.setPriority(pri); }
            n.ready = true; n.version++;
        });
        return n;
    }

    private static Method api(String pluginName, String cls, String method, Class<?>... types) {
        try {
            org.bukkit.plugin.Plugin p = Bukkit.getPluginManager().getPlugin(pluginName);
            if (p == null) return null;
            return Class.forName(cls, true, p.getClass().getClassLoader()).getMethod(method, types);
        } catch (Throwable t) { return null; }
    }

    private void paint(Layer l, long seed, double span, double cx, double cz, File cache) throws Exception {
        int w = l.w;
        double bpp = span / w;
        Method over = l.kind.equals("overworld") ? api("FaultlineWorld", "net.faultlinesmp.world.MapApi", "overworld", long.class, int.class, int.class) : null;
        Method deep = l.kind.equals("depths") ? api("FaultlineDeep", "net.faultlinesmp.deep.MapApi", "rgb", int.class, int.class) : null;
        Method inf = l.kind.equals("nether") ? api("FaultlineWorld", "net.faultlinesmp.world.MapApi", "nether", int.class, int.class) : null;
        int[] old = null;
        int resume = 0;
        if (over != null) {
            // The overworld is TerraformGenerator's terrain: every pixel is its full height maths, and its height cache is the
            // one chunk generation uses. Drawn once per seed (kept as a picture), only after the world's builds are placed,
            // on a coarse grid, slowly: 1.x drew 262,144 pixels at full speed and stopped chunk generation (players stuck on
            // "Joining world").
            if (cache.exists()) {
                try {
                    BufferedImage img = javax.imageio.ImageIO.read(cache);
                    if (img != null && img.getWidth() == w) { int[] px = img.getRGB(0, 0, w, w, null, 0, w); for (int i = 0; i < px.length; i++) l.rgb[i] = px[i] & 0xFFFFFF; finishPaint(l); return; }
                } catch (Exception ignored) { }
            }
            Method ready = api("FaultlineWorld", "net.faultlinesmp.world.MapApi", "ready", long.class);
            for (int i = 0; i < 600 && ready != null && !Boolean.TRUE.equals(ready.invoke(null, seed)); i++) Thread.sleep(1000);
            int step = Math.max(1, plugin.getConfig().getInt("map-board.overworld.sample-every-pixels", 4));
            int[] grid = new int[w * w];
            int done = 0;
            for (int py = 0; py < w; py += step) for (int px = 0; px < w; px += step) {
                int x = (int) Math.floor(cx - span / 2 + (px + step / 2.0) * bpp), z = (int) Math.floor(cz - span / 2 + (py + step / 2.0) * bpp);
                int c = (int) over.invoke(null, seed, x, z);
                for (int dy = 0; dy < step && py + dy < w; dy++) for (int dx = 0; dx < step && px + dx < w; dx++) grid[(py + dy) * w + px + dx] = c;
                if (++done % 64 == 0) Thread.sleep(5);
            }
            System.arraycopy(grid, 0, l.rgb, 0, grid.length);
            try {
                BufferedImage img = new BufferedImage(w, w, BufferedImage.TYPE_INT_RGB);
                img.setRGB(0, 0, w, w, grid, 0, w);
                javax.imageio.ImageIO.write(img, "png", cache);
            } catch (Exception e) { plugin.getLogger().warning("[MapBoard] couldn't save the overworld picture: " + e); }
            finishPaint(l);
            return;
        }
        if (l.kind.equals("nether") && cache.exists()) {
            try { BufferedImage img = javax.imageio.ImageIO.read(cache); if (img != null && img.getWidth() == w) old = img.getRGB(0, 0, w, w, null, 0, w); } catch (Exception ignored) { }
            // how far the scan had got (kept beside the picture), so a restart carries on instead of starting over
            try { File pf = new File(cache.getParentFile(), cache.getName() + ".at"); if (old != null && pf.exists()) resume = Integer.parseInt(java.nio.file.Files.readString(pf.toPath()).trim()); } catch (Exception ignored) { }
        }
        for (int py = 0; py < w; py++) for (int px = 0; px < w; px++) {
            int x = (int) Math.floor(cx - span / 2 + (px + 0.5) * bpp), z = (int) Math.floor(cz - span / 2 + (py + 0.5) * bpp);
            int c = -1;
            if (over != null) c = (int) over.invoke(null, seed, x, z);
            else if (deep != null) c = (int) deep.invoke(null, x, z);
            else if (inf != null) c = (int) inf.invoke(null, x, z);
            if (c < 0 && old != null) c = old[py * w + px] & 0xFFFFFF;
            if (c < 0) { // nothing known here: old paper (the nether: dark rock until the scan reaches it)
                int h = (x * 73856093) ^ (z * 19349663); h ^= h >>> 13;
                int n = (h & 15) - 8;
                c = l.kind.equals("nether") ? rgbOf(70 + n, 26 + n / 2, 26 + n / 2) : l.kind.equals("depths") ? rgbOf(14 + n / 2, 20 + n / 2, 40 + n) : rgbOf(196 + n, 170 + n, 120 + n);
            }
            l.rgb[py * w + px] = c;
        }
        if (l.kind.equals("nether") && old != null) l.scanAt = resume;
        finishPaint(l);
    }

    private void finishPaint(Layer l) {
        frameIt(l);
        for (int i = 0; i < l.rgb.length; i++) l.base[i] = pal(l.rgb[i]);
        System.arraycopy(l.base, 0, l.frame, 0, l.base.length);
    }

    private static int rgbOf(int r, int g, int b) { return Math.max(0, Math.min(255, r)) << 16 | Math.max(0, Math.min(255, g)) << 8 | Math.max(0, Math.min(255, b)); }

    /** A dark wooden edge and a faint grid, like a wall chart. */
    private static void frameIt(Layer l) {
        int w = l.w;
        for (int y = 0; y < w; y++) for (int x = 0; x < w; x++) {
            int e = Math.min(Math.min(x, y), Math.min(w - 1 - x, w - 1 - y));
            if (e < 3) l.rgb[y * w + x] = e == 2 ? 0xC8A050 : 0x4A3016;
            else if (x % 128 == 0 || y % 128 == 0) { int c = l.rgb[y * w + x]; l.rgb[y * w + x] = rgbOf((int) ((c >> 16 & 255) * 0.82), (int) ((c >> 8 & 255) * 0.82), (int) ((c & 255) * 0.82)); }
        }
    }

    @SuppressWarnings("deprecation")
    private static byte pal(int rgb) { return MapPalette.matchColor(new Color(rgb & 0xFFFFFF)); }

    // ---- the nether: what's really there, from the chunks that exist (never generates one)

    private static final Map<String, Integer> NETHER = Map.of("crimson_forest", 0x8C1428, "warped_forest", 0x148C78, "soul_sand_valley", 0x5A4632,
            "basalt_deltas", 0x50505A, "nether_wastes", 0x6E2828, "infernal", 0x8C1E1E);
    private int pending;

    private void scan() {
        if (!on() || !plugin.getConfig().getBoolean("map-board.nether-scan", true)) return;
        for (Layer l : layers.values()) {
            if (!l.kind.equals("nether") || !l.ready) continue;
            World w = world("nether");
            if (w == null) return;
            int step = 4, n = l.w / step, total = n * n;
            int per = Math.max(1, plugin.getConfig().getInt("map-board.chunks-per-tick", 3));
            double span = span("nether"), bpp = span / l.w, cx = cx("nether"), cz = cz("nether");
            for (int k = 0; k < 40 && per > 0 && l.scanAt < total && pending < 12; k++) {
                int i = l.scanAt++;
                int px = (i % n) * step, py = (i / n) * step;
                int x = (int) Math.floor(cx - span / 2 + (px + step / 2.0) * bpp), z = (int) Math.floor(cz - span / 2 + (py + step / 2.0) * bpp);
                if (isKnown(l, px, py)) continue;
                boolean gen;
                try { gen = w.isChunkGenerated(x >> 4, z >> 4); } catch (RuntimeException ex) { gen = false; }
                if (!gen) continue;
                per--; pending++;
                w.getChunkAtAsync(x >> 4, z >> 4, false).whenComplete((ch, err) -> {
                    pending--;
                    if (ch == null) return;
                    try {
                        String key = w.getBiome(x, 64, z).getKey().getKey();
                        int c = NETHER.getOrDefault(key, 0x6E2828);
                        for (int dy = 0; dy < step; dy++) for (int dx = 0; dx < step; dx++) {
                            int qx = px + dx, qy = py + dy, e = Math.min(Math.min(qx, qy), Math.min(l.w - 1 - qx, l.w - 1 - qy));
                            if (e < 3) continue;
                            int h = (qx * 31 + qy * 17) & 3;
                            int cc = rgbOf((c >> 16 & 255) + h * 3, (c >> 8 & 255) + h * 2, (c & 255) + h * 2);
                            l.rgb[qy * l.w + qx] = cc | 0x1000000; // marked as seen
                            l.base[qy * l.w + qx] = pal(cc);
                        }
                    } catch (RuntimeException ignored) { }
                });
            }
            if (l.scanAt >= total && l.scanAt < Integer.MAX_VALUE / 4) { l.scanAt = Integer.MAX_VALUE / 2; saveLayer(l); }
            else if (l.scanAt % 2000 == 1999) { l.scanAt++; saveLayer(l); }
        }
    }
    private boolean isKnown(Layer l, int px, int py) { return (l.rgb[Math.min(l.w - 1, py + 1) * l.w + Math.min(l.w - 1, px + 1)] & 0x1000000) != 0; }

    private void saveLayer(Layer l) {
        int[] copy = l.rgb.clone();
        int w = l.w, at = l.scanAt;
        File out = new File(plugin.getDataFolder(), "mapboard_" + l.kind + (w / 128) + ".png");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                BufferedImage img = new BufferedImage(w, w, BufferedImage.TYPE_INT_RGB);
                img.setRGB(0, 0, w, w, copy, 0, w);
                File tmp = new File(out.getParentFile(), out.getName() + ".tmp");
                javax.imageio.ImageIO.write(img, "png", tmp);
                java.nio.file.Files.move(tmp.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                java.nio.file.Files.writeString(new File(out.getParentFile(), out.getName() + ".at").toPath(), String.valueOf(at));
            } catch (Exception ignored) { }
        });
    }

    // ================================================================= the faces, every 5 seconds

    private void update() {
        if (!on() || boards.isEmpty()) return;
        for (Layer l : layers.values()) {
            if (!l.ready) continue;
            World w = world(l.kind);
            System.arraycopy(l.base, 0, l.frame, 0, l.base.length);
            if (w != null) {
                double span = span(l.kind), cx = cx(l.kind), cz = cz(l.kind);
                for (Player p : w.getPlayers()) {
                    if (!shown(p)) continue;
                    Location at = p.getLocation();
                    int px = (int) Math.floor((at.getX() - cx + span / 2) / span * l.w), py = (int) Math.floor((at.getZ() - cz + span / 2) / span * l.w);
                    px = Math.max(8, Math.min(l.w - 9, px)); py = Math.max(8, Math.min(l.w - 9, py));
                    byte[] f = face(p);
                    byte edge = pal(0x101010), light = pal(0xFFFFFF);
                    for (int dy = -5; dy <= 5; dy++) for (int dx = -5; dx <= 5; dx++) {
                        int qx = px + dx, qy = py + dy;
                        boolean ring = Math.abs(dx) == 5 || Math.abs(dy) == 5, rim = Math.abs(dx) == 4 && Math.abs(dy) <= 4 || Math.abs(dy) == 4 && Math.abs(dx) <= 4;
                        if (ring) { if (Math.abs(dx) == 5 && Math.abs(dy) == 5) continue; l.frame[qy * l.w + qx] = edge; }
                        else if (rim && (dx == 4 || dy == 4 || dx == -4 && false)) l.frame[qy * l.w + qx] = edge;
                        else if (dx >= -4 && dx <= 3 && dy >= -4 && dy <= 3) l.frame[qy * l.w + qx] = f == null ? light : f[(dy + 4) * 8 + dx + 4];
                    }
                }
            }
            l.version++;
        }
    }

    /** Who's drawn: survival / adventure players anyone could see. Never outlaws, vanished staff or the invisible. */
    private boolean shown(Player p) {
        if (p.getGameMode() == GameMode.SPECTATOR || p.isDead() || p.hasMetadata("vanished") || p.hasMetadata("faultline_shrouded")) return false;
        if (p.hasPotionEffect(PotionEffectType.INVISIBILITY)) return false;
        if (plugin.abilities != null && plugin.abilities.outlaw(p)) return false;
        return true;
    }

    /** The 8 x 8 face of this player's skin (with the hat layer) in map colours; null until it has been fetched. */
    private byte[] face(Player p) {
        UUID id = p.getUniqueId();
        byte[] f = faces.get(id);
        if (f != null || !fetching.add(id)) return f;
        java.net.URL url;
        try { url = p.getPlayerProfile().getTextures().getSkin(); } catch (Throwable t) { url = null; }
        if (url == null) { faces.put(id, plain(id)); fetching.remove(id); return faces.get(id); }
        String u = url.toString().replace("http://", "https://");
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            byte[] out = null;
            try {
                HttpResponse<byte[]> r = http.send(HttpRequest.newBuilder(URI.create(u)).timeout(java.time.Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
                BufferedImage img = r.statusCode() == 200 ? javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(r.body())) : null;
                if (img != null && img.getWidth() >= 64 && img.getHeight() >= 16) {
                    out = new byte[64];
                    for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                        int c = img.getRGB(8 + x, 8 + y), hat = img.getRGB(40 + x, 8 + y);
                        if ((hat >>> 24) > 128) c = hat;
                        out[y * 8 + x] = pal(c);
                    }
                }
            } catch (Throwable ignored) { }
            faces.put(id, out != null ? out : plain(id));
            fetching.remove(id);
        });
        return null;
    }
    /** No skin to be had: a plain face in a colour of their own. */
    private static byte[] plain(UUID id) {
        int h = id.hashCode();
        byte skin = pal(rgbOf(190 + (h & 31), 140 + (h >> 5 & 31), 110 + (h >> 10 & 31))), hair = pal(rgbOf(60 + (h >> 15 & 63), 40 + (h >> 20 & 31), 20)), eye = pal(0x202020);
        byte[] f = new byte[64];
        for (int i = 0; i < 64; i++) f[i] = i < 16 ? hair : skin;
        f[4 * 8 + 2] = eye; f[4 * 8 + 5] = eye;
        return f;
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) { faces.remove(e.getPlayer().getUniqueId()); }

    // ================================================================= the tiles

    final class Tile extends MapRenderer {
        final Layer layer; final int ox, oy;
        int drawn = -1;
        Tile(Layer layer, int ox, int oy) { super(false); this.layer = layer; this.ox = ox; this.oy = oy; }
        @SuppressWarnings("deprecation")
        @Override public void render(MapView view, MapCanvas canvas, Player player) {
            if (drawn == layer.version) return;
            drawn = layer.version;
            byte[] f = layer.frame; int w = layer.w;
            for (int y = 0; y < 128; y++) { int row = (oy + y) * w + ox; for (int x = 0; x < 128; x++) canvas.setPixel(x, y, f[row + x]); }
        }
    }

    @SuppressWarnings("deprecation")
    private void attach(Board b) {
        Layer l = layer(b.kind, b.size);
        for (int n = 0; n < b.maps.size(); n++) {
            MapView v = Bukkit.getMap(b.maps.get(n));
            if (v == null) continue;
            int i = n % b.size, j = n / b.size; // i = column from the left, j = row from the bottom
            for (MapRenderer r : new ArrayList<>(v.getRenderers())) v.removeRenderer(r);
            v.setTrackingPosition(false); v.setUnlimitedTracking(false); v.setLocked(true);
            v.addRenderer(new Tile(l, i * 128, (b.size - 1 - j) * 128));
        }
    }

    // ================================================================= placing / removing

    private static int[] right(BlockFace face) {
        return switch (face) { case SOUTH -> new int[]{1, 0}; case NORTH -> new int[]{-1, 0}; case EAST -> new int[]{0, -1}; default -> new int[]{0, 1}; };
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlace(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getItem() == null || !e.getItem().hasItemMeta()) return;
        String kind = e.getItem().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (kind == null) return;
        e.setCancelled(true);
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        if (!admin(p)) { p.sendMessage(ChatColor.RED + "Only admins can put up a Map Board."); return; }
        if (!on()) { p.sendMessage(ChatColor.RED + "Map Boards are off (map-board.enabled)."); return; }
        BlockFace face = e.getBlockFace();
        if (face != BlockFace.NORTH && face != BlockFace.SOUTH && face != BlockFace.EAST && face != BlockFace.WEST) { p.sendMessage(ChatColor.RED + "Click the SIDE of a wall."); return; }
        if (world(kind) == null) { p.sendMessage(ChatColor.RED + "The " + title(kind) + " isn't loaded on this server."); return; }
        int size = tiles();
        int[] r = right(face);
        Block wall = e.getClickedBlock();
        for (int j = 0; j < size; j++) for (int i = 0; i < size; i++) {
            Block back = wall.getRelative(r[0] * i, j, r[1] * i), front = back.getRelative(face);
            if (!back.getType().isSolid() || !front.getType().isAir()) {
                p.sendMessage(ChatColor.RED + "It needs a solid wall " + size + " wide and " + size + " high with nothing in front (the block you click is the bottom-left corner). Blocked at " + back.getX() + " " + back.getY() + " " + back.getZ() + ".");
                return;
            }
        }
        Board b = new Board();
        b.id = nextId++; b.kind = kind; b.world = wall.getWorld().getName(); b.x = wall.getX(); b.y = wall.getY(); b.z = wall.getZ(); b.face = face; b.size = size;
        try {
            for (int j = 0; j < size; j++) for (int i = 0; i < size; i++) {
                MapView v = Bukkit.createMap(wall.getWorld());
                b.maps.add(v.getId());
            }
            boards.put(b.id, b);
            attach(b);
            for (int j = 0; j < size; j++) for (int i = 0; i < size; i++) {
                Block front = wall.getRelative(r[0] * i, j, r[1] * i).getRelative(face);
                ItemStack map = new ItemStack(Material.FILLED_MAP);
                MapMeta mm = (MapMeta) map.getItemMeta();
                mm.setMapView(Bukkit.getMap(b.maps.get(j * size + i)));
                map.setItemMeta(mm);
                int id = b.id;
                GlowItemFrame made = wall.getWorld().spawn(front.getLocation(), GlowItemFrame.class, f -> {
                    f.setFacingDirection(face, true);
                    f.setItem(map, false);
                    f.setFixed(true); f.setInvulnerable(true); f.setVisible(false); f.setPersistent(true);
                    f.addScoreboardTag(TAG);
                    f.getPersistentDataContainer().set(boardKey, PersistentDataType.INTEGER, id);
                });
                dress(made);
            }
        } catch (RuntimeException ex) {
            boards.remove(b.id); takeDown(b);
            p.sendMessage(ChatColor.RED + "Couldn't put the board up: " + ex.getMessage());
            plugin.getLogger().warning("[MapBoard] " + ex);
            return;
        }
        save();
        update();
        p.sendMessage(ChatColor.GOLD + "Map Board #" + b.id + " (" + title(kind) + ") is up. " + ChatColor.GRAY + "Faces move every " + plugin.getConfig().getLong("map-board.update-seconds", 5) + " s. Sneak + punch it to take it down.");
        plugin.getLogger().info("[MapBoard] " + p.getName() + " put up #" + b.id + " (" + kind + ") at " + b.x + " " + b.y + " " + b.z);
    }

    private void takeDown(Board b) {
        World w = Bukkit.getWorld(b.world);
        if (w == null) return;
        removing = true;
        try {
            Location mid = new Location(w, b.x + 0.5, b.y + b.size / 2.0, b.z + 0.5);
            for (Entity en : w.getNearbyEntities(mid, b.size + 3, b.size + 3, b.size + 3)) {
                if (!(en instanceof ItemFrame f) || !en.getScoreboardTags().contains(TAG)) continue;
                Integer id = en.getPersistentDataContainer().get(boardKey, PersistentDataType.INTEGER);
                if (id != null && id == b.id) { f.setItem(null, false); en.remove(); }
            }
        } finally { removing = false; }
    }

    /** A board's frame: no wooden frame showing behind the map, can't be turned, hit or knocked off. */
    private static void dress(ItemFrame f) {
        try { f.setVisible(false); f.setFixed(true); f.setInvulnerable(true); f.setItemDropChance(0f); } catch (RuntimeException ignored) { }
    }
    @EventHandler
    public void onFramesLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) if (en instanceof ItemFrame f && en.getScoreboardTags().contains(TAG)) dress(f);
    }

    private Board boardOf(Entity en) {
        if (!en.getScoreboardTags().contains(TAG)) return null;
        Integer id = en.getPersistentDataContainer().get(boardKey, PersistentDataType.INTEGER);
        return id == null ? null : boards.get(id);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHit(EntityDamageEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true);
        if (!(e instanceof EntityDamageByEntityEvent by) || !(by.getDamager() instanceof Player p) || !p.isSneaking() || !admin(p)) return;
        Board b = boardOf(e.getEntity());
        if (b == null) { removing = true; try { e.getEntity().remove(); } finally { removing = false; } return; }
        boards.remove(b.id); takeDown(b); save();
        for (ItemStack left : p.getInventory().addItem(item(b.kind)).values()) p.getWorld().dropItem(p.getLocation(), left);
        p.sendMessage(ChatColor.GOLD + "Map Board #" + b.id + " taken down.");
    }
    // ---- the wall behind a board can't be broken, blown up or pushed (the maps would hang in the air)
    private final Set<String> walls = new HashSet<>();
    private static String wkey(String w, int x, int y, int z) { return w + ";" + x + ";" + y + ";" + z; }
    private void rebuildWalls() {
        walls.clear();
        for (Board b : boards.values()) {
            int[] r = right(b.face);
            for (int j = 0; j < b.size; j++) for (int i = 0; i < b.size; i++) walls.add(wkey(b.world, b.x + r[0] * i, b.y + j, b.z + r[1] * i));
        }
    }
    private boolean wall(Block bl) { return !walls.isEmpty() && walls.contains(wkey(bl.getWorld().getName(), bl.getX(), bl.getY(), bl.getZ())); }
    /** The cell a map hangs in (in front of the wall): nothing is placed there either. */
    private boolean front(Block bl) {
        if (walls.isEmpty()) return false;
        for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block back = bl.getRelative(f);
            if (!wall(back)) continue;
            for (Board b : boards.values()) if (b.face == f.getOppositeFace() && b.world.equals(bl.getWorld().getName())) return true;
        }
        return false;
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallBreak(org.bukkit.event.block.BlockBreakEvent e) {
        if (wall(e.getBlock())) { e.setCancelled(true); e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("A Map Board hangs on that wall." + (admin(e.getPlayer()) ? " Sneak + punch the map to take it down first." : ""))); }
    }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallPlace(org.bukkit.event.block.BlockPlaceEvent e) { if (front(e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallBoom(org.bukkit.event.entity.EntityExplodeEvent e) { if (!walls.isEmpty()) e.blockList().removeIf(this::wall); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallBoom2(org.bukkit.event.block.BlockExplodeEvent e) { if (!walls.isEmpty()) e.blockList().removeIf(this::wall); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallPush(org.bukkit.event.block.BlockPistonExtendEvent e) { for (Block bl : e.getBlocks()) if (wall(bl) || front(bl.getRelative(e.getDirection()))) { e.setCancelled(true); return; } }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallPull(org.bukkit.event.block.BlockPistonRetractEvent e) { for (Block bl : e.getBlocks()) if (wall(bl)) { e.setCancelled(true); return; } }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallBurn(org.bukkit.event.block.BlockBurnEvent e) { if (wall(e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onWallMob(org.bukkit.event.entity.EntityChangeBlockEvent e) { if (wall(e.getBlock())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(HangingBreakEvent e) { if (!removing && e.getEntity().getScoreboardTags().contains(TAG)) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void onTurn(PlayerInteractEntityEvent e) { if (e.getRightClicked().getScoreboardTags().contains(TAG)) e.setCancelled(true); }

    // ================================================================= /mapboard

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!admin(s)) { s.sendMessage(ChatColor.RED + "Unknown command."); return true; }
        String sub = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : "list";
        switch (sub) {
            case "give" -> {
                if (!(s instanceof Player p) || a.length < 2 || !List.of(KINDS).contains(a[1].toLowerCase(Locale.ROOT))) { s.sendMessage(ChatColor.RED + "/mapboard give <overworld|nether|depths>"); return true; }
                p.getInventory().addItem(item(a[1].toLowerCase(Locale.ROOT)));
            }
            case "remove" -> {
                Board b = a.length > 1 ? boards.remove(parse(a[1])) : null;
                if (b == null) { s.sendMessage(ChatColor.RED + "/mapboard remove <id> (see /mapboard list). Its chunk must be loaded."); return true; }
                takeDown(b); save();
                s.sendMessage(ChatColor.GOLD + "Map Board #" + b.id + " removed.");
            }
            case "redraw" -> {
                for (Layer l : new ArrayList<>(layers.values())) if (a.length < 2 || l.kind.equalsIgnoreCase(a[1])) {
                    layers.remove(l.kind + (l.w / 128));
                    if (l.kind.equals("overworld")) { World ow = world("overworld"); if (ow != null) new File(plugin.getDataFolder(), "mapboard_overworld" + (l.w / 128) + "_" + Long.toHexString(ow.getSeed()) + ".png").delete(); }
                    if (l.kind.equals("nether")) { new File(plugin.getDataFolder(), "mapboard_" + l.kind + (l.w / 128) + ".png").delete(); new File(plugin.getDataFolder(), "mapboard_" + l.kind + (l.w / 128) + ".png.at").delete(); }
                }
                for (Board b : boards.values()) attach(b);
                s.sendMessage(ChatColor.GOLD + "Drawing again.");
            }
            default -> {
                s.sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Map Boards " + ChatColor.GRAY + "(" + boards.size() + ") · /mapboard give <overworld|nether|depths> · remove <id> · redraw [kind]");
                for (Board b : boards.values()) s.sendMessage(ChatColor.GRAY + " #" + b.id + " " + ChatColor.YELLOW + title(b.kind) + ChatColor.GRAY + " at " + b.world + " " + b.x + " " + b.y + " " + b.z + " (" + b.size + "x" + b.size + ")");
            }
        }
        return true;
    }
    private static int parse(String s) { try { return Integer.parseInt(s.replace("#", "")); } catch (NumberFormatException e) { return -1; } }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!admin(s)) return List.of();
        if (a.length == 1) return List.of("list", "give", "remove", "redraw");
        if (a.length == 2 && (a[0].equalsIgnoreCase("give") || a[0].equalsIgnoreCase("redraw"))) return List.of(KINDS);
        return List.of();
    }

    Set<Integer> ids() { return new HashSet<>(boards.keySet()); }
}
