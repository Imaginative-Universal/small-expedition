"""Reads .sxm files back (plain Python and numpy, no Blender), checks them and draws them.
python art/sxm.py climbers | props | <name>... : contact sheets into art/preview/"""
import math, os, struct, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__)); MODELS = os.path.join(HERE, '..', 'app', 'src', 'main', 'assets', 'models')
SRGB = [0xD62B1F, 0x1F6FC0, 0xFFC914, 0x8A4FB0, 0x1E9E5A, 0xF0629A, 0xFF7A00, 0x5E7487, 0xF8FAFB, 0xF0E2BF, 0xB58A2C, 0x152F4A, 0x9ED9E8, 0x8C9296, 0x9A5B34]
LIN = np.array([[(c >> s & 255) / 255 for s in (16, 8, 0)] for c in SRGB]) ** 2.2
SIX = ['ada', 'bram', 'cora', 'dot', 'evan', 'fitz', 'hob']


def load(name):
    b = open(os.path.join(MODELS, name + '.sxm'), 'rb').read(); o = 0
    def take(f):
        nonlocal o
        r = struct.unpack_from('<' + f, b, o); o += struct.calcsize('<' + f); return r
    assert take('4s')[0] == b'SXM1', name
    parts = {}
    for _ in range(take('i')[0]):
        n = take(f'{take("i")[0]}s')[0].decode('ascii'); pivot = np.array(take('3f')) * 1000
        nv = take('i')[0]; v = np.array(take(f'{nv * 6}f')).reshape(nv, 6); nf = take('i')[0]
        f = np.array([take('4H4B') for _ in range(nf)])
        assert f[:, :4].max() < nv and set(f[:, 4]) <= set(range(15)) | {255} and not f[:, 6:].any(), (name, n)
        p = v[:, :3] * 1000; q = p[f[:, :4]]; c = np.cross(q[:, 1] - q[:, 0], q[:, 2] - q[:, 0]); c2 = np.cross(q[:, 2] - q[:, 0], q[:, 3] - q[:, 0]); c = c + c2
        assert np.allclose(np.linalg.norm(v[:, 3:], axis=1), 1, atol=1e-3), (name, n, 'normals')
        bad = (np.einsum('ij,ij->i', c, v[f[:, 0], 3:]) <= 0).sum()
        assert bad == 0, (name, n, f'{bad} faces wound the wrong way')
        # Neighbours must run along their common edge in opposite directions, or one of them faces inward.
        seen, same = {}, 0; key = np.round(q, 3)
        for i in range(nf):
            ids = [tuple(key[i, a]) for a in range(4)]; ring = [a for j, a in enumerate(ids) if a != ids[j - 1]]
            for e in zip(ring, ring[1:] + ring[:1]): seen[e] = seen.get(e, 0) + 1
        same = sum(1 for e, k in seen.items() if k > 1 and e[::-1] not in seen)
        if same: print(f'  LOOK {name}.{n}: {same} edges whose two faces disagree')
        assert n not in parts, (name, n, 'twice'); parts[n] = (pivot, p, v[:, 3:], f)
    assert o == len(b), (name, 'bytes left over'); return parts


def turn(x=0, y=0, z=0):
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]]) @ np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])


def pose(parts, parka, face='open', joints=None):
    """All triangles of a model as (points, normals, colours), a climber's left limbs mirrored and its joints turned."""
    joints = joints or {}; out = []
    chain = {'head': 'torso', 'pack': 'torso', 'upper_arm': 'torso', 'forearm': 'upper_arm', 'shin': 'thigh', 'scarf1': 'torso', 'scarf2': 'scarf1', 'scarf3': 'scarf2'}
    def mat(n, right):
        """Rotation and offset that take the model frame to the posed frame."""
        base = 'head' if n.startswith('face_') else n.split('.')[0].removesuffix('_r')
        r, t = mat(chain[base], right) if base in chain else (np.eye(3), np.zeros(3))
        key = base + ('_r' if right and base in ('upper_arm', 'forearm', 'thigh', 'shin') else '')
        j = joints.get(key)
        if j is not None:
            pv = parts[base][0] * (np.array([-1, 1, 1]) if key.endswith('_r') else 1); q = turn(*j); t = t + r @ (pv - q @ pv); r = r @ q
        return r, t
    for n, (pivot, p, nor, f) in parts.items():
        if n.startswith('face_') and n != 'face_' + face: continue
        for right in ((False, True) if n in ('upper_arm', 'forearm', 'thigh', 'shin') else (n.endswith('_r'),)):
            if right and n + '_r' in parts: continue
            q, m, ff = p + pivot, nor, f
            if right and not n.endswith('_r'): k = np.array([-1, 1, 1]); q, m, ff = q * k, m * k, f[:, [3, 2, 1, 0, 4, 5, 6, 7]]
            r, t = mat(n, right); q = q @ r.T + t; m = m @ r.T
            col = np.array([LIN[parka if c == 255 else c] for c in ff[:, 4]]) * (ff[:, 5:6] / 200) ** 1.0
            for a in ((0, 1, 2), (0, 2, 3)): out.append((q[ff[:, a]], m[ff[:, 0]], col))
    return [np.concatenate(x) for x in zip(*out)]


