package net.faultlinesmp.items;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Items 2.0: the Vampire's jointed model (tools/vampire_models.py: torso, head, arms, legs, cape). Seven item displays follow
 * the (invisible) wither skeleton body, teleported to its feet with yaw 0; every pose is a transformation in the world's frame:
 * translation = R(yaw) * joint chain, rotation = R(yaw) * joint * flip (item displays draw turned half way round).
 * It walks (legs and arms swing with the distance it covers), leans into a run, its cape streams out behind it, breathes,
 * turns its head to its prey, hisses now and then, lunges claws-first when it strikes, and at death crumples into ash.
 * Joints = JOINTS in the python tool (model px from the feet).
 */
final class VampireRig {

    static final String TAG = "faultline_vampire_part";
    static final double[] J_HIP_L = {2.0, 15.0, 0.0}, J_HIP_R = {-2.0, 15.0, 0.0}, J_WAIST = {0.0, 15.0, 0.0},
            J_NECK = {0.0, 27.0, 0.0}, J_SH_L = {5.2, 26.0, 0.0}, J_SH_R = {-5.2, 26.0, 0.0}, J_CAPE = {0.0, 27.2, -3.0};
    static final float RIG = 1.05f;

    static boolean available(FaultlineItems plugin) {
        return Boolean.TRUE.equals(plugin.packHas("assets/faultline/items/vampire/torso.json"));
    }

    final LivingEntity body;
    private final List<ItemDisplay> all = new ArrayList<>();
    private final ItemDisplay torso, head, eyes, armL, armR, legL, legR, cape;
    private double lx, lz, yaw, phase, amt, capeLift = 0.15, lunge, hiss, headYaw;
    private int t, dying = -1;
    private boolean first = true;
    private final java.util.Random random = new java.util.Random();

