package th.ogay.sonapt;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.SeekBar;

/** Slider with a thumb that grows under the finger, a soft tick at every step, and TalkBack support. */
@android.annotation.SuppressLint("ViewConstructor")
final class GlideSlider extends View {
 interface Listener{void onChange(int value,boolean fromUser);}

 private final Palette p;
 private final int min,max,slop;
 private final float d;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private int value,bucket=-1;
 private float shown,press,downX,downY;
 private boolean dragging;
 private ValueAnimator pressAnim,glide;
 private Listener listener;

 GlideSlider(Context c,Palette p,int min,int max,int value){
  super(c);
  this.p=p;this.min=min;this.max=Math.max(max,min+1);
  d=c.getResources().getDisplayMetrics().density;
  slop=ViewConfiguration.get(c).getScaledTouchSlop();
  this.value=Math.max(min,Math.min(this.max,value));
  shown=frac(this.value);
  setClickable(true);setFocusable(true);
 }

 void setListener(Listener l){listener=l;}
 int value(){return value;}

 private float frac(int v){return (v-min)/(float)(max-min);}
 private float left(){return 14f*d;}
 private float right(){return getWidth()-14f*d;}
 private int step(){return Math.max(1,(max-min)/20);}

 private void pressTo(float to){
  if(pressAnim!=null)pressAnim.cancel();
  if(Motion.reduced(getContext())){press=to;invalidate();return;}
  pressAnim=ValueAnimator.ofFloat(press,to);
  pressAnim.setDuration(to>0f?140:420);pressAnim.setInterpolator(to>0f?Motion.EASE:Motion.SPRING);
  pressAnim.addUpdateListener(a->{press=(Float)a.getAnimatedValue();invalidate();});
  pressAnim.start();
 }

 private void glideTo(float to){
  if(glide!=null)glide.cancel();
  if(Motion.reduced(getContext())){shown=to;invalidate();return;}
  glide=ValueAnimator.ofFloat(shown,to);
  glide.setDuration(260);glide.setInterpolator(Motion.EASE);
  glide.addUpdateListener(a->{shown=(Float)a.getAnimatedValue();invalidate();});
  glide.start();
 }

 private void setValue(int v,boolean user){
  v=Math.max(min,Math.min(max,v));
  if(v==value)return;
  value=v;
  if(dragging){if(glide!=null)glide.cancel();shown=frac(value);}else glideTo(frac(value));
  int b=(value-min)/step();
  if(b!=bucket){bucket=b;if(user)Motion.tick(this,HapticFeedbackConstants.CLOCK_TICK);}
  if(listener!=null)listener.onChange(value,user);
  invalidate();
 }

 private void fromX(float x){
  float f=Math.max(0f,Math.min(1f,(x-left())/Math.max(1f,right()-left())));
  setValue(min+Math.round(f*(max-min)),true);
 }

 @Override public boolean onTouchEvent(MotionEvent e){
  if(!isEnabled())return false;
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    dragging=false;downX=e.getX();downY=e.getY();pressTo(1f);return true;
   case MotionEvent.ACTION_MOVE:
    if(!dragging&&Math.abs(e.getX()-downX)>slop&&Math.abs(e.getX()-downX)>Math.abs(e.getY()-downY)){
     dragging=true;
     if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
    }
    if(dragging)fromX(e.getX());
    return true;
   case MotionEvent.ACTION_UP:
    if(!dragging)fromX(e.getX());
    dragging=false;pressTo(0f);performClick();return true;
   case MotionEvent.ACTION_CANCEL:
    dragging=false;pressTo(0f);return true;
   default:return true;
  }
 }

 @Override public boolean performClick(){return super.performClick();}

 @Override protected void onDetachedFromWindow(){
  if(pressAnim!=null)pressAnim.cancel();
  if(glide!=null)glide.cancel();
  super.onDetachedFromWindow();
 }

 @Override protected void onDraw(Canvas c){
  float cy=getHeight()/2f,l=left(),r=right(),th=6f*d;
  paint.setStyle(Paint.Style.FILL);paint.setColor(p.line);
  c.drawRoundRect(l,cy-th/2f,r,cy+th/2f,th/2f,th/2f,paint);
  float x=l+(r-l)*Math.max(0f,Math.min(1f,shown));
  paint.setColor(p.accent);
  c.drawRoundRect(l,cy-th/2f,Math.max(l+th,x),cy+th/2f,th/2f,th/2f,paint);
  if(press>0f){paint.setColor(Palette.alpha(p.accent,.2f*Math.min(1f,press)));c.drawCircle(x,cy,19f*d*Math.min(1f,press)+4f*d,paint);}
  float rad=(10f+2.5f*press)*d;
  paint.setColor(Color.WHITE);c.drawCircle(x,cy,rad,paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3f*d);paint.setColor(p.accent);c.drawCircle(x,cy,rad-1.5f*d,paint);
 }

 @Override public CharSequence getAccessibilityClassName(){return SeekBar.class.getName();}

 @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
  super.onInitializeAccessibilityNodeInfo(info);
  info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT,min,max,value));
  info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
  info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
  info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
 }

 @Override public boolean performAccessibilityAction(int action,Bundle args){
  if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD){setValue(value+step(),true);return true;}
  if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){setValue(value-step(),true);return true;}
  if(action==android.R.id.accessibilityActionSetProgress&&args!=null){
   setValue(Math.round(args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE)),true);return true;
  }
  return super.performAccessibilityAction(action,args);
 }
}
