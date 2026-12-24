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
    p.tube([a, b], 0.42, 4, CANVAS, 0.9); d = (V(b) - V(a)); d.y = 0; d.normalize(); b = V(b)
    p.tube([b - V((0, 0.5, 0)), b + V((0, 3.2, 0)) + d * 1.6], [0.35, 0.75], 4, BRASS)


@model
def tent_open():
    w, h, l = 34.0, 50.0, 32.0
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
    p.tube([(28, 0.6, 24), (36, 0.6, 29), (44, 0.6, 26), (41, 0.6, 19), (35, 0.6, 21)], 0.5, 4, CANVAS, 0.9)
    return [c, p], dict(reach=20)


@model
def tent_folded():
    """What you pick up: the tent rolled round its poles, tied twice, 80 x 30 mm; the poles show at +x."""
    p = Part('roll'); r = 14.0; q = 1.42; w = 30.0; mid = r * 0.93 + 0.2
    rings = [ring((x - 6, mid, 0), r * k, r * k * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0)) for x, k in ((-w, 0.92), (-w + 2, 1.0), (-15.5, 0.97), (-13, 0.88), (-10.5, 0.97), (10.5, 0.97), (13, 0.88), (15.5, 0.97), (w - 2, 1.0), (w, 0.92))]
    p.loft(rings, CANVAS, [1, 1, 0.95, 0.9, 1, 0.9, 0.95, 1, 1], (False, False))
    # The hem runs along the roll as one red strip, and winds into the ends.
    o = [ring((x - 6, mid, 0), (r + 0.25) * k, (r + 0.25) * k * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0)) for x, k in ((-w + 1.6, 1.0), (-15.5, 0.975), (-13, 0.89), (-10.5, 0.975), (10.5, 0.975), (13, 0.89), (15.5, 0.975), (w - 1.6, 1.0))]
    for a, b in zip(o, o[1:]): p.face([a[0], b[0], b[1], a[1]], RED, inside=(0, mid, 0))
    for s in (-1, 1):
        c = V((s * w - 6, mid, 0)); ks = (0.92, 0.70, 0.48, 0.26); tones = (CANVAS, RED, CANVAS)
        for a in range(3):
            o, i2 = ring(c - V((s * 1.0 * a, 0, 0)), r * ks[a], r * ks[a] * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0)), ring(c - V((s * 1.0 * (a + 1), 0, 0)), r * ks[a + 1], r * ks[a + 1] * 0.93, 12, 0.5, (0, 0, 1), (0, 1, 0))
            for i in range(12): p.face([o[i], o[(i + 1) % 12], i2[(i + 1) % 12], i2[i]], tones[a], 0.95, normal=(s, 0, 0))
        p.poly(ring(c - V((s * 3.0, 0, 0)), r * 0.26, r * 0.26, 12, 0.5, (0, 0, 1), (0, 1, 0)), INK, normal=(s, 0, 0))
    for x in (-19, 7):
        p.hoop((x, mid, 0), r * 0.98, r * 0.91, 1.5, 14, 4, ROPE, u=(0, 0, 1), v=(0, 1, 0), tone=[1.0, DARK]); p.ball((x, 26.2, 5.6), (2.2, 1.9, 2.2), 6, 3, ROPE)
        for s in (-1, 1): p.tube([(x, 26.2, 5.6), (x + s * 3.6, 27.4, 8.0), (x + s * 4.6, 23.4, 11.0)], [0.95, 0.95, 0.8], 4, ROPE)
    for y, z, x in ((mid + 1.5, -1.6, 44.0), (mid - 1.2, 1.4, 41.0)): p.tube([(15, y, z), (x - 2, y, z)], 1.35, 6, BRASS); p.ball((x - 1.4, y, z), 2.0, 6, 3, BRASS, 1.15)
    return [p], dict(reach=8)


def cord(p, path, r=2.0, n=6, step=3.0, caps=(True, True)):
    """Rope as the game draws it: light and dark strands by turns."""
    path = [V(q) for q in path]; out = [path[0]]
    for a, b in zip(path, path[1:]):
        k = max(1, round((b - a).length / step)); out += [a.lerp(b, (i + 1) / k) for i in range(k)]
    p.tube(out, r, n, ROPE, [1.0 if i % 2 else DARK for i in range(len(out) - 1)], caps)


