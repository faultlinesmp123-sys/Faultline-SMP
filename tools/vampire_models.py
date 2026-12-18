#!/usr/bin/env python3
"""The Vampire as a textured, jointed figure (Items 2.0 remodel; an original gothic design).

    /usr/bin/python3 tools/vampire_models.py <unpacked FaultlineSMP.zip> [--preview tools/previews]

Seven item models `faultline:vampire/<part>` (torso, head, arm_l, arm_r, leg_l, leg_r, cape). Each is modelled round ITS OWN
JOINT at model (8, 8, 8), front = +z (south), 1 px = 1/16 block at scale 1. FaultlineItems' VampireRig draws them at RIG scale
and chains them (JOINTS here = VampireRig.J_* there): the torso on the hips, the head on the neck, the arms on the shoulders,
the legs on the hips, the cape on the back of the collar. Textures in textures/item/vampire/. Deterministic (fixed seeds).
"""
import json, math, os, sys
import numpy as np
from PIL import Image

# joints in model px, measured from the feet (y up, +z = front)
JOINTS = dict(hip_l=(2.0, 15.0, 0.0), hip_r=(-2.0, 15.0, 0.0), waist=(0.0, 15.0, 0.0),
              neck=(0.0, 27.0, 0.0), shoulder_l=(5.2, 26.0, 0.0), shoulder_r=(-5.2, 26.0, 0.0), cape=(0.0, 27.2, -3.0))


def rng(seed):
    return np.random.default_rng(seed)


def vnoise(w, h, cells, seed):
    r = rng(seed)
    g = r.random((cells + 1, cells + 1))
    out = np.zeros((h, w))
    for y in range(h):
        for x in range(w):
            fx, fy = x * cells / w, y * cells / h
            x0, y0 = int(fx), int(fy)
            tx, ty = fx - x0, fy - y0
            tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
            out[y, x] = (g[y0, x0] * (1 - tx) + g[y0, x0 + 1] * tx) * (1 - ty) + (g[y0 + 1, x0] * (1 - tx) + g[y0 + 1, x0 + 1] * tx) * ty
    return out


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def img(w, h, c=(0, 0, 0, 0)):
    return Image.new('RGBA', (w, h), c)


# palette
SKIN, SKIN_D, SKIN_H = (196, 190, 206), (120, 112, 136), (226, 222, 234)
COAT, COAT_H = (18, 15, 22), (64, 56, 76)
RED, RED_D, RED_H = (132, 10, 22), (60, 4, 12), (196, 36, 46)
GOLD, GOLD_D = (224, 182, 74), (128, 88, 30)
HAIR, HAIR_H = (10, 9, 14), (74, 70, 96)
LINEN, LINEN_D = (232, 226, 214), (160, 150, 140)


def shade_fill(w, h, base, hi, seed, vert=0.25, cells=5, grain=0.12):
    """Soft lit-from-above-left fill with a little grain."""
    n = vnoise(w, h, cells, seed)
    n2 = vnoise(w, h, max(2, cells * 3), seed + 1)
    im = img(w, h)
    p = im.load()
    for y in range(h):
        for x in range(w):
            v = 0.55 + vert * (0.5 - y / max(1, h - 1)) + 0.25 * (n[y, x] - 0.5) + grain * (n2[y, x] - 0.5)
            v -= 0.12 * (x / max(1, w - 1))
            p[x, y] = mix(base, hi, v) + (255,)
    return im


def edge(im, c, a=0.55, sides='lrtb'):
    p = im.load()
    w, h = im.size
    for x in range(w):
        for y in range(h):
            if ('l' in sides and x == 0) or ('r' in sides and x == w - 1) or ('t' in sides and y == 0) or ('b' in sides and y == h - 1):
                p[x, y] = mix(p[x, y][:3], c, a) + (255,)
    return im


# ------------------------------------------------------------------ textures

