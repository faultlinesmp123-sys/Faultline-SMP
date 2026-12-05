package net.faultlinesmp.bosses;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Random;

/**
 * A Vulture / Snow Owl / Cinder Wraith drawn as a JOINTED RIG (2.0 overhaul; models from tools/bird_models.py, one item model
 * per part, each modelled round its own joint): body, head on the neck, a two-piece wing each side (arm + hand with the
 * primaries), the tail, the legs. All 8 displays stand on the (invisible) phantom's spot and are posed by matrix.
 *
 * Motion (eased, nothing snaps): SOARING on spread wings with a slight V, the primary tips flexing, looking down at the
 * ground; FLAPPING when it climbs or is slow (a fast downstroke, a slower upstroke with the hand folding back); a few
 * flaps every few seconds while soaring; BANKING into turns; DIVING with the wings swept back; at the bottom of a swoop it
 * FLARES (wings forward and up, tail fanned down) with the TALONS out; the head stays level and turns to its target; a
 * hit = a flinch; death = it folds and tumbles out of the sky, then bursts into feathers (or ash).
 */
final class BirdRig {

    /** Joints in rig px (the body joint = the phantom's spot); must match tools/bird_models.py JOINTS. */
    record Species(String id, float[] shoulder, float wrist, float[] neck, float[] tail, float[] hip, float beat, float span, Material burst) {}

    static final Species VULTURE = new Species("vulture", new float[]{2.6f, 1.2f, 1.4f}, 9.5f, new float[]{0, 1.4f, 4.4f},
            new float[]{0, 0.4f, -5.2f}, new float[]{0, -2.1f, -0.6f}, 0.42f, 1.0f, Material.BROWN_WOOL);
    static final Species OWL = new Species("snow_owl", new float[]{3.0f, 1.4f, 0.8f}, 7.0f, new float[]{0, 2.4f, 2.4f},
            new float[]{0, 0.2f, -4.2f}, new float[]{0, -2.6f, -0.2f}, 0.62f, 0.8f, Material.WHITE_WOOL);
    static final Species WRAITH = new Species("cinder_wraith", new float[]{2.4f, 1.2f, 1.4f}, 9.0f, new float[]{0, 1.3f, 4.4f},
            new float[]{0, 0.4f, -5.0f}, new float[]{0, -2.0f, -0.6f}, 0.5f, 1.0f, Material.BLACKSTONE);

    static Species of(String name) {
        if ("Snow Owl".equals(name)) return OWL;
        if ("Cinder Wraith".equals(name)) return WRAITH;
        return VULTURE;
    }

    private static final String[] PARTS = {"body", "head", "tail", "legs", "wing_in_l", "wing_out_l", "wing_in_r", "wing_out_r"};
    private static final float PX = 1f / 16f;

    final LivingEntity body;
    final Species sp;
    final float scale;
    private final FaultlineBosses plugin;
    private final ItemDisplay[] d = new ItemDisplay[PARTS.length];
    private final Random rnd;

    // motion state
    private Location last;
    private Vector vel = new Vector();
    private float yaw, pitch, roll, yawRate;
    private float phase, flap, dive, flare, hurt, headYaw, headPitch, lookDown, soarFlaps;
    private int age, nextBurst, dying = -1;
    private Vector fall = new Vector();
    private float tumble;

    BirdRig(FaultlineBosses plugin, LivingEntity body, Species sp, float scale) {
        this.plugin = plugin;
        this.body = body;
        this.sp = sp;
        this.scale = scale;
        this.rnd = new Random(body.getUniqueId().getLeastSignificantBits());
        Location at = body.getLocation();
        yaw = at.getYaw();
        last = at.clone();
        phase = rnd.nextFloat() * 6.28f;
        nextBurst = 40 + rnd.nextInt(80);
        at.setYaw(0); at.setPitch(0);
        for (int i = 0; i < PARTS.length; i++) {
            ItemDisplay x = plugin.spawnDisplay(at, "bird/" + sp.id + "_" + PARTS[i], 1f, 2, Display.Billboard.FIXED);
            x.setViewRange(2f);
            x.setDisplayWidth(4f * scale);
            x.setDisplayHeight(3f * scale);
            if (sp == WRAITH) x.setBrightness(new Display.Brightness(15, 15));
            d[i] = x;
        }
        pose(true);
    }

