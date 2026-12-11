package com.app.sonapt;

/**
 * How each mode treats each kind of effect. A mode does not turn the detector on or off. It moves the
 * confidence an effect must reach before it may vibrate: Strong asks for a little less, Strict asks for more,
 * and Off never lets that effect through. The numbers are first guesses and need tuning on real films.
 */
public final class ModePolicy {
 public enum Level { OFF, STRICT, NORMAL, STRONG }
 private ModePolicy(){}
 /** The shortest time between two beats in Music mode, in milliseconds. A fast hi-hat then does not buzz the motor. */
 public static final int MUSIC_GAP=170;

 //                       Adaptive           Wuxia Cinema        Gaming            Music
 private static final Level S=Level.STRICT,N=Level.NORMAL,G=Level.STRONG,X=Level.OFF;
 private static final Level[][] TABLE={
  /* EXPLOSION */ {N,G,N,X},
  /* SHOT      */ {N,G,G,X},
  /* SWISH     */ {S,G,S,X},
  /* ENERGY    */ {S,G,X,X},
  /* IMPACT    */ {N,G,G,G},
  /* THUNDER   */ {N,G,X,X},
  /* BASS      */ {S,G,X,G},
 };

 /** The level of one effect in one mode. */
 public static Level level(Detector.Mode mode,Detector.Kind kind){
  return TABLE[kind.ordinal()][mode.ordinal()];
 }

 /** True when the mode lets this effect vibrate at all. */
 public static boolean allows(Detector.Mode mode,Detector.Kind kind){return level(mode,kind)!=Level.OFF;}

 /** True when the mode also accepts this effect from the lenient second chance (a confident ImpactNet answer on a strong onset). */
 public static boolean rescues(Detector.Mode mode,Detector.Kind kind){
  Level l=level(mode,kind);return l==Level.NORMAL||l==Level.STRONG;
 }

 /** How far the confidence threshold moves for a level. Negative means easier. */
 public static float offset(Level level){
  switch(level){
   case STRONG:return -.05f;
   case STRICT:return .08f;
   default:return 0f;
  }
 }

 /**
  * The share of an impact's energy that must lie in the low band before it is played as a bass rumble instead.
  * Returns more than 1 when the mode has no rumble, so no impact can reach it.
  */
 public static float rumbleShare(Detector.Mode mode){
  switch(level(mode,Detector.Kind.BASS)){
   case STRONG:return .60f;
   case STRICT:return .75f;
   default:return 2f;
  }
 }

 /** Gaming repeats faster. Every other mode keeps the gap the user chose. The engine still applies its own floor. */
 public static int gap(Detector.Mode mode,int requested){
  if(mode==Detector.Mode.MUSIC)return Math.max(MUSIC_GAP,requested);
  return mode==Detector.Mode.GAMING?Math.max(65,Math.round(requested*.75f)):requested;
 }
}
