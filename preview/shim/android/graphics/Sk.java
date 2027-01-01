package android.graphics;
import java.io.*; import java.nio.charset.StandardCharsets; import java.util.*;
/** Desktop stand-in: forwards android.graphics calls to Skia (the engine Android itself draws with). */
public final class Sk {
  static Process p; static BufferedWriter w; static BufferedReader r; static int next=1;
  public static void start(String server) throws IOException {
    p=new ProcessBuilder("python3",server).redirectError(ProcessBuilder.Redirect.INHERIT).start();
    w=new BufferedWriter(new OutputStreamWriter(p.getOutputStream(),StandardCharsets.UTF_8),1<<20); r=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.UTF_8));
  }
  public static void stop() throws Exception { w.close(); p.waitFor(); }
  static synchronized int id(){ return next++; }
  static synchronized void send(String s){ try{ w.write(s); w.write('\n'); }catch(IOException e){ throw new RuntimeException(e);} }
  static synchronized String ask(String s){ try{ w.write(s); w.write('\n'); w.flush(); String l=r.readLine(); if(l==null) throw new RuntimeException("skia server died"); return l; }catch(IOException e){ throw new RuntimeException(e);} }
  static String q(String s){ StringBuilder b=new StringBuilder("\""); for(char c:s.toCharArray()){ if(c=='"'||c=='\\') b.append('\\').append(c); else if(c<32) b.append(String.format("\\u%04x",(int)c)); else b.append(c);} return b.append('"').toString(); }
  static String f(float v){ if(Float.isNaN(v)||Float.isInfinite(v)) throw new RuntimeException("bad float "+v); return Float.toString(v); }
  static String a(float... v){ StringBuilder b=new StringBuilder("["); for(int i=0;i<v.length;i++){ if(i>0)b.append(','); b.append(f(v[i])); } return b.append(']').toString(); }
  static String ai(int... v){ StringBuilder b=new StringBuilder("["); for(int i=0;i<v.length;i++){ if(i>0)b.append(','); b.append(v[i]); } return b.append(']').toString(); }
}
