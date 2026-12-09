package th.ogay.sonapt;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.os.*;

final class Haptics {
 private final Context context;
 private final Vibrator v;
 private final boolean hasMotor,amplitude,click,thud,quickRise,quickFall;
 private volatile String lastBackend="Standby";
 Haptics(Context c){
  context=c.getApplicationContext();Vibrator resolved=null;
  if(Build.VERSION.SDK_INT>=31){VibratorManager m=c.getSystemService(VibratorManager.class);if(m!=null)resolved=m.getDefaultVibrator();}
  v=resolved!=null?resolved:c.getSystemService(Vibrator.class);
  hasMotor=v!=null&&v.hasVibrator();amplitude=hasMotor&&v.hasAmplitudeControl();
  boolean a=false,b=false,d=false,e=false;
  if(hasMotor&&Build.VERSION.SDK_INT>=31){
   a=v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK);
   b=v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD);
   d=v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE);
   e=v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL);
  }
  click=a;thud=b;quickRise=d;quickFall=e;
 }
 String capabilities(){
  if(!hasMotor)return "No vibrator";
  String result=amplitude?"Amplitude waveform":"Timed-pulse fallback";
  if(click||thud||quickRise||quickFall){
   result+=" · Native primitives:";
   if(click)result+=" Click";
   if(thud)result+=" Thud";
   if(quickRise)result+=" Rise";
   if(quickFall)result+=" Fall";
  }
  return result;
 }
 String backend(){return lastBackend;}
 void stop(){if(v!=null&&context.checkSelfPermission(Manifest.permission.VIBRATE)==PackageManager.PERMISSION_GRANTED)v.cancel();}
 boolean play(Detector.Kind k,int intensity,float strength){
  float bass=k==Detector.Kind.EXPLOSION||k==Detector.Kind.THUNDER||k==Detector.Kind.BASS?.75f:.30f;
  float rough=k==Detector.Kind.SHOT||k==Detector.Kind.SWISH?1.2f:.45f;
  return play(k,intensity,strength,bass,rough,LabConfig.DEFAULT);
 }
 boolean preview(Detector.Kind k,int intensity,LabConfig lab){
  float bass=k==Detector.Kind.EXPLOSION||k==Detector.Kind.THUNDER||k==Detector.Kind.BASS?.75f:.30f;
  float rough=k==Detector.Kind.SHOT||k==Detector.Kind.SWISH?1.2f:.45f;
  return play(k,intensity,1f,bass,rough,lab);
 }
 boolean play(Detector.Kind k,int intensity,float strength,float bass,float roughness){
  return play(k,intensity,strength,bass,roughness,LabConfig.DEFAULT);
 }
 boolean play(Detector.Kind k,int intensity,float strength,float bass,float roughness,LabConfig lab){
  if(!hasMotor||intensity<=0||context.checkSelfPermission(Manifest.permission.VIBRATE)!=PackageManager.PERMISSION_GRANTED)return false;
  HapticEnvelope.Pattern p=HapticEnvelope.synthesize(k,intensity,strength,bass,roughness,lab);
  if(!HapticEnvelope.audibleDrive(p))return false;
  VibrationEffect effect=null;String route="";
  // Only use hardware composition on API 31+ after per-primitive support checks.
  // Long rolling effects keep their adjustable decay using a waveform.
  if(Build.VERSION.SDK_INT>=31&&p.drive()>=.15f&&!lab.customEnvelope()){
   try{
    float drive=p.drive();
    if(k==Detector.Kind.SHOT&&click){
     effect=VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK,drive,0).compose();route="Native click";
    }else if(k==Detector.Kind.IMPACT&&thud&&p.sharpness()<.60f){
     effect=VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD,drive,0).compose();route="Native thud";
    }else if(k==Detector.Kind.IMPACT&&click&&p.sharpness()>=.60f){
     effect=VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK,drive,0).compose();route="Native impact click";
    }else if(k==Detector.Kind.SWISH&&quickRise&&quickFall){
     effect=VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,drive,0).addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,drive*.55f,0).compose();route="Native rise/fall";
    }
   }catch(IllegalArgumentException|UnsupportedOperationException ignored){effect=null;}
  }
  if(effect==null){
   if(amplitude){effect=VibrationEffect.createWaveform(p.timings(),p.amplitudes(),-1);route="Dynamic waveform";}
   else{
    long[] timed=HapticEnvelope.onOff(p);boolean any=false;for(int i=1;i<timed.length;i+=2)if(timed[i]>0)any=true;
    if(!any)return false;
    effect=VibrationEffect.createWaveform(timed,-1);route="Timed-pulse fallback";
   }
  }
  if(context.checkSelfPermission(Manifest.permission.VIBRATE)!=PackageManager.PERMISSION_GRANTED)return false;
  if(Build.VERSION.SDK_INT>=33)v.vibrate(effect,new VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_MEDIA).build());
  else v.vibrate(effect,new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
  lastBackend=route;return true;
 }
}
