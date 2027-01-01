package android.graphics;
public class LinearGradient extends Shader { public LinearGradient(float a,float b,float c,float d,int x,int y,TileMode t){this(a,b,c,d,new int[]{x,y},null,t);} public LinearGradient(float a,float b,float c,float d,int[] cs,float[] ps,TileMode t){k="{\"k\":\"lin\",\"g\":"+Sk.a(a,b,c,d)+",\"c\":"+Sk.ai(cs)+",\"p\":"+(ps==null?"null":Sk.a(ps))+",\"t\":\""+t+"\"}";} }
