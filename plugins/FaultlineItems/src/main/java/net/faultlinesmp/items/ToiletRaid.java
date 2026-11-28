package net.faultlinesmp.items;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * THE TOILET RAID IS GONE (2.0.0, the owner asked). What's left: the shared reward runner ({@link #rewards}, used by the
 * Queen Spider's nest and the Chrome Runner) and a cleanup: leftover toilets / Colossus entities are removed, a Golden
 * Plunger is taken from whoever has it (join, use), and blocks the Colossus broke (toilet_grief.yml) are put back once
 * where the spot is still air / liquid, then the file is deleted.
 */
final class ToiletRaid implements Listener {

    static final String PERM = "items.adminbosses";
    private static final Set<String> TAGS = Set.of("faultline_toilet", "faultline_toilet_part", "faultline_toilet_colossus", "faultline_toilet_sludge");

    private final FaultlineItems plugin;
    private final NamespacedKey plungerKey;

    ToiletRaid(FaultlineItems plugin) {
        this.plugin = plugin;
        plungerKey = new NamespacedKey(plugin, "golden_plunger");
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) sweep(e);
            healGrief();
        });
    }

    private static void sweep(Entity e) {
        for (String t : e.getScoreboardTags()) if (TAGS.contains(t) || t.startsWith("faultline_toilet_")) { e.remove(); return; }
    }

    @EventHandler
    public void onLoad(EntitiesLoadEvent e) { for (Entity x : e.getEntities()) sweep(x); }

    private boolean plunger(ItemStack it) {
        return it != null && it.hasItemMeta() && it.getPersistentDataContainer().has(plungerKey, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent e) {
        if (!plunger(e.getItem())) return;
        e.setCancelled(true);
        e.getItem().setAmount(0);
        e.getPlayer().sendMessage(ChatColor.GRAY + "The Toilet Raid was removed; the Golden Plunger is gone.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            for (ItemStack it : p.getInventory().getContents()) if (plunger(it)) it.setAmount(0);
        }, 20L);
    }

    /** Puts back what the Porcelain Colossus broke (only where nothing has been built since), then forgets it. */
    private void healGrief() {
        java.io.File f = new java.io.File(plugin.getDataFolder(), "toilet_grief.yml");
        if (!f.exists()) return;
        int n = 0;
        for (String line : SafeYaml.load(plugin, f).yaml.getStringList("blocks")) {
            try {
                String[] a = line.split(";", 5);
                World w = Bukkit.getWorld(a[0]);
                if (w == null) continue;
                BlockData bd = Bukkit.createBlockData(a[4]);
                Block b = w.getBlockAt(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3]));
                if (b.getType().isAir() || b.isLiquid()) { b.setBlockData(bd, false); n++; }
            } catch (RuntimeException ignored) { }
        }
        if (f.delete() || n > 0) plugin.getLogger().info("[ToiletRaid] removed; put back " + n + " blocks the Colossus broke");
    }

    static final String[] ENCHANTS = {"lifesteal", "venom", "thunderstrike", "executioner", "cleave", "bleed", "vitality", "arrowguard", "thornhide", "swiftstride", "featherstep", "veinminer"};

    /** Runs a reward list for a player: "item MATERIAL n" gives items; anything else is a console command ({player}, {enchant}). */
    static void rewards(FaultlineItems plugin, Player p, String path, List<String> defaults, Random random) {
        List<String> list = plugin.getConfig().isList(path) ? plugin.getConfig().getStringList(path) : defaults;
        for (String line : list) {
            try {
                String l = line.replace("{player}", p.getName()).replace("{enchant}", ENCHANTS[random.nextInt(ENCHANTS.length)]);
                if (l.startsWith("item ")) {
                    String[] a = l.split(" ");
                    Material m = Material.matchMaterial(a[1]);
                    if (m == null) continue;
                    int n = a.length > 2 ? Integer.parseInt(a[2]) : 1;
                    while (n > 0) {
                        int take = Math.min(n, m.getMaxStackSize());
                        for (ItemStack left : p.getInventory().addItem(new ItemStack(m, take)).values()) p.getWorld().dropItem(p.getLocation(), left);
                        n -= take;
                    }
                } else Bukkit.dispatchCommand(Bukkit.getConsoleSender(), l);
            } catch (RuntimeException ex) { plugin.getLogger().warning("[Rewards] " + line + ": " + ex.getMessage()); }
        }
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 1);
    }
}
