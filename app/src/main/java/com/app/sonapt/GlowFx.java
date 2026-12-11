package com.app.sonapt;

/** How the screen glow looks for each effect: its colours, how long it lasts and how bright it is at each moment. Plain maths, no Android classes. */
public final class GlowFx {
 private GlowFx(){}

 /** Outer colour, brighter core colour, whether the burst style sends rings outward, and the short name shown in the status bar chip. */
 public record Look(int outer,int core,boolean ring,String chip){}

 private static final Look BOOM=new Look(0xffFF8A3D,0xffFFD27A,true,"Boom"),
  SHOT=new Look(0xffCFE9FF,0xffFFFFFF,false,"Shot"),
  SWISH=new Look(0xff3CD9F0,0xffBFF6FF,false,"Swish"),
  ENERGY=new Look(0xff9B8CFF,0xffD6CFFF,true,"Surge"),
  IMPACT=new Look(0xffFF6F61,0xffFFC2B8,true,"Hit"),
  THUNDER=new Look(0xff9DB8FF,0xffEAF1FF,false,"Rumble"),
  BASS=new Look(0xff4C6BFF,0xff9FB1FF,true,"Bass");

 /** Pairs of time in milliseconds and brightness from 0 to 1. The light moves in straight lines between them. */
 private static final float[] K_BOOM={0,0,60,1,300,.85f,900,.25f,1500,0},
  K_SHOT={0,0,35,1,260,0},
  K_SWISH={0,0,120,.9f,420,0},
  K_ENERGY={0,0,700,1,900,.2f,1400,0},
  K_IMPACT={0,0,55,1,500,0},
  K_THUNDER={0,0,55,1,140,.15f,225,.95f,390,.3f,505,.8f,1060,0},
  K_BASS={0,0,180,.8f,420,0,600,.7f,900,0};

 /** One short pulse for a beat in Music mode: up in 45 ms, gone by 320 ms, with no second peak, so the beats of a song do not turn into a flicker. */
 private static final float[] K_BEAT={0,0,45,1,320,0};
 /** How long the light of a beat lasts, in milliseconds. */
 public static final float BEAT_MS=320f;
 /** Brightness of a beat's light from 0 to 1, [ms] milliseconds after it started. */
 public static float beatEnvelope(float ms){
  if(ms<=0f||ms>=BEAT_MS)return 0f;
  return ms<=K_BEAT[2]?ms/K_BEAT[2]:1f-(ms-K_BEAT[2])/(BEAT_MS-K_BEAT[2]);
 }

 /** The look of an effect. When [byEffect] is false every effect uses the app's cyan and keeps only its own ring setting. */
 public static Look look(Detector.Kind kind,boolean byEffect){
  Look l=own(kind);
  return byEffect?l:new Look(0xff3CD9F0,0xffBFF6FF,l.ring(),l.chip());
 }

 private static Look own(Detector.Kind kind){
  switch(kind){
   case EXPLOSION:return BOOM;
   case SHOT:return SHOT;
   case SWISH:return SWISH;
   case ENERGY:return ENERGY;
   case IMPACT:return IMPACT;
   case THUNDER:return THUNDER;
   default:return BASS;
  }
 }

 private static float[] keys(Detector.Kind kind){
  switch(kind){
   case EXPLOSION:return K_BOOM;
   case SHOT:return K_SHOT;
   case SWISH:return K_SWISH;
   case ENERGY:return K_ENERGY;
   case IMPACT:return K_IMPACT;
   case THUNDER:return K_THUNDER;
   default:return K_BASS;
  }
 }

 /** How long the light of this effect lasts, in milliseconds. */
 public static float lifeMs(Detector.Kind kind){float[] k=keys(kind);return k[k.length-2];}

 /** Brightness from 0 to 1, [ms] milliseconds after the effect started. Zero before the start and after the end. */
 /** A sound this far off centre (0 is the middle, 1 is a full side) starts to light one side only, and from [DIR_FULL] on it lights that side alone. */
 public static final float DIR_START=.15f,DIR_FULL=.5f;
 private static float unit(float v){return v<0f?0f:v>1f?1f:v;}
 /**
  * How strongly each screen edge lights for a sound at [pan] (-1 far left, +1 far right, NaN when the side is not known).
  * [out] gets the top, bottom, left and right edge in the order of PictureColors.TOP, BOTTOM, LEFT and RIGHT, each from 0 to 1.
  * A centred or unknown sound lights all four edges. A sound on one side lights that side fully, fades the other side out, and keeps the top and bottom edges dim.
  */
 public static void sideWeights(float pan,float[] out){
  float l=1f,r=1f,tb=1f;
  if(!Float.isNaN(pan)){
   float k=unit((Math.min(1f,Math.abs(pan))-DIR_START)/(DIR_FULL-DIR_START));
   tb=1f-.7f*k;
   if(pan<0f)r=1f-k;else l=1f-k;
  }
  out[PictureColors.TOP]=tb;out[PictureColors.BOTTOM]=tb;out[PictureColors.LEFT]=l;out[PictureColors.RIGHT]=r;
 }
 /** Where across the screen (0 left, 1 right) a burst ring starts for a sound at [pan]. */
 public static float spotX(float pan){return .5f+.38f*Math.max(-1f,Math.min(1f,pan));}
 public static float envelope(Detector.Kind kind,float ms){
  float[] k=keys(kind);
  if(ms<=0f||ms>=k[k.length-2])return 0f;
  for(int i=2;i<k.length;i+=2){
   if(ms<=k[i]){
    float span=k[i]-k[i-2];
    return span<=0f?k[i+1]:k[i-1]+(k[i+1]-k[i-1])*(ms-k[i-2])/span;
   }
  }
  return 0f;
 }
}
