# the record shop: a wall shelf with sleeves, and a browsing bin with divider cards
import bpy, bmesh, sys, math, random
from mathutils import Vector
A=sys.argv[sys.argv.index("--")+1:]; mode=A[0]; RX=int(A[1]); spp=int(A[2]); out=A[3]
src=open("/home/claude/walk/walkman.py").read(); head=src[:src.index("# ---- materials")]; argv=sys.argv; exec(head.replace('W,HH=7.2,18.72;','W,HH=7.2,18.72;'))
def wood(name,dark,mid,light,axis=0,rough=.42,scale=1.0,seed=0,gloss=.3):
    """planed wood with the grain along x (axis 0) or z (axis 2)"""
    m,t,b=mat(name); tc=N(t,"ShaderNodeTexCoord"); mp=N(t,"ShaderNodeMapping"); mp.inputs["Location"].default_value=(seed*3.1,seed*1.7,seed*.9); sc=[5.2*scale]*3; sc[axis]=.22*scale; mp.inputs["Scale"].default_value=sc; t.links.new(tc.outputs["Object"],mp.inputs[0])
    n1=N(t,"ShaderNodeTexNoise",i_Scale=.9,i_Detail=4,i_Roughness=.55,i_Distortion=.6); t.links.new(mp.outputs[0],n1.inputs["Vector"]); mu=N(t,"ShaderNodeMath",operation='MULTIPLY'); mu.inputs[1].default_value=15; t.links.new(n1.outputs[0],mu.inputs[0]); sn=N(t,"ShaderNodeMath",operation='SINE'); t.links.new(mu.outputs[0],sn.inputs[0]); mr=N(t,"ShaderNodeMapRange"); mr.inputs[1].default_value=-1; mr.inputs[2].default_value=1; t.links.new(sn.outputs[0],mr.inputs[0])
    m2=N(t,"ShaderNodeMapping"); s2=[88*scale]*3; s2[axis]=1.5*scale; m2.inputs["Scale"].default_value=s2; t.links.new(tc.outputs["Object"],m2.inputs[0]); n2=N(t,"ShaderNodeTexNoise",i_Scale=1,i_Detail=5,i_Roughness=.7); t.links.new(m2.outputs[0],n2.inputs["Vector"])
    mx=N(t,"ShaderNodeMix"); mx.inputs[0].default_value=.70; t.links.new(mr.outputs[0],mx.inputs[2]); t.links.new(n2.outputs[0],mx.inputs[3]); r=N(t,"ShaderNodeValToRGB"); e=r.color_ramp; e.elements[0].position=.22; e.elements[0].color=(*lin(dark),1); e.elements[1].position=.78; e.elements[1].color=(*lin(light),1); q=e.elements.new(.5); q.color=(*lin(mid),1); t.links.new(mx.outputs[0],r.inputs[0]); t.links.new(r.outputs[0],b.inputs["Base Color"])
    rr_=N(t,"ShaderNodeMapRange"); rr_.inputs[3].default_value=rough-.08; rr_.inputs[4].default_value=rough+.12; t.links.new(n2.outputs[0],rr_.inputs[0]); t.links.new(rr_.outputs[0],b.inputs["Roughness"]); bp=N(t,"ShaderNodeBump",i_Strength=.22,i_Distance=.01); t.links.new(mx.outputs[0],bp.inputs["Height"]); t.links.new(bp.outputs[0],b.inputs["Normal"]); b.inputs["Specular IOR Level"].default_value=gloss; return m
def paper(name,col,rough=.5,spec=.35,grain=.06):
    m,t,b=mat(name); b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; b.inputs["Specular IOR Level"].default_value=spec; tc=N(t,"ShaderNodeTexCoord"); n=N(t,"ShaderNodeTexNoise",i_Scale=60,i_Detail=4); t.links.new(tc.outputs["Object"],n.inputs["Vector"]); bp=N(t,"ShaderNodeBump",i_Strength=grain,i_Distance=.01); t.links.new(n.outputs[0],bp.inputs["Height"]); t.links.new(bp.outputs[0],b.inputs["Normal"]); return m
