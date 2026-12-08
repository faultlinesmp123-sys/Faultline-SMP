#!/usr/bin/env python3
"""The Dune Devourer and the Frostmaw: detailed models + textures (2.0 overhaul).

    python3 tools/worm_models.py <unpacked FaultlineSMP.zip> [--preview tools/previews]

Writes assets/faultline/models/item/{dune,frostmaw,magmaw}_{head,head_open,body,tail}.json (same names the plugin shows, same
size and origin as before: the worm's axis is z, the middle is 8,8; a head's mouth is at +z, a tail's tip at +z) and their
textures under textures/item/worm/. Deterministic: the same input gives the same files.
"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw

T = 64  # texture size


def rng(seed):
    return np.random.default_rng(seed)


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def noise(r, n=T, scale=8):
    """Smooth tileable value noise 0..1."""
    g = r.random((scale, scale))
    out = np.zeros((n, n))
    for y in range(n):
        for x in range(n):
            fx, fy = x * scale / n, y * scale / n
            x0, y0 = int(fx) % scale, int(fy) % scale
            x1, y1 = (x0 + 1) % scale, (y0 + 1) % scale
            tx, ty = fx - int(fx), fy - int(fy)
            tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
            out[y, x] = (g[y0, x0] * (1 - tx) + g[y0, x1] * tx) * (1 - ty) + (g[y1, x0] * (1 - tx) + g[y1, x1] * tx) * ty
    return out


PAL = {
    'dune': dict(dark=(74, 48, 26), mid=(150, 104, 54), light=(214, 172, 98), edge=(246, 222, 150), belly=(226, 196, 138), belly_d=(170, 134, 86),
                 flesh=(120, 28, 30), flesh_l=(206, 70, 60), bone=(244, 232, 200), bone_d=(176, 150, 110), horn=(58, 36, 24), horn_l=(132, 92, 52),
                 glow=(255, 176, 40), glow_l=(255, 240, 150), eye=(255, 96, 20), pit=(40, 24, 14)),
    'frostmaw': dict(dark=(30, 58, 92), mid=(86, 140, 186), light=(170, 214, 240), edge=(240, 250, 255), belly=(214, 234, 246), belly_d=(140, 176, 204),
                     flesh=(24, 40, 100), flesh_l=(90, 130, 220), bone=(236, 248, 255), bone_d=(150, 196, 226), horn=(40, 70, 110), horn_l=(140, 190, 226),
                     glow=(90, 230, 255), glow_l=(230, 255, 255), eye=(120, 255, 255), pit=(14, 26, 48)),
    # the Magmaw (the Nether's worm): blackstone and basalt plates split by molten seams, magma shards on its back
    'magmaw': dict(dark=(28, 22, 26), mid=(62, 50, 56), light=(104, 88, 92), edge=(150, 128, 120), belly=(92, 40, 30), belly_d=(52, 22, 20),
                   flesh=(140, 30, 10), flesh_l=(255, 110, 30), bone=(70, 60, 64), bone_d=(36, 30, 34), horn=(24, 20, 24), horn_l=(84, 72, 76),
                   glow=(255, 110, 20), glow_l=(255, 220, 90), eye=(255, 200, 40), pit=(30, 6, 4), cry_a=(170, 34, 8), cry_b=(255, 196, 70)),
}


def tex_armor(p, seed, head=False):
    r = rng(seed)
    n1, n2 = noise(r, scale=8), noise(r, scale=16)
    im = Image.new('RGB', (T, T))
    px = im.load()
    plate = 16 if not head else 21
    for y in range(T):
        for x in range(T):
            # overlapping shingles: each row of plates is offset by half a plate
            row = y // plate
            ox = (x + (plate // 2 if row % 2 else 0)) % plate
            oy = y % plate
            v = 0.42 + 0.3 * n1[y, x] + 0.16 * n2[y, x]
            v += 0.22 * (1 - oy / plate)                      # each plate is lit at its top edge
            dx = abs(ox - plate / 2) / (plate / 2)
            v -= 0.12 * dx * dx                                # and falls off to its sides
            c = lerp(p['dark'], p['mid'], min(1, max(0, v * 1.5))) if v < 0.66 else lerp(p['mid'], p['light'], min(1, (v - 0.66) * 3))
            if oy == 0 or ox == 0:
                c = lerp(c, p['pit'], 0.75)                    # the seam between plates
            elif oy == 1 or ox == 1:
                c = lerp(c, p['edge'], 0.45)                   # a bright lip under it
            px[x, y] = c
    d = ImageDraw.Draw(im)
    for _ in range(14):                                        # scratches
        x, y = int(r.integers(0, T)), int(r.integers(0, T))
        ln = int(r.integers(3, 9))
        d.line([(x, y), (x + ln, y + int(r.integers(-2, 3)))], fill=lerp(p['dark'], p['pit'], 0.5))
    for _ in range(7):                                         # glowing pores
        x, y = int(r.integers(2, T - 2)), int(r.integers(2, T - 2))
        px[x, y] = p['glow_l']
        for ax, ay in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            px[x + ax, y + ay] = lerp(px[x + ax, y + ay], p['glow'], 0.6)
    return im


def tex_belly(p, seed):
    r = rng(seed)
    n1 = noise(r, scale=8)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            rib = (y % 8) / 8
            v = 0.45 + 0.35 * math.sin(rib * math.pi) + 0.2 * n1[y, x]
            c = lerp(p['belly_d'], p['belly'], min(1, max(0, v)))
            if y % 8 == 0:
                c = lerp(c, p['dark'], 0.55)
            px[x, y] = c
    return im


def tex_maw(p, seed):
    r = rng(seed)
    n1 = noise(r, scale=8)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            d = math.hypot(x - T / 2 + 0.5, y - T / 2 + 0.5) / (T / 2)
            ring = 0.5 + 0.5 * math.sin(d * 18)
            v = 0.25 + 0.45 * ring * (1 - 0.5 * d) + 0.25 * n1[y, x]
            c = lerp(p['pit'], p['flesh'], min(1, v * 1.6)) if v < 0.6 else lerp(p['flesh'], p['flesh_l'], min(1, (v - 0.6) * 2.5))
            if d < 0.22:
                c = lerp(c, (0, 0, 0), 0.8)                    # the throat
            px[x, y] = c
    for _ in range(18):                                        # wet highlights
        x, y = int(r.integers(0, T)), int(r.integers(0, T))
        px[x, y] = lerp(px[x, y], (255, 255, 255), 0.5)
    return im


def tex_grad(p, seed, a, b, ridges=True, tip=None):
    r = rng(seed)
    n1 = noise(r, scale=16)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            v = y / (T - 1) * 0.75 + 0.25 * n1[y, x]
            c = lerp(p[b], p[a], min(1, max(0, v)))
            if ridges and x % 8 == 0:
                c = lerp(c, p['pit'], 0.35)
            if ridges and x % 8 == 1:
                c = lerp(c, p['edge'], 0.25)
            if tip and y < 6:
                c = lerp(c, p[tip], (6 - y) / 6 * 0.8)
            px[x, y] = c
    return im


def tex_eye(p, seed):
    im = Image.new('RGB', (T, T), p['pit'])
    px = im.load()
    for y in range(T):
        for x in range(T):
            d = math.hypot((x - T / 2 + 0.5) / (T * 0.46), (y - T / 2 + 0.5) / (T * 0.40))
            if d < 1:
                c = lerp(p['glow_l'], p['eye'], min(1, d * 1.2))
                if d > 0.82:
                    c = lerp(c, p['pit'], (d - 0.82) / 0.18)
                if abs(x - T / 2 + 0.5) < 3.2 * (1 - (abs(y - T / 2 + 0.5) / (T * 0.36)) ** 2):
                    c = (10, 6, 6)                              # a slit pupil
                px[x, y] = c
    px[T // 2 - 8, T // 2 - 9] = (255, 255, 255)
    px[T // 2 - 7, T // 2 - 9] = (255, 255, 255)
    px[T // 2 - 8, T // 2 - 8] = (255, 255, 255)
    return im


def tex_glow(p, seed):
    r = rng(seed)
    n1 = noise(r, scale=16)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            v = 0.5 + 0.5 * math.sin((x + y * 0.5) * 0.4) * 0.5 + 0.4 * n1[y, x]
            px[x, y] = lerp(p['glow'], p['glow_l'], min(1, max(0, v)))
    return im


def tex_crystal(p, seed):
    r = rng(seed)
    n1 = noise(r, scale=4)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            facet = ((x + y) // 9 + (x - y) // 13) % 3
            v = 0.3 + 0.25 * facet + 0.3 * n1[y, x]
            px[x, y] = lerp(p.get('cry_a', p['mid']), p.get('cry_b', p['edge']), min(1, v))
    return im


# ------------------------------------------------------------------ geometry

class Model:
    def __init__(self, pre):
        self.pre, self.els = pre, []
        self.n = 0

    def box(self, a, b, tex, down=None, rot=None, faces='nsewud'):
        """A box from a to b, every face cut from `tex` at the box's own size (so the texel size is the same everywhere)."""
        self.n += 1
        w, h, d = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        dims = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
        f = {}
        for i, name in enumerate(dims):
            if name[0] not in faces:
                continue
            fw, fh = dims[name]
            s = min(1.0, 16.0 / max(fw, fh, 0.01))
            fw, fh = max(0.5, fw * s), max(0.5, fh * s)
            u0 = ((self.n * 5 + i * 3) % 8) * (16 - fw) / 8.0
            v0 = ((self.n * 3 + i * 7) % 8) * (16 - fh) / 8.0
            f[name] = {'texture': '#' + (down if name == 'down' and down else tex), 'uv': [round(u0, 3), round(v0, 3), round(u0 + fw, 3), round(v0 + fh, 3)]}
        e = {'from': [round(v, 3) for v in a], 'to': [round(v, 3) for v in b], 'faces': f}
        if rot:
            e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': [round(v, 3) for v in rot[2]]}
        self.els.append(e)

    def both(self, a, b, tex, rot=None, **kw):
        """The same box mirrored left and right (x about 8)."""
        self.box(a, b, tex, rot=rot, **kw)
        ma, mb = [16 - b[0], a[1], a[2]], [16 - a[0], b[1], b[2]]
        mrot = None
        if rot:
            ang = -rot[0] if rot[1] in ('y', 'z') else rot[0]
            mrot = (ang, rot[1], [16 - rot[2][0], rot[2][1], rot[2][2]])
        self.box(ma, mb, tex, rot=mrot, **kw)

    def json(self):
        t = {k: f'faultline:item/worm/{self.pre}_{k}' for k in TEX}
        t['particle'] = t['armor']
        return {'textures': t, 'elements': self.els}


