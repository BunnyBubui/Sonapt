import th.ogay.sonapt.*;
public final class HapticLabTest {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static LabConfig cfg(LabConfig.Response r,int i,int b,int s,int d,int t,boolean speech,boolean music){return new LabConfig(r,i,b,s,50,d,t,speech,music);}
 static int peak(HapticEnvelope.Pattern p){int max=0;for(int a:p.amplitudes())max=Math.max(a,max);return max;}
 static final Detector.Kind IMP=Detector.Kind.IMPACT;static final Detector.Mode W=Detector.Mode.WUXIA_CINEMA;
 static TransientDetector.Onset o(long t){return new TransientDetector.Onset(t,.6f,.5f,.5f,4,true);}
 static HybridEngine.Context c(long t,float speech,float music,float score){return new HybridEngine.Context(t,speech,music,IMP,score,"Impact");}
 static HybridEngine.Pulse eval(LabConfig l,float speech,float music,float score){
  HybridEngine h=new HybridEngine();h.configure(l,W);h.onset(o(1000),1000,80,W,65);return h.update(c(1010,speech,music,score),1020,80,W,65,.1f);
 }
 public static void main(String[] args){
  LabConfig n=LabConfig.DEFAULT;
  LabConfig boosted=cfg(LabConfig.Response.BALANCED,100,100,50,50,50,true,true);
  check(peak(HapticEnvelope.synthesize(IMP,80,.5f,.6f,.5f,boosted))>peak(HapticEnvelope.synthesize(IMP,80,.5f,.6f,.5f,n)),"boost increases strength");
  LabConfig sharp=cfg(LabConfig.Response.BALANCED,50,50,100,0,100,true,true);
  check(HapticEnvelope.synthesize(IMP,80,.7f,.5f,.5f,sharp).duration()<HapticEnvelope.synthesize(IMP,80,.7f,.5f,.5f,n).duration(),"sharper shorter");
  check(sharp.dspSensitivity(65)>65&&sharp.customEnvelope(),"transient and waveform selection");
  check(peak(HapticEnvelope.synthesize(IMP,0,1,1,1,boosted))==0,"master mute");
  LabConfig precision=cfg(LabConfig.Response.PRECISION,50,50,50,50,50,true,true);
  LabConfig immersive=cfg(LabConfig.Response.IMMERSIVE,50,50,50,50,50,true,true);
  LabConfig fast=cfg(LabConfig.Response.ULTRA_FAST,50,50,50,50,50,true,true);
  check(precision.effectiveGap(65)==120&&fast.hopSamples()==1280,"response modes");
  check(eval(precision,0,0,.40f)==null&&eval(immersive,0,0,.40f)!=null,"threshold presets");
  check(eval(n,.40f,0,.50f)==null,"speech veto default");
  LabConfig relaxed=cfg(LabConfig.Response.BALANCED,50,50,50,50,50,false,false);
  check(eval(relaxed,.40f,0,.50f)!=null&&eval(relaxed,.9f,0,.5f)==null,"relaxed but strong speech veto");
  check(eval(n,0,.5f,.45f)==null&&eval(relaxed,0,.5f,.45f)!=null,"music control");
  HybridEngine h=new HybridEngine();h.configure(precision,W);
  h.update(c(1000,0,0,.85f),1010,80,W,65,.1f);
  check(h.onset(o(1100),1100,80,W,65)==null,"precision does not fast trigger");
  check(h.update(c(1110,0,0,.85f),1120,80,W,65,.1f)!=null,"precision confirms");
  h.configure(fast,W);check(h.onset(o(1250),1250,80,W,65)==null,"mode switch invalidates context");
  check(h.update(c(1260,0,0,.85f),1270,80,W,65,.1f)!=null,"new mode confirms");
  System.out.println("Haptic Lab tests passed");
 }
}
