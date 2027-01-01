package android.graphics;
public class Color { public static final int BLACK=0xFF000000,WHITE=0xFFFFFFFF,TRANSPARENT=0;
  public static int alpha(int c){return c>>>24;} public static int red(int c){return (c>>16)&255;} public static int green(int c){return (c>>8)&255;} public static int blue(int c){return c&255;}
  public static int argb(int a,int r,int g,int b){return (a<<24)|(r<<16)|(g<<8)|b;} public static int rgb(int r,int g,int b){return argb(255,r,g,b);}
  public static int parseColor(String s){ long v=Long.parseLong(s.substring(1),16); if(s.length()==7) v|=0xFF000000L; return (int)v; }
  public static void colorToHSV(int c,float[] o){ float[] h=java.awt.Color.RGBtoHSB(red(c),green(c),blue(c),null); o[0]=h[0]*360; o[1]=h[1]; o[2]=h[2]; }
  public static int HSVToColor(float[] h){ return HSVToColor(255,h); } public static int HSVToColor(int a,float[] h){ return (java.awt.Color.HSBtoRGB(h[0]/360f,Math.max(0,Math.min(1,h[1])),Math.max(0,Math.min(1,h[2])))&0xFFFFFF)|(a<<24); } }
