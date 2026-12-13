package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * TRACKERS (Items 2.0, config trackers:): ten accessories that find other players. All of them share ONE action-bar line
 * (every 10 ticks, only when one has something to say), show a HIDDEN outlaw as "???", never see vanished staff or
 * spectators, and their cooldowns are doubled in combat. Ranges are short and distances rounded, except the All-Seeing Eye.
 *  CRAFTED:  Hunter's Compass (nearest player within 150 while you sneak, rounded to 25), Bloodhound Collar (the last player
 *            who hurt you, for 60 s, while you sneak).
 *  MOBS:     Scout's Lens (Pillagers 1%: look at a player within 80 = name, health, distance), Spider Sense Charm (Spiders /
 *            Cave Spiders 0.6%: a player within 24 looking at you = a warning + where from), Owl Feather (Phantoms 2%: at night
 *            players within 48 get a faint marker only you see), Ender Tracker (Endermen 0.5%: after a player kills you, sneak =
 *            where they are, rounded to 50, for 5 min), Echo Bell (Wardens 10%: double-tap sneak = every player within 40 is
 *            traced in particles for 3 s, 60 s), THE ALL-SEEING EYE (0.02% of any hostile mob a player kills, 2% Elite Captains,
 *            5% the Wither: /track <player> follows ANYONE online in ANY world with no range; the target is told something
 *            is watching them, and a new target takes 60 s).
 *  AQUATIC:  Abyssal Sonar Pearl (Dark Ocean creatures 0.4%: in water, players in water within 200: count + nearest),
 *            Leviathan's Eye (the Kraken / Abyssal Kraken / Leviathan, 15% each fighter: in water or the Dark Ocean, every
 *            player within 400 in your world by name).
 */
final class TrackerGear implements Listener, CommandExecutor, TabCompleter {

    enum Piece {
        COMPASS("hunters_compass", "huntercompass", Material.RECOVERY_COMPASS, ChatColor.GOLD, "Hunter's Compass", "Sneak: the nearest player", "within 150 blocks (rough)."),
        COLLAR("bloodhound_collar", "collar", Material.RABBIT_HIDE, ChatColor.RED, "Bloodhound Collar", "Sneak: the last player who", "hurt you, for 60 s."),
        LENS("scouts_lens", "scoutlens", Material.SPYGLASS, ChatColor.AQUA, "Scout's Lens", "Look at a player within 80:", "name, health, distance."),
        SPIDER("spider_sense", "spidersense", Material.FERMENTED_SPIDER_EYE, ChatColor.DARK_PURPLE, "Spider Sense Charm", "Warns you when a player", "within 24 is looking at you."),
        OWL("owl_feather", "owlfeather", Material.PHANTOM_MEMBRANE, ChatColor.GRAY, "Owl Feather", "At night, players within 48", "get a faint marker only you see."),
        ENDER("ender_tracker", "endertracker", Material.POPPED_CHORUS_FRUIT, ChatColor.LIGHT_PURPLE, "Ender Tracker", "After a player kills you, sneak:", "where they are, for 5 minutes."),
        ECHO("echo_bell", "echobell", Material.DISC_FRAGMENT_5, ChatColor.DARK_AQUA, "Echo Bell", "Double-tap sneak: players within", "40 show for 3 s (60 s cooldown)."),
        EYE("all_seeing_eye", "allseeingeye", Material.NETHER_STAR, ChatColor.DARK_RED, "The All-Seeing Eye", "/track <player>: follow anyone,", "any distance, any world.", "They feel watched."),
        SONAR("abyssal_sonar", "sonarpearl", Material.PRISMARINE_SHARD, ChatColor.DARK_AQUA, "Abyssal Sonar Pearl", "In water: players in water", "within 200 blocks."),
        LEVIATHAN("leviathans_eye", "leviathaneye", Material.TURTLE_SCUTE, ChatColor.BLUE, "Leviathan's Eye", "In water or the Dark Ocean: every", "player within 400, by name.");

        final String id, command, name;
        final Material base;
        final ChatColor color;
        final String[] lore;
        Piece(String id, String command, Material base, ChatColor color, String name, String... lore) {
            this.id = id; this.command = command; this.base = base; this.color = color; this.name = name; this.lore = lore;
        }
    }

