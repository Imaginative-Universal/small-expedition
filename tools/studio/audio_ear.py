"""What an ear would complain about, measured, for nobody has listened: audio_ear.py <name of the sound without .wav> <game's log> <sfx folder's csv> [start HH:MM:SS.mmm]
Reads the strips that tools/studio/audio.sh ear makes from a run's log (the app's own mix: <name>-music.wav, <name>-sounds.wav) and the `mix:` lines themselves:
  1 how often each sound comes a minute; 2 the same recording again within 2 s; 3 more than five at once; 4 what stands out of the music, and how far;
  5 long stretches with much between 2 and 5 kHz, where the ear is sharpest, and whose they are. Observations, no verdicts."""
import csv, os, re, sys
import numpy as np
from collections import defaultdict
from scipy.io import wavfile
from scipy.signal import butter, sosfilt, sosfiltfilt
NAME, LOG, SFX = sys.argv[1:4]; R = 44100
clock = lambda s: (int(s[0:2]) * 60 + int(s[3:5])) * 60 + float(s[6:])
db = lambda x: 10 * np.log10(np.maximum(x, 1e-12))
def read(p, down=1): return wavfile.read(p)[1].astype(np.float32) / 32767
# The ear's own curve, roughly: BS.1770's weighting.
from scipy.signal import lfilter
def k(x):
    x = lfilter([1.53512486, -2.69169619, 1.19839281], [1, -1.69065929, 0.73248077], x, axis=0); return lfilter([1, -2, 1], [1, -1.99004745, 0.99007225], x, axis=0)
BAND = butter(4, [2000, 5000], "bandpass", fs=R, output="sos")
rows = {r["file"]: r for r in csv.DictReader(open(SFX))}; base = lambda n: re.sub(r"_\d$", "", n)
class P: pass
plays = []; byid = {}; ends = 0.0; t0 = clock(sys.argv[4]) if len(sys.argv) > 4 else None; chapters = []
for l in open(LOG, encoding="utf-8", errors="replace"):
    i = l.find("SmallExpedition: ")
    if i < 0: continue
    t = clock(l[6:18]); s = l[i + 17:].split(); t0 = t if t0 is None else t0; t -= t0; ends = max(ends, t)
    if l[i + 17:].startswith("whole: ") or "climb: expedition" in l: chapters.append((t, l[i + 17:].strip()[:24]))
    if len(s) < 3 or s[0] != "mix:": continue
    if s[1] == "+":
        p = P(); p.t = t; p.id = s[2]; p.n = s[3]; p.v = p.top = float(s[4]); p.rate = float(s[6]); p.loop = s[7] == "1"; p.cut = None; p.say = [(t, p.v)]; plays.append(p); byid[p.id] = p
    elif s[1] == "=" and s[2] in byid: q = byid[s[2]]; q.v = float(s[3]); q.top = max(q.top, q.v); q.say.append((t, q.v))
    elif s[1] == "-" and s[2] in byid: byid.pop(s[2]).cut = t
music = read(NAME + "-music.wav"); sounds = read(NAME + "-sounds.wav"); n = min(len(music), len(sounds)); dur = n / R; mins = dur / 60
plays = [p for p in plays if p.t > -0.2 and p.t < dur and p.n in rows]
# Each recording by itself: how long it is really heard (to 25 dB under its loudest 20 ms), its loudness, its share between 2 and 5 kHz.
rec = {}
for f in {p.n for p in plays}:
    x = read(f"{os.path.dirname(SFX)}/sfx/{f}.wav"); w = R // 50; e = np.array([(x[a:a + w] ** 2).mean() for a in range(0, len(x), w)]); on = np.nonzero(e > e.max() / 316)[0]
    rec[f] = (on[0] * 0.02, (on[-1] + 1) * 0.02, float((sosfilt(BAND, x) ** 2).sum()) / R, float((k(x) ** 2).sum()) / R)
