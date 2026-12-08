#!/usr/bin/env python3
"""The Demon Eye, detailed (2.0): a round blood-shot eyeball with a raised iris, a slit pupil and a wet highlight,
veins, a dark lid crease round the iris, and six tapering optic-nerve tendrils trailing behind it. The open-mouth form
(`demon_eye_mouth`) swaps the iris for a gaping maw with gums and two rings of teeth.

Same model names, same envelope (body 0.5..15.5, front = south +z, tendrils toward -z) as the old one, so the plugin's
transforms and scales are unchanged.

    python3 tools/demon_eye_models.py <unpacked-pack> [--preview tools/previews]
"""
import json, math, os, random, sys
from PIL import Image, ImageDraw

NS = "faultline"
S = 32  # texture size


def px(img, x, y, c):
    if 0 <= x < img.width and 0 <= y < img.height:
        img.putpixel((x, y), c)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def veins(img, rnd, n, col, start=None, steps=26):
    for _ in range(n):
        x, y = start if start else (rnd.uniform(0, S), rnd.uniform(0, S))
        a = rnd.uniform(0, math.tau)
        w = 1.0
        for i in range(steps):
            a += rnd.uniform(-0.6, 0.6)
            x += math.cos(a)
            y += math.sin(a)
            c = mix(col, img.getpixel((int(x) % S, int(y) % S)), i / steps * 0.7)
            px(img, int(x) % S, int(y) % S, c)
            if rnd.random() < 0.06:  # a branch
                veins(img, rnd, 1, mix(col, (255, 220, 215, 255), 0.35), (x, y), steps // 3)


def sclera(rnd, back=False):
    img = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            n = rnd.uniform(-10, 10)
            base = (232 + n, 214 + n, 206 + n) if not back else (190 + n, 150 + n, 148 + n)
            img.putpixel((x, y), tuple(int(max(0, min(255, v))) for v in base) + (255,))
    # bruised, wet shading in patches
    for _ in range(10):
        cx, cy, r = rnd.uniform(0, S), rnd.uniform(0, S), rnd.uniform(2, 6)
        for y in range(S):
            for x in range(S):
                d = math.hypot(x - cx, y - cy)
                if d < r:
                    img.putpixel((x, y), mix(img.getpixel((x, y)), (205, 140, 140, 255), 0.35 * (1 - d / r)))
    veins(img, rnd, 5 if not back else 8, (150, 12, 18, 255))
    veins(img, rnd, 2, (95, 0, 8, 255))
    return img


def iris(rnd, mouth=False):
    img = Image.new("RGBA", (S, S), (96, 20, 28, 255))  # the lid crease fills the corners
    c = (S - 1) / 2
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - c, y - c) / (S / 2)
            a = math.atan2(y - c, x - c)
            if mouth:
                if d > 1.0:
                    continue
                if d > 0.86:  # lips
                    col = mix((120, 18, 26, 255), (70, 6, 12, 255), (d - 0.86) / 0.14)
                elif d > 0.68:  # gums
                    col = mix((200, 70, 80, 255), (150, 30, 44, 255), rnd.random() * 0.4)
                else:  # throat, darker toward the middle
                    col = mix((60, 0, 6, 255), (8, 0, 0, 255), 1 - d / 0.68)
            else:
                if d > 1.0:
                    continue
                if d > 0.92:  # dark limbal ring
                    col = (40, 4, 6, 255)
                else:
                    streak = 0.5 + 0.5 * math.sin(a * 23 + rnd.uniform(-0.4, 0.4))
                    col = mix((210, 60, 10, 255), (120, 0, 12, 255), d * 0.8 + streak * 0.25)
                    if d < 0.42:
                        col = mix(col, (255, 170, 40, 255), (0.42 - d) * 1.6)  # a hot ring round the pupil
            img.putpixel((x, y), col)
    if mouth:  # teeth round the gums: little white triangles pointing in
        for i in range(14):
            a = i / 14 * math.tau + 0.1
            for k in range(5):
                r = 0.82 - k * 0.07
                w = 1.6 - k * 0.3
                for t in (-w, 0, w):
                    aa = a + t / (r * S / 2)
                    px(img, int(c + math.cos(aa) * r * S / 2), int(c + math.sin(aa) * r * S / 2),
                       mix((248, 240, 220, 255), (190, 170, 140, 255), k / 5))
    else:  # slit pupil + highlight
        for y in range(S):
            for x in range(S):
                dx, dy = (x - c) / 2.6, (y - c) / 11.0
                if dx * dx + dy * dy < 1:
                    img.putpixel((x, y), (6, 0, 0, 255))
        for (hx, hy, r) in ((c - 6, c - 7, 2.6), (c + 5, c + 6, 1.2)):
            for y in range(S):
                for x in range(S):
                    if math.hypot(x - hx, y - hy) < r:
                        img.putpixel((x, y), (255, 250, 240, 255))
    return img


