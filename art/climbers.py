"""The seven climbers, to section 4 of design/art-bible.md. blender -b --factory-startup -P art/climbers.py [-- ada bram ...]"""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *

# The joints, close to Puppet's: half the figure is head, there is no neck.
HIP, KNEE, SHOULDER, ELBOW, HAND = V((2.4, 6.4, 0)), V((2.5, 3.9, 0.4)), V((4.2, 13.4, 0)), V((7.0, 9.6, -0.8)), V((7.4, 6.0, 2.6))
NECK = V((0, 14.6, 0)); H = V((0, 21.2, 0)); FRONT = 6.2  # the head's middle; the flat of the face
EYE_X, EYE_Y, MOUTH_Y = 2.15, H.y + 0.5, H.y - 2.55

WHO = {
    'ada':  dict(scarf=CANVAS, band=CANVAS),
    'bram': dict(scarf=SNOW, band=SNOW, wide=1.16, size=1.08),
    'cora': dict(scarf=INK, band=SNOW),
    'dot':  dict(scarf=SNOW, band=SNOW, size=0.85),
    'evan': dict(scarf=CANVAS, band=INK, wide=0.95),
    'fitz': dict(scarf=INK, band=INK),
    'hob':  dict(coat=FELT, mitt=RED, scarf=RED, band=RED, up=2.8, wide=0.96),
}


def torso(w):
    p = Part('torso', (0, 6.2, 0)); c = w['coat']; k = w['wide']
    p.lathe((0, 0, 0), [(4.8, 4.9 * k, 4.3 * k), (4.9, 5.7 * k, 5.0 * k), (6.4, 5.5 * k, 4.8 * k), (9.6, 4.9 * k, 4.2 * k), (12.6, 4.4 * k, 3.8 * k), (14.6, 3.0 * k, 2.8)], 10, [INK, INK, c, c, c], [0.7, 1.1, 1, 1, 1], turn=0.0)
    for y, z in ((11.3, 4.0), (8.7, 4.42)): p.box((0, y, z * k - 0.12), (0.75, 0.6, 0.5), BRASS, 1.15)
    if w['who'] != 'dot':
        for s in (-1, 1): p.tube([(s * 2.7 * k, 13.7, 2.6), (s * 3.1 * k, 11.4, 3.7 * k), (s * 4.3 * k, 8.8, 2.9 * k)], 0.72, 4, CANVAS if w['who'] != 'cora' else INK, 0.95, flat=0.6)
    p.hoop((0, 14.1, 0.2), 3.9, 3.7, 1.25, 9, 4, [w['scarf'], w['band']] if w['who'] == 'cora' else w['scarf'], v=(0, 0, 1), wob=0.2)
    return p


def arm(w, right=False):
    c = w['coat']; m = lambda v: V((-v.x if right else v.x, v.y, v.z)); s, e, h = m(SHOULDER), m(ELBOW), m(HAND)
    up = Part('upper_arm', s); lo = Part('forearm' + ('_r' if right else ''), e); d = (e - s).normalized()
    up.tube([s - d * 1.4, s - d * 0.3, e, e + d * 0.7], [1.3, 2.35, 2.0, 1.1], 6, c, caps=(True, False)); d = (h - e).normalized(); a = h - d * 1.9
    lo.tube([e - d * 0.9, e, a], [1.1, 2.0, 1.9], 6, c, caps=(False, False))
    if right:  # Hob's bare hand; the cuff's end shows
        lo.tube([a - d * 0.1, a + d * 0.6], 1.95, 6, c, 0.7); lo.tube([a, a + d * 1.8, a + d * 3.6], [1.2, 1.55, 0.95], 6, CANVAS, caps=(False, True))
        lo.tube([a + d * 1.0 + V((0.8, 0.5, 0)), a + d * 2.3 + V((1.6, 1.0, 0.2))], [0.8, 0.65], 4, CANVAS, caps=(False, True))
    else:
        lo.tube([a - d * 0.3, a + d * 0.8], 2.2, 6, SNOW)
        lo.tube([a + d * 0.6, a + d * 1.7, a + d * 3.2, a + d * 4.0], [1.5, 2.05, 1.9, 1.0], 6, w['mitt'], caps=(False, True))
        lo.tube([a + d * 1.2 + V((-1.0, 0.6, 0)), a + d * 2.6 + V((-1.9, 1.2, 0.2))], [0.95, 0.8], 4, w['mitt'], caps=(False, True))
    return up, lo


