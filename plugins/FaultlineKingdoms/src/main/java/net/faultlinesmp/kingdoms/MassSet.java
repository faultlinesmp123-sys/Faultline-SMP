package net.faultlinesmp.kingdoms;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * /factions set all <1-5|none>: puts EVERY known player in one faction (or none) after a confirm menu (Java: a chest menu,
 * Bedrock: a Yes/No form; the console adds "confirm"). Special Guests are left as they are.
 */
final class MassSet implements Listener {
    private final FaultlineKingdoms pl;
    MassSet(FaultlineKingdoms pl) { this.pl = pl; }

    static final class Holder implements InventoryHolder {
        final int k; Inventory inv;
        Holder(int k) { this.k = k; }
        @Override public Inventory getInventory() { return inv; }
    }

    int count() {
        int n = 0;
        for (FaultlineKingdoms.Member m : pl.members.values()) if (!m.guest) n++;
        return n;
    }

    boolean ask(CommandSender s, int k, boolean confirmed) {
        String what = k == 0 ? "no faction" : pl.label(k);
        if (!(s instanceof Player p)) {
            if (!confirmed) return FaultlineKingdoms.msg(s, ChatColor.YELLOW + "This puts all " + count() + " players in " + ChatColor.stripColor(what)
                    + ". Run it again with \"confirm\" on the end to do it.");
            run(s, k);
            return true;
        }
        if (Edition.bedrock(p) && BedrockForms.ask(pl, p, "Set everyone's faction?",
                "Put all " + count() + " players in " + ChatColor.stripColor(what) + "? This can't be undone.", "Yes, do it", "Cancel",
                yes -> { if (yes) run(p, k); else p.sendMessage(ChatColor.GRAY + "Cancelled."); })) return true;
        Holder h = new Holder(k);
        Inventory inv = Bukkit.createInventory(h, 27, "Set everyone to " + ChatColor.stripColor(what) + "?");
        h.inv = inv;
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 27; i++) inv.setItem(i, filler);
        inv.setItem(11, item(Material.LIME_CONCRETE, ChatColor.GREEN + "" + ChatColor.BOLD + "CONFIRM",
                List.of(ChatColor.GRAY + "Puts all " + count() + " players in " + what + ChatColor.GRAY + ".", ChatColor.GRAY + "Special Guests stay as they are.", ChatColor.RED + "This can't be undone.")));
        inv.setItem(13, item(Material.PAPER, ChatColor.GOLD + "Everyone -> " + what, List.of(ChatColor.GRAY + "" + count() + " players known")));
        inv.setItem(15, item(Material.RED_CONCRETE, ChatColor.RED + "" + ChatColor.BOLD + "CANCEL", List.of(ChatColor.GRAY + "Change nothing.")));
        p.openInventory(inv);
        return true;
    }

    private static ItemStack item(Material m, String name, List<String> lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta im = it.getItemMeta();
        im.setDisplayName(name);
        im.setLore(lore);
        it.setItemMeta(im);
        return it;
    }

    void run(CommandSender s, int k) {
        List<UUID> ids = new ArrayList<>();
        for (var e : pl.members.entrySet()) if (!e.getValue().guest) ids.add(e.getKey());
        for (Player p : Bukkit.getOnlinePlayers()) if (!pl.members.containsKey(p.getUniqueId())) ids.add(p.getUniqueId());
        int changed = 0;
        for (UUID id : ids) {
            FaultlineKingdoms.Member m = pl.members.get(id);
            if (m == null || m.kingdom != k) changed++;
            pl.setKingdom(id, k, true, "set by staff");
        }
        pl.getLogger().info("[Factions] " + s.getName() + " set everyone (" + ids.size() + ") to " + pl.name(k));
        s.sendMessage(ChatColor.GREEN + "Done: " + ids.size() + " players are now in " + (k == 0 ? "no faction" : pl.label(k)) + ChatColor.GREEN + " (" + changed + " changed).");
    }

    @EventHandler public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Holder h)) return;
        e.setCancelled(true);
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        Player p = (Player) e.getWhoClicked();
        if (e.getRawSlot() == 11) {
            p.closeInventory();
            if (!p.hasPermission("kingdoms.admin")) { p.sendMessage(ChatColor.RED + "No permission."); return; }
            run(p, h.k);
        } else if (e.getRawSlot() == 15) { p.closeInventory(); p.sendMessage(ChatColor.GRAY + "Cancelled."); }
    }

    @EventHandler public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Holder) e.setCancelled(true);
    }
}
