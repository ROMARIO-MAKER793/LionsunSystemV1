import org.springframework.security.crypto.bcrypt.BCrypt;
import java.util.Arrays;
class DevSql04Crypto {
 public static void main(String[] args) {
  String fixture="solo-fixture-no-credencial-real";
  String hash=BCrypt.hashpw(fixture,BCrypt.gensalt(12));
  for(int i=0;i<3;i++) if(!BCrypt.checkpw(fixture,hash))throw new IllegalStateException();
  double[] muestras=new double[8];
  for(int i=0;i<muestras.length;i++) {
   long t=System.nanoTime();boolean ok=BCrypt.checkpw(fixture,hash);
   muestras[i]=(System.nanoTime()-t)/1e6;
   if(!ok)throw new IllegalStateException();
   System.out.printf(java.util.Locale.ROOT,"BCRYPT12 muestra=%d ms=%.1f%n",i+1,muestras[i]);
  }
  Arrays.sort(muestras);
  System.out.printf(java.util.Locale.ROOT,"BCRYPT12 mediana_ms=%.1f min_ms=%.1f max_ms=%.1f%n",(muestras[3]+muestras[4])/2,muestras[0],muestras[7]);
 }
}
