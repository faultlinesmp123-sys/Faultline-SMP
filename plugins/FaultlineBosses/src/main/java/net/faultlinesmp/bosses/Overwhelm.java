package net.faultlinesmp.bosses;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.List;

/**
 * The overwhelm layer for the bosses that live in OTHER plugins (the Queen Spider, the raid bosses, the pirate bosses,
 * Captain Hollow, Grubnash, the Rimeback, the Drowned King, Krampus, the Lantern Wraith, the Crimson Champion, the
 * Chrome Runner, the Zombie Giant): found by their tags (bosses.overwhelm.other-boss-tags), so no plugin needs another.
 * Their hits on players x damage, damage they take / health, and below enrage-at they enrage (title + harder hits).
 * Our own bosses do all of this in FaultlineBosses.hurt / their damage methods.
 */
final class Overwhelm implements Listener {
    static final List<String> DEFAULT_TAGS = List.of(
            "faultline_queen_spider", "faultline_nest_queen", "faultline_abyssal_queen",
            "faultline_bulwark", "faultline_great_hog", "faultline_rotbeard", "faultline_bone_commander", "faultline_bone_champion",
            "faultline_pirate_son", "faultline_pirate_commander", "faultline_pirate_captain",
            "faultline_ghost_captain", "faultline_deep_goblin", "faultline_deep_rimeback", "faultline_deep_drownking",
            "faultline_krampus", "faultline_lantern_wraith", "faultline_crimson_champion", "faultline_chrome_runner",
            "faultline_zombie_giant");
    static final String ENRAGED_TAG = "faultline_enraged";

    /** Our own bosses' bodies, hitboxes and Bedrock stand-ins (a mace on any of them is countered). */
    static final java.util.Set<String> OUR_BODIES = java.util.Set.of(
            FaultlineBosses.DUNE_TAG, FaultlineBosses.DUNE_SEG_TAG, FaultlineBosses.KRAKEN_TAG, FaultlineBosses.KRAKEN_TENT_TAG,
            FaultlineBosses.JACOB_TAG, FaultlineBosses.JACOB_BIRD_TAG, FaultlineBosses.PROXY_TAG, Wild.HIT_TAG, Wild.STAND_TAG,
            "faultline_queen_standin", "faultline_nest_brood_standin");

    private final FaultlineBosses pl;
    private final java.util.Map<java.util.UUID, Long> countered = new java.util.HashMap<>();
    Overwhelm(FaultlineBosses pl) { this.pl = pl; }

    private boolean boss(Entity e) {
        if (e == null) return false;
        List<String> tags = pl.getConfig().isList("bosses.overwhelm.other-boss-tags")
                ? pl.getConfig().getStringList("bosses.overwhelm.other-boss-tags") : DEFAULT_TAGS;
        for (String t : e.getScoreboardTags())
            if (tags.contains(t) && !(t.equals("faultline_zombie_captain") && !pl.getConfig().getBoolean("bosses.overwhelm.zombie-captain", false))) return true;
        return false; // 2.0: the night Zombie Captain is a mob, not a boss (it had x1.5 hits, /1.75 damage taken and the mace counter)
    }

    // ===================== THE MACE COUNTER =====================
    // Every melee hit with a mace on any boss is parried: the hit does nothing, the boss throws it back with a counter
    // animation, and the player is "one-shot": left on `leave-health` with the totem effect (the totem animation, Regeneration
    // II, Absorption II, Fire Resistance), WITHOUT using up a totem or counting toward the totem limit. bosses.mace-counter.*
    private boolean counterOn() { return pl.getConfig().getBoolean("bosses.mace-counter.enabled", true); }

