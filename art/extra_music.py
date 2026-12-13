"""Four original sixteen-bar instrumental miniatures. Requires NumPy and FFmpeg."""
from pathlib import Path
import numpy as np
import subprocess

output=Path(__file__).resolve().parents[1]/"web"
fs=32000
# MIDI note voicings, bottom to top. First note is also the bass.
scores=[
 ("neon",119,[(45,52,59,60,64),(41,48,55,57,60),(48,55,59,62,64),(43,50,57,59,62)]),
 ("rain",82,[(50,57,60,64,65),(43,50,57,59,64),(48,55,59,62,64),(45,52,55,60,64)]),
 ("metro",132,[(42,49,52,57,61),(50,57,61,64,66),(45,52,56,59,61),(40,47,54,56,59)]),
 ("luna",74,[(46,53,57,60,62),(48,55,58,62,65),(45,52,55,60,64),(50,57,60,65,69)])]
for k,(title,bpm,chords) in enumerate(scores):
    rng=np.random.default_rng(630+k)
    beat=60/bpm
    size=round(beat*64*fs)
    data=np.zeros((size,2))
    def mix(pos,x,pan=0):
        off=round(pos*beat*fs)
        n=min(size-off,len(x))
        if n>0:
            data[off:off+n,0]+=x[:n]*np.sqrt(1-pan)
            data[off:off+n,1]+=x[:n]*np.sqrt(1+pan)
    def note(pos,midi,beats,gain,kind,pan=0):
        t=np.arange(round(fs*beats*beat))/fs
        phase=2*np.pi*440*2**((midi-69)/12)*t
        attack,decay=.009,3
        if kind=='pad':
            attack,decay=.18,1.8
            x=(np.sin(phase)+.6*np.sin(phase*.996)+.6*np.sin(phase*1.004))*.55
            x*=1-.26*np.exp(-((t%beat)/.093)**2)
        elif kind=='bass':
            x=np.sin(phase)+.19*np.sin(2*phase)+.045*np.sin(3*phase)
            decay=1.8
        elif kind=='bell':
            x=np.sin(phase+np.sin(2.005*phase)*1.2*np.exp(-t*7))+.21*np.sin(3.01*phase)*np.exp(-t*5)
            decay=4
        elif kind=='pluck':
            x=np.tanh(1.5*np.sin(phase+.26*np.sin(phase*2)*np.exp(-t*9)))+.15*np.sin(2*phase)
            decay=4.5
        else:
            x=np.sin(phase)+.25*np.sin(phase*2.002)+.15*np.sin(3*phase)*np.exp(-t*7)
        x*=gain*np.minimum(t/attack,1)*np.exp(-decay*t/(beats*beat))*np.clip((beats*beat-t)*15,0,1)
        mix(pos,x,pan)
        if kind in ('bell','pluck','keys'):
            mix(pos+.75,.21*x,-.6);mix(pos+1.5,.12*x,.65)
    def drum(pos,voice,vel=1):
        t=np.arange(round(fs*.35))/fs
        noise=np.diff(rng.standard_normal(len(t)+1))
        if voice=='kick': x=.42*np.sin(2*np.pi*((50+2*k)*t+1.9*(1-np.exp(-t*48))))*np.exp(-t*14)
        elif voice=='snap':
            x=(.077*noise+.12*np.sin(2*np.pi*195*t))*np.exp(-t*36)
            x+=.034*noise*np.exp(-((t-.024)/.014)**2)
        else: x=.039*noise*np.exp(-t*(46 if voice=='open' else 118))
        mix(pos,x*vel*np.clip(t*1400,0,1),0 if voice=='kick' else rng.uniform(-.24,.24))
    for bar in range(16):
        base=bar*4
        ch=chords[bar%4]
        final=bar==15
        # A quiet opening and a different voicing in the middle phrase.
        for i,m in enumerate(ch[1:]):
            note(base+i*.032,m+(12 if 8<=bar<12 and i==0 else 0),5.1,.075,'keys' if k==1 else 'pad',-.5+i/3)
        bass=([0,1.5,2.5,3.5],[0,2.6],[0,.75,1.5,2.5,3.25],[0])[k]
        for j,q in enumerate(bass):
            note(base+q,ch[0]-12+(12 if j==3 else 0),1.15 if k in (0,2) else 2.7,.205,'bass')
        pulses=([0,.75,1.5,2.5,3,3.5],[0,1.5,2,3.25],[.5,1,1.75,2.25,3,3.5],[0,1.5,2.75])[k]
        melody=([3,4,2,1,3,2],[4,2,3,4,1,3],[2,3,4,2,3,1],[4,3,2,3,1,2])[bar%4]
        for j,q in enumerate(pulses):
            if (bar in (3,7,15) and q>=2.5) or (8<=bar<10 and j%2):continue
            degree=melody[(j+2*(bar//4))%len(melody)]
            note(base+q,ch[degree]+12, [1.8,2.7,1.25,4.4][k],.105,('pluck','keys','bell','bell')[k],.21*(-1)**j)
        if k==3:
            for j in range(6):
                note(base+(j+1)*.5,ch[[1,2,3,4,3,2][j]],2.7,.042,'keys',.32*(-1)**j)
        elif not final and (bar>0 or k==2):
            for q in ([0,1,2,3],[0,2.5],[0,1.75,2.5,3.5])[k]:
                drum(base+q,'kick',.72 if k==1 else 1)
            for q in (1,3):drum(base+q,'snap',.54 if k==1 else .84)
            for j in range(8):
                drum(base+j*.5+(.067 if k==1 and j%2 else 0),'open' if j in (3,7) else 'hat',.32 if j%2==0 else .55)
            if bar in (3,7,11):drum(base+3.75,'snap',.38)
    # Soft stereo reflections and a short tail.
    for dt,gain in ((.051,.11),(.121,.06),(.186,.04)):
        n=round(dt*fs)
        data[n:]+=data[:-n,::-1]*gain
    data[-fs*2:]*=np.linspace(1,0,fs*2)[:,None]
    data=np.tanh(data*1.5)
    data*=.83/np.max(abs(data))
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(fs),'-ac','2','-i','pipe:',
        '-c:a','libmp3lame','-b:a','112k','-metadata','title='+title.capitalize(),str(output/(title+'.mp3'))],
        input=data.astype('<f4').tobytes(),check=True)
    print(title,round(len(data)/fs,2),'s',round(10*np.log10(np.mean(data**2)),1),'dB RMS')
