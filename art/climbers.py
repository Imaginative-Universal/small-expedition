"""The seven climbers. blender -b --factory-startup -P art/climbers.py [-- ada bram ...]"""
import math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from kit import *

HIP, KNEE, SHOULDER, ELBOW, WRIST = V((2.4, 7.6, 0)), V((2.5, 4.4, 0.3)), V((4.3, 14.3, 0)), V((6.0, 11.1, -0.2)), V((6.5, 8.3, 0.8))
NECK = V((0, 16.2, 0.2)); HEAD = V((0, 21.0, 0)); FRONT = 5.2  # the face is flat, at this z
EYE_X, EYE_Y, MOUTH_Y = 2.05, 21.3, 18.55

WHO = {
    # coat, mitts, scarf, second scarf colour, hair, trousers, breadth of the body, size of the pack
    'ada':  dict(mitt=INK, scarf=CANVAS, band=RED, hair=BRASS, legs=STONE, wide=1.0, pack=1.0),
    'bram': dict(mitt=INK, scarf=ROPE, band=ROPE, hair=BRASS, legs=STONE, wide=1.14, pack=1.5),
    'cora': dict(mitt=BLUE, scarf=BLUE, band=SNOW, hair=INK, legs=STONE, wide=0.98, pack=0.92),
    'dot':  dict(mitt=YELLOW, scarf=YELLOW, band=YELLOW, hair=ROPE, legs=INK, wide=1.02, pack=0.9),
    'evan': dict(mitt=INK, scarf=YELLOW, band=SNOW, hair=INK, legs=STONE, wide=0.9, pack=0.95),
    'fitz': dict(mitt=INK, scarf=SNOW, band=BLUE, hair=INK, legs=STONE, wide=1.0, pack=1.0),
    'hob':  dict(coat=STONE, mitt=RED, scarf=RED, band=SNOW, hair=BRASS, legs=INK, wide=1.03, pack=0.85),
}


def torso(w):
    p = Part('torso', (0, 7.6, 0)); c = w.get('coat', PARKA); k = w['wide']
    p.lathe((0, 0, 0), [(5.9, 4.9 * k, 4.2 * k), (6.2, 5.6 * k, 4.8 * k), (7.0, 5.6 * k, 4.8 * k), (9.6, 4.8 * k, 4.15 * k), (10.5, 4.8 * k, 4.15 * k),
                        (13.6, 4.6 * k, 3.9 * k), (15.4, 3.6 * k, 3.1 * k), (16.4, 2.6, 2.5)], 10, [INK, SNOW, c, INK, c, c, c], [1, 1, 1, 1, 1, 1, 1], turn=0.0)
    z = 4.15 * k
    p.box((0, 10.05, z - 0.02), (0.8, 0.62, 0.32), BRASS, 1.15)
    for y in (12.0, 13.9): p.box((0, y, (3.95 if y < 13 else 3.65) * k + 0.02), (0.75, 0.32, 0.3), BRASS, 1.1)
    for s in (-1, 1):  # the pack's straps
        pts = [(s * 2.75 * k, 15.75, 0.6), (s * 3.05 * k, 13.9, 3.45 * k), (s * 3.95 * k, 10.7, 3.0 * k)]
        p.tube(pts, 0.62, 4, CANVAS, 0.95, flat=0.5)
    p.hoop((0, 16.0, 0.25), 3.3, 3.15, 1.12, 9, 4, w['scarf'], v=(0, 0, 1), wob=0.25)
    return p


