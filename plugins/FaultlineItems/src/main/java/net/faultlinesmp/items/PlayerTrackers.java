package net.faultlinesmp.items;

import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * THE TWO HELD TRACKERS (config `player-trackers:`; they replace the ten tracker accessories and the Outlaw Radar).
 * SEEKER'S COMPASS (COMPASS, PDC `faultlineitems:seeker_compass`, recipe IRI/RCR/IPI = iron, redstone, compass, ender pearl):
 *   right-click = one REDSTONE DUST from your inventory: the nearest player in your world within `seeker-range` 1500, as a rough
 *   distance (to the nearest `seeker-round-to` 25) + direction + above / below, and the needle (a lodestone target on this
 *   item only) points where they stood. `seeker-cooldown-seconds` 20, doubled in combat. Never: you, vanished staff,
 *   creative / spectator players; hidden outlaws show as ???.
 * VENGEANCE COMPASS (RECOVERY_COMPASS, PDC `faultlineitems:vengeance_compass`, recipe B/BRB/F = bones, a recovery compass, a
 *   fermented spider eye): for `vengeance-minutes` 10 after a PLAYER kills you, holding it shows your killer's distance and
 *   direction live in the action bar (any distance, same world; "another world" otherwise). Its needle is the vanilla recovery
 *   compass: it points at your last death spot. Both: vanilla looks, stack 1, never accessories.
 */
final class PlayerTrackers implements Listener {

    enum Kind { SEEKER, VENGEANCE }

    private final FaultlineItems plugin;
    private final NamespacedKey seekerKey, vengeKey;
    private final Map<UUID, Long> seekReady = new HashMap<>();
    private final Map<UUID, UUID> killer = new HashMap<>();
    private final Map<UUID, Long> killerUntil = new HashMap<>();

    PlayerTrackers(FaultlineItems plugin) {
        this.plugin = plugin;
        seekerKey = new NamespacedKey(plugin, "seeker_compass");
        vengeKey = new NamespacedKey(plugin, "vengeance_compass");
        recipes();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("player-trackers.enabled", true); }
    private double cfg(String k, double d) { return plugin.getConfig().getDouble("player-trackers." + k, d); }

    ItemStack item(Kind k) {
        ItemStack it = new ItemStack(k == Kind.SEEKER ? Material.COMPASS : Material.RECOVERY_COMPASS);
        ItemMeta im = it.getItemMeta();
        if (k == Kind.SEEKER) {
            im.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Seeker's Compass");
            im.setLore(List.of(ChatColor.GRAY + "Right-click: uses 1 Redstone Dust.", ChatColor.GRAY + "Finds the nearest player in your world",
                    ChatColor.GRAY + "(rough distance + direction) and the", ChatColor.GRAY + "needle points where they stood.",
                    ChatColor.DARK_GRAY + "20 s between uses (40 s in combat)."));
            im.getPersistentDataContainer().set(seekerKey, PersistentDataType.BYTE, (byte) 1);
        } else {
            im.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Vengeance Compass");
            im.setLore(List.of(ChatColor.GRAY + "For 10 minutes after a player kills you,", ChatColor.GRAY + "hold it: your killer's distance and",
                    ChatColor.GRAY + "direction. The needle points at", ChatColor.GRAY + "where you died."));
            im.getPersistentDataContainer().set(vengeKey, PersistentDataType.BYTE, (byte) 1);
        }
        im.setMaxStackSize(1);
        im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        it.setItemMeta(im);
        return it;
    }

    private boolean is(ItemStack it, Kind k) {
        if (it == null || it.getType() != (k == Kind.SEEKER ? Material.COMPASS : Material.RECOVERY_COMPASS)) return false;
        try { return it.getPersistentDataContainer().has(k == Kind.SEEKER ? seekerKey : vengeKey); } catch (RuntimeException e) { return false; }
    }

    private void recipes() {
        try {
            ShapedRecipe r = new ShapedRecipe(new NamespacedKey(plugin, "seeker_compass"), item(Kind.SEEKER));
            r.shape("IRI", "RCR", "IPI");
            r.setIngredient('I', Material.IRON_INGOT); r.setIngredient('R', Material.REDSTONE);
            r.setIngredient('C', Material.COMPASS); r.setIngredient('P', Material.ENDER_PEARL);
            Bukkit.addRecipe(r);
            r = new ShapedRecipe(new NamespacedKey(plugin, "vengeance_compass"), item(Kind.VENGEANCE));
            r.shape(" B ", "BRB", " F ");
            r.setIngredient('B', Material.BONE); r.setIngredient('R', Material.RECOVERY_COMPASS);
            r.setIngredient('F', Material.FERMENTED_SPIDER_EYE);
            Bukkit.addRecipe(r);
        } catch (RuntimeException e) { plugin.getLogger().warning("[Trackers] recipes: " + e.getMessage()); }
    }

    // ------------------------------------------------------------------ who can be found

    private static boolean findable(Player t) {
        if (t.getGameMode() == GameMode.CREATIVE || t.getGameMode() == GameMode.SPECTATOR || t.isDead()) return false;
        return !t.hasMetadata("vanished");
    }

    private static String shown(Player t) {
        try { return OutlawNames.name(t); } catch (Throwable e) { return t.getName(); }
    }

