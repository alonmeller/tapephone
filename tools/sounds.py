"""All sounds are synthesised here; nothing is sampled."""
import numpy as np, wave, os
from scipy.signal import butter, sosfilt
SR=44100; rng=np.random.default_rng(5)
def t(d): return np.arange(int(SR*d))/SR
def bp(x,lo,hi,o=2): return sosfilt(butter(o,[lo,hi],'band',fs=SR,output='sos'),x)
def lp(x,f,o=2): return sosfilt(butter(o,f,'low',fs=SR,output='sos'),x)
def hp(x,f,o=2): return sosfilt(butter(o,f,'high',fs=SR,output='sos'),x)
def noise(d): return rng.standard_normal(int(SR*d))
def env(n,a,dc): x=np.arange(n)/SR; return np.minimum(1,x/max(a,1e-5))*np.exp(-np.maximum(0,x-a)/dc)
def put(buf,x,at,g=1.0):
    i=int(at*SR); n=min(len(x),len(buf)-i); buf[i:i+n]+=x[:n]*g
def hit(d,body,bdec,click_lo,click_hi,cdec,bg=1,cg=1,drop=.25):
    n=int(SR*d); x=np.arange(n)/SR; f=body*(1+drop*np.exp(-x/.012)); b=np.sin(2*np.pi*np.cumsum(f)/SR)*env(n,.0008,bdec); b2=np.sin(2*np.pi*np.cumsum(f*2.37)/SR)*env(n,.0005,bdec*.5)*.35
    c=bp(noise(d),click_lo,click_hi)*env(n,.0002,cdec); c/=np.abs(c).max()+1e-9; return (b+b2)*bg+c*cg
def save(name,x,peak=.8):
    x=x-np.mean(x); x=np.tanh(x/np.abs(x).max()*1.25); x=x/np.abs(x).max()*peak; f=int(.004*SR); x[-f:]*=np.linspace(1,0,f); w=wave.open(os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),f'app/res/raw/{name}.wav'),'wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes((x*32767).astype('<i2').tobytes()); w.close()
# key pressed down: click, thunk, latch
b=np.zeros(int(SR*.17)); put(b,hit(.05,310,.010,2200,7000,.0022,.35,.9),0); put(b,hit(.12,138,.026,700,2600,.006,1.0,.55),.014); put(b,hit(.06,520,.008,1800,5200,.0035,.30,.50),.046); save('key_down',b,.85)
# key released
b=np.zeros(int(SR*.13)); put(b,hit(.05,440,.009,2600,8000,.0025,.30,.8),0); put(b,hit(.08,205,.016,900,3200,.005,.7,.45),.011); r=np.sin(2*np.pi*1870*t(.08))*np.exp(-t(.08)/.018)*.10; put(b,r,.012); save('key_up',b,.62)
# tape goes in: slide then two knocks
b=np.zeros(int(SR*.42)); s=bp(noise(.20),900,4200)*np.hanning(int(SR*.20))**.7; put(b,s/np.abs(s).max(),0,.20); put(b,hit(.10,172,.022,600,2800,.007,.8,.6),.185); put(b,hit(.15,104,.034,450,1900,.009,1.0,.6),.232); save('tape_in',b,.8)
# compartment
b=np.zeros(int(SR*.26)); s=bp(noise(.17),1400,5200)*np.sin(np.linspace(0,np.pi,int(SR*.17)))**1.4*(1+.5*np.sin(2*np.pi*88*t(.17))); put(b,s/np.abs(s).max(),0,.26); put(b,hit(.08,260,.013,1300,4200,.004,.8,.7),.165); save('drawer',b,.6)
# paper card
n=int(SR*.30); x=np.arange(n)/SR; m=np.interp(x,[0,.03,.09,.15,.22,.30],[0,.9,.35,.75,.25,0])*(1+.35*np.repeat(rng.standard_normal(n//220+1),220)[:n]); s=hp(noise(.30)[:n],1700)*m; s=lp(s,9500); save('paper',s,.42)
# fast winding
n=int(SR*.62); x=np.arange(n)/SR; f=np.interp(x,[0,.10,.48,.62],[95,235,250,120]); ph=2*np.pi*np.cumsum(f)/SR; mot=(np.sin(ph)+.5*np.sin(2*ph+.4)+.32*np.sin(3*ph)+.2*np.sin(5.02*ph)); hiss=bp(noise(.62)[:n],1500,6000)*(1+.6*np.sin(2*np.pi*31*x)); s=mot*.16+hiss/np.abs(hiss).max()*.22; s*=np.interp(x,[0,.05,.50,.62],[0,1,.9,0]); save('wind',s,.40)
# the old player's lid springs open: latch, spring, soft stop
b=np.zeros(int(SR*.40)); put(b,hit(.05,390,.009,2400,7800,.0022,.5,.9),0); put(b,hit(.08,210,.018,900,3400,.005,.9,.5),.012); x=t(.20); sp=np.sin(2*np.pi*np.cumsum(620+260*np.exp(-x/.05))/SR)*np.exp(-x/.055)*(1+.5*np.sin(2*np.pi*46*x)); put(b,sp,.016,.13); s=bp(noise(.20),700,3000)*np.hanning(int(SR*.20)); put(b,s/np.abs(s).max(),.03,.10); put(b,hit(.11,128,.026,420,1700,.008,.55,.28),.25); save('lid_open',b,.72)
# and is pressed shut: two edges meeting, then the latch
b=np.zeros(int(SR*.32)); put(b,hit(.10,150,.020,700,2900,.006,.8,.55),0); put(b,hit(.17,92,.040,380,1600,.009,1.0,.55),.018); put(b,hit(.06,470,.010,2100,7200,.0026,.55,.95),.052); r=np.sin(2*np.pi*1420*t(.10))*np.exp(-t(.10)/.022)*.08; put(b,r,.054); save('lid_shut',b,.9)
# a record sleeve drawn out between its neighbours
n=int(SR*.34); x=np.arange(n)/SR; m=np.interp(x,[0,.04,.16,.26,.34],[0,.55,1,.5,0])*(1+.25*np.repeat(rng.standard_normal(n//340+1),340)[:n]); s=bp(noise(.34)[:n],900,6500)*m; put2=np.zeros(n); put2[:]=s/np.abs(s).max()*.5; k=hit(.05,240,.012,900,3000,.004,.6,.3); put2[int(.27*SR):int(.27*SR)+len(k)]+=k[:max(0,n-int(.27*SR))]*.5; save('sleeve',put2,.42)
