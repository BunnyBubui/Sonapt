import com.app.sonapt.*;
import java.io.*;
public final class ImpactNetTest{
 static final Detector.Mode W=Detector.Mode.WUXIA_CINEMA;
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static TransientDetector.Onset o(long t){return new TransientDetector.Onset(t,.75f,.4f,.6f,3,true);}
 static HybridEngine.Context c(long t,float speech,float music,float score){return new HybridEngine.Context(t,speech,music,Detector.Kind.IMPACT,score,"Thump, thud");}
 static final ImpactNet.Prediction GOOD=new ImpactNet.Prediction(ImpactNet.Type.METAL,.94f);
 public static void main(String[] args)throws Exception{
  ImpactNet model=ImpactNet.load(new FileInputStream(args[0]));
  float[] s=model.scores(ImpactNet.features(new short[ImpactNet.SAMPLES]));float sum=0;
  for(float x:s){check(Float.isFinite(x)&&x>=0&&x<=1,"finite score");sum+=x;}
  check(Math.abs(sum-1)<.0001,"normalized");
  try{ImpactNet.load(new ByteArrayInputStream(new byte[16]));throw new AssertionError("invalid model accepted");}catch(IOException expected){}
  HybridEngine h=new HybridEngine();TransientDetector.Onset a=o(1000);
  check(h.onset(a,1000,65,W,65)==null,"no context");
  check(h.refine(a,GOOD,1040,65,W,65)==null,"short model never alone");
  HybridEngine.Pulse p=h.update(c(1050,0,0,.25f),1060,65,W,65,.1f);
  check(p!=null&&p.path().equals("ImpactNet + YAMNet"),"weak AI corroborated by short model");
  check(h.refine(a,GOOD,1070,65,W,65)==null,"no duplicate");
  h=new HybridEngine();a=o(2000);h.onset(a,2000,65,W,65);h.refine(a,GOOD,2040,65,W,65);
  check(h.update(c(2050,.5f,0,.25f),2060,65,W,65,.1f)==null,"speech veto");
  h=new HybridEngine();a=o(3000);h.onset(a,3000,65,W,65);h.refine(a,GOOD,3040,65,W,65);
  check(h.update(c(3050,0,.5f,.25f),3060,65,W,65,.1f)==null,"music veto");
  h=new HybridEngine();a=o(4000);h.onset(a,4000,65,W,65);h.refine(a,new ImpactNet.Prediction(ImpactNet.Type.NONE,.99f),4040,65,W,65);
  check(h.update(c(4050,0,0,.25f),4060,65,W,65,.1f)==null,"negative classification");
  h=new HybridEngine();a=o(5000);h.onset(a,5000,65,W,65);
  h.configure(new LabConfig(LabConfig.Response.PRECISION,50,50,50,50,50,50,true,true),W);
  check(h.refine(a,GOOD,5040,65,W,65)==null,"stale config");
  h=new HybridEngine();a=o(6000);h.onset(a,6000,65,W,65);
  check(h.update(c(6010,0,0,.25f),6020,65,W,65,.1f)==null,"weak alone");
  check(h.refine(a,GOOD,6040,65,W,65)!=null,"refine after classification");
  System.out.println("ImpactNet model and fusion tests passed");
 }
}
