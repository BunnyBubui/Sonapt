package com.app.sonapt;
import java.util.Locale;
/** Conservative allow-list with speech/music rejection and overlapping-window latch. */
public final class AudioGate {
 public record Decision(Detector.Kind kind,float strength,String message){}
 private Detector.Kind latched=null;private int quietWindows=0;
 private static float max(float a,float b){return Math.max(a,b);}
 private static Detector.Kind effect(String name,Detector.Mode mode){
  switch(name){
   case "Explosion":case "Boom":case "Artillery fire":case "Eruption":return Detector.Kind.EXPLOSION;
   case "Gunshot, gunfire":case "Machine gun":case "Fusillade":case "Cap gun":case "Firecracker":case "Fireworks":return Detector.Kind.SHOT;
   case "Thunder":return Detector.Kind.THUNDER;
   case "Whoosh, swoosh, swish":case "Whip":return Detector.Kind.SWISH;
   case "Thump, thud":case "Thunk":case "Bang":case "Slap, smack":case "Whack, thwack":case "Smash, crash":case "Shatter":return Detector.Kind.IMPACT;
   default:return null;
  }
 }
 public Decision evaluate(String[] names,float[] scores,int sensitivity,Detector.Mode mode){
  if(names.length!=scores.length)return reject("AI label mismatch");
  float speech=0,music=0,best=0;Detector.Kind kind=null;String label="";
  for(int i=0;i<names.length;i++){
   float score=scores[i];if(!Float.isFinite(score)||score<0||score>1)continue;
   String name=names[i],lower=name.toLowerCase(Locale.ROOT);
   if(i<44||lower.contains("speech")||lower.contains("conversation")||lower.contains("chatter")||lower.contains("narration")||lower.contains("scream")||lower.contains("shout")||lower.contains("laughter")||lower.contains("singing"))speech=max(speech,score);
   if(lower.contains("music")||lower.contains("drum")||lower.contains("musical instrument")||lower.equals("percussion")||lower.equals("song"))music=max(music,score);
   Detector.Kind k=effect(name,mode);if(k!=null&&score>best){best=score;kind=k;label=name;}
  }
  float sens=Math.max(0,Math.min(100,sensitivity))/100f;
  float threshold=.58f-.22f*sens;
  if(kind==Detector.Kind.IMPACT||kind==Detector.Kind.SWISH)threshold+=.12f;
  if(kind!=null){
   ModePolicy.Level level=ModePolicy.level(mode,kind);
   if(level==ModePolicy.Level.OFF)return reject("Effect off in this mode");
   threshold+=ModePolicy.offset(level);
  }
  if(kind==null||best<threshold)return reject(speech>=.25f?"Speech blocked":music>=.30f?"Music blocked":"No confirmed effect");
  if(speech>=.22f){
   boolean strong=(kind==Detector.Kind.EXPLOSION||kind==Detector.Kind.SHOT||kind==Detector.Kind.THUNDER);
   if(!strong||best<.72f||best<speech+.15f)return reject("Speech blocked");
  }
  if(music>=.30f&&(best<.70f||best<music+.10f))return reject("Music blocked");
  if(kind==Detector.Kind.SWISH&&best>=.78f&&ModePolicy.allows(mode,Detector.Kind.ENERGY))kind=Detector.Kind.ENERGY;
  quietWindows=0;
  String message=label+" "+Math.round(best*100)+"%";
  if(latched==kind)return new Decision(null,0,message);
  latched=kind;return new Decision(kind,Math.max(.35f,best),message);
 }
 private Decision reject(String message){if(++quietWindows>=2){latched=null;quietWindows=2;}return new Decision(null,0,message);}
}