def line(p, pts, w, y, paint, tone):
    """A flat stroke lying on a level top."""
    pts = [V((x, y, z)) for x, z in pts]
    for a, b in zip(pts, pts[1:]):
        d = (b - a).normalized(); o = V((-d.z, 0, d.x)) * w; p.face([a - o, b - o, b + o, a + o], paint, tone, normal=(0, 1, 0))


@model
def pennant():
    pole = Part('pole'); pole.tube([(0, -3, 0), (0, 78, 0)], [1.6, 1.25], 6, INK, 1.2, caps=(False, False)); pole.ball((0, 79.2, 0), 2.5, 7, 3, BRASS, 1.15)
    top, h, l = 76.5, 26.0, 49.0; xs = (1.2, 4.2, 18.0, 33.0, l); y = lambda x, s: top - h / 2 + s * h / 2 * (1 - (x - 1.2) / (l - 1.2)); parts = [pole]
    for i, (a, b) in enumerate(((0, 2), (2, 3), (3, 4))):
        p = Part(f'flag{i + 1}', (xs[a], top - h / 2, 0))
        for j in range(a, b):
            q = [(xs[j], y(xs[j], -1), 0.15), (xs[j + 1], y(xs[j + 1], -1), 0.15), (xs[j + 1], y(xs[j + 1], 1), 0.15), (xs[j], y(xs[j], 1), 0.15)]
            if j == 3: q = q[:2] + q[3:]
            p.sheet(q, SNOW if j == 0 else RED, 1.0, back_tone=0.9, thick=0.3)
        parts.append(p)
    return parts, dict(reach=6)


@model
def rope_coil():
    rnd = random.Random(3); parts = []
    for i in range(6):
        p = Part(f'loop{i + 1}', (0, 2.2 + 3.7 * i, 0)); r = 12.2 + 0.8 * rnd.random()
        p.hoop((1.0 * (rnd.random() - 0.5), 2.2 + 3.7 * i, 1.0 * (rnd.random() - 0.5)), r, r, 2.3, 16, 4, ROPE, v=(0, 0, 1), tone=[1.0, DARK]); parts.append(p)
    t = Part('tag', (0, 13.0, 14.8)); t.m = at(0, 13.0, 15.0, rx=-0.2); t.slab([(-3.2, -7.5), (3.2, -7.5), (3.2, -1.5), (1.4, 0.6), (-1.4, 0.6), (-3.2, -1.5)], 0, 0.7, RED); disc_ = ring((0, -1.0, 0.75), 0.8, 0.8, 6, 0.5, (1, 0, 0), (0, 1, 0)); t.poly(disc_, INK, normal=(0, 0, 1)); t.m = Matrix(); parts.append(t)
    return parts, dict(reach=8)


@model
def tie_ring():
    """Stands on a ledge: the ring is seen from the front."""
    p = Part('plate'); p.lathe((0, 0, 0), [(0, 5.6, 4.2), (1.2, 5.6, 4.2), (1.9, 3.4, 2.6), (3.0, 2.0, 1.9)], 8, BRASS)
    q = Part('ring', (0, 2.4, 0)); q.hoop((0, 7.2, 0), 4.75, 4.75, 1.25, 12, 6, BRASS, tone=1.2); return [p, q], dict(reach=6)


@model
def peg():
    p = Part('piton'); p.m = at(rx=math.pi / 2)
    p.lathe((0, 0, 0), [(-15, 0.4, 0.4), (-3, 1.7, 1.7), (0, 1.9, 1.9), (0.4, 3.6, 3.6), (2.0, 3.6, 3.6), (2.4, 1.9, 1.9), (6.0, 1.7, 1.7), (6.4, 2.9, 2.9), (8.0, 2.6, 2.6)], 8, BRASS, 1.1); p.m = Matrix()
    q = Part('ring', (0, -0.5, 4.2)); q.hoop((0, -5.2, 4.2), 4.9, 4.9, 0.95, 12, 5, BRASS, tone=1.2); return [p, q], dict(reach=6)


