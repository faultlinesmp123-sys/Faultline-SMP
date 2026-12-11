package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Set;
import java.util.logging.Logger;

/**
 * The server's combat plugin, reached by reflection. DONUTCOMBAT 1.1.0 (LimonStudios) when it's on (the owner's again), else
 * PvPManager by ChanceSD. DonutCombat: private map `combatLog` (uuid -> seconds left), `combatPairs` (uuid -> last opponent),
 * public `tagPlayer(Player)`, private `endCombatForPlayer(UUID)`, `combatDuration` (its config's combat-duration; FaultlineItems
 * forces it to `combat-link.combat-seconds`). PvPManager reached by reflection so FaultlineItems
 * never needs it to load. Its public API: {@code CombatPlayer.get(Player)}, {@code isInCombat()}, {@code tag(boolean attacker,
 * CombatPlayer enemy)}, {@code untag(UntagReason.PLUGIN_API)}, {@code removeEnemy}, {@code getEnemies()}; the tag length is its
 * config's {@code Combat Tag.Time}. Every call fails quietly (one warning) if a PvPManager update changes those names.
 */
final class PvpLink {
    private PvpLink() { }

    private static Plugin pm;
    private static Class<?> cpClass;
    private static Method get, isIn, tag, untag, removeEnemy, getEnemies, getPlayer;
    private static Object apiReason;
    private static boolean warned;

    // ---------------- DonutCombat ----------------
    private static Plugin dc;
    private static java.lang.reflect.Field dcLog, dcPairs, dcDur;
    private static Method dcTag, dcEnd;