    private final FaultlineItems plugin;
    private final Random random = new Random();
    private final Map<Piece, NamespacedKey> keys = new EnumMap<>(Piece.class);
    private final NamespacedKey eyeAt;
    /** Who last hurt this player (a player), and when. */
    private final Map<UUID, UUID> lastHit = new HashMap<>();
    private final Map<UUID, Long> lastHitAt = new HashMap<>();
    /** Who killed this player, until when the Ender Tracker follows them. */
    private final Map<UUID, UUID> killer = new HashMap<>();
    private final Map<UUID, Long> killerUntil = new HashMap<>();
    private final Map<UUID, UUID> eyeTarget = new HashMap<>();
    private final Map<UUID, Long> eyeSwitch = new HashMap<>(), echoReady = new HashMap<>(), echoTap = new HashMap<>(), spiderWarn = new HashMap<>();
    private final Map<UUID, Long> echoUntil = new HashMap<>();
    private int ticks;
    String lastError;
    private int errLogged;

    /** For /accessories check: which trackers count as worn. */
    List<String> report(Player p) {
        List<String> out = new ArrayList<>();
        for (Piece pc : Piece.values()) if (wearing(p, pc)) out.add(pc.name);
        return out;
    }

    TrackerGear(FaultlineItems plugin) {
        this.plugin = plugin;
        for (Piece p : Piece.values()) keys.put(p, new NamespacedKey(plugin, p.id));
        eyeAt = new NamespacedKey(plugin, "eye_random_at");
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 10L, 10L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::prune, 1200L, 1200L);
        recipes();
    }

    NamespacedKey key(Piece p) { return keys.get(p); }

    ItemStack item(Piece p) {
        String[] lore = new String[p.lore.length];
        for (int i = 0; i < p.lore.length; i++) lore[i] = ChatColor.GREEN + p.lore[i];
        ItemStack it = FaultlineItems.NewAccessoryItems.make(plugin, p.base, p.color + "" + ChatColor.BOLD + p.name, key(p), lore);
        ItemMeta im = it.getItemMeta();
        im.setItemModel(p.base.getKey()); // the base item's vanilla look
        it.setItemMeta(im);
        return it;
    }

    boolean wearing(Player p, Piece piece) { return plugin.getAccessoryManager().hasEquipped(p, key(piece)); }

    private double cfg(String path, double def) { return plugin.getConfig().getDouble("trackers." + path, def); }

    private boolean combat(Player p) {
        try { return plugin.riptideLock != null && plugin.riptideLock.inCombat(p); } catch (RuntimeException e) { return false; }
    }

    private long cd(Player p, double seconds) { return (long) (seconds * 1000 * (combat(p) ? 2 : 1)); }

    // ---------------------------------------------------------------- recipes (the two craftable ones)

    private void recipes() {
        try {
            ShapedRecipe r = new ShapedRecipe(new NamespacedKey(plugin, "hunters_compass_recipe"), item(Piece.COMPASS));
            r.shape("GRG", "RCR", "GEG");
            r.setIngredient('G', Material.GOLD_INGOT); r.setIngredient('R', Material.REDSTONE_BLOCK);
            r.setIngredient('C', Material.COMPASS); r.setIngredient('E', Material.ENDER_EYE);
            Bukkit.addRecipe(r);
            r = new ShapedRecipe(new NamespacedKey(plugin, "bloodhound_collar_recipe"), item(Piece.COLLAR));
            r.shape("LIL", "BDB", "LIL");
            r.setIngredient('L', Material.LEATHER); r.setIngredient('I', Material.IRON_INGOT);
            r.setIngredient('B', Material.BONE); r.setIngredient('D', Material.DIAMOND);
            Bukkit.addRecipe(r);
        } catch (RuntimeException e) { plugin.getLogger().warning("Tracker recipes: " + e.getMessage()); }
    }

    // ---------------------------------------------------------------- drops

    @EventHandler(priority = EventPriority.HIGH)
    public void onKill(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        Player k = v.getKiller();
        if (k == null || v instanceof Player || farmed(v, true)) return;
        if (v.getScoreboardTags().contains("faultline_mutant_minion")) return;
        switch (v.getType()) {
            case PILLAGER -> roll(e, "lens-pillager-chance", 0.01, Piece.LENS);
            case SPIDER, CAVE_SPIDER -> roll(e, "spider-chance", 0.006, Piece.SPIDER);
            case PHANTOM -> roll(e, "owl-phantom-chance", 0.02, Piece.OWL);
            case ENDERMAN -> roll(e, "ender-enderman-chance", 0.005, Piece.ENDER);
            case WARDEN -> roll(e, "echo-warden-chance", 0.10, Piece.ECHO);
            case WITHER -> roll(e, "eye-wither-chance", 0.05, Piece.EYE);
            default -> { }
        }
        if (v.getScoreboardTags().contains("faultline_deep_mob")) roll(e, "sonar-deep-chance", 0.004, Piece.SONAR);
        if (v.getScoreboardTags().contains("faultline_elite_captain")) roll(e, "eye-captain-chance", 0.02, Piece.EYE);
        else if (v instanceof org.bukkit.entity.Enemy && v.getType() != org.bukkit.entity.EntityType.WITHER && randomEyeReady())
            roll(e, "eye-any-hostile-chance", 0.0002, Piece.EYE);
    }

    /** Mob farms: a mob from a spawner (trial spawners too unless allowed) or one that took farm damage (falls, lava, crushing,
     *  drowning, suffocating, freezing, magma) drops nothing of ours. */
    static final String ENV_TAG = "faultline_env_hurt";
    private static final Set<String> FARM_DAMAGE = Set.of("FALL", "LAVA", "FIRE", "CONTACT", "SUFFOCATION", "DROWNING", "CRAMMING",
            "ENTITY_CRAMMING", "FREEZE", "HOT_FLOOR", "CAMPFIRE", "VOID", "FLY_INTO_WALL", "FALLING_BLOCK", "BLOCK_EXPLOSION");

    static boolean farmed(LivingEntity v, boolean trialToo) {
        if (v.getScoreboardTags().contains(ENV_TAG)) return true;
        try { if (v.fromMobSpawner()) return true; } catch (RuntimeException ignored) { }
        try {
            String r = v.getEntitySpawnReason().name();
            if (r.equals("SPAWNER") || (trialToo && r.equals("TRIAL_SPAWNER"))) return true;
        } catch (Throwable ignored) { }
        return false;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFarmDamage(org.bukkit.event.entity.EntityDamageEvent e) {
        if (e.getEntity() instanceof LivingEntity le && !(le instanceof Player) && FARM_DAMAGE.contains(e.getCause().name())
                && !le.getScoreboardTags().contains(ENV_TAG)) le.addScoreboardTag(ENV_TAG);
    }

    /** The All-Seeing Eye from a random hostile mob: once per trackers.eye-random-days (7) on the whole server. */
    private boolean randomEyeReady() {
        World w = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        if (w == null) return false;
        Long at = w.getPersistentDataContainer().get(eyeAt, org.bukkit.persistence.PersistentDataType.LONG);
        return at == null || System.currentTimeMillis() - at >= cfg("eye-random-days", 7) * 86_400_000L;
    }

    /** One of each tracker a day per player from mobs (trackers.max-mob-drops-per-day 1), saved on the player. */
    private boolean dailyOk(Player k, Piece p) {
        int max = (int) cfg("max-mob-drops-per-day", 1);
        if (max <= 0) return true;
        NamespacedKey dk = new NamespacedKey(plugin, "trk_day_" + p.id);
        long day = System.currentTimeMillis() / 86_400_000L;
        String v = k.getPersistentDataContainer().get(dk, org.bukkit.persistence.PersistentDataType.STRING);
        int n = 0;
        if (v != null && v.startsWith(day + ":")) try { n = Integer.parseInt(v.substring(v.indexOf(':') + 1)); } catch (NumberFormatException ignored) { }
        if (n >= max) return false;
        k.getPersistentDataContainer().set(dk, org.bukkit.persistence.PersistentDataType.STRING, day + ":" + (n + 1));
        return true;
    }

    private void roll(EntityDeathEvent e, String path, double def, Piece p) {
        Player k = e.getEntity().getKiller();
        if (k != null && random.nextDouble() < cfg(path, def) * plugin.eventDropMultiplier() && dailyOk(k, p)) {
            if (p == Piece.EYE && path.equals("eye-any-hostile-chance") && !Bukkit.getWorlds().isEmpty())
                Bukkit.getWorlds().get(0).getPersistentDataContainer().set(eyeAt, org.bukkit.persistence.PersistentDataType.LONG, System.currentTimeMillis());
            e.getDrops().add(item(p));
            if (p == Piece.EYE && e.getEntity().getKiller() != null)
                Bukkit.broadcastMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "✦ " + ChatColor.RED + shown(e.getEntity().getKiller())
                        + " found THE ALL-SEEING EYE.");
        }
    }

    /** The sea bosses (through the Index's boss-drop hook): Leviathan's Eye. */
    void bossDrop(Player p, String entry) {
        if (!(entry.equals("the_kraken") || entry.equals("the_abyssal_kraken") || entry.equals("leviathan"))) return;
        if (random.nextDouble() >= cfg("leviathan-eye-chance", 0.15)) return;
        p.getInventory().addItem(item(Piece.LEVIATHAN)).values().forEach(left -> p.getWorld().dropItemNaturally(p.getLocation(), left));
        p.sendMessage(ChatColor.BLUE + "The deep gave you a " + ChatColor.BOLD + "Leviathan's Eye" + ChatColor.BLUE + "!");
    }

    // ---------------------------------------------------------------- who hurt / killed you

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHurt(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) return;
        Player by = playerBehind(e.getDamager());
        if (by == null || by.equals(victim)) return;
        lastHit.put(victim.getUniqueId(), by.getUniqueId());
        lastHitAt.put(victim.getUniqueId(), System.currentTimeMillis());
    }

    private static Player playerBehind(Entity d) {
        if (d instanceof Player p) return p;
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        if (d instanceof Tameable t && t.getOwner() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent e) {
        Player k = e.getEntity().getKiller();
        if (k == null || k.equals(e.getEntity())) return;
        killer.put(e.getEntity().getUniqueId(), k.getUniqueId());
        killerUntil.put(e.getEntity().getUniqueId(), System.currentTimeMillis() + (long) (cfg("ender-minutes", 5) * 60000));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        eyeTarget.remove(id); echoTap.remove(id); echoUntil.remove(id); spiderWarn.remove(id);
    }

    // ---------------------------------------------------------------- Echo Bell: double-tap sneak

    @EventHandler(ignoreCancelled = true)
    public void onSneak(PlayerToggleSneakEvent e) {
        if (!e.isSneaking()) return;
        Player p = e.getPlayer();
        if (!wearing(p, Piece.ECHO)) return;
        long now = System.currentTimeMillis();
        Long last = echoTap.put(p.getUniqueId(), now);
        if (last == null || now - last > 400) return;
        echoTap.remove(p.getUniqueId());
        long ready = echoReady.getOrDefault(p.getUniqueId(), 0L);
        if (ready > now) { p.sendActionBar(net.kyori.adventure.text.Component.text("Echo Bell: " + ((ready - now) / 1000 + 1) + " s", net.kyori.adventure.text.format.NamedTextColor.GRAY)); return; }
        echoReady.put(p.getUniqueId(), now + cd(p, cfg("echo-cooldown-seconds", 60)));
        echoUntil.put(p.getUniqueId(), now + 3000);
        p.playSound(p, Sound.BLOCK_BELL_RESONATE, 0.8f, 1.4f);
        p.playSound(p, Sound.ENTITY_WARDEN_SONIC_CHARGE, 0.4f, 1.6f);
    }

    // ---------------------------------------------------------------- /track (the All-Seeing Eye)

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        if (!wearing(p, Piece.EYE)) { p.sendMessage(ChatColor.RED + "You need The All-Seeing Eye in an accessory slot."); return true; }
        if (a.length == 0 || a[0].equalsIgnoreCase("off")) {
            if (eyeTarget.remove(p.getUniqueId()) != null) p.sendMessage(ChatColor.GRAY + "The Eye closes.");
            else p.sendMessage(ChatColor.YELLOW + "/track <player>" + ChatColor.GRAY + " follows anyone online, anywhere. " + ChatColor.YELLOW + "/track off" + ChatColor.GRAY + " stops.");
            return true;
        }
        Player t = Bukkit.getPlayerExact(a[0]);
        if (t == null || !visible(t) || t.equals(p)) { p.sendMessage(ChatColor.RED + "No player was found."); return true; }
        long now = System.currentTimeMillis();
        long ready = eyeSwitch.getOrDefault(p.getUniqueId(), 0L);
        if (ready > now && !t.getUniqueId().equals(eyeTarget.get(p.getUniqueId()))) {
            p.sendMessage(ChatColor.RED + "The Eye needs " + ((ready - now) / 1000 + 1) + " s before it can look elsewhere.");
            return true;
        }
        eyeSwitch.put(p.getUniqueId(), now + cd(p, cfg("eye-switch-seconds", 60)));
        eyeTarget.put(p.getUniqueId(), t.getUniqueId());
        p.sendMessage(ChatColor.DARK_RED + "The Eye opens on " + ChatColor.RED + shown(t) + ChatColor.DARK_RED + ".");
        p.playSound(p, Sound.ENTITY_ENDER_EYE_DEATH, 0.8f, 0.6f);
        if (plugin.getConfig().getBoolean("trackers.eye-warns-target", true)) {
            t.sendMessage(ChatColor.DARK_RED + "" + ChatColor.ITALIC + "You feel something watching you...");
            t.playSound(t, Sound.AMBIENT_CAVE, 0.7f, 0.5f);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length != 1) return out;
        String w = a[0].toLowerCase(Locale.ROOT);
        if ("off".startsWith(w)) out.add("off");
        for (Player o : Bukkit.getOnlinePlayers())
            if (visible(o) && !o.equals(s) && !(plugin.abilities != null && plugin.abilities.outlaw(o)) && o.getName().toLowerCase(Locale.ROOT).startsWith(w)) out.add(o.getName());
        return out;
    }

    /** Old entries of offline / long-gone players. */
    private void prune() {
        long now = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(killerUntil.keySet())) if (killerUntil.get(id) < now) { killerUntil.remove(id); killer.remove(id); }
        for (UUID id : new ArrayList<>(lastHitAt.keySet())) if (now - lastHitAt.get(id) > 600_000) { lastHitAt.remove(id); lastHit.remove(id); }
        echoReady.values().removeIf(t -> t < now);
        eyeSwitch.values().removeIf(t -> t < now);
    }

    // ---------------------------------------------------------------- the tick

    private void tick() {
        ticks++;
        long now = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
            List<String> line = new ArrayList<>();
            boolean any = false; // 2.0: the Index's ESP check skips players a tracker shows other players to
            for (Piece pc : Piece.values()) if (wearing(p, pc)) { any = true; break; }
            if (any) p.setMetadata("faultline_tracker", new org.bukkit.metadata.FixedMetadataValue(plugin, now));
            try { run(p, now, line); } catch (Throwable ex) { lastError = p.getName() + ": " + ex; if (errLogged++ < 5) plugin.getLogger().warning("[Trackers] " + lastError); continue; }
            if (!line.isEmpty()) p.sendActionBar(net.kyori.adventure.text.Component.text(String.join(ChatColor.DARK_GRAY + "  |  ", line)));
        }
    }

    private void run(Player p, long now, List<String> line) {
        UUID me = p.getUniqueId();
        boolean sneak = p.isSneaking();
        Location at = p.getLocation();
        // the All-Seeing Eye: always on while it has a target
        UUID tid = eyeTarget.get(me);
        if (tid != null) {
            Player t = Bukkit.getPlayer(tid);
            if (!wearing(p, Piece.EYE)) eyeTarget.remove(me);
            else if (t == null || !visible(t)) line.add(ChatColor.DARK_RED + "👁 " + ChatColor.GRAY + "the Eye sees nothing");
            else if (!t.getWorld().equals(p.getWorld())) line.add(ChatColor.DARK_RED + "👁 " + ChatColor.RED + shown(t) + ChatColor.GRAY + " in " + worldName(t.getWorld()));
            else line.add(ChatColor.DARK_RED + "👁 " + ChatColor.RED + shown(t) + ChatColor.WHITE + " " + (int) at.distance(t.getLocation()) + "m " + OutlawRadar.arrow(at, t.getLocation()));
        }
        if (sneak && wearing(p, Piece.COMPASS)) {
            Player n = nearest(p, cfg("compass-range", 150));
            line.add(ChatColor.GOLD + "⌖ " + (n == null ? ChatColor.GRAY + "nobody near" : ChatColor.WHITE + "someone ~" + round(at.distance(n.getLocation()), 25) + "m " + OutlawRadar.arrow(at, n.getLocation())));
        }
        if (sneak && wearing(p, Piece.COLLAR)) {
            UUID h = lastHit.get(me);
            Player t = h == null || now - lastHitAt.getOrDefault(me, 0L) > cfg("collar-seconds", 60) * 1000 ? null : Bukkit.getPlayer(h);
            if (t != null && visible(t) && t.getWorld().equals(p.getWorld()))
                line.add(ChatColor.RED + "🐾 " + shown(t) + ChatColor.WHITE + " " + (int) at.distance(t.getLocation()) + "m " + OutlawRadar.arrow(at, t.getLocation()));
            else line.add(ChatColor.RED + "🐾 " + ChatColor.GRAY + "no scent");
        }
        if (sneak && wearing(p, Piece.ENDER)) {
            UUID k = killer.get(me);
            Player t = k == null || killerUntil.getOrDefault(me, 0L) < now ? null : Bukkit.getPlayer(k);
            if (t != null && visible(t) && t.getWorld().equals(p.getWorld()))
                line.add(ChatColor.LIGHT_PURPLE + "✦ " + shown(t) + ChatColor.WHITE + " ~" + round(at.distance(t.getLocation()), 50) + "m " + OutlawRadar.arrow(at, t.getLocation()));
            else if (t != null && visible(t)) line.add(ChatColor.LIGHT_PURPLE + "✦ " + shown(t) + ChatColor.GRAY + " is in another world");
        }
        if (wearing(p, Piece.LENS)) {
            Player t = lookedAt(p, cfg("lens-range", 80));
            if (t != null) line.add(ChatColor.AQUA + "🔭 " + shown(t) + ChatColor.WHITE + " " + (int) Math.ceil(t.getHealth()) + "❤ " + (int) at.distance(t.getLocation()) + "m");
        }
        if (ticks % 4 == 0 && wearing(p, Piece.SPIDER)) {
            double r = cfg("spider-range", 24);
            for (Player o : p.getWorld().getPlayers()) {
                if (!candidate(p, o) || o.getLocation().distanceSquared(at) > r * r) continue;
                if (lookedAt(o, r, true) != p) continue;
                if (spiderWarn.getOrDefault(me, 0L) > now) break;
                spiderWarn.put(me, now + cd(p, 10));
                p.playSound(p, Sound.ENTITY_SPIDER_AMBIENT, 0.6f, 1.6f);
                line.add(ChatColor.DARK_PURPLE + "🕷 watched from " + OutlawRadar.arrow(at, o.getLocation()));
                break;
            }
        }
        if (ticks % 4 == 0 && wearing(p, Piece.OWL)) {
            long time = p.getWorld().getTime();
            if (time > 13000 && time < 23000 && p.getWorld().getEnvironment() == World.Environment.NORMAL) {
                double r = cfg("owl-range", 48);
                for (Player o : p.getWorld().getPlayers()) {
                    if (!candidate(p, o) || o.isInvisible() || o.getLocation().distanceSquared(at) > r * r) continue;
                    p.spawnParticle(Particle.DUST, o.getLocation().add(0, 2.6, 0), 3, 0.05, 0.05, 0.05, 0, new Particle.DustOptions(Color.fromRGB(200, 200, 140), 1.2f));
                }
            }
        }
        Long echo = echoUntil.get(me);
        if (echo != null) {
            if (echo < now) echoUntil.remove(me);
            else {
                double r = cfg("echo-range", 40);
                for (Player o : p.getWorld().getPlayers()) {
                    if (!candidate(p, o) || o.getLocation().distanceSquared(at) > r * r) continue;
                    Location b = o.getLocation();
                    for (double y = 0; y <= 2; y += 0.4)
                        p.spawnParticle(Particle.DUST, b.clone().add(0, y, 0), 1, 0.15, 0, 0.15, 0, new Particle.DustOptions(Color.fromRGB(40, 220, 220), 1.4f));
                }
            }
        }
        boolean wet = p.isInWater() || p.isSwimming();
        if (ticks % 4 == 0 && wet && wearing(p, Piece.SONAR)) {
            double r = cfg("sonar-range", 200);
            int n = 0; Player best = null; double bd = Double.MAX_VALUE;
            for (Player o : p.getWorld().getPlayers()) {
                if (!candidate(p, o) || !o.isInWater()) continue;
                double d = o.getLocation().distanceSquared(at);
                if (d > r * r) continue;
                n++;
                if (d < bd) { bd = d; best = o; }
            }
            line.add(ChatColor.DARK_AQUA + "≋ " + (n == 0 ? ChatColor.GRAY + "no contacts" : ChatColor.WHITE + "" + n + " contact" + (n == 1 ? "" : "s") + ", nearest ~" + round(Math.sqrt(bd), 10) + "m " + OutlawRadar.arrow(at, best.getLocation())));
        }
        if ((wet || "faultline_deep".equals(p.getWorld().getName())) && wearing(p, Piece.LEVIATHAN)) {
            double r = cfg("leviathan-range", 400);
            List<Player> near = new ArrayList<>();
            for (Player o : p.getWorld().getPlayers()) if (candidate(p, o) && o.getLocation().distanceSquared(at) <= r * r) near.add(o);
            near.sort(Comparator.comparingDouble(o -> o.getLocation().distanceSquared(at)));
            StringBuilder sb = new StringBuilder(ChatColor.BLUE + "◉ ");
            if (near.isEmpty()) sb.append(ChatColor.GRAY).append("the tide is empty");
            for (int i = 0; i < Math.min(3, near.size()); i++) {
                Player o = near.get(i);
                if (i > 0) sb.append(ChatColor.GRAY).append(", ");
                sb.append(ChatColor.WHITE).append(shown(o)).append(" ").append((int) at.distance(o.getLocation())).append("m ").append(OutlawRadar.arrow(at, o.getLocation()));
            }
            if (near.size() > 3) sb.append(ChatColor.GRAY).append(" +").append(near.size() - 3);
            line.add(sb.toString());
        }
    }

    // ---------------------------------------------------------------- helpers

    /** Can be tracked at all: online, not vanished, not a spectator. */
    private boolean visible(Player o) {
        if (o == null || !o.isOnline() || o.isDead() || o.getGameMode() == GameMode.SPECTATOR) return false;
        return !(o.hasMetadata("vanished") || (plugin.vanish != null && plugin.vanish.vanished(o)));
    }

    private boolean candidate(Player me, Player o) {
        return !o.equals(me) && o.getWorld().equals(me.getWorld()) && visible(o);
    }

    private Player nearest(Player p, double r) {
        Player best = null; double bd = r * r;
        for (Player o : p.getWorld().getPlayers()) {
            if (!candidate(p, o)) continue;
            double d = o.getLocation().distanceSquared(p.getLocation());
            if (d <= bd) { bd = d; best = o; }
        }
        return best;
    }

    /** The player p is looking at within r (a 4 degree cone, nothing solid in between). */
    private Player lookedAt(Player p, double r) { return lookedAt(p, r, false); }

    /** seesInvisible: the Spider Sense asks who is looking at YOU (an invisible player still looks); the Lens can't aim at one. */
    private Player lookedAt(Player p, double r, boolean seesInvisible) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        Player best = null; double bestDot = Math.cos(Math.toRadians(4));
        for (Player o : p.getWorld().getPlayers()) {
            if (!candidate(p, o) || (o.isInvisible() && !seesInvisible)) continue;
            Vector to = o.getLocation().add(0, 1, 0).toVector().subtract(eye.toVector());
            double len = to.length();
            if (len > r || len < 0.5) continue;
            double dot = to.clone().multiply(1 / len).dot(dir);
            if (dot > bestDot && p.hasLineOfSight(o)) { bestDot = dot; best = o; }
        }
        return best;
    }

    private String shown(Player o) { return plugin.abilities != null && plugin.abilities.outlaw(o) ? "???" : o.getName(); }

    private static int round(double d, int step) { return Math.max(step, (int) (Math.round(d / step) * step)); }

    private static String worldName(World w) {
        return switch (w.getEnvironment()) {
            case NETHER -> "the Nether";
            case THE_END -> "the End";
            default -> w.getName().equals("faultline_deep") ? "the Dark Ocean" : "the Overworld";
        };
    }
}
