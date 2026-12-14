package net.faultlinesmp.kingdoms;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityCombustByEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityEvent;
import org.bukkit.event.entity.EntityKnockbackByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerFishEvent;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Grace really protects. {@link FaultlineKingdoms#blocked} only stopped hits it could trace to a player, so players on grace
 * (new-player PvP Shield, a faction / server grace) still died to other players through: TNT minecarts, end crystals, beds /
 * respawn anchors, lightning, lava / fire put down next to them, knockback (wind charges, punches) off ledges or into lava,
 * fishing rods, and combat-log kills (DonutCombat / PvPManager tagged them on a cancelled hit, then killed them on logout).
 *
 * Here, for a protected victim: every hit traced to a player is cancelled at LOWEST (before combat plugins tag) and again at
 * HIGHEST (in case something un-cancelled it); carts / crystals / lightning / dispenser TNT / bed + anchor blasts never hurt
 * them; player knockback and rod pulls are cancelled; nobody else may pour lava, light fire or place TNT / magma / webs / fire
 * within `grace-armor.radius` 4 of them; and for `grace-armor.threat-seconds` 15 after any of those tries, the "indirect"
 * damage a player could set up (fall, void, fire, lava, suffocation, drowning, cactus, freezing, falling blocks, magic) is
 * cancelled too (the void puts them back at spawn). They're taken out of combat every second. A grace player who still
 * dies to a player is logged with the cause, so any hole left shows up in the console.
 */
final class GraceArmor implements Listener {

    private final FaultlineKingdoms plugin;
    private final Map<UUID, Long> threat = new HashMap<>();
    private Method untag;
    private boolean untagLooked;

    GraceArmor(FaultlineKingdoms plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 20L);
    }

    boolean on() { return plugin.getConfig().getBoolean("grace-armor.enabled", true); }
    double radius() { return Math.max(1, plugin.getConfig().getDouble("grace-armor.radius", 4)); }
    long threatMs() { return Math.max(0, plugin.getConfig().getLong("grace-armor.threat-seconds", 15)) * 1000L; }

    static boolean safe(Player p) {
        return p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR && FaultlineKingdoms.protectedNow(p);
    }

    private void threatened(Player v) { threat.put(v.getUniqueId(), System.currentTimeMillis() + threatMs()); }
    private boolean underThreat(Player v) { Long t = threat.get(v.getUniqueId()); return t != null && t > System.currentTimeMillis(); }

    /** A player behind this entity (more than FaultlineKingdoms.playerBehind: fireworks, wind charges, fishing hooks). */
    static Player behind(Entity e) {
        Player p = FaultlineKingdoms.playerBehind(e);
        if (p != null) return p;
        return null;
    }

    /** Things only a player sets off, whoever they belong to: they never hurt someone on grace. */
    static boolean playerWeapon(Entity d) {
        return d instanceof ExplosiveMinecart || d instanceof EnderCrystal || d instanceof LightningStrike
                || d instanceof TNTPrimed || d instanceof Firework || d instanceof WindCharge;
    }

    // ---------------------------------------------------------------- direct and weapon damage

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void early(EntityDamageByEntityEvent e) { judge(e); }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void late(EntityDamageByEntityEvent e) { if (!e.isCancelled()) judge(e); }

    private void judge(EntityDamageByEntityEvent e) {
        if (!on() || !(e.getEntity() instanceof Player v) || !safe(v)) return;
        Entity d = e.getDamager();
        Player a = behind(d);
        if (a != null && !a.equals(v)) {
            e.setCancelled(true);
            threatened(v);
            return;
        }
        if (playerWeapon(d)) { e.setCancelled(true); threatened(v); }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void indirect(EntityDamageEvent e) {
        if (!on() || !(e.getEntity() instanceof Player v) || !safe(v)) return;
        EntityDamageEvent.DamageCause c = e.getCause();
        if (c == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION) { e.setCancelled(true); threatened(v); return; } // beds, anchors
        if (c == EntityDamageEvent.DamageCause.LIGHTNING) { e.setCancelled(true); return; }
        if (!underThreat(v) || e instanceof EntityDamageByEntityEvent) return;
        switch (c.name()) {
            case "FALL", "FIRE", "FIRE_TICK", "LAVA", "HOT_FLOOR", "CAMPFIRE", "SUFFOCATION", "DROWNING", "CONTACT",
                 "FREEZE", "FALLING_BLOCK", "MAGIC", "POISON", "WITHER", "CRAMMING", "FLY_INTO_WALL" -> {
                e.setCancelled(true);
                if (c.name().contains("FIRE") || c.name().equals("LAVA")) v.setFireTicks(0);
            }
            case "VOID" -> {
                e.setCancelled(true);
                Location s = v.getWorld().getSpawnLocation();
                v.setFallDistance(0);
                v.teleport(s.getWorld().getHighestBlockAt(s).getLocation().add(0.5, 1, 0.5));
            }
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBurn(EntityCombustByEntityEvent e) {
        if (!on() || !(e.getEntity() instanceof Player v) || !safe(v)) return;
        Player a = behind(e.getCombuster());
        if (a != null && !a.equals(v)) { e.setCancelled(true); threatened(v); }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onKnockback(EntityKnockbackByEntityEvent e) {
        if (!on() || !(((EntityEvent) e).getEntity() instanceof Player v) || !safe(v)) return;
        Entity src = e.getSourceEntity();
        Player a = behind(src);
        if ((a != null && !a.equals(v)) || playerWeapon(src)) { e.setCancelled(true); threatened(v); }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onRod(PlayerFishEvent e) {
        if (!on() || e.getState() != PlayerFishEvent.State.CAUGHT_ENTITY) return;
        if (e.getCaught() instanceof Player v && !v.equals(e.getPlayer()) && safe(v)) {
            e.setCancelled(true);
            threatened(v);
            e.getPlayer().sendActionBar(ChatColor.RED + v.getName() + " is under grace.");
        }
    }

    // ---------------------------------------------------------------- traps put down next to them

    private Player graceNear(Location at, Player not) {
        double r = radius();
        for (Player v : at.getWorld().getPlayers())
            if (!v.equals(not) && safe(v) && v.getLocation().distanceSquared(at) <= r * r) return v;
        return null;
    }

    private boolean refuse(Player by, Location at) {
        if (!on() || by.getGameMode() == GameMode.CREATIVE) return false;
        Player v = graceNear(at, by);
        if (v == null) return false;
        threatened(v);
        by.sendActionBar(ChatColor.RED + v.getName() + " is under grace: you can't do that next to them.");
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPour(PlayerBucketEmptyEvent e) {
        Material m = e.getBucket();
        if (m != Material.LAVA_BUCKET && m != Material.POWDER_SNOW_BUCKET && m != Material.WATER_BUCKET) return;
        if (m == Material.WATER_BUCKET && !underThreatNear(e.getBlock().getLocation(), e.getPlayer())) return;
        if (refuse(e.getPlayer(), e.getBlock().getLocation().add(0.5, 0.5, 0.5))) e.setCancelled(true);
    }

    private boolean underThreatNear(Location at, Player by) { Player v = graceNear(at, by); return v != null && underThreat(v); }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (e.getPlayer() == null) return;
        if (refuse(e.getPlayer(), e.getBlock().getLocation().add(0.5, 0.5, 0.5))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        switch (e.getBlockPlaced().getType()) {
            case TNT, FIRE, SOUL_FIRE, MAGMA_BLOCK, COBWEB, POINTED_DRIPSTONE, ANVIL, CHIPPED_ANVIL, DAMAGED_ANVIL,
                 SAND, RED_SAND, GRAVEL, SCAFFOLDING, POWDER_SNOW, RESPAWN_ANCHOR, END_CRYSTAL -> {
                if (refuse(e.getPlayer(), e.getBlockPlaced().getLocation().add(0.5, 0.5, 0.5))) e.setCancelled(true);
            }
            default -> {
                if (e.getBlockPlaced().getType().name().endsWith("_BED")
                        && refuse(e.getPlayer(), e.getBlockPlaced().getLocation().add(0.5, 0.5, 0.5))) e.setCancelled(true);
            }
        }
    }

    // ---------------------------------------------------------------- never in combat, and a log if anything slips through

    private void tick() {
        if (!on()) return;
        threat.values().removeIf(t -> t < System.currentTimeMillis());
        for (Player p : Bukkit.getOnlinePlayers()) if (safe(p)) untag(p);
    }

    /** FaultlineItems' PvpLink.untag (DonutCombat / PvPManager), by reflection. */
    private void untag(Player p) {
        if (!untagLooked) {
            untagLooked = true;
            try {
                Class<?> c = Class.forName("net.faultlinesmp.items.PvpLink", true,
                        Bukkit.getPluginManager().getPlugin("FaultlineItems").getClass().getClassLoader());
                untag = c.getDeclaredMethod("untag", Player.class);
                untag.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                untag = null;
            }
        }
        if (untag == null) return;
        try { untag.invoke(null, p); } catch (ReflectiveOperationException | RuntimeException e) { untag = null; }
    }

    /** Called after a /faultline reload or FaultlineItems coming back: look the method up again. */
    void forgetLink() { untagLooked = false; untag = null; }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player v = e.getEntity();
        if (!on() || !FaultlineKingdoms.protectedNow(v)) return;
        Player k = v.getKiller();
        EntityDamageEvent last = v.getLastDamageCause();
        if (k == null && !underThreat(v)) return;
        String how = last == null ? "?" : last.getCause().name()
                + (last instanceof EntityDamageByEntityEvent b ? " by " + b.getDamager().getType().name() : "");
        plugin.getLogger().warning("[Grace] " + v.getName() + " died while under grace"
                + (k != null ? " (credited to " + k.getName() + ")" : "") + ": " + how
                + ". Send this line to the dev so the hole can be closed.");
    }
}