def tex_face():
    """32 x 32: pale lavender-grey skin, slicked black hair with a sharp widow's peak, arched brows, deep-set glowing red eyes,
    a long shadowed nose, hollow cheeks, thin dark lips with two white fangs over the lower lip."""
    W = H = 32
    im = shade_fill(W, H, SKIN_D, SKIN_H, 101, vert=0.3, cells=4, grain=0.08)
    p = im.load()
    for y in range(H):
        for x in range(W):
            ex = abs(x - 15.5) / 16
            c = p[x, y][:3]
            c = mix(c, SKIN_D, 0.55 * ex ** 2.4)                                   # the face turns away at its sides
            if 17 <= y <= 24 and ex > 0.38:
                c = mix(c, SKIN_D, 0.35)                                          # hollow cheeks
            p[x, y] = c + (255,)
    # hair: widow's peak (V down to y 11 in the middle), sideburns down to y 18
    for x in range(W):
        top = 6 + int(5 * max(0, 1 - abs(x - 15.5) / 6)) if abs(x - 15.5) < 6 else 6 - int(abs(x - 15.5) > 13)
        if x < 3 or x > 28:
            top = 18
        for y in range(0, top):
            v = 0.12 + 0.35 * max(0, math.sin(x * 0.7 + y * 0.25)) * (1 - y / 14)
            p[x, y] = mix(HAIR, HAIR_H, v) + (255,)
        if top < H:
            p[x, top] = mix(p[x, top][:3], HAIR, 0.45) + (255,)                   # the hairline's soft edge
    # brows: arched, steep toward the middle
    for side in (-1, 1):
        for k in range(7):
            x = int(15.5 + side * (3 + k))
            y = 12 - (2 if k in (2, 3, 4) else 1 if k in (1, 5) else 0) + (1 if k == 0 else 0)
            p[x, y] = mix(HAIR, (30, 26, 40), 0.2) + (255,)
            p[x, y + 1] = mix(p[x, y + 1][:3], SKIN_D, 0.6) + (255,)            # the deep brow shadow under it
    # eyes: dark socket, red iris, bright core, a glint
    for side in (-1, 1):
        cx = 15.5 + side * 6
        for x in range(int(cx) - 3, int(cx) + 4):
            for y in range(13, 18):
                d = ((x - cx) / 3.2) ** 2 + ((y - 15.2) / 2.0) ** 2
                if d < 1.3:
                    p[x, y] = mix(p[x, y][:3], (54, 30, 60), min(1, (1.3 - d) * 1.4)) + (255,)
        for x in (int(cx) - 1, int(cx), int(cx) + 1):
            p[x, 15] = RED_H + (255,)
        p[int(cx), 15] = (255, 70, 60, 255)
        p[int(cx) - side, 15] = (255, 150, 130, 255)                            # the inner glint
        p[int(cx) - 2, 15] = (250, 236, 236, 255) if side < 0 else p[int(cx) - 2, 15]
        p[int(cx) + 2, 15] = (250, 236, 236, 255) if side > 0 else p[int(cx) + 2, 15]
    # nose: a long shadow down the right of the bridge, nostrils
    for y in range(15, 22):
        p[17, y] = mix(p[17, y][:3], SKIN_D, 0.55) + (255,)
        p[15, y] = mix(p[15, y][:3], SKIN_H, 0.35) + (255,)
    for x in (14, 17):
        p[x, 22] = mix(p[x, 22][:3], (70, 50, 80), 0.7) + (255,)
    # mouth: thin dark lips curving down at the ends, two fangs
    for x in range(11, 21):
        yy = 25 + (1 if x in (11, 20) else 0)
        p[x, yy] = (62, 16, 30, 255)
        p[x, yy + 1] = mix(p[x, yy + 1][:3], (110, 60, 90), 0.5) + (255,)
    for fx in (13, 18):
        p[fx, 26] = (246, 244, 238, 255)
        p[fx, 27] = (214, 210, 204, 255)
        p[fx, 28] = mix(p[fx, 28][:3], (190, 30, 40), 0.65) + (255,)             # a drop of blood on each tip
    # cheekbones lit, bags under the eyes, blue veins on the temples
    for side in (-1, 1):
        cx = 15.5 + side * 7
        for x in range(int(cx) - 2, int(cx) + 3):
            if 0 <= x < W:
                p[x, 19] = mix(p[x, 19][:3], SKIN_H, 0.5) + (255,)
                p[x, 20] = mix(p[x, 20][:3], SKIN_H, 0.25) + (255,)
        for x in range(int(15.5 + side * 6) - 2, int(15.5 + side * 6) + 3):
            p[x, 18] = mix(p[x, 18][:3], (108, 92, 128), 0.45) + (255,)
        vx = 2 if side < 0 else 29
        for k, y in enumerate(range(9, 16)):
            x = vx + (k % 3 == 0) * side
            p[x, y] = mix(p[x, y][:3], (104, 110, 170), 0.55) + (255,)
    for x in range(12, 20):                                                        # a crease between the brows
        if x in (15, 16):
            for y in (12, 13):
                p[x, y] = mix(p[x, y][:3], SKIN_D, 0.5) + (255,)
    # chin, jaw line
    for x in range(8, 24):
        p[x, 30] = mix(p[x, 30][:3], SKIN_D, 0.5) + (255,)
    return im


