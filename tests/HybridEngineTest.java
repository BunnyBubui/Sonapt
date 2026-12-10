import th.ogay.sonapt.*;
public class HybridEngineTest {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static final Detector.Mode MODE=Detector.Mode.WUXIA_CINEMA;
 static TransientDetector.Onset onset(long t){return new TransientDetector.Onset(t,.9f,.3f,.6f,4,true);}
 static HybridEngine.Context ctx(long t,float speech,float music,float effect){return new HybridEngine.Context(t,speech,music,Detector.Kind.IMPACT,effect,"Thump, thud");}
 static HybridEngine.Pulse update(HybridEngine h,HybridEngine.Context c,long t){return h.update(c,t,80,MODE,65,.08f);}
 static HybridEngine.Pulse hit(HybridEngine h,long t){return h.onset(onset(t),t,80,MODE,65);}
 public static void main(String[] args){
  HybridEngine h=new HybridEngine();
  check(hit(h,1000)==null,"no context cannot vibrate");
  check(update(h,ctx(1050,.95f,0,.45f),1060)==null,"speech veto");
  check(hit(h,1080)==null,"speech context blocks fast path");
  check(update(h,ctx(1120,.2f,0,.7f),1140)!=null,"pending impact confirmed");
  check(hit(h,1220)!=null,"fast repeated impact");
  check(hit(h,1250)==null,"minimum gap");
  check(update(h,ctx(1260,0,0,.7f),1260)==null,"no duplicate in minimum gap");
  check(hit(h,1310)!=null,"another repeated impact");
  check(hit(h,1600)==null,"expired context cannot fast trigger");
  check(update(h,ctx(1610,.1f,.8f,.55f),1620)==null,"music veto");
  h=new HybridEngine();check(hit(h,2000)==null,"cold start");
  check(update(h,ctx(2010,.35f,0,.8f),2030)!=null,"strong mixed dialogue impact");
  h=new HybridEngine();hit(h,3000);
  check(update(h,ctx(3010,0,0,.8f),3300)==null,"stale onset dropped");
  h=new HybridEngine();hit(h,4000);
  check(update(h,ctx(3990,0,0,.8f),4020)==null,"AI must contain onset");
  check(update(h,ctx(4010,0,0,.8f),4040)!=null,"new window confirms");
  TransientDetector d=new TransientDetector();short[] zeros=new short[160];
  for(int i=0;i<20;i++)check(d.process(zeros,i*10,65)==null,"silence");
  short[] transientPcm=new short[160];for(int i=0;i<22;i++)transientPcm[i]=(short)(i%2==0?28000:-28000);
  check(d.process(transientPcm,200,65)!=null,"broadband impulse");
  for(int i=0;i<6;i++)d.process(zeros,210+i*10,65);
  check(d.process(transientPcm,280,65)!=null,"second impulse");
  String[] names={"Speech","Other"};float[] scores={.9f,0};
  check(HybridEngine.classify(names,scores,1,MODE).kind()==null,"no allowlisted class");
  System.out.println("Hybrid regression tests passed");
 }
}
