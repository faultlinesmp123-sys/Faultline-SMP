package net.faultlinesmp.cosmetics;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Names in public messages: an anonymous outlaw shows as "???" (FaultlineItems' OutlawNames, by reflection). */
final class Anon {
    private static Object owner;
    private static java.lang.reflect.Method name, hidden;

    private Anon() { }

    private static boolean find() {
        org.bukkit.plugin.Plugin it = Bukkit.getPluginManager().getPlugin("FaultlineItems");
        if (it == null || !it.isEnabled()) return false;
        if (it != owner) {
            owner = it;
            try {
                Class<?> c = Class.forName("net.faultlinesmp.items.OutlawNames", true, it.getClass().getClassLoader());
                name = c.getMethod("name", Player.class);
                hidden = c.getMethod("hidden", java.util.UUID.class);
            } catch (ReflectiveOperationException | LinkageError e) { name = null; hidden = null; }
        }
        return name != null;
    }

    static String name(Player p) {
        if (p == null) return "???";
        try { if (find()) return (String) name.invoke(null, p); } catch (ReflectiveOperationException | RuntimeException ignored) { }
        return p.getName();
    }

    static boolean hidden(Player p) {
        if (p == null) return false;
        try { if (find()) return (boolean) hidden.invoke(null, p.getUniqueId()); } catch (ReflectiveOperationException | RuntimeException ignored) { }
        return false;
    }
}
