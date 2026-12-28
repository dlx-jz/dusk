#!/usr/bin/env python3
"""Paints the Dusk wallpaper: aurora, moon, misty ridges, neon grass. Original art."""
import os, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H, S = 1920, 1080, 2
w, h = W * S, H * S
seed = int(sys.argv[2]) if len(sys.argv) > 2 else 7
out = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/.config/hypr/wallpaper.png")
rng = np.random.default_rng(seed)
f = np.float32
y = np.linspace(0, 1, h, dtype=f)[:, None]
x = np.linspace(0, 1, w, dtype=f)[None, :]

def noise(n, octaves=5, falloff=0.5):
    r, amp, tot = np.zeros(w, f), 1.0, 0.0
    for _ in range(octaves):
        p = rng.uniform(-1, 1, int(n) + 3)
        t = np.linspace(0, n, w, endpoint=False)
        i = t.astype(int); u = t - i; u = u * u * (3 - 2 * u)
        r += (amp * (p[i] * (1 - u) + p[i + 1] * u)).astype(f)
        tot += amp; amp *= falloff; n *= 2
    return r / tot

# sky
stops = [(0, (8, 11, 30)), (.20, (20, 25, 66)), (.38, (50, 44, 118)), (.52, (112, 68, 156)),
         (.62, (196, 100, 168)), (.72, (248, 160, 164)), (1, (255, 196, 170))]
t = np.clip(y + 0.05 * (x - 0.6) ** 2, 0, 1)
img = np.stack([np.interp(t, [s[0] for s in stops], [s[1][c] for s in stops]).astype(f) for c in range(3)], -1)

# stars
st = np.zeros((h, w), f)
for _ in range(1100):
    sy = int(rng.beta(1, 2.4) * h * .55); sx = int(rng.integers(4, w - 4)); r = rng.choice([1, 1, 1, 2])
    st[sy:sy + r + 1, sx:sx + r + 1] = rng.uniform(.25, 1) * (1 - sy / (h * .6))
glow = np.asarray(Image.fromarray((st * 255).astype("uint8")).filter(ImageFilter.GaussianBlur(5)), f) / 255
img += (st * 210 + glow * 500)[..., None] * np.array([.92, .95, 1], f)

# aurora
for cy, amp, wid, col, topc, gain in ((.30, .10, .17, (50, 245, 205), (110, 90, 255), .62),
                                      (.20, .07, .13, (110, 160, 255), (220, 90, 220), .34)):
    c = cy + amp * noise(3, 3); d = c[None, :] - y
    I = np.where(d > 0, np.exp(-np.maximum(d, 0) / wid), np.exp(-(d / .022) ** 2))
    rays = .55 + .45 * noise(60, 3); env = np.clip(.55 + .8 * noise(2.5, 2), 0, 1)
    I = I * (rays * env)[None, :] * gain; k = np.clip(d / wid, 0, 1)[..., None]
    img += I[..., None] * (np.array(col, f) * (1 - k) + np.array(topc, f) * k)

# moon
asp = w / h; mx, my, mr = .30, .48, .066
dist = np.sqrt(((x - mx) * asp) ** 2 + (y - my) ** 2)
img += (np.exp(-dist / .16) * 95)[..., None] * np.array([1, .72, .80], f)
disc = np.clip((mr - dist) * h / 2.5, 0, 1) * np.clip(1.15 - (y - my + mr) / (2 * mr) * .85, 0, 1)
img = img * (1 - disc[..., None]) + disc[..., None] * np.array([255, 232, 222], f)
img = np.clip(img, 0, 255)

# ridges, far to near
haze = np.array([226, 128, 176], f)
layers = [(.63, .085, 3.0, (142, 88, 162), .55, 0), (.69, .080, 4.0, (92, 62, 138), .42, 0),
          (.755, .065, 4.5, (54, 42, 104), .30, 0), (.83, .050, 4.0, (28, 25, 68), .20, 1), (.91, .035, 3.0, (12, 12, 36), .06, 2)]
for base, amp, n, col, mist, trees in layers:
    top = base - amp * (1 - 2 * np.abs(noise(n, 6, .48)))
    m = np.clip((y - top[None, :]) * h / 2, 0, 1)
    if trees:
        im = Image.fromarray((m * 255).astype("uint8")); dr = ImageDraw.Draw(im); tx = 0
        while tx < w:
            th = rng.uniform(26, 62) * trees; ty = top[min(tx, w - 1)] * h + 8
            if rng.random() < (.75 if trees == 1 else .5):
                for k in range(5):
                    a, b = ty - th * (1 - k * .19), ty - th * (.66 - k * .165); hw = th * (.07 + .045 * k)
                    dr.polygon([(tx, a), (tx - hw, b), (tx + hw, b)], fill=255)
                dr.rectangle([tx - 1, ty - th * .2, tx + 1, ty + 6], fill=255)
            tx += int(rng.uniform(9, 40) * trees)
        m = np.asarray(im, f) / 255
    k = (np.clip((y - top[None, :]) / .16, 0, 1) * mist)[..., None]
    img = img * (1 - m[..., None]) + m[..., None] * (np.array(col, f) * (1 - k) + haze * k)

# foreground grass with neon edges
fg = Image.new("L", (w, h), 0); neon = Image.new("RGB", (w, h)); df, dn = ImageDraw.Draw(fg), ImageDraw.Draw(neon)
def blade(bx, ht, lean, wd):
    u = np.linspace(0, 1, 26); px = bx + lean * u ** 2.1; py = h + 10 - ht * (u - .16 * u ** 3); ww = wd * (1 - u) ** .8
    return list(zip(px - ww, py)), list(zip(px + ww, py))
for i in range(520):
    bx = rng.uniform(-60, w + 60); edge = abs(bx / w - .5) * 2
    ht = rng.uniform(.03, .085 + .13 * edge ** 2) * h; l, r = blade(bx, ht, rng.normal(0, .28) * ht, rng.uniform(3, 8))
    df.polygon(l + r[::-1], fill=255)
    if rng.random() < .02 + .13 * edge ** 2:
        c = np.array([(70, 220, 240), (236, 120, 190), (170, 150, 250)][rng.integers(3)])
        for j in range(len(r) - 1):
            dn.line([r[j], r[j + 1]], fill=tuple((c * (.04 + .8 * (j / len(r)) ** 1.6)).astype(int)), width=3)
m = np.asarray(fg, f)[..., None] / 255
img = img * (1 - m) + m * np.array([8, 9, 26], f)
img += np.asarray(neon, f) * .8 + np.asarray(neon.filter(ImageFilter.GaussianBlur(9)), f) * 1.1

img += rng.normal(0, 1.6, (h, w, 1)).astype(f)
Image.fromarray(np.clip(img, 0, 255).astype("uint8")).resize((W, H), Image.LANCZOS).save(out)
print("saved", out)