TEX = ['armor', 'head', 'belly', 'maw', 'fang', 'spine', 'eye', 'glow', 'crystal']


def trunk(m, z0, z1, r, tex='armor'):
    """A rounded length of worm: a wide box and a tall box round the same middle."""
    m.box([8 - r, 8 - r * 0.72, z0], [8 + r, 8 + r * 0.72, z1], tex, down='belly')
    m.box([8 - r * 0.72, 8 - r, z0], [8 + r * 0.72, 8 + r, z1], tex, down='belly')


def collar(m, z0, z1, r, tex='armor'):
    m.box([8 - r, 8 - r * 0.7, z0], [8 + r, 8 + r * 0.7, z1], tex, down='belly')
    m.box([8 - r * 0.7, 8 - r, z0], [8 + r * 0.7, 8 + r, z1], tex, down='belly')


def body(pre):
    m = Model(pre)
    frost = pre != 'dune'     # the Frostmaw's ice crystals = the Magmaw's molten shards
    trunk(m, 0, 16, 6.0)
    collar(m, 0.4, 5.4, 6.9)                 # the front plate overlaps the one behind it
    collar(m, 9.2, 14.6, 6.5)
    # the glowing flesh between the plates
    m.box([8 - 6.25, 8 - 4.5, 6.2], [8 + 6.25, 8 + 4.5, 8.4], 'glow')
    m.box([8 - 4.5, 8 - 6.25, 6.2], [8 + 4.5, 8 + 6.25, 8.4], 'glow')
    # belly: a plate with four ribs
    m.box([4.2, 0.9, 1], [11.8, 2.2, 15], 'belly')
    for z in (1.6, 5.2, 8.8, 12.4):
        m.box([3.4, 0.5, z], [12.6, 1.5, z + 1.6], 'belly')
    # dorsal ridge: a keel, a big spike on the front plate, a small one on the back plate
    m.box([6.4, 13.6, 0.8], [9.6, 15.2, 15.2], 'head')
    m.box([7, 14.8, 1.6], [9, 18.6, 5.2], 'spine', rot=(-22.5, 'x', [8, 14.8, 3.4]))
    m.box([7.5, 18.2, 0.6], [8.5, 21.4, 2.8], 'fang', rot=(-22.5, 'x', [8, 14.8, 3.4]))
    m.box([7.2, 14.6, 10.2], [8.8, 17.4, 13], 'spine', rot=(-22.5, 'x', [8, 14.6, 11.6]))
    # flank spikes: two a side on the front plate, one on the back plate, swept back
    m.both([-1.6, 9.2, 1.8], [1.4, 11, 4.6], 'spine', rot=(22.5, 'z', [1.4, 10, 3.2]))
    m.both([-3.6, 9.7, 2.4], [-1.4, 10.6, 4], 'fang', rot=(22.5, 'z', [1.4, 10, 3.2]))
    m.both([-1.2, 5.4, 2.2], [1.4, 7, 4.8], 'spine', rot=(-22.5, 'z', [1.4, 6.2, 3.5]))
    m.both([-0.6, 7.4, 10.4], [1.8, 8.8, 12.8], 'spine')
    # plate studs
    for z in (1.4, 3.6):
        m.both([2.6, 12.6, z], [4.2, 13.8, z + 1.4], 'head')
    # feelers under the flanks
    for z in (2.4, 11):
        m.both([2.2, -0.8, z], [3.4, 2, z + 1.2], 'spine', rot=(22.5, 'z', [2.8, 2, z + 0.6]))
    if frost:  # ice crystals growing out of the back
        m.box([4.4, 13.4, 6], [6.4, 17.4, 8], 'crystal', rot=(22.5, 'z', [5.4, 13.4, 7]))
        m.box([9.6, 13.4, 7.2], [11.2, 16.6, 8.8], 'crystal', rot=(-22.5, 'z', [10.4, 13.4, 8]))
        m.both([0.4, 11.6, 11], [2, 14.6, 12.6], 'crystal', rot=(45, 'z', [1.2, 11.6, 11.8]))
        m.box([7.2, 15.2, 6.4], [8.8, 19.6, 8], 'crystal', rot=(45, 'y', [8, 15.2, 7.2]))
    else:      # sand-worn bone knobs
        m.both([3.2, 13.2, 6.4], [5, 14.6, 8.2], 'fang')
        m.both([0.6, 3.4, 10.6], [2.2, 4.8, 12.4], 'fang')
    return m


