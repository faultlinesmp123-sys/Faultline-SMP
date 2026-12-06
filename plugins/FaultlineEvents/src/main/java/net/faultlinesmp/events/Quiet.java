package net.faultlinesmp.events;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

/** FaultlineItems' /allevents off: a flag on the main world. While it's set, nothing starts on its own and running events stop. */
final class Quiet {
    private static final NamespacedKey KEY = NamespacedKey.fromString("faultlineitems:events_off");
    private Quiet() {}

    private static boolean cached;
    private static long readAt = Long.MIN_VALUE;

    /** Read at most once a second (it's asked on every spawn and on several per-tick checks). */
    static boolean off() {
        long now = System.nanoTime();
        if (now - readAt < 1_000_000_000L) return cached;
        readAt = now;
        try {
            java.util.List<World> ws = Bukkit.getWorlds();
            if (ws.isEmpty()) return cached = false;
            Byte b = ws.get(0).getPersistentDataContainer().get(KEY, PersistentDataType.BYTE);
            return cached = b != null && b != 0;
        } catch (RuntimeException e) { return cached = false; }
    }
}
