package net.faultlinesmp.items;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Bat;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The Vampire's jointed model (tools/vampire_models.py: torso, head, eyes, arms, legs, cape). Eight item displays follow the
 * invisible wither skeleton body, teleported to its feet with yaw 0; every pose is a transformation in the world's frame:
 * translation = R(yaw) * (root + joint chain), rotation = R(yaw) * joint * flip (item displays draw turned half way round).
 * Rig frame: x = its left, y = up, +z = its front. Hanging limbs swing forward with rotateX(-a), upright parts lean forward
 * with rotateX(+a), the cape lifts out behind with rotateX(+a).
 *
 * Every joint is a spring with its own stiffness and damping (legs planted, the body leads, arms and head arrive late and
 * overshoot, the cape trails far behind). Targets come from what the body is doing: an idle stance with uneven breathing and
 * idle beats (glances, a neck crack, claw flexing, sniffing the air, a cape flourish), a low hunting STALK at walking pace, a
 * full RUN (leaning, arms swept back, the cape streaming), a mid-air pose, a READY pose with claws cocked when its prey is
 * close, alternating two-armed CLAW STRIKES with a lunging step, slash arcs and blood, a HISS (thrown back, arms and cape wide,
 * snapping forward), flinches away from hits, rising out of a bat swarm (EMERGE), dissolving back into bats (TRANSFORM), and a
 * staged DEATH: thrown back, down onto its knees, a trembling claw raised at its killer, then it crumbles to ash and a last
 * burst of bats. Joints = JOINTS in the python tool.
 */
final class VampireRig {

    static final String TAG = "faultline_vampire_part";
    static final double[] J_HIP_L = {2.0, 15.0, 0.0}, J_HIP_R = {-2.0, 15.0, 0.0}, J_WAIST = {0.0, 15.0, 0.0},
            J_NECK = {0.0, 27.0, 0.0}, J_SH_L = {5.2, 26.0, 0.0}, J_SH_R = {-5.2, 26.0, 0.0}, J_CAPE = {0.0, 27.2, -3.0};
    static final float RIG = 1.05f;
    private static final float K = RIG / 16f; // blocks per model pixel

    static boolean available(FaultlineItems plugin) {
        return Boolean.TRUE.equals(plugin.packHas("assets/faultline/items/vampire/torso.json"));
    }

    /** One joint value on a spring: it chases its target, overshoots a little and settles. */
    private static final class S {
        double v, vel;
        final double k, d;
        S(double k, double d) { this.k = k; this.d = d; }
        void to(double target, double snap) {
            vel += (target - v) * Math.min(0.9, k * snap);
            vel *= 1 - d;
            v += vel;
            if (!Double.isFinite(v)) { v = target; vel = 0; }
        }
        void kick(double dv) { vel += dv; }
    }

    private final S rootY = new S(0.40, 0.45), rootF = new S(0.35, 0.45), rootX = new S(0.30, 0.45);
    private final S tP = new S(0.34, 0.40), tR = new S(0.30, 0.40), tT = new S(0.30, 0.40);
    private final S lLP = new S(0.55, 0.45), lRP = new S(0.55, 0.45), lLS = new S(0.40, 0.45), lRS = new S(0.40, 0.45);
    private final S aLP = new S(0.26, 0.33), aRP = new S(0.26, 0.33), aLO = new S(0.26, 0.33), aRO = new S(0.26, 0.33),
            aLT = new S(0.22, 0.35), aRT = new S(0.22, 0.35);
    private final S hY = new S(0.24, 0.40), hP = new S(0.22, 0.40), hR = new S(0.20, 0.38);
    private final S cL = new S(0.11, 0.17), cR = new S(0.10, 0.17), cW = new S(0.14, 0.22);
    private final S size = new S(0.30, 0.40);

    final LivingEntity body;
    private final List<ItemDisplay> all = new ArrayList<>();
    private final List<Bat> bats = new ArrayList<>();
    private final ItemDisplay torso, head, eyes, armL, armR, legL, legR, cape;
    private final Random random = new Random();

    private double lx, ly, lz, yaw, phase, amt, run, air, vy, ready;
    private int t;
    // actions, counted in updates (2 ticks)
    private int strike = -1, strikeSide = 1, hiss = -1, hurt = -1, beat = -1, beatKind, nextBeat = 60;
    private int emerge = -1, dying = -1, transform = -1, batsAt = -1;
    private double hurtSide;
    private boolean first = true;
    private Player lastTarget;

    VampireRig(LivingEntity body) { this(body, true); }

