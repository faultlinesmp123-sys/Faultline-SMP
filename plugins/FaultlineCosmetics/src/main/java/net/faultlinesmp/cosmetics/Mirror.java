package net.faultlinesmp.cosmetics;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import net.faultlinesmp.cosmetics.FaultlineCosmetics.Cosmetic;
import net.faultlinesmp.cosmetics.FaultlineCosmetics.Slot;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

/**
 * THE MIRROR: you can never see your own hat or body cosmetic (the game draws your own armour from your real slots), so a
 * copy of you (a MANNEQUIN with your skin, your armour and every cosmetic you wear) stands in front of you and slowly turns,
 * seen by you alone. It shows up by itself when you close a cosmetics menu after changing your outfit, or with
 * /cosmetics mirror. Click it (or walk away) to send it off.
 */
final class Mirror implements Listener {

    static final String TAG = "faultline_cosmetic_mirror";

    private final FaultlineCosmetics plugin;
    private final NamespacedKey key;
    private final Map<UUID, View> views = new HashMap<>();
    private final Set<UUID> changed = new HashSet<>();   // changed their outfit with a menu open: show the mirror on close

    private static final class View {
        Mannequin m; final List<ItemDisplay> parts = new ArrayList<>();
        Location at; float yaw; long until; String look = "";
    }

