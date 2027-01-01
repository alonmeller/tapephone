import sys, json, base64, math, numpy as np, skia
surf={}; tfs={0:skia.Typeface.MakeFromFile('../app/assets/fonts/ui.ttf') or skia.Typeface('DejaVu Sans')}; FALL=[]
def imgcache(i):
    s=surf[i]; return s.makeImageSnapshot() if isinstance(s,skia.Surface) else s
BM={n:getattr(skia.BlendMode,'k'+''.join(w.capitalize() for w in n.split('_'))) for n in "CLEAR SRC DST SRC_OVER DST_OVER SRC_IN DST_IN SRC_OUT DST_OUT XOR PLUS MODULATE SCREEN OVERLAY DARKEN LIGHTEN COLOR_DODGE COLOR_BURN HARD_LIGHT SOFT_LIGHT DIFFERENCE EXCLUSION MULTIPLY HUE SATURATION COLOR LUMINOSITY".split()}
BM['SRC_ATOP']=skia.BlendMode.kSrcATop; BM['DST_ATOP']=skia.BlendMode.kDstATop
def bm(n):
    if n.startswith('PD_'): n={'MULTIPLY':'MODULATE','ADD':'PLUS'}.get(n[3:],n[3:])
    return BM[n]
def col(c): return c&0xFFFFFFFF
TM={'CLAMP':skia.TileMode.kClamp,'REPEAT':skia.TileMode.kRepeat,'MIRROR':skia.TileMode.kMirror,'DECAL':skia.TileMode.kDecal}
LINEAR=skia.SamplingOptions(skia.FilterMode.kLinear,skia.MipmapMode.kNone); NEAR=skia.SamplingOptions()
def mat(m): return skia.Matrix.MakeAll(*m,0,0,1)
def shader(s):
    lm=mat(s['lm']) if s.get('lm') else skia.Matrix()
    k=s['k']
    if k=='bmp': return imgcache(s['b']).makeShader(TM[s['tx']],TM[s['ty']],LINEAR,lm)
    c=[col(x) for x in s['c']]; p=s['p'] if s['p'] else [i/(len(c)-1) for i in range(len(c))]; g=s['g']
    if k=='lin': return skia.GradientShader.MakeLinear([skia.Point(g[0],g[1]),skia.Point(g[2],g[3])],c,p,TM[s['t']],0,lm)
    if k=='rad': return skia.GradientShader.MakeRadial(skia.Point(g[0],g[1]),g[2],c,p,TM[s['t']],0,lm)
    if k=='swp': return skia.GradientShader.MakeSweep(g[0],g[1],c,p,skia.TileMode.kClamp,0,360,0,lm)
BL={'NORMAL':skia.kNormal_BlurStyle,'SOLID':skia.kSolid_BlurStyle,'OUTER':skia.kOuter_BlurStyle,'INNER':skia.kInner_BlurStyle}
def paint(p):
    q=skia.Paint(Color=col(p['c']),AntiAlias=p['aa'])
    q.setStyle({'FILL':skia.Paint.kFill_Style,'STROKE':skia.Paint.kStroke_Style,'FILL_AND_STROKE':skia.Paint.kStrokeAndFill_Style}[p['st']])
    q.setStrokeWidth(p['sw']); q.setStrokeCap({'BUTT':skia.Paint.kButt_Cap,'ROUND':skia.Paint.kRound_Cap,'SQUARE':skia.Paint.kSquare_Cap}[p['cap']]); q.setStrokeJoin({'MITER':skia.Paint.kMiter_Join,'ROUND':skia.Paint.kRound_Join,'BEVEL':skia.Paint.kBevel_Join}[p['jn']])
    if p['sh']: q.setShader(shader(p['sh']))
    if p['mf']: q.setMaskFilter(skia.MaskFilter.MakeBlur(BL[p['mf'][0]],0.57735*p['mf'][1]+0.5))
    if p['cf']:
        f=p['cf']; q.setColorFilter(skia.ColorFilters.Blend(col(f[1]),bm(f[2])) if f[0]=='b' else skia.ColorFilters.Matrix([v/255 if i%5==4 else v for i,v in enumerate(f[1])]))
    if p['pe']: q.setPathEffect(skia.DashPathEffect.Make(p['pe'][0],p['pe'][1]))
    q.setBlendMode(bm(p['bm'])); return q
