package net.faultlinesmp.world;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.persistence.PersistentDataType;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static net.faultlinesmp.world.WorldGen.Blocks.bd;

/**
 * THE MODERN PORTAL (2.0, the owner's build "Modern_Portal" by abfielder): the ONLY way into the prison. One copy stands in the
 * Overworld's Missing Chunks (Broken Lands, the 54 degree wedge), one at the east end of the prison's lake cavern in the Nether,
 * and each leads only to the other. Half of each is whole, the other half is broken the way the Missing Chunks are: rows torn
 * sideways, cubes gone, missing-texture checker, blocks from the debug world, a floating copy of itself hanging above.
 * No other portal reaches the prison's part of the Nether, and no portal can be lit near it (or near either copy).
 * The Nether copy is drawn with the prison (pure, {@link #paintNether}); the Overworld copy is put in the first time each of its
 * chunks loads (most of the Farlands was generated before it existed).
 */
final class ModernPortal implements Listener {
    static final int SX = 46, SY = 56, SZ = 71;          // the schematic's size
    static final int PLANE = 20, MID = 35;               // the portal's plane (schematic x) and its middle (schematic z)
    // the Nether copy, in prison space (InfernalPrison): schematic x 0 at NX, z 0 at NZ, y 0 at NY (its platform, y 5, at PAD_TOP)
    static final int NX = 214, NZ = 90 - MID, PAD_TOP = 40, NY = PAD_TOP - 5;
    // the Overworld copy, in world coordinates (the Missing Chunks, atan2(z, x) = 54 degrees, Chebyshev 6000)
    static final int OX = 4337, OZ = 5965, OY = Broken.FLOOR - 5;
    static final int VERSION = 1;
    static final int ZONE = 450;                          // no other portal reaches the Nether within this far of the prison

    private static volatile Schematic sch;
    private static BlockData[] pal;
    static volatile boolean ready;
    private static BlockData AIR, STONE, DIRT, SANDSTONE, ANDESITE, MAGENTA, BLACK, PURPLE_GLASS, PORTAL;
    /** Schematic cells of the portal's own purple blocks (whole and broken halves both keep it working). */
    private static final List<int[]> PORTAL_CELLS = new ArrayList<>();

    static synchronized void load(Logger log) {
        if (ready) return;
        try (InputStream in = ModernPortal.class.getResourceAsStream("/portal/modern_portal.litematic")) {
            if (in == null) throw new java.io.IOException("missing /portal/modern_portal.litematic");
            Schematic s = Schematic.read("modern_portal", in);
            if (s.sx != SX || s.sy != SY || s.sz != SZ) throw new IllegalStateException("unexpected size " + s.sx + "x" + s.sy + "x" + s.sz);
            AIR = bd("minecraft:air"); STONE = bd("minecraft:stone"); DIRT = bd("minecraft:dirt"); SANDSTONE = bd("minecraft:sandstone");
            ANDESITE = bd("minecraft:andesite"); MAGENTA = bd("minecraft:magenta_concrete"); BLACK = bd("minecraft:black_concrete");
            PURPLE_GLASS = bd("minecraft:purple_stained_glass"); PORTAL = bd("minecraft:nether_portal[axis=z]");
            BlockData[] p = new BlockData[s.paletteNames.length];
            for (int i = 0; i < p.length; i++) {
                String n = s.paletteNames[i], base = n.contains("[") ? n.substring(0, n.indexOf('[')) : n;
                // the build's hidden redstone corner (pistons under the lawn) is made inert
                if (base.endsWith("redstone_wire")) n = "minecraft:air";
                else if (base.endsWith("sticky_piston") || base.endsWith(":target") || base.endsWith(":piston")) n = "minecraft:stone";
                p[i] = bd(n);
            }
            sch = s; pal = p;
            PORTAL_CELLS.clear();
            for (int x = 0; x < SX; x++) for (int z = 0; z < SZ; z++) for (int y = 0; y < SY; y++) {
                int i = s.find(x, y, z);
                if (i >= 0 && p[i].getMaterial() == Material.NETHER_PORTAL) PORTAL_CELLS.add(new int[]{x, y, z});
            }
            ready = true;
            log.info("[ModernPortal] loaded: " + PORTAL_CELLS.size() + " portal blocks; Overworld copy at " + (OX + PLANE) + " " + (OY + 10) + " " + (OZ + MID)
                    + ", Nether copy at the prison (" + netherX(PLANE) + " " + (NY + 10) + " " + netherZ(MID) + ")");
        } catch (Throwable t) { log.warning("[ModernPortal] couldn't load the build: " + t); }
    }

