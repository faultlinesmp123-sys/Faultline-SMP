package net.faultlinesmp.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;

/**
 * The Farlands' nights (2.0, config {@code farlands-night:}; the Warden of the Rim is gone):
 * <ul>
 *   <li>BLOOD RAIN: every {@code blood-rain.check-minutes} 5, while someone is out there, {@code chance} 8% the rain turns
 *       red for {@code minutes} 8 (or a RIM SIGIL starts it). Red drops fall round everyone in the Farlands, monsters that
 *       spawn (and the ones already near you) get {@code mob-health} +50% / {@code mob-damage} +30% more, and monster drops,
 *       XP and Farlands chest loot are doubled. Being out there when it ends = Index stat {@code blood_rains}.</li>
 *   <li>COLLAPSING WALLS: walk along a wall top / ledge (natural grass, dirt, stone with a drop beside it) and now and then
 *       ({@code collapse.chance} 4% a new block, one per player every 20 s) it cracks under you and a few seconds later a
 *       piece of it breaks off and falls. Never near a block entity (chests, a base).</li>
 *   <li>WATCHERS: tall thin black figures standing still on far wall tops, only the player they watch can see them. Look
 *       straight at one (or come within 24 blocks) and it's gone. Index stat {@code watchers}.</li>
 * </ul>
 * Admin: {@code /farlands bloodrain [start|stop]}, {@code /farlands sigil [n] [player]}, {@code /farlands watcher},
 * {@code /farlands collapse}.
 */
final class FarlandsNight implements Listener {

    static final String WATCHER = "faultline_watcher", BLOOD = "faultline_blood_rain_mob";
    private static final Particle.DustOptions RED = new Particle.DustOptions(Color.fromRGB(0x9E0B0B), 1.3f);
    private static final Particle.DustOptions DEEP = new Particle.DustOptions(Color.fromRGB(0x5A0505), 1.8f);
    /** Only the Farlands' own natural blocks (never cobble / moss / mud / planks: those could be someone's build). */
    private static final Set<Material> CRUMBLE = EnumSet.of(Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT, Material.ROOTED_DIRT,
            Material.STONE, Material.GRAVEL, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF, Material.DEEPSLATE, Material.PODZOL);

    private final FaultlineItems plugin;
    private final Farlands far;
    private final Random random = new Random();
    final NamespacedKey sigilKey, bloodHp, bloodDmg, placedKey;
    /** FaultlineSkills' own placed-block marks (same packing): blocks placed before ours existed count too. */
    private static final NamespacedKey SKILLS_PLACED = NamespacedKey.fromString("faultlineskills:placed");

    private long bloodUntil;                       // server tick count it ends at (0 = off)
    private int tick, nextBloodCheck = 6000;
    private final Set<UUID> sawBlood = new HashSet<>();

    private final Map<UUID, Long> lastBlock = new HashMap<>();
    private final Map<UUID, Integer> collapseReady = new HashMap<>();
    private final List<Crumble> crumbling = new ArrayList<>();

    private final Map<UUID, Watcher> watchers = new HashMap<>();   // viewer -> their watcher
    private final Map<UUID, Integer> watcherNext = new HashMap<>();

    record Crumble(World w, List<Block> blocks, int at, UUID by) { }

    static final class Watcher {
        final List<Display> parts = new ArrayList<>();
        Location at; int born, stare, unseen, scare;
        ItemDisplay head, body, armL, armR;                 // the textured rig (head null = the block-display figure)
        float tilt;                                         // the head's roll it's heading for (a twitch sets it)
    }

