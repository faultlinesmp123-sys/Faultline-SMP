package net.faultlinesmp.events;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.persistence.PersistentDataType;

/** FaultlineItems' /allevents off: a flag on the main world. While it's set, nothing starts on its own and running events stop. */
final class Quiet {
    private static final NamespacedKey KEY = NamespacedKey.fromString("faultlineitems:events_off");
    private Quiet() {}

    static boolean off() {
        try {
            if (Bukkit.getWorlds().isEmpty()) return false;
            World w = Bukkit.getWorlds().get(0);
            Byte b = w.getPersistentDataContainer().get(KEY, PersistentDataType.BYTE);
            return b != null && b != 0;
        } catch (RuntimeException e) { return false; }
    }
}