def arm(w, right=False):
    c = w.get('coat', PARKA); f = V((-1, 1, 1)) if right else V((1, 1, 1)); m = lambda v: V((v.x * f.x, v.y, v.z))
    up = Part('upper_arm', m(SHOULDER)); lo = Part('forearm' + ('_r' if right else ''), m(ELBOW)); s, e, h = m(SHOULDER), m(ELBOW), m(WRIST)
    d = (e - s).normalized()
    up.tube([s - d * 1.5, s - d * 0.5, e, e + d * 0.6], [1.1, 2.05, 1.75, 1.0], 6, c, caps=(True, False))
    d = (h - e).normalized()
    lo.tube([e - d * 0.9, e, h], [1.0, 1.78, 1.72], 6, c, caps=(False, False))
    if right:  # Hob's bare hand
        lo.tube([h - d * 0.2, h + d * 0.7], 1.75, 6, c, 0.8)
        lo.tube([h, h + d * 1.6, h + d * 2.9], [1.05, 1.35, 0.85], 6, CANVAS); lo.tube([h + d * 1.0 + V((0.6, 0, 0.7)), h + d * 2.0 + V((1.2, 0, 1.3))], [0.6, 0.45], 5, CANVAS)
    else:
        lo.tube([h - d * 0.3, h + d * 0.8], 2.1, 6, SNOW)
        a = h + d * 0.6
        lo.tube([a, a + d * 1.2, a + d * 2.7, a + d * 3.5], [1.45, 2.0, 1.8, 0.95], 6, w['mitt'], caps=(False, True))
        lo.tube([a + d * 0.8 + V((-0.8, 0, 1.0)), a + d * 2.2 + V((-1.4, 0, 2.2))], [0.9, 0.7], 4, w['mitt'], caps=(False, True))
    return up, lo


def leg(w):
    th = Part('thigh', HIP); sh = Part('shin', KNEE); c = w['legs']; k = 1 + (w['wide'] - 1) * 0.6
    th.tube([HIP + V((0, 1.0, 0)), HIP, KNEE, KNEE - V((0, 0.6, 0))], [1.3 * k, 2.15 * k, 1.85 * k, 1.1], 6, c, caps=(False, False))
    sh.tube([KNEE + V((0, 0.7, 0)), KNEE, V((2.5, 2.6, 0))], [1.0, 1.8 * k, 1.75 * k], 6, c, caps=(False, False))
    sh.lathe((2.5, 0, 0), [(2.2, 2.0, 2.0), (3.1, 2.15, 2.15)], 6, SNOW)
    sh.block((2.55, 0.4, 0.75), (1.95, 0.4, 2.95), 0.7, INK, 0.72)
    sh.block((2.55, 1.6, 0.6), (1.8, 0.85, 2.75), 0.85, INK, 1.25, top=0.78)
    return th, sh


def pack(w):
    k = w['pack']; p = Part('pack', (0, 12.0, -3.8)); g = 0.6 + 0.4 * k
    h = 3.7 * k; z = -4.0 - 2.0 * k; y = 8.2 + h - (k - 1) * 1.0
    p.block((0, y, z), (3.6 * g, h, 2.1 * k), 0.75, INK, 1.2, top=0.92)
    p.block((0, y + h - 0.2, z - 0.15), (3.8 * g, 1.15, 2.35 * k), 0.6, CANVAS, top=0.9)
    for s in (-1, 1): p.box((s * 1.7 * g, y + h - 1.7, z - 2.2 * k - 0.1), (0.42, 1.5, 0.25), BRASS)
    p.box((0, y - h * 0.45, z - 2.2 * k), (2.3 * g, h * 0.42, 0.75), INK, 1.0)
    top = y + h + 0.9
    if k > 1.2:  # Bram carries the kitchen and everybody's blankets
        p.tube([(-6.2, top + 1.9, z), (-5.8, top + 1.9, z), (5.8, top + 1.9, z), (6.2, top + 1.9, z)], [1.6, 2.5, 2.5, 1.6], 8, [CANVAS, RED, CANVAS])
        for s in (-1, 1): p.tube([(s * 3.1 - 0.4, top + 1.9, z), (s * 3.1 + 0.4, top + 1.9, z)], 2.68, 8, INK)
        p.m = at(5.9, 9.6, z, rz=-0.12); p.tube([(-0.4, 0, 0), (0.5, 0, 0)], [2.5, 2.9], 9, BRASS, 1.1); p.tube([(0, 2.5, 0), (0, 5.4, 0)], 0.42, 4, INK); p.m = Matrix()
    else:
        p.tube([(-4.1, 7.7, z + 0.2), (-3.7, 7.7, z + 0.2), (3.7, 7.7, z + 0.2), (4.1, 7.7, z + 0.2)], [1.0, 1.65, 1.65, 1.0], 6, [CANVAS, SNOW if w['scarf'] != SNOW else CANVAS, CANVAS])
    return p


