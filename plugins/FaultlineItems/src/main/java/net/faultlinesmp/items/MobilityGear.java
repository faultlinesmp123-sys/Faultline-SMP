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
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.*;

/**
 * MOBILITY (config mobility:): eleven movement accessories, worn in /accessories, and ONE stacking rule for all of them.
 *
 *  Sprinter's Anklet    +7% speed while sprinting
 *  Leaper's Band        jump +12%, 1 more block of safe fall
 *  Zephyr Feather       a second jump in mid-air (8 s cooldown; Breezes 3%)
 *  Blink Sash           double-tap sneak = a dash where you look (10 s)
 *  Wallrunner's Grips   sprint along a wall in the air to run on it (1.2 s), jump off it
 *  Featherweight Cloak  hold sneak while falling = drift down slowly (no fall damage after)
 *  Tidal Fins           swim much faster
 *  Stepper's Charm      walk up full blocks
 *  Pathfinder's Charm   soul sand, mud, honey and powder snow don't slow you
 *  Skyward Charm        elytra rocket boosts last 40% longer
 *  Rider's Spurs        your mount runs 15% faster
 *
 * BALANCE: every accessory's speed bonus together (these + the Harpy Ring, Frost Flare, Shield of the Ocean, the Ranger's
 * Oath) is capped at mobility.speed-cap 0.15, every accessory's jump bonus at jump-cap 0.15 (Goat Hoof counts), step height at
 * one block; in combat (PvP tag) the active ones (double jump, dash, wall run) have their cooldowns doubled.
 */
final class MobilityGear implements Listener {

    enum Piece {
        ANKLET("sprinters_anklet", "anklet", Material.RABBIT_HIDE, ChatColor.YELLOW, "Sprinter's Anklet", "+7% speed while sprinting."),
        LEAPER("leapers_band", "leaper", Material.SLIME_BALL, ChatColor.GREEN, "Leaper's Band", "Jump 12% higher, and fall", "1 more block safely."),
        ZEPHYR("zephyr_feather", "zephyr", Material.FEATHER, ChatColor.AQUA, "Zephyr Feather", "Press jump in mid-air to", "jump again (8 s cooldown)."),
        SASH("blink_sash", "sash", Material.PHANTOM_MEMBRANE, ChatColor.LIGHT_PURPLE, "Blink Sash", "Double-tap sneak to dash", "where you look (10 s cooldown)."),
        GRIPS("wallrunner_grips", "grips", Material.LEATHER, ChatColor.GOLD, "Wallrunner's Grips", "Sprint along a wall in the air", "to run on it; jump to kick off."),
        CLOAK("featherweight_cloak", "cloak", Material.WHITE_WOOL, ChatColor.WHITE, "Featherweight Cloak", "Hold sneak while falling", "to drift down slowly."),
        FINS("tidal_fins", "fins", Material.PRISMARINE_SHARD, ChatColor.DARK_AQUA, "Tidal Fins", "Swim much faster."),
        STEPPER("steppers_charm", "stepper", Material.QUARTZ, ChatColor.WHITE, "Stepper's Charm", "Walk up full blocks", "without jumping."),
        PATHFINDER("pathfinders_charm", "pathfinder", Material.BROWN_DYE, ChatColor.DARK_GREEN, "Pathfinder's Charm", "Soul sand, mud, honey and", "powder snow don't slow you."),
        SKYWARD("skyward_charm", "skyward", Material.GUNPOWDER, ChatColor.BLUE, "Skyward Charm", "Elytra rocket boosts", "last 40% longer."),
        SPURS("riders_spurs", "spurs", Material.GOLD_NUGGET, ChatColor.GOLD, "Rider's Spurs", "Your mount runs 15% faster.");

        final String id, command, name;
        final Material base;
        final ChatColor color;
        final String[] lore;
        Piece(String id, String command, Material base, ChatColor color, String name, String... lore) {
            this.id = id; this.command = command; this.base = base; this.color = color; this.name = name; this.lore = lore;
        }
    }

