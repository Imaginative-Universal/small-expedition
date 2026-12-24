"""Small modelling kit for Small Expedition: faceted solids in millimetres, baked shade, .sxm writer. Runs inside Blender (background)."""
import math, os, random, struct
from mathutils import Matrix, Vector
from mathutils.bvhtree import BVHTree

RED, BLUE, YELLOW, PLUM, PINE, ROSE, ROPE, STONE, SNOW, CANVAS, BRASS, INK, ICE, FELT, WOOD = range(15)
DARK = 0.35  # the rope's dark strand (art bible, section 2)
PARKA = 255
TAU = math.tau
V = Vector
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'app', 'src', 'main', 'assets', 'models')


def rot(x=0, y=0, z=0):
    return Matrix.Rotation(y, 4, 'Y') @ Matrix.Rotation(x, 4, 'X') @ Matrix.Rotation(z, 4, 'Z')


def at(x=0, y=0, z=0, rx=0, ry=0, rz=0, s=1):
    return Matrix.Translation((x, y, z)) @ rot(rx, ry, rz) @ Matrix.Scale(s, 4)


def ring(c, rx, rz, n, turn=0.5, u=(1, 0, 0), v=(0, 0, 1), sq=2.0):
    """n points round c in the plane of u and v; sq over 2 squares the ellipse off."""
    c, u, v = V(c), V(u), V(v)
    pts = []
    for i in range(n):
        a = TAU * (i + turn) / n
        ca, sa = math.cos(a), math.sin(a)
        k = (abs(ca) ** sq + abs(sa) ** sq) ** (-1 / sq)
        pts.append(c + u * (ca * k * rx) + v * (sa * k * rz))
    return pts


