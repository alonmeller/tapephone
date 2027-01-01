import bpy, bmesh, sys, math, random
from mathutils import Vector
A=sys.argv[sys.argv.index("--")+1:]; mode=A[0]; RX=int(A[1]); spp=int(A[2]); out=A[3]
bpy.ops.wm.read_factory_settings(use_empty=True)
S=bpy.context.scene; S.render.engine='CYCLES'; C=S.cycles; C.device='CPU'; C.samples=spp; C.use_denoising=True; C.denoiser='OPENIMAGEDENOISE'
C.max_bounces=8; C.transparent_max_bounces=12; C.caustics_reflective=False; C.caustics_refractive=False; C.use_adaptive_sampling=True; C.adaptive_threshold=.02
S.render.threads_mode='FIXED'; S.render.threads=2; S.view_settings.view_transform='AgX'; S.view_settings.look='AgX - Medium High Contrast'
W,HH=7.2,18.72; S.render.resolution_x=RX; S.render.resolution_y=int(round(RX*HH/W)); S.render.resolution_percentage=100
cam=bpy.data.objects.new("cam",bpy.data.cameras.new("cam")); S.collection.objects.link(cam); S.camera=cam; D=55.0; cam.location=(0,0,D); cam.data.sensor_fit='HORIZONTAL'; cam.data.angle=2*math.atan(W/2/D); cam.data.clip_end=200
def Y(mm): return (HH*10/2-mm)/10
def link(o): S.collection.objects.link(o); return o
def lin(h): h=h.lstrip('#'); v=[int(h[i:i+2],16)/255 for i in (0,2,4)]; return tuple((x/12.92 if x<=0.04045 else ((x+0.055)/1.055)**2.4) for x in v)
def mat(name): m=bpy.data.materials.new(name); m.use_nodes=True; return m,m.node_tree,m.node_tree.nodes["Principled BSDF"]
def N(t,kind,**k):
    x=t.nodes.new(kind)
    for a,v in k.items():
        if a.startswith("i_"): x.inputs[a[2:].replace("_"," ")].default_value=v
        else: setattr(x,a,v)
    return x
def img(t,file,w,h,cx=0,cy=0):
    """an image laid over a w x h area centred on (cx,cy) in the plane of the front"""
    tc=N(t,"ShaderNodeTexCoord"); mp=N(t,"ShaderNodeMapping"); mp.inputs["Location"].default_value=(.5-cx/w,.5-cy/h,0); mp.inputs["Scale"].default_value=(1/w,1/h,1); t.links.new(tc.outputs["Object"],mp.inputs[0])
    i=N(t,"ShaderNodeTexImage"); i.image=bpy.data.images.load(file); i.image.colorspace_settings.name='Non-Color'; i.extension='EXTEND'; t.links.new(mp.outputs[0],i.inputs[0]); return i
def smooth(o,ang=40):
    for p in o.data.polygons: p.use_smooth=True
    o.data.set_sharp_from_angle(angle=math.radians(ang))
def mesh(name,bm,m,sm=None):
    me=bpy.data.meshes.new(name); bm.to_mesh(me); bm.free(); o=link(bpy.data.objects.new(name,me)); o.data.materials.append(m)
    if sm: smooth(o,sm)
    return o
def rr(cx,cy,w,h,r,n=14):
    p=[]
    for a0,sx,sy in ((0,1,1),(90,-1,1),(180,-1,-1),(270,1,-1)):
        for i in range(n+1): a=math.radians(a0+90*i/n); p.append((cx+sx*(w/2-r)+r*math.cos(a),cy+sy*(h/2-r)+r*math.sin(a)))
    return p
def sheet(name,outer,holes,z,m,thick=.12):
    """flat plate with holes"""
    cu=bpy.data.curves.new(name,'CURVE'); cu.dimensions='2D'; cu.fill_mode='BOTH'; cu.extrude=thick/2
    for ring in [outer]+holes:
        s=cu.splines.new('POLY'); s.points.add(len(ring)-1); s.use_cyclic_u=True
        for i,(x,y) in enumerate(ring): s.points[i].co=(x,y,0,1)
    o=link(bpy.data.objects.new(name,cu)); o.location=(0,0,z-thick/2); o.data.materials.append(m); return o