def scarf(w, long):
    a = V((1.9, 15.5, 3.4)); d = V((0.32, -1, 0.22)).normalized(); n = 5.0 if long else 2.7; b = 1.55 if long else 1.3
    parts = []; side = V((1, 0.25, -0.2)).normalized()
    for i in range(3):
        q = Part(f'scarf{i + 1}', a); e = a + d * n; k = b * (1 + 0.1 * i)
        q.tube([a - d * 0.25, a + d * n * 0.5, e], [b * (1 + 0.1 * max(i - 1, 0)), k, k], 4, [w['scarf'], w['band'] if (i == 2 or long) else w['scarf']], flat=0.36, up=d.cross(side))
        if i == 2:
            for s in (-0.8, 0, 0.8): q.box(e + side * s + d * 0.5, (0.27, 0.6, 0.22), w['scarf'], 0.9)
        parts.append(q); a = e; d = (d + V((-0.10, 0, -0.10 if not long else -0.03))).normalized()
    return parts


def skull(p, side, hair_from=0.0):
    """Head as a barrel along z: a flat face in front, [side] coloured behind the cheeks."""
    y = HEAD.y
    rings = [ring((0, y + dy, z), rx, ry, 12, 0.5, (1, 0, 0), (0, 1, 0), 2.35) for z, rx, ry, dy in
             ((-4.7, 3.2, 3.2, 0.3), (-0.8, 5.75, 5.3, 0), (2.6, 5.7, 5.2, -0.1), (FRONT, 4.55, 4.1, -0.2))]
    p.loft(rings, [side, side, CANVAS], [1, 1, 1.0], (True, True))
    p.box((0, 19.95, FRONT + 0.3), (0.68, 0.62, 0.6), CANVAS, 0.88)


def fringe(p, paint, y=24.2, k=1.0):
    for x, h, t in ((-2.7, 1.2, 0.35), (-0.9, 1.6, 0.12), (1.0, 1.35, -0.15), (2.7, 1.0, -0.4)):
        p.box((x * k, y, FRONT - 0.35), (1.15 * k, h, 0.7), paint, m=rot(z=t))


def cap(p, prof, paint, n=12, tilt=0.0, sq=2.2):
    """A hat round the crown; prof as in lathe, heights from the head's middle."""
    p.m = Matrix.Translation(HEAD) @ rot(x=tilt); p.lathe((0, 0, -0.1), prof, n, paint, sq=sq); p.m = Matrix()


