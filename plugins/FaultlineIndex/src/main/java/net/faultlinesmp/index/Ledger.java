package net.faultlinesmp.index;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Bed;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.block.data.type.TrapDoor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerCommandEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * The Ledger: a block / container logger with lookups and rollbacks, like CoreProtect (2.0, the owner's CoreProtect v24.1 turned
 * itself off on 26.3). While CoreProtect isn't running, /co (and /core, /coreprotect) are ours: /co inspect, lookup, rollback,
 * restore, undo, near, purge, status. Records are lines in plugins/FaultlineIndex/ledger/<world>/<yyyy-MM-dd>.log (old days
 * gzipped, kept `ledger.keep-days`), written and read on one background thread (so a lookup always sees every earlier write).
 */
final class Ledger implements Listener, CommandExecutor, TabCompleter {

    static final String PERM = "faultlineindex.ledger";
    private static final String P = ChatColor.DARK_AQUA + "[Ledger] " + ChatColor.GRAY;
    private static final int PAGE = 10;

    /** One record. a: B broke, P placed, X exploded, F burned, E changed by an entity, - took from a container, + put in. */
    static final class Rec {
        final long t; final String world; final int x, y, z; final char a; final String actor, old, neu, extra;
        Rec(long t, String world, int x, int y, int z, char a, String actor, String old, String neu, String extra) {
            this.t = t; this.world = world; this.x = x; this.y = y; this.z = z; this.a = a;
            this.actor = actor; this.old = old; this.neu = neu; this.extra = extra == null ? "" : extra;
        }
        String line() { return t + "\t" + x + "\t" + y + "\t" + z + "\t" + a + "\t" + actor + "\t" + old + "\t" + neu + "\t" + extra; }
        static Rec parse(String world, String l) {
            String[] s = l.split("\t", -1);
            if (s.length < 9) return null;
            try {
                return new Rec(Long.parseLong(s[0]), world, Integer.parseInt(s[1]), Integer.parseInt(s[2]), Integer.parseInt(s[3]),
                        s[4].isEmpty() ? '?' : s[4].charAt(0), s[5], s[6], s[7], s[8]);
            } catch (NumberFormatException e) { return null; }
        }
        boolean block() { return a == 'B' || a == 'P' || a == 'X' || a == 'F' || a == 'E'; }
    }

    /** A lookup / rollback filter. */
    static final class Query {
        Set<String> users;          // lower case; null = anyone
        long since = 0, until = Long.MAX_VALUE;
        String world;               // null = every world
        int cx, cy, cz; int radius = -1; boolean exact; // radius -1 = everywhere (in `world` if set)
        Set<Character> actions;     // null = all
        Set<String> blocks, exclude;
        boolean hasTime, hasRadius;

        boolean matches(Rec r) {
            if (r.t < since || r.t > until) return false;
            if (world != null && !world.equals(r.world)) return false;
            if (exact && (r.x != cx || r.y != cy || r.z != cz)) return false;
            if (!exact && radius >= 0 && (Math.abs(r.x - cx) > radius || Math.abs(r.z - cz) > radius || Math.abs(r.y - cy) > Math.max(radius, 256))) return false;
            if (actions != null && !actions.contains(r.a)) return false;
            if (users != null && !userMatch(r.actor)) return false;
            if (blocks != null && !(blocks.contains(mat(r.old)) || blocks.contains(mat(r.neu)))) return false;
            if (exclude != null && (exclude.contains(mat(r.old)) || exclude.contains(mat(r.neu)))) return false;
            return true;
        }
        private boolean userMatch(String actor) {
            String a = actor.toLowerCase(Locale.ROOT);
            for (String u : users) if (a.equals(u) || a.contains("(" + u + ")") || (u.startsWith("#") && a.startsWith(u))) return true;
            return false;
        }
    }

    record Undo(String world, int x, int y, int z, BlockData before, ItemStack[] contents) { }

