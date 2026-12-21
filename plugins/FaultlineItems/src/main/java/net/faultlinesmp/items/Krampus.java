package net.faultlinesmp.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * KRAMPUS' BELL and the Christmas window (krampus.start/end, default 12-01..01-06, zone). Krampus himself is a
 * WinterBosses boss since 2.0 (the old wither-skeleton Krampus is gone: leftovers tagged faultline_krampus* from before
 * are removed on start). The bell (BELL + PDC faultlineitems:krampus_bell; CIC / IBI / CIC = coal blocks, iron bars,
 * a bell) calls him only at Christmas, in the Overworld, out in the snow (admins anywhere).
 */
final class Krampus implements Listener {

    static final String OLD_TAG = "faultline_krampus", OLD_IMP = "faultline_krampus_imp", OLD_PART = "faultline_krampus_part";
    private final FaultlineItems plugin;
    final NamespacedKey bellKey;

    Krampus(FaultlineItems plugin) {
        this.plugin = plugin;
        bellKey = new NamespacedKey(plugin, "krampus_bell");
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) {
                var t = e.getScoreboardTags();
                if ((t.contains(OLD_TAG) || t.contains(OLD_IMP) || t.contains(OLD_PART)) && !t.contains(WinterBosses.TAG) && !t.contains(WinterBosses.MINION_TAG)) e.remove();
            }
        });
        try {
            NamespacedKey rk = new NamespacedKey(plugin, "krampus_bell_recipe");
            if (Bukkit.getRecipe(rk) == null) {
                ShapedRecipe r = new ShapedRecipe(rk, bell(1));
                r.shape("CIC", "IBI", "CIC");
                r.setIngredient('C', Material.COAL_BLOCK);
                r.setIngredient('I', Material.IRON_BARS);
                r.setIngredient('B', Material.BELL);
                Bukkit.addRecipe(r);
            }
        } catch (RuntimeException e) { plugin.getLogger().warning("Krampus' Bell recipe: " + e.getMessage()); }
    }

    boolean season() {
        return HauntedVillage.inWindow(today(), plugin.getConfig().getString("krampus.start", "12-01"), plugin.getConfig().getString("krampus.end", "01-06"));
    }

    java.time.LocalDate today() {
        try { return java.time.LocalDate.now(java.time.ZoneId.of(plugin.getConfig().getString("krampus.zone", "America/New_York"))); }
        catch (RuntimeException e) { return java.time.LocalDate.now(); }
    }

    ItemStack bell(int n) {
        ItemStack it = new ItemStack(Material.BELL, n);
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Krampus' Bell", NamedTextColor.DARK_RED).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        m.lore(List.of(Component.text("Ring it (right-click) out in the snow between", NamedTextColor.GRAY),
                Component.text("December 1 and January 6 and Krampus comes for you.", NamedTextColor.GRAY),
                Component.text("Bring friends. Be good.", NamedTextColor.DARK_GRAY)));
        m.addEnchant(org.bukkit.enchantments.Enchantment.LURE, 1, true);
        m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        m.getPersistentDataContainer().set(bellKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    boolean isBell(ItemStack it) { return it != null && it.hasItemMeta() && it.getPersistentDataContainer().has(bellKey, PersistentDataType.BYTE); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRing(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isBell(e.getItem())) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        boolean admin = p.hasPermission("items.holiday");
        WinterBosses wb = plugin.winterBosses;
        if (wb == null) return;
        if (!admin && !season()) { p.sendMessage(ChatColor.RED + "The bell is silent. Krampus only answers between December 1 and January 6."); return; }
        if (!admin && (p.getWorld().getEnvironment() != World.Environment.NORMAL || !WinterBosses.inSnow(p.getLocation()))) {
            p.sendMessage(ChatColor.RED + "Krampus only answers out in the snow."); return;
        }
        if (wb.live.containsKey(WinterBosses.Kind.KRAMPUS)) { p.sendMessage(ChatColor.RED + "Krampus is already out there."); return; }
        if (wb.summon(WinterBosses.Kind.KRAMPUS, p.getLocation(), false, OutlawNames.name(p)) == null) { p.sendMessage(ChatColor.RED + "No room for him here."); return; }
        if (p.getGameMode() != GameMode.CREATIVE) e.getItem().setAmount(e.getItem().getAmount() - 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { if (isBell(e.getItemInHand())) e.setCancelled(true); }

    void shutdown() { }

    String status() {
        WinterBosses wb = plugin.winterBosses;
        boolean out = wb != null && wb.live.containsKey(WinterBosses.Kind.KRAMPUS);
        return (out ? "Krampus is out" : "Krampus isn't out") + (season() ? " (Winter: on)" : " (not Christmas time)");
    }
}
