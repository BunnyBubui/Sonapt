package th.ogay.sonapt;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.os.Build;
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
 private volatile GlowView view;

 GlowOverlay(Context c){
  context=c;windows=c.getSystemService(WindowManager.class);
  prefs=c.getSharedPreferences("settings",Context.MODE_PRIVATE);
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

 /** Lights the screen for one effect. Safe to call from any thread. */
 void fire(Detector.Kind kind,float strength){GlowView v=view;if(v!=null)v.fire(kind,strength);}
}