def loft(name,rings,m,close=True,sm=35):
    """joins rings of points (x,y,z) into a surface"""
    bm=bmesh.new(); vs=[[bm.verts.new(p) for p in r] for r in rings]; n=len(rings[0])
    for a,b in zip(vs,vs[1:]):
        for i in range(n if close else n-1): bm.faces.new((a[i],a[(i+1)%n],b[(i+1)%n],b[i]))
    bmesh.ops.recalc_face_normals(bm,faces=bm.faces); return mesh(name,bm,m,sm)
def ring(name,cx,cy,w,h,r,prof,m,sm=35):
    """a frame around a rounded rectangle; prof is a list of (outward offset, z)"""
    return loft(name,[[(x,y,z) for x,y in rr(cx,cy,w+2*d,h+2*d,max(.005,r+d),18)] for d,z in prof],m,True,sm)
def box(name,cx,cy,cz,sx,sy,sz,m,bev=.03,seg=3):
    bm=bmesh.new(); bmesh.ops.create_cube(bm,size=1); bmesh.ops.scale(bm,vec=(sx,sy,sz),verts=bm.verts); bmesh.ops.translate(bm,vec=(cx,cy,cz),verts=bm.verts); o=mesh(name,bm,m)
    if bev: b=o.modifiers.new("b",'BEVEL'); b.width=bev; b.segments=seg; b.limit_method='ANGLE'; b.harden_normals=True
    for p in o.data.polygons: p.use_smooth=True
    return o
def cyl(name,cx,cy,z0,z1,r,m,bev=.02,n=48,r2=None):
    bm=bmesh.new(); bmesh.ops.create_cone(bm,cap_ends=True,segments=n,radius1=r,radius2=r if r2 is None else r2,depth=z1-z0); bmesh.ops.translate(bm,vec=(cx,cy,(z0+z1)/2),verts=bm.verts); o=mesh(name,bm,m)
    if bev: b=o.modifiers.new("b",'BEVEL'); b.width=bev; b.segments=3; b.limit_method='ANGLE'; b.harden_normals=True
    for p in o.data.polygons: p.use_smooth=True
    return o
FD="/home/claude/tapephone/app/assets/fonts/"
def text(s,x,y,z,size,m,font,align='LEFT',rot=0,ext=.0,space=1.0,bev=0):
    c=bpy.data.curves.new("t",'FONT'); c.font=bpy.data.fonts.load(FD+font+".ttf",check_existing=True); c.body=s; c.size=size; c.align_x=align; c.align_y='CENTER'; c.extrude=ext; c.bevel_depth=bev; c.space_character=space; c.materials.append(m); o=link(bpy.data.objects.new("t",c)); o.location=(x,y,z); o.rotation_euler=(0,0,rot); return o