def lid(rnd, mouth=False):
    """The front face round the iris: sclera fading into a dark, wrinkled crease."""
    img = sclera(rnd)
    c = (S - 1) / 2
    for y in range(S):
        for x in range(S):
            d = math.hypot(x - c, y - c) / (S / 2)
            if d > 0.55:
                t = min(1, (d - 0.55) / 0.5)
                img.putpixel((x, y), mix(img.getpixel((x, y)), (110, 30, 36, 255) if not mouth else (90, 10, 18, 255), t * 0.55))
    return img


def tendril(rnd):
    img = Image.new("RGBA", (S, S))
    for y in range(S):
        for x in range(S):
            band = 0.5 + 0.5 * math.sin(y * 1.3 + math.sin(x * 0.7) * 1.2)
            col = mix((120, 10, 20, 255), (60, 0, 8, 255), band)
            col = mix(col, (190, 60, 70, 255), max(0, rnd.uniform(-0.3, 0.25)))
            img.putpixel((x, y), col)
    veins(img, rnd, 4, (220, 90, 100, 255), steps=18)
    return img


def tooth_tex(rnd):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), mix((246, 238, 214, 255), (170, 150, 118, 255), y / 15 * 0.6 + rnd.uniform(0, 0.15)))
    return img


def face(tex, uv=(0, 0, 16, 16)):
    return {"texture": tex, "uv": list(uv)}


def box(f, t, tex, south=None, north=None, uv=(0, 0, 16, 16)):
    faces = {k: face(tex, uv) for k in ("north", "east", "south", "west", "up", "down")}
    if south:
        faces["south"] = face(south)
    if north:
        faces["north"] = face(north)
    return {"from": [round(v, 3) for v in f], "to": [round(v, 3) for v in t], "faces": faces}


def body():
    """A round eyeball out of crossed slabs (envelope 0.5..15.5), the back (north) half darker."""
    els = []
    C, R = 8.0, 7.5
    for k in range(-3, 4):  # slices along y: each a rounded cross
        y0 = C + k * 2 - 1
        rr = math.sqrt(max(0.0, R * R - (k * 2) ** 2))
        a = rr * 0.92
        b = rr * 0.62
        els.append(box((C - a, y0, C - b), (C + a, y0 + 2, C + b), "#side", south="#lid", north="#back"))
        els.append(box((C - b, y0, C - a), (C + b, y0 + 2, C + a), "#side", south="#lid", north="#back"))
    return els


def model(mouth):
    rnd = random.Random(7)
    els = body()
    # the raised iris / maw plate and its lid ring
    els.append(box((3.6, 3.6, 14.6), (12.4, 12.4, 15.6), "#lid", south="#lid"))
    els.append(box((4.2, 4.2, 15.3), (11.8, 11.8, 16.1), "#rim", south="#iris"))
    if mouth:  # teeth jutting out of the maw, top and bottom rows
        for i, x in enumerate((4.6, 6.4, 8.2, 10.0)):
            els.append(box((x, 10.2 - (i % 2) * 0.6, 15.8), (x + 1.2, 12.0, 18.2 + (i % 2)), "#tooth"))
            els.append(box((x + 0.4, 4.0, 15.8), (x + 1.6, 5.8 + (i % 2) * 0.6, 17.8 + (i + 1) % 2), "#tooth"))
        for y in (6.4, 8.4):
            els.append(box((4.0, y, 15.8), (5.0, y + 1.2, 17.6), "#tooth"))
            els.append(box((11.0, y, 15.8), (12.0, y + 1.2, 17.6), "#tooth"))
    # six optic-nerve tendrils, three segments each, tapering and wandering
    roots = [(5.2, 5.6), (10.8, 6.0), (5.8, 10.6), (10.2, 10.2), (8.0, 8.0), (8.0, 4.6)]
    lens = [9, 12, 7, 14, 16, 10]
    for (x, y), L in zip(roots, lens):
        z = 2.0
        w = 1.6
        segs = 3
        for s in range(segs):
            seg = L / segs
            dx, dy = rnd.uniform(-0.9, 0.9), rnd.uniform(-0.9, 0.9)
            x2, y2 = max(0.6, min(15.4 - w, x + dx)), max(0.6, min(15.4 - w, y + dy))
            z2 = max(-16, z - seg)
            els.append(box((x2 - w / 2, y2 - w / 2, z2), (x2 + w / 2, y2 + w / 2, z), "#tendril", uv=(0, 0, 4, 16)))
            x, y, z, w = x2, y2, z2, max(0.6, w - 0.4)
        els.append(box((x - 0.5, y - 0.5, max(-16, z - 1.2)), (x + 0.5, y + 0.5, z), "#tip", uv=(0, 0, 4, 4)))
    tex = {
        "side": f"{NS}:item/demon_eye_side", "back": f"{NS}:item/demon_eye_back", "lid": f"{NS}:item/demon_eye_lid"
        if not mouth else f"{NS}:item/demon_eye_lid_mouth",
        "rim": f"{NS}:item/demon_eye_tendril", "iris": f"{NS}:item/demon_eye_front" if not mouth else f"{NS}:item/demon_eye_mouth",
        "tendril": f"{NS}:item/demon_eye_tendril", "tip": f"{NS}:item/demon_eye_tendril_tip",
        "particle": f"{NS}:item/demon_eye_side",
    }
    if mouth:
        tex["tooth"] = f"{NS}:item/demon_tooth"
    return {"textures": tex, "elements": els}


