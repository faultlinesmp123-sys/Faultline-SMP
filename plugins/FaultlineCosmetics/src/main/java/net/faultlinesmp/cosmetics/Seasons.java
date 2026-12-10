package net.faultlinesmp.cosmetics;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.*;

/**
 * Seasonal cosmetics that come back every year. While a season runs (Halloween: October, Winter: December), hostile
 * mobs killed by players sometimes drop that season's currency (Candy / Presents), and the Seasonal Shop in /cosmetics
 * sells that season's cosmetics for it. Out of season they can't be bought, but whoever has one keeps it forever.
 */
final class Seasons implements Listener {

    /** One season, from config.yml (seasons.<id>), with defaults in the code so a server's old config still works. */
    record Season(String id, String name, String color, MonthDay start, MonthDay end, String token, String tokenName,
                  String tokenModel, double chance, int min, int max) {
        boolean contains(MonthDay d) {
            return start.isAfter(end) ? !d.isBefore(start) || !d.isAfter(end) : !d.isBefore(start) && !d.isAfter(end);
        }
    }

    static final org.bukkit.NamespacedKey TERRORS = new org.bukkit.NamespacedKey("faultlinebosses", "terrors");
    private final FaultlineCosmetics plugin;
    private final Random random = new Random();
    final LinkedHashMap<String, Season> seasons = new LinkedHashMap<>();

    Seasons(FaultlineCosmetics plugin) {
        this.plugin = plugin;
        load();
    }

    private static final Object[][] DEFAULTS = {
            {"halloween", "Halloween", "&6", "10-01", "11-02", "candy", "Candy", "season_candy", 0.02, 1, 1},
            {"winter", "Winter", "&b", "12-01", "01-06", "present", "Present", "season_present", 0.02, 1, 1}};

    void load() {
        seasons.clear();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("seasons");
        Set<String> ids = new LinkedHashSet<>();
        for (Object[] d : DEFAULTS) ids.add((String) d[0]);
        if (root != null) ids.addAll(root.getKeys(false));
        for (String id : ids) {
            Object[] d = Arrays.stream(DEFAULTS).filter(x -> x[0].equals(id)).findFirst()
                    .orElse(new Object[]{id, id, "&e", "01-01", "01-01", id, id, "season_" + id, 0.02, 1, 1});
            ConfigurationSection c = root == null ? null : root.getConfigurationSection(id);
            try {
                seasons.put(id, new Season(id, str(c, "name", (String) d[1]), str(c, "color", (String) d[2]),
                        day(str(c, "start", (String) d[3])), day(str(c, "end", (String) d[4])), str(c, "token", (String) d[5]),
                        str(c, "token-name", (String) d[6]), str(c, "token-model", (String) d[7]),
                        nerf(c == null ? (double) d[8] : c.getDouble("drop-chance", (double) d[8]), 0.08, (double) d[8]),
                        c == null ? (int) d[9] : c.getInt("drop-min", (int) d[9]),
                        (int) nerf(c == null ? (int) d[10] : c.getInt("drop-max", (int) d[10]), 2, (int) d[10])));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Season " + id + " has a bad date (use MM-DD), skipped: " + e.getMessage());
            }
        }
    }

    /** A server config still holding the OLD default (8%, 1-2 tokens) reads as the new one. */
    private static double nerf(double v, double old, double now) { return Math.abs(v - old) < 1e-9 ? now : v; }

    private static String str(ConfigurationSection c, String key, String def) { return c == null ? def : c.getString(key, def); }

