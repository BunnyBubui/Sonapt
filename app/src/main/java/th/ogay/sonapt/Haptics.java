package th.ogay.sonapt;
import android.content.Context;
import android.os.*;
import android.media.AudioAttributes;
final class Haptics {
 private final Vibrator v; private final Context context;
 Haptics(Context c){context=c.getApplicationContext();Vibrator resolved=null;if(Build.VERSION.SDK_INT>=31){VibratorManager m=c.getSystemService(VibratorManager.class);if(m!=null)resolved=m.getDefaultVibrator();}v=resolved!=null?resolved:c.getSystemService(Vibrator.class);}
 String capabilities(){return v==null||!v.hasVibrator()?"No vibrator":v.hasAmplitudeControl()?"Amplitude control available":"ON/OFF fallback";}
 void stop(){if(v!=null&&context.checkSelfPermission(android.Manifest.permission.VIBRATE)==android.content.pm.PackageManager.PERMISSION_GRANTED)v.cancel();}
 void play(Detector.Kind k,int intensity,float strength){
  if(v==null||!v.hasVibrator()||intensity<=0||context.checkSelfPermission(android.Manifest.permission.VIBRATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
  long[] t;int[] a;
  switch(k){
   case EXPLOSION:t=new long[]{0,45,65,80,90};a=new int[]{0,255,200,115,45};break;
   case SHOT:t=new long[]{0,24,20};a=new int[]{0,255,65};break;
   case SWISH:t=new long[]{0,15,22,30};a=new int[]{0,45,180,65};break;
   case ENERGY:t=new long[]{0,55,55,55,50,80};a=new int[]{0,35,80,140,255,90};break;
   case THUNDER:t=new long[]{0,70,60,50,70,90};a=new int[]{0,255,100,190,100,45};break;
   case BASS:t=new long[]{0,55,45};a=new int[]{0,160,65};break;
   default:t=new long[]{0,30,22};a=new int[]{0,215,65};
  }
  for(int i=1;i<a.length;i++)a[i]=Math.max(1,Math.min(255,Math.round(a[i]*intensity/100f*strength)));
  VibrationEffect effect;
  if(v.hasAmplitudeControl())effect=VibrationEffect.createWaveform(t,a,-1);
  else{
   long[] pulses=new long[t.length*2-1];
   for(int i=1;i<t.length;i++){long on=Math.max(1,Math.round(t[i]*a[i]/255f));pulses[i*2-1]=on;pulses[i*2]=t[i]-on;}
   effect=VibrationEffect.createWaveform(pulses,-1);
  }
  if(context.checkSelfPermission(android.Manifest.permission.VIBRATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
  if(Build.VERSION.SDK_INT>=33)v.vibrate(effect,new VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_MEDIA).build());
  else if(context.checkSelfPermission(android.Manifest.permission.VIBRATE)==android.content.pm.PackageManager.PERMISSION_GRANTED)v.vibrate(effect,new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
 }
}
