package net.faultlinesmp.world;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;
/**
 * Pictures of the Infernal (local coordinates): InfernalPreview <mode> <args...> <out.png> [scale]
 *   top  x0 z0 x1 z1 yMax      looking down from yMax (height-shaded)
 *   plan x0 z0 x1 z1 y         the blocks AT y (a floor plan); air shows what's under it, dimmed
 *   cutz z x0 x1 y0 y1 depth   a section at z, looking north (+depth blocks behind it, dimmed)
 *   cutx x z0 z1 y0 y1 depth   a section at x, looking west
 *   stats                       counts blocks, checks lava next to air in the prison
 */
public class InfernalPreview {
    static final Map<Long, Infernal.Buf> cache = new HashMap<>();
    static BlockData at(int x, int y, int z) {
        if (y <= Infernal.YMIN || y > 255) return null;
        int bx = Math.floorDiv(x + Infernal.CX, 16) * 16 - Infernal.CX, bz = Math.floorDiv(z + Infernal.CZ, 16) * 16 - Infernal.CZ;
        long k = ((long) bx << 32) ^ (bz & 0xffffffffL);
        Infernal.Buf f = cache.get(k);
        if (f == null) { if (cache.size() > 1500) cache.clear(); f = Infernal.paint(bx, bz); cache.put(k, f); }
        return f.get(x, y, z);
    }
    static Color col(Material m) {
        String n = m.name();
        if (m == Material.LAVA) return new Color(255, 120, 10);
        if (m == Material.FIRE) return new Color(255, 200, 40);
        if (m == Material.SOUL_FIRE || n.contains("SOUL_LANTERN") || n.contains("SOUL_CAMPFIRE")) return new Color(60, 220, 230);
        if (m == Material.NETHERRACK) return new Color(110, 40, 40);
        if (m == Material.CRIMSON_NYLIUM) return new Color(150, 30, 35);
        if (n.contains("NETHER_WART")) return new Color(120, 5, 10);
        if (n.contains("RED_NETHER")) return new Color(75, 10, 12);
        if (n.contains("NETHER_BRICK")) return new Color(50, 24, 28);
        if (n.contains("BLACKSTONE")) return n.contains("GILDED") ? new Color(120, 95, 40) : n.contains("CHISELED") ? new Color(70, 62, 78) : new Color(44, 40, 50);
        if (n.contains("BASALT")) return new Color(82, 82, 88);
        if (m == Material.MAGMA_BLOCK) return new Color(190, 80, 20);
        if (m == Material.OBSIDIAN) return new Color(22, 16, 34);
        if (m == Material.CRYING_OBSIDIAN) return new Color(70, 20, 150);
        if (n.contains("AMETHYST") || n.contains("PURPLE")) return new Color(150, 90, 200);
        if (m == Material.SHROOMLIGHT || n.contains("FROGLIGHT") || m == Material.GLOWSTONE) return new Color(255, 190, 110);
        if (n.contains("BONE") || n.contains("QUARTZ") || m == Material.CALCITE) return new Color(232, 226, 205);
        if (n.contains("DRIPSTONE")) return new Color(150, 115, 90);
        if (n.contains("CRIMSON")) return new Color(120, 50, 75);
        if (n.contains("WARPED")) return new Color(40, 130, 125);
        if (n.contains("IRON_BARS") || n.contains("CHAIN")) return new Color(150, 155, 165);
        if (n.contains("COPPER_GRATE")) return new Color(200, 120, 80);
        if (n.contains("RED_STAINED") || n.contains("RED_CONCRETE") || n.contains("RED_WALL_BANNER") || n.contains("RED_CARPET")) return new Color(200, 40, 40);
        if (m == Material.LEVER || n.contains("BUTTON")) return new Color(60, 255, 60);
        if (m == Material.REDSTONE_LAMP) return new Color(255, 255, 0);
        if (m == Material.SOUL_SOIL || m == Material.SOUL_SAND) return new Color(80, 62, 50);
        if (m == Material.LADDER) return new Color(170, 130, 70);
        Color c = Side.col(m); return c == null ? new Color(110, 110, 110) : c;
    }
    static Color dim(Color c, double f) { return new Color((int) (c.getRed() * f), (int) (c.getGreen() * f), (int) (c.getBlue() * f)); }
    public static void main(String[] a) throws Exception {
        org.mockbukkit.mockbukkit.MockBukkit.mock(new org.mockbukkit.mockbukkit.ServerMock() {
            @Override public BlockData createBlockData(String data) {
                try { return super.createBlockData(data); }
                catch (Throwable e) { Material m = Material.matchMaterial(data.contains("[") ? data.substring(0, data.indexOf('[')) : data); if (m == null) System.err.println("UNKNOWN BLOCK " + data); return super.createBlockData(m == null ? Material.STONE : m); }
            } });
        Infernal.load(java.util.logging.Logger.getLogger("i"));
        if (!Infernal.ready) { System.out.println("NOT READY"); return; }
        String mode = a[0];
        if (mode.equals("float")) { Floaters.run(java.util.Arrays.copyOfRange(a, 1, a.length)); return; }
        if (mode.equals("stats")) { stats(); return; }
        if (mode.equals("audit")) { audit(); return; }
        int[] v = new int[6]; for (int i = 0; i < 6 && i + 1 < a.length && !a[i + 1].endsWith(".png"); i++) v[i] = Integer.parseInt(a[i + 1]);
        String out = a[a.length - 2].endsWith(".png") ? a[a.length - 2] : a[a.length - 1];
        int sc = a[a.length - 2].endsWith(".png") ? Integer.parseInt(a[a.length - 1]) : 2;
        BufferedImage im;
        if (mode.equals("top") || mode.equals("plan")) {
            int x0 = v[0], z0 = v[1], x1 = v[2], z1 = v[3], yy = v[4];
            im = new BufferedImage((x1 - x0 + 1) * sc, (z1 - z0 + 1) * sc, BufferedImage.TYPE_INT_RGB);
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                Color c = new Color(0, 0, 0);
                boolean seenAir = mode.equals("plan") || yy < 200;
                for (int y = yy; y > Math.max(1, yy - (mode.equals("plan") ? 14 : 250)); y--) {
                    BlockData b = at(x, y, z);
                    if (b == null) { if (mode.equals("top") && y < 128) { c = new Color(30, 12, 12); break; } continue; }
                    if (b.getMaterial().isAir()) { seenAir = true; continue; }
                    if (!seenAir) continue;
                    double f = mode.equals("plan") ? (y == yy ? 1 : 0.5 - (yy - y) * 0.025) : 0.35 + 0.65 * Math.max(0, Math.min(1, (y - 92) / 60.0));
                    c = dim(col(b.getMaterial()), Math.max(0.12, f)); break;
                }
                for (int i = 0; i < sc; i++) for (int j = 0; j < sc; j++) im.setRGB((x - x0) * sc + i, (z - z0) * sc + j, c.getRGB());
            }
        } else {
            boolean cz = mode.equals("cutz");
            int p = v[0], h0 = v[1], h1 = v[2], y0 = v[3], y1 = v[4], depth = v[5];
            im = new BufferedImage((h1 - h0 + 1) * sc, (y1 - y0 + 1) * sc, BufferedImage.TYPE_INT_RGB);
            for (int h = h0; h <= h1; h++) for (int y = y0; y <= y1; y++) {
                Color c = new Color(8, 8, 14);
                for (int d = 0; d <= depth; d++) {
                    BlockData b = cz ? at(h, y, p - d) : at(p - d, y, h);
                    if (b == null) { if (d == 0) c = new Color(40, 16, 16); if (d == 0) break; continue; }
                    if (b.getMaterial().isAir()) continue;
                    c = dim(col(b.getMaterial()), d == 0 ? 1 : Math.max(0.15, 0.6 - 0.45 * d / (double) depth)); break;
                }
                for (int i = 0; i < sc; i++) for (int j = 0; j < sc; j++) im.setRGB((h - h0) * sc + i, (y1 - y) * sc + j, c.getRGB());
            }
        }
        javax.imageio.ImageIO.write(im, "png", new java.io.File(out));
        System.out.println("wrote " + out);
    }
    static final IdentityHashMap<BlockData, String> ASKED = new IdentityHashMap<>();
    @SuppressWarnings("unchecked") static void asked() {
        try {
            for (Class<?> c : new Class<?>[]{Infernal.class, WorldGen.Blocks.class}) for (java.lang.reflect.Field fl : c.getDeclaredFields()) {
                if (!Map.class.isAssignableFrom(fl.getType()) || !java.lang.reflect.Modifier.isStatic(fl.getModifiers())) continue;
                fl.setAccessible(true);
                for (Map.Entry<?, ?> e : ((Map<?, ?>) fl.get(null)).entrySet()) if (e.getKey() instanceof String k && e.getValue() instanceof BlockData v) ASKED.putIfAbsent(v, k);
            }
        } catch (Exception ex) { System.out.println("asked(): " + ex); }
    }
    static String str(BlockData b) { String k = ASKED.get(b); if (k == null) { asked(); k = ASKED.get(b); } return k == null ? b.getAsString() : k; }
    static void note(Map<String, Integer> n, Map<String, String> ex, String what, int x, int y, int z, BlockData b) {
        n.merge(what, 1, Integer::sum);
        String e = ex.getOrDefault(what, ""); if (e.length() < (what.startsWith("lava SOURCE beside / over air in the PRISON") ? 2600 : 200)) ex.put(what, e + " [" + x + " " + y + " " + z + " " + b.getMaterial().name().toLowerCase() + "]");
    }
    static boolean solidAt(int x, int y, int z) { BlockData b = at(x, y, z); return b != null && b.getMaterial().isSolid(); }
    /** Scans every block of the Infernal for things that would break, leak, fall or float once the game touches them. */
    static void audit() {
        Map<String, Integer> n = new TreeMap<>(); Map<String, String> ex = new HashMap<>();
        int[][] six = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
        int x0 = Math.min(-Infernal.R - 40, InfernalPrison.X0 + InfernalPrison.PXS - 12), x1 = Infernal.R + 40, z0 = Infernal.RZ - Infernal.R - 40, z1 = Infernal.RZ + Infernal.R + 40;
        long cells = 0;
        for (int cx = Math.floorDiv(x0, 16); cx <= Math.floorDiv(x1, 16); cx++) for (int cz = Math.floorDiv(z0, 16); cz <= Math.floorDiv(z1, 16); cz++)
            for (int x = cx * 16; x < cx * 16 + 16; x++) for (int z = cz * 16; z < cz * 16 + 16; z++) {
                if (at(x, 40, z) == null && at(x, 130, z) == null && at(x, InfernalPrison.DECK + InfernalPrison.PY, z) == null && at(x, InfernalPrison.DECK + InfernalPrison.PY + 30, z) == null && at(x, 10, z) == null) continue;
                boolean prisonCol = InfernalPrison.footprint(x, z);
                boolean gate = Math.abs(x - Infernal.PX) <= 10 && z < Infernal.RZ - Infernal.R + 30;
                for (int y = Infernal.YMIN + 2; y <= 254; y++) {
                    BlockData b = at(x, y, z); if (b == null) continue; cells++;
                    Material m = b.getMaterial(); String nm = m.name(), st = str(b);
                    boolean prison = prisonCol && InfernalPrison.inside(x, y, z);
                    if (m.isAir()) {
                        if (!gate) for (int[] o : six) { int yy = y + o[1]; if (yy < 2 || yy > 254) continue; if (yy >= 128 || !prison) continue; /* the cavern opens into the Nether at its rim and passes, and to the sky over the castle: only the prison (under the bedrock, over the void) must be sealed */ if (at(x + o[0], yy, z + o[2]) == null) { note(n, ex, (yy >= 128 ? "air open to the void above the Nether" : "air open to the plain Nether") + (prison ? " (prison)" : ""), x, y, z, b); break; } }
                        continue;
                    }
                    BlockData below = at(x, y - 1, z), above = at(x, y + 1, z);
                    boolean airBelow = below != null && below.getMaterial().isAir();
                    if (m == Material.LAVA) {
                        boolean src = st.contains("level=0");
                        for (int[] o : six) { if (o[1] > 0) continue; BlockData nb = at(x + o[0], y + o[1], z + o[2]); if (nb != null && nb.getMaterial().isAir()) { note(n, ex, (src ? "lava SOURCE" : "falling lava") + " beside / over air" + (prison ? " in the PRISON" : Infernal.castleBox(x, y, z) ? " in the castle (held still by the plugin)" : y > Infernal.FLOOR ? " above ground" : " underground"), x, y, z, b); break; } if (nb == null && y < 128) { note(n, ex, "lava touching the plain Nether", x, y, z, b); break; } }
                        continue;
                    }
                    if ((m == Material.SAND || m == Material.RED_SAND || m == Material.GRAVEL || nm.endsWith("CONCRETE_POWDER") || nm.contains("ANVIL")) && airBelow) note(n, ex, "gravity block over air", x, y, z, b);
                    if (m == Material.FIRE && !(below != null && (below.getMaterial() == Material.NETHERRACK || below.getMaterial() == Material.MAGMA_BLOCK))) note(n, ex, "fire not on netherrack (burns out)", x, y, z, b);
                    if (m == Material.SOUL_FIRE && !(below != null && (below.getMaterial() == Material.SOUL_SOIL || below.getMaterial() == Material.SOUL_SAND))) note(n, ex, "soul fire not on soul soil", x, y, z, b);
                    if (st.contains("hanging=true") && !(above != null && !above.getMaterial().isAir())) note(n, ex, "hanging lantern with nothing above", x, y, z, b);
                    if (nm.contains("LANTERN") && st.contains("hanging=false") && !solidAt(x, y - 1, z)) note(n, ex, "standing lantern on nothing", x, y, z, b);
                    if (nm.contains("WALL_BANNER") || nm.contains("WALL_SKULL") || nm.contains("WALL_TORCH") || m == Material.LADDER || nm.contains("WALL_SIGN")) {
                        int fx = st.contains("facing=east") ? -1 : st.contains("facing=west") ? 1 : 0, fz = st.contains("facing=south") ? -1 : st.contains("facing=north") ? 1 : 0;
                        if (!solidAt(x + fx, y, z + fz)) note(n, ex, nm.toLowerCase() + " with no block behind it", x, y, z, b);
                    }
                    boolean needsFloor = nm.contains("CANDLE") || nm.contains("ROOTS") || nm.contains("FUNGUS") || nm.contains("SPROUTS") || nm.contains("CARPET") || nm.contains("PRESSURE_PLATE") || nm.endsWith("_SKULL") && !nm.contains("WALL") || nm.contains("NETHER_WART") && !nm.contains("BLOCK")
                            || (m == Material.LEVER || nm.contains("BUTTON")) && st.contains("face=floor") || nm.contains("AMETHYST_CLUSTER") || nm.contains("AMETHYST_BUD") || nm.endsWith("_BANNER") && !nm.contains("WALL") || nm.contains("FLOWER_POT") || nm.endsWith("_DOOR") || nm.contains("RAIL") || nm.contains("REDSTONE_WIRE") || nm.contains("TORCH") && !nm.contains("WALL");
                    if (needsFloor && !solidAt(x, y - 1, z) && !(nm.endsWith("_DOOR") && st.contains("half=upper"))) note(n, ex, nm.toLowerCase() + " on nothing", x, y, z, b);
                    if (m == Material.WEEPING_VINES || m == Material.WEEPING_VINES_PLANT) { if (above == null || above.getMaterial().isAir()) note(n, ex, "weeping vines hanging from nothing", x, y, z, b); }
                    if (m == Material.POINTED_DRIPSTONE) { boolean up = st.contains("vertical_direction=up"); BlockData s2 = up ? below : above; if (s2 == null || s2.getMaterial().isAir()) note(n, ex, "pointed dripstone on nothing", x, y, z, b); }
                    if (m == Material.WATER || st.contains("waterlogged=true")) note(n, ex, "water in the Nether", x, y, z, b);
                    if (m == Material.DIAMOND_BLOCK || m == Material.GOLD_BLOCK || m == Material.EMERALD_BLOCK || m == Material.NETHERITE_BLOCK || m == Material.BEACON || m == Material.IRON_BLOCK || m == Material.ANCIENT_DEBRIS || m == Material.TNT || nm.contains("DIAMOND_ORE") || m == Material.ENCHANTING_TABLE || m == Material.ENDER_CHEST || m == Material.DRAGON_HEAD || m == Material.CONDUIT || m == Material.RAW_GOLD_BLOCK || m == Material.LAPIS_BLOCK || m == Material.REDSTONE_BLOCK && y > Infernal.FLOOR)
                        note(n, ex, "a valuable block", x, y, z, b);
                    if (m == Material.STONE || m == Material.DIRT || m == Material.GRASS_BLOCK || nm.endsWith("_LEAVES") || m == Material.COBBLESTONE || m == Material.STONE_BRICKS || nm.startsWith("OAK_") || nm.startsWith("SPRUCE_") || nm.startsWith("DARK_OAK") || nm.contains("WOOL") || nm.startsWith("PINK_"))
                        note(n, ex, "not re-themed: " + nm.toLowerCase(), x, y, z, b);
                }
            }
        System.out.println("audited " + cells + " blocks");
        for (Map.Entry<String, Integer> e : n.entrySet()) System.out.println(String.format("%8d  %s   e.g.%s", e.getValue(), e.getKey(), ex.get(e.getKey())));
    }

    static boolean gateCell(int x, int y, int z) {
        y -= InfernalPrison.PY; x -= InfernalPrison.PXS;
        for (InfernalPrison.Gate g : InfernalPrison.GATES.values()) if (x >= g.x0 && x <= g.x1 && y >= g.y0 && y <= g.y1 && z >= g.z0 && z <= g.z1) return true;
        return false;
    }
    static boolean bridgeCell(int x, int y, int z) { return false; }
    static boolean doorCell(int x, int y, int z) { int[] d = InfernalPrison.door(x, y, z); return d != null && y - InfernalPrison.PY <= d[1] + 1; }
    static boolean open(int x, int y, int z) {
        if (gateCell(x, y, z) || doorCell(x, y, z)) return true;
        if (bridgeCell(x, y, z)) return false;
        BlockData b = at(x, y, z); if (b == null) return false;
        Material m = b.getMaterial();
        return m.isAir() || !m.isSolid() || m == Material.LADDER;
    }
    static boolean floor(int x, int y, int z) {
        if (bridgeCell(x, y, z)) return true;
        if (gateCell(x, y, z) || doorCell(x, y, z)) return false;
        BlockData b = at(x, y, z); if (b == null) return false;
        Material m = b.getMaterial();
        return m.isSolid() && m != Material.LADDER && !m.name().endsWith("_WALL") && m != Material.IRON_BARS && m != Material.LAVA;
    }
    static boolean ladder(int x, int y, int z) { BlockData b = at(x, y, z); return b != null && b.getMaterial() == Material.LADDER; }
    static boolean stand(int x, int y, int z) { return open(x, y, z) && open(x, y + 1, z) && (floor(x, y - 1, z) || ladder(x, y, z)); }
    /** Walks from the Descent's door: which of the named places can be reached on foot (gates open, the Vault's bridge out). */
    static void walk() {
        Set<Long> seen = new HashSet<>(); ArrayDeque<int[]> q = new ArrayDeque<>();
        int[] start = {Infernal.HEAD_X, Infernal.FLOOR + 1, Infernal.HEAD_Z - 10};
        q.add(start); seen.add(key(start[0], start[1], start[2]));
        int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] o : d) for (int dy = 1; dy >= -3; dy--) {
                int x = c[0] + o[0], y = c[1] + dy, z = c[2] + o[1];
                if (x < -1300 || x > 940 || z < -980 || z > 900 || y < 6 || y > 125) continue;
                if (!stand(x, y, z)) continue;
                if (dy == 1 && !open(c[0], c[1] + 2, c[2])) continue;
                if (dy < 0 && !(open(x, c[1], z) && open(x, c[1] + 1, z))) continue;
                if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                break;
            }
            for (int dy = -1; dy <= 1; dy += 2) if (ladder(c[0], c[1], c[2]) || ladder(c[0], c[1] + dy, c[2])) { int y = c[1] + dy; if ((ladder(c[0], y, c[2]) || open(c[0], y, c[2])) && open(c[0], y + 1, c[2]) && seen.add(key(c[0], y, c[2]))) q.add(new int[]{c[0], y, c[2]}); }
        }
        int D = InfernalPrison.DECK, GG = InfernalPrison.G, OX = InfernalPrison.OX;
        Map<String, int[]> want = new LinkedHashMap<>();
        want.put("terrace", new int[]{InfernalPrison.TX + 8, D + 1, 90}); want.put("bridge east end", new int[]{InfernalPrison.TX - 20, D + 1, 90}); want.put("roundel", new int[]{60, D + 1, 90}); want.put("the Maw", new int[]{17 + OX, D + 1, 90}); want.put("scanner hall", new int[]{9 + OX, D + 1, 90});
        want.put("guard booth", new int[]{8 + OX, D + 1, 100}); want.put("visiting room", new int[]{7 + OX, D + 1, 70}); want.put("interrogation", new int[]{2 + OX, D + 1, 110}); want.put("curtain corridor", new int[]{-13 + OX, D + 1, 90});
        want.put("the Walk", new int[]{-70, D + 1, 90}); want.put("library", new int[]{-57, D + 1, 30}); want.put("library gallery", new int[]{-68, D + 7, 30}); want.put("armory", new int[]{-50, D + 1, 66}); want.put("mess hall", new int[]{-40, D + 1, 145});
        want.put("pit middle", new int[]{InfernalPrison.PCX + 8, D + 1, 90}); want.put("vault", new int[]{InfernalPrison.PCX + 2, 41, 90});
        for (int k = 0; k < InfernalPrison.TIERS; k++) { int ty = InfernalPrison.T0 + k * 5; want.put("tier " + ty + " west walk", new int[]{InfernalPrison.PX0 + 1, ty + 1, 100}); }
        want.put("gallery", new int[]{-2 + OX, GG + 1, 80}); want.put("commander", new int[]{-66, GG + 1, 90}); want.put("barracks", new int[]{5 + OX, GG + 1, 55}); want.put("skywalk N", new int[]{20, GG + 1, 30}); want.put("skywalk S", new int[]{20, GG + 1, 150});
        want.put("storage room", new int[]{-50, D + 1, 105}); want.put("staff corridor", new int[]{-40, InfernalPrison.SF + 1, 60});
        for (int i = 0; i < 20; i++) want.put("staff room " + (i + 1), new int[]{i < 10 ? -55 : -27, InfernalPrison.SF + 1, 18 + (i % 10) * 14 + 7});
        for (int k2 = 0; k2 < (Infernal.PASSES ? 12 : 0); k2++) { double a2 = Math.PI / 12 + k2 * Math.PI / 6; if (k2 == 5 || k2 == 6) continue; /* they stop at the prison */ want.put("pass " + k2 + " (out in the Nether)", new int[]{(int) Math.round(Math.cos(a2) * (Infernal.R + Infernal.PASS - 12)), Infernal.FLOOR + 1, Infernal.RZ + (int) Math.round(Math.sin(a2) * (Infernal.R + Infernal.PASS - 12))}); }
        for (int i = 0; i < InfernalPrison.SIDE.length; i++) { int w = InfernalPrison.SIDE[i][0], u = InfernalPrison.SIDE[i][1]; want.put("the " + InfernalPrison.SIDE_NAME[i], new int[]{InfernalPrison.sideX(w, u, 14), D + 1, InfernalPrison.sideZ(w, u, 14)}); }
        for (int k : InfernalPrison.HALL_TIERS) for (int w = 0; w < 3; w++) { int ty = InfernalPrison.T0 + k * InfernalPrison.PITCH, r0 = (w < 2 ? InfernalPrison.PX0 : InfernalPrison.PZ0) + 6;
            want.put("back hall " + "NSW".charAt(w) + " tier " + k, new int[]{InfernalPrison.sideX(w, r0 + 40, InfernalPrison.HD), ty + 1, InfernalPrison.sideZ(w, r0 + 40, InfernalPrison.HD)});
            for (int j = 0; j < 13; j += 4) want.put("staff room " + "NSW".charAt(w) + j + " tier " + k, new int[]{InfernalPrison.sideX(w, r0 + j * 11, 18), ty + 1, InfernalPrison.sideZ(w, r0 + j * 11, 18)}); }

        want.put("the Descent's gatehouse (top of the stair)", new int[]{Infernal.HEAD_X, Infernal.FLOOR + 1, Infernal.HEAD_Z - 4}); want.put("the castle gate", new int[]{Infernal.PX, Infernal.FLOOR + 1, Infernal.CASTLE_Z0 - 6}); want.put("the statue's plaza", new int[]{Infernal.PX, Infernal.FLOOR + 1, Infernal.STATUE_Z + 80});
        want.put("cell block B's platform", new int[]{InfernalPrison.PCX + InfernalPrison.DX + 6, D + 1, 90}); want.put("the Gallery", new int[]{-290, D + 1, 90});
        for (int i = 0; i < 4; i++) want.put("staff " + InfernalPrison.GROOM_NAME[i], new int[]{(InfernalPrison.GROOMS[i][0] + InfernalPrison.GROOMS[i][2]) / 2, D + 1, (InfernalPrison.GROOMS[i][1] + InfernalPrison.GROOMS[i][3]) / 2 + (i < 2 ? 4 : -4)});
        want.put("gallery back hall N", new int[]{-300, D + 1, 90 - 37}); want.put("gallery back hall S", new int[]{-300, D + 1, 90 + 37});
        want.put("tower N deck", new int[]{60, D + 1, 30}); want.put("tower N lookout", new int[]{60, 73, 33}); want.put("tower S deck", new int[]{60, D + 1, 150}); want.put("tower S lookout", new int[]{60, 73, 147});
        for (int[] v2 : want.values()) if (v2[1] != Infernal.FLOOR + 1) { v2[1] += InfernalPrison.PY; v2[0] += InfernalPrison.PXS; }      // the prison's own places are written in prison space
        int bad = 0;
        for (Map.Entry<String, int[]> e : want.entrySet()) if (!seen.contains(key(e.getValue()[0], e.getValue()[1], e.getValue()[2]))) { bad++; System.out.println("CAN'T REACH " + e.getKey() + " " + Arrays.toString(e.getValue()) + " stand=" + stand(e.getValue()[0], e.getValue()[1], e.getValue()[2])); }
        int cells = 0;
        for (int[] c : InfernalPrison.CELLS) if (seen.contains(key(c[0] + InfernalPrison.PXS, c[1] + InfernalPrison.PY, c[2]))) cells++; else if (bad++ < 12) System.out.println("CAN'T REACH cell " + Arrays.toString(c));
        System.out.println("walk: " + seen.size() + " standable spots reached, " + cells + " / " + InfernalPrison.CELLS.size() + " cells, " + bad + " problems");
        // every control can be clicked from somewhere you can stand
        for (InfernalPrison.Ctl c : InfernalPrison.CTLS) { boolean ok = false; for (int dx = -2; dx <= 2 && !ok; dx++) for (int dz = -2; dz <= 2 && !ok; dz++) for (int dy = -2; dy <= 1; dy++) if (seen.contains(key(c.x + InfernalPrison.PXS + dx, c.y + InfernalPrison.PY + dy, c.z + dz))) { ok = true; break; } if (!ok) System.out.println("control out of reach: " + c.role + " " + c.x + " " + c.y + " " + c.z); }
    }
    static long key(int x, int y, int z) { return ((long) (x + 2048) << 40) | ((long) (y + 512) << 20) | (z + 2048); }

    static void stats() {
        walk();
        // the prison: lava sources / falls with open air beside them at walking levels, floating gravity-less checks
        int leaks = 0, n = 0; Map<Material, Integer> count = new TreeMap<>();
        for (int x = InfernalPrison.X0; x <= InfernalPrison.X1; x++) for (int z = InfernalPrison.Z0; z <= InfernalPrison.Z1; z++) for (int y = 8; y <= 90; y++) {
            BlockData b = at(x + InfernalPrison.PXS, y + InfernalPrison.PY, z); if (b == null) continue; n++;
            count.merge(b.getMaterial(), 1, Integer::sum);
            if (b.getMaterial() == Material.LAVA && y > InfernalPrison.LAKE + 1 && x >= InfernalPrison.BX0 && x <= InfernalPrison.BX1 && z >= InfernalPrison.BZ0 && z <= InfernalPrison.BZ1 && !(x >= -80 && x <= -26 && z >= 62 && z <= 118)) { leaks++; if (leaks < 10) System.out.println("lava inside the block at " + x + " " + y + " " + z); }
        }
        System.out.println("prison blocks " + n + ", lava inside the block: " + leaks);
        StringBuilder sb = new StringBuilder(); count.entrySet().stream().sorted((p, q) -> q.getValue() - p.getValue()).limit(400).forEach(e -> sb.append(e.getKey()).append(':').append(e.getValue()).append(' '));
        System.out.println(sb);
        // walk test: gates' cells and controls stand where they should
        for (InfernalPrison.Ctl c : InfernalPrison.CTLS) { BlockData b = at(c.x + InfernalPrison.PXS, c.y + InfernalPrison.PY, c.z), under = at(c.x + InfernalPrison.PXS, c.y + InfernalPrison.PY - 1, c.z); if (b == null || b.getMaterial().isAir() || (c.pedestal && (under == null || !under.getMaterial().isSolid()))) System.out.println("BAD control " + c.role + " at " + c.x + " " + c.y + " " + c.z + " = " + b); 
            if (c.pedestal) { BlockData ab = at(c.x + InfernalPrison.PXS, c.y + InfernalPrison.PY + 1, c.z); if (ab != null && !ab.getMaterial().isAir()) System.out.println("control " + c.role + " is covered by " + ab.getMaterial()); } }
        for (int[] c : InfernalPrison.CELLS) { BlockData f1 = at(c[0] + InfernalPrison.PXS, c[1] + InfernalPrison.PY, c[2]), f2 = at(c[0] + InfernalPrison.PXS, c[1] + InfernalPrison.PY + 1, c[2]), fl = at(c[0] + InfernalPrison.PXS, c[1] + InfernalPrison.PY - 1, c[2]); if (f1 == null || !f1.getMaterial().isAir() || f2 == null || !f2.getMaterial().isAir() || fl == null || !fl.getMaterial().isSolid()) System.out.println("BAD cell spot " + Arrays.toString(c) + " " + f1 + " " + fl); }
    }
}