def leg(w):
    u = V((0, w['up'], 0)); hip = HIP + u; knee = KNEE + u * 0.5; k = 1 + (w['wide'] - 1) * 0.5
    th = Part('thigh', hip); sh = Part('shin', knee)
    th.tube([hip + V((0, 0.8, 0)), hip, knee, knee - V((0, 0.6, 0))], [1.5 * k, 2.3 * k, 2.0 * k, 1.2], 6, STONE, caps=(False, False))
    sh.tube([knee + V((0, 0.7, 0)), knee, V((2.5, 2.4, 0.1))], [1.1, 2.0 * k, 1.9 * k], 6, STONE, caps=(False, False))
    sh.block((2.55, 0.45, 0.9), (2.2, 0.45, 3.3), 0.8, INK, 0.7); sh.block((2.55, 1.75, 0.7), (2.05, 0.85, 3.05), 0.95, INK, 1.25, top=0.78)
    return th, sh


def pack(who, w):
    """Each back is its own: this is what the player sees most."""
    if who == 'dot':  # no pack; a satchel on the hip, its strap across
        p = Part('torso.satchel', (-3.2, 13.0, 0)); p.m = at(-6.2, 6.6, -1.2, rz=-0.08)
        p.block((0, 0, 0), (1.3, 2.2, 2.9), 0.6, INK, 1.25); p.box((-0.2, 1.3, 0), (1.45, 1.2, 3.05), CANVAS); p.box((-1.6, 0.1, 0), (0.25, 0.6, 0.6), BRASS); p.m = Matrix()
        for z in (1, -1): p.tube([(-5.6, 8.4, z * 1.8 - 1.2), (-1.0, 11.4, z * 4.35 - 0.05), (3.0, 14.0, z * 2.6)], 0.7, 4, CANVAS, 0.92, caps=(False, False), flat=0.6)
        return p
    p = Part('pack', (0, 11.0, -3.8)); z = -6.4
    if who == 'bram':  # higher than the shoulders, a roll wider than the head, the pan
        p.block((0, 11.4, -7.6), (5.0, 6.6, 3.6), 1.0, INK, 1.2, top=0.94); p.box((0, 9.0, -11.6), (3.2, 2.9, 0.9), INK, 1.0); p.block((0, 17.7, -7.7), (5.2, 0.9, 3.8), 0.9, CANVAS, 0.9)
        for s in (-1, 1): p.box((s * 2.6, 14.6, -11.2), (0.6, 3.0, 0.45), BRASS)
        p.tube([(-9.0, 20.9, -8.8), (-8.5, 20.9, -8.8), (8.5, 20.9, -8.8), (9.0, 20.9, -8.8)], [1.8, 2.7, 2.7, 1.8], 8, CANVAS)
        for s in (-1, 1): p.tube([(s * 4.6 - 0.6, 20.9, -8.8), (s * 4.6 + 0.6, 20.9, -8.8)], 2.95, 8, INK)
        p.m = at(-5.6, 9.6, -7.6, rz=0.05); p.tube([(-1.0, 0, 0), (0.6, 0, 0)], [3.5, 3.0], 9, BRASS, 1.15); p.box((-0.3, 5.0, 0), (0.6, 2.6, 0.75), INK); p.m = Matrix()
    elif who == 'cora':  # small and round
        p.ball((0, 10.0, z), (4.2, 4.0, 2.9), 8, 4, INK, 1.2); p.block((0, 12.9, z - 0.2), (2.9, 0.9, 2.3), 0.8, SNOW, 0.95, top=0.8); p.box((0, 10.6, z - 2.8), (0.65, 1.6, 0.4), BRASS)
    elif who == 'evan':  # flat, a coil of cord on it
        p.block((0, 10.2, -5.6), (4.4, 4.9, 1.7), 0.8, INK, 1.2); p.box((0, 14.6, -5.7), (4.6, 0.8, 1.95), CANVAS, 0.95)
        for r, zz, t in ((3.6, -7.4, 1.1), (2.5, -7.7, 0.85), (1.4, -8.0, 1.1)): p.hoop((0, 9.7, zz), r, r * 1.08, 0.68, 9, 4, CANVAS, tone=t)
        p.box((0, 12.9, -7.7), (0.8, 1.5, 0.95), INK, 0.9)
    else:
        k = 0.88 if who == 'hob' else 1.0
        p.block((0, 10.2, z), (4.1 * k, 4.4, 2.5 * k), 0.9, INK, 1.2, top=0.92); p.block((0, 14.3, z - 0.1), (4.3 * k, 1.1, 2.8 * k), 0.8, CANVAS, top=0.88)
        for s in (-1, 1): p.box((s * 1.9 * k, 12.3, z - 2.6 * k), (0.6, 1.9, 0.4), BRASS)
        if who != 'hob': p.tube([(-4.6, 5.6, z), (4.6, 5.6, z)], 1.6, 6, CANVAS, 0.95)
    return p


