package net.faultlinesmp.deep;

import io.papermc.paper.math.Position;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * RISING CURRENTS (config ascent:): one of the three ways up out of the Dark Ocean (the others: a Blue Obsidian portal lit
 * down there, and the Magic Mirror / the Mirror..??). Fixed columns of water at `ascent.currents` ("x,z") that always run
 * up from the sea floor to the surface: a cyan beacon beam (fake blocks on the floor, sent only to players whose game has
 * that chunk) and a column of bubbles. Swim into one (within `ascent.radius` 2.4) and it carries you up; after
 * `ascent.ride-ticks` 40 it throws you out at the top of the world above: journey.kingdom, else your bed, else the
 * surface world's spawn (Journey.upTop). Nothing in the world is changed. The Whirlpool Radar points to the nearest one
 * while you're in the Dark Ocean.
 */
final class Ascent {
    final FaultlineDeep pl;
    private int ticks;
    private final Map<Long, Integer> floors = new HashMap<>();
    private final Map<UUID, Integer> riding = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();
    /** per player: the currents whose beam they were last sent (so it isn't re-sent every 2 s needlessly). */
    private final Map<UUID, Long> beamSentAt = new HashMap<>();

    static final List<String> DEFAULTS = List.of(
            "60,60", "681,-830", "-1800,2040", "1200,950", "-200,750", "1500,-1200", "2350,-300", "1700,2350",
            "-2350,900", "0,1500", "-900,-900", "2400,1000", "-700,1600", "-2200,-1500", "800,-2000", "400,-600");

    private static final Particle.DustOptions CYAN = new Particle.DustOptions(Color.fromRGB(110, 235, 255), 2.4f);

    Ascent(FaultlineDeep pl) {
        this.pl = pl;
        Bukkit.getScheduler().runTaskTimer(pl, this::tick, 40L, 2L);
    }

    boolean on() { return pl.getConfig().getBoolean("ascent.enabled", true); }

    double cfg(String k, double def) { return pl.getConfig().getDouble("ascent." + k, def); }

    private List<int[]> spotCache; private long spotAt;
    /** The currents (parsed from config at most every 5 s: asked every 2 ticks). */
    List<int[]> spots() {
        long now = System.currentTimeMillis();
        if (spotCache != null && now - spotAt < 5000) return spotCache;
        spotAt = now;
        return spotCache = parse();
    }

