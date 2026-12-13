package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * THE OUTLAWS' MAGIC MIRROR (2.0; config `outlaw-mirror:`). The Magic Mirror is gone for everybody else: no recipe, no
 * /givemirror, and any mirror a non-outlaw carries is deleted. Every ability holder (an outlaw) carries exactly ONE, handed
 * out by itself (join, every 5 s), that never breaks. OVERHAUL: its ONLY trip is to a random safe LAND spot in the Overworld
 * within `outlaw-mirror.land.*` (default x and z -500..500), anywhere or in a chosen quadrant, or a safe spot in the Nether
 * (`outlaw-mirror.nether.*`, same box), or THE OUTLAWS' BASE (`outlaw-mirror.outlaw-base` "world;x;y;z", default the Infernal
 * castle's gate; `/mirror setbase` for admins). Never their bed / spawn.
 * Dropping it PUTS IT AWAY (it vanishes, no ground item = no copies) and it isn't handed back until /mirror. It doesn't drop
 * on death (they'd get a new one anyway).
 */
final class OutlawMirror implements Listener {

    private final FaultlineItems plugin;
    private final NamespacedKey awayKey;

    OutlawMirror(FaultlineItems plugin) {
        this.plugin = plugin;
        this.awayKey = new NamespacedKey(plugin, "mirror_put_away");
        Bukkit.getScheduler().runTaskTimer(plugin, () -> { for (Player p : Bukkit.getOnlinePlayers()) { try { sweep(p); } catch (RuntimeException ignored) { } } }, 100L, 100L);
    }

    private boolean on() { return plugin.getConfig().getBoolean("outlaw-mirror.enabled", true); }

    /** May this player use / carry a Magic Mirror: an ability holder (also one who shows as themself or is in a faction). */
    boolean may(Player p) { return on() && plugin.abilities != null && plugin.abilities.outlawMember(p); }
    /** Admins may KEEP one they took from /adminmenu (they aren't handed one by themselves). */
    boolean mayKeep(Player p) { return may(p) || p.isOp() || OwnerOnly.is(plugin, p, "items.abilities.admin") || p.hasPermission("items.abilities.admin"); }
    /** One Outlaw Mirror (for /adminmenu). */
    ItemStack item() { return FaultlineItems.MagicMirrorItem.create(plugin); }

    private boolean mirror(ItemStack it) { return FaultlineItems.MagicMirrorItem.isMagicMirror(plugin, it); }

    /** Outlaws: exactly one mirror. Everyone else: none. */
    void sweep(Player p) {
        if (!on() || p.getGameMode() == GameMode.SPECTATOR) return;
        boolean may = may(p), keep = mayKeep(p);
        int have = 0, removed = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack it = inv.getItem(i);
            if (it == null || !mirror(it)) continue;
            if (keep && have == 0) {
                have++;
                if (it.getAmount() > 1) it.setAmount(1);
                if (!it.getItemMeta().getDisplayName().contains("Outlaw Mirror")) inv.setItem(i, item()); // renamed: Magic -> Outlaw Mirror
                continue;
            }
            inv.setItem(i, null); removed++;
        }
        ItemStack cur = p.getItemOnCursor();
        if (mirror(cur)) { if (keep && have == 0) have++; else { p.setItemOnCursor(null); removed++; } }
        Inventory ec = p.getEnderChest();
        for (int i = 0; i < ec.getSize(); i++) if (mirror(ec.getItem(i))) { ec.setItem(i, null); removed++; }
        if (!keep && removed > 0) {
            p.sendMessage(ChatColor.GRAY + "Your Outlaw Mirror crumbled to dust: only outlaws carry one. " + ChatColor.WHITE + "Craft a Magic Mirror instead (glass, gold, eye of ender): it takes you to your bed.");
            plugin.getLogger().info("[OutlawMirror] removed " + removed + " Outlaw Mirror(s) from " + p.getName());
        }
        if (may && have == 0 && !p.isDead() && inv.firstEmpty() >= 0 && !p.getPersistentDataContainer().has(awayKey)) {
            inv.addItem(FaultlineItems.MagicMirrorItem.create(plugin));
            p.sendMessage(ChatColor.LIGHT_PURPLE + "An Outlaw Mirror settles into your pack. " + ChatColor.GRAY + "Right-click it: it sets you down on dry land near the middle of the world.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) sweep(e.getPlayer()); }, 40L);
        noSkills(e.getPlayer());
    }

    /** The skill tree (FaultlineSkills) is REMOVED: its perks were attribute modifiers saved in the player file, so they're
     *  taken off here (reach, quick builder...), whatever attribute they sit on. */
    private void noSkills(Player p) {
        try {
            for (org.bukkit.attribute.Attribute a : org.bukkit.Registry.ATTRIBUTE) {
                org.bukkit.attribute.AttributeInstance in = p.getAttribute(a);
                if (in == null) continue;
                for (org.bukkit.attribute.AttributeModifier m : new java.util.ArrayList<>(in.getModifiers()))
                    if (m.getKey().getNamespace().equals("faultlineskills")) in.removeModifier(m);
            }
        } catch (Throwable ignored) { }
    }

    /** Dropping it puts it away: the dropped item vanishes, and no new one is handed out until /mirror. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (!on() || !mirror(e.getItemDrop().getItemStack())) return;
        Player p = e.getPlayer();
        e.getItemDrop().remove();
        p.getPersistentDataContainer().set(awayKey, PersistentDataType.BYTE, (byte) 1);
        p.getWorld().spawnParticle(org.bukkit.Particle.PORTAL, p.getLocation().add(0, 1, 0), 20, 0.3, 0.4, 0.3, 0.2);
        p.sendMessage(ChatColor.LIGHT_PURPLE + "You put the Outlaw Mirror away. " + ChatColor.GRAY + "Type " + ChatColor.WHITE + "/mirror" + ChatColor.GRAY + " to get it back.");
    }

    /** /mirror: give it back after it was put away. */
    void command(Player p) {
        if (!may(p)) { p.sendMessage(ChatColor.RED + "Only outlaws carry an Outlaw Mirror. Craft a Magic Mirror instead."); return; }
        p.getPersistentDataContainer().remove(awayKey);
        for (ItemStack it : p.getInventory().getContents()) if (mirror(it)) { p.sendMessage(ChatColor.GRAY + "You already have it."); return; }
        if (p.getInventory().firstEmpty() < 0) { p.sendMessage(ChatColor.RED + "Make room in your inventory first."); return; }
        p.getInventory().addItem(FaultlineItems.MagicMirrorItem.create(plugin));
        p.sendMessage(ChatColor.LIGHT_PURPLE + "The Outlaw Mirror is back in your pack.");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) { if (on()) e.getDrops().removeIf(this::mirror); }

    // ---------------------------------------------------------------- where it goes: land, near 0,0 only

    /** Where a mirror trip may land: `outlaw-mirror.land.*` (default x and z both -500..500 round 0,0 in the Overworld). */
    private int lc(String k, int def) { return plugin.getConfig().getInt("outlaw-mirror.land." + k, def); }

    private World overworld() {
        World w = Bukkit.getWorld(plugin.getConfig().getString("outlaw-mirror.overworld", ""));
        if (w != null) return w;
        for (World o : Bukkit.getWorlds()) if (o.getEnvironment() == World.Environment.NORMAL) return o;
        return Bukkit.getWorlds().get(0);
    }

    /** Quadrants: 0 anywhere, 1 north-west, 2 north-east, 3 south-west, 4 south-east (north = -z); 5 = the Nether. */
    static final String[] QUAD_NAMES = {"anywhere", "the north-west", "the north-east", "the south-west", "the south-east", "the Nether"};
    static final int NETHER = 5, BASE = 6;

    private World nether() {
        World w = Bukkit.getWorld(plugin.getConfig().getString("outlaw-mirror.nether-world", ""));
        if (w != null) return w;
        for (World o : Bukkit.getWorlds()) if (o.getEnvironment() == World.Environment.NETHER) return o;
        return null;
    }

    /** The mirror's only trip: a random SAFE LAND spot in the Overworld within the land box (and the quadrant). The search
     *  loads / generates one chunk at a time off the main thread, up to `land.tries` spots; nothing found = no trip. */
    boolean toLand(Player p, int quad) {
        if (quad == BASE) return toBase(p);
        World w;
        int minX, maxX, minZ, maxZ;
        if (quad == NETHER) {
            w = nether();
            if (w == null) { p.sendMessage(ChatColor.RED + "There's no Nether for the mirror to reach."); return false; }
            String n = "outlaw-mirror.nether.";
            minX = plugin.getConfig().getInt(n + "min-x", -500); maxX = plugin.getConfig().getInt(n + "max-x", 500);
            minZ = plugin.getConfig().getInt(n + "min-z", -500); maxZ = plugin.getConfig().getInt(n + "max-z", 500);
        } else {
            w = overworld();
            minX = lc("min-x", -500); maxX = lc("max-x", 500); minZ = lc("min-z", -500); maxZ = lc("max-z", 500);
            // 2.0 world rework: round 0,0 is the open Great Sea now (the islands moved out), so a box still on its old default
            // (-500..500) is moved onto the world spawn, which stands on dry land
            if (minX == -500 && maxX == 500 && minZ == -500 && maxZ == 500 && w != null) {
                Location sp = w.getSpawnLocation();
                minX += sp.getBlockX(); maxX += sp.getBlockX(); minZ += sp.getBlockZ(); maxZ += sp.getBlockZ();
            }
        }
        if (minX > maxX || minZ > maxZ) { p.sendMessage(ChatColor.RED + "The mirror's landing area is set up wrong (tell staff)."); return false; }
        int midX = (minX + maxX) / 2, midZ = (minZ + maxZ) / 2;
        if (quad == 1 || quad == 3) maxX = midX; else if (quad == 2 || quad == 4) minX = midX;
        if (quad == 1 || quad == 2) maxZ = midZ; else if (quad == 3 || quad == 4) minZ = midZ;
        p.sendMessage(ChatColor.LIGHT_PURPLE + "The mirror searches for solid ground in " + QUAD_NAMES[Math.max(0, Math.min(5, quad))] + "...");
        attempt(p, w, minX, maxX, minZ, maxZ, Math.max(48, lc("tries", 48)));
        return true;
    }

    /** The outlaws' base: `outlaw-mirror.outlaw-base` "world;x;y;z[;yaw]", empty = the Sunken Hold in the Dark Ocean (else the Infernal castle's gate). */
    Location base() {
        String raw = plugin.getConfig().getString("outlaw-mirror.outlaw-base", "");
        try {
            if (raw != null && !raw.isBlank()) {
                String[] a = raw.split(";");
                World w = Bukkit.getWorld(a[0]);
                if (w != null) return new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]),
                        a.length > 4 ? Float.parseFloat(a[4]) : 0f, 0f);
            }
        } catch (RuntimeException ignored) { }
        // 2.0: the Sunken Hold, the outlaws' base in the Dark Ocean's Abyss (FaultlineDeep's Hold: its plaza, facing the castle)
        World deep = Bukkit.getWorld(plugin.getConfig().getString("outlaw-mirror.hold-world", "faultline_deep"));
        if (deep != null) return new Location(deep, -1893.5, -59, -1012.5, 0f, 0f);
        World n = nether();
        return n == null ? null : new Location(n, 4906.5, 35, -4896.5);
    }

    private boolean toBase(Player p) {
        Location to = base();
        if (to == null) { p.sendMessage(ChatColor.RED + "The outlaws' base isn't set (tell staff: /mirror setbase)."); return false; }
        p.sendMessage(ChatColor.LIGHT_PURPLE + "The mirror pulls you home...");
        to.getWorld().getChunkAtAsync(to.getBlockX() >> 4, to.getBlockZ() >> 4, true).thenAccept(c -> {
            if (!p.isOnline()) return;
            Location at = to.clone();
            // never into a wall: rise to the first 2 free blocks over solid ground (up to 24)
            for (int i = 0; i < 24; i++) {
                if (at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable()) break;
                at.add(0, 1, 0);
            }
            if (p.teleport(at)) {
                p.getWorld().playSound(at, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.6f);
                p.getWorld().spawnParticle(org.bukkit.Particle.REVERSE_PORTAL, at.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.05);
                p.sendMessage(ChatColor.DARK_RED + "Welcome back to the outlaws' base.");
            }
        });
        return true;
    }

    /** /mirror setbase (admins): the base = where they stand. */
    void setBase(Player p) {
        Location l = p.getLocation();
        String v = l.getWorld().getName() + ";" + Math.round(l.getX() * 10) / 10.0 + ";" + Math.round(l.getY() * 10) / 10.0 + ";"
                + Math.round(l.getZ() * 10) / 10.0 + ";" + Math.round(l.getYaw());
        plugin.getConfig().set("outlaw-mirror.outlaw-base", v);
        plugin.saveConfig();
        p.sendMessage(ChatColor.GREEN + "The outlaws' base is here now: " + ChatColor.WHITE + v);
    }

    private void attempt(Player p, World w, int minX, int maxX, int minZ, int maxZ, int left) {
        if (!p.isOnline()) return;
        if (left <= 0) { toSpawn(p, w); return; }
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        int x = r.nextInt(minX, maxX + 1), z = r.nextInt(minZ, maxZ + 1);
        if (!w.getWorldBorder().isInside(new Location(w, x + 0.5, 0, z + 0.5))) { attempt(p, w, minX, maxX, minZ, maxZ, left - 1); return; }
        w.getChunkAtAsync(x >> 4, z >> 4, true).thenAccept(c -> {
            if (!p.isOnline()) return;
            Location to = land(w, x, z);
            if (to == null) { Bukkit.getScheduler().runTask(plugin, () -> attempt(p, w, minX, maxX, minZ, maxZ, left - 1)); return; }
            to.setYaw(p.getLocation().getYaw());
            if (p.teleport(to)) {
                p.getWorld().playSound(to, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
                p.getWorld().spawnParticle(org.bukkit.Particle.REVERSE_PORTAL, to.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.05);
                p.sendMessage(ChatColor.AQUA + "The mirror sets you down at " + ChatColor.WHITE + to.getBlockX() + ", " + to.getBlockZ() + ChatColor.AQUA + ".");
            }
        }).exceptionally(t -> { Bukkit.getScheduler().runTask(plugin, () -> attempt(p, w, minX, maxX, minZ, maxZ, left - 1)); return null; });
    }

    /** Nothing dry in the box: the world's spawn (on dry land), on the first 2 free blocks over solid ground. */
    private void toSpawn(Player p, World w) {
        if (w == null) { p.sendMessage(ChatColor.RED + "The mirror couldn't find dry land this time. Try again."); return; }
        Location sp = w.getSpawnLocation();
        w.getChunkAtAsync(sp.getBlockX() >> 4, sp.getBlockZ() >> 4, true).thenAccept(c -> {
            if (!p.isOnline()) return;
            Location to = land(w, sp.getBlockX(), sp.getBlockZ());
            if (to == null) {
                Block top = w.getHighestBlockAt(sp.getBlockX(), sp.getBlockZ(), org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
                to = new Location(w, sp.getBlockX() + 0.5, top.getY() + 1, sp.getBlockZ() + 0.5);
            }
            to.setYaw(p.getLocation().getYaw());
            if (p.teleport(to)) {
                p.getWorld().playSound(to, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 0.8f);
                p.sendMessage(ChatColor.AQUA + "The mirror found no dry land out there and sets you down at spawn.");
            }
        });
    }

    /** The top of this column if it's dry, safe ground with 2 free blocks above, else null. */
    static Location land(World w, int x, int z) {
        if (w.getEnvironment() == World.Environment.NETHER) return netherLand(w, x, z);
        Block top = w.getHighestBlockAt(x, z, org.bukkit.HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (top.getY() <= w.getMinHeight() + 1 || top.getY() + 2 >= w.getMaxHeight()) return null;
        org.bukkit.Material m = top.getType();
        if (top.isLiquid() || !m.isSolid() || BAD.contains(m) || m.name().endsWith("_LEAVES")) return null;
        if (top.getBlockData() instanceof org.bukkit.block.data.Waterlogged wl && wl.isWaterlogged()) return null;
        Block feet = top.getRelative(0, 1, 0), head = top.getRelative(0, 2, 0);
        if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) return null;
        if (BAD.contains(feet.getType()) || BAD.contains(head.getType())) return null;
        String biome = w.getBiome(x, top.getY(), z).getKey().getKey();
        if (biome.contains("ocean") || biome.contains("river") || biome.contains("great_sea")) return null;
        return new Location(w, x + 0.5, top.getY() + 1, z + 0.5);
    }

    /** The Nether has a roof: the first safe floor going up from just over the lava sea (y 32) to under the roof (y 120). */
    static Location netherLand(World w, int x, int z) {
        for (int y = 32; y <= 118; y++) {
            Block floor = w.getBlockAt(x, y - 1, z), feet = w.getBlockAt(x, y, z), head = w.getBlockAt(x, y + 1, z);
            org.bukkit.Material m = floor.getType();
            if (!m.isSolid() || floor.isLiquid() || BAD.contains(m)) continue;
            if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) continue;
            if (BAD.contains(feet.getType()) || BAD.contains(head.getType())) continue;
            boolean lavaNear = false;
            for (int dx = -1; dx <= 1 && !lavaNear; dx++) for (int dz = -1; dz <= 1; dz++)
                if (w.getBlockAt(x + dx, y, z + dz).getType() == org.bukkit.Material.LAVA) { lavaNear = true; break; }
            if (lavaNear) continue;
            return new Location(w, x + 0.5, y, z + 0.5);
        }
        return null;
    }

    private static final java.util.Set<org.bukkit.Material> BAD = java.util.EnumSet.of(org.bukkit.Material.LAVA, org.bukkit.Material.MAGMA_BLOCK,
            org.bukkit.Material.CACTUS, org.bukkit.Material.FIRE, org.bukkit.Material.SOUL_FIRE, org.bukkit.Material.CAMPFIRE,
            org.bukkit.Material.SOUL_CAMPFIRE, org.bukkit.Material.POWDER_SNOW, org.bukkit.Material.SWEET_BERRY_BUSH,
            org.bukkit.Material.WITHER_ROSE, org.bukkit.Material.POINTED_DRIPSTONE, org.bukkit.Material.COBWEB,
            org.bukkit.Material.BEDROCK, org.bukkit.Material.BARRIER, org.bukkit.Material.WATER, org.bukkit.Material.BUBBLE_COLUMN);
}