def head(pre, opened):
    m = Model(pre)
    frost = pre != 'dune'     # the Frostmaw's ice crystals = the Magmaw's molten shards
    # the skull: wide at the back, stepping in toward the snout
    trunk(m, 0, 8, 6.6, 'head')
    collar(m, 0.3, 4.2, 7.3, 'armor')
    trunk(m, 8, 12.5, 5.6, 'head')
    m.box([3.4, 4.2, 12.5], [12.6, 11.8, 14.6], 'head')
    # the gullet (seen from the front, and wide open when it roars)
    m.box([4.2, 4.8, 14.4], [11.8, 11.2, 15], 'maw')
    # crown: a keel and a row of three back-swept crests
    m.box([6.2, 14.2, 0.4], [9.8, 15.8, 10.4], 'armor')
    for i, z in enumerate((0.8, 4.2, 7.4)):
        hgt = 5.6 - i * 1.2
        m.box([7, 15.4, z], [9, 15.4 + hgt, z + 2.6], 'spine', rot=(-22.5, 'x', [8, 15.4, z + 1.3]))
    m.box([7.5, 20.4, -0.4], [8.5, 23.4, 1.4], 'fang', rot=(-22.5, 'x', [8, 15.4, 2.1]))
    # horns: thick at the root, two steps out and back
    m.both([-0.6, 11.4, 0.6], [2.8, 14.4, 4], 'spine', rot=(22.5, 'z', [2.8, 12.9, 2.3]))
    m.both([-3.2, 12.6, -0.6], [0, 14.8, 2.4], 'spine', rot=(22.5, 'z', [2.8, 12.9, 2.3]))
    m.both([-5.2, 13.4, -1.8], [-3, 14.8, 0.2], 'fang', rot=(22.5, 'z', [2.8, 12.9, 2.3]))
    # brow ridges over three eyes a side
    m.both([0.6, 10.6, 5.2], [3.6, 12, 12.4], 'armor')
    m.both([0.3, 8.4, 6.2], [1.5, 10.4, 8.4], 'eye', faces='nsewud')
    m.both([0.9, 8.2, 9.2], [2.1, 9.8, 10.8], 'eye')
    m.both([1.7, 8, 11.4], [2.7, 9.2, 12.4], 'eye')
    # cheek plates and the glowing gill slits behind them
    m.both([0.2, 4.2, 1], [1.8, 8, 6.4], 'armor')
    for z in (1.6, 3.2, 4.8):
        m.both([-0.1, 5, z], [0.5, 7.2, z + 0.8], 'glow')
    # the four mandibles. Closed they meet at the front; open they splay wide and the lower jaw drops.
    sp = 2.6 if opened else 0.0     # how far each one is pushed out
    ang = 22.5 if opened else 0
    for top in (True, False):
        y0, y1 = (9.4, 12.2) if top else (3.8, 6.6)
        dy = (1.6 if top else -1.6) * (1 if opened else 0)
        m.both([0.2 - sp, y0 + dy, 9.4], [3.6 - sp, y1 + dy, 16.6], 'spine', rot=(ang, 'y', [3.6 - sp, (y0 + y1) / 2 + dy, 9.4]) if opened else None)
        m.both([0.6 - sp, y0 + 0.5 + dy, 16.2], [3 - sp, y1 - 0.5 + dy, 20.2], 'fang', rot=(ang, 'y', [3.6 - sp, (y0 + y1) / 2 + dy, 9.4]) if opened else None)
        m.both([1.2 - sp, y0 + 0.9 + dy, 19.8], [2.6 - sp, y1 - 0.9 + dy, 22.5], 'fang', rot=(ang, 'y', [3.6 - sp, (y0 + y1) / 2 + dy, 9.4]) if opened else None)
        # serrations along the inner edge
        for z in (11, 13, 15):
            m.both([3.4 - sp, (y0 + y1) / 2 - 0.5 + dy, z], [4.6 - sp, (y0 + y1) / 2 + 0.5 + dy, z + 1], 'fang')
    # the lower jaw
    jy = -3.0 if opened else 0.0
    m.box([3.6, 1.4 + jy, 4.6], [12.4, 3.6 + jy, 15.6], 'head', down='belly')
    m.box([4.4, 0.6 + jy, 6], [11.6, 1.6 + jy, 14], 'belly')
    for x in (4.2, 6.2, 8.6, 10.6):
        m.box([x, 3.4 + jy, 14.2], [x + 1.2, 5.6 + jy, 15.4], 'fang')
    for x in (5.2, 9.6):
        m.box([x, 3.4 + jy, 11.6], [x + 1.2, 5 + jy, 12.8], 'fang')
    # upper teeth
    for x in (4.2, 6.2, 8.6, 10.6):
        m.box([x, 10.2, 14.4], [x + 1.2, 12.2, 15.6], 'fang', rot=None)
    if opened:  # the inside of the mouth: flesh, two rings of teeth, a glowing throat
        m.box([3.8, 1.2, 8.6], [12.2, 4.6, 14.2], 'maw')
        m.box([5.2, 5.4, 12.6], [10.8, 10.4, 13.4], 'glow')
        for x, y in ((4.6, 5), (4.6, 10), (10.4, 5), (10.4, 10), (7.5, 4.4), (7.5, 10.6)):
            m.box([x, y, 13.6], [x + 1, y + 1, 15.4], 'fang')
        m.box([6.6, 0.4, 9.4], [9.4, 1.6, 15.2], 'maw')     # the tongue
    if frost:
        m.both([1.2, 13.8, 5], [3, 18.2, 6.8], 'crystal', rot=(22.5, 'z', [2.1, 13.8, 5.9]))
        m.both([3.6, 14.6, 8.4], [5, 17.6, 9.8], 'crystal', rot=(-22.5, 'x', [4.3, 14.6, 9.1]))
        m.box([7.2, 1.2 + jy - 2.4, 13], [8.8, 1.6 + jy, 14.4], 'crystal')        # an icicle beard
        m.both([4.6, 1.2 + jy - 1.6, 12.4], [5.8, 1.6 + jy, 13.6], 'crystal')
    else:
        m.both([2.4, 13.6, 6.4], [4.2, 15.4, 8.2], 'fang')                         # bone studs on the crown
        m.box([7.2, 0.2 + jy - 1.2, 12.6], [8.8, 1 + jy, 14.2], 'fang')            # a chin spike
    return m


