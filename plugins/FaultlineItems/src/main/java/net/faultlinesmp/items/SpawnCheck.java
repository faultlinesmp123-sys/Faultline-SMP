package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Difficulty;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.entity.SpawnCategory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 2.0: "no mobs spawn at all". Finds out why. Every natural spawn attempt (NATURAL / CHUNK_GEN / PATROL / REINFORCEMENTS) is
 * watched at every listener priority: the first priority that sees it cancelled says which round of plugins cancelled it
 * (vanilla doesn't fire the event at all when it isn't trying to spawn, so ZERO attempts = the game itself isn't spawning:
 * difficulty, the game rule, spawn limits or a full mob cap). {@code /mobspawns check} prints the lot, and every 5 minutes
 * with players online and no natural attempt in the main world a warning goes to the console.
 */
final class SpawnCheck implements Listener {
    private static final EventPriority[] ORDER = {EventPriority.LOWEST, EventPriority.LOW, EventPriority.NORMAL,
            EventPriority.HIGH, EventPriority.HIGHEST, EventPriority.MONITOR};
    private final FaultlineItems plugin;
    /** Since the last reset: attempts, and per stage how many were first seen cancelled there (index = priority it was seen at). */
    private long attempts, allowed;
    private final long[] cancelledBefore = new long[ORDER.length];
    private final Map<String, Long> byType = new HashMap<>();
    private long since = System.currentTimeMillis();
    private final Map<CreatureSpawnEvent, Integer> seen = new java.util.WeakHashMap<>();

    SpawnCheck(FaultlineItems plugin) {
        this.plugin = plugin;
        Bukkit.getScheduler().runTaskTimer(plugin, this::watch, 20L * 300, 20L * 300);
    }

    private static boolean natural(SpawnReason r) {
        return r == SpawnReason.NATURAL || r == SpawnReason.CHUNK_GEN || r == SpawnReason.PATROL || r == SpawnReason.REINFORCEMENTS;
    }

    private void at(CreatureSpawnEvent e, int stage) {
        if (!natural(e.getSpawnReason())) return;
        if (stage == 0) { attempts++; byType.merge(e.getEntityType().name(), 1L, Long::sum); }
        if (e.isCancelled() && !seen.containsKey(e)) { seen.put(e, stage); cancelledBefore[stage]++; }
        if (stage == ORDER.length - 1 && !e.isCancelled()) allowed++;
    }

    @EventHandler(priority = EventPriority.LOWEST) public void s0(CreatureSpawnEvent e) { at(e, 0); }
    @EventHandler(priority = EventPriority.LOW) public void s1(CreatureSpawnEvent e) { at(e, 1); }
    @EventHandler(priority = EventPriority.NORMAL) public void s2(CreatureSpawnEvent e) { at(e, 2); }
    @EventHandler(priority = EventPriority.HIGH) public void s3(CreatureSpawnEvent e) { at(e, 3); }
    @EventHandler(priority = EventPriority.HIGHEST) public void s4(CreatureSpawnEvent e) { at(e, 4); }
    @EventHandler(priority = EventPriority.MONITOR) public void s5(CreatureSpawnEvent e) { at(e, 5); }

    private void reset() { attempts = 0; allowed = 0; java.util.Arrays.fill(cancelledBefore, 0); byType.clear(); since = System.currentTimeMillis(); }

    private void watch() {
        World main = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
        if (main != null && !main.getPlayers().isEmpty() && attempts == 0) {
            plugin.getLogger().warning("[Spawns] players are online but the game made NO natural spawn attempt in 5 minutes. "
                    + String.join(" | ", problems(main)));
        }
        reset();
    }

    @SuppressWarnings({"deprecation", "removal"})
    static List<String> problems(World w) {
        List<String> out = new ArrayList<>();
        if (w.getDifficulty() == Difficulty.PEACEFUL) out.add("difficulty is PEACEFUL (no monsters)");
        try { if (Boolean.FALSE.equals(w.getGameRuleValue(GameRule.DO_MOB_SPAWNING))) out.add("the mob spawning game rule is OFF"); } catch (Throwable ignored) { }
        try { if (!w.getAllowMonsters()) out.add("monster spawning is OFF for this world"); if (!w.getAllowAnimals()) out.add("animal spawning is OFF for this world"); } catch (Throwable ignored) { }
        try {
            if (w.getSpawnLimit(SpawnCategory.MONSTER) == 0) out.add("monster spawn limit is 0 (bukkit.yml / paper world config)");
            if (w.getTicksPerSpawns(SpawnCategory.MONSTER) <= 0) out.add("ticks-per monster-spawns is 0 or less (never spawns)");
            if (w.getSpawnLimit(SpawnCategory.ANIMAL) == 0) out.add("animal spawn limit is 0");
        } catch (Throwable ignored) { }
        if (out.isEmpty()) out.add("difficulty, game rule and spawn limits look normal");
        return out;
    }

