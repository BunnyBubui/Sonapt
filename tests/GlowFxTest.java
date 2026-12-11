import com.app.sonapt.*;
public final class GlowFxTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 public static void main(String[] args){
  for(Detector.Kind k:Detector.Kind.values()){
   float end=GlowFx.lifeMs(k);
   check(end>=200&&end<=1600,"life is short enough to follow fast scenes "+k);
   check(GlowFx.envelope(k,0f)==0f,"dark before the start "+k);
   check(GlowFx.envelope(k,end)==0f,"dark at the end "+k);
   check(GlowFx.envelope(k,end+500f)==0f,"dark after the end "+k);
   float peak=0;
   for(float t=0;t<=end;t+=5f){
    float v=GlowFx.envelope(k,t);
    check(v>=0f&&v<=1f,"brightness stays within 0 and 1 "+k+" at "+t);
    peak=Math.max(peak,v);
   }
   check(peak>=.8f,"every effect reaches a clearly visible peak "+k);
  }
  check(GlowFx.envelope(Detector.Kind.SHOT,35f)==1f,"gunshot peaks on its key");
  check(GlowFx.envelope(Detector.Kind.SHOT,150f)<.6f,"gunshot fades quickly");
  check(GlowFx.envelope(Detector.Kind.EXPLOSION,600f)>GlowFx.envelope(Detector.Kind.SHOT,150f),"explosion lingers longer than a gunshot");
  check(GlowFx.envelope(Detector.Kind.ENERGY,350f)<GlowFx.envelope(Detector.Kind.ENERGY,700f),"energy builds up before it releases");
  check(GlowFx.envelope(Detector.Kind.THUNDER,140f)<GlowFx.envelope(Detector.Kind.THUNDER,55f),"thunder flickers");
  check(GlowFx.envelope(Detector.Kind.BASS,420f)==0f&&GlowFx.envelope(Detector.Kind.BASS,600f)>.6f,"bass breathes twice");
  // A beat in Music mode is one short pulse: up fast, down once, gone by 0.32 s.
  check(GlowFx.beatEnvelope(0f)==0f&&GlowFx.beatEnvelope(45f)==1f&&GlowFx.beatEnvelope(320f)==0f&&GlowFx.beatEnvelope(500f)==0f,"beat pulse ends");
  float prev=1f;boolean falling=true;
  for(float ms=45f;ms<320f;ms+=5f){float v=GlowFx.beatEnvelope(ms);if(v>prev+1e-6f)falling=false;prev=v;}
  check(falling,"a beat has one peak only");
  check(GlowFx.BEAT_MS<GlowFx.lifeMs(Detector.Kind.BASS)&&GlowFx.BEAT_MS<GlowFx.lifeMs(Detector.Kind.IMPACT),"a beat is shorter than the long effects");
  // Direction: a sound on one side lights that side, a centred or unknown sound lights every edge.
  float[] u=new float[4];
  GlowFx.sideWeights(Float.NaN,u);check(u[0]==1f&&u[1]==1f&&u[2]==1f&&u[3]==1f,"unknown direction lights every edge");
  GlowFx.sideWeights(0f,u);check(u[2]==1f&&u[3]==1f&&u[0]==1f,"a centred sound lights every edge");
  GlowFx.sideWeights(.1f,u);check(u[2]==1f&&u[3]==1f,"a slight lean is still centred");
  GlowFx.sideWeights(-.8f,u);check(u[PictureColors.LEFT]==1f&&u[PictureColors.RIGHT]==0f&&u[PictureColors.TOP]<.4f&&u[PictureColors.TOP]>0f,"a sound on the left lights the left edge only");
  GlowFx.sideWeights(.8f,u);check(u[PictureColors.RIGHT]==1f&&u[PictureColors.LEFT]==0f,"a sound on the right lights the right edge only");
  GlowFx.sideWeights(.33f,u);check(u[PictureColors.RIGHT]==1f&&u[PictureColors.LEFT]>0f&&u[PictureColors.LEFT]<1f,"a half lean fades the far side");
  float prevLeft=1f;boolean steady=true;
  for(float p=0f;p<=1f;p+=.05f){GlowFx.sideWeights(p,u);if(u[PictureColors.LEFT]>prevLeft+1e-6f)steady=false;prevLeft=u[PictureColors.LEFT];}
  check(steady,"the far side only fades as the sound moves outward");
  check(GlowFx.spotX(-1f)<.2f&&GlowFx.spotX(1f)>.8f&&GlowFx.spotX(0f)==.5f,"a ring starts on the side of the sound");
  System.out.println("Screen glow envelope tests passed");
 }
}