def path(j):
    P=skia.Path()
    for k,a in j['v']:
        if k=='M':P.moveTo(*a)
        elif k=='L':P.lineTo(*a)
        elif k=='Q':P.quadTo(*a)
        elif k=='C':P.cubicTo(*a)
        elif k=='Z':P.close()
        elif k=='l':P.rLineTo(*a)
        elif k=='m':P.rMoveTo(*a)
        elif k=='rect':P.addRect(skia.Rect(*a))
        elif k=='rr':P.addRoundRect(skia.Rect(*a[:4]),a[4],a[5])
        elif k=='rr8':
            r=skia.RRect(); r.setRectRadii(skia.Rect(*a[:4]),[skia.Point(a[4],a[5]),skia.Point(a[6],a[7]),skia.Point(a[8],a[9]),skia.Point(a[10],a[11])]); P.addRRect(r)
        elif k=='circ':P.addCircle(*a)
        elif k=='oval':P.addOval(skia.Rect(*a))
        elif k=='arc':P.addArc(skia.Rect(*a[:4]),a[4],a[5])
        elif k=='arcTo':P.arcTo(skia.Rect(*a[:4]),a[4],a[5],bool(a[6]))
        elif k=='path':P.addPath(path(a))
        elif k=='pathm':
            q=path(a[0]); q.transform(mat(a[1])); P.addPath(q)
            if a[0]['ft']=='EVEN_ODD': P.setFillType(skia.PathFillType.kEvenOdd)
        elif k=='op':
            o={'DIFFERENCE':skia.kDifference_PathOp,'INTERSECT':skia.kIntersect_PathOp,'UNION':skia.kUnion_PathOp,'XOR':skia.kXOR_PathOp,'REVERSE_DIFFERENCE':skia.kReverseDifference_PathOp}[a[2]]
            P.addPath(skia.Op(path(a[0]),path(a[1]),o))
    if j['ft']=='EVEN_ODD': P.setFillType(skia.PathFillType.kEvenOdd)
    return P
def font(d):
    f=skia.Font(tfs[d['tf']],d['ts']); f.setSubpixel(True); f.setLinearMetrics(True); f.setHinting(skia.FontHinting.kNone); f.setSkewX(d['skx']); f.setScaleX(d['sclx']); f.setEmbolden(d['fb']); f.setEdging(skia.Font.Edging.kAntiAlias); return f
def runs(t,d):
    """split into (font,char,advance) with fallback, like Android does"""
    out=[]; f=font(d)
    for ch in t:
        g=f; gid=f.unicharToGlyph(ord(ch))
        if gid==0 and ch not in ' \u200f\u200e\u00a0':
            for tf in FALL:
                h=font(d); h.setTypeface(tf)
                if h.unicharToGlyph(ord(ch)): g=h; break
        if ch in '\u200f\u200e': continue
        out.append((g,ch,g.measureText(ch)+d['ls']*d['ts']))
    return out
for n in ('Noto Sans','DejaVu Sans','Noto Sans Hebrew','Noto Sans Symbols2','Noto Sans CJK JP'):
    t=skia.Typeface(n); FALL.append(t)
