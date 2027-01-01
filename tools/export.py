# finished renders -> pictures for the app
import os, sys; from PIL import Image; import numpy as np
F="/home/claude/walk/f/"; G="/home/claude/walk/g/"; O="/home/claude/tapephone/app/assets/"; os.makedirs(O+"walk",exist_ok=True); os.makedirs(O+"shop",exist_ok=True)
def over(p,c=(5,5,5)): a=Image.open(p).convert("RGBA"); b=Image.new("RGB",a.size,c); b.paste(a,(0,0),a); return b
def have(p): return os.path.exists(p)
if have(F+"open.png"): over(F+"open.png").save(O+"walk/body.webp",quality=95,method=6)
if have(F+"pressed.png"): over(F+"pressed.png").save(O+"walk/keys.webp",quality=95,method=6)
if have(F+"door0.png"): Image.open(F+"door0.png").save(O+"walk/door.webp",quality=93,alpha_quality=92,method=6)
if have(F+"knob.png"):
    k=np.array(Image.open(F+"knob.png").convert("RGBA")); ys,xs=np.where(k[...,3]>120); x0,x1,y0,y1=xs.min()-34,xs.max()+46,ys.min()-30,ys.max()+46; m=np.zeros(k.shape[:2]); m[max(0,y0):y1,max(0,x0):x1]=1; k[...,3]=(k[...,3]*m).astype("uint8"); k[k[...,3]<3]=0; print("knob",x0,y0,x1,y1,k.shape); Image.fromarray(k).save(O+"walk/knob.webp",quality=92,method=6)
if have(F+"mask.png"): Image.open(F+"mask.png").convert("L").resize((600,1560),Image.LANCZOS).convert("RGB").save(O+"walk/mask.webp",quality=80,method=6)
for i,a in enumerate((7,16,27,40,54,69,84,97,108),1):
    if have(F+f"d{a}.png"):
        q=np.array(Image.open(F+f"d{a}.png").convert("RGBA")).astype(float); n=q.shape[0]; y=np.arange(n); s=lambda v: np.clip(v,0,1)**2*(3-2*np.clip(v,0,1)); q[...,3]*=(s(y/58)*s((n-1-y)/70))[:,None]   # the shadow of the lid fades out before the picture ends
        Image.fromarray(q.astype("uint8")).save(O+f"walk/d{i}.webp",quality=82,alpha_quality=90,method=6)
for f in sorted(os.listdir(O+"walk")): print(f, Image.open(O+"walk/"+f).size, os.path.getsize(O+"walk/"+f)//1024,"KB")
def roll(p,off):
    a=np.array(Image.open(p).convert("RGB")).astype(float); w=a.shape[1]; sky=np.median(a[:,int(w*.0365)],axis=0)   # between the cards and the sides one looks into the bin: that is dark
    for x0,x1 in ((int(w*.027),int(w*.046)),(int(w*.954),int(w*.973))):
        k=a[:,x0:x1]; m=np.clip(1-np.abs(k-sky).max(-1)/22,0,1)[...,None]; a[:,x0:x1]=k*(1-m)+np.array([26.,19.,13.])*m
    a=np.roll(a,-off,axis=0); z=a.shape[0]-off; b=a.copy()                                  # where the picture wraps around, the grain of the side boards is led over
    for x0,x1 in ((0,int(w*.031)),(int(w*.970),w)):
        for i in range(30): t=.5*(1-i/30)**2; a[z+i,x0:x1]=b[z+i,x0:x1]*(1-t)+b[z-1-i,x0:x1]*t; a[z-1-i,x0:x1]=b[z-1-i,x0:x1]*(1-t)+b[z+i,x0:x1]*t
    return Image.fromarray(a.clip(0,255).astype("uint8"))
if have(G+"shelf.png"):
    a=np.array(Image.open(G+"shelf.png").convert("RGB")).astype(float); w=a.shape[1]; top=int(a.shape[0]*.8615)
    for i in range(-4,5):                       # the narrow gaps between the boards at the back are dark, not open to the sky
        c=(i*1.42+.2+.71)/7.8*w+w/2
        for x in range(int(c)-2,int(c)+4):
            if 3<=x<w-3: k=max(0,1-abs(x+.5-c)/2.1); side=(a[:top,x-3 if x+.5<c else x+3]); a[:top,x]=side*(1-.80*k)
    Image.fromarray(a.clip(0,255).astype("uint8")).save(O+"shop/shelf.webp",quality=90,method=6)
for i in range(3):
    if have(G+f"sleeve{i}.png"):
        a=np.array(Image.open(G+f"sleeve{i}.png").convert("RGBA")).astype(float); h,w=a.shape[:2]; f=a[int(h*.35):int(h*.75),int(w*.12):int(w*.40),:3]; k=246/np.percentile(f.mean(-1),70); print("sleeve",i,"gain",round(k,3)); a[...,:3]=np.clip(a[...,:3]*k,0,255); Image.fromarray(a.astype("uint8")).save(O+f"shop/s{i}.webp",quality=90,alpha_quality=92,method=6)
if have(G+"crate.png"): roll(G+"crate.png",159).save(O+"shop/bin.webp",quality=90,method=6)
if have(G+"crateletter.png"): roll(G+"crateletter.png",134).save(O+"shop/letters.webp",quality=90,method=6)
if have(G+"front.png"): Image.open(G+"front.png").convert("RGB").save(O+"shop/board.webp",quality=90,method=6)
for f in sorted(os.listdir(O+"shop")): print("shop",f, Image.open(O+"shop/"+f).size, os.path.getsize(O+"shop/"+f)//1024,"KB")
