import android.graphics.*; import com.alonmeller.tapephone.draw.*;
public class P1 { public static void main(String[] a) throws Exception { Sk.start("skia_server.py"); Fonts.loader=n->Typeface.file("../app/assets/fonts/"+n+".ttf");
  int cw=400,ch=262; Bitmap b=Bitmap.createBitmap(cw*5+20,ch*5+20,Bitmap.Config.ARGB_8888); Canvas c=new Canvas(b); c.drawColor(0xFF2B3136);
  String[] t={"לילה על החוף","Midnight Drive","שיר אהבה ישן","Paper Planes Over Haifa","כביש 90 בלילה","אבק כוכבים"}; String[] ar={"הגלים","Dana & The Tapes","רוני לביא","Northern Static","להקת המרפסת","נועם"};
  for(int i=0;i<25;i++){ TapeArt.Label l=new TapeArt.Label(); l.title=t[i%6]; l.artist=ar[(i*5+i/6)%6]; l.seed=i*3+i%2; l.mode=i%2==0?TapeArt.Label.MARKER:TapeArt.Label.PRINT; RectF r=new RectF(20+(i%5)*cw,20+(i/5)*ch,0,0); r.right=r.left+cw-24; r.bottom=r.top+r.width()*TapeArt.H/TapeArt.W; TapeArt.draw(c,r,Tapes.ALL[i],l,.3f,true); }
  b.save("out/tapes.png");
  Bitmap s=Bitmap.createBitmap(1260,440,Bitmap.Config.ARGB_8888); c=new Canvas(s); c.drawColor(0xFF6D7F86); for(int i=0;i<18;i++) Stickers.draw(c,i,70+(i%9)*140,110+(i/9)*220,118,(i%5-2)*6); s.save("out/stickers.png"); Sk.stop(); } }