# ---- materials ---------------------------------------------------------------------------------------
def alu(name,col='#cfc9be',rough=.30,brush=1.0,aniso=.72,wear=True,axis=0):
    m,t,b=mat(name); b.inputs["Metallic"].default_value=1; b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Anisotropic"].default_value=aniso
    tg=N(t,"ShaderNodeCombineXYZ"); tg.inputs[axis].default_value=1; t.links.new(tg.outputs[0],b.inputs["Tangent"])
    tc=N(t,"ShaderNodeTexCoord"); mp=N(t,"ShaderNodeMapping"); mp.inputs["Scale"].default_value=(.55,105,1) if axis==0 else (105,.55,1); t.links.new(tc.outputs["Object"],mp.inputs[0])
    n=N(t,"ShaderNodeTexNoise",i_Scale=1,i_Detail=4,i_Roughness=.62); t.links.new(mp.outputs[0],n.inputs["Vector"])
    mp2=N(t,"ShaderNodeMapping"); mp2.inputs["Scale"].default_value=(.10,26,1) if axis==0 else (26,.10,1); t.links.new(tc.outputs["Object"],mp2.inputs[0]); n2=N(t,"ShaderNodeTexNoise",i_Scale=1,i_Detail=2); t.links.new(mp2.outputs[0],n2.inputs["Vector"])
    r=N(t,"ShaderNodeMapRange"); r.inputs[1].default_value=.25; r.inputs[2].default_value=.75; r.inputs[3].default_value=rough-.07*brush; r.inputs[4].default_value=rough+.10*brush; t.links.new(n.outputs[0],r.inputs[0]); ro=r.outputs[0]
    hue=N(t,"ShaderNodeMix",data_type='RGBA'); hue.inputs[6].default_value=(*lin(col),1); k=lin(col); hue.inputs[7].default_value=(k[0]*.86,k[1]*.86,k[2]*.87,1); mr=N(t,"ShaderNodeMapRange"); mr.inputs[1].default_value=.35; mr.inputs[2].default_value=.7; t.links.new(n2.outputs[0],mr.inputs[0]); t.links.new(mr.outputs[0],hue.inputs[0]); co=hue.outputs[2]
    bp=N(t,"ShaderNodeBump",i_Strength=.10*brush,i_Distance=.003); t.links.new(n.outputs[0],bp.inputs["Height"]); no=bp.outputs[0]
    if wear:
        s=img(t,"/home/claude/walk/scr_body.png",W,HH); g=img(t,"/home/claude/walk/smudge.png",W,HH); ad=N(t,"ShaderNodeMath",operation='MULTIPLY_ADD'); ad.inputs[1].default_value=.11; t.links.new(g.outputs[0],ad.inputs[0]); t.links.new(ro,ad.inputs[2]); ro=ad.outputs[0]
        b2=N(t,"ShaderNodeBump",i_Strength=.34,i_Distance=.004); b2.invert=True; t.links.new(s.outputs[0],b2.inputs["Height"]); t.links.new(no,b2.inputs["Normal"]); no=b2.outputs[0]
        ao=N(t,"ShaderNodeAmbientOcclusion"); ao.inputs["Distance"].default_value=.16; ao.samples=6; aa=N(t,"ShaderNodeMapRange"); aa.inputs[1].default_value=.35; aa.inputs[2].default_value=.85; aa.inputs[3].default_value=.55; aa.inputs[4].default_value=1; t.links.new(ao.outputs["AO"],aa.inputs[0]); mu=N(t,"ShaderNodeMix",data_type='RGBA',blend_type='MULTIPLY'); mu.inputs[0].default_value=1; t.links.new(co,mu.inputs[6]); t.links.new(aa.outputs[0],mu.inputs[7]); co=mu.outputs[2]
    t.links.new(co,b.inputs["Base Color"]); t.links.new(ro,b.inputs["Roughness"]); t.links.new(no,b.inputs["Normal"]); return m
def plastic(name,col,rough=.38,grain=.0,spec=.5,coat=0):
    m,t,b=mat(name); b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; b.inputs["Specular IOR Level"].default_value=spec; b.inputs["Coat Weight"].default_value=coat
    if grain: tc=N(t,"ShaderNodeTexCoord"); n=N(t,"ShaderNodeTexNoise",i_Scale=95,i_Detail=2); t.links.new(tc.outputs["Object"],n.inputs["Vector"]); bp=N(t,"ShaderNodeBump",i_Strength=grain,i_Distance=.004); t.links.new(n.outputs[0],bp.inputs["Height"]); t.links.new(bp.outputs[0],b.inputs["Normal"])
    return m
