package net.faultlinesmp.items;

import org.bukkit.entity.Player;

import java.util.Set;
import java.util.UUID;

/**
 * The ONE place every plugin asks "how do I name this player in a message everyone sees?" (other plugins by reflection,
 * through their own `Anon` helper). A hidden, anonymous outlaw is "???" in every broadcast: kill feed, rank ups, loot,
 * achievements, Index firsts... (before, "X slew the Queen" while X wasn't in the tab list = everyone knew X was an outlaw).
 * The set is rebuilt every second by Shroud.tick on the main thread; reads are lock-free.
 */
public final class OutlawNames {
    private OutlawNames() { }

    static volatile Set<UUID> anon = Set.of();
    static volatile Set<String> anonNames = Set.of(); // lower case
    static volatile FaultlineItems plugin;

    public static boolean hidden(UUID id) { return id != null && anon.contains(id); }

    /** The name to put in a message everyone sees. */
    public static String name(Player p) {
        if (p == null) return null;
        return anon.contains(p.getUniqueId()) ? "???" : p.getName();
    }

    /** For a player who may be offline (by UUID and last known name). */
    public static String name(UUID id, String fallback) {
        if (id != null && anon.contains(id)) return "???";
        FaultlineItems pl = plugin;
        if (fallback != null && pl != null && pl.abilities != null) {
            try { return pl.abilities.shown(fallback); } catch (RuntimeException ignored) { }
        }
        if (fallback != null && anonNames.contains(fallback.toLowerCase(java.util.Locale.ROOT))) return "???";
        return fallback;
    }
}
