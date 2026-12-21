package net.faultlinesmp.items;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.data.BlockData;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

import java.util.*;

/**
 * THE WINTER BOSSES (Items 2.0, config winter-bosses:). Five snow bosses, each a jointed model of block displays round an
 * invisible body mob (Java sees the model, Bedrock sees BedrockFx's block mirrors of it), six moves each, a boss bar, and
 * below half health a faster, harder second phase.
 *   KRAMPUS (Christmas, night), SANTA CLAUS (Christmas), THE YULE CAT (Christmas, night), GRYLA (Christmas, night) and
 *   THE ENDER TYRANT (all year).
 * They only come NATURALLY in snowy biomes on the surface (`WildMobs.snowy`): every minute each survival player in the
 * Overworld out in the snow rolls each boss's chance, at most `max-alive` 2 at once and one natural spawn every
 * `natural-gap-minutes` 40. Krampus' Bell works in the snow at Christmas; the other summon items are admin only
 * (/itemsmenu, /winterboss). Drops: Krampus = Krampus' Tooth + Hungry, Santa = Santa's Hat, Gryla = Hungry, the Yule Cat =
 * Disable, the Ender Tyrant = Dragon's Will + Dragon (accessories here, the books through Enchants.DROPS by Index entry).
 */
final class WinterBosses implements Listener, TabExecutor {

    static final String TAG = "faultline_winter_boss", PART_TAG = "faultline_winter_part",
            MINION_TAG = "faultline_winter_minion", SHOT_TAG = "faultline_winter_shot";

    enum Kind {
        KRAMPUS("krampus", "Krampus", NamedTextColor.DARK_RED, BarColor.RED, true, true, "faultline_krampus", "krampus"),
        SANTA("santa", "Santa Claus", NamedTextColor.RED, BarColor.RED, true, false, "faultline_santa", "santa_claus"),
        YULE_CAT("yulecat", "The Yule Cat", NamedTextColor.GOLD, BarColor.YELLOW, true, true, "faultline_yule_cat", "the_yule_cat"),
        GRYLA("gryla", "Gryla", NamedTextColor.DARK_GREEN, BarColor.GREEN, true, true, "faultline_gryla", "gryla"),
        ENDER_TYRANT("endertyrant", "The Ender Tyrant", NamedTextColor.DARK_PURPLE, BarColor.PURPLE, false, false, "faultline_ender_tyrant", "the_ender_tyrant");

        final String id, title, tag, entry;
        final NamedTextColor color;
        final BarColor bar;
        final boolean winter, night;

        Kind(String id, String title, NamedTextColor color, BarColor bar, boolean winter, boolean night, String tag, String entry) {
            this.id = id; this.title = title; this.color = color; this.bar = bar; this.winter = winter; this.night = night; this.tag = tag; this.entry = entry;
        }

        static Kind of(String s) {
            for (Kind k : values()) if (k.id.equalsIgnoreCase(s) || k.name().equalsIgnoreCase(s)) return k;
            return null;
        }
    }

    // ---------------------------------------------------------------- the rig

    enum Role { ROOT, TORSO, HEAD, JAW, ARM_L, ARM_R, LEG_L, LEG_R, LEG_BL, LEG_BR, TAIL, WING_L, WING_R, SWAY, STATIC }

    /** One block display: its joint (relative to its parent's joint), its box (from the joint) and base rotation. */
    static final class Spec {
        String name, parent, block;
        Role role;
        float jx, jy, jz, mx, my, mz, sx, sy, sz, rx, ry, rz;
        int light = -1;
        Spec rot(double x, double y, double z) { rx = (float) x; ry = (float) y; rz = (float) z; return this; }
        Spec glow(int l) { light = l; return this; }
    }

    static final class Model {
        final List<Spec> parts = new ArrayList<>();
        Spec p(String name, Role role, String parent, double jx, double jy, double jz, double mx, double my, double mz,
               double sx, double sy, double sz, String block) {
            Spec s = new Spec();
            s.name = name; s.role = role; s.parent = parent; s.block = block;
            s.jx = (float) jx; s.jy = (float) jy; s.jz = (float) jz;
            s.mx = (float) mx; s.my = (float) my; s.mz = (float) mz;
            s.sx = (float) sx; s.sy = (float) sy; s.sz = (float) sz;
            parts.add(s);
            return s;
        }
        /** A box centred on x/z at the joint, from y0 for h. */
        Spec c(String name, Role role, String parent, double jx, double jy, double jz, double w, double y0, double h, double d, double z0, String block) {
            return p(name, role, parent, jx, jy, jz, -w / 2, y0, z0, w, h, d, block);
        }
    }

    // gesture slots: what a move asks the body to do (eased each tick)
    static final int AL = 0, AR = 1, SPREAD = 2, TP = 3, HP = 4, CR = 5, WG = 6, JW = 7, SP = 8, TL = 9, LEAP = 10, G = 11;

    final class Part {
        final Spec s;
        final Display d;
        int parent = -1;
        Part(Spec s, Display d) { this.s = s; this.d = d; }
    }

    final class Boss {
        final Kind kind;
        Mob body;
        final List<Part> parts = new ArrayList<>();
        BossBar bar;
        float k = 1;
        int tick, nextMove = 60, move = -1, mt, last = -1, phase = 1, idleSince;
        final float[] want = new float[G], cur = new float[G];
        double walk, walkAmp, lastX, lastZ, yaw;
        boolean hidden, natural;
        Player target, held;
        int heldT;
        double heldHits;
        Location mark;
        final List<Location> marks = new ArrayList<>();
        final Map<UUID, Double> damage = new HashMap<>();
        final Set<UUID> fighters = new HashSet<>(), minions = new HashSet<>(), hitOnce = new HashSet<>();
        final List<Object[]> later = new ArrayList<>();
        Boss(Kind k) { kind = k; }
        void at(int delay, Runnable r) { later.add(new Object[]{tick + delay, r}); }
    }

    private final FaultlineItems plugin;
    private final Random random = new Random();
    final Map<Kind, Boss> live = new EnumMap<>(Kind.class);
    private final Map<Kind, Model> models = new EnumMap<>(Kind.class);
    final NamespacedKey summonKey, shotKey;
    private long nextNatural, lastNaturalSpawn;
    private int errors;