    /** Every accessory speed modifier the cap counts (all MULTIPLY_SCALAR_1). */
    static final Set<String> SPEED_KEYS = Set.of("frost_flare_speed", "harpy_ring_speed", "shield_ocean_speed", "ranger_oath_speed", "mobility_anklet");
    static final Set<String> JUMP_KEYS = Set.of("goat_hoof_jump", "mobility_leaper");
    static final Set<String> STEP_KEYS = Set.of("mountain_step", "mobility_stepper");

    private final FaultlineItems plugin;
    private final Map<Piece, NamespacedKey> keys = new EnumMap<>(Piece.class);
    private final NamespacedKey waterSwim, waterCap, waterSpeed;
    private final NamespacedKey ankletMod, leaperMod, leaperFall, finsMod, stepMod, pathMod, spurMod, speedCap, jumpCap, stepCap;
    private final Random random = new Random();

    private final Map<UUID, Long> jumpReady = new HashMap<>(), dashReady = new HashMap<>(), lastSneak = new HashMap<>();
    private final Set<UUID> airJumped = new HashSet<>(), jumpHeld = new HashSet<>(), drifting = new HashSet<>();
    private final Map<UUID, Integer> wallTicks = new HashMap<>();
    private final Map<UUID, UUID> spurred = new HashMap<>(); // rider -> mount carrying our modifier

