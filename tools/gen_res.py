#!/usr/bin/env python3
"""Writes the widget layout and its animations."""
import os
R=os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),"app/res")
for d in ("layout","anim","animator","drawable","xml","values"): os.makedirs(f"{R}/{d}",exist_ok=True)
A='xmlns:android="http://schemas.android.com/apk/res/android"'
def w(p,s): open(f"{R}/{p}","w").write('<?xml version="1.0" encoding="utf-8"?>\n'+s+"\n")
# --- turning reels: counter-clockwise when playing, clockwise when winding back
for n in ("small","big"):
    w(f"drawable/spin_{n}.xml",f'<rotate {A} android:drawable="@drawable/reel_{n}" android:fromDegrees="360" android:toDegrees="0" android:pivotX="50%" android:pivotY="50%" />')
    w(f"drawable/spin_{n}_back.xml",f'<rotate {A} android:drawable="@drawable/reel_{n}" android:fromDegrees="0" android:toDegrees="360" android:pivotX="50%" android:pivotY="50%" />')
# --- motion
w("anim/tape_in.xml",f'<set {A} android:interpolator="@android:anim/decelerate_interpolator"><translate android:startOffset="170" android:duration="430" android:fromXDelta="112%" android:toXDelta="0" /></set>')
w("anim/tape_out.xml",f'<set {A} android:interpolator="@android:anim/accelerate_interpolator"><translate android:duration="260" android:fromXDelta="0" android:toXDelta="-112%" /></set>')
w("anim/drawer_in.xml",f'<translate {A} android:duration="230" android:interpolator="@android:anim/decelerate_interpolator" android:fromYDelta="100%" android:toYDelta="0" />')
w("anim/drawer_out.xml",f'<translate {A} android:duration="190" android:interpolator="@android:anim/accelerate_interpolator" android:fromYDelta="0" android:toYDelta="100%" />')
w("anim/card_in.xml",f'<set {A} android:interpolator="@android:anim/decelerate_interpolator"><translate android:duration="300" android:fromXDelta="106%" android:toXDelta="0" /><rotate android:duration="300" android:fromDegrees="3" android:toDegrees="0" android:pivotX="50%" android:pivotY="100%" /></set>')
w("anim/card_out.xml",f'<set {A} android:interpolator="@android:anim/accelerate_interpolator"><translate android:duration="230" android:fromXDelta="0" android:toXDelta="106%" /><rotate android:duration="230" android:fromDegrees="0" android:toDegrees="3" android:pivotX="50%" android:pivotY="100%" /></set>')
MQ=(9000,16000,28000)
for i,d in enumerate(MQ):
    w(f"anim/roll_l{i}.xml",f'<translate {A} android:duration="{d}" android:interpolator="@android:anim/linear_interpolator" android:repeatCount="infinite" android:fromXDelta="0" android:toXDelta="-50%" />')
    w(f"anim/roll_r{i}.xml",f'<translate {A} android:duration="{d}" android:interpolator="@android:anim/linear_interpolator" android:repeatCount="infinite" android:fromXDelta="0" android:toXDelta="50%" />')
w("animator/press.xml",f'''<selector {A}>
  <item android:state_pressed="true"><set><objectAnimator android:propertyName="translationY" android:duration="45" android:valueTo="2.5dp" android:valueType="floatType" /></set></item>
  <item><set><objectAnimator android:propertyName="translationY" android:duration="90" android:valueTo="0dp" android:valueType="floatType" /></set></item>
</selector>''')
w("drawable/touch_dim.xml",f'<selector {A}><item android:state_pressed="true"><shape android:shape="rectangle"><solid android:color="#33000000" /><corners android:radius="5dp" /></shape></item><item><shape android:shape="rectangle"><solid android:color="#00000000" /></shape></item></selector>')
w("drawable/touch_row.xml",f'<selector {A}><item android:state_pressed="true"><shape android:shape="rectangle"><solid android:color="#26000000" /></shape></item><item><shape android:shape="rectangle"><solid android:color="#00000000" /></shape></item></selector>')
# --- widget layout
SP=(3200,2350,1620)
o=[]
def el(tag,id=None,body=None,**k):
    a="".join(f' android:{n}="{v}"' for n,v in k.items()); i=f' android:id="@+id/{id}"' if id else ""
    return f"<{tag}{i}{a}>{body}</{tag}>" if body is not None else f"<{tag}{i}{a} />"
FILL=dict(layout_width="match_parent",layout_height="match_parent"); ABS=dict(layout_width="1dp",layout_height="1dp",layout_gravity="top|left")
IMG=dict(scaleType="fitXY",importantForAccessibility="no")
def img(id,box=FILL,**k): return el("ImageView",id,**box,**{**IMG,**k})
def reel(id,dr,dur):
    return f'<ProgressBar android:id="@+id/{id}" style="@android:style/Widget.ProgressBar" android:layout_width="1dp" android:layout_height="1dp" android:layout_gravity="top|left" android:minWidth="0dp" android:minHeight="0dp" android:maxWidth="600dp" android:maxHeight="600dp" android:padding="0dp" android:indeterminate="true" android:indeterminateOnly="true" android:indeterminateBehavior="repeat" android:indeterminateDuration="{dur}" android:indeterminateDrawable="@drawable/{dr}" android:indeterminateTintMode="multiply" android:interpolator="@android:anim/linear_interpolator" android:mirrorForRtl="false" android:visibility="gone" android:importantForAccessibility="no" />'
