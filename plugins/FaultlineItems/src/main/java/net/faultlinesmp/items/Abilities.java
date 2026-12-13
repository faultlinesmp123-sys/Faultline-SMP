package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.io.File;
import java.util.*;

/**
 * OUTLAW ABILITIES (Items 1.3.33, reworked in 2.0; config abilities:, data abilities.yml). Only the owner (`owner-only.users`,
 * default voisethegoat) gets the five items from /adminmenu and sees who has them. Right-clicking one binds it FOREVER.
 * Every holder is an OUTLAW (`abilities.outlaws.*`): invisible until ANOTHER PLAYER pops their totem (visible for
 * `visible-after-pop-seconds` 300, or until they respawn; a fall / mob pop keeps them hidden), a red ??? in the tab list
 * with no skin, and "??? has died" / "??? was slain by X" death lines.
 *  - FROST (Frostbite): every hit (melee or projectile) slows the victim (Slowness I, 2 s) and frosts them over
 *                       (the powder-snow freeze screen, never freeze damage). Bedrock combat is gone.
 *  - AIM (Engineer):    secret Turret + Wooden Wall recipes (Engineer.java), build x2, mine x1.25.
 *  - SPEED (Swiftwind): 1.2x speed + the old Hawkeye arrows (lock on, curve, bounce off walls).
 *  - HOPS (Warlord):    Strength II, Swiftness II, Fire Resistance forever.
 *  - SHADE (Shade):     mine x2, build x2.5.
 */
final class Abilities implements Listener, CommandExecutor, TabCompleter {

    enum Kind {
        FROST("frost", "Frostbite", "Star", Material.PAPER, "blue_ice", ChatColor.AQUA,
                "Every hit frostbites: the victim is a bit slower", "and frozen over for a moment."),
        LEAP("leap", "Juggernaut", "", Material.PAPER, "netherite_sword", ChatColor.DARK_RED, // 2.0: replaced Leaping (id kept, holders keep it)
                "Strength II forever, and you take 1.2x less damage.", "But you're 1.5x bigger and a bit slower."),
        AIM("aim", "Engineer", "Lucian", Material.PAPER, "dispenser", ChatColor.GOLD,
                "Secret recipes: Turrets, Wooden Walls, a Healing Station.", "Build 2x faster, mine 1.5x faster."),
        SPEED("speed", "Swiftwind", "Voise", Material.PAPER, "feather", ChatColor.WHITE,
                "You move 20% faster.", "Your arrows lock on, curve and bounce off walls."),
        HOPS("hops", "Warlord", "Zombie", Material.PAPER, "blaze_powder", ChatColor.RED,
                "Strength II, Swiftness I and Fire Resistance,", "forever."),
        ALL("all", "Sovereign", "", Material.PAPER, "nether_star", ChatColor.LIGHT_PURPLE,
                "EVERY outlaw ability in one (each a little weaker):", "Frostbite, Leaping, Engineer, Swiftwind, Warlord, Juggernaut.");

        final String id, title, owner, model, line1, line2;
        final Material base;
        final ChatColor color;
        Kind(String id, String title, String owner, Material base, String model, ChatColor color, String line1, String line2) {
            this.id = id; this.title = title; this.owner = owner; this.base = base; this.model = model; this.color = color; this.line1 = line1; this.line2 = line2;
        }
        static Kind of(String s) { if (s == null || s.isEmpty()) return null; for (Kind k : values()) if (k.id.equalsIgnoreCase(s) || k.title.equalsIgnoreCase(s) || k.owner.equalsIgnoreCase(s)) return k; return null; }
        /** This ability, or the Sovereign (which is all of them). */
        boolean has(Kind base) { return this == base || this == ALL; }
        boolean archer() { return has(SPEED); } // 2.0: Swiftwind = the old Hawkeye arrows + the speed
    }

    /**
     * The ability's POWERS (`abilities.powers`, default false: the owner removed them). Off = holders are still OUTLAWS
     * (invisible, nameless, out of the tab list, /shroud, /hide) but get nothing else: no Frostbite, Juggernaut, Engineer
     * builds / speed, Swiftwind speed / arrows, Warlord effects or Sovereign.
     */
    boolean powers() { return plugin.getConfig().getBoolean("abilities.powers", false); }

    /** The ability whose POWERS this player gets right now (null while powers are off). */
    Kind pw(Player p) { return powers() ? of(p) : null; }

    /** True when k is that ability (or the Sovereign). Null-safe. */
    static boolean is(Kind k, Kind base) { return k != null && k.has(base); }

    static final String ADMIN = "items.abilities.admin";

    private final FaultlineItems plugin;
    private final File file;
    private final Map<UUID, Kind> owned = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final NamespacedKey itemKey, arrowKey, speedKey, jumpKey, fallKey, mineKey, combatKey, scaleKey, slowKey;
    /** Frostbite players who switched back to normal (Java) combat. */
    private final Set<UUID> javaCombat = new HashSet<>();
    /** Outlaws' real skins, while we show them faceless (put back when the ability goes). */
    private final Map<UUID, com.destroystokyo.paper.profile.ProfileProperty> skins = new HashMap<>();
    Engineer engineer;
    private final Map<UUID, Long> frostReady = new HashMap<>();
    /** Sin: invisibility gone (popped) until this time (ms); absent = invisible. */
    private final Map<UUID, Long> invisBackAt = new HashMap<>();
    /** NERF: outlaws are shown while they fight players (hit or hurt by one), until this time (ms). */
    private final Map<UUID, Long> fightReveal = new HashMap<>();
    /** Lucian's arrows in flight -> target. */
    private final Map<UUID, Homing> homing = new HashMap<>();
    private long tick;

    record Homing(AbstractArrow arrow, UUID target, long until) {}

