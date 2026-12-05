#!/usr/bin/env python3
"""The Dune worms' birds as jointed rigs: the Vulture, the Snow Owl and the Cinder Wraith (Bosses 2.0 overhaul).

    python3 tools/bird_models.py <unpacked FaultlineSMP.zip> [--preview tools/previews]

Each bird is 8 item models, `faultline:bird/<sp>_<part>` (body, head, tail, legs, wing_in_l/_r, wing_out_l/_r), every one
modelled round ITS OWN JOINT at model (8, 8, 8) in the rig frame (+x = the bird's left, +y up, +z forward, 1 px = 1/16 block
at scale 1). The plugin (FaultlineBosses `BirdRig`) chains them: shoulder -> wrist, neck, tail base, hips. Keep JOINTS here
and `BirdRig.Species` in step. Textures go to textures/item/bird/<sp>_<tex>.png. Deterministic.
"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw

T = 32

# joints (rig px from the body joint); Java mirrors these in BirdRig.Species
JOINTS = {
    'vulture': dict(shoulder=(2.6, 1.2, 1.4), wrist=9.5, neck=(0, 1.4, 4.4), tail=(0, 0.4, -5.2), hip=(0, -2.1, -0.6)),
    'snow_owl': dict(shoulder=(3.0, 1.4, 0.8), wrist=7.0, neck=(0, 2.4, 2.4), tail=(0, 0.2, -4.2), hip=(0, -2.6, -0.2)),
    'cinder_wraith': dict(shoulder=(2.4, 1.2, 1.4), wrist=9.0, neck=(0, 1.3, 4.4), tail=(0, 0.4, -5.0), hip=(0, -2.0, -0.6)),
}

PAL = {
    'vulture': dict(f0=(34, 26, 22), f1=(70, 52, 40), f2=(112, 86, 64), edge=(168, 140, 108), belly=(92, 70, 54), ruff=(232, 220, 196),
                    ruff_d=(176, 160, 136), skin=(196, 92, 86), skin_d=(130, 48, 52), beak=(230, 214, 176), beak_d=(60, 44, 36),
                    eye=(250, 196, 40), leg=(176, 170, 156), leg_d=(96, 92, 86), claw=(30, 26, 24), glow=None),
    'snow_owl': dict(f0=(196, 198, 204), f1=(232, 234, 238), f2=(250, 250, 252), edge=(255, 255, 255), belly=(244, 244, 246), ruff=(255, 255, 255),
                     ruff_d=(214, 218, 226), skin=(240, 240, 244), skin_d=(200, 204, 212), beak=(40, 40, 46), beak_d=(14, 14, 18),
                     eye=(255, 214, 30), leg=(246, 246, 248), leg_d=(200, 204, 212), claw=(24, 24, 28), glow=None, spot=(38, 38, 44)),
    'cinder_wraith': dict(f0=(14, 12, 14), f1=(34, 28, 30), f2=(58, 48, 48), edge=(255, 120, 30), belly=(40, 30, 30), ruff=(70, 56, 52),
                          ruff_d=(30, 24, 24), skin=(214, 200, 176), skin_d=(130, 116, 100), beak=(196, 182, 160), beak_d=(70, 60, 54),
                          eye=(255, 150, 20), leg=(150, 136, 120), leg_d=(70, 60, 54), claw=(20, 16, 16), glow=(255, 110, 20)),
}
TEX = ['feather', 'covert', 'flight', 'belly', 'ruff', 'skin', 'beak', 'eye', 'leg', 'glow']


def rng(seed):
    return np.random.default_rng(seed)


def lerp(a, b, t):
    t = min(1.0, max(0.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def noise(r, scale=8):
    g = r.random((scale, scale))
    out = np.zeros((T, T))
    for y in range(T):
        for x in range(T):
            fx, fy = x * scale / T, y * scale / T
            x0, y0 = int(fx) % scale, int(fy) % scale
            x1, y1 = (x0 + 1) % scale, (y0 + 1) % scale
            tx, ty = fx - int(fx), fy - int(fy)
            tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
            out[y, x] = (g[y0, x0] * (1 - tx) + g[y0, x1] * tx) * (1 - ty) + (g[y1, x0] * (1 - tx) + g[y1, x1] * tx) * ty
    return out


def tex_feather(p, seed, rows=4, lo='f0', hi='f2', speckle=False):
    """Overlapping rows of rounded feather tips, each lit at its top, with a dark shaft line."""
    r = rng(seed)
    n = noise(r, 8)
    im = Image.new('RGB', (T, T))
    px = im.load()
    h = T // rows
    w = 6
    for y in range(T):
        for x in range(T):
            row = y // h
            ox = (x + (w // 2 if row % 2 else 0)) % w
            oy = y % h
            v = 0.35 + 0.35 * n[y, x] + 0.35 * (1 - oy / h)
            v -= 0.25 * ((ox - w / 2) / (w / 2)) ** 2
            c = lerp(p[lo], p[hi], v)
            if ox == w // 2 and oy > 1:
                c = lerp(c, p['f0'], 0.35)                      # the shaft
            if oy == h - 1 or (oy >= h - 2 and abs(ox - w / 2) > 2.2):
                c = lerp(c, p['f0'], 0.7)                       # the shadow under the next row's tips
            px[x, y] = c
    if p.get('glow'):
        for _ in range(16):                                     # embers glowing in the char
            x, y = int(r.integers(0, T)), int(r.integers(0, T))
            px[x, y] = p['glow']
    if speckle and p.get('spot'):
        for _ in range(40):
            x, y = int(r.integers(0, T)), int(r.integers(0, T))
            px[x, y] = p['spot']
            if r.random() < 0.5:
                px[(x + 1) % T, y] = p['spot']
    return im


def tex_flight(p, seed, speckle=False):
    """Long flight feathers: vertical vanes with a pale shaft and lighter (or burning) edges."""
    r = rng(seed)
    n = noise(r, 6)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            ox = x % 4
            v = 0.25 + 0.4 * n[y, x] + 0.2 * (y / T)
            c = lerp(p['f0'], p['f1'], v)
            if ox == 0:
                c = lerp(c, p['f0'], 0.6)
            elif ox == 2:
                c = lerp(c, p['edge'], 0.22)
            if y > T - 4:
                c = lerp(c, p['edge'], 0.55 if p.get('glow') else 0.3)  # the tips
            px[x, y] = c
    if speckle and p.get('spot'):
        for _ in range(30):
            x, y = int(r.integers(0, T)), int(r.integers(0, T))
            px[x, y] = p['spot']
    return im


def tex_flat(p, seed, a, b, grain=0.5, spots=None):
    r = rng(seed)
    n = noise(r, 8)
    n2 = noise(r, 16)
    im = Image.new('RGB', (T, T))
    px = im.load()
    for y in range(T):
        for x in range(T):
            px[x, y] = lerp(p[a], p[b], 0.5 + grain * (n[y, x] - 0.5) + 0.3 * (n2[y, x] - 0.5))
    if spots:
        for _ in range(spots[1]):
            x, y = int(r.integers(0, T)), int(r.integers(0, T))
            px[x, y] = p[spots[0]]
    return im


def tex_eye(p):
    im = Image.new('RGB', (T, T), p['eye'])
    d = ImageDraw.Draw(im)
    d.rectangle([10, 10, 21, 21], fill=(10, 8, 8))
    d.rectangle([12, 12, 15, 15], fill=(255, 255, 255) if not p.get('glow') else (255, 230, 140))
    return im


def tex_glow(p):
    c = p.get('glow') or p['eye']
    im = Image.new('RGB', (T, T), c)
    d = ImageDraw.Draw(im)
    for i in range(0, T, 4):
        d.line([(i, 0), (i, T)], fill=lerp(c, (255, 240, 180), 0.5))
    return im


class Model:
    def __init__(self, sp):
        self.sp, self.els, self.n = sp, [], 0

    def box(self, a, b, tex, rot=None, down=None):
        """a/b in RIG px round the joint (the model's own 8,8,8 is the joint)."""
        self.n += 1
        a = [a[0] + 8, a[1] + 8, a[2] + 8]
        b = [b[0] + 8, b[1] + 8, b[2] + 8]
        w, h, d = b[0] - a[0], b[1] - a[1], b[2] - a[2]
        dims = {'north': (w, h), 'south': (w, h), 'east': (d, h), 'west': (d, h), 'up': (w, d), 'down': (w, d)}
        f = {}
        for i, name in enumerate(dims):
            fw, fh = dims[name]
            s = min(1.0, 16.0 / max(fw, fh, 0.01))
            fw, fh = max(0.4, fw * s), max(0.4, fh * s)
            u0 = ((self.n * 5 + i * 3) % 8) * (16 - fw) / 8.0
            v0 = ((self.n * 3 + i * 7) % 8) * (16 - fh) / 8.0
            t = down if (name == 'down' and down) else tex
            f[name] = {'texture': '#' + t, 'uv': [round(u0, 3), round(v0, 3), round(u0 + fw, 3), round(v0 + fh, 3)]}
        e = {'from': [round(v, 3) for v in a], 'to': [round(v, 3) for v in b], 'faces': f}
        if rot:
            o = rot[2]
            e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': [round(o[0] + 8, 3), round(o[1] + 8, 3), round(o[2] + 8, 3)]}
        self.els.append(e)

    def pair(self, a, b, tex, rot=None, down=None):
        """Left and right (mirrored in x)."""
        self.box(a, b, tex, rot, down)
        mrot = None
        if rot:
            ang = -rot[0] if rot[1] in ('y', 'z') else rot[0]
            mrot = (ang, rot[1], (-rot[2][0], rot[2][1], rot[2][2]))
        self.box((-b[0], a[1], a[2]), (-a[0], b[1], b[2]), tex, mrot, down)

    def mirrored(self):
        """A copy mirrored in x (the right wing from the left)."""
        m = Model(self.sp)
        for e in self.els:
            a, b = e['from'], e['to']
            ne = {'from': [16 - b[0], a[1], a[2]], 'to': [16 - a[0], b[1], b[2]], 'faces': {}}
            for k, v in e['faces'].items():
                k2 = {'east': 'west', 'west': 'east'}.get(k, k)
                u = v['uv']
                ne['faces'][k2] = {'texture': v['texture'], 'uv': [u[2], u[1], u[0], u[3]]}
            if 'rotation' in e:
                r = e['rotation']
                ang = -r['angle'] if r['axis'] in ('y', 'z') else r['angle']
                ne['rotation'] = {'angle': ang, 'axis': r['axis'], 'origin': [16 - r['origin'][0], r['origin'][1], r['origin'][2]]}
            m.els.append(ne)
        return m

    def json(self):
        t = {k: f'faultline:item/bird/{self.sp}_{k}' for k in TEX}
        t['particle'] = t['feather']
        return {'textures': t, 'elements': self.els}


# ------------------------------------------------------------------ the parts

def body(sp):
    m = Model(sp)
    if sp == 'snow_owl':
        m.box((-3.2, -3.0, -4.2), (3.2, 2.8, 3.0), 'feather', down='belly')     # a round barrel
        m.box((-3.6, -2.4, -3.4), (3.6, 2.2, 2.4), 'belly')
        m.box((-2.6, -3.4, -2.4), (2.6, -2.6, 2.6), 'belly')                   # fluffy breast
        m.box((-2.8, 1.8, -3.8), (2.8, 3.1, 1.8), 'covert')                    # the back
        return m
    wraith = sp == 'cinder_wraith'
    m.box((-2.8, -2.2, -5.4), (2.8, 2.2, 3.6), 'feather', down='belly')
    m.box((-2.2, -2.7, -4.4), (2.2, -1.9, 3.0), 'belly')                       # the keel
    m.box((-2.3, 1.9, -4.8), (2.3, 2.9, 2.0), 'covert')                        # the back mantle
    m.box((-1.6, 2.6, -2.8), (1.6, 3.2, 0.6), 'feather')                       # its hump
    if wraith:
        for z in (-3.6, -1.8, 0.0, 1.8):                                        # bare ribs burning through the char
            m.box((-3.0, -1.4, z), (3.0, 1.0, z + 0.5), 'skin')
        m.box((-0.5, 0.6, -5.0), (0.5, 3.1, 3.0), 'glow')                       # the burning spine
    else:
        # the RUFF: a collar of pale down round the base of the bare neck
        m.box((-3.3, -1.6, 2.6), (3.3, 2.6, 4.8), 'ruff')
        m.box((-2.6, -2.2, 3.4), (2.6, 3.2, 5.2), 'ruff')
        m.pair((2.6, -0.8, 3.0), (3.6, 1.8, 4.6), 'ruff')
    return m


def head(sp):
    m = Model(sp)
    if sp == 'snow_owl':
        m.box((-3.4, -0.4, -2.4), (3.4, 5.6, 2.6), 'feather')                   # the big round head (its neck is inside)
        m.box((-3.0, 0.2, 2.4), (3.0, 5.0, 3.2), 'ruff')                        # the facial disc
        m.pair((0.6, 2.4, 3.0), (2.4, 4.2, 3.5), 'eye')                         # huge yellow eyes
        m.pair((0.4, 4.0, 3.0), (2.6, 4.6, 3.6), 'belly')                       # brows
        m.box((-0.6, 1.0, 3.1), (0.6, 2.6, 4.2), 'beak')                        # a little hooked beak in the down
        m.box((-0.4, 0.6, 3.6), (0.4, 1.2, 4.3), 'beak')
        m.pair((2.4, 4.6, -1.0), (3.6, 6.0, 1.2), 'covert')                     # soft crown tufts
        return m
    wraith = sp == 'cinder_wraith'
    neck = 'skin' if not wraith else 'leg'
    m.box((-0.8, -0.6, -0.4), (0.8, 0.9, 2.6), neck)                            # the long bare neck, rising
    m.box((-0.75, 0.3, 2.0), (0.75, 1.9, 3.6), neck)
    m.box((-1.4, 1.1, 2.8), (1.4, 3.6, 6.2), 'skin')                            # the bald head / the skull
    m.box((-1.1, 3.5, 3.2), (1.1, 3.9, 5.8), 'skin')
    if wraith:
        m.pair((1.0, 2.2, 4.2), (1.5, 3.3, 5.4), 'glow')                        # burning sockets
        m.box((-1.2, 1.6, 2.4), (1.2, 2.2, 3.2), 'glow')
    else:
        m.pair((1.2, 2.5, 4.6), (1.6, 3.2, 5.3), 'eye')
        m.pair((1.0, 1.4, 3.0), (1.6, 2.4, 4.4), 'skin')                        # wattles
    m.box((-0.8, 1.6, 6.0), (0.8, 3.2, 7.8), 'beak')                            # the beak: a heavy upper mandible
    m.box((-0.6, 0.9, 7.2), (0.6, 2.2, 8.6), 'beak')                            # hooking down
    m.box((-0.45, 0.4, 7.9), (0.45, 1.3, 8.7), 'claw')                          # its dark hooked tip
    m.box((-0.7, 1.0, 5.8), (0.7, 1.6, 7.4), 'beak')                            # the lower mandible
    return m


def wing_in(sp):
    """The inner wing, from the shoulder out along +x: the arm, coverts on top, a sawtooth of secondaries behind."""
    m = Model(sp)
    L = JOINTS[sp]['wrist']
    owl = sp == 'snow_owl'
    wraith = sp == 'cinder_wraith'
    m.box((-0.4, -0.6, -1.0), (L + 0.4, 0.7, 2.2), 'covert', down='belly')     # the leading edge (the arm)
    m.box((0.0, -0.35, -3.6), (L, 0.35, -0.8), 'covert', down='flight')        # coverts
    if wraith:
        m.box((0.0, -0.2, -0.8), (L, 0.2, 2.4), 'leg')                          # bare bone along the front
    n = 5 if not owl else 4
    w = L / n
    for i in range(n):                                                         # the secondaries: a sawtooth trailing edge
        x0 = i * w + 0.1
        ln = 5.2 + (0.6 if i % 2 else 0) - (1.2 if owl else 0)
        if wraith and i % 2 == 1:
            ln -= 1.8                                                           # torn
        m.box((x0, -0.15, -3.6 - ln), (x0 + w - 0.2, 0.15, -3.0), 'flight')
    if wraith:
        m.box((0.3, 0.2, -3.6), (L - 0.3, 0.3, -3.2), 'glow')                   # a burning seam
    return m


def wing_out(sp):
    """The hand, from the wrist: the primaries. The vulture's spread like fingers, the owl's a soft rounded tip."""
    m = Model(sp)
    owl = sp == 'snow_owl'
    wraith = sp == 'cinder_wraith'
    m.box((-0.3, -0.5, -0.8), (3.6, 0.5, 1.8), 'covert', down='belly')          # the hand
    m.box((0.0, -0.3, -3.4), (4.2, 0.3, -0.6), 'covert', down='flight')
    if owl:
        lens = (8.0, 7.6, 7.0, 6.2, 5.2)
        for i, ln in enumerate(lens):                                          # overlapping, a rounded edge
            z0 = 1.0 - i * 1.0
            m.box((3.0, -0.15 - i * 0.05, z0 - 1.6), (3.0 + ln, 0.15 - i * 0.05, z0), 'flight')
        return m
    # the FINGERS: separate primaries, each a little further back and fanned (vultures soar on them)
    lens = (9.0, 10.0, 10.6, 10.2, 9.2, 8.0) if not wraith else (8.0, 10.4, 7.0, 10.0, 6.4, 8.8)
    for i, ln in enumerate(lens):
        z1 = 1.5 - i * 0.95
        ang = 22.5 if i <= 1 else 0 if i <= 3 else -22.5
        m.box((3.2, -0.12, z1 - 0.75), (3.2 + ln, 0.12, z1), 'flight', rot=(ang, 'y', (3.2, 0, z1 - 0.4)))
        if wraith:
            m.box((3.4 + ln * 0.6, -0.14, z1 - 0.6), (3.2 + ln, 0.14, z1 - 0.1), 'glow', rot=(ang, 'y', (3.2, 0, z1 - 0.4)))
    return m


def tail(sp):
    m = Model(sp)
    owl = sp == 'snow_owl'
    wraith = sp == 'cinder_wraith'
    m.box((-1.8, -0.5, -1.6), (1.8, 0.6, 0.4), 'covert', down='belly')           # the rump coverts
    n = 6 if not owl else 5
    span = 4.4 if not owl else 4.0
    for i in range(n):                                                          # a fan of tail feathers
        x = -span / 2 + i * span / (n - 1)
        ln = (6.2 if not owl else 4.2) - abs(x) * 0.35
        if wraith and i % 2:
            ln -= 1.6
        ang = 0 if abs(x) < 0.6 else (22.5 if x > 0 else -22.5)
        m.box((x - 0.55, -0.15, -1.2 - ln), (x + 0.55, 0.15, -0.8), 'flight', rot=(ang, 'y', (x, 0, -1.0)))
    return m


def legs(sp):
    m = Model(sp)
    owl = sp == 'snow_owl'
    thigh = 'belly' if not owl else 'ruff'
    m.pair((0.6, -1.4, -0.6), (1.9, 0.4, 1.0), thigh)                            # feathered thighs ("trousers")
    m.pair((0.9, -3.4, -0.3), (1.6, -1.2, 0.4), 'leg' if not owl else 'ruff')    # shanks
    for dz, dx, ln in ((0.6, 0.0, 1.6), (0.3, 0.55, 1.2), (0.3, -0.55, 1.2)):    # toes and talons
        m.pair((1.05 + dx, -3.8, dz - 0.2), (1.45 + dx, -3.3, dz + ln * 0.6), 'leg' if not owl else 'ruff')
        m.pair((1.1 + dx, -4.2, dz + ln * 0.6 - 0.2), (1.4 + dx, -3.5, dz + ln * 0.6 + 0.4), 'claw')
    m.pair((1.05, -3.8, -0.9), (1.45, -3.3, -0.2), 'leg')                        # the hind toe
    m.pair((1.1, -4.2, -1.2), (1.4, -3.6, -0.8), 'claw')
    return m


def textures(sp, seed):
    p = PAL[sp]
    owl = sp == 'snow_owl'
    return {
        'feather': tex_feather(p, seed + 1, rows=4, speckle=owl),
        'covert': tex_feather(p, seed + 2, rows=6, lo='f1', hi='edge' if not p.get('glow') else 'f2', speckle=owl),
        'flight': tex_flight(p, seed + 3, speckle=owl),
        'belly': tex_feather(p, seed + 4, rows=5, lo='f1', hi='belly'),
        'ruff': tex_flat(p, seed + 5, 'ruff_d', 'ruff', 0.6),
        'skin': tex_flat(p, seed + 6, 'skin_d', 'skin', 0.8, spots=('skin_d', 30)),
        'beak': tex_flat(p, seed + 7, 'beak_d', 'beak', 0.4),
        'eye': tex_eye(p),
        'leg': tex_flat(p, seed + 8, 'leg_d', 'leg', 0.7),
        'glow': tex_glow(p),
        'claw': None,
    }


# ------------------------------------------------------------------ preview (the whole bird, wings spread)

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
    return [(x - 8, y - 8, z - 8) for x, y, z in pts]


FACE = {'west': (0, 1, 3, 2), 'east': (4, 5, 7, 6), 'down': (0, 1, 5, 4), 'up': (2, 3, 7, 6), 'north': (0, 2, 6, 4), 'south': (1, 3, 7, 5)}
SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.72, 'south': 0.8, 'east': 0.66, 'west': 0.86}


