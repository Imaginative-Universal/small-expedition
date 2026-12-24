"""Props, in millimetres, origin on the ground in the middle, +z the front. blender -b --factory-startup -P art/props.py [-- names]"""
import math, os, random, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *

MODELS = {}
def model(f): MODELS[f.__name__] = f; return f


def ridge(name, w, h, l, sag, lean=0.0, twist=0.0, crumple=0.0):
    """The tent's cloth as two sagging sides, each with an outside, a dark inside and a red hem; and its frame for the rest."""
    p = Part(name); rnd = random.Random(4); n, m = 4, 4
    jolt = {}
    def pt(side, j, i):
        k = j / n; z = l - 2 * l * i / m; dip = sag * math.sin(math.pi * i / m)
        key = (side if j else 0, j, i)
        if key not in jolt: jolt[key] = V([crumple * (rnd.random() - 0.5) for _ in range(3)]) if 0 < j < n else V()
        s = sag * 0.8 * math.sin(k * math.pi)
        return V((side * (w * k - s) + lean * (1 - k) + twist * (i / m - 0.5) * (1 - k), max(h * (1 - k) - dip * (1 - k) - s * 0.5, 0), z)) + jolt[key]
    for side in (-1, 1):
        for j in range(n):
            for i in range(m):
                q = [pt(side, j, i), pt(side, j, i + 1), pt(side, j + 1, i + 1), pt(side, j + 1, i)]; mid = sum(q, V()) / 4
                p.face(q, RED if j == n - 1 else CANVAS, 1.0 if (i + j) % 2 else 0.94, normal=(side, 0.5, 0))
                p.face([a - V((side * 0.5, 0.5, 0)) for a in q], INK, 0.9, normal=(-side, -0.5, 0))
    # A stitched ridge.
    p.tube([pt(1, 0, i) + V((0, 0.2, 0)) for i in range(m + 1)], 0.9, 4, RED)
    return p, pt


def guy(p, a, b):
    p.tube([a, b], 0.42, 4, ROPE); d = (V(b) - V(a)); d.y = 0; d.normalize(); b = V(b)
    p.tube([b - V((0, 0.5, 0)), b + V((0, 3.2, 0)) + d * 1.6], [0.35, 0.75], 4, BRASS)


@model
def tent_open():
    w, h, l = 35.0, 47.0, 29.0
    c, pt = ridge('cloth', w, h, l, 3.2)
    p = Part('frame')
    p.poly([(-w + 1, 0.25, l - 1), (w - 1, 0.25, l - 1), (w - 1, 0.25, -l + 1), (-w + 1, 0.25, -l + 1)], INK, 1.1, normal=(0, 1, 0))
    # The back wall.
    b = [pt(-1, j, 4) for j in range(4, -1, -1)] + [pt(1, j, 4) for j in range(1, 5)]
    for i in range(len(b) - 1): c.face([b[i], b[i + 1], V((0, 0, -l))], CANVAS, 0.9, normal=(0, 0, -1)); c.face([b[i] + V((0, 0, 0.6)), b[i + 1] + V((0, 0, 0.6)), V((0, 0, -l + 0.6))], INK, 0.9, normal=(0, 0, 1))
    for z in (l + 0.8, -l - 0.8):
        p.tube([(0, 0, z), (0, h + 5, z)], 0.95, 6, BRASS); p.ball((0, h + 6.2, z), 1.7, 6, 3, BRASS, 1.15)
    guy(p, (0, h + 3.5, l + 1), (0 + 9, 0, l + 24)); guy(p, (0, h + 3.5, -l - 1), (0, 0, -l - 19))
    for s in (-1, 1):
        for z in (l * 0.92, -l * 0.92): guy(p, (s * w * 0.62, h * 0.33, z), (s * (w + 11), 0, z * 1.1))
    # Blankets and a boot rack just inside, so that somebody lives here.
    p.tube([(-15, 3.2, 8), (-14, 3.2, 8), (-14, 3.2, -14), (-15, 3.2, -14)], [1.5, 3.0, 3.0, 1.5], 7, [BLUE, BLUE, BLUE]); p.tube([(13, 3, 2), (13, 3, -16)], 2.8, 7, PINE)
    # The door: two flaps, each its own part, folded back; they turn about their front edges.
    flaps = []
    for s in (-1, 1):
        f = Part('flap_l' if s > 0 else 'flap_r', (s * w * 0.5, h * 0.5, l))
        a, b2, d, e = V((0, h - 0.5, l + 0.2)), V((s * w, 0, l + 0.2)), V((s * w * 0.66, 0, l + 8.5)), V((s * w * 0.30, h * 0.46, l + 5.5))
        mid = V((s * w * 0.5, h * 0.5, l + 0.2))
        f.sheet([a, mid, e], CANVAS, 1.04, back=CANVAS, back_tone=0.86, thick=0.5); f.sheet([mid, b2, d, e], CANVAS, 0.98, back=CANVAS, back_tone=0.82, thick=0.5)
        f.tube([mid + V((s * 0.8, -1.0, 0)), e + V((0, -2, 0.8)), mid + V((s * 0.8, -3.0, 0.4))], 0.5, 4, RED); flaps.append(f)
    return [c, p] + flaps, dict(reach=26)


