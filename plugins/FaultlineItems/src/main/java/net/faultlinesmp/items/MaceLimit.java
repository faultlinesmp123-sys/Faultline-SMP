package net.faultlinesmp.items;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.util.*;

/**
 * 2.0 MACE LIMIT (the owner: only 5 maces on the server). Config mace-limit: (enabled, max 5), data maces.yml.
 * Every mace gets an id (item PDC faultlineitems:mace_id, a random long) and is registered with who made / last held it.
 * Crafting a mace is refused once {@code max} are registered (the crafting grid shows nothing, the Crafter block won't make
 * one, no shift-click crafting); a mace that's DESTROYED (EntityRemoveEvent DEATH / DESPAWN / OUT_OF_WORLD on its item:
 * lava, fire, cactus, explosions, the void, despawning) frees its place. Maces from before this get an id the first time
 * they're seen in a survival inventory and count too (nobody loses theirs, but no new one is made while there are 5+).
 * MaceRules' restrict mode keeps every mace in its owner's inventory. OVERHAUL: each mace has a number (#1..#max, on its
 * lore), /maces is a menu of every place (holder, who forged it, last held; staff: go to / take), a mace changing hands is
 * announced, and one nobody holds for mace-limit.expire-days (14) crumbles and frees its number.
 * /macelimit (items.macelimit, op): list | give | take <player> | remove <n|id> | free <n|id|all> | max <n>.
 */
final class MaceLimit implements Listener, TabExecutor {
    final FaultlineItems plugin;
    final NamespacedKey idKey, freeKey;
    final File file;
    /** id -> "holder name;time first seen". */
    final Map<Long, String> maces = new LinkedHashMap<>();
    final Random random = new Random();
    /** id -> "uuid;name" of whoever last had it in their inventory (for /macelimit take on someone offline). */
    final Map<Long, String> holders = new HashMap<>();
    /** Ids staff removed: any mace carrying one is deleted wherever it turns up (offline players, pickups). */
    final Set<Long> revoked = new HashSet<>();
    /** OVERHAUL: id -> its number (#1..#max, the lowest free one when it's forged; shown on the item and in /maces). */
    final Map<Long, Integer> slots = new HashMap<>();
    /** id -> last time it was seen in an online survival player's inventory (ms): what the expiry counts from. */
    final Map<Long, Long> seen = new HashMap<>();
    /** id -> last "changed hands" broadcast (ms), so passing one back and forth doesn't spam chat. */
    private final Map<Long, Long> lastTransfer = new HashMap<>();
    private long lastSave;
    static final String LINE_NUM = ChatColor.DARK_RED + "\u2726 Mace #", LINE_BY = ChatColor.DARK_GRAY + "Forged by ",
            LINE_FOUND = ChatColor.DARK_GRAY + "First held by ";

    MaceLimit(FaultlineItems plugin) {
        this.plugin = plugin;
        idKey = new NamespacedKey(plugin, "mace_id");
        freeKey = new NamespacedKey(plugin, "mace_free");
        file = new File(plugin.getDataFolder(), "maces.yml");
        YamlConfiguration y = SafeYaml.load(plugin, file).yaml;
        if (y.isConfigurationSection("maces")) for (String k : y.getConfigurationSection("maces").getKeys(false)) {
            try { maces.put(Long.parseLong(k), y.getString("maces." + k, "")); } catch (NumberFormatException ignored) { }
        }
        if (y.isConfigurationSection("holders")) for (String k : y.getConfigurationSection("holders").getKeys(false)) {
            try { holders.put(Long.parseLong(k), y.getString("holders." + k, "")); } catch (NumberFormatException ignored) { }
        }
        for (String k : y.getStringList("revoked")) { try { revoked.add(Long.parseLong(k)); } catch (NumberFormatException ignored) { } }
        long now = System.currentTimeMillis();
        for (Long id : maces.keySet()) {
            int n = y.getInt("slots." + id, 0);
            if (n > 0 && !slots.containsValue(n)) slots.put(id, n);
            seen.put(id, y.getLong("seen." + id, now)); // maces from before this: their clock starts now
        }
        for (Long id : maces.keySet()) if (!slots.containsKey(id)) slots.put(id, freeSlot());
        Bukkit.getScheduler().runTaskTimer(plugin, this::expire, 20L * 60, 20L * 600); // every 10 minutes
        Bukkit.getScheduler().runTaskTimer(plugin, this::sweep, 60L, 20L); // every second: an extra mace never lasts
    }

    boolean on() { return !MaceRules.gone(plugin) && plugin.getConfig().getBoolean("mace-limit.limited", false); }  // the owner removed the limit: the old "enabled" key is ignored
    int max() { int m = plugin.getConfig().getInt("mace-limit.max", 3); return Math.max(0, m == 5 ? 3 : m); } // 3 maces; an old config's 5 reads as 3
    boolean full() { return on() && maces.size() >= max(); }

