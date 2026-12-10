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
final class Shroud implements Listener, CommandExecutor, org.bukkit.command.TabCompleter {

    static final String META = "faultline_shrouded";
    private static final String TEAM = "fl_shroud";

    private final FaultlineItems plugin;
    private final File file;
    /** Read from async chat, so concurrent. */
    private final Set<UUID> on = ConcurrentHashMap.newKeySet();
    /** Shrouded by the owner (/shroud <player> on): they can't come out themselves. */
    private final Set<UUID> forced = ConcurrentHashMap.newKeySet();
    /** Outlaws whose armour other players are being shown with the redstone Vex trim. */
    private final Set<UUID> trimmed = new java.util.HashSet<>();

    static final String ANON = "faultline_anon_outlaw";

    private static Set<UUID> plus(Set<UUID> s, UUID id) { java.util.Set<UUID> n = new java.util.HashSet<>(s); n.add(id); return Set.copyOf(n); }

    Shroud(FaultlineItems plugin) {
        this.plugin = plugin;
        OutlawNames.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shroud.yml");
        if (file.exists()) for (String s : SafeYaml.load(plugin, file).yaml.getStringList("shrouded"))
            try { on.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) { }
        if (file.exists()) for (String s : SafeYaml.load(plugin, file).yaml.getStringList("forced"))
            try { forced.add(UUID.fromString(s)); on.add(UUID.fromString(s)); } catch (IllegalArgumentException ignored) { }
        Bukkit.getScheduler().runTaskTimer(plugin, this::trimTick, 25L, 10L);
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        for (Player p : Bukkit.getOnlinePlayers()) refresh(p);
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("abilities.shroud.enabled", true); }

    private boolean outlaw(Player p) { return plugin.abilities != null && plugin.abilities.outlaw(p); }

    /** Kept in the shroud by the owner (can't come out). */
    boolean isForced(Player p) { return p != null && forced.contains(p.getUniqueId()); }

    /** Shrouded right now (and still allowed to be). */
    boolean is(Player p) { return p != null && on.contains(p.getUniqueId()) && enabled() && (outlaw(p) || owner(p)); }

    /** Anonymous to everyone right now: shrouded, or an anonymous hidden outlaw. Their chat is ???, no join / leave lines,
     *  and every broadcast names them ??? (OutlawNames). */
    boolean anon(Player p) {
        if (p == null) return false;
        if (is(p)) return true;
        return plugin.abilities != null && plugin.abilities.anonymous(p);
    }

    /** The owner (owner-only.users) may shroud themself and force outlaws into the shroud. */
    private boolean owner(CommandSender s) { return OwnerOnly.is(plugin, s, "items.abilities.admin"); }

    /** ADMINS (op, `items.outlaw.see`, or the owner) see outlaws in the tab list and may name them in commands. */
    boolean sees(CommandSender viewer) {
        return !(viewer instanceof Player) || viewer.isOp() || viewer.hasPermission("items.outlaw.see") || OwnerOnly.is(plugin, viewer, "items.abilities.admin");
    }

    /** Every outlaw is out of the tab list and can't be named in commands (`abilities.outlaws.hide-from-tab` / `hide-from-commands`). */
    /** Out of the tab list, unless a player popped their totem (revealed: back in the tab until they fade again). */
    private boolean tabHidden(Player p) {
        if (plugin.abilities != null && plugin.abilities.revealed(p.getUniqueId())) return false;
        return plugin.getConfig().getBoolean("abilities.outlaws.hide-from-tab", true) && outlaw(p) || is(p);
    }