def metal(name,col,rough): m,t,b=mat(name); b.inputs["Metallic"].default_value=1; b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; return m
def glow(name,col,s): m=bpy.data.materials.new(name); m.use_nodes=True; t=m.node_tree; t.nodes.clear(); e=N(t,"ShaderNodeEmission"); e.inputs[0].default_value=(*lin(col),1); e.inputs[1].default_value=s; o=N(t,"ShaderNodeOutputMaterial"); t.links.new(e.outputs[0],o.inputs[0]); return m
def pane():
    """thin window: lets everything through, mirrors a little, has fine scratches"""
    m=bpy.data.materials.new("pane"); m.use_nodes=True; t=m.node_tree; t.nodes.clear(); o=N(t,"ShaderNodeOutputMaterial"); tr=N(t,"ShaderNodeBsdfTransparent"); tr.inputs[0].default_value=(.90,.905,.90,1); g=N(t,"ShaderNodeBsdfGlossy"); g.inputs["Roughness"].default_value=.012; fr=N(t,"ShaderNodeFresnel",i_IOR=1.49); s=img(t,"/home/claude/walk/scr_glass.png",6.2,9.2,0,Y(75.5)); k=N(t,"ShaderNodeMath",operation='MULTIPLY_ADD'); k.inputs[1].default_value=.16; t.links.new(s.outputs[0],k.inputs[0]); mu=N(t,"ShaderNodeMath",operation='MULTIPLY'); mu.inputs[1].default_value=1.5; t.links.new(fr.outputs[0],mu.inputs[0]); t.links.new(mu.outputs[0],k.inputs[2]); cl=N(t,"ShaderNodeClamp"); t.links.new(k.outputs[0],cl.inputs[0])
    sm=img(t,"/home/claude/walk/smudge.png",6.2,9.2,0,Y(75.5)); ra=N(t,"ShaderNodeMapRange"); ra.inputs[3].default_value=.008; ra.inputs[4].default_value=.10; t.links.new(sm.outputs[0],ra.inputs[0]); t.links.new(ra.outputs[0],g.inputs["Roughness"])
    mx=N(t,"ShaderNodeMixShader"); t.links.new(cl.outputs[0],mx.inputs[0]); t.links.new(tr.outputs[0],mx.inputs[1]); t.links.new(g.outputs[0],mx.inputs[2]); t.links.new(mx.outputs[0],o.inputs[0]); return m

ALU=alu("alu"); EDGE=alu("edge",rough=.26,brush=.25,aniso=.3); CHAM=metal("cham",'#e9e4da',.16); BLACK=plastic("black",'#161514',.42,.12); DARK=plastic("dark",'#0b0b0b',.55,.2); INK=plastic("ink",'#17150f',.5); GOLDINK=plastic("silverink",'#cfcac0',.5)
KEYM=plastic("key",'#25221f',.27,.05,.6); PLAYM=plastic("play",'#dd4a1c',.30,.05,.5); STEEL=metal("steel",'#b9b7b1',.28); CHROME=metal("chrome",'#eceae6',.07); RUBBER=plastic("rubber",'#1b1a19',.72,.3); WHITE=plastic("white",'#d8d4c8',.4)
DX,DY,DW,DH=0,Y(75.5),6.2,9.2                       # door
WX,WY,WW,WH=0,DY,5.62,8.72                          # window and well
body=[]; door=[]
def B(o): body.append(o); return o
def Dr(o): door.append(o); return o

