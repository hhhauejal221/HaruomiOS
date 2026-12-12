"""Two original loops for the offline player. Build with numpy and FFmpeg."""
from pathlib import Path
import numpy as np, subprocess
out=Path(__file__).resolve().parent.parent/'web'
sr=32000
rng=np.random.default_rng(42)
for k,(title,bpm,chords) in enumerate([
  ('orbit',96,[(50,57,61,64,66),(49,56,59,64,68),(47,54,57,62,66),(45,52,56,61,64)]),
  ('dusk',78,[(48,55,59,62,67),(47,54,57,62,64),(45,52,55,60,64),(41,48,52,55,60)])]):
 beat=60/bpm; size=round(beat*32*sr); buf=np.zeros(size)
 def layer(sec,sig):
  idx=(round(sec*sr)+np.arange(len(sig)))%size
  buf[idx]+=sig
 def key(sec,pitch,dur,vol,warm=False):
  f=440*2**((pitch-69)/12)
  t=np.arange(round(sr*dur))/sr
  phase=2*np.pi*f*t
  sig=(np.sin(phase+.48*np.exp(-t*6)*np.sin(phase*2))+.29*np.sin(2.001*phase)+.18*np.sin(.997*phase))*vol
  sig*=np.minimum(1,t/(.12 if warm else .009))*np.exp(-t*4/dur)*np.minimum(1,(dur-t)*12)
  layer(sec,sig);layer(sec+beat*.75,sig*.18);layer(sec+beat*1.5,sig*.075)
 for j in range(8):
  base=j*beat*4; ch=chords[j%4]
  for i,m in enumerate(ch):
   key(base+i*.022,m,beat*6,.091,True)
  for q in [0,2.5]:key(base+beat*q,ch[0]-12,beat*1.9,.16)
  for q,note in enumerate(([2,3,4,1],[4,3,1,2],[1,3,2,4],[3,2,1,0])[j%4]):
   if k and q==2:continue
   key(base+beat*([.5,1.75,2,3.5][q] if not k else [.0,1.5,2,3.25][q]),ch[note]+12+(12 if j==6 and q==1 else 0),beat*2.3,.095)
  for i in range(8):
   sec=base+beat*i/2
   if i in [0,5,6] and not k or k and i in [0,5]:
    t=np.arange(int(sr*.38))/sr
    layer(sec,.4*np.sin(2*np.pi*(52*t+1.4*(1-np.exp(-t*61))))*np.exp(-t*17))
   if i in (2,6):
    t=np.arange(int(sr*.18))/sr
    noise=np.diff(rng.normal(size=len(t)+1))
    layer(sec,.045*(noise+np.sin(2*np.pi*182*t))*np.exp(-t*29))
   if i%2 or not k:
    t=np.arange(int(sr*.08))/sr
    layer(sec,.015*np.diff(rng.normal(size=len(t)+1))*np.exp(-t*(77 if i!=7 else 39)))
 buf=np.tanh(buf*1.35)
 subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(sr),'-ac','1','-i','pipe:','-codec:a','libmp3lame','-b:a','96k',str(out/(title+'.mp3'))],input=buf.astype('<f4').tobytes(),check=True)