    @SuppressWarnings({"deprecation", "removal"})
    void report(CommandSender s) {
        World w = s instanceof Player p ? p.getWorld() : Bukkit.getWorlds().get(0);
        s.sendMessage(ChatColor.GOLD + "=== Mob spawning in " + w.getName() + " ===");
        s.sendMessage(ChatColor.YELLOW + "Difficulty: " + ChatColor.WHITE + w.getDifficulty());
        try { s.sendMessage(ChatColor.YELLOW + "Mob spawning game rule: " + ChatColor.WHITE + w.getGameRuleValue(GameRule.DO_MOB_SPAWNING)); } catch (Throwable ignored) { }
        try { s.sendMessage(ChatColor.YELLOW + "Allow monsters / animals: " + ChatColor.WHITE + w.getAllowMonsters() + " / " + w.getAllowAnimals()); } catch (Throwable ignored) { }
        try {
            StringBuilder lim = new StringBuilder();
            for (SpawnCategory c : new SpawnCategory[]{SpawnCategory.MONSTER, SpawnCategory.ANIMAL, SpawnCategory.WATER_ANIMAL, SpawnCategory.AMBIENT})
                lim.append(c.name().toLowerCase()).append(' ').append(w.getSpawnLimit(c)).append(" every ").append(w.getTicksPerSpawns(c)).append("t  ");
            s.sendMessage(ChatColor.YELLOW + "Limits: " + ChatColor.WHITE + lim);
        } catch (Throwable ignored) { }
        // what fills the mob cap: the game only counts mobs that can despawn
        Map<SpawnCategory, Integer> cap = new EnumMap<>(SpawnCategory.class);
        Map<String, Integer> monsters = new HashMap<>();
        for (Entity en : w.getEntities()) {
            if (!(en instanceof Mob m) || m.isPersistent() || !m.getRemoveWhenFarAway()) continue;
            SpawnCategory c = en.getSpawnCategory();
            cap.merge(c, 1, Integer::sum);
            if (c == SpawnCategory.MONSTER) monsters.merge(en.getType().name() + (en.getScoreboardTags().stream().anyMatch(t -> t.startsWith("faultline")) ? "(ours)" : ""), 1, Integer::sum);
        }
        int players = Math.max(1, w.getPlayers().size());
        s.sendMessage(ChatColor.YELLOW + "Mobs counting toward the cap: " + ChatColor.WHITE + cap + ChatColor.GRAY + " (" + players + " players here)");
        if (!monsters.isEmpty()) {
            List<Map.Entry<String, Integer>> top = new ArrayList<>(monsters.entrySet());
            top.sort((a, b) -> b.getValue() - a.getValue());
            s.sendMessage(ChatColor.YELLOW + "Top monsters: " + ChatColor.WHITE + top.subList(0, Math.min(6, top.size())));
        }
        long secs = Math.max(1, (System.currentTimeMillis() - since) / 1000);
        s.sendMessage(ChatColor.YELLOW + "Natural spawn attempts in the last " + secs + " s (all worlds): " + ChatColor.WHITE + attempts
                + ChatColor.YELLOW + ", allowed " + ChatColor.WHITE + allowed);
        StringBuilder by = new StringBuilder();
        for (int i = 0; i < ORDER.length; i++) if (cancelledBefore[i] > 0) by.append("by ").append(i == 0 ? "LOWEST" : ORDER[i - 1].name()).append(": ").append(cancelledBefore[i]).append("  ");
        if (by.length() > 0) s.sendMessage(ChatColor.YELLOW + "Cancelled " + ChatColor.WHITE + by + ChatColor.GRAY + "(the plugin round that cancelled them)");
        if (!byType.isEmpty()) s.sendMessage(ChatColor.YELLOW + "Tried: " + ChatColor.WHITE + byType);
        for (String p : problems(w)) s.sendMessage(ChatColor.RED + "• " + ChatColor.WHITE + p);
        if (attempts == 0) s.sendMessage(ChatColor.RED + "The game isn't even TRYING to spawn mobs (no plugin is cancelling them): "
                + "check difficulty, the game rule, spawn-limits in bukkit.yml / config/paper-world-defaults.yml, or a full mob cap above.");
        else if (allowed == 0) s.sendMessage(ChatColor.RED + "The game tries, but every spawn is cancelled by a plugin (see 'Cancelled' above).");
    }
}
