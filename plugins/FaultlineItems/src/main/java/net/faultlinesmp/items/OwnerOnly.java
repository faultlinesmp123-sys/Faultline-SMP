package net.faultlinesmp.items;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * 2.0: /adminmenu, /itemsmenu and the ability commands are ONLY for the names in `owner-only.users` (default
 * [voisethegoat], any case, op or not) and the console. An empty list = the old permission rule.
 */
final class OwnerOnly {
    private OwnerOnly() { }

    static boolean is(FaultlineItems plugin, CommandSender s, String fallbackPerm) {
        if (!(s instanceof Player p)) return true;
        List<String> names = plugin.getConfig().isList("owner-only.users")
                ? plugin.getConfig().getStringList("owner-only.users") : List.of("voisethegoat");
        if (names.isEmpty()) return s.hasPermission(fallbackPerm);
        for (String n : names) if (n != null && n.trim().equalsIgnoreCase(p.getName())) return true;
        return false;
    }
}