def tex_head_side(seed, back=False):
    """Hair slicked back over the side / back of the head; the side shows the pale temple and a pointed ear's root."""
    W = H = 32
    im = img(W, H)
    p = im.load()
    sk = shade_fill(W, H, SKIN_D, SKIN, seed)
    for y in range(H):
        for x in range(W):
            if back:
                hair_to = 26 + int(2 * math.sin(x * 0.9))
            else:
                hair_to = 9 + int(10 * (1 - x / W) ** 0.6) if x < 26 else 9  # hair sweeps back behind the ear
            if y < hair_to:
                v = 0.1 + 0.4 * max(0, math.sin(y * 0.55 - x * 0.18)) * (1 - y / H)
                p[x, y] = mix(HAIR, HAIR_H, v) + (255,)
            else:
                p[x, y] = sk.getpixel((x, y))
    if not back:
        for y in range(20, 32):
            p[3, y] = mix(p[3, y][:3], SKIN_D, 0.5) + (255,)                      # the jaw's back edge
    return im


def tex_hair_top():
    im = img(32, 32)
    p = im.load()
    for y in range(32):
        for x in range(32):
            v = 0.12 + 0.45 * max(0, math.sin(x * 0.5 + 0.2 * y)) * (y / 32)        # combed straight back
            p[x, y] = mix(HAIR, HAIR_H, v) + (255,)
    return im


def tex_ear():
    im = shade_fill(8, 16, SKIN_D, SKIN_H, 107)
    p = im.load()
    for y in range(16):
        for x in range(8):
            if y < 6 and x > 1 + (6 - y) * 0.9:
                p[x, y] = (0, 0, 0, 0)                                            # the pointed tip
            elif 4 < y < 13 and 2 < x < 6:
                p[x, y] = mix(p[x, y][:3], (140, 90, 120), 0.4) + (255,)
    return im


def tex_coat_front():
    """Tailcoat front (32 x 48): black lapels opening over a red brocade waistcoat with a row of gold buttons, a white cravat
    tied at the throat with a red stone pin."""
    W, H = 32, 48
    im = shade_fill(W, H, COAT, COAT_H, 111, vert=0.2)
    p = im.load()
    wc = shade_fill(W, H, RED_D, RED, 112, vert=0.15, cells=6)
    for y in range(H):
        open_w = int(1 + y * 0.34) if y < 30 else int(11 - (y - 30) * 0.7)     # the V the coat opens in
        for x in range(W):
            if abs(x - 15.5) < open_w and y < 44:
                c = wc.getpixel((x, y))[:3]
                if (x + y * 2) % 7 == 0 or (x * 3 - y) % 9 == 0:
                    c = mix(c, (170, 40, 50), 0.35)                                 # brocade
                p[x, y] = c + (255,)
            elif abs(abs(x - 15.5) - open_w) < 1.5 and y < 44:
                p[x, y] = mix(p[x, y][:3], (90, 82, 104), 0.6) + (255,)              # the lapel's lit edge
    for y in range(2, 44):                                                         # gold scrollwork beside each lapel
        open_w = int(1 + y * 0.34) if y < 30 else int(11 - (y - 30) * 0.7)
        for side in (-1, 1):
            x = int(15.5 + side * (open_w + 2.5 + 1.2 * math.sin(y * 0.9)))
            if 0 <= x < W and y % 3 != 2:
                p[x, y] = mix(GOLD_D, GOLD, 0.4 + 0.4 * math.sin(y)) + (255,)
            if 0 <= x + side < W and y % 6 == 0:
                p[x + side, y] = GOLD_D + (255,)
    for x in range(W):                                                             # the hem band
        for y in (45, 46):
            if (x + y) % 4 != 0:
                p[x, y] = mix(RED_D, GOLD_D, 0.35 if y == 45 else 0.1) + (255,)
    for y in range(9, 40, 6):                                                      # gold buttons
        for x in (15, 16):
            p[x, y] = GOLD + (255,)
            p[x, y + 1] = GOLD_D + (255,)
    for y in range(0, 10):                                                         # the cravat
        half = 5 - abs(y - 4) * 0.7
        for x in range(W):
            if abs(x - 15.5) < half:
                v = 0.65 + 0.3 * math.sin(x * 1.2 + y * 0.7)
                p[x, y] = mix(LINEN_D, LINEN, v) + (255,)
    for x in (15, 16):
        for y in (3, 4):
            p[x, y] = (220, 20, 40, 255)                                            # the pin
    p[15, 3] = (255, 140, 140, 255)
    for x in range(W):                                                             # a sash at the waist
        for y in (40, 41):
            p[x, y] = mix(RED_D, RED, 0.5 + 0.3 * math.sin(x)) + (255,)
    return edge(im, (6, 4, 8), 0.6, 'lr')


