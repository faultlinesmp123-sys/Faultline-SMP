package net.faultlinesmp.items;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

/**
 * 2.0 SEA CREEPERS and SKY CREEPERS (config {@code wild-mobs.sea-creeper / sky-creeper}).
 * <ul>
 * <li>SEA CREEPER (tag {@code faultline_sea_creeper}): a natural Drowned in an ocean / river / the Great Sea rolls
 *     `sea-creeper.chance` 8% to be one instead. It breathes water and SWIMS after you in 3D (`speed` 0.24 blocks a tick),
 *     trailing bubbles, then hisses and blows up next to you. Out of the water it's a plain creeper.</li>
 * <li>SKY CREEPER (tag {@code faultline_sky_creeper}): a natural creeper at night on the surface rolls `sky-creeper.chance`
 *     3% (in the sky isles / above y 350 `sky-chance` 30%). It has bat-like wings (two flapping item displays, Java only) and
 *     FLIES: it circles 5 blocks over its target, then DIVES at your head and lights its fuse as it gets close. A hit knocks it
 *     out of the air for 1.5 s (it falls, wings folded); it never takes fall damage.</li>
 * </ul>
 * Both are moved by us every tick (tracked sets, found again on chunk load); the vanilla creeper fuse does the rest.
 */
final class OddCreepers implements Listener {

    static final String SEA = "faultline_sea_creeper", SKY = "faultline_sky_creeper", WING = "faultline_sky_wing";

    private final FaultlineItems plugin;
    private final Random rnd = new Random();
    private final Set<UUID> sea = new HashSet<>();
    private final Map<UUID, Sky> sky = new HashMap<>();
    private long ticks;

    private static final class Sky {
        UUID left, right;
        int stunUntil, diveUntil, nextDive = 60;
        double orbit;
        float flap;
    }

