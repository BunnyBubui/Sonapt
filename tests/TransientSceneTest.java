import com.app.sonapt.*;
import java.util.ArrayList;
import java.util.List;
/**
 * Film-like scenes made of numbers: a music score, speech, drums and body hits at a chosen level above the scene.
 * They stand in for a real film, which this test cannot use, so they only guard against going back to a detector that
 * misses a hit under a loud score (the old one found about half of the hits 9 dB above the scene and almost none with the default Catch setting).
 */
public class TransientSceneTest {
 static final int RATE=16000;
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static double noise(long n){long h=n*0x9E3779B97F4A7C15L;h^=h>>>29;h*=0xBF58476D1CE4E5B9L;h^=h>>>32;return ((h>>>11)/(double)(1L<<53))*2-1;}
 static void scale(double[] x,double rms){double e=0;for(double v:x)e+=v*v;double g=rms/Math.sqrt(e/x.length+1e-12);for(int i=0;i<x.length;i++)x[i]*=g;}
 /** Pads, hiss and low rumble, as loud as [rms]. */
 static double[] score(int len,double rms){
  double[] x=new double[len],fr={110,138.6,165,220,277,330,440,554,660,880};double lp=0,lp2=0;
  for(int n=0;n<len;n++){
   double t=n/(double)RATE,v=0;
   for(int i=0;i<fr.length;i++)v+=1.0/(1+i*.35)*(.6+.4*Math.sin(2*Math.PI*(.13+.05*i)*t+i))*Math.sin(2*Math.PI*fr[i]*(1+.002*Math.sin(2*Math.PI*5*t))*t+i*1.7);
   double w=noise(n*7+1);lp+=.12*(w-lp);lp2+=.02*(w-lp2);
   x[n]=v*.6+lp*2.2+lp2*5;
  }
  scale(x,rms);return x;
 }
 /** Syllables that ramp up over 40 ms, with a short noisy consonant in front. */
 static double[] speech(int len,double rms){
  double[] x=new double[len],gate=new double[len],soft=new double[len];int ramp=(int)(.04*RATE);double acc=0;
  for(int n=0;n<len;n++)gate[n]=Math.max(0,Math.sin(2*Math.PI*3.7*n/(double)RATE))>.15?1:0;
  for(int n=0;n<len;n++){acc+=gate[n];if(n>=ramp)acc-=gate[n-ramp];soft[n]=acc/ramp;}
  for(int n=0;n<len;n++){
   double t=n/(double)RATE,f0=120+25*Math.sin(2*Math.PI*.7*t),v=0;
   for(int h=1;h<=30;h++){double f=h*f0;v+=(Math.exp(-Math.pow((f-700)/350,2))+.7*Math.exp(-Math.pow((f-1500)/500,2))+.3*Math.exp(-Math.pow((f-2600)/700,2)))/h*Math.sin(2*Math.PI*f*t+h);}
   x[n]=soft[n]*v+1.2*Math.max(0,soft[Math.min(len-1,n+ramp)]-soft[n])*noise(n+5);
  }
  scale(x,rms);return x;
 }
 /** Kick, snare and hats at [bpm]. */
 static double[] drums(int len,double rms,double bpm){
  double[] x=new double[len];double beat=60.0/bpm;
  for(double t=.5;t<len/(double)RATE-1;t+=beat){
   int at=(int)(t*RATE);double ph=0;
   for(int n=0;n<RATE/2&&at+n<len;n++){double tt=n/(double)RATE;ph+=2*Math.PI*(50+60*Math.exp(-tt/.03))/RATE;x[at+n]+=Math.exp(-tt/.12)*Math.sin(ph);}
   int sn=at+(int)(beat/2*RATE);
   for(int n=0;n<RATE/4&&sn+n<len;n++)x[sn+n]+=.7*Math.exp(-n/(double)RATE/.05)*noise(sn+n);
  }
  scale(x,rms);return x;
 }
 /** A body hit: a low thud, a sharp crack and a tail. Its loudest 10 ms frame is [db] above [ref] RMS. [crack] is how bright it is. */
 static void hit(double[] x,int at,double ref,double db,double crack){
  int len=x.length;double[] h=new double[len];double phase=0;
  for(int n=0;n<RATE&&at+n<len;n++){
   double t=n/(double)RATE;phase+=2*Math.PI*(45+75*Math.exp(-t/.04))/RATE;
   h[at+n]=.8*Math.exp(-t/.09)*Math.sin(phase)+crack*Math.exp(-t/.012)*(noise(at+n)*.7+.3*(noise(at+n)-noise(at+n-1)))+.12*Math.exp(-t/.25)*noise(at+n+99);
  }
  double peak=0;for(int s=at;s+160<=Math.min(len,at+RATE/4);s+=40){double e=0;for(int i=0;i<160;i++)e+=h[s+i]*h[s+i];peak=Math.max(peak,Math.sqrt(e/160));}
  double g=ref*Math.pow(10,db/20)/peak;
  for(int i=at;i<Math.min(len,at+RATE);i++)x[i]+=h[i]*g;
 }
 static short[] pcm(double[] x){short[] s=new short[x.length/160*160];for(int i=0;i<s.length;i++)s[i]=(short)Math.round(Math.max(-1,Math.min(1,x[i]))*32767);return s;}