def lamp(lit):
    p = Part('frame')
    p.lathe((0, 0, 0), [(0, 5.6, 5.6), (1.2, 5.6, 5.6), (2.0, 4.4, 4.4), (3.6, 4.4, 4.4)], 8, BRASS, turn=0.5)
    p.lathe((0, 0, 0), [(12.4, 5.6, 5.6), (13.4, 5.6, 5.6), (16.2, 2.4, 2.4), (17.4, 2.4, 2.4), (18.0, 1.2, 1.2)], 8, BRASS, 1.12)
    for i in range(4): a = TAU * i / 4 + math.pi / 4; p.tube([(math.cos(a) * 4.5, 3.2, math.sin(a) * 4.5), (math.cos(a) * 4.7, 12.8, math.sin(a) * 4.7)], 0.5, 4, BRASS, caps=(False, False))
    h = Part('handle', (0, 16.6, 0)); arcp = [(math.cos(a) * 4.4, 16.8 + math.sin(a) * 6.2, 0) for a in [math.pi * i / 6 for i in range(7)]]; h.tube(arcp, 0.45, 4, INK, 1.3)
    g = Part('glass'); g.lathe((0, 0, 0), [(3.4, 3.3, 3.3), (7.5, 4.1, 4.1), (12.6, 3.0, 3.0)], 8, YELLOW if lit else ICE, 1.27 if lit else 0.75, caps=(False, False)); parts = [p, h, g]
    return parts, dict(reach=8, flat={'glass'} if lit else ())


@model
def lantern(): return lamp(False)
@model
def lantern_lit(): return find(*lamp(True), k=28 / 23.0, r=13)


def mound(r, seed, y=2.2):
    """A low snow mound for a find to lie on; its top is level, at y."""
    p = Part('mound'); rnd = random.Random(seed); n = 10; wob = [0.86 + 0.24 * rnd.random() for _ in range(n)]
    p.loft([[q * 1.0 if False else V((q.x * wob[i], yy, q.z * wob[i])) for i, q in enumerate(ring((0, 0, 0), r * k, r * k, n, 0.5))] for yy, k in ((0, 1.25), (y * 0.6, 1.08), (y, 0.78))], SNOW, caps=(False, True)); return p


def find(parts, how, k, r, y=2.2, sink=0.4):
    """Scaled up, and set on a mound: what is found is drawn at three times climber scale."""
    for p in parts:
        p.scale(k); u = V((0, y - sink, 0)); p.pivot = p.pivot + u; p.faces = [([q + u for q in f], a, t) for f, a, t in p.faces]
    return parts + [mound(r, 5, y)], how | dict(reach=12)


def pine(h, w, seed):
    p = Part('pine'); rnd = random.Random(seed); lean = V(((rnd.random() - 0.5) * 0.10, 0, (rnd.random() - 0.5) * 0.06)); T = 0.30
    p.lathe((0, 0, 0), [(-1, w * 0.10, w * 0.10), (h * 0.3, w * 0.08, w * 0.08)], 6, WOOD, caps=(False, False)); bare = {2: 0, 5: 1, 9: 2}[seed]
    for k, (y0, y1, r) in enumerate(((0.16, 0.56, 0.5), (0.40, 0.78, 0.40), (0.62, 1.0, 0.29))):
        turn = rnd.random(); base = [q + lean * (y0 * h) + V((0, -h * 0.035 * (i % 2) - h * 0.02 * rnd.random(), 0)) for i, q in enumerate(ring((0, y0 * h, 0), w * r, w * r, 6, turn))]
        tip = V((0, y1 * h, 0)) + lean * (y1 * h); mid = V((0, (y0 * 0.7 + y1 * 0.3) * h, 0)) + lean * (y0 * h)
        cut = 0.45 if k == 2 else 0.26
        for i in range(6):
            a, b = base[i], base[(i + 1) % 6]; white = k == 2 or i in ((bare + k) % 6, (bare + k + 1) % 6)
            e, f = a.lerp(tip, cut), b.lerp(tip, cut)
            p.face([a, b, f, e], PINE, T * (1.0 + 0.22 * rnd.random()), inside=mid)
            if white: # the snow lies on it, a little proud
                o = (((a + b) / 2 - mid) * V((1, 0, 1)).x).normalized() * 0.35 + V((0, 0.35, 0)); m1 = e.lerp(f, 0.5) + ((a + b) / 2 - tip).normalized() * h * 0.06
                p.face([e, f, tip], SNOW, 1.0, inside=mid); p.face([e + o * 0.6, m1 + o, f + o * 0.6], SNOW, 0.96, inside=mid)
            else: p.face([e, f, tip], PINE, T * (1.1 + 0.2 * rnd.random()), inside=mid)
        p.poly(base, PINE, T * 0.6, normal=(0, -1, 0))
    return [p], dict(reach=h * 0.3)