    OddCreepers(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20, 1);
        // wings are never saved; any left over from a crash / reload go
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World w : Bukkit.getWorlds()) for (Entity en : w.getEntitiesByClass(ItemDisplay.class))
                if (en.getScoreboardTags().contains(WING)) en.remove();
            for (World w : Bukkit.getWorlds()) for (Creeper c : w.getEntitiesByClass(Creeper.class)) adopt(c);
        });
    }

    private boolean on(String what) { return plugin.getConfig().getBoolean("wild-mobs." + what + ".enabled", true); }
    private double cfg(String path, double def) { return plugin.getConfig().getDouble("wild-mobs." + path, def); }

    private static boolean wet(String biome) {
        return biome.contains("ocean") || biome.contains("river") || biome.equals("great_sea");
    }

    // ================================================================ spawning

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) return;
        for (String t : e.getEntity().getScoreboardTags()) if (t.startsWith("faultline")) return;
        Location l = e.getLocation();
        if (e.getEntityType() == EntityType.DROWNED && on("sea-creeper") && wet(WildMobs.biome(l))
                && rnd.nextDouble() < cfg("sea-creeper.chance", 0.08)) {
            e.setCancelled(true);
            Location at = l.clone();
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (at.isChunkLoaded()) makeSea((Creeper) at.getWorld().spawnEntity(at, EntityType.CREEPER, CreatureSpawnEvent.SpawnReason.CUSTOM));
            });
        } else if (e.getEntityType() == EntityType.CREEPER && on("sky-creeper")) {
            boolean high = WildMobs.skyIsles(l) || l.getY() >= cfg("sky-creeper.min-y", 350);
            boolean surface = WildMobs.night(l.getWorld()) && l.getBlockY() >= l.getWorld().getHighestBlockYAt(l) - 1;
            double ch = high ? cfg("sky-creeper.sky-chance", 0.3) : surface ? cfg("sky-creeper.chance", 0.03) : 0;
            if (ch > 0 && rnd.nextDouble() < ch) {
                Creeper c = (Creeper) e.getEntity();
                Bukkit.getScheduler().runTask(plugin, () -> { if (c.isValid()) makeSky(c); });
            }
        }
    }

    Creeper makeSea(Creeper c) {
        c.addScoreboardTag(SEA);
        c.setCustomName("Sea Creeper"); c.setCustomNameVisible(false);
        c.addPotionEffect(new PotionEffect(PotionEffectType.WATER_BREATHING, PotionEffect.INFINITE_DURATION, 0, true, false));
        c.setRemainingAir(c.getMaximumAir());
        sea.add(c.getUniqueId());
        return c;
    }

    Creeper makeSky(Creeper c) {
        c.addScoreboardTag(SKY);
        c.setCustomName("Sky Creeper"); c.setCustomNameVisible(false);
        var hp = c.getAttribute(Attribute.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(16); c.setHealth(Math.min(16, hp.getValue())); }
        c.setGravity(false);
        Sky s = new Sky();
        s.orbit = rnd.nextDouble() * Math.PI * 2;
        s.left = wing(c, -1).getUniqueId();
        s.right = wing(c, 1).getUniqueId();
        sky.put(c.getUniqueId(), s);
        c.setVelocity(new Vector(0, 0.4, 0));
        return c;
    }

    private ItemDisplay wing(Creeper c, int side) {
        return c.getWorld().spawn(c.getLocation(), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.addScoreboardTag(WING);
            d.addScoreboardTag("faultline_no_bedrock_fx");
            d.setItemStack(new ItemStack(Material.PHANTOM_MEMBRANE));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTeleportDuration(1);
            d.setInterpolationDuration(1);
            d.setRotation(c.getBodyYaw(), 0);
        });
    }

    private void adopt(Entity en) {
        if (!(en instanceof Creeper c) || !c.isValid()) return;
        Set<String> t = c.getScoreboardTags();
        if (t.contains(SEA)) sea.add(c.getUniqueId());
        else if (t.contains(SKY) && !sky.containsKey(c.getUniqueId())) {
            Sky s = new Sky();
            s.left = wing(c, -1).getUniqueId();
            s.right = wing(c, 1).getUniqueId();
            sky.put(c.getUniqueId(), s);
            c.setGravity(false);
        }
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (en.getScoreboardTags().contains(WING)) en.remove();
            else adopt(en);
        }
    }

    // ================================================================ movement

    private Player target(Creeper c, double r) {
        if (c.getTarget() instanceof Player p && ok(p, c) && p.getLocation().distanceSquared(c.getLocation()) < r * r * 2.25) return p;
        Player best = null; double bd = r * r;
        for (Player p : c.getWorld().getPlayers()) {
            if (!ok(p, c)) continue;
            double d = p.getLocation().distanceSquared(c.getLocation());
            if (d < bd) { bd = d; best = p; }
        }
        return best;
    }

    private static boolean ok(Player p, Creeper c) {
        GameMode g = p.getGameMode();
        return p.isValid() && !p.isDead() && p.getWorld() == c.getWorld() && (g == GameMode.SURVIVAL || g == GameMode.ADVENTURE)
                && !p.hasMetadata("vanished") && c.hasLineOfSight(p);
    }

    private void tick() {
        ticks++;
        if (!sea.isEmpty()) {
            for (Iterator<UUID> it = sea.iterator(); it.hasNext(); ) {
                Entity en = Bukkit.getEntity(it.next());
                if (!(en instanceof Creeper c) || !c.isValid()) { it.remove(); continue; }
                try { swim(c); } catch (Throwable t) { oops(t); }
            }
        }
        if (!sky.isEmpty()) {
            for (Iterator<Map.Entry<UUID, Sky>> it = sky.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Sky> me = it.next();
                Entity en = Bukkit.getEntity(me.getKey());
                if (!(en instanceof Creeper c) || !c.isValid()) { drop(me.getValue()); it.remove(); continue; }
                try { fly(c, me.getValue()); } catch (Throwable t) { oops(t); }
            }
        }
    }

    private static boolean wet(Location l) {
        org.bukkit.block.Block b = l.getBlock();
        Material m = b.getType();
        if (m == Material.WATER || m == Material.BUBBLE_COLUMN || m == Material.KELP || m == Material.KELP_PLANT
                || m == Material.SEAGRASS || m == Material.TALL_SEAGRASS) return true;
        return b.getBlockData() instanceof org.bukkit.block.data.Waterlogged wl && wl.isWaterlogged();
    }

    private int errors;

    private void oops(Throwable t) {
        if (errors++ < 5) plugin.getLogger().warning("[Creepers] " + t + (t.getStackTrace().length > 0 ? " at " + t.getStackTrace()[0] : ""));
    }

    private void swim(Creeper c) {
        if (!c.isInWater() && !wet(c.getLocation()) && !wet(c.getLocation().add(0, 1, 0))) return;
        c.setRemainingAir(c.getMaximumAir());
        Player p = target(c, cfg("sea-creeper.range", 24));
        Vector v = c.getVelocity();
        if (p == null) { c.setVelocity(v.multiply(0.8).setY(Math.max(v.getY(), 0.0))); return; }
        if (c.getTarget() != p) c.setTarget(p);
        Location to = p.getLocation().add(0, 0.6, 0);
        Vector dir = to.toVector().subtract(c.getLocation().toVector());
        double d = dir.length();
        if (d < 0.01) return;
        double sp = cfg("sea-creeper.speed", 0.24);
        Vector want = dir.multiply(sp / d);
        Safe.vel(c, v.multiply(0.6).add(want.multiply(0.4)));
        Location look = c.getLocation(); look.setDirection(want);
        c.setRotation(look.getYaw(), 0);
        if (d < 2.6) c.ignite();
        if (ticks % 3 == 0) c.getWorld().spawnParticle(Particle.BUBBLE, c.getLocation().add(0, 0.8, 0), 3, 0.25, 0.3, 0.25, 0.02);
    }

    private void fly(Creeper c, Sky s) {
        int t = (int) ticks;
        boolean stunned = t < s.stunUntil;
        if (stunned) {
            c.setGravity(true);
            pose(c, s, -0.2f);   // wings folded
            return;
        }
        c.setGravity(false);
        c.setFallDistance(0);
        Player p = target(c, cfg("sky-creeper.range", 32));
        Vector v = c.getVelocity();
        Vector want;
        double sp = cfg("sky-creeper.speed", 0.3);
        if (p == null) {
            // drift: slowly rise to ~6 over the ground, wander
            Location l = c.getLocation();
            int top = c.getWorld().getHighestBlockYAt(l);
            s.orbit += 0.02;
            want = new Vector(Math.cos(s.orbit) * 0.12, (top + 6 - l.getY()) * 0.03, Math.sin(s.orbit) * 0.12);
        } else {
            if (c.getTarget() != p) c.setTarget(p);
            Location me = c.getLocation();
            boolean diving = t < s.diveUntil;
            if (!diving && --s.nextDive <= 0) { s.diveUntil = t + 50; s.nextDive = 70 + rnd.nextInt(60); diving = true;
                c.getWorld().playSound(me, Sound.ENTITY_PHANTOM_SWOOP, 1f, 1.3f); }
            Vector goal;
            if (diving) goal = p.getEyeLocation().toVector();
            else {
                s.orbit += 0.05;
                goal = p.getLocation().toVector().add(new Vector(Math.cos(s.orbit) * 5, 5, Math.sin(s.orbit) * 5));
            }
            Vector dir = goal.subtract(me.toVector());
            double d = dir.length();
            want = d < 0.01 ? new Vector() : dir.multiply((diving ? sp * 1.5 : sp) / Math.max(1, d) * Math.min(1, d));
            double dp = me.distance(p.getEyeLocation());
            if (dp < 3.0) { c.ignite(); s.diveUntil = t + 40; }
        }
        // don't fly into blocks head first
        Location ahead = c.getLocation().add(want.clone().multiply(3)).add(0, 0.8, 0);
        if (ahead.getBlock().getType().isSolid()) want.setY(Math.max(want.getY(), 0.2));
        Safe.vel(c, v.multiply(0.75).add(want.multiply(0.35)));
        if (want.lengthSquared() > 0.001) { Location look = c.getLocation(); look.setDirection(want); c.setRotation(look.getYaw(), 0); }
        s.flap += 0.55f;
        pose(c, s, (float) Math.sin(s.flap) * 0.7f + 0.15f);
        if (t % 40 == 0) c.getWorld().playSound(c.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 0.6f, 1.4f);
    }

    private void pose(Creeper c, Sky s, float flap) {
        Location at = c.getLocation().add(0, 1.05, 0);
        at.setYaw(c.getBodyYaw()); at.setPitch(0);
        for (int side = -1; side <= 1; side += 2) {
            Entity en = Bukkit.getEntity(side < 0 ? s.left : s.right);
            ItemDisplay d;
            if (en instanceof ItemDisplay x && x.isValid()) d = x;
            else {
                d = wing(c, side);
                if (side < 0) s.left = d.getUniqueId(); else s.right = d.getUniqueId();
            }
            d.teleport(at);
            // the wing lies flat, swings about the body's long axis at its shoulder, and sits out at its side
            Quaternionf swing = new Quaternionf().rotateZ(side * flap);
            Quaternionf rot = new Quaternionf(swing).mul(new Quaternionf().rotateX((float) -Math.PI / 2));
            Vector3f off = new Vector3f(side * 0.6f, 0, 0).rotate(swing);
            d.setTransformation(new Transformation(new Vector3f(off.x, off.y, 0.1f), rot,
                    new Vector3f(1.1f, 1.1f, 1.1f), new Quaternionf()));
            d.setInterpolationDelay(0);
        }
    }

    private static void drop(Sky s) {
        for (UUID id : new UUID[]{s.left, s.right}) { if (id == null) continue; Entity en = Bukkit.getEntity(id); if (en != null) en.remove(); }
    }

    // ================================================================ hits, falls, drops

    @EventHandler(ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        Sky s = sky.get(e.getEntity().getUniqueId());
        if (s == null) return;
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent) s.stunUntil = (int) ticks + 30;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        LivingEntity le = e.getEntity();
        Sky s = sky.remove(le.getUniqueId());
        if (s != null) drop(s);
        sea.remove(le.getUniqueId());
        if (le.getKiller() == null) return;
        if (le.getScoreboardTags().contains(SEA)) {
            e.setDroppedExp(e.getDroppedExp() * 2);
            e.getDrops().add(new ItemStack(Material.PRISMARINE_SHARD, 1 + rnd.nextInt(3)));
            if (rnd.nextDouble() < cfg("sea-creeper.nautilus-chance", 0.05)) e.getDrops().add(new ItemStack(Material.NAUTILUS_SHELL));
        } else if (le.getScoreboardTags().contains(SKY)) {
            e.setDroppedExp(e.getDroppedExp() * 2);
            e.getDrops().add(new ItemStack(Material.PHANTOM_MEMBRANE, 1 + rnd.nextInt(2)));
            e.getDrops().add(new ItemStack(Material.FEATHER, 1 + rnd.nextInt(3)));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) {
        Sky s = sky.remove(e.getEntity().getUniqueId());
        if (s != null) drop(s);
        sea.remove(e.getEntity().getUniqueId());
    }

    void shutdown() {
        for (Sky s : sky.values()) drop(s);
        sky.clear(); sea.clear();
    }
}
