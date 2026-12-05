package net.faultlinesmp.bosses;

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
            "faultline_zombie_captain", "faultline_pirate_son", "faultline_pirate_commander", "faultline_pirate_captain",
            "faultline_ghost_captain", "faultline_deep_goblin", "faultline_deep_rimeback", "faultline_deep_drownking",
            "faultline_krampus", "faultline_lantern_wraith", "faultline_crimson_champion", "faultline_chrome_runner",
            "faultline_zombie_giant");
    static final String ENRAGED_TAG = "faultline_enraged";

    private final FaultlineBosses pl;
    Overwhelm(FaultlineBosses pl) { this.pl = pl; }

    private boolean boss(Entity e) {
        if (e == null) return false;
        List<String> tags = pl.getConfig().isList("bosses.overwhelm.other-boss-tags")
                ? pl.getConfig().getStringList("bosses.overwhelm.other-boss-tags") : DEFAULT_TAGS;
        for (String t : e.getScoreboardTags()) if (tags.contains(t)) return true;
        return false;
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