    private boolean combat(Player p) {
        try { return plugin.riptideLock != null && plugin.riptideLock.inCombat(p); } catch (RuntimeException e) { return false; }
    }

    static String dir(Location from, Location to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        String[] dirs = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        return dirs[(int) Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 45.0), 8L)];
    }

    /** An arrow relative to where the player looks. */
    static String arrow(Location from, Location to) {
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
        double want = Math.toDegrees(Math.atan2(-dx, dz)), rel = ((want - from.getYaw()) % 360 + 540) % 360 - 180;
        String[] a = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        return a[(int) Math.floorMod(Math.round(rel / 45.0), 8L)];
    }

    private static long round(double d, double to) { return to <= 1 ? Math.round(d) : Math.max((long) to, Math.round(d / to) * (long) to); }

    // ------------------------------------------------------------------ the Seeker's Compass

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        if (!is(it, Kind.SEEKER)) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.LODESTONE) { e.setCancelled(true); return; }
        e.setCancelled(true);
        if (!on()) return;
        long now = System.currentTimeMillis();
        long ready = seekReady.getOrDefault(p.getUniqueId(), 0L);
        if (now < ready) { bar(p, ChatColor.GRAY + "The needle is still settling... " + (ready - now + 999) / 1000 + " s"); return; }
        if (p.getGameMode() != GameMode.CREATIVE && !p.getInventory().containsAtLeast(new ItemStack(Material.REDSTONE), 1)) {
            bar(p, ChatColor.RED + "It needs 1 Redstone Dust."); return;
        }
        double range = cfg("seeker-range", 1500);
        Player best = null; double bd = Double.MAX_VALUE;
        for (Player t : p.getWorld().getPlayers()) {
            if (t == p || !findable(t)) continue;
            double d = t.getLocation().distance(p.getLocation());
            if (d <= range && d < bd) { bd = d; best = t; }
        }
        seekReady.put(p.getUniqueId(), now + (long) (cfg("seeker-cooldown-seconds", 20) * 1000 * (combat(p) ? 2 : 1)));
        if (p.getGameMode() != GameMode.CREATIVE) p.getInventory().removeItem(new ItemStack(Material.REDSTONE, 1));
        if (best == null) {
            bar(p, ChatColor.GRAY + "Nobody within " + (int) range + " blocks.");
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.8f, 0.6f);
            return;
        }
        Location at = best.getLocation();
        double dy = at.getY() - p.getLocation().getY();
        String y = dy > 12 ? ", above you" : dy < -12 ? ", below you" : "";
        bar(p, ChatColor.GOLD + shown(best) + ChatColor.GRAY + " ~" + round(bd, cfg("seeker-round-to", 25)) + " blocks "
                + dir(p.getLocation(), at) + " " + ChatColor.YELLOW + arrow(p.getLocation(), at) + ChatColor.GRAY + y);
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
        EquipmentSlot hand = e.getHand() == null ? EquipmentSlot.HAND : e.getHand();
        ItemStack held = hand == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
        if (is(held, Kind.SEEKER) && held.getItemMeta() instanceof CompassMeta cm) {
            cm.setLodestone(at.getBlock().getLocation());
            cm.setLodestoneTracked(false);
            held.setItemMeta(cm);
        }
    }

    // ------------------------------------------------------------------ the Vengeance Compass

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player v = e.getEntity(), k = v.getKiller();
        if (k == null || k == v) return;
        killer.put(v.getUniqueId(), k.getUniqueId());
        killerUntil.put(v.getUniqueId(), System.currentTimeMillis() + (long) (cfg("vengeance-minutes", 10) * 60_000));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { seekReady.remove(e.getPlayer().getUniqueId()); }

    private void tick() {
        if (!on()) return;
        long now = System.currentTimeMillis();
        killerUntil.entrySet().removeIf(en -> { if (en.getValue() < now) { killer.remove(en.getKey()); return true; } return false; });
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!is(p.getInventory().getItemInMainHand(), Kind.VENGEANCE) && !is(p.getInventory().getItemInOffHand(), Kind.VENGEANCE)) continue;
            UUID kid = killer.get(p.getUniqueId());
            if (kid == null) { bar(p, ChatColor.DARK_GRAY + "No one to hunt. (The needle points where you died.)"); continue; }
            long left = (killerUntil.get(p.getUniqueId()) - now) / 1000;
            Player k = Bukkit.getPlayer(kid);
            String time = ChatColor.DARK_GRAY + " (" + left / 60 + ":" + String.format("%02d", left % 60) + ")";
            if (k == null || !k.isOnline()) { bar(p, ChatColor.RED + "Your killer isn't online." + time); continue; }
            if (k.getWorld() != p.getWorld()) { bar(p, ChatColor.RED + shown(k) + ChatColor.GRAY + " is in another world." + time); continue; }
            double d = k.getLocation().distance(p.getLocation());
            bar(p, ChatColor.DARK_RED + shown(k) + ChatColor.GRAY + " ~" + round(d, cfg("vengeance-round-to", 10)) + " blocks "
                    + dir(p.getLocation(), k.getLocation()) + " " + ChatColor.RED + arrow(p.getLocation(), k.getLocation()) + time);
        }
    }

    private static void bar(Player p, String s) {
        p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(s));
    }
}
