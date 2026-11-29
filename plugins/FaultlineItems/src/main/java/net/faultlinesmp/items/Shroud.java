package net.faultlinesmp.items;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.TabCompleteEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * THE SHROUD (2.0, `abilities.shroud.*`, data shroud.yml): an OUTLAW-only "deep hide" toggled with /shroud (aliases
 * /hide, /outlawhide) or sneak + F while looking straight up. On top of the outlaws' usual invisibility and ??? tab name:
 *  - (ALL outlaws, shrouded or not:) OUT of the tab list for everyone but admins (op / items.outlaw.see / the owner), out of
 *    the server-list player sample and count, and a non-admin naming one in ANY command (/tpa, /msg, /tp...) gets "No player
 *    was found" (their names are dropped from tab completion too): only admins can teleport to them;
 *  - shrouded: their chat shows as ??? (admins see "??? (name)");
 *  - no join, leave or death lines in game;
 *  - no name tag over their head after a totem pop (a main-scoreboard team with name tags off);
 *  - metadata "faultline_shrouded": FaultlineIndex's Discord bridge skips their joins / leaves / deaths, leaves them out of
 *    the online count and writes ??? wherever their name appears; Kingdoms' head tag and the kill streak crown hide.
 * The state stays over relogs. Losing the ability (or the outlaw rule) ends it.
 */
final class Shroud implements Listener, CommandExecutor {

    static final String META = "faultline_shrouded";
    private static final String TEAM = "fl_shroud";

    private final FaultlineItems plugin;
    private final File file;
    /** Read from async chat, so concurrent. */
    private final Set<UUID> on = ConcurrentHashMap.newKeySet();

    Shroud(FaultlineItems plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shroud.yml");
        if (file.exists()) for (String s : SafeYaml.load(plugin, file).yaml.getStringList("shrouded"))
            try { on.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) { }
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("abilities.shroud.enabled", true); }

    private boolean outlaw(Player p) { return plugin.abilities != null && plugin.abilities.outlaw(plugin.abilities.of(p)); }

    /** Shrouded right now (and still allowed to be). */
    boolean is(Player p) { return p != null && on.contains(p.getUniqueId()) && enabled() && outlaw(p); }

    /** ADMINS (op, `items.outlaw.see`, or the owner) see outlaws in the tab list and may name them in commands. */
    boolean sees(CommandSender viewer) {
        return !(viewer instanceof Player) || viewer.isOp() || viewer.hasPermission("items.outlaw.see") || OwnerOnly.is(plugin, viewer, "items.abilities.admin");
    }

    /** Every outlaw is out of the tab list and can't be named in commands (`abilities.outlaws.hide-from-tab` / `hide-from-commands`). */
    private boolean tabHidden(Player p) { return plugin.getConfig().getBoolean("abilities.outlaws.hide-from-tab", true) && outlaw(p) || is(p); }

