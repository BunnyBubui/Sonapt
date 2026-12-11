package com.app.sonapt;

/**
 * A short memory of how loud the sound was, 10 ms at a time, so the glow can last as long as the sound does.
 * The audio thread writes one value per frame. The glow reads them through a [Track].
 * A track replays the sound from the moment the effect began, so a hit that is already over by the time Sonapt recognises it
 * still gets a short blink the length of the hit, instead of a fixed flash.
 * Plain Java. One writer thread, any number of reader threads.
 */
public final class SoundFollow {
 public static final int FRAME_MS=10,CAPACITY=600;
 /** Loudness that counts as full light. A sound quieter than this stays dim instead of being stretched to full. */
 public static final float FLOOR=.30f;
 /** Below this share of the loudest moment, measured above the sound that was already playing, the sound counts as over. A quiet echo or a music bed then does not hold the light. */
 public static final float GATE=.10f;
 /** The light never lasts less than this, so even the shortest blink can be seen. */
 public static final long MIN_MS=80;
 /** The sound must stay under the gate this long before the light ends. */
 public static final long HOLD_MS=40;

 private final float[] loud=new float[CAPACITY];
 private final long[] stamp=new long[CAPACITY];
 private volatile long written;
 private volatile long latest=Long.MIN_VALUE;

 /** Which effects take their length from the sound. The others keep their own fixed shape. */
 public static boolean follows(Detector.Kind kind){
  return kind==Detector.Kind.EXPLOSION||kind==Detector.Kind.SHOT||kind==Detector.Kind.IMPACT||kind==Detector.Kind.ENERGY;
 }

 /** The longest the light of an effect may last, in milliseconds. A steady loud sound does not keep the screen lit forever. */
 public static long capMs(Detector.Kind kind){
  switch(kind){
   case SHOT:return 1500;
   case IMPACT:return 2000;
   case EXPLOSION:return 4000;
   case ENERGY:return 6000;
   default:return 2000;
  }
 }

 /** Adds one frame. [level] runs from 0 to 1. Call from the audio thread only, once per frame. */
 public void push(long now,float level){
  long n=written;int i=(int)(n%CAPACITY);
  loud[i]=Float.isFinite(level)?Math.max(0f,Math.min(1f,level)):0f;stamp[i]=now;
  latest=now;written=n+1;
 }

 /** Forgets everything. Call when listening starts. */
 public void clear(){written=0;latest=Long.MIN_VALUE;}

 /** The loudness at time [t], or the newest frame when [t] is not yet recorded. */
 private float level(long t,long n,long lat){
  if(n<=0)return 0f;
  if(t>=lat)return loud[(int)((n-1)%CAPACITY)];
  long back=Math.round((lat-t)/(double)FRAME_MS);
  if(back>=Math.min(n,CAPACITY))return 0f;
  return loud[(int)((n-1-back)%CAPACITY)];
 }

 /** The loudest frame at or after time [from]. */
 private float peakSince(long from,long n,long lat){
  float best=0f;
  long span=Math.min(n,CAPACITY);
  for(long back=0;back<span;back++){
   int i=(int)((n-1-back)%CAPACITY);
   if(stamp[i]<from)break;
   if(loud[i]>best)best=loud[i];
  }
  return best;
 }

 /** The average loudness of the frames recorded between [from] and [to], or 0 when there are none. */
 private float meanBetween(long from,long to,long n,long lat){
  double sum=0;int count=0;
  long span=Math.min(n,CAPACITY);
  for(long back=0;back<span;back++){
   int i=(int)((n-1-back)%CAPACITY);
   long t=stamp[i];
   if(t<from)break;
   if(t<=to){sum+=loud[i];count++;}
  }
  return count==0?0f:(float)(sum/count);
 }

 /** Starts following the sound from [onset], the time of the hit on the same clock as [push]. */
 public Track begin(long onset,Detector.Kind kind){return new Track(onset,kind);}

 /** The light of one effect: how bright it is [age] milliseconds after it started, and when it is over. */
 public final class Track {
  private final long onset,cap;
  private final float rise,fall,base;
  private float peak,shown;
  private long lowSince=-1,lastAge=-1;
  private volatile boolean over;

  Track(long onset,Detector.Kind kind){
   this.onset=onset;cap=SoundFollow.capMs(kind);
   boolean sustained=kind==Detector.Kind.ENERGY;
   rise=sustained?120f:30f;fall=sustained?250f:90f;
   long n=written,lat=latest;
   float seen=peakSince(onset-30,n,lat);
   float bed=meanBetween(onset-300,onset-40,n,lat);
   base=Math.min(bed,seen*.5f);
   peak=Math.max(base+FLOOR,seen);
  }

  /**
   * Brightness from 0 to 1. [age] is the time since the glow started and must not go backwards.
   * The sound that played before the hit (music, wind) is taken off, so only the rise above it makes light.
   * Rises and falls are limited, so a quick change in loudness never makes the light flicker.
   */
  public float at(long age){
   if(over)return 0f;
   long n=written,lat=latest;
   float lv=level(onset+age,n,lat);
   if(lv>peak)peak=lv;
   float target=Math.max(0f,Math.min(1f,(lv-base)/Math.max(FLOOR,peak-base)));
   float dt=lastAge<0?Math.max(age,1):Math.max(0,age-lastAge);
   lastAge=age;
   shown=target>shown?Math.min(target,shown+dt/rise):Math.max(target,shown-dt/fall);
   if(target<GATE){
    if(lowSince<0)lowSince=age;
    if(age>=MIN_MS&&age-lowSince>=HOLD_MS&&shown<GATE*1.5f)over=true;
   }else lowSince=-1;
   if(age>=cap)over=true;
   if(over)return 0f;
   float fade=age>cap-300?Math.max(0f,(cap-age)/300f):1f;
   return Math.min(1f,shown)*fade;
  }

  /** True once the light has ended. */
  public boolean finished(){return over;}

  /** The longest this light may last, in milliseconds. */
  public long capMs(){return cap;}
 }
}
