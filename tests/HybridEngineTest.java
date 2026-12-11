import com.app.sonapt.*;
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
  // The jump rule: a loud, sharp hit that the AI did not confirm in time.
  HybridEngine.Catch NORMAL=HybridEngine.Catch.NORMAL,HIGH=HybridEngine.Catch.HIGH,OFF=HybridEngine.Catch.OFF;
  check(HybridEngine.Catch.parse("off")==OFF&&HybridEngine.Catch.parse("HIGH")==HIGH&&HybridEngine.Catch.parse(null)==NORMAL&&HybridEngine.Catch.parse("x")==NORMAL,"catch setting is read, and a bad value means Normal");
  h=new HybridEngine();hit(h,5000);
  check(update(h,ctx(5010,.1f,.6f,.30f),5030)==null,"music scene: the AI alone does not confirm");
  check(h.catchMissed(5100,80,MODE,NORMAL)==null,"too early to give up on the AI");
  HybridEngine.Pulse added=h.catchMissed(5210,80,MODE,NORMAL);
  check(added!=null&&"Caught by jump rule".equals(added.path())&&added.onset()==5000,"a strong jump is added after the wait");
  check(added.kind()==Detector.Kind.IMPACT||added.kind()==Detector.Kind.BASS,"the added hit is an impact or a rumble");
  check(h.catchMissed(5220,80,MODE,NORMAL)==null,"a hit is added only once");
  check(update(h,ctx(5230,0,0,.9f),5240)==null,"the AI cannot play the same onset again");
  check(h.caught()==1,"one hit was added");
  h=new HybridEngine();hit(h,6000);
  check(h.catchMissed(6220,80,MODE,OFF)==null,"Off adds nothing");
  check(h.catchMissed(6230,80,MODE,NORMAL)!=null,"the same onset is still there for Normal");
  h=new HybridEngine();h.onset(new TransientDetector.Onset(7000,.6f,.3f,.3f,2.5f,false),7000,80,MODE,65);
  check(h.catchMissed(7210,80,MODE,NORMAL)==null,"Normal skips a weaker jump");
  check(h.catchMissed(7215,80,MODE,HIGH)!=null,"High accepts a clear but weaker jump");
  h=new HybridEngine();h.onset(new TransientDetector.Onset(7500,.3f,.3f,.3f,2.5f,false),7500,80,MODE,65);
  check(h.catchMissed(7710,80,MODE,HIGH)==null,"High still skips a faint jump");
  h=new HybridEngine();hit(h,8000);update(h,ctx(8010,.6f,0,.1f),8020);
  check(h.catchMissed(8210,80,MODE,HIGH)==null,"speech blocks the jump rule");
  h=new HybridEngine();hit(h,8500);update(h,ctx(8510,0,.9f,.1f),8520);
  check(h.catchMissed(8710,80,MODE,NORMAL)==null,"Normal skips a scene that is almost all music");
  check(h.catchMissed(8715,80,MODE,HIGH)!=null,"High still catches a hit in a very musical scene");
  h=new HybridEngine();hit(h,9000);
  check(h.catchMissed(9300,80,MODE,HIGH)==null,"a hit older than the pending time is not caught");
  h=new HybridEngine();hit(h,10000);hit(h,10100);
  check(h.catchMissed(10210,80,MODE,HIGH)!=null,"the first of two close hits is caught");
  check(h.catchMissed(10310,80,MODE,HIGH)==null,"a run of beats is not turned into a run of impacts");
  h=new HybridEngine();h.configure(new LabConfig(LabConfig.Response.PRECISION,50,50,50,50,50,50,true,true),MODE);hit(h,11000);
  check(h.catchMissed(11220,80,MODE,HIGH)==null,"Precision response never adds hits");
  h=new HybridEngine();h.configure(new LabConfig(LabConfig.Response.ULTRA_FAST,50,50,50,50,50,50,true,true),MODE);hit(h,12000);
  check(h.catchMissed(12100,80,MODE,NORMAL)==null&&h.catchMissed(12150,80,MODE,NORMAL)!=null,"Ultra Fast gives up on the AI sooner, so it adds hits sooner");
  // Music mode: beats play without the AI, speech alone is skipped, hi-hats are skipped, beats keep their distance.
  Detector.Mode MUS=Detector.Mode.MUSIC;
  h=new HybridEngine();
  HybridEngine.Pulse kick=h.onset(new TransientDetector.Onset(20000,.8f,.70f,.2f,3,true),20000,80,MUS,65);
  check(kick!=null&&kick.kind()==Detector.Kind.BASS&&HybridEngine.BEAT_PATH.equals(kick.path())&&kick.onset()==20000,"a kick plays as a bass pulse at once, with no AI");
  check(h.onset(new TransientDetector.Onset(20100,.8f,.20f,.6f,4,true),20100,80,MUS,65)==null,"a second beat 100 ms later is too close");
  HybridEngine.Pulse snare=h.onset(new TransientDetector.Onset(20300,.8f,.20f,.6f,4,true),20300,80,MUS,65);
  check(snare!=null&&snare.kind()==Detector.Kind.IMPACT,"a bright strong hit plays as an impact");
  check(h.onset(new TransientDetector.Onset(20600,.32f,.10f,.5f,2,false),20600,80,MUS,65)==null,"a faint bright onset (hi-hat) is skipped");
  h=new HybridEngine();
  h.update(ctx(30000,.9f,.05f,.0f),30010,80,MUS,65,.08f);
  check(h.onset(new TransientDetector.Onset(30050,.8f,.5f,.4f,3,true),30050,80,MUS,65)==null,"speech with no music under it is not a beat");
  h=new HybridEngine();
  h.update(ctx(31000,.9f,.7f,.0f),31010,80,MUS,65,.08f);
  check(h.onset(new TransientDetector.Onset(31050,.8f,.5f,.4f,3,true),31050,80,MUS,65)!=null,"a sung or spoken line over music still beats");
  // A kick from the low-band detector plays as a bass beat, keeps the music gap and is skipped over bare speech.
  h=new HybridEngine();
  HybridEngine.Pulse k1=h.kick(new TransientDetector.Onset(40000,.7f,.8f,.2f,3,true),40000,80);
  check(k1!=null&&k1.kind()==Detector.Kind.BASS&&HybridEngine.BEAT_PATH.equals(k1.path()),"a kick plays as a bass beat");
  check(h.kick(new TransientDetector.Onset(40100,.7f,.8f,.2f,3,true),40100,80)==null&&h.kick(new TransientDetector.Onset(40200,.7f,.8f,.2f,3,true),40200,80)!=null,"kicks keep the music gap");
  h=new HybridEngine();
  h.update(ctx(41000,.9f,.05f,.0f),41010,80,MUS,65,.08f);
  check(h.kick(new TransientDetector.Onset(41050,.7f,.8f,.2f,3,true),41050,80)==null,"a low voice with no music under it is not a kick");
  h=new HybridEngine();
  check(h.onset(new TransientDetector.Onset(32000,.8f,.5f,.4f,3,true),32000,80,Detector.Mode.WUXIA_CINEMA,65)==null,"other modes still wait for the AI");
  check(h.catchMissed(32220,80,MUS,HybridEngine.Catch.HIGH)==null,"nothing waits in Music, so the jump rule has nothing to add");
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