for p in plays:
    a, b, _, _ = rec[p.n]; p.a = p.t + (0 if p.loop else a / p.rate); p.b = (p.cut if p.cut is not None else dur) if p.loop else min(p.t + b / p.rate, p.cut or 1e9)
    for t, v in p.say[1:]: # turned off
        if v == 0 and not p.loop: p.b = min(p.b, t)
print(f"{os.path.basename(NAME)}: {mins:.1f} minutes, {len(plays)} sounds, {len({base(p.n) for p in plays})} different"); at = lambda t: f"{int(t // 60)}:{t % 60:04.1f}"
short = [p for p in plays if not p.loop]
print("\n1. How often, a minute (the fullest minute in brackets), the most first")
by = defaultdict(list)
for p in short: by[base(p.n)].append(p.t)
def full(ts): ts = sorted(ts); return max(sum(1 for u in ts if t <= u < t + 60) for t in ts)
print("   " + ", ".join(f"{g} {len(ts) / mins:.1f} ({full(ts)})" for g, ts in sorted(by.items(), key=lambda x: -len(x[1]))[:16]))
word = defaultdict(list)
for g, ts in by.items():
    if "_" in g and g.split("_")[0] in ("hello", "worry", "joy", "whoop", "thanks"): word[g.split("_")[0]] += ts
print("   words of all: " + ", ".join(f"{g} {len(ts) / mins:.1f} ({full(ts)})" for g, ts in sorted(word.items(), key=lambda x: -len(x[1]))) + f"; all sounds {len(short) / mins:.0f} ({full([p.t for p in short])})")
print("\n2. The same recording again within 2 s"); last = {}; again = defaultdict(list)
for p in short:
    if p.n in last and p.t - last[p.n].t < 2: again[base(p.n)].append((p.t - last[p.n].t, abs(p.rate / last[p.n].rate - 1), p.t))
    last[p.n] = p
print(f"   {sum(map(len, again.values()))} times: " + ", ".join(f"{g} {len(v)}x, {sum(1 for x in v if x[1] < 0.04)} at the same pitch, soonest {min(v)[0]:.2f} s at {at(min(v)[2])}" for g, v in sorted(again.items(), key=lambda x: -len(x[1]))[:12]))
print("\n3. More than five at once (loops only while louder than 0.02)"); step = 0.05; m = int(dur / step) + 1; many = np.zeros(m, int); who = [[] for _ in range(m)]
for p in plays:
    if p.loop:
        for (t, v), (u, _) in zip(p.say, p.say[1:] + [(p.b, 0)]):
            if v > 0.02: many[max(0, int(t / step)):max(0, int(min(u, dur) / step))] += 1
    else: 
        for j in range(max(0, int(p.a / step)), min(m, int(np.ceil(p.b / step)))): many[j] += 1; who[j].append(base(p.n))
def runs(on, gap=0):
    out = []; a = None
    for i, v in enumerate(list(on) + [False]):
        if v and a is None: a = i
        if not v and a is not None:
            if out and a - out[-1][1] <= gap: out[-1] = (out[-1][0], i)
            else: out.append((a, i))
            a = None
    return out
rs = sorted(((many[a:b].max(), (b - a) * step, a * step, b) for a, b in runs(many > 5, 10)), reverse=True)
print(f"   {(many > 5).sum() * step:.1f} s of {dur:.0f} in {len(rs)} moments, at most {many.max()}")
for x, l, a, b in rs[:8]:
    j = int(a / step) + int(np.argmax(many[int(a / step):b])); print(f"   {at(a)} for {l:.1f} s, {x}: " + " ".join(who[j]))