    // ------------------------------------------------------------------ the look (pure: the same on every server, both copies)

    private static BlockData raw(int sx, int sy, int sz) { int i = sch.find(sx, sy, sz); return i < 0 ? null : pal[i]; }
    private static long h(int a, int b, int c, int salt) { return WorldGen.hash3(0x60D7A1L, a, b, c, salt); }
    /** The broken half: everything south of a wavy line through the portal's middle. */
    static boolean broken(int sx, int sy, int sz) { return sz > MID + 2 + 3 * Math.sin(sy / 4.0) + 2 * Math.sin(sx / 3.0 + 1); }
    /** The portal's own plane is never broken: it has to work. */
    private static boolean spine(int sx) { return sx == PLANE; }
    /** The A-frame round it (its faces break, but never slide: the frame stays in one piece). */
    private static boolean frame(int sx) { return Math.abs(sx - PLANE) <= 2; }

    /** What stands at a schematic cell (null = nothing: air). */
    static BlockData cell(int sx, int sy, int sz) {
        BlockData d = cell0(sx, sy, sz);
        if (d == null) return null;
        Material m = d.getMaterial();
        if (m.hasGravity()) {                                // sand / gravel never hang over nothing
            BlockData u = sy == 0 ? STONE : cell0(sx, sy - 1, sz);
            if (u == null || !u.getMaterial().isSolid()) return m == Material.GRAVEL ? ANDESITE : SANDSTONE;
        }
        return d;
    }
    private static BlockData cell0(int sx, int sy, int sz) {
        if (sx < 0 || sz < 0 || sx >= SX || sz >= SZ || sy < 0 || sy >= SY + 12) return null;
        if (!broken(sx, sy, sz) || spine(sx) || sy < 3) return sy < SY ? raw(sx, sy, sz) : null;
        // the tear: rows three high slide sideways
        int shift = (int) Math.floorMod(h(sy / 3, sz / 7, 0, 1), 5) - 2;
        int ssx = sx - shift;
        if (frame(sx) || ssx < 0 || ssx >= SX || frame(ssx)) ssx = sx;
        int ssz = sz;
        if (frame(sx)) {                                     // the A-frame's broken side tears up and down its slope instead (rows of three, +-2 along z)
            int t = sz - ((int) Math.floorMod(h(sy / 3, sx, 7, 4), 5) - 2);
            if (t >= 0 && t < SZ && broken(sx, sy, t)) ssz = t;
        }
        BlockData d = sy < SY ? raw(ssx, sy, ssz) : null;
        long c = frame(sx) ? h(sx >> 1, sy >> 1, sz >> 1, 5) : h(sx >> 2, sy >> 2, sz >> 2, 2);
        if (d == null || d.getMaterial().isAir()) {
            // "lag": a copy of the build hangs 11 higher, in pieces
            if ((c & 7) == 0 && sy >= 16) {
                BlockData g = sy - 11 < SY ? raw(sx, sy - 11, sz) : null;
                if (g != null && g.getMaterial().isSolid() && g.getMaterial() != Material.OBSIDIAN) return skin(g, sx, sy, sz, c);
            }
            return d;
        }
        if (sy >= 6 && (c & 15) == 3 && d.getMaterial() != Material.OBSIDIAN) return AIR;            // a missing cube
        return skin(d, sx, sy, sz, c);
    }
    private static BlockData skin(BlockData d, int sx, int sy, int sz, long c) {
        Material m = d.getMaterial();
        if (m == Material.NETHER_PORTAL || m == Material.OBSIDIAN || !m.isSolid() && m != Material.CHORUS_PLANT && m != Material.CHORUS_FLOWER) return d;
        boolean a = ((sx + sy + sz) & 1) == 0;
        if (m == Material.CHORUS_PLANT || m == Material.CHORUS_FLOWER) return a ? MAGENTA : PURPLE_GLASS;      // the plants: wrong-texture glass
        if (((c >>> 4) & (frame(sx) ? 1 : 3)) == 0) return a ? MAGENTA : BLACK;                                // missing texture (half the frame's broken side)
        if (((c >>> 8) & 15) == 1 && Broken.DEBUG_BLOCKS.length > 0)
            return Broken.DEBUG_BLOCKS[(int) Math.floorMod(h(sx, sy, sz, 3), Broken.DEBUG_BLOCKS.length)];     // the wrong block
        return d;
    }

