package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 2.0 FIX: recipes that take our own items (Diving Gear = Helmet + Flipper, the Abyssal Diving Gear, Dive Helmet
 * upgrades, combination charms, the Ankh, the Ancient Core...) use ExactChoice, and the Index's DupeGuard puts a serial
 * (`faultlineindex:uid`) on every one-of-a-kind valuable item, so a real piece never matched the recipe again. When the
 * grid matches none, but would match one of OUR recipes without those serials, the serials are taken off the grid items
 * (a tick later; DupeGuard gives them a new one when they're back in an inventory) and the real recipe shows up, so
 * the game crafts it normally (a result forced in here would give the ingredients back = a dupe).
 */
final class SerialCraft implements Listener {
    private final FaultlineItems plugin;
    private final NamespacedKey uid = new NamespacedKey("faultlineindex", "uid");

    SerialCraft(FaultlineItems plugin) { this.plugin = plugin; }

    private boolean serialed(ItemStack it) { return it != null && !it.getType().isAir() && it.getPersistentDataContainer().has(uid); }

    private ItemStack clean(ItemStack it) {
        ItemStack c = it.clone();
        ItemMeta m = c.getItemMeta();
        if (m == null) return c;
        m.getPersistentDataContainer().remove(uid);
        c.setItemMeta(m);
        return c;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPrepare(PrepareItemCraftEvent e) {
        if (e.getRecipe() != null) return;
        CraftingInventory inv = e.getInventory();
        if (inv.getType() != org.bukkit.event.inventory.InventoryType.WORKBENCH && inv.getType() != org.bukkit.event.inventory.InventoryType.CRAFTING) return;
        ItemStack[] grid = inv.getMatrix();
        boolean any = false;
        ItemStack[] cleaned = new ItemStack[grid.length];
        for (int i = 0; i < grid.length; i++) {
            if (serialed(grid[i])) { cleaned[i] = clean(grid[i]); any = true; }
            else cleaned[i] = grid[i] == null ? new ItemStack(org.bukkit.Material.AIR) : grid[i];
        }
        if (!any) return;
        HumanEntity who = e.getView().getPlayer();
        Recipe r;
        try { r = Bukkit.getCraftingRecipe(cleaned, who.getWorld()); } catch (RuntimeException ex) { return; }
        if (!(r instanceof Keyed k) || !k.getKey().getNamespace().startsWith("faultline")) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!(who.getOpenInventory().getTopInventory() instanceof CraftingInventory ci)) return;
            ItemStack[] now = ci.getMatrix();
            boolean changed = false;
            for (int i = 0; i < now.length; i++) if (serialed(now[i])) { now[i] = clean(now[i]); changed = true; }
            if (changed) ci.setMatrix(now); // the game re-checks the grid and finds the real recipe
        });
    }
}
