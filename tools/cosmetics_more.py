"""
50 more cosmetics (2.0), used by cosmetics_assets.py next to cosmetics_new.py.

Same coordinate rules as cosmetics_new.py: HATS in head pixels (head = -4..4 around the joint, FRONT = -z, worn with
display.head scale 1.6); NECK / BACK in the torso layout (torso x -4..4, y -6..6, z -2..2; FRONT = +z, back items at z < -2);
BODY = a 64x32 armor-layer texture. Every model is built by `build()`, which picks the smallest atlas it fits (small = a small
pack). Menu icons are drawn by `icon()` straight from the model (a front / back view), so no hand-drawn grids are needed.
Seeds are their own range (cosmetics_assets.py gives these 200+), so the older cosmetics keep their exact textures.
"""
import random
import numpy as np
from PIL import Image

from jacob_models import Atlas, box, noise_fill, plate

C0 = 8.0  # the model joint (jacob_models.C)


def rot(el, axis, angle, origin):
    assert angle in (-45, -22.5, 0, 22.5, 45), angle
    el["rotation"] = {"origin": [C0 + o for o in origin], "axis": axis, "angle": angle}
    return el


def build(fn, seed, ppu=2):
    """Runs fn(atlas, rng) -> elements in the smallest atlas it fits."""
    for size in (32, 64, 128, 256):
        try:
            a = Atlas(size, ppu)
            el = fn(a, random.Random(seed))
            return a, el
        except RuntimeError:
            continue
    raise RuntimeError("model too big: " + fn.__name__)


# ------------------------------------------------------------------ painters

def S(c, amt=6):
    """Plain colour with a little noise."""
    def p(reg, face, wu, hu, _r=random.Random(hash(c) & 0xffff)):
        noise_fill(reg, c, _r, amt)
    return p


def edged(c, e, amt=5):
    """A colour with a darker border."""
    def p(reg, face, wu, hu, _r=random.Random(7)):
        noise_fill(reg, c, _r, amt)
        h, w = reg.shape[:2]
        if h > 2 and w > 2:
            reg[0, :, :3] = e; reg[-1, :, :3] = e; reg[:, 0, :3] = e; reg[:, -1, :3] = e
    return p


