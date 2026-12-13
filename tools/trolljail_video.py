#!/usr/bin/env python3
"""Troll jail video -> FaultlineItems resources/trolljail/video.bin (+ the sound for FaultlineSMP.zip).

usage: python3 tools/trolljail_video.py <clip.mp4> <seconds to keep> <palette.txt> <out dir>
  palette.txt = "index r g b a" per line (Bukkit MapPalette.getColor for 0..247; dump it with a 5-line Java program).
Frames: 20 fps, scaled to 256 tall and centre-cropped to 128 wide (two maps stacked), map palette with a light 4x4 Bayer
dither, each frame XORed with the one before, zlib. Header: b"FLTX", then width, height, fps, frame count (big-endian u16).
Sound: mono Ogg Vorbis q1 -> assets/faultline/sounds/trolljail/burger.ogg (sounds.json key trolljail.burger, stream).
"""
import glob, os, struct, subprocess, sys, tempfile, zlib
import numpy as np
from PIL import Image

clip, keep, palf, out = sys.argv[1], float(sys.argv[2]), sys.argv[3], sys.argv[4]
os.makedirs(out, exist_ok=True)
tmp = tempfile.mkdtemp()
subprocess.run(["ffmpeg", "-v", "error", "-i", clip, "-t", str(keep), "-vf", "fps=20", f"{tmp}/%04d.png"], check=True)
subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", clip, "-t", str(keep), "-vn", "-ac", "1", "-ar", "44100",
                "-c:a", "libvorbis", "-q:a", "1", os.path.join(out, "burger.ogg")], check=True)
pal = [tuple(map(int, l.split())) for l in open(palf)]
P = np.array([[r, g, b] for i, r, g, b, a in pal if i >= 4], dtype=np.float32)
IDX = np.array([i for i, r, g, b, a in pal if i >= 4])
q = np.arange(64) * 4 + 2
R, G, B = np.meshgrid(q, q, q, indexing="ij")
C = np.stack([R, G, B], -1).reshape(-1, 3).astype(np.float32)
w = np.array([0.3, 0.59, 0.11], dtype=np.float32) * 3
lut = np.empty(len(C), dtype=np.uint8)
for s in range(0, len(C), 8192):
    d = (((C[s:s + 8192, None, :] - P[None]) ** 2) * w).sum(-1)
    lut[s:s + 8192] = IDX[d.argmin(1)]
lut = lut.reshape(64, 64, 64)
bayer = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], dtype=np.float32) / 16 - 0.5
W, H = 128, 256
D = np.tile(bayer, (H // 4, W // 4))[..., None] * 14
raw = bytearray()
fs = sorted(glob.glob(f"{tmp}/*.png"))
for f in fs:
    im = Image.open(f).convert("RGB")
    sw = round(im.width * H / im.height)
    im = im.resize((sw, H), Image.LANCZOS)
    x0 = (sw - W) // 2
    a = np.clip(np.asarray(im.crop((x0, 0, x0 + W, H)), dtype=np.float32) + D, 0, 255).astype(np.int32) // 4
    raw += lut[a[..., 0], a[..., 1], a[..., 2]].tobytes()
a = np.frombuffer(bytes(raw), np.uint8).reshape(-1, W * H)
x = a.copy(); x[1:] = a[1:] ^ a[:-1]
open(os.path.join(out, "video.bin"), "wb").write(b"FLTX" + struct.pack(">HHHH", W, H, 20, len(fs)) + zlib.compress(x.tobytes(), 9))
print(len(fs), "frames ->", out)