def head(who, w):
    p = Part('head', NECK); c = w.get('coat', PARKA); hair = w['hair']; more = []; y = HEAD.y
    if who == 'ada':  # hood up, a fur edge, its tip behind
        rings = [ring((0, y + dy, z), rx, ry, 12, 0.5, (1, 0, 0), (0, 1, 0), 2.2) for z, rx, ry, dy in
                 ((-8.0, 0.9, 0.9, 3.6), (-6.2, 3.3, 3.2, 1.9), (-3.8, 5.6, 5.4, 0.9), (0.0, 6.7, 6.4, 0.5), (2.8, 6.6, 6.3, 0.3), (3.2, 5.6, 5.3, 0.1))]
        p.loft(rings, c); skull(p, hair)
        p.hoop((0, y + 0.25, 3.4), 6.0, 5.75, 1.25, 12, 4, SNOW, wob=0.5); fringe(p, hair, 24.3, 0.85)
    elif who == 'bram':  # a beard to the chest, a wool cap
        skull(p, CANVAS)
        cap(p, [(1.6, 6.0, 5.6), (1.9, 6.55, 6.1), (3.5, 6.55, 6.1), (3.8, 5.9, 5.5), (5.9, 5.4, 5.0), (7.0, 3.6, 3.4), (7.2, 1.2, 1.1)], [INK, INK, INK, PARKA, PARKA, PARKA], tilt=-0.12)
        for x, yy, h, t in ((-4.7, 19.2, 2.7, 0.18), (4.7, 19.2, 2.7, -0.18), (-3.0, 17.0, 2.7, 0.14), (3.0, 17.0, 2.7, -0.14), (-1.05, 15.9, 2.35, 0.05), (1.05, 15.9, 2.35, -0.05)):
            p.block((x, yy, FRONT - 0.2 - abs(x) * 0.18), (1.4, h, 1.35), 0.45, hair, 1.0 + 0.06 * (abs(x) > 2), m=rot(x=0.12, z=t))
        for s in (-1, 1): p.box((s * 1.45, 19.5, FRONT + 0.55), (1.45, 0.5, 0.5), hair, 1.12, m=rot(z=-s * 0.22))
        for s in (-1, 1): p.box((s * EYE_X, 23.0, FRONT + 0.25), (1.2, 0.36, 0.35), hair, 1.0, m=rot(z=-s * 0.12))
    elif who == 'cora':  # a bobble hat and two plaits
        skull(p, hair); fringe(p, hair, 23.7, 0.95)
        cap(p, [(1.9, 6.0, 5.7), (2.2, 6.6, 6.2), (3.9, 6.6, 6.2), (4.2, 5.9, 5.6), (5.5, 5.4, 5.1), (6.7, 4.4, 4.2), (7.9, 2.3, 2.2)], [SNOW, SNOW, SNOW, BLUE, SNOW, BLUE], tilt=-0.16)
        for s in (-1, 1):
            a = V((s * 5.5, 19.2, 0.9))
            for i, r in enumerate((1.35, 1.25, 1.1)): p.ball(a + V((s * 0.25 * i, -2.0 * i, 0.5 * i)), (r, 1.25, r), 6, 3, hair, 1.25 - 0.1 * (i % 2))
            p.ball(a + V((s * 0.7, -5.6, 1.4)), (0.8, 0.75, 0.8), 5, 2, RED)
        b = Part('head.bobble', (0, 28.4, -1.4)); b.ball((0, 30.2, -1.7), 2.7, 8, 4, SNOW); more.append(b)
    elif who == 'dot':  # a trapper's cap, fur flaps, goggles too big for her
        skull(p, hair); fringe(p, hair, 23.9, 0.9)
        cap(p, [(2.0, 6.0, 5.7), (2.4, 6.5, 6.1), (5.2, 6.0, 5.6), (7.0, 4.4, 4.1), (7.8, 2.0, 1.9)], [c, c, c, c], tilt=-0.1)
        for s in (-1, 1):
            p.block((s * 6.0, 19.9, -0.3), (1.0, 3.3, 2.5), 0.6, SNOW, m=rot(z=s * 0.10)); p.box((s * 6.75, 20.3, -0.3), (0.55, 2.8, 1.8), c, 0.9, m=rot(z=s * 0.10))
        p.block((0, 25.3, 4.7), (4.3, 1.4, 0.9), 0.6, SNOW, m=rot(x=-0.35))
        g = Part('head.goggles', (0, 25.6, 5.2))
        for s in (-1, 1):
            g.m = at(s * 2.75, 25.9, 5.5, rx=-math.pi / 2 + 1.0 + 0.2 + math.pi / 2 - 1.55, ry=s * 0.12)
            g.loft([ring((0, 0, z), r, r, 9, 0.5, (1, 0, 0), (0, 1, 0)) for z, r in ((-0.6, 2.1), (0.5, 2.55), (1.25, 2.45), (1.25, 1.85))], INK, 1.15, (True, False))
            g.poly(ring((0, 0, 1.15), 1.9, 1.9, 9, 0.5, (1, 0, 0), (0, 1, 0)), YELLOW, 1.15, normal=(0, 0, 1))
            g.poly([V((-1.0, 0.1, 1.2)), V((-0.35, 1.2, 1.2)), V((0.15, 1.2, 1.2)), V((-0.5, 0.1, 1.2))], SNOW, 1.2, normal=(0, 0, 1))
            g.m = Matrix(); g.tube([(s * 4.6, 25.8, 4.9), (s * 6.5, 25.4, 1.2), (s * 5.7, 25.0, -3.4)], 0.6, 4, INK, flat=0.6)
        more.append(g)
    elif who == 'evan':  # lanky; a tall pointed cap that hangs over
        skull(p, hair); fringe(p, hair, 23.8, 0.95)
        cap(p, [(1.8, 5.95, 5.6), (2.1, 6.4, 6.0), (3.7, 6.4, 6.0), (4.0, 5.7, 5.4), (6.3, 4.7, 4.5, 0.2, -0.5), (8.3, 3.2, 3.1, 0.9, -1.5), (9.2, 1.9, 1.9, 2.6, -2.5), (8.4, 1.1, 1.1, 4.4, -3.1)], [YELLOW, YELLOW, YELLOW, CANVAS, YELLOW, CANVAS, CANVAS], tilt=-0.12)
        p.ball((5.4, 28.6, -2.9), 1.25, 6, 3, YELLOW)
    elif who == 'fitz':  # a felt hat with a feather, a proud moustache
        skull(p, hair)
        p.m = Matrix.Translation(HEAD) @ rot(x=-0.10, z=0.07)
        p.lathe((0, 0, -0.2), [(2.9, 6.3, 6.0), (3.2, 8.7, 8.3), (3.8, 8.9, 8.5), (3.9, 5.7, 5.4), (5.2, 5.5, 5.2), (8.0, 4.7, 4.1), (8.7, 3.6, 2.6)], 12, [STONE, STONE, STONE, BLUE, STONE, STONE], [0.85, 1.1, 1.15, 1, 1.1, 1.1])
        p.m = p.m @ at(5.4, 4.6, 0.6, rz=-0.32, rx=-0.25); p.slab([(-0.5, 0), (0.5, 0), (1.15, 3.6), (0.2, 7.4), (-0.75, 3.6)], -0.25, 0.25, SNOW); p.m = Matrix()
        for s in (-1, 1):
            p.tube([(s * 0.1, 19.35, FRONT + 0.5), (s * 1.6, 19.1, FRONT + 0.75), (s * 3.1, 19.45, FRONT + 0.35), (s * 4.0, 20.5, FRONT + 0.05)], [0.62, 0.8, 0.55, 0.22], 5, hair)
    else:  # Hob: no hat, a swept forelock, sideburns
        skull(p, hair)
        for x, yy, z, hx, h, t in ((-3.4, 25.6, 2.2, 1.9, 1.7, 0.5), (-1.2, 26.7, 2.7, 1.9, 1.9, 0.25), (1.2, 27.4, 2.6, 1.9, 2.1, -0.15), (3.3, 26.8, 2.1, 1.7, 2.3, -0.55), (0.0, 26.0, -1.4, 4.6, 1.5, 0.0)):
            p.block((x, yy, z), (hx, h, 2.6 if yy != 26.0 else 3.0), 0.7, hair, 1.0 + 0.05 * (x > 0), m=rot(x=-0.25, z=t))
        p.tube([(3.0, 27.6, 3.0), (4.7, 29.2, 3.6), (6.4, 28.9, 3.9)], [1.6, 1.1, 0.35], 6, hair, 1.1)
        for s in (-1, 1): p.box((s * 5.35, 20.8, 2.9), (0.6, 1.9, 0.9), hair)
        for s in (-1, 1): p.box((s * EYE_X, 23.3, FRONT + 0.2), (1.1, 0.33, 0.3), hair, 0.9, m=rot(z=s * 0.16))
    return [p] + more