@model
def pine_1(): return pine(27, 15, 2)
@model
def pine_2(): return pine(41, 20, 5)
@model
def pine_3(): return pine(55, 24, 9)


@model
def mitten():
    p = Part('mitten'); p.m = at(0, 1.35, 0, rx=math.pi / 2 - 0.06, rz=0.25)
    p.lathe((0, 0, 0), [(-3.6, 1.5, 1.2), (-3.4, 1.9, 1.35), (-2.0, 1.85, 1.3)], 8, SNOW); p.lathe((0, 0, 0), [(-2.1, 1.45, 1.05), (-0.6, 1.9, 1.3), (1.6, 1.85, 1.25), (3.0, 1.0, 0.75)], 8, RED)
    p.tube([(1.2, -1.2, 0), (2.5, 0.0, 0.1), (2.9, 1.0, 0.1)], [0.7, 0.8, 0.5], 5, RED); p.m = Matrix(); return find([p], dict(reach=3), k=18 / 7.0, r=9)


@model
def campfire_cold():
    p = Part('fire'); rnd = random.Random(8)
    p.lathe((0, 0, 0), [(0, 11.5, 11.5), (0.7, 9.5, 9.5), (1.1, 5, 5)], 9, [SNOW, FELT], [1, 0.95])
    for i in range(8):
        a = TAU * i / 8 + 0.2 * rnd.random(); r = 11.4 + rnd.random(); s = 2.5 + 0.9 * rnd.random(); c = V((math.cos(a) * r, s * 0.55, math.sin(a) * r))
        p.ball(c, (s, s * 0.8, s * 0.9), 6, 4, STONE, 0.85 + 0.35 * rnd.random(), turn=rnd.random())
        if i % 3 != 1: p.ball(c + V((0, s * 0.62, 0)), (s * 0.78, s * 0.4, s * 0.7), 6, 3, SNOW, turn=rnd.random())
    for a, y, l in ((0.3, 2.2, 7.5), (1.35, 3.2, 8.0), (2.5, 4.3, 7.0)):
        d = V((math.cos(a), 0, math.sin(a))); p.tube([d * -l + V((0, y - 0.9, 0)), d * (l * 0.25) + V((0, y, 0)), d * l + V((0, y + 0.7, 0))], [1.5, 1.6, 1.0], 6, [WOOD, INK], [1.2, 0.9])
    p.ball((1.0, 5.4, -0.8), (3.0, 0.6, 1.7), 6, 3, SNOW); return [p], dict(reach=8)


@model
def rope_cut():
    p = Part('rope'); cord(p, [(-24, 2, -3), (-15, 2, 2.5), (-5, 2, 3.5), (4, 2, 0.5), (12, 2.2, -1.5)], caps=(True, True))
    for y, z, l, a in ((0.9, 0.6, 6.5, 0.35), (-0.5, 1.0, 5.2, 0.6), (0.2, -0.9, 7.2, -0.35), (-0.9, -0.5, 4.2, -0.7), (0.9, -0.3, 5.0, 0.0)):
        b = V((12, 2.2 + y, -1.5 + z)); p.tube([b, b + V((l * 0.5, y * 0.8, z * 0.9 - 0.8)), b + V((l, y * 1.3 - 0.6, l * a - 1.2))], [0.65, 0.55, 0.12], 4, SNOW, 1.0 if y > 0 else 0.85, caps=(False, False))
    return find([p], dict(reach=4), k=0.82, r=12.5, sink=0.3)


@model
def ski_broken():
    a, b = Part('tail'), Part('tip', (10, 0.5, 0))
    a.box((-9.5, 0.55, 0), (8.5, 0.5, 1.7), WOOD, 1.15); a.box((-4, 1.35, 0), (1.6, 0.5, 1.9), INK, 1.2); a.box((-6.6, 1.3, 0), (0.6, 0.4, 1.8), BRASS)
    for z, l in ((-1.15, 1.6), (-0.1, 3.0), (1.0, 1.1)): a.tube([(-1.2, 0.6, z), (-0.8 + l, 0.9, z * 1.1)], [0.55, 0.08], 4, CANVAS)
    b.m = at(9, 0, 1.2, ry=0.42)
    b.tube([(-6.5, 0.6, 0), (5, 0.6, 0), (8, 1.4, 0), (10.6, 3.4, 0)], [1.7, 1.7, 1.45, 0.5], 4, [WOOD, WOOD, RED], [1.15, 1.15, 1.0], flat=0.34, up=(0, 1, 0))
    for z, l in ((-0.9, 1.4), (0.2, 2.4), (1.0, 0.9)): b.tube([(-6.2, 0.6, z), (-6.6 - l, 0.8, z * 1.1)], [0.55, 0.08], 4, CANVAS)
    b.m = Matrix(); return [a, b], dict(reach=4)


