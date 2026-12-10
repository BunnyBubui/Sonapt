package th.ogay.sonapt;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewPropertyAnimator;
import android.view.animation.PathInterpolator;

/** The motion every screen shares, so the whole app moves and feels the same. */
final class Motion {
 /** Fast start, long soft landing. For things that slide or fade. */
 static final PathInterpolator EASE=new PathInterpolator(0.32f,0.72f,0f,1f);
 /** Overshoots a little and settles. For things that spring back. */
 static final PathInterpolator SPRING=new PathInterpolator(0.34f,1.56f,0.64f,1f);
 /** A gentler overshoot, for the selection capsule. */
 static final PathInterpolator POP=new PathInterpolator(0.2f,0.9f,0.25f,1.15f);
 /** Very soft landing, for content that rises in. */
 static final PathInterpolator SOFT=new PathInterpolator(0.16f,1f,0.3f,1f);

 interface Step{void at(float fraction);}

 private Motion(){}

 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("settings",Context.MODE_PRIVATE);}

 /** True when the user asked for less motion, or Android has animations turned off. */
 static boolean reduced(Context c){return prefs(c).getBoolean("reduce_motion",false)||!ValueAnimator.areAnimatorsEnabled();}

 /** The shared animator of a view remembers the delay of its last use, so every use starts from zero delay. */
 static ViewPropertyAnimator anim(View v){return v.animate().setStartDelay(0);}

 /** Soft tap feedback. Silent while Sonapt listens: a microphone could pick the motor up as an effect. */
 static void tick(View v,int type){
  if(CaptureService.active||!prefs(v.getContext()).getBoolean("ui_haptics",true))return;
  v.performHapticFeedback(type);
 }

 /** Runs [s] from 0 to 1 over [ms] with the standard ease. Zero length when motion is reduced. */
 static ValueAnimator run(Context c,long ms,Step s){
  ValueAnimator a=ValueAnimator.ofFloat(0f,1f);
  a.setDuration(reduced(c)?0:ms);a.setInterpolator(EASE);
  a.addUpdateListener(v->s.at(v.getAnimatedFraction()));
  a.start();return a;
 }

 /** Press feel: shrinks a little under the finger, springs back on release, taps softly on lift. */
 @SuppressLint("ClickableViewAccessibility")
 static void press(View v,boolean haptic){
  v.setOnTouchListener((view,e)->{
   if(!view.isEnabled())return false;
   int a=e.getActionMasked();
   if(a==MotionEvent.ACTION_DOWN){
    if(!reduced(view.getContext()))anim(view).scaleX(.97f).scaleY(.97f).setInterpolator(EASE).setDuration(140).start();
   }else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){
    boolean inside=e.getX()>=0&&e.getY()>=0&&e.getX()<=view.getWidth()&&e.getY()<=view.getHeight();
    if(a==MotionEvent.ACTION_UP&&haptic&&inside)tick(view,HapticFeedbackConstants.KEYBOARD_TAP);
    anim(view).scaleX(1f).scaleY(1f).setInterpolator(SPRING).setDuration(reduced(view.getContext())?0:520).start();
   }
   return false;
  });
 }

 /** Fades a view in while it climbs [dist] pixels into place. */
 static void rise(View v,long delay,float dist){
  if(reduced(v.getContext()))return;
  v.animate().cancel();
  v.setAlpha(0f);v.setTranslationY(dist);
  v.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(480).setInterpolator(SOFT).start();
 }

 /** A quick springy bump, for icons and values that just changed. */
 static void pop(View v,float scale){
  if(reduced(v.getContext()))return;
  v.animate().cancel();
  v.setScaleX(scale);v.setScaleY(scale);
  anim(v).scaleX(1f).scaleY(1f).setInterpolator(SPRING).setDuration(420).start();
 }
}