def extras(who, w):
    if who == 'ada':  # the axe stands on the pack, its head over her shoulder
        p = Part('pack.axe', (-2.6, 12.0, -7.4)); a, b = V((-1.0, 6.2, -8.7)), V((-6.3, 27.0, -7.6)); d = (b - a).normalized(); s = V((d.y, -d.x, 0)).normalized()
        p.tube([a, b], 0.62, 5, CANVAS, 0.8); p.tube([a - d * 1.6, a], [0.15, 0.6], 5, BRASS)
        p.tube([b - s * 0.2 - d * 0.2, b + s * 2.2 - d * 0.3, b + s * 4.6 - d * 1.5], [1.0, 0.85, 0.15], 4, STONE, 1.25, flat=0.6)
        p.tube([b, b - s * 2.0], [0.95, 0.75], 4, STONE, 1.25, flat=0.6); p.box(b - s * 2.4, (0.45, 1.3, 0.75), STONE, 1.25, m=rot(z=math.atan2(-d.x, d.y)))
        return [p]
    if who == 'fitz':
        p = Part('pack.lantern', (5.2, 13.6, -5.6)); c = V((6.1, 9.0, -5.6))
        p.tube([(3.4, 14.2, -5.6), (6.1, 14.4, -5.6), c + V((0, 4.0, 0))], 0.35, 4, INK)
        p.lathe(c, [(-2.6, 1.9, 1.9), (-1.7, 1.9, 1.9)], 7, BRASS); p.lathe(c, [(1.5, 2.1, 2.1), (2.9, 0.9, 0.9), (3.7, 0.5, 0.5)], 7, BRASS, 1.1)
        for i in range(4): a = TAU * (i + 0.5) / 4; p.tube([c + V((math.cos(a) * 1.65, -1.8, math.sin(a) * 1.65)), c + V((math.cos(a) * 1.65, 1.6, math.sin(a) * 1.65))], 0.22, 3, BRASS)
        g = Part('pack.lantern.glass', c); g.lathe(c, [(-1.7, 1.25, 1.25), (0, 1.5, 1.5), (1.5, 1.1, 1.1)], 7, YELLOW, 1.27)
        return [p, g]
    if who == 'hob':  # one whole ski and half of the other
        p = Part('pack.ski', (0, 12.0, -6.6))
        for x, top, t in ((-3.2, 33.0, 0.36), (2.6, 21.5, -0.42)):
            p.m = at(x, 12, -8.6 - (0.9 if top > 30 else 0), rz=t)
            if top > 30:
                p.tube([(0, -8, 0), (0, 16.5, 0), (0, 19.2, 0.7), (0, 21.0, 2.0)], [1.25, 1.25, 1.1, 0.35], 4, [CANVAS, RED, RED], flat=0.4, up=(0, 0, 1))
            else:
                p.box((0, 0.5, 0), (0.95, 8.5, 0.35), CANVAS)
                for sx, h in ((-0.62, 1.5), (0.0, 2.6), (0.62, 0.9)): p.tube([(sx, 8.8, 0), (sx * 1.3, 9.0 + h, 0.1)], [0.42, 0.06], 3, BRASS)
            p.box((0, 1.0, 0), (1.5, 0.45, 0.6), INK)
        p.m = Matrix(); return [p]
    return []