@model
def stove():
    p = Part('stove'); q = Part('pot', (0, 12.6, 0))
    for i in range(3): a = TAU * i / 3 + 0.5; d = V((math.cos(a), 0, math.sin(a))); p.tube([d * 7.6, d * 6.2 + V((0, 5, 0)), d * 6.6 + V((0, 12.4, 0)), d * 3.2 + V((0, 12.4, 0))], 0.5, 4, INK, 1.3)
    p.lathe((0, 0, 0), [(1.6, 4.4, 4.4), (2.4, 5.7, 5.7), (5.0, 5.7, 5.7), (6.2, 4.0, 4.0), (6.8, 1.4, 1.4)], 9, BRASS, 1.1); p.lathe((0, 0, 0), [(6.6, 1.2, 1.2), (8.8, 1.2, 1.2), (9.2, 3.0, 3.0), (10.6, 3.0, 3.0), (10.9, 1.6, 1.6)], 7, BRASS, [0.9, 0.9, 1.2, 1.2])
    p.tube([(5.0, 3.8, 0), (8.6, 3.8, 0)], 0.55, 5, BRASS); p.lathe((8.9, 3.8, 0), [(-1.2, 0.4, 1.2), (1.2, 0.4, 1.2)], 6, INK, 1.2)
    q.lathe((0, 0, 0), [(12.9, 5.4, 5.4), (13.4, 6.0, 6.0), (18.6, 6.2, 6.2), (18.8, 6.7, 6.7), (19.5, 6.7, 6.7), (20.6, 3.0, 3.0)], 10, [INK, INK, INK, FELT, FELT], [1.2, 1.35, 1, 1.15, 1.3]); q.ball((0, 21.3, 0), 1.1, 6, 3, BRASS, 1.2)
    q.tube([(6.0, 17.2, 0), (13.0, 18.0, 0)], [0.6, 0.8], 5, WOOD); return [p, q], dict(reach=8)


@model
def basket():
    p = Part('basket'); n, rows, a, b, h = 16, 5, 19.0, 14.0, 21.0
    rs = [ring((0, 0.4 + h * j / rows, 0), a * (0.84 + 0.16 * j / rows), b * (0.84 + 0.16 * j / rows), n, 0.5, sq=2.8) for j in range(rows + 1)]
    for j in range(rows):
        for i in range(n):
            k = (i + 1) % n; q = [rs[j][i], rs[j][k], rs[j + 1][k], rs[j + 1][i]]; m = sum(q, V()) / 4; up = V((0, m.y, 0)); t = 1.45 if (i + j) % 2 else 0.85
            bulge = (m - up).normalized() * 0.0; p.face([c + bulge for c in q], INK if j in (1, 3) else WOOD, 1.25 if j in (1, 3) else t, inside=up); p.face([c - (c - V((0, c.y, 0))).normalized() * 1.3 for c in q], WOOD, t * 0.62, normal=up - m)
    p.poly([c + V((0, 0.8, 0)) for c in rs[0]], WOOD, 0.7, normal=(0, 1, 0)); p.poly(rs[0], WOOD, 0.6, normal=(0, -1, 0))
    rim = ring((0, h + 0.4, 0), a, b, n, 0.5, sq=2.8); rim = [ring(c, 1.25, 1.25, 5, 0.5, (c - V((0, c.y, 0))).normalized(), (0, 1, 0)) for c in rim]
    for i in range(n): p.loft([rim[i], rim[(i + 1) % n]], WOOD, 1.5 if i % 2 else 1.15, (False, False))
    for s in (-1, 1): p.brick((s * 7.2, h - 3.4, 0), (6.4, 2.2, 9.6), 1.6, CANVAS if s < 0 else BLUE)  # blankets, so that nobody is hauled on bare wicker
    q = Part('bridle', (0, 52, 0))
    for sx in (-1, 1):
        for sz in (-1, 1): cord(q, [(sx * 14.6, h, sz * 9.4), (0, 49.5, 0)], 0.75, 4, 3.4)
    q.hoop((0, 52, 0), 3.0, 3.0, 0.8, 10, 4, BRASS, tone=1.2); return [p, q], dict(reach=14)


