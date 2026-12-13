package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Orientable;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.*;

/**
 * 2.0 OUTLAW ABILITY "ENGINEER" (the old Hawkeye id `aim`) + the faster building of Engineer and Shade.
 *  - Two recipes only an Engineer can see (they're never unlocked for anyone else: RecipeUnlock skips `outlaw_*`) or
 *    craft (the grid shows nothing for anyone else): a TURRET (bow, 2 iron, dispenser, 3 cobblestone) and a WOODEN WALL
 *    (8 logs round an iron ingot).
 *  - TURRET: placed like a dispenser (it IS a real dispenser block, saved in abilities.yml `turrets:`). Every `fire-ticks`
 *    20 it turns to and shoots the nearest monster, and (owner online) the nearest player who isn't the owner, their
 *    faction, an ally, a Special Guest, vanished, creative or spectating, within `range` 16 in sight. Arrows count as the
 *    owner's (PvP rules, grace, guests all apply). HP `turret-hp` 3: every hit (a left-click on it) by another player takes
 *    one; at 0 it breaks (nothing drops). The owner breaks it to pick it back up. Explosions destroy it, pistons can't move
 *    it, nobody opens it, redstone doesn't fire it, hoppers can't feed it. At most `max-turrets` 4 each.
 *  - WOODEN WALL: right-click a block = a 9 wide x 6 tall wall of planks with log posts across where you look, built row
 *    by row; only into air / plants, and every block goes through a normal place check (claims, the World Block...).
 *  - FASTER BUILDING: every plain block an Engineer places places 1 more in the same line (x2); Shade 1 more, and half the
 *    time 2 (x2.5). Each extra uses an item from your hand, only into air, never into someone, never a block entity.
 */
final class Engineer implements Listener {

    private final FaultlineItems plugin;
    private final Abilities abilities;
    final NamespacedKey turretKey, wallKey, turretRecipe, wallRecipe, healerKey, healerRecipe;
    /** Turret keys that are Healing Stations (same map, same hits / breaking rules). */
    private final Set<String> healers = new HashSet<>();
    /** "world;x;y;z" -> owner. */
    final Map<String, UUID> turrets = new LinkedHashMap<>();
    private final Map<String, Integer> hp = new HashMap<>();
    private final File file;
    private boolean placing;
    private long tick;
    private int warned;
    private final Random random = new Random();

