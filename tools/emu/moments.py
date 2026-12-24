"""Cuts pictures out of an emulator run at moments named in its log.
  python -I tools/emu/moments.py <run> [width]      shots/<run>/{raw.mp4,logcat.txt} -> shots/<run>/m/<nn>_<what>.png and a list
Per expedition: the first rope (first), the middle of the climb (mid), 2 s before the summit (near), the scene at the summit, 4.6 s after (top), 9 s after (card)."""
import datetime as D, os, re, subprocess, sys, concurrent.futures as F
run = 'shots/' + sys.argv[1]; W = sys.argv[2] if len(sys.argv) > 2 else '900'
L = open(run + '/logcat.txt', encoding='utf-8', errors='replace').read().splitlines()
t = lambda l: D.datetime.strptime(l[6:18], '%H:%M:%S.%f')
rec = [l for l in L if 'ScreenRecorder' in l and 'connect' in l] or [l for l in L if 'pkgName:screenrecord' in l]
T0 = t(rec[0]); dur = float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', run + '/raw.mp4']))
want = []; start = done = None
for l in L:
    if 'SmallExpedition' not in l: continue
    if 'title: ready' in l: want.append(('00_title', (t(l) - T0).total_seconds() + 2.5))
    if re.search(r'event [\d.]+ Done flag', l): done = t(l)
    m = re.search(r'climb: expedition (\d+) on', l)
    if m: start = t(l)
    m = re.search(r'autoplay: step \d+ \(expedition (\d+) climbed in (\d+) s, first rope after ([\d.]+)', l)
    if m and start:
        n, s, first = int(m[1]), float(m[2]), float(m[3]); e = ((done or t(l)) - T0).total_seconds(); b = (start - T0).total_seconds() + 3.5
        for name, at in (('a_first', b + first + 1.5), ('b_mid', (b + e) / 2), ('c_near', e - 2), ('d_top', e + 4.6), ('e_card', e + 9)): want.append((f'{n:02d}{name}', at))
    if 'the camp put down' in l: want.append((f'00_place{len(want)}', (t(l) - T0).total_seconds() - 1))
os.makedirs(run + '/m', exist_ok=True)
def cut(w):
    if 0 <= w[1] < dur: subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', f'{w[1]:.2f}', '-i', run + '/raw.mp4', '-frames:v', '1', '-vf', f'scale={W}:-1', f'{run}/m/{w[0]}.png'])
with F.ThreadPoolExecutor(3) as ex: list(ex.map(cut, want))
print('\n'.join(f'{a} {b:.1f}' for a, b in want))
