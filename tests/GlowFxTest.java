import th.ogay.sonapt.*;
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
  System.out.println("Screen glow envelope tests passed");
 }
}