    Abilities(FaultlineItems plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "abilities.yml");
        itemKey = new NamespacedKey(plugin, "ability_item");
        arrowKey = new NamespacedKey(plugin, "ability_arrow");
        speedKey = new NamespacedKey(plugin, "ability_speed");
        jumpKey = new NamespacedKey(plugin, "ability_jump");
        fallKey = new NamespacedKey(plugin, "ability_fall");
        mineKey = new NamespacedKey(plugin, "ability_mine");
        combatKey = new NamespacedKey(plugin, "ability_combat");
        scaleKey = new NamespacedKey(plugin, "ability_scale");
        slowKey = new NamespacedKey(plugin, "ability_slow");
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 1L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::autoMaskSkin, 60L, 20L * 300); // until it has one
    }

    private boolean fetchingMask;
    private int blackTries;

    /**
     * The ALL-BLACK skin with a white "?" on the face (outlaw_skin.png in the jar). A skin only shows on other players when
     * Mojang signed it, and only MineSkin signs uploaded skins: the server uploads it to api.mineskin.org (an API key in
     * `abilities.outlaws.mask-skin.mineskin-key` if MineSkin asks for one; free at account.mineskin.org) and, once it comes
     * back signed, every outlaw wears it. Tried on start and every 5 min (6 tries); /ability maskskin black tries again.
     */
    void blackMask(CommandSender s) {
        if (fetchingMask) { if (s != null) s.sendMessage(ChatColor.GRAY + "Already asking MineSkin..."); return; }
        fetchingMask = true;
        blackTries++;
        if (s != null) s.sendMessage(ChatColor.GRAY + "Asking MineSkin to sign the black ? skin...");
        String key = plugin.getConfig().getString("abilities.outlaws.mask-skin.mineskin-key", "");
        byte[] png;
        try (java.io.InputStream in = plugin.getResource("outlaw_skin.png")) { png = in == null ? null : in.readAllBytes(); }
        catch (java.io.IOException ex) { png = null; }
        if (png == null) { fetchingMask = false; if (s != null) s.sendMessage(ChatColor.RED + "outlaw_skin.png is missing from the jar."); return; }
        final byte[] img = png;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String value = null, sig = null, why;
            try {
                String b = "----faultline" + System.nanoTime();
                java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
                java.nio.charset.Charset u = java.nio.charset.StandardCharsets.UTF_8;
                for (String[] f : new String[][]{{"variant", "classic"}, {"visibility", "unlisted"}, {"name", "faultline-outlaw"}})
                    body.write(("--" + b + "\r\nContent-Disposition: form-data; name=\"" + f[0] + "\"\r\n\r\n" + f[1] + "\r\n").getBytes(u));
                body.write(("--" + b + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"outlaw.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(u));
                body.write(img);
                body.write(("\r\n--" + b + "--\r\n").getBytes(u));
                java.net.http.HttpRequest.Builder rq = java.net.http.HttpRequest.newBuilder(java.net.URI.create("https://api.mineskin.org/v2/generate"))
                        .timeout(java.time.Duration.ofSeconds(60))
                        .header("User-Agent", "FaultlineSMP-Outlaws/2.0").header("Accept", "application/json")
                        .header("Content-Type", "multipart/form-data; boundary=" + b)
                        .POST(java.net.http.HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
                if (key != null && !key.isBlank()) rq.header("Authorization", "Bearer " + key.trim());
                java.net.http.HttpResponse<String> r = java.net.http.HttpClient.newHttpClient().send(rq.build(), java.net.http.HttpResponse.BodyHandlers.ofString());
                java.util.regex.Matcher mv = java.util.regex.Pattern.compile("\"value\"\\s*:\\s*\"([^\"]+)\"").matcher(r.body());
                java.util.regex.Matcher ms = java.util.regex.Pattern.compile("\"signature\"\\s*:\\s*\"([^\"]+)\"").matcher(r.body());
                if (mv.find()) value = mv.group(1);
                if (ms.find()) sig = ms.group(1);
                String body2 = r.body() == null ? "" : r.body().replaceAll("\\s+", " ");
                why = "HTTP " + r.statusCode() + (body2.length() > 160 ? ": " + body2.substring(0, 160) : body2.isEmpty() ? "" : ": " + body2);
            } catch (Exception ex) { why = ex.toString(); }
            final String v = value, g = sig, w = why;
            Bukkit.getScheduler().runTask(plugin, () -> {
                fetchingMask = false;
                if (v == null || g == null) {
                    plugin.getLogger().warning("[Abilities] MineSkin didn't sign the black outlaw skin (" + w + "). "
                            + (key == null || key.isBlank() ? "Get a free API key at account.mineskin.org, put it in abilities.outlaws.mask-skin.mineskin-key and run /ability maskskin black." : ""));
                    if (s != null) s.sendMessage(ChatColor.RED + "MineSkin said no: " + w + ChatColor.GRAY
                            + (key == null || key.isBlank() ? " Set a free API key (account.mineskin.org) in abilities.outlaws.mask-skin.mineskin-key, then /ability maskskin black." : ""));
                    if (maskSkin() == null && blackTries >= 6) autoMaskSkin(); // falls back to the ? head account
                    return;
                }
                setMaskSkin(v, g);
                plugin.getConfig().set("abilities.outlaws.mask-skin.black-done", true);
                plugin.saveConfig();
                plugin.getLogger().info("[Abilities] outlaws now wear the black ? skin.");
                if (s != null) s.sendMessage(ChatColor.GREEN + "Outlaws now wear the black ? skin.");
            });
        });
    }

    /** No mask skin set = fetch `abilities.outlaws.mask-skin.account` (default MHF_Question: Mojang's own question-mark
     *  head account) by itself, so outlaws wear a ? without anyone typing /ability maskskin. */
    private void autoMaskSkin() {
        if (fetchingMask) return;
        if (plugin.getConfig().getBoolean("abilities.outlaws.mask-skin.black", true) && !plugin.getConfig().getBoolean("abilities.outlaws.mask-skin.black-done", false)
                && blackTries < 6) { blackMask(null); return; }
        if (maskSkin() != null) return;
        String acc = plugin.getConfig().getString("abilities.outlaws.mask-skin.account", "MHF_Question");
        if (acc == null || acc.isBlank()) return;
        fetchingMask = true;
        com.destroystokyo.paper.profile.PlayerProfile prof = Bukkit.createProfile(acc.trim());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            com.destroystokyo.paper.profile.ProfileProperty tex = null;
            try {
                if (prof.complete(true)) for (com.destroystokyo.paper.profile.ProfileProperty pp : prof.getProperties())
                    if ("textures".equals(pp.getName()) && pp.isSigned()) tex = pp;
            } catch (Throwable ignored) { }
            final com.destroystokyo.paper.profile.ProfileProperty got = tex;
            Bukkit.getScheduler().runTask(plugin, () -> {
                fetchingMask = false;
                if (got == null) { plugin.getLogger().warning("[Abilities] couldn't get " + acc + "'s skin for the outlaws (tries again in 5 min)"); return; }
                if (maskSkin() != null) return;
                setMaskSkin(got.getValue(), got.getSignature());
                plugin.getLogger().info("[Abilities] outlaws now wear " + acc + "'s skin (a question mark).");
            });
        });
    }

    private boolean on() { return plugin.getConfig().getBoolean("abilities.enabled", true); }
    private double cfg(String path, double def) {
        double v = plugin.getConfig().getDouble("abilities." + path, def);
        double[] b = BUFF.get(path);
        if (b != null) for (int i = 1; i < b.length; i++) if (Math.abs(v - b[i]) < 1e-9) { v = b[0]; break; }
        return nerf(path, v);
    }

    /** The owner's "nerf all of it" (2.0): path -> {new value, every older default}; an owner-picked number is kept. */
    static final java.util.Map<String, double[]> NERF = java.util.Map.ofEntries(
            java.util.Map.entry("frost.bedrock-attack-speed", new double[]{4, 10, 8, 100}),
            java.util.Map.entry("frost.crit-multiplier", new double[]{1.25, 1.5, 1.4}),
            java.util.Map.entry("frost.sprint-hit-every", new double[]{2, 1}),
            java.util.Map.entry("juggernaut.strength-level", new double[]{2, 3}),
            java.util.Map.entry("juggernaut.resistance", new double[]{1.2, 1.4, 1.25}),
            java.util.Map.entry("warlord.swiftness-level", new double[]{1, 2}),
            java.util.Map.entry("warlord.resistance-level", new double[]{0, 1}),
            java.util.Map.entry("speed.multiplier", new double[]{1.2, 1.3, 2.0}),
            java.util.Map.entry("aim.cone-degrees", new double[]{12, 18, 14}),
            java.util.Map.entry("aim.range", new double[]{56, 80, 64}),
            java.util.Map.entry("aim.turn", new double[]{0.3, 0.45, 0.35}),
            java.util.Map.entry("aim.bounces", new double[]{1, 3, 2}),
            java.util.Map.entry("engineer.build-speed", new double[]{2.0, 3.0}),
            java.util.Map.entry("engineer.mine-speed", new double[]{1.5, 2.25, 1.25, 1.75}),
            java.util.Map.entry("engineer.arrow-damage", new double[]{2.0, 3.0, 1.4, 2.2}),
            java.util.Map.entry("engineer.fire-ticks", new double[]{16, 10, 20, 14}),
            java.util.Map.entry("engineer.range", new double[]{20, 26, 16, 22}),
            java.util.Map.entry("engineer.turret-hp", new double[]{4, 7, 3, 5}),
            java.util.Map.entry("engineer.max-turrets", new double[]{4, 8, 6}),
            java.util.Map.entry("engineer.heal-amount", new double[]{1.0, 2.0, 1.5}),
            java.util.Map.entry("engineer.heal-radius", new double[]{8, 12, 10}),
            java.util.Map.entry("engineer.max-healers", new double[]{1, 2}),
            java.util.Map.entry("engineer.wall-width", new double[]{9, 11}),
            java.util.Map.entry("engineer.wall-height", new double[]{6, 7}),
            java.util.Map.entry("sovereign.speed-multiplier", new double[]{1.1, 1.153, 1.18, 1.12}),
            java.util.Map.entry("sovereign.jump", new double[]{0.35, 0.4675, 0.55, 0.45}),
            java.util.Map.entry("sovereign.crit-multiplier", new double[]{1.15, 1.2125, 1.25}),
            java.util.Map.entry("sovereign.juggernaut-resistance", new double[]{1.1, 1.17, 1.2}),
            java.util.Map.entry("sovereign.juggernaut-strength", new double[]{1, 2}),
            java.util.Map.entry("sovereign.slam-share", new double[]{0.4, 0.5525, 0.65}),
            java.util.Map.entry("outlaws.visible-after-pop-seconds", new double[]{600, 300}));

    static double nerf(String path, double v) {
        double[] n = NERF.get(path);
        if (n != null) for (int i = 1; i < n.length; i++) if (Math.abs(v - n[i]) < 1e-9) return n[0];
        return v;
    }

    /** The ability buff (2.0): path -> {new value, old defaults...}; a server config still on an old default reads the new value. */
    static final java.util.Map<String, double[]> BUFF = java.util.Map.ofEntries(
            // owner: "nerf sovereign by 15%": every Sovereign bonus x0.85 (the Strength level stays: it can't be 15% less)
            java.util.Map.entry("sovereign.speed-multiplier", new double[]{1.153, 1.18, 1.12}),
            java.util.Map.entry("sovereign.jump", new double[]{0.4675, 0.55, 0.45}),
            java.util.Map.entry("sovereign.crit-multiplier", new double[]{1.2125, 1.25, 1.15}),
            java.util.Map.entry("sovereign.juggernaut-scale", new double[]{1.2125, 1.25}),
            java.util.Map.entry("sovereign.juggernaut-resistance", new double[]{1.17, 1.2}),
            java.util.Map.entry("sovereign.slam-share", new double[]{0.5525, 0.65}),
            java.util.Map.entry("juggernaut.speed", new double[]{0.95, 0.9}),
            java.util.Map.entry("juggernaut.resistance", new double[]{1.4, 1.25}),
            java.util.Map.entry("leap.slam-share", new double[]{0.65, 0.5}),
            java.util.Map.entry("aim.cone-degrees", new double[]{18, 14}),
            java.util.Map.entry("aim.range", new double[]{80, 64}),
            java.util.Map.entry("aim.turn", new double[]{0.45, 0.35}),
            java.util.Map.entry("aim.bounces", new double[]{3, 2}),
            java.util.Map.entry("warlord.resistance-level", new double[]{1}),
            java.util.Map.entry("engineer.arrow-damage", new double[]{3.0, 1.4, 2.2}),
            java.util.Map.entry("engineer.fire-ticks", new double[]{10, 20, 14}),
            java.util.Map.entry("engineer.range", new double[]{26, 16, 22}),
            java.util.Map.entry("engineer.turret-hp", new double[]{7, 3, 5}),
            java.util.Map.entry("engineer.max-turrets", new double[]{8, 4, 6}),
            java.util.Map.entry("engineer.heal-amount", new double[]{2.0, 1.0, 1.5}),
            java.util.Map.entry("engineer.heal-radius", new double[]{12, 8, 10}),
            java.util.Map.entry("engineer.max-healers", new double[]{2, 1}),
            java.util.Map.entry("engineer.build-speed", new double[]{3.0, 2.0}),
            java.util.Map.entry("engineer.wall-width", new double[]{11, 9}),
            java.util.Map.entry("engineer.wall-height", new double[]{7, 6}));

    /** A server config still holding one of the OLD defaults reads as the new value (an owner-picked number is kept). */
    private double tuned(String path, double now, double... olds) {
        double v = plugin.getConfig().getDouble("abilities." + path, now);
        for (double o : olds) if (Math.abs(v - o) < 1e-9) { v = now; break; }
        return nerf(path, v);
    }

    Kind of(Player p) { return on() ? owned.get(p.getUniqueId()) : null; }

    // ================================================================= data

    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        ConfigurationSection s = y.getConfigurationSection("players");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            try {
                Kind kind = Kind.of(s.getString(k + ".ability", ""));
                if (kind == null) continue;
                UUID id = UUID.fromString(k);
                owned.put(id, kind);
                names.put(id, s.getString(k + ".name", "?"));
                if ("java".equals(s.getString(k + ".combat"))) javaCombat.add(id);
                if (s.getBoolean(k + ".open")) open.add(id);
            } catch (IllegalArgumentException ignored) { }
        }
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, Kind> e : owned.entrySet()) {
            y.set("players." + e.getKey() + ".ability", e.getValue().id);
            y.set("players." + e.getKey() + ".name", names.getOrDefault(e.getKey(), "?"));
            if (javaCombat.contains(e.getKey())) y.set("players." + e.getKey() + ".combat", "java");
            if (open.contains(e.getKey())) y.set("players." + e.getKey() + ".open", true);
        }
        SafeYaml.write(plugin, file, y.saveToString());
    }

    void grant(UUID id, String name, Kind k) {
        owned.put(id, k);
        names.put(id, name);
        open.remove(id); // a new outlaw is HIDDEN straight away (an old /hide off doesn't carry over)
        invisBackAt.remove(id);
        save();
        Player p = Bukkit.getPlayer(id);
        if (p != null) { strip(p); apply(p); if (engineer != null) engineer.syncRecipes(p); }
        if (p != null && outlaw(p) && plugin.hiding != null) plugin.hiding.welcome(p);
        plugin.getLogger().info("[Abilities] " + name + " now has " + k.title);
    }

    boolean remove(UUID id) {
        Kind k = owned.remove(id);
        if (k == null) return false;
        String n = names.remove(id);
        invisBackAt.remove(id);
        open.remove(id);
        save();
        Player p = Bukkit.getPlayer(id);
        if (p != null) { strip(p); unmask(p); if (engineer != null) engineer.syncRecipes(p); p.sendMessage(ChatColor.GRAY + "Your " + k.title + " ability was removed by an admin."); }
        plugin.getLogger().info("[Abilities] removed " + k.title + " from " + n);
        return true;
    }

    // ================================================================= the items

    ItemStack item(Kind k) {
        ItemStack it = new ItemStack(k.base);
        ItemMeta m = it.getItemMeta();
        m.setDisplayName(k.color + "" + ChatColor.BOLD + "Ability: " + k.title);
        m.setLore(powers() ? List.of(ChatColor.GRAY + k.line1, ChatColor.GRAY + k.line2, "",
                ChatColor.YELLOW + "Right-click: it's yours forever (one ability each).")
                : List.of(ChatColor.GRAY + "Makes you an OUTLAW: invisible, nameless,", ChatColor.GRAY + "out of the tab list. (Abilities are off.)", "",
                ChatColor.YELLOW + "Right-click: it's yours forever."));
        try { m.setItemModel(NamespacedKey.minecraft(k.model)); } catch (Throwable ignored) { }
        try { m.setEnchantmentGlintOverride(true); } catch (Throwable ignored) { }
        m.setMaxStackSize(1);
        m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, k.id);
        m.getPersistentDataContainer().set(new NamespacedKey(plugin, "ability_" + k.id), PersistentDataType.BYTE, (byte) 1); // Index detect
        it.setItemMeta(m);
        return it;
    }

    Kind itemKind(ItemStack it) {
        if (it == null || it.getType() == Material.AIR) return null;
        String id = it.getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        return id == null ? null : Kind.of(id);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Kind k = itemKind(e.getItem());
        if (k == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!on()) { p.sendMessage(ChatColor.GRAY + "Abilities are turned off right now."); return; }
        Kind have = owned.get(p.getUniqueId());
        if (have == k) { p.sendMessage(ChatColor.GRAY + "You already have " + k.title + "."); return; }
        if (have != null) { p.sendMessage(ChatColor.RED + "You already have " + have.title + ". One ability each: ask an admin to remove it first."); return; }
        boolean off = e.getHand() == EquipmentSlot.OFF_HAND;
        ItemStack hand = off ? p.getInventory().getItemInOffHand() : p.getInventory().getItemInMainHand();
        ItemStack left = hand.getAmount() <= 1 ? null : hand.clone();
        if (left != null) left.setAmount(hand.getAmount() - 1);
        if (off) p.getInventory().setItemInOffHand(left); else p.getInventory().setItemInMainHand(left);
        grant(p.getUniqueId(), p.getName(), k);
        p.sendTitle(k.color + "" + ChatColor.BOLD + k.title, ChatColor.GRAY + "This ability is yours forever.", 10, 50, 15);
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1.2f);
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 60, 0.4, 0.8, 0.4, 0.3);
        try { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "index discover " + p.getName() + " ability_" + k.id); } catch (RuntimeException ignored) { }
    }

    // ================================================================= passive powers

    private void tick() {
        tick++;
        if (tick % 20 == 0) factions();
        if (tick % 20 == 0) for (Player p : Bukkit.getOnlinePlayers()) {
            try { apply(p); } catch (RuntimeException ex) { if (tick % 1200 == 0) plugin.getLogger().warning("[Abilities] " + p.getName() + ": " + ex); }
        }
        if (!homing.isEmpty()) steer();
        if (tick % 1200 == 0) { frostReady.values().removeIf(t -> t < tick); frostFx.values().removeIf(t -> tick - t > 200); } // mobs Star hit (they never "quit")
    }

    /** Bedrock Combat's attack speed. A SPEAR in the main hand only gets `frost.bedrock-spear-attack-speed` 0.5 (the full +10
     *  made spears spammable with no cooldown); re-checked the tick after every hotbar change / hand swap. */
    void combatSpeed(Player p, Kind k) {
        double amt = 0;
        if (is(k, Kind.FROST) && bedrockCombat() && !javaCombat.contains(p.getUniqueId())) {
            org.bukkit.inventory.ItemStack hand = p.getInventory().getItemInMainHand();
            amt = hand != null && hand.getType().name().endsWith("_SPEAR")
                ? cfg("frost.bedrock-spear-attack-speed", 0.5)
                : tuned("frost.bedrock-attack-speed", 10, 4, 8, 100); /* NERF: a shorter cooldown, not none (an old 100 reads as 4) */
        }
        modifier(p, Attribute.ATTACK_SPEED, combatKey, amt, AttributeModifier.Operation.ADD_NUMBER);
    }

    @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
    public void onSpearHeld(org.bukkit.event.player.PlayerItemHeldEvent e) { recheckCombat(e.getPlayer()); }

    @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
    public void onSpearSwap(org.bukkit.event.player.PlayerSwapHandItemsEvent e) { recheckCombat(e.getPlayer()); }

    private void recheckCombat(Player p) {
        if (!is(pw(p), Kind.FROST)) return;
        Bukkit.getScheduler().runTask(plugin, () -> { if (p.isOnline()) combatSpeed(p, pw(p)); });
    }

    /** Puts this player's ability on (and nothing else). Every second. */
    void apply(Player p) {
        Kind k = pw(p); // null while powers are off: only the outlaw part below
        // THE SOVEREIGN IS SLIGHTLY WEAKER than each single ability (`abilities.sovereign.*`): x1.12 speed, jump +45%,
        // Strength I (not II), air crits x1.15.
        boolean sov = k == Kind.ALL;
        modifier(p, Attribute.MOVEMENT_SPEED, speedKey, is(k, Kind.SPEED) ? (sov ? cfg("sovereign.speed-multiplier", 1.153) : tuned("speed.multiplier", 1.3, 2.0, 1.2)) - 1 : 0 /* 1.3.34: x1.2 (an old config's 2.0 reads as 1.2) */);
        // the Sovereign keeps the old Leaping jump (higher jump, twice the safe fall)
        modifier(p, Attribute.JUMP_STRENGTH, jumpKey, sov ? cfg("sovereign.jump", 0.4675) : 0);
        modifier(p, Attribute.SAFE_FALL_DISTANCE, fallKey, sov ? cfg("leap.safe-fall", 1.0) : 0);
        // JUGGERNAUT (2.0, replaced Leaping): 1.5x bigger, a bit slower (Strength III + the resistance below)
        // the Sovereign carries a lighter Juggernaut too (sovereign.juggernaut-*: x1.25 size, no slowdown, damage / 1.2, Strength II)
        boolean jug = k == Kind.LEAP;
        modifier(p, Attribute.SCALE, scaleKey, jug ? cfg("juggernaut.scale", 1.5) - 1 : sov ? cfg("sovereign.juggernaut-scale", 1.2125) - 1 : 0);
        modifier(p, Attribute.MOVEMENT_SPEED, slowKey, jug ? cfg("juggernaut.speed", 0.9) - 1 : sov ? cfg("sovereign.juggernaut-speed", 1.0) - 1 : 0);
        modifier(p, Attribute.BLOCK_BREAK_SPEED, mineKey, is(k, Kind.AIM) ? tuned("engineer.mine-speed", 2.25, 1.25, 1.5, 1.75) - 1 : 0);
        // the old Bedrock combat is off (Frostbite); this takes its attack-speed modifier back off
        combatSpeed(p, k);
        Set<PotionEffectType> want = new HashSet<>();
        if (of(p) != null && p.getGameMode() != GameMode.SPECTATOR && !p.isDead()) {
            if (is(k, Kind.FROST) && chill() && cfg("frost.speed-level", 1) > 0) { // the buff: Swiftness I forever
                effect(p, PotionEffectType.SPEED, (int) cfg("frost.speed-level", 1) - 1); want.add(PotionEffectType.SPEED);
            }
            if (k == Kind.LEAP) { // Juggernaut
                effect(p, PotionEffectType.STRENGTH, (int) cfg("juggernaut.strength-level", 3) - 1); want.add(PotionEffectType.STRENGTH);
            }
            if (is(k, Kind.HOPS)) {
                int str = (int) (sov ? Math.max(cfg("sovereign.strength-level", 1), cfg("sovereign.juggernaut-strength", 2)) : cfg("warlord.strength-level", 2));
                effect(p, PotionEffectType.STRENGTH, str - 1); want.add(PotionEffectType.STRENGTH);
                effect(p, PotionEffectType.SPEED, (int) cfg("warlord.swiftness-level", 2) - 1); want.add(PotionEffectType.SPEED);
                effect(p, PotionEffectType.FIRE_RESISTANCE, 0); want.add(PotionEffectType.FIRE_RESISTANCE);
                int res = (int) cfg("warlord.resistance-level", 1); // 2.0 buff: Resistance I for the Warlord (not the Sovereign)
                if (!sov && res > 0) { effect(p, PotionEffectType.RESISTANCE, res - 1); want.add(PotionEffectType.RESISTANCE); }
            }
            if (outlaw(p) && plugin.getConfig().getBoolean("abilities.outlaws.invisible", true)) {
                Long back = invisBackAt.get(p.getUniqueId());
                if (back != null && back > 0 && System.currentTimeMillis() >= back) { invisBackAt.remove(p.getUniqueId()); back = null; p.sendMessage(ChatColor.DARK_PURPLE + "You fade back into the shadows."); }
                Long fight = fightReveal.get(p.getUniqueId());
                if (fight != null && System.currentTimeMillis() >= fight) { fightReveal.remove(p.getUniqueId()); fight = null; p.sendMessage(ChatColor.DARK_PURPLE + "The fight is over: you fade back into the shadows."); }
                if (back == null && fight == null) { effect(p, PotionEffectType.INVISIBILITY, 0); want.add(PotionEffectType.INVISIBILITY); }
            }
        }
        for (PotionEffectType t : OURS) if (!want.contains(t)) {
            PotionEffect cur = p.getPotionEffect(t);
            if (cur != null && cur.isInfinite() && cur.isAmbient()) p.removePotionEffect(t); // only ours (endless + ambient)
        }
        if (anonymous(p)) mask(p); else unmask(p);
    }

    private static final List<PotionEffectType> OURS = List.of(PotionEffectType.STRENGTH, PotionEffectType.SPEED, PotionEffectType.FIRE_RESISTANCE, PotionEffectType.INVISIBILITY);

    /** 2.0: every ability holder is an OUTLAW (`abilities.outlaws.kinds`, default all five): invisible and nameless. */
    boolean outlaw(Kind k) {
        if (k == null) return false;
        List<String> kinds = plugin.getConfig().isList("abilities.outlaws.kinds") ? plugin.getConfig().getStringList("abilities.outlaws.kinds") : null;
        if (kinds == null || kinds.contains("shade")) return true;   // the old five-kind list = everyone
        for (String s : kinds) if (k.id.equalsIgnoreCase(s)) return true;
        return false;
    }

    /** The frost chill and its Swiftness are GONE (the owner removed them); `abilities.frost.chill: true` brings them back. */
    private boolean chill() { return plugin.getConfig().getBoolean("abilities.frost.chill", false); }
    /** Frostbite replaced Bedrock Combat (owner): `abilities.frost.bedrock-combat: true` brings the old combat back. */
    boolean bedrockCombat() { return plugin.getConfig().getBoolean("abilities.frost.bedrock-combat", false); }
    /** Every hit frostbites (`abilities.frostbite.enabled`). */
    private boolean frostbite() { return plugin.getConfig().getBoolean("abilities.frostbite.enabled", true); }
    private final Map<UUID, Long> frostFx = new HashMap<>();
    private final Map<UUID, Integer> sprintHits = new HashMap<>();

    boolean anonymous(Kind k) { return outlaw(k) && plugin.getConfig().getBoolean("abilities.outlaws.anonymous", true); }

    boolean anonymous(Player p) { return p != null && anonymous(of(p)) && !plain(p.getUniqueId()); }

    /** Players who unhid themselves with /hide (saved), and online ability holders who are in a faction: they keep the
     *  ability but aren't outlaws (real name, skin, tab line, armour; no forced invisibility). */
    private final Set<UUID> open = new HashSet<>(), inFaction = new HashSet<>();
    boolean plain(UUID id) { return open.contains(id) || inFaction.contains(id); }
    /** /hide off: showing as themselves (saved). */
    boolean isOpen(UUID id) { return open.contains(id); }
    /** An ability holder in a faction (not an outlaw while they're in it). */
    boolean inFactionNow(UUID id) { return inFaction.contains(id); }
    /** Has an outlaw ability at all (hidden or not). */
    boolean outlawHolder(Player p) { return p != null && outlaw(of(p)); }
    /** An outlaw by membership: holds an outlaw ability and isn't in a faction (unhidden with /hide off still counts).
     *  Only they may carry the Magic Mirror and the Outlaw Radar. */
    boolean outlawMember(Player p) { return outlawHolder(p) && !inFaction.contains(p.getUniqueId()); }
    /** /hide (false) and /hide off (true): saved, applied at once. */
    void setOpen(Player p, boolean show) {
        if (show) open.add(p.getUniqueId()); else open.remove(p.getUniqueId());
        save();
        apply(p);
    }
    /** When this outlaw fades back after a totem pop (ms), -1 = at respawn, 0 = not exposed. */
    long exposedUntil(UUID id) { Long t = invisBackAt.get(id); return t == null ? 0 : t; }
    /** An outlaw right now: has an outlaw ability, isn't in a faction and hasn't unhidden with /hide. */
    boolean outlaw(Player p) { return p != null && outlaw(of(p)) && !plain(p.getUniqueId()); }
    private java.lang.reflect.Method kingdomOf;
    private void factions() {
        inFaction.clear();
        if (owned.isEmpty() || !plugin.getConfig().getBoolean("abilities.outlaws.not-in-factions", true)) return;
        try {
            if (kingdomOf == null || !Bukkit.getPluginManager().isPluginEnabled("FaultlineKingdoms") || kingdomOf.getDeclaringClass().getClassLoader() != Bukkit.getPluginManager().getPlugin("FaultlineKingdoms").getClass().getClassLoader()) {
                org.bukkit.plugin.Plugin k = Bukkit.getPluginManager().getPlugin("FaultlineKingdoms");
                if (k == null || !k.isEnabled()) { kingdomOf = null; return; }
                kingdomOf = k.getClass().getMethod("kingdomOf", UUID.class);
            }
            for (Player p : Bukkit.getOnlinePlayers()) if (owned.containsKey(p.getUniqueId()) && (int) kingdomOf.invoke(null, p.getUniqueId()) > 0) inFaction.add(p.getUniqueId());
        } catch (ReflectiveOperationException | RuntimeException ex) { kingdomOf = null; }
    }

    /** One player's faction, right now (on join, before the every-second factions() pass has seen them). */
    void factionCheck(Player p) {
        if (p == null || !owned.containsKey(p.getUniqueId()) || !plugin.getConfig().getBoolean("abilities.outlaws.not-in-factions", true)) return;
        try {
            org.bukkit.plugin.Plugin k = Bukkit.getPluginManager().getPlugin("FaultlineKingdoms");
            if (k == null || !k.isEnabled()) return;
            if ((int) k.getClass().getMethod("kingdomOf", UUID.class).invoke(null, p.getUniqueId()) > 0) inFaction.add(p.getUniqueId());
            else inFaction.remove(p.getUniqueId());
        } catch (ReflectiveOperationException | RuntimeException ignored) { }
    }

    /** A player popped this outlaw's totem and they're visible right now (back in the tab list too). */
    boolean revealed(UUID id) { Long t = invisBackAt.get(id); return t != null && (t < 0 || t > System.currentTimeMillis()); }

    /** A name as other plugins should show it: "???" for an anonymous outlaw (online or not), else the name. */
    String shown(String name) {
        if (name == null || !on()) return name;
        String n = name.startsWith("~") ? name.substring(1) : name;
        for (var e : names.entrySet()) {
            if (!e.getValue().equalsIgnoreCase(n)) continue;
            Kind k = owned.get(e.getKey());
            if (anonymous(k) && !plain(e.getKey())) return "???";
        }
        Player p = Bukkit.getPlayerExact(n);
        if (p != null && anonymous(p)) return "???";
        return name;
    }

    /** Like FaultlineKingdoms' own "Outlaw name" tab line, with the name hidden (bold ???). */
    static final String MASK = ChatColor.DARK_RED + "Outlaw " + ChatColor.RED + "" + ChatColor.BOLD + "???";
    static final String OLD_MASK = ChatColor.RED + "???";
    static final String OLD_MASK2 = ChatColor.DARK_RED + "Outlaw " + ChatColor.RED + "???";

    private final Map<UUID, Long> maskedAt = new HashMap<>();

    /** The player's profile shows the mask now (the wanted textures, or none when there's no mask skin). */
    private static boolean wearing(Player p, com.destroystokyo.paper.profile.ProfileProperty want) {
        try {
            String have = null;
            for (com.destroystokyo.paper.profile.ProfileProperty pp : p.getPlayerProfile().getProperties()) if ("textures".equals(pp.getName())) have = pp.getValue();
            return want == null ? have == null : want.getValue().equals(have);
        } catch (Throwable t) { return true; }
    }

    /** Which mask skin each outlaw is wearing now ("" = none / the default skin). */
    private final Map<UUID, String> maskedWith = new HashMap<>();

    /** The black "?" skin outlaws wear: a SIGNED textures property (the game shows unsigned skins of other players as the
     *  default one). From config `abilities.outlaws.mask-skin.value/signature`; set with /ability maskskin. */
    private com.destroystokyo.paper.profile.ProfileProperty maskSkin() {
        String v = plugin.getConfig().getString("abilities.outlaws.mask-skin.value", "");
        String sig = plugin.getConfig().getString("abilities.outlaws.mask-skin.signature", "");
        if (v == null || v.isBlank() || sig == null || sig.isBlank()) return null;
        return new com.destroystokyo.paper.profile.ProfileProperty("textures", v.trim(), sig.trim());
    }

    /** "Outlaw ???" in the tab list and the mask skin (or no skin = the default one), for everyone. */
    private void mask(Player p) {
        if (!MASK.equals(p.getPlayerListName())) p.setPlayerListName(MASK);
        com.destroystokyo.paper.profile.ProfileProperty want = maskSkin();
        String key = want == null ? "" : want.getValue();
        if (skins.containsKey(p.getUniqueId()) && key.equals(maskedWith.get(p.getUniqueId())) && wearing(p, want)) return;
        // Floodgate (Bedrock players) and skin plugins put a skin back AFTER join, over the mask: check it every second and
        // mask again, at most every 5 s (a profile change re-sends the player to everyone)
        Long last = maskedAt.get(p.getUniqueId());
        if (last != null && System.currentTimeMillis() - last < 5000) return;
        maskedAt.put(p.getUniqueId(), System.currentTimeMillis());
        try {
            com.destroystokyo.paper.profile.PlayerProfile prof = p.getPlayerProfile();
            com.destroystokyo.paper.profile.ProfileProperty tex = null;
            for (com.destroystokyo.paper.profile.ProfileProperty pp : prof.getProperties()) if ("textures".equals(pp.getName())) tex = pp;
            boolean mine = tex != null && want != null && want.getValue().equals(tex.getValue());
            // the real skin to give back later: the first one we saw, or a newer one Floodgate / a skin plugin put on since
            if (!skins.containsKey(p.getUniqueId()) || tex != null && !mine) skins.put(p.getUniqueId(), mine ? null : tex);
            maskedWith.put(p.getUniqueId(), key);
            if (want != null) prof.setProperty(want); else prof.removeProperty("textures");
            p.setPlayerProfile(prof);
        } catch (Throwable t) {
            skins.putIfAbsent(p.getUniqueId(), null); maskedWith.put(p.getUniqueId(), key);
            plugin.getLogger().warning("[Abilities] couldn't hide " + p.getName() + "'s skin: " + t);
        }
    }

    /** /ability maskskin <player>: copy that Mojang account's (signed) skin as the outlaws' mask. Off the main thread. */
    private void fetchMaskSkin(CommandSender s, String name) {
        s.sendMessage(ChatColor.GRAY + "Looking up " + name + "'s skin...");
        com.destroystokyo.paper.profile.PlayerProfile prof = Bukkit.createProfile(name);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean ok;
            try { ok = prof.complete(true); } catch (Throwable t) { ok = false; }
            com.destroystokyo.paper.profile.ProfileProperty tex = null;
            if (ok) for (com.destroystokyo.paper.profile.ProfileProperty pp : prof.getProperties())
                if ("textures".equals(pp.getName()) && pp.isSigned()) tex = pp;
            final com.destroystokyo.paper.profile.ProfileProperty got = tex;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (got == null) { s.sendMessage(ChatColor.RED + "Couldn't get a signed skin for " + name + " (no such account, or Mojang didn't answer)."); return; }
                setMaskSkin(got.getValue(), got.getSignature());
                s.sendMessage(ChatColor.GREEN + "Outlaws now wear " + name + "'s skin.");
            });
        });
    }

    private void setMaskSkin(String value, String signature) {
        plugin.getConfig().set("abilities.outlaws.mask-skin.value", value == null ? "" : value);
        plugin.getConfig().set("abilities.outlaws.mask-skin.signature", signature == null ? "" : signature);
        plugin.saveConfig();
        for (Player p : Bukkit.getOnlinePlayers()) if (anonymous(p)) mask(p);
    }

    /** Their real name and skin back (the ability was removed). */
    private void unmask(Player p) {
        String ln = p.getPlayerListName();
        if (MASK.equals(ln) || OLD_MASK.equals(ln) || OLD_MASK2.equals(ln)) p.setPlayerListName(null);
        maskedWith.remove(p.getUniqueId());
        if (!skins.containsKey(p.getUniqueId())) return;
        com.destroystokyo.paper.profile.ProfileProperty tex = skins.remove(p.getUniqueId());
        if (tex == null) return;
        try {
            com.destroystokyo.paper.profile.PlayerProfile prof = p.getPlayerProfile();
            prof.setProperty(tex);
            p.setPlayerProfile(prof);
        } catch (Throwable ignored) { }
    }

    /** Our modifier at exactly this amount (MULTIPLY_SCALAR_1); 0 = none. */
    private static void modifier(Player p, Attribute a, NamespacedKey key, double amount) { modifier(p, a, key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1); }

    private static void modifier(Player p, Attribute a, NamespacedKey key, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(a);
        if (inst == null) return;
        AttributeModifier have = null;
        for (AttributeModifier m : inst.getModifiers()) if (key.equals(m.getKey())) have = m;
        if (have != null && (amount == 0 || Math.abs(have.getAmount() - amount) > 1e-9 || have.getOperation() != op)) { inst.removeModifier(have); have = null; }
        if (have == null && amount != 0) inst.addModifier(new AttributeModifier(key, amount, op, EquipmentSlotGroup.ANY));
    }

    /** An endless effect at this level (hidden particles), unless a stronger one is running. */
    private static void effect(Player p, PotionEffectType t, int amp) {
        PotionEffect cur = p.getPotionEffect(t);
        if (cur != null && cur.getAmplifier() > amp && cur.isInfinite() && cur.isAmbient()) p.removePotionEffect(t); // ours, now weaker (a nerf)
        // a splash / drunk potion of the same level merged into ours: vanilla keeps the endless timer but drops the ambient flag
        // (the Watch then saw "Strength II forever from potion splash"): put our quiet one back
        else if (cur != null && cur.getAmplifier() == amp && cur.isInfinite() && !cur.isAmbient()) p.removePotionEffect(t);
        else if (cur != null && (cur.getAmplifier() > amp || cur.getAmplifier() == amp && cur.isInfinite())) return;
        p.addPotionEffect(new PotionEffect(t, PotionEffect.INFINITE_DURATION, amp, true, false, true));
    }

    /** Takes off everything an ability gave (removed, or a different one now). */
    void strip(Player p) {
        for (NamespacedKey key : List.of(speedKey, jumpKey, fallKey, mineKey, combatKey, scaleKey, slowKey)) for (Attribute a : List.of(Attribute.MOVEMENT_SPEED, Attribute.JUMP_STRENGTH, Attribute.SAFE_FALL_DISTANCE, Attribute.BLOCK_BREAK_SPEED, Attribute.ATTACK_SPEED, Attribute.SCALE))
            modifier(p, a, key, 0);
        for (PotionEffectType t : OURS) {
            PotionEffect cur = p.getPotionEffect(t);
            if (cur != null && cur.isInfinite() && cur.isAmbient()) p.removePotionEffect(t); // only ours (endless + ambient)
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (owned.containsKey(p.getUniqueId())) names.put(p.getUniqueId(), p.getName());
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) { strip(p); apply(p); if (engineer != null) engineer.syncRecipes(p); } }, 10L);
    }

    /** Players whose quit is being handled right now: a death during it = a combat-log kill (PvPManager kills loggers). */
    private final Set<UUID> quitting = new HashSet<>();

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuitStart(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        quitting.add(id);
        Bukkit.getScheduler().runTask(plugin, () -> quitting.remove(id));
    }

    /**
     * 2.0: an outlaw is only REVEALED two ways: a player pops their totem (onPop: visible for a while), or they die with no
     * totem to save them, killed by a player or by combat logging (PvPManager's logout kill): then their real head drops, 100%.
     * A dupe kick is never a reveal (DupeGuard marks it faultline_dupe_kick and takes them out of combat first), and a death
     * to mobs / falling / lava reveals nothing.
     */
    private void revealOnDeath(org.bukkit.event.entity.PlayerDeathEvent e, Player v, Player k) {
        if (!plugin.getConfig().getBoolean("abilities.outlaws.head-on-death", true)) return;
        if (v.hasMetadata("faultline_dupe_kick")) return;
        boolean byPlayer = (k != null && !k.equals(v)) || poppedByPlayer(v);
        boolean logged = quitting.contains(v.getUniqueId());
        if (!byPlayer && !logged) return;
        for (ItemStack d : e.getDrops())
            if (d != null && d.getType() == Material.PLAYER_HEAD && d.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta sm
                    && sm.getOwningPlayer() != null && v.getUniqueId().equals(sm.getOwningPlayer().getUniqueId())) return; // DropHeads did it
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta sm) {
            try { sm.setPlayerProfile(Bukkit.createProfile(v.getUniqueId(), v.getName())); } catch (Throwable t) { sm.setOwningPlayer(v); }
            sm.displayName(net.kyori.adventure.text.Component.text(v.getName() + "'s Head", net.kyori.adventure.text.format.NamedTextColor.YELLOW)
                    .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            head.setItemMeta(sm);
        }
        if (e.getKeepInventory()) v.getWorld().dropItemNaturally(v.getLocation(), head); else e.getDrops().add(head);
        plugin.getLogger().info("[Outlaws] " + v.getName() + " was revealed (" + (logged ? "combat logged" : "killed") + "): head dropped");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { frostReady.remove(e.getPlayer().getUniqueId()); skins.remove(e.getPlayer().getUniqueId()); maskedWith.remove(e.getPlayer().getUniqueId()); maskedAt.remove(e.getPlayer().getUniqueId()); }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        fightReveal.remove(p.getUniqueId());
        invisBackAt.remove(p.getUniqueId()); // Sin's invisibility is back after a death
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) apply(p); }, 2L);
    }

    void disable() { for (Player p : Bukkit.getOnlinePlayers()) { strip(p); unmask(p); } }

    // ---------------- SHADE: a totem pop takes the invisibility

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPop(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p) || !outlaw(p)) return;
        if (!poppedByPlayer(p)) return; // 2.0: ONLY a player popping the totem breaks the invisibility
        p.removePotionEffect(PotionEffectType.INVISIBILITY);
        double secs = plugin.getConfig().isSet("abilities.outlaws.visible-after-pop-seconds") ? cfg("outlaws.visible-after-pop-seconds", 300) : cfg("shade.invis-return-seconds", 300);
        invisBackAt.put(p.getUniqueId(), secs <= 0 ? -1L : System.currentTimeMillis() + (long) (secs * 1000));
        p.sendMessage(ChatColor.DARK_PURPLE + "Your totem broke the shadows: you're visible" + (secs > 0 ? " for " + (int) Math.round(secs / 60) + " min." : " until you respawn."));
    }

    /** NERF: hitting a player, or being hit by one, shows an outlaw for `outlaws.fight-reveal-seconds` 20. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFightReveal(EntityDamageByEntityEvent e) {
        double secs = plugin.getConfig().getDouble("abilities.outlaws.fight-reveal-seconds", 20);
        if (secs <= 0 || !(e.getEntity() instanceof Player victim)) return;
        Player by = TotemLimit.playerBehind(e.getDamager());
        if (by == null || by.equals(victim)) return;
        long until = System.currentTimeMillis() + (long) (secs * 1000);
        for (Player p : new Player[]{victim, by}) {
            if (!outlaw(p)) continue;
            Long was = fightReveal.put(p.getUniqueId(), until);
            if (was == null) {
                p.removePotionEffect(PotionEffectType.INVISIBILITY);
                p.sendActionBar(net.kyori.adventure.text.Component.text("Fighting reveals you.", net.kyori.adventure.text.format.NamedTextColor.DARK_PURPLE));
            }
        }
    }

    private static boolean poppedByPlayer(Player p) {
        org.bukkit.event.entity.EntityDamageEvent last = p.getLastDamageCause();
        if (!(last instanceof EntityDamageByEntityEvent ed)) return false;
        Player by = TotemLimit.playerBehind(ed.getDamager());
        return by != null && !by.equals(p);
    }

    /** 2.0: outlaws die as "???": "??? has died" when no player did it, else "??? was slain by X" (X is ??? too if an outlaw). */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(org.bukkit.event.entity.PlayerDeathEvent e) {
        Player v = e.getEntity();
        Player k = v.getKiller();
        boolean vAnon = anonymous(v), kAnon = k != null && anonymous(k);
        if (outlaw(v)) revealOnDeath(e, v, k);
        if (!vAnon && !kAnon) return;
        String vn = vAnon ? "???" : v.getName();
        if (k == null || k.equals(v)) { e.deathMessage(net.kyori.adventure.text.Component.text(vn + " has died")); return; }
        e.deathMessage(net.kyori.adventure.text.Component.text(vn + " was slain by " + (kAnon ? "???" : k.getName())));
    }

    // ---------------- FROST: switch between Bedrock and Java combat (sneak + F, or /ability pvp)

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(org.bukkit.event.player.PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking() || !is(pw(p), Kind.FROST) || !bedrockCombat()) return;
        e.setCancelled(true);
        togglePvp(p);
    }

    void togglePvp(Player p) {
        if (!javaCombat.remove(p.getUniqueId())) javaCombat.add(p.getUniqueId());
        save();
        apply(p);
        boolean bedrock = !javaCombat.contains(p.getUniqueId());
        p.sendActionBar(net.kyori.adventure.text.Component.text(bedrock ? "Bedrock combat: spam click (no cooldown)" : "Normal combat (attack cooldown)",
                bedrock ? net.kyori.adventure.text.format.NamedTextColor.AQUA : net.kyori.adventure.text.format.NamedTextColor.GRAY));
        p.playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_CHAIN, 1f, bedrock ? 1.6f : 0.8f);
    }

    // ---------------- FROST: hits frostbite

    private static Player shooterOf(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    /** FROSTBITE in Bedrock combat: every melee hit is a SPRINT hit (the extra knockback, sprinting or not), and a hit
     *  while in the air (jumping, falling) is a CRIT (x1.5) every time, so jump + spam click = a crit each click. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBedrockHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity victim) || victim.equals(p)) return;
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (!is(pw(p), Kind.FROST) || !bedrockCombat() || javaCombat.contains(p.getUniqueId())) return;
        if (victim instanceof ArmorStand || victim.isInvisible() && !(victim instanceof Player)) return;
        boolean crit = e.isCritical();
        if (!crit && plugin.getConfig().getBoolean("abilities.frost.air-crits", true) && airborne(p)) {
            e.setDamage(e.getDamage() * (of(p) == Kind.ALL ? cfg("sovereign.crit-multiplier", 1.2125) : tuned("frost.crit-multiplier", 1.5, 1.25, 1.4)));
            Location at = victim.getLocation().add(0, victim.getHeight() * 0.7, 0);
            victim.getWorld().spawnParticle(Particle.CRIT, at, 14, 0.3, 0.4, 0.3, 0.25);
            victim.getWorld().playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 1f, 1f);
        }
        // vanilla only gives the sprint knockback while sprinting (and the client stops sprinting after it): add it ourselves
        // NERF: only every 2nd hit carries the free sprint knockback (`frost.sprint-hit-every`)
        int every = Math.max(1, (int) tuned("frost.sprint-hit-every", 1, 2)), n = sprintHits.merge(p.getUniqueId(), 1, Integer::sum);
        if (!p.isSprinting() && n % every == 0 && plugin.getConfig().getBoolean("abilities.frost.always-sprint-hits", true)) {
            double kb = cfg("frost.sprint-knockback", 0.5);
            Vector dir = p.getLocation().getDirection().setY(0);
            if (dir.lengthSquared() < 1e-6) return;
            dir.normalize();
            AttributeInstance res = victim.getAttribute(Attribute.KNOCKBACK_RESISTANCE);
            double k = kb * (1 - Math.min(1, res == null ? 0 : res.getValue()));
            if (k <= 0) return;
            Bukkit.getScheduler().runTask(plugin, () -> { // after vanilla's own knockback
                if (!victim.isValid() || victim.isDead()) return;
                Vector v = victim.getVelocity().add(dir.clone().multiply(k));
                v.setY(Math.min(0.5, v.getY() + 0.1));
                Safe.vel(victim, v);
            });
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_KNOCKBACK, 0.8f, 1f);
        }
    }

    private boolean slamming;

    /** JUGGERNAUT: takes `juggernaut.resistance` 1.25x less damage from everything (damage / 1.25). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onJuggernautHurt(org.bukkit.event.entity.EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        Kind k = pw(p);
        if (k != Kind.LEAP && k != Kind.ALL) return;
        double r = Math.max(1.0, k == Kind.ALL ? cfg("sovereign.juggernaut-resistance", 1.17) : cfg("juggernaut.resistance", 1.25));
        e.setDamage(e.getDamage() / r);
    }

    /** LEAPING: a mace slam (a mace hit after falling 1.5+ blocks) also hits everything within `leap.slam-radius` 4.5 of the
     *  target for `leap.slam-share` 0.5 of the hit, and throws it outward. Never the slammer, their pets, or hidden hitboxes. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeapSlam(EntityDamageByEntityEvent e) {
        if (slamming || !(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity victim) || pw(p) != Kind.ALL) return; // 2.0: only the Sovereign keeps the old Leaping slam (Leaping became the Juggernaut)
        if (e.getCause() != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (p.getInventory().getItemInMainHand().getType() != Material.MACE || p.getFallDistance() < 1.5f) return;
        double r = cfg("leap.slam-radius", 4.5), dmg = e.getDamage() * (of(p) == Kind.ALL ? cfg("sovereign.slam-share", 0.5525) : cfg("leap.slam-share", 0.5)), push = cfg("leap.slam-knockback", 0.9);
        Location at = victim.getLocation();
        at.getWorld().spawnParticle(Particle.EXPLOSION, at.clone().add(0, 0.3, 0), 3, r * 0.3, 0.1, r * 0.3, 0);
        at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 0.2, 0), 60, r * 0.45, 0.1, r * 0.45, 0.05);
        at.getWorld().playSound(at, Sound.ITEM_MACE_SMASH_GROUND_HEAVY, 1.4f, 0.8f);
        slamming = true;
        try {
            for (org.bukkit.entity.Entity o : victim.getNearbyEntities(r, r * 0.6, r)) {
                if (!(o instanceof LivingEntity le) || le.equals(p) || le instanceof ArmorStand || le.isInvisible() && !(le instanceof Player)) continue;
                if (le instanceof org.bukkit.entity.Tameable t && p.equals(t.getOwner())) continue;
                if (le instanceof Player op && (op.getGameMode() == GameMode.CREATIVE || op.getGameMode() == GameMode.SPECTATOR)) continue;
                le.damage(dmg, p);
                Vector v = le.getLocation().toVector().subtract(at.toVector()).setY(0);
                if (v.lengthSquared() < 1e-4) continue;
                Safe.vel(le, v.normalize().multiply(push).setY(0.45));
            }
        } finally { slamming = false; }
    }

    /** Off the ground in a jump / fall (not swimming, climbing, riding, flying or gliding). */
    @SuppressWarnings("deprecation")
    private static boolean airborne(Player p) {
        if (p.isOnGround() || p.isInWater() || p.isClimbing() || p.isInsideVehicle() || p.isFlying() || p.isGliding()) return false;
        return true; // the whole jump counts, going up too (vanilla only crits on the way down)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof LivingEntity victim) || victim instanceof ArmorStand || victim.isInvisible() && !(victim instanceof Player)) return;
        Player p = shooterOf(e.getDamager());
        if (p == null || p.equals(victim) || !is(pw(p), Kind.FROST)) return;
        if (!chill()) { if (frostbite()) frostbite(p, victim); return; }
        long now = tick; // server ticks (lag stretches it like the fight itself)
        Long ready = frostReady.get(victim.getUniqueId());
        if (ready != null && now < ready) return;
        // 2.0 BUFF (after the nerf; any older default reads as the new one): 25% a hit, once every 4 s a victim, Slowness I 2.5 s
        if (Math.random() >= tuned("frost.chance", 0.25, 0.5, 0.12)) return;
        frostReady.put(victim.getUniqueId(), now + (long) (tuned("frost.cooldown-seconds", 4, 1.5, 8) * 20));
        int ticks = (int) (tuned("frost.seconds", 2.5, 3, 1.5) * 20);
        int amp = Math.max(0, (int) cfg("frost.slowness-level", 1) - 1);
        PotionEffect cur = victim.getPotionEffect(PotionEffectType.SLOWNESS);
        if (cur == null || cur.getAmplifier() <= amp) victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amp, false, true, true));
        try { victim.setFreezeTicks(Math.min(victim.getMaxFreezeTicks() - 1, Math.max(victim.getFreezeTicks(), 0) + ticks)); } catch (Throwable ignored) { }
        Location at = victim.getLocation().add(0, victim.getHeight() * 0.6, 0);
        victim.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 18, 0.3, 0.5, 0.3, 0.02);
        victim.getWorld().playSound(at, Sound.BLOCK_GLASS_BREAK, 0.7f, 1.6f);
        if (victim instanceof Player v) v.sendActionBar(net.kyori.adventure.text.Component.text("Frostbitten!", net.kyori.adventure.text.format.NamedTextColor.AQUA));
    }

    /** FROSTBITE (replaced Bedrock Combat): every hit (melee, arrows, tridents) = Slowness `frostbite.slowness-level` I for
     *  `frostbite.seconds` 2 (refreshed by each hit, never cuts a stronger slowness) and the powder-snow freeze screen
     *  (freeze ticks kept one under full, so no freeze damage; it thaws over ~3 s). Mobs too, never armor stands / hitboxes. */
    private void frostbite(Player p, LivingEntity victim) {
        if (victim instanceof Player vp && (vp.getGameMode() == GameMode.CREATIVE || vp.getGameMode() == GameMode.SPECTATOR)) return;
        int ticks = (int) (cfg("frostbite.seconds", 2.0) * 20);
        int amp = Math.max(0, (int) cfg("frostbite.slowness-level", 1) - 1);
        PotionEffect cur = victim.getPotionEffect(PotionEffectType.SLOWNESS);
        if (cur == null || cur.getAmplifier() < amp || cur.getAmplifier() == amp && !cur.isInfinite() && cur.getDuration() < ticks)
            victim.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, amp, false, true, true));
        if (plugin.getConfig().getBoolean("abilities.frostbite.freeze-screen", true)) {
            try { victim.setFreezeTicks(Math.max(victim.getFreezeTicks(), victim.getMaxFreezeTicks() - 1)); } catch (Throwable ignored) { }
        }
        Long last = frostFx.get(victim.getUniqueId());
        if (last != null && tick - last < 10) return; // particles / sound at most twice a second per victim
        frostFx.put(victim.getUniqueId(), tick);
        Location at = victim.getLocation().add(0, victim.getHeight() * 0.6, 0);
        victim.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 16, 0.3, 0.5, 0.3, 0.02);
        victim.getWorld().playSound(at, Sound.BLOCK_POWDER_SNOW_STEP, 1f, 1.4f);
        if (victim instanceof Player v) v.sendActionBar(net.kyori.adventure.text.Component.text("Frostbitten!", net.kyori.adventure.text.format.NamedTextColor.AQUA));
    }

    // ---------------- AIM: homing arrows + wall bounces

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onShoot(ProjectileLaunchEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow arrow) || !(arrow.getShooter() instanceof Player p) || (pw(p) == null || !pw(p).archer())) return;
        arrow.getPersistentDataContainer().set(arrowKey, PersistentDataType.INTEGER, (int) cfg("aim.bounces", 2));
        Bukkit.getScheduler().runTask(plugin, () -> { // its velocity is set by now
            if (!arrow.isValid()) return;
            LivingEntity t = pick(p.getEyeLocation(), p.getEyeLocation().getDirection(), p, cfg("aim.cone-degrees", 14), cfg("aim.range", 64));
            if (t != null) homing.put(arrow.getUniqueId(), new Homing(arrow, t.getUniqueId(), tick + 100));
        });
    }

    /** The living thing nearest the aim line (within the cone) that the eye can see. */
    LivingEntity pick(Location eye, Vector dir, Player shooter, double coneDeg, double range) {
        dir = dir.clone().normalize();
        double cos = Math.cos(Math.toRadians(coneDeg));
        LivingEntity best = null; double bestScore = -1;
        for (Entity en : eye.getWorld().getNearbyEntities(eye, range, range, range)) {
            if (!(en instanceof LivingEntity le) || !valid(le, shooter)) continue;
            Vector to = aimPoint(le).toVector().subtract(eye.toVector());
            double d = to.length();
            if (d < 0.5 || d > range) continue;
            double c = to.multiply(1 / d).dot(dir);
            if (c < cos) continue;
            if (!clear(eye, aimPoint(le))) continue;
            double score = c - d / (range * 20) + (le instanceof Player ? 0.02 : 0); // straightest line, then nearest; players first
            if (score > bestScore) { bestScore = score; best = le; }
        }
        return best;
    }

    private static boolean valid(LivingEntity le, Player shooter) {
        if (le.equals(shooter) || le.isDead() || le instanceof ArmorStand || le.isInvisible()) return false;
        if (le instanceof Player o && (o.getGameMode() == GameMode.SPECTATOR || o.getGameMode() == GameMode.CREATIVE)) return false;
        if (le instanceof Tameable t && shooter.equals(t.getOwner())) return false;
        for (String tag : le.getScoreboardTags()) if (tag.contains("hitbox") || tag.equals("faultline_bedrock_stand")) return false;
        return true;
    }

    private static Location aimPoint(LivingEntity le) { return le.getLocation().add(0, le.getHeight() * 0.6, 0); }

    /** No solid block between the two points (a block walk). */
    private static boolean clear(Location a, Location b) {
        Vector d = b.toVector().subtract(a.toVector());
        double len = d.length();
        if (len < 1e-3) return true;
        d.multiply(1 / len);
        World w = a.getWorld();
        for (double t = 0.4; t < len - 0.4; t += 0.4) {
            double x = a.getX() + d.getX() * t, y = a.getY() + d.getY() * t, z = a.getZ() + d.getZ() * t;
            int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
            if (!w.isChunkLoaded(bx >> 4, bz >> 4)) return false;
            if (w.getBlockAt(bx, by, bz).getType().isOccluding()) return false;
        }
        return true;
    }

    /** Every tick: each locked arrow turns toward its target, keeping its speed. */
    private void steer() {
        double turn = Math.max(0.05, Math.min(1, cfg("aim.turn", 0.35)));
        for (Iterator<Homing> it = homing.values().iterator(); it.hasNext(); ) {
            Homing h = it.next();
            AbstractArrow a = h.arrow();
            Entity t = Bukkit.getEntity(h.target());
            if (!a.isValid() || a.isInBlock() || a.isOnGround() || tick > h.until() || !(t instanceof LivingEntity le) || le.isDead()
                    || t.getWorld() != a.getWorld() || t.getLocation().distanceSquared(a.getLocation()) > 128 * 128) { it.remove(); continue; }
            Vector v = a.getVelocity();
            double speed = v.length();
            if (speed < 0.2) { it.remove(); continue; }
            Vector want = aimPoint(le).toVector().subtract(a.getLocation().toVector());
            if (want.lengthSquared() < 1e-6) continue;
            Vector dir = v.multiply(1 / speed).multiply(1 - turn).add(want.normalize().multiply(turn));
            if (dir.lengthSquared() < 1e-6) continue;
            Safe.vel(a, dir.normalize().multiply(speed));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onArrowHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof AbstractArrow a) || e.getHitBlock() == null || e.isCancelled()) return;
        Integer left = a.getPersistentDataContainer().get(arrowKey, PersistentDataType.INTEGER);
        if (left == null || left <= 0 || !(a.getShooter() instanceof Player p) || pw(p) == null || !pw(p).archer()) return;
        BlockFace face = e.getHitBlockFace();
        Vector n = face == null ? new Vector() : face.getDirection();
        Location from = a.getLocation().add(n.clone().multiply(0.35));
        Homing was = homing.remove(a.getUniqueId());
        LivingEntity target = null;
        if (was != null && Bukkit.getEntity(was.target()) instanceof LivingEntity le && valid(le, p) && clear(from, aimPoint(le))
                && le.getLocation().distanceSquared(from) < cfg("aim.bounce-range", 32) * cfg("aim.bounce-range", 32)) target = le;
        if (target == null) { // anyone in sight of the bounce: a full circle around it
            double r = cfg("aim.bounce-range", 32), best = Double.MAX_VALUE;
            for (Entity en : from.getWorld().getNearbyEntities(from, r, r, r)) {
                if (!(en instanceof LivingEntity le) || !valid(le, p) || !clear(from, aimPoint(le))) continue;
                double d = le.getLocation().distanceSquared(from) - (le instanceof Player ? 64 : 0);
                if (d < best) { best = d; target = le; }
            }
        }
        if (target == null) return;
        LivingEntity tgt = target;
        double speed = Math.max(1.6, a.getVelocity().length() * 0.85);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!a.isValid()) return;
            try {
                AbstractArrow b = (AbstractArrow) from.getWorld().spawnEntity(from, a.getType(), false);
                b.setShooter(p);
                b.setDamage(a.getDamage());
                b.setCritical(a.isCritical());
                b.setPierceLevel(a.getPierceLevel());
                b.setFireTicks(a.getFireTicks());
                b.setPickupStatus(a.getPickupStatus());
                try { b.setItemStack(a.getItemStack()); } catch (Throwable ignored) { }
                if (a instanceof org.bukkit.entity.Arrow ta && b instanceof org.bukkit.entity.Arrow tb)
                    try { if (ta.getBasePotionType() != null) tb.setBasePotionType(ta.getBasePotionType()); } catch (Throwable ignored) { }
                b.getPersistentDataContainer().set(arrowKey, PersistentDataType.INTEGER, left - 1);
                Safe.vel(b, aimPoint(tgt).toVector().subtract(from.toVector()).normalize().multiply(speed));
                homing.put(b.getUniqueId(), new Homing(b, tgt.getUniqueId(), tick + 60));
                a.remove(); // the same arrow, carrying on: no extra arrow to pick up
                from.getWorld().spawnParticle(Particle.CRIT, from, 10, 0.1, 0.1, 0.1, 0.2);
                from.getWorld().playSound(from, Sound.ENTITY_ARROW_HIT, 0.8f, 1.6f);
            } catch (RuntimeException ex) { plugin.getLogger().warning("[Abilities] bounce: " + ex); }
        });
    }

    // ================================================================= /adminmenu + /ability

    static final class Menu implements InventoryHolder {
        Inventory inv;
        final List<UUID> heads = new ArrayList<>();
        @Override public Inventory getInventory() { return inv; }
    }

    void openMenu(Player p) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, 54, ChatColor.DARK_RED + "Admin Menu: Abilities");
        int slot = 2;
        for (Kind k : Kind.values()) m.inv.setItem(slot++, item(k));
        ItemStack info = new ItemStack(Material.BOOK);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(ChatColor.YELLOW + "How it works");
        im.setLore(List.of(ChatColor.GRAY + "Top row: click to get an ability item.", ChatColor.GRAY + "Right-clicking it gives that ability forever.",
                ChatColor.GRAY + "Row 3: the World Block (areas), faction compasses,", ChatColor.GRAY + "a Turret and a Wooden Wall (Engineer builds).", ChatColor.GRAY + "Heads below: players with an ability.", ChatColor.RED + "Click a head to REMOVE their ability."));
        info.setItemMeta(im);
        m.inv.setItem(8, info);
        // 1.3.38: row 2 = the legendary weapons + the admin-only bosses
        if (plugin.legendary != null) { int ls = 10; for (Legendary.Kind k : Legendary.Kind.values()) m.inv.setItem(ls++, plugin.legendary.item(k)); }
        if (plugin.chromeRunner != null) { m.inv.setItem(15, plugin.chromeRunner.chip(1)); m.inv.setItem(16, plugin.chromeRunner.spine()); }
        if (plugin.spiderNest != null) m.inv.setItem(17, plugin.spiderNest.menuItem()); // 1.3.44: carve a Spider Nest under you
        if (plugin.outlawMirror != null) m.inv.setItem(13, plugin.outlawMirror.item()); // the Outlaw Mirror (admins may keep one)
        if (plugin.outlawRadar != null) m.inv.setItem(14, plugin.outlawRadar.item()); // the Outlaw Radar (admins may keep one)
        // 2.0: row 3 = the kingdom compasses (give one to each king: it points to their abandoned kingdom)
        if (plugin.kingdomCompass != null) for (int k = 1; k <= 5; k++) m.inv.setItem(18 + k + 1, plugin.kingdomCompass.item(k));
        if (plugin.worldBlock != null) m.inv.setItem(18, plugin.worldBlock.tool()); // 2.0: the World Block (only here)
        if (engineer != null) { m.inv.setItem(19, engineer.healer()); m.inv.setItem(25, engineer.turret()); m.inv.setItem(26, engineer.wall()); } // the Engineer's builds
        if (plugin.mapBoard != null) { m.inv.setItem(0, plugin.mapBoard.item("overworld")); m.inv.setItem(1, plugin.mapBoard.item("nether")); m.inv.setItem(9, plugin.mapBoard.item("depths")); } // 2.0: Map Boards (only here)
        int s = 27;
        List<Map.Entry<UUID, Kind>> list = new ArrayList<>(owned.entrySet());
        list.sort(Comparator.comparing(e -> names.getOrDefault(e.getKey(), "?").toLowerCase(Locale.ROOT)));
        for (Map.Entry<UUID, Kind> e : list) {
            if (s >= 54) break;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            OfflinePlayer op = Bukkit.getOfflinePlayer(e.getKey());
            try { sm.setOwningPlayer(op); } catch (RuntimeException ignored) { }
            sm.setDisplayName(ChatColor.WHITE + names.getOrDefault(e.getKey(), "?"));
            sm.setLore(List.of(e.getValue().color + e.getValue().title, ChatColor.RED + "Click to remove it."));
            head.setItemMeta(sm);
            m.inv.setItem(s, head);
            m.heads.add(e.getKey());
            s++;
        }
        p.openInventory(m.inv);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu m)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != m.inv || !OwnerOnly.is(plugin, p, ADMIN)) return;
        int slot = e.getSlot();
        if (slot >= 2 && slot < 2 + Kind.values().length) {
            Kind k = Kind.values()[slot - 2];
            for (ItemStack left : p.getInventory().addItem(item(k)).values()) p.getWorld().dropItem(p.getLocation(), left);
            p.sendMessage(ChatColor.GREEN + "Got the " + k.title + " ability item.");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took a " + k.title + " item from /adminmenu");
        } else if (slot >= 10 && slot <= 16) {
            ItemStack it = m.inv.getItem(slot);
            if (it == null || it.getType().isAir()) return;
            for (ItemStack left : p.getInventory().addItem(it.clone()).values()) p.getWorld().dropItem(p.getLocation(), left);
            p.sendMessage(ChatColor.GREEN + "Got it.");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took slot " + slot + " from /adminmenu");
        } else if ((slot == 0 || slot == 1 || slot == 9) && plugin.mapBoard != null) {
            String kind = slot == 0 ? "overworld" : slot == 1 ? "nether" : "depths";
            for (ItemStack left : p.getInventory().addItem(plugin.mapBoard.item(kind)).values()) p.getWorld().dropItem(p.getLocation(), left);
            p.sendMessage(ChatColor.GOLD + "Map Board (" + MapBoard.title(kind) + "): " + ChatColor.GRAY + "right-click a wall; the block you click is its bottom-left corner.");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took a Map Board (" + kind + ") from /adminmenu");
        } else if (slot == 17 && plugin.spiderNest != null) {
            p.closeInventory();
            plugin.spiderNest.create(p);
        } else if (slot == 18 && plugin.worldBlock != null) {
            for (ItemStack left : p.getInventory().addItem(plugin.worldBlock.tool()).values()) p.getWorld().dropItem(p.getLocation(), left);
            p.sendMessage(ChatColor.AQUA + "World Block: " + ChatColor.GRAY + "right-click a block = pos 1, left-click a block = pos 2.");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took a World Block from /adminmenu");
        } else if (slot >= 20 && slot <= 24 && plugin.kingdomCompass != null) {
            int k = slot - 19;
            for (ItemStack left : p.getInventory().addItem(plugin.kingdomCompass.item(k)).values()) p.getWorld().dropItem(p.getLocation(), left);
            p.sendMessage(ChatColor.GREEN + "Got the " + KingdomCompass.NAMES[k - 1] + " Compass. Give it to their leader.");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took the " + KingdomCompass.NAMES[k - 1] + " Compass from /adminmenu");
        } else if ((slot == 19 || slot == 25 || slot == 26) && engineer != null) {
            ItemStack it = slot == 19 ? engineer.healer() : slot == 25 ? engineer.turret() : engineer.wall();
            for (ItemStack left : p.getInventory().addItem(it).values()) p.getWorld().dropItem(p.getLocation(), left);
            String n = slot == 19 ? "Healing Station" : slot == 25 ? "Turret" : "Wooden Wall";
            p.sendMessage(ChatColor.GREEN + "Got a " + n + ".");
            plugin.getLogger().info("[Abilities] " + p.getName() + " took a " + n + " from /adminmenu");
        } else if (slot >= 27 && slot - 27 < m.heads.size()) {
            UUID id = m.heads.get(slot - 27);
            String n = names.getOrDefault(id, "?");
            Kind k = owned.get(id);
            if (remove(id)) p.sendMessage(ChatColor.YELLOW + "Removed " + (k == null ? "the ability" : k.title) + " from " + n + ".");
            openMenu(p);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onMenuDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        boolean admin = OwnerOnly.is(plugin, s, ADMIN); // 2.0: only the owner knows who the outlaws are
        if (cmd.getName().equalsIgnoreCase("adminmenu")) {
            if (!admin) { s.sendMessage(ChatColor.RED + "Unknown command."); return true; }
            if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
            openMenu(p);
            return true;
        }
        // /ability
        if (a.length > 0 && a[0].equalsIgnoreCase("pvp") && s instanceof Player pp) {
            if (!is(of(pp), Kind.FROST) || !bedrockCombat()) pp.sendMessage(ChatColor.GRAY + "Bedrock combat is gone: Frostbite slows and freezes whoever you hit.");
            else togglePvp(pp);
            return true;
        }
        if (a.length == 0 || !admin) {
            if (!(s instanceof Player p)) { s.sendMessage("Usage: /ability list | remove <player> | give <player> <" + ids() + ">"); return true; }
            Kind k = owned.get(p.getUniqueId());
            if (k == null) p.sendMessage(ChatColor.GRAY + "You don't have an ability.");
            else if (!powers()) p.sendMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Outlaw" + ChatColor.GRAY + ": you're hidden (invisible, nameless, out of the tab list). Abilities are switched off.");
            else p.sendMessage(k.color + "" + ChatColor.BOLD + k.title + ChatColor.GRAY + ": " + k.line1 + " " + k.line2);
            if (admin) s.sendMessage(ChatColor.DARK_GRAY + "Admin: /adminmenu, /ability list | remove <player> | give <player> <" + ids() + ">");
            return true;
        }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                if (owned.isEmpty()) { s.sendMessage(ChatColor.GRAY + "Nobody has an ability."); return true; }
                for (Map.Entry<UUID, Kind> e : owned.entrySet())
                    s.sendMessage(ChatColor.WHITE + names.getOrDefault(e.getKey(), "?") + ChatColor.GRAY + " - " + e.getValue().color + e.getValue().title);
            }
            case "remove", "take" -> {
                if (a.length < 2) { s.sendMessage("Usage: /ability remove <player>"); return true; }
                UUID id = find(a[1]);
                if (id == null || !remove(id)) s.sendMessage(ChatColor.RED + a[1] + " has no ability.");
                else s.sendMessage(ChatColor.YELLOW + "Removed " + a[1] + "'s ability.");
            }
            case "give", "set" -> {
                if (a.length < 3) { s.sendMessage("Usage: /ability give <player> <" + ids() + ">"); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                Kind k = Kind.of(a[2]);
                if (t == null || k == null) { s.sendMessage(ChatColor.RED + "Player must be online, ability one of " + ids() + "."); return true; }
                grant(t.getUniqueId(), t.getName(), k);
                t.sendMessage(k.color + "" + ChatColor.BOLD + "You now have " + k.title + "!");
                s.sendMessage(ChatColor.GREEN + t.getName() + " now has " + k.title + ".");
            }
            case "item" -> {
                if (!(s instanceof Player p) || a.length < 2 || Kind.of(a[1]) == null) { s.sendMessage("Usage: /ability item <" + ids() + ">"); return true; }
                p.getInventory().addItem(item(Kind.of(a[1])));
            }
            case "maskskin", "skin" -> {
                if (a.length < 2) {
                    s.sendMessage(ChatColor.GRAY + "Outlaw skin: " + (maskSkin() == null ? "none (the default skin)" : "set") + ChatColor.DARK_GRAY
                            + ". /ability maskskin black | <account name> | <value> <signature> | clear");
                    return true;
                }
                if (a[1].equalsIgnoreCase("black")) { blackTries = 0; blackMask(s); return true; }
                plugin.getConfig().set("abilities.outlaws.mask-skin.black-done", true); // an admin's own choice: never replaced by itself
                if (a[1].equalsIgnoreCase("clear") || a[1].equalsIgnoreCase("none")) { setMaskSkin("", ""); s.sendMessage(ChatColor.YELLOW + "Outlaws wear the default skin again."); return true; }
                if (a.length >= 3) { setMaskSkin(a[1], a[2]); s.sendMessage(ChatColor.GREEN + "Outlaw skin set."); return true; }
                fetchMaskSkin(s, a[1]);
            }
            default -> s.sendMessage("Usage: /ability list | remove <player> | give <player> <" + ids() + "> | item <id> | maskskin <name|clear>");
        }
        return true;
    }

    private UUID find(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null && owned.containsKey(online.getUniqueId())) return online.getUniqueId();
        for (Map.Entry<UUID, String> e : names.entrySet()) if (e.getValue().equalsIgnoreCase(name)) return e.getKey();
        return null;
    }

    private static String ids() { StringBuilder b = new StringBuilder(); for (Kind k : Kind.values()) b.append(b.length() == 0 ? "" : "|").append(k.id); return b.toString(); }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!cmd.getName().equalsIgnoreCase("ability")) return List.of();
        if (!OwnerOnly.is(plugin, s, ADMIN)) return a.length == 1 && s instanceof Player p && is(of(p), Kind.FROST) ? List.of("pvp") : List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(List.of("list", "remove", "give", "item", "maskskin"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("maskskin")) out.addAll(List.of("black", "clear"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("remove")) out.addAll(names.values());
        else if (a.length == 2 && a[0].equalsIgnoreCase("give")) for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
        else if (a.length == 2 && a[0].equalsIgnoreCase("item") || a.length == 3 && a[0].equalsIgnoreCase("give")) for (Kind k : Kind.values()) out.add(k.id);
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