def build_body(pressed=False,knob=True,only_knob=False):
    KY,KH=Y(171.5),1.9; slot=(-2.0,Y(9.3),2.25,.26)
    if not only_knob:
        holes=[rr(WX,WY,WW+.16,WH+.16,.42),rr(0,KY,6.66,KH+.16,.22),rr(slot[0],slot[1],slot[2],slot[3],.13),rr(.98,Y(9.3),.26,.26,.129)]
        B(sheet("plate",rr(0,0,W-.6,HH-.6,.42),holes,0,ALU,.10)); q=[(-.3+.3*math.sin(a),-.3+.3*math.cos(a)) for a in [math.radians(90*i/10) for i in range(11)]]
        B(ring("edge",0,0,W,HH,.70,[(d,z) for d,z in q]+[(0,-2.5)],EDGE,50)); 
        for i,(cx,cy,w,h,r) in enumerate([(WX,WY,WW+.16,WH+.16,.42),(0,KY,6.66,KH+.16,.22),(slot[0],slot[1],slot[2],slot[3],.13)]): B(ring(f"lip{i}",cx,cy,w,h,r,[(.0,0),(-.06,-.045),(-.06,-.3)],CHAM,30))
        # well
        B(ring("wall",WX,WY,WW+.08,WH+.08,.40,[(0,-.05),(0,-1.45)],BLACK)); B(box("floor",WX,WY,-1.5,WW+.3,WH+.3,.1,BLACK,0))
        hx=.176; 
        for s in (1,-1):
            y=WY+s*1.785; B(cyl("base",hx,y,-1.46,-1.30,.62,DARK,.03)); B(cyl("sp",hx,y,-1.45,-.62,.235,WHITE,.03)); B(cyl("tip",hx,y,-.62,-.50,.235,WHITE,0,48,.10))
            for a in range(3): o=B(box("fin",0,0,0,.30,.085,.62,WHITE,.02)); o.location=(hx+.25*math.cos(a*2.094+s*.5),y+.25*math.sin(a*2.094+s*.5),-.98); o.rotation_euler=(0,0,a*2.094+s*.5)
        B(box("plate2",-2.22,WY,-1.42,.98,5.3,.05,STEEL,.01)); B(box("head",-2.28,WY,-.98,.62,.92,.78,CHROME,.06,4)); B(box("headslot",-1.965,WY,-.98,.02,.60,.34,DARK,0)); B(box("headbase",-2.38,WY,-1.33,.9,1.3,.14,BLACK,.02))
        for s in (1,-1): B(cyl("roll",-2.20,WY+s*1.30,-1.35,-.62,.36,RUBBER,.04)); B(cyl("axle",-2.20,WY+s*1.30,-.66,-.56,.09,CHROME,.01)); B(cyl("cap",-1.74,WY+s*1.56,-1.4,-.58,.055,CHROME,.008)); B(cyl("pin",1.95,WY+s*2.9,-1.45,-.95,.14,BLACK,.02)); B(cyl("scr",-2.45,WY+s*2.35,-1.40,-1.36,.15,STEEL,.01)); B(box("cr1",-2.45,WY+s*2.35,-1.355,.2,.035,.02,DARK,0)); B(box("cr2",-2.45,WY+s*2.35,-1.355,.035,.2,.02,DARK,0))
        B(box("note",1.72,WY,-1.445,.9,2.3,.012,WHITE,0)); text("MODEL TP-1   DC 3V",1.90,WY,-1.437,.19,INK,"print_a",'CENTER',-math.pi/2,0,1.1); text("SERIAL No. 120784",1.55,WY,-1.437,.15,INK,"print_a",'CENTER',-math.pi/2,0,1.1)
        # key bed and keys
        B(ring("kwall",0,KY,6.58,KH+.08,.2,[(0,-.05),(0,-.9)],DARK)); B(box("kfloor",0,KY,-.95,6.8,2.2,.1,DARK,0))
        for i in range(5):
            x=(i-2)*1.31; w,h=1.245,KH; bm=bmesh.new(); nx,ny=10,26; g=[[bm.verts.new((x-w/2+w*a/nx,-h/2+h*b/ny,.33-.075*(1-(2*b/ny-1)**2)+.02*(b/ny-.5))) for a in range(nx+1)] for b in range(ny+1)]
            for b in range(ny):
                for a in range(nx): bm.faces.new((g[b][a],g[b][a+1],g[b+1][a+1],g[b+1][a]))
            per=[g[0][a] for a in range(nx+1)]+[g[b][nx] for b in range(1,ny+1)]+[g[ny][a] for a in range(nx-1,-1,-1)]+[g[b][0] for b in range(ny-1,0,-1)]; low=[bm.verts.new((v.co.x,v.co.y,-.8)) for v in per]; n=len(per)
            for a in range(n): bm.faces.new((per[(a+1)%n],per[a],low[a],low[(a+1)%n]))
            o=B(mesh(f"key{i}",bm,PLAYM if i==1 else KEYM)); bv=o.modifiers.new("b",'BEVEL'); bv.width=.07; bv.segments=5; bv.limit_method='ANGLE'; bv.angle_limit=math.radians(40); bv.harden_normals=True
            for p in o.data.polygons: p.use_smooth=True
            o.location=(0,KY,0)
            if pressed: o.location=(0,KY,-.17); o.rotation_euler=(math.radians(4.2),0,0)
        # slider slot, lamp, print
        B(box("slotfloor",slot[0],slot[1],-.28,slot[2]+.1,slot[3]+.1,.05,DARK,0)); B(ring("lampring",.98,Y(9.3),.26,.26,.129,[(.045,.0),(.03,.03),(-.01,.03),(-.02,-.1)],CHROME)); B(cyl("lamp",.98,Y(9.3),-.2,-.02,.125,plastic("led",'#5d0f0a',.12,0,.6,.6),.03))
        for i in range(11): B(box("tick",slot[0]-.9+i*.18,Y(6.55),.0015,.022,.11 if i%5==0 else .065,.003,INK,0))
        text("0",slot[0]-.9,Y(5.15),.003,.135,INK,"print_a",'CENTER'); text("10",slot[0]+.9,Y(5.15),.003,.135,INK,"print_a",'CENTER'); text("VOLUME",slot[0],Y(12.85),.003,.15,INK,"print_a",'CENTER',0,0,1.25)
        text("BATT",.98,Y(12.85),.003,.13,INK,"print_a",'CENTER',0,0,1.15); text("ןופייט",3.02,Y(9.2),.003,1.02,INK,"print_b",'RIGHT',0,0,1.02)
        text("STEREO CASSETTE PLAYER",-3.36,DY,.003,.135,INK,"print_a",'CENTER',math.pi/2,0,1.45); text("OPEN",3.37,DY+.0,.003,.135,INK,"print_a",'CENTER',-math.pi/2,0,1.3)
        bm=bmesh.new(); vs=[bm.verts.new(p) for p in ((3.32,DY-.42,.003),(3.43,DY-.42,.003),(3.375,DY-.54,.003))]; bm.faces.new(vs); B(mesh("arrow",bm,INK))
    if knob or only_knob:
        o=B(box("knob",slot[0],slot[1],.075,.46,.60,.25,KEYM,.05,4)); o.name="knob"
        for k in range(5): q=B(box("rib",slot[0]-.14+k*.07,slot[1],.205,.03,.50,.03,KEYM,.012,2))
        q=B(box("mark",slot[0],slot[1],.222,.028,.52,.006,WHITE,0))