def tex_coat(seed, w=32, h=48, folds=3):
    im = shade_fill(w, h, COAT, COAT_H, seed, vert=0.2)
    p = im.load()
    for y in range(h):
        for x in range(w):
            f = 0.5 + 0.5 * math.sin(x / w * math.pi * 2 * folds)
            p[x, y] = mix(p[x, y][:3], COAT_H, 0.18 * f * f) + (255,)
    return edge(im, (4, 3, 6), 0.5)


def tex_coat_back():
    im = tex_coat(122, 32, 48, 3)
    p = im.load()
    for y in range(4, 44, 1):                                                      # embroidered seams down the back
        for x in (6, 25):
            if y % 4 != 3:
                p[x, y] = mix(p[x, y][:3], (120, 20, 30), 0.55) + (255,)
    bat(p, 15.5, 14, 1.0, GOLD_D, GOLD)
    return im


def bat(p, cx, cy, k, dark, light):
    """A small embroidered bat: body, ears, two scalloped wings."""
    pts = []
    for x in range(-7, 8):
        top = -1 - int(2.2 * (1 - abs(x) / 7.5) ** 0.6) if abs(x) > 1 else -2
        bot = 1 + (1 if abs(x) % 3 == 1 else 0) if abs(x) > 1 else 3
        for y in range(top, bot + 1):
            pts.append((x, y))
    pts += [(-1, -3), (1, -3)]
    for (x, y) in pts:
        for ox in range(max(1, int(round(k)))):
            for oy in range(max(1, int(round(k)))):
                X, Y = int(cx + x * k) + ox, int(cy + y * k) + oy
                try:
                    p[X, Y] = mix(dark, light, 0.5 + 0.3 * math.sin(x + y)) + (255,)
                except IndexError:
                    pass


def tex_tails():
    """The coat's tails behind the legs, split up the middle."""
    W, H = 32, 32
    im = tex_coat(113, W, H, 4)
    p = im.load()
    for y in range(H - 4, H - 1):                                                  # embroidery over the hem
        for x in range(W):
            if (x + y) % 3 == 0:
                p[x, y] = mix(p[x, y][:3], GOLD_D, 0.6) + (255,)
    for y in range(H):
        for x in range(W):
            if abs(x - 15.5) < 1 + y * 0.12 and y > 4:
                p[x, y] = (0, 0, 0, 0)
            if y == H - 1:
                p[x, y] = mix(p[x, y][:3], RED, 0.6) + (p[x, y][3],)                 # red piping on the hem
    return im


def tex_sleeve(seed):
    W, H = 16, 48
    im = tex_coat(seed, W, H, 1)
    p = im.load()
    for y in range(H - 8, H):
        for x in range(W):
            p[x, y] = mix(RED_D, RED, 0.4 + 0.4 * ((y - H + 8) / 8)) + (255,)       # red cuff
    for x in range(W):
        p[x, H - 9] = GOLD_D + (255,)
    for y in range(H - 4, H):                                                      # lace spilling from the cuff
        for x in range(0, W, 2):
            p[x, y] = mix(p[x, y][:3], LINEN, 0.7) + (255,)
    return im


def tex_hand():
    im = shade_fill(16, 16, SKIN_D, SKIN_H, 121)
    p = im.load()
    for y in range(16):
        for x in range(16):
            if y % 5 == 2:
                p[x, y] = mix(p[x, y][:3], SKIN_D, 0.4) + (255,)
    return im


