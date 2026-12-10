import th.ogay.sonapt.BeatDetector;
import th.ogay.sonapt.TransientDetector;
import java.util.ArrayList;
import java.util.List;
public class BeatDetectorTest {
 static final int RATE=16000;
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}

 /** Small repeatable noise from -1 to 1. */
 static double noise(long n){long h=n*0x9E3779B97F4A7C15L;h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;return ((h>>>11)/(double)(1L<<53))*2-1;}

 /** A kick drum: a sine that drops from about 110 Hz to 50 Hz and dies away. */
 static void kick(double[] x,double at,double amp){
  int start=(int)(at*RATE);double phase=0;
  for(int n=start;n<Math.min(x.length,start+RATE/2);n++){
   double t=(n-start)/(double)RATE,f=50+60*Math.exp(-t/.03);
   phase+=2*Math.PI*f/RATE;
   x[n]+=amp*Math.exp(-t/.12)*Math.sin(phase);
  }
 }
 /** A hi-hat: a short burst of bright noise. */
 static void hat(double[] x,double at,double amp){
  int start=(int)(at*RATE);
  for(int n=start;n<Math.min(x.length,start+RATE/20);n++){
   double t=(n-start)/(double)RATE;
   x[n]+=amp*Math.exp(-t/.02)*(noise(n)-noise(n-1))*.5;
  }
 }
 /** The rest of a song: chords, a sustained bass note, hats on every eighth note and a little noise. [bed] scales the loudness of the whole bed. */
 static void bed(double[] x,double bed,double bassNote,double bpm,double from){
  double eighth=60.0/bpm/2;
  for(int n=0;n<x.length;n++){
   double t=n/(double)RATE;
   x[n]+=bed*(.5*Math.sin(2*Math.PI*220*t)+.4*Math.sin(2*Math.PI*330*t)+.3*Math.sin(2*Math.PI*1000*t)+.4*noise(n))+bassNote*Math.sin(2*Math.PI*55*t);
  }
  for(double t=from;t<x.length/(double)RATE-.1;t+=eighth)hat(x,t,bed*3);
 }
 static short[] pcm(double[] x){short[] s=new short[x.length/160*160];for(int i=0;i<s.length;i++)s[i]=(short)Math.round(Math.max(-1,Math.min(1,x[i]))*32767);return s;}

 /** Times in seconds at which the detector reported a beat. */
 static List<Double> run(short[] s,int sensitivity){
  BeatDetector d=new BeatDetector();List<Double> out=new ArrayList<>();short[] f=new short[160];
  for(int i=0;i+160<=s.length;i+=160){
   System.arraycopy(s,i,f,0,160);
   TransientDetector.Onset o=d.process(f,(long)(i*1000.0/RATE),sensitivity);
   if(o!=null){
    check(o.strong()&&o.bass()>=.6f&&o.strength()>=.3f&&o.strength()<=1f,"a beat is strong, low and between 0.3 and 1");
    out.add(i/(double)RATE);
   }
  }
  return out;
 }
 static List<Double> oldDetector(short[] s,int sensitivity){
  TransientDetector d=new TransientDetector();List<Double> out=new ArrayList<>();short[] f=new short[160];
  for(int i=0;i+160<=s.length;i+=160){
   System.arraycopy(s,i,f,0,160);
   if(d.process(f,(long)(i*1000.0/RATE),sensitivity)!=null)out.add(i/(double)RATE);
  }
  return out;
 }
 /** How many of the [kicks] got a report within 80 ms after them, and how many reports belong to no kick. */
 static int[] score(List<Double> found,List<Double> kicks){
  int hit=0,extra=0;
  for(double k:kicks)for(double f:found)if(f>=k-.01&&f<=k+.08){hit++;break;}
  for(double f:found){boolean near=false;for(double k:kicks)if(f>=k-.01&&f<=k+.08)near=true;if(!near)extra++;}
  return new int[]{hit,extra};
 }

 public static void main(String[] args){
  // 1. A quiet song at 120 BPM, a kick on every beat, hats, chords and a bass note under it.
  double[] x=new double[RATE*10];
  List<Double> kicks=new ArrayList<>();
  bed(x,.04,.05,120,.25);
  for(double t=1.0;t<9.5;t+=.5){kick(x,t,.5);kicks.add(t);}
  short[] s=pcm(x);
  int[] r=score(run(s,65),kicks);
  System.out.println("quiet song: "+r[0]+" of "+kicks.size()+" kicks, "+r[1]+" extra reports");
  check(r[0]>=kicks.size()-1&&r[1]<=1,"quiet song kicks");

  // 2. A loud, dense mix. The whole sound is loud, so a kick barely changes the total loudness.
  x=new double[RATE*10];kicks.clear();
  bed(x,.16,.14,120,.25);
  for(double t=1.0;t<9.5;t+=.5){kick(x,t,.45);kicks.add(t);}
  s=pcm(x);
  List<Double> found=run(s,65);
  r=score(found,kicks);
  int[] old=score(oldDetector(s,65),kicks);
  System.out.println("dense mix: "+r[0]+" of "+kicks.size()+" kicks, "+r[1]+" extra reports (the onset detector alone: "+old[0]+" hits, "+old[1]+" extra)");
  check(r[0]>=kicks.size()-2&&r[1]<=2,"dense mix kicks");
  check(r[0]>=old[0],"the low band finds at least as many kicks as the broadband onset detector");

  // 3. Fast music, 170 BPM, kicks 353 ms apart.
  x=new double[RATE*10];kicks.clear();
  bed(x,.06,.06,170,.2);
  for(double t=1.0;t<9.5;t+=60.0/170){kick(x,t,.5);kicks.add(t);}
  r=score(run(pcm(x),65),kicks);
  System.out.println("fast song: "+r[0]+" of "+kicks.size()+" kicks, "+r[1]+" extra reports");
  check(r[0]>=kicks.size()-1&&r[1]<=1,"fast song kicks");

  // 4. A very quiet song still works: the kicks are about 40 dB under full scale.
  x=new double[RATE*8];kicks.clear();
  bed(x,.004,.004,120,.25);
  for(double t=1.0;t<7.5;t+=.5){kick(x,t,.05);kicks.add(t);}
  r=score(run(pcm(x),65),kicks);
  System.out.println("quiet kicks: "+r[0]+" of "+kicks.size()+" kicks, "+r[1]+" extra reports");
  check(r[0]>=kicks.size()-1&&r[1]<=1,"quiet kicks");

  // 5. Hats, chords and noise with no kick give nothing.
  x=new double[RATE*8];
  bed(x,.12,0,120,.25);
  check(run(pcm(x),65).isEmpty(),"no kick, no beat");

  // 6. A steady bass note gives one report at its start and none while it holds.
  x=new double[RATE*6];
  for(int n=RATE/2;n<x.length;n++)x[n]=.3*Math.sin(2*Math.PI*55*n/(double)RATE);
  found=run(pcm(x),65);
  System.out.println("steady bass note: "+found.size()+" report(s)");
  check(found.size()<=1&&(found.isEmpty()||found.get(0)<1.0),"a held note reports only its start");

  // 7. Silence and very faint room noise give nothing.
  x=new double[RATE*5];
  for(int n=0;n<x.length;n++)x[n]=.0004*noise(n);
  check(run(pcm(x),65).isEmpty(),"room noise gives no beat");
  check(run(new short[RATE*3],65).isEmpty(),"silence gives no beat");

  // 8. Higher sensitivity finds more of the soft kicks, lower sensitivity fewer. Never the other way round.
  x=new double[RATE*10];kicks.clear();
  bed(x,.1,.08,120,.25);
  for(double t=1.0;t<9.5;t+=.5){kick(x,t,.12+.1*((int)(t*2)%3));kicks.add(t);}
  s=pcm(x);
  int low=score(run(s,10),kicks)[0],mid=score(run(s,65),kicks)[0],high=score(run(s,100),kicks)[0];
  System.out.println("soft and loud kicks by sensitivity 10/65/100: "+low+"/"+mid+"/"+high+" of "+kicks.size());
  check(low<=mid&&mid<=high,"more sensitivity never finds fewer kicks");

  // 9. Two beats are never closer than the refractory time.
  found=run(pcm(x),100);
  for(int i=1;i<found.size();i++)check(found.get(i)-found.get(i-1)>=.119,"refractory time");
  System.out.println("Sonapt beat detector tests passed");
 }
}
