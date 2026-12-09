import th.ogay.sonapt.*;
public final class HapticEnvelopeTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int peak(HapticEnvelope.Pattern p){int max=0;for(int a:p.amplitudes())max=Math.max(max,a);return max;}
 public static void main(String[] args){
  for(Detector.Kind k:Detector.Kind.values()){
   HapticEnvelope.Pattern zero=HapticEnvelope.synthesize(k,0,1,.7f,1);
   check(!HapticEnvelope.audibleDrive(zero),"zero intensity "+k);
   check(!HapticEnvelope.audibleDrive(HapticEnvelope.synthesize(k,100,0,.7f,1)),"zero energy "+k);
   HapticEnvelope.Pattern weak=HapticEnvelope.synthesize(k,65,.3f,.4f,.5f);
   HapticEnvelope.Pattern strong=HapticEnvelope.synthesize(k,65,1,.4f,.5f);
   HapticEnvelope.Pattern max=HapticEnvelope.synthesize(k,100,1,.4f,.5f);
   check(peak(weak)<peak(strong)&&peak(strong)<peak(max),"monotonic strength/master "+k);
   check(max.duration()>0&&max.duration()<=350,"bounded duration "+k);
   check(max.timings().length==max.amplitudes().length,"waveform shape");
   for(int a:max.amplitudes())check(a>=0&&a<=255,"amplitude bounds");
   for(long t:max.timings())check(t>=0,"nonnegative time");
   long sum=0;for(long t:HapticEnvelope.onOff(max)){check(t>=0,"fallback time");sum+=t;}
   check(sum==max.duration(),"fallback duration preserved");
  }
  HapticEnvelope.Pattern bass=HapticEnvelope.synthesize(Detector.Kind.EXPLOSION,90,.8f,.9f,.2f);
  HapticEnvelope.Pattern dry=HapticEnvelope.synthesize(Detector.Kind.EXPLOSION,90,.8f,.1f,1.4f);
  check(bass.duration()>dry.duration(),"bass changes decay");
  check(HapticEnvelope.synthesize(Detector.Kind.SHOT,90,.8f,.2f,1).duration()<bass.duration(),"distinct effect length");
  check(HapticEnvelope.synthesize(Detector.Kind.IMPACT,90,.8f,.2f,1.4f).duration()<HapticEnvelope.synthesize(Detector.Kind.IMPACT,90,.8f,.2f,.1f).duration(),"roughness changes attack");
  System.out.println("Dynamic haptic envelope tests passed");
 }
}
