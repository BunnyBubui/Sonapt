package th.ogay.sonapt;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/** Input level and recent sampled readings, not synthesized waveform data. */
final class SignalView extends View {
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Typeface regular=Typeface.create("sans-serif",Typeface.NORMAL),medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
 private final RectF ring=new RectF();
 private final float[] history=new float[38];
 private final int accent,fg,muted,line,subtle;
 private float target=0,display=0;private boolean active=false;private long pulse=0;
 SignalView(Context c,int accent,int fg,int muted,int line,int subtle){
  super(c);this.accent=accent;this.fg=fg;this.muted=muted;this.line=line;this.subtle=subtle;
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }
 void setReading(float value,boolean listening,long lastPulse){
  if(!listening&&!active&&target==0&&display==0)return;
  target=Math.max(0,Math.min(1,value));active=listening;pulse=lastPulse;
  System.arraycopy(history,1,history,0,history.length-1);history[history.length-1]=active?target:0;
  invalidate();
 }
 private float dp(float n){return n*getResources().getDisplayMetrics().density;}
 @Override protected void onDraw(Canvas canvas){
  super.onDraw(canvas);float w=getWidth(),h=getHeight();
  if(w<=0||h<=0)return;
  display+=.32f*(target-display);if(Math.abs(target-display)<.004f)display=target;
  float cx=w/2f,cy=dp(77),r=Math.min(dp(65),w/2-dp(12));
  if(r<=0)return;
  paint.setStyle(Paint.Style.FILL);paint.setColor(subtle);canvas.drawCircle(cx,cy,r-dp(10),paint);
  paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(6));paint.setColor(line);canvas.drawCircle(cx,cy,r,paint);
  ring.set(cx-r,cy-r,cx+r,cy+r);paint.setColor(accent);
  if(display>0.002f)canvas.drawArc(ring,-90,360*display,false,paint);
  long since=SystemClock.elapsedRealtime()-pulse;
  if(active&&pulse>0&&since>=0&&since<420){paint.setStrokeWidth(dp(2));paint.setAlpha(Math.max(0,Math.round(150*(1-since/420f))));canvas.drawCircle(cx,cy,r+dp(8),paint);paint.setAlpha(255);}
  paint.setStyle(Paint.Style.FILL);paint.setColor(fg);paint.setTypeface(medium);paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(35));
  canvas.drawText(Integer.toString(Math.round(display*100))+"%",cx,cy+dp(3),paint);
  paint.setColor(muted);paint.setTextSize(dp(11));paint.setTypeface(regular);canvas.drawText(active?"LIVE INPUT":"STANDBY",cx,cy+dp(24),paint);
  float y=dp(178),barW=w/history.length,barHeight=dp(36);
  for(int i=0;i<history.length;i++){
   float bh=Math.max(dp(2),history[i]*barHeight);paint.setColor(history[i]>.008f?accent:line);paint.setAlpha(history[i]>.008f?190:255);
   float x=i*barW+barW*.22f;canvas.drawRoundRect(x,y-bh/2,x+barW*.56f,y+bh/2,dp(2),dp(2),paint);
  }
  paint.setAlpha(255);paint.setColor(muted);paint.setTextSize(dp(10));canvas.drawText("RECENT INPUT LEVEL",cx,dp(207),paint);
  if(Math.abs(target-display)>.004f||(active&&pulse>0&&since<420))postInvalidateOnAnimation();
 }
}
