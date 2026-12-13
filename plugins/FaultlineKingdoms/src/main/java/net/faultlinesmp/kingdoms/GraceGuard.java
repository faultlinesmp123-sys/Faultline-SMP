package net.faultlinesmp.kingdoms;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * THE PVP SHIELD'S GUARD (config newbie-grace.guard.*, newbie-grace.highlight.*).
 * A player on new-player grace who tries to do something hostile is stopped and asked, in a menu (Java: a chest menu,
 * Bedrock: a form), "Are you sure you want to <attack X / steal from X's chest / break X's chest / pour lava near X /
 * hurt X's pet>? You'll lose your PvP Shield." YES = the shield ends (they can then do it); NO = nothing happens, and
 * the next try asks again. Hostile = hitting / shooting a player, opening or breaking a container someone else placed
 * (the Index's block mark faultlineindex:placer), lava / fire / TNT / end crystals within `grief-radius` 10 of another
 * player, hurting someone else's tamed pet.
 * HIGHLIGHT: everyone on grace glows GREEN (a main-scoreboard team fl_grace in green + the glowing flag) and gets a green
 * shield after their head tag and tab name, so it's easy to see who can't be hurt.
 */
final class GraceGuard implements Listener {

    static final String TEAM = "fl_grace";
    private final FaultlineKingdoms plugin;
    private final NewbieGrace grace;
    private final NamespacedKey placer;
    private final Map<UUID, Long> asked = new HashMap<>();
    private final Set<UUID> glowing = new HashSet<>();

    /** The open confirm menu. */
    static final class Menu implements InventoryHolder {
        final String action; Inventory inv;
        Menu(String action) { this.action = action; }
        @Override public Inventory getInventory() { return inv; }
    }

    GraceGuard(FaultlineKingdoms plugin, NewbieGrace grace) {
        this.plugin = plugin;
        this.grace = grace;
        this.placer = new NamespacedKey("faultlineindex", "placer");
        Bukkit.getScheduler().runTaskTimer(plugin, this::highlight, 40L, 40L);
    }

    private boolean graced(Player p) { return grace.on() && grace.protectedNow(p.getUniqueId()); }

    private boolean guardOn(String what) {
        return plugin.getConfig().getBoolean("newbie-grace.guard.enabled", true)
                && plugin.getConfig().getBoolean("newbie-grace.guard." + what, true);
    }

    // ================================================================= asking

    /** Stops the action and asks (at most once a second, never while the menu is already open). */
    void ask(Player p, String action) {
        long now = System.currentTimeMillis();
        Long last = asked.get(p.getUniqueId());
        if (last != null && now - last < 1500) return;
        Inventory openTop = p.getOpenInventory().getTopInventory();
        if (openTop != null && openTop.getHolder(false) instanceof Menu) return;
        asked.put(p.getUniqueId(), now);
        Bukkit.getScheduler().runTask(plugin, () -> open(p, action)); // not inside the event that's being cancelled
    }

    private void open(Player p, String action) {
        if (!p.isOnline() || !graced(p)) return;
        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f);
        String text = "You're on your PvP Shield. Are you sure you want to " + action + "?\n\n"
                + "If you do, your shield ends for good and other players can hurt you.";
        if (Edition.bedrock(p)) {
            boolean sent = BedrockForms.menu(plugin, p, "Lose your PvP Shield?", text,
                    List.of("Yes, " + action, "No, keep my shield"), i -> { if (i == 0) yes(p, action); else no(p); }, () -> no(p));
            if (sent) return;
        }
        Menu m = new Menu(action);
        Inventory inv = Bukkit.createInventory(m, 27, ChatColor.DARK_GREEN + "Lose your PvP Shield?");
        m.inv = inv;
        ItemStack filler = item(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) inv.setItem(i, filler);
        inv.setItem(11, item(Material.LIME_CONCRETE, ChatColor.GREEN + "" + ChatColor.BOLD + "YES",
                ChatColor.WHITE + "Yes, " + action + ".", ChatColor.RED + "Your PvP Shield ends for good."));
        inv.setItem(13, item(Material.SHIELD, ChatColor.GREEN + "Your PvP Shield",
                ChatColor.GRAY + "Nobody can hurt you while it's on,", ChatColor.GRAY + "and you can't attack, steal or grief.",
                ChatColor.GRAY + "Time left: " + ChatColor.WHITE + FaultlineKingdoms.duration(grace.left(p.getUniqueId())),
                "", ChatColor.YELLOW + "You tried to: " + ChatColor.WHITE + action));
        inv.setItem(15, item(Material.RED_CONCRETE, ChatColor.RED + "" + ChatColor.BOLD + "NO",
                ChatColor.WHITE + "Keep my shield.", ChatColor.GRAY + "You'll be asked again next time."));
        p.openInventory(inv);
    }

    private static ItemStack item(Material m, String name, String... lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(name);
        if (lore.length > 0) meta.setLore(List.of(lore));
        it.setItemMeta(meta);
        return it;
    }

    private void yes(Player p, String action) {
        if (!graced(p)) return;
        grace.endNow(p.getUniqueId(), "you chose to " + action + ".");
        p.sendMessage(ChatColor.YELLOW + "Your shield is down. Go ahead: you can " + action + " now.");
        plugin.getLogger().info("[Grace] " + p.getName() + " dropped their shield to " + action);
    }

    private void no(Player p) {
        if (!p.isOnline()) return;
        p.sendActionBar(ChatColor.GREEN + "🛡 You kept your PvP Shield.");
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getInventory()) return;
        if (e.getRawSlot() == 11) { yes(p, m.action); p.closeInventory(); } // shield ends first, so closing doesn't say "kept"
        else if (e.getRawSlot() == 15) { p.closeInventory(); }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder(false) instanceof Menu && e.getPlayer() instanceof Player p && graced(p)) no(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { asked.remove(e.getPlayer().getUniqueId()); }

    // ================================================================= what counts as hostile

    /** Called from FaultlineKingdoms.blocked when a graced attacker tries to hurt a player (the hit is still stopped). */
    void attacked(Player attacker, Player victim) {
        if (!guardOn("pvp") || !graced(attacker)) return;
        if (grace.protectedNow(victim.getUniqueId())) return; // they're shielded too: nothing to confirm
        ask(attacker, "attack " + victim.getName());
    }

    /** Someone else's placed container: "uuid;name" in the Index's block mark, or null. */
    private String owner(Block b, Player p) {
        if (!(b.getState(false) instanceof Container c)) return null;
        String v = c.getPersistentDataContainer().get(placer, PersistentDataType.STRING);
        if (v == null || v.startsWith(p.getUniqueId().toString())) return null;
        int i = v.indexOf(';');
        return i < 0 ? "someone" : v.substring(i + 1);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOpen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || e.getPlayer().isSneaking() && e.getItem() != null) return;
        Player p = e.getPlayer();
        if (!graced(p) || !guardOn("steal")) return;
        String who = owner(e.getClickedBlock(), p);
        if (who == null || shieldedOwner(e.getClickedBlock()) != null) return; // a shielded player's chest: look only, nothing to ask
        e.setCancelled(true);
        ask(p, "steal from " + who + "'s " + nice(e.getClickedBlock().getType()));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!graced(p) || !guardOn("steal")) return;
        String who = owner(e.getBlock(), p);
        if (who == null || shieldedOwner(e.getBlock()) != null) return;
        e.setCancelled(true);
        ask(p, "break " + who + "'s " + nice(e.getBlock().getType()));
    }

    /** Another player (not on grace, not themselves) within grief-radius of l. */
    private Player near(Player p, Location l) {
        double r = plugin.getConfig().getDouble("newbie-grace.guard.grief-radius", 10);
        for (Player o : l.getWorld().getPlayers()) {
            if (o.equals(p) || o.getGameMode() == org.bukkit.GameMode.SPECTATOR || o.getGameMode() == org.bukkit.GameMode.CREATIVE) continue;
            if (o.getLocation().distanceSquared(l) <= r * r) return o;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        if (e.getBucket() != Material.LAVA_BUCKET || !graced(e.getPlayer()) || !guardOn("grief")) return;
        Player o = near(e.getPlayer(), e.getBlock().getLocation());
        if (o == null) return;
        e.setCancelled(true);
        ask(e.getPlayer(), "pour lava near " + o.getName());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !graced(p) || !guardOn("grief")) return;
        Player o = near(p, e.getBlock().getLocation());
        if (o == null) return;
        e.setCancelled(true);
        ask(p, "set fire near " + o.getName());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Material m = e.getBlockPlaced().getType();
        if (m != Material.TNT && m != Material.RESPAWN_ANCHOR && !m.name().endsWith("_BED")) return;
        Player p = e.getPlayer();
        if (!graced(p) || !guardOn("grief")) return;
        if (m != Material.TNT && p.getWorld().getEnvironment() == org.bukkit.World.Environment.NORMAL && m != Material.RESPAWN_ANCHOR) return; // beds only explode outside the Overworld
        Player o = near(p, e.getBlockPlaced().getLocation());
        if (o == null) return;
        e.setCancelled(true);
        ask(p, "place " + nice(m) + " near " + o.getName());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onCrystal(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getItem() == null || e.getItem().getType() != Material.END_CRYSTAL || e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        if (!graced(p) || !guardOn("grief")) return;
        Player o = near(p, e.getClickedBlock().getLocation());
        if (o == null) return;
        e.setCancelled(true);
        ask(p, "place an end crystal near " + o.getName());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPet(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Tameable pet) || !pet.isTamed() || pet.getOwnerUniqueId() == null) return;
        Player p = FaultlineKingdoms.playerBehind(e.getDamager());
        if (p == null || pet.getOwnerUniqueId().equals(p.getUniqueId()) || !graced(p) || !guardOn("pets")) return;
        e.setCancelled(true);
        String owner = pet.getOwner() != null && pet.getOwner().getName() != null ? pet.getOwner().getName() : "someone";
        ask(p, "hurt " + owner + "'s " + nice(((Entity) pet).getType().name()));
    }

    private static String nice(Material m) { return nice(m.name()); }
    private static String nice(String s) { return s.toLowerCase(java.util.Locale.ROOT).replace('_', ' '); }

    // ================================================================= shielded players' chests (everyone)
    /*
     * A container placed by a player who is on their PvP Shield can be OPENED by anyone but nobody else can take
     * anything out of it or put anything in (no stealing; and nobody stashes loot in a shielded player's chest to keep it
     * safe). It can't be broken by anyone else, blown up, or drained / filled by a hopper someone else placed.
     * The owner uses it normally. When their shield ends, it's an ordinary chest again. (newbie-grace.protect-chests)
     */

    /** The placer's UUID from the Index's mark ("uuid;name"), or null. */
    UUID placerOf(Block b) {
        if (!(b.getState(false) instanceof Container c)) return null;
        String v = c.getPersistentDataContainer().get(placer, PersistentDataType.STRING);
        if (v == null) return null;
        int i = v.indexOf(';');
        try { return UUID.fromString(i < 0 ? v : v.substring(0, i)); } catch (IllegalArgumentException ex) { return null; }
    }

    private boolean chestsOn() { return grace.on() && anyShielded() && plugin.getConfig().getBoolean("newbie-grace.protect-chests", true); }

    private long anyAt; private boolean any;
    /** Is anyone on a shield at all (cached a second): every container click, hopper move and explosion asks first. */
    private boolean anyShielded() {
        long now = System.currentTimeMillis();
        if (now - anyAt > 1000) { anyAt = now; any = grace.anyActive(); }
        return any;
    }

    /** The shielded owner of this inventory's container (either half of a double chest), or null. */
    UUID shieldedOwner(Inventory inv) {
        if (inv == null || !chestsOn()) return null;
        InventoryHolder h = inv.getHolder(false);
        List<Block> blocks = new java.util.ArrayList<>();
        if (h instanceof org.bukkit.block.DoubleChest dc) {
            if (dc.getLeftSide(false) instanceof org.bukkit.block.BlockState l) blocks.add(l.getBlock());
            if (dc.getRightSide(false) instanceof org.bukkit.block.BlockState r) blocks.add(r.getBlock());
        } else if (h instanceof org.bukkit.block.BlockState bs) blocks.add(bs.getBlock());
        for (Block b : blocks) {
            UUID o = placerOf(b);
            if (o != null && grace.protectedNow(o)) return o;
        }
        return null;
    }

    UUID shieldedOwner(Block b) {
        if (!chestsOn() || !(b.getState(false) instanceof Container c)) return null;
        return shieldedOwner(c.getInventory());
    }

    private String nameOf(UUID id) {
        org.bukkit.OfflinePlayer o = Bukkit.getOfflinePlayer(id);
        return o.getName() == null ? "Its owner" : o.getName();
    }

    private void lookOnly(Player p, UUID owner) {
        Long last = warnedChest.put(p.getUniqueId(), System.currentTimeMillis());
        if (last == null || System.currentTimeMillis() - last > 1500)
            p.sendActionBar(ChatColor.GREEN + "🛡 " + nameOf(owner) + " is on their PvP Shield: you can look, not take or add.");
    }

    private final Map<UUID, Long> warnedChest = new HashMap<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChestClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory top = e.getView().getTopInventory();
        UUID owner = shieldedOwner(top);
        if (owner == null || owner.equals(p.getUniqueId())) return;
        boolean inTop = e.getClickedInventory() == top;
        if (e.getAction() == org.bukkit.event.inventory.InventoryAction.NOTHING) return;
        // anything in the chest, shift-clicks and number keys from below, double-click collecting, moving to it
        if (inTop || e.isShiftClick() || e.getAction() == org.bukkit.event.inventory.InventoryAction.COLLECT_TO_CURSOR
                || e.getAction() == org.bukkit.event.inventory.InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            e.setCancelled(true);
            lookOnly(p, owner);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChestDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory top = e.getView().getTopInventory();
        UUID owner = shieldedOwner(top);
        if (owner == null || owner.equals(p.getUniqueId())) return;
        for (int raw : e.getRawSlots()) if (raw < top.getSize()) { e.setCancelled(true); lookOnly(p, owner); return; }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChestBreak(BlockBreakEvent e) {
        UUID owner = shieldedOwner(e.getBlock());
        if (owner == null || owner.equals(e.getPlayer().getUniqueId())) return;
        if (e.getPlayer().getGameMode() == org.bukkit.GameMode.CREATIVE && e.getPlayer().hasPermission("kingdoms.admin")) return;
        e.setCancelled(true);
        lookOnly(e.getPlayer(), owner);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(org.bukkit.event.entity.EntityExplodeEvent e) { e.blockList().removeIf(b -> shieldedOwner(b) != null); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(org.bukkit.event.block.BlockExplodeEvent e) { e.blockList().removeIf(b -> shieldedOwner(b) != null); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(org.bukkit.event.block.BlockBurnEvent e) { if (shieldedOwner(e.getBlock()) != null) e.setCancelled(true); }

    /** Hoppers / hopper minecarts: only the owner's own hoppers may pull from or push into a shielded chest. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopper(org.bukkit.event.inventory.InventoryMoveItemEvent e) {
        if (!chestsOn()) return;
        UUID from = shieldedOwner(e.getSource()), to = shieldedOwner(e.getDestination());
        if (from == null && to == null) return;
        UUID other = placerOfHolder(from != null ? e.getDestination() : e.getSource());
        UUID owner = from != null ? from : to;
        if (!owner.equals(other)) e.setCancelled(true);
    }

    private UUID placerOfHolder(Inventory inv) {
        InventoryHolder h = inv == null ? null : inv.getHolder(false);
        if (h instanceof org.bukkit.block.BlockState bs) return placerOf(bs.getBlock());
        return null; // a hopper minecart, a player... never the owner's own
    }

    // ================================================================= abuse

    /**
     * No vulturing: while shielded you can't pick up what a player dropped when another player killed them
     * (newbie-grace.anti-abuse.no-pvp-loot), nor items another player threw to you (anti-abuse.no-handoffs: a shielded
     * player can't be a pack mule for someone in a fight). Your own drops are always fine.
     */
    private final NamespacedKey pvpDrop = new NamespacedKey("faultlinekingdoms", "pvp_drop");

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(org.bukkit.event.entity.PlayerDeathEvent e) {
        if (e.getEntity().getKiller() == null || e.getEntity().getKiller().equals(e.getEntity())) return;
        String id = e.getEntity().getUniqueId().toString();
        Location at = e.getEntity().getLocation();
        // the drops become item entities a moment later: mark everything that lies there next tick
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Entity en : at.getWorld().getNearbyEntities(at, 6, 6, 6))
                if (en instanceof org.bukkit.entity.Item it && it.getTicksLived() < 5 && it.getThrower() == null)
                    it.getPersistentDataContainer().set(pvpDrop, PersistentDataType.STRING, id);
        });
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player p) || !graced(p)) return;
        org.bukkit.entity.Item it = e.getItem();
        String dead = it.getPersistentDataContainer().get(pvpDrop, PersistentDataType.STRING);
        if (dead != null && !dead.equals(p.getUniqueId().toString()) && plugin.getConfig().getBoolean("newbie-grace.anti-abuse.no-pvp-loot", true)) {
            e.setCancelled(true);
            warnPick(p, "You can't loot PvP kills while on your PvP Shield.");
            return;
        }
        UUID thrower = it.getThrower();
        if (thrower != null && !thrower.equals(p.getUniqueId()) && plugin.getConfig().getBoolean("newbie-grace.anti-abuse.no-handoffs", true)) {
            Player t = Bukkit.getPlayer(thrower);
            if (t != null && !graced(t) && t.getGameMode() != org.bukkit.GameMode.CREATIVE) {
                e.setCancelled(true);
                warnPick(p, "You can't take items from other players while on your PvP Shield.");
            }
        }
    }

    private final Map<UUID, Long> warnedPick = new HashMap<>();
    private void warnPick(Player p, String why) {
        Long last = warnedPick.put(p.getUniqueId(), System.currentTimeMillis());
        if (last == null || System.currentTimeMillis() - last > 3000) p.sendActionBar(ChatColor.GREEN + "🛡 " + ChatColor.YELLOW + why);
    }

    // ================================================================= the green highlight

    boolean highlightOn() { return grace.on() && plugin.getConfig().getBoolean("newbie-grace.highlight.enabled", true); }

    /** Every 2 s: everyone on grace glows green; anyone who isn't any more stops. */
    void highlight() {
        Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
        Team t = null;
        if (highlightOn()) {
            t = sb.getTeam(TEAM);
            if (t == null) try { t = sb.registerNewTeam(TEAM); } catch (IllegalArgumentException ex) { t = sb.getTeam(TEAM); }
            if (t != null) { t.setColor(ChatColor.GREEN); t.setCanSeeFriendlyInvisibles(false); }
        }
        boolean glow = plugin.getConfig().getBoolean("newbie-grace.highlight.glow", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            boolean want = t != null && graced(p) && !p.isInvisible() && !p.hasPotionEffect(PotionEffectType.INVISIBILITY);
            if (want) {
                Team cur = sb.getEntryTeam(p.getName());
                if (cur == null) t.addEntry(p.getName());              // never pulls them out of another plugin's team
                if (glow && !p.isGlowing()) p.setGlowing(true);
                if (glowing.add(id)) plugin.refreshName(p);
            } else {
                Team old = sb.getTeam(TEAM);
                boolean inTeam = old != null && old.hasEntry(p.getName()); // (also: a grace that ran out while they were offline)
                if (glowing.remove(id) || inTeam) {
                    if (inTeam) old.removeEntry(p.getName());
                    p.setGlowing(false);
                    plugin.refreshName(p);
                }
            }
        }
    }

    /** On shutdown: nobody keeps the glow. */
    void clear() {
        for (UUID id : glowing) { Player p = Bukkit.getPlayer(id); if (p != null) p.setGlowing(false); }
        glowing.clear();
        Team t = Bukkit.getScoreboardManager().getMainScoreboard().getTeam(TEAM);
        if (t != null) for (String n : new HashSet<>(t.getEntries())) t.removeEntry(n);
    }
}
