package th.ogay.sonapt;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/** Switch with a spring knob. Its row is the touch target, so the switch itself only draws. */
@android.annotation.SuppressLint("ViewConstructor")
final class PillSwitch extends View {
 private final Palette p;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final int offTrack;
 private boolean checked;
 private float knob;
 private ValueAnimator move;

 PillSwitch(Context c,Palette p){
  super(c);this.p=p;
  offTrack=Palette.mix(p.line,p.muted,.3f);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }

 boolean isChecked(){return checked;}

 void setChecked(boolean on,boolean animate){
  checked=on;
  float target=on?1f:0f;
  if(move!=null)move.cancel();
  if(!animate||Motion.reduced(getContext())||!isShown()){knob=target;invalidate();return;}
  move=ValueAnimator.ofFloat(knob,target);
  move.setDuration(300);move.setInterpolator(Motion.SPRING);
  move.addUpdateListener(a->{knob=(Float)a.getAnimatedValue();invalidate();});
  move.start();
 }

 @Override protected void onDetachedFromWindow(){if(move!=null)move.cancel();super.onDetachedFromWindow();}

 @Override protected void onDraw(Canvas c){
  float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight();
  float t=Math.max(0f,Math.min(1f,knob));
  paint.setStyle(Paint.Style.FILL);paint.setColor(Palette.mix(offTrack,p.accent,t));
  c.drawRoundRect(0f,0f,w,h,h/2f,h/2f,paint);
  float r=h/2f-4f*d,travel=w-h;
  float x=h/2f+travel*Math.max(-.08f,Math.min(1.08f,knob));
  paint.setColor(Color.WHITE);c.drawCircle(x,h/2f,r,paint);
 }
}
