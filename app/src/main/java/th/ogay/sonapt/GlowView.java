package th.ogay.sonapt;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import java.util.HashMap;
import java.util.Random;

/**
 * The light itself. Used full screen inside the overlay window, and small, with a little film scene behind it, as the preview.
 * It draws only while an effect is alive, so an idle glow costs nothing.
 * Every gradient is white with a fading alpha. The colour of the effect is laid on top with a colour filter,
 * so one set of gradients serves all seven effects.
 */
final class GlowView extends View {
 static final int EDGE=0,BARS=1,BURST=2;
 private static final float VIDEO_RATIO=16f/9f;
 private static final int MAX_EVENTS=4;
 private static final long DEMO_PERIOD=2800;
 private static final Detector.Kind DEMO_KIND=Detector.Kind.EXPLOSION;

 private final boolean demo;
 private final Palette palette;
 private final float d;
 private final Object lock=new Object();
 private final Random random=new Random();
 private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG),ring=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final HashMap<Integer,PorterDuffColorFilter> tints=new HashMap<>();
 private final Detector.Kind[] kinds=new Detector.Kind[MAX_EVENTS];
 private final long[] starts=new long[MAX_EVENTS];
 private final float[] power=new float[MAX_EVENTS],atX=new float[MAX_EVENTS],atY=new float[MAX_EVENTS];
 private int count;

 private volatile int style=EDGE;
 private volatile float strength=.7f;
 private volatile boolean byEffect=true,hideInApp=true;

 private final Shader[] edgeOuter=new Shader[4],edgeCore=new Shader[4];
 private Shader barOuterLeft,barOuterRight,barCoreLeft,barCoreRight;
 private float depthOuter,depthCore,barWidth;
 private final Path frame=new Path();
 private final RectF box=new RectF();
 private long lastDemo;
 private Shader sky;
 private final Path hills=new Path();
 private float sceneLeft,sceneTop,sceneWidth,sceneHeight;
 private final Runnable loop=new Runnable(){@Override public void run(){fire(DEMO_KIND,1f);postDelayed(this,DEMO_PERIOD);}};

 /** The full-screen glow for the overlay window. */
 GlowView(Context c){this(c,null);}

 /** With a palette the view is the preview: it draws its own scene and plays an explosion in a loop. */
 GlowView(Context c,Palette p){
  super(c);
  palette=p;demo=p!=null;
  d=c.getResources().getDisplayMetrics().density;
  ring.setStyle(Paint.Style.STROKE);
  setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
 }

 static int styleIndex(String key){return "bars".equals(key)?BARS:"burst".equals(key)?BURST:EDGE;}

 /** Reads style, strength, colour and hiding from the settings. */
 void configure(SharedPreferences p){
  style=styleIndex(p.getString("glow_style","edge"));
  strength=Math.max(.1f,Math.min(1f,p.getInt("glow_strength",70)/100f));
  byEffect=p.getBoolean("glow_color",true);
  hideInApp=p.getBoolean("glow_hide",true);
  postInvalidateOnAnimation();
 }
 void setStyle(int s){style=s;postInvalidateOnAnimation();}
 void setStrength(float s){strength=Math.max(.1f,Math.min(1f,s));postInvalidateOnAnimation();}
 void setByEffect(boolean on){byEffect=on;postInvalidateOnAnimation();}

 private boolean hidden(){return !demo&&hideInApp&&GlowOverlay.appVisible;}

 /** Starts the light of one effect. Safe to call from any thread. */
 void fire(Detector.Kind kind,float level){
  if(hidden())return;
  long now=SystemClock.uptimeMillis();
  synchronized(lock){
   int n=0;
   for(int i=0;i<count;i++){
    if(now-starts[i]>=GlowFx.lifeMs(kinds[i]))continue;
    kinds[n]=kinds[i];starts[n]=starts[i];power[n]=power[i];atX[n]=atX[i];atY[n]=atY[i];n++;
   }
   count=n;
   if(count==MAX_EVENTS){
    for(int i=1;i<count;i++){kinds[i-1]=kinds[i];starts[i-1]=starts[i];power[i-1]=power[i];atX[i-1]=atX[i];atY[i-1]=atY[i];}
    count--;
   }
   kinds[count]=kind;starts[count]=now;
   power[count]=Math.max(.35f,Math.min(1f,.35f+.65f*level));
   atX[count]=demo?.7f:.5f+.2f*(random.nextFloat()*2f-1f);
   atY[count]=demo?.54f:.5f+.1f*(random.nextFloat()*2f-1f);
   count++;
   if(demo)lastDemo=now;
  }
  postInvalidateOnAnimation();
 }

 @Override protected void onAttachedToWindow(){
  super.onAttachedToWindow();
  if(demo&&!Motion.reduced(getContext())){removeCallbacks(loop);postDelayed(loop,350);}
  else if(demo)postDelayed(()->fire(DEMO_KIND,1f),350);
 }
 @Override protected void onDetachedFromWindow(){removeCallbacks(loop);super.onDetachedFromWindow();}

 @Override protected void onSizeChanged(int w,int h,int ow,int oh){
  super.onSizeChanged(w,h,ow,oh);
  if(w<=0||h<=0)return;
  int[] soft={0xffffffff,0x99ffffff,0x2effffff,0x00ffffff},sharp={0xffffffff,0x00ffffff};
  float[] softAt={0f,.4f,.75f,1f};
  depthOuter=.11f*Math.min(w,h);depthCore=depthOuter*.28f;
  edgeOuter[0]=new LinearGradient(0,0,0,depthOuter,soft,softAt,Shader.TileMode.CLAMP);
  edgeOuter[1]=new LinearGradient(0,h,0,h-depthOuter,soft,softAt,Shader.TileMode.CLAMP);
  edgeOuter[2]=new LinearGradient(0,0,depthOuter,0,soft,softAt,Shader.TileMode.CLAMP);
  edgeOuter[3]=new LinearGradient(w,0,w-depthOuter,0,soft,softAt,Shader.TileMode.CLAMP);
  edgeCore[0]=new LinearGradient(0,0,0,depthCore,sharp,null,Shader.TileMode.CLAMP);
  edgeCore[1]=new LinearGradient(0,h,0,h-depthCore,sharp,null,Shader.TileMode.CLAMP);
  edgeCore[2]=new LinearGradient(0,0,depthCore,0,sharp,null,Shader.TileMode.CLAMP);
  edgeCore[3]=new LinearGradient(w,0,w-depthCore,0,sharp,null,Shader.TileMode.CLAMP);
  // Black bars beside a 16:9 picture. Each bar is lit from the picture's edge outward, brightest at mid height.
  barWidth=(w-h*VIDEO_RATIO)/2f;
  if(barWidth>=8*d){
   int[] fade={0xffffffff,0x99ffffff,0x00ffffff};float[] fadeAt={0f,.5f,1f};
   barOuterLeft=oval(barWidth,h/2f,barWidth,.8f*h,fade,fadeAt);
   barOuterRight=oval(w-barWidth,h/2f,barWidth,.8f*h,fade,fadeAt);
   barCoreLeft=oval(barWidth,h/2f,barWidth*.5f,.5f*h,sharp,null);
   barCoreRight=oval(w-barWidth,h/2f,barWidth*.5f,.5f*h,sharp,null);
  }else{barOuterLeft=barOuterRight=barCoreLeft=barCoreRight=null;}
  if(demo){
   frame.reset();box.set(0,0,w,h);frame.addRoundRect(box,16*d,16*d,Path.Direction.CW);
   sceneWidth=Math.min(w,h*VIDEO_RATIO);sceneHeight=sceneWidth/VIDEO_RATIO;sceneLeft=(w-sceneWidth)/2f;sceneTop=(h-sceneHeight)/2f;
   sky=new LinearGradient(0,sceneTop,0,sceneTop+sceneHeight,new int[]{0xff14213B,0xff0A1223,0xff05070C},new float[]{0f,.58f,1f},Shader.TileMode.CLAMP);
   float ground=sceneTop+.63f*sceneHeight,gh=.37f*sceneHeight;
   float[][] hill={{0,.42f},{.12f,.26f},{.26f,.40f},{.40f,.12f},{.55f,.36f},{.70f,.20f},{.84f,.38f},{1f,.18f}};
   hills.reset();hills.moveTo(sceneLeft,sceneTop+sceneHeight);
   for(float[] q:hill)hills.lineTo(sceneLeft+q[0]*sceneWidth,ground+q[1]*gh);
   hills.lineTo(sceneLeft+sceneWidth,sceneTop+sceneHeight);hills.close();
  }
 }

 /** A radial gradient stretched into an oval: [rx] across and [ry] down. */
 private static Shader oval(float cx,float cy,float rx,float ry,int[] colors,float[] at){
  RadialGradient g=new RadialGradient(cx,cy,rx,colors,at,Shader.TileMode.CLAMP);
  Matrix m=new Matrix();m.setScale(1f,ry/rx,cx,cy);g.setLocalMatrix(m);
  return g;
 }

 private PorterDuffColorFilter tint(int color){
  PorterDuffColorFilter f=tints.get(color);
  if(f==null){f=new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN);tints.put(color,f);}
  return f;
 }
 private static int alpha(float v){return Math.round(255f*Math.max(0f,Math.min(1f,v)));}

 @Override protected void onDraw(Canvas c){
  int w=getWidth(),h=getHeight();
  if(w<=0||h<=0)return;
  long now=SystemClock.uptimeMillis();
  int save=c.save();
  if(demo){c.clipPath(frame);c.drawColor(Color.BLACK);scene(c,now);}
  boolean alive=false;
  synchronized(lock){
   int n=0;
   for(int i=0;i<count;i++){
    if(now-starts[i]>=GlowFx.lifeMs(kinds[i]))continue;
    kinds[n]=kinds[i];starts[n]=starts[i];power[n]=power[i];atX[n]=atX[i];atY[n]=atY[i];n++;
   }
   count=n;
   if(!hidden())for(int i=0;i<count;i++){
    float age=now-starts[i],level=GlowFx.envelope(kinds[i],age)*power[i]*strength;
    alive=true;
    if(level<=.004f)continue;
    GlowFx.Look look=GlowFx.look(kinds[i],byEffect);
    if(style==BARS){if(!bars(c,w,h,look,level))edge(c,w,h,look,level*.6f);}
    else if(style==BURST)burst(c,w,h,look,level,age,atX[i]*w,atY[i]*h,power[i]*strength,Math.min(800f,GlowFx.lifeMs(kinds[i])));
    else edge(c,w,h,look,level);
   }
  }
  paint.setShader(null);paint.setColorFilter(null);
  if(demo){
   ring.setShader(null);ring.setColorFilter(null);ring.setStrokeWidth(Math.max(1f,d));ring.setColor(palette.line);c.drawPath(frame,ring);
  }
  c.restoreToCount(save);
  if(alive)postInvalidateOnAnimation();
 }

 private void band(Canvas c,Shader s,float l,float t,float r,float b){paint.setShader(s);c.drawRect(l,t,r,b,paint);}

 /** Light along all four edges: a wide soft layer and a thin bright core. */
 private void edge(Canvas c,int w,int h,GlowFx.Look look,float level){
  paint.setColorFilter(tint(look.outer()));paint.setAlpha(alpha(level*.95f));
  band(c,edgeOuter[0],0,0,w,depthOuter);band(c,edgeOuter[1],0,h-depthOuter,w,h);band(c,edgeOuter[2],0,0,depthOuter,h);band(c,edgeOuter[3],w-depthOuter,0,w,h);
  paint.setColorFilter(tint(look.core()));paint.setAlpha(alpha(level*.9f));
  band(c,edgeCore[0],0,0,w,depthCore);band(c,edgeCore[1],0,h-depthCore,w,h);band(c,edgeCore[2],0,0,depthCore,h);band(c,edgeCore[3],w-depthCore,0,w,h);
 }

 /** Light in the black bars beside a 16:9 picture. Returns false when there are no bars to light, as on a portrait screen. */
 private boolean bars(Canvas c,int w,int h,GlowFx.Look look,float level){
  if(barOuterLeft==null)return false;
  paint.setColorFilter(tint(look.outer()));paint.setAlpha(alpha(level));
  band(c,barOuterLeft,0,0,barWidth,h);band(c,barOuterRight,w-barWidth,0,w,h);
  paint.setColorFilter(tint(look.core()));paint.setAlpha(alpha(level*.7f));
  band(c,barCoreLeft,0,0,barWidth,h);band(c,barCoreRight,w-barWidth,0,w,h);
  return true;
 }

 /** Rings that spread from the impact point, and a short flash around the rim. */
 private void burst(Canvas c,int w,int h,GlowFx.Look look,float level,float age,float x,float y,float full,float ringMs){
  edge(c,w,h,look,level*.55f);
  paint.setShader(null);
  ring.setShader(null);ring.setStrokeWidth(Math.max(1f,3*d));ring.setColorFilter(tint(look.outer()));ring.setAlpha(alpha(level));
  float inset=1.5f*d;c.drawRect(inset,inset,w-inset,h-inset,ring);
  if(!look.ring())return;
  float base=.4f*Math.min(w,h);
  for(int k=0;k<2;k++){
   float f=(age-140f*k)/ringMs;
   if(f<=0f||f>=1f)continue;
   float eased=1f-(1f-f)*(1f-f),radius=base*(.15f+1.35f*eased),fade=(1f-f)*.9f*full;
   if(k==0){
    ring.setColorFilter(tint(look.outer()));ring.setStrokeWidth(16*d);ring.setAlpha(alpha(fade*.3f));c.drawCircle(x,y,radius,ring);
    ring.setColorFilter(tint(look.core()));ring.setStrokeWidth(4*d);ring.setAlpha(alpha(fade));c.drawCircle(x,y,radius,ring);
   }else{
    ring.setColorFilter(tint(look.outer()));ring.setStrokeWidth(2*d);ring.setAlpha(alpha(fade*.8f));c.drawCircle(x,y,radius,ring);
   }
  }
 }

 /** A small film frame for the preview: sky, moon, ground and progress bar, in a 16:9 picture centred on the screen. */
 private void scene(Canvas c,long now){
  float vw=sceneWidth,vh=sceneHeight,left=sceneLeft,top=sceneTop;
  if(sky==null)return;
  int save=c.save();c.clipRect(left,top,left+vw,top+vh);
  paint.setColorFilter(null);
  paint.setShader(sky);c.drawRect(left,top,left+vw,top+vh,paint);
  paint.setShader(null);paint.setColor(0xCCC9D6F2);c.drawCircle(left+.7f*vw,top+.11f*vh+.035f*vw,.035f*vw,paint);
  paint.setColor(0xff05070C);c.drawPath(hills,paint);
  float blast=GlowFx.envelope(DEMO_KIND,now-lastDemo)*strength;
  if(blast>.01f){
   GlowFx.Look look=GlowFx.look(DEMO_KIND,byEffect);
   paint.setShader(new RadialGradient(left+.7f*vw,top+.54f*vh,.13f*vw,new int[]{look.core(),look.outer(),0x00000000},new float[]{0f,.38f,1f},Shader.TileMode.CLAMP));
   paint.setAlpha(alpha(blast));c.drawCircle(left+.7f*vw,top+.54f*vh,.13f*vw,paint);paint.setShader(null);
  }
  float by=top+vh-.05f*vh;
  paint.setColor(0x40FFFFFF);c.drawRect(left+.033f*vw,by,left+.967f*vw,by+3*d,paint);
  paint.setColor(0xFFFFFFFF);c.drawRect(left+.033f*vw,by,left+.033f*vw+.38f*.934f*vw,by+3*d,paint);
  c.restoreToCount(save);
 }
}