def scarf(who, w):
    if who == 'cora': a, d, n, b, bend = V((3.4, 14.2, -1.2)), V((1, 0.12, -0.35)), 4.1, 1.7, V((0, -0.16, -0.05))
    else: a, d, n, b, bend = V((2.3, 13.9, 3.6)), V((0.30, -1, 0.42)), 2.3 if who != 'hob' else 3.2, 1.35, V((-0.05, 0, -0.18))
    parts = []; d.normalize(); side = V((0, 1, 0)) if who == 'cora' else V((1, 0.3, 0)).normalized()
    for i in range(3):
        q = Part(f'scarf{i + 1}', a); e = a + d * n; mid = a + d * n * 0.5; k = b * (1 + 0.12 * i)
        q.tube([a - d * 0.3, mid, e], [k * 0.95, k, k * 1.05], 4, [w['scarf'], w['band']], flat=0.42, up=d.cross(side))
        parts.append(q); a = e; d = (d + bend).normalized()
    return parts


def hood(p, c, prof, n=12, sq=2.1):
    p.loft([ring(H + V((0, dy, z)), rx, ry, n, 0.5, (1, 0, 0), (0, 1, 0), sq) for z, rx, ry, dy in prof], c, caps=(True, False))


ROUND = ((-7.4, 2.4, 2.4, 0.9), (-5.0, 5.7, 5.6, 0.6), (-0.8, 7.5, 7.3, 0.2), (3.2, 7.2, 7.1, 0), (5.3, 6.2, 6.1, 0))


def face_plate(p, fur=True):
    p.loft([ring(H + V((0, 0, z)), r, r, 12, 0.5, (1, 0, 0), (0, 1, 0)) for z, r in ((4.6, 5.9), (5.5, 5.5), (FRONT, 4.95))], CANVAS, 1.16, caps=(False, True))
    if fur: p.hoop(H + V((0, 0, 5.2)), 6.2, 6.2, 1.05, 12, 4, SNOW, wob=0.35)


def tip(name, pts, rs, c, n=6):
    p = Part(name, pts[0]); p.tube([V(pts[0]) - (V(pts[1]) - V(pts[0])).normalized() * 1.2] + list(pts), [rs[0]] + list(rs), n, c, caps=(False, True)); return p