def area(loc,tgt,size,power,col,sy=None):
    l=bpy.data.lights.new("a",'AREA'); l.energy=power; l.color=lin(col); l.size=size
    if sy: l.shape='RECTANGLE'; l.size_y=sy
    o=link(bpy.data.objects.new("a",l)); o.location=loc; o.rotation_euler=(Vector(tgt)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); o.visible_camera=False; return o
def sun(rot,power,col,ang): l=bpy.data.lights.new("s",'SUN'); l.energy=power; l.color=lin(col); l.angle=math.radians(ang); o=link(bpy.data.objects.new("s",l)); o.rotation_euler=[math.radians(v) for v in rot]; return o
def view(width,height,pitch,centre):
    """straight (orthographic) view from the front, tipped down by pitch; the picture is width x height"""
    cam.data.type='ORTHO'; cam.data.sensor_fit='HORIZONTAL'; cam.data.ortho_scale=width; p=math.radians(pitch); d=Vector((0,math.cos(p),-math.sin(p))); cam.location=Vector(centre)-d*60; cam.rotation_euler=d.to_track_quat('-Z','Y').to_euler(); S.render.resolution_x=RX; S.render.resolution_y=int(round(RX*height/width))
w=bpy.data.worlds.new("w"); S.world=w; w.use_nodes=True; bg=w.node_tree.nodes["Background"]
P=7.0                                   # how far the view is tipped down at the shelf
SW,PITCH,LP=7.8,4.5,3.15                # width of the view, height of one shelf, side of a sleeve
def shelf():
    bg.inputs[0].default_value=(*lin('#c9b79c'),1); bg.inputs[1].default_value=.22; view(SW,PITCH*math.cos(math.radians(P)),P,(0,0,PITCH/2-.62))
    catch=mode!="shelf"; objs=[]
    random.seed(3); k=0
    for i in range(-4,5):
        m=wood(f"back{i}",['#432c1f','#3d281c','#483021'][i%3],['#543828','#4c3324','#593c2b'][i%3],['#66462f','#5d402d','#6b4a35'][i%3],2,.52,.62,k+2,.25); k+=1; o=box("bk",i*1.42+.2,.06,0,1.405,.12,PITCH*7,m,.012,2); objs.append(o)
    for n in range(-3,4):
        z=n*PITCH; top=wood(f"plank{n%1}",'#5d3d27','#77502f','#8f6540',0,.36,.8,7,.4); o=box("plank",0,-.62,z-.23,SW+2,1.36,.46,top,.035,4); objs.append(o)
    if catch: S.render.film_transparent=True; [setattr(o,"is_shadow_catcher",True) for o in objs]
    if catch:
        v=int(mode[-1]); white=paper("sleeve",'#f4f3f0',.42,.45,.03); inner=paper("inner",'#d9d4c8',.7); vin=plastic_("vinyl",'#0c0c0d',.22); tag=paper("tag",'#f1ead9',.62,.2); brass=metal_("brass",'#a98a55',.32)
        for s,(x,tilt,out_) in enumerate({0:((-1.86,.0,0),(1.86,-1.3,.0)),1:((-1.88,1.0,.16),(1.84,.0,0)),2:((-1.84,-.7,0),(1.88,.8,.13))}[v]):
            for n in (-1,0,1):
                e=bpy.data.objects.new("e",None); link(e); e.location=(x,-.40,n*PITCH+.008); e.rotation_euler=(math.radians(-6.0),math.radians(tilt),0); q=box("slv",0,0,LP/2,LP,.036,LP,white,.008,2); q.parent=e
                g=box("gap",LP/2-.006,0,LP/2,.02,.02,LP-.05,inner,0); g.parent=e
                if out_: c=cyl("rec",0,0,-.006,.006,1.50,vin,.003,96); c.parent=e; c.rotation_euler=(math.radians(90),0,0); c.location=(out_,0,LP/2)
                t_=box("tag",x,-1.307,n*PITCH-.23,3.05,.012,.33,tag,.004,1); h=box("th",x,-1.303,n*PITCH-.405,3.13,.05,.03,brass,.008,2); h2=box("th2",x,-1.303,n*PITCH-.055,3.13,.05,.03,brass,.008,2)
    sun((50,0,-26),3.0,'#ffeed6',7); sun((70,0,38),.7,'#d8e6ff',20)
    for n in range(-3,5): area((0,-1.15,n*PITCH-.52),(0,-.15,n*PITCH-3.2),SW*1.3,120,'#ffcf96',.10)