    Engineer(FaultlineItems plugin, Abilities abilities) {
        this.plugin = plugin;
        this.abilities = abilities;
        turretKey = new NamespacedKey(plugin, "outlaw_turret");
        wallKey = new NamespacedKey(plugin, "outlaw_wall");
        turretRecipe = new NamespacedKey(plugin, "outlaw_turret");
        wallRecipe = new NamespacedKey(plugin, "outlaw_wall");
        healerKey = new NamespacedKey(plugin, "outlaw_healer");
        healerRecipe = new NamespacedKey(plugin, "outlaw_healer");
        file = new File(plugin.getDataFolder(), "turrets.yml");
        load();
        recipes();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 40L, 1L);
    }

    private double cfg(String path, double def) {
        double v = plugin.getConfig().getDouble("abilities.engineer." + path, def);
        double[] b = Abilities.BUFF.get("engineer." + path);
        if (b != null) for (int i = 1; i < b.length; i++) if (Math.abs(v - b[i]) < 1e-9) { v = b[0]; break; }
        return Abilities.nerf("engineer." + path, v);
    }

    boolean engineer(Player p) { return Abilities.is(abilities.pw(p), Abilities.Kind.AIM); }
    /** Who may set up turrets and walls: the Engineer, and the owner (who hands them out from /adminmenu). */
    boolean builder(Player p) { return engineer(p) || OwnerOnly.is(plugin, p, Abilities.ADMIN); }

    // ================================================================= items + recipes

    ItemStack turret() {
        ItemStack it = new ItemStack(Material.DISPENSER);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Turret");
        m.setLore(List.of(ChatColor.GRAY + "Place it: it shoots monsters and", ChatColor.GRAY + "enemies within 16 blocks.",
                ChatColor.DARK_GRAY + "3 hits break it. Break it yourself to pick it up."));
        try { m.setEnchantmentGlintOverride(true); } catch (Throwable ignored) { }
        m.getPersistentDataContainer().set(turretKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    ItemStack wall() {
        ItemStack it = new ItemStack(Material.OAK_LOG);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + "Wooden Wall");
        m.setLore(List.of(ChatColor.GRAY + "Right-click a block: an 11 x 7 wall", ChatColor.GRAY + "goes up across where you look."));
        try { m.setEnchantmentGlintOverride(true); } catch (Throwable ignored) { }
        m.getPersistentDataContainer().set(wallKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    ItemStack healer() {
        ItemStack it = new ItemStack(Material.BEACON);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(ChatColor.GREEN + "" + ChatColor.BOLD + "Healing Station");
        m.setLore(List.of(ChatColor.GRAY + "Place it: it heals you, your faction", ChatColor.GRAY + "and your allies within 8 blocks.",
                ChatColor.DARK_GRAY + "3 hits break it. Break it yourself to pick it up."));
        try { m.setEnchantmentGlintOverride(true); } catch (Throwable ignored) { }
        m.getPersistentDataContainer().set(healerKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    boolean isHealerItem(ItemStack it) { return it != null && it.getType() == Material.BEACON && it.getPersistentDataContainer().has(healerKey, PersistentDataType.BYTE); }

    boolean isTurretItem(ItemStack it) { return it != null && it.getType() == Material.DISPENSER && it.getPersistentDataContainer().has(turretKey, PersistentDataType.BYTE); }
    boolean isWallItem(ItemStack it) { return it != null && it.getType() == Material.OAK_LOG && it.getPersistentDataContainer().has(wallKey, PersistentDataType.BYTE); }

    private void recipes() {
        try { Bukkit.removeRecipe(turretRecipe); Bukkit.removeRecipe(wallRecipe); } catch (Throwable ignored) { }
        ShapedRecipe t = new ShapedRecipe(turretRecipe, turret());
        t.shape(" B ", "IDI", "CCC");
        t.setIngredient('B', Material.BOW);
        t.setIngredient('I', Material.IRON_INGOT);
        t.setIngredient('D', Material.DISPENSER);
        t.setIngredient('C', Material.COBBLESTONE);
        ShapedRecipe w = new ShapedRecipe(wallRecipe, wall());
        w.shape("LLL", "LIL", "LLL");
        w.setIngredient('L', new RecipeChoice.MaterialChoice(Tag.LOGS));
        w.setIngredient('I', Material.IRON_INGOT);
        try { Bukkit.removeRecipe(healerRecipe); } catch (Throwable ignored) { }
        ShapedRecipe h = new ShapedRecipe(healerRecipe, healer());
        h.shape(" M ", "IGI", "CCC");
        h.setIngredient('M', Material.GLISTERING_MELON_SLICE);
        h.setIngredient('I', Material.IRON_INGOT);
        h.setIngredient('G', Material.GOLD_BLOCK);
        h.setIngredient('C', Material.COBBLESTONE);
        try { Bukkit.addRecipe(t); Bukkit.addRecipe(w); Bukkit.addRecipe(h); } catch (IllegalStateException ignored) { }
    }

    static boolean secret(NamespacedKey k) { return k.getKey().startsWith("outlaw_"); }

    /** Only the Engineer knows the recipes (shown in their recipe book; everyone else has them taken out). */
    void syncRecipes(Player p) {
        boolean e = engineer(p);
        for (NamespacedKey k : List.of(turretRecipe, wallRecipe, healerRecipe)) {
            try { if (e) p.discoverRecipe(k); else p.undiscoverRecipe(k); } catch (Throwable ignored) { }
        }
    }

    private boolean ours(Recipe r) {
        return r instanceof org.bukkit.Keyed k && (k.getKey().equals(turretRecipe) || k.getKey().equals(wallRecipe) || k.getKey().equals(healerRecipe));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent e) {
        if (!ours(e.getRecipe())) { // our wall / turret are never planks or anything else
            for (ItemStack it : e.getInventory().getMatrix()) if (isTurretItem(it) || isWallItem(it) || isHealerItem(it)) { e.getInventory().setResult(null); return; }
            return;
        }
        if (!(e.getView().getPlayer() instanceof Player p) || !engineer(p)) e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (ours(e.getRecipe()) && !(e.getWhoClicked() instanceof Player p && engineer(p))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafter(org.bukkit.event.block.CrafterCraftEvent e) {
        if (isTurretItem(e.getResult()) || isWallItem(e.getResult()) || isHealerItem(e.getResult())) e.setCancelled(true);
    }

    // ================================================================= turrets: data

    /** A new Location (never Block#getLocation().add: some servers hand out the block's own). */
    static Location at(Block b, double x, double y, double z) { return new Location(b.getWorld(), b.getX() + x, b.getY() + y, b.getZ() + z); }

    static String key(Block b) { return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ(); }

    private Block blockOf(String k) {
        String[] s = k.split(";");
        World w = Bukkit.getWorld(s[0]);
        if (w == null) return null;
        int x = Integer.parseInt(s[1]), z = Integer.parseInt(s[3]);
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
        return w.getBlockAt(x, Integer.parseInt(s[2]), z);
    }

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        for (String line : y.getStringList("turrets")) {
            int i = line.lastIndexOf(';');
            if (i < 0) continue;
            try { turrets.put(line.substring(0, i), UUID.fromString(line.substring(i + 1))); } catch (IllegalArgumentException ignored) { }
        }
        for (String k : y.getStringList("healers")) if (turrets.containsKey(k)) healers.add(k);
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        List<String> l = new ArrayList<>();
        for (var e : turrets.entrySet()) l.add(e.getKey() + ";" + e.getValue());
        y.set("turrets", l);
        y.set("healers", new ArrayList<>(healers));
        SafeYaml.write(plugin, file, y.saveToString());
    }

    int count(UUID owner) { int n = 0; for (var e : turrets.entrySet()) if (e.getValue().equals(owner) && !healers.contains(e.getKey())) n++; return n; }

    int countHealers(UUID owner) { int n = 0; for (var e : turrets.entrySet()) if (e.getValue().equals(owner) && healers.contains(e.getKey())) n++; return n; }

    void forget(String k) { if (turrets.remove(k) != null) { hp.remove(k); healers.remove(k); status.remove(k); save(); } }

    // ================================================================= turrets: placing, hitting, breaking

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceTurret(BlockPlaceEvent e) {
        boolean heal = isHealerItem(e.getItemInHand());
        if (placing || !(heal || isTurretItem(e.getItemInHand()))) return;
        Player p = e.getPlayer();
        if (!builder(p)) { e.setCancelled(true); p.sendMessage(ChatColor.RED + "Only an Engineer can set up " + (heal ? "a Healing Station." : "a turret.")); return; }
        if (heal) {
            int mh = (int) cfg("max-healers", 1);
            if (countHealers(p.getUniqueId()) >= mh) { e.setCancelled(true); p.sendMessage(ChatColor.RED + "You already have " + mh + " Healing Station" + (mh == 1 ? "" : "s") + " out. Pick one up first."); }
            return;
        }
        int max = (int) cfg("max-turrets", 4);
        if (count(p.getUniqueId()) >= max) { e.setCancelled(true); p.sendMessage(ChatColor.RED + "You already have " + max + " turrets out. Pick one up first."); }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlacedTurret(BlockPlaceEvent e) {
        boolean heal = isHealerItem(e.getItemInHand());
        if (placing || !(heal || isTurretItem(e.getItemInHand()))) return;
        String k = key(e.getBlockPlaced());
        turrets.put(k, e.getPlayer().getUniqueId());
        if (heal) healers.add(k); else healers.remove(k);
        hp.put(k, maxHp());
        save();
        if (heal) {
            e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Healing Station set up", net.kyori.adventure.text.format.NamedTextColor.GREEN));
            e.getBlockPlaced().getWorld().playSound(e.getBlockPlaced().getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.8f, 1.4f);
            return;
        }
        e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text("Turret set up (" + count(e.getPlayer().getUniqueId()) + "/" + (int) cfg("max-turrets", 4) + ")",
                net.kyori.adventure.text.format.NamedTextColor.GOLD));
        e.getBlockPlaced().getWorld().playSound(e.getBlockPlaced().getLocation(), Sound.BLOCK_PISTON_EXTEND, 0.8f, 1.4f);
    }

    private int maxHp() { return Math.max(1, (int) cfg("turret-hp", 3)); }

    /** A left-click on a turret by someone else = one hit. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHitTurret(BlockDamageEvent e) {
        String k = key(e.getBlock());
        UUID owner = turrets.get(k);
        if (owner == null) return;
        Player p = e.getPlayer();
        if (p.getUniqueId().equals(owner)) return; // the owner mines it normally (= picks it up)
        if (p.getGameMode() == GameMode.SPECTATOR) return;
        e.setCancelled(true);
        int left = hp.getOrDefault(k, maxHp()) - 1;
        Block b = e.getBlock();
        Location c = at(b, 0.5, 0.5, 0.5);
        b.getWorld().spawnParticle(Particle.BLOCK, c, 12, 0.3, 0.3, 0.3, 0, Material.DISPENSER.createBlockData());
        if (left > 0) {
            hp.put(k, left);
            b.getWorld().playSound(c, Sound.BLOCK_ANVIL_LAND, 0.5f, 1.6f);
            p.sendActionBar(net.kyori.adventure.text.Component.text("Turret: " + left + "/" + maxHp(), net.kyori.adventure.text.format.NamedTextColor.RED));
            return;
        }
        boolean wasHeal = healers.contains(k);
        destroy(k, b);
        p.sendActionBar(net.kyori.adventure.text.Component.text(wasHeal ? "Healing Station destroyed!" : "Turret destroyed!", net.kyori.adventure.text.format.NamedTextColor.GREEN));
        Player o = Bukkit.getPlayer(owner);
        if (o != null) o.sendMessage(ChatColor.RED + "One of your " + (wasHeal ? "Healing Stations" : "turrets") + " was destroyed.");
    }

    private void destroy(String k, Block b) {
        forget(k);
        b.setType(Material.AIR, false);
        Location c = at(b, 0.5, 0.5, 0.5);
        b.getWorld().spawnParticle(Particle.EXPLOSION, c, 1);
        b.getWorld().playSound(c, Sound.ENTITY_ITEM_BREAK, 1f, 0.7f);
        b.getWorld().playSound(c, Sound.BLOCK_DISPENSER_FAIL, 1f, 0.6f);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakTurret(BlockBreakEvent e) {
        String k = key(e.getBlock());
        UUID owner = turrets.get(k);
        if (owner == null) return;
        e.setDropItems(false);
        boolean heal = healers.contains(k);
        forget(k);
        if (e.getPlayer().getUniqueId().equals(owner) && e.getPlayer().getGameMode() != GameMode.CREATIVE)
            e.getBlock().getWorld().dropItemNaturally(at(e.getBlock(), 0.5, 0.5, 0.5), heal ? healer() : turret());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent e) { boom(e.blockList()); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) { boom(e.blockList()); }

    private void boom(List<Block> list) {
        if (turrets.isEmpty()) return;
        for (Iterator<Block> it = list.iterator(); it.hasNext(); ) {
            Block b = it.next();
            String k = key(b);
            if (!turrets.containsKey(k)) continue;
            it.remove();
            destroy(k, b);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent e) { for (Block b : e.getBlocks()) if (turrets.containsKey(key(b))) { e.setCancelled(true); return; } }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent e) { for (Block b : e.getBlocks()) if (turrets.containsKey(key(b))) { e.setCancelled(true); return; } }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) { if (turrets.containsKey(key(e.getBlock()))) e.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFeed(InventoryMoveItemEvent e) {
        if (e.getDestination().getLocation() != null && turrets.containsKey(key(e.getDestination().getLocation().getBlock()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onOpen(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null || !turrets.containsKey(key(e.getClickedBlock()))) return;
        if (e.getPlayer().isSneaking() && e.getItem() != null && e.getItem().getType().isBlock()) return; // building against it
        e.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        String k = key(e.getClickedBlock());
        if (e.getHand() == org.bukkit.inventory.EquipmentSlot.HAND && (e.getPlayer().getUniqueId().equals(turrets.get(k)) || OwnerOnly.is(plugin, e.getPlayer(), Abilities.ADMIN)))
            e.getPlayer().sendActionBar(net.kyori.adventure.text.Component.text((healers.contains(k) ? "Healing Station " : "Turret ") + hp.getOrDefault(k, maxHp()) + "/" + maxHp() + ": "
                    + status.getOrDefault(k, "warming up"), net.kyori.adventure.text.format.NamedTextColor.GOLD));
    }

    // ================================================================= turrets: shooting

    private void tick() {
        tick++;
        if (!abilities.powers()) return; // abilities switched off: turrets and Healing Stations stand idle
        if (!healers.isEmpty() && tick % Math.max(5, (int) cfg("heal-every-ticks", 20)) == 0) healTick();
        int every = Math.max(5, (int) cfg("fire-ticks", 20));
        if (tick % every != 0 || turrets.isEmpty()) return;
        List<String> gone = new ArrayList<>();
        for (var e : new ArrayList<>(turrets.entrySet())) {
            Block b;
            try { b = blockOf(e.getKey()); } catch (RuntimeException ex) { gone.add(e.getKey()); continue; }
            if (b == null) continue; // unloaded
            boolean heal = healers.contains(e.getKey());
            if (b.getType() != (heal ? Material.BEACON : Material.DISPENSER)) { gone.add(e.getKey()); continue; }
            if (heal) continue; // healers tick on their own clock (healTick)
            try { shoot(b, e.getValue()); } catch (RuntimeException ex) {
                status.put(e.getKey(), "error: " + ex);
                if (warned++ < 5 || tick % 1200 == 0) plugin.getLogger().warning("[Turret] " + e.getKey() + ": " + ex);
            }
        }
        for (String k : gone) forget(k);
    }

    /** What the turret last did, shown to its owner when they right-click it. */
    private final Map<String, String> status = new HashMap<>();

    private void shoot(Block b, UUID ownerId) {
        Player owner = Bukkit.getPlayer(ownerId);
        Location c = at(b, 0.5, 0.5, 0.5);
        double range = cfg("range", 16);
        LivingEntity best = null; double bd = Double.MAX_VALUE;
        int seen = 0, blocked = 0;
        for (Entity en : b.getWorld().getNearbyEntities(c, range, range, range)) {
            if (!(en instanceof LivingEntity le) || le.isDead() || en instanceof ArmorStand) continue;
            if (le instanceof Player p) { if (owner == null || !enemy(owner, p)) continue; }
            else if (!(le instanceof Enemy)) continue;
            boolean hitbox = false;
            for (String t : le.getScoreboardTags()) if (t.contains("hitbox") || t.equals("faultline_bedrock_stand")) hitbox = true;
            if (hitbox) continue;
            seen++;
            Location at = le.getLocation().add(0, le.getHeight() * 0.6, 0);
            double d = at.distanceSquared(c);
            if (d > range * range || d >= bd) continue;
            if (!sees(c, at)) { blocked++; continue; }
            bd = d; best = le;
        }
        String k = key(b);
        if (best == null) {
            status.put(k, seen == 0 ? "no target within " + (int) range + " blocks" : seen + " target(s) near, none in sight (" + blocked + " behind walls)");
            return;
        }
        Location at = best.getLocation().add(0, best.getHeight() * 0.6, 0);
        // lead a moving target a little
        Vector lead = best.getVelocity().clone().setY(0).multiply(Math.sqrt(bd) / 1.9);
        if (Double.isFinite(lead.getX()) && lead.lengthSquared() < 16) at.add(lead);
        Vector dir = at.toVector().subtract(c.toVector());
        if (dir.lengthSquared() < 1e-4) return;
        dir.normalize();
        if (b.getBlockData() instanceof Directional d) {
            BlockFace face = nearest(dir);
            if (d.getFacing() != face && d.getFaces().contains(face)) { d.setFacing(face); b.setBlockData(d, false); }
        }
        // the arrow starts just outside the turret block along the aim, never inside a wall
        double out = exit(dir) + 0.15;
        Location from = c.clone().add(dir.clone().multiply(out));
        if (from.getBlock().getType().isOccluding()) { status.put(k, "blocked in on that side"); return; }
        Vector v = dir.clone().add(new Vector(0, 0.05 * Math.sqrt(bd) / 8, 0));
        Arrow a = b.getWorld().spawnArrow(from, v, (float) cfg("arrow-speed", 1.9), (float) cfg("spread", 2));
        if (owner != null) a.setShooter(owner);
        a.setDamage(cfg("arrow-damage", 1.4));
        a.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        a.addScoreboardTag("faultline_turret_arrow");
        b.getWorld().playSound(from, Sound.BLOCK_DISPENSER_LAUNCH, 0.7f, 1.3f);
        b.getWorld().spawnParticle(Particle.SMOKE, from, 4, 0.05, 0.05, 0.05, 0.01);
        status.put(k, "shooting at " + (best instanceof Player p ? p.getName() : best.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ')));
    }

    /** Every Healing Station heals its owner, their faction and allies (never enemies, never mobs) within heal-radius. */
    private void healTick() {
        double r = cfg("heal-radius", 8), amount = cfg("heal-amount", 1.0);
        for (String k : new ArrayList<>(healers)) {
            UUID ownerId = turrets.get(k);
            Block b;
            try { b = blockOf(k); } catch (RuntimeException ex) { continue; }
            if (b == null || b.getType() != Material.BEACON || ownerId == null) continue;
            Location c = at(b, 0.5, 1.1, 0.5);
            int healed = 0;
            for (Player p : b.getWorld().getPlayers()) {
                if (p.getGameMode() == GameMode.SPECTATOR || p.isDead() || p.getLocation().distanceSquared(c) > r * r) continue;
                if (!p.getUniqueId().equals(ownerId) && !friend(ownerId, p.getUniqueId())) continue;
                var max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                double top = max == null ? 20 : max.getValue();
                if (p.getHealth() >= top) continue;
                p.setHealth(Math.min(top, p.getHealth() + amount));
                healed++;
                Location at = p.getLocation().add(0, 1, 0);
                Vector d = at.toVector().subtract(c.toVector());
                double len = d.length();
                if (len > 0.1) { d.multiply(1 / len); for (double t = 0; t < len; t += 0.6) b.getWorld().spawnParticle(Particle.DUST, c.clone().add(d.clone().multiply(t)), 1, 0, 0, 0, 0, new Particle.DustOptions(org.bukkit.Color.fromRGB(90, 230, 110), 0.8f)); }
                p.getWorld().spawnParticle(Particle.HEART, at.add(0, 0.6, 0), 1, 0.2, 0.2, 0.2, 0);
            }
            b.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, c, healed > 0 ? 6 : 2, 0.3, 0.2, 0.3, 0);
            if (healed > 0 && tick % 60 == 0) b.getWorld().playSound(c, Sound.BLOCK_BEACON_AMBIENT, 0.5f, 1.6f);
            status.put(k, healed > 0 ? "healing " + healed + " player" + (healed == 1 ? "" : "s") : "nobody hurt within " + (int) r + " blocks");
        }
    }

    /** Same faction or allied (FaultlineKingdoms); a guest is no one's friend here. */
    private static boolean friend(UUID a, UUID b) {
        try {
            Class<?> k = Class.forName("net.faultlinesmp.kingdoms.FaultlineKingdoms", true, Bukkit.getPluginManager().getPlugin("FaultlineKingdoms").getClass().getClassLoader());
            int x = (int) k.getMethod("kingdomOf", UUID.class).invoke(null, a);
            int y = (int) k.getMethod("kingdomOf", UUID.class).invoke(null, b);
            if (x > 0 && x == y) return true;
            return (boolean) k.getMethod("allies", UUID.class, UUID.class).invoke(null, a, b);
        } catch (Throwable t) { return false; }
    }

    /** How far from the block's middle the line along dir leaves the block. */
    private static double exit(Vector d) {
        double t = 10;
        if (Math.abs(d.getX()) > 1e-6) t = Math.min(t, 0.5 / Math.abs(d.getX()));
        if (Math.abs(d.getY()) > 1e-6) t = Math.min(t, 0.5 / Math.abs(d.getY()));
        if (Math.abs(d.getZ()) > 1e-6) t = Math.min(t, 0.5 / Math.abs(d.getZ()));
        return t;
    }

    private static BlockFace nearest(Vector d) {
        double ax = Math.abs(d.getX()), ay = Math.abs(d.getY()), az = Math.abs(d.getZ());
        if (ay > ax && ay > az) return d.getY() > 0 ? BlockFace.UP : BlockFace.DOWN;
        if (ax > az) return d.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        return d.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    /** Should this turret shoot that player? Never its owner, their faction, an ally, a guest, vanished / creative / spectating. */
    private static boolean enemy(Player owner, Player p) {
        if (p.equals(owner) || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.hasMetadata("vanished")) return false;
        try {
            Class<?> k = Class.forName("net.faultlinesmp.kingdoms.FaultlineKingdoms", true, Bukkit.getPluginManager().getPlugin("FaultlineKingdoms").getClass().getClassLoader());
            if ((boolean) k.getMethod("isGuest", UUID.class).invoke(null, p.getUniqueId())) return false;
            int a = (int) k.getMethod("kingdomOf", UUID.class).invoke(null, owner.getUniqueId());
            int b = (int) k.getMethod("kingdomOf", UUID.class).invoke(null, p.getUniqueId());
            if (a > 0 && a == b) return false;
            if ((boolean) k.getMethod("allies", UUID.class, UUID.class).invoke(null, owner.getUniqueId(), p.getUniqueId())) return false;
        } catch (Throwable ignored) { } // no FaultlineKingdoms: everyone but the owner
        return true;
    }

    private static boolean sees(Location a, Location b) {
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 1e-3) return true;
        d.multiply(1 / len);
        World w = a.getWorld();
        for (double t = exit(d) + 0.05; t < len - 0.4; t += 0.25) {
            int x = (int) Math.floor(a.getX() + d.getX() * t), y = (int) Math.floor(a.getY() + d.getY() * t), z = (int) Math.floor(a.getZ() + d.getZ() * t);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) return false;
            if (w.getBlockAt(x, y, z).getType().isOccluding()) return false;
        }
        return true;
    }

    // ================================================================= the wooden wall

    @EventHandler(priority = EventPriority.HIGH)
    public void onWall(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || !isWallItem(e.getItem()) || e.getClickedBlock() == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!builder(p)) { p.sendMessage(ChatColor.RED + "Only an Engineer can put up this wall."); return; }
        Block base = e.getClickedBlock().getRelative(e.getBlockFace() == BlockFace.DOWN ? BlockFace.UP : e.getBlockFace());
        if (e.getBlockFace() != BlockFace.UP) base = e.getClickedBlock().getRelative(BlockFace.UP);
        // the wall runs across the look direction
        Vector look = p.getLocation().getDirection().setY(0);
        boolean alongX = Math.abs(look.getZ()) >= Math.abs(look.getX()); // looking north/south = wall along x
        int w = Math.max(3, (int) cfg("wall-width", 11)) | 1, h = Math.max(2, (int) cfg("wall-height", 7)), half = w / 2;
        List<int[]> cells = new ArrayList<>();
        for (int y = 0; y < h; y++) for (int i = -half; i <= half; i++) cells.add(new int[]{i, y});
        ItemStack hand = e.getHand() == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
        if (p.getGameMode() != GameMode.CREATIVE) hand.setAmount(hand.getAmount() - 1);
        Block origin = base;
        p.getWorld().playSound(origin.getLocation(), Sound.ENTITY_VILLAGER_WORK_FLETCHER, 1f, 0.8f);
        final boolean ax = alongX;
        for (int row = 0; row < h; row++) {
            final int r = row;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                for (int i = -half; i <= half; i++) {
                    Block b = origin.getRelative(ax ? i : 0, r, ax ? 0 : i);
                    if (!(b.getType().isAir() || b.isReplaceable())) continue;
                    boolean post = i == -half || i == half || i == 0 || r == h - 1;
                    BlockData data = (post ? Material.OAK_LOG : Material.SPRUCE_PLANKS).createBlockData();
                    if (data instanceof Orientable o && r == h - 1 && !(i == -half || i == half || i == 0))
                        o.setAxis(ax ? org.bukkit.Axis.X : org.bukkit.Axis.Z);
                    if (!place(p, b, b.getRelative(BlockFace.DOWN), data, new ItemStack(data.getMaterial()))) continue;
                }
                origin.getWorld().playSound(at(origin, 0, r, 0), Sound.BLOCK_WOOD_PLACE, 1f, 0.9f + r * 0.05f);
            }, row * 2L + 1);
        }
    }

    /** Puts a block down as this player would (a place event other plugins can refuse first). */
    private boolean place(Player p, Block b, Block against, BlockData data, ItemStack item) {
        for (Entity en : b.getWorld().getNearbyEntities(BoundingBox.of(b))) if (en instanceof LivingEntity) return false;
        BlockState before = b.getState();
        b.setBlockData(data, false);
        BlockPlaceEvent ev = new BlockPlaceEvent(b, before, against, item, p, true, EquipmentSlot.HAND);
        placing = true;
        try { Bukkit.getPluginManager().callEvent(ev); } finally { placing = false; }
        if (ev.isCancelled() || !ev.canBuild()) { before.update(true, false); return false; }
        return true;
    }

    // ================================================================= faster building

    /** A plain block item: no name, lore, model or plugin data (ours and other plugins' special blocks are skipped). */
    private static boolean plain(ItemStack it) {
        if (it == null || it.getType().isAir()) return false;
        if (!it.getPersistentDataContainer().isEmpty()) return false;
        if (!it.hasItemMeta()) return true;
        ItemMeta m = it.getItemMeta();
        try { if (m.hasItemModel()) return false; } catch (Throwable ignored) { }
        return !m.hasDisplayName() && !m.hasLore() && !m.hasEnchants();
    }

    /** Engineer x2, Shade x2.5: the placed block is followed by 1 (or 2) more in the same line. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBuild(BlockPlaceEvent e) {
        if (placing) return;
        Player p = e.getPlayer();
        Abilities.Kind k = abilities.pw(p);
        double speed = Abilities.is(k, Abilities.Kind.AIM) ? cfg("build-speed", 3.0) : 1;
        if (speed <= 1) return;
        ItemStack item = e.getItemInHand();
        if (!plain(item)) return;
        Block placed = e.getBlockPlaced();
        if (!placed.getType().isSolid() || placed.getState() instanceof TileState) return;
        Block against = e.getBlockAgainst();
        int dx = placed.getX() - against.getX(), dy = placed.getY() - against.getY(), dz = placed.getZ() - against.getZ();
        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) return;
        double extra = speed - 1;
        int n = (int) Math.floor(extra) + (random.nextDouble() < extra - Math.floor(extra) ? 1 : 0);
        if (n <= 0) return;
        EquipmentSlot hand = e.getHand();
        Material mat = placed.getType();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline() || placed.getType() != mat) return;
            BlockData data = placed.getBlockData().clone();
            Block last = placed;
            for (int i = 0; i < n; i++) {
                Block next = last.getRelative(dx, dy, dz);
                if (!(next.getType().isAir() || next.isReplaceable()) || next.isLiquid()) return;
                ItemStack h = hand == EquipmentSlot.OFF_HAND ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
                boolean creative = p.getGameMode() == GameMode.CREATIVE;
                if (!creative && (h.getType() != mat || !plain(h) || h.getAmount() <= 0)) return;
                if (!place(p, next, last, data, new ItemStack(mat))) return;
                if (!creative) h.setAmount(h.getAmount() - 1);
                last = next;
            }
            try { placed.getWorld().playSound(at(last, 0.5, 0.5, 0.5), data.getSoundGroup().getPlaceSound(), 0.8f, 1.1f); } catch (RuntimeException ignored) { }
        });
    }
}
