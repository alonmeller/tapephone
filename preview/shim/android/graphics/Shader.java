package android.graphics;
public class Shader { public enum TileMode{CLAMP,REPEAT,MIRROR,DECAL} Matrix lm; String k="{}"; public void setLocalMatrix(Matrix m){lm=m==null?null:new Matrix(m);} String j(){ return k.substring(0,k.length()-1)+",\"lm\":"+(lm==null?"null":lm.j())+"}"; } }