def render(out, texs, prev):
    """Front and side views of both models (orthographic, z-buffered, flat-shaded), to check without the game."""
    K = 14  # px per model pixel
    views = []
    for name, mouth in (("demon_eye", False), ("demon_eye_mouth", True)):
        m = model(mouth)
        look = {k: v.split("/")[-1] for k, v in m["textures"].items()}
        for view in ("front", "side"):
            W, H = 36 * K, 20 * K
            img = Image.new("RGBA", (W, H), (24, 24, 28, 255))
            zb = [[-1e9] * W for _ in range(H)]
            for e in m["elements"]:
                (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
                if view == "front":
                    u0, u1, depth, fk, shade = x0 + 10, x1 + 10, z1, "south", 1.0
                else:
                    u0, u1, depth, fk, shade = z0 + 18, z1 + 18, x1, "east", 0.8
                tex = texs.get(look[e["faces"][fk]["texture"][1:]]) or texs["demon_eye_side"]
                for py in range(int((16 - y1 + 2) * K), int((16 - y0 + 2) * K)):
                    for pxl in range(int(u0 * K), int(u1 * K)):
                        if 0 <= pxl < W and 0 <= py < H and depth > zb[py][pxl]:
                            zb[py][pxl] = depth
                            tu = (pxl / K - u0) / max(0.01, u1 - u0)
                            tv = (py / K - (16 - y1 + 2)) / max(0.01, y1 - y0)
                            c = tex.getpixel((min(tex.width - 1, int(tu * tex.width)), min(tex.height - 1, int(tv * tex.height))))
                            img.putpixel((pxl, py), tuple(int(v * shade) for v in c[:3]) + (255,))
            views.append(img)
    sheet = Image.new("RGBA", (36 * K * 2, 20 * K * 2), (0, 0, 0, 255))
    for i, v in enumerate(views):
        sheet.paste(v, ((i % 2) * 36 * K, (i // 2) * 20 * K))
    sheet.save(os.path.join(prev, "demon_eye_model.png"))


def main():
    out = sys.argv[1]
    prev = sys.argv[sys.argv.index("--preview") + 1] if "--preview" in sys.argv else None
    rnd = random.Random(1999)
    tdir = os.path.join(out, "assets", NS, "textures", "item")
    mdir = os.path.join(out, "assets", NS, "models", "item")
    os.makedirs(tdir, exist_ok=True)
    os.makedirs(mdir, exist_ok=True)
    texs = {
        "demon_eye_side": sclera(rnd), "demon_eye_back": sclera(rnd, back=True), "demon_eye_lid": lid(rnd),
        "demon_eye_lid_mouth": lid(rnd, True), "demon_eye_front": iris(rnd), "demon_eye_mouth": iris(rnd, True),
        "demon_eye_tendril": tendril(rnd),
    }
    tip = Image.new("RGBA", (16, 16), (150, 20, 30, 255))
    texs["demon_eye_tendril_tip"] = tip
    tooth_path = os.path.join(tdir, "demon_tooth.png")
    if not os.path.exists(tooth_path):
        texs["demon_tooth"] = tooth_tex(rnd)
    for n, im in texs.items():
        im.save(os.path.join(tdir, n + ".png"))
    for n, mouth in (("demon_eye", False), ("demon_eye_mouth", True)):
        with open(os.path.join(mdir, n + ".json"), "w") as f:
            json.dump(model(mouth), f, indent=1)
    if prev:
        os.makedirs(prev, exist_ok=True)
        sheet = Image.new("RGBA", (S * 8 * 4, S * 8 * 2 + 8), (30, 30, 34, 255))
        names = ["demon_eye_front", "demon_eye_mouth", "demon_eye_lid", "demon_eye_side", "demon_eye_back", "demon_eye_tendril",
                 "demon_eye_lid_mouth", "demon_eye_tendril_tip"]
        for i, n in enumerate(names):
            im = texs[n].resize((S * 8, S * 8), Image.NEAREST)
            sheet.paste(im, ((i % 4) * S * 8, (i // 4) * (S * 8 + 8)))
        sheet.save(os.path.join(prev, "demon_eye_textures.png"))
        render(out, texs, prev)
    print("demon eye: models + textures written")


if __name__ == "__main__":
    main()
