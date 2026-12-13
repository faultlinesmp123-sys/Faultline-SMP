package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * THE OUTLAW RADAR (2.0; config `outlaw-radar:`): every outlaw (ability holder) carries one, handed out like the Magic Mirror.
 * HELD (either hand): the nearest player in your world within `range` 1000 = their name, distance, an arrow and above/below in
 * the action bar, the compass needle points at them, and a ping that speeds up as you close in. RIGHT-CLICK = a sweep: the 5
 * nearest with distance and direction in chat (`sweep-cooldown-seconds` 20). Never shows: you, vanished staff, creative /
 * spectator players; other HIDDEN outlaws show as "Outlaw ???". Dropping it puts it away (it vanishes) until /radar. Anyone else's radar is deleted.
 */
final class OutlawRadar implements Listener {

    private final FaultlineItems plugin;
    private final NamespacedKey key, awayKey;
    private final Map<UUID, Long> sweepAt = new HashMap<>();
    private final Map<UUID, Integer> pingIn = new HashMap<>();
    private final Map<UUID, Location> aims = new HashMap<>();
    private long ticks;
    private final Set<UUID> pointing = new HashSet<>();

    OutlawRadar(FaultlineItems plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "outlaw_radar");
        this.awayKey = new NamespacedKey(plugin, "radar_put_away");
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { for (Player p : Bukkit.getOnlinePlayers()) { try { sweep(p); } catch (RuntimeException ignored) { } } }, 110L, 100L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 10L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("outlaw-radar.enabled", true); }
    boolean may(Player p) { return on() && plugin.abilities != null && plugin.abilities.outlawMember(p); }
    boolean mayKeep(Player p) { return plugin.outlawMirror != null ? plugin.outlawMirror.mayKeep(p) : may(p); }

    ItemStack item() {
        ItemStack it = new ItemStack(Material.COMPASS);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Outlaw Radar");
        m.setLore(List.of(ChatColor.GRAY + "Hold it: roughly how far someone is,", ChatColor.GRAY + "and roughly which way (never who).",
                ChatColor.GRAY + "Right-click: how many players are near.", ChatColor.DARK_GRAY + "Drop it to put it away, /radar to get it back."));
        m.addEnchant(Enchantment.UNBREAKING, 1, true);
        m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    boolean isRadar(ItemStack it) { return it != null && it.getType() == Material.COMPASS && it.getPersistentDataContainer().has(key); }

    /** Outlaws: exactly one. Everyone else (but admins): none. */
    void sweep(Player p) {
        if (!on() || p.getGameMode() == GameMode.SPECTATOR) return;
        boolean may = may(p), keep = mayKeep(p);
        int have = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (!isRadar(it)) continue;
            if (keep && have == 0) { have++; continue; }
            inv.setItem(i, null);
        }
        if (isRadar(p.getItemOnCursor())) { if (keep && have == 0) have++; else p.setItemOnCursor(null); }
        Inventory ec = p.getEnderChest();
        for (int i = 0; i < ec.getSize(); i++) if (isRadar(ec.getItem(i))) ec.setItem(i, null);
        if (may && have == 0 && !p.isDead() && inv.firstEmpty() >= 0 && !p.getPersistentDataContainer().has(awayKey)) {
            inv.addItem(item());
            p.sendMessage(ChatColor.DARK_RED + "An Outlaw Radar hums in your pack. " + ChatColor.GRAY + "Hold it to track the nearest player.");
        }
    }

    // ---------------------------------------------------------------- tracking

    private boolean holding(Player p) { return isRadar(p.getInventory().getItemInMainHand()) || isRadar(p.getInventory().getItemInOffHand()); }

    /** Who the radar can see: same world, not you, survival / adventure, not vanished, not a hidden outlaw. */
    private boolean target(Player me, Player o) {
        if (o.equals(me) || !o.getWorld().equals(me.getWorld()) || o.isDead()) return false;
        if (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR) return false;
        if (o.hasMetadata("vanished") || (plugin.vanish != null && plugin.vanish.vanished(o))) return false;
        return true;
    }

    /** How a target is named: a HIDDEN outlaw stays anonymous ("Outlaw ???"), everyone else by name. */
    private String label(Player o) {
        return plugin.abilities != null && plugin.abilities.outlaw(o) ? "Outlaw ???" : o.getName();
    }

    private List<Player> nearest(Player me, int n) {
        double range = Balance.num(plugin, "outlaw-radar.range", 1000, 500);
        Location at = me.getLocation();
        List<Player> list = new ArrayList<>();
        for (Player o : me.getWorld().getPlayers()) if (target(me, o) && o.getLocation().distanceSquared(at) <= range * range) list.add(o);
        list.sort(Comparator.comparingDouble(o -> o.getLocation().distanceSquared(at)));
        return list.size() > n ? list.subList(0, n) : list;
    }

    private void tick() {
        ticks++;
        if (!on()) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!holding(p) || !may(p) && !mayKeep(p)) {
                aims.remove(id);
                if (pointing.remove(id)) p.setCompassTarget(p.getWorld().getSpawnLocation());
                continue;
            }
            p.setMetadata("faultline_tracker", new org.bukkit.metadata.FixedMetadataValue(plugin, System.currentTimeMillis()));
            List<Player> near = nearest(p, 1);
            if (near.isEmpty()) {
                p.sendActionBar(net.kyori.adventure.text.Component.text("⌖ Nobody within range", net.kyori.adventure.text.format.NamedTextColor.DARK_GRAY));
                continue;
            }
            // NERFED: no name, no height, the distance only roughly, and the needle drifts (re-aimed every 5 s, off by up to 15%)
            Player t = near.get(0);
            Location a = p.getLocation(), b = t.getLocation();
            double d = a.distance(b);
            String how = d < 40 ? "close" : "~" + (int) (Math.round(d / 100.0) * 100 == 0 ? 100 : Math.round(d / 100.0) * 100) + "m";
            p.sendActionBar(net.kyori.adventure.text.Component.text("⌖ Someone " + how + " " + arrow(a, b),
                    net.kyori.adventure.text.format.NamedTextColor.GOLD));
            Location aim = aims.get(id);
            if (aim == null || !aim.getWorld().equals(b.getWorld()) || ticks % 10 == 0) {
                double off = d * 0.15;
                aim = b.clone().add((Math.random() * 2 - 1) * off, 0, (Math.random() * 2 - 1) * off);
                aims.put(id, aim);
            }
            p.setCompassTarget(aim);
            pointing.add(id);
            // a ping: slower the further away
            int every = d < 40 ? 2 : d < 200 ? 4 : 6;
            int left = pingIn.getOrDefault(id, 0) - 1;
            if (left <= 0) { p.playSound(p, Sound.BLOCK_NOTE_BLOCK_HAT, 0.35f, 1.2f); left = every; }
            pingIn.put(id, left);
        }
    }

    /** An arrow for where b is from a, turned by a's facing. */
    static String arrow(Location a, Location b) {
        double ang = Math.toDegrees(Math.atan2(-(b.getX() - a.getX()), b.getZ() - a.getZ()));
        double diff = ((ang - a.getYaw()) % 360 + 540) % 360 - 180;
        String[] ar = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        return ar[(int) Math.floorMod(Math.round(diff / 45.0), 8)];
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!isRadar(e.getItem())) return;
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null && e.getClickedBlock().getType() == Material.LODESTONE) e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        if (!may(p) && !mayKeep(p)) return;
        long now = System.currentTimeMillis(), cd = (long) (Balance.num(plugin, "outlaw-radar.sweep-cooldown-seconds", 20, 60) * 1000);
        Long last = sweepAt.get(p.getUniqueId());
        if (last != null && now - last < cd) {
            p.sendActionBar(net.kyori.adventure.text.Component.text("Radar sweep ready in " + ((cd - (now - last)) / 1000 + 1) + "s", net.kyori.adventure.text.format.NamedTextColor.GRAY));
            return;
        }
        sweepAt.put(p.getUniqueId(), now);
        List<Player> near = nearest(p, 50);
        p.playSound(p, Sound.BLOCK_BEACON_POWER_SELECT, 0.6f, 1.6f);
        int r = (int) Balance.num(plugin, "outlaw-radar.range", 1000, 500);
        p.sendMessage(ChatColor.DARK_RED + "⌖ Radar sweep: " + ChatColor.GRAY + (near.isEmpty() ? "nobody" : near.size() + (near.size() == 1 ? " player" : " players"))
                + " within " + r + " blocks.");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!on() || !isRadar(e.getItemDrop().getItemStack())) return;
        e.getItemDrop().remove();
        e.getPlayer().getPersistentDataContainer().set(awayKey, PersistentDataType.BYTE, (byte) 1);
        e.getPlayer().sendMessage(ChatColor.DARK_RED + "You put the Outlaw Radar away. " + ChatColor.GRAY + "Type " + ChatColor.WHITE + "/radar" + ChatColor.GRAY + " to get it back.");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) { if (on()) e.getDrops().removeIf(this::isRadar); }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) sweep(e.getPlayer()); }, 50L);
    }

    /** /radar: give it back after it was put away. */
    void command(Player p) {
        if (!may(p)) { p.sendMessage(ChatColor.RED + "Only outlaws carry an Outlaw Radar."); return; }
        p.getPersistentDataContainer().remove(awayKey);
        for (ItemStack it : p.getInventory().getContents()) if (isRadar(it)) { p.sendMessage(ChatColor.GRAY + "You already have it."); return; }
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage(ChatColor.RED + "Make room in your inventory first."); return; }
        p.getInventory().addItem(item());
        p.sendMessage(ChatColor.DARK_RED + "The Outlaw Radar is back in your pack.");
    }
}
