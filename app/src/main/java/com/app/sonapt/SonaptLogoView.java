package com.app.sonapt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.view.View;

/**
 * The Sonapt mark: an S drawn as one sound wave, a dot for the sound that hits, and two ripples that spread from it.
 * It is white on dark and dark on light, the same shape as the launcher icon, laid out on the same 108-unit grid.
 * [setProgress] 0..1 draws the S from top to bottom; [setRings] fades the dot and the ripples in.
 */
@android.annotation.SuppressLint("ViewConstructor")
final class SonaptLogoView extends View {
 // The mark on the 108-unit grid: the two circles of the S, the dot, and the ripples around the middle of the S.
 private static final float UPPER_X=44.48f,UPPER_Y=41.03f,LOWER_Y=66.96f,RADIUS=12.96f,START_ANGLE=-87.1f;
 private static final float DOT_X=55.82f,DOT_Y=34.72f,DOT_R=5.27f,CENTER_X=44.48f,CENTER_Y=54f;
 private static final float RIPPLE_NEAR=24.3f,RIPPLE_FAR=34.03f;
 private final Palette p;
 private final float units,zoom;
 private final Path path=new Path(),scaled=new Path(),partial=new Path();
 private final PathMeasure measure=new PathMeasure();
 private final Matrix matrix=new Matrix();
 private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG),dot=new Paint(Paint.ANTI_ALIAS_FLAG),ring=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final RectF oval=new RectF();
 private float progress=1f,rings=0f,scale=1f,cx,cy,length;

 /** [units] is the stroke width of the S on the 108-unit grid of the launcher icon, [zoom] enlarges the mark inside the view. */
 SonaptLogoView(Context c,Palette p,float units,float zoom){
  super(c);this.p=p;this.units=units;this.zoom=zoom;
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  float startX=UPPER_X+RADIUS*(float)Math.cos(Math.toRadians(START_ANGLE)),startY=UPPER_Y+RADIUS*(float)Math.sin(Math.toRadians(START_ANGLE));
  path.moveTo(startX,startY);
  oval.set(UPPER_X-RADIUS,UPPER_Y-RADIUS,UPPER_X+RADIUS,UPPER_Y+RADIUS);
  path.arcTo(oval,START_ANGLE,-270f-START_ANGLE);
  oval.set(UPPER_X-RADIUS,LOWER_Y-RADIUS,UPPER_X+RADIUS,LOWER_Y+RADIUS);
  path.arcTo(oval,-90f,240f);
  for(Paint q:new Paint[]{line,ring}){q.setStyle(Paint.Style.STROKE);q.setStrokeCap(Paint.Cap.ROUND);q.setStrokeJoin(Paint.Join.ROUND);}
  dot.setStyle(Paint.Style.FILL);
 }

 void setProgress(float v){progress=Math.max(0f,Math.min(1f,v));invalidate();}
 void setRings(float v){rings=Math.max(0f,Math.min(1f,v));invalidate();}

 @Override protected void onSizeChanged(int w,int h,int ow,int oh){
  scale=Math.min(w,h)/108f*zoom;cx=w/2f;cy=h/2f;
  matrix.setScale(scale,scale);matrix.postTranslate(cx-54f*scale,cy-54f*scale);
  scaled.set(path);scaled.transform(matrix);
  measure.setPath(scaled,false);length=measure.getLength();
  line.setColor(p.fg);dot.setColor(p.fg);
  line.setStrokeWidth(units*scale);ring.setStrokeWidth(units*scale*.55f);
 }

 /** Draws one ripple: an arc around the middle of the S, from [from] to [to] degrees. */
 private void ripple(Canvas canvas,float radius,float from,float to,float alpha){
  float x=cx+(CENTER_X-54f)*scale,y=cy+(CENTER_Y-54f)*scale,r=radius*scale;
  oval.set(x-r,y-r,x+r,y+r);
  ring.setColor(Palette.alpha(p.fg,alpha*rings));
  canvas.drawArc(oval,from,to-from,false,ring);
 }

 @Override protected void onDraw(Canvas canvas){
  if(length<=0f)return;
  if(rings>0f){
   ripple(canvas,RIPPLE_FAR,-50f,50f,.4f);
   ripple(canvas,RIPPLE_NEAR,-33.5f,20.5f,.7f);
   dot.setAlpha(Math.round(255f*rings));
   canvas.drawCircle(cx+(DOT_X-54f)*scale,cy+(DOT_Y-54f)*scale,DOT_R*scale,dot);
  }
  if(progress<=0f)return;
  partial.reset();
  measure.getSegment(0f,Math.max(.5f,length*progress),partial,true);
  canvas.drawPath(partial,line);
 }
}