def disc(p, x, y, rx, ry, paint, z, n=8, tone=1.0):
    p.poly(ring((x, y, z), rx, ry, n, 0.5, (1, 0, 0), (0, 1, 0)), paint, tone, normal=(0, 0, 1))


def stroke(p, pts, w, z, paint=INK):
    pts = [V((x, y, z)) for x, y in pts]
    off = []
    for i in range(len(pts)):
        d = (pts[min(i + 1, len(pts) - 1)] - pts[max(i - 1, 0)]).normalized(); k = 0.6 if i in (0, len(pts) - 1) else 1.0; off.append(V((-d.y, d.x, 0)) * w * k)
    for i in range(len(pts) - 1): p.face([pts[i] - off[i], pts[i + 1] - off[i + 1], pts[i + 1] + off[i + 1], pts[i] + off[i]], paint, normal=(0, 0, 1))


def arc(cx, cy, rx, ry, a0, a1, n=4):
    return [(cx + rx * math.cos(math.radians(a0 + (a1 - a0) * i / n)), cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + 1)]


def faces(who):
    z = FRONT + 0.13; my = MOUTH_Y - (0.55 if who == 'fitz' else 0.15 if who == 'bram' else 0); out = []
    mz = 1.25 if who == 'bram' else 0  # his mouth lies on the beard
    for name in ('open', 'blink', 'worry', 'joy'):
        p = Part('face_' + name, NECK)
        for s in (-1, 1):
            x = s * EYE_X
            if name != 'worry': disc(p, s * 3.45, 19.55, 0.95, 0.68, ROSE, z - 0.05, 6)
            if name == 'open': disc(p, x, EYE_Y, 0.98, 1.4, INK, z); disc(p, x + 0.32, EYE_Y + 0.5, 0.36, 0.42, SNOW, z + 0.06, 5, 1.25)
            elif name == 'blink': stroke(p, arc(x, EYE_Y + 0.5, 1.15, 0.85, 200, 340), 0.26, z)
            elif name == 'worry':
                disc(p, x, EYE_Y, 1.35, 1.6, SNOW, z, 8, 1.15); disc(p, x * 0.93, EYE_Y - 0.1, 0.62, 0.8, INK, z + 0.06, 7)
                stroke(p, [(x - s * 1.25, EYE_Y + 2.45), (x, EYE_Y + 2.1), (x + s * 1.35, EYE_Y + 1.35)], 0.3, z + (0.45 if who in ('bram', 'hob') else 0.1))
            else: stroke(p, arc(x, EYE_Y - 0.45, 1.25, 1.35, 15, 165), 0.32, z)
        if name in ('open', 'blink'): stroke(p, arc(0, my + 0.75, 1.35, 1.0, 205, 335), 0.24, z + mz)
        elif name == 'worry': disc(p, 0, my - 0.1, 0.8, 0.95, INK, z + mz, 7)
        else:
            pts = [V((1.75, my + 0.75, z + mz))] + [V((a, b, z + mz)) for a, b in arc(0, my + 0.75, 1.75, 2.0, -25, -155, 5)] + [V((-1.75, my + 0.75, z + mz))]
            p.poly(pts, INK, normal=(0, 0, 1)); disc(p, 0, my - 0.62, 0.85, 0.5, ROSE, z + mz + 0.06, 6)
        out.append(p)
    return out


def climber(who):
    w = WHO[who]; up, lo = arm(w); th, sh = leg(w)
    parts = [torso(w), *head(who, w), up, lo]
    if who == 'hob': parts.append(arm(w, True)[1])
    parts += [th, sh, pack(w), *scarf(w, who == 'evan'), *extras(who, w), *faces(who)]
    if who == 'dot':
        for p in parts: p.scale(0.85)
    body = {'torso', 'pack'}
    near = lambda n: {'torso': {'head', 'pack'}, 'head': {'torso'}, 'thigh': {'torso'}, 'upper_arm': {'torso'}, 'pack': {'torso'}}.get(n.split('.')[0], set()) | ({n.split('.')[0]} | {q.name for q in parts if q.name.startswith(n.split('.')[0] + '.')})
    write(who, parts, 6.0, near, flat={p.name for p in parts if p.name.startswith('face_')} | {'pack.lantern.glass'})


names = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else list(WHO)
for n in names: climber(n)
