"""Contact sheets of a run's film, one picture a second: python -I tools/emu/strip.py <run> <name> <from s> <to s>  -> shots/<run>/strip/<name>_<n>.png (5 x 4 each)."""
import os, subprocess, sys
run, name, a, b = 'shots/' + sys.argv[1], sys.argv[2], float(sys.argv[3]), float(sys.argv[4])
os.makedirs(run + '/strip', exist_ok=True)
subprocess.run(['ffmpeg', '-v', 'error', '-y', '-ss', str(a), '-t', str(b - a), '-i', run + '/raw.mp4', '-vf',
  "fps=1,scale=380:-1,drawtext=text='%{eif\\:t+" + str(int(a)) + "\\:d} s':x=8:y=8:fontsize=22:fontcolor=white:box=1:boxcolor=black@0.6,tile=5x4", f'{run}/strip/{name}_%02d.png'])
print(sorted(f for f in os.listdir(run + '/strip') if f.startswith(name)))
