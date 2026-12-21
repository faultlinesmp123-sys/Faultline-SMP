package net.faultlinesmp.items;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;

/**
 * The winter bosses' gear (Items 2.0, config winter-gear:).
 * BOSS ENCHANTS (books: Enchants.DEFS / DROPS):
 *  HUNGRY I-II (helmets, chestplates): a chance that food, potions and thrown pearls, snowballs, eggs, wind charges and
 *    splash potions aren't used up (3% a level on each piece, both pieces add, at most `hungry.max-chance` 12%; pearls and
 *    wind charges count half; never enchanted golden apples or totems).
 *  DISABLE I-II (swords, axes, bows): a charged hit / full-draw arrow on a PLAYER has 7% a level to lock their ender
 *    pearls and wind charges for 3 / 4 s (at most once every 12 s on the same player).
 *  DRAGON I-II (swords, axes, bows, spears, crossbows): 4% a level to leave a pool of dragon's breath under what you hit:
 *    3 pulses of 3 magic damage over 2 s, to everything but you (at most once every 12 s per attacker).
 * ACCESSORIES:
 *  KRAMPUS' TOOTH: killing a player = you eat them: full food and saturation, Saturation for 6 s.
 *  SANTA'S HAT: no fall damage, you don't sink in powder snow (or freeze in it), and a cookie works like a golden apple
 *    (Regeneration II 5 s + Absorption I 2 min) once every 12 s (not while the golden apple cooldown runs).
 *  DRAGON'S WILL: endless Strength II, and your hits slow (Slowness I 1.5 s, once every 3 s on the same target).
 */
final class WinterGear implements Listener {

    enum Piece {
        TOOTH("krampus_tooth", "krampustooth", "minecraft:bone", ChatColor.DARK_RED, "Krampus' Tooth",
                "Kill a player and you eat them:", "full food and saturation for a while."),
        SANTA_HAT("santa_hat", "santahat", "minecraft:red_wool", ChatColor.RED, "Santa's Hat",
                "No fall damage. You don't sink in powder snow.", "Cookies work like golden apples (12 s cooldown)."),
        DRAGONS_WILL("dragons_will", "dragonswill", "minecraft:dragon_breath", ChatColor.DARK_PURPLE, "Dragon's Will",
                "Strength II, always.", "Your hits slow what they hit.");

        final String id, command, model, name;
        final ChatColor color;
        final String[] lore;
        Piece(String id, String command, String model, ChatColor color, String name, String... lore) {
            this.id = id; this.command = command; this.model = model; this.color = color; this.name = name; this.lore = lore;
        }
    }

    private final FaultlineItems plugin;
    private final Random random = new Random();
    final Map<Piece, NamespacedKey> keys = new EnumMap<>(Piece.class);
    private final NamespacedKey shotKey;
    private final Map<UUID, Long> disableReady = new HashMap<>(), dragonReady = new HashMap<>(), slowReady = new HashMap<>(), cookieReady = new HashMap<>();
    private final Set<UUID> strong = new HashSet<>(), fakeBoots = new HashSet<>();

    WinterGear(FaultlineItems plugin) {
        this.plugin = plugin;
        for (Piece p : Piece.values()) keys.put(p, new NamespacedKey(plugin, p.id));
        shotKey = new NamespacedKey(plugin, "winter_ench");
        Bukkit.getScheduler().runTaskTimer(plugin, this::second, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::snowTick, 5L, 5L);
    }

    double cfg(String path, double def) { return plugin.getConfig().getDouble("winter-gear." + path, def); }

    ItemStack item(Piece p) {
        ItemStack it = FaultlineItems.NewAccessoryItems.make(plugin, Material.PAPER, p.color + "" + ChatColor.BOLD + p.name, keys.get(p),
                Arrays.stream(p.lore).map(l -> ChatColor.GRAY + l).toArray(String[]::new));
        ItemMeta m = it.getItemMeta();
        m.setItemModel(NamespacedKey.fromString(p.model));
        it.setItemMeta(m);
        return it;
    }

    boolean wears(Player p, Piece piece) {
        try { return plugin.getAccessoryManager().hasEquipped(p, keys.get(piece)); } catch (RuntimeException e) { return false; }
    }

    // ---------------------------------------------------------------- HUNGRY