def draw(img, z, tris, at, scale, yaw=0.0, pitch=0.12):
    """Paints into a float image (linear) with its depth, orthographic; at = pixel of the model's origin."""
    p, n, c = tris; r = turn(pitch) @ turn(0, yaw); q = p @ r.T; m = n @ r.T
    key = np.array([-0.45, 0.75, 0.55]); key /= np.linalg.norm(key)
    light = 0.50 + 0.12 * m[:, 1] + 0.62 * np.clip(m @ key, 0, None); c = c * light[:, None]
    X = at[0] + q[..., 0] * scale; Y = at[1] - q[..., 1] * scale; Z = q[..., 2]; h, w = z.shape
    d = (X[:, 1] - X[:, 0]) * (Y[:, 2] - Y[:, 0]) - (X[:, 2] - X[:, 0]) * (Y[:, 1] - Y[:, 0])
    for i in np.nonzero((m[:, 2] > 0) & (np.abs(d) > 1e-9))[0]:
        x0, x1 = max(int(X[i].min()), 0), min(int(X[i].max()) + 2, w); y0, y1 = max(int(Y[i].min()), 0), min(int(Y[i].max()) + 2, h)
        if x0 >= x1 or y0 >= y1: continue
        gx = np.arange(x0, x1) + 0.5 - X[i, 0]; gy = (np.arange(y0, y1) + 0.5 - Y[i, 0])[:, None]
        a = (gx * (Y[i, 2] - Y[i, 0]) - gy * (X[i, 2] - X[i, 0])) / d[i]; b = (gy * (X[i, 1] - X[i, 0]) - gx * (Y[i, 1] - Y[i, 0])) / d[i]
        zz = Z[i, 0] + a * (Z[i, 1] - Z[i, 0]) + b * (Z[i, 2] - Z[i, 0]); old = z[y0:y1, x0:x1]
        ok = (a >= -1e-6) & (b >= -1e-6) & (a + b <= 1 + 1e-6) & (zz > old); old[ok] = zz[ok]; img[y0:y1, x0:x1][ok] = c[i]


class Sheet:
    def __init__(self, w, h, ss=3): self.w, self.h, self.ss = w, h, ss; self.img = np.ones((h * ss, w * ss, 3)) * np.array([0.30, 0.285, 0.265]); self.z = np.full((h * ss, w * ss), -1e9); self.words = []
    def put(self, tris, x, y, px_per_mm, yaw=0.0, pitch=0.12): draw(self.img, self.z, tris, (x * self.ss, y * self.ss), px_per_mm * self.ss, yaw, pitch); self.z[:] = -1e9
    def say(self, x, y, s): self.words.append((x, y, s))
    def save(self, name):
        s = self.ss; a = self.img.reshape(self.h, s, self.w, s, 3).mean((1, 3)); im = Image.fromarray((np.clip(a, 0, 1) ** (1 / 2.2) * 255).astype(np.uint8)); d = ImageDraw.Draw(im)
        for x, y, t in self.words: d.text((x, y), t, fill=(20, 24, 30), font=ImageFont.truetype('arial.ttf', 15))
        os.makedirs(os.path.join(HERE, 'preview'), exist_ok=True); out = os.path.join(HERE, 'preview', name + '.png'); im.save(out); print(out)


WALK = dict(torso=(0.12, 0.12, 0), upper_arm=(0.7, 0, 0.1), upper_arm_r=(-0.6, 0, -0.1), forearm=(-0.6, 0, 0), forearm_r=(-0.7, 0, 0), thigh=(-0.6, 0, 0), shin=(0.35, 0, 0), thigh_r=(0.5, 0, 0), shin_r=(0.6, 0, 0), scarf1=(0.3, 0, 0.2))
WAVE = dict(torso=(0, 0, 0.08), head=(-0.15, 0, -0.12), upper_arm=(0.1, 0, 0), upper_arm_r=(0, 0, -2.3), forearm_r=(0, 0, -0.35), forearm=(-0.7, 0, -0.4))
CHEER = dict(head=(-0.28, 0, 0), upper_arm=(0, 0, 2.45), upper_arm_r=(0, 0, -2.45), forearm=(0, 0, 0.2), forearm_r=(0, 0, -0.2), thigh=(-0.2, 0, 0.12), thigh_r=(0.1, 0, -0.12))
FEAR = dict(torso=(0.45, 0, 0), head=(-0.5, 0.25, 0), upper_arm=(-1.2, 0, 0), upper_arm_r=(-1.0, 0, 0), forearm=(-0.6, 0, 0), forearm_r=(-0.5, 0, 0), thigh=(-1.0, 0, 0.05), shin=(1.0, 0, 0), thigh_r=(-0.7, 0, -0.05), shin_r=(1.2, 0, 0))


