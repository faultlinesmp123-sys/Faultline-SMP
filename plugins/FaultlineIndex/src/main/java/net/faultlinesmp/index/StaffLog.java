package net.faultlinesmp.index;

import io.papermc.paper.event.player.PlayerTradeEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MORE STAFF LOGS (2.0, config discord.logs.extra.<key>, each default true), all into the Discord staff logs channel:
 * failed logins (bans / whitelist / full), kicks, first joins, game mode changes, totem pops (and who caused them),
 * what valuable gear a player lost when they died, valuables dropped / picked up from someone else, signs written, books
 * signed, anvil renames, spawners / beacons / dragon eggs broken, world changes (Nether, End, Dark Ocean...), Nether
 * portals lit, villager trades for valuables. Lines of one kind from one player are throttled (`extra.throttle-seconds` 3).
 */
final class StaffLog implements Listener {

    private final FaultlineIndex index;
    private final Map<String, Long> last = new ConcurrentHashMap<>();

    static final Set<Material> VALUABLE = Set.of(Material.ELYTRA, Material.TOTEM_OF_UNDYING, Material.MACE, Material.TRIDENT,
            Material.NETHER_STAR, Material.BEACON, Material.DRAGON_EGG, Material.HEAVY_CORE, Material.ENCHANTED_GOLDEN_APPLE,
            Material.NETHERITE_BLOCK, Material.DIAMOND_BLOCK, Material.ANCIENT_DEBRIS, Material.NETHERITE_SCRAP,
            Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, Material.END_CRYSTAL, Material.SPAWNER);

    StaffLog(FaultlineIndex index) { this.index = index; }

    private Discord d() { Discord d = index.discord; return d != null && d.logs.on() ? d : null; }

    private boolean on(String key) { return index.getConfig().getBoolean("discord.logs.extra." + key, true); }

    /** False when this player logged this kind within the throttle window. */
    private boolean free(UUID who, String kind) {
        long now = System.currentTimeMillis(), win = (long) (index.getConfig().getDouble("discord.logs.extra.throttle-seconds", 3) * 1000);
        String k = who + "|" + kind;
        Long t = last.get(k);
        if (t != null && now - t < win) return false;
        last.put(k, now);
        if (last.size() > 5000) last.entrySet().removeIf(e -> now - e.getValue() > 60000);
        return true;
    }

    static String b(String name) { return "**" + Discord.esc(name) + "**"; }

    static boolean valuable(ItemStack it) {
        if (it == null || it.getType().isAir()) return false;
        Material m = it.getType();
        String n = m.name();
        if (VALUABLE.contains(m) || n.startsWith("NETHERITE_") || n.endsWith("SHULKER_BOX")) return true;
        if ((n.startsWith("DIAMOND_") && (n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_PICKAXE") || n.endsWith("_HELMET")
                || n.endsWith("_CHESTPLATE") || n.endsWith("_LEGGINGS") || n.endsWith("_BOOTS"))) || m == Material.DIAMOND && it.getAmount() >= 16) return true;
        if (!it.getEnchantments().isEmpty() && it.getEnchantments().values().stream().anyMatch(l -> l >= 4)) return true;
        for (var k : it.getPersistentDataContainer().getKeys()) if (k.getNamespace().startsWith("faultline")) return true; // our custom items
        return false;
    }

    static String nameOf(ItemStack it) {
        String base = Discord.pretty(it.getType());
        ItemMeta m = it.hasItemMeta() ? it.getItemMeta() : null;
        if (m != null && m.hasDisplayName()) {
            String dn = org.bukkit.ChatColor.stripColor(Discord.plain(m.displayName()));
            if (!dn.isBlank() && !dn.equalsIgnoreCase(base)) base = dn + " (" + base + ")";
        }
        return (it.getAmount() > 1 ? it.getAmount() + "x " : "") + Discord.esc(base);
    }