    /** @param fromBats true = it rises out of a bat swarm (fresh from bat form). */
    VampireRig(LivingEntity body, boolean fromBats) {
        this.body = body;
        Location at = body.getLocation();
        lx = at.getX(); ly = at.getY(); lz = at.getZ(); yaw = at.getYaw();
        torso = part("torso"); head = part("head"); eyes = part("eyes");
        eyes.setBrightness(new org.bukkit.entity.Display.Brightness(15, 15)); // the eyes shine in the dark
        armL = part("arm_l"); armR = part("arm_r");
        legL = part("leg_l"); legR = part("leg_r"); cape = part("cape");
        size.v = 1; cW.v = 1; tP.v = 0.14; cL.v = 0.1;
        if (fromBats) {
            emerge = 0;
            size.v = 0.25;
            rootY.v = -0.55; tP.v = 0.95; cW.v = 1.7; cL.v = 0.2;
            aLP.v = aRP.v = -0.4; aLO.v = aRO.v = 0.6;
        }
        pose(true);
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

    boolean dead() { return all.isEmpty() && bats.isEmpty(); }

    /** Its claws landed: the strike plays, alternating arms. */
    void lunge() {
        if (dying >= 0 || transform >= 0) return;
        strike = 0;
        strikeSide = -strikeSide;
    }

    /** It got hurt: a flinch away from the hit. */
    void hurt(Location from) {
        if (dying >= 0 || transform >= 0) return;
        hurt = 0;
        double side = 0;
        if (from != null && body.isValid() && from.getWorld() == body.getWorld()) {
            Vector to = from.toVector().subtract(body.getLocation().toVector());
            if (to.lengthSquared() > 1e-6) {
                double rel = Math.toRadians(wrap(Math.toDegrees(Math.atan2(-to.getX(), to.getZ())) - yaw));
                side = Math.sin(rel); // + = hit from its left
            }
        }
        hurtSide = side;
        tP.kick(-0.22); tR.kick(-0.16 * side); hP.kick(-0.25); hR.kick(-0.3 * side);
        aLO.kick(0.2); aRO.kick(0.2); cL.kick(0.15); rootF.kick(-0.08);
    }

    /** It turns back into bats: the cape spreads like wings, it shrinks into the swarm. Keep updating it until dead(). */
    void transform() {
        if (dying >= 0 || transform >= 0) return;
        transform = 0;
        strike = hiss = beat = emerge = -1;
    }

    /** Every 2 ticks while alive (and while dying / transforming). */
    void update(Player target) {
        if (dying >= 0) { deathStep(); return; }
        if (transform >= 0) { transformStep(); return; }
        if (!body.isValid()) { remove(); return; }
        t++;
        Location at = body.getLocation();
        double dx = at.getX() - lx, dz = at.getZ() - lz, dy = at.getY() - ly, moved = Math.sqrt(dx * dx + dz * dz);
        lx = at.getX(); ly = at.getY(); lz = at.getZ();
        if (moved > 3 || Math.abs(dy) > 3) { moved = 0; dy = 0; }               // a teleport, not a stride
        double speed = moved / 2;                                                    // blocks a tick
        amt += (Math.min(1, speed / 0.13) - amt) * 0.35;
        run += (clamp((speed - 0.11) / 0.09) - run) * 0.3;
        vy = dy / 2;
        boolean grounded = body.isOnGround() || Math.abs(vy) < 0.02;
        air += ((grounded ? 0 : 1) - air) * 0.35;
        phase += moved * (2.0 - 0.6 * run);                                          // a stalk takes long strides, a run quick ones
        double want = moved > 0.03 ? Math.toDegrees(Math.atan2(-dx, dz)) : at.getYaw();
        double turn = wrap(want - yaw) * 0.38;
        yaw += turn;

        double hy = 0, hp = 0, dist = 99;
        if (target != null && target.isValid() && target.getWorld().equals(at.getWorld())) {
            Location e = target.getEyeLocation();
            double ex = e.getX() - at.getX(), ez = e.getZ() - at.getZ(), ey = e.getY() - (at.getY() + 1.9);
            dist = Math.sqrt(ex * ex + ez * ez);
            hy = clampAbs(wrap(Math.toDegrees(Math.atan2(-ex, ez)) - yaw), 70);
            hp = clampAbs(-Math.atan2(ey, Math.max(0.5, dist)), 0.7);
            if (lastTarget != target && hiss < 0 && strike < 0 && emerge < 0) startHiss(); // a new prey: a hiss
            lastTarget = target;
            if (hiss < 0 && strike < 0 && random.nextInt(140) == 0) startHiss();
        } else lastTarget = null;
        ready += (((dist < 3.6 && strike < 0) ? 1 : 0) - ready) * 0.25;

        if (beat >= 0 && ++beat > 22) beat = -1;
        if (beat < 0 && amt < 0.15 && strike < 0 && hiss < 0 && emerge < 0 && ready < 0.3 && --nextBeat <= 0) {
            beat = 0; beatKind = random.nextInt(5); nextBeat = 50 + random.nextInt(70);
            if (beatKind == 1) at.getWorld().playSound(at, Sound.BLOCK_BONE_BLOCK_BREAK, 0.6f, 0.55f);
            if (beatKind == 3) at.getWorld().playSound(at, Sound.ENTITY_FOX_SNIFF, 0.8f, 0.6f);
            if (beatKind == 4) at.getWorld().playSound(at, Sound.ITEM_ARMOR_EQUIP_ELYTRA, 0.8f, 0.7f);
        }
        if (strike >= 0 && ++strike > 9) strike = -1;
        if (hiss >= 0 && ++hiss > 18) hiss = -1;
        if (hurt >= 0 && ++hurt > 5) hurt = -1;
        if (emerge >= 0 && ++emerge > 18) emerge = -1;

        targets(hy, hp, turn);
        effects(at);

        for (ItemDisplay d : all) if (d.isValid()) {
            Location to = at.clone(); to.setYaw(0); to.setPitch(0);
            d.teleport(to);
        }
        pose(first);
        first = false;
    }

    private void startHiss() {
        hiss = 0;
        Location at = body.getLocation();
        at.getWorld().playSound(at, Sound.ENTITY_CAT_HISS, 1.0f, 0.5f);
        at.getWorld().playSound(at, Sound.ENTITY_PHANTOM_AMBIENT, 0.6f, 0.5f);
    }

    /** Where every joint wants to be this update. */
    private void targets(double headYaw, double headPitch, double turn) {
        double s = Math.sin(phase), c = Math.cos(phase), a = amt, r = run;
        double stalk = a * (1 - r);
        double breath = Math.sin(t * 0.22) * 0.5 + Math.sin(t * 0.13 + 1.3) * 0.25;   // uneven breathing
        double snapArm = 1, snapTorso = 1;

        // ---- base: idle stance -> stalk -> run
        double rY = -0.05 - 0.13 * stalk - 0.06 * r - 0.05 * a * s * s + 0.012 * breath; // lowest at the footfalls
        double rF = 0, rX = 0.03 * a * c;
        double tp = 0.14 + 0.32 * stalk + 0.50 * r + 0.02 * breath;
        double tr = 0.05 * s * a + clampAbs(turn, 30) * 0.008;                       // leans into turns
        double tt = -0.10 * s * a;                                                   // shoulders counter the hips
        double llp = -0.8 * s * a * (1 + 0.25 * r), lrp = 0.8 * s * a * (1 + 0.25 * r);
        double lls = 0.10 * (1 - a), lrs = -0.10 * (1 - a);
        double alp = -0.15 - 0.55 * stalk + 0.65 * r + 0.55 * s * a * (0.4 + r);
        double arp = -0.15 - 0.55 * stalk + 0.65 * r - 0.55 * s * a * (0.4 + r);
        double alo = 0.10 + 0.25 * stalk + 0.02 * breath, aro = 0.10 + 0.25 * stalk + 0.02 * breath;
        double alt = -0.3 * (1 - r), art = -0.3 * (1 - r);
        double hy = headYaw, hp = headPitch * 0.8 - tp * 0.65, hr = 0;              // eyes stay on the prey as it leans
        double cl = 0.10 + 0.25 * stalk + 1.05 * r + 0.10 * Math.sin(t * 0.8) * (0.3 + a) + 0.05 * Math.sin(t * 1.9);
        double cr = 0.05 * Math.sin(t * 0.47) - clampAbs(turn, 30) * 0.01;
        double cw = 1.0 + 0.05 * Math.sin(t * 0.31) + 0.10 * r;
        double sz = 1;

        // ---- in the air: arms out, cape billowing up, a leg tucked
        if (air > 0.05) {
            double f = air;
            alo += 0.8 * f; aro += 0.8 * f; alp -= 0.4 * f; arp -= 0.4 * f;
            llp -= 0.45 * f; lrp += 0.1 * f;
            cl += (vy < 0 ? 1.4 : 0.6) * f; cw += 0.35 * f;
            tp -= 0.15 * f;
        }

        // ---- ready: its prey is close, claws cocked
        if (ready > 0.02 && strike < 0) {
            double f = ready;
            alp = lerp(alp, -1.25, f); arp = lerp(arp, -1.25, f);
            alo = lerp(alo, 0.75, f); aro = lerp(aro, 0.75, f);
            alt = lerp(alt, -0.7, f); art = lerp(art, -0.7, f);
            tp = lerp(tp, 0.38, f); rY -= 0.08 * f; cw += 0.25 * f;
            lls += 0.12 * f; lrs -= 0.12 * f;
            hp -= 0.1 * f;
        }

        // ---- idle beats
        if (beat >= 0) {
            double u = beat / 22.0, e = Math.sin(Math.PI * Math.min(1, u * 1.15));
            switch (beatKind) {
                case 0 -> hy += (beat < 11 ? 55 : -45) * e;                            // a glance one way, then the other
                case 1 -> { hr += 0.45 * e * (beat < 6 ? 1 : -0.6); hp += 0.15 * e; } // a neck crack
                case 2 -> { arp = lerp(arp, -1.7, e); aro = lerp(aro, 0.2, e);       // flexes its claws before its face
                    art = -1.2 * e + 0.25 * Math.sin(beat * 1.3) * e; hy = lerp(hy, 25, e); hp = lerp(hp, 0.25, e); }
                case 3 -> { hp -= 0.45 * e + 0.08 * Math.sin(beat * 1.6) * e; tp -= 0.06 * e; } // sniffs the air
                default -> { cw += 0.55 * e; cl += 0.7 * e * Math.sin(Math.PI * u);  // a cape flourish
                    alo += 0.5 * e; tt += 0.25 * e * Math.sin(Math.PI * 2 * u); }
            }
        }

        // ---- the hiss: thrown back, arms and cape wide, then snapping forward
        if (hiss >= 0) {
            double u = hiss / 18.0;
            double rear = u < 0.45 ? Math.sin(Math.PI * u / 0.9) : Math.max(0, 1 - (u - 0.45) / 0.55);
            double snap = u > 0.45 && u < 0.65 ? Math.sin(Math.PI * (u - 0.45) / 0.2) : 0;
            tp = lerp(tp, -0.25, rear) + 0.35 * snap;
            hp = lerp(hp, -0.7, rear) + 0.25 * snap;
            alp = lerp(alp, -1.0, rear); arp = lerp(arp, -1.0, rear);
            alo = lerp(alo, 1.35, rear); aro = lerp(aro, 1.35, rear);
            alt = lerp(alt, -0.9, rear); art = lerp(art, -0.9, rear);
            cw += 0.75 * rear; cl += 0.8 * rear;
            rY -= 0.06 * rear; rF += 0.12 * snap;
            hr += 0.06 * Math.sin(hiss * 2.3) * rear;                                  // shaking with it
        }

        // ---- the strike: a cocked claw rakes down across the body, the body lunges behind it
        if (strike >= 0) {
            int st = strike;
            double wind = st == 0 ? 1 : 0, slash = (st == 1 || st == 2) ? 1 : 0;
            double rec = st >= 3 ? Math.max(0, 1 - (st - 3) / 6.0) : 0;
            double sp = -2.7 * wind + 0.45 * slash + 0.2 * rec;
            double so = 0.65 * wind - 0.35 * slash - 0.1 * rec;
            double stw = -1.1 * wind + 0.6 * slash;
            double op = -0.9 * wind - 1.1 * slash - 0.6 * rec;                         // the other claw comes forward too
            double oo = 0.55;
            if (strikeSide > 0) { alp = sp; alo = so; alt = stw; arp = op; aro = oo; }
            else { arp = sp; aro = so; art = stw; alp = op; alo = oo; }
            tt = strikeSide * (0.35 * wind - 0.45 * slash - 0.15 * rec);
            tp = 0.22 * wind + 0.65 * slash + 0.35 * rec;
            rF = 0.42 * slash + 0.2 * rec;
            rY -= 0.12 * slash;
            hp += 0.25 * slash; hy *= 0.4;
            cl += 0.6 * slash + 0.3 * rec; cw += 0.3 * slash;
            llp = 0.45 * slash; lrp = -0.55 * slash;                                   // a lunging step
            if (strikeSide < 0) { double tmp = llp; llp = lrp; lrp = tmp; }
            snapArm = st <= 2 ? 2.4 : 1.2;
            snapTorso = st <= 2 ? 1.8 : 1;
        }

        // ---- hurt: the flinch was a kick on the springs; hold it a moment
        if (hurt >= 0) {
            double f = Math.max(0, 1 - hurt / 5.0);
            tp -= 0.2 * f; hr -= 0.25 * hurtSide * f; hp -= 0.15 * f;
        }

        // ---- rising out of the bats
        if (emerge >= 0) {
            double u = emerge / 18.0;
            double low = Math.max(0, 1 - u * 1.6);                                     // crouched, wrapped in its cape
            double open = u > 0.45 ? Math.sin(Math.PI * Math.min(1, (u - 0.45) / 0.55)) : 0; // then the cape is thrown open
            rY -= 0.55 * low; tp += 0.8 * low; hp += 0.5 * low;
            alp = lerp(alp, -0.5, low); arp = lerp(arp, -0.5, low); alo = lerp(alo, 0.55, low); aro = lerp(aro, 0.55, low);
            cw += 0.7 * low + 0.8 * open; cl += 0.15 * low + 1.0 * open;
            alo += 1.0 * open; aro += 1.0 * open; alp -= 0.6 * open; arp -= 0.6 * open; hp -= 0.45 * open;
            sz = Math.min(1, 0.25 + u * 2.2);
            if (emerge == 9) {
                Location at = body.getLocation();
                at.getWorld().playSound(at, Sound.ENTITY_PHANTOM_FLAP, 1f, 0.6f);
                at.getWorld().playSound(at, Sound.ENTITY_CAT_HISS, 1f, 0.45f);
            }
        }

        rootY.to(rY, snapTorso); rootF.to(rF, snapTorso); rootX.to(rX, 1);
        tP.to(tp, snapTorso); tR.to(tr, 1); tT.to(tt, snapTorso);
        lLP.to(llp, 1); lRP.to(lrp, 1); lLS.to(lls, 1); lRS.to(lrs, 1);
        aLP.to(alp, snapArm); aRP.to(arp, snapArm); aLO.to(alo, snapArm); aRO.to(aro, snapArm); aLT.to(alt, 1); aRT.to(art, 1);
        hY.to(hy, 1); hP.to(hp, 1); hR.to(hr, 1);
        cL.to(cl, 1); cR.to(cr, 1); cW.to(cw, 1);
        size.to(sz, 1.5);
    }

    /** Dust from its steps, glowing eye trails, claw slashes, blood. */
    private void effects(Location at) {
        World w = at.getWorld();
        if (run > 0.5 && t % 3 == 0) {
            Material under = at.clone().subtract(0, 0.5, 0).getBlock().getType();
            if (under.isSolid()) w.spawnParticle(Particle.BLOCK, at.clone().add(0, 0.1, 0), 3, 0.2, 0.05, 0.2, 0, under.createBlockData());
        }
        if ((run > 0.4 || strike >= 0 || ready > 0.6) && t % 2 == 0)
            w.spawnParticle(Particle.DUST, world(at, eyePoint()), 2, 0.05, 0.03, 0.05, 0, new Particle.DustOptions(Color.fromRGB(230, 20, 30), 0.6f));
        if (strike == 1 || strike == 2) {
            Location hand = world(at, handPoint(strikeSide > 0));
            w.spawnParticle(Particle.SWEEP_ATTACK, hand, 1, 0, 0, 0, 0);
            w.spawnParticle(Particle.DUST, hand, 10, 0.35, 0.25, 0.35, 0, new Particle.DustOptions(Color.fromRGB(140, 0, 10), 1.1f));
            if (strike == 1) w.playSound(hand, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 0.9f, 0.55f);
        }
        if (hiss >= 4 && hiss <= 9)
            w.spawnParticle(Particle.DUST, world(at, eyePoint()).add(0, -0.2, 0), 3, 0.15, 0.1, 0.15, 0, new Particle.DustOptions(Color.fromRGB(90, 0, 10), 0.8f));
        if (emerge >= 0 && emerge < 10)
            w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1, 0), 6, 0.4, 0.6, 0.4, 0.02);
    }

    // ---------- drawing ----------

    private Quaternionf R() { return new Quaternionf().rotateY((float) Math.toRadians(-yaw)); }
    private Quaternionf qTorso() { return new Quaternionf().rotateY((float) tT.v).rotateX((float) tP.v).rotateZ((float) tR.v); }
    private Quaternionf qHead(Quaternionf qT) {
        return new Quaternionf(qT).rotateY((float) -Math.toRadians(hY.v)).rotateX((float) hP.v).rotateZ((float) hR.v);
    }
    private Quaternionf qArm(Quaternionf qT, boolean left) {
        int side = left ? 1 : -1;
        S p = left ? aLP : aRP, o = left ? aLO : aRO, tw = left ? aLT : aRT;
        return new Quaternionf(qT).rotateZ((float) (side * o.v)).rotateX((float) p.v).rotateY((float) (side * tw.v));
    }
    private Vector3f root() { return new Vector3f((float) rootX.v, (float) rootY.v, (float) rootF.v); }
    private float sc() { return (float) Math.max(0.01, size.v); }

    /** A rig-frame point (blocks from the feet) -> the world. */
    private Location world(Location feet, Vector3f rig) {
        Vector3f p = R().transform(new Vector3f(rig));
        return new Location(feet.getWorld(), feet.getX() + p.x, feet.getY() + p.y, feet.getZ() + p.z);
    }
    private Vector3f waist() { return new Vector3f((float) J_WAIST[0], (float) J_WAIST[1], (float) J_WAIST[2]); }
    private Vector3f eyePoint() {
        Quaternionf qT = qTorso();
        Vector3f e = qHead(qT).transform(new Vector3f(0, 4.4f, 3.7f));
        return waist().add(chained(qT, J_NECK)).add(e).mul(K * sc()).add(root());
    }
    private Vector3f handPoint(boolean left) {
        Quaternionf qT = qTorso();
        Vector3f h = qArm(qT, left).transform(new Vector3f(0, -15f, 0.5f));
        return waist().add(chained(qT, left ? J_SH_L : J_SH_R)).add(h).mul(K * sc()).add(root());
    }

    private void pose(boolean instant) {
        Quaternionf R = R();
        Quaternionf qT = qTorso();
        float breathe = (float) (0.014 * Math.sin(t * 0.22));
        put(torso, R, J_WAIST, new Vector3f(), qT, new Vector3f(1, 1 + breathe, 1 + breathe * 0.6f), instant);
        put(legL, R, J_HIP_L, new Vector3f(), new Quaternionf().rotateZ((float) lLS.v).rotateX((float) lLP.v), null, instant);
        put(legR, R, J_HIP_R, new Vector3f(), new Quaternionf().rotateZ((float) lRS.v).rotateX((float) lRP.v), null, instant);
        put(armL, R, J_WAIST, chained(qT, J_SH_L), qArm(qT, true), null, instant);
        put(armR, R, J_WAIST, chained(qT, J_SH_R), qArm(qT, false), null, instant);
        Quaternionf qH = qHead(qT);
        put(head, R, J_WAIST, chained(qT, J_NECK), qH, null, instant);
        put(eyes, R, J_WAIST, chained(qT, J_NECK), qH, null, instant);
        Quaternionf qC = new Quaternionf(qT).rotateX((float) Math.max(-0.05, cL.v)).rotateZ((float) cR.v);
        float cw = (float) Math.max(0.6, cW.v);
        put(cape, R, J_WAIST, chained(qT, J_CAPE), qC, new Vector3f(cw, 1 + 0.08f * (cw - 1), 1), instant);
    }

    /** A child joint's offset from the waist, turned with the torso (model px). */
    private static Vector3f chained(Quaternionf qT, double[] j) {
        Vector3f v = new Vector3f((float) (j[0] - J_WAIST[0]), (float) (j[1] - J_WAIST[1]), (float) (j[2] - J_WAIST[2]));
        return qT.transform(v);
    }

    private void put(ItemDisplay d, Quaternionf R, double[] base, Vector3f off, Quaternionf q, Vector3f scale, boolean instant) {
        if (d == null || !d.isValid()) return;
        float sc = sc();
        Vector3f p = new Vector3f((float) base[0] + off.x, (float) base[1] + off.y, (float) base[2] + off.z).mul(K * sc).add(root());
        R.transform(p);
        if (!Float.isFinite(p.x) || !Float.isFinite(p.y) || !Float.isFinite(p.z)) return;
        Quaternionf rot = new Quaternionf(R).mul(q).rotateY((float) Math.PI);
        Vector3f size3 = (scale == null ? new Vector3f(1, 1, 1) : new Vector3f(scale)).mul(RIG * sc);
        d.setInterpolationDelay(0);
        d.setInterpolationDuration(instant ? 0 : 2);
        d.setTransformation(new Transformation(p, rot, size3, new Quaternionf()));
    }

    // ---------- the end ----------

    /** Death: thrown back, down onto its knees, a claw reaching for its killer, then ash and a last burst of bats. */
    void die() {
        if (dying >= 0) return;
        dying = 0;
        strike = hiss = beat = emerge = transform = -1;
        if (body.isValid()) {
            Location at = body.getLocation();
            at.getWorld().playSound(at, Sound.ENTITY_PHANTOM_DEATH, 1f, 0.55f);
            at.getWorld().playSound(at, Sound.ENTITY_CAT_HISS, 1f, 0.4f);
        }
    }

    private static final int DEATH_LEN = 52;

    private void deathStep() {
        dying++;
        cleanBats();
        if (all.isEmpty() || !all.get(0).isValid()) {               // the ash is gone, the bats may still be flying off
            for (ItemDisplay x : all) if (x.isValid()) x.remove();
            all.clear();
            if (batsAt < 0 || dying > DEATH_LEN + 40) remove();
            return;
        }
        Location at = all.get(0).getLocation();
        World w = at.getWorld();
        int d = dying;
        double rY, tp, tt = 0, hp, hr = 0, alp, arp, alo, aro, llp, lrp, cl, cw, sz = 1;
        if (d <= 6) {                                                     // the killing blow: thrown back, arms flung out
            double f = d / 6.0;
            rY = -0.05; tp = -0.45 * f; hp = -0.6 * f; hr = 0.2 * f;
            alp = -0.6; arp = -0.4; alo = 1.1; aro = 1.3;
            llp = 0.35 * f; lrp = -0.2 * f; cl = 0.9; cw = 1.3;
            w.spawnParticle(Particle.DUST, at.clone().add(0, 1.3, 0), 8, 0.3, 0.3, 0.3, 0, new Particle.DustOptions(Color.fromRGB(130, 0, 10), 1.2f));
        } else if (d <= 14) {                                             // down onto its knees
            double f = ease((d - 6) / 8.0);
            rY = -0.05 - 0.52 * f; tp = lerp(-0.45, 0.55, f); hp = lerp(-0.6, 0.6, f);
            alp = lerp(-0.6, -0.35, f); arp = lerp(-0.4, -0.3, f); alo = lerp(1.1, 0.25, f); aro = lerp(1.3, 0.25, f);
            llp = lerp(0.35, -1.15, f); lrp = lerp(-0.2, 1.1, f);
            cl = lerp(0.9, 0.05, f); cw = lerp(1.3, 1.05, f);
            if (d == 14) {
                w.playSound(at, Sound.BLOCK_BONE_BLOCK_BREAK, 1f, 0.5f);
                w.spawnParticle(Particle.POOF, at.clone().add(0, 0.1, 0), 10, 0.4, 0.05, 0.4, 0.02);
            }
        } else if (d <= 26) {                                             // one claw raised at its killer, trembling
            double f = (d - 14) / 12.0, tremble = 0.06 * Math.sin(d * 2.7);
            rY = -0.57; tp = 0.55 - 0.25 * Math.sin(Math.PI * f); hp = 0.6 - 0.9 * Math.sin(Math.PI * f) + tremble;
            alp = -0.35; alo = 0.2;
            arp = -0.3 - 2.2 * Math.sin(Math.PI * Math.min(1, f * 1.3)) + tremble; aro = 0.3 + tremble;
            llp = -1.15; lrp = 1.1; cl = 0.05; cw = 1.05; hr = 0.15 * Math.sin(d * 0.9);
            if (d == 20) w.playSound(at, Sound.ENTITY_VEX_DEATH, 0.8f, 0.5f);
        } else {                                                          // it crumbles to ash
            double f = Math.min(1, (d - 26) / 20.0);
            rY = -0.57 - 0.25 * f; tp = 0.55 + 0.35 * f; hp = 0.7; tt = 0.1;
            alp = lerp(-0.35, 0.1, f); arp = lerp(-0.3, 0.1, f); alo = 0.2; aro = 0.2;
            llp = -1.15; lrp = 1.1; cl = 0; cw = 1;
            sz = Math.max(0.0, 1 - f * f);
            w.spawnParticle(Particle.DUST, at.clone().add(0, 0.6 + 0.8 * f, 0), 14, 0.35, 0.45, 0.35, 0, new Particle.DustOptions(Color.fromRGB(60, 56, 60), 1.4f));
            w.spawnParticle(Particle.ASH, at.clone().add(0, 1, 0), 10, 0.4, 0.6, 0.4, 0);
            if (d % 3 == 0) w.spawnParticle(Particle.DUST, at.clone().add(0, 1.4, 0), 4, 0.2, 0.2, 0.2, 0, new Particle.DustOptions(Color.fromRGB(220, 20, 30), 0.7f));
            if (d == 27) w.playSound(at, Sound.BLOCK_SAND_BREAK, 1f, 0.5f);
            if (d == 40) burstOfBats(at.clone().add(0, 1, 0), 5);
        }
        drive(rY, tp, tt, hp, hr, alp, arp, alo, aro, llp, lrp, cl, cw, sz);
        pose(false);
        if (d > DEATH_LEN) { for (ItemDisplay x : all) if (x.isValid()) x.remove(); all.clear(); }
    }

    private static final int TRANSFORM_LEN = 12;

    /** Into bats: crouch, the cape spreads like wings, it shrinks away into the swarm. */
    private void transformStep() {
        transform++;
        if (all.isEmpty() || !all.get(0).isValid()) { remove(); return; }
        Location at = all.get(0).getLocation();
        double f = transform / (double) TRANSFORM_LEN;
        double crouch = Math.sin(Math.PI * Math.min(1, f * 1.6));
        drive(-0.35 * crouch, 0.5 * crouch, 0, -0.5 * f, 0, -1.6 * f, -1.6 * f, 1.0 * f, 1.0 * f, -0.4 * crouch, 0.3 * crouch,
                1.2 * f, 1.0 + 0.9 * f, f < 0.4 ? 1 : Math.max(0, 1 - (f - 0.4) / 0.6));
        World w = at.getWorld();
        w.spawnParticle(Particle.LARGE_SMOKE, at.clone().add(0, 1, 0), 8, 0.4, 0.6, 0.4, 0.03);
        w.spawnParticle(Particle.DUST, at.clone().add(0, 1.2, 0), 6, 0.4, 0.5, 0.4, 0, new Particle.DustOptions(Color.fromRGB(40, 0, 10), 1.3f));
        if (transform == 2) w.playSound(at, Sound.ENTITY_PHANTOM_FLAP, 1f, 0.7f);
        pose(false);
        if (transform > TRANSFORM_LEN) remove();
    }

    private void drive(double rY, double tp, double tt, double hp, double hr, double alp, double arp, double alo, double aro,
                       double llp, double lrp, double cl, double cw, double sz) {
        rootY.to(rY, 1); rootF.to(0, 1); rootX.to(0, 1);
        tP.to(tp, 1); tR.to(0, 1); tT.to(tt, 1);
        lLP.to(llp, 1.2); lRP.to(lrp, 1.2); lLS.to(0, 1); lRS.to(0, 1);
        aLP.to(alp, 1); aRP.to(arp, 1); aLO.to(alo, 1); aRO.to(aro, 1); aLT.to(-0.5, 1); aRT.to(-0.5, 1);
        hY.to(hY.v * 0.8, 1); hP.to(hp, 1); hR.to(hr, 1);
        cL.to(cl, 1); cR.to(0, 1); cW.to(cw, 1);
        size.to(sz, 1.6);
    }

    /** A few real bats that flutter off and are gone a few seconds later. */
    private void burstOfBats(Location at, int n) {
        World w = at.getWorld();
        w.playSound(at, Sound.ENTITY_BAT_TAKEOFF, 1f, 0.6f);
        for (int i = 0; i < n; i++) {
            if (!(w.spawnEntity(at, EntityType.BAT, false) instanceof Bat bat)) continue;
            bat.setPersistent(false);
            bat.setInvulnerable(true);
            bat.setSilent(true);
            bat.addScoreboardTag(TAG);
            bat.setAwake(true);
            bats.add(bat);
        }
        batsAt = dying;
    }

    private void cleanBats() {
        if (batsAt >= 0 && dying - batsAt > 25) {
            for (Bat b : bats) if (b.isValid()) {
                b.getWorld().spawnParticle(Particle.SMOKE, b.getLocation(), 4, 0.1, 0.1, 0.1, 0.01);
                b.remove();
            }
            bats.clear();
            batsAt = -1;
        }
    }

    void remove() {
        for (ItemDisplay d : all) if (d.isValid()) d.remove();
        all.clear();
        for (Bat b : bats) if (b.isValid()) b.remove();
        bats.clear();
    }

    // ---------- maths ----------

    private static double wrap(double a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }
    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    private static double clampAbs(double v, double m) { return Math.max(-m, Math.min(m, v)); }
    private static double lerp(double a, double b, double f) { return a + (b - a) * f; }
    private static double ease(double f) { return f * f * (3 - 2 * f); }
}