    /** Where to stand at a schematic column (the schematic y of the feet), for arrivals. */
    static int stand(int sx, int sz) {
        for (int y = 30; y >= 1; y--) {
            BlockData u = cell(sx, y - 1, sz), a = cell(sx, y, sz), b = cell(sx, y + 1, sz);
            if (u != null && u.getMaterial().isSolid() && u.getMaterial() != Material.NETHER_PORTAL && (a == null || a.getMaterial().isAir()) && (b == null || b.getMaterial().isAir())) return y;
        }
        return 12;
    }

    // ------------------------------------------------------------------ the Nether copy (drawn with the prison)

    static int netherX(int sx) { return Infernal.CX + InfernalPrison.PXS + NX + sx; }
    static int netherZ(int sz) { return Infernal.CZ + NZ + sz; }

    /** Called from InfernalPrison.paint with f.sx = the prison's shift (prison space). */
    static void paintNether(Infernal.Buf f) {
        if (!ready || !f.touches(NX, NZ, NX + SX - 1, NZ + SZ - 1)) return;
        int bx0 = f.bx - f.sx;
        for (int x = Math.max(NX, bx0); x <= Math.min(NX + SX - 1, bx0 + 15); x++) for (int z = Math.max(NZ, f.bz); z <= Math.min(NZ + SZ - 1, f.bz + 15); z++) {
            int sx = x - NX, sz = z - NZ;
            for (int sy = 0; sy < SY + 12; sy++) {
                BlockData d = cell(sx, sy, sz);
                if (d != null) f.set(x, NY + sy, z, d);
                else if (sy >= 1 && sy < SY) f.set(x, NY + sy, z, AIR);          // (never up into the cavern's roof)
            }
        }
    }

    // ------------------------------------------------------------------ the live side

    private final FaultlineWorld plugin;
    private final NamespacedKey placed;
    private final Map<UUID, Long> lastTrip = new HashMap<>();

    ModernPortal(FaultlineWorld plugin) {
        this.plugin = plugin;
        this.placed = new NamespacedKey(plugin, "modern_portal");
        load(plugin.getLogger());
        Bukkit.getScheduler().runTaskLater(plugin, () -> { World w = over(); if (w != null) for (Chunk c : w.getLoadedChunks()) consider(c); }, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::upkeep, 100L, 40L);
    }

    World over() { for (World w : Bukkit.getWorlds()) if (w.getGenerator() instanceof WorldGen) return w; return null; }
    World nether() { return plugin.infernal != null ? plugin.infernal.world() : null; }

    /** Is (world x, y, z) inside one of the two copies? 0 = no, 1 = the Overworld's, 2 = the Nether's. */
    int site(World w, int x, int y, int z, int m) {
        if (w == null) return 0;
        if (w.equals(over()) && x >= OX - m && x < OX + SX + m && z >= OZ - m && z < OZ + SZ + m && y >= OY - m && y < OY + SY + 12 + m) return 1;
        if (w.equals(nether()) && x >= netherX(0) - m && x < netherX(SX) + m && z >= netherZ(0) - m && z < netherZ(SZ) + m && y >= NY - m && y < NY + SY + 12 + m) return 2;
        return 0;
    }
    int site(Location l, int m) { return l == null ? 0 : site(l.getWorld(), l.getBlockX(), l.getBlockY(), l.getBlockZ(), m); }

