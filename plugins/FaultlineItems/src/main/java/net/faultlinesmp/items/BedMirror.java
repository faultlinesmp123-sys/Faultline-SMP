package net.faultlinesmp.items;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event.Result;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/**
 * THE MAGIC MIRROR (2.0, config `magic-mirror:`): a craftable mirror for everybody (GPG / PEP / GPG = glass, gold ingot,
 * eye of ender). Right-click = the usual 3 s channel, then back to YOUR BED. Only a bed in an Overworld (NORMAL) world
 * counts: no respawn anchors, no Nether, no End, no /spawnpoint spots, no Spawn Pads. It never breaks.
 * Its own PDC key `faultlineitems:bed_mirror`, so the Outlaw Mirror's sweep (key `magic_mirror`) never touches it.
 */
final class BedMirror implements Listener {

    private final FaultlineItems plugin;
    final NamespacedKey key, recipeKey;

    BedMirror(FaultlineItems plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "bed_mirror");
        this.recipeKey = new NamespacedKey(plugin, "bed_mirror");
    }

    boolean on() { return plugin.getConfig().getBoolean("magic-mirror.enabled", true); }

    ItemStack item() {
        ItemStack it = new ItemStack(Material.CLOCK);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "Magic Mirror");
        m.addEnchant(Enchantment.LURE, 1, true);
        m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        m.setItemModel(new NamespacedKey("faultline", "magic_mirror"));
        m.setLore(List.of(
                ChatColor.GRAY + "Right-click: gaze into it and",
                ChatColor.GRAY + "go back to your bed.",
                "",
                ChatColor.DARK_GRAY + "Only a bed in the Overworld.",
                ChatColor.DARK_GRAY + "Never the Nether. It never breaks."));
        it.setItemMeta(m);
        return it;
    }

    boolean is(ItemStack it) {
        return it != null && !it.getType().isAir() && it.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    void addRecipe() {
        plugin.getServer().removeRecipe(recipeKey);
        if (!on()) return;
        ShapedRecipe r = new ShapedRecipe(recipeKey, item());
        r.shape("GPG", "PEP", "GPG");
        r.setIngredient('G', Material.GLASS);
        r.setIngredient('P', Material.GOLD_INGOT);
        r.setIngredient('E', Material.ENDER_EYE);
        plugin.getServer().addRecipe(r);
    }

    /**
     * Where this mirror takes the player: their bed; in the DARK OCEAN with no bed, the world spawn (one of the three ways
     * up from the Depths; magic-mirror.dark-ocean-spawn). Null with the reason sent.
     */
    static Location destination(Player p, boolean tell) {
        if (inDeep(p) && org.bukkit.plugin.java.JavaPlugin.getPlugin(FaultlineItems.class).getConfig().getBoolean("magic-mirror.dark-ocean-spawn", true)) {
            Location b = bed(p, false);
            if (b != null) return b;
            for (World w : org.bukkit.Bukkit.getWorlds())
                if (w.getEnvironment() == World.Environment.NORMAL && !w.equals(p.getWorld()) && !w.getName().equalsIgnoreCase("Faultline_flat"))
                    return w.getSpawnLocation().add(0.5, 0, 0.5);
        }
        return bed(p, tell);
    }

    static boolean inDeep(Player p) { return p.getWorld().getName().equalsIgnoreCase("faultline_deep"); }

    /** The player's bed spot, or null with the reason sent. Only a real bed in a NORMAL world. */
    static Location bed(Player p, boolean tell) {
        Location l = p.getRespawnLocation();
        if (l == null || l.getWorld() == null) {
            if (tell) p.sendMessage(ChatColor.RED + "You don't have a bed. Sleep in one in the Overworld first.");
            return null;
        }
        if (l.getWorld().getEnvironment() != World.Environment.NORMAL) {
            if (tell) p.sendMessage(ChatColor.RED + "The mirror only takes you to a bed in the Overworld, never the Nether.");
            return null;
        }
        World w = l.getWorld();
        int bx = l.getBlockX(), by = l.getBlockY(), bz = l.getBlockZ();
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -2; z <= 2; z++) {
            if (Tag.BEDS.isTagged(w.getBlockAt(bx + x, by + y, bz + z).getType())) return l;
        }
        if (tell) p.sendMessage(ChatColor.RED + "Your bed is gone. Sleep in a bed in the Overworld first.");
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (!is(e.getItem())) return;
        e.setUseInteractedBlock(Result.DENY);
        e.setUseItemInHand(Result.DENY);
        Player p = e.getPlayer();
        if (!on()) { p.sendMessage(ChatColor.RED + "The Magic Mirror is switched off right now."); return; }
        var tm = plugin.getTeleportManager();
        if (tm.isChanneling(p.getUniqueId())) { p.sendMessage(ChatColor.RED + "You're already teleporting!"); return; }
        long left = tm.getRemainingCooldownSeconds(p.getUniqueId());
        if (left > 0) { p.sendMessage(ChatColor.RED + "Your mirror is cooling down: " + left + "s left."); return; }
        if (plugin.getCombatTracker().isInCombat(p.getUniqueId())
                || (plugin.riptideLock != null && plugin.riptideLock.inCombat(p))) {
            p.sendMessage(ChatColor.RED + "You can't use the Magic Mirror in combat!");
            return;
        }
        if (destination(p, true) == null) return;
        tm.startBedTeleport(p, p.getInventory().getHeldItemSlot());
    }
}