def tex_claw():
    im = img(8, 16)
    p = im.load()
    for y in range(16):
        for x in range(8):
            if y < 9:
                p[x, y] = mix(SKIN_D, SKIN, 0.4 + 0.2 * math.sin(x)) + (255,)
            else:
                t = (y - 9) / 7
                p[x, y] = mix((44, 30, 44), (12, 6, 12), t) + (255,)                # long black nails
    return im


def tex_trouser(seed):
    im = shade_fill(16, 48, (16, 14, 20), (52, 48, 62), seed, vert=0.1)
    p = im.load()
    for y in range(48):
        p[7, y] = mix(p[7, y][:3], (70, 66, 84), 0.4) + (255,)                     # the crease
    return im


def tex_boot(seed):
    im = shade_fill(16, 16, (6, 5, 8), (56, 52, 66), seed, vert=0.4)
    p = im.load()
    for x in range(16):
        p[x, 0] = mix(p[x, 0][:3], (90, 86, 100), 0.5) + (255,)                    # the boot top's turned edge
        p[x, 15] = (4, 3, 5, 255)
    for y in range(4, 9):
        p[11, y] = mix(p[11, y][:3], (160, 156, 176), 0.6) + (255,)              # a polished shine
    return im


def tex_cape(outside, seed):
    """The cape (32 x 64): black outside / blood-red silk inside; the hem cut in three bat-wing scallops."""
    W, H = 32, 64
    base, hi = ((10, 8, 14), (58, 50, 72)) if outside else (RED_D, RED_H)
    im = shade_fill(W, H, base, hi, seed, vert=0.2, cells=4)
    p = im.load()
    for y in range(H):
        for x in range(W):
            f = 0.5 + 0.5 * math.sin(x / W * math.pi * 2 * 3.0 + y * 0.03)
            c = mix(p[x, y][:3], hi, 0.28 * f ** 3)                                 # folds
            if not outside:
                c = mix(c, (230, 70, 80), 0.25 * max(0, f - 0.85) * 6)               # silk sheen
            u = (x % 11) / 10.66
            hem = H - 1 - int(7 * (1 - (2 * u - 1) ** 2))                          # the scallops
            if (x * 37) % 13 == 0:
                hem -= 3 + (x * 7) % 4                                              # torn notches
            a = 255 if y <= hem else 0
            if y == hem:
                c = mix(c, RED if outside else RED_D, 0.6)
            elif not outside and (x in (1, W - 2) or y == hem - 2) and (x + y) % 2 == 0:
                c = mix(c, GOLD_D, 0.55)                                            # stitching along the lining's edge
            p[x, y] = c + (a,)
    if outside:
        for y in range(H):                                                         # moth holes
            for x in range(W):
                if (x * 131 + y * 71) % 509 == 0 and 10 < y < H - 12:
                    p[x, y] = (0, 0, 0, 0)
        bat(p, 15.5, 18, 2.0, (70, 8, 18), (170, 28, 40))
    return im


def tex_collar(inside):
    W, H = 16, 32
    im = shade_fill(W, H, RED_D if inside else (10, 8, 14), RED_H if inside else (60, 52, 72), 131 + inside, vert=0.35)
    p = im.load()
    for y in range(H):
        for x in range(W):
            if y < 6 and abs(x - 7.5) > 1.2 * y + 1:
                p[x, y] = (0, 0, 0, 0)                                              # pointed tips
            if inside and (x == 0 or x == W - 1):
                p[x, y] = mix(p[x, y][:3], (6, 4, 8), 0.7) + (p[x, y][3],)
    return im


def tex_chain():
    im = img(16, 16)
    p = im.load()
    for x in range(16):
        for y in range(16):
            p[x, y] = mix(GOLD_D, GOLD, 0.5 + 0.5 * math.sin(x * 1.4)) + (255,)
    return im


def tex_medal():
    im = img(16, 16)
    p = im.load()
    for x in range(16):
        for y in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7.6:
                c = mix(GOLD_D, GOLD, 0.8 - d / 10)
                if d < 4:
                    c = mix(RED, RED_H, 0.6 - d / 8)
                p[x, y] = c + (255,)
    return im


def tex_fringe():
    im = img(16, 16)
    p = im.load()
    for x in range(16):
        for y in range(16):
            if y < 5:
                p[x, y] = mix(GOLD_D, GOLD, 0.5 + 0.4 * math.sin(x * 0.8)) + (255,)
            elif x % 2 == 0 and y < 12 + (x % 4):
                p[x, y] = mix(GOLD, GOLD_D, (y - 5) / 9) + (255,)
    return im


