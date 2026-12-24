"""Measures and draws what audio_render.kt wrote (tools/studio/audio.sh runs both).
Per sound: seconds, peak dBFS, loudness (K-weighted, dB, of its loudest 100 ms; for music the gated mean, LUFS), the same as heard in the
game (x level), share of energy below 180 Hz and above 4 kHz, spectral centre, clipped samples, and for loops the seam: the jump
at the join against the largest ordinary step, and the level either side. Pictures: sheet_*.png."""
import csv, os, sys
import numpy as np
from scipy.io import wavfile
from scipy.signal import lfilter, spectrogram
import matplotlib; matplotlib.use("Agg")
import matplotlib.pyplot as plt

D = sys.argv[1]; R = 44100
def biquad(kind, f, q, g=0.0):
    A = 10 ** (g / 40); w = 2 * np.pi * f / R; c = np.cos(w); a = np.sin(w) / (2 * q); s = 2 * np.sqrt(A) * a
    if kind == "hp": b = [(1 + c) / 2, -(1 + c), (1 + c) / 2]; d = [1 + a, -2 * c, 1 - a]
    else:
        b = [A * ((A + 1) + (A - 1) * c + s), -2 * A * ((A - 1) + (A + 1) * c), A * ((A + 1) + (A - 1) * c - s)]
        d = [(A + 1) - (A - 1) * c + s, 2 * ((A - 1) - (A + 1) * c), (A + 1) - (A - 1) * c - s]
    return np.array(b) / d[0], np.array(d) / d[0]
SHELF = biquad("shelf", 1681.97, 0.7072, 4.0); HP = biquad("hp", 38.135, 0.5003)
def kweigh(x): return lfilter(*HP, lfilter(*SHELF, x, axis=0), axis=0)
def db(v): return 10 * np.log10(max(v, 1e-12))
def read(p): x = wavfile.read(p)[1].astype(np.float64) / 32767; return x if x.ndim == 2 else x[:, None]
def power(x): return (x ** 2).sum(axis=1) if x.shape[1] == 2 else x[:, 0] ** 2
def loudest(x, win=0.1):
    y = power(kweigh(x)); n = min(len(y), int(win * R)); c = np.cumsum(np.concatenate([[0], y])); return db((c[n:] - c[:-n]).max() / int(win * R)) - 0.69
def lufs(x):
    y = power(kweigh(x)); n = int(0.4 * R); h = n // 4; b = np.array([y[i:i + n].mean() for i in range(0, len(y) - n, h)])
    b = b[b > 10 ** ((-70 + 0.69) / 10)]
    if not len(b): return -99
    b = b[b > b.mean() * 0.1]; return db(b.mean()) - 0.69
def bands(x):
    m = x.mean(axis=1); s = np.abs(np.fft.rfft(m)) ** 2; f = np.fft.rfftfreq(len(m), 1 / R); t = s.sum() + 1e-20
    return s[f < 180].sum() / t, s[f > 4000].sum() / t, (s * f).sum() / t
def picture(paths, out, cols, span=None):
    rows = -(-len(paths) // cols); fig, ax = plt.subplots(rows, cols, figsize=(cols * 3.3, rows * 2.0), squeeze=False)
    for a in ax.flat: a.axis("off")
    for a, p in zip(ax.flat, paths):
        x = read(p).mean(axis=1); n = 1024 if len(x) < 4 * R else 4096; n = min(n, len(x) // 4 * 2)
        f, t, s = spectrogram(x, R, nperseg=n, noverlap=n * 3 // 4); s = 10 * np.log10(s + 1e-14); top = s.max()
        a.axis("on"); a.pcolormesh(t, f, s, vmin=top - 70, vmax=top, cmap="magma", shading="auto"); a.set_yscale("symlog", linthresh=500); a.set_ylim(60, 10000)
        a.set_yticks([200, 500, 1000, 4000]); a.set_yticklabels(["200", "500", "1k", "4k"], fontsize=6); a.tick_params(labelsize=6); a.set_title(os.path.basename(p)[:-4], fontsize=8)
    fig.tight_layout(); fig.savefig(out, dpi=80); plt.close(fig)

print(f"{'sound':16}{'s':>6}{'peak':>7}{'loud':>7}{'heard':>7}{'<180':>6}{'>4k':>6}{'centre':>8}  seam")
rows = list(csv.DictReader(open(f"{D}/sfx.csv"))); clipped = 0
for r in rows:
    x = read(f"{D}/sfx/{r['file']}.wav"); lo, hi, mid = bands(x); pk = np.abs(x).max(); n = int((np.abs(x) > 0.999).sum()); clipped += n
    l = loudest(x); seam = ""
    if r["loop"] == "1":
        m = x[:, 0]; jump = abs(m[0] - m[-1]); usual = np.abs(np.diff(m)).max(); k = 2205
        seam = f"jump {jump:.4f} of {usual:.4f} at most; level across {db((m[-k:]**2).mean()) - db((m[:k]**2).mean()):+.1f} dB"
    end = np.abs(x[-20:]).max(); start = abs(x[0, 0])
    flag = ("" if r["loop"] == "1" else f"ENDS LOUD {end:.3f} " if end > 0.01 else "") + (f"STARTS LOUD {start:.3f} " if start > 0.05 and r["loop"] == "0" else "") + (f"CLIPS {n}" if n else "")
    print(f"{r['file']:16}{len(x)/R:6.2f}{20*np.log10(pk):7.1f}{l:7.1f}{l + 20*np.log10(float(r['level'])):7.1f}{lo:6.0%}{hi:6.0%}{mid:8.0f}  {seam}{flag}")
print(f"\n{'music':20}{'s':>6}{'peak':>7}{'LUFS':>7}{'<180':>6}{'>4k':>6}{'centre':>8}{'quiet':>7}  largest step, where")
files = sorted(os.listdir(f"{D}/music"))
for f in files:
    if not f.endswith(".wav"): continue
    x = read(f"{D}/music/{f}"); lo, hi, mid = bands(x); pk = np.abs(x).max(); n = int((np.abs(x) > 0.999).sum()); clipped += n
    m = x.mean(axis=1); d2 = np.abs(np.diff(m, 2)); at = int(d2.argmax()); local = np.sort(d2)[-200]
    e = power(kweigh(x)); w = R // 2; q = np.array([e[i:i + w].mean() for i in range(0, len(e) - w, w)]); quiet = (10 * np.log10(q + 1e-12) < -55).mean()
    print(f"{f[:-4]:20}{len(x)/R:6.1f}{20*np.log10(pk + 1e-9):7.1f}{lufs(x):7.1f}{lo:6.0%}{hi:6.0%}{mid:8.0f}{quiet:7.0%}  {d2.max():.4f} (200th {local:.4f}) at {at/R:.2f} s")
print(f"clipped samples in all: {clipped}")
names = [r["file"] for r in rows]; game = [n for n in names if "_" not in n or n.startswith("ice_")]; said = [n for n in names if n not in game]
picture([f"{D}/sfx/{n}.wav" for n in game], f"{D}/sheet_sfx.png", 6); picture([f"{D}/sfx/{n}.wav" for n in said], f"{D}/sheet_voices.png", 5)
picture([f"{D}/music/{f}" for f in files if f.startswith("part_")], f"{D}/sheet_parts.png", 3); picture([f"{D}/music/{f}" for f in files if not f.startswith("part_")], f"{D}/sheet_scenes.png", 3)