def build_door(theta):
    FR=alu("doorframe",'#c9c3b8',.24,.5,.4,False)
    Dr(ring("frame",DX,DY,DW,DH,.55,[(-.16,-.02),(-.16,.17),(-.13,.20),(-.05,.215),(-.015,.20),(0,.165),(0,-.02)],FR,40)); BORD=plastic("bord",'#0d0c0c',.35,0,.5)
    Dr(sheet("border",rr(DX,DY,DW-.3,DH-.3,.42),[rr(WX,WY,5.32,8.42,.34)],.125,BORD,.02)); Dr(sheet("under",rr(DX,DY,DW-.3,DH-.3,.42),[rr(WX,WY,5.40,8.50,.34)],.02,DARK,.10))
    bm=bmesh.new(); bm.faces.new([bm.verts.new((x,y,.168)) for x,y in rr(DX,DY,DW-.3,DH-.3,.42)]); Dr(mesh("pane",bm,pane()))
    for sx in (1,-1):
        for sy in (1,-1): x,y=DX+sx*2.80,DY+sy*4.30; Dr(cyl("ds",x,y,.16,.19,.085,STEEL,.012)); a=random.random()*3; 
    p=bpy.data.objects.new("hinge",None); link(p); p.location=(DX+DW/2-.06,DY,.0); bpy.context.view_layer.update()
    for o in door: o.parent=p; o.matrix_parent_inverse=p.matrix_world.inverted()
    p.rotation_euler=(0,math.radians(theta),0)