 /** Plays a scene through the onset detector and the engine as the capture service does, and returns the pulse times in milliseconds. */
 static List<Integer> pulses(short[] s,HybridEngine.Catch level,float speech,float music,int[] onsetCount){
  Detector.Mode mode=Detector.Mode.WUXIA_CINEMA;
  TransientDetector d=new TransientDetector();HybridEngine h=new HybridEngine();h.configure(LabConfig.DEFAULT,mode);
  short[] f=new short[160];List<Integer> out=new ArrayList<>();
  for(int i=0;i+160<=s.length;i+=160){
   System.arraycopy(s,i,f,0,160);long now=i/16;
   TransientDetector.Onset o=d.process(f,now,65);
   if(o!=null){onsetCount[0]++;if(h.onset(o,now,80,mode,65)!=null)out.add((int)now);}
   // The AI hears music and cannot see an 80 ms hit inside it: a low impact score.
   if(now%100==0&&h.update(new HybridEngine.Context(now,speech,music,Detector.Kind.IMPACT,.12f,"Thump, thud"),now,80,mode,65,.1f)!=null)out.add((int)now);
   if(h.catchMissed(now,80,mode,level)!=null)out.add((int)now);
  }
  return out;
 }
 static int found(List<Integer> pulses,List<Integer> hits){int n=0;for(int t:hits)for(int p:pulses)if(p>=t-10&&p<=t+300){n++;break;}return n;}

 public static void main(String[] args){
  for(double bed:new double[]{.02,.05,.10}){
   for(double[] c:new double[][]{{9,1.0},{12,1.0},{12,.4}}){
    int len=RATE*40;double[] x=score(len,bed);List<Integer> hits=new ArrayList<>();
    for(int k=0;k<10;k++){int at=RATE*(2+k*38/10);hit(x,at,bed,c[0],c[1]*(1.0+.5*(k%3)));hits.add(at/16);}
    List<Integer> p=pulses(pcm(x),HybridEngine.Catch.NORMAL,.05f,.7f,new int[1]);
    int n=found(p,hits);
    System.out.println("score "+bed+", hit +"+c[0]+" dB, crack x"+c[1]+": "+n+" of 10 hits played with Catch Normal");
    check(n>=(c[0]>=12?9:8),"a hit "+c[0]+" dB over a score of "+bed+" is played (crack "+c[1]+"), found "+n);
   }
  }
  // Scenes with no hits stay quiet: a score, a score with drums, and a score with speech (the AI hears speech).
  for(double bed:new double[]{.03,.08}){
   int len=RATE*60;double[] sc=score(len,bed),dr=drums(len,bed*.7,110),sp=speech(len,bed*.8);
   double[] withDrums=sc.clone(),withSpeech=sc.clone();for(int i=0;i<len;i++){withDrums[i]+=dr[i];withSpeech[i]+=sp[i];}
   int a=pulses(pcm(sc),HybridEngine.Catch.NORMAL,.05f,.7f,new int[1]).size();
   int b=pulses(pcm(withDrums),HybridEngine.Catch.NORMAL,.05f,.7f,new int[1]).size();
   int[] onsets=new int[1];
   int c=pulses(pcm(withSpeech),HybridEngine.Catch.NORMAL,.5f,.5f,onsets).size();
   System.out.println("score "+bed+", a minute with no hits: "+a+" pulses alone, "+b+" with drums, "+c+" with speech ("+onsets[0]+" onsets)");
   check(a<=4&&b<=4,"a score and a score with drums stay quiet");
   check(c==0&&onsets[0]<=12,"speech is not taken for hits");
  }
  System.out.println("Sonapt film scene tests passed");
 }
}
