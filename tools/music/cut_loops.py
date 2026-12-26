"""Cuts the recorded music (art/music/lyria/*.mp3, kept on the PC) into the files the game plays: python -I tools/music/cut_loops.py [name ...]

A track plays from its beginning to `end`, then goes on from `back`: both lie on the same place of a repeat, so the bar goes on.
The join is a crossfade that is over just before a note both sides share. After `end` the file goes on for EXTRA frames with
what follows `back`: the game never plays those, it compares them with the start of the next round to know its place.
Writes app/src/main/assets/music/<name>.ogg at FILE_LUFS, prints the numbers for audio/Record.kt, and measures each join:
how sudden it is among all the moments of the track (100: the most sudden)."""
import os, subprocess, sys
import numpy as np
from scipy.ndimage import uniform_filter1d
from scipy.signal import resample_poly
RATE = 44100; EXTRA = 8192; FILE_LUFS = -20.0
#        near `back` s, rounds s to try, crossfade s. The night has no bars: it is joined softly, where both sides are quiet.
TRACKS = {'climb-day': ((14, 30), (60.0,), .18), 'storm': ((5, 36), (71.0, 45.6), .18), 'night': ((8, 26), (83.8, 82.2, 70.1, 78.0, 74.0), 2.4),
          'way-home': ((5, 20), (90.0,), .18), 'alps': ((3, 26), (79.6, 69.4), .18), 'himalaya': ((8, 32), (72.33, 65.8, 59.2), .18)}
OUT = 'app/src/main/assets/music'

def load(name):
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', f'art/music/lyria/{name}.mp3', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-'], capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32).reshape(-1, 2).copy()
def flux(m):
    n, h = 1024, 256; w = np.hanning(n); f = np.lib.stride_tricks.sliding_window_view(m, n)[::h] * w
    s = np.log1p(200 * np.abs(np.fft.rfft(f, axis=1))); return np.maximum(0, np.diff(s, axis=0)).sum(1), h
def corr(a, b): return float((a * b).sum() / np.sqrt((a * a).sum() * (b * b).sum() + 1e-12))
def lufs(path):
    e = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'], capture_output=True, text=True).stderr.rsplit('Summary', 1)[1]
    return float(e.split('I:')[1].split()[0]), float(e.split('Peak:')[1].split()[0])

def cut(name):
    x = load(name); m = x.mean(1); (lo, hi), rounds, FADE = TRACKS[name]
    first = int(np.argmax(np.abs(m) > 0.004)); x = x[max(0, first - 400):]; m = x.mean(1)
    fl, h = flux(m); strong = np.percentile(fl, 90); best = None
    low = resample_poly(m, 1, 8); r = RATE // 8; W = int(1.6 * r)
    db = 10 * np.log10(uniform_filter1d((m * m).astype(np.float64), 26460).clip(0) + 1e-9); mid = np.median(db)
    step = lambda s, e: max(abs(db[e - 14000] - db[s - 14000]), abs(db[e + 14000] - db[s + 14000]))
    for k in range(int(lo * RATE / h), int(hi * RATE / h)):
        if fl[k] < strong or fl[k] < fl[max(0, k - 8):k + 9].max(): continue          # a clear note near `back`
        s = k * h; a = low[s // 8 - W // 3:s // 8 + W]
        for about, d in ((a, d) for a in rounds for d in range(-int(.35 * r), int(.35 * r), 2)):   # the same note a round later
            e = s // 8 + int(about * r) + d; b = low[e - W // 3:e + W]
            if len(b) < len(a) or e * 8 > len(m) - 9 * RATE: continue
            c = corr(a, b) - .05 * step(s, e * 8) - (.03 * max(0, db[s - 14000] - mid + 4) if FADE > 1 else 0) + .001 * about
            if best is None or c > best[0]: best = (c, s, e * 8)
    c, s, e = best
    near = [(corr(m[s - 4000:s + 20000], m[e + d - 4000:e + d + 20000]), e + d) for d in range(-24, 25)]; _, e = max(near)
    s -= int(.012 * RATE); e -= int(.012 * RATE); n = int(FADE * RATE)  # the join ends 12 ms before the note
    w = np.linspace(0, 1, n)[:, None]; like = max(0., corr(m[s - n:s], m[e - n:e]))
    up, down = w ** (.5 + .5 * like), (1 - w) ** (.5 + .5 * like)
    y = np.vstack([x[:e - n], x[e - n:e] * down + x[s - n:s] * up, x[s:s + EXTRA]])
    tmp = f'build/music/out/{name}.wav'; os.makedirs('build/music/out', exist_ok=True)
    def save(z, p): subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(RATE), '-ac', '2', '-i', '-', '-c:a', 'pcm_f32le', p], input=z.astype(np.float32).tobytes(), check=True)
    save(y, tmp); loud, _ = lufs(tmp); y = y * 10 ** ((FILE_LUFS - loud) / 20); save(y, tmp); _, peak = lufs(tmp)
    os.makedirs(OUT, exist_ok=True); ogg = f'{OUT}/{name}.ogg'
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', tmp, '-map_metadata', '-1', '-fflags', '+bitexact', '-c:a', 'libvorbis', '-q:a', '4', ogg], check=True)
    seam = np.concatenate([y[e - RATE * 3:e], y[s:s + RATE * 3]]).mean(1); fs, _ = flux(seam); at = RATE * 3 // h
    j = fs[at - int((FADE + .03) * RATE) // h:at + 2].max(); g = 10 ** ((FILE_LUFS - loud) / 20); all_ = flux(m * g)[0]; own = max(all_[max(0, q // h - int((FADE + .03) * RATE) // h):q // h + 2].max() for q in (s, e))
    print(f'{name:10} frames={e} back={s}  {e / RATE:.1f} s, then {(e - s) / RATE:.1f} s a round; alike {like:.2f}; level step {step(s, e):.1f} dB; '
          f'suddenness {100 * (all_ < j).mean():.0f}, the same note in the track {100 * (all_ < own).mean():.0f}; peak {peak:.1f} dB; {os.path.getsize(ogg) // 1024} KB', flush=True)

if __name__ == '__main__':
    for n in sys.argv[1:] or TRACKS: cut(n)
