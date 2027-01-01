import android.graphics.*; import com.alonmeller.tapephone.draw.*;
public class P4 { public static void main(String[] a) throws Exception { Sk.start("skia_server.py"); Fonts.loader=n->Typeface.file("../app/assets/fonts/"+n+".ttf");
  Painter.reel(168,false).save("../app/res/drawable-nodpi/reel_small.png"); Painter.reel(288,true).save("../app/res/drawable-nodpi/reel_big.png");
  // picture for the widget picker
  Look k=new Look(); k.deck=3; float d=2.75f; Bitmap b=P2.deck(k,320*d,268*d,d,1,"לילה על החוף","הגלים",true); b.save("../app/res/drawable-nodpi/widget_preview.png");
  Bitmap z=Bitmap.createBitmap(1000,320,Bitmap.Config.ARGB_8888); Canvas c=new Canvas(z); c.drawColor(0xFF556677); int[] cs={0xFFFFFFFF,0xFFD62F2F,0xFF2B2D31,0xFFE0BE69,0xFF9B83EA}; for(int i=0;i<5;i++){ c.save(); c.translate(20+i*190,20); c.scale(170/11f,170/11f); TapeArt.tinted(c,5.5f,5.5f,5.5f,cs[i],0); c.restore(); } c.save(); c.translate(840,200); c.scale(5,5); TapeArt.tinted(c,10.6f,10.6f,10.6f,0xFFFFFFFF,0); c.restore(); z.save("out/reels.png"); Sk.stop(); } }