def card(name,file_or_fn,z,w,h,s,cx=0,cy=0):
    """a big studio card behind the camera: what shiny parts mirror"""
    m=bpy.data.materials.new(name); m.use_nodes=True; t=m.node_tree; t.nodes.clear(); o=N(t,"ShaderNodeOutputMaterial"); e=N(t,"ShaderNodeEmission"); e.inputs[1].default_value=s; tc=N(t,"ShaderNodeTexCoord"); i=N(t,"ShaderNodeTexImage"); i.image=bpy.data.images.load(file_or_fn); i.image.colorspace_settings.name='Linear Rec.709'; i.extension='EXTEND'; t.links.new(tc.outputs["UV"],i.inputs[0]); t.links.new(i.outputs[0],e.inputs[0]); t.links.new(e.outputs[0],o.inputs[0])
    bpy.ops.mesh.primitive_plane_add(size=1,location=(cx,cy,z)); p=bpy.context.object; p.scale=(w,h,1); p.data.materials.append(m); p.visible_camera=False; p.visible_shadow=False; return p
def area(loc,tgt,size,power,col,sy=None):
    l=bpy.data.lights.new("a",'AREA'); l.energy=power; l.color=lin(col); l.size=size
    if sy: l.shape='RECTANGLE'; l.size_y=sy
    o=link(bpy.data.objects.new("a",l)); o.location=loc; o.rotation_euler=(Vector(tgt)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); o.visible_camera=False; return o
w=bpy.data.worlds.new("w"); S.world=w; w.use_nodes=True; w.node_tree.nodes["Background"].inputs[0].default_value=(*lin('#8c93a0'),1); w.node_tree.nodes["Background"].inputs[1].default_value=.34
def studio(glass=False):
    card("c1","/home/claude/walk/card_glass.png" if glass else "/home/claude/walk/card_metal.png",30,26,40,1.0 if glass else 2.5)
    area((-10,15,13),(-.5,1,0),5,1500 if not glass else 900,'#fff0dc'); area((12,-4,17),(0,-3,0),9,420,'#dbe6ff'); area((0,-19,9),(0,-8,0),9,420,'#ffe6c8',2.2); area((0,17,7),(0,7,0),9,300,'#fff6ea',2)
    if not glass: area((0,-2.0,21),(0,-7.6,0),15,900,'#fff3e2',1.9); area((0,-17.5,15),(0,-7.8,0),13,260,'#ffeedd',1.2)
    area((-11,0,1.6),(-3,0,-.2),1.1,420,'#fff4e6',24); area((11,0,1.6),(3,0,-.2),1.1,300,'#eaf1ff',24)
if mode in ("open","pressed"):
    build_body(mode=="pressed",False); studio(); S.render.film_transparent=True
elif mode=="mask":
    build_body(False,False); one,zero=glow("one",'#ffffff',1),glow("zero",'#000000',0); S.view_settings.view_transform='Standard'; S.view_settings.look='None'; C.use_denoising=False; w.node_tree.nodes["Background"].inputs[1].default_value=0
    for o in S.collection.objects:
        if hasattr(o.data,"materials") and o.data.materials: k=o.data.materials[0].name; o.data.materials[0]=one if k in ("alu","edge") else zero
elif mode=="knob":
    build_body(False,True); S.render.film_transparent=True
    for o in body:
        if o.name.split(".")[0] not in ("knob","rib","mark"): o.is_shadow_catcher=True
    for o in S.collection.objects:
        if o.type=='FONT': o.hide_render=True
    studio()
elif mode.startswith("door"):
    th=float(mode.split(":")[1]); build_door(th); S.render.film_transparent=True; C.film_transparent_glass=True; CAT=plastic("cat",'#808080',.6)
    a=sheet("cat1",rr(0,0,W,HH,.7),[rr(WX,WY,WW,WH,.42)],0,CAT,.02); a.is_shadow_catcher=True
    
    studio(True)
S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA' if S.render.film_transparent else 'RGB'; S.render.image_settings.color_depth='8'; S.render.filepath=out
if len(A)>4:
    x0,y0,x1,y1=[float(v) for v in A[4].split(",")]; S.render.use_border=True; S.render.use_crop_to_border=True; S.render.border_min_x=x0; S.render.border_max_x=x1; S.render.border_min_y=1-y1; S.render.border_max_y=1-y0
bpy.ops.render.render(write_still=True); print("done",out)