    private boolean cmdHidden(Player p) { return plugin.getConfig().getBoolean("abilities.outlaws.hide-from-commands", true) && outlaw(p) || is(p); }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("shrouded", on.stream().map(UUID::toString).toList());
        SafeYaml.write(plugin, file, y.saveToString());
    }

    void toggle(Player p) {
        if (!enabled()) { p.sendMessage(ChatColor.GRAY + "The shroud is turned off on this server."); return; }
        if (!outlaw(p)) { p.sendMessage(ChatColor.GRAY + "Only outlaws can shroud themselves."); return; }
        boolean now = !on.remove(p.getUniqueId());
        if (now) on.add(p.getUniqueId());
        save();
        refresh(p);
        p.sendActionBar(Component.text(now ? "Shrouded: gone from tab, chat and Discord" : "Shroud off", now ? NamedTextColor.DARK_PURPLE : NamedTextColor.GRAY));
        p.sendMessage(now ? ChatColor.DARK_PURPLE + "You're shrouded. Nobody sees you in the tab list, your chat shows as ???, and you don't join, leave or die in chat or on Discord. /shroud again to come out."
                : ChatColor.GRAY + "You're out of the shroud (still an outlaw: invisible, ??? in tab).");
        p.playSound(p.getLocation(), now ? Sound.ENTITY_ILLUSIONER_MIRROR_MOVE : Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 0.8f, now ? 0.6f : 1.4f);
    }

    /** Puts everything in line with the state: metadata, tab listing for each viewer, the name tag team. */
    private void refresh(Player p) {
        boolean hid = is(p), unlist = tabHidden(p);
        if (hid) { if (!p.hasMetadata(META)) p.setMetadata(META, new FixedMetadataValue(plugin, true)); }
        else if (p.hasMetadata(META)) p.removeMetadata(META, plugin);
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) list(o, p, !(unlist && !sees(o)));
        Team t = team();
        if (t != null) {
            boolean in = t.hasEntry(p.getName());
            if (hid && !in && Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(p.getName()) == null) t.addEntry(p.getName());
            else if (!hid && in) t.removeEntry(p.getName());
        }
    }

    private boolean listWarned;

    /** viewer's tab list shows / doesn't show p (never lists someone the viewer can't see: vanish). */
    private void list(Player viewer, Player p, boolean show) {
        try {
            boolean listed = viewer.isListed(p);
            if (!show && listed) viewer.unlistPlayer(p);
            else if (show && !listed && viewer.canSee(p)) viewer.listPlayer(p);
        } catch (Throwable t) {
            if (!listWarned) { listWarned = true; plugin.getLogger().warning("[Shroud] can't change the tab list: " + t); }
        }
    }

    private Team team() {
        try {
            Scoreboard sb = Bukkit.getScoreboardManager().getMainScoreboard();
            Team t = sb.getTeam(TEAM);
            if (t == null) { t = sb.registerNewTeam(TEAM); t.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER); }
            return t;
        } catch (Throwable e) { return null; }
    }

    /** Every second: ability lost = shroud ends; a viewer who arrived late gets the outlaw unlisted. */
    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    void disable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasMetadata(META)) p.removeMetadata(META, plugin);
            for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) list(o, p, true);
        }
        Team t = team();
        if (t != null) for (String e : Set.copyOf(t.getEntries())) t.removeEntry(e);
    }

    // ---------------------------------------------------------------- events

    /** The keybind: sneak + F while looking straight up (Frostbite's own sneak + F is looking anywhere else). */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!p.isSneaking() || p.getLocation().getPitch() > -60 || !enabled() || !outlaw(p)) return;
        e.setCancelled(true);
        toggle(p);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoinEarly(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (on.contains(p.getUniqueId()) && enabled() && outlaw(p)) p.setMetadata(META, new FixedMetadataValue(plugin, true));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (is(p)) e.joinMessage(null);
        refresh(p);
        // the newcomer must not see anyone already shrouded
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p) && tabHidden(o) && !sees(p)) list(p, o, false);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) for (Player o : Bukkit.getOnlinePlayers()) refresh(o); }, 10L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        if (is(e.getPlayer())) e.quitMessage(null);
    }

    /** After Abilities' "??? has died" (HIGH): a shrouded outlaw's death isn't announced at all. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        if (is(e.getEntity())) e.deathMessage(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!on.contains(id) || !e.getPlayer().hasMetadata(META)) return; // metadata = refresh() said yes on the main thread
        String real = e.getPlayer().getName();
        ChatRenderer old = e.renderer();
        e.renderer((source, name, message, viewer) -> {
            Component masked = Component.text("???", NamedTextColor.RED, TextDecoration.BOLD);
            if (viewer instanceof Player v && sees(v)) masked = masked.append(Component.text(" (" + real + ")", NamedTextColor.DARK_GRAY).decoration(TextDecoration.BOLD, false));
            return old.render(source, masked, message, viewer);
        });
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPing(PaperServerListPingEvent e) {
        int gone = 0;
        for (Player p : Bukkit.getOnlinePlayers()) if (p.hasMetadata(META) || tabHidden(p)) {
            gone++;
            UUID id = p.getUniqueId();
            e.getListedPlayers().removeIf(l -> id.equals(l.id()));
        }
        if (gone > 0) e.setNumPlayers(Math.max(0, e.getNumPlayers() - gone));
    }

    /** An outlaw's name in a non-admin's command (/tpa, /msg, /tp, /pay, /invsee...) = "No player was found". Their own name is fine. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommandLine(PlayerCommandPreprocessEvent e) {
        Player s = e.getPlayer();
        if (sees(s)) return;
        String[] parts = e.getMessage().split("\\s+");
        for (int i = 1; i < parts.length; i++) {
            String arg = parts[i];
            if (arg.length() < 3 || arg.length() > 16) continue;
            Player t = Bukkit.getPlayerExact(arg);
            if (t == null) for (Player o : Bukkit.getOnlinePlayers()) if (o.getName().equalsIgnoreCase(arg)) { t = o; break; }
            if (t == null || t.equals(s) || !cmdHidden(t)) continue;
            e.setCancelled(true);
            s.sendMessage(ChatColor.RED + "No player was found.");
            return;
        }
    }

    /** Plugin tab-completion never offers an outlaw's name to a non-admin (vanilla's comes from the tab list, which they're out of). */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTab(TabCompleteEvent e) {
        if (sees(e.getSender())) return;
        Set<String> hidden = new java.util.HashSet<>();
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(e.getSender()) && cmdHidden(o)) hidden.add(o.getName().toLowerCase(java.util.Locale.ROOT));
        if (hidden.isEmpty()) return;
        java.util.List<String> l = new java.util.ArrayList<>(e.getCompletions());
        if (l.removeIf(x -> hidden.contains(x.toLowerCase(java.util.Locale.ROOT)))) e.setCompletions(l);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!(s instanceof Player p)) { s.sendMessage("Players only."); return true; }
        toggle(p);
        return true;
    }
}
