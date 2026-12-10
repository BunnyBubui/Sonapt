package th.ogay.sonapt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Input level ring with a glow, a ripple for every vibration request, and a strip of recent readings
 * that glides sideways. All values are sampled levels, not synthesized waveform data.
 */
@android.annotation.SuppressLint("ViewConstructor")
final class SignalView extends View {
 private static final long RIPPLE_MS=620;
 private final Palette p;
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Typeface regular=Typeface.create("sans-serif",Typeface.NORMAL),medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
 private final RectF ring=new RectF();
 /** One hidden slot on the left lets the strip slide without a gap. */
 private final float[] history=new float[40];
 private float target,display,live,interval=100f;
 private boolean active;
 private long pulse,lastPush,lastFrame;

 SignalView(Context c,Palette p){
  super(c);this.p=p;
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }

 void setReading(float value,boolean listening,long lastPulse){
  if(!listening&&!active&&target==0&&display==0&&live==0)return;
  long now=SystemClock.uptimeMillis();
  target=Math.max(0f,Math.min(1f,value));active=listening;pulse=lastPulse;
  System.arraycopy(history,1,history,0,history.length-1);
  history[history.length-1]=active?target:0f;
  if(lastPush>0)interval=Math.max(60f,Math.min(250f,interval*.8f+(now-lastPush)*.2f));
  lastPush=now;
  invalidate();
 }

 private float dp(float n){return n*getResources().getDisplayMetrics().density;}

 @Override protected void onSizeChanged(int w,int h,int ow,int oh){
  float r=Math.min(dp(65),w/2f-dp(12));
  glow.setShader(new RadialGradient(w/2f,dp(77),Math.max(1f,r*1.9f),new int[]{Palette.alpha(p.accent,p.dark?.38f:.22f),Palette.alpha(p.accent,0f)},null,Shader.TileMode.CLAMP));
 }

 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);
  float w=getWidth(),h=getHeight();
  if(w<=0||h<=0)return;
  long now=SystemClock.uptimeMillis();
  float dt=lastFrame==0?16f:Math.min(64f,now-lastFrame);lastFrame=now;
  display+=(target-display)*(1f-(float)Math.exp(-dt/70f));
  if(Math.abs(target-display)<.003f)display=target;
  float liveTarget=active?1f:0f;
  live+=(liveTarget-live)*(1f-(float)Math.exp(-dt/180f));
  if(Math.abs(liveTarget-live)<.01f)live=liveTarget;

  float cx=w/2f,cy=dp(77),r=Math.min(dp(65),w/2f-dp(12));
  if(r<=0)return;
  long since=SystemClock.elapsedRealtime()-pulse;
  boolean rippling=active&&pulse>0&&since>=0&&since<RIPPLE_MS+120;

  if(live>0f){glow.setAlpha(Math.round(255f*live*(.4f+.6f*display)));canvas.drawCircle(cx,cy,r*1.9f,glow);}
  paint.setStyle(Paint.Style.FILL);paint.setColor(p.subtle);canvas.drawCircle(cx,cy,r-dp(10),paint);
  if(rippling&&since<RIPPLE_MS){
   paint.setColor(Palette.alpha(p.pulse,.16f*(1f-since/(float)RIPPLE_MS)));canvas.drawCircle(cx,cy,r-dp(10),paint);
  }
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(6));paint.setColor(p.line);canvas.drawCircle(cx,cy,r,paint);
  ring.set(cx-r,cy-r,cx+r,cy+r);paint.setColor(p.accent);
  if(display>.002f)canvas.drawArc(ring,-90f,360f*display,false,paint);
  if(display>.01f){
   double a=Math.toRadians(-90f+360f*display);
   paint.setStyle(Paint.Style.FILL);paint.setColor(Palette.alpha(0xFFFFFFFF,.9f));
   canvas.drawCircle(cx+r*(float)Math.cos(a),cy+r*(float)Math.sin(a),dp(1.8f),paint);
  }
  if(rippling){
   paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(2));
   for(int i=0;i<2;i++){
    float f=(since-i*110f)/RIPPLE_MS;
    if(f<=0f||f>=1f)continue;
    float e=Motion.EASE.getInterpolation(f);
    paint.setColor(Palette.alpha(p.pulse,(i==0?.75f:.4f)*(1f-f)));
    canvas.drawCircle(cx,cy,r+dp(6)+dp(24)*e,paint);
   }
  }
  paint.setStyle(Paint.Style.FILL);paint.setColor(p.fg);paint.setTypeface(medium);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(35));
  canvas.drawText(Integer.toString(Math.round(display*100))+"%",cx,cy+dp(3),paint);
  paint.setColor(p.muted);paint.setTextSize(dp(11));paint.setTypeface(regular);paint.setLetterSpacing(.1f);
  canvas.drawText(active?"LIVE INPUT":"STANDBY",cx,cy+dp(24),paint);

  float y=dp(178),barW=w/(history.length-1),barHeight=dp(36);
  float shift=active?Math.min(1f,(now-lastPush)/interval):1f;
  for(int i=0;i<history.length;i++){
   float x=(i-shift)*barW;
   if(x<-barW||x>w)continue;
   float bh=Math.max(dp(2),history[i]*barHeight),edge=Math.max(0f,Math.min(1f,x/(barW*5f)));
   boolean lit=history[i]>.008f;
   paint.setColor(lit?p.accent:p.line);paint.setAlpha(Math.round((lit?200f:255f)*edge));
   canvas.drawRoundRect(x+barW*.22f,y-bh/2f,x+barW*.78f,y+bh/2f,dp(2),dp(2),paint);
  }
  paint.setAlpha(255);paint.setColor(p.muted);paint.setTextSize(dp(10));canvas.drawText("RECENT INPUT LEVEL",cx,dp(207),paint);
  paint.setLetterSpacing(0f);

  if((active&&isShown())||Math.abs(target-display)>.003f||Math.abs(liveTarget-live)>.01f||rippling)postInvalidateOnAnimation();
  else lastFrame=0;
 }
}