def tex_eye():
    im = img(16, 16)
    p = im.load()
    for x in range(16):
        for y in range(16):
            d = abs(x - 7.5) / 8 + abs(y - 7.5) / 8
            p[x, y] = mix((255, 200, 180), (220, 20, 30), d * 1.6) + (255,)
    return im


def textures():
    return {
        'face': tex_face(), 'head_side': tex_head_side(102), 'head_back': tex_head_side(103, back=True), 'hair': tex_hair_top(),
        'ear': tex_ear(), 'neck': shade_fill(16, 16, SKIN_D, SKIN, 104),
        'coat_front': tex_coat_front(), 'coat': tex_coat(114), 'coat_side': tex_coat(115, 16, 48, 1), 'tails': tex_tails(),
        'sleeve': tex_sleeve(116), 'hand': tex_hand(), 'claw': tex_claw(),
        'trouser': tex_trouser(117), 'boot': tex_boot(118),
        'cape_out': tex_cape(True, 119), 'cape_in': tex_cape(False, 120),
        'collar_out': tex_collar(0), 'collar_in': tex_collar(1), 'chain': tex_chain(), 'medal': tex_medal(),
        'coat_back': tex_coat_back(), 'fringe': tex_fringe(), 'eye': tex_eye(),
    }


# ------------------------------------------------------------------ models