    private double hungryChance(Player p) {
        Enchants en = plugin.enchants;
        if (en == null) return 0;
        int lvl = en.level(p.getInventory().getHelmet(), "hungry") + en.level(p.getInventory().getChestplate(), "hungry");
        if (lvl <= 0) return 0;
        return Math.min(cfg("hungry.max-chance", 0.12), cfg("hungry.chance-per-level", 0.03) * lvl);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        ItemStack used = e.getItem();
        Material m = used.getType();
        // Santa's Hat: a cookie is a golden apple
        if (m == Material.COOKIE && wears(p, Piece.SANTA_HAT)) {
            long now = System.currentTimeMillis();
            if (now >= cookieReady.getOrDefault(p.getUniqueId(), 0L) && !p.hasCooldown(Material.GOLDEN_APPLE)) {
                cookieReady.put(p.getUniqueId(), now + (long) (cfg("santa-hat.cookie-cooldown-seconds", 12) * 1000));
                Bukkit.getScheduler().runTask(plugin, () -> {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, 0));
                    p.setCooldown(Material.COOKIE, (int) (cfg("santa-hat.cookie-cooldown-seconds", 12) * 20));
                });
                p.getWorld().playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 0.6f, 2f);
            }
        }
        if (m == Material.ENCHANTED_GOLDEN_APPLE || m == Material.TOTEM_OF_UNDYING || p.getGameMode() == GameMode.CREATIVE) return;
        double c = hungryChance(p);
        if (c <= 0 || random.nextDouble() >= c) return;
        ItemStack back = used.clone();
        back.setAmount(1);
        boolean potion = m == Material.POTION;
        Bukkit.getScheduler().runTask(plugin, () -> {
            WinterBosses.give(p, back);
            if (potion) p.getInventory().removeItem(new ItemStack(Material.GLASS_BOTTLE, 1));
            p.sendActionBar(net.kyori.adventure.text.Component.text("Hungry: it wasn't used up", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onThrow(ProjectileLaunchEvent e) {
        if (!(e.getEntity().getShooter() instanceof Player p)) return;
        Projectile pr = e.getEntity();
        // tag arrows / bolts from bows and crossbows with Disable / Dragon
        if (pr instanceof AbstractArrow) {
            ItemStack bow = p.getInventory().getItemInMainHand();
            if (bow.getType() != Material.BOW && bow.getType() != Material.CROSSBOW) bow = p.getInventory().getItemInOffHand();
            if (bow.getType() == Material.BOW || bow.getType() == Material.CROSSBOW) {
                Map<String, Integer> en = plugin.enchants == null ? Map.of() : plugin.enchants.read(bow, false);
                int dis = bow.getType() == Material.BOW ? en.getOrDefault("disable", 0) : 0, dra = en.getOrDefault("dragon", 0);
                if (dis > 0 || dra > 0) pr.getPersistentDataContainer().set(shotKey, PersistentDataType.STRING, dis + ";" + dra);
            }
            return;
        }
        if (p.getGameMode() == GameMode.CREATIVE) return;
        Material m;
        if (pr instanceof EnderPearl) m = Material.ENDER_PEARL;
        else if (pr instanceof Snowball) m = Material.SNOWBALL;
        else if (pr instanceof Egg) m = Material.EGG;
        else if (pr instanceof WindCharge) m = Material.WIND_CHARGE;
        else if (pr instanceof ThrownPotion tp) m = tp.getItem().getType();
        else return;
        double c = hungryChance(p);
        if (m == Material.ENDER_PEARL || m == Material.WIND_CHARGE) c *= 0.5;
        if (c <= 0 || random.nextDouble() >= c) return;
        ItemStack back = pr instanceof ThrownPotion tp ? tp.getItem().clone() : new ItemStack(m);
        back.setAmount(1);
        Bukkit.getScheduler().runTask(plugin, () -> {
            WinterBosses.give(p, back);
            p.sendActionBar(net.kyori.adventure.text.Component.text("Hungry: it wasn't used up", net.kyori.adventure.text.format.NamedTextColor.GOLD));
        });
    }

    // ---------------------------------------------------------------- DISABLE / DRAGON / DRAGON'S WILL on hit

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim) || victim instanceof ArmorStand) return;
        Player p = null;
        int dis = 0, dra = 0;
        boolean charged = false;
        if (e.getDamager() instanceof Player pl && e.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            p = pl;
            ItemStack hand = pl.getInventory().getItemInMainHand();
            String n = hand.getType().name();
            if (plugin.enchants != null && (n.endsWith("_SWORD") || n.endsWith("_AXE") || n.endsWith("_SPEAR"))) {
                Map<String, Integer> en = plugin.enchants.read(hand, false);
                dis = n.endsWith("_SPEAR") ? 0 : en.getOrDefault("disable", 0);
                dra = en.getOrDefault("dragon", 0);
            }
            charged = pl.getAttackCooldown() >= 0.9f;
        } else if (e.getDamager() instanceof AbstractArrow a && a.getShooter() instanceof Player pl) {
            p = pl;
            String d = a.getPersistentDataContainer().get(shotKey, PersistentDataType.STRING);
            if (d != null) {
                String[] s = d.split(";");
                try { dis = Integer.parseInt(s[0]); dra = Integer.parseInt(s[1]); } catch (RuntimeException ignored) { }
            }
            charged = a.isCritical() || !(a instanceof Arrow) || a.getVelocity().length() > 2.2;
        }
        if (p == null || p == victim) return;
        long now = System.currentTimeMillis();
        // Dragon's Will: hits slow
        if (wears(p, Piece.DRAGONS_WILL) && now >= slowReady.getOrDefault(victim.getUniqueId(), 0L)) {
            slowReady.put(victim.getUniqueId(), now + (long) (cfg("dragons-will.slow-cooldown-seconds", 3) * 1000));
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (cfg("dragons-will.slow-seconds", 1.5) * 20), 0));
        }
        if (!charged) return;
        if (dis > 0 && victim instanceof Player vp && now >= disableReady.getOrDefault(vp.getUniqueId(), 0L)
                && random.nextDouble() < cfg("disable.chance-per-level", 0.07) * dis) {
            disableReady.put(vp.getUniqueId(), now + (long) (cfg("disable.cooldown-seconds", 12) * 1000));
            int ticks = (int) ((cfg("disable.seconds", 2) + dis) * 20);
            vp.setCooldown(Material.ENDER_PEARL, Math.max(vp.getCooldown(Material.ENDER_PEARL), ticks));
            vp.setCooldown(Material.WIND_CHARGE, Math.max(vp.getCooldown(Material.WIND_CHARGE), ticks));
            vp.sendActionBar(net.kyori.adventure.text.Component.text("Your pearls and wind charges are DISABLED", net.kyori.adventure.text.format.NamedTextColor.RED));
            vp.getWorld().playSound(vp.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 1, 1.6f);
            vp.getWorld().spawnParticle(Particle.SMOKE, vp.getLocation().add(0, 1, 0), 20, 0.3, 0.5, 0.3, 0.02);
        }
        if (dra > 0 && now >= dragonReady.getOrDefault(p.getUniqueId(), 0L) && random.nextDouble() < cfg("dragon.chance-per-level", 0.04) * dra) {
            dragonReady.put(p.getUniqueId(), now + (long) (cfg("dragon.cooldown-seconds", 12) * 1000));
            breath(p, victim.getLocation(), cfg("dragon.damage", 3), (int) cfg("dragon.pulses", 3));
        }
    }

    private void breath(Player owner, Location at, double dmg, int pulses) {
        World w = at.getWorld();
        Location c = at.clone();
        w.playSound(c, Sound.ENTITY_ENDER_DRAGON_SHOOT, 1, 1.2f);
        for (int i = 0; i <= pulses * 15; i += 3) {
            int step = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                try { w.spawnParticle(Particle.DRAGON_BREATH, c.clone().add(0, 0.2, 0), 14, 1.0, 0.1, 1.0, 0.01, 1.0f); }
                catch (RuntimeException ex) { w.spawnParticle(Particle.PORTAL, c, 14, 1, 0.1, 1, 0.2); }
                if (step % 15 == 0 && step > 0) {
                    for (Entity e : w.getNearbyEntities(c, 2, 1.5, 2)) {
                        if (!(e instanceof LivingEntity le) || e == owner || e instanceof ArmorStand || le.isDead()) continue;
                        if (le.getLocation().distanceSquared(c) > 2.2 * 2.2) continue;
                        if (le instanceof Player pl && (pl.getGameMode() == GameMode.CREATIVE || pl.getGameMode() == GameMode.SPECTATOR)) continue;
                        le.damage(dmg, owner);
                        le.setNoDamageTicks(0);
                    }
                }
            }, i);
        }
    }

    // ---------------------------------------------------------------- KRAMPUS' TOOTH

    @EventHandler(priority = EventPriority.MONITOR)
    public void onKill(PlayerDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k == null || k == e.getEntity() || !wears(k, Piece.TOOTH)) return;
        k.setFoodLevel(20);
        k.setSaturation(20);
        k.addPotionEffect(new PotionEffect(PotionEffectType.SATURATION, (int) (cfg("krampus-tooth.seconds", 6) * 20), 0));
        k.getWorld().playSound(k.getLocation(), Sound.ENTITY_PLAYER_BURP, 1, 0.6f);
        k.getWorld().spawnParticle(Particle.BLOCK, e.getEntity().getLocation().add(0, 1, 0), 30, 0.4, 0.6, 0.4, 0, Material.REDSTONE_BLOCK.createBlockData());
        k.sendActionBar(net.kyori.adventure.text.Component.text("Krampus' Tooth: you ate them.", net.kyori.adventure.text.format.NamedTextColor.DARK_RED));
    }

    // ---------------------------------------------------------------- SANTA'S HAT

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL || !(e.getEntity() instanceof Player p)) return;
        if (wears(p, Piece.SANTA_HAT)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFreeze(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FREEZE && e.getEntity() instanceof Player p && wears(p, Piece.SANTA_HAT)
                && p.getLocation().getBlock().getType() == Material.POWDER_SNOW) e.setCancelled(true);
    }

    /** Near powder snow a hat wearer sees leather boots on their own feet: the game lets leather boots walk on it. */
    private void snowTick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean near = false;
            if (p.getGameMode() != GameMode.SPECTATOR && wears(p, Piece.SANTA_HAT)) {
                Location l = p.getLocation();
                outer:
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
                    if (l.clone().add(dx, dy, dz).getBlock().getType() == Material.POWDER_SNOW) { near = true; break outer; }
            }
            ItemStack boots = p.getInventory().getBoots();
            boolean leather = boots != null && boots.getType() == Material.LEATHER_BOOTS;
            if (near && !leather) {
                p.sendEquipmentChange(p, EquipmentSlot.FEET, new ItemStack(Material.LEATHER_BOOTS));
                fakeBoots.add(p.getUniqueId());
                if (p.getFreezeTicks() > 0) p.setFreezeTicks(0);
                if (p.getLocation().getBlock().getType() == Material.POWDER_SNOW && !p.isSneaking() && p.getVelocity().getY() < 0)
                    Safe.vel(p, p.getVelocity().setY(0.05));
            } else if (fakeBoots.remove(p.getUniqueId())) {
                p.sendEquipmentChange(p, EquipmentSlot.FEET, boots == null ? new ItemStack(Material.AIR) : boots);
            }
        }
    }

    // ---------------------------------------------------------------- DRAGON'S WILL: Strength II

    private void second() {
        int lvl = (int) cfg("dragons-will.strength-level", 2) - 1;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean w = lvl >= 0 && wears(p, Piece.DRAGONS_WILL);
            PotionEffect cur = p.getPotionEffect(PotionEffectType.STRENGTH);
            if (w) {
                if (cur == null || (cur.getAmplifier() < lvl) || (cur.getAmplifier() == lvl && !cur.isInfinite() && cur.getDuration() < 200)) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, lvl, true, false, true));
                }
                strong.add(p.getUniqueId());
            } else if (strong.remove(p.getUniqueId()) && cur != null && cur.isInfinite() && cur.isAmbient()) {
                p.removePotionEffect(PotionEffectType.STRENGTH);
            }
        }
        long now = System.currentTimeMillis();
        if (slowReady.size() > 400) slowReady.values().removeIf(t -> t < now);
        if (disableReady.size() > 400) disableReady.values().removeIf(t -> t < now);
    }

    @EventHandler public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        fakeBoots.remove(id);
        dragonReady.remove(id);
        cookieReady.remove(id);
    }

    void shutdown() {
        for (UUID id : strong) {
            Player p = Bukkit.getPlayer(id);
            PotionEffect cur = p == null ? null : p.getPotionEffect(PotionEffectType.STRENGTH);
            if (cur != null && cur.isInfinite() && cur.isAmbient()) p.removePotionEffect(PotionEffectType.STRENGTH);
        }
        strong.clear();
    }
}