reels="".join(reel(f"r_{n}_{s}_{i}",f"spin_{n}",d) for n in ("small","big") for s in ("l","r") for i,d in enumerate(SP+(430,)))+"".join(reel(f"r_{n}_{s}_4",f"spin_{n}_back",430) for n in ("small","big") for s in ("l","r"))
flip=el("ViewFlipper","flip",img("tape0")+img("tape1",visibility="gone"),**FILL,inAnimation="@anim/tape_in",outAnimation="@anim/tape_out",animateFirstView="false",autoStart="false")
bay=el("FrameLayout","bay",flip+reels,**ABS,clipChildren="true")
roll="".join(el("ViewFlipper",f"roll_{s}{i}",img(f"roll_{s}{i}_img",dict(layout_width="1dp",layout_height="match_parent",layout_gravity="top|left")),**FILL,inAnimation=f"@anim/roll_{s}{i}",animateFirstView="true",autoStart="false",visibility="gone") for s in "lr" for i in range(3))
seek=el("LinearLayout","seekBox","".join(el("FrameLayout",f"s{i}",layout_width="0dp",layout_height="match_parent",layout_weight="1") for i in range(30)).replace("> </","></"),**ABS,orientation="horizontal",baselineAligned="false")
apps="".join(el("FrameLayout",f"app{i}",**ABS,background="@drawable/touch_dim") for i in range(4))
panel=el("FrameLayout","drawerPanel",img("lcd",clickable="true")+el("FrameLayout","rollBox",roll,**ABS,clipChildren="true",visibility="gone")+seek+apps,**FILL)
drawer=el("FrameLayout","drawerBox",el("ViewFlipper","drawerFlip",el("FrameLayout","drawerEmpty",**FILL)+panel,**FILL,inAnimation="@anim/drawer_in",outAnimation="@anim/drawer_out",animateFirstView="false",autoStart="false"),**ABS,clipChildren="true")
keys="".join(el("FrameLayout",f"k{i}box",img(f"k{i}",stateListAnimator="@animator/press",contentDescription=f"@string/key{i}").replace('android:importantForAccessibility="no"',''),**ABS,clipChildren="true") for i in range(4))
rows=el("LinearLayout","rowsBox","".join(el("FrameLayout",f"row{i}",layout_width="match_parent",layout_height="0dp",layout_weight="1",background="@drawable/touch_row") for i in range(10)),**ABS,orientation="vertical",baselineAligned="false")
cardp=el("FrameLayout","cardPanel",img("card",clickable="true")+rows+"".join(el("FrameLayout",i,**ABS,background="@drawable/touch_dim") for i in ("cardUp","cardDown","cardClose")),**FILL)
card=el("FrameLayout","cardBox",el("ViewFlipper","cardFlip",el("FrameLayout","cardEmpty",**FILL)+cardp,**FILL,inAnimation="@anim/card_in",outAnimation="@anim/card_out",animateFirstView="false",autoStart="false"),**ABS,clipChildren="false")
stage=el("FrameLayout","stage",img("base")+bay+img("glass",ABS)+el("FrameLayout","tapTape",**ABS)+drawer+img("strip",ABS,contentDescription="@string/strip").replace('android:importantForAccessibility="no"','')+img("lamp",ABS,visibility="gone")+keys+el("FrameLayout","tapBrand",**ABS,contentDescription="@string/open_bench")+el("FrameLayout","tapFull",**ABS,background="@drawable/touch_dim",contentDescription="@string/full")+card,layout_width="match_parent",layout_height="match_parent",layout_gravity="center",clipChildren="true")
root=f'<FrameLayout {A} android:id="@+id/root" android:layout_width="match_parent" android:layout_height="match_parent" android:layoutDirection="ltr">{stage}</FrameLayout>'
w("layout/w_deck.xml",root)
w("layout/w_preview.xml",f'<FrameLayout {A} android:layout_width="match_parent" android:layout_height="match_parent"><ImageView android:layout_width="match_parent" android:layout_height="match_parent" android:scaleType="fitCenter" android:src="@drawable/widget_preview" android:contentDescription="@string/app_name" /></FrameLayout>')
w("xml/deck_widget.xml",f'''<appwidget-provider {A}
  android:minWidth="250dp" android:minHeight="170dp" android:targetCellWidth="4" android:targetCellHeight="3"
  android:minResizeWidth="140dp" android:minResizeHeight="100dp" android:resizeMode="horizontal|vertical"
  android:updatePeriodMillis="0" android:initialLayout="@layout/w_preview" android:previewImage="@drawable/widget_preview" android:previewLayout="@layout/w_preview"
  android:description="@string/widget_about" android:widgetCategory="home_screen|keyguard" />''')
print(root.count("android:id="),"views")
