package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * EVENT SKY PACKS + THE PACK SHIELD (Items 1.2.59).
 *
 * While an event is on, everyone in its world (Java only) gets that event's own small pack on top of FaultlineSMP.zip,
 * and it's taken off again when the event ends:
 *  - blood-moon (FaultlineEvents' BLOOD_MOON on the main world): FaultlineBloodMoon.zip, the red moon
 *  - eclipse (Weather's Eclipse in its world): FaultlineEclipse.zip, a black sun with a burning corona where the moon is
 * (made by tools/event_packs.py; url/hash under event-packs.<id>, the hash checked like the main pack's by PackHash).
 * Someone joining or arriving mid-event gets it once their main pack has loaded. Each pack's own id (EVENT_IDS) keeps it
 * apart from the main pack, so adding or removing it never touches the others.
 *
 * Any pack being added or removed makes the game reload all its packs: the loading screen. THE PACK SHIELD covers that
 * for every pack, ours or anyone's (the join-time packs too): from the moment a pack is sent (or the game says it ACCEPTED
 * one) until it reports it loaded (or failed), plus `grace-seconds`, that player
 *  - has no mobs spawning within `radius` of them (natural, spawners, patrols, reinforcements...; plugin / egg spawns aren't
 *    touched),
 *  - is ignored by every mob (targeting cancelled),
 *  - takes no damage at all.
 * A removed pack sends no "loaded" answer, so a removal is covered for `removal-seconds`; nothing is shielded longer than
 * `max-seconds`.
 */
final class EventPacks implements Listener {
    static final Map<String, UUID> EVENT_IDS = new LinkedHashMap<>();
    static {
        EVENT_IDS.put("blood-moon", UUID.fromString("b10d0000-6d6f-4f6e-8a1b-000000000001"));
        EVENT_IDS.put("eclipse", UUID.fromString("ec11b5e0-6d6f-4f6e-8a1b-000000000002"));
    }
    static final String RAW = "https://raw.githubusercontent.com/faultlinesmp123-sys/Faultline-SMP/main/";
    static final Map<String, String[]> DEFAULTS = Map.of(
            "blood-moon", new String[]{RAW + "FaultlineBloodMoon.zip", "2bd923ab60ea489e8cd0b2940799b2e04dfb4ebe"},
            "eclipse", new String[]{RAW + "FaultlineEclipse.zip", "90ac668c24a2408a3170e471ef677f8e0ec7048c"});
    /** What counts as a natural spawn the shield stops. */
    static final Set<String> BLOCKED = Set.of("NATURAL", "SPAWNER", "PATROL", "REINFORCEMENTS", "VILLAGE_INVASION", "JOCKEY", "MOUNT",
            "TRAP", "TRIAL_SPAWNER", "ENDER_PEARL", "SILVERFISH_BLOCK", "LIGHTNING", "SLIME_SPLIT", "RAID", "DEFAULT");

    final FaultlineItems plugin;
    /** The event packs each player has on now. */
    final Map<UUID, Set<String>> applied = new HashMap<>();
    /** Players whose main pack has finished loading (event packs wait for it, so they land on top of it). */
    final Set<UUID> ready = new HashSet<>();
    /** Pack ids each player is loading right now, and when their shield must end at the latest / ends after loading. */
    final Map<UUID, Set<UUID>> pending = new HashMap<>();
    final Map<UUID, Long> hardUntil = new HashMap<>(), graceUntil = new HashMap<>();
    /** Server ticks since start (the shield's clock). */
    long now;

    EventPacks(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, () -> now++, 1L, 1L); // server ticks: lag stretches the shield, never shortens it
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            try { tick(); } catch (RuntimeException e) { plugin.getLogger().warning("[Event packs] " + e); }
        }, 40L, 20L);
    }

    double cfg(String path, double def) { return plugin.getConfig().getDouble(path, def); }

    String url(String id) { return plugin.getConfig().getString("event-packs." + id + ".url", DEFAULTS.get(id)[0]); }

    String hash(String id) {
        String h = plugin.getConfig().getString("event-packs." + id + ".hash", DEFAULTS.get(id)[1]);
        return PackHash.pick(url(id), h, "event-packs." + id + ".hash", plugin.getLogger());
    }

    boolean sends(String id) {
        return plugin.getConfig().getBoolean("event-packs.enabled", true) && plugin.getConfig().getBoolean("event-packs." + id + ".enabled", true)
                && url(id) != null && !url(id).isBlank();
    }

    // =========================================================================================== which events are on
    /** The world an event is on in now (null = it isn't on). */
    World eventWorld(String id) {
        if (id.equals("blood-moon")) return plugin.isEventActive("BLOOD_MOON") && !Bukkit.getWorlds().isEmpty() ? Bukkit.getWorlds().get(0) : null;
        if (plugin.weather == null) return null;
        Weather.Event e = plugin.weather.active.get(id);
        return e == null ? null : e.world;
    }

    void tick() {
        Map<String, World> on = new HashMap<>();
        for (String id : EVENT_IDS.keySet()) { World w = sends(id) ? eventWorld(id) : null; if (w != null) on.put(id, w); }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (Edition.bedrock(p)) continue;
            Set<String> has = applied.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>());
            for (String id : new HashSet<>(has)) if (!on.containsKey(id)) { has.remove(id); remove(p, id); } // the event is over
            boolean isReady = ready.contains(p.getUniqueId()) || !plugin.getConfig().getBoolean("item-textures.enabled", true) || p.getTicksLived() > 20 * 90;
            if (!isReady || shielded(p)) continue; // one load at a time
            for (var e : on.entrySet()) {
                if (has.contains(e.getKey()) || !p.getWorld().equals(e.getValue())) continue;
                has.add(e.getKey());
                send(p, e.getKey());
                break;
            }
        }
        if (shieldOn()) for (Player p : Bukkit.getOnlinePlayers()) if (shielded(p)) calm(p);
        // shields that ran out
        pending.keySet().removeIf(id -> hardUntil.getOrDefault(id, 0L) < now);
        hardUntil.keySet().removeIf(id -> hardUntil.get(id) < now && !pending.containsKey(id));
        graceUntil.keySet().removeIf(id -> graceUntil.get(id) < now);
    }

    void send(Player p, String id) {
        UUID pack = EVENT_IDS.get(id);
        try {
            String h = hash(id);
            byte[] bytes = h == null || h.isBlank() ? new byte[0] : java.util.HexFormat.of().parseHex(h);
            loading(p, pack, cfg("pack-shield.max-seconds", 120));
            p.addResourcePack(pack, url(id), bytes, null, false);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("[Event packs] couldn't send the " + id + " pack to " + p.getName() + ": " + e.getMessage());
            done(p, pack);
        }
    }

    void remove(Player p, String id) {
        UUID pack = EVENT_IDS.get(id);
        try {
            // no "loaded" answer comes back for a removal: shield them for a while
            loading(p, pack, Math.min(cfg("pack-shield.max-seconds", 120), Balance.tuned(plugin, "pack-shield.removal-seconds", 60, 25)));
            p.removeResourcePack(pack);
        } catch (RuntimeException | NoSuchMethodError e) {
            done(p, pack);
        }
    }

    // =========================================================================================== the shield
    boolean shieldOn() { return plugin.getConfig().getBoolean("pack-shield.enabled", true); }

    void loading(Player p, UUID pack, double seconds) {
        boolean fresh = !pending.containsKey(p.getUniqueId());
        if (fresh && shieldOn()) calm(p);
        pending.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>()).add(pack);
        long until = now + (long) (seconds * 20);
        if (fresh) hardUntil.put(p.getUniqueId(), until); // a new load: the old cap doesn't carry over
        else hardUntil.merge(p.getUniqueId(), until, Math::max);
    }

    void done(Player p, UUID pack) {
        Set<UUID> s = pending.get(p.getUniqueId());
        if (s != null) { s.remove(pack); if (s.isEmpty()) { pending.remove(p.getUniqueId()); hardUntil.remove(p.getUniqueId()); } }
        graceUntil.put(p.getUniqueId(), now + (long) (Balance.tuned(plugin, "pack-shield.grace-seconds", 10, 3) * 20));
        if (shieldOn()) calm(p);
    }

    /** 2.0: the loading screen killed people (the Blood Moon's buffed mobs were already on them, and hit the moment the 3 s
     *  grace ran out). Any mob going for them forgets them, monsters right beside them are pushed back, and they're taken out
     *  of the combat tag (a client timing out on a slow reload used to be a combat-log death). */
    void calm(Player p) {
        if (!p.isOnline()) return;
        try { PvpLink.untag(p); } catch (RuntimeException | LinkageError ignored) { }
        try { if (plugin.combatTag != null) plugin.combatTag.clear(p.getUniqueId()); } catch (RuntimeException ignored) { }
        for (org.bukkit.entity.Entity e : p.getNearbyEntities(32, 16, 32)) {
            if (!(e instanceof org.bukkit.entity.Mob m)) continue;
            if (m.getTarget() != null && m.getTarget().equals(p)) m.setTarget(null);
            if (m instanceof Enemy && e.getLocation().distanceSquared(p.getLocation()) < 5 * 5) {
                org.bukkit.util.Vector away = e.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
                if (away.lengthSquared() < 1e-4) away = new org.bukkit.util.Vector(1, 0, 0);
                Safe.vel(m, away.normalize().multiply(1.1).setY(0.35));
            }
        }
    }

    boolean shielded(Player p) {
        if (!shieldOn() || p == null) return false;
        UUID id = p.getUniqueId();
        return (pending.containsKey(id) && hardUntil.getOrDefault(id, 0L) >= now) || graceUntil.getOrDefault(id, 0L) >= now;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStatus(PlayerResourcePackStatusEvent e) {
        Player p = e.getPlayer();
        UUID pack;
        try { pack = e.getID(); } catch (RuntimeException | NoSuchMethodError ex) { pack = new UUID(0, 0); }
        if (pack == null) pack = new UUID(0, 0);
        switch (e.getStatus().name()) {
            case "ACCEPTED", "DOWNLOADED" -> loading(p, pack, cfg("pack-shield.max-seconds", 120));
            case "SUCCESSFULLY_LOADED" -> {
                done(p, pack);
                if (pack.equals(FaultlineItems.ItemTextureManager.PACK_ID)) ready.add(p.getUniqueId());
            }
            default -> { // DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED
                done(p, pack);
                if (pack.equals(FaultlineItems.ItemTextureManager.PACK_ID)) ready.add(p.getUniqueId());
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!shieldOn() || pending.isEmpty() && graceUntil.isEmpty()) return;
        if (!(e.getEntity() instanceof Enemy) || !BLOCKED.contains(e.getSpawnReason().name())) return;
        Location at = e.getLocation();
        double r = cfg("pack-shield.radius", 96), r2 = r * r;
        for (Player p : at.getWorld().getPlayers()) {
            if (!shielded(p)) continue;
            double dx = p.getLocation().getX() - at.getX(), dz = p.getLocation().getZ() - at.getZ();
            if (dx * dx + dz * dz <= r2) { e.setCancelled(true); return; }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetLivingEntityEvent e) {
        if (e.getTarget() instanceof Player p && shielded(p)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && shielded(p)) e.setCancelled(true);
    }

    /** Again last, in case another plugin let the hit back through. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDamageLast(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && shielded(p)) e.setCancelled(true);
    }

    /** Nothing that skips the damage event (a plugin setting health to 0) kills someone who is loading either. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(org.bukkit.event.entity.PlayerDeathEvent e) {
        Player p = e.getPlayer();
        if (!shielded(p)) return;
        e.setCancelled(true);
        var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        p.setHealth(Math.max(1, max == null ? 20 : max.getValue()));
        p.setFireTicks(0);
        plugin.getLogger().info("[Pack shield] " + p.getName() + " would have died while loading a resource pack: kept alive");
    }

    /** Quitting (or timing out) on the loading screen is never a combat log. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuitEarly(PlayerQuitEvent e) {
        if (shielded(e.getPlayer())) { try { PvpLink.untag(e.getPlayer()); } catch (RuntimeException | LinkageError ignored) { } }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        applied.remove(id); ready.remove(id); pending.remove(id); hardUntil.remove(id); graceUntil.remove(id);
    }

    String status(Player p) {
        Set<String> has = applied.getOrDefault(p.getUniqueId(), Set.of());
        return ChatColor.GRAY + "Event packs on: " + ChatColor.WHITE + (has.isEmpty() ? "none" : String.join(", ", has))
                + ChatColor.GRAY + (shielded(p) ? " (shielded: loading)" : "");
    }
}