    VampireRig(LivingEntity body) {
        this.body = body;
        Location at = body.getLocation();
        lx = at.getX(); lz = at.getZ(); yaw = at.getYaw();
        torso = part("torso"); head = part("head"); eyes = part("eyes");
        eyes.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); // the eyes shine in the dark
        armL = part("arm_l"); armR = part("arm_r");
        legL = part("leg_l"); legR = part("leg_r"); cape = part("cape");
        pose(false);
    }

    private ItemDisplay part(String name) {
        Location base = body.getLocation().clone();
        base.setYaw(0); base.setPitch(0);
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setItemModel(new NamespacedKey("faultline", "vampire/" + name));
        it.setItemMeta(m);
        ItemDisplay d = base.getWorld().spawn(base, ItemDisplay.class, x -> {
            x.setPersistent(false);
            x.addScoreboardTag(TAG);
            x.addScoreboardTag("faultline_no_bedrock_fx");
            x.setItemStack(it);
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            x.setViewRange(1.0f);
            x.setTeleportDuration(2);
            x.setInterpolationDuration(2);
            x.setShadowRadius(0f);
        });
        all.add(d);
        return d;
    }

    boolean dead() { return dying > 14 || all.isEmpty(); }

    void lunge() { lunge = 1; }

    /** Every 2 ticks while alive. */
    void update(Player target) {
        if (dying >= 0) { deathStep(); return; }
        if (!body.isValid()) { remove(); return; }
        t++;
        Location at = body.getLocation();
        double dx = at.getX() - lx, dz = at.getZ() - lz, moved = Math.sqrt(dx * dx + dz * dz);
        lx = at.getX(); lz = at.getZ();
        if (moved > 3) moved = 0;                                                   // a teleport, not a stride
        double speed = moved / 2;                                                    // blocks a tick
        amt += (Math.min(1, speed / 0.2) - amt) * 0.35;
        phase += moved * 2.1;
        double want = moved > 0.02 ? Math.toDegrees(Math.atan2(-dx, dz)) : at.getYaw();
        yaw += wrap(want - yaw) * 0.4;
        double hy = 0;
        if (target != null && target.getWorld().equals(at.getWorld())) {
            Location e = target.getEyeLocation();
            hy = Math.max(-65, Math.min(65, wrap(Math.toDegrees(Math.atan2(-(e.getX() - at.getX()), e.getZ() - at.getZ())) - yaw)));
            if (hiss <= 0 && random.nextInt(90) == 0) {
                hiss = 1;
                at.getWorld().playSound(at, org.bukkit.Sound.ENTITY_CAT_HISS, 0.9f, 0.55f);
            }
        }
        headYaw += (hy - headYaw) * 0.35;
        double flutter = 0.08 * Math.sin(t * 0.9) + 0.05 * Math.sin(t * 1.7);
        capeLift += ((0.12 + amt * 0.85 + flutter * (0.4 + amt)) - capeLift) * 0.3;
        lunge = Math.max(0, lunge - 0.12);
        hiss = Math.max(0, hiss - 0.06);
        for (ItemDisplay d : all) if (d.isValid()) {
            Location to = at.clone(); to.setYaw(0); to.setPitch(0);
            d.teleport(to);
        }
        pose(first);
        first = false;
    }

    private static double wrap(double a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }

    private void pose(boolean instant) {
        Quaternionf R = new Quaternionf().rotateY((float) Math.toRadians(-yaw));
        float k = RIG / 16f;
        float s = (float) Math.sin(phase), a = (float) amt;
        float breathe = (float) (0.012 * Math.sin(t * 0.25));
        float strike = (float) Math.sin(Math.min(1, lunge) * Math.PI);                // 0 -> 1 -> 0 over the lunge
        // torso: lean into the run and the strike, a little sway with the stride
        Quaternionf qT = new Quaternionf().rotateX(0.10f * a + 0.38f * strike - 0.10f * (float) hiss).rotateZ(0.05f * s * a);
        put(torso, R, J_WAIST, new Vector3f(), qT, k, new Vector3f(RIG, RIG * (1 + breathe), RIG), instant);
        put(legL, R, J_HIP_L, new Vector3f(), new Quaternionf().rotateX(-0.75f * s * a), k, null, instant);
        put(legR, R, J_HIP_R, new Vector3f(), new Quaternionf().rotateX(0.75f * s * a), k, null, instant);
        // children of the torso
        for (int side = -1; side <= 1; side += 2) {
            double[] j = side > 0 ? J_SH_L : J_SH_R;
            float swing = 0.6f * s * a * side;                                       // arms swing against the legs
            float reach = -0.18f - 1.55f * strike - 0.3f * (float) hiss;              // claws forward
            float out = side * (0.08f + 0.35f * strike + 0.12f * (float) hiss);
            Quaternionf q = new Quaternionf(qT).rotateX(swing + reach).rotateZ(out);
            put(side > 0 ? armL : armR, R, J_WAIST, chained(qT, j), q, k, null, instant);
        }
        Quaternionf qH = new Quaternionf(qT).rotateY((float) -Math.toRadians(headYaw)).rotateX(-0.45f * (float) hiss - 0.1f * strike);
        put(head, R, J_WAIST, chained(qT, J_NECK), qH, k, null, instant);
        put(eyes, R, J_WAIST, chained(qT, J_NECK), qH, k, null, instant);
        Quaternionf qC = new Quaternionf(qT).rotateX((float) capeLift + 0.4f * strike).rotateZ((float) (0.04 * Math.sin(t * 0.6)));
        put(cape, R, J_WAIST, chained(qT, J_CAPE), qC, k, null, instant);
    }

    /** A child joint's offset from the waist, turned with the torso (model px). */
    private static Vector3f chained(Quaternionf qT, double[] j) {
        Vector3f v = new Vector3f((float) (j[0] - J_WAIST[0]), (float) (j[1] - J_WAIST[1]), (float) (j[2] - J_WAIST[2]));
        return qT.transform(v);
    }

    private void put(ItemDisplay d, Quaternionf R, double[] base, Vector3f off, Quaternionf q, float k, Vector3f scale, boolean instant) {
        if (d == null || !d.isValid()) return;
        Vector3f p = new Vector3f((float) base[0] + off.x, (float) base[1] + off.y, (float) base[2] + off.z).mul(k * shrink());
        p.y -= sink();
        R.transform(p);
        Quaternionf rot = new Quaternionf(R).mul(q).rotateY((float) Math.PI);
        float sc = shrink();
        Vector3f size = scale == null ? new Vector3f(RIG * sc, RIG * sc, RIG * sc) : scale.mul(sc);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(instant ? 0 : 2);
        d.setTransformation(new Transformation(p, rot, size, new Quaternionf()));
    }

    private float shrink() { return dying < 0 ? 1f : Math.max(0.02f, 1f - dying / 14f); }
    private float sink() { return dying < 0 ? 0f : dying * 0.03f; }

    /** It crumples and turns to ash where it fell. */
    void die() {
        if (dying >= 0) return;
        dying = 0;
        lunge = 0; hiss = 1;
    }

    private void deathStep() {
        dying++;
        if (!all.isEmpty() && all.get(0).isValid()) {
            Location at = all.get(0).getLocation();
            at.getWorld().spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1.0 - dying * 0.05, 0), 6, 0.3, 0.5, 0.3, 0.01);
            at.getWorld().spawnParticle(Particle.DUST, at.clone().add(0, 0.8, 0), 6, 0.35, 0.6, 0.35, 0,
                    new Particle.DustOptions(Color.fromRGB(70, 66, 70), 1.3f));
            if (dying == 1) at.getWorld().playSound(at, org.bukkit.Sound.ENTITY_PHANTOM_DEATH, 1f, 0.6f);
        }
        pose(false);
        if (dying > 14) remove();
    }

    void remove() {
        for (ItemDisplay d : all) if (d.isValid()) d.remove();
        all.clear();
    }
}