class Part:
    """Faces are kept in the model's frame; the pivot is taken off when the file is written."""

    def __init__(self, name, pivot=(0, 0, 0)):
        self.name, self.pivot, self.faces, self.m = name, V(pivot), [], Matrix()

    def face(self, pts, paint, tone=1.0, inside=None, normal=None):
        """3 or 4 points; turned to face away from [inside], or along [normal]."""
        pts = [V(p) for p in pts]
        q = pts if len(pts) == 4 else pts + [pts[2]]
        n = (q[2] - q[0]).cross(q[3] - q[1]) if len(pts) == 4 else (pts[1] - pts[0]).cross(pts[2] - pts[0])
        if n.length < 1e-7: return
        mid = sum(pts, V()) / len(pts)
        want = V(normal) if normal is not None else mid - V(inside) if inside is not None else n
        if n.dot(want) < 0: pts = [pts[0]] + pts[:0:-1]
        self.faces.append(([self.m @ p for p in pts], paint, tone))

    def poly(self, pts, paint, tone=1.0, inside=None, normal=None):
        """A convex outline as a fan of quads."""
        i = 1
        while i < len(pts) - 1:
            self.face([pts[0]] + list(pts[i:i + 3]), paint, tone, inside, normal); i += 2

    def loft(self, rings, paint, tone=1.0, caps=(True, True)):
        """Skins rings of equal count. paint and tone: one value, or one for each band."""
        paints = paint if isinstance(paint, (list, tuple)) else [paint] * (len(rings) - 1)
        tones = tone if isinstance(tone, (list, tuple)) else [tone] * (len(rings) - 1)
        mids = [sum(r, V()) / len(r) for r in rings]
        # One winding for the whole skin, chosen by the volume it encloses: a hollow in the surface must not flip its own faces.
        quads = [(k, [rings[k][i], rings[k][(i + 1) % len(rings[k])], rings[k + 1][(i + 1) % len(rings[k])], rings[k + 1][i]]) for k in range(len(rings) - 1) for i in range(len(rings[k]))]
        o = sum(mids, V()) / len(mids); size = 0.0
        for k, q in quads: size += (sum(q, V()) / 4 - (mids[k] + mids[k + 1]) / 2).dot((q[2] - q[0]).cross(q[3] - q[1])) + 0.5 * (sum(q, V()) / 4 - o).dot((q[2] - q[0]).cross(q[3] - q[1]))
        for k, q in quads: self.face(q if size > 0 else [q[0], q[3], q[2], q[1]], paints[k], tones[k])
        if caps[0]: self.poly(rings[0], paints[0], tones[0], normal=mids[0] - mids[1])
        if caps[1]: self.poly(rings[-1], paints[-1], tones[-1], normal=mids[-1] - mids[-2])

    def lathe(self, c, prof, n, paint, tone=1.0, caps=(True, True), turn=0.5, sq=2.0):
        """prof: (y, rx, rz[, dx, dz]) up the y axis from c."""
        c = V(c)
        self.loft([ring(c + V((p[3] if len(p) > 3 else 0, p[0], p[4] if len(p) > 4 else 0)), p[1], p[2], n, turn, sq=sq) for p in prof], paint, tone, caps)

    def tube(self, path, r, n, paint, tone=1.0, caps=(True, True), flat=1.0, up=None):
        path = [V(p) for p in path]
        rs = r if isinstance(r, (list, tuple)) else [r] * len(path)
        d = (path[1] - path[0]).normalized()
        ref = V(up) if up else (V((0, 0, 1)) if abs(d.z) < 0.9 else V((1, 0, 0)))
        rings = []
        for i, p in enumerate(path):
            d = (path[min(i + 1, len(path) - 1)] - path[max(i - 1, 0)]).normalized()
            u = d.cross(ref).normalized(); v = u.cross(d).normalized(); ref = v
            rings.append(ring(p, rs[i], rs[i] * flat, n, 0.5, u, v))
        self.loft(rings, paint, tone, caps)

    def hoop(self, c, rx, ry, r, n, m, paint, u=(1, 0, 0), v=(0, 1, 0), tone=1.0, wob=0.0, arc=1.0):
        """A closed ring of tube round c; paint may be a list that repeats along it."""
        c, u, v = V(c), V(u), V(v); w = u.cross(v).normalized(); rnd = random.Random(7)
        rings = []
        for i in range(n):
            a = TAU * i / n; o = u * math.cos(a) * rx + v * math.sin(a) * ry; e = o.normalized(); k = r * (1 + wob * (rnd.random() - 0.5))
            rings.append(ring(c + o, k, k, m, 0.5, e, w))
        for i in range(int(n * arc)):
            p = paint[i % len(paint)] if isinstance(paint, (list, tuple)) else paint
            self.loft([rings[i], rings[(i + 1) % n]], p, tone[i % len(tone)] if isinstance(tone, (list, tuple)) else tone, (False, False))

    def ball(self, c, r, n, m, paint, tone=1.0, turn=0.5):
        rx, ry, rz = r if isinstance(r, (list, tuple)) else (r, r, r)
        prof = []
        for k in range(m):
            a = math.radians(-66 + 132 * k / (m - 1)); prof.append((math.sin(a) * ry / math.sin(math.radians(66)), math.cos(a) * rx, math.cos(a) * rz))
        self.lathe(c, prof, n, paint, tone, turn=turn)

    def brick(self, c, h, bevel, paint, tone=1.0, top=1.0, m=None):
        """A box of half sizes h with its edges cut off; top narrows it upward."""
        keep = self.m; self.m = keep @ Matrix.Translation(c) @ (m or Matrix())
        x, y, z = h; b = bevel
        def oct(yy, ix, k):
            a, d, e = x * k - ix, z * k - ix, b
            return [V((a, yy, d - e)), V((a - e, yy, d)), V((-a + e, yy, d)), V((-a, yy, d - e)), V((-a, yy, -d + e)), V((-a + e, yy, -d)), V((a - e, yy, -d)), V((a, yy, -d + e))]
        self.loft([oct(-y, b, 1), oct(-y + b, 0, 1), oct(y - b, 0, top), oct(y, b, top)], paint, tone)
        self.m = keep

    def block(self, c, h, bevel, paint, tone=1.0, top=1.0, m=None):
        """A cheaper brick: only its upright edges are cut."""
        keep = self.m; self.m = keep @ Matrix.Translation(c) @ (m or Matrix()); x, y, z = h; b = bevel
        self.loft([[V((a * k, yy, d * k)) for a, d in ((x, z - b), (x - b, z), (-x + b, z), (-x, z - b), (-x, -z + b), (-x + b, -z), (x - b, -z), (x, -z + b))] for yy, k in ((-y, 1), (y, top))], paint, tone)
        self.m = keep

    def box(self, c, h, paint, tone=1.0, m=None):
        keep = self.m; self.m = keep @ Matrix.Translation(c) @ (m or Matrix())
        x, y, z = h
        self.loft([[V((x, s, z)), V((-x, s, z)), V((-x, s, -z)), V((x, s, -z))] for s in (-y, y)], paint, tone)
        self.m = keep

    def slab(self, outline, z0, z1, paint, tone=1.0):
        """A convex outline in x, y, thick from z0 to z1."""
        self.loft([[V((x, y, z)) for x, y in outline] for z in (z0, z1)], paint, tone)

    def sheet(self, pts, paint, tone=1.0, back=None, back_tone=0.8, thick=0.0):
        """A quad seen from both sides, the second side its own face."""
        pts = [V(p) for p in pts]; n = (pts[2] - pts[0]).cross(pts[3 if len(pts) == 4 else 1] - pts[1 if len(pts) == 4 else 0])
        if len(pts) == 3: n = (pts[1] - pts[0]).cross(pts[2] - pts[0])
        n.normalize()
        self.face(pts, paint, tone, normal=n)
        self.face([p - n * thick for p in pts], paint if back is None else back, back_tone, normal=-n)

    def scale(self, k):
        self.pivot *= k
        self.faces = [([p * k for p in f], a, t) for f, a, t in self.faces]