def stripes(c1, c2, period=2, vertical=False, amt=5):
    def p(reg, face, wu, hu, _r=random.Random(11)):
        noise_fill(reg, c1, _r, amt)
        h, w = reg.shape[:2]
        if vertical:
            for x in range(w):
                if (x // period) % 2: reg[:, x, :3] = c2
        else:
            for y in range(h):
                if (y // period) % 2: reg[y, :, :3] = c2
    return p


def spots(c, dot, n=0.12, amt=6, faces=None):
    def p(reg, face, wu, hu, _r=random.Random(13)):
        noise_fill(reg, c, _r, amt)
        if faces and face not in faces: return
        h, w = reg.shape[:2]
        for _ in range(max(1, int(w * h * n))):
            x, y = _r.randrange(w), _r.randrange(h)
            reg[y, x, :3] = dot
            if x + 1 < w and _r.random() < 0.5: reg[y, x + 1, :3] = dot
    return p


def metal(pal):
    def p(reg, face, wu, hu, _r=random.Random(17)):
        if reg.shape[0] < 3 or reg.shape[1] < 3: noise_fill(reg, pal["base"], _r, 5)
        else: plate(reg, pal, _r, sparkle=0.06)
    return p


def front_only(base, front):
    """`front(reg)` paints only the face named in front.face (a dict with 'face' and 'fn')."""
    def p(reg, face, wu, hu):
        base(reg, face, wu, hu)
        if face == front[0]: front[1](reg)
    return p


GOLDP = dict(base=(232, 184, 46), light=(255, 236, 140), dark=(150, 98, 14), hi=(255, 250, 210))
IRONP = dict(base=(150, 154, 162), light=(206, 210, 216), dark=(78, 82, 92), hi=(240, 244, 250))
SILVP = dict(base=(196, 202, 214), light=(240, 244, 250), dark=(110, 116, 130), hi=(255, 255, 255))
ICEP = dict(base=(150, 210, 245), light=(214, 244, 255), dark=(70, 130, 190), hi=(255, 255, 255))


def px(reg, x, y, c):
    h, w = reg.shape[:2]
    if 0 <= x < w and 0 <= y < h: reg[y, x, :3] = c; reg[y, x, 3] = 255


def ring(a, y0, y1, r, t, paint, z0=0.0):
    """Four bars making a square ring of half-size r, thickness t, around the head (or neck)."""
    return [box(a, (-r, y0, -r + z0), (r, y1, -r + t + z0), paint), box(a, (-r, y0, r - t + z0), (r, y1, r + z0), paint),
            box(a, (-r, y0, -r + t + z0), (-r + t, y1, r - t + z0), paint), box(a, (r - t, y0, -r + t + z0), (r, y1, r - t + z0), paint)]


def tiers(a, x, z, y0, y1, r0, r1, n, paint, dx=0.0, dz=0.0):
    """A cone made of n stacked boxes, radius r0 at y0 to r1 at y1, leaning by (dx, dz) at the top."""
    out = []
    for i in range(n):
        f0, f1 = i / n, (i + 1) / n
        r = r0 + (r1 - r0) * f0
        cx, cz = x + dx * f0 * f0, z + dz * f0 * f0
        out.append(box(a, (cx - r, y0 + (y1 - y0) * f0, cz - r), (cx + r, y0 + (y1 - y0) * f1, cz + r), paint))
    return out


# ===================================================================== HATS (head pixels, front -z = "north")

def top_hat(a, rng):
    BLK, RED = (26, 24, 30), (150, 24, 34)
    return [box(a, (-5.6, 3.9, -5.6), (5.6, 4.5, 5.6), edged(BLK, (10, 10, 12))),
            box(a, (-3.6, 4.5, -3.6), (3.6, 11.5, 3.6), S(BLK, 4)),
            box(a, (-3.7, 4.5, -3.7), (3.7, 6.0, 3.7), stripes(RED, (110, 14, 24), 3)),
            box(a, (-3.8, 11.3, -3.8), (3.8, 11.7, 3.8), S((40, 38, 46), 3))]


def cowboy_hat(a, rng):
    BR, BD, BAND = (150, 98, 52), (104, 64, 30), (60, 36, 20)
    el = [box(a, (-7.2, 3.8, -7.2), (7.2, 4.4, 7.2), edged(BR, BD)),
          box(a, (-3.4, 4.4, -3.9), (3.4, 8.6, 3.9), S(BR, 7)),
          box(a, (-3.5, 4.4, -4.0), (3.5, 5.4, 4.0), S(BAND, 3)),
          box(a, (-1.0, 8.6, -3.0), (1.0, 8.9, 3.0), S(BD, 4))]
    for s in (-1, 1):
        x0, x1 = (5.8, 7.2) if s > 0 else (-7.2, -5.8)
        el.append(box(a, (x0, 4.4, -7.0), (x1, 5.6, 7.0), S(BR, 6)))
    return el


def wizard_hat(a, rng):
    BLUE, STAR = (34, 52, 140), (255, 226, 90)
    def cloth(reg, face, wu, hu, _r=random.Random(3)):
        noise_fill(reg, BLUE, _r, 6)
        h, w = reg.shape[:2]
        for _ in range(max(1, w * h // 22)): px(reg, _r.randrange(w), _r.randrange(h), STAR)
    el = [box(a, (-6.4, 3.8, -6.4), (6.4, 4.4, 6.4), cloth)]
    el += tiers(a, 0, 0, 4.4, 15.5, 4.2, 0.5, 6, cloth, dx=2.4, dz=1.0)
    el.append(box(a, (-4.3, 4.4, -4.3), (4.3, 5.4, 4.3), S((200, 170, 60), 5)))
    return el


def viking_helm(a, rng):
    HORN, TIP = (232, 222, 196), (170, 156, 128)
    el = [box(a, (-4.5, 1.2, -4.5), (4.5, 5.4, 4.5), metal(IRONP)),
          box(a, (-4.6, 1.0, -4.6), (4.6, 1.8, 4.6), metal(GOLDP)),
          box(a, (-0.5, -1.6, -4.8), (0.5, 1.8, -4.4), metal(IRONP)),
          box(a, (-0.5, 5.4, -4.6), (0.5, 5.9, 4.6), metal(GOLDP))]
    for s in (-1, 1):
        def x(a0, a1): return (a0, a1) if s > 0 else (-a1, -a0)
        x0, x1 = x(4.4, 6.4); el.append(box(a, (x0, 3.0, -0.9), (x1, 4.6, 0.9), S(HORN, 5)))
        x0, x1 = x(6.0, 7.4); el.append(box(a, (x0, 4.0, -0.7), (x1, 6.6, 0.7), S(HORN, 5)))
        x0, x1 = x(6.6, 7.6); el.append(box(a, (x0, 6.4, -0.5), (x1, 8.4, 0.5), S(TIP, 5)))
    return el


def chef_hat(a, rng):
    W, G = (246, 246, 248), (206, 206, 214)
    def puff(reg, face, wu, hu, _r=random.Random(5)):
        noise_fill(reg, W, _r, 4)
        h, w = reg.shape[:2]
        if face in ("north", "south", "east", "west"):
            for x in range(1, w, 4): reg[:, x, :3] = G
    return [box(a, (-4.3, 3.6, -4.3), (4.3, 5.6, 4.3), stripes(W, (230, 230, 236), 2, True, 3)),
            box(a, (-5.2, 5.6, -5.2), (5.2, 9.6, 5.2), puff),
            box(a, (-4.6, 9.6, -4.6), (4.6, 10.2, 4.6), S(W, 3))]


def beanie(a, rng):
    R, W = (186, 30, 40), (240, 240, 244)
    return [box(a, (-4.45, 1.6, -4.45), (4.45, 5.3, 4.45), stripes(R, W, 2)),
            box(a, (-4.6, 1.2, -4.6), (4.6, 2.4, 4.6), stripes((150, 20, 30), (120, 14, 24), 1, True, 3)),
            box(a, (-1.3, 5.3, -1.3), (1.3, 7.6, 1.3), spots(W, (220, 220, 228), 0.3, 4))]


def bunny_ears(a, rng):
    W, P, BAND = (246, 244, 246), (246, 168, 196), (230, 120, 170)
    def ear(reg, face, wu, hu, _r=random.Random(9)):
        noise_fill(reg, W, _r, 4)
        if face == "north":
            h, w = reg.shape[:2]; reg[2:-2, 1:max(2, w - 1), :3] = P
    el = [box(a, (-4.5, 4.0, -0.6), (4.5, 4.7, 0.6), S(BAND, 4))]
    el.append(box(a, (-3.4, 4.7, -0.5), (-1.4, 12.2, 0.5), ear))
    el.append(rot(box(a, (1.4, 4.7, -0.5), (3.4, 11.0, 0.5), ear), "z", -22.5, (2.4, 4.7, 0)))
    return el


def cat_ears(a, rng):
    BLK, PINK = (34, 30, 36), (236, 150, 176)
    el = [box(a, (-4.5, 3.9, -0.6), (4.5, 4.5, 0.6), S(BLK, 4))]
    for s in (-1, 1):
        for i, (w, y0, y1) in enumerate(((2.4, 4.5, 5.6), (1.6, 5.6, 6.6), (0.8, 6.6, 7.4))):
            cx = 2.6 * s
            def ear(reg, face, wu, hu, i=i, _r=random.Random(19)):
                noise_fill(reg, BLK, _r, 4)
                if face == "north" and i < 2:
                    h, ww = reg.shape[:2]; reg[1:, 1:max(2, ww - 1), :3] = PINK
            el.append(box(a, (cx - w, y0, -0.5), (cx + w, y1, 0.5), ear))
    return el


def halo(a, rng):
    G = dict(base=(255, 226, 110), light=(255, 248, 200), dark=(220, 170, 40), hi=(255, 255, 240))
    return ring(a, 7.6, 8.2, 4.2, 0.9, metal(G))


def devil_horns(a, rng):
    R, D = (196, 30, 30), (110, 10, 16)
    el = [box(a, (-4.5, 3.9, -0.5), (4.5, 4.4, 0.5), S((40, 10, 14), 4))]
    for s in (-1, 1):
        def x(a0, a1): return (a0, a1) if s > 0 else (-a1, -a0)
        x0, x1 = x(1.6, 3.2); el.append(box(a, (x0, 4.0, -1.6), (x1, 5.6, 0.0), S(R, 6)))
        x0, x1 = x(2.0, 3.2); el.append(box(a, (x0, 5.6, -1.4), (x1, 7.0, -0.2), S(R, 6)))
        x0, x1 = x(2.4, 3.4); el.append(box(a, (x0, 7.0, -1.0), (x1, 8.0, -0.2), S(D, 5)))
    return el


def flower_crown(a, rng):
    V = (60, 130, 50)
    el = ring(a, 3.8, 4.6, 4.6, 0.8, S(V, 8))
    cols = [(240, 90, 140), (250, 220, 80), (250, 250, 250), (170, 110, 240), (255, 140, 60)]
    i = 0
    for (x, z) in [(-3.6, -4.6), (-1.2, -4.8), (1.2, -4.6), (3.6, -4.8), (4.8, -1.6), (4.6, 1.6), (3.0, 4.6), (0.0, 4.8),
                   (-3.0, 4.6), (-4.8, 1.6), (-4.6, -1.6)]:
        c = cols[i % len(cols)]; i += 1
        el.append(box(a, (x - 0.8, 4.1, z - 0.8), (x + 0.8, 5.5, z + 0.8), spots(c, (250, 220, 80), 0.25, 5)))
    return el


def frog_hat(a, rng):
    G, GD, W, K = (90, 170, 60), (60, 120, 40), (246, 246, 240), (20, 20, 20)
    def eye(reg, face, wu, hu, _r=random.Random(21)):
        noise_fill(reg, W, _r, 3)
        if face == "north":
            h, w = reg.shape[:2]; reg[h // 3:h // 3 + 2, w // 3:w // 3 + 2, :3] = K
    def skin(reg, face, wu, hu, _r=random.Random(23)):
        noise_fill(reg, G, _r, 7)
        if face == "north":
            h, w = reg.shape[:2]; reg[h - 3, 2:w - 2, :3] = GD
    el = [box(a, (-4.6, 1.8, -4.6), (4.6, 5.6, 4.6), skin)]
    for s in (-1, 1):
        x0, x1 = (1.0, 3.6) if s > 0 else (-3.6, -1.0)
        el.append(box(a, (x0, 5.6, -4.2), (x1, 7.8, -1.6), eye))
    return el


def mushroom_cap(a, rng):
    R, W, GILL = (200, 34, 34), (246, 244, 236), (222, 200, 160)
    def cap(reg, face, wu, hu, _r=random.Random(27)):
        noise_fill(reg, R, _r, 6)
        h, w = reg.shape[:2]
        if face == "down":
            noise_fill(reg, GILL, _r, 5)
            for x in range(0, w, 2): reg[:, x, :3] = (190, 168, 130)
            return
        for _ in range(max(1, w * h // 14)):
            x, y = _r.randrange(w), _r.randrange(h)
            reg[y:y + 2, x:x + 2, :3] = W
    return [box(a, (-6.2, 4.2, -6.2), (6.2, 7.0, 6.2), cap), box(a, (-4.6, 7.0, -4.6), (4.6, 8.6, 4.6), cap),
            box(a, (-2.4, 8.6, -2.4), (2.4, 9.2, 2.4), cap)]


def traffic_cone(a, rng):
    O, W = (250, 110, 20), (246, 246, 246)
    el = [box(a, (-5.2, 3.8, -5.2), (5.2, 4.6, 5.2), edged(O, (200, 80, 10)))]
    for i in range(6):
        r = 3.8 - i * 0.55
        el.append(box(a, (-r, 4.6 + i * 1.6, -r), (r, 6.2 + i * 1.6, r), S(W if i in (2, 4) else O, 4)))
    return el


def party_hat(a, rng):
    C1, C2 = (60, 120, 230), (250, 210, 60)
    el = tiers(a, 0, 0, 4.0, 11.0, 3.0, 0.4, 5, stripes(C1, C2, 2, True))
    el.append(box(a, (-0.9, 11.0, -0.9), (0.9, 12.6, 0.9), S((240, 70, 140), 6)))
    return [rot(e, "z", 22.5, (0, 4, 0)) for e in el]


def headphones(a, rng):
    K, C = (30, 30, 34), (60, 200, 230)
    el = [box(a, (-4.7, 4.3, -0.7), (4.7, 5.2, 0.7), S(K, 4))]
    for s in (-1, 1):
        x0, x1 = (4.3, 4.9) if s > 0 else (-4.9, -4.3)
        el.append(box(a, (x0, -0.6, -0.6), (x1, 4.3, 0.6), S(K, 4)))
        x0, x1 = (4.4, 5.8) if s > 0 else (-5.8, -4.4)
        el.append(box(a, (x0, -2.6, -1.9), (x1, 1.4, 1.9), edged(K, C)))
    return el


def graduation_cap(a, rng):
    K, G = (24, 24, 30), (232, 184, 46)
    return [box(a, (-4.35, 3.0, -4.35), (4.35, 4.7, 4.35), S(K, 4)),
            rot(box(a, (-5.6, 4.7, -5.6), (5.6, 5.2, 5.6), edged(K, (50, 50, 60))), "y", 45, (0, 4.7, 0)),
            box(a, (-0.6, 5.2, -0.6), (0.6, 5.6, 0.6), metal(GOLDP)),
            box(a, (0.4, 5.3, -0.3), (5.2, 5.6, 0.3), S(G, 6)),
            box(a, (4.9, 1.2, -0.4), (5.5, 5.3, 0.4), S(G, 6))]


def frost_crown(a, rng):
    el = ring(a, 3.6, 5.0, 4.5, 0.9, metal(ICEP))
    for (x, z, h) in [(-3.4, -4.4, 3.2), (-1.2, -4.4, 4.6), (1.2, -4.4, 3.6), (3.4, -4.4, 2.6), (4.4, -1.6, 3.0),
                      (4.4, 1.6, 2.2), (3.0, 4.4, 2.8), (0, 4.4, 3.8), (-3.0, 4.4, 2.4), (-4.4, 1.6, 3.4), (-4.4, -1.6, 2.6)]:
        el.append(box(a, (x - 0.5, 5.0, z - 0.5), (x + 0.5, 5.0 + h, z + 0.5), metal(ICEP)))
    return el


# ===================================================================== NECK (torso layout, front +z = "south")

def v_chain(a, paint, z0=2.3, z1=2.9, top=5.6, depth=4.6, n=6, size=0.36):
    el = []
    for s in (-1, 1):
        for i in range(n):
            f = i / (n - 1)
            x = s * (3.0 - 2.4 * f); y = top - depth * f
            el.append(box(a, (x - size, y - size, z0), (x + size, y + size, z1), paint))
    return el


def neck_ring(a, paint, y0=4.6, y1=6.2):
    return [box(a, (-4.5, y0, 2.0), (4.5, y1, 2.9), paint), box(a, (-4.5, y0, -2.9), (4.5, y1, -2.0), paint),
            box(a, (-4.9, y0, -2.9), (-4.0, y1, 2.9), paint), box(a, (4.0, y0, -2.9), (4.9, y1, 2.9), paint)]


def bow_tie(a, rng):
    R, RD = (190, 26, 34), (130, 14, 22)
    return [box(a, (-0.7, 4.4, 2.0), (0.7, 5.6, 2.8), S(RD, 4)),
            box(a, (-3.0, 3.8, 2.0), (-0.7, 6.2, 2.5), edged(R, RD)), box(a, (0.7, 3.8, 2.0), (3.0, 6.2, 2.5), edged(R, RD))]


def necktie(a, rng):
    B, Y = (40, 60, 140), (220, 190, 60)
    def tie(reg, face, wu, hu, _r=random.Random(31)):
        noise_fill(reg, B, _r, 5)
        h, w = reg.shape[:2]
        for y in range(h):
            for x in range(w):
                if (x + y) % 5 == 0: reg[y, x, :3] = Y
    return [box(a, (-0.9, 4.4, 2.0), (0.9, 5.8, 2.6), S((30, 46, 110), 4)), box(a, (-1.1, -3.4, 2.0), (1.1, 4.4, 2.35), tie),
            box(a, (-0.7, -4.2, 2.0), (0.7, -3.4, 2.35), tie)]


def gold_medal(a, rng):
    el = [box(a, (-2.6, 1.4, 2.0), (-1.4, 6.2, 2.3), stripes((40, 80, 200), (210, 40, 50), 1, True)),
          box(a, (1.4, 1.4, 2.0), (2.6, 6.2, 2.3), stripes((40, 80, 200), (210, 40, 50), 1, True))]
    def medal(reg, face, wu, hu, _r=random.Random(33)):
        noise_fill(reg, GOLDP["base"], _r, 5) if min(reg.shape[:2]) < 3 else plate(reg, GOLDP, _r, 0.05)
        if face == "south":
            h, w = reg.shape[:2]; m = w // 2
            for d in range(-1, 2): px(reg, m + d, h // 2, (255, 250, 210)); px(reg, m, h // 2 + d, (255, 250, 210))
    el.append(box(a, (-1.6, -1.4, 2.2), (1.6, 1.6, 2.9), medal))
    return el


def pearl_necklace(a, rng):
    return v_chain(a, spots((246, 244, 240), (255, 255, 255), 0.2, 3), n=8, size=0.42, depth=3.6)


def bandana(a, rng):
    R, W = (196, 34, 40), (246, 246, 246)
    el = neck_ring(a, spots(R, W, 0.1, 5), 4.4, 6.0)
    for i, w in enumerate((3.6, 2.6, 1.6, 0.7)):
        el.append(box(a, (-w, 3.4 - i * 1.0, 2.0), (w, 4.4 - i * 1.0, 2.6), spots(R, W, 0.1, 5)))
    return el


def flower_lei(a, rng):
    cols = [(240, 90, 140), (250, 220, 80), (250, 250, 250), (255, 140, 60)]
    el = []
    k = 0
    for s in (-1, 1):
        for i in range(7):
            f = i / 6
            x = s * (3.6 - 3.2 * f); y = 5.6 - 4.0 * f
            el.append(box(a, (x - 0.6, y - 0.6, 2.1), (x + 0.6, y + 0.6, 3.0), S(cols[k % 4], 6))); k += 1
    el += [box(a, (-4.6, 5.0, -2.9), (4.6, 6.2, -2.1), stripes((240, 90, 140), (250, 220, 80), 1, True))]
    return el


def bone_necklace(a, rng):
    el = v_chain(a, S((90, 60, 34), 4), n=7, size=0.24)
    for (x, y) in ((-1.6, 2.4), (0.0, 1.0), (1.6, 2.4)):
        el.append(box(a, (x - 0.35, y - 1.2, 2.3), (x + 0.35, y + 0.4, 2.9), S((236, 230, 212), 4)))
    return el


def emerald_amulet(a, rng):
    el = v_chain(a, metal(GOLDP), n=6, size=0.3)
    el.append(box(a, (-1.3, -0.6, 2.2), (1.3, 1.6, 2.9), metal(GOLDP)))
    el.append(box(a, (-0.8, -0.2, 2.8), (0.8, 1.2, 3.2), metal(dict(base=(40, 190, 90), light=(140, 250, 170), dark=(14, 110, 50), hi=(220, 255, 230)))))
    return el


def bell_collar(a, rng):
    el = neck_ring(a, edged((190, 30, 40), (120, 14, 22)), 4.6, 5.8)
    el.append(box(a, (-1.0, 2.6, 2.4), (1.0, 4.6, 3.4), metal(GOLDP)))
    el.append(box(a, (-0.3, 2.3, 2.7), (0.3, 2.6, 3.1), S((60, 40, 10), 3)))
    return el


def shark_tooth_necklace(a, rng):
    el = v_chain(a, S((70, 50, 30), 4), n=6, size=0.22)
    for i, w in enumerate((0.7, 0.45, 0.2)):
        el.append(box(a, (-w, 0.6 - i * 0.6, 2.3), (w, 1.2 - i * 0.6, 2.8), S((244, 240, 228), 3)))
    return el


# ===================================================================== BACK (torso layout, back = z < -2, "north" faces out)

def wings(a, base, edge, z=-2.6, span=11.0, top=7.0, bottom=-4.0, angle=-22.5, feather=False):
    def mem(reg, face, wu, hu, _r=random.Random(41)):
        noise_fill(reg, base, _r, 6)
        h, w = reg.shape[:2]
        step = 3 if feather else max(3, w // 4)
        for x in range(0, w, step): reg[:, x, :3] = edge
        if feather:
            for y in range(0, h, 3): reg[y, :, :3] = np.clip(reg[y, :, :3] * 0.88, 0, 255)
        seg = max(4, w // 4)
        for x in range(w):
            d = abs((x % seg) - seg / 2) / (seg / 2)
            cut = int((1 - d * d) * h * (0.18 if feather else 0.26))
            if cut > 0: reg[h - cut:, x, 3] = 0
    el = []
    for s in (-1, 1):
        x0, x1 = (0.6, span) if s > 0 else (-span, -0.6)
        el.append(rot(box(a, (x0, bottom, z - 0.4), (x1, top, z), mem), "y", angle * s, (0.6 * s, 0, z - 0.2)))
        el.append(rot(box(a, (x0, top - 0.8, z - 0.5), (x1, top, z + 0.1), S(edge, 5)), "y", angle * s, (0.6 * s, 0, z - 0.2)))
    el.append(box(a, (-1.0, 1.0, -3.0), (1.0, 4.0, -2.0), S(edge, 4)))
    return el


def angel_wings(a, rng): return wings(a, (246, 246, 250), (212, 216, 230), feather=True)
def dragon_wings(a, rng): return wings(a, (120, 22, 26), (50, 10, 12), span=13.0, top=8.0, bottom=-5.0)
def phoenix_wings(a, rng): return wings(a, (250, 130, 30), (220, 40, 20), feather=True, span=12.0)


def butterfly_wings(a, rng):
    def wing(c, d):
        def p(reg, face, wu, hu, _r=random.Random(43)):
            noise_fill(reg, c, _r, 6)
            h, w = reg.shape[:2]
            reg[0, :, :3] = (20, 20, 24); reg[-1, :, :3] = (20, 20, 24); reg[:, 0, :3] = (20, 20, 24); reg[:, -1, :3] = (20, 20, 24)
            if w > 6 and h > 6: reg[h // 3:h // 3 + 3, w // 2:w // 2 + 3, :3] = d
        return p
    el = []
    for s in (-1, 1):
        def x(a0, a1): return (a0, a1) if s > 0 else (-a1, -a0)
        x0, x1 = x(0.6, 8.0); el.append(rot(box(a, (x0, 1.0, -2.9), (x1, 8.0, -2.5), wing((70, 150, 240), (250, 220, 80))), "y", -22.5 * s, (0.6 * s, 0, -2.7)))
        x0, x1 = x(0.6, 6.0); el.append(rot(box(a, (x0, -4.6, -2.9), (x1, 1.0, -2.5), wing((150, 80, 220), (250, 250, 250))), "y", -22.5 * s, (0.6 * s, 0, -2.7)))
    el.append(box(a, (-0.5, -3.0, -3.0), (0.5, 6.0, -2.0), S((30, 26, 30), 4)))
    return el


def jetpack(a, rng):
    el = []
    for s in (-1, 1):
        x0, x1 = (0.3, 3.5) if s > 0 else (-3.5, -0.3)
        el.append(box(a, (x0, -4.0, -6.0), (x1, 4.6, -2.4), metal(SILVP)))
        el.append(box(a, (x0 + 0.4, 4.6, -5.6), (x1 - 0.4, 5.6, -2.8), metal(dict(base=(200, 40, 40), light=(250, 110, 110), dark=(120, 14, 14), hi=(255, 200, 200)))))
        el.append(box(a, (x0 + 0.7, -5.4, -5.3), (x1 - 0.7, -4.0, -3.1), S((60, 60, 66), 4)))
        el.append(box(a, (x0 + 1.0, -6.6, -5.0), (x1 - 1.0, -5.4, -3.4), S((255, 170, 40), 10)))
        el.append(box(a, (x0 + 0.6, -3.0, 2.0), (x1 - 0.6 if s > 0 else x0 + 1.6, 6.2, 2.4), S((50, 50, 56), 4)))
    return el


def arrow_quiver(a, rng):
    L = (120, 74, 40)
    el = [rot(box(a, (-1.6, -5.0, -4.6), (1.6, 4.0, -2.2), stripes(L, (90, 52, 26), 3)), "z", -22.5, (0, 0, -3.4))]
    for i, x in enumerate((-0.9, 0.0, 0.9)):
        el.append(rot(box(a, (x - 0.3, 4.0, -3.8), (x + 0.3, 7.0 - i * 0.4, -3.0), S((240, 240, 240) if i % 2 else (210, 50, 50), 5)), "z", -22.5, (0, 0, -3.4)))
    el.append(rot(box(a, (-0.5, -6.0, 2.0), (0.5, 7.0, 2.4), S((70, 44, 24), 4)), "z", 22.5, (0, 0, 2.2)))
    return el


def explorer_pack(a, rng):
    T, TD = (170, 130, 80), (110, 80, 44)
    el = [box(a, (-3.6, -4.6, -5.8), (3.6, 4.0, -2.2), edged(T, TD)),
          box(a, (-2.6, -3.6, -6.6), (2.6, 0.0, -5.8), edged((150, 110, 66), TD)),
          box(a, (-4.2, 4.0, -5.4), (4.2, 6.0, -3.0), stripes((60, 110, 70), (40, 80, 50), 2, True))]
    for s in (-1, 1):
        x0, x1 = (1.6, 2.8) if s > 0 else (-2.8, -1.6)
        el.append(box(a, (x0, -3.0, 2.0), (x1, 6.2, 2.4), S(TD, 4)))
        el.append(box(a, (x0, 5.8, -2.4), (x1, 6.4, 2.4), S(TD, 4)))
    return el


def sheathed_greatsword(a, rng):
    el = [rot(box(a, (-0.9, -9.0, -3.5), (0.9, 6.0, -2.4), edged((60, 36, 22), (36, 20, 12))), "z", 45, (0, 0, -3.0)),
          rot(box(a, (-0.95, -9.6, -3.55), (0.95, -8.4, -2.35), metal(GOLDP)), "z", 45, (0, 0, -3.0)),
          rot(box(a, (-2.6, 6.0, -3.6), (2.6, 6.8, -2.3), metal(GOLDP)), "z", 45, (0, 0, -3.0)),
          rot(box(a, (-0.5, 6.8, -3.3), (0.5, 9.4, -2.6), stripes((40, 24, 14), (90, 60, 30), 1)), "z", 45, (0, 0, -3.0)),
          rot(box(a, (-0.8, 9.4, -3.4), (0.8, 10.4, -2.5), metal(GOLDP)), "z", 45, (0, 0, -3.0))]
    return el


def turtle_shell(a, rng):
    G, D, Y = (70, 130, 50), (40, 80, 30), (180, 170, 80)
    def shell(reg, face, wu, hu, _r=random.Random(47)):
        noise_fill(reg, G, _r, 6)
        h, w = reg.shape[:2]
        for y in range(0, h, 5): reg[y, :, :3] = D
        for y in range(h):
            off = 0 if (y // 5) % 2 == 0 else 3
            for x in range(off, w, 6): reg[y, x, :3] = D
    return [box(a, (-4.6, -5.6, -5.0), (4.6, 5.6, -2.2), shell), box(a, (-3.6, -4.6, -5.8), (3.6, 4.6, -5.0), shell),
            box(a, (-4.8, -5.8, -2.4), (4.8, -5.0, -2.0), S(Y, 5))]


def guitar(a, rng):
    W, D = (196, 120, 60), (120, 70, 30)
    def body(reg, face, wu, hu, _r=random.Random(51)):
        noise_fill(reg, W, _r, 6)
        if face == "north":
            h, w = reg.shape[:2]; reg[h // 2 - 1:h // 2 + 1, w // 2 - 1:w // 2 + 1, :3] = (30, 20, 14)
    el = [box(a, (-3.0, -6.0, -3.6), (3.0, -0.6, -2.4), body), box(a, (-2.2, -0.6, -3.5), (2.2, 2.0, -2.5), body),
          box(a, (-0.5, 2.0, -3.3), (0.5, 9.0, -2.7), S(D, 4)), box(a, (-0.9, 9.0, -3.4), (0.9, 10.6, -2.6), S((40, 26, 16), 4))]
    el = [rot(e, "z", 22.5, (0, 0, -3.0)) for e in el]
    el.append(rot(box(a, (-0.5, -6.0, 2.0), (0.5, 7.0, 2.4), S((30, 30, 34), 4)), "z", -22.5, (0, 0, 2.2)))
    return el


def cape(a, c, cd, trim, hood=None, tattered=False):
    def p(reg, face, wu, hu, _r=random.Random(53)):
        noise_fill(reg, c, _r, 6)
        h, w = reg.shape[:2]
        for x in range(0, w, 5): reg[:, x, :3] = cd
        if trim and face in ("north", "south"):
            reg[:, :2, :3] = trim; reg[:, -2:, :3] = trim; reg[-3:, :, :3] = trim
            for x in range(1, w, 4): reg[-2, x, :3] = (30, 30, 30)
        if tattered:
            for x in range(w):
                cut = _r.randrange(0, max(1, h // 8))
                if cut: reg[h - cut:, x, 3] = 0
    el = [box(a, (-4.8, -17.0, -3.2), (4.8, 6.0, -2.6), p), box(a, (-4.6, 5.6, -2.8), (4.6, 6.6, 2.4), S(c, 6))]
    for s in (-1, 1): el.append(box(a, (2.6 * s - 0.9, 4.6, 2.2), (2.6 * s + 0.9, 6.4, 2.9), metal(GOLDP)))
    if hood: el.append(box(a, (-3.6, 3.0, -4.4), (3.6, 7.0, -2.8), S(hood, 5)))
    return el


def royal_cape(a, rng): return cape(a, (90, 24, 120), (60, 12, 84), (246, 244, 240))
def shadow_cloak(a, rng): return cape(a, (24, 20, 30), (50, 30, 70), None, hood=(30, 24, 38), tattered=True)


# ===================================================================== BODY (64x32 armor layer)

FRONT, BACKR, RSIDE, LSIDE, TOP, BOT = (20, 20, 28, 32), (32, 20, 40, 32), (16, 20, 20, 32), (28, 20, 32, 32), (20, 16, 28, 20), (28, 16, 36, 20)
ARMS = [(40, 20, 44, 32), (44, 20, 48, 32), (48, 20, 52, 32), (52, 20, 56, 32)]
ATOP, ABOT = (44, 16, 48, 20), (48, 16, 52, 20)


def _canvas(): return np.zeros((32, 64, 4))


def _r(img, rect, c, rng, n=5):
    x0, y0, x1, y1 = rect
    for y in range(y0, y1):
        for x in range(x0, x1):
            img[y, x, :3] = [max(0, min(255, v + rng.uniform(-n, n))) for v in c]; img[y, x, 3] = 255


def _all(img, body, arm, rng, n=5):
    for r in (FRONT, BACKR, RSIDE, LSIDE, TOP, BOT): _r(img, r, body, rng, n)
    for r in ARMS + [ATOP, ABOT]: _r(img, r, arm, rng, n)


def _set(img, x, y, c): img[y, x, :3] = c; img[y, x, 3] = 255


def _img(img): return Image.fromarray(img.astype(np.uint8), "RGBA")


def tuxedo(seed):
    rng = random.Random(seed); img = _canvas(); K, W, R = (24, 24, 30), (244, 244, 246), (180, 24, 34)
    _all(img, K, K, rng)
    for y in range(20, 32):
        for x in range(22, 26): _set(img, x, y, W)
    for y in range(20, 26): _set(img, 21, y, (40, 40, 48)); _set(img, 26, y, (40, 40, 48))
    for x in range(22, 26): _set(img, x, 20, R)
    for y in (24, 27, 30): _set(img, 23, y, K)
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 31, W)
    return _img(img)


def knight_tabard(seed):
    rng = random.Random(seed); img = _canvas(); MAIL, B, G = (150, 154, 162), (36, 60, 150), (232, 184, 46)
    _all(img, MAIL, MAIL, rng, 10)
    for r in (FRONT, BACKR):
        x0, y0, x1, y1 = r
        for y in range(y0, y1):
            for x in range(x0 + 1, x1 - 1): _set(img, x, y, B)
        for y in range(y0 + 2, y0 + 9): _set(img, x0 + 3, y, G); _set(img, x0 + 4, y, G)
        for x in range(x0 + 2, x0 + 6): _set(img, x, y0 + 4, G)
    for x0 in (40, 44, 48, 52):
        for y in range(20, 32, 2):
            for x in range(x0, x0 + 4, 2): _set(img, x, y, (110, 114, 124))
    return _img(img)


def hoodie(seed):
    rng = random.Random(seed); img = _canvas(); G, D = (120, 124, 132), (90, 94, 102)
    _all(img, G, G, rng)
    for x in range(21, 27):
        for y in (27, 28, 29): _set(img, x, y, D)
    for y in range(20, 24): _set(img, 22, y, (240, 240, 240)); _set(img, 25, y, (240, 240, 240))
    for x in range(32, 40):
        for y in range(20, 23): _set(img, x, y, D)
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 31, D); _set(img, x, 30, D)
    for x in range(16, 40): _set(img, x, 31, D)
    return _img(img)


def hawaiian_shirt(seed):
    rng = random.Random(seed); img = _canvas(); C = (40, 170, 200)
    _all(img, C, C, rng)
    for _ in range(70):
        r = rng.choice([FRONT, BACKR, RSIDE, LSIDE] + ARMS)
        x, y = rng.randrange(r[0], r[2]), rng.randrange(r[1], r[3])
        c = rng.choice([(250, 220, 80), (240, 90, 140), (250, 250, 250), (60, 150, 60)])
        _set(img, x, y, c)
    for y in range(20, 32): _set(img, 24, y, (250, 250, 250) if y % 3 == 0 else C)
    return _img(img)


def lab_coat(seed):
    rng = random.Random(seed); img = _canvas(); W, G = (240, 242, 246), (200, 204, 212)
    _all(img, W, W, rng, 4)
    for y in range(20, 32): _set(img, 24, y, G)
    for x in range(21, 24): _set(img, x, 23, G)
    _set(img, 22, 22, (60, 110, 230)); _set(img, 22, 21, (60, 110, 230))
    for y in range(20, 26): _set(img, 21, y, G); _set(img, 26, y, G)
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 31, G)
    return _img(img)


def ninja_gi(seed):
    rng = random.Random(seed); img = _canvas(); K, D, R = (24, 22, 28), (44, 40, 50), (170, 20, 30)
    _all(img, K, K, rng)
    for i in range(6): _set(img, 21 + i, 20 + i, D); _set(img, 26 - i, 20 + i, D)
    for x in range(16, 40):
        _set(img, x, 27, R); _set(img, x, 28, R)
    for x0 in (40, 44, 48, 52):
        for y in range(28, 32):
            for x in range(x0, x0 + 4): _set(img, x, y, D)
    return _img(img)


def pirate_coat(seed):
    rng = random.Random(seed); img = _canvas(); RD, G, W, L = (130, 20, 26), (232, 184, 46), (236, 232, 220), (60, 36, 20)
    _all(img, RD, RD, rng)
    for y in range(20, 32):
        for x in (22, 23, 24, 25): _set(img, x, y, W)
    for y in range(21, 31, 2): _set(img, 21, y, G); _set(img, 26, y, G)
    for x in range(16, 40): _set(img, x, 28, L)
    _set(img, 23, 28, G); _set(img, 24, 28, G)
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 30, G); _set(img, x, 31, W)
    return _img(img)


def astronaut_suit(seed):
    rng = random.Random(seed); img = _canvas(); W, G, O = (236, 238, 242), (170, 176, 186), (240, 120, 30)
    _all(img, W, W, rng, 4)
    for y in range(22, 27):
        for x in range(21, 27): _set(img, x, y, G)
    _set(img, 22, 23, (220, 40, 40)); _set(img, 24, 23, (60, 200, 90)); _set(img, 25, 25, (60, 120, 230))
    for r in ARMS:
        for x in range(r[0], r[2]): _set(img, x, 22, O); _set(img, x, 31, G)
    for x in range(16, 40): _set(img, x, 31, G)
    for y in range(21, 30):
        for x in range(33, 39): _set(img, x, y, G)
    return _img(img)


def sports_jersey(seed):
    rng = random.Random(seed); img = _canvas(); B, W = (30, 60, 170), (246, 246, 246)
    _all(img, B, B, rng)
    NINE = ["WWW", "W.W", "WWW", "..W", "WWW"]
    for ox, oy in ((22, 23), (35, 23)):
        for dy, row in enumerate(NINE):
            for dx, ch in enumerate(row):
                if ch == "W": _set(img, ox + dx, oy + dy, W)
    for r in ARMS:
        for x in range(r[0], r[2]): _set(img, x, 26, W); _set(img, x, 27, W)
    for x in range(20, 28): _set(img, x, 20, W)
    return _img(img)


def camo_jacket(seed):
    rng = random.Random(seed); img = _canvas()
    cols = [(86, 100, 54), (60, 70, 36), (120, 110, 70), (40, 44, 28)]
    _all(img, cols[0], cols[0], rng)
    for _ in range(40):
        r = rng.choice([FRONT, BACKR, RSIDE, LSIDE, TOP] + ARMS)
        c = rng.choice(cols[1:])
        x, y = rng.randrange(r[0], r[2]), rng.randrange(r[1], r[3])
        for dx in range(rng.randrange(1, 3)):
            for dy in range(rng.randrange(1, 3)):
                if r[0] <= x + dx < r[2] and r[1] <= y + dy < r[3]: _set(img, x + dx, y + dy, c)
    for y in range(20, 32): _set(img, 24, y, (30, 30, 26))
    return _img(img)


# ===================================================================== icons (drawn from the model)

def icon(atlas, el, view):
    """A 16x16 menu icon: the model seen from the front (view 'north' = from -z: hats, back items seen from behind; 'south' =
    from +z: neck items). Rotations are ignored (it's an icon)."""
    tex = Image.fromarray(np.clip(atlas.img, 0, 255).astype(np.uint8), "RGBA")
    rects = []
    for e in el:
        f, t = e["from"], e["to"]
        if view not in e["faces"]: continue
        uv = e["faces"][view]["uv"]
        sx = (-t[0], -f[0]) if view == "north" else (f[0], t[0])
        depth = f[2] if view == "north" else -t[2]
        rects.append((depth, sx, (f[1], t[1]), uv))
    if not rects: return Image.new("RGBA", (16, 16))
    x0 = min(r[1][0] for r in rects); x1 = max(r[1][1] for r in rects)
    y0 = min(r[2][0] for r in rects); y1 = max(r[2][1] for r in rects)
    W = 64
    k = (W - 4) / max(x1 - x0, y1 - y0, 1e-6)
    ox = (W - (x1 - x0) * k) / 2; oy = (W - (y1 - y0) * k) / 2
    out = Image.new("RGBA", (W, W))
    s = atlas.size / 16.0
    for depth, (ax, bx), (ay, by), uv in sorted(rects, key=lambda r: -r[0]):
        px0 = int(round(ox + (ax - x0) * k)); px1 = max(px0 + 1, int(round(ox + (bx - x0) * k)))
        py0 = int(round(oy + (y1 - by) * k)); py1 = max(py0 + 1, int(round(oy + (y1 - ay) * k)))
        u0, v0, u1, v1 = [int(round(c * s)) for c in uv]
        if u1 <= u0: u1 = u0 + 1
        if v1 <= v0: v1 = v0 + 1
        part = tex.crop((u0, v0, u1, v1)).resize((px1 - px0, py1 - py0), Image.NEAREST)
        out.alpha_composite(part, (px0, py0))
    small = out.resize((16, 16), Image.BOX)
    a = np.array(small)
    a[..., 3] = np.where(a[..., 3] > 110, 255, 0)
    base = a.copy()
    for y in range(16):
        for x in range(16):
            if base[y, x, 3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and base[y + dy, x + dx, 3]
                                          for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                a[y, x] = (18, 16, 20, 255)
    return Image.fromarray(a, "RGBA")


def body_icon(img):
    """A little shirt: the body's front with both arms."""
    out = Image.new("RGBA", (16, 16))
    out.alpha_composite(img.crop((20, 20, 28, 32)), (4, 2))
    out.alpha_composite(img.crop((44, 20, 48, 32)), (0, 2))
    out.alpha_composite(img.crop((44, 20, 48, 32)).transpose(Image.FLIP_LEFT_RIGHT), (12, 2))
    a = np.array(out); base = a.copy()
    for y in range(16):
        for x in range(16):
            if base[y, x, 3] == 0 and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and base[y + dy, x + dx, 3]
                                          for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                a[y, x] = (18, 16, 20, 255)
    return Image.fromarray(a, "RGBA")


HATS = {k: v for k, v in [("top_hat", top_hat), ("cowboy_hat", cowboy_hat), ("wizard_hat", wizard_hat), ("viking_helm", viking_helm),
        ("chef_hat", chef_hat), ("beanie", beanie), ("bunny_ears", bunny_ears), ("cat_ears", cat_ears), ("halo", halo),
        ("devil_horns", devil_horns), ("flower_crown", flower_crown), ("frog_hat", frog_hat), ("mushroom_cap", mushroom_cap),
        ("traffic_cone", traffic_cone), ("party_hat", party_hat), ("headphones", headphones), ("graduation_cap", graduation_cap),
        ("frost_crown", frost_crown)]}
NECKS = {k: v for k, v in [("bow_tie", bow_tie), ("necktie", necktie), ("gold_medal", gold_medal), ("pearl_necklace", pearl_necklace),
         ("bandana", bandana), ("flower_lei", flower_lei), ("bone_necklace", bone_necklace), ("emerald_amulet", emerald_amulet),
         ("bell_collar", bell_collar), ("shark_tooth_necklace", shark_tooth_necklace)]}
BACKS = {k: v for k, v in [("angel_wings", angel_wings), ("dragon_wings", dragon_wings), ("butterfly_wings", butterfly_wings),
         ("jetpack", jetpack), ("arrow_quiver", arrow_quiver), ("explorer_pack", explorer_pack),
         ("sheathed_greatsword", sheathed_greatsword), ("turtle_shell", turtle_shell), ("guitar", guitar),
         ("royal_cape", royal_cape), ("shadow_cloak", shadow_cloak), ("phoenix_wings", phoenix_wings)]}
BODIES = {k: v for k, v in [("tuxedo", tuxedo), ("knight_tabard", knight_tabard), ("hoodie", hoodie), ("hawaiian_shirt", hawaiian_shirt),
          ("lab_coat", lab_coat), ("ninja_gi", ninja_gi), ("pirate_coat", pirate_coat), ("astronaut_suit", astronaut_suit),
          ("sports_jersey", sports_jersey), ("camo_jacket", camo_jacket)]}
NAMES = {k: " ".join(w.capitalize() for w in k.split("_")) for d in (HATS, NECKS, BACKS, BODIES) for k in d}
NAMES.update({"viking_helm": "Viking Helm", "frog_hat": "Frog Hat", "lab_coat": "Lab Coat", "ninja_gi": "Ninja Gi",
              "shark_tooth_necklace": "Shark Tooth Necklace", "sheathed_greatsword": "Sheathed Greatsword"})


def halo_icon():
    """The halo seen from a little above: a glowing gold ring."""
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) / 7.0) ** 2 + ((y - 7.5) / 3.6) ** 2
            if 0.55 <= d <= 1.0: im.putpixel((x, y), (255, 226, 110, 255) if d < 0.8 else (220, 170, 40, 255))
    return im
