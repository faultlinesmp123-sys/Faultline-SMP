package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.function.Predicate;

/**
 * TNT minecart PvP is allowed, but tamer (2.0):
 *  - a TNT minecart's explosion hurts players x`cart-pvp.damage-multiplier` (0.55 = 45% less);
 *  - one cart can never take a player at full health below `cart-pvp.min-health-left` (2 = 1 heart): no one-shots;
 *  - a player carries at most `inventory-limits.max-per-kind` (5) TNT minecarts, 5 shulker boxes and 5 bundles (each kind
 *    counted on its own; chests / ender chests aren't limited), and at most 4 enchanted golden apples
 *    (`inventory-limits.max-enchanted-golden-apples`). Extra ones go back into the container they have open, else
 *    drop at their feet. Creative / spectator aren't limited.
 * Crystal and respawn anchor PvP stay banned (server rule).
 */
final class CartPvp implements Listener {

    private final FaultlineItems plugin;

    CartPvp(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!limitsOn()) return;
            for (Player p : Bukkit.getOnlinePlayers()) enforce(p);
        }, 40L, 10L);
    }

    // ---------------------------------------------------------------- the cart's blast

    double mult() { return Math.max(0, plugin.getConfig().getDouble("cart-pvp.damage-multiplier", 0.55)); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCartBlast(EntityDamageByEntityEvent e) {
        if (!plugin.getConfig().getBoolean("cart-pvp.enabled", true)) return;
        if (!(e.getDamager() instanceof ExplosiveMinecart) || !(e.getEntity() instanceof Player p)) return;
        e.setDamage(e.getDamage() * mult());
        // no one-shot: a player at full health keeps at least min-health-left from a single cart
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        double full = max == null ? 20 : max.getValue();
        if (p.getHealth() < full - 0.01) return;
        double keep = Math.max(1, plugin.getConfig().getDouble("cart-pvp.min-health-left", 2));
        double pool = p.getHealth() + p.getAbsorptionAmount();
        double fin = e.getFinalDamage();
        if (fin > pool - keep && fin > 0) {
            double allowed = Math.max(0, pool - keep);
            e.setDamage(e.getDamage() * (allowed / fin));
        }
    }

    // ---------------------------------------------------------------- 5 of each in your inventory

    boolean limitsOn() { return plugin.getConfig().getBoolean("inventory-limits.enabled", true); }
    int max() { return Math.max(1, plugin.getConfig().getInt("inventory-limits.max-per-kind", 5)); }
    int max(Kind k) {
        if (k == Kind.EGAPS) return Math.max(0, plugin.getConfig().getInt("inventory-limits.max-enchanted-golden-apples", 4));
        return max();
    }

    enum Kind {
        CARTS("TNT minecarts", it -> it.getType() == Material.TNT_MINECART),
        SHULKERS("shulker boxes", it -> Tag.SHULKER_BOXES.isTagged(it.getType())),
        BUNDLES("bundles", it -> it.getType() == Material.BUNDLE || it.getType().name().endsWith("_BUNDLE")),
        EGAPS("enchanted golden apples", it -> it.getType() == Material.ENCHANTED_GOLDEN_APPLE);
        final String name; final Predicate<ItemStack> is;
        Kind(String name, Predicate<ItemStack> is) { this.name = name; this.is = is; }
        static Kind of(ItemStack it) {
            if (it == null || it.getType().isAir()) return null;
            for (Kind k : values()) if (k.is.test(it)) return k;
            return null;
        }
    }

    static boolean exempt(Player p) { return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR; }

    int count(Player p, Kind k) {
        int n = 0;
        PlayerInventory inv = p.getInventory();
        for (ItemStack it : inv.getStorageContents()) if (Kind.of(it) == k) n += it.getAmount();
        if (Kind.of(inv.getItemInOffHand()) == k) n += inv.getItemInOffHand().getAmount();
        ItemStack cur = p.getItemOnCursor();
        if (Kind.of(cur) == k) n += cur.getAmount();
        return n;
    }

    void enforce(Player p) {
        if (exempt(p)) return;
        for (Kind k : Kind.values()) {
            int over = count(p, k) - max(k);
            if (over <= 0) continue;
            PlayerInventory inv = p.getInventory();
            Inventory top = p.getOpenInventory().getTopInventory();
            boolean realTop = top != null && top.getHolder(false) instanceof org.bukkit.block.Container;
            // take the extras from the back of the inventory first (the hotbar keeps what you're using)
            ItemStack[] slots = inv.getStorageContents();
            for (int i = slots.length - 1; i >= 0 && over > 0; i--) {
                ItemStack it = slots[i];
                if (Kind.of(it) != k) continue;
                int take = Math.min(over, it.getAmount());
                ItemStack out = it.clone(); out.setAmount(take);
                it.setAmount(it.getAmount() - take);
                inv.setItem(i, it.getAmount() <= 0 ? null : it);
                over -= take;
                giveBack(p, realTop ? top : null, out);
            }
            if (over > 0 && Kind.of(inv.getItemInOffHand()) == k) {
                ItemStack it = inv.getItemInOffHand();
                int take = Math.min(over, it.getAmount());
                ItemStack out = it.clone(); out.setAmount(take);
                it.setAmount(it.getAmount() - take);
                inv.setItemInOffHand(it.getAmount() <= 0 ? null : it);
                over -= take;
                giveBack(p, realTop ? top : null, out);
            }
            p.sendActionBar(ChatColor.RED + "You can carry at most " + max(k) + " " + k.name + ".");
        }
    }

    void giveBack(Player p, Inventory top, ItemStack out) {
        if (top != null) {
            var left = top.addItem(out);
            if (left.isEmpty()) return;
            out = left.values().iterator().next();
        }
        Item drop = p.getWorld().dropItem(p.getLocation(), out);
        drop.setOwner(p.getUniqueId());
        drop.setPickupDelay(60);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!limitsOn() || !(e.getEntity() instanceof Player p) || exempt(p)) return;
        ItemStack it = e.getItem().getItemStack();
        Kind k = Kind.of(it);
        if (k == null) return;
        int room = max(k) - count(p, k);
        if (room <= 0) { e.setCancelled(true); return; }
        if (it.getAmount() > room) {
            e.setCancelled(true);
            ItemStack give = it.clone(); give.setAmount(room);
            var left = p.getInventory().addItem(give);
            int taken = room - left.values().stream().mapToInt(ItemStack::getAmount).sum();
            if (taken > 0) { it.setAmount(it.getAmount() - taken); e.getItem().setItemStack(it); }
        }
    }

    // ---------------------------------------------------------------- enchanted golden apple cooldown

    static final org.bukkit.NamespacedKey GAP_UNTIL = new org.bukkit.NamespacedKey("faultlineitems", "egap_cooldown_until");

    long gapTicks() { return Math.max(0, Math.round(plugin.getConfig().getDouble("gapple-cooldown.seconds", 72) * 20)); }

    /** Eating an enchanted golden apple = no golden apples of either kind for 1.2 minutes (kept over relogs). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEat(org.bukkit.event.player.PlayerItemConsumeEvent e) {
        if (!plugin.getConfig().getBoolean("gapple-cooldown.enabled", true)) return;
        Material m = e.getItem().getType();
        if (m != Material.GOLDEN_APPLE && m != Material.ENCHANTED_GOLDEN_APPLE) return;
        Player p = e.getPlayer();
        if (exempt(p)) return;
        long left = gapLeftTicks(p);
        if (left > 0) {
            e.setCancelled(true);
            applyGap(p, left);
            p.sendActionBar(ChatColor.RED + "You can't eat golden apples for " + ((left + 19) / 20) + "s.");
            return;
        }
        if (m != Material.ENCHANTED_GOLDEN_APPLE) return;
        long t = gapTicks();
        if (t <= 0) return;
        p.getPersistentDataContainer().set(GAP_UNTIL, org.bukkit.persistence.PersistentDataType.LONG, System.currentTimeMillis() + t * 50);
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) applyGap(p, t); });
    }

    long gapLeftTicks(Player p) {
        Long until = p.getPersistentDataContainer().get(GAP_UNTIL, org.bukkit.persistence.PersistentDataType.LONG);
        if (until == null) return 0;
        long ms = until - System.currentTimeMillis();
        return ms <= 0 ? 0 : ms / 50;
    }

    void applyGap(Player p, long ticks) {
        int t = (int) Math.min(Integer.MAX_VALUE, ticks);
        p.setCooldown(Material.GOLDEN_APPLE, t);
        p.setCooldown(Material.ENCHANTED_GOLDEN_APPLE, t);
    }

    @EventHandler
    public void onJoinGap(org.bukkit.event.player.PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            long left = gapLeftTicks(p);
            if (left > 0) applyGap(p, left);
        }, 5L);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (limitsOn() && e.getPlayer() instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) enforce(p); });
    }
}