    /** The body display (the Bedrock stand-in follows it). */
    ItemDisplay main() { return d[0]; }

    boolean valid() { for (ItemDisplay x : d) if (x == null || !x.isValid()) return false; return true; }

    void remove() { for (ItemDisplay x : d) if (x != null && x.isValid()) x.remove(); }

    void hit() { hurt = 1f; }

    boolean dying() { return dying >= 0; }

    /** The body died: fold up and fall. Returns false when the fall is over (remove it). */
    void die() {
        if (dying >= 0) return;
        dying = 0;
        fall = vel.clone().multiply(0.6);
        tumble = (rnd.nextBoolean() ? 1 : -1) * (0.25f + rnd.nextFloat() * 0.15f);
        last = body.getLocation();
    }

    /** Every tick. False = it's done (removed). */
    boolean tick() {
        age++;
        if (!valid()) { remove(); return false; }
        if (dying >= 0) return dyingTick();
        Location at = body.getLocation();
        Vector move = at.toVector().subtract(last.toVector());
        if (!at.getWorld().equals(last.getWorld()) || move.lengthSquared() > 36) move = new Vector();
        last = at.clone();
        vel.multiply(0.6).add(move.multiply(0.4));
        double hs = Math.hypot(vel.getX(), vel.getZ());
        double speed = vel.length();

        // heading from where it really flies (a phantom's own yaw is unreliable), eased
        float wantYaw = hs > 0.02 ? (float) Math.toDegrees(Math.atan2(-vel.getX(), vel.getZ())) : yaw;
        float dy = wrap(wantYaw - yaw);
        float turn = clamp(dy * 0.22f, -9f, 9f);
        yaw = wrap(yaw + turn);
        yawRate += (turn - yawRate) * 0.25f;
        float wantPitch = speed > 0.03 ? (float) Math.toDegrees(-Math.atan2(vel.getY(), Math.max(hs, 0.05))) : 0f;
        pitch += (clamp(wantPitch, -40f, 65f) - pitch) * 0.15f;
        roll += (clamp(yawRate * 5.5f, -45f, 45f) - roll) * 0.12f; // bank INTO the turn

        Entity target = body instanceof org.bukkit.entity.Mob m ? m.getTarget() : null;
        double tDist = target == null || !target.getWorld().equals(at.getWorld()) ? 99 : target.getLocation().distance(at);
        boolean diving = vel.getY() < -0.22 && speed > 0.35;
        boolean striking = diving && tDist < 7 || tDist < 2.6;
        dive += ((diving && !striking ? 1f : 0f) - dive) * 0.12f;
        flare += ((striking ? 1f : 0f) - flare) * 0.25f;

        // flapping: climbing, slow, or a few beats now and then while soaring
        if (--nextBurst <= 0) { soarFlaps = 2 + rnd.nextInt(3); nextBurst = 60 + rnd.nextInt(120); }
        boolean wantFlap = vel.getY() > 0.04 || speed < 0.22 || soarFlaps > 0 || flare > 0.5;
        flap += ((wantFlap && dive < 0.5 ? 1f : 0f) - flap) * 0.1f;
        float rate = sp.beat * (0.55f + 0.45f * flap) * (flare > 0.5 ? 1.4f : 1f);
        float before = phase;
        phase += rate;
        if (phase > 6.2832f) {
            phase -= 6.2832f;
            if (soarFlaps > 0) soarFlaps--;
            if (flap > 0.4) flapSound(at);
        }
        if (Math.sin(before) > 0 && Math.sin(phase) <= 0 && flap > 0.5 && age % 2 == 0) // the top of each beat: a puff of feathers / embers
            at.getWorld().spawnParticle(sp == WRAITH ? Particle.SMALL_FLAME : Particle.WHITE_ASH, at, 2, 0.6 * scale, 0.1, 0.6 * scale, 0.01);

        // the head: level-ish against the body's pitch, toward the target, scanning the ground while it soars
        lookDown += ((target == null ? 22f : 0f) - lookDown) * 0.05f;
        float hy = 0, hp = lookDown - pitch * 0.7f;
        if (target != null && tDist < 40) {
            Vector to = target.getLocation().add(0, 1, 0).toVector().subtract(at.toVector());
            hy = clamp(wrap((float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ())) - yaw), -70f, 70f);
            hp = clamp((float) Math.toDegrees(-Math.atan2(to.getY(), Math.hypot(to.getX(), to.getZ()))) - pitch, -40f, 70f);
        } else hy = (float) Math.sin(age * 0.031 + phase * 0.05) * 35f;
        headYaw += (hy - headYaw) * 0.18f;
        headPitch += (hp - headPitch) * 0.18f;
        hurt *= 0.84f;