def tail(pre):
    m = Model(pre)
    frost = pre != 'dune'     # the Frostmaw's ice crystals = the Magmaw's molten shards
    trunk(m, 0, 8, 5.4)
    collar(m, 0.4, 4.6, 6.1)
    m.box([8 - 5.6, 8 - 4, 5.4], [8 + 5.6, 8 + 4, 7], 'glow')
    m.box([8 - 4, 8 - 5.6, 5.4], [8 + 4, 8 + 5.6, 7], 'glow')
    trunk(m, 8, 15, 4.0)
    collar(m, 8.4, 11.6, 4.6)
    trunk(m, 15, 21, 2.7, 'head')
    trunk(m, 21, 25, 1.9, 'spine')
    # the club: a knot of armour with a glowing seam, then the barb
    collar(m, 23.4, 27.4, 3.4, 'armor')
    m.box([8 - 3.1, 8 - 2.2, 25], [8 + 3.1, 8 + 2.2, 26], 'glow')
    m.box([8 - 2.2, 8 - 3.1, 25], [8 + 2.2, 8 + 3.1, 26], 'glow')
    m.box([7, 7, 27.4], [9, 9, 30.4], 'spine')
    m.box([7.4, 7.4, 30], [8.6, 8.6, 32], 'fang')
    # four hooks round the club, raked back toward the body
    m.both([3.2, 7.2, 23], [5, 8.8, 26], 'fang', rot=(-22.5, 'y', [5, 8, 26]))
    m.box([7.2, 11, 23], [8.8, 12.8, 26], 'fang', rot=(22.5, 'x', [8, 11, 26]))
    m.box([7.2, 3.2, 23], [8.8, 5, 26], 'fang', rot=(-22.5, 'x', [8, 5, 26]))
    # dorsal fins getting smaller down the tail
    m.box([7, 13, 1.4], [9, 17, 4.6], 'spine', rot=(-22.5, 'x', [8, 13, 3]))
    m.box([7.3, 11.6, 9], [8.7, 14.6, 11.6], 'spine', rot=(-22.5, 'x', [8, 11.6, 10.3]))
    m.box([7.5, 10.4, 16], [8.5, 12.6, 18], 'spine', rot=(-22.5, 'x', [8, 10.4, 17]))
    m.both([0.6, 7.2, 1.6], [2.8, 8.8, 4.2], 'spine')
    m.both([2.6, 7.3, 9], [4.2, 8.7, 11.2], 'spine')
    m.box([4.6, 2, 1], [11.4, 3, 7.4], 'belly')
    if frost:
        m.both([5.2, 10, 24], [6.6, 13.4, 25.4], 'crystal', rot=(45, 'z', [5.9, 10, 24.7]))
        m.box([7.2, 12.6, 5.6], [8.8, 16.4, 7.2], 'crystal', rot=(45, 'y', [8, 12.6, 6.4]))
    else:
        m.both([4, 11.4, 12.4], [5.4, 12.6, 13.8], 'fang')
    return m