    FarlandsNight(FaultlineItems plugin, Farlands far) {
        this.plugin = plugin;
        this.far = far;
        sigilKey = new NamespacedKey(plugin, "rim_sigil");
        bloodHp = new NamespacedKey(plugin, "farlands_blood_hp");
        bloodDmg = new NamespacedKey(plugin, "farlands_blood_dmg");
        placedKey = new NamespacedKey(plugin, "far_placed");
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) {
                Set<String> t = e.getScoreboardTags();
                if (t.contains(WATCHER) || t.contains("faultline_rim_warden") || t.contains("faultline_rim_part")) e.remove();   // + the removed Warden's leftovers
            }
        });
    }

    double cfg(String k, double d) { return FarNerf.get(plugin, "farlands-night." + k, d); }
    boolean flag(String k) { return plugin.getConfig().getBoolean("farlands-night." + k, true); }

    // ================================================================= the Rim Sigil (starts a Blood Rain)

    ItemStack sigil(int n) {
        ItemStack it = new ItemStack(Material.ECHO_SHARD, Math.max(1, n));
        ItemMeta m = it.getItemMeta();
        m.displayName(Component.text("Rim Sigil", NamedTextColor.RED).decoration(TextDecoration.BOLD, true).decoration(TextDecoration.ITALIC, false));
        m.lore(List.of(Component.text("A shard of the edge of the world.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Right-click in the Farlands: the rain", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false),
                Component.text("turns to blood. Stronger monsters,", NamedTextColor.DARK_RED).decoration(TextDecoration.ITALIC, false),
                Component.text("double the loot.", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false)));
        m.setItemModel(NamespacedKey.minecraft("ender_eye"));
        m.addEnchant(org.bukkit.enchantments.Enchantment.LURE, 1, true);
        m.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        m.getPersistentDataContainer().set(sigilKey, PersistentDataType.BYTE, (byte) 1);
        it.setItemMeta(m);
        return it;
    }

    boolean isSigil(ItemStack it) { return it != null && !it.getType().isAir() && it.getPersistentDataContainer().has(sigilKey, PersistentDataType.BYTE); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onSigil(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        if (!isSigil(e.getItem())) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (!Farlands.in(p.getLocation())) { p.sendMessage(ChatColor.RED + "The sigil is cold here. It only wakes in the Farlands."); return; }
        if (bloodRain()) { p.sendMessage(ChatColor.RED + "The rain is already red."); return; }
        startBlood(p.getName());
        if (p.getGameMode() != GameMode.CREATIVE) {
            ItemStack h = p.getInventory().getItemInMainHand();
            if (isSigil(h)) { h.setAmount(h.getAmount() - 1); p.getInventory().setItemInMainHand(h.getAmount() > 0 ? h : null); }
        }
    }

    // ================================================================= blood rain

    boolean bloodRain() { return bloodUntil > tick; }

    void startBlood(String by) {
        bloodUntil = tick + (long) (cfg("blood-rain.minutes", 8) * 1200);
        sawBlood.clear();
        plugin.getLogger().info("[Farlands] Blood Rain" + (by != null ? " (" + by + "'s Rim Sigil)" : ""));
        for (Player p : far.playersOut()) {
            sawBlood.add(p.getUniqueId());
            p.showTitle(Title.title(Component.text("The rain turns red", NamedTextColor.DARK_RED),
                    Component.text("stronger monsters, double the loot", NamedTextColor.GRAY),
                    Title.Times.times(Duration.ofMillis(800), Duration.ofSeconds(3), Duration.ofSeconds(1))));
            p.playSound(p, "minecraft:entity.wither.ambient", SoundCategory.AMBIENT, 0.6f, 0.5f);
            p.playSound(p, "minecraft:ambient.basalt_deltas.mood", SoundCategory.AMBIENT, 1f, 0.6f);
            for (Entity en : p.getNearbyEntities(48, 32, 48)) if (en instanceof LivingEntity m && en instanceof Enemy && !(en instanceof Player)) bloodBuff(m);
        }
    }

    void stopBlood(boolean natural) {
        if (bloodUntil == 0) return;
        bloodUntil = 0;
        for (Player p : far.playersOut()) {
            p.sendActionBar(Component.text("The red rain stops.", NamedTextColor.GRAY));
            if (natural && sawBlood.contains(p.getUniqueId())) Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "index stat " + p.getName() + " blood_rains 1");
        }
        sawBlood.clear();
    }

    void bloodBuff(LivingEntity m) {
        Set<String> tags = m.getScoreboardTags();   // our bosses, hitboxes, echoes keep their own numbers
        if (tags.contains(Farlands.ECHO) || tags.contains(Farlands.TRADER) || tags.contains("faultline_hitbox") || tags.contains("faultline_nest_brood")
                || tags.contains("faultline_player_mimic") || tags.contains("faultline_looter")) return;
        AttributeInstance base = m.getAttribute(Attribute.MAX_HEALTH);
        if (base != null && base.getBaseValue() > 200) return;
        if (m.getScoreboardTags().contains(BLOOD)) return;
        m.addScoreboardTag(BLOOD);
        AttributeInstance hp = m.getAttribute(Attribute.MAX_HEALTH);
        double before = hp == null ? 0 : hp.getValue();
        add(m, Attribute.MAX_HEALTH, bloodHp, cfg("blood-rain.mob-health", 0.5));
        add(m, Attribute.ATTACK_DAMAGE, bloodDmg, cfg("blood-rain.mob-damage", 0.3));
        if (hp != null && before > 0) m.setHealth(Math.max(1, Math.min(hp.getValue(), m.getHealth() * hp.getValue() / before)));
    }

    private static void add(LivingEntity m, Attribute a, NamespacedKey key, double amount) {
        AttributeInstance i = m.getAttribute(a);
        if (i == null || amount == 0) return;
        for (AttributeModifier mod : i.getModifiers()) if (mod.getKey().equals(key)) return;
        i.addModifier(new AttributeModifier(key, amount, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (!bloodRain() || !(e.getEntity() instanceof Enemy) || e.getEntity() instanceof Player) return;
        if (!Farlands.in(e.getLocation())) return;
        LivingEntity m = e.getEntity();
        Bukkit.getScheduler().runTask(plugin, () -> { if (m.isValid() && bloodRain()) bloodBuff(m); });   // after Raids made it an Elite / Mutant
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        if (!bloodRain() || !(e.getEntity() instanceof Enemy) || e.getEntity() instanceof Player || e.getEntity().getKiller() == null) return;
        LivingEntity dead = e.getEntity();
        if (!dead.getScoreboardTags().contains(BLOOD)) return;   // only the mobs the red rain made stronger (never echoes, mimics, looters)
        List<ItemStack> held = new ArrayList<>();   // what it was holding / wearing (picked-up items) never doubles
        if (dead.getEquipment() != null) for (ItemStack it : dead.getEquipment().getArmorContents()) if (it != null) held.add(it);
        if (dead.getEquipment() != null) { held.add(dead.getEquipment().getItemInMainHand()); held.add(dead.getEquipment().getItemInOffHand()); }
        List<ItemStack> extra = new ArrayList<>();
        for (ItemStack it : e.getDrops()) if (doubles(it) && held.stream().noneMatch(h -> h != null && h.isSimilar(it))) extra.add(it.clone());
        e.getDrops().addAll(extra);
        e.setDroppedExp(e.getDroppedExp() * 2);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLoot(LootGenerateEvent e) {
        if (!bloodRain() || e.getLootContext().getLocation() == null || !Farlands.in(e.getLootContext().getLocation())) return;
        if (!e.getLootTable().getKey().getKey().contains("farlands")) return;
        List<ItemStack> loot = new ArrayList<>(e.getLoot()), extra = new ArrayList<>();
        for (ItemStack it : loot) if (doubles(it)) extra.add(it.clone());
        loot.addAll(extra);
        e.setLoot(loot);
    }

    /** Only plain stackable things double (never our own items, never gear). */
    static boolean doubles(ItemStack it) {
        if (it == null || it.getType().isAir() || it.getMaxStackSize() <= 1) return false;
        if (it.getType() == Material.ECHO_SHARD) return false;
        return it.getPersistentDataContainer().getKeys().isEmpty();
    }

    void bloodTick() {
        if (tick >= nextBloodCheck) {
            nextBloodCheck = tick + (int) Math.max(1200, cfg("blood-rain.check-minutes", 5) * 1200);
            if (!bloodRain() && !AllEvents.off() && flag("blood-rain.enabled") && !far.playersOut().isEmpty() && random.nextDouble() < cfg("blood-rain.chance", 0.08)) startBlood(null);
        }
        if (bloodUntil != 0 && tick >= bloodUntil) { stopBlood(true); return; }
        if (!bloodRain() || tick % 4 != 0) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!far.inCached(p)) continue;
            sawBlood.add(p.getUniqueId());
            Location l = p.getLocation();
            for (int i = 0; i < 26; i++) {
                double x = l.getX() + (random.nextDouble() - 0.5) * 22, z = l.getZ() + (random.nextDouble() - 0.5) * 22;
                double top = Math.max(l.getY() + 6, l.getWorld().getHighestBlockYAt((int) Math.floor(x), (int) Math.floor(z)) + 1);
                if (top > l.getY() + 14) continue;   // under a roof / overhang: no rain
                p.spawnParticle(Particle.DUST, x, top + random.nextDouble() * 6, z, 0, 0, -1, 0, 1, i % 4 == 0 ? DEEP : RED);
            }
            p.spawnParticle(Particle.FALLING_DUST, l.clone().add(0, 8, 0), 6, 9, 2, 9, 0, Material.RED_CONCRETE.createBlockData());
        }
    }

    // ================================================================= collapsing walls

    void collapseTick() {
        if (!flag("collapse.enabled")) return;
        for (Player p : far.playersOut()) {
            if (!p.isOnGround() || p.isFlying() || p.isInsideVehicle()) continue;
            Block under = p.getLocation().clone().subtract(0, 0.2, 0).getBlock();
            long key = under.getBlockKey();
            Long was = lastBlock.put(p.getUniqueId(), key);
            if (was != null && was == key) continue;   // only a NEW block rolls
            if (tick < collapseReady.getOrDefault(p.getUniqueId(), 0)) continue;
            if (!CRUMBLE.contains(under.getType()) || placed(under) || !ledge(under)) continue;
            if (random.nextDouble() >= cfg("collapse.chance", 0.04)) continue;
            List<Block> piece = piece(under);
            if (piece.size() < 4) continue;
            collapseReady.put(p.getUniqueId(), tick + (int) (cfg("collapse.cooldown-seconds", 20) * 20));
            crumbling.add(new Crumble(under.getWorld(), piece, tick + (int) cfg("collapse.delay-ticks", 40), p.getUniqueId()));
            p.sendActionBar(Component.text("The ground cracks under you...", NamedTextColor.RED));
            under.getWorld().playSound(under.getLocation(), "minecraft:block.pointed_dripstone.break", SoundCategory.BLOCKS, 1.2f, 0.5f);
        }
        for (Iterator<Crumble> it = crumbling.iterator(); it.hasNext(); ) {
            Crumble c = it.next();
            int left = c.at() - tick;
            if (left > 0) {
                float progress = Math.min(0.95f, 1f - left / (float) cfg("collapse.delay-ticks", 40));
                for (Block b : c.blocks()) {
                    for (Player v : c.w().getPlayers()) if (v.getLocation().distanceSquared(b.getLocation()) < 64 * 64) crack(v, b.getLocation(), progress, b.hashCode());
                    if (random.nextInt(6) == 0) c.w().spawnParticle(Particle.BLOCK, b.getLocation().clone().add(0.5, 1, 0.5), 3, 0.3, 0.1, 0.3, 0, b.getBlockData());
                }
                if (left % 10 == 0) c.w().playSound(c.blocks().get(0).getLocation(), "minecraft:block.gravel.break", SoundCategory.BLOCKS, 1f, 0.6f);
                continue;
            }
            it.remove();
            fall(c);
        }
    }

    /** A wall top / ledge: open air within 3 blocks to a side, going down at least 6. */
    boolean ledge(Block b) {
        World w = b.getWorld();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) for (int r = 1; r <= 3; r++) {
            int x = b.getX() + d[0] * r, z = b.getZ() + d[1] * r;
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            boolean drop = true;
            for (int dy = 0; dy >= -6 && drop; dy--) if (!w.getBlockAt(x, b.getY() + dy, z).isPassable()) drop = false;
            if (drop) return true;
        }
        return false;
    }

    /** The piece that breaks off: a rough disc round the block, 2-3 deep, only natural stuff, never near a block entity. */
    List<Block> piece(Block c) {
        List<Block> out = new ArrayList<>();
        World w = c.getWorld();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = -4; y <= 2; y++) {
            Block b = c.getRelative(x, y, z);
            if (b.getState(false) instanceof org.bukkit.block.TileState) return List.of();   // someone's stuff nearby
        }
        if (anyPlaced(c, 4)) return List.of();   // a player built here: leave the whole spot alone
        double r = 2 + random.nextDouble() * 1.4;
        int depth = 2 + random.nextInt(2);
        int max = (int) cfg("collapse.max-blocks", 40);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            if (x * x + z * z > r * r) continue;
            for (int y = 0; y > -depth; y--) {
                Block b = c.getRelative(x, y, z);
                if (!CRUMBLE.contains(b.getType()) || placed(b)) continue;
                out.add(b);
                if (out.size() >= max) return out;
            }
            Block above = c.getRelative(x, 1, z);   // grass, flowers on top go with it
            if (!above.getType().isAir() && above.isPassable() && !above.isLiquid()) out.add(0, above);
        }
        if (w.getHighestBlockYAt(c.getX(), c.getZ()) > c.getY() + 2) return List.of();   // a cave ceiling, not a wall top
        return out;
    }

    // ---------------------------------------------------------- player-placed blocks never crumble
    static int local(Block b) { return ((b.getX() & 15) << 16) | ((b.getZ() & 15) << 12) | ((b.getY() + 2048) & 4095); }

    private static boolean has(int[] a, int me) {
        if (a != null) for (int v : a) if (v == me) return true;
        return false;
    }

    /** Placed by a player: our own Farlands mark, or FaultlineSkills' mark. */
    boolean placed(Block b) {
        org.bukkit.persistence.PersistentDataContainer pdc = b.getChunk().getPersistentDataContainer();
        int me = local(b);
        return has(pdc.get(placedKey, PersistentDataType.INTEGER_ARRAY), me)
                || (SKILLS_PLACED != null && has(pdc.get(SKILLS_PLACED, PersistentDataType.INTEGER_ARRAY), me));
    }

    /** Any player-placed block within r (x/z) and 4 down / 2 up of c. Reads each chunk's marks once. */
    boolean anyPlaced(Block c, int r) {
        World w = c.getWorld();
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
            if (!w.isChunkLoaded(cx, cz)) continue;
            org.bukkit.persistence.PersistentDataContainer pdc = w.getChunkAt(cx, cz).getPersistentDataContainer();
            for (NamespacedKey k : new NamespacedKey[]{placedKey, SKILLS_PLACED}) {
                if (k == null) continue;
                int[] a = pdc.get(k, PersistentDataType.INTEGER_ARRAY);
                if (a == null) continue;
                for (int v : a) {
                    int x = (cx << 4) + ((v >> 16) & 15), z = (cz << 4) + ((v >> 12) & 15), y = (v & 4095) - 2048;
                    if (Math.abs(x - c.getX()) <= r && Math.abs(z - c.getZ()) <= r && y <= c.getY() + 2 && y >= c.getY() - 4) return true;
                }
            }
        }
        return false;
    }

    void mark(Block b, boolean on) {
        Chunk ch = b.getChunk();
        org.bukkit.persistence.PersistentDataContainer pdc = ch.getPersistentDataContainer();
        int[] a = pdc.getOrDefault(placedKey, PersistentDataType.INTEGER_ARRAY, new int[0]);
        int me = local(b), at = -1;
        for (int i = 0; i < a.length; i++) if (a[i] == me) { at = i; break; }
        if (on && at < 0) {
            int[] n = Arrays.copyOf(a, a.length + 1);
            n[a.length] = me;
            pdc.set(placedKey, PersistentDataType.INTEGER_ARRAY, n);
        } else if (!on && at >= 0) {
            int[] n = new int[a.length - 1];
            System.arraycopy(a, 0, n, 0, at);
            System.arraycopy(a, at + 1, n, at, a.length - at - 1);
            if (n.length == 0) pdc.remove(placedKey); else pdc.set(placedKey, PersistentDataType.INTEGER_ARRAY, n);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceMark(org.bukkit.event.block.BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (CRUMBLE.contains(b.getType()) && Farlands.in(b.getLocation())) mark(b, true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakMark(org.bukkit.event.block.BlockBreakEvent e) {
        Block b = e.getBlock();
        if (CRUMBLE.contains(b.getType()) && Farlands.in(b.getLocation())) mark(b, false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPush(org.bukkit.event.block.BlockPistonExtendEvent e) { pushed(e.getBlocks(), e.getDirection()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPull(org.bukkit.event.block.BlockPistonRetractEvent e) { pushed(e.getBlocks(), e.getDirection()); }

    /** Anything a piston moves in the Farlands is someone's contraption: its new spot counts as placed. */
    private void pushed(List<Block> blocks, org.bukkit.block.BlockFace dir) {
        if (blocks.isEmpty() || !Farlands.in(blocks.get(0).getLocation())) return;
        List<Block> moved = new ArrayList<>();
        for (Block b : blocks) if (CRUMBLE.contains(b.getType())) moved.add(b);
        for (Block b : moved) mark(b, false);
        for (Block b : moved) mark(b.getRelative(dir), true);
    }

    private static void crack(Player v, Location l, float progress, int id) {
        try { v.sendBlockDamage(l, progress, id); } catch (RuntimeException ignored) { }
    }

    void fall(Crumble c) {
        World w = c.w();
        Location mid = c.blocks().get(c.blocks().size() / 2).getLocation().clone().add(0.5, 0.5, 0.5);
        w.playSound(mid, "minecraft:entity.generic.explode", SoundCategory.BLOCKS, 0.7f, 0.5f);
        w.playSound(mid, "minecraft:block.stone.break", SoundCategory.BLOCKS, 1.5f, 0.5f);
        for (Block b : c.blocks()) {
            if (!CRUMBLE.contains(b.getType()) && !(b.isPassable() && !b.getType().isAir())) continue;   // changed meanwhile
            if (placed(b)) continue;   // a player put a block here while it cracked
            for (Player v : w.getPlayers()) if (v.getLocation().distanceSquared(b.getLocation()) < 64 * 64) crack(v, b.getLocation(), 0f, b.hashCode());
            BlockData data = b.getBlockData();
            boolean solid = CRUMBLE.contains(b.getType());
            b.setType(Material.AIR, false);
            if (!solid) continue;
            FallingBlock fb = w.spawnFallingBlock(b.getLocation().clone().add(0.5, 0, 0.5), data);
            fb.setDropItem(false);
            fb.setHurtEntities(true);
            fb.setDamagePerBlock(0.5f);
            fb.setMaxDamage(6);
            fb.addScoreboardTag("faultline_wall_crumble");
            Safe.vel(fb, new Vector((random.nextDouble() - 0.5) * 0.15, -0.05, (random.nextDouble() - 0.5) * 0.15));
            w.spawnParticle(Particle.BLOCK, b.getLocation().clone().add(0.5, 0.5, 0.5), 6, 0.3, 0.3, 0.3, 0, data);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onLand(EntityChangeBlockEvent e) {   // fallen pieces land as rubble: cobble / dirt, a few vanish
        if (!(e.getEntity() instanceof FallingBlock fb) || !fb.getScoreboardTags().contains("faultline_wall_crumble")) return;
        if (random.nextInt(3) == 0) { e.setCancelled(true); fb.remove(); return; }
        Material m = fb.getBlockData().getMaterial();
        if (m == Material.GRASS_BLOCK || m == Material.PODZOL || m == Material.MOSS_BLOCK) fb.setBlockData(Material.DIRT.createBlockData());
        else if (m == Material.STONE || m == Material.DEEPSLATE) fb.setBlockData((m == Material.STONE ? Material.COBBLESTONE : Material.COBBLED_DEEPSLATE).createBlockData());
    }

    /** Admin: crumble the ground right under someone (tests too). */
    boolean collapseUnder(Player p) {
        Block under = p.getLocation().clone().subtract(0, 0.2, 0).getBlock();
        List<Block> piece = piece(under);
        if (piece.isEmpty()) return false;
        crumbling.add(new Crumble(under.getWorld(), piece, tick + (int) cfg("collapse.delay-ticks", 40), p.getUniqueId()));
        return true;
    }

    // ================================================================= watchers
    // 2.0 OVERHAUL (owner): a gaunt figure in a long black coat, arms hanging to its knees with long pale fingers, black hair
    // hanging round a raw, cracked face: two huge hollow eyes with red pin-prick pupils, a mouth that gapes down past its chin.
    // It stands on a far wall top watching you, and creeps closer whenever you look away. GO TO IT (or stare at it too long) and it
    // is suddenly right in front of your face: the music cuts out, the screen flickers dark and light, the sounds come, ~4 s,
    // then it's gone and everything is back to normal. Only the player it watches can see it (Bedrock: black dust + the scare).

    /** Players having the scare right now (Farlands.hushed: their music stays off). */
    static final Set<UUID> SCARED = new HashSet<>();
    private static final float WS = 1.1f;                          // the figure's scale (~4 blocks tall)
    /** {material, x, y, z, sx, sy, sz, light}: each part's bottom middle (x, z) and bottom (y), facing +z (toward the player). */
    private static final Object[][] FIGURE = {
            // legs, feet
            {Material.BLACK_CONCRETE, -0.11, 0.0, 0.0, 0.11, 1.2, 0.12, 0}, {Material.BLACK_CONCRETE, 0.11, 0.0, 0.0, 0.11, 1.2, 0.12, 0},
            {Material.BLACK_CONCRETE, -0.11, 0.0, 0.06, 0.13, 0.08, 0.24, 0}, {Material.BLACK_CONCRETE, 0.11, 0.0, 0.06, 0.13, 0.08, 0.24, 0},
            // the coat: skirt, torn strips, body, hunched shoulders
            {Material.BLACK_WOOL, 0.0, 0.5, 0.0, 0.58, 0.8, 0.32, 0},
            {Material.BLACK_WOOL, -0.22, 0.25, 0.02, 0.1, 0.3, 0.28, 0}, {Material.BLACK_WOOL, 0.19, 0.32, 0.0, 0.12, 0.25, 0.3, 0}, {Material.BLACK_WOOL, 0.02, 0.38, 0.12, 0.14, 0.15, 0.08, 0},
            {Material.BLACK_WOOL, 0.0, 1.25, 0.0, 0.52, 1.3, 0.3, 0},
            {Material.BLACK_WOOL, 0.0, 2.45, 0.04, 0.76, 0.16, 0.34, 0},
            {Material.BLACK_CONCRETE, 0.0, 2.55, 0.08, 0.12, 0.25, 0.12, 0},
            // the head: hair round it, the face plate, cracks
            {Material.BLACK_WOOL, 0.0, 2.72, 0.02, 0.5, 0.62, 0.44, 0},
            {Material.PINK_TERRACOTTA, 0.0, 2.74, 0.24, 0.42, 0.56, 0.04, 4},
            {Material.RED_TERRACOTTA, -0.05, 3.2, 0.265, 0.2, 0.03, 0.01, 3}, {Material.RED_TERRACOTTA, 0.08, 3.05, 0.265, 0.025, 0.16, 0.01, 3},
            {Material.RED_TERRACOTTA, -0.17, 2.82, 0.265, 0.025, 0.12, 0.01, 3},
            // the eyes: dark red rims, huge black hollows, red pin-pricks that glow
            {Material.RED_TERRACOTTA, -0.11, 2.95, 0.264, 0.19, 0.23, 0.01, 2}, {Material.RED_TERRACOTTA, 0.11, 2.95, 0.264, 0.19, 0.23, 0.01, 2},
            {Material.BLACK_CONCRETE, -0.11, 2.97, 0.27, 0.15, 0.19, 0.02, 0}, {Material.BLACK_CONCRETE, 0.11, 2.97, 0.27, 0.15, 0.19, 0.02, 0},
            {Material.REDSTONE_BLOCK, -0.11, 3.05, 0.283, 0.035, 0.035, 0.01, 15}, {Material.REDSTONE_BLOCK, 0.11, 3.05, 0.283, 0.035, 0.035, 0.01, 15},
            // the mouth: a gape down past the chin onto the chest, raw edges, a few teeth
            {Material.NETHER_WART_BLOCK, 0.0, 2.2, 0.268, 0.14, 0.7, 0.015, 2},
            {Material.BLACK_CONCRETE, 0.0, 2.24, 0.276, 0.09, 0.62, 0.02, 0},
            {Material.WHITE_CONCRETE, -0.035, 2.78, 0.288, 0.02, 0.05, 0.01, 3}, {Material.WHITE_CONCRETE, 0.03, 2.7, 0.288, 0.02, 0.05, 0.01, 3}, {Material.WHITE_CONCRETE, -0.03, 2.4, 0.288, 0.02, 0.05, 0.01, 3},
            // hair hanging down the sides, the back and over the face
            {Material.BLACK_WOOL, -0.27, 2.2, 0.05, 0.05, 0.9, 0.05, 0}, {Material.BLACK_WOOL, 0.27, 2.1, 0.0, 0.05, 1.0, 0.05, 0},
            {Material.BLACK_WOOL, 0.0, 2.0, -0.18, 0.46, 0.85, 0.08, 0},
            {Material.BLACK_WOOL, -0.2, 2.35, 0.28, 0.04, 0.6, 0.03, 0}, {Material.BLACK_WOOL, 0.17, 2.5, 0.28, 0.035, 0.45, 0.03, 0},
            // arms hanging to the knees, pale hands, long fingers
            {Material.BLACK_WOOL, -0.37, 1.55, 0.04, 0.1, 0.95, 0.1, 0}, {Material.BLACK_WOOL, 0.37, 1.55, 0.04, 0.1, 0.95, 0.1, 0},
            {Material.BLACK_CONCRETE, -0.39, 0.55, 0.08, 0.08, 1.0, 0.08, 0}, {Material.BLACK_CONCRETE, 0.39, 0.55, 0.08, 0.08, 1.0, 0.08, 0},
            {Material.PINK_TERRACOTTA, -0.39, 0.3, 0.08, 0.09, 0.25, 0.07, 2}, {Material.PINK_TERRACOTTA, 0.39, 0.3, 0.08, 0.09, 0.25, 0.07, 2},
            {Material.WHITE_TERRACOTTA, -0.36, 0.0, 0.07, 0.025, 0.32, 0.025, 2}, {Material.WHITE_TERRACOTTA, -0.41, 0.02, 0.1, 0.025, 0.3, 0.025, 2}, {Material.WHITE_TERRACOTTA, -0.43, 0.06, 0.04, 0.025, 0.26, 0.025, 2},
            {Material.WHITE_TERRACOTTA, 0.36, 0.0, 0.07, 0.025, 0.32, 0.025, 2}, {Material.WHITE_TERRACOTTA, 0.41, 0.02, 0.1, 0.025, 0.3, 0.025, 2}, {Material.WHITE_TERRACOTTA, 0.43, 0.06, 0.04, 0.025, 0.26, 0.025, 2},
    };
    private static final String[] SCARE_SOUNDS = {"minecraft:entity.warden.heartbeat", "minecraft:ambient.cave", "minecraft:entity.ghast.scream", "minecraft:entity.enderman.stare",
            "minecraft:block.sculk_shrieker.shriek", "minecraft:ambient.soul_sand_valley.mood", "minecraft:entity.warden.nearby_closest", "minecraft:entity.phantom.ambient",
            "minecraft:entity.zombie_villager.converted", "minecraft:block.portal.ambient"};

    void watcherTick() {
        if (!flag("watchers.enabled")) { for (UUID id : new ArrayList<>(watchers.keySet())) vanish(id, false); return; }
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Watcher w = watchers.get(id);
            if (w != null) {
                if (!p.isOnline() || p.getWorld() != w.at.getWorld() || w.scare == 0 && !far.inCached(p)) { vanish(id, false); continue; }
                if (w.scare > 0) { scareTick(p, w); continue; }
                Location eye = p.getEyeLocation();
                Vector to = w.at.clone().add(0, 3.1 * WS, 0).toVector().subtract(eye.toVector());
                double d = to.length();
                face(w, p);
                boolean looking = d > 1e-3 && to.clone().normalize().dot(eye.getDirection()) > Math.cos(Math.toRadians(cfg("watchers.stare-degrees", 7)));
                boolean inView = d > 1e-3 && to.clone().normalize().dot(eye.getDirection()) > Math.cos(Math.toRadians(45));
                if (d < cfg("watchers.trigger-distance", 16)) { startScare(p, w); continue; }      // you went to it
                if (looking) { if (++w.stare >= cfg("watchers.stare-ticks", 15)) { startScare(p, w); continue; } }      // ~1.5 s staring at it
                else w.stare = 0;
                // it comes closer while you aren't looking
                if (inView) w.unseen = 0;
                else if (++w.unseen >= 60 && d > 26) { w.unseen = 0; creep(p, w); }
                if (random.nextInt(70) == 0) twitch(w, (random.nextBoolean() ? 1 : -1) * (0.2f + random.nextFloat() * 0.45f));     // now and then the head snaps over
                animate(w, looking || w.stare > 0);
                if (tick - w.born > cfg("watchers.seconds", 90) * 20) vanish(id, false);
                else if (Edition.bedrock(p) && tick % 4 == 0) bedrockShape(p, w);
                continue;
            }
            if (!far.inCached(p) || !Farlands.survival(p) || p.isDead()) continue;
            int next = watcherNext.computeIfAbsent(id, k -> tick + 400 + random.nextInt(400));
            if (tick < next) continue;
            watcherNext.put(id, tick + (int) (cfg("watchers.every-seconds", 30) * 20 * (0.6 + random.nextDouble() * 0.8)));
            if (random.nextDouble() < cfg("watchers.chance", 0.35)) spawnWatcher(p, false);
        }
        watcherNext.keySet().removeIf(u -> Bukkit.getPlayer(u) == null);
    }

    /** A wall top 40-90 blocks off (closer = 26-34 for a "behind you" one) at least 10 above the player, in a loaded chunk. */
    Location watcherSpot(Player p, boolean close) {
        Location l = p.getLocation();
        World w = l.getWorld();
        Vector look = l.getDirection().setY(0);
        for (int tries = 0; tries < 24; tries++) {
            double a = close ? Math.atan2(-look.getZ(), -look.getX()) + (random.nextDouble() - 0.5) * 1.6 : random.nextDouble() * Math.PI * 2;
            double d = close ? 26 + random.nextDouble() * 8 : 40 + random.nextDouble() * 50;
            int x = (int) Math.floor(l.getX() + Math.cos(a) * d), z = (int) Math.floor(l.getZ() + Math.sin(a) * d);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            int y = w.getHighestBlockYAt(x, z);
            if (y < l.getY() + (close ? 3 : 10)) continue;
            Block top = w.getBlockAt(x, y, z);
            if (top.isLiquid() || top.getType().name().contains("LEAVES")) continue;
            return new Location(w, x + 0.5, y + 1, z + 0.5);
        }
        return null;
    }

    Watcher spawnWatcher(Player p, boolean close) {
        Location at = watcherSpot(p, close);
        if (at == null) return null;
        Watcher w = new Watcher();
        w.at = at; w.born = tick;
        if (Boolean.TRUE.equals(plugin.packHas("assets/faultline/items/watcher/body.json"))) {      // the textured, jointed model (tools/watcher_models.py)
            w.body = rigPart(w, p, "body", 0, 0, 0);
            w.head = rigPart(w, p, "head", W_NECK[0], W_NECK[1], W_NECK[2]);
            w.armL = rigPart(w, p, "arm_l", W_SHOULDER[0], W_SHOULDER[1], W_SHOULDER[2]);
            w.armR = rigPart(w, p, "arm_r", -W_SHOULDER[0], W_SHOULDER[1], W_SHOULDER[2]);
        } else
            for (Object[] f : FIGURE) part(w, p, (Material) f[0], (double) f[1], (double) f[2], (double) f[3], ((Double) f[4]).floatValue(), ((Double) f[5]).floatValue(), ((Double) f[6]).floatValue(), (int) f[7]);
        face(w, p);
        watchers.put(p.getUniqueId(), w);
        return w;
    }

    /** Joints of the textured model in model px (tools/watcher_models.py JOINTS); drawn at scale 2 = 1 px is 1/8 block. */
    static final double[] W_NECK = {0.0, 22.0, 0.6}, W_SHOULDER = {3.0, 20.6, 0.4};
    private static final float RIG = 2f;
    private ItemDisplay rigPart(Watcher w, Player viewer, String name, double jx, double jy, double jz) {
        Location base = w.at.clone(); base.setYaw(0); base.setPitch(0);
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta(); m.setItemModel(new NamespacedKey("faultline", "watcher/" + name)); it.setItemMeta(m);
        float k = RIG / 16f;
        ItemDisplay d = base.getWorld().spawn(base, ItemDisplay.class, x -> {
            x.setVisibleByDefault(false);
            x.setPersistent(false);
            x.addScoreboardTag(WATCHER);
            x.addScoreboardTag("faultline_no_bedrock_fx");
            x.setItemStack(it);
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            x.setTransformation(new Transformation(new Vector3f((float) jx * k, (float) jy * k, (float) jz * k), new Quaternionf().rotateY((float) Math.PI), new Vector3f(RIG, RIG, RIG), new Quaternionf()));
            x.setViewRange(4f);
            x.setTeleportDuration(0);
            x.setInterpolationDuration(3);
            x.setBrightness(new Display.Brightness(3, 3));
        });
        viewer.showEntity(plugin, d);
        w.parts.add(d);
        return d;
    }
    /** A twitch: the head snaps to a new roll (the animation eases everything else). */
    private void twitch(Watcher w, float roll) { w.tilt = roll; }

    /** THE ANIMATION (the rig, every 2 ticks): it breathes (slow, uneven, the chest rising), its long arms sway a little out of time
     *  with each other, its head lolls slowly; looked at, the head cocks over to one side and stays there, shivering; while it creeps
     *  closer its head snaps about; in the scare its arms come up, reaching for your face, trembling, the head jerking hard. */
    private void animate(Watcher w, boolean looked) {
        if (w.head == null) return;
        float t = (tick - w.born) / 20f, k = RIG / 16f;
        boolean scare = w.scare > 0;
        float breathe = (float) (0.018 * Math.sin(t * 1.1) + 0.008 * Math.sin(t * 2.7));
        Quaternionf flip = new Quaternionf().rotateY((float) Math.PI);
        pose(w.body, 0, 0, 0, new Quaternionf(flip), new Vector3f(RIG, RIG * (1 + breathe), RIG));
        // arms: a slow sway, or reaching forward in the scare (model front = +z: a negative x-roll swings the arm forward)
        for (int s = -1; s <= 1; s += 2) {
            ItemDisplay arm = s > 0 ? w.armL : w.armR;
            float sway = (float) (0.07 * Math.sin(t * 0.9 + (s > 0 ? 0 : 1.9)) + 0.03 * Math.sin(t * 2.3 + s));
            float reach = scare ? -1.35f + (random.nextFloat() - 0.5f) * 0.18f : sway;
            float out = scare ? 0.12f * s : 0.04f * s + (float) (0.02 * Math.sin(t * 0.7 + s));
            pose(arm, s * W_SHOULDER[0] * k, W_SHOULDER[1] * k * (1 + breathe), W_SHOULDER[2] * k, new Quaternionf(flip).rotateX(reach).rotateZ(out), new Vector3f(RIG, RIG, RIG));
        }
        float roll = w.tilt + (float) (0.10 * Math.sin(t * 0.45));
        if (looked && !scare) roll = 0.75f * (w.tilt >= 0 ? 1 : -1) + (random.nextFloat() - 0.5f) * 0.06f;            // it cocks its head at you
        if (scare) roll = (random.nextFloat() - 0.5f) * 1.6f;
        float nod = scare ? (random.nextFloat() - 0.5f) * 0.8f : (float) (0.12 + 0.06 * Math.sin(t * 0.3));          // its head hangs forward
        pose(w.head, W_NECK[0] * k, W_NECK[1] * k * (1 + breathe), W_NECK[2] * k, new Quaternionf(flip).rotateX(nod).rotateZ(roll), new Vector3f(RIG, RIG, RIG));
    }
    private static void pose(ItemDisplay d, double x, double y, double z, Quaternionf rot, Vector3f scale) {
        if (d == null || !d.isValid()) return;
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(2);
        d.setTransformation(new Transformation(new Vector3f((float) x, (float) y, (float) z), rot, scale, new Quaternionf()));
    }

    private void part(Watcher w, Player viewer, Material m, double x, double y, double z, float sx, float sy, float sz, int light) {
        Location base = w.at.clone();
        base.setYaw(0); base.setPitch(0);
        BlockDisplay d = base.getWorld().spawn(base, BlockDisplay.class, bd -> {
            bd.setVisibleByDefault(false);
            bd.setPersistent(false);
            bd.addScoreboardTag(WATCHER);
            bd.addScoreboardTag("faultline_no_bedrock_fx");
            bd.setBlock(m.createBlockData());
            bd.setTransformation(new Transformation(new Vector3f(((float) x - sx / 2) * WS, (float) y * WS, ((float) z - sz / 2) * WS), new Quaternionf(), new Vector3f(sx * WS, sy * WS, sz * WS), new Quaternionf()));
            bd.setViewRange(4f);
            bd.setTeleportDuration(0);
            bd.setBrightness(new Display.Brightness(light, light));
        });
        viewer.showEntity(plugin, d);
        w.parts.add(d);
    }

    void face(Watcher w, Player p) {
        Vector to = p.getLocation().toVector().subtract(w.at.toVector());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
        for (Display d : w.parts) if (d.isValid() && Math.abs(((d.getLocation().getYaw() - yaw) % 360 + 540) % 360 - 180) > 2) d.setRotation(yaw, 0);
    }

    /** Moves the whole figure (parts keep their offsets). */
    private void moveTo(Watcher w, Location to) {
        w.at = to.clone();
        Location base = to.clone(); base.setYaw(0); base.setPitch(0);
        for (Display d : w.parts) if (d.isValid()) { float yaw = d.getLocation().getYaw(); Location l = base.clone(); l.setYaw(yaw); d.teleport(l); }
    }

    /** While you look away it steps closer: a third of the way, onto open ground. */
    private void creep(Player p, Watcher w) {
        Location l = p.getLocation();
        Vector dir = l.toVector().subtract(w.at.toVector()).setY(0);
        double d = dir.length();
        if (d < 1) return;
        Vector step = dir.normalize().multiply(Math.min(d / 3, d - 22));
        World wd = w.at.getWorld();
        int x = (int) Math.floor(w.at.getX() + step.getX()), z = (int) Math.floor(w.at.getZ() + step.getZ());
        if (!wd.isChunkLoaded(x >> 4, z >> 4)) return;
        int y = wd.getHighestBlockYAt(x, z);
        Block top = wd.getBlockAt(x, y, z);
        if (top.isLiquid() || top.getType().name().contains("LEAVES")) return;
        moveTo(w, new Location(wd, x + 0.5, y + 1, z + 0.5));
        face(w, p);
        twitch(w, (random.nextBoolean() ? 1 : -1) * 0.6f);
    }

    /** THE SCARE: it is right in front of your face, the music stops, the screen flickers, ~4 s, then it's gone. */
    private void startScare(Player p, Watcher w) {
        w.scare = 1;
        SCARED.add(p.getUniqueId());
        p.stopSound(SoundCategory.MUSIC);
        p.stopAllSounds();
        closeUp(p, w, 2.0);
        p.playSound(p.getLocation(), "minecraft:entity.warden.roar", SoundCategory.HOSTILE, 0.9f, 0.5f);
        p.playSound(p.getLocation(), "minecraft:entity.elder_guardian.curse", SoundCategory.HOSTILE, 0.8f, 0.6f);
        p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 100, 0, true, false, false));
    }
    private void closeUp(Player p, Watcher w, double dist) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().setY(0);
        if (dir.lengthSquared() < 1e-6) dir = new Vector(0, 0, 1);
        dir.normalize();
        Location at = eye.clone().add(dir.multiply(dist)).subtract(0, 3.05 * WS, 0);
        moveTo(w, at);
        face(w, p);
    }
    private void scareTick(Player p, Watcher w) {
        w.scare += 2;                                                  // (watcherTick runs every 2 ticks)
        int t = w.scare;
        // the screen flickers: dark, light, dark...
        boolean dark = (t / 4) % 2 == 0 || random.nextInt(4) == 0;
        if (dark) p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 6, 0, true, false, false));
        else p.removePotionEffect(PotionEffectType.BLINDNESS);
        p.setPlayerTime(dark ? 18000 : 6000, false);
        // it jitters: nearer, further, a little to the side
        closeUp(p, w, 1.3 + random.nextDouble() * 1.4);
        animate(w, true);
        if (random.nextInt(3) == 0) { Location l = w.at.clone().add((random.nextDouble() - 0.5) * 0.6, 0, (random.nextDouble() - 0.5) * 0.6); moveTo(w, l); face(w, p); }
        if (t % 6 == 0) p.playSound(p.getLocation(), SCARE_SOUNDS[random.nextInt(SCARE_SOUNDS.length)], SoundCategory.HOSTILE, 0.7f + random.nextFloat() * 0.5f, 0.4f + random.nextFloat() * 0.5f);
        if (Edition.bedrock(p)) bedrockShape(p, w);
        for (String k : Farlands.VANILLA_MUSIC) p.stopSound(k, SoundCategory.MUSIC);
        if (t >= cfg("watchers.scare-ticks", 80)) vanish(p.getUniqueId(), true);
    }

    void bedrockShape(Player p, Watcher w) {   // Bedrock can't see displays: a black dust figure with a red-eyed face for them
        for (double y = 0; y < 3.4 * WS; y += 0.22) p.spawnParticle(Particle.DUST, w.at.clone().add(0, y, 0), 1, 0.07, 0, 0.07, 0, new Particle.DustOptions(Color.BLACK, 1.4f));
        p.spawnParticle(Particle.DUST, w.at.clone().add(0, 3.15 * WS, 0), 3, 0.08, 0.02, 0.08, 0, new Particle.DustOptions(Color.RED, 0.8f));
    }

    void vanish(UUID viewer, boolean seen) {
        Watcher w = watchers.remove(viewer);
        if (w == null) return;
        for (Display d : w.parts) if (d.isValid()) d.remove();
        Player p = Bukkit.getPlayer(viewer);
        boolean scared = SCARED.remove(viewer);
        if (p != null && scared) {                                     // everything back to normal
            p.removePotionEffect(PotionEffectType.BLINDNESS);
            PotionEffect dk = p.getPotionEffect(PotionEffectType.DARKNESS);
            if (dk != null && dk.isAmbient() && dk.getDuration() <= 100) p.removePotionEffect(PotionEffectType.DARKNESS);
            p.resetPlayerTime();
            far.musicReset(viewer);
        }
        if (p == null || !seen) return;
        p.spawnParticle(Particle.LARGE_SMOKE, w.at.clone().add(0, 1.6, 0), 20, 0.2, 1.0, 0.2, 0.01);
        p.playSound(w.at, "minecraft:entity.enderman.teleport", SoundCategory.AMBIENT, 0.4f, 0.4f);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "index stat " + p.getName() + " watchers 1");
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "index discover " + p.getName() + " farlands_watcher");
        if (random.nextDouble() < cfg("watchers.return-chance", 0.15))   // ...and sometimes it's behind you a moment later
            Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline() && far.inCached(p) && !watchers.containsKey(viewer)) spawnWatcher(p, true); }, 200L);
    }

    boolean hasWatcher(Player p) { return watchers.containsKey(p.getUniqueId()); }

    // ================================================================= ticks

    void tick() {
        tick++;
        try {
            bloodTick();
            if (tick % 10 == 0) collapseTick();
            if (tick % 2 == 0) watcherTick();
            if (tick % 1200 == 0) { lastBlock.keySet().removeIf(u -> Bukkit.getPlayer(u) == null); collapseReady.values().removeIf(t -> t < tick); }
        } catch (RuntimeException ex) {
            StackTraceElement at = Arrays.stream(ex.getStackTrace()).filter(st -> st.getClassName().startsWith("net.faultlinesmp")).findFirst().orElse(null);
            plugin.getLogger().warning("[Farlands night] " + ex + (at == null ? "" : " at " + at.getMethodName() + ":" + at.getLineNumber()));
        }
    }

    void shutdown() {
        for (UUID id : new ArrayList<>(watchers.keySet())) vanish(id, false);
        for (Crumble c : crumbling) for (Block b : c.blocks()) for (Player v : c.w().getPlayers()) crack(v, b.getLocation(), 0f, b.hashCode());
        crumbling.clear();
    }

    String status() {
        return "blood rain: " + (bloodRain() ? ((bloodUntil - tick) / 20) + " s left" : "no") + ", watchers out: " + watchers.size() + ", crumbling: " + crumbling.size();
    }
}
