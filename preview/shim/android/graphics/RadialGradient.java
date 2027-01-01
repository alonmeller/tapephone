package android.graphics;
public class RadialGradient extends Shader { public RadialGradient(float x,float y,float r,int a,int b,TileMode t){this(x,y,r,new int[]{a,b},null,t);} public RadialGradient(float x,float y,float r,int[] cs,float[] ps,TileMode t){k="{\"k\":\"rad\",\"g\":"+Sk.a(x,y,r)+",\"c\":"+Sk.ai(cs)+",\"p\":"+(ps==null?"null":Sk.a(ps))+",\"t\":\""+t+"\"}";} }