def reply(s): sys.stdout.write(str(s)+'\n'); sys.stdout.flush()
stacks={}
for line in sys.stdin:
    try:
        d=json.loads(line); o=d['o']
        if o=='c':
            cv=surf[d['b']].getCanvas(); f=d['f']; a=d['a']; p=paint(d['p']) if 'p' in d else None
            if f=='rect':cv.drawRect(skia.Rect(*a),p)
            elif f=='rr':cv.drawRoundRect(skia.Rect(*a[:4]),a[4],a[5],p)
            elif f=='circ':cv.drawCircle(a[0],a[1],a[2],p)
            elif f=='oval':cv.drawOval(skia.Rect(*a),p)
            elif f=='arc':cv.drawArc(skia.Rect(*a[:4]),a[4],a[5],bool(a[6]),p)
            elif f=='line':cv.drawLine(*a,p)
            elif f=='path':cv.drawPath(path(a[0]),p)
            elif f=='paint':cv.drawPaint(p)
            elif f=='color':cv.drawColor(col(a[0]),bm(a[1]))
            elif f=='img':cv.drawImage(imgcache(a[0]),a[1],a[2],LINEAR if d['p']['fl'] else NEAR,p)
            elif f=='imgr':
                im=imgcache(a[0]); src=skia.Rect(*a[1]) if a[1] else skia.Rect(0,0,im.width(),im.height()); cv.drawImageRect(im,src,skia.Rect(*a[2]),LINEAR if d['p']['fl'] else NEAR,p)
            elif f=='text':
                rs=runs(a[0],d['p']); w=sum(r[2] for r in rs); x=a[1]; al=d['p']['al']
                if al=='CENTER': x-=w/2
                elif al=='RIGHT': x-=w
                for (fn,ch,ad) in rs: cv.drawString(ch,x+d['p']['ls']*d['p']['ts']/2,a[2],fn,p); x+=ad
            elif f=='save':cv.save()
            elif f=='restore':cv.restore()
            elif f=='layer':cv.saveLayer(skia.Rect(*a[0]) if a[0] else None,p)
            elif f=='tr':cv.translate(*a)
            elif f=='sc':cv.scale(*a)
            elif f=='rot':cv.rotate(*a)
            elif f=='skew':cv.skew(*a)
            elif f=='mat':cv.concat(mat(a))
            elif f=='cr':cv.clipRect(skia.Rect(*a),skia.ClipOp.kIntersect,False)
            elif f=='cp':cv.clipPath(path(a[0]),skia.ClipOp.kIntersect,True)
            elif f=='cop':cv.clipPath(path(a[0]),skia.ClipOp.kDifference,True)
            else: raise Exception(f)
        elif o=='bmp': surf[d['id']]=skia.Surface.MakeRaster(skia.ImageInfo.Make(d['w'],d['h'],skia.ColorType.kRGBA_8888_ColorType,skia.AlphaType.kPremul_AlphaType)); surf[d['id']].getCanvas().clear(0)
        elif o=='cnew': surf[d['b']].getCanvas().restoreToCount(1); surf[d['b']].getCanvas().resetMatrix()
        elif o=='px':
            arr=np.frombuffer(base64.b64decode(d['d']),np.uint8).reshape(d['h'],d['w'],4).copy(); im=skia.Image.fromarray(arr,skia.ColorType.kRGBA_8888_ColorType)
            cv=surf[d['id']].getCanvas(); cv.save(); cv.resetMatrix(); cv.drawImage(im,d['x'],d['y'],NEAR,skia.Paint(BlendMode=skia.BlendMode.kSrc)); cv.restore()
        elif o=='getpx': reply(base64.b64encode(imgcache(d['id']).toarray(colorType=skia.ColorType.kRGBA_8888_ColorType).tobytes()).decode())
        elif o=='load':
            im=skia.Image.open(d['path']); surf[d['id']]=im; reply(f"{im.width()} {im.height()}")
        elif o=='save': imgcache(d['id']).save(d['path'],skia.kPNG); reply('ok')
        elif o=='free': surf.pop(d['id'],None)
        elif o=='tf':
            t=skia.Typeface.MakeFromFile(d['path']); assert t,d['path']; tfs[d['id']]=t
        elif o=='meas': reply(sum(r[2] for r in runs(d['t'],d)))
        elif o=='bounds':
            f=font(d); r=skia.Rect(); f.measureText(d['t'],skia.TextEncoding.kUTF8,r); reply(f"{r.left()} {r.top()} {r.right()} {r.bottom()}")
        elif o=='fm':
            m=font(d).getMetrics(); reply(f"{m.fTop} {m.fAscent} {m.fDescent} {m.fBottom} {m.fLeading}")
        else: raise Exception(o)
    except Exception as e:
        sys.stderr.write('SKIA ERR %r on %s\n'%(e,line[:400])); sys.stderr.flush()
        if '"o":"meas"' in line: reply(0)
        elif '"o":"bounds"' in line: reply('0 0 1 1')
        elif '"o":"fm"' in line: reply('-1 -1 0.3 0.3 0')
        elif '"o":"load"' in line: reply('1 1')
        elif '"o":"getpx"' in line: reply('')
        elif '"o":"save"' in line: reply('err')
