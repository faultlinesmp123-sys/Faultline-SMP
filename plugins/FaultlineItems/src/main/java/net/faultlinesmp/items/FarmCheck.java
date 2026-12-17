package net.faultlinesmp.items;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Set;

/** Mob farms: a mob from a spawner (trial spawners too unless allowed) or one that took farm damage (falls, lava, crushing,
 *  drowning, suffocating, freezing, magma) drops nothing of ours. (Was part of the removed TrackerGear.) */
final class FarmCheck implements Listener {

    static final String ENV_TAG = "faultline_env_hurt";
    private static final Set<String> FARM_DAMAGE = Set.of("FALL", "LAVA", "FIRE", "CONTACT", "SUFFOCATION", "DROWNING", "CRAMMING",
            "ENTITY_CRAMMING", "FREEZE", "HOT_FLOOR", "CAMPFIRE", "VOID", "FLY_INTO_WALL", "FALLING_BLOCK", "BLOCK_EXPLOSION");

    static boolean farmed(LivingEntity v, boolean trialToo) {
        if (v.getScoreboardTags().contains(ENV_TAG)) return true;
        try { if (v.fromMobSpawner()) return true; } catch (RuntimeException ignored) { }
        try {
            String r = v.getEntitySpawnReason().name();
            if (r.equals("SPAWNER") || (trialToo && r.equals("TRIAL_SPAWNER"))) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFarmDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof LivingEntity le && !(le instanceof Player) && FARM_DAMAGE.contains(e.getCause().name())
                && !le.getScoreboardTags().contains(ENV_TAG)) le.addScoreboardTag(ENV_TAG);
    }
}