def head(who, w):
    p = Part('head', NECK); c = w['coat']; more = []; y = H.y
    if who != 'hob': hood(p, c, ROUND); face_plate(p)
    if who == 'ada':  # a tall straight crown
        p.lathe((0, 0, -0.9), [(y + 3.4, 6.4, 5.6), (y + 7.6, 5.0, 4.4), (y + 10.8, 3.0, 2.7), (y + 11.9, 1.5, 1.4)], 8, c, caps=(False, True))
        a = Part('pack.axe', (0, 11.0, -8.6)); d = V((0.80, 0.60, 0)).normalized(); s = V((-d.y, d.x, 0)); m = V((0, 11.5, -9.6)); e0, e1 = m - d * 14.0, m + d * 13.0
        a.tube([e0, e1], 0.8, 5, WOOD, 1.25); a.tube([e0 - d * 2.2, e0], [0.3, 0.9], 5, STONE, 1.3)
        a.tube([e1 - s * 3.4 + d * 0.0, e1 - s * 2.2, e1 + s * 2.4, e1 + s * 5.4 - d * 1.6], [1.5, 1.0, 1.0, 0.3], 4, STONE, 1.3, flat=0.65); more.append(a)
    elif who == 'bram':  # broad and round, a beard over the scarf
        b = Part('head.beard', H + V((0, -2.5, 5.0)))
        for x, yy, h, t in ((-3.9, -3.9, 2.5, 0.16), (3.9, -3.9, 2.5, -0.16), (-1.45, -5.3, 2.4, 0.06), (1.45, -5.3, 2.4, -0.06)): b.block(H + V((x, yy, 5.9 - abs(x) * 0.22)), (1.6, h, 1.4), 0.5, WOOD, 1.1 + 0.15 * (abs(x) < 2), m=rot(x=0.1, z=t))
        for s in (-1, 1): b.box(H + V((s * 1.5, -1.55, FRONT + 0.35)), (1.5, 0.6, 0.6), WOOD, 1.35, m=rot(z=-s * 0.25))
        more.append(b)
    elif who == 'cora':
        b = Part('head.bobble', H + V((0, 7.0, -1.2))); b.ball(H + V((0, 8.8, -1.4)), 2.6, 7, 4, SNOW); more.append(b)
    elif who == 'dot': more.append(tip('head.tip', [H + V((0, 5.6, -2.2)), H + V((0, 9.6, -4.0)), H + V((0, 12.4, -6.6)), H + V((0, 13.2, -8.8))], [5.0, 3.2, 1.6, 0.6], c, 7))
    elif who == 'evan':  # goggles: two bumps on the hood
        g = Part('head.goggles', H + V((0, 6.2, 2.6)))
        for s in (-1, 1):
            g.m = Matrix.Translation(H + V((s * 2.9, 6.4, 3.0))) @ rot(x=-0.75, y=s * 0.14)
            g.loft([ring((0, 0, z), r, r, 8, 0.5, (1, 0, 0), (0, 1, 0)) for z, r in ((-1.2, 2.5), (1.5, 2.75), (2.3, 2.35))], INK, 1.2, (False, True)); g.poly(ring((0, 0, 2.36), 1.7, 1.7, 8, 0.5, (1, 0, 0), (0, 1, 0)), ICE, 1.1, normal=(0, 0, 1))
            g.m = Matrix(); g.tube([H + V((s * 4.6, 6.0, 2.4)), H + V((s * 7.0, 2.9, -1.0)), H + V((s * 5.2, 3.0, -5.6))], 0.8, 4, INK, 1.2, flat=0.7, caps=(False, False))
        more.append(g)
    elif who == 'fitz':  # flaps out to both sides, a moustache
        for s in (-1, 1): p.m = Matrix.Translation(H + V((s * 8.6, -0.6, 0.2))) @ rot(z=s * 0.42); p.block((0, 0, 0), (3.0, 2.3, 1.1), 0.8, c, 0.92); p.box((0, -2.0, 0), (2.4, 0.5, 1.25), SNOW); p.m = Matrix()
        b = Part('head.moustache', H + V((0, -1.5, FRONT)))
        for s in (-1, 1): b.tube([H + V((s * 0.1, -1.5, FRONT + 0.45)), H + V((s * 1.7, -1.75, FRONT + 0.6)), H + V((s * 3.4, -0.9, FRONT + 0.2))], [0.65, 0.8, 0.4], 4, INK, caps=(False, True))
        l = Part('pack.lantern', (3.4, 11.0, -6.6)); top = V((6.8, 35.0, -8.2)); l.tube([(3.2, 6.6, -6.6), top], 0.75, 5, WOOD, 1.2); l.tube([top - V((0.3, 0.6, 0)), top + V((3.0, 0.4, 0))], 0.65, 4, WOOD, 1.2)
        k = top + V((2.7, -4.2, 0)); l.tube([k + V((0, 2.6, 0)), k + V((0, 4.6, 0))], 0.3, 3, INK); l.lathe(k, [(-3.0, 2.3, 2.3), (-1.9, 2.3, 2.3)], 6, BRASS); l.lathe(k, [(1.7, 2.6, 2.6), (3.2, 1.0, 1.0)], 6, BRASS, 1.12)
        for i in range(3): a = TAU * i / 3 + 0.5; q = V((math.cos(a) * 1.9, 0, math.sin(a) * 1.9)); l.tube([k + q + V((0, -2, 0)), k + q + V((0, 1.8, 0))], 0.32, 3, BRASS, caps=(False, False))
        g = Part('pack.lantern.glass', k); g.lathe(k, [(-1.9, 1.6, 1.6), (0, 1.9, 1.9), (1.7, 1.5, 1.5)], 6, YELLOW, 1.27, caps=(False, False)); more += [b, l, g]
    elif who == 'hob':  # bare face, a knitted cap with a slack tip; skis taller than he is, crossed
        k = 0.88
        p.loft([ring(H + V((0, dy, z)), rx * k, ry * k, 12, 0.5, (1, 0, 0), (0, 1, 0)) for z, rx, ry, dy in ((-6.2, 3.2, 3.2, 0.2), (-3.6, 6.2, 6.0, 0), (0.6, 7.0, 6.7, 0), (3.6, 6.6, 6.4, 0), (5.5, 5.9, 5.8, 0), (FRONT, 5.4, 5.3, 0))], [WOOD, WOOD, CANVAS, CANVAS, CANVAS], [1.15, 1.15, 1, 1, 1])
        p.m = Matrix.Translation(H) @ rot(x=-0.16); p.lathe((0, 0, 0), [(2.2, 6.5, 6.4), (2.6, 7.1, 7.0), (4.6, 7.0, 6.8), (4.8, 6.2, 6.0), (7.4, 4.8, 4.6), (8.6, 3.4, 3.2)], 10, RED, [0.9, 0.9, 0.9, 1.05, 1.05], caps=(False, True)); p.m = Matrix()
        for x, h, t in ((-2.7, 1.3, 0.4), (-0.6, 1.7, 0.2), (1.6, 1.4, -0.1)): p.box(H + V((x, 2.9, 5.6)), (1.25, h, 0.8), WOOD, 1.2, m=rot(z=t))
        more.append(tip('head.tip', [H + V((0.4, 7.6, -1.6)), H + V((2.6, 9.6, -2.6)), H + V((6.0, 8.6, -3.4)), H + V((8.2, 5.6, -3.8))], [3.4, 2.7, 1.9, 1.3], RED))
        s = Part('pack.ski', (0, 11.0, -8.4))
        for t, length, z in ((-0.42, 28.0, -9.6), (0.42, 15.5, -10.9)):  # the second one snapped
            s.m = at(0, 9.6, z, rz=t)
            if length > 20: s.tube([(0, -12, 0), (0, 21, 0), (0, 24.6, 1.0), (0, 27.4, 3.2)], [1.6, 1.6, 1.4, 0.6], 4, WOOD, [1.35, 1.35, 1.5], flat=0.42, up=(0, 0, 1))
            else:
                s.tube([(0, -12, 0), (0, length - 3, 0)], 1.6, 4, WOOD, 1.35, flat=0.42, up=(0, 0, 1))
                for x, h in ((-0.75, 1.8), (0.1, 3.6), (0.8, 1.2)): s.tube([(x, length - 3.4, 0), (x * 1.3, length - 2.8 + h, 0.1)], [0.6, 0.12], 3, CANVAS, caps=(False, False))
        s.m = Matrix(); s.box((0, 9.6, -10.2), (1.6, 1.3, 1.6), INK); more.append(s)
    return [p] + more


