"""One picture 12 s before and one 4 s after each summit of a run with several Free Climb mountains: shots/<run>/z.png."""
import re, subprocess, sys, datetime as D
run='shots/'+sys.argv[1]; L=open(run+'/logcat.txt',encoding='utf-8',errors='replace').read().splitlines()
t=lambda l:D.datetime.strptime(l[6:18],'%H:%M:%S.%f')
T0=t([l for l in L if 'ScreenRecorder' in l and 'connect' in l][0]); w=[(t(l)-T0).total_seconds() for l in L if re.search(r'autoplay: step \d+ \(expedition 0 climbed',l)]
w=[(t(l)-T0).total_seconds() for l in L if re.search(r'event [\d.]+ Done flag',l)]
print(w)
a=[];b=[]
for i,x in enumerate(w):
    for s,o in ((a,-12),(b,4)):
        f=f'{run}/z{i}{len(b)}{o}.png'; subprocess.run(['ffmpeg','-v','error','-y','-ss',str(max(0,x+o)),'-i',run+'/raw.mp4','-frames:v','1','-vf','scale=620:-1',f]); s.append(f)
n=len(w); g=lambda r:''.join(f'[{i}]' for i in r)+(f'hstack={n}' if n>1 else 'null')
subprocess.run(['ffmpeg','-v','error','-y']+sum((['-i',f] for f in a+b),[])+['-filter_complex',g(range(n))+'[a];'+g(range(n,2*n))+'[b];[a][b]vstack',run+'/z.png'])
