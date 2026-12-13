package net.faultlinesmp.deep;

import org.bukkit.block.data.BlockData;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * A Litematica schematic (.litematic: gzipped NBT, block states packed into a long array), kept compactly: per
 * column (x, z) only the non-air blocks (y + palette index), plus each column's lowest / highest solid y.
 */
// A copy of FaultlineWorld's Schematic (the outlaws' Sunken Hold pastes the Infernal's castle and statue).
final class Schematic {
    final String name;
    final int sx, sy, sz;
    final String[] paletteNames;
    BlockData[] palette;                 // resolved on the main thread (Bukkit.createBlockData)
    final int[] colStart;                // sx*sz+1 offsets into ys/idx
    final short[] ys, idx;
    final short[] colMin, colMax;        // -1 = empty column
    int floorY;                          // the ground floor (lowest layer covering 30%+ of the footprint)

    private Schematic(String name, int sx, int sy, int sz, String[] pal, int[] colStart, short[] ys, short[] idx, short[] mn, short[] mx) {
        this.name = name; this.sx = sx; this.sy = sy; this.sz = sz; this.paletteNames = pal;
        this.colStart = colStart; this.ys = ys; this.idx = idx; this.colMin = mn; this.colMax = mx;
    }

    /** The palette index at a local cell, or -1 (air / outside). Each column's ys are in rising order. */
    int find(int x, int y, int z) {
        if (x < 0 || z < 0 || y < 0 || x >= sx || z >= sz || y >= sy) return -1;
        int c = x * sz + z, lo = colStart[c], hi = colStart[c + 1] - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1, v = ys[mid];
            if (v == y) return idx[mid];
            if (v < y) lo = mid + 1; else hi = mid - 1;
        }
        return -1;
    }

    /** Cells taken out because they'd float once the build's own ground is stripped (Sites.STRIP_GROUND): one bit per
     *  entry of ys/idx. Null = nothing. */
    java.util.BitSet floating;

    boolean floatingAt(int x, int y, int z) {
        if (floating == null || x < 0 || z < 0 || y < 0 || x >= sx || z >= sz || y >= sy) return false;
        int c = x * sz + z, lo = colStart[c], hi = colStart[c + 1] - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1, v = ys[mid];
            if (v == y) return floating.get(mid);
            if (v < y) lo = mid + 1; else hi = mid - 1;
        }
        return false;
    }

    /** Owner's screenshot: with the tree house's cliff stripped, bits of the build that sat on the cliff (a stone head,
     *  a little jungle tree) hung in the air. Every 26-connected piece of what's still placed (`kept`) that isn't the biggest
     *  piece and doesn't come down to within `touch` layers of the bottom is marked floating. Returns how many cells. */
    int dropFloating(java.util.function.IntPredicate kept, int touch) {
        int n = ys.length;
        int[] comp = new int[n];
        java.util.Arrays.fill(comp, -1);
        java.util.List<int[]> info = new java.util.ArrayList<>(); // {size, minY}
        int[] stack = new int[n];
        int[] colOf = new int[n];
        for (int c = 0; c < sx * sz; c++) for (int i = colStart[c]; i < colStart[c + 1]; i++) colOf[i] = c;
        for (int i0 = 0; i0 < n; i0++) {
            if (comp[i0] >= 0 || !kept.test(i0)) continue;
            int id = info.size(), size = 0, minY = Integer.MAX_VALUE, sp = 0;
            stack[sp++] = i0; comp[i0] = id;
            while (sp > 0) {
                int i = stack[--sp]; size++;
                int c = colOf[i], x = c / sz, z = c % sz, y = ys[i];
                minY = Math.min(minY, y);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    int nx = x + dx, nz = z + dz;
                    if (nx < 0 || nz < 0 || nx >= sx || nz >= sz) continue;
                    int cc = nx * sz + nz;
                    for (int j = colStart[cc]; j < colStart[cc + 1]; j++) {
                        int yy = ys[j];
                        if (yy < y - 1) continue;
                        if (yy > y + 1) break;
                        if (comp[j] < 0 && kept.test(j)) { comp[j] = id; stack[sp++] = j; }
                    }
                }
            }
            info.add(new int[]{size, minY});
        }
        int big = -1;
        for (int k = 0; k < info.size(); k++) if (big < 0 || info.get(k)[0] > info.get(big)[0]) big = k;
        int low = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) if (comp[i] >= 0) low = Math.min(low, ys[i]);
        floating = new java.util.BitSet(n);
        int out = 0;
        for (int i = 0; i < n; i++) {
            int k = comp[i];
            if (k < 0 || k == big || info.get(k)[1] <= low + touch) continue;
            floating.set(i); out++;
        }
        return out;
    }

    /** Per column: the lowest / highest layer holding a SOLID block (-1 = none), and every solid layer (rising) in solYs from
     *  solStart[c]; only made for Sites.DRY builds. */
    short[] solLo, solHi, solYs;
    int[] solStart;
    /** A dry room is at most this tall: a gap between a floor and a ceiling higher than this is open water, not a room. */
    static final int ROOM = 24;

    void solidRange(int crop) {
        int cols = sx * sz;
        short[] lo = new short[cols], hi = new short[cols];
        Arrays.fill(lo, (short) -1); Arrays.fill(hi, (short) -1);
        int[] st = new int[cols + 1];
        short[] list = new short[ys.length];
        int n = 0;
        for (int c = 0; c < cols; c++) {
            st[c] = n;
            for (int i = colStart[c]; i < colStart[c + 1]; i++) {
                if (ys[i] > crop || palette[idx[i]] == null || !palette[idx[i]].getMaterial().isSolid()) continue;
                if (lo[c] < 0) lo[c] = ys[i];
                hi[c] = ys[i];
                list[n++] = ys[i];
            }
        }
        st[cols] = n;
        solYs = Arrays.copyOf(list, n); solStart = st;
        solLo = lo; solHi = hi;
    }

    /** DRY builds: per layer, the empty cells the outside can't reach sideways (walls all round). Index (y*sx + x)*sz + z. */
    java.util.BitSet enclosed;

    void enclose(int crop) {
        int top = Math.min(sy - 1, crop), layer = sx * sz;
        java.util.BitSet solid = new java.util.BitSet((top + 1) * layer);
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            int c = x * sz + z;
            for (int i = colStart[c]; i < colStart[c + 1]; i++) {
                int y = ys[i];
                if (y > top || palette[idx[i]] == null || !palette[idx[i]].getMaterial().isSolid()) continue;
                solid.set(y * layer + c);
            }
        }
        java.util.BitSet out = new java.util.BitSet((top + 1) * layer);
        int[] q = new int[layer];
        for (int y = 0; y <= top; y++) {
            int base = y * layer, n = 0;
            for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
                if (x != 0 && z != 0 && x != sx - 1 && z != sz - 1) continue;
                int c = x * sz + z;
                if (!solid.get(base + c) && !out.get(base + c)) { out.set(base + c); q[n++] = c; }
            }
            while (n > 0) {
                int c = q[--n], x = c / sz, z = c % sz;
                int[] nb = {x > 0 ? c - sz : -1, x < sx - 1 ? c + sz : -1, z > 0 ? c - 1 : -1, z < sz - 1 ? c + 1 : -1};
                for (int d : nb) if (d >= 0 && !solid.get(base + d) && !out.get(base + d)) { out.set(base + d); q[n++] = d; }
            }
        }
        java.util.BitSet enc = new java.util.BitSet((top + 1) * layer);
        for (int y = 0; y <= top; y++) for (int c = 0; c < layer; c++) { int k = y * layer + c; if (!solid.get(k) && !out.get(k)) enc.set(k); }
        enclosed = enc;
    }

    /** A dry build's inside: room() (floor + ceiling close together), or walled in on its layer with build above and below. */
    boolean inside(int x, int y, int z) {
        if (room(x, y, z)) return true;
        if (enclosed == null || x < 0 || z < 0 || y < 0 || x >= sx || z >= sz || solLo == null) return false;
        int c = x * sz + z;
        if (solLo[c] < 0 || y <= solLo[c] || y >= solHi[c]) return false;
        return enclosed.get((y * sx + x) * sz + z);
    }

    /** True when (x, y, z) is empty-or-not and has a solid block within ROOM below AND above it, with the gap <= ROOM. */
    boolean room(int x, int y, int z) {
        if (x < 0 || z < 0 || x >= sx || z >= sz || solStart == null) return false;
        int c = x * sz + z, a = solStart[c], b = solStart[c + 1] - 1;
        if (a > b || y <= solYs[a] || y >= solYs[b]) return false;
        int lo = a, hi = b;                                   // the last solid below y
        while (lo < hi) { int mid = (lo + hi + 1) >>> 1; if (solYs[mid] < y) lo = mid; else hi = mid - 1; }
        int below = solYs[lo];
        if (lo + 1 > b) return false;
        int above = solYs[lo + 1];
        if (above == y) return false;                         // y itself is solid
        return above - below - 1 <= ROOM;
    }

    /** Per palette index: a water SOURCE (the kind that spreads). */
    boolean[] source;
    /** Air cells (local, +1 on each axis so the ring outside the box fits) beside or under a water source: the build's
     *  water would run out through them. They get a block. */
    static long pack(int x, int y, int z) { return ((long) x << 40) | ((long) y << 20) | (z & 0xFFFFF); }
    final Set<Long> plugs = new HashSet<>();

    void findPlugs() {
        source = new boolean[paletteNames.length];
        boolean any = false;
        for (int i = 0; i < source.length; i++) {
            String n = paletteNames[i];
            source[i] = n.equals("minecraft:water") || n.equals("minecraft:water[level=0]") || n.equals("minecraft:lava") || n.equals("minecraft:lava[level=0]");
            any |= source[i];
        }
        if (!any) return;
        int[][] around = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            int c = x * sz + z;
            for (int i = colStart[c]; i < colStart[c + 1]; i++) {
                if (!source[idx[i]]) continue;
                int y = ys[i];
                for (int[] o : around) if (find(x + o[0], y + o[1], z + o[2]) < 0) plugs.add(pack(x + o[0] + 1, y + o[1] + 1, z + o[2] + 1));
            }
        }
    }

    /** True when a water / lava source is right next to this cell (so taking the cell's block out would let it run). */
    boolean besideSource(int x, int y, int z) {
        if (source == null) return false;
        int i;
        return (i = find(x + 1, y, z)) >= 0 && source[i] || (i = find(x - 1, y, z)) >= 0 && source[i] || (i = find(x, y, z + 1)) >= 0 && source[i]
                || (i = find(x, y, z - 1)) >= 0 && source[i] || (i = find(x, y + 1, z)) >= 0 && source[i];
    }

    /** Old block names some schematics carry. */
    static final Map<String, String> RENAME = Map.of(
            "minecraft:grass", "minecraft:short_grass",
            "minecraft:grass_path", "minecraft:dirt_path",
            "minecraft:chain", "minecraft:iron_chain");

    static Schematic read(String name, InputStream raw) throws IOException { return read(name, raw, 0); }

    /** Block-state text turned clockwise (seen from above) once: facings, axes, sign rotation, connection sides, rail shapes. */
    static String turnState(String n) {
        int b = n.indexOf('[');
        if (b < 0) return n;
        String[] props = n.substring(b + 1, n.length() - 1).split(",");
        Map<String, String> m = new TreeMap<>();
        for (String p : props) { int e = p.indexOf('='); if (e > 0) m.put(p.substring(0, e), p.substring(e + 1)); }
        Map<String, String> out = new TreeMap<>();
        String[] cw = {"north", "east", "south", "west"};
        for (Map.Entry<String, String> e : m.entrySet()) {
            String k = e.getKey(), v = e.getValue();
            int ki = Arrays.asList(cw).indexOf(k);
            if (ki >= 0) { out.put(cw[(ki + 1) % 4], v); continue; }                       // fences, walls, vines, glass panes...
            switch (k) {
                case "facing", "horizontal_facing" -> { int vi = Arrays.asList(cw).indexOf(v); out.put(k, vi >= 0 ? cw[(vi + 1) % 4] : v); }
                case "axis" -> out.put(k, v.equals("x") ? "z" : v.equals("z") ? "x" : v);
                case "rotation" -> { try { out.put(k, String.valueOf((Integer.parseInt(v) + 4) % 16)); } catch (NumberFormatException ex) { out.put(k, v); } }
                case "shape" -> out.put(k, switch (v) {
                    case "north_south" -> "east_west"; case "east_west" -> "north_south";
                    case "ascending_north" -> "ascending_east"; case "ascending_east" -> "ascending_south";
                    case "ascending_south" -> "ascending_west"; case "ascending_west" -> "ascending_north";
                    case "south_east" -> "south_west"; case "south_west" -> "north_west"; case "north_west" -> "north_east"; case "north_east" -> "south_east";
                    default -> v; });
                default -> out.put(k, v);
            }
        }
        StringBuilder sb = new StringBuilder(n.substring(0, b)).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : out.entrySet()) { if (!first) sb.append(','); first = false; sb.append(e.getKey()).append('=').append(e.getValue()); }
        return sb.append(']').toString();
    }

    /** Reads a .litematic; turns = how many quarter turns clockwise (seen from above) the build is set down with. */
    static Schematic read(String name, InputStream raw, int turns) throws IOException {
        turns = Math.floorMod(turns, 4);
        DataInputStream in = new DataInputStream(new GZIPInputStream(raw, 1 << 16));
        int type = in.readUnsignedByte();
        if (type != 10) throw new IOException("not an NBT compound");
        in.readUTF();
        Map<String, Object> root = readCompound(in);
        Map<String, Object> regions = cast(root.get("Regions"));
        Map<String, Object> reg = cast(regions.values().iterator().next());
        Map<String, Object> size = cast(reg.get("Size"));
        int sx = Math.abs((int) size.get("x")), sy = Math.abs((int) size.get("y")), sz = Math.abs((int) size.get("z"));
        List<Object> pal = castList(reg.get("BlockStatePalette"));
        String[] names = new String[pal.size()];
        int airIdx = -1;
        for (int i = 0; i < pal.size(); i++) {
            Map<String, Object> e = cast(pal.get(i));
            String n = (String) e.get("Name");
            n = RENAME.getOrDefault(n, n);
            StringBuilder sb = new StringBuilder(n);
            Map<String, Object> props = cast(e.get("Properties"));
            if (props != null && !props.isEmpty()) {
                sb.append('[');
                boolean first = true;
                for (Map.Entry<String, Object> p : new TreeMap<>(props).entrySet()) { if (!first) sb.append(','); first = false; sb.append(p.getKey()).append('=').append(p.getValue()); }
                sb.append(']');
            }
            names[i] = sb.toString();
            if (n.equals("minecraft:air") || n.equals("minecraft:structure_void") || n.equals("minecraft:void_air")) { if (airIdx < 0 || n.equals("minecraft:air")) airIdx = i; }
        }
        for (int i = 0; i < names.length; i++) for (int k = 0; k < turns; k++) names[i] = turnState(names[i]);
        final int ox = sx, oz = sz;                                  // the stored size; the turned one below
        if (turns % 2 == 1) { int sw = sx; sx = sz; sz = sw; }
        final int fsx = sx, fsz = sz, ft = turns;
        java.util.function.IntBinaryOperator tx = (x0, z0) -> switch (ft) { case 1 -> oz - 1 - z0; case 2 -> ox - 1 - x0; case 3 -> z0; default -> x0; };
        java.util.function.IntBinaryOperator tz = (x0, z0) -> switch (ft) { case 1 -> x0; case 2 -> oz - 1 - z0; case 3 -> ox - 1 - x0; default -> z0; };
        long[] bits = (long[]) reg.get("BlockStates");
        int b = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(1, names.length - 1)));
        boolean[] isAir = new boolean[names.length];
        for (int i = 0; i < names.length; i++) isAir[i] = names[i].startsWith("minecraft:air") || names[i].startsWith("minecraft:structure_void") || names[i].startsWith("minecraft:void_air") || names[i].startsWith("minecraft:cave_air");
        int cols = sx * sz;
        int[] count = new int[cols + 1];
        long mask = (1L << b) - 1;
        long vol = (long) sx * sy * sz;
        // pass 1: count per column
        for (long i = 0; i < vol; i++) {
            int v = get(bits, i, b, mask);
            if (v < isAir.length && !isAir[v]) {
                int x0 = (int) (i % ox), z0 = (int) ((i / ox) % oz);
                int x = tx.applyAsInt(x0, z0), z = tz.applyAsInt(x0, z0);
                count[x * fsz + z + 1]++;
            }
        }
        for (int i = 0; i < cols; i++) count[i + 1] += count[i];
        int total = count[cols];
        short[] ys = new short[total], idx = new short[total];
        int[] fill = Arrays.copyOf(count, cols);
        short[] mn = new short[cols], mx = new short[cols];
        Arrays.fill(mn, (short) -1); Arrays.fill(mx, (short) -1);
        int[] layer = new int[sy];
        for (long i = 0; i < vol; i++) {
            int v = get(bits, i, b, mask);
            if (v >= isAir.length || isAir[v]) continue;
            int x0 = (int) (i % ox), z0 = (int) ((i / ox) % oz), y = (int) (i / ((long) ox * oz));
            int x = tx.applyAsInt(x0, z0), z = tz.applyAsInt(x0, z0);
            int c = x * fsz + z, p = fill[c]++;
            ys[p] = (short) y; idx[p] = (short) v;
            if (mn[c] < 0 || y < mn[c]) mn[c] = (short) y;
            if (y > mx[c]) mx[c] = (short) y;
            layer[y]++;
        }
        Schematic s = new Schematic(name, sx, sy, sz, names, count, ys, idx, mn, mx);
        s.floorY = 0;
        for (int y = 0; y < sy; y++) if (layer[y] > cols * 0.3) { s.floorY = y; break; }
        // AUDIT: a floor can be two or three blocks thick (the Fibers base, the ballroom): the ground floor is its TOP layer,
        // or the doorway was "cut" through solid floor and never found the inside.
        while (s.floorY + 1 < sy && layer[s.floorY + 1] > cols * 0.5) s.floorY++;
        return s;
    }

    private static int get(long[] a, long i, int b, long mask) {
        long bit = i * b;
        int w = (int) (bit >>> 6), o = (int) (bit & 63);
        long v = a[w] >>> o;
        if (o + b > 64 && w + 1 < a.length) v |= a[w + 1] << (64 - o);
        return (int) (v & mask);
    }

    @SuppressWarnings("unchecked") private static Map<String, Object> cast(Object o) { return (Map<String, Object>) o; }
    @SuppressWarnings("unchecked") private static List<Object> castList(Object o) { return (List<Object>) o; }

    // ------------------------------------------------------------------ tiny NBT reader

    private static Map<String, Object> readCompound(DataInputStream in) throws IOException {
        Map<String, Object> m = new HashMap<>();
        while (true) {
            int t = in.readUnsignedByte();
            if (t == 0) return m;
            String k = in.readUTF();
            m.put(k, payload(in, t));
        }
    }

    private static Object payload(DataInputStream in, int t) throws IOException {
        switch (t) {
            case 1: return in.readByte();
            case 2: return in.readShort();
            case 3: return in.readInt();
            case 4: return in.readLong();
            case 5: return in.readFloat();
            case 6: return in.readDouble();
            case 7: { int n = in.readInt(); byte[] a = new byte[n]; in.readFully(a); return a; }
            case 8: return in.readUTF();
            case 9: { int et = in.readUnsignedByte(); int n = in.readInt(); List<Object> l = new ArrayList<>(n); for (int i = 0; i < n; i++) l.add(payload(in, et)); return l; }
            case 10: return readCompound(in);
            case 11: { int n = in.readInt(); int[] a = new int[n]; for (int i = 0; i < n; i++) a[i] = in.readInt(); return a; }
            case 12: { int n = in.readInt(); long[] a = new long[n]; for (int i = 0; i < n; i++) a[i] = in.readLong(); return a; }
            default: throw new IOException("bad NBT tag " + t);
        }
    }
}