@model
def pulley():
    """Hangs from the origin; the wheel turns about z."""
    p = Part('block'); ax = V((0, -24, 0))
    hook = [(math.cos(a) * 3.2, -3.2 + math.sin(a) * 3.2, 0) for a in [math.radians(d) for d in (-150, -200, -250, -300, -360, -420, -450)]]; p.tube(hook + [(0, -9, 0)], [0.5, 0.9, 1, 1, 1, 1, 1, 1], 5, BRASS, 1.15)
    for s in (-1, 1): p.slab([(-3.0, -8.5), (3.0, -8.5), (3.8, -16), (3.8, -25), (1.8, -28.5), (-1.8, -28.5), (-3.8, -25), (-3.8, -16)], s * 3.4 - 0.55, s * 3.4 + 0.55, WOOD, 1.25)
    p.box((0, -9.6, 0), (3.0, 1.2, 3.0), WOOD, 1.1); p.tube([ax + V((0, 0, -4.9)), ax + V((0, 0, 4.9))], 1.3, 8, BRASS, 1.2)
    w = Part('wheel', ax); n = 14
    rs = [ring(ax + V((0, 0, z)), r, r, n, 0.5, (1, 0, 0), (0, 1, 0)) for z, r in ((-2.4, 3.2), (-2.4, 12.0), (-1.6, 12.0), (-0.6, 9.8), (0.6, 9.8), (1.6, 12.0), (2.4, 12.0), (2.4, 3.2))]
    for k in range(7):
        for i in range(n):
            j = (i + 1) % n; q = [rs[k][i], rs[k][j], rs[k + 1][j], rs[k + 1][i]]; nn = V((0, 0, -1)) if k == 0 else V((0, 0, 1)) if k == 6 else (sum(q, V()) / 4 - ax) * V((1, 1, 0)).x
            if k not in (0, 6): nn = sum(q, V()) / 4 - ax; nn.z = 0
            p2 = 1.25 if k in (0, 6) and i % 7 in (0, 1) else 0.95; w.face(q, BRASS, p2 if k in (0, 6) else 0.9 if k in (2, 3, 4) else 1.15, normal=nn)
    w.loft([ring(ax + V((0, 0, z)), 3.4, 3.4, 8, 0.5, (1, 0, 0), (0, 1, 0)) for z in (-2.7, 2.7)], INK, 1.2)
    for z in (-1, 1): w.box(ax + V((6.4, 3.7, z * 2.45)), (1.0, 3.9, 0.25), SNOW, m=rot(z=-math.pi / 3))
    return [p, w], dict(reach=8)


