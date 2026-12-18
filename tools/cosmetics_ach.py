"""
20 achievement cosmetics (2.0), used by cosmetics_assets.py next to cosmetics_more.py (same coordinate rules, same helpers).
Each is unlocked by an Index achievement (FaultlineIndex index.yml `reward: {cosmetic: <id>}`); seeds 400+.
"""
import random
import numpy as np

from jacob_models import box, noise_fill, plate
from cosmetics_more import (rot, build, S, edged, stripes, spots, metal, px, ring, tiers, v_chain, neck_ring,
                            GOLDP, IRONP, SILVP, ICEP, _canvas, _r, _all, _set, _img, FRONT, BACKR, RSIDE, LSIDE, TOP, BOT,
                            ARMS, ATOP, ABOT, icon, body_icon, wings)

BONE = (232, 226, 206)
BONED = (170, 160, 136)
DIAP = dict(base=(80, 220, 220), light=(190, 255, 250), dark=(30, 140, 150), hi=(255, 255, 255))
NETHP = dict(base=(70, 62, 66), light=(120, 110, 114), dark=(36, 30, 34), hi=(170, 160, 166))
AMEP = dict(base=(160, 100, 220), light=(220, 180, 255), dark=(96, 50, 150), hi=(255, 240, 255))


def glow(c, core):
    def p(reg, face, wu, hu, _r=random.Random(61)):
        noise_fill(reg, c, _r, 8)
        h, w = reg.shape[:2]
        if h > 2 and w > 2: reg[1:-1, 1:-1, :3] = core
    return p


# ===================================================================== HATS (head px, front -z)

def crown_of_embers(a, rng):
    """5 kills in a row: a blackened gold crown with flames licking up from each point."""
    el = ring(a, 3.6, 5.2, 4.5, 0.9, metal(dict(base=(150, 110, 40), light=(230, 180, 70), dark=(70, 46, 14), hi=(255, 230, 150))))
    flames = [(255, 210, 60), (255, 140, 30), (230, 60, 20)]
    for i, (x, z) in enumerate([(-3.4, -4.4), (0, -4.4), (3.4, -4.4), (4.4, 0), (3.0, 4.4), (-3.0, 4.4), (-4.4, 0)]):
        h = 2.4 if i % 2 == 0 else 1.6
        el.append(box(a, (x - 0.55, 5.2, z - 0.55), (x + 0.55, 5.2 + h, z + 0.55), S(flames[1], 10)))
        el.append(box(a, (x - 0.3, 5.2 + h, z - 0.3), (x + 0.3, 6.2 + h, z + 0.3), S(flames[0], 8)))
    for (x, z) in [(-1.7, -4.6), (1.7, -4.6)]:
        el.append(box(a, (x - 0.45, 4.0, z - 0.2), (x + 0.45, 4.8, z + 0.1), glow((150, 10, 20), (255, 60, 60))))
    return el