# ------------------------------------------------------------------ preview

def corners(e):
    a, b = e['from'], e['to']
    pts = [(x, y, z) for x in (a[0], b[0]) for y in (a[1], b[1]) for z in (a[2], b[2])]
    r = e.get('rotation')
    if r:
        ang, ax, o = math.radians(r['angle']), r['axis'], r['origin']
        out = []
        for x, y, z in pts:
            x, y, z = x - o[0], y - o[1], z - o[2]
            c, s = math.cos(ang), math.sin(ang)
            if ax == 'x':
                y, z = y * c - z * s, y * s + z * c
            elif ax == 'y':
                x, z = x * c + z * s, -x * s + z * c
            else:
                x, y = x * c - y * s, x * s + y * c
            out.append((x + o[0], y + o[1], z + o[2]))
        pts = out
    return pts


FACE = {'west': (0, 1, 3, 2), 'east': (4, 5, 7, 6), 'down': (0, 1, 5, 4), 'up': (2, 3, 7, 6), 'north': (0, 2, 6, 4), 'south': (1, 3, 7, 5)}
SHADE = {'up': 1.0, 'down': 0.45, 'north': 0.7, 'south': 0.78, 'east': 0.62, 'west': 0.86}


def render(model, texs, yaw=35, size=420, scale=11):
    im = Image.new('RGB', (size, size), (24, 26, 34))
    d = ImageDraw.Draw(im)
    ya, pa = math.radians(yaw), math.radians(24)
    faces = []
    mean = {k: tuple(int(v) for v in np.asarray(t).reshape(-1, 3).mean(axis=0)) for k, t in texs.items()}
    for e in model['elements']:
        pts = corners(e)
        pr = []
        for x, y, z in pts:
            x, y, z = x - 8, y - 8, z - 12
            x, z = x * math.cos(ya) + z * math.sin(ya), -x * math.sin(ya) + z * math.cos(ya)
            y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
            pr.append((size / 2 + x * scale, size / 2 - y * scale, z))
        for name, idx in FACE.items():
            if name not in e['faces']:
                continue
            c = mean[e['faces'][name]['texture'][1:]]
            depth = sum(pr[i][2] for i in idx) / 4
            faces.append((depth, [(pr[i][0], pr[i][1]) for i in idx], tuple(int(v * SHADE[name]) for v in c)))
    for _, poly, c in sorted(faces, key=lambda f: -f[0]):
        d.polygon(poly, fill=c, outline=tuple(max(0, v - 30) for v in c))
    return im


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    pack = sys.argv[1]
    prev = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
    mdir = os.path.join(pack, 'assets/faultline/models/item')
    tdir = os.path.join(pack, 'assets/faultline/textures/item/worm')
    os.makedirs(tdir, exist_ok=True)
    sheets = []
    for k, pre in enumerate(('dune', 'frostmaw', 'magmaw')):
        p = PAL[pre]
        s = 1000 * (k + 1)
        texs = {'armor': tex_armor(p, s + 1), 'head': tex_armor(p, s + 2, head=True), 'belly': tex_belly(p, s + 3), 'maw': tex_maw(p, s + 4),
                'fang': tex_grad(p, s + 5, 'bone', 'bone_d', tip='edge'), 'spine': tex_grad(p, s + 6, 'horn_l', 'horn'), 'eye': tex_eye(p, s + 7),
                'glow': tex_glow(p, s + 8), 'crystal': tex_crystal(p, s + 9)}
        for name, im in texs.items():
            im.save(os.path.join(tdir, f'{pre}_{name}.png'), optimize=True)
        models = {'body': body(pre), 'head': head(pre, False), 'head_open': head(pre, True), 'tail': tail(pre)}
        for name, m in models.items():
            with open(os.path.join(mdir, f'{pre}_{name}.json'), 'w') as f:
                json.dump(m.json(), f, separators=(',', ':'))
            # the item definition the plugin's item_model points at (faultline:<pre>_<name>); without it the client
            # draws nothing / a missing model (the Magmaw shipped without these)
            idir = os.path.join(pack, 'assets/faultline/items')
            os.makedirs(idir, exist_ok=True)
            with open(os.path.join(idir, f'{pre}_{name}.json'), 'w') as f:
                json.dump({'model': {'type': 'minecraft:model', 'model': f'faultline:item/{pre}_{name}'}}, f, indent=1)
            print(f'{pre}_{name}: {len(m.els)} boxes')
            if prev:
                sheets.append(render(m.json(), texs, yaw=40))
                sheets.append(render(m.json(), texs, yaw=140))
    if prev:
        os.makedirs(prev, exist_ok=True)
        w = sheets[0].width
        out = Image.new('RGB', (w * 4, w * ((len(sheets) + 3) // 4)))
        for i, s in enumerate(sheets):
            out.paste(s, ((i % 4) * w, (i // 4) * w))
        out.save(os.path.join(prev, 'worm_models.png'))
        print('preview:', os.path.join(prev, 'worm_models.png'))


if __name__ == '__main__':
    main()