    WinterBosses(FaultlineItems plugin) {
        this.plugin = plugin;
        summonKey = new NamespacedKey(plugin, "winter_summon");
        shotKey = new NamespacedKey(plugin, "winter_shot");
        for (Kind k : Kind.values()) models.put(k, build(k));
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) clean(e);
        });
    }

    private void clean(Entity e) {
        Set<String> t = e.getScoreboardTags();
        if (t.contains(TAG) || t.contains(PART_TAG) || t.contains(MINION_TAG) || t.contains(SHOT_TAG)) e.remove();
    }

    @EventHandler public void onLoad(org.bukkit.event.world.EntitiesLoadEvent e) {
        for (Entity en : e.getEntities()) {
            if (!en.getScoreboardTags().contains(TAG) && !en.getScoreboardTags().contains(PART_TAG) && !en.getScoreboardTags().contains(MINION_TAG)) continue;
            boolean ours = false;
            for (Boss b : live.values()) if (b.body == en || b.minions.contains(en.getUniqueId()) || b.parts.stream().anyMatch(p -> p.d == en)) ours = true;
            if (!ours) en.remove();
        }
    }

    double cfg(String path, double def) { return plugin.getConfig().getDouble("winter-bosses." + path, def); }
    double kcfg(Kind k, String path, double def) { return plugin.getConfig().getDouble("winter-bosses." + k.id + "." + path, def); }

    boolean season() { return plugin.krampus == null || plugin.krampus.season(); }

    // ---------------------------------------------------------------- models

    private static Material chainMat() {
        Material m = Material.matchMaterial("IRON_CHAIN");
        if (m == null) m = Material.matchMaterial("CHAIN");
        return m == null ? Material.IRON_BARS : m;
    }

    private Model build(Kind k) {
        Model m = new Model();
        String chain = chainMat().getKey().toString();
        switch (k) {
            case SANTA -> {
                // a round jolly giant in red and white with a sack and a candy cane
                m.c("leg_l", Role.LEG_L, null, 0.24, 1.1, 0, 0.38, -1.1, 1.1, 0.38, -0.19, "red_wool");
                m.p("boot_l", Role.STATIC, "leg_l", 0, -1.1, 0, -0.21, 0, -0.22, 0.42, 0.32, 0.54, "black_concrete");
                m.c("leg_r", Role.LEG_R, null, -0.24, 1.1, 0, 0.38, -1.1, 1.1, 0.38, -0.19, "red_wool");
                m.p("boot_r", Role.STATIC, "leg_r", 0, -1.1, 0, -0.21, 0, -0.22, 0.42, 0.32, 0.54, "black_concrete");
                m.c("torso", Role.TORSO, null, 0, 1.1, 0, 1.22, 0, 1.12, 1.0, -0.5, "red_wool");
                m.c("belly", Role.STATIC, "torso", 0, 0, 0, 1.0, 0.08, 0.8, 0.22, 0.48, "red_wool");
                m.c("hem", Role.STATIC, "torso", 0, 0, 0, 1.28, -0.02, 0.16, 1.24, -0.54, "white_wool");
                m.c("belt", Role.STATIC, "torso", 0, 0, 0, 1.28, 0.36, 0.2, 1.28, -0.54, "black_concrete");
                m.c("buckle", Role.STATIC, "torso", 0, 0, 0, 0.32, 0.34, 0.24, 0.06, 0.73, "gold_block").glow(13);
                m.c("trim", Role.STATIC, "torso", 0, 0, 0, 0.24, 0.56, 0.54, 0.06, 0.69, "white_wool");
                m.c("button1", Role.STATIC, "torso", 0, 0, 0, 0.08, 0.7, 0.08, 0.03, 0.75, "black_concrete");
                m.c("button2", Role.STATIC, "torso", 0, 0, 0, 0.08, 0.9, 0.08, 0.03, 0.75, "black_concrete");
                m.c("head", Role.HEAD, "torso", 0, 1.12, 0, 0.68, 0, 0.64, 0.68, -0.34, "white_terracotta");
                m.c("beard", Role.STATIC, "head", 0, 0, 0, 0.74, -0.46, 0.66, 0.36, 0.06, "white_wool");
                m.c("beard_tip", Role.STATIC, "head", 0, 0, 0, 0.44, -0.66, 0.24, 0.26, 0.14, "white_wool");
                m.c("stache", Role.STATIC, "head", 0, 0, 0, 0.62, 0.16, 0.1, 0.08, 0.36, "white_concrete");
                m.c("nose", Role.STATIC, "head", 0, 0, 0, 0.13, 0.22, 0.13, 0.07, 0.34, "pink_terracotta");
                m.p("eye_l", Role.STATIC, "head", 0, 0, 0, 0.08, 0.36, 0.33, 0.1, 0.08, 0.03, "black_concrete");
                m.p("eye_r", Role.STATIC, "head", 0, 0, 0, -0.18, 0.36, 0.33, 0.1, 0.08, 0.03, "black_concrete");
                m.c("brim", Role.STATIC, "head", 0, 0, 0, 0.76, 0.58, 0.15, 0.76, -0.38, "white_wool");
                m.c("hat", Role.STATIC, "head", 0, 0, 0, 0.62, 0.72, 0.26, 0.62, -0.31, "red_wool");
                m.c("hat_tip", Role.STATIC, "head", 0, 0.96, -0.06, 0.36, 0, 0.42, 0.36, -0.18, "red_wool").rot(-0.7, 0, 0);
                m.c("pompom", Role.STATIC, "hat_tip", 0, 0.42, 0, 0.26, 0, 0.26, 0.26, -0.13, "white_wool");
                m.c("arm_l", Role.ARM_L, "torso", 0.74, 1.0, 0, 0.36, -0.95, 0.95, 0.36, -0.18, "red_wool").rot(0, 0, 0.15);
                m.c("cuff_l", Role.STATIC, "arm_l", 0, -0.95, 0, 0.42, -0.1, 0.18, 0.42, -0.21, "white_wool");
                m.c("glove_l", Role.STATIC, "arm_l", 0, -0.95, 0, 0.32, -0.36, 0.26, 0.32, -0.16, "black_wool");
                m.c("arm_r", Role.ARM_R, "torso", -0.74, 1.0, 0, 0.36, -0.95, 0.95, 0.36, -0.18, "red_wool").rot(0, 0, -0.15);
                m.c("cuff_r", Role.STATIC, "arm_r", 0, -0.95, 0, 0.42, -0.1, 0.18, 0.42, -0.21, "white_wool");
                m.c("glove_r", Role.STATIC, "arm_r", 0, -0.95, 0, 0.32, -0.36, 0.26, 0.32, -0.16, "black_wool");
                // the candy cane, held pointing forward out of the right fist
                String[] stripes = {"red_concrete", "white_concrete", "red_concrete", "white_concrete", "red_concrete"};
                String prev = "arm_r";
                for (int i = 0; i < stripes.length; i++) {
                    Spec s = m.c("cane" + i, Role.STATIC, prev, 0, i == 0 ? -1.16 : 0.3, 0, 0.13, 0, 0.3, 0.13, -0.065, stripes[i]);
                    if (i == 0) s.rot(Math.PI / 2, 0, 0);
                    prev = "cane" + i;
                }
                m.c("hook0", Role.STATIC, prev, 0, 0.3, 0, 0.13, 0, 0.26, 0.13, -0.065, "white_concrete").rot(1.1, 0, 0);
                m.c("hook1", Role.STATIC, "hook0", 0, 0.26, 0, 0.13, 0, 0.24, 0.13, -0.065, "red_concrete").rot(1.2, 0, 0);
                // the sack on his back
                m.c("sack", Role.SWAY, "torso", 0, 0.55, -0.55, 1.0, -0.25, 1.2, 0.72, -0.72, "brown_wool");
                m.c("sack_top", Role.STATIC, "sack", 0, 0.95, -0.36, 0.34, 0, 0.26, 0.34, -0.17, "brown_terracotta");
                m.c("sack_tie", Role.STATIC, "sack", 0, 0.88, -0.36, 0.4, 0, 0.08, 0.4, -0.2, "gold_block").glow(12);
            }
            case KRAMPUS -> {
                // a hunched goat demon: digitigrade legs, curled horns, a lolling tongue, chains, a birch switch, a basket
                for (int s = -1; s <= 1; s += 2) {
                    String side = s < 0 ? "r" : "l";
                    m.c("thigh_" + side, s < 0 ? Role.LEG_R : Role.LEG_L, null, 0.26 * s, 1.45, 0, 0.42, -0.72, 0.72, 0.42, -0.21, "black_wool").rot(-0.25, 0, 0);
                    m.c("shin_" + side, Role.STATIC, "thigh_" + side, 0, -0.72, 0, 0.3, -0.72, 0.72, 0.3, -0.15, "gray_wool").rot(0.55, 0, 0);
                    m.c("hoof_" + side, Role.STATIC, "shin_" + side, 0, -0.72, 0, 0.32, -0.2, 0.22, 0.38, -0.12, "blackstone").rot(-0.3, 0, 0);
                }
                m.c("torso", Role.TORSO, null, 0, 1.45, 0, 1.12, 0, 1.2, 0.82, -0.42, "black_wool").rot(0.3, 0, 0);
                m.c("ruff", Role.STATIC, "torso", 0, 0, 0, 0.92, 0.1, 1.05, 0.16, 0.36, "brown_wool");
                m.c("mane", Role.STATIC, "torso", 0, 0, 0, 1.26, 0.85, 0.5, 0.95, -0.5, "black_wool");
                m.p("chain_x", Role.STATIC, "torso", 0, 0, 0, -0.62, 0.48, 0.42, 1.24, 0.16, 0.12, chain + "[axis=x]");
                m.p("bell", Role.STATIC, "torso", 0, 0, 0, -0.2, 0.18, 0.44, 0.4, 0.4, 0.4, "bell[attachment=ceiling]").glow(12);
                m.c("tail", Role.TAIL, "torso", 0, 0.12, -0.42, 0.2, 0, 0.42, 0.2, -0.1, "black_wool").rot(-2.3, 0, 0);
                m.c("head", Role.HEAD, "torso", 0, 1.2, 0.18, 0.62, 0, 0.6, 0.7, -0.25, "brown_terracotta");
                m.c("snout", Role.STATIC, "head", 0, 0, 0, 0.42, 0.02, 0.32, 0.36, 0.44, "black_terracotta");
                m.p("eye_l", Role.STATIC, "head", 0, 0, 0, 0.12, 0.38, 0.445, 0.12, 0.08, 0.03, "redstone_block").glow(15);
                m.p("eye_r", Role.STATIC, "head", 0, 0, 0, -0.24, 0.38, 0.445, 0.12, 0.08, 0.03, "redstone_block").glow(15);
                m.c("beard", Role.STATIC, "head", 0, 0, 0, 0.26, -0.3, 0.32, 0.18, 0.5, "black_wool");
                m.c("tongue", Role.JAW, "head", 0, 0.06, 0.78, 0.16, -0.55, 0.55, 0.06, -0.03, "red_concrete").rot(0.25, 0, 0);
                for (int s = -1; s <= 1; s += 2) {
                    String side = s < 0 ? "r" : "l";
                    m.c("horn0_" + side, Role.STATIC, "head", 0.24 * s, 0.56, -0.02, 0.17, 0, 0.42, 0.17, -0.085, "gray_terracotta").rot(-0.25, 0, -0.6 * s);
                    m.c("horn1_" + side, Role.STATIC, "horn0_" + side, 0, 0.42, 0, 0.15, 0, 0.4, 0.15, -0.075, "gray_terracotta").rot(-0.95, 0, -0.2 * s);
                    m.c("horn2_" + side, Role.STATIC, "horn1_" + side, 0, 0.4, 0, 0.12, 0, 0.36, 0.12, -0.06, "light_gray_terracotta").rot(-1.15, 0, 0);
                    m.c("horn3_" + side, Role.STATIC, "horn2_" + side, 0, 0.36, 0, 0.08, 0, 0.26, 0.08, -0.04, "bone_block").rot(-1.0, 0, 0);
                    m.c("ear_" + side, Role.STATIC, "head", 0.34 * s, 0.4, 0.1, 0.24, -0.06, 0.12, 0.08, -0.04, "brown_terracotta").rot(0, 0, 1.2 * s);
                    String arm = "arm_" + side;
                    m.c(arm, s < 0 ? Role.ARM_R : Role.ARM_L, "torso", 0.7 * s, 1.05, 0.1, 0.34, -1.25, 1.25, 0.34, -0.17, "black_wool").rot(0, 0, 0.12 * s);
                    m.c("claw_" + side, Role.STATIC, arm, 0, -1.25, 0, 0.38, -0.32, 0.32, 0.38, -0.19, "blackstone");
                    m.c("talon_" + side, Role.STATIC, arm, 0, -1.25, 0, 0.32, -0.46, 0.16, 0.12, 0.08, "bone_block");
                }
                // birch switch: a fanned bundle of thin birch sticks from the right claw, pointing forward
                for (int i = -1; i <= 1; i++)
                    m.c("switch" + (i + 1), Role.STATIC, "arm_r", 0, -1.4, 0.05, 0.07, 0, 1.35, 0.07, -0.035, "stripped_birch_log").rot(Math.PI / 2 + 0.12 * i, 0.18 * i, 0);
                m.c("binding", Role.STATIC, "arm_r", 0, -1.42, 0.05, 0.18, -0.05, 0.12, 0.18, -0.09, "red_wool").rot(Math.PI / 2, 0, 0);
                // a chain hanging from the left claw
                m.p("chain_l", Role.SWAY, "arm_l", 0, -1.4, 0, -0.07, -1.3, -0.07, 0.14, 1.3, 0.14, chain + "[axis=y]");
                // the wicker basket with a child's leg sticking out
                m.c("basket", Role.SWAY, "torso", 0, 0.62, -0.42, 0.95, -0.3, 1.05, 0.62, -0.62, "stripped_spruce_log");
                m.c("basket_rim", Role.STATIC, "basket", 0, 0, 0, 1.02, 0.72, 0.1, 0.7, -0.66, "spruce_planks");
                m.p("kid_leg", Role.STATIC, "basket", 0, 0, 0, 0.12, 0.72, -0.4, 0.14, 0.42, 0.14, "red_wool");
                m.p("kid_boot", Role.STATIC, "basket", 0, 0, 0, 0.1, 1.14, -0.42, 0.18, 0.12, 0.22, "black_concrete");
            }
            case YULE_CAT -> {
                // a huge black cat, glowing eyes, a red ribbon collar with a bell
                m.c("torso", Role.TORSO, null, 0, 1.6, 0, 1.4, -0.55, 1.1, 3.0, -1.6, "black_wool");
                m.c("belly", Role.STATIC, "torso", 0, 0, 0, 1.2, -0.66, 0.14, 2.4, -1.3, "gray_wool");
                m.c("spine", Role.STATIC, "torso", 0, 0, 0, 0.5, 0.52, 0.14, 2.6, -1.4, "black_concrete");
                m.c("shoulder", Role.STATIC, "torso", 0, 0, 0, 1.5, -0.4, 1.0, 0.9, 0.55, "black_wool");
                m.c("collar", Role.STATIC, "torso", 0, 0, 0, 1.3, 0.0, 0.2, 0.2, 1.3, "red_wool");
                m.p("collar_bell", Role.STATIC, "torso", 0, 0, 0, -0.18, -0.3, 1.36, 0.36, 0.36, 0.36, "bell[attachment=ceiling]").glow(14);
                m.c("head", Role.HEAD, "torso", 0, 0.35, 1.4, 1.2, -0.45, 1.0, 0.95, -0.1, "black_wool");
                m.c("muzzle", Role.STATIC, "head", 0, 0, 0, 0.62, -0.42, 0.36, 0.3, 0.8, "gray_wool");
                m.c("nose", Role.STATIC, "head", 0, 0, 0, 0.18, -0.12, 0.12, 0.05, 1.1, "pink_concrete");
                m.c("jaw", Role.JAW, "head", 0, -0.42, 0.75, 0.56, -0.18, 0.18, 0.4, 0, "black_wool");
                m.c("tongue", Role.STATIC, "jaw", 0, 0, 0, 0.3, 0, 0.04, 0.32, 0.04, "red_concrete");
                for (int s = -1; s <= 1; s += 2) {
                    String side = s < 0 ? "r" : "l";
                    m.c("leg_" + side, s < 0 ? Role.LEG_R : Role.LEG_L, null, 0.46 * s, 1.25, 1.0, 0.44, -1.25, 1.25, 0.44, -0.22, "black_wool");
                    m.c("paw_" + side, Role.STATIC, "leg_" + side, 0, -1.25, 0, 0.54, 0, 0.2, 0.62, -0.24, "black_concrete");
                    m.c("claws_" + side, Role.STATIC, "leg_" + side, 0, -1.25, 0, 0.5, 0, 0.08, 0.08, 0.36, "quartz_block");
                    m.c("hind_" + side, s < 0 ? Role.LEG_BR : Role.LEG_BL, null, 0.46 * s, 1.3, -1.25, 0.52, -1.3, 1.3, 0.62, -0.31, "black_wool");
                    m.c("hpaw_" + side, Role.STATIC, "hind_" + side, 0, -1.3, 0, 0.54, 0, 0.2, 0.62, -0.22, "black_concrete");
                    m.c("ear_" + side, Role.STATIC, "head", 0.38 * s, 0.55, 0.25, 0.36, 0, 0.46, 0.2, -0.1, "black_concrete").rot(0, 0, -0.18 * s);
                    m.c("inner_" + side, Role.STATIC, "ear_" + side, 0, 0.05, 0.1, 0.2, 0, 0.3, 0.02, 0.0, "pink_wool");
                    m.p("eye_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.45 : 0.15, 0.12, 0.84, 0.3, 0.22, 0.04, "yellow_concrete").glow(15);
                    m.p("pupil_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.325 : 0.275, 0.12, 0.875, 0.05, 0.22, 0.02, "black_concrete").glow(15);
                    m.p("whisker_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.95 : 0.25, -0.18, 1.0, 0.7, 0.03, 0.03, "white_concrete");
                    m.p("fang_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.2 : 0.1, -0.62, 0.98, 0.1, 0.22, 0.08, "quartz_block");
                }
                String prev = "torso";
                for (int i = 0; i < 4; i++) {
                    Spec s = m.c("tail" + i, Role.TAIL, prev, 0, i == 0 ? 0.3 : 0.6, i == 0 ? -1.55 : 0, 0.28 - i * 0.03, 0, 0.6, 0.28 - i * 0.03, -0.14 + i * 0.015, "black_wool");
                    s.rot(i == 0 ? -2.2 : 0.35, 0, 0);
                    prev = "tail" + i;
                }
            }
            case GRYLA -> {
                // a towering mossy troll hag: hunched, long grey hair, a hooked nose, tusks, hooves, a sack, a ladle
                m.c("torso", Role.TORSO, null, 0, 1.0, 0, 1.4, 0, 1.4, 1.0, -0.5, "green_terracotta").rot(0.45, 0, 0);
                m.c("head", Role.HEAD, "torso", 0, 1.32, 0.38, 0.92, -0.1, 0.82, 0.82, -0.36, "green_terracotta");
                m.c("jaw", Role.JAW, "head", 0, 0.06, 0.26, 0.72, -0.26, 0.26, 0.46, 0, "green_terracotta");
                for (int s = -1; s <= 1; s += 2) {
                    String side = s < 0 ? "r" : "l";
                    m.c("leg_" + side, s < 0 ? Role.LEG_R : Role.LEG_L, null, 0.36 * s, 1.0, 0, 0.52, -0.82, 0.82, 0.52, -0.26, "mossy_cobblestone");
                    m.c("hoof_" + side, Role.STATIC, "leg_" + side, 0, -0.82, 0, 0.5, -0.2, 0.2, 0.56, -0.24, "blackstone");
                    m.c("arm_" + side, s < 0 ? Role.ARM_R : Role.ARM_L, "torso", 0.86 * s, 1.25, 0.15, 0.44, -1.55, 1.55, 0.44, -0.22, "green_terracotta").rot(0, 0, 0.1 * s);
                    m.c("hand_" + side, Role.STATIC, "arm_" + side, 0, -1.55, 0, 0.58, -0.42, 0.42, 0.58, -0.29, "green_terracotta");
                    m.c("nails_" + side, Role.STATIC, "arm_" + side, 0, -1.55, 0, 0.5, -0.58, 0.18, 0.14, 0.15, "bone_block");
                    m.c("tusk_" + side, Role.STATIC, "jaw", 0.24 * s, 0, 0.36, 0.08, 0, 0.26, 0.08, -0.04, "quartz_block").rot(-0.2, 0, 0.1 * s);
                    m.p("eye_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.3 : 0.12, 0.38, 0.45, 0.18, 0.1, 0.03, "lime_concrete").glow(15);
                    m.c("hair_" + side, Role.STATIC, "head", 0.48 * s, 0.6, 0, 0.18, -1.2, 1.25, 0.6, -0.3, "light_gray_wool");
                }
                m.c("dress", Role.STATIC, "torso", 0, 0, 0, 1.5, -0.35, 0.95, 1.1, -0.55, "brown_wool");
                m.c("rope", Role.STATIC, "torso", 0, 0, 0, 1.54, 0.5, 0.12, 1.14, -0.57, "brown_terracotta");
                m.c("hump", Role.STATIC, "torso", 0, 0, 0, 1.0, 0.8, 0.72, 0.48, -0.66, "green_terracotta");
                m.c("rag", Role.STATIC, "torso", 0, 0, 0, 1.1, 0.9, 0.4, 0.12, 0.48, "brown_wool");
                m.c("hair", Role.STATIC, "head", 0, 0, 0, 1.02, -0.7, 1.4, 0.48, -0.5, "light_gray_wool");
                m.c("brow", Role.STATIC, "head", 0, 0, 0, 0.8, 0.48, 0.1, 0.1, 0.44, "moss_block");
                m.c("nose", Role.STATIC, "head", 0, 0.52, 0.46, 0.22, -0.58, 0.58, 0.22, -0.02, "green_concrete").rot(0.55, 0, 0);
                m.c("wart", Role.STATIC, "nose", 0, -0.35, 0.2, 0.09, 0, 0.09, 0.09, 0, "brown_terracotta");
                // fifteen tails, five of them drawn
                for (int i = 0; i < 5; i++)
                    m.c("tail" + i, Role.TAIL, "torso", -0.4 + i * 0.2, 0.05, -0.48, 0.12, -0.95, 0.95, 0.12, -0.06, "gray_wool").rot(0.4, 0, (i - 2) * 0.12);
                // the sack of naughty children
                m.c("sack", Role.SWAY, "torso", 0, 0.7, -0.6, 1.1, -0.2, 1.25, 0.8, -0.8, "brown_wool");
                m.c("sack_tie", Role.STATIC, "sack", 0, 1.05, -0.4, 0.36, 0, 0.24, 0.36, -0.18, "brown_terracotta");
                // the ladle in her right hand
                m.c("ladle", Role.STATIC, "arm_r", 0, -1.6, 0.05, 0.1, 0, 1.6, 0.1, -0.05, "stripped_oak_log").rot(Math.PI / 2, 0, 0);
                m.c("bowl", Role.STATIC, "ladle", 0, 1.6, 0, 0.5, 0, 0.3, 0.5, -0.25, "cauldron");
            }
            case ENDER_TYRANT -> {
                // an armoured end beast: obsidian hide, glowing violet veins, an end-stone crown, wings and a spiked tail
                m.c("torso", Role.TORSO, null, 0, 2.4, 0, 2.0, -0.8, 1.6, 4.0, -2.0, "obsidian");
                m.c("chest", Role.STATIC, "torso", 0, 0, 0, 1.7, -1.0, 1.1, 1.2, 1.1, "crying_obsidian").glow(9);
                m.c("vein_l", Role.STATIC, "torso", 0, 0, 0, 2.04, -0.1, 0.1, 3.6, -1.8, "purple_concrete").glow(15);
                m.c("belly", Role.STATIC, "torso", 0, 0, 0, 1.6, -0.95, 0.18, 3.4, -1.7, "blackstone");
                for (int i = 0; i < 5; i++)
                    m.c("spike" + i, Role.STATIC, "torso", 0, 0.8, -1.6 + i * 0.8, 0.3, 0, 0.7 - Math.abs(i - 2) * 0.12, 0.3, -0.15, "end_stone_bricks").rot(-0.35, Math.PI / 4, 0);
                m.c("head", Role.HEAD, "torso", 0, 0.45, 2.0, 1.25, -0.5, 1.0, 1.6, 0, "blackstone");
                m.c("snout", Role.STATIC, "head", 0, 0, 0, 0.95, -0.45, 0.6, 0.9, 1.5, "blackstone");
                m.c("jaw", Role.JAW, "head", 0, -0.45, 0.3, 0.92, -0.26, 0.26, 2.05, 0, "polished_blackstone");
                for (int s = -1; s <= 1; s += 2) {
                    String side = s < 0 ? "r" : "l";
                    m.p("eye_" + side, Role.STATIC, "head", 0, 0, 0, s < 0 ? -0.64 : 0.54, 0.1, 1.0, 0.1, 0.16, 0.34, "magenta_concrete").glow(15);
                    m.c("horn_" + side, Role.STATIC, "head", 0.45 * s, 0.45, 0.4, 0.22, 0, 1.0, 0.22, -0.11, "end_stone").rot(-0.9, 0, -0.35 * s);
                    m.c("hornb_" + side, Role.STATIC, "head", 0.22 * s, 0.48, 0.1, 0.16, 0, 0.7, 0.16, -0.08, "end_stone_bricks").rot(-1.2, 0, -0.15 * s);
                    m.c("teeth_" + side, Role.STATIC, "head", 0.36 * s, -0.5, 1.6, 0.08, -0.18, 0.18, 0.7, -0.35, "quartz_block");
                    m.c("leg_" + side, s < 0 ? Role.LEG_R : Role.LEG_L, null, 0.88 * s, 1.9, 1.35, 0.62, -1.9, 1.9, 0.62, -0.31, "obsidian");
                    m.c("claw_" + side, Role.STATIC, "leg_" + side, 0, -1.9, 0, 0.72, 0, 0.24, 0.9, -0.3, "end_stone");
                    m.c("hind_" + side, s < 0 ? Role.LEG_BR : Role.LEG_BL, null, 0.88 * s, 1.95, -1.35, 0.7, -1.95, 1.95, 0.8, -0.4, "obsidian");
                    m.c("hclaw_" + side, Role.STATIC, "hind_" + side, 0, -1.95, 0, 0.74, 0, 0.24, 0.9, -0.3, "end_stone");
                    String wing = "wing_" + side;
                    m.p(wing, s < 0 ? Role.WING_R : Role.WING_L, "torso", 0.9 * s, 0.65, 0.7, s < 0 ? -2.8 : 0, -0.09, -0.09, 2.8, 0.18, 0.18, "blackstone");
                    m.p("membrane_" + side, Role.STATIC, wing, 0, 0, 0, s < 0 ? -2.7 : 0.05, -0.03, -2.1, 2.65, 0.06, 2.05, "purple_stained_glass").glow(11);
                    m.p("finger_" + side, Role.STATIC, wing, 0, 0, 0, s < 0 ? -2.8 : 2.62, -0.07, -2.0, 0.16, 0.14, 2.0, "blackstone");
                }
                String prev = "torso";
                for (int i = 0; i < 5; i++) {
                    double w = 0.9 - i * 0.14;
                    Spec s = m.c("tail" + i, Role.TAIL, prev, 0, i == 0 ? 0.1 : 0, i == 0 ? -2.0 : -1.05, w, -w / 2, w, 1.05, -1.05, i == 4 ? "end_stone_bricks" : "obsidian");
                    s.rot(i == 0 ? 0.2 : 0.06, 0, 0);
                    prev = "tail" + i;
                }
                m.c("tail_spike", Role.STATIC, prev, 0, 0, -1.05, 0.2, 0, 0.9, 0.2, -0.1, "end_stone").rot(-2.2, 0, 0);
            }
        }
        return m;
    }

    // ---------------------------------------------------------------- summoning

    Boss summon(Kind kind, Location near, boolean natural, String forName) {
        if (live.containsKey(kind)) return null;
        Location at = spot(near);
        if (at == null) return null;
        Boss b = new Boss(kind);
        b.natural = natural;
        World w = at.getWorld();
        boolean quad = kind == Kind.YULE_CAT || kind == Kind.ENDER_TYRANT;
        Mob body = (Mob) w.spawnEntity(at, quad ? EntityType.RAVAGER : EntityType.ZOMBIE, false);
        body.addScoreboardTag(TAG);
        body.addScoreboardTag(kind.tag);
        body.setPersistent(false);
        body.setRemoveWhenFarAway(false);
        body.setSilent(true);
        body.customName(Component.text(kind.title, kind.color));
        body.setCustomNameVisible(false);
        if (body instanceof Zombie z) try { z.setAdult(); z.setShouldBurnInDay(false); z.setCanPickupItems(false); } catch (RuntimeException ignored) { }
        body.getEquipment().clear();
        for (EquipmentSlot s : EquipmentSlot.values()) try { body.getEquipment().setDropChance(s, 0); } catch (RuntimeException ignored) { }
        body.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false));
        body.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, PotionEffect.INFINITE_DURATION, 0, false, false));
        int n = Math.max(1, fightersNear(at, 48).size());
        double base = switch (kind) { case KRAMPUS -> 1400; case SANTA -> 1600; case YULE_CAT -> 1500; case GRYLA -> 1700; case ENDER_TYRANT -> 2600; };
        double hp = kcfg(kind, "health", base) * (1 + kcfg(kind, "per-fighter", kind == Kind.ENDER_TYRANT ? 0.35 : 0.3) * (n - 1));
        BigHealth.set(body, hp);
        double scale = switch (kind) { case KRAMPUS -> 1.7; case SANTA -> 1.6; case YULE_CAT -> 1.1; case GRYLA -> 1.85; case ENDER_TYRANT -> 1.6; };
        MimicPlayer.attr(body, Attribute.SCALE, scale);
        MimicPlayer.attr(body, Attribute.MOVEMENT_SPEED, switch (kind) { case YULE_CAT -> 0.36; case KRAMPUS -> 0.3; case SANTA -> 0.28; case GRYLA -> 0.25; case ENDER_TYRANT -> 0.3; });
        MimicPlayer.attr(body, Attribute.ATTACK_DAMAGE, kcfg(kind, "melee", switch (kind) { case KRAMPUS -> 13; case SANTA -> 12; case YULE_CAT -> 14; case GRYLA -> 15; case ENDER_TYRANT -> 16; }));
        MimicPlayer.attr(body, Attribute.ARMOR, kind == Kind.ENDER_TYRANT ? 14 : 10);
        MimicPlayer.attr(body, Attribute.ARMOR_TOUGHNESS, 6);
        MimicPlayer.attr(body, Attribute.KNOCKBACK_RESISTANCE, 0.85);
        MimicPlayer.attr(body, Attribute.FOLLOW_RANGE, 48);
        try { MimicPlayer.attr(body, Attribute.STEP_HEIGHT, 1.2); } catch (Throwable ignored) { }
        b.body = body;
        b.k = 1;
        b.yaw = at.getYaw();
        b.lastX = at.getX(); b.lastZ = at.getZ();
        Model m = models.get(kind);
        Map<String, Integer> idx = new HashMap<>();
        Location dl = at.clone(); dl.setYaw(0); dl.setPitch(0);
        for (Spec s : m.parts) {
            BlockData data;
            try { data = Bukkit.createBlockData(s.block.contains(":") ? s.block : "minecraft:" + s.block); }
            catch (RuntimeException ex) {
                String plain = s.block.replaceAll("\\[.*", "");
                try { data = Bukkit.createBlockData(plain.contains(":") ? plain : "minecraft:" + plain); } catch (RuntimeException ex2) { data = Material.STONE.createBlockData(); }
            }
            BlockData bd = data;
            BlockDisplay d = w.spawn(dl, BlockDisplay.class, x -> {
                x.setBlock(bd);
                x.setPersistent(false);
                x.addScoreboardTag(PART_TAG);
                x.setTeleportDuration(2);
                x.setInterpolationDuration(2);
                x.setViewRange(1.6f);
                if (s.light >= 0) x.setBrightness(new Display.Brightness(s.light, 15));
            });
            Part p = new Part(s, d);
            if (s.parent != null && idx.containsKey(s.parent)) p.parent = idx.get(s.parent);
            idx.put(s.name, b.parts.size());
            b.parts.add(p);
        }
        b.bar = Bukkit.createBossBar(ChatColor.BOLD + kind.title, kind.bar, BarStyle.SEGMENTED_12);
        live.put(kind, b);
        pose(b, true);
        arrive(b, forName);
        return b;
    }

    private Location spot(Location near) {
        World w = near.getWorld();
        Vector look = near.getDirection().setY(0);
        if (look.lengthSquared() < 1e-4) look = new Vector(1, 0, 0);
        look.normalize();
        for (int d = 9; d >= 3; d--) {
            for (int turn = 0; turn < 4; turn++) {
                Vector dir = look.clone().rotateAroundY(turn * Math.PI / 2);
                Location c = near.clone().add(dir.multiply(d));
                for (int dy = 4; dy >= -5; dy--) {
                    Location l = c.clone().add(0, dy, 0);
                    if (l.getY() < w.getMinHeight() + 1 || l.getY() > w.getMaxHeight() - 6) continue;
                    if (!l.clone().add(0, -1, 0).getBlock().getType().isSolid()) continue;
                    boolean room = true;
                    for (int y = 0; y < 4 && room; y++) room = Emotes.open(l.clone().add(0, y, 0).getBlock());
                    if (room) {
                        Location at = l.getBlock().getLocation().add(0.5, 0, 0.5);
                        at.setYaw((float) Math.toDegrees(Math.atan2(near.getX() - at.getX(), at.getZ() - near.getZ())) );
                        return at;
                    }
                }
            }
        }
        return null;
    }

    private void arrive(Boss b, String forName) {
        Location at = b.body.getLocation();
        World w = at.getWorld();
        w.spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 2, 0), 160, 2, 2.5, 2, 0.06);
        w.spawnParticle(Particle.CLOUD, at.clone().add(0, 0.5, 0), 60, 2, 0.3, 2, 0.04);
        String line = switch (b.kind) {
            case KRAMPUS -> "Krampus has come for the naughty";
            case SANTA -> "Santa Claus has checked his list twice";
            case YULE_CAT -> "The Yule Cat is hunting those without new clothes";
            case GRYLA -> "Gryla has come down from the mountains, hungry";
            case ENDER_TYRANT -> "The Ender Tyrant has torn its way out of the snow";
        };
        switch (b.kind) {
            case SANTA -> { w.playSound(at, Sound.BLOCK_BELL_USE, 3, 1.4f); w.playSound(at, Sound.ENTITY_VILLAGER_CELEBRATE, 3, 0.5f); }
            case KRAMPUS -> { w.playSound(at, Sound.BLOCK_BELL_RESONATE, 3, 0.5f); w.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 3, 0.6f); }
            case YULE_CAT -> { w.playSound(at, Sound.ENTITY_CAT_HISS, 4, 0.4f); w.playSound(at, Sound.ENTITY_CAT_PURREOW, 3, 0.4f); }
            case GRYLA -> { w.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 3, 0.45f); w.playSound(at, Sound.ENTITY_WITCH_CELEBRATE, 3, 0.4f); }
            case ENDER_TYRANT -> { w.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 4, 0.6f); w.playSound(at, Sound.ENTITY_WARDEN_EMERGE, 3, 0.8f); }
        }
        if (b.kind != Kind.ENDER_TYRANT) Emotes.q(() -> w.strikeLightningEffect(at));
        Bukkit.broadcast(Component.text("❄ ", NamedTextColor.AQUA).append(Component.text(line + (forName == null ? "" : " near " + forName) + "!", b.kind.color)));
    }

    // ---------------------------------------------------------------- the tick

    private void tick() {
        for (Boss b : new ArrayList<>(live.values())) {
            try { tickBoss(b); errors = 0; }
            catch (RuntimeException ex) {
                b.move = -1;
                b.nextMove = b.tick + 40;
                if (++errors <= 5) {
                    StackTraceElement at = Arrays.stream(ex.getStackTrace()).filter(st -> st.getClassName().startsWith("net.faultlinesmp")).findFirst().orElse(null);
                    plugin.getLogger().warning("[WinterBosses] " + b.kind.id + ": " + ex + (at == null ? "" : " at " + at.getMethodName() + ":" + at.getLineNumber()));
                }
                if (errors > 100) leave(b, false);
            }
        }
        long now = System.currentTimeMillis();
        if (now >= nextNatural) { nextNatural = now + 60_000; try { natural(); } catch (RuntimeException ex) { plugin.getLogger().warning("[WinterBosses] natural: " + ex); } }
    }

    private void tickBoss(Boss b) {
        Mob body = b.body;
        if (body == null || !body.isValid()) { if (body == null || !body.isDead()) leave(b, false); return; }
        b.tick++;
        // run what's due
        if (!b.later.isEmpty()) {
            List<Object[]> due = new ArrayList<>();
            for (Iterator<Object[]> it = b.later.iterator(); it.hasNext(); ) { Object[] o = it.next(); if ((int) o[0] <= b.tick) { due.add(o); it.remove(); } }
            for (Object[] o : due) ((Runnable) o[1]).run();
        }
        double max = body.getAttribute(Attribute.MAX_HEALTH).getValue();
        double frac = body.getHealth() / Math.max(1, max);
        b.bar.setProgress(Math.max(0, Math.min(1, frac)));
        if (b.phase == 1 && frac < 0.5) phaseTwo(b);
        if (b.tick % 10 == 0) {
            Set<Player> near = new HashSet<>(fightersNear(body.getLocation(), 48));
            for (Player p : near) b.fighters.add(p.getUniqueId());
            for (Player p : new ArrayList<>(b.bar.getPlayers())) if (!p.isOnline() || p.getWorld() != body.getWorld() || p.getLocation().distanceSquared(body.getLocation()) > 80 * 80) b.bar.removePlayer(p);
            for (Player p : body.getWorld().getPlayers()) if (p.getLocation().distanceSquared(body.getLocation()) < 64 * 64) b.bar.addPlayer(p);
            if (near.isEmpty()) { if (b.idleSince == 0) b.idleSince = b.tick; else if (b.tick - b.idleSince > 20 * 90) { leave(b, false); return; } }
            else b.idleSince = 0;
            if (b.target == null || !b.target.isOnline() || !near.contains(b.target) || b.tick % 60 == 0)
                b.target = near.stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(body.getLocation()))).orElse(null);
            if (b.target != null && (b.move < 0 || b.tick % 40 == 0) && !b.hidden) body.setTarget(b.target);
            b.minions.removeIf(id -> { Entity e = Bukkit.getEntity(id); return e == null || !e.isValid(); });
        }
        // the grab
        if (b.held != null) holdTick(b);
        // gestures default to rest; the move sets them
        Arrays.fill(b.want, 0);
        if (b.move < 0) {
            idleGesture(b);
            if (b.tick >= b.nextMove && b.target != null) startMove(b);
        } else {
            b.mt++;
            if (runMove(b)) {
                b.move = -1;
                int gap = (int) (kcfg(b.kind, "move-gap-ticks", 52) * (b.phase == 2 ? 0.65 : 1));
                b.nextMove = b.tick + gap + random.nextInt(20);
                body.setAI(true);
            }
        }
        pose(b, b.tick % 2 == 0);
    }

    private void phaseTwo(Boss b) {
        b.phase = 2;
        Location at = b.body.getLocation();
        World w = at.getWorld();
        b.body.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, PotionEffect.INFINITE_DURATION, 0, false, false));
        w.playSound(at, b.kind == Kind.ENDER_TYRANT ? Sound.ENTITY_ENDER_DRAGON_GROWL : Sound.ENTITY_RAVAGER_ROAR, 4, 0.5f);
        w.spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 2, 0), 200, 3, 2, 3, 0.15);
        String line = switch (b.kind) {
            case KRAMPUS -> "Krampus' chains rattle. He's angry now.";
            case SANTA -> "Santa stops laughing.";
            case YULE_CAT -> "The Yule Cat's eyes burn brighter.";
            case GRYLA -> "Gryla is STARVING.";
            case ENDER_TYRANT -> "The Ender Tyrant's hide cracks open with violet light.";
        };
        for (Player p : b.bar.getPlayers()) p.showTitle(net.kyori.adventure.title.Title.title(Component.text(b.kind.title, b.kind.color), Component.text(line, NamedTextColor.GRAY)));
    }

    // ---------------------------------------------------------------- animation

    private void idleGesture(Boss b) {
        double t = b.tick * 0.05;
        b.want[HP] = (float) (Math.sin(t * 0.7) * 0.08);
        b.want[TL] = (float) (Math.sin(t * 1.3) * 0.3);
        if (b.kind == Kind.ENDER_TYRANT) b.want[WG] = (float) (0.12 + Math.sin(t) * 0.06);
        if (b.kind == Kind.SANTA) b.want[TP] = (float) (Math.sin(t * 2.2) * 0.04); // a chuckle
    }

    private void pose(Boss b, boolean send) {
        Location loc = b.body.getLocation();
        // ease the facing toward where the body looks (or, without a target, where it walks)
        double want = loc.getYaw();
        double dy = ((want - b.yaw) % 360 + 540) % 360 - 180;
        b.yaw += dy * 0.35;
        double mx = loc.getX() - b.lastX, mz = loc.getZ() - b.lastZ;
        double dist = Math.sqrt(mx * mx + mz * mz);
        b.lastX = loc.getX(); b.lastZ = loc.getZ();
        b.walk += Math.min(dist, 0.6) * (b.kind == Kind.YULE_CAT ? 2.6 : 2.1);
        b.walkAmp += (Math.min(1, dist * 7) - b.walkAmp) * 0.25;
        for (int i = 0; i < G; i++) b.cur[i] += (b.want[i] - b.cur[i]) * (i == SP ? 0.4f : 0.28f);
        Location dl = loc.clone(); dl.setYaw(0); dl.setPitch(0);
        for (Part p : b.parts) p.d.teleport(dl);
        if (!send) return;
        if (b.hidden) { // the Yule Cat's prowl: the model shrinks out of sight
            for (Part p : b.parts) { p.d.setInterpolationDelay(0); p.d.setTransformationMatrix(new Matrix4f().scale(0.001f)); }
            return;
        }
        float k = b.k;
        float[] g = b.cur;
        double sw = Math.sin(b.walk) * b.walkAmp;
        double breathe = Math.sin(b.tick * 0.08) * 0.025;
        Matrix4f root = new Matrix4f().translate(0, (float) (-g[CR] * 0.35 + g[LEAP] + Math.abs(Math.cos(b.walk)) * 0.05 * b.walkAmp), 0)
                .rotateY((float) Math.toRadians(-b.yaw) + g[SP]);
        Matrix4f[] world = new Matrix4f[b.parts.size()];
        for (int i = 0; i < b.parts.size(); i++) {
            Part p = b.parts.get(i);
            Spec s = p.s;
            Matrix4f m = new Matrix4f(p.parent >= 0 ? world[p.parent] : root);
            m.translate(s.jx * k, s.jy * k, s.jz * k);
            float rx = s.rx, ry = s.ry, rz = s.rz;
            switch (s.role) {
                case TORSO -> rx += (float) (g[TP] + breathe);
                case HEAD -> { rx += g[HP] - g[TP] * 0.4f; ry += (float) (Math.sin(b.tick * 0.03) * 0.1); }
                case JAW -> rx += g[JW];
                case ARM_L -> { rx += (float) (-sw * 0.6) + g[AL]; rz += g[SPREAD]; }
                case ARM_R -> { rx += (float) (sw * 0.6) + g[AR]; rz -= g[SPREAD]; }
                case LEG_L -> rx += (float) (sw * 0.65) + (isQuad(b) ? g[AL] * 0.5f : 0);
                case LEG_R -> rx += (float) (-sw * 0.65) + (isQuad(b) ? g[AR] * 0.5f : 0);
                case LEG_BL -> rx += (float) (-sw * 0.6);
                case LEG_BR -> rx += (float) (sw * 0.6);
                case TAIL -> { rx += g[TL] * 0.4f; ry += (float) (Math.sin(b.tick * 0.12 + i) * 0.25) ; }
                case WING_L -> rz += (float) (-1.05 + g[WG] * 1.35 + Math.sin(b.tick * 0.35) * 0.12 * g[WG]);
                case WING_R -> rz -= (float) (-1.05 + g[WG] * 1.35 + Math.sin(b.tick * 0.35) * 0.12 * g[WG]);
                case SWAY -> rx += (float) (Math.sin(b.walk * 0.5) * 0.12 * b.walkAmp + Math.sin(b.tick * 0.1) * 0.04);
                default -> { }
            }
            m.rotateY(ry).rotateX(rx).rotateZ(rz);
            world[i] = m;
            Matrix4f box = new Matrix4f(m).translate(s.mx * k, s.my * k, s.mz * k).scale(s.sx * k, s.sy * k, s.sz * k);
            if (!isFinite(box)) continue;
            p.d.setInterpolationDelay(0);
            p.d.setTransformationMatrix(box);
        }
    }

    private static boolean isFinite(Matrix4f m) {
        return Float.isFinite(m.m00()) && Float.isFinite(m.m11()) && Float.isFinite(m.m22()) && Float.isFinite(m.m30()) && Float.isFinite(m.m31()) && Float.isFinite(m.m32());
    }

    private static boolean isQuad(Boss b) { return b.kind == Kind.YULE_CAT || b.kind == Kind.ENDER_TYRANT; }

    // ---------------------------------------------------------------- moves

    private void startMove(Boss b) {
        int pick;
        int tries = 0;
        do {
            pick = random.nextInt(6);
            // the sixth move is the big one: rare in phase 1, common in phase 2
            if (pick == 5 && b.phase == 1 && random.nextDouble() < 0.6) pick = random.nextInt(5);
            if (b.phase == 2 && random.nextDouble() < 0.18) pick = 5;
        } while (pick == b.last && ++tries < 8);
        b.move = pick; b.last = pick; b.mt = 0;
        b.marks.clear();
        b.hitOnce.clear();
        b.mark = null;
    }

    private boolean runMove(Boss b) {
        return switch (b.kind) {
            case SANTA -> santa(b);
            case KRAMPUS -> krampus(b);
            case YULE_CAT -> yuleCat(b);
            case GRYLA -> gryla(b);
            case ENDER_TYRANT -> tyrant(b);
        };
    }

    private double mult(Boss b) { return cfg("damage-multiplier", 1.0) * (b.phase == 2 ? 1.15 : 1); }

    /** Every move's damage: through armour, credited to the boss. The Yule Cat eats those without new clothes. */
    private void hit(Boss b, Player p, double amount) {
        if (p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR || p.isDead()) return;
        double d = amount * mult(b);
        if (b.kind == Kind.YULE_CAT && armourPieces(p) < 2) d *= kcfg(Kind.YULE_CAT, "no-clothes-multiplier", 1.5);
        p.damage(d, b.body);
    }

    static int armourPieces(Player p) {
        int n = 0;
        for (ItemStack it : p.getInventory().getArmorContents()) if (it != null && !it.getType().isAir()) n++;
        return n;
    }

    private List<Player> fightersNear(Location at, double r) {
        List<Player> out = new ArrayList<>();
        for (Player p : at.getWorld().getPlayers()) {
            if (p.getGameMode() != GameMode.SURVIVAL && p.getGameMode() != GameMode.ADVENTURE) continue;
            if (p.isDead() || p.getLocation().distanceSquared(at) > r * r) continue;
            out.add(p);
        }
        return out;
    }

    private List<Player> area(Boss b, Location c, double r) { return fightersNear(c, r); }

    private List<Player> cone(Boss b, double r, double degrees) {
        Location at = b.body.getLocation();
        Vector f = facing(b);
        double cos = Math.cos(Math.toRadians(degrees / 2));
        List<Player> out = new ArrayList<>();
        for (Player p : fightersNear(at, r)) {
            Vector to = p.getLocation().toVector().subtract(at.toVector()).setY(0);
            if (to.lengthSquared() < 1.5 || to.normalize().dot(f) >= cos) out.add(p);
        }
        return out;
    }

    private Vector facing(Boss b) {
        double r = Math.toRadians(b.yaw);
        return new Vector(-Math.sin(r), 0, Math.cos(r));
    }

    private void push(Entity e, Location from, double h, double up) {
        Vector v = e.getLocation().toVector().subtract(from.toVector()).setY(0);
        if (v.lengthSquared() < 1e-4) v = new Vector(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5);
        v.normalize().multiply(h).setY(up);
        Safe.vel(e, v);
    }

    private void ring(Location c, double r, Color color) {
        World w = c.getWorld();
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.6f);
        int n = (int) Math.max(12, r * 9);
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            w.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * r, c.getY() + 0.15, c.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0, dust);
        }
    }

    private void disc(Location c, double r, Color color) {
        for (double rr = 0.6; rr <= r; rr += 0.9) ring(c, rr, color);
    }

    private Location ground(Location l) {
        Location g = l.clone();
        for (int i = 0; i < 6 && !g.clone().add(0, -1, 0).getBlock().getType().isSolid() && g.getY() > g.getWorld().getMinHeight() + 1; i++) g.add(0, -1, 0);
        return g;
    }

    private void face(Boss b, Location at) {
        Location l = b.body.getLocation();
        float yaw = (float) Math.toDegrees(Math.atan2(l.getX() - at.getX(), at.getZ() - l.getZ()));
        l.setYaw(yaw);
        b.body.setRotation(yaw, 0);
    }

    private void leapTo(Boss b, Location to, double height) {
        Location at = b.body.getLocation();
        Vector d = to.toVector().subtract(at.toVector());
        double flat = Math.sqrt(d.getX() * d.getX() + d.getZ() * d.getZ());
        double vy = Math.min(1.6, height);
        double t = Math.max(8, flat / 0.9);
        Vector v = new Vector(d.getX() / t * 1.25, vy, d.getZ() / t * 1.25);
        if (v.length() > 3) v.normalize().multiply(3);
        Safe.vel(b.body, v);
    }

    private Snowball lob(Boss b, Location from, Location to, Material look, double dmg, String effect, double speed, double arc) {
        Vector d = to.toVector().subtract(from.toVector());
        double dist = d.length();
        Vector v = d.normalize().multiply(speed).add(new Vector(0, arc * dist / 20, 0));
        Snowball s = from.getWorld().spawn(from, Snowball.class, x -> {
            x.setShooter(b.body);
            x.setItem(new ItemStack(look));
            x.addScoreboardTag(SHOT_TAG);
            x.getPersistentDataContainer().set(shotKey, PersistentDataType.STRING, b.kind.id + ";" + dmg + ";" + effect);
        });
        Safe.vel(s, v);
        return s;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onShotHit(ProjectileHitEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(SHOT_TAG)) return;
        String data = e.getEntity().getPersistentDataContainer().get(shotKey, PersistentDataType.STRING);
        e.getEntity().remove();
        if (data == null) return;
        String[] p = data.split(";");
        Kind k = Kind.of(p[0]);
        Boss b = k == null ? null : live.get(k);
        if (b == null) return;
        double dmg = Double.parseDouble(p[1]);
        String effect = p.length > 2 ? p[2] : "";
        Location at = e.getEntity().getLocation();
        if (effect.startsWith("boom")) {
            double r = effect.equals("boom_big") ? 3.2 : 2.4;
            at.getWorld().spawnParticle(Particle.EXPLOSION, at, 2, 0.3, 0.3, 0.3, 0);
            at.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 40, 1, 0.6, 1, 0.1);
            at.getWorld().playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, 1.4f);
            for (Player pl : fightersNear(at, r)) { hit(b, pl, dmg); push(pl, at, 0.8, 0.45); }
            return;
        }
        if (!(e.getHitEntity() instanceof Player pl)) {
            at.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 12, 0.3, 0.3, 0.3, 0.05);
            return;
        }
        hit(b, pl, dmg);
        switch (effect) {
            case "slow" -> pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, 1));
            case "blind" -> pl.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 50, 0));
            case "freeze" -> { pl.setFreezeTicks(Math.min(130, pl.getFreezeTicks() + 60)); pl.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1)); }
            default -> { }
        }
    }

    private Mob minion(Boss b, Location at, EntityType type, String name, double hp, double dmg, Material head, Color leather) {
        if (b.minions.size() >= (int) cfg("max-minions", 6)) return null;
        Location spot = at.clone();
        Entity e = at.getWorld().spawnEntity(spot, type, false);
        if (!(e instanceof Mob m)) { e.remove(); return null; }
        m.addScoreboardTag(MINION_TAG);
        m.setPersistent(false);
        m.customName(Component.text(name, NamedTextColor.GRAY));
        m.setCustomNameVisible(false);
        MimicPlayer.attr(m, Attribute.MAX_HEALTH, hp);
        m.setHealth(Math.min(hp, m.getAttribute(Attribute.MAX_HEALTH).getValue()));
        MimicPlayer.attr(m, Attribute.ATTACK_DAMAGE, dmg);
        if (m instanceof Zombie z) try { z.setShouldBurnInDay(false); z.setCanPickupItems(false); } catch (RuntimeException ignored) { }
        var eq = m.getEquipment();
        if (eq != null) {
            if (head != null) eq.setHelmet(new ItemStack(head));
            if (leather != null) {
                ItemStack c = new ItemStack(Material.LEATHER_CHESTPLATE);
                if (c.getItemMeta() instanceof org.bukkit.inventory.meta.LeatherArmorMeta lm) { lm.setColor(leather); c.setItemMeta(lm); }
                eq.setChestplate(c);
            }
            for (EquipmentSlot s : EquipmentSlot.values()) try { eq.setDropChance(s, 0); } catch (RuntimeException ignored) { }
        }
        if (b.target != null) m.setTarget(b.target);
        b.minions.add(m.getUniqueId());
        at.getWorld().spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 1, 0), 20, 0.4, 0.6, 0.4, 0.05);
        return m;
    }

    @EventHandler public void onMinionDeath(EntityDeathEvent e) {
        if (!e.getEntity().getScoreboardTags().contains(MINION_TAG)) return;
        e.getDrops().clear();
        e.setDroppedExp(3);
    }

    /** Krampus' basket / Gryla's sack: held on its back, hurt every second; hits on the boss free them. */
    private void grab(Boss b, Player p, int ticks) {
        if (b.held != null) return;
        b.held = p;
        b.heldT = ticks;
        b.heldHits = 0;
        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, ticks + 10, 0, false, false));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_SWEET_BERRY_BUSH, 1.5f, 0.6f);
        p.sendActionBar(Component.text("You're in the sack! Your friends can hit it to free you.", NamedTextColor.RED));
    }

    private void holdTick(Boss b) {
        Player p = b.held;
        if (!p.isOnline() || p.isDead() || p.getWorld() != b.body.getWorld()) { b.held = null; return; }
        Location back = b.body.getLocation().clone().add(facing(b).multiply(-0.9 * (b.kind == Kind.GRYLA ? 1.5 : 1.3))).add(0, b.kind == Kind.GRYLA ? 2.6 : 2.3, 0);
        back.setYaw(p.getLocation().getYaw()); back.setPitch(p.getLocation().getPitch());
        p.teleport(back);
        p.setFallDistance(0);
        if (b.tick % 20 == 0) hit(b, p, b.kind == Kind.GRYLA ? 4 : 3);
        double need = b.body.getAttribute(Attribute.MAX_HEALTH).getValue() * cfg("grab-break-share", 0.05);
        if (--b.heldT <= 0 || b.heldHits >= need) {
            boolean freed = b.heldHits >= need;
            b.held = null;
            p.removePotionEffect(PotionEffectType.BLINDNESS);
            push(p, b.body.getLocation(), freed ? 0.8 : 1.8, freed ? 0.5 : 0.9);
            p.sendActionBar(Component.text(freed ? "Your friends tore you free!" : "Thrown out!", freed ? NamedTextColor.GREEN : NamedTextColor.RED));
            if (!freed) hit(b, p, 6);
        }
    }

    // ---- SANTA: Candy Cane Slam, Present Barrage, Sleigh Charge, Reindeer Stampede, Naughty List, Blizzard Sack

    private boolean santa(Boss b) {
        Mob body = b.body;
        Location at = body.getLocation();
        World w = at.getWorld();
        Player t = b.target;
        switch (b.move) {
            case 0 -> { // CANDY CANE SLAM: cane overhead, then down on a ring in front
                if (b.mt == 1) { body.setAI(false); if (t != null) face(b, t.getLocation()); b.mark = ground(at.clone().add(facing(b).multiply(2.8))); w.playSound(at, Sound.ENTITY_VILLAGER_CELEBRATE, 2, 0.5f); }
                if (b.mt < 18) { b.want[AR] = -2.9f; b.want[TP] = -0.2f; b.want[HP] = -0.3f; if (b.mt % 3 == 0) ring(b.mark, 3.6, Color.RED); }
                else { b.want[AR] = -0.5f; b.want[TP] = 0.5f; b.want[CR] = 0.5f; }
                if (b.mt == 18) {
                    w.playSound(b.mark, Sound.ENTITY_GENERIC_EXPLODE, 1.5f, 0.8f);
                    w.spawnParticle(Particle.BLOCK, b.mark, 80, 1.6, 0.2, 1.6, 0, Material.SNOW_BLOCK.createBlockData());
                    for (Player p : area(b, b.mark, 3.6)) { hit(b, p, 14); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1)); push(p, b.mark, 0.6, 0.55); }
                }
                return b.mt >= 30;
            }
            case 1 -> { // PRESENT BARRAGE: presents lobbed over everyone; they burst where they land
                b.want[AL] = -2.4f; b.want[SPREAD] = 0.4f;
                if (b.mt % 6 == 0 && b.mt <= 36) {
                    for (Player p : fightersNear(at, 28)) {
                        Location aim = p.getLocation().add(random.nextGaussian() * 1.2, 0, random.nextGaussian() * 1.2);
                        Material look = random.nextInt(4) == 0 ? Material.COAL_BLOCK : List.of(Material.RED_SHULKER_BOX, Material.GREEN_SHULKER_BOX, Material.LIME_SHULKER_BOX, Material.YELLOW_SHULKER_BOX).get(random.nextInt(4));
                        lob(b, at.clone().add(0, 3.2, 0), aim, look, 9, look == Material.COAL_BLOCK ? "boom_big" : "boom", 1.1, 4.5);
                    }
                    w.playSound(at, Sound.ENTITY_SNOWBALL_THROW, 2, 0.6f);
                }
                return b.mt >= 44;
            }
            case 2 -> { // SLEIGH CHARGE: three charges, bells ringing, a trail of snow
                if (t == null) return true;
                int c = b.mt % 26;
                if (c == 1) { body.setAI(false); b.hitOnce.clear(); face(b, t.getLocation()); b.mark = t.getLocation(); w.playSound(at, Sound.BLOCK_BELL_USE, 2, 1.8f); }
                if (c < 10) { b.want[TP] = 0.55f; b.want[CR] = 0.35f; b.want[AR] = 0.6f; b.want[AL] = 0.6f; }
                if (c == 10) {
                    body.setAI(true);
                    Vector v = b.mark.toVector().subtract(at.toVector()).setY(0);
                    if (v.lengthSquared() > 1e-4) Safe.vel(body, v.normalize().multiply(1.7).setY(0.25));
                }
                if (c >= 10 && c < 20) {
                    b.want[TP] = 0.7f;
                    w.spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 0.5, 0), 14, 0.6, 0.3, 0.6, 0.02);
                    if (c % 3 == 0) w.playSound(at, Sound.BLOCK_BELL_USE, 1.2f, 2f);
                    for (Player p : fightersNear(at, 2.6)) if (b.hitOnce.add(p.getUniqueId())) {
                        hit(b, p, 12); push(p, at, 1.6, 0.6);
                    }
                }
                return b.mt >= 26 * 3;
            }
            case 3 -> { // REINDEER STAMPEDE: goats thunder through, ramming everyone
                b.want[AL] = -2.6f; b.want[AR] = -2.6f; b.want[HP] = -0.4f;
                if (b.mt == 1) {
                    w.playSound(at, Sound.ENTITY_GOAT_SCREAMING_RAM_IMPACT, 3, 0.8f);
                    for (int i = 0; i < 4 + (b.phase == 2 ? 2 : 0); i++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        Location s = ground(at.clone().add(Math.cos(a) * 6, 1, Math.sin(a) * 6));
                        Mob g = minion(b, s, EntityType.GOAT, i == 0 ? "Rudolph" : "Reindeer", 30, 6, null, null);
                        if (g != null) {
                            g.addScoreboardTag("faultline_reindeer");
                            MimicPlayer.attr(g, Attribute.SCALE, 1.5);
                            MimicPlayer.attr(g, Attribute.MOVEMENT_SPEED, 0.38);
                            if (i == 0) g.setGlowing(true);
                            Mob gg = g;
                            for (int d = 20; d <= 200; d += 10) b.at(d, () -> rudolph(b, gg));
                            b.at(220, gg::remove);
                        }
                    }
                }
                return b.mt >= 30;
            }
            case 4 -> { // THE NAUGHTY LIST: the two who hurt him most get coal from the sky
                if (b.mt == 1) {
                    List<Player> naughty = topDamagers(b, 2);
                    for (Player p : naughty) {
                        p.showTitle(net.kyori.adventure.title.Title.title(Component.text("NAUGHTY", NamedTextColor.DARK_RED), Component.text("Santa checked his list.", NamedTextColor.GRAY)));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 160, 0));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 160, 0));
                        for (int i = 0; i < 3; i++) {
                            int delay = 10 + i * 16;
                            b.at(delay, () -> { if (p.isOnline()) coal(b, p.getLocation().clone()); });
                        }
                    }
                }
                b.want[AR] = -1.4f; b.want[HP] = 0.3f;
                return b.mt >= 40;
            }
            default -> { // BLIZZARD SACK: the sack opens, the storm pulls you in and freezes, the elves pour out
                body.setAI(false);
                b.want[AL] = -2.8f; b.want[AR] = -2.8f; b.want[SPREAD] = 0.6f; b.want[HP] = -0.5f;
                if (b.mt % 2 == 0) for (int i = 0; i < 3; i++) {
                    double a = b.mt * 0.4 + i * 2.1;
                    double r = 2 + (b.mt % 30) * 0.3;
                    w.spawnParticle(Particle.SNOWFLAKE, at.getX() + Math.cos(a) * r, at.getY() + 1 + i, at.getZ() + Math.sin(a) * r, 6, 0.2, 0.2, 0.2, 0.02);
                }
                if (b.mt < 50) for (Player p : fightersNear(at, 12)) {
                    Vector in = at.toVector().subtract(p.getLocation().toVector()).setY(0);
                    if (in.lengthSquared() > 4) Safe.vel(p, p.getVelocity().add(in.normalize().multiply(0.09)));
                    p.setFreezeTicks(Math.min(130, p.getFreezeTicks() + 4));
                    if (b.mt % 20 == 0) hit(b, p, 3);
                }
                if (b.mt == 1) w.playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 3, 0.5f);
                if (b.mt == 50) {
                    w.playSound(at, Sound.ENTITY_VILLAGER_CELEBRATE, 3, 1.6f);
                    for (int i = 0; i < 4; i++) {
                        Mob e = minion(b, at.clone().add(random.nextGaussian(), 0.5, random.nextGaussian()), EntityType.ZOMBIE, "Santa's Elf", 24, 5, Material.GREEN_WOOL, Color.RED);
                        if (e != null) e.addScoreboardTag("faultline_santa_elf");
                        if (e instanceof Zombie z) { z.setBaby(); MimicPlayer.attr(z, Attribute.MOVEMENT_SPEED, 0.32); }
                    }
                }
                return b.mt >= 60;
            }
        }
    }

    private void rudolph(Boss b, Mob g) {
        if (!g.isValid()) return;
        Player t = fightersNear(g.getLocation(), 24).stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(g.getLocation()))).orElse(null);
        if (t == null) return;
        Vector v = t.getLocation().toVector().subtract(g.getLocation().toVector()).setY(0);
        if (v.lengthSquared() > 1e-4) Safe.vel(g, v.normalize().multiply(0.9).setY(0.2));
        if (g.getLocation().distanceSquared(t.getLocation()) < 2.4 * 2.4) {
            hit(b, t, 8);
            push(t, g.getLocation(), 1.4, 0.6);
            g.getWorld().playSound(g.getLocation(), Sound.ENTITY_GOAT_RAM_IMPACT, 1.5f, 1f);
        }
    }

    private void coal(Boss b, Location over) {
        Location land = ground(over);
        ring(land, 1.8, Color.BLACK);
        World w = land.getWorld();
        BlockDisplay rock = w.spawn(land.clone().add(-0.5, 14, -0.5), BlockDisplay.class, d -> {
            d.setBlock(Material.COAL_BLOCK.createBlockData());
            d.setPersistent(false);
            d.addScoreboardTag(PART_TAG);
            d.setTeleportDuration(2);
        });
        for (int i = 1; i <= 7; i++) {
            int step = i;
            b.at(i * 2, () -> { if (rock.isValid()) rock.teleport(land.clone().add(-0.5, 14 - step * 2, -0.5)); });
        }
        b.at(15, () -> {
            rock.remove();
            w.spawnParticle(Particle.BLOCK, land, 50, 1, 0.3, 1, 0, Material.COAL_BLOCK.createBlockData());
            w.playSound(land, Sound.BLOCK_STONE_BREAK, 2, 0.5f);
            for (Player p : fightersNear(land, 1.9)) { hit(b, p, 10); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1)); }
        });
    }

    private List<Player> topDamagers(Boss b, int n) {
        List<Player> out = new ArrayList<>();
        b.damage.entrySet().stream().sorted((x, y) -> Double.compare(y.getValue(), x.getValue())).forEach(en -> {
            Player p = Bukkit.getPlayer(en.getKey());
            if (out.size() < n && p != null && p.getWorld() == b.body.getWorld() && p.getLocation().distanceSquared(b.body.getLocation()) < 48 * 48) out.add(p);
        });
        if (out.isEmpty() && b.target != null) out.add(b.target);
        return out;
    }

    // ---- KRAMPUS: Switch Flurry, Chain Lash, Into the Basket, Coal Barrage, Naughty Hunt, Winter's Howl

    private boolean krampus(Boss b) {
        Mob body = b.body;
        Location at = body.getLocation();
        World w = at.getWorld();
        Player t = b.target;
        switch (b.move) {
            case 0 -> { // BIRCH SWITCH FLURRY: three lashes across the front
                if (t != null && b.mt % 12 == 1) face(b, t.getLocation());
                int c = b.mt % 12;
                b.want[AR] = c < 6 ? -2.4f : -0.3f;
                b.want[TP] = c < 6 ? -0.1f : 0.45f;
                if (c == 6) {
                    w.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2, 0.6f);
                    w.spawnParticle(Particle.SWEEP_ATTACK, at.clone().add(facing(b).multiply(2.5)).add(0, 1.5, 0), 3, 0.8, 0.3, 0.8, 0);
                    for (Player p : cone(b, 4.8, 110)) { hit(b, p, 8); p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0)); push(p, at, 0.5, 0.25); }
                }
                return b.mt >= 36;
            }
            case 1 -> { // CHAIN LASH: the chain catches the farthest fighter and drags them to his claws
                Player far = fightersNear(at, 20).stream().max(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(at))).orElse(null);
                if (far == null) return true;
                if (b.mt == 1) { face(b, far.getLocation()); w.playSound(at, Sound.BLOCK_CHAIN_FALL, 2, 0.6f); }
                b.want[AL] = b.mt < 10 ? -2.6f : -1.2f;
                if (b.mt == 10) {
                    Vector line = far.getEyeLocation().toVector().subtract(at.clone().add(0, 2.5, 0).toVector());
                    for (double d = 0; d < line.length(); d += 0.4) {
                        Location l = at.clone().add(0, 2.5, 0).add(line.clone().normalize().multiply(d));
                        w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, new Particle.DustOptions(Color.GRAY, 1.1f));
                    }
                    hit(b, far, 6);
                    Vector pull = at.toVector().subtract(far.getLocation().toVector());
                    Safe.vel(far, pull.multiply(0.16).setY(0.55));
                    w.playSound(far.getLocation(), Sound.BLOCK_CHAIN_HIT, 2, 0.6f);
                }
                if (b.mt == 22) {
                    b.want[AR] = -2.2f;
                    for (Player p : fightersNear(at, 3.8)) { hit(b, p, 9); push(p, at, 0.6, 0.3); }
                    w.playSound(at, Sound.ENTITY_RAVAGER_ATTACK, 2, 0.8f);
                }
                return b.mt >= 30;
            }
            case 2 -> { // INTO THE BASKET
                b.want[TP] = 0.6f; b.want[AL] = -1.4f; b.want[AR] = -1.4f;
                if (b.mt == 8) {
                    Player near = fightersNear(at, 4).stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(at))).orElse(null);
                    if (near != null) { grab(b, near, 70); w.playSound(at, Sound.ENTITY_EVOKER_PREPARE_ATTACK, 2, 0.6f); }
                    else if (t != null) leapTo(b, t.getLocation(), 0.6);
                }
                return b.mt >= 16;
            }
            case 3 -> { // COAL BARRAGE
                b.want[AR] = b.mt % 8 < 4 ? -2.2f : -0.6f;
                if (b.mt % 8 == 4 && b.mt <= 28) {
                    for (Player p : fightersNear(at, 26)) lob(b, at.clone().add(0, 3, 0), p.getEyeLocation(), Material.COAL, 7, "slow", 1.5, 1.0);
                    w.playSound(at, Sound.ENTITY_SNOWBALL_THROW, 2, 0.5f);
                }
                return b.mt >= 34;
            }
            case 4 -> { // NAUGHTY HUNT: the top damager glows; he pounces on them, twice
                Player n = topDamagers(b, 1).isEmpty() ? t : topDamagers(b, 1).get(0);
                if (n == null) return true;
                if (b.mt == 1) {
                    n.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 120, 0));
                    n.showTitle(net.kyori.adventure.title.Title.title(Component.text("NAUGHTY", NamedTextColor.DARK_RED), Component.text("Krampus is coming for you.", NamedTextColor.GRAY)));
                    body.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 2, false, false));
                    body.setTarget(n);
                }
                int c = b.mt % 30;
                if (c == 10) { face(b, n.getLocation()); b.want[CR] = 0.7f; ring(ground(n.getLocation()), 2.4, Color.RED); }
                if (c == 18) leapTo(b, n.getLocation(), 0.9);
                if (c > 18 && c < 30 && body.isOnGround() && b.mark == null) {
                    b.mark = at.clone();
                    w.playSound(at, Sound.ENTITY_RAVAGER_STEP, 2, 0.6f);
                    for (Player p : fightersNear(at, 2.8)) { hit(b, p, p == n ? 13 : 9); push(p, at, 0.8, 0.5); }
                }
                if (c == 29) b.mark = null;
                if (c > 12 && c < 20) { b.want[AL] = -2.4f; b.want[AR] = -2.4f; }
                return b.mt >= 60;
            }
            default -> { // WINTER'S HOWL: freezes everyone round him and throws them back; imps scurry out
                body.setAI(false);
                b.want[HP] = -0.7f; b.want[JW] = 0.6f; b.want[SPREAD] = 0.7f; b.want[TP] = -0.3f;
                if (b.mt < 20 && b.mt % 3 == 0) ring(at, 10, Color.fromRGB(150, 220, 255));
                if (b.mt == 20) {
                    w.playSound(at, Sound.ENTITY_RAVAGER_ROAR, 4, 0.5f);
                    w.playSound(at, Sound.ENTITY_PLAYER_HURT_FREEZE, 3, 0.6f);
                    w.spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 2, 0), 250, 5, 1.5, 5, 0.1);
                    for (Player p : fightersNear(at, 10)) {
                        hit(b, p, 9);
                        p.setFreezeTicks(130);
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 3));
                        push(p, at, 1.3, 0.6);
                    }
                    for (int i = 0; i < 3; i++) {
                        Mob imp = minion(b, at.clone().add(random.nextGaussian(), 0.5, random.nextGaussian()), EntityType.ZOMBIE, "Krampus' Imp", 22, 5, Material.BLACK_WOOL, Color.BLACK);
                        if (imp != null) imp.addScoreboardTag("faultline_krampus_imp");
                        if (imp instanceof Zombie z) { z.setBaby(); MimicPlayer.attr(z, Attribute.MOVEMENT_SPEED, 0.34); }
                    }
                }
                return b.mt >= 34;
            }
        }
    }

    // ---- THE YULE CAT: Pounce, Claw Rake, Yule Gaze, Shadow Prowl, Hairball Hiss, Frenzied Maul

    private boolean yuleCat(Boss b) {
        Mob body = b.body;
        Location at = body.getLocation();
        World w = at.getWorld();
        Player t = b.target;
        switch (b.move) {
            case 0 -> { // POUNCE
                if (t == null) return true;
                if (b.mt == 1) { body.setAI(false); face(b, t.getLocation()); b.mark = ground(t.getLocation()); w.playSound(at, Sound.ENTITY_CAT_HISS, 2, 0.5f); }
                if (b.mt < 14) { b.want[CR] = 0.9f; b.want[TL] = 1.2f; if (b.mt % 3 == 0) ring(b.mark, 2.6, Color.ORANGE); }
                if (b.mt == 14) { body.setAI(true); leapTo(b, b.mark, 1.0); w.playSound(at, Sound.ENTITY_CAT_PURREOW, 2, 0.5f); }
                if (b.mt > 14 && b.mt < 34) { b.want[AL] = -1.2f; b.want[AR] = -1.2f; b.want[JW] = 0.5f; }
                if (b.mt > 18 && body.isOnGround() && b.marks.isEmpty()) {
                    b.marks.add(at.clone());
                    w.playSound(at, Sound.ENTITY_PLAYER_ATTACK_CRIT, 2, 0.6f);
                    w.spawnParticle(Particle.BLOCK, at, 50, 1.4, 0.2, 1.4, 0, Material.SNOW_BLOCK.createBlockData());
                    for (Player p : fightersNear(at, 2.8)) { hit(b, p, 15); push(p, at, 1.1, 0.55); }
                }
                return b.mt >= 40;
            }
            case 1 -> { // CLAW RAKE: a wide swipe across the front, leaving you bleeding
                if (b.mt == 1 && t != null) face(b, t.getLocation());
                b.want[AR] = b.mt < 9 ? -1.8f : 0.4f;
                b.want[SP] = b.mt < 9 ? 0.3f : -0.45f;
                if (b.mt == 10) {
                    w.playSound(at, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 2, 0.5f);
                    w.spawnParticle(Particle.SWEEP_ATTACK, at.clone().add(facing(b).multiply(3)).add(0, 1, 0), 4, 1, 0.3, 1, 0);
                    for (Player p : cone(b, 4.8, 180)) { hit(b, p, 10); p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0)); push(p, at, 0.6, 0.3); }
                }
                return b.mt >= 22;
            }
            case 2 -> { // YULE GAZE: look into its eyes and you freeze
                body.setAI(false);
                b.want[HP] = -0.3f; b.want[JW] = 0.2f;
                if (b.mt < 24 && b.mt % 4 == 0) {
                    w.playSound(at, Sound.BLOCK_BEACON_AMBIENT, 2, 2f);
                    w.spawnParticle(Particle.END_ROD, at.clone().add(facing(b).multiply(2.4)).add(0, 2.2, 0), 6, 0.4, 0.2, 0.4, 0.01);
                }
                if (b.mt == 24) {
                    Location eye = at.clone().add(facing(b).multiply(2.2)).add(0, 2.1, 0);
                    w.playSound(at, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 2, 1.4f);
                    for (Player p : fightersNear(at, 26)) {
                        Vector to = eye.toVector().subtract(p.getEyeLocation().toVector());
                        if (to.lengthSquared() < 1e-4 || p.getEyeLocation().getDirection().dot(to.normalize()) < 0.6) continue;
                        if (!p.hasLineOfSight(body)) continue;
                        hit(b, p, 6);
                        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
                        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2));
                        p.setFreezeTicks(130);
                        p.sendActionBar(Component.text("You looked into the Yule Cat's eyes.", NamedTextColor.GOLD));
                    }
                }
                return b.mt >= 32;
            }
            case 3 -> { // SHADOW PROWL: it vanishes, circles, and comes out of the dark behind someone
                if (b.mt == 1) {
                    b.hidden = true;
                    body.setTarget(null);
                    w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1, 0), 60, 1.2, 1, 1.2, 0.02);
                    w.playSound(at, Sound.ENTITY_CAT_PURR, 3, 0.5f);
                }
                if (b.mt % 10 == 0 && b.mt < 70) {
                    Player any = fightersNear(at, 30).stream().skip(random.nextInt(Math.max(1, fightersNear(at, 30).size()))).findFirst().orElse(null);
                    if (any != null) any.playSound(any.getLocation().add(any.getLocation().getDirection().multiply(-3)), Sound.ENTITY_CAT_PURR, 1.5f, 0.5f);
                }
                if (b.mt == 70) {
                    Player v = fightersNear(at, 32).stream().skip(random.nextInt(Math.max(1, fightersNear(at, 32).size()))).findFirst().orElse(t);
                    b.hidden = false;
                    if (v != null) {
                        Location behind = v.getLocation().add(v.getLocation().getDirection().setY(0).normalize().multiply(-2.2));
                        behind = ground(behind.add(0, 1, 0));
                        if (Emotes.open(behind.getBlock()) && Emotes.open(behind.clone().add(0, 1, 0).getBlock())) body.teleport(behind);
                        face(b, v.getLocation());
                        w.spawnParticle(Particle.LARGE_SMOKE, body.getLocation().add(0, 1, 0), 60, 1, 1, 1, 0.02);
                        w.playSound(body.getLocation(), Sound.ENTITY_CAT_HISS, 3, 0.4f);
                        b.want[JW] = 0.8f;
                        if (v.getLocation().distanceSquared(body.getLocation()) < 4.5 * 4.5) {
                            hit(b, v, 14);
                            v.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 0));
                        }
                    }
                    body.setTarget(v);
                }
                return b.mt >= 78;
            }
            case 4 -> { // HAIRBALL HISS: hisses everyone back, then spits frozen hairballs
                b.want[HP] = -0.3f; b.want[JW] = 0.8f; b.want[TL] = 1.4f;
                if (b.mt == 4) {
                    w.playSound(at, Sound.ENTITY_CAT_HISS, 3, 0.4f);
                    for (Player p : cone(b, 7, 140)) { push(p, at, 1.4, 0.4); hit(b, p, 4); }
                }
                if (b.mt >= 12 && b.mt <= 32 && b.mt % 5 == 2) {
                    for (Player p : fightersNear(at, 24)) lob(b, at.clone().add(facing(b).multiply(2.4)).add(0, 1.8, 0), p.getEyeLocation(), Material.WHITE_WOOL, 7, "freeze", 1.4, 0.6);
                    w.playSound(at, Sound.ENTITY_LLAMA_SPIT, 2, 0.5f);
                }
                return b.mt >= 36;
            }
            default -> { // FRENZIED MAUL: bite after bite at its prey, lunging each time
                if (t == null) return true;
                int c = b.mt % 10;
                if (c == 1) { face(b, t.getLocation()); Vector v = t.getLocation().toVector().subtract(at.toVector()).setY(0); if (v.lengthSquared() > 1e-4) Safe.vel(body, v.normalize().multiply(0.8).setY(0.2)); }
                b.want[JW] = c < 5 ? 0.9f : 0.05f;
                b.want[AL] = c < 5 ? -1.4f : 0.2f; b.want[AR] = c < 5 ? 0.2f : -1.4f;
                if (c == 5) {
                    w.playSound(at, Sound.ENTITY_FOX_BITE, 2, 0.5f);
                    for (Player p : fightersNear(at.clone().add(facing(b).multiply(1.8)), 2.6)) hit(b, p, 7);
                }
                return b.mt >= (b.phase == 2 ? 70 : 50);
            }
        }
    }

    // ---- GRYLA: Ladle Smash, Sack Snatch, Troll Stew, Hoof Stomp, Call the Yule Lads, Gryla's Hunger

    static final String[] LADS = {"Sheep-Cote Clod", "Gully Gawk", "Stubby", "Spoon-Licker", "Pot-Scraper", "Bowl-Licker",
            "Door-Slammer", "Skyr-Gobbler", "Sausage-Swiper", "Window-Peeper", "Doorway-Sniffer", "Meat-Hook", "Candle-Stealer"};

    private boolean gryla(Boss b) {
        Mob body = b.body;
        Location at = body.getLocation();
        World w = at.getWorld();
        Player t = b.target;
        switch (b.move) {
            case 0 -> { // LADLE SMASH: a shockwave that rolls outward; jump it
                if (b.mt == 1) { body.setAI(false); if (t != null) face(b, t.getLocation()); }
                if (b.mt < 20) { b.want[AL] = -3.0f; b.want[AR] = -3.0f; b.want[TP] = -0.3f; }
                else { b.want[AL] = -0.6f; b.want[AR] = -0.6f; b.want[TP] = 0.7f; b.want[CR] = 0.6f; }
                if (b.mt == 20) { w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 2, 0.6f); b.mark = at.clone(); }
                if (b.mt >= 20 && b.mt < 36) {
                    double r = 1 + (b.mt - 20) * 0.5;
                    ring(b.mark, r, Color.fromRGB(110, 140, 60));
                    w.spawnParticle(Particle.BLOCK, b.mark, 18, r * 0.7, 0.1, r * 0.7, 0, Material.SNOW_BLOCK.createBlockData());
                    for (Player p : fightersNear(b.mark, r + 0.7)) {
                        double d = p.getLocation().distance(b.mark);
                        if (d > r - 0.7 && p.isOnGround() && b.hitOnce.add(p.getUniqueId())) {
                            hit(b, p, 13); push(p, b.mark, 0.7, 0.6);
                        }
                    }
                }
                return b.mt >= 40;
            }
            case 1 -> { // SACK SNATCH: her long arm reaches six blocks
                if (b.mt == 1 && t != null) face(b, t.getLocation());
                b.want[AL] = b.mt < 12 ? -1.6f : -1.2f;
                b.want[TP] = 0.5f;
                if (b.mt == 12) {
                    Player near = fightersNear(at, 6.5).stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(at))).orElse(null);
                    if (near != null) { grab(b, near, 70); w.playSound(at, Sound.ENTITY_WITCH_CELEBRATE, 2, 0.5f); }
                }
                return b.mt >= 20;
            }
            case 2 -> { // TROLL STEW: she flings the stew: poisonous puddles under everyone
                b.want[AR] = b.mt < 10 ? -2.6f : -0.4f;
                if (b.mt == 10) {
                    w.playSound(at, Sound.ENTITY_WITCH_THROW, 3, 0.5f);
                    for (Player p : fightersNear(at, 22)) {
                        Location l = ground(p.getLocation());
                        b.at(12, () -> {
                            w.spawn(l, AreaEffectCloud.class, c -> {
                                c.setRadius(2.6f);
                                c.setDuration(120);
                                c.setReapplicationDelay(20);
                                c.setRadiusPerTick(-0.004f);
                                c.setColor(Color.fromRGB(90, 120, 40));
                                c.addCustomEffect(new PotionEffect(PotionEffectType.POISON, 60, 1), true);
                                c.addCustomEffect(new PotionEffect(PotionEffectType.HUNGER, 120, 2), true);
                                c.addScoreboardTag(MINION_TAG);
                                c.setSource(body);
                            });
                            w.playSound(l, Sound.BLOCK_BREWING_STAND_BREW, 1.5f, 0.5f);
                        });
                    }
                }
                return b.mt >= 26;
            }
            case 3 -> { // HOOF STOMP: three stomps, each a quake
                int c = b.mt % 16;
                b.want[TP] = c < 8 ? -0.2f : 0.3f;
                b.want[CR] = c < 8 ? 0 : 0.5f;
                if (c == 8) {
                    w.playSound(at, Sound.ENTITY_RAVAGER_STEP, 3, 0.5f);
                    w.spawnParticle(Particle.BLOCK, at, 70, 3, 0.2, 3, 0, Material.PACKED_ICE.createBlockData());
                    ring(at, 6, Color.fromRGB(110, 140, 60));
                    for (Player p : fightersNear(at, 6)) if (p.isOnGround()) { hit(b, p, 9); Safe.vel(p, new Vector(0, 0.85, 0)); }
                }
                return b.mt >= 48;
            }
            case 4 -> { // CALL THE YULE LADS
                b.want[AL] = -2.7f; b.want[AR] = -2.7f; b.want[HP] = -0.5f; b.want[JW] = 0.6f;
                if (b.mt == 10) {
                    w.playSound(at, Sound.ENTITY_WITCH_CELEBRATE, 3, 0.6f);
                    for (int i = 0; i < 4; i++) {
                        Mob lad = minion(b, at.clone().add(random.nextGaussian() * 2, 0.5, random.nextGaussian() * 2), EntityType.ZOMBIE_VILLAGER, LADS[random.nextInt(LADS.length)], 30, 6, Material.BROWN_WOOL, Color.fromRGB(110, 70, 40));
                        if (lad != null) { lad.setCustomNameVisible(true); lad.addScoreboardTag("faultline_yule_lad"); }
                    }
                }
                return b.mt >= 24;
            }
            default -> { // GRYLA'S HUNGER: she drags everyone in and eats whoever's closest
                body.setAI(false);
                b.want[TP] = 0.6f; b.want[JW] = 0.9f; b.want[AL] = -1.4f; b.want[AR] = -1.4f; b.want[SPREAD] = 0.6f;
                if (b.mt < 60) {
                    if (b.mt % 3 == 0) ring(at, 3, Color.RED);
                    for (Player p : fightersNear(at, 15)) {
                        Vector in = at.toVector().subtract(p.getLocation().toVector()).setY(0);
                        if (in.lengthSquared() > 4) Safe.vel(p, p.getVelocity().add(in.normalize().multiply(0.085)));
                        if (b.mt % 20 == 0) p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, 100, 2));
                    }
                    if (b.mt % 10 == 0) w.playSound(at, Sound.ENTITY_GENERIC_EAT, 2, 0.5f);
                }
                if (b.mt == 60) {
                    w.playSound(at, Sound.ENTITY_PLAYER_BURP, 3, 0.4f);
                    int eaten = 0;
                    for (Player p : fightersNear(at, 3.2)) { hit(b, p, 18); eaten++; }
                    if (eaten > 0) {
                        double max = body.getAttribute(Attribute.MAX_HEALTH).getValue();
                        body.setHealth(Math.min(max, body.getHealth() + max * 0.03 * eaten));
                        w.spawnParticle(Particle.HEART, at.clone().add(0, 3, 0), 6 * eaten, 0.6, 0.4, 0.6, 0);
                    }
                }
                return b.mt >= 70;
            }
        }
    }

    // ---- THE ENDER TYRANT: Void Breath, Tail Sweep, Ender Blink, Crystal Spires, Wing Gale, Tyrant's Decree

    private boolean tyrant(Boss b) {
        Mob body = b.body;
        Location at = body.getLocation();
        World w = at.getWorld();
        Player t = b.target;
        switch (b.move) {
            case 0 -> { // VOID BREATH: a sweeping cone of breath
                body.setAI(false);
                if (b.mt == 1 && t != null) face(b, t.getLocation());
                b.want[HP] = 0.25f; b.want[JW] = 0.8f; b.want[TP] = -0.15f;
                if (b.mt < 12) { b.want[JW] = 0.2f; b.want[HP] = -0.4f; }
                if (b.mt >= 12 && b.mt < 52) {
                    double sweep = Math.sin((b.mt - 12) * 0.08) * 0.7;
                    Vector f = facing(b).rotateAroundY(sweep);
                    Location mouth = at.clone().add(facing(b).multiply(3.6)).add(0, 2.2, 0);
                    for (double d = 1; d < 11; d += 1) {
                        Location l = mouth.clone().add(f.clone().multiply(d)).add(0, -d * 0.14, 0);
                        try { w.spawnParticle(Particle.DRAGON_BREATH, l, 3, 0.25 * d / 4, 0.2, 0.25 * d / 4, 0.01, 1.0f); }
                        catch (RuntimeException ex) { w.spawnParticle(Particle.PORTAL, l, 6, 0.3, 0.3, 0.3, 0.2); }
                    }
                    if (b.mt % 5 == 0) {
                        for (Player p : fightersNear(at, 13)) {
                            Vector to = p.getLocation().toVector().subtract(at.toVector()).setY(0);
                            if (to.lengthSquared() < 1e-4 || to.normalize().dot(f) < Math.cos(Math.toRadians(22))) continue;
                            hit(b, p, 3);
                            p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 0));
                        }
                        w.playSound(at, Sound.ENTITY_ENDER_DRAGON_SHOOT, 1.2f, 0.6f);
                    }
                }
                return b.mt >= 56;
            }
            case 1 -> { // TAIL SWEEP: a full turn with the spiked tail
                body.setAI(false);
                if (b.mt < 10) { b.want[CR] = 0.4f; b.want[SP] = -0.6f; }
                else b.want[SP] = (float) ((b.mt - 10) / 10.0 * Math.PI * 2 - 0.6);
                if (b.mt == 10) w.playSound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 3, 0.5f);
                if (b.mt == 14) {
                    ring(at, 6, Color.PURPLE);
                    for (Player p : fightersNear(at, 6)) { hit(b, p, 12); push(p, at, 1.9, 0.6); }
                }
                return b.mt >= 22;
            }
            case 2 -> { // ENDER BLINK: out of thin air behind you; more blinks in phase 2
                if (t == null) return true;
                int c = b.mt % 22;
                if (c == 1) {
                    w.spawnParticle(Particle.PORTAL, at.clone().add(0, 2, 0), 120, 1.5, 1.5, 1.5, 0.8);
                    w.playSound(at, Sound.ENTITY_ENDERMAN_TELEPORT, 3, 0.5f);
                }
                if (c == 8) {
                    Location behind = t.getLocation().add(t.getLocation().getDirection().setY(0).normalize().multiply(-3.2));
                    behind = ground(behind.add(0, 1, 0));
                    boolean room = true;
                    for (int y = 0; y < 4 && room; y++) room = Emotes.open(behind.clone().add(0, y, 0).getBlock());
                    if (room) body.teleport(behind);
                    face(b, t.getLocation());
                    w.spawnParticle(Particle.PORTAL, body.getLocation().add(0, 2, 0), 120, 1.5, 1.5, 1.5, 0.8);
                    w.playSound(body.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 3, 0.6f);
                }
                if (c >= 8 && c < 14) b.want[JW] = 0.9f;
                if (c == 13) {
                    w.playSound(body.getLocation(), Sound.ENTITY_EVOKER_FANGS_ATTACK, 2, 0.5f);
                    for (Player p : fightersNear(body.getLocation().add(facing(b).multiply(2.6)), 3)) {
                        hit(b, p, 14); p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 40, 0));
                    }
                }
                return b.mt >= 22 * (b.phase == 2 ? 3 : 1);
            }
            case 3 -> { // CRYSTAL SPIRES: violet circles, then end-stone spires burst up through them
                b.want[HP] = -0.5f; b.want[WG] = 0.6f; b.want[CR] = 0.3f;
                if (b.mt == 1) {
                    for (Player p : fightersNear(at, 26)) b.marks.add(ground(p.getLocation()));
                    for (int i = 0; i < (b.phase == 2 ? 4 : 2); i++) b.marks.add(ground(at.clone().add(random.nextGaussian() * 7, 1, random.nextGaussian() * 7)));
                    w.playSound(at, Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 3, 0.5f);
                }
                if (b.mt < 22 && b.mt % 3 == 0) for (Location l : b.marks) disc(l, 1.8, Color.FUCHSIA);
                if (b.mt == 22) for (Location l : b.marks) spire(b, l);
                return b.mt >= 30;
            }
            case 4 -> { // WING GALE: three wing beats that blow you away, then up and down on you
                body.setAI(false);
                b.want[WG] = 1.2f;
                if (b.mt < 36 && b.mt % 12 == 6) {
                    b.want[WG] = 0.4f;
                    w.playSound(at, Sound.ENTITY_ENDER_DRAGON_FLAP, 4, 0.6f);
                    w.spawnParticle(Particle.CLOUD, at.clone().add(0, 2, 0), 60, 3, 1, 3, 0.25);
                    for (Player p : fightersNear(at, 12)) { push(p, at, 1.1, 0.25); hit(b, p, 5); }
                }
                if (b.mt == 40 && t != null) { b.mark = ground(t.getLocation()); body.setAI(true); leapTo(b, b.mark, 1.4); }
                if (b.mt > 40 && b.mt < 70 && b.mark != null) ring(b.mark, 4, Color.PURPLE);
                if (b.mt > 46 && body.isOnGround() && b.mark != null) {
                    w.playSound(at, Sound.ENTITY_GENERIC_EXPLODE, 3, 0.5f);
                    w.spawnParticle(Particle.EXPLOSION, at, 6, 2, 0.4, 2, 0);
                    for (Player p : fightersNear(at, 4.2)) { hit(b, p, 16); push(p, at, 1.2, 0.7); }
                    b.mark = null;
                    return true;
                }
                return b.mt >= 80;
            }
            default -> { // TYRANT'S DECREE: endermen answer, and void orbs hunt everyone
                body.setAI(false);
                b.want[HP] = -0.8f; b.want[JW] = 0.9f; b.want[WG] = 1.0f; b.want[TP] = -0.35f;
                if (b.mt == 12) {
                    w.playSound(at, Sound.ENTITY_ENDER_DRAGON_GROWL, 4, 0.5f);
                    for (int i = 0; i < 3; i++) {
                        Mob em = minion(b, ground(at.clone().add(random.nextGaussian() * 4, 1, random.nextGaussian() * 4)), EntityType.ENDERMAN, "Tyrant's Herald", 50, 8, null, null);
                        if (em != null) em.addScoreboardTag("faultline_tyrant_herald");
                        if (em != null && b.target != null) em.setTarget(b.target);
                    }
                }
                if (b.mt >= 16 && b.mt <= 40 && b.mt % 8 == 0)
                    for (Player p : fightersNear(at, 28)) {
                        w.spawn(at.clone().add(0, 3.5, 0), ShulkerBullet.class, s -> { s.setShooter(body); s.setTarget(p); s.addScoreboardTag(SHOT_TAG + "_bullet"); });
                    }
                return b.mt >= 44;
            }
        }
    }

    private void spire(Boss b, Location l) {
        World w = l.getWorld();
        List<BlockDisplay> parts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            int h = i;
            parts.add(w.spawn(l.clone().add(-0.35 + i * 0.1, -2.5, -0.35 + i * 0.1), BlockDisplay.class, d -> {
                d.setBlock((h == 2 ? Material.AMETHYST_BLOCK : Material.END_STONE_BRICKS).createBlockData());
                d.setPersistent(false);
                d.addScoreboardTag(PART_TAG);
                d.setTeleportDuration(3);
                d.setBrightness(new Display.Brightness(h == 2 ? 15 : 8, 15));
                d.setTransformation(new org.bukkit.util.Transformation(new org.joml.Vector3f(), new org.joml.Quaternionf(),
                        new org.joml.Vector3f(0.7f - h * 0.2f, 1.2f, 0.7f - h * 0.2f), new org.joml.Quaternionf()));
            }));
        }
        b.at(2, () -> { for (int i = 0; i < parts.size(); i++) parts.get(i).teleport(parts.get(i).getLocation().add(0, 2.5 + i * 1.2, 0)); });
        w.playSound(l, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 2, 0.5f);
        w.spawnParticle(Particle.BLOCK, l, 30, 0.6, 0.3, 0.6, 0, Material.END_STONE.createBlockData());
        for (Player p : fightersNear(l, 1.9)) { hit(b, p, 15); Safe.vel(p, new Vector(0, 1.0, 0)); }
        b.at(60, () -> parts.forEach(Entity::remove));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBulletHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof ShulkerBullet s) || !s.getScoreboardTags().contains(SHOT_TAG + "_bullet")) return;
        Boss b = live.get(Kind.ENDER_TYRANT);
        e.setDamage(5 * (b == null ? 1 : mult(b)));
    }

    // ---------------------------------------------------------------- hits, death, rewards

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossHurt(EntityDamageByEntityEvent e) {
        Boss b = byBody(e.getEntity());
        if (b == null) return;
        Player p = e.getDamager() instanceof Player pl ? pl
                : e.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player pl2 ? pl2 : null;
        if (p == null) return;
        b.damage.merge(p.getUniqueId(), e.getFinalDamage(), Double::sum);
        b.fighters.add(p.getUniqueId());
        if (b.held != null) b.heldHits += e.getFinalDamage();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossDamage(EntityDamageEvent e) {
        Boss b = byBody(e.getEntity());
        if (b == null) return;
        switch (e.getCause()) {
            case FALL, SUFFOCATION, DROWNING, FIRE, FIRE_TICK, LAVA, FREEZE, CONTACT, CRAMMING, POISON, WITHER, MAGIC, BLOCK_EXPLOSION, ENTITY_EXPLOSION -> {
                if (!(e instanceof EntityDamageByEntityEvent ed) || !(ed.getDamager() instanceof Player)) e.setCancelled(true);
            }
            default -> { }
        }
        if (e instanceof EntityDamageByEntityEvent ed && !(ed.getDamager() instanceof Player)
                && !(ed.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player)) e.setCancelled(true);
        if (b.hidden) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossMelee(EntityDamageByEntityEvent e) {
        Boss b = byBody(e.getDamager());
        if (b == null || !(e.getEntity() instanceof Player p)) return;
        e.setDamage(e.getDamage() * mult(b) * (b.kind == Kind.YULE_CAT && armourPieces(p) < 2 ? kcfg(Kind.YULE_CAT, "no-clothes-multiplier", 1.5) : 1));
        if (b.kind == Kind.KRAMPUS) p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30, 0));
        if (b.kind == Kind.ENDER_TYRANT) p.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 40, 0));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        Boss b = byBody(e.getEntity());
        if (b != null && e.getTarget() != null && !(e.getTarget() instanceof Player)) e.setCancelled(true);
        if (e.getEntity().getScoreboardTags().contains(MINION_TAG) && e.getTarget() != null && !(e.getTarget() instanceof Player)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(EntityChangeBlockEvent e) { if (byBody(e.getEntity()) != null) e.setCancelled(true); }

    @EventHandler(ignoreCancelled = true)
    public void onTeleportSelf(EntityTeleportEvent e) { if (e.getEntity().getScoreboardTags().contains(MINION_TAG) && e.getEntity() instanceof Enderman) e.setCancelled(true); }

    Boss byBody(Entity e) {
        if (e == null || !e.getScoreboardTags().contains(TAG)) return null;
        for (Boss b : live.values()) if (b.body == e) return b;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(EntityDeathEvent e) {
        Boss b = byBody(e.getEntity());
        if (b == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Location at = e.getEntity().getLocation();
        World w = at.getWorld();
        w.playSound(at, b.kind == Kind.ENDER_TYRANT ? Sound.ENTITY_ENDER_DRAGON_DEATH : Sound.ENTITY_RAVAGER_DEATH, 3, 0.6f);
        w.spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 2, 0), 300, 2.5, 2.5, 2.5, 0.15);
        if (b.kind == Kind.ENDER_TYRANT) w.spawnParticle(Particle.PORTAL, at.clone().add(0, 2, 0), 300, 2, 2, 2, 1);
        ExperienceOrb orb = w.spawn(at, ExperienceOrb.class);
        orb.setExperience(b.kind == Kind.ENDER_TYRANT ? 3000 : 1600);
        rewards(b);
        Bukkit.broadcast(Component.text("❄ ", NamedTextColor.AQUA).append(Component.text(b.kind.title + " has been defeated!", b.kind.color)));
        leave(b, true);
    }

    private void rewards(Boss b) {
        double max = b.body.getAttribute(Attribute.MAX_HEALTH).getValue();
        UUID top = b.damage.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        Set<UUID> who = new HashSet<>(b.damage.keySet());
        for (UUID id : who) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || b.damage.getOrDefault(id, 0.0) < max * 0.01) continue;
            boolean isTop = id.equals(top);
            String n = p.getName();
            run("givemythicbag 1 " + n);
            run("givegoodiebag 2 " + n);
            run("index stat " + n + " " + b.kind.entry + " 1");
            run("index stat " + n + " winter_bosses 1");
            if (b.kind.winter) run("cosmetic tokens " + n + " winter " + (b.kind == Kind.SANTA ? 18 : 12));
            WinterGear g = plugin.winterGear;
            switch (b.kind) {
                case KRAMPUS -> {
                    give(p, new ItemStack(Material.COAL_BLOCK, 8 + random.nextInt(9)));
                    give(p, new ItemStack(Material.DIAMOND, 3 + random.nextInt(4)));
                    if (g != null && (isTop || random.nextDouble() < kcfg(b.kind, "tooth-chance", 0.25))) give(p, g.item(WinterGear.Piece.TOOTH));
                }
                case SANTA -> {
                    give(p, new ItemStack(Material.COOKIE, 32));
                    give(p, new ItemStack(Material.EMERALD, 8 + random.nextInt(9)));
                    give(p, new ItemStack(Material.DIAMOND, 4 + random.nextInt(4)));
                    if (g != null && (isTop || random.nextDouble() < kcfg(b.kind, "hat-chance", 0.25))) give(p, g.item(WinterGear.Piece.SANTA_HAT));
                }
                case YULE_CAT -> {
                    give(p, new ItemStack(Material.DIAMOND, 4 + random.nextInt(4)));
                    give(p, new ItemStack(Material.STRING, 16));
                }
                case GRYLA -> {
                    give(p, new ItemStack(Material.DIAMOND, 4 + random.nextInt(5)));
                    give(p, new ItemStack(Material.GOLDEN_CARROT, 16));
                }
                case ENDER_TYRANT -> {
                    give(p, new ItemStack(Material.DIAMOND, 6 + random.nextInt(6)));
                    give(p, new ItemStack(Material.NETHERITE_SCRAP, 1 + random.nextInt(2)));
                    give(p, new ItemStack(Material.ENDER_PEARL, 8));
                    if (g != null && (isTop || random.nextDouble() < kcfg(b.kind, "will-chance", 0.2))) give(p, g.item(WinterGear.Piece.DRAGONS_WILL));
                }
            }
        }
    }

    private void run(String cmd) {
        try { Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd); } catch (RuntimeException ignored) { }
    }

    static void give(Player p, ItemStack it) {
        for (ItemStack left : p.getInventory().addItem(it).values()) p.getWorld().dropItemNaturally(p.getLocation(), left);
    }

    void leave(Boss b, boolean died) {
        live.remove(b.kind);
        if (b.held != null && b.held.isOnline()) { b.held.removePotionEffect(PotionEffectType.BLINDNESS); b.held = null; }
        try { b.bar.removeAll(); } catch (RuntimeException ignored) { }
        for (Part p : b.parts) try { p.d.remove(); } catch (RuntimeException ignored) { }
        for (UUID id : b.minions) { Entity e = Bukkit.getEntity(id); if (e != null) e.remove(); }
        b.later.clear();
        if (!died && b.body != null && b.body.isValid()) {
            Location at = b.body.getLocation();
            at.getWorld().spawnParticle(Particle.SNOWFLAKE, at.clone().add(0, 2, 0), 120, 1.5, 2, 1.5, 0.08);
            b.body.remove();
        }
    }

    void shutdown() { for (Boss b : new ArrayList<>(live.values())) leave(b, false); }

    // ---------------------------------------------------------------- natural spawns: in the snow only

    private void natural() {
        if (!plugin.getConfig().getBoolean("winter-bosses.enabled", true) || AllEvents.off()) return;
        if (live.size() >= (int) cfg("max-alive", 2)) return;
        long now = System.currentTimeMillis();
        if (now - lastNaturalSpawn < (long) (cfg("natural-gap-minutes", 40) * 60_000)) return;
        boolean xmas = season();
        List<Player> ps = new ArrayList<>(Bukkit.getOnlinePlayers());
        Collections.shuffle(ps, random);
        for (Player p : ps) {
            if (p.getGameMode() != GameMode.SURVIVAL || p.getWorld().getEnvironment() != World.Environment.NORMAL || !FaultlineItems.surfaceWorld(p.getWorld())) continue;
            if (!inSnow(p.getLocation()) || Farlands.onGrace(p)) continue;
            for (Kind k : Kind.values()) {
                if (live.containsKey(k)) continue;
                if (k.winter && !xmas) continue;
                if (k.night && !HauntedVillage.night(p.getWorld())) continue;
                double chance = kcfg(k, "natural-chance", switch (k) { case KRAMPUS, SANTA -> 0.0015; case YULE_CAT, GRYLA -> 0.0012; case ENDER_TYRANT -> 0.0008; });
                if (random.nextDouble() >= chance) continue;
                if (summon(k, p.getLocation(), true, OutlawNames.name(p)) != null) { lastNaturalSpawn = now; return; }
            }
        }
    }

    /** Out in a snowy biome, on the surface (sky over your head). */
    static boolean inSnow(Location l) {
        if (!WildMobs.snowy(l)) return false;
        try { return l.getBlock().getLightFromSky() >= 12; } catch (Throwable t) { return false; }
    }

    // ---------------------------------------------------------------- summon items (admins; Krampus' Bell lives in Krampus.java)

    ItemStack summonItem(Kind k) {
        if (k == Kind.KRAMPUS && plugin.krampus != null) return plugin.krampus.bell(1);
        Material m = switch (k) { case SANTA -> Material.BELL; case YULE_CAT -> Material.CANDLE; case GRYLA -> Material.BONE; case ENDER_TYRANT -> Material.ENDER_EYE; default -> Material.BELL; };
        String name = switch (k) { case SANTA -> "Sleigh Bell"; case YULE_CAT -> "Yule Candle"; case GRYLA -> "Gryla's Bone"; case ENDER_TYRANT -> "Tyrant's Eye"; default -> k.title; };
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Component.text(name, k.color).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(Component.text("Admin summon: right-click to call " + k.title + ".", NamedTextColor.GRAY),
                Component.text("In the wild it only comes in the snow.", NamedTextColor.DARK_GRAY)));
        meta.addEnchant(org.bukkit.enchantments.Enchantment.LURE, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(summonKey, PersistentDataType.STRING, k.id);
        it.setItemMeta(meta);
        return it;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getItem() == null || !e.getItem().hasItemMeta()) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        String id = e.getItem().getPersistentDataContainer().get(summonKey, PersistentDataType.STRING);
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        Kind k = Kind.of(id);
        if (k == null) return;
        if (!p.hasPermission("items.adminbosses")) { p.sendMessage(ChatColor.RED + "Only admins can use this. " + k.title + " only comes in the snow."); return; }
        if (live.containsKey(k)) { p.sendMessage(ChatColor.RED + k.title + " is already out."); return; }
        if (summon(k, p.getLocation(), false, OutlawNames.name(p)) == null) p.sendMessage(ChatColor.RED + "No room here.");
        else if (p.getGameMode() != GameMode.CREATIVE) e.getItem().setAmount(e.getItem().getAmount() - 1);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (e.getItemInHand().hasItemMeta() && e.getItemInHand().getPersistentDataContainer().has(summonKey, PersistentDataType.STRING)) e.setCancelled(true);
    }

    // ---------------------------------------------------------------- /winterboss

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (!s.hasPermission("items.adminbosses")) { s.sendMessage(ChatColor.RED + "Admins only."); return true; }
        String sub = a.length == 0 ? "list" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "summon" -> {
                Kind k = a.length > 1 ? Kind.of(a[1]) : null;
                if (k == null) { s.sendMessage(ChatColor.RED + "/winterboss summon <krampus|santa|yulecat|gryla|endertyrant> [player]"); return true; }
                Player at = a.length > 2 ? Bukkit.getPlayerExact(a[2]) : s instanceof Player p ? p : null;
                if (at == null) { s.sendMessage(ChatColor.RED + "Who near?"); return true; }
                s.sendMessage(summon(k, at.getLocation(), false, OutlawNames.name(at)) != null ? ChatColor.GREEN + k.title + " is coming." : ChatColor.RED + "Already out, or no room.");
            }
            case "kill" -> {
                Kind k = a.length > 1 ? Kind.of(a[1]) : null;
                for (Boss b : new ArrayList<>(live.values())) if (k == null || b.kind == k) leave(b, false);
                s.sendMessage(ChatColor.GREEN + "Done.");
            }
            case "item", "egg" -> {
                Kind k = a.length > 1 ? Kind.of(a[1]) : null;
                if (k == null || !(s instanceof Player p)) { s.sendMessage(ChatColor.RED + "/winterboss item <boss>"); return true; }
                give(p, summonItem(k));
            }
            default -> {
                s.sendMessage(ChatColor.AQUA + "Winter bosses (" + (season() ? "Christmas: on" : "Christmas: off") + "):");
                for (Kind k : Kind.values()) {
                    Boss b = live.get(k);
                    s.sendMessage(ChatColor.GRAY + " " + k.title + ": " + (b == null ? "not out" : Where.spot(b.body.getLocation()) + ", " + Math.round(b.body.getHealth() * BigHealth.scale(b.body)) + " hp, phase " + b.phase));
                }
            }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 1) return List.of("list", "summon", "kill", "item");
        if (a.length == 2) return Arrays.stream(Kind.values()).map(k -> k.id).toList();
        return null;
    }
}