    MobilityGear(FaultlineItems plugin) {
        this.plugin = plugin;
        for (Piece p : Piece.values()) keys.put(p, new NamespacedKey(plugin, p.id));
        ankletMod = k("mobility_anklet"); leaperMod = k("mobility_leaper"); leaperFall = k("mobility_leaper_fall");
        finsMod = k("mobility_fins"); stepMod = k("mobility_stepper"); pathMod = k("mobility_pathfinder"); spurMod = k("mobility_spurs");
        speedCap = k("mobility_speed_cap"); waterSwim = k("mobility_water_swim"); waterCap = k("mobility_water_cap"); waterSpeed = k("mobility_water_speed"); jumpCap = k("mobility_jump_cap"); stepCap = k("mobility_step_cap");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::slow, 10L, 10L);
        recipes();
    }

    private NamespacedKey k(String s) { return new NamespacedKey(plugin, s); }

    NamespacedKey key(Piece p) { return keys.get(p); }

    ItemStack item(Piece p) {
        String[] lore = new String[p.lore.length];
        for (int i = 0; i < p.lore.length; i++) lore[i] = ChatColor.GREEN + p.lore[i];
        ItemStack it = FaultlineItems.NewAccessoryItems.make(plugin, p.base, p.color + "" + ChatColor.BOLD + p.name, key(p), lore);
        ItemMeta im = it.getItemMeta();
        im.setItemModel(model(p));
        it.setItemMeta(im);
        return it;
    }

    /** Our own icon once the pack players download has it, else the base item's vanilla look. */
    private NamespacedKey model(Piece p) {
        Boolean has = plugin.packHas("assets/faultline/items/" + p.id + ".json");
        return Boolean.TRUE.equals(has) ? new NamespacedKey("faultline", p.id) : p.base.getKey();
    }

    /** Old copies (vanilla look) get our icon once the pack has it: join, every 10 s. */
    private void remodel(Player pl) {
        for (ItemStack it : pl.getInventory().getContents()) {
            if (it == null || !it.hasItemMeta()) continue;
            for (Piece p : Piece.values()) {
                if (!it.getPersistentDataContainer().has(key(p))) continue;
                NamespacedKey want = model(p);
                ItemMeta im = it.getItemMeta();
                if (!want.equals(im.getItemModel())) { im.setItemModel(want); it.setItemMeta(im); }
                break;
            }
        }
    }

    boolean wearing(Player p, Piece piece) { return plugin.getAccessoryManager().hasEquipped(p, key(piece)); }

    private double cfg(String path, double def) { return plugin.getConfig().getDouble("mobility." + path, def); }

    /** The water buff (2.0): a server config still holding an old default reads the new value. */
    private double w(String path, double now, double... olds) {
        double v = plugin.getConfig().getDouble(path, now);
        for (double o : olds) if (Math.abs(v - o) < 1e-9) return now;
        return v;
    }

    private boolean active(Player p) {
        return p.getGameMode() != GameMode.SPECTATOR && !p.isFlying() && !p.isInsideVehicle()
                && !p.isGliding() && !p.isDead();
    }

    private boolean combat(Player p) {
        try { return plugin.riptideLock != null && plugin.riptideLock.inCombat(p); } catch (RuntimeException e) { return false; }
    }

    private long cooldown(Player p, double seconds) {
        return System.currentTimeMillis() + (long) (seconds * 1000 * (combat(p) ? cfg("combat-cooldown-multiplier", 2.0) : 1));
    }

    // ---------------------------------------------------------------- recipes + drops

    private void recipes() {
        add("sprinters_anklet", Piece.ANKLET, new String[]{"SLS", "LRL", "SLS"}, 'S', Material.SUGAR, 'L', Material.LEATHER, 'R', Material.RABBIT_FOOT);
        add("leapers_band", Piece.LEAPER, new String[]{"GSG", "SRS", "GSG"}, 'G', Material.GOLD_INGOT, 'S', Material.SLIME_BLOCK, 'R', Material.RABBIT_FOOT);
        add("blink_sash", Piece.SASH, new String[]{"PWP", "WEW", "PWP"}, 'P', Material.PHANTOM_MEMBRANE, 'W', Material.WIND_CHARGE, 'E', Material.ENDER_EYE);
        add("wallrunner_grips", Piece.GRIPS, new String[]{"LIL", "SDS", "LIL"}, 'L', Material.LEATHER, 'I', Material.IRON_INGOT, 'S', Material.SLIME_BALL, 'D', Material.DIAMOND);
        add("featherweight_cloak", Piece.CLOAK, new String[]{"PFP", "PWP", "PFP"}, 'P', Material.PHANTOM_MEMBRANE, 'F', Material.FEATHER, 'W', Material.WHITE_WOOL);
        add("tidal_fins", Piece.FINS, new String[]{"PNP", "SHS", "PNP"}, 'P', Material.PRISMARINE_SHARD, 'N', Material.NAUTILUS_SHELL, 'S', Material.PRISMARINE_CRYSTALS, 'H', Material.HEART_OF_THE_SEA);
        add("steppers_charm", Piece.STEPPER, new String[]{"QSQ", "SGS", "QSQ"}, 'Q', Material.QUARTZ, 'S', Material.STONE_BRICK_STAIRS, 'G', Material.GOLD_BLOCK);
        add("pathfinders_charm", Piece.PATHFINDER, new String[]{"SLS", "HCH", "SLS"}, 'S', Material.SOUL_SAND, 'L', Material.LEATHER, 'H', Material.HONEYCOMB, 'C', Material.COMPASS);
        add("skyward_charm", Piece.SKYWARD, new String[]{"GPG", "PFP", "GPG"}, 'G', Material.GUNPOWDER, 'P', Material.PHANTOM_MEMBRANE, 'F', Material.FIREWORK_ROCKET);
        add("riders_spurs", Piece.SPURS, new String[]{"G G", "ISI", " G "}, 'G', Material.GOLD_INGOT, 'I', Material.IRON_INGOT, 'S', Material.SADDLE);
    }

    private void add(String key, Piece p, String[] shape, Object... ing) {
        try {
            NamespacedKey k = new NamespacedKey(plugin, key + "_recipe");
            Bukkit.removeRecipe(k);
            ShapedRecipe r = new ShapedRecipe(k, item(p));
            r.shape(shape);
            for (int i = 0; i < ing.length; i += 2) r.setIngredient((Character) ing[i], (Material) ing[i + 1]);
            Bukkit.addRecipe(r);
        } catch (RuntimeException e) { plugin.getLogger().warning("Mobility recipe " + key + ": " + e.getMessage()); }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onKill(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        if (v.getKiller() == null || v instanceof Player || TrackerGear.farmed(v, false)) return;
        double chance = switch (v.getType()) {
            case BREEZE -> cfg("zephyr-breeze-chance", 0.03);
            case DROWNED -> cfg("fins-drowned-chance", 0.005);
            default -> 0;
        };
        Piece p = v.getType() == org.bukkit.entity.EntityType.BREEZE ? Piece.ZEPHYR : Piece.FINS;
        if (chance > 0 && random.nextDouble() < chance * plugin.eventDropMultiplier()) e.getDrops().add(item(p));
    }

    // ---------------------------------------------------------------- attributes (every 10 ticks) + the caps

    private int slowCount;

    /** Lag pass: players wearing a per-tick piece (Grips, Zephyr, Cloak), refreshed every 10 ticks; tick() skips everyone else. */
    private final Set<UUID> tickers = new HashSet<>();

    private void slow() {
        boolean remodel = slowCount++ % 20 == 0;
        tickers.clear();
        for (Player p : Bukkit.getOnlinePlayers()) {
            try { slowOne(p, remodel); } catch (Throwable t) { lastError = p.getName() + ": " + t; if (errLogged++ < 5) plugin.getLogger().warning("[Mobility] " + lastError); }
        }
    }

    /** The last error the accessory loops hit (shown by /accessories check), so a silent failure can be seen. */
    String lastError;
    private int errLogged;

    /** For /accessories check: which mobility pieces count as worn, and why the active ones may be off. */
    java.util.List<String> report(Player p) {
        java.util.List<String> out = new ArrayList<>();
        for (Piece pc : Piece.values()) if (wearing(p, pc)) out.add(pc.name);
        if (!out.isEmpty() && !active(p)) out.add("(off right now: flying, riding, gliding or spectating)");
        return out;
    }

    private void slowOne(Player p, boolean remodel) {
        {
            if (wearing(p, Piece.GRIPS) || wearing(p, Piece.ZEPHYR) || wearing(p, Piece.CLOAK)) tickers.add(p.getUniqueId());
            if (remodel) { try { remodel(p); } catch (RuntimeException ignored) { } }
            boolean run = wearing(p, Piece.ANKLET) && p.isSprinting();
            mod(p, Attribute.MOVEMENT_SPEED, ankletMod, run ? cfg("anklet-speed", 0.07) : 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            boolean leap = wearing(p, Piece.LEAPER);
            mod(p, Attribute.JUMP_STRENGTH, leaperMod, leap ? cfg("leaper-jump", 0.12) : 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            mod(p, Attribute.SAFE_FALL_DISTANCE, leaperFall, leap ? cfg("leaper-safe-fall", 1) : 0, AttributeModifier.Operation.ADD_NUMBER);
            mod(p, Attribute.WATER_MOVEMENT_EFFICIENCY, finsMod, wearing(p, Piece.FINS) ? w("mobility.fins-water-efficiency", 0.22, 0.45, 0.1) : 0, AttributeModifier.Operation.ADD_NUMBER);
            mod(p, Attribute.STEP_HEIGHT, stepMod, wearing(p, Piece.STEPPER) ? cfg("stepper-step", 0.5) : 0, AttributeModifier.Operation.ADD_NUMBER);
            mod(p, Attribute.MOVEMENT_EFFICIENCY, pathMod, wearing(p, Piece.PATHFINDER) ? 1.0 : 0, AttributeModifier.Operation.ADD_NUMBER);
            caps(p);
            water(p);
            spurs(p);
        }
    }

    /** Water speed nerf (water-speed: config): Diving Gear / Tidecaller no longer give Dolphin's Grace, every swim bonus of ours
     *  adds up to at most water-speed.efficiency-cap, and in water our MOVEMENT_SPEED bonuses (abilities, accessories) are cancelled. */
    private void water(Player p) {
        boolean on = plugin.getConfig().getBoolean("water-speed.enabled", true);
        double swim = 0;
        if (on) {
            try { if (plugin.getDivingGear() != null && plugin.getDivingGear().swimmer(p)) swim += w("water-speed.diving-gear", 0.12, 0.06); } catch (RuntimeException ignored) { }
            try { if (plugin.enchants != null && plugin.enchants.level(p.getInventory().getBoots(), "tidecaller") > 0) swim += w("water-speed.tidecaller", 0.06, 0.12); } catch (RuntimeException ignored) { }
        }
        mod(p, Attribute.WATER_MOVEMENT_EFFICIENCY, waterSwim, swim, AttributeModifier.Operation.ADD_NUMBER);
        AttributeInstance eff = p.getAttribute(Attribute.WATER_MOVEMENT_EFFICIENCY);
        double ours = 0;
        if (eff != null) for (AttributeModifier m : eff.getModifiers())
            if (m.getKey().getNamespace().equals(waterCap.getNamespace()) && !m.getKey().equals(waterCap) && m.getAmount() > 0) ours += m.getAmount();
        double max = w("water-speed.efficiency-cap", 0.3, 0.12);
        mod(p, Attribute.WATER_MOVEMENT_EFFICIENCY, waterCap, on && ours > max + 1e-9 ? -(ours - max) : 0, AttributeModifier.Operation.ADD_NUMBER);
        double bonus = 0;
        boolean wet = on && (p.isInWater() || p.isSwimming());
        AttributeInstance sp = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (wet && sp != null) for (AttributeModifier m : sp.getModifiers())
            if (m.getKey().getNamespace().equals(waterSpeed.getNamespace()) && !m.getKey().equals(waterSpeed)
                    && m.getOperation() == AttributeModifier.Operation.MULTIPLY_SCALAR_1) bonus += m.getAmount();
        double keep = w("water-speed.land-speed-kept", 0.35, 0);
        mod(p, Attribute.MOVEMENT_SPEED, waterSpeed, bonus > 1e-9 ? -bonus * (1 - keep) : 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
    }

    /** One rule for every accessory: the bonuses add up to at most the cap (an extra negative modifier takes the rest off). */
    private void caps(Player p) {
        cap(p, Attribute.MOVEMENT_SPEED, SPEED_KEYS, speedCap, cfg("speed-cap", 0.15), AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        cap(p, Attribute.JUMP_STRENGTH, JUMP_KEYS, jumpCap, cfg("jump-cap", 0.15), AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        cap(p, Attribute.STEP_HEIGHT, STEP_KEYS, stepCap, cfg("step-cap", 0.5), AttributeModifier.Operation.ADD_NUMBER);
    }

    private void cap(Player p, Attribute a, Set<String> counted, NamespacedKey capKey, double max, AttributeModifier.Operation op) {
        AttributeInstance in = p.getAttribute(a);
        if (in == null) return;
        double sum = 0;
        for (AttributeModifier m : in.getModifiers())
            if (m.getKey().getNamespace().equals(capKey.getNamespace()) && counted.contains(m.getKey().getKey()) && m.getAmount() > 0) sum += m.getAmount();
        mod(p, a, capKey, sum > max + 1e-9 ? -(sum - max) : 0, op);
    }

    private void mod(Player p, Attribute a, NamespacedKey key, double amount, AttributeModifier.Operation op) {
        AttributeInstance in = p.getAttribute(a);
        if (in == null) return;
        AttributeModifier have = null;
        for (AttributeModifier m : in.getModifiers()) if (m.getKey().equals(key)) have = m;
        if (have != null && Math.abs(have.getAmount() - amount) < 1e-9 && have.getOperation() == op) return;
        if (have != null) in.removeModifier(have);
        if (amount != 0) in.addModifier(new AttributeModifier(key, amount, op, EquipmentSlotGroup.ANY));
    }

    /** Rider's Spurs: the mount under you carries a speed modifier while you ride it. */
    private void spurs(Player p) {
        Entity v = p.getVehicle();
        UUID had = spurred.get(p.getUniqueId());
        boolean want = v instanceof AbstractHorse || v instanceof org.bukkit.entity.Pig || v instanceof org.bukkit.entity.Strider || v instanceof org.bukkit.entity.Camel;
        want &= wearing(p, Piece.SPURS);
        if (had != null && (!want || !had.equals(v.getUniqueId()))) {
            Entity old = Bukkit.getEntity(had);
            if (old instanceof LivingEntity le) unspur(le);
            spurred.remove(p.getUniqueId());
        }
        if (want && v instanceof LivingEntity le) {
            AttributeInstance in = le.getAttribute(Attribute.MOVEMENT_SPEED);
            if (in == null) return;
            if (in.getModifiers().stream().noneMatch(m -> m.getKey().equals(spurMod)))
                in.addModifier(new AttributeModifier(spurMod, cfg("spurs-speed", 0.15), AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
            spurred.put(p.getUniqueId(), le.getUniqueId());
        }
    }

    private void unspur(LivingEntity le) {
        AttributeInstance in = le.getAttribute(Attribute.MOVEMENT_SPEED);
        if (in != null) for (AttributeModifier m : new ArrayList<>(in.getModifiers())) if (m.getKey().equals(spurMod)) in.removeModifier(m);
    }

    // ---------------------------------------------------------------- every tick: double jump, wall run, the cloak

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!tickers.contains(id)) { jumpHeld.remove(id); drifting.remove(id); continue; }
            boolean ground = p.isOnGround();
            boolean jump;
            try { jump = p.getCurrentInput().isJump(); } catch (Throwable t) { continue; }
            boolean edge = jump && !jumpHeld.contains(id);
            if (jump) jumpHeld.add(id); else jumpHeld.remove(id);
            if (ground) { airJumped.remove(id); wallTicks.remove(id); }
            if (!active(p) || p.isInWater() || p.isClimbing()) { drifting.remove(id); continue; }

            // Wallrunner's Grips: sprinting in the air beside a wall
            BlockFace wall = !ground && wearing(p, Piece.GRIPS) ? wallBeside(p) : null;
            if (wall != null && p.isSprinting()) {
                int t = wallTicks.merge(id, 1, Integer::sum);
                if (t <= cfg("wallrun-ticks", 24)) {
                    Vector vel = p.getVelocity();
                    if (vel.getY() < 0) Safe.vel(p, vel.setY(Math.max(vel.getY(), -0.03)));
                    if (t % 3 == 0) p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.2, 0), 1, 0.1, 0.1, 0.1, 0);
                    if (edge) { // kick off the wall
                        Vector away = new Vector(-wall.getModX(), 0, -wall.getModZ()).multiply(cfg("walljump-push", 0.45));
                        Vector look = p.getLocation().getDirection().setY(0);
                        if (look.lengthSquared() > 1e-4) away.add(look.normalize().multiply(0.25));
                        Safe.vel(p, away.setY(cfg("walljump-up", 0.5)));
                        wallTicks.put(id, (int) cfg("wallrun-ticks", 24) + 1);
                        p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.5f, 1.4f);
                        continue;
                    }
                }
            }

            // Zephyr Feather: a second jump in the air (a fresh press of jump, after leaving the ground)
            if (edge && !ground && !airJumped.contains(id) && wearing(p, Piece.ZEPHYR) && jumpReady.getOrDefault(id, 0L) <= now
                    && p.getFallDistance() < 12) {
                airJumped.add(id);
                jumpReady.put(id, cooldown(p, cfg("double-jump-cooldown", 8)));
                Vector vel = p.getVelocity();
                Safe.vel(p, new Vector(vel.getX() * 1.1, cfg("double-jump-power", 0.55), vel.getZ() * 1.1));
                p.setFallDistance(0);
                p.getWorld().spawnParticle(Particle.GUST, p.getLocation(), 1);
                p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_JUMP, 0.7f, 1.1f);
            }

            // Featherweight Cloak: hold sneak while falling
            if (!ground && p.isSneaking() && p.getVelocity().getY() < -0.15 && wearing(p, Piece.CLOAK)) {
                Vector vel = p.getVelocity();
                Safe.vel(p, vel.setY(-cfg("cloak-fall-speed", 0.12)));
                p.setFallDistance(0);
                drifting.add(id);
                if (Bukkit.getCurrentTick() % 4 == 0) p.getWorld().spawnParticle(Particle.WHITE_ASH, p.getLocation().add(0, 1, 0), 3, 0.3, 0.3, 0.3, 0);
            } else if (ground || !p.isSneaking()) drifting.remove(id); // letting go of sneak in the air = no more free landing
        }
    }

    private static BlockFace wallBeside(Player p) {
        Location l = p.getLocation();
        for (BlockFace f : new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
            Block b = l.clone().add(f.getModX() * 0.6, 0.5, f.getModZ() * 0.6).getBlock();
            if (b.getType().isSolid() && !Tag.LEAVES.isTagged(b.getType())) return f;
        }
        return null;
    }

    // ---------------------------------------------------------------- Blink Sash (double-tap sneak)

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = lastSneak.put(p.getUniqueId(), now);
        if (last == null || now - last > 300 || !active(p) || !wearing(p, Piece.SASH)) return;
        if (dashReady.getOrDefault(p.getUniqueId(), 0L) > now) {
            p.sendActionBar(ChatColor.GRAY + "Blink Sash: " + (dashReady.get(p.getUniqueId()) - now + 999) / 1000 + " s");
            return;
        }
        lastSneak.remove(p.getUniqueId());
        dashReady.put(p.getUniqueId(), cooldown(p, cfg("dash-cooldown", 10)));
        Vector dir = p.getLocation().getDirection();
        dir.setY(Math.max(-0.2, Math.min(0.35, dir.getY())));
        if (dir.lengthSquared() < 1e-4) return;
        Safe.vel(p, dir.normalize().multiply(cfg("dash-power", 1.15)).setY(Math.max(0.2, dir.getY() + 0.2)));
        p.setFallDistance(0);
        p.getWorld().spawnParticle(Particle.REVERSE_PORTAL, p.getLocation().add(0, 1, 0), 20, 0.3, 0.6, 0.3, 0.05);
        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.5f, 1.6f);
    }

    // ---------------------------------------------------------------- Skyward Charm, the cloak's landing

    @EventHandler(ignoreCancelled = true)
    public void onBoost(com.destroystokyo.paper.event.player.PlayerElytraBoostEvent e) {
        if (!wearing(e.getPlayer(), Piece.SKYWARD)) return;
        try {
            var fw = e.getFirework();
            int t = fw.getTicksToDetonate();
            fw.setTicksToDetonate((int) Math.round(t * (1 + cfg("skyward-boost", 0.4))));
        } catch (RuntimeException | LinkageError ignored) { }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p && drifting.remove(p.getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { clear(e.getPlayer()); }

    private void clear(Player p) {
        for (NamespacedKey k : List.of(ankletMod, speedCap, waterSpeed)) mod(p, Attribute.MOVEMENT_SPEED, k, 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        for (NamespacedKey k : List.of(leaperMod, jumpCap)) mod(p, Attribute.JUMP_STRENGTH, k, 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        mod(p, Attribute.SAFE_FALL_DISTANCE, leaperFall, 0, AttributeModifier.Operation.ADD_NUMBER);
        for (NamespacedKey k : List.of(finsMod, waterSwim, waterCap)) mod(p, Attribute.WATER_MOVEMENT_EFFICIENCY, k, 0, AttributeModifier.Operation.ADD_NUMBER);
        for (NamespacedKey k : List.of(stepMod, stepCap)) mod(p, Attribute.STEP_HEIGHT, k, 0, AttributeModifier.Operation.ADD_NUMBER);
        mod(p, Attribute.MOVEMENT_EFFICIENCY, pathMod, 0, AttributeModifier.Operation.ADD_NUMBER);
        UUID m = spurred.remove(p.getUniqueId());
        if (m != null && Bukkit.getEntity(m) instanceof LivingEntity le) unspur(le);
        UUID id = p.getUniqueId();
        lastSneak.remove(id); // cooldowns (jumpReady, dashReady) are kept: relogging must not reset them airJumped.remove(id); jumpHeld.remove(id); drifting.remove(id); wallTicks.remove(id);
    }

    void shutdown() { for (Player p : Bukkit.getOnlinePlayers()) clear(p); }
}