    // ---------------------------------------------------------------- moderation

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLogin(AsyncPlayerPreLoginEvent e) {
        if (e.getLoginResult() == AsyncPlayerPreLoginEvent.Result.ALLOWED || !on("failed-logins")) return;
        Discord d = d(); if (d == null) return;
        String why = e.kickMessage() == null ? "" : Discord.plain(e.kickMessage());
        d.log(Discord.Cat.MODERATION, "⛔ " + b(e.getName()) + " couldn't join (" + e.getLoginResult().name().toLowerCase(Locale.ROOT).replace('_', ' ')
                + ")" + (why.isEmpty() ? "" : ": " + Discord.esc(why.length() > 200 ? why.substring(0, 200) : why)));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKick(PlayerKickEvent e) {
        if (!on("kicks")) return;
        Discord d = d(); if (d == null) return;
        String why = Discord.plain(e.reason());
        d.log(Discord.Cat.MODERATION, "👢 " + b(e.getPlayer().getName()) + " was kicked" + (why.isEmpty() ? "" : ": " + Discord.esc(why.length() > 200 ? why.substring(0, 200) : why))
                + " at " + Discord.where(e.getPlayer().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFirstJoin(PlayerJoinEvent e) {
        if (e.getPlayer().hasPlayedBefore() || !on("first-joins")) return;
        Discord d = d(); if (d == null) return;
        d.log(Discord.Cat.JOIN, "🆕 " + b(e.getPlayer().getName()) + " joined for the FIRST time" + (Discord.vanished(e.getPlayer()) ? " (vanished)" : ""));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent e) {
        if (!on("gamemodes")) return;
        if (e.getNewGameMode() == GameMode.CREATIVE || e.getNewGameMode() == GameMode.SPECTATOR) return; // the Watch logs those, with who did it
        Discord d = d(); if (d == null) return;
        Player p = e.getPlayer();
        d.log(Discord.Cat.CREATIVE, "🎮 " + b(p.getName()) + ": " + p.getGameMode().name().toLowerCase(Locale.ROOT) + " → **"
                + e.getNewGameMode().name().toLowerCase(Locale.ROOT) + "**" + (p.isOp() ? " (op)" : " (**not an op**)") + " at " + Discord.where(p.getLocation()));
    }

    // ---------------------------------------------------------------- PvP / deaths

    /** The player behind the last hit on p (melee, arrows, pets, TNT), or null. */
    static Player lastAttacker(Player p) {
        EntityDamageEvent ev = p.getLastDamageCause();
        if (!(ev instanceof EntityDamageByEntityEvent be)) return null;
        Entity d = be.getDamager();
        if (d instanceof Player x) return x;
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player x) return x;
        if (d instanceof Tameable t && t.getOwner() instanceof Player x) return x;
        if (d instanceof org.bukkit.entity.TNTPrimed t && t.getSource() instanceof Player x) return x;
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTotem(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p) || !on("totems")) return;
        Discord d = d(); if (d == null) return;
        Player by = lastAttacker(p);
        d.log(Discord.Cat.PVP, "🗿 " + b(p.getName()) + " popped a totem" + (by != null && !by.equals(p) ? " fighting " + b(by.getName()) : "")
                + " at " + Discord.where(p.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        if (!on("death-loot") || e.getKeepInventory()) return;
        Discord d = d(); if (d == null) return;
        Map<String, Integer> lost = new LinkedHashMap<>();
        for (ItemStack it : e.getDrops()) if (valuable(it)) {
            ItemStack one = it.clone(); one.setAmount(1);
            lost.merge(nameOf(one), it.getAmount(), Integer::sum);
        }
        if (lost.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        int n = 0;
        for (var x : lost.entrySet()) {
            if (n++ >= 12) { sb.append(", +").append(lost.size() - 12).append(" more"); break; }
            if (sb.length() > 0) sb.append(", ");
            sb.append(x.getValue() > 1 ? x.getValue() + "x " : "").append(x.getKey());
        }
        Player k = e.getEntity().getKiller();
        d.log(Discord.Cat.DEATH, "🎒 " + b(e.getEntity().getName()) + " dropped " + sb + (k != null && !k.equals(e.getEntity()) ? " (killed by " + b(k.getName()) + ")" : "")
                + " at " + Discord.where(e.getEntity().getLocation()));
    }

    // ---------------------------------------------------------------- valuables

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        ItemStack it = e.getItemDrop().getItemStack();
        if (!on("drops") || e.getPlayer().getGameMode() == GameMode.CREATIVE || !valuable(it)) return;
        Discord d = d(); if (d == null || !free(e.getPlayer().getUniqueId(), "drop" + it.getType())) return;
        d.log(Discord.Cat.ITEMS, "📤 " + b(e.getPlayer().getName()) + " dropped " + nameOf(it) + " at " + Discord.where(e.getPlayer().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !on("pickups")) return;
        Item item = e.getItem();
        UUID thrower = item.getThrower();
        if (thrower == null || thrower.equals(p.getUniqueId()) || !valuable(item.getItemStack())) return;
        Discord d = d(); if (d == null || !free(p.getUniqueId(), "pick" + thrower)) return;
        org.bukkit.OfflinePlayer t = org.bukkit.Bukkit.getOfflinePlayer(thrower);
        d.log(Discord.Cat.ITEMS, "📥 " + b(p.getName()) + " picked up " + nameOf(item.getItemStack()) + " dropped by " + b(t.getName() == null ? "someone" : t.getName())
                + " at " + Discord.where(p.getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrade(PlayerTradeEvent e) {
        if (!on("trades")) return;
        ItemStack out = e.getTrade().getResult();
        if (!valuable(out)) return;
        Discord d = d(); if (d == null || !free(e.getPlayer().getUniqueId(), "trade")) return;
        d.log(Discord.Cat.ITEMS, "🤝 " + b(e.getPlayer().getName()) + " traded a " + e.getVillager().getType().name().toLowerCase(Locale.ROOT).replace('_', ' ')
                + " for " + nameOf(out) + " at " + Discord.where(e.getPlayer().getLocation()));
    }

    // ---------------------------------------------------------------- signs, books, names

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSign(SignChangeEvent e) {
        if (!on("signs")) return;
        StringBuilder sb = new StringBuilder();
        for (Component c : e.lines()) {
            String t = c == null ? "" : Discord.plain(c);
            if (t.isBlank()) continue;
            if (sb.length() > 0) sb.append(" | ");
            sb.append(t);
        }
        if (sb.length() == 0) return;
        Discord d = d(); if (d == null) return;
        d.log(Discord.Cat.SIGN, "🪧 " + b(e.getPlayer().getName()) + " wrote a sign: `" + Discord.code(sb.toString()) + "` at " + Discord.where(e.getBlock().getLocation()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBook(PlayerEditBookEvent e) {
        if (!e.isSigning() || !on("books")) return;
        Discord d = d(); if (d == null) return;
        var m = e.getNewBookMeta();
        String first = m.getPageCount() > 0 ? Discord.plain(m.page(1)) : "";
        d.log(Discord.Cat.SIGN, "📖 " + b(e.getPlayer().getName()) + " signed a book \"" + Discord.esc(m.getTitle() == null ? "?" : m.getTitle()) + "\" ("
                + m.getPageCount() + " page" + (m.getPageCount() == 1 ? "" : "s") + ")" + (first.isBlank() ? "" : ": `" + Discord.code(first.length() > 120 ? first.substring(0, 120) + "…" : first) + "`"));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRename(InventoryClickEvent e) {
        if (e.getInventory().getType() != InventoryType.ANVIL || e.getRawSlot() != 2 || !(e.getWhoClicked() instanceof Player p) || !on("renames")) return;
        ItemStack out = e.getCurrentItem();
        if (out == null || out.getType().isAir() || !out.hasItemMeta() || !out.getItemMeta().hasDisplayName()) return;
        ItemStack in = e.getInventory().getItem(0);
        String now = Discord.plain(out.getItemMeta().displayName());
        String before = in != null && in.hasItemMeta() && in.getItemMeta().hasDisplayName() ? Discord.plain(in.getItemMeta().displayName()) : "";
        if (now.equals(before)) return;
        Discord d = d(); if (d == null || !free(p.getUniqueId(), "rename")) return;
        d.log(Discord.Cat.SIGN, "🏷️ " + b(p.getName()) + " renamed " + Discord.esc(Discord.pretty(out.getType())) + " to `" + Discord.code(now) + "`");
    }

    // ---------------------------------------------------------------- blocks / travel

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Material m = e.getBlock().getType();
        if (m != Material.SPAWNER && m != Material.TRIAL_SPAWNER && m != Material.BEACON && m != Material.DRAGON_EGG
                && m != Material.END_PORTAL_FRAME && m != Material.BUDDING_AMETHYST && m != Material.CONDUIT) return;
        if (!on("rare-blocks")) return;
        Discord d = d(); if (d == null) return;
        String what = Discord.pretty(m);
        if (e.getBlock().getState(false) instanceof CreatureSpawner cs && cs.getSpawnedType() != null)
            what += " (" + cs.getSpawnedType().name().toLowerCase(Locale.ROOT).replace('_', ' ') + ")";
        d.log(Discord.Cat.GRIEF, "⛏️ " + b(e.getPlayer().getName()) + " broke a **" + Discord.esc(what) + "**" + (e.getPlayer().getGameMode() == GameMode.CREATIVE ? " (creative)" : "")
                + " at " + Discord.where(e.getBlock().getLocation()));
    }

    static String worldName(World w) {
        if (w == null) return "?";
        String n = w.getName().toLowerCase(Locale.ROOT);
        if (n.contains("deep")) return "the Dark Ocean";
        if (n.contains("flat")) return "the flat world";
        return switch (w.getEnvironment()) {
            case NETHER -> "the Nether";
            case THE_END -> "the End";
            default -> "the Overworld";
        };
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent e) {
        if (!on("worlds")) return;
        Discord d = d(); if (d == null || Discord.vanished(e.getPlayer()) || !free(e.getPlayer().getUniqueId(), "world")) return;
        d.log(Discord.Cat.TRAVEL, "🌍 " + b(e.getPlayer().getName()) + " went from " + worldName(e.getFrom()) + " to **" + worldName(e.getPlayer().getWorld())
                + "** (" + Discord.where(e.getPlayer().getLocation()) + ")");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPortal(PortalCreateEvent e) {
        if (e.getReason() != PortalCreateEvent.CreateReason.FIRE || !(e.getEntity() instanceof Player p) || !on("portals")) return;
        Discord d = d(); if (d == null || e.getBlocks().isEmpty()) return;
        Location l = e.getBlocks().get(0).getLocation();
        d.log(Discord.Cat.TRAVEL, "🌀 " + b(p.getName()) + " lit a Nether portal at " + Discord.where(l));
    }

}
