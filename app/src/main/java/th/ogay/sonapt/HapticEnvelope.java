package th.ogay.sonapt;

/** Pure Java synthesis. Durations in ms, amplitudes in Android's 0..255 range.
 * Acoustic roughness shapes timing, never claims physical motor frequency control. */
public final class HapticEnvelope {
 public record Pattern(long[] timings,int[] amplitudes,float drive,float sharpness) {
  public long duration(){long n=0;for(long t:timings)n+=t;return n;}
 }
 private static float unit(float x){return Float.isFinite(x)?Math.max(0f,Math.min(1f,x)):0f;}
 public static Pattern synthesize(Detector.Kind kind,int intensity,float strength,float bass,float roughness){
  return synthesize(kind,intensity,strength,bass,roughness,LabConfig.DEFAULT);
 }
 public static Pattern synthesize(Detector.Kind kind,int intensity,float strength,float bass,float roughness,LabConfig lab){
  float master=Math.max(0,Math.min(100,intensity))/100f;
  float energy=unit(strength),low=unit(bass),sharp=unit(roughness/1.5f);
  float exponent=.30f+.004f*lab.range();
  float energyCurve=.38f+.62f*(float)Math.pow(energy,exponent);
  float boost=1f;
  if(kind==Detector.Kind.IMPACT||kind==Detector.Kind.SHOT||kind==Detector.Kind.EXPLOSION)boost*=lab.impactGain();
  boost*=1f+(lab.bassGain()-1f)*low;
  float drive=master*Math.min(1f,energyCurve*boost);
  sharp=unit(sharp+(lab.sharpness()-50)*.008f);
  if(energy==0)drive=0;
  long[] time;float[] shape;
  switch(kind){
   case EXPLOSION:
    time=new long[]{0,24,36,44,42,36,28};shape=new float[]{0,1,.88f,.66f,.38f,.22f,.08f};break;
   case SHOT:
    time=new long[]{0,16,12,9};shape=new float[]{0,1,.42f,.10f};break;
   case SWISH:
    time=new long[]{0,12,16,17,13};shape=new float[]{0,.20f,.65f,1,.18f};break;
   case ENERGY:
    time=new long[]{0,25,32,35,26,40,30};shape=new float[]{0,.18f,.34f,.60f,1,.55f,.18f};break;
   case THUNDER:
    time=new long[]{0,35,30,24,34,32,38,28};shape=new float[]{0,.88f,.55f,.28f,.76f,.44f,.23f,.09f};break;
   case BASS:
    time=new long[]{0,26,32,22};shape=new float[]{0,1,.62f,.18f};break;
   default:
    time=new long[]{0,21,18,12};shape=new float[]{0,1,.65f,.15f};
  }
  boolean shortEvent=kind==Detector.Kind.IMPACT||kind==Detector.Kind.SHOT||kind==Detector.Kind.SWISH;
  float durationScale=shortEvent?.83f+.22f*energy+.16f*low-.12f*sharp:.82f+.24f*energy+.30f*low;
  if(kind==Detector.Kind.BASS)durationScale=.83f+.20f*energy+.22f*low;
  int[] amp=new int[time.length];
  for(int i=1;i<time.length;i++){
   float attackScale=i==1?1f-(lab.sharpness()-50)*.006f:1f;
   float tailScale=i>=2?.65f+.007f*lab.decay():1f;
   time[i]=Math.max(5,Math.round(time[i]*durationScale*attackScale*tailScale));
   float value=shape[i];
   if(i>1&&kind!=Detector.Kind.SWISH&&kind!=Detector.Kind.ENERGY)value*=.83f+.23f*low;
   if(i>=2&&lab.decay()!=50)value*=.75f+.005f*lab.decay();
   amp[i]=Math.max(0,Math.min(255,Math.round(255*drive*value)));
  }
  return new Pattern(time,amp,drive,sharp);
 }
 /** For motors without amplitude control, preserve segment timing by using
  * alternating on/off portions, with no repeat and no artificial 1 ms pulses. */
 public static long[] onOff(Pattern p){
  long[] result=new long[p.timings().length*2-1];
  result[0]=p.timings()[0];
  for(int i=1;i<p.timings().length;i++){
   long duration=p.timings()[i];long on=Math.round(duration*p.amplitudes()[i]/255.0);
   if(on<4)on=0;else if(duration-on<4)on=duration;
   result[2*i-1]=on;result[2*i]=duration-on;
  }
  return result;
 }
 public static boolean audibleDrive(Pattern p){for(int a:p.amplitudes())if(a>0)return true;return false;}
}
