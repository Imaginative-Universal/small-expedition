"""Pictures of a run at clock times of its log, on one sheet: python -I tools/emu/at.py <run> <name> <hh:mm:ss.s> <offset s> [...] -> shots/<run>/s/<name>.jpg"""
import subprocess, sys, os, datetime as D
from PIL import Image
run = 'shots/' + sys.argv[1]; t = lambda s: D.datetime.strptime(s, '%H:%M:%S.%f')
T0 = t([l for l in open(run + '/logcat.txt', encoding='utf-8', errors='replace') if 'ScreenRecorder' in l and 'connect' in l][0][6:18])
b = (t(sys.argv[3]) - T0).total_seconds(); os.makedirs(run + '/s', exist_ok=True); a = []
for i, x in enumerate(map(float, sys.argv[4:])):
    f = f'{run}/s/_{sys.argv[2]}{i:02d}.png'; subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', str(b + x), '-i', run + '/raw.mp4', '-frames:v', '1', '-vf', 'scale=620:-1', f]); a.append(Image.open(f).convert('RGB'))
w, h = a[0].size; n = 4; s = Image.new('RGB', (n * w, (len(a) + n - 1) // n * h))
for i, p in enumerate(a): s.paste(p, (i % n * w, i // n * h))
s.save(f'{run}/s/{sys.argv[2]}.jpg', quality=86)