    private final FaultlineIndex plugin;
    private final File dir;
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Faultline-Ledger"); t.setDaemon(true); return t;
    });
    private final Map<String, BufferedWriter> writers = new HashMap<>(); // io thread only
    private volatile long written, lastWriteDay;
    private final Set<UUID> inspecting = new HashSet<>();
    private final Map<String, List<Rec>> lastResults = new HashMap<>();
    private final Map<String, Query> lastQuery = new HashMap<>();
    private final Map<String, List<Undo>> undo = new HashMap<>();
    private final Map<UUID, Snap> open = new HashMap<>();
    private volatile boolean busy;

    private record Snap(String world, int x, int y, int z, String block, ItemStack[] items) { }

    Ledger(FaultlineIndex plugin) {
        this.plugin = plugin;
        this.dir = new File(plugin.getDataFolder(), "ledger");
        dir.mkdirs();
        io.execute(this::housekeep);
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> io.execute(this::flushAll), 40L, 40L);
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, () -> io.execute(this::housekeep), 72000L, 72000L);
    }

    boolean on() { return plugin.getConfig().getBoolean("ledger.enabled", true); }

    private int keepDays() { return Math.max(1, plugin.getConfig().getInt("ledger.keep-days", 30)); }

    // ------------------------------------------------------------------ writing

    private static ZoneId zone() { return ZoneId.systemDefault(); }
    private static LocalDate day(long t) { return Instant.ofEpochMilli(t).atZone(zone()).toLocalDate(); }

    void log(Rec r) {
        if (!on()) return;
        io.execute(() -> write(r));
    }

    private void write(Rec r) {
        try {
            LocalDate d = day(r.t);
            long dk = d.toEpochDay();
            if (dk != lastWriteDay) { closeAll(); lastWriteDay = dk; io.execute(this::housekeep); }
            String key = r.world + "/" + d;
            BufferedWriter w = writers.get(key);
            if (w == null) {
                File f = new File(new File(dir, safe(r.world)), d + ".log");
                f.getParentFile().mkdirs();
                w = new BufferedWriter(new FileWriter(f, StandardCharsets.UTF_8, true), 1 << 16);
                writers.put(key, w);
            }
            w.write(r.line());
            w.newLine();
            written++;
        } catch (IOException e) {
            plugin.getLogger().warning("[Ledger] couldn't write a record: " + e.getMessage());
        }
    }

    private void flushAll() {
        for (BufferedWriter w : writers.values()) try { w.flush(); } catch (IOException ignored) { }
    }

    private void closeAll() {
        for (BufferedWriter w : writers.values()) try { w.close(); } catch (IOException ignored) { }
        writers.clear();
    }

    private static String safe(String world) { return world.replaceAll("[^A-Za-z0-9_.-]", "_"); }

    /** Old days are gzipped, days past keep-days deleted. io thread. */
    private void housekeep() {
        LocalDate today = day(System.currentTimeMillis());
        LocalDate oldest = today.minusDays(keepDays());
        File[] worlds = dir.listFiles(File::isDirectory);
        if (worlds == null) return;
        for (File wd : worlds) {
            File[] fs = wd.listFiles();
            if (fs == null) continue;
            for (File f : fs) {
                LocalDate d = fileDay(f.getName());
                if (d == null) continue;
                if (d.isBefore(oldest)) { if (!f.delete()) f.deleteOnExit(); continue; }
                if (f.getName().endsWith(".log") && d.isBefore(today) && !writers.containsKey(wd.getName() + "/" + d)) gzip(f);
            }
        }
    }

    private static LocalDate fileDay(String name) {
        int i = name.indexOf('.');
        if (i != 10) return null;
        try { return LocalDate.parse(name.substring(0, 10)); } catch (RuntimeException e) { return null; }
    }

    private void gzip(File f) {
        File gz = new File(f.getPath() + ".gz"), tmp = new File(f.getPath() + ".gz.tmp");
        try (var in = new FileInputStream(f); OutputStream out = new GZIPOutputStream(new FileOutputStream(tmp))) {
            in.transferTo(out);
        } catch (IOException e) { tmp.delete(); return; }
        try {
            Files.move(tmp.toPath(), gz.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Files.delete(f.toPath());
        } catch (IOException e) { tmp.delete(); }
    }

    void shutdown() {
        io.execute(() -> { flushAll(); closeAll(); });
        io.shutdown();
        try { io.awaitTermination(10, TimeUnit.SECONDS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
    }

    // ------------------------------------------------------------------ reading

    /** Every record matching q, newest first, read on the io thread; `done` runs on the main thread. */
    private void query(Query q, int limit, Consumer<List<Rec>> done) {
        io.execute(() -> {
            flushAll();
            List<Rec> out = new ArrayList<>();
            boolean capped = false;
            try {
                LocalDate from = day(Math.max(q.since, System.currentTimeMillis() - (keepDays() + 1L) * 86_400_000L));
                LocalDate to = day(Math.min(q.until, System.currentTimeMillis()));
                File[] worlds = dir.listFiles(File::isDirectory);
                if (worlds != null) for (File wd : worlds) {
                    String world = null;
                    for (World w : Bukkit.getWorlds()) if (safe(w.getName()).equals(wd.getName())) world = w.getName();
                    if (world == null) world = wd.getName();
                    if (q.world != null && !safe(q.world).equals(wd.getName())) continue;
                    for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                        for (String ext : new String[]{".log", ".log.gz"}) {
                            File f = new File(wd, d + ext);
                            if (!f.isFile()) continue;
                            try (BufferedReader br = new BufferedReader(reader(f))) {
                                String l;
                                while ((l = br.readLine()) != null) {
                                    Rec r = Rec.parse(world, l);
                                    if (r != null && q.matches(r)) {
                                        out.add(r);
                                        if (out.size() > limit) { capped = true; break; }
                                    }
                                }
                            } catch (IOException e) {
                                plugin.getLogger().warning("[Ledger] couldn't read " + f + ": " + e.getMessage());
                            }
                            if (capped) break;
                        }
                        if (capped) break;
                    }
                    if (capped) break;
                }
            } catch (RuntimeException e) {
                plugin.getLogger().warning("[Ledger] lookup failed: " + e);
            }
            out.sort((a, b) -> Long.compare(b.t, a.t));
            final boolean cap = capped;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (cap) out.add(0, null); // marker: more than `limit`
                done.accept(out);
            });
        });
    }

    private static Reader reader(File f) throws IOException {
        var in = new FileInputStream(f);
        return new InputStreamReader(f.getName().endsWith(".gz") ? new GZIPInputStream(in, 1 << 16) : in, StandardCharsets.UTF_8);
    }

    // ------------------------------------------------------------------ what gets logged

    static String mat(String blockData) {
        if (blockData == null) return "";
        String s = blockData;
        int b = s.indexOf('['); if (b >= 0) s = s.substring(0, b);
        int st = s.indexOf('*'); if (st >= 0) s = s.substring(0, st);
        if (s.startsWith("minecraft:")) s = s.substring(10);
        return s.toLowerCase(Locale.ROOT);
    }

    private static String contents(Block b) {
        BlockState st = b.getState(false);
        if (!(st instanceof Container c)) return "";
        ItemStack[] items = own(c).getContents();
        boolean any = false;
        for (ItemStack i : items) if (i != null && !i.getType().isAir()) { any = true; break; }
        if (!any) return "";
        try { return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(items)); }
        catch (RuntimeException e) { return ""; }
    }

    /** This block's own slots (one half of a double chest), not the whole double chest. */
    private static Inventory own(Container c) {
        return c instanceof org.bukkit.block.Chest ch ? ch.getBlockInventory() : c.getInventory();
    }

    private static ItemStack[] items(String b64) {
        if (b64 == null || b64.isEmpty()) return null;
        try { return ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(b64)); }
        catch (RuntimeException e) { return null; }
    }

    private void blockRec(Block b, char a, String actor, String old, String neu, String extra) {
        log(new Rec(System.currentTimeMillis(), b.getWorld().getName(), b.getX(), b.getY(), b.getZ(), a, actor, old, neu, extra));
    }

    private static final String AIR = "minecraft:air";

    /** A block that comes off with this one (the other half of a door / bed / tall plant). */
    private static Block partner(Block b) {
        BlockData d = b.getBlockData();
        if (d instanceof Bed bed) {
            Block o = bed.getPart() == Bed.Part.HEAD ? b.getRelative(bed.getFacing().getOppositeFace()) : b.getRelative(bed.getFacing());
            return o.getType() == b.getType() ? o : null;
        }
        if (d instanceof Bisected bi && !(d instanceof Stairs) && !(d instanceof TrapDoor)) {
            Block o = b.getRelative(bi.getHalf() == Bisected.Half.TOP ? BlockFace.DOWN : BlockFace.UP);
            return o.getType() == b.getType() ? o : null;
        }
        return null;
    }

    private void removed(Block b, char a, String actor) {
        blockRec(b, a, actor, b.getBlockData().getAsString(), AIR, contents(b));
        Block o = partner(b);
        if (o != null) blockRec(o, a, actor, o.getBlockData().getAsString(), AIR, "");
    }

    /** The new state is read a tick later (doors' / beds' other half, stair shapes, liquids). */
    private void later(Block b, char a, String actor, String old) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            String now = b.getBlockData().getAsString();
            if (!now.equals(old)) blockRec(b, a, actor, old, now, "");
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (on()) removed(e.getBlock(), 'B', e.getPlayer().getName()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!on()) return;
        String who = e.getPlayer().getName();
        if (e instanceof BlockMultiPlaceEvent m) {
            for (BlockState s : m.getReplacedBlockStates()) later(s.getBlock(), 'P', who, s.getBlockData().getAsString());
        } else {
            later(e.getBlockPlaced(), 'P', who, e.getBlockReplacedState().getBlockData().getAsString());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        if (on()) later(e.getBlock(), 'P', e.getPlayer().getName(), e.getBlock().getBlockData().getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) {
        if (on()) later(e.getBlock(), 'B', e.getPlayer().getName(), e.getBlock().getBlockData().getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (!on() || !(e.getPlayer() instanceof Player p)) return;
        later(e.getBlock(), 'P', p.getName(), e.getBlock().getBlockData().getAsString());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { if (on()) removed(e.getBlock(), 'F', "#fire"); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (!on() || e.blockList().isEmpty()) return;
        String who = cause(e.getEntity());
        for (Block b : e.blockList()) if (!b.getType().isAir()) removed(b, 'X', who);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (!on() || e.blockList().isEmpty()) return;
        String who = "#" + e.getExplodedBlockState().getType().name().toLowerCase(Locale.ROOT);
        for (Block b : e.blockList()) if (!b.getType().isAir()) removed(b, 'X', who);
    }

    private static String cause(Entity en) {
        if (en == null) return "#explosion";
        String base = "#" + en.getType().name().toLowerCase(Locale.ROOT);
        if (en instanceof TNTPrimed t && t.getSource() instanceof Player p) return base + " (" + p.getName() + ")";
        if (en instanceof Creeper c && c.getTarget() instanceof Player p) return base + " (" + p.getName() + ")";
        return base;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) {
        if (!on()) return;
        Entity en = e.getEntity();
        if (en.getType() == org.bukkit.entity.EntityType.FALLING_BLOCK) return; // sand falling: not grief, and very noisy
        String who = en instanceof Player p ? p.getName() : "#" + en.getType().name().toLowerCase(Locale.ROOT);
        Block b = e.getBlock();
        blockRec(b, 'E', who, b.getBlockData().getAsString(), e.getBlockData().getAsString(), contents(b));
    }

    // ------------------------------------------------------------------ containers (taken / put in)

    private static Location containerSpot(Inventory inv) {
        InventoryHolder h = inv.getHolder(false);
        if (h instanceof DoubleChest dc && dc.getLeftSide() instanceof Container c) return c.getLocation();
        if (h instanceof Container c) return c.getLocation();
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        if (!on() || !(e.getPlayer() instanceof Player p)) return;
        Location l = containerSpot(e.getInventory());
        if (l == null || l.getWorld() == null) return;
        open.put(p.getUniqueId(), new Snap(l.getWorld().getName(), l.getBlockX(), l.getBlockY(), l.getBlockZ(),
                l.getBlock().getBlockData().getAsString(), copy(e.getInventory().getContents())));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        Snap s = open.remove(e.getPlayer().getUniqueId());
        if (s == null || !on()) return;
        List<ItemStack> before = Arrays.asList(s.items()), after = Arrays.asList(copy(e.getInventory().getContents()));
        long now = System.currentTimeMillis();
        for (Map.Entry<ItemStack, Integer> d : diff(before, after).entrySet()) {
            int n = d.getValue();
            if (n == 0) continue;
            ItemStack one = d.getKey();
            int left = Math.abs(n), max = Math.max(1, one.getMaxStackSize());
            while (left > 0) { // whole stacks, so they can be put back
                int k = Math.min(left, max);
                ItemStack st = one.asQuantity(k);
                String b64;
                try { b64 = Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(new ItemStack[]{st})); }
                catch (RuntimeException ex) { b64 = ""; }
                log(new Rec(now, s.world(), s.x(), s.y(), s.z(), n < 0 ? '-' : '+', e.getPlayer().getName(), s.block(),
                        one.getType().getKey().toString() + "*" + k, b64));
                left -= k;
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { inspecting.remove(e.getPlayer().getUniqueId()); }

    private static ItemStack[] copy(ItemStack[] in) {
        ItemStack[] out = new ItemStack[in.length];
        for (int i = 0; i < in.length; i++) out[i] = in[i] == null ? null : in[i].clone();
        return out;
    }

    /** item (one of it) -> after count minus before count. */
    private static Map<ItemStack, Integer> diff(List<ItemStack> before, List<ItemStack> after) {
        List<ItemStack> keys = new ArrayList<>();
        List<int[]> counts = new ArrayList<>();
        for (int side = 0; side < 2; side++) for (ItemStack i : side == 0 ? before : after) {
            if (i == null || i.getType().isAir()) continue;
            int at = -1;
            for (int k = 0; k < keys.size(); k++) if (keys.get(k).isSimilar(i)) { at = k; break; }
            if (at < 0) { keys.add(i.asOne()); counts.add(new int[2]); at = keys.size() - 1; }
            counts.get(at)[side] += i.getAmount();
        }
        Map<ItemStack, Integer> out = new LinkedHashMap<>();
        for (int k = 0; k < keys.size(); k++) out.put(keys.get(k), counts.get(k)[1] - counts.get(k)[0]);
        return out;
    }

    // ------------------------------------------------------------------ the inspector

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInspect(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!inspecting.contains(p.getUniqueId()) || e.getClickedBlock() == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && !(b.getState(false) instanceof Container)) b = b.getRelative(e.getBlockFace());
        Query q = new Query();
        q.world = b.getWorld().getName(); q.cx = b.getX(); q.cy = b.getY(); q.cz = b.getZ(); q.exact = true;
        // a double chest's records are kept at its left half
        if (b.getState(false) instanceof Container c && c.getInventory().getHolder(false) instanceof DoubleChest dc
                && dc.getLeftSide() instanceof Container left) {
            Location l = left.getLocation();
            if (l.getBlockX() != b.getX() || l.getBlockZ() != b.getZ()) {
                Block b2 = b;
                query(q, 2000, first -> {
                    Query q2 = new Query();
                    q2.world = b2.getWorld().getName(); q2.cx = l.getBlockX(); q2.cy = l.getBlockY(); q2.cz = l.getBlockZ(); q2.exact = true;
                    query(q2, 2000, second -> {
                        List<Rec> all = new ArrayList<>();
                        for (Rec r : first) if (r != null) all.add(r);
                        for (Rec r : second) if (r != null) all.add(r);
                        all.sort((x, y) -> Long.compare(y.t, x.t));
                        show(p, all, q, 1, b2.getX() + " " + b2.getY() + " " + b2.getZ());
                    });
                });
                return;
            }
        }
        Block fb = b;
        query(q, 2000, rs -> show(p, rs, q, 1, fb.getX() + " " + fb.getY() + " " + fb.getZ()));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInspectBreak(BlockBreakEvent e) { if (inspecting.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInspectPlace(BlockPlaceEvent e) { if (inspecting.contains(e.getPlayer().getUniqueId())) e.setCancelled(true); }

    // ------------------------------------------------------------------ /co belongs to us while CoreProtect is off

    private boolean takeCo() {
        String mode = plugin.getConfig().getString("ledger.take-co-command", "auto");
        if ("false".equalsIgnoreCase(mode) || "off".equalsIgnoreCase(mode)) return false;
        if ("true".equalsIgnoreCase(mode) || "on".equalsIgnoreCase(mode) || "always".equalsIgnoreCase(mode)) return true;
        return !Bukkit.getPluginManager().isPluginEnabled("CoreProtect");
    }

    private String rewrite(String msg) {
        String body = msg.startsWith("/") ? msg.substring(1) : msg;
        int sp = body.indexOf(' ');
        String label = (sp < 0 ? body : body.substring(0, sp)).toLowerCase(Locale.ROOT);
        if (label.startsWith("coreprotect:")) label = label.substring(12);
        if (!label.equals("co") && !label.equals("core") && !label.equals("coreprotect")) return null;
        if (!takeCo()) return null;
        return "ledger" + (sp < 0 ? "" : body.substring(sp));
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        String r = rewrite(e.getMessage());
        if (r != null) e.setMessage("/" + r);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onConsole(ServerCommandEvent e) {
        String r = rewrite(e.getCommand());
        if (r != null) e.setCommand(r);
    }

    // ------------------------------------------------------------------ commands

    private static String who(CommandSender s) { return s instanceof Player p ? p.getUniqueId().toString() : "#console"; }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission(PERM) && !(s instanceof ConsoleCommandSender)) { s.sendMessage(ChatColor.RED + "Staff only."); return true; }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) { help(s); return true; }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        switch (sub) {
            case "i", "inspect", "inspector" -> {
                if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
                if (inspecting.remove(p.getUniqueId())) p.sendMessage(P + "Inspector " + ChatColor.RED + "off" + ChatColor.GRAY + ".");
                else { inspecting.add(p.getUniqueId()); p.sendMessage(P + "Inspector " + ChatColor.GREEN + "on" + ChatColor.GRAY + ": left-click a block for its history, right-click a chest for what was taken / put in. /co i again to stop."); }
            }
            case "l", "lookup", "page" -> {
                if (rest.length == 1 && rest[0].matches("\\d+") || sub.equals("page")) {
                    int page = rest.length > 0 && rest[0].matches("\\d+") ? Integer.parseInt(rest[0]) : 1;
                    List<Rec> last = lastResults.get(who(s));
                    if (last == null) { s.sendMessage(P + "Nothing looked up yet."); return true; }
                    show(s, last, lastQuery.get(who(s)), page, null);
                    return true;
                }
                Query q = parse(s, rest, false);
                if (q == null) return true;
                s.sendMessage(P + "Looking...");
                query(q, plugin.getConfig().getInt("ledger.max-lookup", 20000), rs -> show(s, rs, q, 1, null));
            }
            case "near" -> {
                if (!(s instanceof Player)) { s.sendMessage("Players only."); return true; }
                String[] a = Arrays.copyOf(rest, rest.length + 1); a[rest.length] = "r:5";
                Query q = parse(s, a, false);
                if (q == null) return true;
                query(q, 5000, rs -> show(s, rs, q, 1, null));
            }
            case "rollback", "rb", "restore", "rs" -> {
                boolean back = sub.startsWith("r") && (sub.equals("rollback") || sub.equals("rb"));
                if (busy) { s.sendMessage(P + ChatColor.RED + "A rollback is already running."); return true; }
                Query q = parse(s, rest, true);
                if (q == null) return true;
                s.sendMessage(P + (back ? "Rolling back" : "Restoring") + "...");
                busy = true;
                query(q, plugin.getConfig().getInt("ledger.max-blocks", 500000), rs -> apply(s, rs, back));
            }
            case "undo" -> undo(s);
            case "purge" -> {
                Query q = parse(s, rest, false);
                if (q == null || !q.hasTime) { s.sendMessage(P + "Use /co purge t:<time>, e.g. t:30d (deletes everything older)."); return true; }
                long cut = q.since;
                io.execute(() -> {
                    flushAll(); closeAll();
                    int n = 0;
                    LocalDate cd = day(cut);
                    File[] worlds = dir.listFiles(File::isDirectory);
                    if (worlds != null) for (File wd : worlds) {
                        File[] fs = wd.listFiles();
                        if (fs != null) for (File f : fs) { LocalDate d = fileDay(f.getName()); if (d != null && d.isBefore(cd) && f.delete()) n++; }
                    }
                    int fn = n;
                    Bukkit.getScheduler().runTask(plugin, () -> s.sendMessage(P + "Deleted " + fn + " day file(s) older than " + cd + "."));
                });
            }
            case "status" -> {
                long bytes = 0; int files = 0;
                File[] worlds = dir.listFiles(File::isDirectory);
                if (worlds != null) for (File wd : worlds) { File[] fs = wd.listFiles(); if (fs != null) for (File f : fs) { bytes += f.length(); files++; } }
                s.sendMessage(P + (on() ? ChatColor.GREEN + "logging" : ChatColor.RED + "off (ledger.enabled)") + ChatColor.GRAY
                        + " · " + files + " files, " + (bytes / 1024 / 1024) + " MB · " + written + " records since start · kept " + keepDays() + " days");
                s.sendMessage(P + "/co is " + (takeCo() ? ChatColor.GREEN + "ours" : ChatColor.YELLOW + "CoreProtect's (it's running)") + ChatColor.GRAY + "; /ledger always works.");
            }
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        s.sendMessage(ChatColor.DARK_AQUA + "--- Ledger (Faultline's CoreProtect) ---");
        s.sendMessage(ChatColor.AQUA + "/co i" + ChatColor.GRAY + " inspector: click blocks / chests for their history");
        s.sendMessage(ChatColor.AQUA + "/co l u:<player> t:<time> r:<radius|#global> a:<action> b:<blocks>" + ChatColor.GRAY + " lookup (/co l <page>)");
        s.sendMessage(ChatColor.AQUA + "/co rollback u:<player> t:<time> r:<radius|#global>" + ChatColor.GRAY + " undo what they did");
        s.sendMessage(ChatColor.AQUA + "/co restore ..." + ChatColor.GRAY + " put it back again · " + ChatColor.AQUA + "/co undo" + ChatColor.GRAY + " undo your last rollback/restore");
        s.sendMessage(ChatColor.AQUA + "/co near" + ChatColor.GRAY + " what changed within 5 blocks · " + ChatColor.AQUA + "/co purge t:30d" + ChatColor.GRAY + " · " + ChatColor.AQUA + "/co status");
        s.sendMessage(ChatColor.GRAY + "time: 30m, 2h, 3d, 1w (or 1d12h) · actions: block, +block, -block, container, +container, -container, explosion, burn · users: names or #tnt, #creeper, #fire, #wither, #enderman");
    }

    private Query parse(CommandSender s, String[] args, boolean rollback) {
        Query q = new Query();
        if (s instanceof Player p) { Location l = p.getLocation(); q.world = l.getWorld().getName(); q.cx = l.getBlockX(); q.cy = l.getBlockY(); q.cz = l.getBlockZ(); }
        for (String a : args) {
            int c = a.indexOf(':');
            if (c < 0) { s.sendMessage(P + ChatColor.RED + "Don't know \"" + a + "\". /co help"); return null; }
            String k = a.substring(0, c).toLowerCase(Locale.ROOT), v = a.substring(c + 1);
            switch (k) {
                case "u", "user", "users", "p", "player" -> {
                    q.users = new HashSet<>();
                    for (String u : v.split(",")) if (!u.isBlank()) q.users.add(u.toLowerCase(Locale.ROOT));
                }
                case "t", "time" -> {
                    long ms = duration(v);
                    if (ms <= 0) { s.sendMessage(P + ChatColor.RED + "Bad time \"" + v + "\" (30m, 2h, 3d, 1w)."); return null; }
                    q.since = System.currentTimeMillis() - ms; q.hasTime = true;
                }
                case "r", "radius" -> {
                    q.hasRadius = true;
                    if (v.equalsIgnoreCase("#global") || v.equalsIgnoreCase("global")) { q.radius = -1; q.world = null; }
                    else if (v.startsWith("#")) { q.radius = -1; q.world = v.substring(1); }
                    else try { q.radius = Math.max(0, Integer.parseInt(v)); } catch (NumberFormatException e) { s.sendMessage(P + ChatColor.RED + "Bad radius \"" + v + "\"."); return null; }
                    if (q.radius >= 0 && !(s instanceof Player)) { s.sendMessage(P + ChatColor.RED + "The console needs r:#global or r:#<world>."); return null; }
                }
                case "a", "action" -> {
                    q.actions = new HashSet<>();
                    for (String x : v.toLowerCase(Locale.ROOT).split(",")) switch (x) {
                        case "block" -> q.actions.addAll(List.of('B', 'P', 'X', 'F', 'E'));
                        case "+block", "place", "placed" -> q.actions.add('P');
                        case "-block", "break", "broke", "broken" -> q.actions.addAll(List.of('B', 'X', 'F'));
                        case "container", "chest" -> q.actions.addAll(List.of('+', '-'));
                        case "+container" -> q.actions.add('+');
                        case "-container", "take", "took" -> q.actions.add('-');
                        case "explosion", "explode", "tnt" -> q.actions.add('X');
                        case "burn", "fire" -> q.actions.add('F');
                        case "entity", "mob" -> q.actions.add('E');
                        default -> { s.sendMessage(P + ChatColor.RED + "Don't know action \"" + x + "\"."); return null; }
                    }
                }
                case "b", "block", "blocks", "i", "include" -> q.blocks = mats(v);
                case "e", "exclude" -> q.exclude = mats(v);
                default -> { s.sendMessage(P + ChatColor.RED + "Don't know \"" + k + ":\". /co help"); return null; }
            }
        }
        if (!q.hasRadius && s instanceof Player) {
            if (q.users == null) q.radius = Math.max(1, plugin.getConfig().getInt("ledger.default-radius", 10));
            else q.world = null; // a player's whole history
        }
        if (!(s instanceof Player) && !q.hasRadius) q.world = null;
        if (rollback && !q.hasTime) { s.sendMessage(P + ChatColor.RED + "A rollback needs a time, e.g. t:2d."); return null; }
        if (rollback && q.users == null && !q.hasRadius && !(s instanceof Player)) { s.sendMessage(P + ChatColor.RED + "Give u:<player> or a radius."); return null; }
        if (rollback && q.users == null && q.radius < 0) { s.sendMessage(P + ChatColor.RED + "Rolling back EVERYONE everywhere is refused: give u:<player> or a radius."); return null; }
        return q;
    }

    private static Set<String> mats(String v) {
        Set<String> out = new HashSet<>();
        for (String x : v.split(",")) if (!x.isBlank()) out.add(mat(x.trim()));
        return out;
    }

    static long duration(String v) {
        long total = 0; String n = "";
        for (char c : v.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isDigit(c) || c == '.') { n += c; continue; }
            if (n.isEmpty()) return -1;
            double d = Double.parseDouble(n); n = "";
            switch (c) {
                case 's' -> total += (long) (d * 1000);
                case 'm' -> total += (long) (d * 60_000);
                case 'h' -> total += (long) (d * 3_600_000);
                case 'd' -> total += (long) (d * 86_400_000);
                case 'w' -> total += (long) (d * 604_800_000);
                default -> { return -1; }
            }
        }
        if (!n.isEmpty()) total += (long) (Double.parseDouble(n) * 3_600_000); // a bare number = hours
        return total;
    }

    // ------------------------------------------------------------------ showing results

    private void show(CommandSender s, List<Rec> rs, Query q, int page, String spot) {
        boolean capped = !rs.isEmpty() && rs.get(0) == null;
        List<Rec> list = new ArrayList<>();
        for (Rec r : rs) if (r != null) list.add(r);
        lastResults.put(who(s), list);
        if (q != null) lastQuery.put(who(s), q);
        int pages = Math.max(1, (list.size() + PAGE - 1) / PAGE);
        page = Math.max(1, Math.min(page, pages));
        s.sendMessage(ChatColor.DARK_AQUA + "----- Ledger" + (spot != null ? " · " + spot : "") + " ----- " + ChatColor.GRAY
                + list.size() + (capped ? "+" : "") + " result(s)");
        if (list.isEmpty()) { s.sendMessage(ChatColor.GRAY + "Nothing logged" + (spot != null ? " here." : " for that.")); return; }
        long now = System.currentTimeMillis();
        for (int i = (page - 1) * PAGE; i < Math.min(list.size(), page * PAGE); i++) {
            Rec r = list.get(i);
            String what = switch (r.a) {
                case 'B' -> ChatColor.RED + "broke " + ChatColor.WHITE + mat(r.old);
                case 'P' -> ChatColor.GREEN + "placed " + ChatColor.WHITE + mat(r.neu) + (mat(r.old).equals("air") || mat(r.old).equals("cave_air") ? "" : ChatColor.GRAY + " over " + mat(r.old));
                case 'X' -> ChatColor.RED + "blew up " + ChatColor.WHITE + mat(r.old);
                case 'F' -> ChatColor.GOLD + "burned " + ChatColor.WHITE + mat(r.old);
                case 'E' -> ChatColor.YELLOW + "changed " + ChatColor.WHITE + mat(r.old) + ChatColor.GRAY + " -> " + ChatColor.WHITE + mat(r.neu);
                case '-' -> ChatColor.RED + "took " + ChatColor.WHITE + amount(r.neu) + ChatColor.GRAY + " from " + mat(r.old);
                case '+' -> ChatColor.GREEN + "put in " + ChatColor.WHITE + amount(r.neu) + ChatColor.GRAY + " to " + mat(r.old);
                default -> ChatColor.GRAY + "?";
            };
            s.sendMessage(ChatColor.GRAY + age(now - r.t) + " " + ChatColor.AQUA + r.actor + " " + what
                    + (spot != null ? "" : ChatColor.DARK_GRAY + " (" + r.x + " " + r.y + " " + r.z + " " + r.world + ")"));
        }
        if (pages > 1) s.sendMessage(ChatColor.GRAY + "Page " + page + "/" + pages + " · /co l <page>");
    }

    private static String amount(String neu) {
        int st = neu.indexOf('*');
        return st < 0 ? mat(neu) : neu.substring(st + 1) + " x " + mat(neu.substring(0, st));
    }

    private static String age(long ms) {
        double m = ms / 60000.0;
        if (m < 1) return (ms / 1000) + "s ago";
        if (m < 60) return String.format(Locale.ROOT, "%.0fm ago", m);
        if (m < 1440) return String.format(Locale.ROOT, "%.1fh ago", m / 60);
        return String.format(Locale.ROOT, "%.1fd ago", m / 1440);
    }

    // ------------------------------------------------------------------ rollback / restore

    private void apply(CommandSender s, List<Rec> found, boolean back) {
        List<Rec> rs = new ArrayList<>();
        boolean capped = false;
        for (Rec r : found) { if (r == null) capped = true; else rs.add(r); }
        if (capped) { busy = false; s.sendMessage(P + ChatColor.RED + "Too many changes (over ledger.max-blocks). Narrow it down (shorter t:, smaller r:)."); return; }
        if (rs.isEmpty()) { busy = false; s.sendMessage(P + "Nothing to " + (back ? "roll back" : "restore") + "."); return; }
        if (!back) Collections.reverse(rs); // restore: oldest first; rollback: newest first (the oldest's "before" wins)
        // load every chunk first (async), hold them with tickets while the blocks change
        Map<String, Set<Long>> chunks = new HashMap<>();
        for (Rec r : rs) chunks.computeIfAbsent(r.world, w -> new HashSet<>()).add(((long) (r.x >> 4) << 32) ^ ((r.z >> 4) & 0xffffffffL));
        List<CompletableFuture<Chunk>> loads = new ArrayList<>();
        List<Chunk> held = new ArrayList<>();
        for (Map.Entry<String, Set<Long>> e : chunks.entrySet()) {
            World w = Bukkit.getWorld(e.getKey());
            if (w == null) continue;
            for (long k : e.getValue()) {
                int cx = (int) (k >> 32), cz = (int) k;
                try { loads.add(w.getChunkAtAsync(cx, cz, false)); }
                catch (RuntimeException ex) { loads.add(CompletableFuture.completedFuture(w.getChunkAt(cx, cz))); }
            }
        }
        CompletableFuture.allOf(loads.toArray(new CompletableFuture[0])).handle((v, err) -> null).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> {
            for (CompletableFuture<Chunk> f : loads) {
                Chunk c = f.getNow(null);
                try { if (c != null && c.addPluginChunkTicket(plugin)) held.add(c); } catch (RuntimeException ignored) { }
            }
            List<Undo> undone = new ArrayList<>();
            Deque<Rec> todo = new ArrayDeque<>(rs);
            int[] counts = new int[3]; // blocks, items, skipped
            int per = Math.max(200, plugin.getConfig().getInt("ledger.blocks-per-tick", 4000));
            Bukkit.getScheduler().runTaskTimer(plugin, task -> {
                try {
                    for (int i = 0; i < per && !todo.isEmpty(); i++) one(todo.poll(), back, undone, counts);
                } catch (RuntimeException ex) {
                    plugin.getLogger().warning("[Ledger] rollback step failed: " + ex);
                }
                if (!todo.isEmpty()) return;
                task.cancel();
                for (Chunk c : held) try { c.removePluginChunkTicket(plugin); } catch (RuntimeException ignored) { }
                undo.put(who(s), undone);
                busy = false;
                s.sendMessage(P + ChatColor.GREEN + (back ? "Rolled back " : "Restored ") + counts[0] + " block change(s)"
                        + (counts[1] > 0 ? " and " + counts[1] + " container change(s)" : "")
                        + (counts[2] > 0 ? ChatColor.GRAY + " (" + counts[2] + " skipped: unloaded world / not a container any more)" : "")
                        + ChatColor.GRAY + ". /co undo to reverse it.");
                plugin.getLogger().info("[Ledger] " + s.getName() + (back ? " rolled back " : " restored ") + counts[0] + " blocks, " + counts[1] + " container changes");
            }, 1L, 1L);
        }));
    }

    private void one(Rec r, boolean back, List<Undo> undone, int[] counts) {
        World w = Bukkit.getWorld(r.world);
        if (w == null) { counts[2]++; return; }
        Block b = w.getBlockAt(r.x, r.y, r.z);
        if (r.block()) {
            String target = back ? r.old : r.neu;
            BlockData bd;
            try { bd = Bukkit.createBlockData(target); } catch (IllegalArgumentException e) { counts[2]++; return; }
            undone.add(new Undo(r.world, r.x, r.y, r.z, b.getBlockData(), b.getState(false) instanceof Container c ? copy(own(c).getContents()) : null));
            if (b.getState(false) instanceof Container c) own(c).clear(); // never spill what's in a chest we replace
            if (b.getType() != bd.getMaterial()) b.setType(bd.getMaterial(), false);
            b.setBlockData(bd, false);
            // a container that was broken / blown up comes back with what was in it
            if (back && !r.extra.isEmpty() && (r.a == 'B' || r.a == 'X' || r.a == 'F' || r.a == 'E') && b.getState(false) instanceof Container c) {
                ItemStack[] items = items(r.extra);
                if (items != null) {
                    Inventory inv = own(c);
                    for (int i = 0; i < Math.min(items.length, inv.getSize()); i++) inv.setItem(i, items[i]);
                }
            }
            counts[0]++;
            return;
        }
        if (r.a == '+' || r.a == '-') {
            if (!(b.getState(false) instanceof Container c)) { counts[2]++; return; }
            ItemStack[] it = items(r.extra);
            if (it == null || it.length == 0 || it[0] == null) { counts[2]++; return; }
            Inventory inv = c.getInventory();
            undone.add(new Undo(r.world, r.x, r.y, r.z, b.getBlockData(), copy(own(c).getContents())));
            boolean giveBack = (r.a == '-') == back; // rollback a take / restore a put-in = add it
            if (giveBack) {
                Map<Integer, ItemStack> left = inv.addItem(it[0].clone());
                for (ItemStack l : left.values()) w.dropItemNaturally(b.getLocation().add(0.5, 1, 0.5), l);
            } else inv.removeItem(it[0].clone());
            counts[1]++;
        }
    }

    private void undo(CommandSender s) {
        List<Undo> list = undo.remove(who(s));
        if (list == null || list.isEmpty()) { s.sendMessage(P + "Nothing to undo."); return; }
        if (busy) { s.sendMessage(P + ChatColor.RED + "A rollback is running."); undo.put(who(s), list); return; }
        List<Undo> rev = new ArrayList<>(list);
        Collections.reverse(rev);
        Iterator<Undo> it = rev.iterator();
        busy = true;
        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            for (int i = 0; i < 4000 && it.hasNext(); i++) {
                Undo u = it.next();
                World w = Bukkit.getWorld(u.world());
                if (w == null) continue;
                Block b = w.getBlockAt(u.x(), u.y(), u.z());
                if (b.getState(false) instanceof Container c) own(c).clear();
                if (b.getType() != u.before().getMaterial()) b.setType(u.before().getMaterial(), false);
                b.setBlockData(u.before(), false);
                if (u.contents() != null && b.getState(false) instanceof Container c) {
                    Inventory inv = own(c); ItemStack[] cs = u.contents();
                    for (int k = 0; k < Math.min(cs.length, inv.getSize()); k++) inv.setItem(k, cs[k] == null ? null : cs[k].clone());
                }
            }
            if (it.hasNext()) return;
            task.cancel();
            busy = false;
            s.sendMessage(P + ChatColor.GREEN + "Undone (" + list.size() + " changes).");
        }, 1L, 1L);
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission(PERM)) return List.of();
        if (args.length == 1) return pre(args[0], List.of("inspect", "lookup", "rollback", "restore", "undo", "near", "purge", "status", "help"));
        String last = args[args.length - 1].toLowerCase(Locale.ROOT);
        if (last.startsWith("u:")) {
            List<String> out = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) out.add("u:" + p.getName());
            out.addAll(List.of("u:#tnt", "u:#creeper", "u:#fire", "u:#wither", "u:#enderman"));
            return pre(last, out);
        }
        if (last.startsWith("a:")) return pre(last, List.of("a:block", "a:+block", "a:-block", "a:container", "a:+container", "a:-container", "a:explosion", "a:burn"));
        if (last.startsWith("r:")) return pre(last, List.of("r:10", "r:25", "r:50", "r:#global"));
        if (last.startsWith("t:")) return pre(last, List.of("t:1h", "t:6h", "t:1d", "t:3d", "t:1w"));
        return pre(last, List.of("u:", "t:", "r:", "a:", "b:", "e:"));
    }

    private static List<String> pre(String start, List<String> all) {
        Set<String> out = new LinkedHashSet<>();
        for (String a : all) if (a.toLowerCase(Locale.ROOT).startsWith(start.toLowerCase(Locale.ROOT))) out.add(a);
        return new ArrayList<>(out);
    }
}