def climbers(names, out):
    s = Sheet(200 * len(names) + 20, 1700)
    for i, n in enumerate(names):
        m = load(n); x = 110 + 200 * i; k = SIX.index(n); k = 13 if k == 6 else k
        q = sum(len(p[3]) for a, p in m.items() if not a.startswith('face_') or a == 'face_open') + sum(len(m[a][3]) for a in ('upper_arm', 'forearm', 'thigh', 'shin') if a + '_r' not in m)
        s.say(x - 60, 6, f'{n}: {q} quads drawn')
        s.put(pose(m, k), x, 225, 5.0, 0.0); s.put(pose(m, k), x, 445, 5.0, -0.65); s.put(pose(m, k), x, 665, 5.0, math.pi - 0.35)
        s.put(pose(m, k, 'joy', CHEER), x, 905, 4.8, 0.2); s.put(pose(m, k, 'fright', FEAR), x, 1100, 4.8, 0.6); s.put(pose(m, k, 'effort', WALK), x, 1295, 4.8, 0.75)
        for j, (f, pz, yaw) in enumerate((('open', {}, 0.0), ('joy', WAVE, 0.25), ('open', WALK, math.pi * 0.8))): s.put(pose(m, k, f, pz), x - 60 + 60 * j, 1400, 2.0, yaw, 0.25)
        for j, (pz, yaw) in enumerate((({}, math.pi), (WALK, math.pi + 0.5), (CHEER, math.pi - 0.3))): # the outline test: black, from behind, 60 pixels
            p, nn, c = pose(m, k, 'open', pz); s.put((p, nn, c * 0), x - 60 + 60 * j, 1500, 2.0, yaw, 0.1)
        for j, f in enumerate(('open', 'blink', 'worry', 'joy', 'fright', 'effort')): s.put(pose({a: b for a, b in m.items() if a.startswith(('head', 'face_'))}, k, f), x - 64 + 64 * (j % 3), 1625 + 75 * (j // 3), 3.4, 0.0, 0.0)
    s.save(out)


def props(names, out, cols=4, cell=370):
    rows = -(-len(names) // cols); s = Sheet(cols * cell, rows * cell)
    for i, n in enumerate(names):
        m = load(n); t = pose(m, 0); lo, hi = t[0].min((0, 1)), t[0].max((0, 1)); yaw = -0.6; r = turn(0.35) @ turn(0, yaw); q = t[0].reshape(-1, 3) @ r.T
        k = (cell - 90) / max(np.ptp(q[:, 0]), np.ptp(q[:, 1])); x = (i % cols) * cell + cell / 2 - (q[:, 0].max() + q[:, 0].min()) / 2 * k; y = (i // cols) * cell + cell / 2 + 10 + (q[:, 1].max() + q[:, 1].min()) / 2 * k
        s.put(t, x, y, k, yaw, 0.35); k2 = 70 / max(hi - lo); s.put(t, (i % cols) * cell + 45, (i // cols + 1) * cell - 14, k2, 0.0, 0.1); s.put(t, (i % cols + 1) * cell - 45, (i // cols + 1) * cell - 14, k2, 2.6, 0.3); d = hi - lo; s.say((i % cols) * cell + 6, (i // cols) * cell + 5, f'{n}  {d[0]:.0f} x {d[1]:.0f} x {d[2]:.0f} mm, {sum(len(p[3]) for p in m.values())} q')
    s.save(out)


if __name__ == '__main__':
    a = sys.argv[1:] or ['climbers', 'props']; have = [f[:-4] for f in sorted(os.listdir(MODELS)) if f.endswith('.sxm')]
    if 'climbers' in a: climbers([n for n in SIX if n in have], 'climbers')
    if 'hand' in a:
        s = Sheet(1200, 520); m = load('hand_wood'); t = pose(m, 0); s.put(t, 200, 300, 2.0, 0, 1.45); s.put(t, 560, 330, 2.0, -0.5, 0.6)
        crowd = [t]
        for i, n in enumerate(SIX): c = pose(load(n), 13 if i == 6 else i); crowd.append((c[0] + np.array([-24 + 24 * (i % 3) + (24 if i > 5 else 0), 0, (-16, 8, 30)[i // 3]]), c[1], c[2]))
        s.put([np.concatenate(x) for x in zip(*crowd)], 960, 330, 2.0, 0.35, 0.45)
        s.save('hand')
    if 'props' in a: props([n for n in have if n not in SIX], 'props')
    rest = [n for n in a if n not in ('climbers', 'props', 'hand')]
    if rest: (climbers if rest[0] in SIX else props)(rest, '_'.join(rest)[:60])