        if (sp == WRAITH && age % 3 == 0) at.getWorld().spawnParticle(Particle.SMOKE, at, 1, 0.3, 0.2, 0.3, 0.01);
        if (age % gap(at) == 0) pose(false);
        return true;
    }

    private boolean dyingTick() {
        dying++;
        Location at = last.clone();
        fall.multiply(0.92).add(new Vector(0, -0.05, 0));
        Location next = at.clone().add(fall);
        boolean ground = next.getBlock().getType().isSolid() || dying > 70 || next.getY() <= next.getWorld().getMinHeight();
        if (!ground) last = next;
        pitch += (55f - pitch) * 0.08f;
        roll += tumble * 57.3f * (ground ? 0.1f : 1f);
        flap = 0; dive = Math.min(1f, dive + 0.05f); flare = 0;
        phase += 0.25f; // weak twitches
        headPitch += (60f - headPitch) * 0.1f;
        pose(true);
        if (ground) {
            World w = at.getWorld();
            Location c = last.clone().add(0, 0.4, 0);
            w.spawnParticle(Particle.BLOCK, c, 40, 0.5 * scale, 0.3, 0.5 * scale, 0.1, sp.burst.createBlockData());
            if (sp == WRAITH) { w.spawnParticle(Particle.LAVA, c, 8, 0.4, 0.2, 0.4, 0); w.spawnParticle(Particle.LARGE_SMOKE, c, 20, 0.5, 0.4, 0.5, 0.03); }
            else w.spawnParticle(Particle.WHITE_ASH, c, 30, 0.8, 0.5, 0.8, 0.02);
            w.playSound(c, sp == WRAITH ? Sound.BLOCK_FIRE_EXTINGUISH : Sound.ENTITY_PARROT_HURT, 0.8f, 0.6f);
            remove();
            return false;
        }
        return true;
    }

    private void flapSound(Location at) {
        at.getWorld().playSound(at, sp == OWL ? Sound.ENTITY_PARROT_FLY : Sound.ENTITY_PHANTOM_FLAP, sp == OWL ? 0.35f : 0.55f, sp == OWL ? 1.3f : 0.75f);
    }

    /** Poses every 2 ticks close up, less often further out (each display is a packet to everyone watching). */
    private int gap(Location at) {
        double best = 1e9;
        for (Player p : at.getWorld().getPlayers()) best = Math.min(best, p.getLocation().distanceSquared(at));
        return best < 48 * 48 ? 2 : best < 96 * 96 ? 5 : 20;
    }

    // ------------------------------------------------------------------ the pose

    private void pose(boolean force) {
        int g = force ? 2 : gap(last);
        float s = scale * PX;
        Location at = last.clone();
        at.setYaw(0); at.setPitch(0);

        // the wing beat, shaped: a quick downstroke, a slower upstroke (sin bent toward the down half)
        float sn = (float) Math.sin(phase + 0.35 * Math.sin(phase));
        float up = Math.max(0, (float) Math.cos(phase));              // how far into the upstroke
        float beat = flap * sn;
        float tipFlex = (float) Math.sin(age * 0.13) * 0.06f;

        float elev = lerp(0.16f + tipFlex, beat * 0.95f, flap);       // shoulder: tip up (+) / down
        float sweep = 0;                                              // + forward / - back
        float twist = -0.08f;
        float hElev = lerp(0.1f + tipFlex * 2, -up * 0.45f * flap + beat * 0.25f, flap); // the hand bends
        float hSweep = -up * 0.55f * flap;                            // and folds back on the upstroke
        // the dive tucks, the flare opens forward and high
        elev = lerp(elev, 0.35f, dive); sweep = lerp(sweep, -0.95f, dive); hElev = lerp(hElev, -0.25f, dive); hSweep = lerp(hSweep, -1.25f, dive);
        elev = lerp(elev, 0.95f + sn * 0.25f, flare); sweep = lerp(sweep, 0.45f, flare); twist = lerp(twist, 0.5f, flare); hSweep = lerp(hSweep, 0.25f, flare);
        elev += hurt * 0.6f; hElev += hurt * 0.4f;

        float bob = -beat * 0.6f;                                     // the body rises on each downstroke
        Quaternionf root = new Quaternionf()
                .rotateY((float) Math.toRadians(-yaw))
                .rotateX((float) Math.toRadians(pitch + hurt * 12))
                .rotateZ((float) Math.toRadians(roll + hurt * 15 * (float) Math.sin(age)));
        Matrix4f base = new Matrix4f().rotate(root).translate(0, bob * s, 0);

        set(0, new Matrix4f(base), s, g);
        // head
        Matrix4f head = new Matrix4f(base).translate(v(sp.neck, s))
                .rotateY((float) Math.toRadians(-headYaw)).rotateX((float) Math.toRadians(headPitch * 0.8f));
        set(1, head, s, g);
        // tail: lifts in a climb, dips and fans in the flare, rudders into turns
        Matrix4f tail = new Matrix4f(base).translate(v(sp.tail, s))
                .rotateX((float) Math.toRadians(-pitch * 0.25f - flare * 35f + dive * 6f)).rotateY((float) Math.toRadians(yawRate * 2.5f));
        set(2, tail, s * (1f + flare * 0.15f), g);
        // legs: tucked back in flight, swung forward with the talons out in a strike (dangling as it dies)
        float legX = dying >= 0 ? 0.2f : lerp(1.25f, -1.1f, flare);
        Matrix4f legs = new Matrix4f(base).translate(v(sp.hip, s)).rotateX(legX);
        set(3, legs, s, g);
        // wings
        for (int side = 0; side < 2; side++) {
            float m = side == 0 ? 1 : -1;
            float[] sh = sp.shoulder;
            Matrix4f arm = new Matrix4f(base).translate(m * sh[0] * s, sh[1] * s, sh[2] * s)
                    .rotateY(m * -sweep * 0.9f)                        // sweep: + forward (the tip goes toward +z)
                    .rotateZ(m * elev)                                 // elevation: + tip up
                    .rotateX(twist);
            set(4 + side * 2, arm, s, g);
            Matrix4f hand = new Matrix4f(arm).translate(m * sp.wrist * s, 0, 0)
                    .rotateY(m * -hSweep * 0.9f).rotateZ(m * hElev);
            set(5 + side * 2, hand, s, g);
        }
        for (ItemDisplay x : d) x.teleport(at);
    }

    private void set(int i, Matrix4f m, float s, int g) {
        ItemDisplay x = d[i];
        Matrix4f full = new Matrix4f(m).scale(s * 16f).rotate(plugin.facing(0));
        x.setInterpolationDelay(0);
        x.setInterpolationDuration(g);
        x.setTeleportDuration(g);
        x.setTransformationMatrix(full);
    }

    private static Vector3f v(float[] a, float s) { return new Vector3f(a[0] * s, a[1] * s, a[2] * s); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * Math.max(0, Math.min(1, t)); }
    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static float wrap(float a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }

}
