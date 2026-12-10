package th.ogay.sonapt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Shader;
import android.view.View;

/**
 * The Sonapt mark: an S drawn as one sound wave. Cyan at the top is sound coming in,
 * coral at the bottom is vibration going out. Two faint rings around it are the pulse.
 * [setProgress] 0..1 draws the wave from top to bottom; [setRings] fades the rings in.
 */
@android.annotation.SuppressLint("ViewConstructor")
final class SonaptLogoView extends View {
 private final Palette p;
 private final float units,zoom;
 private final Path path=new Path(),scaled=new Path(),partial=new Path();
 private final PathMeasure measure=new PathMeasure();
 private final Matrix matrix=new Matrix();
 private final Paint line=new Paint(Paint.ANTI_ALIAS_FLAG),halo=new Paint(Paint.ANTI_ALIAS_FLAG),ring=new Paint(Paint.ANTI_ALIAS_FLAG);
 private float progress=1f,rings=0f,scale=1f,cx,cy,length;

 /** [units] is the stroke width on the 108-unit grid of the launcher icon, [zoom] enlarges the mark inside the view. */
 SonaptLogoView(Context c,Palette p,float units,float zoom){
  super(c);this.p=p;this.units=units;this.zoom=zoom;
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  path.moveTo(72f,34f);
  path.cubicTo(66f,25f,40f,24f,40f,40f);
  path.cubicTo(40f,55f,68f,52f,68f,68f);
  path.cubicTo(68f,84f,42f,83f,36f,74f);
  for(Paint q:new Paint[]{line,halo}){q.setStyle(Paint.Style.STROKE);q.setStrokeCap(Paint.Cap.ROUND);q.setStrokeJoin(Paint.Join.ROUND);}
  ring.setStyle(Paint.Style.STROKE);
 }

 void setProgress(float v){progress=Math.max(0f,Math.min(1f,v));invalidate();}
 void setRings(float v){rings=Math.max(0f,Math.min(1f,v));invalidate();}

 @Override protected void onSizeChanged(int w,int h,int ow,int oh){
  scale=Math.min(w,h)/108f*zoom;cx=w/2f;cy=h/2f;
  matrix.setScale(scale,scale);matrix.postTranslate(cx-54f*scale,cy-54f*scale);
  scaled.set(path);scaled.transform(matrix);
  measure.setPath(scaled,false);length=measure.getLength();
  Shader gradient=new LinearGradient(0f,cy+(24f-54f)*scale,0f,cy+(84f-54f)*scale,
   new int[]{p.accentHi,p.accent,p.violet,p.pulse},new float[]{0f,.35f,.6f,1f},Shader.TileMode.CLAMP);
  line.setShader(gradient);halo.setShader(gradient);
  line.setStrokeWidth(units*scale);halo.setStrokeWidth(units*scale*2.1f);halo.setAlpha(46);
  ring.setStrokeWidth(Math.max(1f,1.2f*scale));
 }

 @Override protected void onDraw(Canvas canvas){
  if(length<=0f)return;
  if(rings>0f){
   ring.setColor(Palette.alpha(p.accent,.16f*rings));canvas.drawCircle(cx,cy,30f*scale,ring);
   ring.setColor(Palette.alpha(p.accent,.08f*rings));canvas.drawCircle(cx,cy,36f*scale,ring);
  }
  if(progress<=0f)return;
  partial.reset();
  measure.getSegment(0f,Math.max(.5f,length*progress),partial,true);
  if(progress>.8f){halo.setAlpha(Math.round(46f*Math.min(1f,(progress-.8f)/.2f)));canvas.drawPath(partial,halo);}
  canvas.drawPath(partial,line);
 }
}
