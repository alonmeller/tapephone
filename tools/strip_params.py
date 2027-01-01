"""Drops the MethodParameters attribute that new javac versions write and older D8 versions cannot read."""
import struct, sys
def strip(path):
    b=open(path,'rb').read(); p=8; n=struct.unpack_from('>H',b,p)[0]; p+=2; utf={}; i=1
    while i<n:
        t=b[p]
        if t==1: l=struct.unpack_from('>H',b,p+1)[0]; utf[i]=b[p+3:p+3+l]; p+=3+l
        elif t in (3,4,9,10,11,12,17,18): p+=5
        elif t in (5,6): p+=9; i+=1
        elif t in (7,8,16,19,20): p+=3
        elif t==15: p+=4
        else: raise Exception(t)
        i+=1
    p+=6; c=struct.unpack_from('>H',b,p)[0]; p+=2+2*c; out=bytearray(b[:p]); hit=False
    for kind in range(2):
        cnt=struct.unpack_from('>H',b,p)[0]; out+=b[p:p+2]; p+=2
        for _ in range(cnt):
            head=b[p:p+6]; a=struct.unpack_from('>H',b,p+6)[0]; p+=8; keep=[]
            for _ in range(a):
                ni,l=struct.unpack_from('>HI',b,p); blob=b[p:p+6+l]; p+=6+l
                if utf.get(ni)==b'MethodParameters': hit=True
                else: keep.append(blob)
            out+=head+struct.pack('>H',len(keep))+b''.join(keep)
    out+=b[p:]
    if hit: open(path,'wb').write(out)
for f in sys.argv[1:]: strip(f)