    private List<int[]> parse() {
        List<String> raw = pl.getConfig().isList("ascent.currents") ? pl.getConfig().getStringList("ascent.currents") : DEFAULTS;
        List<int[]> out = new ArrayList<>();
        for (String s : raw) {
            String[] p = s.replace(" ", "").split(",");
            if (p.length < 2) continue;
            try { out.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])}); } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** The nearest current to this player in the Dark Ocean (x, z), or null. */
    int[] nearest(Location l) {
        int[] best = null;
        double bd = Double.MAX_VALUE;
        for (int[] s : spots()) {
            double d = Math.hypot(s[0] + 0.5 - l.getX(), s[1] + 0.5 - l.getZ());
            if (d < bd) { bd = d; best = s; }
        }
        return best;
    }

    /** The top of the sea floor under (x, z): scanned once from the surface down (the chunk must be loaded). */
    private Integer floor(World w, int x, int z) {
        long k = ((long) z << 32) | (x & 0xFFFFFFFFL);
        Integer f = floors.get(k);
        if (f != null) return f;
        if (!w.isChunkLoaded(x >> 4, z >> 4)) return null;
        int y = DeepGenerator.SEA - 1;
        while (y > w.getMinHeight() + 4 && Vortex.water(w.getBlockAt(x, y, z))) y--;
        floors.put(k, y);
        return y;
    }

    private void tick() {
        ticks++;
        World w = pl.world;
        if (w == null || !on()) { riding.clear(); return; }
        double notice = cfg("notice-distance", 220), r = cfg("radius", 2.4);
        List<int[]> spots = spots();
        for (Player p : w.getPlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR || p.isDead()) continue;
            Location l = p.getLocation();
            boolean inside = false;
            for (int[] s : spots) {
                double dx = s[0] + 0.5 - l.getX(), dz = s[1] + 0.5 - l.getZ(), d = Math.hypot(dx, dz);
                if (d > notice) continue;
                Integer fy = floor(w, s[0], s[1]);
                if (ticks % 5 == 0) draw(p, w, s, fy, l.getY());
                if (fy != null && ticks % 20 == 0) beam(p, w, s, fy);
                if (d <= r && l.getY() > (fy == null ? -9999 : fy) && l.getY() < DeepGenerator.SEA + 1.5) {
                    inside = true;
                    ride(p, dx, dz);
                }
            }
            if (!inside) riding.remove(p.getUniqueId());
        }
        if (ticks % 1200 == 0) cooldown.values().removeIf(t -> t < System.currentTimeMillis());
    }

    /** A column of bubbles + cyan dust near the player's height, and a few long-distance motes all the way up. */
    private void draw(Player p, World w, int[] s, Integer fy, double py) {
        double x = s[0] + 0.5, z = s[1] + 0.5;
        int lo = (int) Math.max(fy == null ? py - 30 : fy + 1, py - 30), hi = (int) Math.min(DeepGenerator.SEA, py + 30);
        for (int y = lo; y <= hi; y += 2) {
            Location at = new Location(w, x, y + (ticks % 10) * 0.2, z);
            p.spawnParticle(Particle.BUBBLE_COLUMN_UP, at, 3, 0.7, 0.6, 0.7, 0.05);
            if (y % 6 == 0) p.spawnParticle(Particle.GLOW, at, 1, 0.4, 0.4, 0.4, 0);
        }
        int from = fy == null ? (int) py - 60 : fy, to = DeepGenerator.SEA;
        for (int y = from; y <= to; y += 8)
            p.spawnParticle(Particle.DUST, new Location(w, x, y, z), 1, 0.2, 1.5, 0.2, 0, CYAN, true); // seen from far off
    }

    /** The beam: a fake beacon on the floor (light blue glass over it, 3x3 iron under it), only for this player. */
    private void beam(Player p, World w, int[] s, int fy) {
        try {
            long key = ((long) (s[1] >> 4) << 32) | ((s[0] >> 4) & 0xFFFFFFFFL);
            if (!p.isChunkSent(key)) return;
        } catch (Throwable ignored) { }
        if (!w.getBlockAt(s[0], fy, s[1]).getType().isSolid() || !w.getBlockAt(s[0], fy - 1, s[1]).getType().isSolid()) return;
        Map<Position, BlockData> m = new HashMap<>();
        m.put(Position.block(s[0], fy, s[1]), Material.LIGHT_BLUE_STAINED_GLASS.createBlockData());
        m.put(Position.block(s[0], fy - 1, s[1]), Material.BEACON.createBlockData());
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            m.put(Position.block(s[0] + dx, fy - 2, s[1] + dz), Material.IRON_BLOCK.createBlockData());
        try { p.sendMultiBlockChange(m); } catch (Throwable ignored) { }
    }

    private void ride(Player p, double dx, double dz) {
        Long cd = cooldown.get(p.getUniqueId());
        if (cd != null && cd > System.currentTimeMillis()) return;
        int t = riding.merge(p.getUniqueId(), 2, Integer::sum);
        Vector v = new Vector(dx * 0.15, cfg("lift", 0.9), dz * 0.15);
        Edition.vel(p, v);
        p.setFallDistance(0);
        p.setRemainingAir(p.getMaximumAir());
        Location l = p.getLocation().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.BUBBLE, l, 10, 0.4, 0.8, 0.4, 0.1);
        if (t == 2) {
            p.playSound(l, Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE, SoundCategory.PLAYERS, 1f, 0.8f);
            p.sendActionBar(Component.text("A rising current takes hold of you...", NamedTextColor.AQUA));
        }
        int need = (int) cfg("ride-ticks", 40);
        if (t >= need || p.getLocation().getY() >= DeepGenerator.SEA - 2) up(p);
    }

    private void up(Player p) {
        riding.remove(p.getUniqueId());
        cooldown.put(p.getUniqueId(), System.currentTimeMillis() + 10_000);
        Location to = pl.journey == null ? null : pl.journey.upTop(p);
        if (to == null) { p.sendMessage(ChatColor.GRAY + "The current fades. There's no world above to rise to."); return; }
        p.teleport(to);
        p.setFallDistance(0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 30, 0, false, false, false));
        p.playSound(to, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, SoundCategory.PLAYERS, 1f, 0.8f);
        p.showTitle(Title.title(Component.text("The Surface", NamedTextColor.AQUA), Component.text("The rising current carries you up.", NamedTextColor.GRAY),
                Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2200), Duration.ofMillis(700))));
    }
}
