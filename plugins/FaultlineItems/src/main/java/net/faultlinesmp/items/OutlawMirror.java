package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * THE OUTLAWS' MAGIC MIRROR (2.0; config `outlaw-mirror:`). The Magic Mirror is gone for everybody else: no recipe, no
 * /givemirror, and any mirror a non-outlaw carries is deleted. Every ability holder (an outlaw) carries exactly ONE, handed
 * out by itself (join, every 5 s), that never breaks: the outlaws' base (the castle in the Infernal), back to the Overworld
 * (where they last stood there, saved when the mirror takes them out of it), the Overworld's spawn, or home (bed).
 * Dropping it PUTS IT AWAY (it vanishes, no ground item = no copies) and it isn't handed back until /mirror. It doesn't drop
 * on death (they'd get a new one anyway).
 */
final class OutlawMirror implements Listener {

    private final FaultlineItems plugin;
    private final NamespacedKey backKey, awayKey;

    OutlawMirror(FaultlineItems plugin) {
        this.plugin = plugin;
        this.backKey = new NamespacedKey(plugin, "mirror_back");
        this.awayKey = new NamespacedKey(plugin, "mirror_put_away");
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { for (Player p : Bukkit.getOnlinePlayers()) { try { sweep(p); } catch (RuntimeException ignored) { } } }, 100L, 100L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("outlaw-mirror.enabled", true); }

    /** May this player use / carry a Magic Mirror: an ability holder (also one who shows as themself or is in a faction). */
    boolean may(Player p) { return on() && plugin.abilities != null && plugin.abilities.of(p) != null; }
    /** Admins may KEEP one they took from /adminmenu (they aren't handed one by themselves). */
    boolean mayKeep(Player p) { return may(p) || p.isOp() || OwnerOnly.is(plugin, p, "items.abilities.admin") || p.hasPermission("items.abilities.admin"); }
    /** One Outlaw Mirror (for /adminmenu). */
    ItemStack item() { return FaultlineItems.MagicMirrorItem.create(plugin); }

    private boolean mirror(ItemStack it) { return FaultlineItems.MagicMirrorItem.isMagicMirror(plugin, it); }

    /** Outlaws: exactly one mirror. Everyone else: none. */
    void sweep(Player p) {
        if (!on() || p.getGameMode() == GameMode.SPECTATOR) return;
        boolean may = may(p), keep = mayKeep(p);
        int have = 0, removed = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || !mirror(it)) continue;
            if (keep && have == 0) { have++; if (it.getAmount() > 1) it.setAmount(1); continue; }
            inv.setItem(i, null); removed++;
        }
        ItemStack cur = p.getItemOnCursor();
        if (mirror(cur)) { if (keep && have == 0) have++; else { p.setItemOnCursor(null); removed++; } }
        Inventory ec = p.getEnderChest();
        for (int i = 0; i < ec.getSize(); i++) if (mirror(ec.getItem(i))) { ec.setItem(i, null); removed++; }
        if (!keep && removed > 0) {
            p.sendMessage(ChatColor.GRAY + "Your Magic Mirror crumbled to dust: Magic Mirrors are gone.");
            plugin.getLogger().info("[OutlawMirror] removed " + removed + " Magic Mirror(s) from " + p.getName());
        }
        if (may && have == 0 && !p.isDead() && inv.firstEmpty() >= 0 && !p.getPersistentDataContainer().has(awayKey)) {
            inv.addItem(FaultlineItems.MagicMirrorItem.create(plugin));
            p.sendMessage(ChatColor.LIGHT_PURPLE + "A Magic Mirror settles into your pack. " + ChatColor.GRAY + "Right-click it: the outlaws' base, the Overworld, home.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) sweep(e.getPlayer()); }, 40L);
        noSkills(e.getPlayer());
    }

    /** The skill tree (FaultlineSkills) is REMOVED: its perks were attribute modifiers saved in the player file, so they're
     *  taken off here (reach, quick builder...), whatever attribute they sit on. */
    private void noSkills(Player p) {
        try {
            for (org.bukkit.attribute.Attribute a : org.bukkit.Registry.ATTRIBUTE) {
                org.bukkit.attribute.AttributeInstance in = p.getAttribute(a);
                if (in == null) continue;
                for (org.bukkit.attribute.AttributeModifier m : new java.util.ArrayList<>(in.getModifiers()))
                    if (m.getKey().getNamespace().equals("faultlineskills")) in.removeModifier(m);
            }
        } catch (Throwable ignored) { }
    }

    /** Dropping it puts it away: the dropped item vanishes, and no new one is handed out until /mirror. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!on() || !mirror(e.getItemDrop().getItemStack())) return;
        Player p = e.getPlayer();
        e.getItemDrop().remove();
        p.getPersistentDataContainer().set(awayKey, PersistentDataType.BYTE, (byte) 1);
        p.getWorld().spawnParticle(org.bukkit.Particle.PORTAL, p.getLocation().add(0, 1, 0), 20, 0.3, 0.4, 0.3, 0.2);
        p.sendMessage(ChatColor.LIGHT_PURPLE + "You put the Magic Mirror away. " + ChatColor.GRAY + "Type " + ChatColor.WHITE + "/mirror" + ChatColor.GRAY + " to get it back.");
    }

    /** /mirror: give it back after it was put away. */
    void command(Player p) {
        if (!may(p)) { p.sendMessage(ChatColor.RED + "Only outlaws carry a Magic Mirror."); return; }
        p.getPersistentDataContainer().remove(awayKey);
        for (ItemStack it : p.getInventory().getContents()) if (mirror(it)) { p.sendMessage(ChatColor.GRAY + "You already have it."); return; }
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage(ChatColor.RED + "Make room in your inventory first."); return; }
        p.getInventory().addItem(FaultlineItems.MagicMirrorItem.create(plugin));
        p.sendMessage(ChatColor.LIGHT_PURPLE + "The Magic Mirror is back in your pack.");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) { if (on()) e.getDrops().removeIf(this::mirror); }

    // ---------------------------------------------------------------- where it goes

    /** The outlaws' base: `outlaw-mirror.base` (world, x, y, z), else the Infernal castle's gate in the first Nether. */
    private Location base() {
        String wn = plugin.getConfig().getString("outlaw-mirror.base.world", "");
        World w = wn == null || wn.isBlank() ? null : Bukkit.getWorld(wn);
        if (w == null) for (World o : Bukkit.getWorlds()) if (o.getEnvironment() == World.Environment.NETHER) { w = o; break; }
        if (w == null) return null;
        return new Location(w, plugin.getConfig().getDouble("outlaw-mirror.base.x", 4906.5), plugin.getConfig().getDouble("outlaw-mirror.base.y", 35),
                plugin.getConfig().getDouble("outlaw-mirror.base.z", -4896.5), (float) plugin.getConfig().getDouble("outlaw-mirror.base.yaw", 0), 0);
    }

    private World overworld() {
        World w = Bukkit.getWorld(plugin.getConfig().getString("outlaw-mirror.overworld", ""));
        return w != null ? w : Bukkit.getWorlds().get(0);
    }

    boolean toBase(Player p) {
        Location to = base();
        if (to == null) { p.sendMessage(ChatColor.RED + "The mirror can't find the base (no Nether)."); return false; }
        if (p.getWorld().getEnvironment() == World.Environment.NORMAL && p.getWorld().equals(overworld())) {
            Location l = p.getLocation();
            p.getPersistentDataContainer().set(backKey, PersistentDataType.STRING, l.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ());
        }
        to.getWorld().getChunkAtAsync(to).thenAccept(c -> { if (p.isOnline()) { p.teleport(stand(to)); p.sendMessage(ChatColor.DARK_RED + "The outlaws' base."); } });
        return true;
    }

    /** Back to the Overworld: where the mirror took them from (`spawn` false and a spot is saved), else its spawn. */
    boolean toOverworld(Player p, boolean spawn) {
        World w = overworld();
        Location to = null;
        String s = spawn ? null : p.getPersistentDataContainer().get(backKey, PersistentDataType.STRING);
        if (s != null) {
            try {
                String[] a = s.split(";");
                World bw = Bukkit.getWorld(a[0]);
                if (bw != null) to = new Location(bw, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]), p.getLocation().getYaw(), 0);
            } catch (RuntimeException ignored) { }
        }
        boolean back = to != null;
        if (to == null) to = w.getSpawnLocation().add(0.5, 0, 0.5);
        Location f = to;
        f.getWorld().getChunkAtAsync(f).thenAccept(c -> { if (p.isOnline()) { p.teleport(stand(f)); p.sendMessage(ChatColor.AQUA + (back ? "Back where you left the Overworld." : "The Overworld's spawn.")); } });
        return true;
    }

    /** A spot to stand at or just above `l` (the ground may have changed since). */
    private static Location stand(Location l) {
        World w = l.getWorld();
        int x = l.getBlockX(), z = l.getBlockZ();
        for (int dy = 0; dy <= 12; dy++) {
            int y = l.getBlockY() + dy;
            if (y + 1 >= w.getMaxHeight()) break;
            Block feet = w.getBlockAt(x, y, z), head = w.getBlockAt(x, y + 1, z);
            if (feet.isPassable() && head.isPassable() && !feet.isLiquid()) { Location o = l.clone(); o.setY(dy == 0 ? l.getY() : y); return o; }
        }
        return l;
    }
}