def _rays(n, count):
    """Even directions over the half sphere round n, denser near it."""
    t = n.orthogonal().normalized(); b = n.cross(t)
    for i in range(count):
        k = (i + 0.5) / count; r = math.sqrt(k); a = i * 2.399963
        yield (t * (r * math.cos(a)) + b * (r * math.sin(a)) + n * math.sqrt(1 - k)).normalized()


def _spots(pts):
    """Points on a face itself, near its corners and in its middle."""
    out = []
    for t in ((0, 1, 2), (0, 2, 3))[:len(pts) - 2]:
        a = [pts[i] for i in t]; mid = sum(a, V()) / 3; out += [mid] + [mid.lerp(q, 0.85) for q in a]
    return out


def write(name, parts, reach=8.0, shadow=None, flat=(), rays=64, cull=True):
    """Bakes shade (200 = plain) and writes <name>.sxm. shadow(part) lists the parts that may darken it (default: all).
    Parts in [flat] keep their tone alone (faces, flames)."""
    def tree(ps):
        vs, fs = [], []
        for p in ps:
            for f, _, _ in p.faces:  # split as the reader splits it: a bent quad is two triangles
                o = len(vs); vs += f; fs.append((o, o + 1, o + 2))
                if len(f) == 4: fs.append((o, o + 2, o + 3))
        return BVHTree.FromPolygons(vs, fs)
    solid = [p for p in parts if p.name not in flat]
    # What the same rigid piece hides for good is dropped: a face from which every direction soon meets the piece itself.
    dropped = 0; piece = lambda p: p.name.split('.')[0]
    if cull:
        full = {p.name: tree([q for q in solid if piece(q) == piece(p)]) for p in solid}; kept = {}
        for p in solid:
            keep = []
            for f in p.faces:
                pts = f[0]; n = ((pts[2] - pts[0]).cross(pts[-1] - pts[1])).normalized(); spots = _spots(pts)
                if any(full[p.name].ray_cast(o + n * 0.02, d, 1e4)[0] is None for o in spots for d in _rays(n, 40)): keep.append(f)
            dropped += len(p.faces) - len(keep); kept[p.name] = keep
        for p in solid: p.faces = kept[p.name]
    out = [b'SXM1', struct.pack('<i', len(parts))]; quads = verts = 0
    for p in parts:
        t = None if p.name in flat else tree([q for q in solid if q is p or shadow is None or q.name in shadow(p.name)])
        index, vs, fs = {}, [], []
        for pts, paint, tone in p.faces:
            n = ((pts[2] - pts[0]).cross(pts[3] - pts[1]) if len(pts) == 4 else (pts[1] - pts[0]).cross(pts[2] - pts[0])).normalized()
            k = 1.0
            if t is not None:
                mid = (_spots(pts)[0] if len(pts) == 3 else (pts[0] + pts[2]) / 2) + n * 0.03; dark = 0.0
                for d in _rays(n, rays):
                    hit = t.ray_cast(mid, d, reach)
                    if hit[0] is not None: dark += 1 - (hit[3] / reach) ** 0.6 * 0.6
                k = (1.0 - 0.62 * dark / rays) * (1.02 + 0.10 * n.y)
            ids = []
            for q in pts:
                key = (paint,) + tuple(round(c, 4) for c in q) + tuple(round(c, 3) for c in n)
                if key not in index:
                    index[key] = len(vs); w = (q - p.pivot) * 0.001; vs.append(struct.pack('<6f', w.x, w.y, w.z, n.x, n.y, n.z))
                ids.append(index[key])
            if len(ids) == 3: ids.append(ids[2])
            fs.append(struct.pack('<4H4B', *ids, paint, max(0, min(255, round(200 * k * tone))), 0, 0))
        assert len(vs) < 65536 and fs, (name, p.name)
        b = p.name.encode('ascii')
        out += [struct.pack('<i', len(b)), b, struct.pack('<3f', *(p.pivot * 0.001)), struct.pack('<i', len(vs)), *vs, struct.pack('<i', len(fs)), *fs]
        quads += len(fs); verts += len(vs)
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, name + '.sxm'), 'wb') as f: f.write(b''.join(out))
    print(f'sxm {name}: {len(parts)} parts, {quads} quads, {verts} vertices, {dropped} hidden faces dropped')