def plastic_(name,col,rough): m,t,b=mat(name); b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; return m
def metal_(name,col,rough): m,t,b=mat(name); b.inputs["Metallic"].default_value=1; b.inputs["Base Color"].default_value=(*lin(col),1); b.inputs["Roughness"].default_value=rough; return m
BP,BD,BW,NP=38.0,.90,3.50,6             # bin: tip of the view, distance between cards, width of the view, cards in one repeat
def crate():
    """units of 10 cm; cards stand one behind the other along y"""
    bg.inputs[0].default_value=(*lin('#c7bda9'),1); bg.inputs[1].default_value=.26; h=BD*math.sin(math.radians(BP)); view(BW,h*NP,BP,(0,BD*(NP/2-.5),0)); col=mode=="crateletter"
    cols=['#e9e0cb','#efe8d6','#e6dcc4','#f0ead9','#eae1cd','#e8dfc9']; lets=['#c8452a','#1f6b62','#d9952b','#35507a','#8d3350','#5d6b2f']; spine=['#b23a2e','#d9c9a6','#20242b','#d8a23c','#3c6e8f','#efe9da','#6d8a4a','#8a3f5c','#15171a','#7f97a6','#c9673a','#2f4f4a','#1d3557','#7b5f45','#a8324a','#3a3a3c']
    sleeve=[plastic_(f"sp{i}",c,.55) for i,c in enumerate(spine)]; side=wood("side",'#5a3b26','#714d32','#875f40',1,.45,1.4,3,.35)
    for k in range(-3,NP+4):
        y=k*BD; i=k%NP; m=paper(f"c{k}",(lets if col else cols)[i],.38,.45,.05); rise=.345 if not col else .44; bm=bmesh.new(); pts=rr(0,0,3.20,3.4,.10,8); a=[bm.verts.new((x,0,z-1.7+rise)) for x,z in pts]; bm.faces.new(a); ex=bmesh.ops.extrude_face_region(bm,geom=bm.faces[:]); bmesh.ops.translate(bm,vec=(0,.018,0),verts=[v for v in ex['geom'] if isinstance(v,bmesh.types.BMVert)]); bmesh.ops.recalc_face_normals(bm,faces=bm.faces); o=mesh(f"card{k}",bm,m); b=o.modifiers.new("b",'BEVEL'); b.width=.004; b.segments=2; o.location=(0,y,0); random.seed(i*7+1); o.rotation_euler=(math.radians(-7),0,math.radians(random.uniform(-.25,.25)))
        random.seed(i*13+5); yy=y-.075
        while yy>y-BD+.075:
            th=random.choice((.030,.034,.038,.052)); z=random.uniform(-.05,.0); q=box("rec",0,0,-1.6,3.15,th*.82,3.2,random.choice(sleeve),.006,2); q.location=(random.uniform(-.02,.02),yy-th/2,z); q.rotation_euler=(math.radians(-7),0,0); yy-=th+random.choice((.0,.004,.012))
    for s in (1,-1): box("sd",s*1.74,BD*NP/2,-1.2,.20,BD*(NP+10),2.52,side,.02,3)
    sun((38,0,-34),4.6,'#fff1de',4); sun((58,0,40),.7,'#d5e4ff',25)
def front():
    """the front board of the bin, seen from the same place, used for the bar at the bottom and the board at the top"""
    bg.inputs[0].default_value=(*lin('#c7bda9'),1); bg.inputs[1].default_value=.40; view(BW,BW*.42,8,(0,0,0)); m=wood("fb",'#54371f','#6c4729','#835a37',0,.40,1.0,11,.4); box("fb",0,.1,0,BW+.6,.2,BW*.42+.6,m,.03,3); sun((50,0,-28),2.4,'#ffefd8',7); sun((66,0,40),.5,'#d5e4ff',25); area((-1.6,-3,2.2),(-.4,0,.2),1.6,46,'#ffe2b8')
{"s":shelf,"c":crate,"f":front}[mode[0]]()
S.render.image_settings.file_format='PNG'; S.render.image_settings.color_mode='RGBA' if S.render.film_transparent else 'RGB'; S.render.filepath=out; bpy.ops.render.render(write_still=True); print("done",out)