    /** In the Nether, near the prison (no portal but ours leads here, none can be lit here). */
    boolean prisonZone(Location l) {
        if (l == null || l.getWorld() == null || !l.getWorld().equals(nether())) return false;
        int x = l.getBlockX() - Infernal.CX - InfernalPrison.PXS, z = l.getBlockZ() - Infernal.CZ;
        return x >= InfernalPrison.X0 - ZONE && x <= InfernalPrison.CE + ZONE && z >= InfernalPrison.Z0 - ZONE && z <= InfernalPrison.Z1 + ZONE;
    }

    Location arrival(boolean toNether) {
        if (toNether) {
            World w = nether(); if (w == null) return null;
            int sx = PLANE - 5, sz = MID - 6;
            return new Location(w, netherX(sx) + 0.5, NY + stand(sx, sz), netherZ(sz) + 0.5, 90f, 0f);       // facing west, toward the prison
        }
        World w = over(); if (w == null) return null;
        int sx = PLANE + 5, sz = MID - 6;
        return new Location(w, OX + sx + 0.5, OY + stand(sx, sz), OZ + sz + 0.5, -90f, 0f);
    }

    // ---- putting the Overworld copy in

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunk(ChunkLoadEvent e) { if (e.getWorld().equals(over())) consider(e.getChunk()); }

    private void consider(Chunk ch) {
        if (!ready) return;
        int bx = ch.getX() << 4, bz = ch.getZ() << 4;
        if (bx + 15 < OX || bx > OX + SX - 1 || bz + 15 < OZ || bz > OZ + SZ - 1) return;
        Integer v = ch.getPersistentDataContainer().get(placed, PersistentDataType.INTEGER);
        if (v != null && v >= VERSION) return;
        World w = ch.getWorld();
        for (int x = Math.max(OX, bx); x <= Math.min(OX + SX - 1, bx + 15); x++) for (int z = Math.max(OZ, bz); z <= Math.min(OZ + SZ - 1, bz + 15); z++) {
            int sx = x - OX, sz = z - OZ;
            for (int sy = 0; sy < SY + 12; sy++) {
                BlockData d = cell(sx, sy, sz);
                if (d == null) { if (sy >= 1) d = AIR; else continue; }
                Block b = w.getBlockAt(x, OY + sy, z);
                if (!b.getBlockData().matches(d)) b.setBlockData(d, false);
            }
            // the whole half stands on ground; under the broken half the Missing Chunks show through
            if (!broken(sx, 4, sz)) for (int y = OY - 1, n = 0; y > w.getMinHeight() && n < 60; y--, n++) {
                Block b = w.getBlockAt(x, y, z);
                if (b.getType().isSolid()) break;
                b.setBlockData(n < 3 ? DIRT : STONE, false);
            }
        }
        ch.getPersistentDataContainer().set(placed, PersistentDataType.INTEGER, VERSION);
    }

    // ---- the only way in, the only way out

    @EventHandler(priority = EventPriority.LOW)
    public void onPortal(PlayerPortalEvent e) {
        if (e.getCause() != PlayerTeleportEvent.TeleportCause.NETHER_PORTAL) return;
        Player p = e.getPlayer();
        int s = site(p.getLocation(), 1);
        if (s != 0) {                                     // (the event only fires from portal blocks: ours, here)
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            if (now - lastTrip.getOrDefault(p.getUniqueId(), 0L) < 3000) return;
            lastTrip.put(p.getUniqueId(), now);
            Location to = arrival(s == 1);
            if (to == null) { p.sendMessage(ChatColor.RED + "The portal flickers. Nothing is on the other side right now."); return; }
            p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 60, 0.6, 1, 0.6, 0.1);
            p.teleportAsync(to, PlayerTeleportEvent.TeleportCause.NETHER_PORTAL).thenAccept(ok -> {
                if (!ok) return;
                p.playSound(p.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.35f, s == 1 ? 0.7f : 1.3f);
                if (s == 1) p.sendTitle(ChatColor.DARK_RED + "The Prison", ChatColor.GRAY + "the only way in, the only way out", 10, 50, 20);
            });
            return;
        }
        // every other portal: never to the prison
        if (prisonZone(e.getTo()) || prisonZone(e.getFrom())) {
            e.setCancelled(true);
            p.sendMessage(ChatColor.RED + "This portal can't reach there. Only the Modern Portal leads to the prison.");
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onEntityPortal(EntityPortalEvent e) {
        if (site(e.getFrom(), 1) != 0 || prisonZone(e.getTo()) || prisonZone(e.getFrom())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPortalMade(PortalCreateEvent e) {
        for (org.bukkit.block.BlockState b : e.getBlocks()) if (prisonZone(b.getLocation()) || site(b.getLocation(), 24) != 0) {
            e.setCancelled(true);
            if (e.getEntity() instanceof Player p) p.sendMessage(ChatColor.RED + "No portal can be opened here.");
            return;
        }
    }

    // ---- it never falls apart

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPhysics(BlockPhysicsEvent e) { Block b = e.getBlock(); if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 0) != 0) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { Block b = e.getBlock(), t = e.getToBlock(); if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 0) != 0 || site(t.getWorld(), t.getX(), t.getY(), t.getZ(), 0) != 0) e.setCancelled(true); }

