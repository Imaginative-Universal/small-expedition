"""Draws the launcher icon as one of the game's wood-cuts (design/art-bible.md, section 6): flat shapes, gouged flanks,
six roped on the peak under the sun and the red flag, and the seventh, grey in a red cap, alone on the far one.
   python tools/studio/icon.py        writes app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png (1024 x 1024)
Everything that matters is inside the middle circle, since a launcher may crop the corners off."""
import math
from pathlib import Path
from PIL import Image, ImageDraw

S = 4  # drawn four times too large, then reduced
N = 1024
RED, BLUE, YELLOW, ROSE = "#D62B1F", "#1F6FC0", "#FFC914", "#F0629A"
PLUM, PINE, FELT = "#8A4FB0", "#1E9E5A", "#8C9296"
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


def peak(d, x, top, half, rock, sky, foot=1024):
    """A wood-cut peak: flat rock, a three-toothed snow cap, and gouges in the sky's colour down the lit flank."""
    poly(d, [(x, top), (x + half, foot), (x - half, foot)], rock)
    y = top + (foot - top) * 0.28
    c = half * 0.28
    n = (y - top) * 0.17
    poly(d, [(x, top), (x + c, y), (x + c * .66, y - n), (x + c * .42, y + n), (x + c * .14, y - n),
             (x - c * .12, y + n * 1.5), (x - c * .40, y - n * .6), (x - c * .68, y + n), (x - c, y)], SNOW)
    length = math.hypot(half, foot - top)
    ux, uy = half / length, (foot - top) / length
    for i in range(5):
        start, deep = 0.38 + 0.11 * i, 16 + (i % 3) * 16
        px, py = x + ux * length * start - uy * deep, top + uy * length * start + ux * deep
        run = (foot - top) * 0.15
        poly(d, [(px, py), (px + ux * run - uy * 9, py + uy * run + ux * 9),
                 (px + ux * run + uy * 9, py + uy * run - ux * 9)], sky)


def climber(d, x, y, coat, r, cap=None):
    """One of the party: a hood (or Hob's red cap) with a face, on a body, rimmed in snow. (x, y): the head."""
    poly(d, [(x - r * 1.0, y + r * .2), (x + r * 1.0, y + r * .2), (x + r * 1.45, y + r * 2.3), (x - r * 1.45, y + r * 2.3)], SNOW)
    poly(d, [(x - r * .72, y + r * .3), (x + r * .72, y + r * .3), (x + r * 1.1, y + r * 2.0), (x - r * 1.1, y + r * 2.0)], coat)
    for side in (-1, 1):
        line(d, [(x + side * r * .45, y + r * 2.2), (x + side * r * .55, y + r * 2.9)], r * .45, INK)
    dot(d, x, y, r * 1.22, SNOW)
    dot(d, x, y, r, coat)
    dot(d, x, y + r * .14, r * .62, SKIN)
    for side in (-1, 1):
        dot(d, x + side * r * .22, y + r * .08, r * .11, INK)
    if cap:
        poly(d, [(x - r * 1.05, y - r * .25), (x - r * .7, y - r * 1.1), (x + r * .3, y - r * 1.3),
                 (x + r * 1.5, y - r * .8), (x + r * 1.55, y - r * .1), (x + r * .8, y - r * .5)], cap)


def draw():
    sky = rgb(BLUE)
    im = Image.new("RGB", (N * S, N * S), sky)
    d = ImageDraw.Draw(im)
    dot(d, 250, 262, 96, YELLOW)

    peak(d, 832, 392, 290, STONE, sky)
    peak(d, 566, 210, 440, INK, sky)
    peak(d, 180, 610, 300, PLUM, sky)
    poly(d, [(0, 1024), (0, 872), (150, 912), (300, 868), (470, 926), (650, 878), (830, 930), (1024, 866), (1024, 1024)], SNOW)

    heads = [(196, 748), (284, 672), (372, 606), (452, 528), (512, 440), (556, 344)]
    line(d, [(120, 860)] + [(x, y + 40) for x, y in heads] + [(566, 224)], 19, ORANGE)
    for (x, y), coat in zip(heads, (RED, BLUE, YELLOW, PLUM, PINE, ROSE)):
        climber(d, x, y, coat, 30)

    line(d, [(566, 216), (566, 104)], 14, INK)
    poly(d, [(572, 106), (716, 148), (572, 194)], RED)
    dot(d, 566, 104, 13, "#B58A2C")

    climber(d, 832, 350, FELT, 30, cap=RED)  # the seventh
    return im.resize((N, N), Image.LANCZOS)


if __name__ == "__main__":
    out = Path(__file__).resolve().parents[2] / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"
    draw().save(out, optimize=True)
    print(out)
