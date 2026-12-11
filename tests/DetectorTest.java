import com.app.sonapt.Detector;
public class DetectorTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static short[] wave(double hz,double a){short[] x=new short[320];for(int i=0;i<x.length;i++)x[i]=(short)(32767*a*Math.sin(2*Math.PI*hz*i/16000));return x;}
 static Detector ready(){Detector d=new Detector();for(int i=0;i<20;i++)check(d.process(new short[320],320,i*20,65,Detector.Mode.WUXIA_CINEMA)==null,"silence");return d;}
 public static void main(String[] args){
  Detector d=ready();Detector.Hit h=d.process(wave(70,.5),320,400,65,Detector.Mode.WUXIA_CINEMA);
  check(h!=null&&h.kind()==Detector.Kind.EXPLOSION,"bass onset");
  check(d.process(wave(70,.5),320,420,65,Detector.Mode.WUXIA_CINEMA)==null,"cooldown");
  d=ready();short[] impulse=new short[320];for(int i=0;i<16;i++)impulse[i]=(short)(i%2==0?30000:-30000);
  h=d.process(impulse,320,400,65,Detector.Mode.GAMING);check(h!=null&&h.kind()==Detector.Kind.SHOT,"impulse");
  d=ready();h=d.process(wave(5000,.5),320,400,65,Detector.Mode.WUXIA_CINEMA);check(h==null||h.kind()!=Detector.Kind.EXPLOSION,"treble is not an explosion");
  d=ready();check(d.process(wave(4000,.45),320,400,65,Detector.Mode.WUXIA_CINEMA).kind()==Detector.Kind.SWISH,"swish");
  check(d.process(new short[1],2,500,65,Detector.Mode.WUXIA_CINEMA)==null,"invalid length");
  System.out.println("Sonapt detector smoke tests passed");
 }
}