def disc(p, x, y, rx, ry, paint, z, n=8, tone=1.0): p.poly(ring((x, y, z), rx, ry, n, 0.5, (1, 0, 0), (0, 1, 0)), paint, tone, normal=(0, 0, 1))


def stroke(p, pts, w, z, paint=INK):
    pts = [V((x, y, z)) for x, y in pts]; off = []
    for i in range(len(pts)):
        d = (pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]).normalized(); off.append(V((-d.y, d.x, 0)) * w * (0.7 if i in (0, len(pts) - 1) else 1.0))
    for i in range(len(pts) - 1): p.face([pts[i] - off[i], pts[i + 1] - off[i + 1], pts[i + 1] + off[i + 1], pts[i] + off[i]], paint, normal=(0, 0, 1))


def arc(cx, cy, rx, ry, a0, a1, n=4): return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]


def faces(who):
    z = FRONT + 0.13; my = MOUTH_Y - (0.35 if who == 'fitz' else 0.15 if who == 'bram' else 0); mz = 1.35 if who == 'bram' else 0; out = []
    for name in ('open', 'blink', 'worry', 'joy', 'fright', 'effort'):
        p = Part('face_' + name, NECK)
        for s in (-1, 1):
            x = s * EYE_X; k = 1.3 if name == 'joy' else 1.0
            if name != 'fright': disc(p, s * 3.55, H.y - 1.55, 0.9 * k, 0.72 * k, ROSE, z - 0.05, 6)
            brow = lambda dy, a, b: stroke(p, [(x - s * 1.1, EYE_Y + dy + a), (x + s * 1.1, EYE_Y + dy + b)], 0.33, z + 0.06)
            if name in ('open', 'worry', 'fright'):
                g = {'open': 1.0, 'worry': 1.15, 'fright': 1.3}[name]; xx = x - s * (0.25 if name == 'worry' else 0); ry = 1.3 * g if name != 'fright' else 1.35
                disc(p, xx, EYE_Y, 0.95 * g, ry, INK, z); disc(p, xx + 0.32, EYE_Y + 0.5 * g, 0.36, 0.42, SNOW, z + 0.06, 5, 1.25)
                if name != 'open': brow(2.3 if name == 'worry' else 2.75, 0.45, -0.45 if name == 'worry' else -0.1)
            elif name == 'blink': stroke(p, arc(x, EYE_Y + 0.3, 1.15, 0.8, 200, 340), 0.3, z)
            elif name == 'joy': stroke(p, arc(x, EYE_Y - 0.6, 1.25, 1.4, 15, 165), 0.34, z)
            else: stroke(p, [(x - 1.1, EYE_Y - 0.1), (x + 1.1, EYE_Y - 0.1)], 0.42, z); brow(1.25, -0.5, 0.35)
        if name in ('open', 'blink'): stroke(p, arc(0, my + 0.7, 1.05, 0.85, 205, 335), 0.27, z + mz)
        elif name == 'worry': disc(p, 0, my - 0.35, 0.7, 0.8, INK, z + mz, 7)
        elif name == 'fright': disc(p, 0, my - 0.45, 1.2, 1.4, INK, z + mz, 8)
        elif name == 'effort': stroke(p, [(-1.3, my - 0.1), (-0.45, my + 0.35), (0.45, my - 0.1), (1.3, my + 0.35)], 0.28, z + mz)
        else:
            p.poly([V((1.55, my + 0.75, z + mz))] + [V((a, b, z + mz)) for a, b in arc(0, my + 0.75, 1.55, 1.95, -25, -155, 5)] + [V((-1.55, my + 0.75, z + mz))], INK, normal=(0, 0, 1)); disc(p, 0, my - 0.6, 0.75, 0.45, ROSE, z + mz + 0.06, 6)
        out.append(p)
    return out


def climber(who):
    w = dict(coat=PARKA, mitt=INK, wide=1.0, size=1.0, up=0.0, who=who) | WHO[who]
    top = [torso(w), *head(who, w), *arm(w)] + ([arm(w, True)[1]] if who == 'hob' else []) + [pack(who, w), *scarf(who, w), *faces(who)]
    if w['up']:  # longer legs carry everything else higher
        u = V((0, w['up'], 0))
        for p in top: p.pivot = p.pivot + u; p.faces = [([q + u for q in f], a, t) for f, a, t in p.faces]
    parts = top + [*leg(w)]
    for p in parts: p.scale(w['size'])
    root = lambda n: n.split('.')[0]; more = {'torso': {'head', 'pack'}, 'head': {'torso'}, 'thigh': {'torso'}, 'upper_arm': {'torso'}, 'pack': {'torso'}}
    near = lambda n: {q.name for q in parts if root(q.name) in more.get(root(n), set()) | {root(n)}}
    write(who, parts, 6.0, near, flat={p.name for p in parts if p.name.startswith('face_')} | {'pack.lantern.glass'})


names = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else list(WHO)
for n in names: climber(n)