    void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (var e : maces.entrySet()) y.set("maces." + e.getKey(), e.getValue());
        for (var e : holders.entrySet()) if (maces.containsKey(e.getKey())) y.set("holders." + e.getKey(), e.getValue());
        for (var e : slots.entrySet()) if (maces.containsKey(e.getKey())) y.set("slots." + e.getKey(), e.getValue());
        for (var e : seen.entrySet()) if (maces.containsKey(e.getKey())) y.set("seen." + e.getKey(), e.getValue());
        List<String> rv = new ArrayList<>(); for (Long id : revoked) rv.add(String.valueOf(id));
        y.set("revoked", rv);
        SafeYaml.write(plugin, file, y.saveToString());
        lastSave = System.currentTimeMillis();
    }

    /** The lowest mace number no registered mace has. */
    int freeSlot() { int n = 1; while (slots.containsValue(n)) n++; return n; }

    /** A mace's number, or 0. */
    int slot(Long id) { return id == null ? 0 : slots.getOrDefault(id, 0); }

    /** Name in a "who;time" value ("~Name" = found with an old mace, not forged). */
    /** Outlaws (anonymous ability holders) are "???" in everything the mace limit shows. */
    String nm(String name) { return plugin.abilities == null ? name : plugin.abilities.shown(name); }

    static String maker(String v) { String w = v == null ? "?" : v.split(";", 2)[0]; return w.startsWith("~") ? w.substring(1) : w; }
    static boolean found(String v) { return v != null && v.startsWith("~"); }

    /** Puts "Mace #n of max" + who forged it on the item's lore (replacing an older line). True = the item changed. */
    boolean label(ItemStack it) {
        Long id = idOf(it);
        if (id == null || !maces.containsKey(id)) return false;
        String v = maces.get(id);
        List<String> want = List.of(LINE_NUM + slot(id) + ChatColor.GRAY + " of " + max(), (found(v) ? LINE_FOUND : LINE_BY) + nm(maker(v)));
        ItemMeta m = it.getItemMeta();
        List<String> lore = m.hasLore() ? new ArrayList<>(m.getLore()) : new ArrayList<>();
        List<String> old = new ArrayList<>(lore);
        lore.removeIf(l -> l.startsWith(LINE_NUM) || l.startsWith(LINE_BY) || l.startsWith(LINE_FOUND));
        lore.addAll(want);
        if (lore.equals(old)) return false;
        m.setLore(lore);
        it.setItemMeta(m);
        return true;
    }

    /** Takes our lines off a mace that no longer counts (freed / unlimited copies). */
    static void unlabel(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return;
        ItemMeta m = it.getItemMeta();
        if (!m.hasLore()) return;
        List<String> lore = new ArrayList<>(m.getLore());
        if (!lore.removeIf(l -> l.startsWith(LINE_NUM) || l.startsWith(LINE_BY) || l.startsWith(LINE_FOUND))) return;
        m.setLore(lore.isEmpty() ? null : lore);
        it.setItemMeta(m);
    }

    /** An admin-made mace (/macelimit give) that never counts toward the limit and is never deleted by it. */
    boolean unlimited(ItemStack it) {
        return it != null && it.getType() == Material.MACE && it.getPersistentDataContainer().has(freeKey, PersistentDataType.BYTE);
    }

    ItemStack unlimitedMace() {
        ItemStack it = new ItemStack(Material.MACE);
        ItemMeta m = it.getItemMeta();
        m.setLore(List.of(ChatColor.GRAY + "Doesn't count toward the mace limit."));
        m.getPersistentDataContainer().set(freeKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    Long idOf(ItemStack it) {
        if (it == null || it.getType() != Material.MACE || unlimited(it)) return null;
        return it.getPersistentDataContainer().get(idKey, PersistentDataType.LONG);
    }

    long newId() { long id; do { id = random.nextLong() & Long.MAX_VALUE; } while (id == 0 || maces.containsKey(id)); return id; }

    /** Puts an id on an untagged mace (in place) and registers it. */
    void register(ItemStack it, String who) {
        Long id = idOf(it);
        if (id == null) {
            id = newId();
            ItemMeta m = it.getItemMeta();
            m.getPersistentDataContainer().set(idKey, PersistentDataType.LONG, id);
            it.setItemMeta(m);
        }
        if (!maces.containsKey(id)) {
            maces.put(id, who + ";" + System.currentTimeMillis());
            slots.put(id, freeSlot());
            seen.put(id, System.currentTimeMillis());
            save();
            plugin.getLogger().info("[MaceLimit] mace #" + id + " registered as Mace " + slot(id) + " (" + who + "), " + maces.size() + "/" + max());
        }
        label(it);
    }

    /** Every survival player's maces (inventory + cursor) get an id; old ones from before the limit are counted. */
    void sweep() {
        if (!on()) return;
        // AUDIT: a creative player's middle-click copy keeps the mace id, so the copy looked like the same registered mace
        // forever (a free extra one once it reached a survival inventory). The same id seen twice in one pass = the second
        // is a copy: it gets a new id and counts like any other mace.
        Set<Long> seen = new HashSet<>();
        boolean changed = trimToMax();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!revoked.isEmpty()) strip(p, false, false); // staff removed it (works in creative too)
            if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) continue;
            ItemStack[] c = p.getInventory().getContents();
            int killed = 0;
            for (int i = 0; i < c.length; i++) {
                ItemStack it = c[i];
                if (extra(it, seen)) { p.getInventory().setItem(i, null); killed++; continue; }
                boolean edit = fix(it, p, seen);
                edit |= label(it);
                if (edit) p.getInventory().setItem(i, it);
                changed |= hold(it, p);
            }
            ItemStack cur = p.getItemOnCursor();
            if (extra(cur, seen)) { p.setItemOnCursor(null); killed++; }
            else {
                boolean edit = fix(cur, p, seen);
                edit |= label(cur);
                if (edit) p.setItemOnCursor(cur);
                changed |= hold(cur, p);
            }
            if (killed > 0) {
                p.sendMessage(ChatColor.RED + "All " + max() + " maces already exist, so that mace was deleted.");
                plugin.getLogger().warning("[MaceLimit] deleted " + killed + " extra mace(s) from " + p.getName() + " (limit " + maces.size() + "/" + max() + " full)");
            }
        }
        if (changed || System.currentTimeMillis() - lastSave > 60_000 && !maces.isEmpty()) save(); // seen times once a minute
    }

    /**
     * A mace that isn't one of the registered ones (no id, an id that isn't in the list, or a second copy of an id) while
     * the limit is full: it can't exist, so the sweep deletes it.
     */
    boolean extra(ItemStack it, Set<Long> seen) {
        if (!mace(it) || !full() || unlimited(it)) return false;
        Long id = idOf(it);
        if (id == null || !maces.containsKey(id)) return true;
        return seen.contains(id);
    }

    /**
     * More maces registered than the limit (old maces from before it, a lowered max): the FIRST ones registered keep their
     * place, the newest are revoked = deleted wherever they turn up. True = the list changed.
     */
    boolean trimToMax() {
        if (!on() || maces.size() <= max()) return false;
        List<Long> ids = new ArrayList<>(maces.keySet());
        int n = 0;
        for (int i = ids.size() - 1; i >= 0 && maces.size() > max(); i--) {
            Long id = ids.get(i);
            String who = holders.getOrDefault(id, maces.get(id));
            revoked.add(id);
            free(id);
            n++;
            plugin.getLogger().warning("[MaceLimit] over the limit: mace #" + id + " (" + who + ") revoked, " + maces.size() + "/" + max());
        }
        renumber();
        if (n > 0) Bukkit.broadcastMessage(ChatColor.DARK_RED + "" + n + " extra mace" + (n == 1 ? "" : "s") + " over the limit of " + max() + " were deleted.");
        return n > 0;
    }

    /** After the limit was lowered: maces numbered over it move down to the free numbers (oldest first). */
    void renumber() {
        for (Long id : new ArrayList<>(maces.keySet())) {
            if (slot(id) <= max()) continue;
            slots.remove(id);
            slots.put(id, freeSlot());
        }
    }

    /** "3" = Mace #3, else a raw id. */
    Long byNumber(long n) {
        if (n > 0 && n <= 1000) for (var e : slots.entrySet()) if (e.getValue() == n) return e.getKey();
        return n;
    }

    /** Remembers who has this mace now; true = that changed. */
    boolean hold(ItemStack it, Player p) {
        Long id = idOf(it);
        if (id == null || !maces.containsKey(id)) return false;
        seen.put(id, System.currentTimeMillis());
        String v = p.getUniqueId() + ";" + p.getName();
        String was = holders.put(id, v);
        if (v.equals(was)) return false;
        if (was != null && !was.startsWith(p.getUniqueId() + ";")) announceTransfer(id, was.split(";", 2)[was.contains(";") ? 1 : 0], p.getName());
        return true;
    }

    /** "Mace #3 changed hands: Bob has it now (was Alice)." Once per mace every 30 s at most. */
    void announceTransfer(Long id, String from, String to) {
        long now = System.currentTimeMillis();
        plugin.getLogger().info("[MaceLimit] Mace " + slot(id) + " (#" + id + ") went from " + from + " to " + to);
        if (!plugin.getConfig().getBoolean("mace-limit.announce.transfer", true)) return;
        if (now - lastTransfer.getOrDefault(id, 0L) < 30_000) return;
        lastTransfer.put(id, now);
        boolean names = plugin.getConfig().getBoolean("mace-limit.public-holders", true);
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "\u2726 Mace #" + slot(id) + ChatColor.GRAY + " changed hands"
                + (names ? ": " + ChatColor.WHITE + nm(to) + ChatColor.GRAY + " has it now (was " + nm(from) + ")." : "."));
    }

    /**
     * A mace whose holder hasn't had it online for mace-limit.expire-days (14; 0 = never) crumbles: revoked (deleted when
     * they log in) and its number is free to forge again. Quitters can't sit on a place forever.
     */
    void expire() {
        if (!on()) return;
        int days = plugin.getConfig().getInt("mace-limit.expire-days", 14);
        if (days <= 0) return;
        long now = System.currentTimeMillis(), limit = days * 86_400_000L;
        int n = 0;
        for (Long id : new ArrayList<>(maces.keySet())) {
            String h = holders.get(id);
            if (h != null) {
                try { Player on = Bukkit.getPlayer(UUID.fromString(h.split(";", 2)[0])); if (on != null && on.isOnline()) continue; }
                catch (IllegalArgumentException ignored) { }
            }
            if (now - seen.getOrDefault(id, now) < limit) continue;
            String who = h == null ? maker(maces.get(id)) : h.split(";", 2)[h.contains(";") ? 1 : 0];
            int num = slot(id);
            revoked.add(id);
            free(id);
            n++;
            plugin.getLogger().warning("[MaceLimit] Mace " + num + " (#" + id + ", " + who + ") expired after " + days + " days unseen");
            if (plugin.getConfig().getBoolean("mace-limit.announce.chat", true))
                Bukkit.broadcastMessage(ChatColor.DARK_RED + "\u2726 Mace #" + num + ChatColor.GRAY + " (" + nm(who) + ") went " + days
                        + " days without being held and crumbled. " + ChatColor.WHITE + "One can be forged again.");
        }
        if (n > 0) save();
    }

    boolean gone(ItemStack it) { Long id = idOf(it); return id != null && revoked.contains(id); }

    /**
     * Deletes the player's maces: every one when {@code all} (/macelimit take), else only revoked ones. Looks in the
     * inventory (armour + off hand), cursor, ender chest, the open container and inside shulker boxes / bundles they carry.
     * Every mace deleted frees its place. Returns how many went.
     */
    int strip(Player p, boolean all) { return strip(p, all, true); }

    /** {@code deep} = also open shulker boxes / bundles (the 5 s sweep skips them: MaceRules moves maces out of those). */
    int strip(Player p, boolean all, boolean deep) {
        int n = 0;
        n += stripInv(p.getInventory(), all, deep);
        n += stripInv(p.getEnderChest(), all, deep);
        org.bukkit.inventory.Inventory top = p.getOpenInventory().getTopInventory();
        if (top != null && top != p.getInventory() && !(top instanceof org.bukkit.inventory.CraftingInventory)) n += stripInv(top, all, deep);
        ItemStack cur = p.getItemOnCursor();
        if (mace(cur) && (all || gone(cur))) { free(idOf(cur)); p.setItemOnCursor(null); n++; }
        if (n > 0) { save(); plugin.getLogger().info("[MaceLimit] removed " + n + " mace(s) from " + p.getName() + ", " + maces.size() + "/" + max()); }
        return n;
    }

    int stripInv(org.bukkit.inventory.Inventory inv, boolean all, boolean deep) {
        int n = 0;
        ItemStack[] c = inv.getContents();
        for (int i = 0; i < c.length; i++) {
            ItemStack it = c[i];
            if (it == null) continue;
            if (mace(it)) { if (all || gone(it)) { free(idOf(it)); inv.setItem(i, null); n++; } continue; }
            if (!deep || !(it.getType().name().endsWith("SHULKER_BOX") || it.getType().name().endsWith("BUNDLE"))) continue;
            if (!(it.getItemMeta() instanceof org.bukkit.inventory.meta.BlockStateMeta) && !(it.getItemMeta() instanceof org.bukkit.inventory.meta.BundleMeta)) continue;
            ItemMeta m = it.getItemMeta();
            int k = 0;
            if (m instanceof org.bukkit.inventory.meta.BlockStateMeta bsm && bsm.getBlockState() instanceof org.bukkit.block.ShulkerBox box) {
                k = stripInv(box.getInventory(), all, true);
                if (k > 0) { bsm.setBlockState(box); it.setItemMeta(bsm); inv.setItem(i, it); }
            } else if (m instanceof org.bukkit.inventory.meta.BundleMeta bm) {
                List<ItemStack> keep = new ArrayList<>();
                for (ItemStack x : bm.getItems()) { if (mace(x) && (all || gone(x))) { free(idOf(x)); k++; } else keep.add(x); }
                if (k > 0) { bm.setItems(keep); it.setItemMeta(bm); inv.setItem(i, it); }
            }
            n += k;
        }
        return n;
    }

    /** A mace place freed (the id stays revoked so a copy elsewhere is deleted too). */
    void free(Long id) {
        if (id == null) return;
        maces.remove(id);
        holders.remove(id);
        slots.remove(id);
        seen.remove(id);
        lastTransfer.remove(id);
    }

    /** Registers / re-ids one mace in a sweep; true = the item was changed. */
    boolean fix(ItemStack it, Player p, Set<Long> seen) {
        if (it == null || it.getType() != Material.MACE || unlimited(it)) return false;
        Long id = idOf(it);
        if (id != null && !seen.add(id)) { // a second copy of an id
            ItemMeta m = it.getItemMeta();
            m.getPersistentDataContainer().remove(idKey);
            it.setItemMeta(m);
            plugin.getLogger().warning("[MaceLimit] " + p.getName() + " had a second mace with id #" + id + ": it gets its own id and counts");
            register(it, p.getName());
            seen.add(idOf(it));
            return true;
        }
        if (id != null && maces.containsKey(id)) return false;
        register(it, "~" + p.getName()); // an old mace from before the limit: found, not forged
        seen.add(idOf(it));
        return true;
    }

    // ------------------------------------------------------------------ crafting

    static boolean mace(ItemStack it) { return it != null && it.getType() == Material.MACE; }

    /** The registered mace in a crafting grid (Stormbreaker is made FROM a mace: it takes that mace's place, no new one). */
    Long inGrid(ItemStack[] matrix) {
        if (matrix == null) return null;
        for (ItemStack it : matrix) { Long id = idOf(it); if (id != null) return id; }
        for (ItemStack it : matrix) if (mace(it)) return -1L; // an untagged old mace: still a mace going in
        return null;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent e) {
        if (!on() || !mace(e.getInventory().getResult())) return;
        if (inGrid(e.getInventory().getMatrix()) != null) return; // a mace made from a mace: the count doesn't change
        if (full()) {
            e.getInventory().setResult(null);
            if (e.getView().getPlayer() instanceof Player p)
                p.sendActionBar(ChatColor.RED + "All " + max() + " maces on the server have been made. " + ChatColor.GRAY + "No more can be crafted.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (!on() || !mace(e.getRecipe().getResult()) && !mace(e.getCurrentItem())) return;
        if (!(e.getWhoClicked() instanceof Player p)) { e.setCancelled(true); return; }
        Long from = inGrid(e.getInventory().getMatrix());
        if (from != null) { // Stormbreaker & co.: the new mace takes the old one's id and place
            if (e.isShiftClick()) { e.setCancelled(true); return; }
            ItemStack out = e.getCurrentItem() == null ? null : e.getCurrentItem().clone();
            if (out == null) return;
            if (from > 0) {
                ItemMeta m = out.getItemMeta();
                m.getPersistentDataContainer().set(idKey, PersistentDataType.LONG, from);
                out.setItemMeta(m);
                e.setCurrentItem(out);
            } // an untagged one: the sweep gives the result an id and counts it, like the old mace would have been
            // two maces in (the grid's repair recipe): every other mace that went in frees its place once the craft happened
            List<Long> others = new ArrayList<>();
            for (ItemStack it : e.getInventory().getMatrix()) { Long id = idOf(it); if (id != null && !id.equals(from)) others.add(id); }
            if (!others.isEmpty()) Bukkit.getScheduler().runTask(plugin, () -> {
                if (from > 0 && !holds(p, from)) return; // the craft didn't go through
                boolean changed = false;
                for (Long id : others) if (!holds(p, id) && maces.containsKey(id)) { free(id); changed = true; }
                if (changed) { save(); plugin.getLogger().info("[MaceLimit] maces " + others + " merged into #" + from + ", " + maces.size() + "/" + max()); }
            });
            return;
        }
        if (full()) { e.setCancelled(true); p.sendActionBar(ChatColor.RED + "All " + max() + " maces on the server have been made."); return; }
        if (e.isShiftClick() || e.getClick().isKeyboardClick()) { // could make several at once
            e.setCancelled(true);
            p.sendActionBar(ChatColor.RED + "Click the mace out normally " + ChatColor.GRAY + "(one at a time).");
            return;
        }
        ItemStack out = e.getCurrentItem() == null ? null : e.getCurrentItem().clone();
        if (out == null) { e.setCancelled(true); return; }
        register(out, p.getName());
        e.setCurrentItem(out);
        Long made = idOf(out);
        // AUDIT: a click that doesn't take the result (cursor busy...) still fires this event: check a tick later that the
        // mace really reached them, else its place is given back
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (made == null) return;
            if (!holds(p, made)) {
                if (maces.containsKey(made)) { free(made); save(); plugin.getLogger().info("[MaceLimit] mace #" + made + " wasn't really crafted, place freed"); }
                return;
            }
            announceForge(p, max() - maces.size(), slot(made));
        });
    }

    /** Everyone hears about a new mace: a framed chat line, a title naming the smith, a storm over the forge (each can be
     *  turned off under mace-limit.announce). Hidden outlaws are named "???". */
    void announceForge(Player p, int left, int number) {
        String who = nm(p.getName());
        String tail = left <= 0 ? ChatColor.DARK_RED + "That was the last one." : ChatColor.GRAY + "" + left + (left == 1 ? " mace left" : " maces left") + " in the world.";
        String num = number > 0 ? ChatColor.RED + "#" + number + ChatColor.GRAY + " of " + ChatColor.RED + max() : ChatColor.RED + "a new one";
        String path = "mace-limit.announce.";
        if (plugin.getConfig().getBoolean(path + "chat", true)) {
            String bar = ChatColor.DARK_GRAY + "" + ChatColor.STRIKETHROUGH + "                                                    ";
            Bukkit.broadcastMessage(bar);
            Bukkit.broadcastMessage("  " + ChatColor.GOLD + "\u2692 " + ChatColor.DARK_RED + ChatColor.BOLD + "A MACE HAS BEEN FORGED " + ChatColor.GOLD + "\u2692");
            Bukkit.broadcastMessage("  " + ChatColor.GRAY + "The smith: " + ChatColor.YELLOW + ChatColor.BOLD + who);
            Bukkit.broadcastMessage("  " + ChatColor.GRAY + "Mace " + num + ChatColor.DARK_GRAY + "  \u00b7  " + tail);
            Bukkit.broadcastMessage("  " + ChatColor.DARK_GRAY + ChatColor.ITALIC + "It crumbles if nobody carries it for 14 days.");
            Bukkit.broadcastMessage(bar);
        }
        boolean title = plugin.getConfig().getBoolean(path + "title", true);
        boolean sound = plugin.getConfig().getBoolean(path + "sound", true);
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (title) o.sendTitle(ChatColor.YELLOW + "" + ChatColor.BOLD + who,
                    ChatColor.DARK_RED + "has forged mace " + (number > 0 ? "#" + number : "") + ChatColor.GRAY + "  \u00b7  " + tail, 10, 80, 25);
            if (sound) {
                o.playSound(o.getLocation(), org.bukkit.Sound.ENTITY_LIGHTNING_BOLT_THUNDER, org.bukkit.SoundCategory.MASTER, 0.7f, 0.6f);
                o.playSound(o.getLocation(), org.bukkit.Sound.BLOCK_ANVIL_USE, org.bukkit.SoundCategory.MASTER, 1f, 0.6f);
                o.playSound(o.getLocation(), org.bukkit.Sound.ITEM_MACE_SMASH_GROUND_HEAVY, org.bukkit.SoundCategory.MASTER, 1f, 0.8f);
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (o.isOnline()) o.playSound(o.getLocation(), org.bukkit.Sound.BLOCK_BELL_RESONATE, org.bukkit.SoundCategory.MASTER, 1f, 0.5f);
                }, 14L);
            }
        }
        if (plugin.getConfig().getBoolean(path + "storm", true) && p.isOnline()) {
            // a harmless lightning flash + a column of sparks over the forge (no fire, no damage)
            p.getWorld().strikeLightningEffect(p.getLocation());
            org.bukkit.Location base = p.getLocation();
            new org.bukkit.scheduler.BukkitRunnable() {
                int t = 0;
                @Override public void run() {
                    if (t++ > 30 || !p.isOnline()) { cancel(); return; }
                    for (int i = 0; i < 6; i++) {
                        double a = (t * 0.45) + i * Math.PI / 3, r = 0.9 + t * 0.03;
                        p.getWorld().spawnParticle(org.bukkit.Particle.ELECTRIC_SPARK, base.clone().add(Math.cos(a) * r, t * 0.18, Math.sin(a) * r), 1, 0, 0, 0, 0);
                    }
                    p.getWorld().spawnParticle(org.bukkit.Particle.LAVA, base.clone().add(0, 1, 0), 2, 0.3, 0.3, 0.3, 0);
                }
            }.runTaskTimer(plugin, 2L, 1L);
        }
        plugin.getLogger().info("[MaceLimit] " + p.getName() + " forged mace #" + number + ", " + maces.size() + "/" + max());
    }

    // ------------------------------------------------------------------ 20 s between mace hits

    private final Map<UUID, Long> maceHitAt = new HashMap<>();

    long hitCooldownTicks() { return Math.max(0, (int) Balance.num(plugin, "mace.hit-cooldown-seconds", 20, 30)) * 20L; }

    static boolean maceMelee(org.bukkit.event.entity.EntityDamageByEntityEvent e, Player p) {
        org.bukkit.event.entity.EntityDamageEvent.DamageCause c = e.getCause();
        if (c != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK
                && c != org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) return false;
        if (!(e.getEntity() instanceof org.bukkit.entity.LivingEntity)) return false;
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR) return false;
        return p.getInventory().getItemInMainHand().getType() == Material.MACE;
    }

    /** EVERY mace hit (it lands, or a shield blocks it: the event fires either way) starts a 20 s wait for the next one. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMaceHit(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (MaceRules.gone(plugin) || !(e.getDamager() instanceof Player p) || !maceMelee(e, p)) return;
        long cd = hitCooldownTicks();
        if (cd <= 0) return;
        Long at = maceHitAt.get(p.getUniqueId());
        long now = Bukkit.getCurrentTick();
        if (at != null && now - at < cd) {
            e.setCancelled(true);
            p.sendActionBar(ChatColor.RED + "Your mace is recovering: " + ChatColor.WHITE + ((cd - (now - at)) / 20 + 1) + "s");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMaceHitLanded(org.bukkit.event.entity.EntityDamageByEntityEvent e) {
        if (MaceRules.gone(plugin) || !(e.getDamager() instanceof Player p) || !maceMelee(e, p)) return;
        long cd = hitCooldownTicks();
        if (cd <= 0) return;
        long now = Bukkit.getCurrentTick();
        Long at = maceHitAt.get(p.getUniqueId());
        if (at != null && at == now) return; // the same swing reaching more than once
        maceHitAt.put(p.getUniqueId(), now);
        p.setCooldown(Material.MACE, (int) cd); // the hotbar shows the wait
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCrafter(org.bukkit.event.block.CrafterCraftEvent e) {
        if (on() && mace(e.getResult())) e.setCancelled(true); // only by hand, so the count stays right
    }

    /** This mace id is on the player's cursor, in their inventory, or still in the open crafting view. */
    boolean holds(Player p, long id) {
        if (!p.isOnline()) return true; // can't tell: keep it
        Long c = idOf(p.getItemOnCursor());
        if (c != null && c == id) return true;
        for (ItemStack it : p.getInventory().getContents()) { Long x = idOf(it); if (x != null && x == id) return true; }
        org.bukkit.inventory.Inventory top = p.getOpenInventory().getTopInventory();
        // a crafting grid's RESULT slot doesn't count (an untaken result is exactly the craft that didn't happen)
        ItemStack[] in = top instanceof org.bukkit.inventory.CraftingInventory ci ? ci.getMatrix() : top == null ? new ItemStack[0] : top.getContents();
        for (ItemStack it : in) { Long x = idOf(it); if (x != null && x == id) return true; }
        return false;
    }

    // ------------------------------------------------------------------ two maces into one (anvil / grindstone)

    /** Taking the result of an anvil or grindstone that ate a second mace: that second mace's place is free again. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMerge(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!on()) return;
        org.bukkit.inventory.Inventory top = e.getView().getTopInventory();
        if (!(top instanceof org.bukkit.inventory.AnvilInventory) && !(top instanceof org.bukkit.inventory.GrindstoneInventory)) return;
        if (e.getRawSlot() != 2 || !mace(e.getCurrentItem())) return;
        Long keep = idOf(e.getCurrentItem());
        Long a = idOf(top.getItem(0)), b = idOf(top.getItem(1));
        Long gone = a != null && !a.equals(keep) ? a : b != null && !b.equals(keep) ? b : null;
        if (gone == null || !maces.containsKey(gone) || !(e.getWhoClicked() instanceof Player p)) return;
        // AUDIT: a click that doesn't take the result (not enough levels, cursor busy) still fires: check a tick later that
        // the second mace really went (not still in the anvil, the inventory or on the cursor)
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (holds(p, gone) || !maces.containsKey(gone)) return;
            free(gone);
            save();
            plugin.getLogger().info("[MaceLimit] mace #" + gone + " was merged into #" + keep + ", " + maces.size() + "/" + max());
        });
    }

    // ------------------------------------------------------------------ destroyed

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveEvent e) {
        if (!(e.getEntity() instanceof Item item)) return;
        Long id = idOf(item.getItemStack());
        if (id == null || !maces.containsKey(id)) return;
        EntityRemoveEvent.Cause c = e.getCause();
        if (c != EntityRemoveEvent.Cause.DEATH && c != EntityRemoveEvent.Cause.DESPAWN && c != EntityRemoveEvent.Cause.OUT_OF_WORLD) return;
        int num = slot(id);
        free(id);
        save();
        plugin.getLogger().info("[MaceLimit] Mace " + num + " (#" + id + ") was destroyed (" + c + "), " + maces.size() + "/" + max());
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "\u2726 Mace #" + num + " was destroyed. " + ChatColor.GRAY + "One can be forged again.");
    }

    /** A removed mace picked up (dropped before staff took it, or a dupe) is deleted on the spot. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(org.bukkit.event.entity.EntityPickupItemEvent e) {
        ItemStack it = e.getItem().getItemStack();
        if (!mace(it) || unlimited(it)) return;
        boolean extra = on() && full() && (idOf(it) == null || !maces.containsKey(idOf(it)))
                && !(e.getEntity() instanceof Player pp && (pp.getGameMode() == GameMode.CREATIVE || pp.getGameMode() == GameMode.SPECTATOR));
        if (!extra && (revoked.isEmpty() || !gone(it))) return;
        e.setCancelled(true);
        e.getItem().remove();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        if (revoked.isEmpty()) return;
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && strip(p, false) > 0) p.sendMessage(ChatColor.RED + "Staff removed your mace.");
        }, 20L);
    }

    // ------------------------------------------------------------------ /macelimit

    void removeId(CommandSender s, long id) {
        String h = holders.get(id);
        int num = slot(id);
        revoked.add(id);
        free(id);
        int n = 0;
        for (Player p : Bukkit.getOnlinePlayers()) { int k = strip(p, false); if (k > 0) { n += k; p.sendMessage(ChatColor.RED + "Staff removed your mace."); } }
        save();
        String who = h == null ? "?" : h.split(";", 2)[h.contains(";") ? 1 : 0];
        s.sendMessage(ChatColor.GREEN + "Mace #" + num + " (" + who + ") removed" + (n > 0 ? "" : ": it's deleted wherever it turns up") + ". Maces: " + maces.size() + "/" + max());
        announceRemoved(who);
    }

    void announceRemoved(String who) {
        if (!plugin.getConfig().getBoolean("mace-limit.announce.chat", true)) return;
        Bukkit.broadcastMessage(ChatColor.DARK_RED + "A mace was taken from " + ChatColor.WHITE + nm(who) + ChatColor.DARK_RED + " by staff. "
                + ChatColor.GRAY + "One can be forged again.");
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("items.macelimit") || a.length == 0) {
            if (s instanceof Player p) { open(p); return true; }
            if (!s.hasPermission("items.macelimit")) { s.sendMessage(ChatColor.GRAY + "Maces on the server: " + maces.size() + "/" + max()); return true; }
        }
        String sub = a.length > 0 ? a[0].toLowerCase(Locale.ROOT) : "list";
        switch (sub) {
            case "free" -> {
                if (a.length < 2) { s.sendMessage(ChatColor.RED + "/macelimit free <id|all>"); return true; }
                if (a[1].equalsIgnoreCase("all")) { for (Long id : new ArrayList<>(maces.keySet())) free(id); save(); s.sendMessage(ChatColor.GREEN + "Every mace place freed (maces still out there are counted again when seen)."); return true; }
                try {
                    long id = Long.parseLong(a[1].replace("#", ""));
                    Long real = byNumber(id);
                    boolean had = real != null && maces.containsKey(real);
                    if (had) free(real);
                    s.sendMessage(had ? ChatColor.GREEN + "Freed mace #" + id + "." : ChatColor.RED + "No mace #" + id + ".");
                    save();
                } catch (NumberFormatException ex) { s.sendMessage(ChatColor.RED + "Not an id: " + a[1]); }
            }
            case "take", "remove" -> { // /macelimit take <player>: delete their mace(s), online or off
                if (a.length < 2) { s.sendMessage(ChatColor.RED + "/macelimit take <player>   (or /macelimit remove <id>)"); return true; }
                Long byId = null;
                try { byId = byNumber(Long.parseLong(a[1].replace("#", ""))); } catch (NumberFormatException ignored) { }
                if (byId != null && (maces.containsKey(byId) || holders.containsKey(byId))) { removeId(s, byId); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t != null) {
                    int n = strip(t, true);
                    // anything registered to them that wasn't on them (dropped / hidden) is deleted when it turns up
                    for (var e : new ArrayList<>(holders.entrySet())) if (e.getValue().startsWith(t.getUniqueId() + ";")) { revoked.add(e.getKey()); free(e.getKey()); n++; }
                    save();
                    if (n == 0) { s.sendMessage(ChatColor.GRAY + t.getName() + " has no mace."); return true; }
                    t.sendMessage(ChatColor.RED + "Staff removed your mace.");
                    s.sendMessage(ChatColor.GREEN + "Removed " + t.getName() + "'s mace" + (n == 1 ? "" : "s (" + n + ")") + ". Maces: " + maces.size() + "/" + max());
                    announceRemoved(t.getName());
                    return true;
                }
                int n = 0;
                for (var e : new ArrayList<>(holders.entrySet())) {
                    String[] v = e.getValue().split(";", 2);
                    if (v.length == 2 && v[1].equalsIgnoreCase(a[1])) { revoked.add(e.getKey()); free(e.getKey()); n++; }
                }
                if (n == 0) { s.sendMessage(ChatColor.RED + "No mace known for " + a[1] + " (they have to be online, or have held it since this update)."); return true; }
                save();
                s.sendMessage(ChatColor.GREEN + "Removed " + a[1] + "'s mace" + (n == 1 ? "" : "s (" + n + ")") + ": it's deleted the moment they log in. Maces: " + maces.size() + "/" + max());
                announceRemoved(a[1]);
            }
            case "give" -> { // an unlimited mace: never counts, never deleted by the limit
                Player t = a.length > 1 ? Bukkit.getPlayerExact(a[1]) : (s instanceof Player sp ? sp : null);
                if (t == null) { s.sendMessage(ChatColor.RED + "/macelimit give [player]"); return true; }
                for (ItemStack left : t.getInventory().addItem(unlimitedMace()).values()) t.getWorld().dropItem(t.getLocation(), left);
                plugin.getLogger().info("[MaceLimit] " + s.getName() + " gave " + t.getName() + " an unlimited mace");
                s.sendMessage(ChatColor.GREEN + "Gave " + t.getName() + " a mace that doesn't count toward the limit.");
            }
            case "max" -> {
                if (a.length < 2) { s.sendMessage(ChatColor.RED + "/macelimit max <n>"); return true; }
                try {
                    plugin.getConfig().set("mace-limit.max", Integer.parseInt(a[1]));
                    plugin.saveConfig();
                    s.sendMessage(ChatColor.GREEN + "Mace limit is now " + max() + ".");
                } catch (NumberFormatException ex) { s.sendMessage(ChatColor.RED + "Not a number: " + a[1]); }
            }
            default -> {
                s.sendMessage(ChatColor.GOLD + "Maces: " + maces.size() + "/" + max() + (on() ? "" : ChatColor.GRAY + " (limit off)"));
                List<Long> ids = new ArrayList<>(maces.keySet());
                ids.sort(Comparator.comparingInt(this::slot));
                for (Long id : ids) {
                    String v = maces.get(id);
                    String h = holders.get(id);
                    s.sendMessage(ChatColor.DARK_RED + " Mace " + slot(id) + ChatColor.DARK_GRAY + " (#" + id + ")" + ChatColor.GRAY
                            + (found(v) ? " first held by " : " forged by ") + ChatColor.WHITE + maker(v)
                            + (h == null ? "" : ChatColor.GRAY + ", now " + ChatColor.WHITE + h.split(";", 2)[h.contains(";") ? 1 : 0])
                            + ChatColor.GRAY + ", held " + ago(seen.get(id)));
                }
                s.sendMessage(ChatColor.DARK_GRAY + "/maces = the menu. /macelimit give [player], take <player>, remove <n|id>, free <n|id|all>, max <n>");
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ the /maces menu

    /** The menu's holder: which slot shows which mace id. */
    static final class Menu implements org.bukkit.inventory.InventoryHolder {
        org.bukkit.inventory.Inventory inv;
        final Map<Integer, Long> at = new HashMap<>();
        @Override public org.bukkit.inventory.Inventory getInventory() { return inv; }
    }

    static String ago(Long t) {
        if (t == null) return "never";
        long m = (System.currentTimeMillis() - t) / 60_000;
        if (m < 2) return "just now";
        if (m < 60) return m + " min ago";
        if (m < 48 * 60) return (m / 60) + " h ago";
        return (m / 1440) + " days ago";
    }

    /** Every mace place: forged ones (number, holder, who forged it, when it was last held) and the ones still open. */
    void open(Player p) {
        boolean staff = p.hasPermission("items.macelimit");
        boolean names = staff || plugin.getConfig().getBoolean("mace-limit.public-holders", true);
        int places = Math.max(max(), maces.size());
        int rows = Math.min(6, 2 + (places + 6) / 7);
        Menu menu = new Menu();
        menu.inv = Bukkit.createInventory(menu, rows * 9, ChatColor.DARK_RED + "The Maces " + ChatColor.DARK_GRAY + "(" + maces.size() + "/" + max() + ")");
        Map<Integer, Long> byNum = new HashMap<>();
        for (Long id : maces.keySet()) byNum.put(slot(id), id);
        int days = plugin.getConfig().getInt("mace-limit.expire-days", 14);
        for (int n = 1; n <= places && n <= (rows - 2) * 7; n++) {
            int at = 9 + ((n - 1) / 7) * 9 + 1 + (n - 1) % 7;
            Long id = byNum.get(n);
            ItemStack icon;
            List<String> lore = new ArrayList<>();
            if (id == null) {
                icon = new ItemStack(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
                lore.add(ChatColor.GRAY + "Not forged yet.");
                lore.add(ChatColor.DARK_GRAY + "Craft a mace to claim it.");
                ItemMeta m = icon.getItemMeta();
                m.setDisplayName(ChatColor.GRAY + "Mace #" + n);
                m.setLore(lore);
                icon.setItemMeta(m);
            } else {
                icon = new ItemStack(Material.MACE);
                String v = maces.get(id), h = holders.get(id);
                boolean online = false;
                String holder = h == null ? null : h.split(";", 2)[h.contains(";") ? 1 : 0];
                if (h != null) try { Player o = Bukkit.getPlayer(UUID.fromString(h.split(";", 2)[0])); online = o != null && o.isOnline(); } catch (IllegalArgumentException ignored) { }
                if (names) lore.add(ChatColor.GRAY + "Held by " + ChatColor.WHITE + (holder == null ? "nobody yet" : staff ? holder : nm(holder))
                        + (holder == null ? "" : online ? ChatColor.GREEN + " (online)" : ChatColor.DARK_GRAY + " (offline)"));
                lore.add(ChatColor.GRAY + (found(v) ? "First held by " : "Forged by ") + ChatColor.WHITE + (staff ? maker(v) : nm(maker(v))));
                try { long t = Long.parseLong(v.split(";", 2)[1]); lore.add(ChatColor.DARK_GRAY + (found(v) ? "Found " : "Forged ") + ago(t)); } catch (RuntimeException ignored) { }
                if (!online) lore.add(ChatColor.DARK_GRAY + "Last held " + ago(seen.get(id)));
                if (days > 0 && !online) {
                    long left = days * 86_400_000L - (System.currentTimeMillis() - seen.getOrDefault(id, System.currentTimeMillis()));
                    lore.add(ChatColor.DARK_GRAY + "Crumbles in " + Math.max(0, left / 86_400_000L) + " days if nobody holds it");
                }
                if (staff) {
                    lore.add("");
                    lore.add(ChatColor.YELLOW + "Left-click" + ChatColor.GRAY + ": go to the holder");
                    lore.add(ChatColor.RED + "Shift + right-click" + ChatColor.GRAY + ": take it away");
                    lore.add(ChatColor.DARK_GRAY + "id #" + id);
                }
                ItemMeta m = icon.getItemMeta();
                m.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Mace #" + n);
                m.setLore(lore);
                icon.setItemMeta(m);
                menu.at.put(at, id);
            }
            menu.inv.setItem(at, icon);
        }
        ItemStack info = new ItemStack(Material.HEAVY_CORE);
        ItemMeta im = info.getItemMeta();
        im.setDisplayName(ChatColor.DARK_RED + "" + ChatColor.BOLD + "Only " + max() + " maces can exist");
        List<String> il = new ArrayList<>();
        il.add(ChatColor.GRAY + "Forged: " + ChatColor.WHITE + maces.size() + "/" + max());
        il.add(ChatColor.GRAY + (full() ? "No more can be crafted until one is lost." : (max() - maces.size()) + " can still be crafted."));
        il.add(ChatColor.DARK_GRAY + "A mace destroyed (lava, fire, the void, despawning)");
        il.add(ChatColor.DARK_GRAY + "frees its place" + (days > 0 ? ", and so does one nobody holds for " + days + " days." : "."));
        il.add(ChatColor.DARK_GRAY + "Maces stay in your inventory: no chests, bundles or shulkers.");
        im.setLore(il);
        info.setItemMeta(im);
        menu.inv.setItem(4, info);
        p.openInventory(menu.inv);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMenuClick(org.bukkit.event.inventory.InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        Long id = menu.at.get(e.getRawSlot());
        if (id == null || !p.hasPermission("items.macelimit") || !maces.containsKey(id)) return;
        if (e.isShiftClick() && e.isRightClick()) {
            p.closeInventory();
            removeId(p, id);
            return;
        }
        if (e.isLeftClick()) {
            String h = holders.get(id);
            Player o = null;
            if (h != null) try { o = Bukkit.getPlayer(UUID.fromString(h.split(";", 2)[0])); } catch (IllegalArgumentException ignored) { }
            if (o == null) { p.sendMessage(ChatColor.GRAY + "Its holder is offline."); return; }
            p.closeInventory();
            p.teleport(o.getLocation());
            p.sendMessage(ChatColor.GREEN + "Teleported to " + o.getName() + " (Mace #" + slot(id) + ").");
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMenuDrag(org.bukkit.event.inventory.InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof Menu) e.setCancelled(true);
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("items.macelimit")) return List.of();
        if (a.length == 1) return List.of("list", "give", "take", "remove", "free", "max");
        if (a.length == 2 && (a[0].equalsIgnoreCase("take") || a[0].equalsIgnoreCase("give"))) {
            Set<String> out = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (Player o : Bukkit.getOnlinePlayers()) out.add(o.getName());
            for (String v : holders.values()) { String[] x = v.split(";", 2); if (x.length == 2) out.add(x[1]); }
            return new ArrayList<>(out);
        }
        if (a.length == 2 && a[0].equalsIgnoreCase("remove")) { List<String> out = new ArrayList<>(); for (Long id : maces.keySet()) out.add(String.valueOf(slot(id))); return out; }
        if (a.length == 2 && a[0].equalsIgnoreCase("free")) {
            List<String> out = new ArrayList<>(List.of("all"));
            for (Long id : maces.keySet()) out.add(String.valueOf(slot(id)));
            return out;
        }
        return List.of();
    }
}