    static Plugin donut() {
        Plugin p = Bukkit.getPluginManager().getPlugin("DonutCombat");
        if (p == null || !p.isEnabled()) return null;
        if (p == dc && dcLog != null) return p;
        try {
            Class<?> c = p.getClass();
            dcLog = c.getDeclaredField("combatLog"); dcLog.setAccessible(true);
            dcPairs = c.getDeclaredField("combatPairs"); dcPairs.setAccessible(true);
            dcDur = c.getDeclaredField("combatDuration"); dcDur.setAccessible(true);
            dcTag = c.getMethod("tagPlayer", Player.class);
            dcEnd = c.getDeclaredMethod("endCombatForPlayer", java.util.UUID.class); dcEnd.setAccessible(true);
            dc = p;
            return p;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            dcLog = null;
            warn("couldn't find DonutCombat's internals (" + e + ")");
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<java.util.UUID, Object> dcMap(java.lang.reflect.Field f) throws ReflectiveOperationException {
        return (java.util.Map<java.util.UUID, Object>) f.get(dc);
    }

    /** Sets DonutCombat's tag length (its live field; its own config file is left alone). */
    static void forceSeconds(int s) {
        if (s <= 0 || donut() == null) return;
        try { if (dcDur.getInt(dc) != s) dcDur.setInt(dc, s); } catch (ReflectiveOperationException | RuntimeException e) { warn("DonutCombat duration failed (" + e + ")"); }
    }

    /** PvPManager, when it's installed and on. */
    static Plugin plugin() {
        Plugin p = Bukkit.getPluginManager().getPlugin("PvPManager");
        return p != null && p.isEnabled() ? p : null;
    }

    static boolean present() { return plugin() != null && ready(); }

    private static boolean ready() {
        Plugin p = plugin();
        if (p == null) return false;
        if (p == pm && get != null) return true;
        try {
            ClassLoader cl = p.getClass().getClassLoader();
            cpClass = Class.forName("me.chancesd.pvpmanager.player.CombatPlayer", true, cl);
            Class<?> reason = Class.forName("me.chancesd.pvpmanager.player.UntagReason", true, cl);
            get = cpClass.getMethod("get", Player.class);
            isIn = cpClass.getMethod("isInCombat");
            tag = cpClass.getMethod("tag", boolean.class, cpClass);
            untag = cpClass.getMethod("untag", reason);
            removeEnemy = cpClass.getMethod("removeEnemy", cpClass);
            getEnemies = cpClass.getMethod("getEnemies");
            getPlayer = cpClass.getMethod("getPlayer");
            for (Object c : reason.getEnumConstants()) if (c.toString().equals("PLUGIN_API")) apiReason = c;
            pm = p;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            warn("couldn't find PvPManager's API (" + e + ")");
            get = null;
            return false;
        }
    }

    private static Object cp(Player p) throws ReflectiveOperationException { return get.invoke(null, p); }

    private static void warn(String what) {
        if (warned) return;
        warned = true;
        Logger l = Bukkit.getLogger();
        l.warning("[FaultlineItems] " + what + ": the mb truce, mimic tags and the Riptide lock use our own combat tag instead");
    }

    /** In PvPManager's combat right now. */
    static boolean inCombat(Player p) {
        if (donut() != null) {
            try { return dcMap(dcLog).containsKey(p.getUniqueId()); } catch (ReflectiveOperationException | RuntimeException e) { return false; }
        }
        if (!present()) return false;
        try { Object c = cp(p); return c != null && (boolean) isIn.invoke(c); }
        catch (ReflectiveOperationException | RuntimeException e) { warn("PvPManager isInCombat failed (" + e + ")"); return false; }
    }

    /** Puts p in combat (enemy = who they fight; null = a mimic, so they're their own "enemy" and the tag just runs). */
    static boolean tag(Player p, Player enemy) {
        if (donut() != null) {
            try {
                dcTag.invoke(dc, p);
                if (enemy != null) {
                    dcTag.invoke(dc, enemy);
                    dcMap(dcPairs).put(p.getUniqueId(), enemy.getUniqueId());
                    dcMap(dcPairs).put(enemy.getUniqueId(), p.getUniqueId());
                }
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) { warn("DonutCombat tag failed (" + e + ")"); return false; }
        }
        if (!present()) return false;
        try {
            Object c = cp(p);
            if (c == null) return false;
            Object e = enemy != null ? cp(enemy) : c;
            tag.invoke(c, false, e);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) { warn("PvPManager tag failed (" + e + ")"); return false; }
    }

    /** Takes p out of combat. */
    static void untag(Player p) {
        if (donut() != null) {
            try { dcEnd.invoke(dc, p.getUniqueId()); } catch (ReflectiveOperationException | RuntimeException e) { warn("DonutCombat untag failed (" + e + ")"); }
            return;
        }
        if (!present()) return;
        try { Object c = cp(p); if (c != null) untag.invoke(c, apiReason); }
        catch (ReflectiveOperationException | RuntimeException e) { warn("PvPManager untag failed (" + e + ")"); }
    }

    /** Forgets that a and b are enemies (both ways), without untagging either. */
    static void dropPair(Player a, Player b) {
        if (donut() != null) {
            try {
                java.util.Map<java.util.UUID, Object> m = dcMap(dcPairs);
                m.remove(a.getUniqueId(), b.getUniqueId());
                m.remove(b.getUniqueId(), a.getUniqueId());
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
            return;
        }
        if (!present()) return;
        try {
            Object ca = cp(a), cb = cp(b);
            if (ca != null && cb != null) { removeEnemy.invoke(ca, cb); removeEnemy.invoke(cb, ca); }
        } catch (ReflectiveOperationException | RuntimeException e) { warn("PvPManager removeEnemy failed (" + e + ")"); }
    }

    /** How many enemies PvPManager has on p besides `except` (null = all). */
    static int otherEnemies(Player p, Player except) {
        if (donut() != null) {
            try {
                Object o = dcMap(dcPairs).get(p.getUniqueId());
                return o != null && except != null && !o.equals(except.getUniqueId()) && Bukkit.getPlayer((java.util.UUID) o) != null ? 1 : 0;
            } catch (ReflectiveOperationException | RuntimeException e) { return 0; }
        }
        if (!present()) return 0;
        try {
            Object c = cp(p);
            if (c == null) return 0;
            int n = 0;
            for (Object e : (Set<?>) getEnemies.invoke(c)) {
                Object ep = getPlayer.invoke(e);
                if (ep != null && ep != p && ep != except) n++;
            }
            return n;
        } catch (ReflectiveOperationException | RuntimeException e) { return 0; }
    }

    /** PvPManager's tag length in seconds (its `Combat Tag.Time`), or 0 without it. */
    static int seconds() {
        if (donut() != null) {
            try { return dcDur.getInt(dc); } catch (ReflectiveOperationException | RuntimeException e) { return dc.getConfig().getInt("combat-duration", 15); }
        }
        Plugin p = plugin();
        return p == null ? 0 : p.getConfig().getInt("Combat Tag.Time", 15);
    }
}