@model
def hand_wood():
    """A right hand, palm up: its palm is the ledge, level at y 0 round the origin; fingers away from the player, thumb to +x."""
    p = Part('hand')
    def cut(z, w, d, rise=0.0, x=0.0, lift=0.0, dish=0.0):
        """One slice: a level middle, soft rims, a round back."""
        return [V((x + a, lift + b, z)) for a, b in ((-w, -d * 0.38), (-w * 0.93, rise * 0.8), (-w * 0.66, -dish), (0, -dish), (w * 0.66, -dish), (w * 0.93, rise), (w, -d * 0.38), (w * 0.72, -d * 0.9), (0, -d), (-w * 0.72, -d * 0.9))]
    # Wrist, heel, palm, knuckles.
    p.loft([cut(66, 20, 17, 0, 0, -3), cut(52, 21, 18, 0.5, 0, -2.4), cut(42, 32, 20, 4.0, 1), cut(26, 40, 22, 5.0, 1), cut(0, 42, 22, 3.6), cut(-26, 41, 19, 2.4), cut(-42, 39, 15.5, 1.0)], WOOD, [1.0, 1.12, 1.18, 1.25, 1.18, 1.25])
    # Fingers: three lengths each, the tips curling up a little to keep people in.
    for x, w, l, dz in ((-29.8, 9.6, 47, 3), (-10.2, 10.0, 58, 0), (9.8, 10.0, 63, 0), (29.6, 9.8, 55, 2)):
        z0 = -37 + dz; s = []; y = 0.0
        for k, (f, r, up, d) in enumerate(((0, 1.0, 0, 13.5), (0.10, 1.02, 0.3, 14), (0.40, 0.96, 0.0, 13), (0.46, 0.99, 1.2, 13), (0.72, 0.90, 4.6, 11.5), (0.77, 0.92, 6.0, 11.2), (0.95, 0.72, 10.6, 8.5), (1.0, 0.45, 12.2, 5.0))):
            s.append(cut(z0 - l * f, w * r, d, 0.6, x + x * 0.10 * f, up))
        p.loft(s, WOOD, [1.2, 1.22, 0.8, 1.15, 0.8, 1.25, 1.35], (False, True))
    # The thumb lies out to the side, its ball swelling from the heel.
    p.tube([(28, -9, 32), (42, -6.5, 14), (55, -4.0, -6), (64, 0.5, -22), (68, 5.0, -33)], [13, 12.5, 10.5, 9.6, 5.0], 8, WOOD, [1.1, 1.18, 1.25, 1.3], flat=0.86)
    # Five gouges across the palm, chalked with snow.
    for i, (x0, x1) in enumerate(((-26, 24), (-28, 26), (-29, 27), (-28, 27), (-25, 25))): z = 26 - 11.5 * i; line(p, [(x0, z + 1.5), (0, z - 1.0), (x1, z + 1.0)], 0.9, 0.14, SNOW, 1.0)
    # A cuff of cloth with one red line, and the end grain.
    for z0, z1, c, g in ((67, 50, CANVAS, 0.0), (61.5, 58, RED, 0.35)):
        p.loft([cut(z, 22.4 + g, 19.4 + 2 * g, 1.6, 0, -1.6 + g) for z in (z0, z1)], c, 1.05)
    for k, (r, t) in enumerate(((0.9, 1.7), (0.66, 1.35), (0.42, 1.7), (0.18, 1.2))):
        c = cut(67.1 + 0.12 * k, 22, 18, 0, 0, -2); m = V((0, -11, 67.1 + 0.12 * k)); p.poly([m + (q - m) * r for q in c], WOOD, t, normal=(0, 0, 1))
    q = Part('pole', (0, -17, 8)); q.lathe((0, 0, 8), [(-137, 5.0, 5.0), (-26, 5.0, 5.0), (-24, 8.5, 8.5), (-16, 9.5, 9.5)], 8, [WOOD, INK, WOOD], [0.95, 1.2, 1.1])
    for w in (p, q): w.scale(150 / 170.0)
    return [p, q], dict(reach=34)


@model
def diary():
    """Lies on its back, the spine to the left (-x); the cover opens about it."""
    p, c = Part('book'), Part('cover', (-12, 6.1, 0)); w, l = 12.0, 16.0
    p.box((0, 0.5, 0), (w, 0.5, l), BLUE, 0.9); p.box((-w, 3.3, 0), (0.8, 3.3, l), BLUE, 0.95); p.box((0.2, 3.2, 0), (w - 1.2, 2.3, l - 1.0), CANVAS)
    for y in (2.2, 3.4, 4.6): p.box((0.3, y, 0), (w - 1.1, 0.12, l - 0.9), FELT)
    for i in range(7): line(p, [(-7.5, -11 + 3.6 * i), (8.5 - 4.5 * (i in (3, 6)), -11 + 3.6 * i)], 0.32, 5.56, INK, 1.0)
    p.box((3, 3.2, l + 1.6), (0.9, 0.2, 2.6), RED)
    c.box((0, 6.1, 0), (w, 0.5, l), BLUE); 
    for sx in (-1, 1):
        for sz in (-1, 1): c.box((sx * (w - 1.6), 6.15, sz * (l - 1.6)), (1.8, 0.65, 1.8), BRASS, 1.15)
    c.box((0, 6.2, -2.5), (6.6, 0.6, 5.0), CANVAS)
    for a, h, x in ((4.6, 5.8, -1.2), (3.0, 3.6, 2.2)): c.face([(x - a * 0.62, 6.88 + 0.01 * h, 1.2), (x + a * 0.62, 6.88 + 0.01 * h, 1.2), (x, 6.88 + 0.01 * h, 1.2 - h * 1.15)], STONE if a > 4 else INK, normal=(0, 1, 0))
    c.face([(-2.15, 7.0, -3.9), (-0.25, 7.0, -3.9), (-1.2, 7.0, -5.47)], SNOW, normal=(0, 1, 0)); return [p, c], dict(reach=6)


if __name__ == '__main__':
    names = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else list(MODELS)
    for n in names: parts, how = MODELS[n](); write(n, parts, **how)
