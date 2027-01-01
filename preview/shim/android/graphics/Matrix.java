package android.graphics;
public class Matrix { public float a=1,b=0,c=0,d=1,e=0,f=0; // x'=a x + c y + e ; y'=b x + d y + f
  public Matrix(){} public Matrix(Matrix o){set(o);} public void set(Matrix o){a=o.a;b=o.b;c=o.c;d=o.d;e=o.e;f=o.f;} public void reset(){a=d=1;b=c=e=f=0;}
  static Matrix mul(Matrix m,Matrix n){ Matrix r=new Matrix(); r.a=m.a*n.a+m.c*n.b; r.b=m.b*n.a+m.d*n.b; r.c=m.a*n.c+m.c*n.d; r.d=m.b*n.c+m.d*n.d; r.e=m.a*n.e+m.c*n.f+m.e; r.f=m.b*n.e+m.d*n.f+m.f; return r; }
  static Matrix T(float x,float y){Matrix m=new Matrix();m.e=x;m.f=y;return m;} static Matrix S(float x,float y){Matrix m=new Matrix();m.a=x;m.d=y;return m;} static Matrix R(float g){Matrix m=new Matrix();double t=Math.toRadians(g);m.a=(float)Math.cos(t);m.b=(float)Math.sin(t);m.c=-m.b;m.d=m.a;return m;}
  public void setTranslate(float x,float y){set(T(x,y));} public void setScale(float x,float y){set(S(x,y));} public void setRotate(float g){set(R(g));} public void setRotate(float g,float x,float y){set(mul(mul(T(x,y),R(g)),T(-x,-y)));}
  public boolean postTranslate(float x,float y){set(mul(T(x,y),this));return true;} public boolean postScale(float x,float y){set(mul(S(x,y),this));return true;} public boolean postRotate(float g){set(mul(R(g),this));return true;} public boolean postRotate(float g,float x,float y){set(mul(mul(mul(T(x,y),R(g)),T(-x,-y)),this));return true;}
  public boolean preTranslate(float x,float y){set(mul(this,T(x,y)));return true;} public boolean preScale(float x,float y){set(mul(this,S(x,y)));return true;} public boolean preRotate(float g){set(mul(this,R(g)));return true;} public boolean postConcat(Matrix o){set(mul(o,this));return true;} public boolean preConcat(Matrix o){set(mul(this,o));return true;}
  String j(){ return Sk.a(a,c,e,b,d,f); } }
