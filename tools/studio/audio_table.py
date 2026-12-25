"""The table of loudness and the listening files (tools/studio/audio.sh listen): audio_table.py <shots/audio> <production/listen>.
Peak and average of every sound as heard half a metre away (samples x level). Average: K-weighted, over the parts that are not
20 dB below its loudest 50 ms, so a long tail or a pause does not count. Each is compared with the middle one of its group."""
import csv, os, re, subprocess, sys
import numpy as np
from scipy.io import wavfile
from scipy.signal import lfilter
D, OUT = sys.argv[1:3]; R = 44100
def biquad(kind, f, q, g=0.0):
    A = 10 ** (g / 40); w = 2 * np.pi * f / R; c = np.cos(w); a = np.sin(w) / (2 * q); s = 2 * np.sqrt(A) * a
    if kind == "hp": b = [(1 + c) / 2, -(1 + c), (1 + c) / 2]; d = [1 + a, -2 * c, 1 - a]
    else:
        b = [A * ((A + 1) + (A - 1) * c + s), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - s)]
        d = [(A + 1) - (A - 1) * c + s, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - s]
    return np.array(b) / d[0], np.array(d) / d[0]
S, H = biquad("shelf", 1681.97, 0.7072, 4.0), biquad("hp", 38.135, 0.5003)
def k(x): return lfilter(*H, lfilter(*S, x, axis=0), axis=0)
def read(p): return wavfile.read(p)[1].astype(np.float64) / 32767
def average(x):
    y = k(np.pad(x, (0, 2205))) ** 2; n = 2205; b = np.array([y[i:i + n].mean() for i in range(0, max(1, len(y) - n), n // 2)]); b = b[b > b.max() / 100]
    return 10 * np.log10(b.mean()) - 0.69
def lufs(x):
    y = (k(x) ** 2).sum(axis=1); n = int(.4 * R); b = np.array([y[i:i + n].mean() for i in range(0, len(y) - n, n // 4)]); b = b[b > 10 ** -6.93]; b = b[b > b.mean() * .1]; return 10 * np.log10(b.mean()) - 0.69
GROUPS = [("The hand", "grab dry clink knock recoil takeback"), ("The climbers' feet and ropes", "creak snap step crunch icestep"), ("Bodies", "puff pat"), ("On the hand", "oh kiss five applause dream"), ("A rope that is wrong", "groan tick"),
    ("The haul", "ratchet slipback count"), ("Ice", "ice_groan ice_crack ice_fall"), ("Flags and finds", "flutter horn found"), ("Trouble", "yelp call tumble"), ("Weather", "wind gust rush bell"), ("The held rope", "strain ease"), ("The open hand, first of all", "hither skin titter breath poles canvas here"), ("The small stories", "clatter miffed heave scuff chatter stamp phew flit slurp giggle gasp"),("Somebody", "shy shy_waves"), ("Hob, far and near", "whistle whistled hail"), ("The wait for the mountain", "drift bud"), ("The room", "twang"), ("The room's loops, at full speed", "contour hum"), ("The sneeze", "ah ahh nose relief tschi"), ("The hand of light", "light lighter"), ("Shadow animals", "hare wolf snap_at squeak"), ("Evan and the rock", "hug hums"), ("From one mountain to the next", "sink rise"), ("The card", "paper seal"), ("The end", "warm gentle"), ("Pastimes", "plop pour snore trip slap needles clack"),
    ("Air (always there)", "bed ridge"), ("Moving loops, at full speed", "payout zipline")] + [(f"Voices: {w}", " ".join(f"{w}_{p}" for p in "ada bram cora dot evan fitz hob".split())) for w in "hello worry joy whoop thanks ask no".split()]
rows = {r["file"]: float(r["level"]) for r in csv.DictReader(open(f"{D}/sfx.csv"))}
# Other takes of a sound (step_2 ..) stand beside it.
GROUPS = [(g, " ".join(m for n in names.split() for m in [n] + sorted(r for r in rows if re.fullmatch(re.escape(n) + r"_\d", r)))) for g, names in GROUPS]
os.makedirs(OUT, exist_ok=True); o = []; far = []; seen = set()
for g, names in GROUPS:
    m = {}
    for n in names.split():
        x = read(f"{D}/sfx/{n}.wav") * rows[n] * 32767 / 32000; m[n] = (20 * np.log10(np.abs(x).max()), average(x)); seen.add(n)
    v = sorted(a for n, (_, a) in m.items() if not re.search(r"_\d$", n)); # takes do not count twice
    mid = float(np.median(v))
    o.append(f"| **{g}** | | {mid:.1f} | |")
    for n, (p, a) in m.items():
        o.append(f"| {n.replace('_', ' ')} | {p:.1f} | {a:.1f} | {a - mid:+.1f} |")
        if abs(a - mid) > 6: far.append(f"{n} {a - mid:+.1f}")
mixes = []
# One question each (production/owner-session.md asks them): what more is rendered is only measured. The owner has heard hand and first.
TAKES = [("hand", "The start of the game: the six climbers, your open hand, the wait for the mountain, and Ada holding up the rope.", "Do you want to keep playing?"),
    ("first", "The title and the whole first expedition, up to the summit and a little after.", "Does it still sound as good as the first time?"),
    ("finds", "The short tune you hear as each of the eight finds is held up, one after another.", "At which find do you know whose tune it is?"),
    ("climb", "Expedition 2, up to the summit.", "Which sound would you turn down first?"),
    ("help", "Expedition 4 in the wind. A climber hangs from a rope and calls.", "With your eyes closed, can you tell when they need you, and from which side?"),
    ("storm", "One minute of expedition 8, the storm. Hob is found.", "Does finding Hob feel like the big moment?"),
    ("summit8", "The last summit and the song after it.", "Would you stay until the song is over?")]
long = {}
for n, w, q in TAKES:
    x = read(f"{D}/listen/{n}.wav"); f = f"{OUT}/{n}.m4a"; long[n] = len(x) / R; mixes.append(f"| {w} *{q}* | `{n}.m4a` | {20*np.log10(np.abs(x).max()):.1f} | {lufs(x):.1f} |")
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", f"{D}/listen/{n}.wav", "-c:a", "aac", "-b:a", "192k", f], check=True)
# What is masked: the calls for help against all else, the voices against the music. Mono, 200 to 4000 Hz, K-weighted, windows of 0.2 s in which it sounds.
def level(n):
    x = k(read(f"{D}/listen/{n}.wav").mean(axis=1)); x = lfilter(*biquad("hp", 200, 0.7), x); w = R // 5; m = len(x) // w; return 10 * np.log10((x[:m * w].reshape(m, w) ** 2).mean(axis=1) + 1e-9)
def runs(on): # one call or word: windows that touch
    out = []; a = None
    for i, v in enumerate(list(on) + [False]):
        if v and a is None: a = i
        if not v and a is not None: out.append((a, i)); a = None
    return out
masks = []; bad = []
for n in ("launch", "storm", "trouble", "expedition8", "change"):
    h, v, r, m = (level(f"{n}-{s}") for s in ("help", "voices", "rest", "music")); plus = lambda *a: 10 * np.log10(sum(10 ** (x / 10) for x in a))
    for what, a, b in (("calls for help over all else", h, plus(v, r, m)), ("voices over the music", v, m), ("voices over the wind and the rest", v, r)):
        d = [((a - b)[i:j].max(), i / 5) for i, j in runs(a > -50)]
        if not d: continue
        low = min(d); masks.append(f"| {n} | {what} | {len(d)} | {np.median([x for x, _ in d]):+.1f} | {low[0]:+.1f} at {low[1]:.0f} s |")
        if what.startswith("calls") and low[0] < 0: bad.append(f"{n} at {low[1]:.0f} s {low[0]:+.1f}")
open(f"{OUT}/README.md", "w", encoding="utf-8", newline="\n").write("""# Listen to the game

These files use the game's own sounds and music, mixed on the PC the way the game plays them. Wear headphones. If they are too quiet, turn up the PC.
To make them again: `bash tools/studio/audio.sh listen`.

| File | Length | What it is | Question |
|---|---|---|---|
""" + "\n".join(f"| `{n}.m4a` | {long[n]:.0f} s | {w} | {q} |" for n, w, q in TAKES) + "\n\n`loudness.md` lists how loud each sound is.\n")
left = set(rows) - seen - {"theme"}; assert not left, left
result = "No sound is more than 6 dB from the median of its group." if not far else "More than 6 dB from the median of their group: " + ", ".join(far) + "."
open(f"{OUT}/loudness.md", "w", encoding="utf-8", newline="\n").write(f"""# Loudness

Made by `bash tools/studio/audio.sh listen`. In these files a test bot plays the game on the PC. The volume is the same as in the game with
both settings at full, so turn up the PC if a file is quiet. The owner has listened to earlier versions of `hand` and `first` (December 24): "sound good".

| What it is, and the question | File | Peak, dBFS | Average, LUFS |
|---|---|---|---|
""" + "\n".join(mixes) + f"""

**What can be drowned out.** The clearest moment of each call or word, compared with everything else playing then (200 Hz to 4 kHz, dB). Above 0, the call or word is louder.

| File | Compared | Count | Median | Weakest |
|---|---|---|---|---|
""" + "\n".join(masks) + f"""

{result} Peak and average of each sound at half a meter. The last column is the difference from the median of its group.

| Sound | Peak, dBFS | Average, dB | From its group |
|---|---|---|---|
""" + "\n".join(o) + "\n")
print("masked calls for help:", bad); print("\n".join(masks)); print(result); print("\n".join(mixes)); print("\n".join(l for l in o))
