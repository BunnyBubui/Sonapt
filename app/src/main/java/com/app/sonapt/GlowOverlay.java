package com.app.sonapt;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.WindowManager;

/** The full-screen window that carries the glow. It takes no touches and no focus, so the app underneath works as usual. */
final class GlowOverlay {
 /** True while Sonapt's own screen is in front. The glow stays off there when the user chose that. */
 static volatile boolean appVisible;
 private final Context context;
 private final WindowManager windows;
 private final SharedPreferences prefs;
 private final PictureColors.History history;
 private final SoundFollow follow;
 private volatile GlowView view;
 /** How far back a picture frame may be and still count, in milliseconds. Short, so a flash that is already over is not used. */
 private static final long RECENT_MS=250;

 /** [history] holds the colours of the picture, or is null when there is no picture to follow. [follow] holds the recent loudness, or is null when the light keeps fixed shapes. */
 GlowOverlay(Context c,PictureColors.History history,SoundFollow follow){
  context=c;windows=c.getSystemService(WindowManager.class);
  prefs=c.getSharedPreferences("settings",Context.MODE_PRIVATE);
  this.history=history;this.follow=follow;
 }

 /** Whether Android lets Sonapt draw over other apps. The user grants this in system settings. */
 static boolean allowed(Context c){return Settings.canDrawOverlays(c);}

 /** The master switch on the Glow page. */
 static boolean wanted(SharedPreferences p){return p.getBoolean("glow_on",true);}

 boolean shown(){return view!=null;}

 /** Adds the window. Must run on the main thread. Does nothing without permission. */
 void show(){
  if(view!=null||!allowed(context))return;
  GlowView v=new GlowView(context);v.configure(prefs);
  int flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
   |WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS|WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
  WindowManager.LayoutParams p=new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,flags,PixelFormat.TRANSLUCENT);
  p.gravity=Gravity.TOP|Gravity.START;
  p.layoutInDisplayCutoutMode=Build.VERSION.SDK_INT>=30?WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS:WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
  p.setTitle("Sonapt glow");
  try{windows.addView(v,p);view=v;}catch(RuntimeException e){view=null;}
 }

 /** Removes the window. Must run on the main thread. */
 void hide(){
  GlowView v=view;view=null;
  if(v==null)return;
  try{windows.removeViewImmediate(v);}catch(RuntimeException ignored){}
 }

 /** Applies changed settings to the window that is already up. */
 void refresh(){GlowView v=view;if(v!=null)v.configure(prefs);}

 /** Whether the light follows how long the sound lasts. On unless the user turned it off. */
 static boolean followsSound(SharedPreferences p){return p.getBoolean("glow_follow",true);}

 /**
  * Lights the screen for one effect. With "Follow the picture" on, the colours come from the last few frames of the video.
  * With "Light follows the sound" on, hits, blasts and energy last as long as the sound does, counted from [onsetMs] on the clock of the audio loop.
  * [roughness] and [bass] (0 to 1) shape the signature looks. A [beat] from Music mode is one short pulse: it does not follow the sound and draws no signature shape.
  * Safe to call from any thread.
  */
 void fire(Detector.Kind kind,float strength,long onsetMs,float roughness,float bass,boolean beat){fire(kind,strength,onsetMs,roughness,bass,beat,Float.NaN);}

 /** As above, with which side of a stereo sound the effect came from: -1 left to +1 right, or NaN when it is not known. A known side lights that side of the screen. */
 void fire(Detector.Kind kind,float strength,long onsetMs,float roughness,float bass,boolean beat,float pan){
  GlowView v=view;if(v==null)return;
  PictureColors.Scene scene=history!=null&&prefs.getBoolean("glow_video",true)?history.recent(SystemClock.uptimeMillis(),RECENT_MS):null;
  SoundFollow.Track track=!beat&&follow!=null&&SoundFollow.follows(kind)&&followsSound(prefs)?follow.begin(onsetMs,kind):null;
  v.fire(kind,strength,scene,track,roughness,bass,beat,pan);
 }
}