@model
def tent_half():
    """On its way up: one pole stands, the other end lies slack."""
    w, h, l = 34.0, 27.0, 28.0
    c = Part('cloth'); rnd = random.Random(11); n, m = 8, 6; g = {}
    for i in range(m + 1):
        k = i / m; top = 34 * (1 - k) ** 1.25 + 5.5
        for j in range(n + 1):
            a = j / n * 2 - 1; edge = abs(a)
            y = top * (1 - edge) ** (0.85 + 0.9 * k) + (3.4 * abs(math.sin(j * 1.9 + i * 1.3)) * (0.35 + k) if 0 < j < n else 0)
            g[i, j] = V((a * (w - 3 * k * math.sin(j + 1)) + 1.6 * (rnd.random() - 0.5), max(0.2, y), l - 2 * l * k + (2.5 * math.sin(j * 1.7) if i in (0, m) else 0)))
    for i in range(m):
        for j in range(n):
            q = [g[i, j], g[i, j + 1], g[i + 1, j + 1], g[i + 1, j]]
            c.face(q, RED if j in (0, n - 1) else CANVAS, 1.0 if (i + j) % 2 else 0.93, normal=(0, 1, 0)); c.face([a - V((0, 0.5, 0)) for a in q], INK, 0.9, normal=(0, -1, 0))
    for j in range(n): c.face([g[m, j], g[m, j + 1], V((g[m, j + 1].x, 0, g[m, 0].z)), V((g[m, j].x, 0, g[m, 0].z))], CANVAS, 0.9, normal=(0, 0, -1))
    p = Part('frame'); p.tube([(0, 0, l - 1.5), (0, 44, l - 1.5)], 0.95, 6, BRASS); p.ball((0, 45, l - 1.5), 1.7, 6, 3, BRASS, 1.15)
    p.tube([(-26, 1, -l - 3), (22, 1.2, -l - 8)], 0.95, 6, BRASS)
    guy(p, (0, 42, l - 1), (9, 0, l + 23))
    p.tube([(28, 0.6, 24), (36, 0.6, 29), (44, 0.6, 26), (41, 0.6, 19), (35, 0.6, 21)], 0.5, 4, ROPE)
    return [c, p], dict(reach=20)


@model
def tent_folded():
    """What you pick up: the tent rolled round its poles, tied twice."""
    p = Part('roll'); r = 9.5
    rings = [ring((x, r * 0.93 * k + 0.2 + (r * 0.93) * (1 - k), 0), r * k, r * k * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0)) for x, k in ((-23, 0.92), (-21.5, 1.0), (-12, 0.97), (-9.5, 0.86), (-7, 0.97), (7, 0.97), (9.5, 0.86), (12, 0.97), (21.5, 1.0), (23, 0.92))]
    p.loft(rings, [RED, RED, CANVAS, CANVAS, CANVAS, CANVAS, CANVAS, RED, RED], [1, 1, 1, 0.95, 1, 0.95, 1, 1, 1], (False, False))
    # The rolled ends: a spiral of cloth.
    for s in (-1, 1):
        x = s * 23.0; c = V((x, r * 0.93 + 0.2, 0)); ks = (0.92, 0.70, 0.48, 0.26); tones = (RED, CANVAS, RED)
        for a in range(3):
            o, i2 = ring(c - V((s * 0.9 * a, 0, 0)), r * ks[a], r * ks[a] * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0)), ring(c - V((s * 0.9 * (a + 1), 0, 0)), r * ks[a + 1], r * ks[a + 1] * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0))
            for i in range(12): p.face([o[i], o[(i + 1) % 12], i2[(i + 1) % 12], i2[i]], tones[a], 0.95, normal=(s, 0, 0))
        p.poly(ring(c - V((s * 2.7, 0, 0)), r * 0.26, r * 0.26, 12, 0.5, (0, 0, 1), (0, 1, 0)), INK, normal=(s, 0, 0))
    for x in (-9.5, 9.5):
        p.hoop((x, r * 0.93 + 0.2, 0), r * 0.98, r * 0.91, 1.15, 12, 4, ROPE, u=(0, 0, 1), v=(0, 1, 0)); p.ball((x, 17.6, 4.6), (1.7, 1.5, 1.7), 6, 3, ROPE)
        for s in (-1, 1): p.tube([(x, 17.6, 4.6), (x + s * 2.6, 18.6, 6.4), (x + s * 3.4, 15.6, 8.4)], [0.75, 0.75, 0.6], 4, ROPE)
    for z, y in ((-2.6, 18.6), (0.6, 19.2)): p.tube([(-29, y, z), (29, y, z)], 0.95, 6, BRASS); p.ball((29.6, y, z), 1.6, 6, 3, BRASS, 1.15)
    return [p], dict(reach=8)


if __name__ == '__main__':
    names = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else list(MODELS)
    for n in names: parts, how = MODELS[n](); write(n, parts, **how)