class Model:
    """Boxes in px relative to the part's joint (model (8, 8, 8)); each face takes a texture stretched over it."""
    def __init__(self):
        self.els = []
        self.used = set()

    def box(self, a, b, tex, faces=None, rot=None, skip=()):
        faces = faces or {}
        f = {}
        for name in ('north', 'south', 'east', 'west', 'up', 'down'):
            if name in skip:
                continue
            t = faces.get(name, tex)
            self.used.add(t)
            f[name] = {'texture': '#' + t, 'uv': [0, 0, 16, 16]}
        e = {'from': [round(a[i] + 8, 3) for i in range(3)], 'to': [round(b[i] + 8, 3) for i in range(3)], 'faces': f}
        if rot:
            e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': [round(rot[2][i] + 8, 3) for i in range(3)]}
        for v in e['from'] + e['to']:
            assert -16 <= v <= 32, (a, b, v)
        self.els.append(e)

    def plate(self, a, b, front, back, face='south', rot=None):
        """A thin double-sided sheet (cape, collar)."""
        opp = {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[face]
        self.used.update((front, back))
        e = {'from': [round(a[i] + 8, 3) for i in range(3)], 'to': [round(b[i] + 8, 3) for i in range(3)],
             'faces': {face: {'texture': '#' + front, 'uv': [0, 0, 16, 16]}, opp: {'texture': '#' + back, 'uv': [16, 0, 0, 16]}}}
        if rot:
            e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': [round(rot[2][i] + 8, 3) for i in range(3)]}
        self.els.append(e)

    def json(self):
        t = {k: f'faultline:item/vampire/{k}' for k in sorted(self.used)}
        t['particle'] = 'faultline:item/vampire/coat'
        return {'textures': t, 'elements': self.els,
                'display': {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}


def torso():
    """From the waist (y 0) up to the shoulders (y 12); 9 wide, 4.4 deep; the standing collar and tails hang off it."""
    m = Model()
    m.box((-4.3, 0, -2.0), (4.3, 11.0, 2.2), 'coat', faces={'south': 'coat_front', 'north': 'coat_back', 'east': 'coat_side', 'west': 'coat_side'})
    for s in (-1, 1):                                                                                     # broad shoulder pads
        x0, x1 = sorted((s * 2.4, s * 5.0))
        m.box((x0, 9.4, -2.3), (x1, 12.2, 2.4), 'coat', faces={'east': 'coat_side', 'west': 'coat_side'})
        ex0, ex1 = sorted((s * 3.6, s * 5.4))
        m.box((ex0, 11.6, -2.5), (ex1, 12.6, 2.6), 'fringe')                                                    # gold epaulette
        m.box((ex0 + (0.2 if s < 0 else 0), 10.2, -2.55), (ex1 - (0.2 if s > 0 else 0), 11.7, 2.65), 'fringe', skip=('up', 'down'))
    m.box((-4.6, -3.0, -2.6), (4.6, 1.2, 2.5), 'coat')                                                    # the coat's waist / hips
    m.plate((-4.2, -11.5, -2.7), (4.2, -1.0, -2.7), 'tails', 'tails', 'north')                           # the tails behind the legs
    # the high standing collar: two flared plates behind the head, red inside
    for s in (-1, 1):
        x0, x1 = sorted((s * 0.6, s * 5.0))
        m.plate((x0, 10.5, -3.9), (x1, 19.5, -3.9), 'collar_in', 'collar_out', 'south', rot=(22.5 * s, 'y', (s * 0.6, 12, -3.9)))
    m.box((-1.6, 11.0, -1.0), (1.6, 12.4, 1.6), 'neck')
    # a gold chain across the chest with a red medallion
    m.box((-2.6, 7.4, 2.2), (2.6, 7.9, 2.45), 'chain')
    m.box((-0.9, 5.6, 2.25), (0.9, 7.6, 2.6), 'medal')
    return m


def head():
    m = Model()
    m.box((-3.6, 0.4, -3.4), (3.6, 8.2, 3.6), 'head_side',
          faces={'south': 'face', 'north': 'head_back', 'up': 'hair', 'down': 'neck'})
    m.box((-3.9, 6.8, -3.8), (3.9, 8.9, 2.6), 'hair', faces={'south': 'hair', 'north': 'head_back'})     # slicked hair on top
    m.box((-3.85, 3.0, -3.75), (3.85, 7.0, -3.4), 'head_back', skip=('up', 'down'))                       # hair down the back
    for s in (-1, 1):                                                                                     # pointed ears
        x0, x1 = sorted((s * 3.6, s * 4.3))
        m.box((x0, 3.4, -0.9), (x1, 7.6, 0.9), 'ear', rot=(-22.5, 'x', (s * 3.9, 4.5, 0)))
    return m


def arm(side):
    m = Model()
    m.box((-1.4, -9.0, -1.4), (1.4, 1.2, 1.4), 'sleeve')
    m.box((-1.25, -12.6, -1.15), (1.25, -9.0, 1.25), 'sleeve')
    m.box((-1.0, -14.6, -0.9), (1.0, -12.4, 1.1), 'hand')
    for k, fx in enumerate((-0.7, -0.2, 0.3, 0.75)):                                                     # long clawed fingers
        ln = (2.6, 3.2, 3.0, 2.3)[k]
        m.box((fx - 0.22, -14.6 - ln, -0.2), (fx + 0.22, -14.4, 0.25), 'claw', rot=(-22.5, 'x', (fx, -14.5, 0)))
    m.box((side * -1.0 - 0.25, -14.3, 0.4), (side * -1.0 + 0.25, -12.8, 0.9), 'claw')                   # thumb
    for fx in ((-0.7, 0.3) if side > 0 else (-0.2, 0.75)):                                              # gold rings
        m.box((fx - 0.3, -15.6, -0.3), (fx + 0.3, -15.1, 0.35), 'chain')
    m.box((-0.55, -13.9, 1.05), (0.15, -13.2, 1.3), 'medal')                                              # a signet's red stone
    return m


def eyes():
    """Two glowing slits, drawn on their own display at full brightness so they shine in the dark (same joint as the head)."""
    m = Model()
    for side in (-1, 1):
        x = side * 1.35
        m.box((x - 0.36, 4.2, 3.62), (x + 0.36, 4.62, 3.7), 'eye')
    return m


def leg():
    m = Model()
    m.box((-1.6, -13.0, -1.5), (1.6, 0.4, 1.5), 'trouser')
    m.box((-1.75, -15.0, -1.8), (1.75, -10.2, 1.7), 'boot')
    m.box((-1.7, -15.0, 1.7), (1.7, -13.2, 3.0), 'boot')                                                  # the toe
    return m


def cape():
    """Hangs from the back of the collar (joint) down to the ankles, wider at the hem; a little curve round the shoulders."""
    m = Model()
    m.plate((-5.6, -24.0, -0.2), (5.6, 0.4, -0.2), 'cape_in', 'cape_out', 'south')
    for s in (-1, 1):
        x0, x1 = sorted((s * 5.4, s * 7.4))
        m.plate((x0, -23.6, -0.2), (x1, 0.0, -0.2), 'cape_in', 'cape_out', 'south', rot=(22.5 * s, 'y', (s * 5.4, 0, -0.2)))
    m.box((-5.4, -0.6, -0.6), (5.4, 0.7, 0.1), 'chain')                                                   # the clasp chain over the shoulders
    return m


PARTS = {'torso': torso, 'head': head, 'eyes': eyes, 'arm_l': lambda: arm(1), 'arm_r': lambda: arm(-1), 'leg_l': leg, 'leg_r': leg, 'cape': cape}


# ------------------------------------------------------------------ preview (front / side / back, painter's order)

def render(lay, texs, view, scale=14):
    W, Hh = 26 * scale, 40 * scale
    out = Image.new('RGBA', (W, Hh), (52, 46, 58, 255))
    face = {'front': 'south', 'side': 'east', 'back': 'north'}[view]
    quads = []
    for model, off in lay:
        for e in model['elements']:
            if face not in e['faces']:
                continue
            a = [e['from'][i] - 8 + off[i] for i in range(3)]
            b = [e['to'][i] - 8 + off[i] for i in range(3)]
            t = e['faces'][face]['texture'][1:]
            if view == 'front':
                u0, u1, depth = a[0], b[0], b[2]
            elif view == 'back':
                u0, u1, depth = -b[0], -a[0], -a[2]
            else:
                u0, u1, depth = -b[2], -a[2], b[0]
            quads.append((depth, u0, u1, a[1], b[1], t, view == 'back'))
    for depth, u0, u1, y0, y1, t, mirror in sorted(quads):
        X0, X1 = int(W / 2 + u0 * scale), int(W / 2 + u1 * scale)
        Y0, Y1 = int(Hh - 20 - y1 * scale), int(Hh - 20 - y0 * scale)
        if X1 - X0 < 1 or Y1 - Y0 < 1:
            continue
        tex = texs[t].resize((X1 - X0, Y1 - Y0), Image.NEAREST)
        if mirror:
            tex = tex.transpose(Image.FLIP_LEFT_RIGHT)
        out.alpha_composite(tex, (X0, Y0))
    return out


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    pack = sys.argv[1]
    prev = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
    mdir = os.path.join(pack, 'assets/faultline/models/item/vampire')
    idir = os.path.join(pack, 'assets/faultline/items/vampire')
    tdir = os.path.join(pack, 'assets/faultline/textures/item/vampire')
    for dd in (mdir, idir, tdir):
        os.makedirs(dd, exist_ok=True)
    texs = textures()
    for name, im in texs.items():
        im.save(os.path.join(tdir, name + '.png'), optimize=True)
    models = {n: f() for n, f in PARTS.items()}
    for name, m in models.items():
        with open(os.path.join(mdir, name + '.json'), 'w') as f:
            json.dump(m.json(), f, separators=(',', ':'))
        with open(os.path.join(idir, name + '.json'), 'w') as f:
            json.dump({'model': {'type': 'minecraft:model', 'model': f'faultline:item/vampire/{name}'}}, f, separators=(',', ':'))
        print(f'vampire/{name}: {len(m.els)} boxes')
    if prev:
        J = JOINTS
        lay = [(models['leg_l'].json(), J['hip_l']), (models['leg_r'].json(), J['hip_r']), (models['torso'].json(), J['waist']),
               (models['head'].json(), J['neck']), (models['eyes'].json(), J['neck']), (models['arm_l'].json(), J['shoulder_l']), (models['arm_r'].json(), J['shoulder_r']),
               (models['cape'].json(), J['cape'])]
        a = render(lay, texs, 'front')
        b = render([x for x in lay if x[0] is not None], texs, 'side')
        c = render(lay, texs, 'back')
        face = texs['face'].resize((32 * 9, 32 * 9), Image.NEAREST)
        out = Image.new('RGBA', (a.width * 3 + face.width + 30, a.height), (34, 30, 38, 255))
        out.alpha_composite(a, (0, 0)); out.alpha_composite(b, (a.width, 0)); out.alpha_composite(c, (a.width * 2, 0))
        out.alpha_composite(face, (a.width * 3 + 15, 60))
        os.makedirs(prev, exist_ok=True)
        out.convert('RGB').save(os.path.join(prev, 'vampire_model.png'))
        print('preview:', os.path.join(prev, 'vampire_model.png'))


if __name__ == '__main__':
    main()