    Mirror(FaultlineCosmetics plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "mirror");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("mirror.enabled", true); }

    /** Something about their outfit changed: show it when they close the menu (or now, if nothing is open). */
    void outfitChanged(Player p) {
        if (!enabled() || !plugin.getConfig().getBoolean("mirror.on-change", true)) return;
        View v = views.get(p.getUniqueId());
        if (v != null) { dress(p, v); v.until = Math.max(v.until, now() + seconds()); return; }
        changed.add(p.getUniqueId());
        if ((p.getOpenInventory().getTopInventory() == null || p.getOpenInventory().getTopInventory().getType() == org.bukkit.event.inventory.InventoryType.CRAFTING))
            Bukkit.getScheduler().runTask(plugin, () -> { if (changed.remove(p.getUniqueId()) && p.isOnline()) show(p); });
    }

    private long seconds() { return Math.max(3, plugin.getConfig().getInt("mirror.seconds", 12)) * 1000L; }
    private static long now() { return System.currentTimeMillis(); }

    boolean showing(Player p) { return views.containsKey(p.getUniqueId()); }

    /** Puts a turning copy of the player in front of them. */
    boolean show(Player p) {
        if (!enabled()) return false;
        close(p.getUniqueId(), false);
        Location spot = spot(p);
        if (spot == null) { FaultlineCosmetics.msg(p, "&7No room for your mirror here. Step into the open and try again."); return false; }
        View v = new View();
        v.yaw = p.getLocation().getYaw() + 180;
        spot.setYaw(v.yaw); spot.setPitch(0);
        v.at = spot;
        try { v.m = (Mannequin) spot.getWorld().spawnEntity(spot, EntityType.MANNEQUIN, false); }
        catch (RuntimeException | LinkageError ex) {
            plugin.getLogger().warning("[Mirror] couldn't spawn a mannequin: " + ex);
            FaultlineCosmetics.msg(p, "&cThe mirror isn't working on this server version.");
            return false;
        }
        Mannequin m = v.m;
        m.addScoreboardTag(TAG);
        m.getPersistentDataContainer().set(key, PersistentDataType.STRING, p.getUniqueId().toString());
        q(() -> m.setVisibleByDefault(false));
        q(() -> m.setPersistent(false));
        q(() -> m.setGravity(false));
        q(() -> m.setSilent(true));
        q(() -> m.setImmovable(true));
        q(() -> m.setCollidable(false));
        q(() -> m.setInvulnerable(true));
        q(() -> m.setCanPickupItems(false));
        q(() -> m.setRemoveWhenFarAway(false));
        q(() -> m.setDescription(null));
        q(() -> m.customName(FaultlineCosmetics.text("&6✦ &fYour outfit &6✦")));
        q(() -> m.setCustomNameVisible(true));
        q(() -> m.setProfile(ResolvableProfile.resolvableProfile(p.getPlayerProfile())));
        q(() -> m.setMainHand(p.getMainHand()));
        for (EquipmentSlot s : EquipmentSlot.values()) q(() -> m.getEquipment().setDropChance(s, 0f));
        views.put(p.getUniqueId(), v);
        dress(p, v);
        p.showEntity(plugin, m);
        v.until = now() + seconds();
        p.playSound(spot, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.9f, 1.3f);
        p.spawnParticle(Particle.END_ROD, spot.clone().add(0, 1, 0), 20, 0.4, 0.9, 0.4, 0.01);
        p.sendActionBar(FaultlineCosmetics.text("&7This is what everyone sees. &8(click it to put it away)"));
        return true;
    }

    /** Dresses the copy: real armour where no cosmetic covers it, every cosmetic on top (the same items others are sent). */
    private void dress(Player p, View v) {
        EnumMap<Slot, Cosmetic> worn = plugin.worn(p.getUniqueId());
        boolean hidden = plugin.data(p.getUniqueId()).hidden;
        if (hidden) worn.clear();
        boolean bedrock = plugin.renderer.isBedrock(p);
        String look = worn + "|" + bedrock + "|" + Arrays.toString(p.getEquipment().getArmorContents());
        if (look.equals(v.look) && v.m != null) return;
        v.look = look;
        EntityEquipment eq = v.m.getEquipment();
        EntityEquipment pe = p.getEquipment();
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack real = pe.getItem(s);
            eq.setItem(s, real == null ? null : real.clone());
        }
        if (worn.containsKey(Slot.HAT)) eq.setItem(EquipmentSlot.HEAD, Renderer.fakeItem(worn.get(Slot.HAT)));
        if (worn.containsKey(Slot.BODY) && !Renderer.glider(pe.getItem(EquipmentSlot.CHEST)))
            eq.setItem(EquipmentSlot.CHEST, Renderer.fakeItem(worn.get(Slot.BODY)));
        for (ItemDisplay d : v.parts) d.remove();
        v.parts.clear();
        for (Slot s : new Slot[]{Slot.NECK, Slot.BACK}) {
            Cosmetic c = worn.get(s);
            if (c == null) continue;
            if (bedrock) { eq.setItem(s == Slot.NECK ? EquipmentSlot.LEGS : EquipmentSlot.FEET, Renderer.fakeItem(c)); continue; }
            ItemDisplay d = v.at.getWorld().spawn(base(v), ItemDisplay.class, e -> {
                ItemStack it = new ItemStack(Material.PAPER);
                ItemMeta im = it.getItemMeta();
                im.setItemModel(c.worn());
                it.setItemMeta(im);
                e.setItemStack(it);
                e.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                e.setBillboard(Display.Billboard.FIXED);
                e.setPersistent(false);
                e.setVisibleByDefault(false);
                e.addScoreboardTag(TAG);
                e.setTransformation(Renderer.pose(v.yaw, false, 1f));
            });
            p.showEntity(plugin, d);
            v.parts.add(d);
        }
    }

    private static Location base(View v) { Location l = v.at.clone(); l.setYaw(0); l.setPitch(0); return l; }

    /** 2.6 blocks in front, on the ground, with room for a body (else 1.8, else beside them). */
    private static Location spot(Player p) {
        Location eye = p.getLocation();
        org.bukkit.util.Vector dir = eye.getDirection().setY(0);
        if (dir.lengthSquared() < 1e-4) dir = new org.bukkit.util.Vector(0, 0, 1);
        dir.normalize();
        for (double dist : new double[]{2.6, 1.8, 3.2}) {
            Location at = eye.clone().add(dir.clone().multiply(dist));
            for (int dy = 1; dy >= -2; dy--) {
                Block feet = at.getWorld().getBlockAt(at.getBlockX(), eye.getBlockY() + dy, at.getBlockZ());
                if (open(feet) && open(feet.getRelative(0, 1, 0)) && feet.getRelative(0, -1, 0).getType().isSolid())
                    return new Location(at.getWorld(), at.getX(), feet.getY(), at.getZ());
            }
        }
        return null;
    }

    private static boolean open(Block b) { return !b.getType().isSolid() && !b.isLiquid(); }

    private void tick() {
        if (views.isEmpty()) return;
        long t = now();
        for (Iterator<Map.Entry<UUID, View>> it = views.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, View> e = it.next();
            Player p = Bukkit.getPlayer(e.getKey());
            View v = e.getValue();
            boolean gone = p == null || v.m == null || !v.m.isValid() || p.getWorld() != v.at.getWorld()
                    || p.getLocation().distanceSquared(v.at) > 14 * 14 || t > v.until;
            if (gone) { it.remove(); remove(v, p); continue; }
            v.yaw += plugin.getConfig().getDouble("mirror.spin-degrees-per-tick", 2.2);
            q(() -> v.m.setRotation(v.yaw, 0));
            q(() -> v.m.setBodyYaw(v.yaw));
            for (ItemDisplay d : v.parts) {
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(1);
                d.setTransformation(Renderer.pose(v.yaw, false, 1f));
            }
            if (Bukkit.getCurrentTick() % 10 == 0) dress(p, v);
        }
    }

    private void remove(View v, Player p) {
        if (v.m != null && v.m.isValid()) {
            if (p != null) p.spawnParticle(Particle.END_ROD, v.m.getLocation().add(0, 1, 0), 12, 0.3, 0.8, 0.3, 0.02);
            v.m.remove();
        }
        for (Entity d : v.parts) d.remove();
        v.parts.clear();
    }

    void close(UUID id, boolean sound) {
        View v = views.remove(id);
        if (v == null) return;
        Player p = Bukkit.getPlayer(id);
        remove(v, p);
        if (sound && p != null) p.playSound(p, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 0.6f, 1.4f);
    }

    void stop() {
        for (UUID id : new ArrayList<>(views.keySet())) close(id, false);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !changed.remove(p.getUniqueId())) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            // they opened another menu straight away (switching tabs): wait for that one to close
            if (!p.isOnline()) return;
            if ((p.getOpenInventory().getTopInventory() != null && p.getOpenInventory().getTopInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING)) { changed.add(p.getUniqueId()); return; }
            show(p);
        }, 2L);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (!e.getRightClicked().getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true);
        close(e.getPlayer().getUniqueId(), true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHurt(EntityDamageEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(TAG)) return;
        e.setCancelled(true);
        if (e instanceof org.bukkit.event.entity.EntityDamageByEntityEvent ee && ee.getDamager() instanceof Player p) close(p.getUniqueId(), true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { close(e.getPlayer().getUniqueId(), false); changed.remove(e.getPlayer().getUniqueId()); }

    @EventHandler
    public void onWorld(PlayerChangedWorldEvent e) { close(e.getPlayer().getUniqueId(), false); }

    /** Leftovers from a crash or a reload: a mirror nobody owns. */
    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity x : e.getEntities()) if (x.getScoreboardTags().contains(TAG) && !owned(x)) x.remove();
    }

    private boolean owned(Entity x) {
        for (View v : views.values()) if (v.m == x || v.parts.contains(x)) return true;
        return false;
    }

    private static void q(Runnable r) { try { r.run(); } catch (RuntimeException | LinkageError ignored) { } }
}