def skull_helm(a, rng):
    """Won a Skeleton Raid: a skeleton's skull worn as a helm, jaw hanging, a rib crest on top."""
    def skull(reg, face, wu, hu, _r=random.Random(63)):
        noise_fill(reg, BONE, _r, 6)
        h, w = reg.shape[:2]
        if face == "north" and h > 5 and w > 5:
            for x in (w // 4, 3 * w // 4 - 1):
                reg[h // 4:h // 4 + max(2, h // 5), x - 1:x + 1, :3] = (20, 16, 14)
            reg[h // 2 + 1, w // 2 - 1:w // 2 + 1, :3] = (40, 30, 26)
            for x in range(1, w - 1, 2): reg[-2, x, :3] = (60, 50, 40)
    el = [box(a, (-4.6, 1.4, -4.6), (4.6, 6.2, 4.6), skull),
          box(a, (-4.0, -0.8, -4.8), (4.0, 1.4, -2.8), S(BONED, 5))]
    for i in range(5):
        el.append(box(a, (-0.5, 6.2, -3.8 + i * 1.8), (0.5, 7.4 + (i % 2) * 0.8, -3.0 + i * 1.8), S(BONE, 5)))
    return el


def piglin_crown(a, rng):
    """Won a Piglin Raid: a heavy gold crown with gilded blackstone gems and two curling tusks out the front."""
    el = ring(a, 3.4, 5.6, 4.6, 1.0, metal(GOLDP))
    for (x, z) in [(-3.6, -4.6), (-1.2, -4.8), (1.2, -4.8), (3.6, -4.6), (4.6, -1.8), (4.6, 1.8), (-4.6, -1.8), (-4.6, 1.8)]:
        el.append(box(a, (x - 0.5, 5.6, z - 0.5), (x + 0.5, 7.2, z + 0.5), metal(GOLDP)))
    el.append(box(a, (-0.8, 4.0, -5.2), (0.8, 5.0, -4.6), glow((60, 40, 50), (240, 60, 60))))
    for s in (-1, 1):
        el.append(box(a, (s * 2.6 - 0.5, -1.4, -4.9), (s * 2.6 + 0.5, 0.6, -4.3), S(BONE, 4)))
        el.append(box(a, (s * 2.6 - 0.4, 0.6, -5.3), (s * 2.6 + 0.4, 1.6, -4.7), S(BONE, 4)))
    return el


def jacobs_helm(a, rng):
    """Beat Diamond Jacob: a diamond viking helm with gold ribs and curved horns."""
    el = [box(a, (-4.6, 1.0, -4.6), (4.6, 5.6, 4.6), metal(DIAP)),
          box(a, (-4.7, 0.8, -4.7), (4.7, 1.6, 4.7), metal(GOLDP)),
          box(a, (-0.5, 5.6, -4.7), (0.5, 6.2, 4.7), metal(GOLDP)),
          box(a, (-0.55, -1.4, -4.9), (0.55, 1.6, -4.5), metal(GOLDP)),
          box(a, (-3.2, 2.6, -4.85), (-0.9, 3.6, -4.55), S((14, 30, 40), 3)),
          box(a, (0.9, 2.6, -4.85), (3.2, 3.6, -4.55), S((14, 30, 40), 3))]
    for s in (-1, 1):
        def x(a0, a1): return (a0, a1) if s > 0 else (-a1, -a0)
        x0, x1 = x(4.5, 6.4); el.append(box(a, (x0, 3.2, -0.9), (x1, 4.8, 0.9), metal(DIAP)))
        x0, x1 = x(5.9, 7.3); el.append(box(a, (x0, 4.6, -0.7), (x1, 7.2, 0.7), metal(DIAP)))
        x0, x1 = x(6.4, 7.4); el.append(box(a, (x0, 7.0, -0.5), (x1, 9.0, 0.5), metal(GOLDP)))
    return el


def demon_eye_halo(a, rng):
    """Beat the Demon Eye: a bloodshot eye floating over your head, trailing its nerves."""
    def eye(reg, face, wu, hu, _r=random.Random(67)):
        noise_fill(reg, (240, 232, 226), _r, 5)
        h, w = reg.shape[:2]
        for _ in range(max(2, w * h // 10)):
            x, y = _r.randrange(w), _r.randrange(h); px(reg, x, y, (200, 40, 40))
        if face == "north" and h > 3 and w > 3:
            reg[h // 4:3 * h // 4, w // 4:3 * w // 4, :3] = (170, 20, 30)
            reg[h // 2 - 1:h // 2 + 1, w // 2 - 1:w // 2 + 1, :3] = (10, 6, 8)
    el = [box(a, (-2.4, 7.6, -2.4), (2.4, 12.0, 2.4), eye)]
    for (x, z) in [(-1.4, 1.6), (1.4, 1.8), (0, 2.6)]:
        el.append(box(a, (x - 0.3, 5.6, z - 0.3), (x + 0.3, 7.6, z + 0.3), S((160, 30, 40), 6)))
    return el


def angler_hat(a, rng):
    """Won a fishing tournament: a floppy bucket hat with a feathered lure hooked in the band."""
    K, B = (70, 110, 70), (50, 80, 50)
    return [box(a, (-6.0, 3.8, -6.0), (6.0, 4.3, 6.0), edged(K, B)),
            box(a, (-4.2, 4.3, -4.2), (4.2, 7.4, 4.2), S(K, 7)),
            box(a, (-4.3, 4.3, -4.3), (4.3, 5.1, 4.3), stripes((160, 120, 60), (120, 86, 40), 1, True)),
            box(a, (2.8, 4.6, -4.7), (3.6, 6.6, -4.3), S((230, 60, 40), 6)),
            box(a, (3.0, 6.6, -4.6), (3.4, 7.8, -4.4), S((250, 220, 60), 6)),
            box(a, (2.9, 4.0, -4.6), (3.5, 4.6, -4.4), metal(SILVP))]


# ===================================================================== NECK (torso, front +z)

def vampire_fang_charm(a, rng):
    """Killed a Vampire: two long fangs and a blood-red stone on a black cord."""
    el = v_chain(a, S((26, 20, 28), 3), n=6, size=0.24)
    el.append(box(a, (-1.0, 0.8, 2.3), (1.0, 2.2, 2.9), metal(dict(base=(150, 14, 30), light=(240, 70, 80), dark=(70, 4, 14), hi=(255, 190, 190)))))
    for s in (-1, 1):
        el.append(box(a, (s * 1.6 - 0.35, -0.6, 2.35), (s * 1.6 + 0.35, 1.8, 2.75), S(BONE, 3)))
        el.append(box(a, (s * 1.6 - 0.2, -1.4, 2.4), (s * 1.6 + 0.2, -0.6, 2.7), S((170, 20, 30), 4)))
    return el


def elite_medal(a, rng):
    """100 Elites: a gold star on a purple and gold ribbon."""
    el = [box(a, (-2.6, 1.6, 2.0), (-1.4, 6.2, 2.3), stripes((120, 40, 170), (232, 184, 46), 1, True)),
          box(a, (1.4, 1.6, 2.0), (2.6, 6.2, 2.3), stripes((120, 40, 170), (232, 184, 46), 1, True))]
    el += [box(a, (-0.5, -1.8, 2.2), (0.5, 1.8, 2.9), metal(GOLDP)), box(a, (-1.8, -0.5, 2.2), (1.8, 0.5, 2.9), metal(GOLDP)),
           rot(box(a, (-1.3, -1.3, 2.25), (1.3, 1.3, 2.85), metal(GOLDP)), "z", 45, (0, 0, 2.5)),
           box(a, (-0.5, -0.5, 2.9), (0.5, 0.5, 3.1), glow((150, 60, 220), (230, 180, 255)))]
    return el


def golem_core(a, rng):
    """Beat the Stone Golem: a cracked chunk of its amber core in a cage of mossy stone."""
    el = v_chain(a, S((110, 110, 104), 5), n=6, size=0.3)
    el.append(box(a, (-1.4, -0.8, 2.2), (1.4, 1.8, 3.0), spots((120, 120, 110), (80, 130, 60), 0.2, 6)))
    el.append(box(a, (-0.8, -0.3, 2.95), (0.8, 1.3, 3.3), glow((220, 130, 30), (255, 210, 90))))
    for (x, y) in ((-1.4, 1.8), (1.4, 1.8)):
        el.append(box(a, (x - 0.3, y - 0.2, 2.6), (x + 0.3, y + 0.6, 3.1), metal(AMEP)))
    return el


def rim_amulet(a, rng):
    """Held a Rim Siege: a glitching shard of the world's edge, magenta and black, hanging point down."""
    def glitch(reg, face, wu, hu, _r=random.Random(71)):
        h, w = reg.shape[:2]
        for y in range(h):
            for x in range(w):
                reg[y, x, :3] = (250, 0, 220) if ((x // 2) + (y // 2)) % 2 == 0 else (12, 12, 14)
                reg[y, x, 3] = 255
    el = v_chain(a, metal(SILVP), n=6, size=0.26)
    el += [box(a, (-1.0, 0.4, 2.3), (1.0, 2.0, 3.0), glitch), box(a, (-0.6, -0.8, 2.4), (0.6, 0.4, 2.9), glitch),
           box(a, (-0.25, -1.6, 2.5), (0.25, -0.8, 2.8), glitch)]
    return el


def raid_horn(a, rng):
    """Won a Zombie Raid: a cracked war horn slung across the chest on a leather strap."""
    el = []
    for i in range(9):
        f = i / 8
        x, y = -3.8 + 7.6 * f, 5.4 - 7.0 * f
        el.append(box(a, (x - 0.5, y - 0.5, 2.1), (x + 0.5, y + 0.5, 2.6), S((110, 70, 36), 5)))
    for i, (r, l) in enumerate(((0.9, 1.4), (0.7, 1.2), (0.5, 1.0), (0.3, 0.9))):
        x = 1.0 - i * 1.2
        el.append(box(a, (x - l / 2, -2.6 - i * 0.4 - r, 2.5), (x + l / 2, -2.6 - i * 0.4 + r, 2.5 + 2 * r), S(BONE if i else (60, 90, 50), 5)))
    el.append(box(a, (0.4, -3.6, 2.4), (1.6, -1.6, 3.6), metal(IRONP)))
    return el


# ===================================================================== BACK (z < -2, "north" out)

def reaper_scythe(a, rng):
    """10 kills in a row: a reaper's scythe slung diagonally across the back."""
    W, B = (60, 40, 30), (190, 200, 210)
    el = [rot(box(a, (-0.45, -9.0, -3.4), (0.45, 9.0, -2.6), S(W, 6)), "z", -45, (0, 0, -3.0))]
    el.append(rot(box(a, (-0.6, 8.4, -3.5), (5.6, 9.6, -2.5), metal(SILVP)), "z", -45, (0, 0, -3.0)))
    el.append(rot(box(a, (4.2, 6.6, -3.45), (5.8, 8.4, -2.55), metal(SILVP)), "z", -45, (0, 0, -3.0)))
    el.append(rot(box(a, (-0.6, 7.6, -3.55), (0.6, 8.6, -2.45), S((150, 20, 30), 4)), "z", -45, (0, 0, -3.0)))
    return el


def bat_wings(a, rng):
    """25 Vampires: leathery black bat wings with red veins."""
    return wings(a, (26, 20, 30), (120, 16, 26), span=12.0, top=7.5, bottom=-5.0)


def kraken_tentacles(a, rng):
    """Beat the Kraken: four red tentacles curling up over the shoulders from a pack on the back."""
    R, SU = (180, 40, 40), (250, 210, 190)
    def ten(reg, face, wu, hu, _r=random.Random(73)):
        noise_fill(reg, R, _r, 8)
        h, w = reg.shape[:2]
        if face == "south":
            for y in range(0, h, 2): px(reg, w // 2, y, SU)
    el = [box(a, (-2.6, -3.0, -4.4), (2.6, 3.0, -2.2), S((120, 24, 30), 6))]
    for s in (-1, 1):
        for i, (x0, y0, len_) in enumerate(((1.6, 2.0, 5.0), (2.6, -1.6, 4.0))):
            x = s * x0
            el.append(rot(box(a, (x - 0.5, y0, -3.6), (x + 0.5, y0 + len_, -2.8), ten), "z", -22.5 * s, (x, y0, -3.2)))
            el.append(rot(box(a, (x - 0.35 + s * 1.9, y0 + len_ - 0.6, -3.5), (x + 0.35 + s * 1.9, y0 + len_ + 2.0, -2.9), ten),
                          "z", -45 * s, (x + s * 1.9, y0 + len_, -3.2)))
    return el


def spider_legs(a, rng):
    """Beat the Queen Spider: eight jointed black spider legs fanning out of a hairy back plate."""
    K, R = (30, 26, 34), (140, 20, 30)
    el = [box(a, (-2.4, -3.0, -3.6), (2.4, 3.6, -2.2), spots(K, (70, 60, 76), 0.3, 6)),
          box(a, (-1.0, 0.6, -3.8), (-0.3, 1.3, -3.55), glow((80, 0, 0), (255, 50, 50))),
          box(a, (0.3, 0.6, -3.8), (1.0, 1.3, -3.55), glow((80, 0, 0), (255, 50, 50)))]
    for s in (-1, 1):
        for i, y in enumerate((2.8, 1.2, -0.4, -2.0)):
            x0 = s * 2.4
            el.append(rot(box(a, (min(x0, x0 + s * 5.0), y - 0.35, -3.3), (max(x0, x0 + s * 5.0), y + 0.35, -2.7), S(K, 5)),
                          "z", (22.5 if i < 2 else -22.5) * s, (x0, y, -3.0)))
            tip_x = x0 + s * 4.6
            el.append(box(a, (tip_x - 0.3, y - (3.2 if i >= 2 else -0.8), -3.25), (tip_x + 0.3, y + (0.8 if i < 2 else -0.8) + 1.6, -2.75),
                          stripes(K, R, 2)))
    return el


def treasure_pack(a, rng):
    """5 treasure maps: a small iron-banded chest on a back harness, gold spilling from the lid."""
    WOOD, BAND = (130, 84, 40), (60, 60, 66)
    return [box(a, (-3.2, -3.4, -5.6), (3.2, 2.0, -2.2), stripes(WOOD, (110, 70, 32), 2, True)),
            box(a, (-3.3, 2.0, -5.7), (3.3, 3.4, -2.1), edged(WOOD, (90, 56, 24))),
            box(a, (-3.35, -3.4, -5.0), (3.35, 3.5, -4.4), metal(IRONP)),
            box(a, (-3.35, -3.4, -3.4), (3.35, 3.5, -2.8), metal(IRONP)),
            box(a, (-0.6, 1.2, -5.85), (0.6, 2.4, -5.6), metal(GOLDP)),
            box(a, (-2.6, 3.4, -5.0), (2.6, 4.2, -2.8), spots(GOLDP["base"], (255, 250, 200), 0.3, 8)),
            box(a, (1.8, 4.0, -4.2), (2.6, 4.8, -3.4), metal(DIAP))]


def giant_club(a, rng):
    """Slew a Zombie Giant: a huge bone club, studded and bloodied, strapped across the back."""
    def club(reg, face, wu, hu, _r=random.Random(79)):
        noise_fill(reg, BONE, _r, 8)
        h, w = reg.shape[:2]
        for _ in range(max(1, w * h // 18)):
            x, y = _r.randrange(w), _r.randrange(h); px(reg, x, y, (140, 20, 24))
    el = [rot(box(a, (-0.6, -10.0, -3.4), (0.6, 2.0, -2.6), S(BONED, 5)), "z", 22.5, (0, 0, -3.0)),
          rot(box(a, (-1.6, 2.0, -4.0), (1.6, 9.0, -2.4), club), "z", 22.5, (0, 0, -3.0))]
    for (x, y) in ((-1.6, 4.0), (1.6, 5.4), (-1.6, 7.4), (1.6, 3.0)):
        el.append(rot(box(a, (x - 0.3 + (0.3 if x > 0 else -0.3), y, -3.5), (x + 0.3 + (0.3 if x > 0 else -0.3), y + 0.6, -2.9), metal(IRONP)),
                      "z", 22.5, (0, 0, -3.0)))
    el.append(box(a, (-4.4, -0.6, -2.6), (4.4, 0.4, -2.2), S((90, 60, 34), 4)))
    return el


# ===================================================================== BODY (64x32)

def warlord_plate(seed):
    """50 player kills: blackened netherite plate with red trim and a skull emblem."""
    rng = random.Random(seed); img = _canvas(); K, R, G = (50, 44, 50), (150, 20, 30), (200, 160, 60)
    _all(img, K, K, rng, 6)
    for x in range(20, 28): _set(img, x, 20, R); _set(img, x, 31, R)
    for y in range(20, 32): _set(img, 20, y, R); _set(img, 27, y, R)
    for (x, y) in ((22, 23), (23, 23), (24, 23), (25, 23), (22, 24), (25, 24), (23, 25), (24, 25), (23, 26), (24, 26)):
        _set(img, x, y, (220, 214, 200))
    _set(img, 22, 24, (20, 10, 10)); _set(img, 25, 24, (20, 10, 10))
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 20, G); _set(img, x, 31, R)
    return _img(img)


def raider_coat(seed):
    """10 Zombie Raids: a torn green-grey coat, rope belt, a zombie-hand patch on the chest."""
    rng = random.Random(seed); img = _canvas(); C, D, Z = (80, 96, 72), (56, 66, 50), (90, 140, 80)
    _all(img, C, C, rng, 9)
    for y in range(20, 32):
        for x in (20, 24, 27): _set(img, x, y, D)
    for x in range(20, 28): _set(img, x, 28, (160, 130, 80))
    for (x, y) in ((22, 22), (22, 23), (22, 24), (23, 22), (23, 23), (23, 24), (24, 24), (21, 23)): _set(img, x, y, Z)
    for x in range(40, 56, 3): _set(img, x, 31, (40, 30, 26))
    return _img(img)


def blood_moon_robe(seed):
    """500 Blood Moon kills: deep crimson robes with a black moon on the chest and gold hems."""
    rng = random.Random(seed); img = _canvas(); R, D, G = (120, 12, 24), (70, 6, 14), (220, 170, 60)
    _all(img, R, R, rng, 7)
    for x in range(20, 28): _set(img, x, 31, G); _set(img, x, 30, D)
    for (x, y) in ((22, 22), (23, 22), (24, 22), (21, 23), (21, 24), (22, 25), (23, 25), (24, 25), (22, 23), (22, 24)):
        _set(img, x, y, (20, 10, 14))
    for x0 in (40, 44, 48, 52):
        for x in range(x0, x0 + 4): _set(img, x, 31, G)
    for x in range(32, 40): _set(img, x, 31, G)
    return _img(img)


HATS = {"crown_of_embers": crown_of_embers, "skull_helm": skull_helm, "piglin_crown": piglin_crown, "jacobs_helm": jacobs_helm,
        "demon_eye_halo": demon_eye_halo, "angler_hat": angler_hat}
NECKS = {"vampire_fang_charm": vampire_fang_charm, "elite_medal": elite_medal, "golem_core": golem_core, "rim_amulet": rim_amulet,
         "raid_horn": raid_horn}
BACKS = {"reaper_scythe": reaper_scythe, "vampire_wings": bat_wings, "kraken_tentacles": kraken_tentacles, "spider_legs": spider_legs,
         "treasure_pack": treasure_pack, "giant_club": giant_club}
BODIES = {"warlord_plate": warlord_plate, "raider_coat": raider_coat, "blood_moon_robe": blood_moon_robe}
NAMES = {"crown_of_embers": "Crown of Embers", "skull_helm": "Skull Helm", "piglin_crown": "Piglin King's Crown",
         "jacobs_helm": "Jacob's Helm", "demon_eye_halo": "Eye of the Demon", "angler_hat": "Champion Angler's Hat",
         "vampire_fang_charm": "Vampire Fang Charm", "elite_medal": "Elite Hunter's Medal", "golem_core": "Golem Core Pendant",
         "rim_amulet": "Rim Shard Amulet", "raid_horn": "Raid Breaker's Horn", "reaper_scythe": "Reaper's Scythe",
         "vampire_wings": "Vampire Wings", "kraken_tentacles": "Kraken Tentacles", "spider_legs": "Spider Queen's Legs",
         "treasure_pack": "Treasure Chest Pack", "giant_club": "Giant's Club", "warlord_plate": "Warlord's Plate",
         "raider_coat": "Raider's Coat", "blood_moon_robe": "Blood Moon Robe"}
assert len(NAMES) == 20