    /** The Overworld copy can't be broken (the Nether's is the prison's: protected there). Creative players may. */
    private boolean guarded(Player p, Block b) { return p.getGameMode() != GameMode.CREATIVE && site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) == 1; }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { if (guarded(e.getPlayer(), e.getBlock())) { e.setCancelled(true); e.getPlayer().sendMessage(ChatColor.RED + "The Modern Portal can't be broken."); } }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) { if (guarded(e.getPlayer(), e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(b -> site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { e.blockList().removeIf(b -> site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0); }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0) { e.setCancelled(true); return; } }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonBack(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (site(b.getWorld(), b.getX(), b.getY(), b.getZ(), 2) != 0) { e.setCancelled(true); return; } }

    /** Every 2 s with someone near: any of the portal's own blocks that went missing are put back (only into air). */
    private void upkeep() {
        if (!ready) return;
        lastTrip.values().removeIf(t -> System.currentTimeMillis() - t > 60_000);
        mend(over(), OX, OY, OZ);
        World n = nether();
        if (n != null) mend(n, netherX(0), NY, netherZ(0));
    }
    private void mend(World w, int x0, int y0, int z0) {
        if (w == null || !w.isChunkLoaded((x0 + PLANE) >> 4, (z0 + MID) >> 4)) return;
        Location mid = new Location(w, x0 + PLANE, y0 + 15, z0 + MID);
        boolean near = false;
        for (Player p : w.getPlayers()) if (p.getLocation().distanceSquared(mid) < 80 * 80) { near = true; break; }
        if (!near) return;
        for (int[] c : PORTAL_CELLS) {
            if (!w.isChunkLoaded((x0 + c[0]) >> 4, (z0 + c[2]) >> 4)) continue;
            Block b = w.getBlockAt(x0 + c[0], y0 + c[1], z0 + c[2]);
            if (b.getType() != Material.NETHER_PORTAL && b.getType().isAir()) b.setBlockData(PORTAL, false);
        }
    }

    // ---- /fworld portal

    boolean command(CommandSender s, String[] a) {
        if (!s.hasPermission("faultlineworld.admin") && !(s instanceof org.bukkit.command.ConsoleCommandSender)) { s.sendMessage(ChatColor.RED + "Admins only."); return true; }
        String what = a.length > 1 ? a[1].toLowerCase(java.util.Locale.ROOT) : "";
        if (what.equals("over") || what.equals("overworld") || what.equals("nether")) {
            if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
            Location to = arrival(what.equals("nether"));
            if (to == null) { s.sendMessage(ChatColor.RED + "That world isn't loaded."); return true; }
            p.teleportAsync(to);
            s.sendMessage(ChatColor.GOLD + "[ModernPortal] " + to.getWorld().getName() + " " + to.getBlockX() + " " + to.getBlockY() + " " + to.getBlockZ());
            return true;
        }
        s.sendMessage(ChatColor.GOLD + "[ModernPortal] " + (ready ? "loaded" : "NOT loaded (see the console)") + ". Overworld copy: " + (OX + PLANE) + " " + (OY + 10) + " " + (OZ + MID)
                + " (Missing Chunks). Nether copy: " + netherX(PLANE) + " " + (NY + 10) + " " + netherZ(MID) + " (the prison's east end). /fworld portal <over|nether>");
        return true;
    }
}
