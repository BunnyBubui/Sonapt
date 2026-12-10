import th.ogay.sonapt.*;
import java.io.*;
import java.util.*;
public final class PerformanceTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args)throws Exception{
  QuietScheduler q=new QuietScheduler();
  int count=0;for(int i=0;i<100;i++)if(q.tick(160,1600,true,0,0,true))count++;
  check(count==3,"idle schedule");check(q.quiet(),"idle");
  check(q.tick(160,1600,true,.02f,.02f,true),"immediate wake");
  check(!q.quiet(),"active");
  count=0;for(int i=0;i<100;i++)if(q.tick(160,1600,true,.02f,.02f,true))count++;
  check(count==10,"active hop preserved");
  q=new QuietScheduler();count=0;for(int i=0;i<100;i++)if(q.tick(160,1600,true,0,0,false))count++;
  check(count==10,"disabled idle scheduling");
  PerfStats s=new PerfStats();check(s.snapshot().aiP95()==-1,"empty");
  for(int i=1;i<=100;i++)s.ai(i);
  s.silent();s.windowDrop();s.impact(2);s.dispatch(12);s.pulseDrop();
  PerfStats.Snapshot p=s.snapshot();
  check(p.aiCount()==100&&p.aiMean()==50.5&&p.aiP95()==100,"bounded histogram");
  check(p.silent()==1&&p.windowDrops()==1&&p.pulseDrops()==1&&p.dispatchP95()==15,"counters");
  String[] labels=new String[521];Arrays.fill(labels,"Other");labels[0]="Speech";labels[140]="Music";labels[420]="Explosion";labels[450]="Whoosh, swoosh, swish";labels[451]="Thump, thud";labels[452]="Thunder";
  HybridEngine.LabelIndex index=new HybridEngine.LabelIndex(labels);
  float[] scores=new float[521];scores[0]=.35f;scores[140]=.12f;scores[450]=.9f;scores[451]=.4f;
  check(index.classify(scores,10,Detector.Mode.WUXIA_CINEMA).kind()==Detector.Kind.SWISH,"swish label");
  scores[452]=.95f;
  check(index.classify(scores,10,Detector.Mode.GAMING).kind()==Detector.Kind.SWISH,"thunder is off in gaming");
  check(index.classify(scores,10,Detector.Mode.WUXIA_CINEMA).kind()==Detector.Kind.THUNDER,"thunder in wuxia_cinema");
  check(index.classify(scores,10,Detector.Mode.WUXIA_CINEMA).speech()==.35f,"speech unchanged");
  ImpactNet model=ImpactNet.load(new FileInputStream(args[0]));Random r=new Random(12);short[] clip=new short[ImpactNet.SAMPLES];
  for(int i=0;i<100;i++){
   for(int j=0;j<clip.length;j++)clip[j]=(short)r.nextInt(20000);
   float[] baseline=model.scores(ImpactNet.features(clip));int best=0;for(int j=1;j<baseline.length;j++)if(baseline[j]>baseline[best])best=j;
   ImpactNet.Prediction pred=model.predict(clip);check(pred.type().ordinal()==best&&Math.abs(pred.confidence()-baseline[best])<1e-6,"scratch equivalence");
  }
  for(int i=0;i<300;i++)model.predict(clip);
  long start=System.nanoTime();for(int i=0;i<2000;i++)model.predict(clip);double us=(System.nanoTime()-start)/2000.0/1000.0;
  System.out.printf(Locale.ROOT,"Host JVM ImpactNet feature + inference: %.2f us mean (not Android)%n",us);
  System.out.println("Performance regression tests passed");
 }
}
