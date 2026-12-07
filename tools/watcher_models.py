#!/usr/bin/env python3
"""The Farlands' Watcher as a textured, jointed figure (Items 2.0 remodel).

    python3 tools/watcher_models.py <unpacked FaultlineSMP.zip> [--preview tools/previews]

Four item models `faultline:watcher/<part>` (body, head, arm_l, arm_r). Each is modelled round ITS OWN JOINT at model (8, 8, 8),
front = +z (south), 1 px = 1/16 block at scale 1; the plugin (FaultlineItems FarlandsNight) draws them at scale 2 (~3.6 blocks tall)
and puts the head on the neck and the arms on the shoulders (JOINTS here = FarlandsNight.W_* there). Textures in
textures/item/watcher/. Hand-shaded pixel art, deterministic (fixed seeds).
"""
import json, math, os, sys
import numpy as np
from PIL import Image

JOINTS = dict(neck=(0.0, 22.0, 0.6), shoulder=(3.0, 20.6, 0.4))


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
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))


def img(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


# ------------------------------------------------------------------ textures

def tex_cloth(seed, base, hi, w=32, h=32, folds=5, rag=False, wrinkles=False):
    """Heavy black cloth: soft vertical folds, worn spots, frayed holes; `rag` tears the bottom into strips."""
    n = vnoise(w, h, 6, seed)
    n2 = vnoise(w, h, 12, seed + 1)
    r = rng(seed + 2)
    tears = [int(h - 1 - r.integers(2, 9)) for _ in range(w)] if rag else None
    if rag:                                     # strips: neighbours tear together
        for x in range(1, w):
            if r.random() < 0.7:
                tears[x] = (tears[x] + tears[x - 1]) // 2
    im = img(w, h)
    p = im.load()
    for y in range(h):
        for x in range(w):
            f = 0.5 + 0.5 * math.sin((x / w) * math.pi * 2 * folds + 1.7 * n[y, x] * 3)
            v = 0.15 + 0.45 * f * f + 0.25 * (n2[y, x] - 0.5)
            if wrinkles:
                v += 0.18 * max(0, math.sin(y * 1.3 + 2 * n[y, x]))
            v -= 0.25 * (y / h) ** 3                                      # dirtier toward the hem
            c = mix(base, hi, v)
            if n2[y, x] > 0.82:
                c = mix(c, (58, 50, 44), 0.35)                            # dust
            a = 255
            if rag and y > tears[x]:
                a = 0
            elif rag and y == tears[x]:
                c = mix(c, (60, 56, 62), 0.5)                             # frayed threads catch the light
            p[x, y] = c + (a,)
    return im


def tex_skin(seed, base, dark, w=32, h=32, veins=True):
    n = vnoise(w, h, 5, seed)
    n2 = vnoise(w, h, 14, seed + 1)
    im = img(w, h)
    p = im.load()
    for y in range(h):
        for x in range(w):
            v = 0.55 + 0.35 * (n[y, x] - 0.5) + 0.25 * (n2[y, x] - 0.5)
            p[x, y] = mix(dark, base, v) + (255,)
    if veins:
        r = rng(seed + 3)
        for _ in range(4):
            x, y = r.integers(0, w), r.integers(0, h)
            for _ in range(10):
                if 0 <= x < w and 0 <= y < h:
                    p[x, y] = mix(p[x, y][:3], (96, 40, 62), 0.55) + (255,)
                x += r.integers(-1, 2); y += 1
    return im


def tex_face(seed):
    """THE FACE (48 x 60): raw, bruised, too pale skin pulled tight; two deep sockets (not the same size), red pin-pricks deep in
    them, dried blood run down from each, cracks over the brow, the nose gone to two slits, the upper lip torn where the jaw hangs."""
    W, H = 48, 60
    n = vnoise(W, H, 6, seed)
    n2 = vnoise(W, H, 16, seed + 1)
    r = rng(seed + 2)
    SK, SKD, SKH, RAW = (176, 120, 114), (104, 58, 60), (206, 160, 150), (150, 54, 52)
    im = img(W, H)
    p = im.load()
    for y in range(H):
        for x in range(W):
            ex = abs(x - W / 2 + 0.5) / (W / 2)
            ey = (y - H * 0.45) / (H / 2)
            shade = 0.62 - 0.5 * ex ** 2.2 - 0.18 * max(0, ey) ** 2 + 0.22 * (n[y, x] - 0.5) + 0.12 * (n2[y, x] - 0.5)
            shade -= 0.12 * math.exp(-((y - 0.27 * H) / (0.05 * H)) ** 2)                          # under the brow
            shade -= 0.24 * math.exp(-((y - 0.64 * H) / (0.07 * H)) ** 2) * max(0, ex - 0.3) / 0.7  # hollow cheeks
            c = mix(SKD, SK, shade / 0.62)
            if shade > 0.6:
                c = mix(c, SKH, (shade - 0.6) * 1.6)
            if n2[y, x] > 0.8:
                c = mix(c, RAW, 0.4)                                       # raw patches
            p[x, y] = c + (255,)

    def socket(cx, cy, rx, ry, pup):
        for y in range(H):
            for x in range(W):
                d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
                if d < 1.9:
                    t = (1.9 - d) / 0.9
                    p[x, y] = mix(p[x, y][:3], (70, 14, 20), min(1, t)) + (255,)        # red-raw rim
                if d < 1.0:
                    p[x, y] = mix((30, 6, 10), (4, 2, 4), 1 - d) + (255,)              # the hollow, darkest at its middle
        px_, py_ = pup
        for dx in range(-1, 1):
            for dy in range(-1, 1):
                p[px_ + dx, py_ + dy] = (255, 52, 40, 255)
        p[px_, py_ - 1] = (255, 190, 170, 255)                                        # the glint
        for (dx, dy) in ((-2, -1), (1, -1), (-2, 0), (1, 0), (-1, -2), (0, -2), (-1, 1), (0, 1)):
            p[px_ + dx, py_ + dy] = mix(p[px_ + dx, py_ + dy][:3], (150, 20, 20), 0.6) + (255,)

    socket(14.5, 24.0, 7.4, 8.6, (15, 25))                                # left: bigger, lower, the pupil looks at you
    socket(33.5, 22.5, 6.4, 7.6, (32, 22))                                # right: smaller, the pupil off to one side
    # dried blood run down from each eye
    for (sx, sy, ln) in ((12, 31, 17), (17, 32, 10), (34, 29, 14)):
        x = sx
        for k in range(ln):
            y = sy + k
            if y >= H:
                break
            p[x, y] = mix(p[x, y][:3], (88, 8, 12), 0.85 - k * 0.03) + (255,)
            if r.random() < 0.15:
                x += r.choice([-1, 1])
    # cracks running down from the crown, branching, thinning out (drawn as a random walk, never straight)
    def crack(x, y, life, depth):
        while life > 0 and 0 <= x < W and 0 <= y < H:
            a = 0.85 * life / 14
            p[x, y] = mix(p[x, y][:3], (60, 14, 18), a) + (255,)
            if x + 1 < W:
                p[x + 1, y] = mix(p[x + 1, y][:3], SKH, 0.25 * a) + (255,)      # its lit edge
            y += 1 if r.random() < 0.7 else 0
            x += int(r.choice([-1, 0, 1]))
            life -= 1
            if depth < 2 and r.random() < 0.12:
                crack(x, y, int(life * 0.6), depth + 1)
    crack(26, 0, 13, 0); crack(13, 1, 9, 0); crack(36, 0, 7, 1)
    # the nose: two dark slits
    for y in range(34, 39):
        for x in (21, 26):
            p[x, y] = mix(p[x, y][:3], (30, 8, 10), 0.85) + (255,)
            p[x + (1 if x < 24 else -1), y] = mix(p[x + (1 if x < 24 else -1), y][:3], (60, 20, 22), 0.5) + (255,)
    # the upper lip, torn where the jaw drops away (the jaw's own model goes over the rest)
    for x in range(14, 34):
        yy = 45 + int(2 * math.sin(x * 0.9)) + (1 if r.random() < 0.3 else 0)
        for y in range(yy, H):
            p[x, y] = mix((20, 4, 6), (70, 12, 14), (y - yy) / 10) + (255,)
        p[x, yy - 1] = mix(p[x, yy - 1][:3], RAW, 0.7) + (255,)
    for x in range(15, 33, 3):                                            # upper teeth: uneven, yellowed, a gap
        if x in (21, 27):
            continue
        ln = 2 + (x * 7) % 3
        for y in range(46, 46 + ln):
            p[x, y] = mix((214, 200, 160), (150, 132, 96), (y - 46) / 4) + (255,)
            p[x + 1, y] = mix((190, 176, 136), (120, 104, 76), (y - 46) / 4) + (255,)
    return im


def tex_mouth(seed):
    """THE JAW (front, 24 x 48): a long gape hanging down over the chest: skin edges, a red-black throat, a few lower teeth, strands."""
    W, H = 24, 48
    n = vnoise(W, H, 4, seed)
    im = img(W, H)
    p = im.load()
    for y in range(H):
        for x in range(W):
            edge = min(x, W - 1 - x)
            if edge < 3 or y > H - 4:
                c = mix((104, 58, 60), (170, 116, 110), 0.3 + 0.5 * n[y, x])
                if edge == 2 or y == H - 4:
                    c = mix(c, (120, 30, 30), 0.7)                        # the raw inner lip
            else:
                t = y / H
                c = mix((92, 16, 18), (6, 2, 4), 0.35 + 0.65 * (1 - abs(t - 0.6) * 1.6) + 0.15 * (n[y, x] - 0.5))
            p[x, y] = c + (255,)
    for x in range(4, 20, 3):                                             # lower teeth, crooked
        ln = 2 + (x * 5) % 3
        for y in range(H - 4 - ln, H - 4):
            p[x, y] = (196, 180, 140, 255)
    for x in (8, 15):                                                     # strands across the gape
        for y in range(6, 6 + 14 + (x % 5)):
            p[x, y] = mix(p[x, y][:3], (150, 60, 62), 0.55) + (255,)
    return im


def tex_hair(seed, w=32, h=32, hang=False, front=False):
    """Lank black hair: strands with a faint blue-grey sheen; `hang` = loose strands with gaps, `front` = a few strands only."""
    r = rng(seed)
    im = img(w, h)
    p = im.load()
    for x in range(w):
        if front and not (x < 6 or x > w - 7 or x in (11, 12)):
            continue
        if (hang or front) and r.random() < 0.25:
            continue
        ln = h if not (hang or front) else int(h * (0.45 + 0.55 * r.random()))
        sheen = r.random()
        for y in range(ln):
            v = 0.12 + 0.25 * sheen * max(0, math.sin(y * 0.4 + x)) + 0.05 * r.random()
            p[x, y] = mix((8, 8, 10), (70, 74, 86), v) + (255,)
    return im


def tex_hand(seed, nails=False, w=16, h=32):
    im = tex_skin(seed, (150, 128, 122), (84, 66, 66), w, h, veins=False)
    p = im.load()
    for y in range(h):
        for x in range(w):
            if y % 10 in (4, 5):
                p[x, y] = mix(p[x, y][:3], (60, 40, 42), 0.45) + (255,)  # knuckle creases
            if nails and y > h - 6:
                p[x, y] = mix((40, 34, 30), (20, 16, 14), (y - (h - 6)) / 6) + (255,)
    return im


def textures():
    return {
        'coat': tex_cloth(11, (10, 9, 12), (52, 50, 60), folds=6),
        'coat_rag': tex_cloth(12, (10, 9, 12), (52, 50, 60), folds=7, rag=True),
        'coat_dark': tex_cloth(13, (4, 4, 6), (28, 26, 32), folds=4),
        'sleeve': tex_cloth(14, (10, 9, 12), (48, 46, 56), folds=2, wrinkles=True),
        'trouser': tex_cloth(15, (14, 13, 16), (40, 38, 44), folds=2),
        'shoe': tex_skin(16, (34, 28, 26), (8, 6, 6), veins=False),
        'shirt': tex_skin(17, (70, 34, 30), (24, 10, 10), veins=False),
        'skin': tex_skin(18, (176, 120, 114), (104, 58, 60)),
        'skin_d': tex_skin(19, (120, 72, 70), (60, 30, 32)),
        'face': tex_face(20),
        'mouth': tex_mouth(21),
        'hair': tex_hair(22),
        'hair_hang': tex_hair(23, hang=True),
        'hair_front': tex_hair(24, front=True),
        'hand': tex_hand(25),
        'finger': tex_hand(26, nails=True, w=8),
    }


# ------------------------------------------------------------------ models (joint at model (8, 8, 8), front = south)

class Model:
    def __init__(self):
        self.els = []
        self.used = set()

    def box(self, a, b, tex, south=None, rot=None):
        f = {}
        for name in ('north', 'south', 'east', 'west', 'up', 'down'):
            t = south if (name == 'south' and south) else tex
            self.used.add(t)
            f[name] = {'texture': '#' + t, 'uv': [0, 0, 16, 16]}
        e = {'from': [round(a[i] + 8, 3) for i in range(3)], 'to': [round(b[i] + 8, 3) for i in range(3)], 'faces': f}
        if rot:
            e['rotation'] = {'angle': rot[0], 'axis': rot[1], 'origin': [round(rot[2][i] + 8, 3) for i in range(3)]}
        self.els.append(e)

    def plate(self, a, b, tex, face='south'):
        """A single textured face (hair hanging in strands)."""
        self.used.add(tex)
        e = {'from': [round(a[i] + 8, 3) for i in range(3)], 'to': [round(b[i] + 8, 3) for i in range(3)],
             'faces': {face: {'texture': '#' + tex, 'uv': [0, 0, 16, 16]}, {'south': 'north', 'north': 'south', 'east': 'west', 'west': 'east'}[face]: {'texture': '#' + tex, 'uv': [16, 0, 0, 16]}}}
        self.els.append(e)

    def json(self):
        t = {k: f'faultline:item/watcher/{k}' for k in sorted(self.used)}
        t['particle'] = 'faultline:item/watcher/coat'
        return {'textures': t, 'elements': self.els,
                'display': {'fixed': {'rotation': [0, 0, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]}}}


def body():
    m = Model()
    for s in (-1, 1):
        x0, x1 = sorted((s * 0.6, s * 2.0))
        m.box((x0, 0, -0.7), (x1, 10.5, 0.7), 'trouser')
        m.box((x0 - 0.1, 0, -0.8), (x1 + 0.1, 0.8, 1.5), 'shoe')
    m.box((-2.8, 2.6, -1.7), (2.8, 12, 1.7), 'coat_rag')                         # the skirt, torn into strips at the hem
    m.box((-2.4, 11.5, -1.5), (2.4, 19.5, 1.4), 'coat')
    m.box((-0.5, 11.6, 1.4), (0.5, 19.4, 1.5), 'shirt')                           # where the coat hangs open
    m.box((-2.7, 18.4, -1.2), (2.7, 21.0, 2.0), 'coat')                           # the hunched chest
    m.box((-3.5, 19.8, -1.1), (3.5, 21.2, 1.9), 'coat')                           # shoulders
    m.box((-1.7, 20.8, -0.7), (1.7, 22.4, 1.9), 'coat_dark')                      # the collar turned up
    return m


def head():
    m = Model()
    m.box((-0.6, -0.4, -0.4), (0.6, 2.2, 0.8), 'skin_d')                          # the neck, too thin
    m.box((-2.0, 1.8, -1.6), (2.0, 7.0, 1.9), 'hair', south='face', rot=(0, 'y', (0, 0, 0)))
    m.box((-1.25, -2.8, 1.35), (1.25, 2.7, 2.2), 'skin', south='mouth')           # the jaw hanging open, down over the chest
    m.plate((-2.15, -1.8, -1.75), (2.15, 6.6, -1.75), 'hair_hang', 'north')       # hair down the back
    for s in (-1, 1):
        x = s * 2.08
        m.plate((x, -0.8, -1.6), (x, 6.6, 1.7), 'hair_hang', 'east' if s > 0 else 'west')
    m.plate((-2.05, 1.2, 2.2), (2.05, 7.05, 2.2), 'hair_front', 'south')          # strands over the face
    return m


def arm(side):
    m = Model()
    s = side
    m.box((-0.65, -8.0, -0.65), (0.65, 0.5, 0.65), 'sleeve')
    m.box((-0.55, -15.6, -0.35), (0.55, -7.7, 0.95), 'sleeve')
    m.box((-0.7, -16.1, -0.5), (0.7, -15.0, 1.1), 'coat_dark')                    # the cuff
    m.box((-0.6, -18.3, -0.3), (0.6, -15.9, 1.0), 'hand')
    for k, fx in enumerate((-0.45, -0.15, 0.15, 0.45)):
        ln = (3.6, 4.2, 4.0, 3.3)[k]
        m.box((fx - 0.16, -18.0 - ln, 0.15), (fx + 0.16, -18.0, 0.47), 'finger')
    m.box((s * -0.75 - 0.15, -18.2, 0.6), (s * -0.75 + 0.15, -16.4, 0.9), 'finger')   # the thumb, inside
    return m


# ------------------------------------------------------------------ preview (front + side, textures drawn)

def render(parts, texs, view, scale=16):
    W, Hh = 20 * scale, 34 * scale
    out = Image.new('RGBA', (W, Hh), (70, 62, 62, 255))
    quads = []
    face = 'south' if view == 'front' else 'east'
    for model, off in parts:
        for e in model['elements']:
            if face not in e['faces']:
                continue
            a = [e['from'][i] - 8 + off[i] for i in range(3)]
            b = [e['to'][i] - 8 + off[i] for i in range(3)]
            t = e['faces'][face]['texture'][1:]
            if view == 'front':
                u0, u1, depth = a[0], b[0], b[2]
            else:
                u0, u1, depth = -b[2], -a[2], b[0]
            quads.append((depth, u0, u1, a[1], b[1], t))
    for depth, u0, u1, y0, y1, t in sorted(quads):
        X0, X1 = int(W / 2 + u0 * scale), int(W / 2 + u1 * scale)
        Y0, Y1 = int(Hh - 20 - y1 * scale), int(Hh - 20 - y0 * scale)
        if X1 <= X0 or Y1 <= Y0:
            continue
        tex = texs[t].resize((X1 - X0, Y1 - Y0), Image.NEAREST)
        out.alpha_composite(tex, (X0, Y0))
    return out


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        sys.exit(1)
    pack = sys.argv[1]
    prev = sys.argv[sys.argv.index('--preview') + 1] if '--preview' in sys.argv else None
    mdir = os.path.join(pack, 'assets/faultline/models/item/watcher')
    idir = os.path.join(pack, 'assets/faultline/items/watcher')
    tdir = os.path.join(pack, 'assets/faultline/textures/item/watcher')
    for dd in (mdir, idir, tdir):
        os.makedirs(dd, exist_ok=True)
    texs = textures()
    for name, im in texs.items():
        im.save(os.path.join(tdir, name + '.png'), optimize=True)
    parts = {'body': body(), 'head': head(), 'arm_l': arm(1), 'arm_r': arm(-1)}
    for name, m in parts.items():
        with open(os.path.join(mdir, name + '.json'), 'w') as f:
            json.dump(m.json(), f, separators=(',', ':'))
        with open(os.path.join(idir, name + '.json'), 'w') as f:
            json.dump({'model': {'type': 'minecraft:model', 'model': f'faultline:item/watcher/{name}'}}, f, separators=(',', ':'))
        print(f'watcher/{name}: {len(m.els)} boxes')
    if prev:
        n, s = JOINTS['neck'], JOINTS['shoulder']
        lay = [(parts['body'].json(), (0, 0, 0)), (parts['head'].json(), n), (parts['arm_l'].json(), s), (parts['arm_r'].json(), (-s[0], s[1], s[2]))]
        a, b = render(lay, texs, 'front'), render(lay, texs, 'side')
        face = texs['face'].resize((48 * 6, 60 * 6), Image.NEAREST)
        out = Image.new('RGBA', (a.width * 2 + face.width + 20, a.height), (40, 36, 36, 255))
        out.alpha_composite(a, (0, 0)); out.alpha_composite(b, (a.width, 0)); out.alpha_composite(face, (a.width * 2 + 10, 40))
        os.makedirs(prev, exist_ok=True)
        out.convert('RGB').save(os.path.join(prev, 'watcher_model.png'))
        print('preview:', os.path.join(prev, 'watcher_model.png'))


if __name__ == '__main__':
    main()
