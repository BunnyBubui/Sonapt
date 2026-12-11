package com.app.sonapt;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

/**
 * A row or tile that can be chosen. Choosing fades its fill to the selected colour, tints its icon
 * and draws the check mark in with a small pop, so choices change smoothly instead of redrawing the page.
 */
@SuppressLint("ViewConstructor")
final class ChoiceView extends LinearLayout {
 private final Palette p;
 private final GradientDrawable bg=new GradientDrawable();
 private final int off,strokePx;
 private final boolean outline;
 private ImageView icon;
 private Mark mark;
 private String label="";
 private float t;
 private boolean chosen;
 private ValueAnimator anim;

 ChoiceView(Context c,Palette p,int radiusDp,int off,boolean outline){
  super(c);
  this.p=p;this.off=off;this.outline=outline;
  float d=c.getResources().getDisplayMetrics().density;
  strokePx=Math.max(1,Math.round(d));
  bg.setCornerRadius(radiusDp*d);
  GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(radiusDp*d);
  setBackground(new RippleDrawable(ColorStateList.valueOf(p.dark?0x26FFFFFF:0x14006B84),bg,mask));
  setFocusable(true);setClickable(true);
  apply();
 }

 void bind(ImageView icon,Mark mark){this.icon=icon;this.mark=mark;apply();}
 void describe(String label){this.label=label;setContentDescription(label+(chosen?", selected":""));}
 boolean chosen(){return chosen;}

 void setChosen(boolean c,boolean animate){
  if(anim!=null)anim.cancel();
  chosen=c;setSelected(c);
  setContentDescription(label+(c?", selected":""));
  float to=c?1f:0f;
  if(!animate||Motion.reduced(getContext())||!isShown()){t=to;apply();return;}
  anim=ValueAnimator.ofFloat(t,to);
  anim.setDuration(c?320:220);anim.setInterpolator(Motion.EASE);
  anim.addUpdateListener(a->{t=(Float)a.getAnimatedValue();apply();});
  anim.start();
 }

 @Override protected void onDetachedFromWindow(){if(anim!=null)anim.cancel();super.onDetachedFromWindow();}

 private void apply(){
  bg.setColor(Palette.mix(off,p.selected,t));
  if(outline)bg.setStroke(strokePx,Palette.mix(p.line,Palette.alpha(p.accent,.6f),t));
  if(icon!=null)icon.setColorFilter(Palette.mix(p.muted,p.accent,t));
  if(mark!=null)mark.setProgress(t);
 }

 /** Round check mark: an empty ring when off (optional), a filled disc with a drawn-in tick when on. */
 static final class Mark extends View {
  private final Palette p;
  private final boolean ring;
  private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path tick=new Path(),part=new Path();
  private final PathMeasure measure=new PathMeasure();
  private float t;

  Mark(Context c,Palette p,boolean ring){
   super(c);this.p=p;this.ring=ring;
   setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  void setProgress(float v){t=v;invalidate();}

  @Override protected void onDraw(Canvas c){
   float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),cx=w/2f,cy=h/2f,r=Math.min(w,h)/2f-1.5f*d;
   float k=Math.max(0f,Math.min(1f,t));
   float bump=1f+.2f*(float)Math.sin(Math.PI*k);
   if(ring&&k<1f){
    paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f*d);paint.setColor(Palette.alpha(p.muted,1f-k));
    c.drawCircle(cx,cy,r,paint);
   }
   if(k<=0f)return;
   paint.setStyle(Paint.Style.FILL);paint.setColor(Palette.alpha(p.accent,Math.min(1f,k*1.6f)));
   c.drawCircle(cx,cy,r*Math.min(1f,k*1.15f)*bump,paint);
   float g=Math.max(0f,(k-.35f)/.65f);
   if(g<=0f)return;
   tick.reset();
   tick.moveTo(cx-r*.42f,cy+r*.02f);tick.lineTo(cx-r*.1f,cy+r*.34f);tick.lineTo(cx+r*.46f,cy-r*.32f);
   measure.setPath(tick,false);part.reset();
   measure.getSegment(0f,Math.max(.5f,measure.getLength()*g),part,true);
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2f*d);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
   paint.setColor(p.onAccent);c.drawPath(part,paint);
   paint.setStrokeCap(Paint.Cap.BUTT);
  }
 }
}
