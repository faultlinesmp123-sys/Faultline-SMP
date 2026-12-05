package net.faultlinesmp.items;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * /hide for OUTLAWS (2.0 overhaul). An outlaw is HIDDEN the moment they get an ability (invisible, "Outlaw ???" in tab,
 * the mask skin, the outlaw trim). The command:
 *   /hide          = into hiding (already hidden: your status; Bedrock: a menu, since Bedrock has no F key for the shroud)
 *   /hide off      = show as yourself (also /unhide); /hide shroud = the deeper shroud (same as /shroud); /hide status
 * While hidden:
 *   SMOKE VEIL     going in throws an ink + smoke cloud (others see you vanish into it); coming out, a flash
 *   SHADOW SENSE   someone looking right at you within 24 blocks (in sight) = an eye + where from in your action bar,
 *                  and a faint heartbeat (`abilities.outlaws.shadow-sense`)
 *   HUSH           sneaking = no footsteps (the entity's silent flag; `abilities.outlaws.hush`)
 *   EXPOSED        after a player pops your totem, a private red bar counts down to when you fade back
 */
final class Hiding implements CommandExecutor, TabCompleter, Listener {

    private final FaultlineItems plugin;
    private final Map<UUID, BossBar> bars = new HashMap<>();
    private final Map<UUID, Long> warned = new HashMap<>();
    private final java.util.Set<UUID> hushed = new java.util.HashSet<>();
    private long ticks;

    Hiding(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 5L);
    }

    private Abilities ab() { return plugin.abilities; }
    private boolean holder(Player p) { return ab() != null && ab().outlawHolder(p); }
    /** Hidden right now (an outlaw, not /hide off, not in a faction). */
    private boolean hidden(Player p) { return ab() != null && ab().outlaw(p); }
    private boolean cfg(String key) { return plugin.getConfig().getBoolean("abilities.outlaws." + key, true); }

    // ------------------------------------------------------------------ command

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        if (!holder(p)) { p.sendMessage(ChatColor.RED + "Unknown command."); return true; }
        String sub = label.equalsIgnoreCase("unhide") ? "off" : a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "off", "show", "unhide", "reveal" -> show(p);
            case "on", "in" -> hide(p, true);
            case "shroud", "deep" -> { if (plugin.shroud != null) plugin.shroud.toggle(p); }
            case "status", "info" -> status(p);
            case "help", "?" -> help(p);
            default -> {
                if (!hidden(p) && !ab().inFactionNow(p.getUniqueId())) hide(p, true);
                else if (Edition.bedrock(p)) form(p);
                else status(p);
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p) || !holder(p) || a.length != 1 || label.equalsIgnoreCase("unhide")) return List.of();
        List<String> out = new ArrayList<>(List.of("on", "off", "shroud", "status", "help"));
        out.removeIf(x -> !x.startsWith(a[0].toLowerCase(Locale.ROOT)));
        return out;
    }

    /** Into hiding (with the smoke veil). */
    void hide(Player p, boolean tell) {
        if (ab().inFactionNow(p.getUniqueId())) {
            p.sendMessage(ChatColor.GRAY + "You're in a faction, so you're not an outlaw and can't hide. Leave the faction to go into hiding. Your ability still works.");
            return;
        }
        if (hidden(p)) { if (tell) p.sendMessage(ChatColor.DARK_PURPLE + "You're already hidden. " + ChatColor.GRAY + "/hide off to show yourself, /hide shroud to go deeper."); return; }
        ab().setOpen(p, false);
        veil(p);
        if (tell) {
            p.sendTitle(ChatColor.DARK_PURPLE + "" + ChatColor.BOLD + "HIDDEN", ChatColor.GRAY + "the shadows take you", 5, 40, 15);
            p.sendMessage(ChatColor.DARK_PURPLE + "You're hidden: invisible, \"Outlaw ???\" in the tab list, no name, no skin. "
                    + ChatColor.GRAY + "/hide off to show yourself, /hide shroud to go deeper.");
        }
    }

    /** Out of hiding (with a flash). */
    void show(Player p) {
        if (ab().isOpen(p.getUniqueId())) { p.sendMessage(ChatColor.GRAY + "You already show as yourself. /hide to hide again."); return; }
        if (ab().inFactionNow(p.getUniqueId())) { p.sendMessage(ChatColor.GRAY + "You're in a faction, so you already show as yourself."); return; }
        if (plugin.shroud != null && plugin.shroud.isForced(p)) { p.sendMessage(ChatColor.DARK_PURPLE + "An admin keeps you in the shroud: you can't come out."); return; }
        if (plugin.shroud != null && plugin.shroud.is(p)) plugin.shroud.toggle(p); // the shroud goes with the hiding
        ab().setOpen(p, true);
        Location at = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.FLASH, at, 1, 0, 0, 0, 0, org.bukkit.Color.WHITE);
        p.getWorld().spawnParticle(Particle.END_ROD, at, 30, 0.3, 0.6, 0.3, 0.08);
        p.getWorld().playSound(at, Sound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 0.8f);
        p.getWorld().playSound(at, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
        p.sendTitle(ChatColor.YELLOW + "" + ChatColor.BOLD + "UNMASKED", ChatColor.GRAY + "you show as yourself", 5, 40, 15);
        p.sendMessage(ChatColor.YELLOW + "You show as yourself now: your name, skin, armour, no invisibility. " + ChatColor.GRAY + "/hide to vanish again.");
    }

    /** A brand-new outlaw (ability just granted): they're hidden already, this is the show. */
    void welcome(Player p) {
        veil(p);
        p.sendTitle(ChatColor.DARK_RED + "" + ChatColor.BOLD + "OUTLAW", ChatColor.GRAY + "you're hidden. /hide help", 10, 60, 20);
        p.sendMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "You're an OUTLAW now. " + ChatColor.GRAY
                + "You're hidden automatically: invisible, \"Outlaw ???\" in the tab list, no name, a masked skin. "
                + "Sneak = silent steps. You feel it when someone stares at you. " + ChatColor.DARK_PURPLE + "/hide off" + ChatColor.GRAY
                + " shows you as yourself, " + ChatColor.DARK_PURPLE + "/hide shroud" + ChatColor.GRAY + " hides you deeper (chat as ???).");
    }

    /** The SMOKE VEIL: an ink and smoke burst everyone nearby sees you vanish into. */
    private void veil(Player p) {
        Location at = p.getLocation().add(0, 1, 0);
        var w = p.getWorld();
        w.spawnParticle(Particle.SQUID_INK, at, 60, 0.6, 0.8, 0.6, 0.08);
        w.spawnParticle(Particle.LARGE_SMOKE, at, 40, 0.7, 0.9, 0.7, 0.03);
        w.spawnParticle(Particle.SOUL, at, 18, 0.5, 0.8, 0.5, 0.04);
        for (int i = 0; i < 16; i++) { // a ring of smoke rolling outwards along the ground
            double ang = i * Math.PI / 8;
            Location r = p.getLocation().add(Math.cos(ang) * 0.6, 0.1, Math.sin(ang) * 0.6);
            w.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, r, 0, Math.cos(ang) * 0.12, 0.01, Math.sin(ang) * 0.12, 1);
        }
        w.playSound(at, Sound.ENTITY_ILLUSIONER_CAST_SPELL, 1f, 0.6f);
        w.playSound(at, Sound.ENTITY_BAT_TAKEOFF, 0.8f, 0.7f);
        w.playSound(at, Sound.BLOCK_FIRE_EXTINGUISH, 0.6f, 0.5f);
    }

    private void help(Player p) {
        p.sendMessage(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Outlaws");
        p.sendMessage(ChatColor.DARK_PURPLE + "/hide" + ChatColor.GRAY + " vanish (you start hidden)  " + ChatColor.DARK_PURPLE + "/hide off" + ChatColor.GRAY + " show yourself");
        p.sendMessage(ChatColor.DARK_PURPLE + "/hide shroud" + ChatColor.GRAY + " deeper: off the tab list, chat as ???, no join/leave/death lines");
        p.sendMessage(ChatColor.DARK_PURPLE + "/hide status" + ChatColor.GRAY + " how hidden you are");
        p.sendMessage(ChatColor.GRAY + "Hidden: sneak = no footsteps; an " + ChatColor.WHITE + "eye" + ChatColor.GRAY + " in your action bar = someone is staring at you.");
        p.sendMessage(ChatColor.GRAY + "Only a PLAYER popping your totem exposes you (for a while), or dying to a player (your head drops).");
    }

    private void status(Player p) {
        UUID id = p.getUniqueId();
        String state;
        if (ab().inFactionNow(id)) state = ChatColor.GRAY + "in a faction (not an outlaw while you're in it)";
        else if (ab().isOpen(id)) state = ChatColor.YELLOW + "showing as yourself";
        else if (ab().revealed(id)) state = ChatColor.RED + "EXPOSED" + exposedLeft(id);
        else if (plugin.shroud != null && plugin.shroud.is(p)) state = ChatColor.DARK_PURPLE + "SHROUDED (the deepest hiding)";
        else state = ChatColor.DARK_PURPLE + "HIDDEN";
        p.sendMessage(ChatColor.DARK_RED + "Outlaw status: " + state);
        help(p);
    }

    private String exposedLeft(UUID id) {
        long t = ab().exposedUntil(id);
        if (t < 0) return " until you respawn";
        long s = Math.max(0, (t - System.currentTimeMillis()) / 1000);
        return " for " + s / 60 + ":" + String.format("%02d", s % 60);
    }

    /** Bedrock: buttons (no F key for the shroud, and typing sub-commands on a phone is a pain). */
    private void form(Player p) {
        boolean shr = plugin.shroud != null && plugin.shroud.is(p);
        List<String> b = List.of("Show myself", shr ? "Leave the shroud" : "Shroud (hide deeper)", "How it works", "Close");
        boolean ok = BedrockForms.menu(plugin, p, "Outlaw", "You're " + (ab().revealed(p.getUniqueId()) ? "EXPOSED" + ChatColor.stripColor(exposedLeft(p.getUniqueId()))
                : shr ? "SHROUDED" : "HIDDEN") + ".", b, i -> {
            if (!p.isOnline()) return;
            switch (i) {
                case 0 -> show(p);
                case 1 -> { if (plugin.shroud != null) plugin.shroud.toggle(p); }
                case 2 -> help(p);
                default -> { }
            }
        }, null);
        if (!ok) status(p);
    }

    // ------------------------------------------------------------------ while hidden

    private void tick() {
        ticks++;
        if (ab() == null) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean hid = hidden(p) && p.getGameMode() != GameMode.SPECTATOR && !p.isDead();
            hush(p, hid && p.isSneaking() && cfg("hush"));
            exposedBar(p);
            if (hid && ticks % 2 == 0 && cfg("shadow-sense") && p.hasPotionEffect(PotionEffectType.INVISIBILITY)) sense(p);
        }
    }

    /** HUSH: silent steps while sneaking. Only our own flag is ever cleared. */
    private void hush(Player p, boolean want) {
        if (want && !hushed.contains(p.getUniqueId())) { hushed.add(p.getUniqueId()); p.setSilent(true); }
        else if (!want && hushed.remove(p.getUniqueId())) p.setSilent(false);
    }

    /** SHADOW SENSE: anyone (not an outlaw, not spectating) staring right at you within 24 blocks, with nothing in between. */
    private void sense(Player p) {
        Location me = p.getLocation().add(0, 1, 0);
        Player watcher = null; double best = 99;
        for (Player o : p.getWorld().getPlayers()) {
            if (o.equals(p) || o.getGameMode() == GameMode.SPECTATOR || hidden(o)) continue;
            Location eye = o.getEyeLocation();
            double d = eye.distance(me);
            if (d > 24 || d < 1.5) continue;
            Vector to = me.toVector().subtract(eye.toVector()).normalize();
            double cos = to.dot(eye.getDirection());
            if (cos < Math.cos(Math.toRadians(Math.max(4, 14 - d * 0.4)))) continue; // a narrow cone, wider up close
            if (!o.hasLineOfSight(p)) continue;
            if (d < best) { best = d; watcher = o; }
        }
        if (watcher == null) return;
        Long last = warned.get(p.getUniqueId());
        long now = System.currentTimeMillis();
        if (last != null && now - last < 2000) return;
        warned.put(p.getUniqueId(), now);
        Vector from = watcher.getLocation().toVector().subtract(p.getLocation().toVector());
        p.sendActionBar(Component.text("👁 ", NamedTextColor.RED).append(Component.text("Someone is staring at you · "
                + dir(from) + " · " + (int) Math.round(best) + " blocks", NamedTextColor.GRAY)));
        p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.6f, 1.2f);
    }

    private static final String[] DIRS = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
    /** Which way a vector points, as a compass word (Minecraft: +z south, +x east). */
    static String dir(Vector v) {
        double a = Math.toDegrees(Math.atan2(-v.getX(), v.getZ())); // 0 = south, 90 = west
        return "from the " + DIRS[(int) Math.floorMod(Math.round(a / 45.0), 8L)];
    }

    /** EXPOSED: a private red bar counting down to fading back. */
    private void exposedBar(Player p) {
        UUID id = p.getUniqueId();
        long t = ab().exposedUntil(id);
        boolean exposed = holder(p) && !ab().isOpen(id) && ab().revealed(id);
        BossBar b = bars.get(id);
        if (!exposed) { if (b != null) { p.hideBossBar(b); bars.remove(id); } return; }
        double secs = plugin.getConfig().getDouble("abilities.outlaws.visible-after-pop-seconds", 300);
        float prog = t < 0 || secs <= 0 ? 1f : (float) Math.max(0, Math.min(1, (t - System.currentTimeMillis()) / (secs * 1000)));
        Component title = Component.text("EXPOSED", NamedTextColor.RED).append(Component.text(" · back in the shadows" + ChatColor.stripColor(exposedLeft(id)), NamedTextColor.GRAY));
        if (b == null) { b = BossBar.bossBar(title, prog, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10); bars.put(id, b); p.showBossBar(b); }
        else { b.name(title); b.progress(prog); }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (p.isSilent() && !p.isOp()) p.setSilent(false); // a crash while hushed left the flag in their save
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        if (hushed.remove(p.getUniqueId())) p.setSilent(false);
        BossBar b = bars.remove(p.getUniqueId());
        if (b != null) p.hideBossBar(b);
        warned.remove(p.getUniqueId());
    }

    void disable() {
        for (UUID id : hushed) { Player p = Bukkit.getPlayer(id); if (p != null) p.setSilent(false); }
        hushed.clear();
        for (Map.Entry<UUID, BossBar> e : bars.entrySet()) { Player p = Bukkit.getPlayer(e.getKey()); if (p != null) p.hideBossBar(e.getValue()); }
        bars.clear();
    }
}