print("\n4. Over the music: the sounds' loudest 0.1 s against the music of the 3 s round it, and against full scale")
w = R // 10; q = n // w; pw = lambda x: (k(x[:q * w]) ** 2).sum(axis=1).reshape(q, w).mean(axis=1); M = pw(music); S = pw(sounds)
Ms = np.convolve(np.pad(M, 15, mode="edge"), np.ones(30) / 30, "same")[15:-15]; have = db(Ms) > -55; over = db(S) - db(Ms); L = db(S) - 0.69
print(f"   music, middle {np.median(db(M[db(M) > -60])) - 0.69:.1f} LUFS; sounds louder than it by 6 dB in {100 * (over[have] > 6).mean():.0f}% of the time, by 12 dB in {100 * (over[have] > 12).mean():.0f}%; loudest 0.1 s of the sounds {L.max():.1f} LUFS")
def cause(j): # the loudest that sounds in this tenth
    c = [(p.top ** 2 * rec[p.n][3] / max(0.05, rec[p.n][1] - rec[p.n][0]), base(p.n)) for p in plays if p.a <= (j + 1) * 0.1 and p.b >= j * 0.1]; return max(c)[1] if c else "?"
top = defaultdict(list)
for a, b in runs(L > np.median(db(M[db(M) > -60])) - 0.69 + 12, 1): j = a + int(np.argmax(L[a:b])); top[cause(j)].append((L[j], j / 10))
print("   12 dB over the music's middle: " + ", ".join(f"{g} {len(v)}x to {max(v)[0]:.1f} LUFS at {at(max(v)[1])}" for g, v in sorted(top.items(), key=lambda x: -max(x[1])[0])[:14]))
print("\n5. Between 2 and 5 kHz"); allin = (music[:n] + sounds[:n]); B = lambda x: (sosfilt(BAND, x[:q * w], axis=0) ** 2).sum(axis=1).reshape(q, w).mean(axis=1)
F = B(allin); T = (allin[:q * w] ** 2).sum(axis=1).reshape(q, w).mean(axis=1); sm = lambda x, s: np.convolve(np.pad(x, s, mode="edge"), np.ones(s) / s, "same")[s:-s]
f3 = sm(F, 30); t3 = sm(T, 30); share = f3 / np.maximum(t3, 1e-9); print(f"   over 3 s: middle {db(np.median(f3)):.1f} dBFS, a tenth of the time over {db(np.percentile(f3, 90)):.1f}; share of all, middle {100 * np.median(share):.0f}%")
own = defaultdict(float); mus = (sosfilt(BAND, music[:q * w], axis=0) ** 2).sum() / R; tot = (sosfilt(BAND, allin[:q * w], axis=0) ** 2).sum() / R
for p in plays:
    e = rec[p.n][2]
    if p.loop:
        long = float(rows[p.n]["seconds"])
        for (t, v), (u, _) in zip(p.say, p.say[1:] + [(p.b, 0)]): own[base(p.n)] += v * v * e / long * max(0, min(u, dur) - max(t, 0)) * 1.6
    else: own[base(p.n)] += p.say[0][1] ** 2 * e / p.rate * 1.6
print(f"   whose: music {100 * mus / tot:.0f}%, " + ", ".join(f"{g} {100 * v / tot:.0f}%" for g, v in sorted(own.items(), key=lambda x: -x[1])[:10]))
lim = np.percentile(f3, 50) * 4
for a, b in sorted(runs(f3 > lim, 5), key=lambda r: r[0] - r[1])[:6]:
    loc = defaultdict(float)
    for p in plays:
        if p.a < b / 10 and p.b > a / 10:
            if p.loop:
                for (t, v), (u, _) in zip(p.say, p.say[1:] + [(p.b, 0)]): loc[base(p.n)] += v * v * rec[p.n][2] / float(rows[p.n]["seconds"]) * max(0, min(u, b / 10) - max(t, a / 10))
            else: loc[base(p.n)] += p.say[0][1] ** 2 * rec[p.n][2] / p.rate
    print(f"   {at(a / 10)} for {(b - a) / 10:.0f} s, {db(f3[a:b].mean()):.1f} dBFS, {100 * share[a:b].mean():.0f}% of all: " + ", ".join(g for g, _ in sorted(loc.items(), key=lambda x: -x[1])[:4]))
if chapters: print("\n(" + ", ".join(f"{c} {at(t)}" for t, c in chapters if t >= 0) + ")")