    private static MonthDay day(String s) {
        String[] p = s.trim().split("-");
        return MonthDay.of(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
    }

    static MonthDay today() { return MonthDay.from(LocalDate.now(ZoneId.systemDefault())); }

    /** The season running now (or the one an admin forced with /cosmetic season), else null. */
    Season current() {
        String forced = plugin.getConfig().getString("force-season", "");
        if (forced != null && !forced.isBlank()) {
            if (forced.equalsIgnoreCase("off")) return null;
            Season s = seasons.get(forced.toLowerCase(Locale.ROOT));
            if (s != null) return s;
        }
        MonthDay d = today();
        for (Season s : seasons.values()) if (s.contains(d)) return s;
        return null;
    }

    /** The next season to start, and how many days until it does. */
    Map.Entry<Season, Integer> next() {
        LocalDate now = LocalDate.now(ZoneId.systemDefault());
        Season best = null; int bestDays = Integer.MAX_VALUE;
        for (Season s : seasons.values()) {
            LocalDate start = s.start().atYear(now.getYear());
            if (start.isBefore(now) || start.isEqual(now)) start = start.plusYears(1);
            int days = (int) java.time.temporal.ChronoUnit.DAYS.between(now, start);
            if (days < bestDays) { bestDays = days; best = s; }
        }
        return best == null ? null : Map.entry(best, bestDays);
    }

    static String when(Season s) {
        return monthName(s.start()) + " " + s.start().getDayOfMonth() + " - " + monthName(s.end()) + " " + s.end().getDayOfMonth();
    }

    private static String monthName(MonthDay d) {
        String m = d.getMonth().name();
        return m.charAt(0) + m.substring(1, 3).toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ the currency

    NamespacedKey key(Season s) { return new NamespacedKey(plugin, s.token()); }

    ItemStack token(Season s, int amount) {
        ItemStack it = new ItemStack(Material.PAPER, Math.max(1, amount));
        ItemMeta m = it.getItemMeta();
        m.displayName(FaultlineCosmetics.text(s.color() + "&l" + s.tokenName()));
        m.lore(List.of(FaultlineCosmetics.text("&7" + s.name() + " currency."),
                FaultlineCosmetics.text("&7Spend it in the &eSeasonal Shop &7(/cosmetics)."),
                FaultlineCosmetics.text("&8Only drops during " + s.name() + " (" + when(s) + ").")));
        if (opens(s)) {
            List<net.kyori.adventure.text.Component> l = new ArrayList<>(m.lore());
            l.add(FaultlineCosmetics.text("&eSneak + right-click to open one."));
            m.lore(l);
        }
        m.setItemModel(new NamespacedKey("faultline", s.tokenModel()));
        m.getPersistentDataContainer().set(key(s), PersistentDataType.BYTE, (byte) 1);
        m.addItemFlags(ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        it.setItemMeta(m);
        return it;
    }

    boolean isToken(ItemStack it, Season s) {
        return it != null && it.hasItemMeta() && it.getPersistentDataContainer().has(key(s), PersistentDataType.BYTE);
    }

    int count(Player p, Season s) {
        int n = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) if (isToken(it, s)) n += it.getAmount();
        return n;
    }

    /** Takes that many tokens out of their inventory (only if they have them all). */
    boolean take(Player p, Season s, int amount) {
        if (count(p, s) < amount) return false;
        ItemStack[] items = p.getInventory().getStorageContents();
        int left = amount;
        for (int i = 0; i < items.length && left > 0; i++) {
            if (!isToken(items[i], s)) continue;
            int use = Math.min(left, items[i].getAmount());
            items[i].setAmount(items[i].getAmount() - use);
            if (items[i].getAmount() <= 0) items[i] = null;
            left -= use;
        }
        p.getInventory().setStorageContents(items);
        return true;
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity dead = e.getEntity();
        Player killer = dead.getKiller();
        if (killer == null || !(dead instanceof Enemy) || killer.getGameMode() == GameMode.CREATIVE) return;
        // BUG FIX: spawner mob farms would have printed Candy/Presents (8% of every mob). Only naturally spawned mobs count.
        var why = dead.getEntitySpawnReason();
        if (why == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.SPAWNER || why == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.TRIAL_SPAWNER
                || why == org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason.SPAWNER_EGG) return;
        // FaultlineBosses' NIGHT OF TERRORS (world PDC faultlinebosses:terrors): Candy, five times as much
        boolean terrors = dead.getWorld().getPersistentDataContainer().has(TERRORS, org.bukkit.persistence.PersistentDataType.BYTE)
                || !Bukkit.getWorlds().isEmpty() && Bukkit.getWorlds().get(0).getPersistentDataContainer().has(TERRORS, org.bukkit.persistence.PersistentDataType.BYTE);
        Season s = terrors && seasons.containsKey("halloween") ? seasons.get("halloween") : current();
        if (s == null || random.nextDouble() >= s.chance()) return;
        int n = s.min() + random.nextInt(Math.max(1, s.max() - s.min() + 1));
        if (terrors) n *= 5;
        e.getDrops().add(token(s, n));
    }

    // ------------------------------------------------------------------ opening Presents

    /** Seasons whose token can be OPENED (seasons.<id>.openable; Presents by default). */
    boolean opens(Season s) {
        return plugin.getConfig().getBoolean("seasons." + s.id() + ".openable", "present".equals(s.token()));
    }

    /** chance;reward: item:MATERIAL:min-max, cmd:<console command with {player}>, cosmetic (a random one of that
     * season's shop the player doesn't own), coal = the naughty list. Rolled top to bottom, the FIRST hit wins. */
    static final List<String> PRESENT_DEFAULT = List.of(
            "0.004;cosmetic", "0.01;cmd:givemythicbag 1 {player}", "0.03;item:DIAMOND:1-2", "0.05;cmd:givegoodiebag 1 {player}",
            "0.08;item:EMERALD:2-5", "0.10;item:GOLDEN_CARROT:3-6", "0.12;item:IRON_INGOT:2-5", "0.15;item:COOKIE:4-10",
            "0.15;item:SNOWBALL:8-16", "1.0;item:COAL:1-3");

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH)
    public void onOpen(org.bukkit.event.player.PlayerInteractEvent e) {
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack it = e.getItem();
        if (it == null || !p.isSneaking()) return;
        Season s = null;
        for (Season x : seasons.values()) if (isToken(it, x)) { s = x; break; }
        if (s == null || !opens(s)) return;
        e.setCancelled(true);
        if (e.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        it.setAmount(it.getAmount() - 1);
        List<String> table = plugin.getConfig().getStringList("seasons." + s.id() + ".open-rewards");
        if (table.isEmpty()) table = PRESENT_DEFAULT;
        String got = null;
        for (String r : table) {
            int semi = r.indexOf(';');
            if (semi < 0) continue;
            double chance;
            try { chance = Double.parseDouble(r.substring(0, semi).trim()); } catch (NumberFormatException ex) { continue; }
            if (random.nextDouble() >= chance) continue;
            got = give(p, s, r.substring(semi + 1).trim());
            if (got != null) break;
        }
        if (got == null) got = give(p, s, "item:COAL:1-2");
        p.getWorld().spawnParticle(org.bukkit.Particle.SNOWFLAKE, p.getLocation().add(0, 1.2, 0), 18, 0.3, 0.3, 0.3, 0.03);
        p.playSound(p, Sound.ENTITY_ITEM_PICKUP, 0.8f, 0.7f);
        p.playSound(p, got.startsWith("coal") ? Sound.ENTITY_VILLAGER_NO : Sound.BLOCK_NOTE_BLOCK_BELL, 0.7f, 1.4f);
        FaultlineCosmetics.msg(p, s.color() + "You open a " + s.tokenName() + ": &f" + got
                + (got.startsWith("coal") ? " &8(naughty list)" : "") + "&7.");
    }

    /** Hands out one reward; returns what it was, or null when it can't (e.g. they own every cosmetic). */
    private String give(Player p, Season s, String what) {
        if (what.equals("cosmetic")) {
            List<FaultlineCosmetics.Cosmetic> left = new ArrayList<>();
            for (FaultlineCosmetics.Cosmetic c : plugin.all())
                if (s.id().equals(c.season()) && !FaultlineCosmetics.has(p.getUniqueId(), c.id())) left.add(c);
            if (left.isEmpty()) return null;
            FaultlineCosmetics.Cosmetic c = left.get(random.nextInt(left.size()));
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "cosmetic unlock " + p.getName() + " " + c.id());
            Bukkit.broadcast(FaultlineCosmetics.text(s.color() + "&l✦ &f" + Anon.name(p) + " &7found the &f" + c.name()
                    + " &7cosmetic in a " + s.tokenName() + "!"));
            return "the " + c.name() + " cosmetic";
        }
        if (what.startsWith("cmd:")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), what.substring(4).trim().replace("{player}", p.getName()));
            return what.contains("mythic") ? "a Mythic Bag" : what.contains("goodie") ? "a Goodie Bag" : "a surprise";
        }
        if (what.startsWith("item:")) {
            String[] q = what.substring(5).split(":");
            Material m = Material.matchMaterial(q[0]);
            if (m == null || !m.isItem()) return null;
            int lo = 1, hi = 1;
            if (q.length > 1) {
                String[] r = q[1].split("-");
                try { lo = Integer.parseInt(r[0].trim()); hi = r.length > 1 ? Integer.parseInt(r[1].trim()) : lo; } catch (NumberFormatException ex) { return null; }
            }
            int n = lo + random.nextInt(Math.max(1, hi - lo + 1));
            for (ItemStack left : p.getInventory().addItem(new ItemStack(m, n)).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
            return m.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " x" + n;
        }
        return null;
    }

    /** Makes sure every player sees what's going on the first time they join during a season. */
    void announce(Player p) {
        Season s = current();
        if (s == null) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            FaultlineCosmetics.msg(p, s.color() + "&l" + s.name().toUpperCase(Locale.ROOT) + " IS HERE! &7Hostile mobs drop "
                    + s.color() + s.tokenName() + "&7. Spend it on " + s.name() + " cosmetics in &e/cosmetics&7 (until "
                    + when(s).split(" - ")[1] + ").");
            p.playSound(p, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.7f, 1.3f);
        }, 100L);
    }

    static String colorless(String s) { return ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', s)); }
}