    private boolean cmdHidden(Player p) { return plugin.getConfig().getBoolean("abilities.outlaws.hide-from-commands", true) && outlaw(p) || is(p); }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("shrouded", on.stream().map(UUID::toString).toList());
        y.set("forced", forced.stream().map(UUID::toString).toList());
        SafeYaml.write(plugin, file, y.saveToString());
    }

    void toggle(Player p) {
        if (!enabled()) { p.sendMessage(ChatColor.GRAY + "The shroud is turned off on this server."); return; }
        if (!outlaw(p) && !owner(p) && plugin.abilities != null && plugin.abilities.outlawHolder(p) && plugin.abilities.isOpen(p.getUniqueId())
                && plugin.hiding != null && !on.contains(p.getUniqueId())) plugin.hiding.hide(p, false); // /shroud while showing = hide first
        if (!outlaw(p) && !owner(p)) { p.sendMessage(ChatColor.GRAY + "Only hidden outlaws can shroud themselves" + (plugin.abilities != null && plugin.abilities.outlawHolder(p) ? " (you're in a faction)." : ".")); return; }
        if (forced.contains(p.getUniqueId())) { p.sendMessage(ChatColor.DARK_PURPLE + "You're kept in the shroud by an admin."); return; }
        set(p, !on.contains(p.getUniqueId()));
    }

    /** Puts p in / out of the shroud and tells them. */
    private void set(Player p, boolean now) {
        if (now) on.add(p.getUniqueId()); else on.remove(p.getUniqueId());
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
        if (anon(p)) { if (!p.hasMetadata(ANON)) p.setMetadata(ANON, new FixedMetadataValue(plugin, true)); }
        else if (p.hasMetadata(ANON)) p.removeMetadata(ANON, plugin);
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) list(o, p, !(unlist && !sees(o)));
        Team t = team();
        boolean tagless = hid || outlaw(p) && p.hasPotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY);
        if (t != null) {
            boolean in = t.hasEntry(p.getName());
            if (tagless && !in && Bukkit.getScoreboardManager().getMainScoreboard().getEntryTeam(p.getName()) == null) t.addEntry(p.getName());
            else if (!tagless && in) t.removeEntry(p.getName());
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
        java.util.Set<String> h = new java.util.HashSet<>(), an = new java.util.HashSet<>();
        java.util.Set<UUID> ids = new java.util.HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            refresh(p);
            if (cmdHidden(p)) h.add(p.getName().toLowerCase(java.util.Locale.ROOT));
            if (anon(p)) { ids.add(p.getUniqueId()); an.add(p.getName().toLowerCase(java.util.Locale.ROOT)); }
        }
        hiddenNames = h;
        OutlawNames.anon = Set.copyOf(ids);
        OutlawNames.anonNames = Set.copyOf(an);
    }

    /** Lower-case names of online outlaws hidden from commands; rebuilt every second on the main thread (read async). */
    private volatile java.util.Set<String> hiddenNames = java.util.Set.of();

    void disable() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasMetadata(META)) p.removeMetadata(META, plugin);
            if (p.hasMetadata(ANON)) p.removeMetadata(ANON, plugin);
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
        if (!p.isSneaking() || p.getLocation().getPitch() > -60 || !enabled() || !(outlaw(p) || owner(p))) return;
        e.setCancelled(true);
        toggle(p);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoinEarly(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (plugin.abilities != null) plugin.abilities.factionCheck(p);
        if (on.contains(p.getUniqueId()) && enabled() && outlaw(p)) p.setMetadata(META, new FixedMetadataValue(plugin, true));
        if (anon(p)) { p.setMetadata(ANON, new FixedMetadataValue(plugin, true)); OutlawNames.anon = plus(OutlawNames.anon, p.getUniqueId()); }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (is(p) || anon(p)) e.joinMessage(null); // an outlaw's join line + no tab entry = everyone knows
        refresh(p);
        // the newcomer must not see anyone already shrouded
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p) && tabHidden(o) && !sees(p)) list(p, o, false);
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) for (Player o : Bukkit.getOnlinePlayers()) refresh(o); }, 10L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent e) {
        if (is(e.getPlayer()) || anon(e.getPlayer())) e.quitMessage(null);
    }

    /** After Abilities' "??? has died" (HIGH): a shrouded outlaw's death isn't announced at all. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        if (is(e.getEntity())) e.deathMessage(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        if (!e.getPlayer().hasMetadata(META) && !e.getPlayer().hasMetadata(ANON)) return; // metadata = refresh() said yes on the main thread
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

    // ---------------------------------------------------------------- vanilla /msg /w /tell and /list

    private static final java.util.Set<String> MSG = java.util.Set.of("msg", "tell", "w", "whisper",
            "minecraft:msg", "minecraft:tell", "minecraft:w");

    /** The client fills vanilla's player argument of /msg /w /tell from its OWN player list (unlisted players are still in
     *  it), so the outlaw showed up in suggestions. For non-admins the argument node sent to them is swapped for a copy with
     *  a server-side suggestion provider (= "ask the server"), which {@link #onAsyncTab} answers without outlaws. The
     *  argument TYPE stays vanilla's, so signed chat in /msg keeps working. */
    @EventHandler
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onSendCommands(com.destroystokyo.paper.event.brigadier.AsyncPlayerSendCommandsEvent<?> e) {
        if (!(e.isAsynchronous() || !e.hasFiredAsync())) return;
        if (!plugin.getConfig().getBoolean("abilities.outlaws.hide-from-commands", true) || sees(e.getPlayer())) return;
        try {
            for (Object rootO : new java.util.ArrayList<Object>(e.getCommandNode().getChildren())) { com.mojang.brigadier.tree.CommandNode root = (com.mojang.brigadier.tree.CommandNode) rootO; {
                if (!MSG.contains(root.getName()) || root.getRedirect() != null) continue;
                for (Object o : new java.util.ArrayList<>(root.getChildren())) {
                    if (!(o instanceof com.mojang.brigadier.tree.ArgumentCommandNode arg) || arg.getCustomSuggestions() != null) continue;
                    com.mojang.brigadier.builder.RequiredArgumentBuilder b = com.mojang.brigadier.builder.RequiredArgumentBuilder
                            .argument(arg.getName(), arg.getType());
                    b.suggests(ASK);
                    b.requires(arg.getRequirement());
                    if (arg.getCommand() != null) b.executes(arg.getCommand());
                    if (arg.getRedirect() != null) b.forward(arg.getRedirect(), arg.getRedirectModifier(), arg.isFork());
                    com.mojang.brigadier.tree.CommandNode copy = b.build();
                    for (Object c : arg.getChildren()) copy.addChild((com.mojang.brigadier.tree.CommandNode) c);
                    drop(root, arg.getName());
                    root.addChild(copy);
                }
            }}
        } catch (Throwable t) {
            if (!warnedTree) { warnedTree = true; plugin.getLogger().warning("[Shroud] couldn't change the /msg suggestions: " + t); }
        }
    }
    private volatile boolean warnedTree;
    private static final com.mojang.brigadier.suggestion.SuggestionProvider<Object> ASK = (ctx, sb) -> sb.buildFuture();

    private static void drop(com.mojang.brigadier.tree.CommandNode<?> parent, String name) throws ReflectiveOperationException {
        for (String f : new String[]{"children", "arguments", "literals"}) {
            java.lang.reflect.Field fl = com.mojang.brigadier.tree.CommandNode.class.getDeclaredField(f);
            fl.setAccessible(true);
            ((java.util.Map<?, ?>) fl.get(parent)).remove(name);
        }
    }

    /** Answers the "ask the server" request for /msg /w /tell's player: everyone online the asker can see, minus outlaws. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAsyncTab(com.destroystokyo.paper.event.server.AsyncTabCompleteEvent e) {
        if (!e.isCommand() || sees(e.getSender())) return;
        String buf = e.getBuffer();
        if (buf.startsWith("/")) buf = buf.substring(1);
        int sp = buf.indexOf(' ');
        if (sp < 0) return;
        String label = buf.substring(0, sp).toLowerCase(java.util.Locale.ROOT);
        String rest = buf.substring(sp + 1);
        if (!MSG.contains(label) || rest.contains(" ")) return;
        java.util.Set<String> hide = hiddenNames;
        String pre = rest.toLowerCase(java.util.Locale.ROOT);
        Player me = e.getSender() instanceof Player p ? p : null;
        java.util.List<String> out = new java.util.ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) {
            String n = o.getName(), low = n.toLowerCase(java.util.Locale.ROOT);
            if (!low.startsWith(pre)) continue;
            if (me != null && !o.equals(me) && (hide.contains(low) || !me.canSee(o))) continue;
            out.add(n);
        }
        if (pre.isEmpty() || "@".startsWith(pre) || pre.startsWith("@")) for (String sel : new String[]{"@a", "@p", "@r", "@s"}) if (sel.startsWith(pre)) out.add(sel);
        e.setCompletions(out);
        e.setHandled(true);
    }

    /** Vanilla /list names everyone online: non-admins get the same line without outlaws. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onList(PlayerCommandPreprocessEvent e) {
        String m = e.getMessage().trim().toLowerCase(java.util.Locale.ROOT);
        if (!(m.equals("/list") || m.equals("/minecraft:list")) || sees(e.getPlayer())) return;
        if (!plugin.getConfig().getBoolean("abilities.outlaws.hide-from-commands", true)) return;
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Player o : Bukkit.getOnlinePlayers()) if (o.equals(e.getPlayer()) || (!cmdHidden(o) && e.getPlayer().canSee(o))) names.add(o.getName());
        e.setCancelled(true);
        e.getPlayer().sendMessage("There are " + names.size() + " of a max of " + Bukkit.getMaxPlayers() + " players online: " + String.join(", ", names));
    }

    // ---------------------------------------------------------------- the outlaw trim

    /** Every 10 ticks: an outlaw who is invisible shows their armour to everyone else with a REDSTONE VEX trim
     *  (`abilities.outlaws.trim`); out of invisibility (a totem popped) they get their real armour back. The wearer
     *  always sees their own. The server re-sends the real gear whenever it changes, so this keeps repainting it. */
    private void trimTick() {
        boolean onCfg = plugin.getConfig().getBoolean("abilities.outlaws.trim", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean want = onCfg && outlaw(p) && p.hasPotionEffect(org.bukkit.potion.PotionEffectType.INVISIBILITY)
                    && p.getGameMode() != org.bukkit.GameMode.SPECTATOR && !p.isDead();
            if (want) { trimmed.add(p.getUniqueId()); paint(p, true); }
            else if (trimmed.remove(p.getUniqueId())) paint(p, false);
        }
        trimmed.removeIf(id -> Bukkit.getPlayer(id) == null);
    }

    private static final org.bukkit.inventory.EquipmentSlot[] ARMOUR = {
            org.bukkit.inventory.EquipmentSlot.HEAD, org.bukkit.inventory.EquipmentSlot.CHEST,
            org.bukkit.inventory.EquipmentSlot.LEGS, org.bukkit.inventory.EquipmentSlot.FEET };

    private void paint(Player p, boolean trim) {
        java.util.Map<org.bukkit.inventory.EquipmentSlot, org.bukkit.inventory.ItemStack> gear = new java.util.EnumMap<>(org.bukkit.inventory.EquipmentSlot.class);
        org.bukkit.inventory.EntityEquipment eq = p.getEquipment();
        for (org.bukkit.inventory.EquipmentSlot slot : ARMOUR) {
            org.bukkit.inventory.ItemStack it = eq.getItem(slot);
            gear.put(slot, trim ? trimmed(it) : (it == null ? new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR) : it));
        }
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o.equals(p) || !o.getWorld().equals(p.getWorld())) continue;
            try { o.sendEquipmentChange(p, gear); } catch (Throwable ignored) { }
        }
    }

    /** A copy of the piece with the redstone Vex trim (pieces that can't take a trim, like an elytra, stay as they are). */
    private static org.bukkit.inventory.ItemStack trimmed(org.bukkit.inventory.ItemStack it) {
        if (it == null || it.getType().isAir()) return new org.bukkit.inventory.ItemStack(org.bukkit.Material.AIR);
        org.bukkit.inventory.ItemStack c = it.clone();
        try {
            if (c.getItemMeta() instanceof org.bukkit.inventory.meta.ArmorMeta am) {
                am.setTrim(new org.bukkit.inventory.meta.trim.ArmorTrim(org.bukkit.inventory.meta.trim.TrimMaterial.REDSTONE,
                        org.bukkit.inventory.meta.trim.TrimPattern.VEX));
                c.setItemMeta(am);
            }
        } catch (Throwable ignored) { }
        return c;
    }

    // ---------------------------------------------------------------- command

    /** /shroud = yourself (outlaws, and the owner). Owner / console: /shroud <player> [on|off] = force an outlaw in (they
     *  can't come out) or let them out; /shroud list. */
    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length >= 1 && owner(s)) {
            if (a[0].equalsIgnoreCase("list")) {
                StringBuilder b = new StringBuilder();
                for (Player o : Bukkit.getOnlinePlayers()) if (on.contains(o.getUniqueId()))
                    b.append(b.length() == 0 ? "" : ", ").append(o.getName()).append(forced.contains(o.getUniqueId()) ? " (forced)" : "");
                s.sendMessage(ChatColor.DARK_PURPLE + "Shrouded now: " + ChatColor.WHITE + (b.length() == 0 ? "nobody" : b));
                return true;
            }
            Player t = Bukkit.getPlayerExact(a[0]);
            if (t == null) for (Player o : Bukkit.getOnlinePlayers()) if (o.getName().equalsIgnoreCase(a[0])) t = o;
            if (t == null) { s.sendMessage(ChatColor.RED + a[0] + " isn't online."); return true; }
            if (!outlaw(t) && !owner(t)) { s.sendMessage(ChatColor.RED + t.getName() + " isn't an outlaw."); return true; }
            boolean now = a.length >= 2 ? a[1].equalsIgnoreCase("on") || a[1].equalsIgnoreCase("force")
                    : !on.contains(t.getUniqueId());
            if (now) forced.add(t.getUniqueId()); else forced.remove(t.getUniqueId());
            set(t, now);
            s.sendMessage(ChatColor.DARK_PURPLE + t.getName() + (now ? " is shrouded (forced: they can't come out)." : " is out of the shroud."));
            plugin.getLogger().info("[Shroud] " + s.getName() + (now ? " forced " : " released ") + t.getName());
            return true;
        }
        if (!(s instanceof Player p)) { s.sendMessage("Usage: shroud <player> [on|off] | list"); return true; }
        toggle(p);
        return true;
    }

    @Override
    public java.util.List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (!owner(s)) return java.util.List.of();
        java.util.List<String> out = new java.util.ArrayList<>();
        if (a.length == 1) { out.add("list"); for (Player o : Bukkit.getOnlinePlayers()) if (outlaw(o)) out.add(o.getName()); }
        else if (a.length == 2) out.addAll(java.util.List.of("on", "off"));
        String last = a[a.length - 1].toLowerCase(java.util.Locale.ROOT);
        out.removeIf(x -> !x.toLowerCase(java.util.Locale.ROOT).startsWith(last));
        return out;
    }
}
