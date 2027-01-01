import com.android.apksig.*;
import java.io.*; import java.security.*; import java.security.cert.*; import java.util.*;
public class SignApk {
  public static void main(String[] a) throws Exception {
    String in=a[0], out=a[1], ks=a[2], alias=a[3]; char[] pw=new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(a[4]))).trim().toCharArray();
    KeyStore k=KeyStore.getInstance("PKCS12"); try(InputStream is=new FileInputStream(ks)){k.load(is,pw);}
    PrivateKey pk=(PrivateKey)k.getKey(alias,pw); List<X509Certificate> cs=new ArrayList<>();
    for(java.security.cert.Certificate c:k.getCertificateChain(alias)) cs.add((X509Certificate)c);
    ApkSigner.SignerConfig sc=new ApkSigner.SignerConfig.Builder("tapephone",pk,cs).build();
    new ApkSigner.Builder(Collections.singletonList(sc)).setInputApk(new File(in)).setOutputApk(new File(out))
      .setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(true).build().sign();
    ApkVerifier.Result r=new ApkVerifier.Builder(new File(out)).build().verify();
    System.out.println("verified="+r.isVerified()+" v1="+r.isVerifiedUsingV1Scheme()+" v2="+r.isVerifiedUsingV2Scheme()+" v3="+r.isVerifiedUsingV3Scheme());
    for(ApkVerifier.IssueWithParams e:r.getErrors()) System.out.println("ERR "+e);
    for(ApkVerifier.IssueWithParams e:r.getWarnings()) System.out.println("WARN "+e);
    if(!r.isVerified()) System.exit(2);
  }
}