def render(parts, texs, yaw, pitch, size=460, scale=6.5):
    im = Image.new('RGB', (size, size), (26, 28, 36))
    d = ImageDraw.Draw(im)
    mean = {k: tuple(int(v) for v in np.asarray(t).reshape(-1, 3).mean(axis=0)) for k, t in texs.items() if t is not None}
    mean['claw'] = (24, 20, 20)
    ya, pa = math.radians(yaw), math.radians(pitch)
    faces = []
    for model, off in parts:
        for e in model['elements']:
            pr = []
            for x, y, z in corners(e):
                x, y, z = x + off[0], y + off[1], z + off[2]
                x, z = x * math.cos(ya) + z * math.sin(ya), -x * math.sin(ya) + z * math.cos(ya)
                y, z = y * math.cos(pa) - z * math.sin(pa), y * math.sin(pa) + z * math.cos(pa)
                pr.append((size / 2 + x * scale, size / 2 - y * scale, z))
            for name, idx in FACE.items():
                c = mean[e['faces'][name]['texture'][1:]]
                faces.append((sum(pr[i][2] for i in idx) / 4, [(pr[i][0], pr[i][1]) for i in idx], tuple(int(v * SHADE[name]) for v in c)))
    for _, poly, c in sorted(faces, key=lambda f: -f[0]):
        d.polygon(poly, fill=c, outline=tuple(max(0, v - 28) for v in c))
    return im


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    pack = sys.argv[1]
    prev = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
    mdir = os.path.join(pack, 'assets/faultline/models/item/bird')
    idir = os.path.join(pack, 'assets/faultline/items/bird')
    tdir = os.path.join(pack, 'assets/faultline/textures/item/bird')
    for dd in (mdir, idir, tdir):
        os.makedirs(dd, exist_ok=True)
    sheets = []
    for k, sp in enumerate(JOINTS):
        texs = textures(sp, 500 * (k + 1))
        claw = Image.new('RGB', (T, T), PAL[sp]['claw'])
        texs['claw'] = claw
        for name, im in texs.items():
            im.save(os.path.join(tdir, f'{sp}_{name}.png'), optimize=True)
        wi, wo = wing_in(sp), wing_out(sp)
        parts = {'body': body(sp), 'head': head(sp), 'tail': tail(sp), 'legs': legs(sp),
                 'wing_in_l': wi, 'wing_in_r': wi.mirrored(), 'wing_out_l': wo, 'wing_out_r': wo.mirrored()}
        for name, m in parts.items():
            j = m.json()
            j['textures']['claw'] = f'faultline:item/bird/{sp}_claw'
            with open(os.path.join(mdir, f'{sp}_{name}.json'), 'w') as f:
                json.dump(j, f, separators=(',', ':'))
            with open(os.path.join(idir, f'{sp}_{name}.json'), 'w') as f:
                json.dump({'model': {'type': 'minecraft:model', 'model': f'faultline:item/bird/{sp}_{name}'}}, f, separators=(',', ':'))
            print(f'bird/{sp}_{name}: {len(m.els)} boxes')
        if prev:
            J = JOINTS[sp]
            s, L = J['shoulder'], J['wrist']
            sr = (-s[0], s[1], s[2])
            lay = [(parts['body'].json(), (0, 0, 0)), (parts['head'].json(), J['neck']), (parts['tail'].json(), J['tail']),
                   (parts['legs'].json(), J['hip']), (parts['wing_in_l'].json(), s), (parts['wing_in_r'].json(), sr),
                   (parts['wing_out_l'].json(), (s[0] + L, s[1], s[2])), (parts['wing_out_r'].json(), (sr[0] - L, s[1], s[2]))]
            texs['claw'] = claw
            sheets += [render(lay, texs, 200, 35), render(lay, texs, 145, -20), render([(parts['head'].json(), (0, 0, 0))], texs, 120, 10, scale=22)]
    if prev:
        os.makedirs(prev, exist_ok=True)
        w = sheets[0].width
        out = Image.new('RGB', (w * 3, w * (len(sheets) // 3)))
        for i, sh in enumerate(sheets):
            out.paste(sh, ((i % 3) * w, (i // 3) * w))
        out.save(os.path.join(prev, 'bird_models.png'))
        print('preview:', os.path.join(prev, 'bird_models.png'))


if __name__ == '__main__':
    main()
