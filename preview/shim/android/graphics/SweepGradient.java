package android.graphics;
public class SweepGradient extends Shader { public SweepGradient(float x,float y,int[] cs,float[] ps){k="{\"k\":\"swp\",\"g\":"+Sk.a(x,y)+",\"c\":"+Sk.ai(cs)+",\"p\":"+(ps==null?"null":Sk.a(ps))+"}";} public SweepGradient(float x,float y,int a,int b){this(x,y,new int[]{a,b},null);} }
