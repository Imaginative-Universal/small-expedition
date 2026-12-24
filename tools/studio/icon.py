"""Draws the launcher icon in the game's own palette (design/gdd/rope-and-party.md, Visual/Audio Requirements).
   python tools/studio/icon.py        writes app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png (1024 x 1024)
Everything that matters is inside the middle circle, since a launcher may crop the corners off."""
import math
from pathlib import Path
from PIL import Image, ImageDraw, ImageFilter

S = 4  # drawn four times too large, then reduced
N = 1024
RED, BLUE, YELLOW, ROSE = "#D62B1F", "#1F6FC0", "#FFC914", "#F0629A"
ORANGE, STONE, SNOW, INK = "#FF7A00", "#5E7487", "#F8FAFB", "#152F4A"
SKIN = "#F0E2BF"


def rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(rgb(a), rgb(b)))


def pts(ps):
    return [(x * S, y * S) for x, y in ps]


def poly(d, ps, c):
    d.polygon(pts(ps), fill=c)


def dot(d, x, y, r, c):
    d.ellipse([(x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S], fill=c)


def line(d, ps, w, c):
    """A thick line with round joints and ends."""
    d.line(pts(ps), fill=c, width=round(w * S), joint="curve")
    for x, y in (ps[0], ps[-1]):
        dot(d, x, y, w / 2, c)


def peak(d, apex, left, right, foot, snow):
    """A two-sided stone: lit on the left, shaded on the right, with a jagged snow cap `snow` deep."""
    ax, ay = apex
    ridge = (ax + 26, foot)
    poly(d, [apex, (left, foot), ridge], mix(STONE, SNOW, 0.22))
    poly(d, [apex, ridge, (right, foot)], mix(STONE, INK, 0.38))
    at = lambda x1, t: (ax + (x1 - ax) * t, ay + (foot - ay) * t)
    t = snow / (foot - ay)
    lo, mid, hi = at(left, t), at(ridge[0], t * 1.18), at(right, t * 0.92)
    a, b = at(left, t * 0.72), at(right, t * 0.66)
    poly(d, [apex, lo, ((lo[0] * 2 + mid[0]) / 3, a[1] + 14), ((lo[0] + mid[0] * 2) / 3, mid[1] - 6),
             (mid[0] - 10, a[1] + 34), mid], rgb(SNOW))
    poly(d, [apex, mid, ((mid[0] + hi[0]) / 2, b[1] + 16), hi], mix(SNOW, BLUE, 0.26))


def climber(d, x, y, coat, h):
    """Stands with the boots at (x, y), h high, facing right: round head, coat, ink pack and boots."""
    u = h / 100
    d.rounded_rectangle([(x - 36 * u) * S, (y - 66 * u) * S, (x - 8 * u) * S, (y - 24 * u) * S], 9 * u * S, fill=INK)
    line(d, [(x - 10 * u, y - 22 * u), (x - 13 * u, y - 5 * u)], 13 * u, INK)
    line(d, [(x + 9 * u, y - 22 * u), (x + 14 * u, y - 5 * u)], 13 * u, INK)
    d.rounded_rectangle([(x - 21 * u) * S, (y - 68 * u) * S, (x + 21 * u) * S, (y - 15 * u) * S], 17 * u * S, fill=coat)
    line(d, [(x + 8 * u, y - 50 * u), (x + 34 * u, y - 42 * u)], 12 * u, coat)
    dot(d, x, y - 80 * u, 23 * u, coat)
    dot(d, x + 6 * u, y - 79 * u, 16 * u, SKIN)
    dot(d, x + 13 * u, y - 80 * u, 3.6 * u, INK)


def draw():
    im = Image.new("RGB", (N * S, N * S))
    d = ImageDraw.Draw(im)
    top, low = mix(BLUE, INK, 0.30), mix(BLUE, SNOW, 0.42)
    for y in range(N * S):
        t = y / (N * S)
        d.line([(0, y), (N * S, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(top, low)))
    dot(d, 322, 262, 108, YELLOW)

    a, b = (236, 596), (690, 312)          # the two ends of the rope
    peak(d, b, 330, 1090, 1024, 210)
    peak(d, a, -90, 560, 1024, 118)

    # The pennant stands out to one side, as in the game's wind.
    line(d, [b, (690, 128)], 13, INK)
    poly(d, [(694, 132), (868, 184), (694, 238)], RED)

    # The rope droops; its braid is a row of slanted darker marks.
    q = lambda t: (a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t + 4 * 92 * t * (1 - t))
    rope = [q(i / 80) for i in range(81)]
    shade = Image.new("L", im.size, 0)
    line(ImageDraw.Draw(shade), [(x + 5, y + 15) for x, y in rope], 27, 105)
    im.paste(Image.new("RGB", im.size, rgb(INK)), mask=shade.filter(ImageFilter.GaussianBlur(9 * S)))
    line(d, rope, 27, ORANGE)
    for i in range(1, 27):
        (x, y), (x2, y2) = q(i / 27), q(i / 27 + 0.01)
        k = math.atan2(y2 - y, x2 - x) - 0.95
        line(d, [(x - 9 * math.cos(k), y - 9 * math.sin(k)), (x + 9 * math.cos(k), y + 9 * math.sin(k))], 5,
             mix(ORANGE, INK, 0.28))
    for x, y in (a, b):
        dot(d, x, y, 21, "#B58A2C")
        dot(d, x, y, 9, INK)

    for t, coat in ((0.24, ROSE), (0.50, YELLOW), (0.76, RED)):
        x, y = q(t)
        climber(d, x, y - 11, coat, 150)
    return im.resize((N, N), Image.LANCZOS)


if __name__ == "__main__":
    out = Path(__file__).resolve().parents[2] / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"
    draw().save(out, optimize=True)
    print(out)