    private boolean anyBoss(Entity e) {
        if (e == null) return false;
        for (String t : e.getScoreboardTags()) if (OUR_BODIES.contains(t)) return true;
        return boss(e);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onMace(EntityDamageByEntityEvent e) {
        if (!counterOn() || !(e.getDamager() instanceof Player p)) return;
        if (p.getInventory().getItemInMainHand().getType() != org.bukkit.Material.MACE) return;
        if (!FaultlineBosses.survival(p) || !anyBoss(e.getEntity())) return;
        // the hit is gone (zeroed too: some boss handlers pass the damage on even when it's cancelled)
        e.setDamage(0);
        e.setCancelled(true);
        long now = p.getWorld().getFullTime();
        Long last = countered.get(p.getUniqueId());
        if (last != null && now - last < 10) return; // the same swing reaching another hitbox / a forwarded copy
        countered.put(p.getUniqueId(), now);
        Entity boss = e.getEntity();
        Bukkit.getScheduler().runTask(pl, () -> counter(p, boss));
    }

    private void counter(Player p, Entity boss) {
        if (!p.isOnline() || p.isDead()) return;
        org.bukkit.World w = p.getWorld();
        org.bukkit.Location from = boss.isValid() && boss.getWorld().equals(w) ? boss.getLocation().add(0, boss.getHeight() * 0.6, 0) : p.getLocation();
        org.bukkit.Location to = p.getLocation().add(0, 1, 0);
        // the parry: a ring of steel, a flash, the boss's answer travelling back up the mace into them
        w.playSound(from, org.bukkit.Sound.ITEM_SHIELD_BLOCK, org.bukkit.SoundCategory.HOSTILE, 3f, 0.5f);
        w.playSound(from, org.bukkit.Sound.BLOCK_ANVIL_LAND, org.bukkit.SoundCategory.HOSTILE, 2f, 0.6f);
        w.playSound(to, org.bukkit.Sound.ENTITY_WARDEN_SONIC_BOOM, org.bukkit.SoundCategory.HOSTILE, 2f, 0.8f);
        w.playSound(to, org.bukkit.Sound.ITEM_MACE_SMASH_GROUND_HEAVY, org.bukkit.SoundCategory.HOSTILE, 2f, 0.7f);
        w.spawnParticle(org.bukkit.Particle.FLASH, from, 2, 0, 0, 0, 0, org.bukkit.Color.WHITE);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            w.spawnParticle(org.bukkit.Particle.CRIT, from.clone().add(Math.cos(a) * 1.6, 0, Math.sin(a) * 1.6), 2, 0, 0, 0, 0.2);
        }
        org.bukkit.util.Vector line = to.toVector().subtract(from.toVector());
        double len = line.length();
        if (len > 0.1) {
            line.multiply(1 / len);
            for (double d = 0; d < len; d += 0.5)
                w.spawnParticle(org.bukkit.Particle.DUST, from.clone().add(line.clone().multiply(d)), 3, 0.05, 0.05, 0.05, 0,
                        new org.bukkit.Particle.DustOptions(org.bukkit.Color.fromRGB(220, 20, 20), 1.6f));
        }
        w.spawnParticle(org.bukkit.Particle.SONIC_BOOM, to, 1);
        w.spawnParticle(org.bukkit.Particle.SWEEP_ATTACK, to, 6, 0.6, 0.4, 0.6, 0);
        // one-shot: straight down to the edge, then the totem saves them (no totem used)
        double leave = Math.max(0.5, pl.getConfig().getDouble("bosses.mace-counter.leave-health", 1.0));
        p.setAbsorptionAmount(0);
        p.setHealth(Math.min(p.getHealth(), leave));
        p.playEffect(org.bukkit.EntityEffect.TOTEM_RESURRECT);
        p.removePotionEffect(org.bukkit.potion.PotionEffectType.ABSORPTION);
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.REGENERATION, 900, 1));
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.ABSORPTION, 100, 1));
        p.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.FIRE_RESISTANCE, 800, 0));
        // thrown away from the boss
        org.bukkit.util.Vector push = len > 0.1 ? line.clone().setY(0) : p.getLocation().getDirection().multiply(-1).setY(0);
        if (push.lengthSquared() < 0.01) push = new org.bukkit.util.Vector(1, 0, 0);
        push.normalize().multiply(pl.getConfig().getDouble("bosses.mace-counter.knockback", 2.0)).setY(0.8);
        p.setFallDistance(0);
        Safe.vel(p, push);
        String name = boss.getCustomName() != null ? org.bukkit.ChatColor.stripColor(boss.getCustomName()) : "The boss";
        p.showTitle(net.kyori.adventure.title.Title.title(FaultlineBosses.legacy(org.bukkit.ChatColor.DARK_RED + "" + org.bukkit.ChatColor.BOLD + "COUNTERED"),
                FaultlineBosses.legacy(org.bukkit.ChatColor.GRAY + "Bosses can't be hit with a mace"),
                net.kyori.adventure.title.Title.Times.times(java.time.Duration.ofMillis(100), java.time.Duration.ofMillis(1500), java.time.Duration.ofMillis(400))));
    }

    private static Entity attacker(Entity d) {
        if (d instanceof Projectile pr && pr.getShooter() instanceof Entity s) return s;
        return d;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossHits(EntityDamageByEntityEvent e) {
        if (!pl.owOn() || !(e.getEntity() instanceof Player)) return;
        Entity a = attacker(e.getDamager());
        if (!boss(a)) return;
        double m = pl.owDamage();
        if (a.getScoreboardTags().contains(ENRAGED_TAG)) m *= pl.owEnrageDamage();
        e.setDamage(e.getDamage() * m);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossHurt(EntityDamageEvent e) {
        if (!pl.owOn() || !(e.getEntity() instanceof LivingEntity le) || !boss(le)) return;
        e.setDamage(e.getDamage() / pl.owHealth());
        if (le.getScoreboardTags().contains(ENRAGED_TAG)) return;
        AttributeInstance max = le.getAttribute(Attribute.MAX_HEALTH);
        if (max == null) return;
        double fin = e.getFinalDamage();
        // BigHealth (Items / Deep) divides a big boss's damage at HIGHEST by its hp_scale: do the same here
        for (String ns : new String[] {"faultlineitems", "faultlinedeep"}) {
            Double sc = le.getPersistentDataContainer().get(new org.bukkit.NamespacedKey(ns, "hp_scale"), org.bukkit.persistence.PersistentDataType.DOUBLE);
            if (sc != null && sc > 0) { fin /= sc; break; }
        }
        double after = le.getHealth() - fin;
        if (after > 0 && pl.enragedAt(after / Math.max(1, max.getValue()))) {
            le.addScoreboardTag(ENRAGED_TAG);
            String name = le.getCustomName() != null ? ChatColor.stripColor(le.getCustomName()) : "The boss";
            pl.announceEnrage(le.getLocation(), name);
        }
    }
}
