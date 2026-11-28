"""Deterministic original sound effects. Requires numpy and ffmpeg; no external samples."""
from pathlib import Path
import numpy as np, wave, subprocess, json, shutil, tempfile
ROOT=Path(__file__).resolve().parents[2]
OUT=ROOT/'src/main/resources/assets/mcanomalyarchives_audio'
(OUT/'sounds').mkdir(parents=True,exist_ok=True)
RATE=24000
SPECS={'earth_charge':(2.0,48,96),'earth_blast':(5.8,100,24),'infection':(.32,960,170),'tree_shift':(2.4,75,35),'purple_strike':(.45,240,55)}
all_samples={}
for index,(name,(duration,f0,f1)) in enumerate(SPECS.items()):
 t=np.arange(int(RATE*duration))/RATE;u=t/duration
 rng=np.random.default_rng(9300+index);noise=rng.normal(0,1,len(t))
 low=np.convolve(noise,np.ones(63)/63,mode='same')*3
 phase=2*np.pi*(f0*t+(f1-f0)*t*t/(2*duration))
 tone=np.sin(phase)+.24*np.sin(phase*2.013)
 if name=='earth_charge': env=np.sin(np.pi*u)**.7; signal=(tone*.6+low*.5)*(0.65+.35*np.sin(2*np.pi*(3*t+2*t*t)))*env
 elif name=='earth_blast':
  # Pressure front, tearing midrange, several secondary detonations, rolling low tail.
  body=np.sin(2*np.pi*(35*t+35*(1-np.exp(-t*12))/12))*np.exp(-t*1.6)
  air=np.convolve(noise,np.ones(9)/9,mode='same')
  signal=body*.85+air*.9*np.exp(-t*5)+low*.65*np.exp(-t*.55)
  for delay,gain in [(.12,.55),(.3,.35),(.58,.25),(1.0,.18),(1.6,.12)]:
   dt=np.maximum(0,t-delay);signal+=gain*(low+air*.4)*np.exp(-dt*3)*(t>=delay)
  signal=np.tanh(signal*1.8)
 elif name=='tree_shift':
  # Irregular dirt/stone fractures, granular debris and a broad rumble; no sustained pitched drone.
  grit=noise-np.convolve(noise,np.ones(15)/15,mode='same')
  signal=low*.65*np.exp(-t*1.4)
  for onset,gain in zip([.025,.09,.19,.31,.48,.7,1.02,1.36,1.72],[.8,.6,.7,.55,.65,.4,.3,.23,.12]):
   dt=np.maximum(0,t-onset)
   signal+=(grit*.3+low)*gain*np.exp(-dt*22)*(t>=onset)
  signal+=np.sin(2*np.pi*39*t)*.12*np.exp(-t*2)
 elif name=='infection': signal=(np.sin(phase+3*np.sin(2*np.pi*37*t))*.3+noise*.12)*(np.sin(2*np.pi*27*t)>-.3)*np.exp(-u*3)
 elif name in ['name_change','cloud_release']: signal=(tone*.25+low*.65)*np.sin(np.pi*u)**1.3
 else: signal=(tone*.45+low*.65+noise*.07)*np.exp(-u*4)
 # Soft onset/tail and zero DC; preserve quiet gaps and cap peak below full scale.
 signal-=np.mean(signal);signal*=np.minimum(1,t/.012)*np.minimum(1,(duration-t)/.09)
 signal=signal/max(.01,np.max(np.abs(signal)))*(.23 if name=="infection" else .85 if name=="earth_blast" else .72)
 all_samples[name]=signal
 with tempfile.TemporaryDirectory() as temp:
  wav=Path(temp)/'sound.wav'
  with wave.open(str(wav),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(RATE);w.writeframes((signal*32767).astype('<i2').tobytes())
  subprocess.run([shutil.which('ffmpeg'),'-hide_banner','-loglevel','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','5',str(OUT/'sounds'/f'{name}.ogg')],check=True)
definitions={k:{'sounds':[{'name':f'mcanomalyarchives_audio:{k}','stream':False}]} for k in SPECS}
if (OUT/'sounds/poppy_scream.ogg').exists():
 definitions['poppy_scream']={'sounds':[{'name':'mcanomalyarchives_audio:poppy_scream','stream':False}]}
(OUT/'sounds.json').write_text(json.dumps(definitions,indent=2)+'\n')
preview=ROOT/'previews/audio';preview.mkdir(parents=True,exist_ok=True)
with wave.open(str(preview/'anomaly-sounds-demo.wav'),'wb') as w:
 w.setnchannels(1);w.setsampwidth(2);w.setframerate(RATE)
 for name in SPECS:
  w.writeframes((all_samples[name]*32767).astype('<i2').tobytes());w.writeframes(np.zeros(RATE//2,dtype='<i2').tobytes())
print('Generated',len(SPECS),'mono Vorbis cues and preview')
