package com.app.sonapt;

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
 * With Signature looks on, each effect also draws its own shape on top of the chosen style (see SignatureLooks), and the style keeps a soft base.
 * A beat from Music mode is a short single pulse and never draws a signature shape.
 */
final class GlowView extends View {
 static final int EDGE=0,BARS=1,BURST=2;
 private static final float VIDEO_RATIO=16f/9f;
 private static final int MAX_EVENTS=4;
 private static final long DEMO_PERIOD=2800;
 private static final Detector.Kind DEMO_KIND=Detector.Kind.EXPLOSION;
 /** With Signature looks on, the preview plays these in turn, one every [DEMO_SIGNATURE_PERIOD] milliseconds. */
 private static final Detector.Kind[] DEMO_CYCLE={Detector.Kind.EXPLOSION,Detector.Kind.SWISH,Detector.Kind.THUNDER,Detector.Kind.ENERGY,Detector.Kind.BASS,Detector.Kind.IMPACT,Detector.Kind.SHOT};
 private static final long DEMO_SIGNATURE_PERIOD=2300;
 private static final int COOL_RED=0xffE0432A;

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
 // Colours taken from the picture when the effect started. A zero means "use the effect colour here".
 private final int[][] sideColor=new int[MAX_EVENTS][4];
 private final int[] ringColor=new int[MAX_EVENTS];
 private final boolean[] picture=new boolean[MAX_EVENTS];
 // The recorded loudness an effect follows, or null when the effect keeps its own fixed shape.
 private final SoundFollow.Track[] tracks=new SoundFollow.Track[MAX_EVENTS];
 // Per event: a beat from Music mode, whether it draws a signature shape, how rough and how low the sound was, a random seed for its shape,
 // which side a slash starts on, and a slowly following copy of the brightness (for the second ring of Gather).
 private final boolean[] beat=new boolean[MAX_EVENTS],sig=new boolean[MAX_EVENTS];
 private final float[] rough=new float[MAX_EVENTS],bassOf=new float[MAX_EVENTS],lag=new float[MAX_EVENTS];
 private final int[] seedOf=new int[MAX_EVENTS],side=new int[MAX_EVENTS];
 // Per event: which side of a stereo sound it came from, -1 left to +1 right, or NaN when not known. sideW is the light each edge gets for the event being drawn.
 private final float[] panOf=new float[MAX_EVENTS],sideW={1f,1f,1f,1f};
 private boolean directional,direction=true;
 private int demoSide;
 private final long[] lagAt=new long[MAX_EVENTS];
 private int slashSide;
 private final float[] spark=new float[4],spoke=new float[5];
 private final Path crest=new Path(),floor=new Path(),starPath=new Path();
 private final Shader glowDot=new RadialGradient(0,0,100,new int[]{0xffffffff,0x99ffffff,0x00ffffff},new float[]{0f,.35f,1f},Shader.TileMode.CLAMP);
 private Shader floorShader;
 private float floorMax;
 private final int[] outerC=new int[4],coreC=new int[4];
 private int ringOuterC,ringCoreC;
 private boolean ringOn;
 private final FlashLimiter limiter=new FlashLimiter();
 private int count;

 private volatile int style=EDGE;
 private volatile float strength=.7f;
 private volatile boolean byEffect=true,hideInApp=true,demoFollow,signature,reduced;
 private int demoStep;
 private volatile Detector.Kind demoKind=DEMO_KIND;
 /** What the preview pretends the picture looks like when "Follow the picture" is on: a blue sky around an orange blast. */
 private static final PictureColors.Scene DEMO_SCENE=new PictureColors.Scene(new int[]{0xff6F8CFF,0,0xff6F8CFF,0xff6F8CFF},0,0xffFFA040,.7f,.54f,true);

 private final Shader[] edgeOuter=new Shader[4],edgeCore=new Shader[4];
 private Shader barOuterLeft,barOuterRight,barCoreLeft,barCoreRight;
 private float depthOuter,depthCore,barWidth;
 private final Path frame=new Path();
 private final RectF box=new RectF();
 private long lastDemo;
 private Shader sky;
 private final Path hills=new Path();
 private float sceneLeft,sceneTop,sceneWidth,sceneHeight;
 private final Runnable loop=new Runnable(){@Override public void run(){demoFire();postDelayed(this,signature?DEMO_SIGNATURE_PERIOD:DEMO_PERIOD);}};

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
  demoFollow=p.getBoolean("glow_video",true);
  signature=p.getBoolean("glow_signature",false);
  direction=p.getBoolean("glow_direction",true);
  reduced=Motion.reduced(getContext());
  postInvalidateOnAnimation();
 }
 /** Turns the signature shapes on or off. The preview then starts again from the first effect and plays one now. */
 void setSignature(boolean on){
  signature=on;demoStep=0;
  if(demo){removeCallbacks(loop);demoFire();if(!reduced)postDelayed(loop,on?DEMO_SIGNATURE_PERIOD:DEMO_PERIOD);}
  postInvalidateOnAnimation();
 }
 /** The effect the preview plays next: an explosion, or with Signature looks on each of the seven in turn. */
 /** Turns the side lighting on or off in the preview and plays one effect from the left. */
 void setDirection(boolean on){
  direction=on;demoSide=0;
  if(demo){removeCallbacks(loop);demoFire();if(!reduced)postDelayed(loop,signature?DEMO_SIGNATURE_PERIOD:DEMO_PERIOD);}
  postInvalidateOnAnimation();
 }
 /** One preview effect. With side lighting on, the preview comes from the left, then the right, then the middle. */
 private void demoFire(){
  float pan=Float.NaN;
  if(direction){pan=demoSide%3==0?-.85f:demoSide%3==1?.85f:0f;demoSide++;}
  fire(nextDemo(),1f,null,null,.5f,.3f,false,pan);
 }
 private Detector.Kind nextDemo(){return signature?DEMO_CYCLE[demoStep++%DEMO_CYCLE.length]:DEMO_KIND;}
 void setStyle(int s){style=s;postInvalidateOnAnimation();}
 void setStrength(float s){strength=Math.max(.1f,Math.min(1f,s));postInvalidateOnAnimation();}
 void setByEffect(boolean on){byEffect=on;postInvalidateOnAnimation();}
 void setFollowPicture(boolean on){demoFollow=on;postInvalidateOnAnimation();}

 private boolean hidden(){return !demo&&hideInApp&&GlowOverlay.appVisible;}

 /** Starts the light of one effect in its own colours. Safe to call from any thread. */
 void fire(Detector.Kind kind,float level){fire(kind,level,null);}

 /**
  * Starts the light of one effect. [scene] holds the colours of the picture at this moment, or null to use the effect colours.
  * The colours are taken now and kept for the life of this effect. Safe to call from any thread.
  */
 void fire(Detector.Kind kind,float level,PictureColors.Scene scene){fire(kind,level,scene,null);}

 /**
  * As above, and with a [track] the light follows the loudness of the sound instead of a fixed shape, so a short hit blinks and a long swell stays lit.
  * A null track keeps the fixed shape of the effect.
  */
 void fire(Detector.Kind kind,float level,PictureColors.Scene scene,SoundFollow.Track track){fire(kind,level,scene,track,.5f,.3f,false);}

 /**
  * As above, with how rough and how low the sound was (both 0 to 1, they shape the signature looks) and whether this is a beat from Music mode.
  * A beat is one short pulse, ignores [track], and draws no signature shape.
  */
 void fire(Detector.Kind kind,float level,PictureColors.Scene scene,SoundFollow.Track track,float roughness,float bass,boolean isBeat){fire(kind,level,scene,track,roughness,bass,isBeat,Float.NaN);}

 /**
  * As above, with which side of a stereo sound the effect came from: -1 left to +1 right, or NaN when it is not known. A known side lights that side of the screen.
  */
 void fire(Detector.Kind kind,float level,PictureColors.Scene scene,SoundFollow.Track track,float roughness,float bass,boolean isBeat,float pan){
  if(hidden())return;
  long now=SystemClock.uptimeMillis();
  if(!demo&&!limiter.allow(now))return;
  if(demo&&demoFollow&&scene==null)scene=DEMO_SCENE;
  synchronized(lock){
   int n=0;
   for(int i=0;i<count;i++){
    if(over(i,now))continue;
    if(n!=i)move(i,n);
    n++;
   }
   count=n;
   if(count==MAX_EVENTS){
    for(int i=1;i<count;i++)move(i,i-1);
    count--;
   }
   kinds[count]=kind;starts[count]=now;tracks[count]=isBeat?null:track;
   beat[count]=isBeat;sig[count]=signature&&!isBeat;
   rough[count]=Math.max(0f,Math.min(1f,roughness));bassOf[count]=Math.max(0f,Math.min(1f,bass));
   seedOf[count]=random.nextInt();lag[count]=0f;lagAt[count]=0L;panOf[count]=pan;
   if(kind==Detector.Kind.SWISH)slashSide^=1;
   side[count]=slashSide;
   if(demo)demoKind=kind;
   power[count]=Math.max(.35f,Math.min(1f,.35f+.65f*level));
   boolean pic=scene!=null&&scene.readable();
   picture[count]=pic;
   if(pic){
    for(int k=0;k<4;k++)sideColor[count][k]=scene.sides()[k];
    ringColor[count]=scene.spot();
    atX[count]=scene.spotX();atY[count]=scene.spotY();
   }else{
    atX[count]=demo?.7f:.5f+.2f*(random.nextFloat()*2f-1f);
    atY[count]=demo?.54f:.5f+.1f*(random.nextFloat()*2f-1f);
   }
   if(!Float.isNaN(pan))atX[count]=GlowFx.spotX(pan);
   count++;
   if(demo)lastDemo=now;
  }
  postInvalidateOnAnimation();
 }

 private void move(int from,int to){
  kinds[to]=kinds[from];starts[to]=starts[from];power[to]=power[from];atX[to]=atX[from];atY[to]=atY[from];
  picture[to]=picture[from];ringColor[to]=ringColor[from];tracks[to]=tracks[from];System.arraycopy(sideColor[from],0,sideColor[to],0,4);
  beat[to]=beat[from];sig[to]=sig[from];rough[to]=rough[from];bassOf[to]=bassOf[from];lag[to]=lag[from];lagAt[to]=lagAt[from];seedOf[to]=seedOf[from];side[to]=side[from];panOf[to]=panOf[from];
 }

 /** How long event [i] may last when it has no sound to follow: a beat is short, any other effect has its own length. */
 private float lifeOf(int i){return beat[i]?GlowFx.BEAT_MS:GlowFx.lifeMs(kinds[i]);}
 /** Brightness of event [i], [age] milliseconds after it started. It follows the sound when it has a track, and it keeps its own shape otherwise. */
 private float envAt(int i,float age){
  if(beat[i])return GlowFx.beatEnvelope(age);
  SoundFollow.Track t=tracks[i];
  return t!=null?t.at((long)age):GlowFx.envelope(kinds[i],age);
 }

 /** True once event [i] has finished: when its sound ended for a followed effect, or when its fixed shape ran out. */
 private boolean over(int i,long now){
  SoundFollow.Track t=tracks[i];
  if(t!=null)return t.finished()||now-starts[i]>=t.capMs();
  return now-starts[i]>=lifeOf(i);
 }

 @Override protected void onAttachedToWindow(){
  super.onAttachedToWindow();
  if(demo&&!Motion.reduced(getContext())){removeCallbacks(loop);postDelayed(loop,350);}
  else if(demo)postDelayed(this::demoFire,350);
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
  floorMax=.24f*h;
  floorShader=new LinearGradient(0,h-floorMax*1.1f,0,h,new int[]{0x00ffffff,0x80ffffff,0xffffffff},new float[]{0f,.5f,1f},Shader.TileMode.CLAMP);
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
  if(f==null){if(tints.size()>96)tints.clear();f=new PorterDuffColorFilter(color,PorterDuff.Mode.SRC_IN);tints.put(color,f);}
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
    if(over(i,now))continue;
    if(n!=i)move(i,n);
    n++;
   }
   count=n;
   if(!hidden())for(int i=0;i<count;i++){
    float age=now-starts[i];
    float env=envAt(i,age);
    float level=env*power[i]*strength;
    alive=true;
    boolean shape=sig[i];
    if(level<=.004f&&!shape)continue;
    GlowFx.Look look=GlowFx.look(kinds[i],byEffect);
    hues(i,look);
    GlowFx.sideWeights(panOf[i],sideW);
    directional=sideW[PictureColors.LEFT]<.99f||sideW[PictureColors.RIGHT]<.99f;
    // With a signature shape on top, the chosen style stays as a soft base.
    float base=shape?level*SignatureLooks.BASE_SHARE:level;
    if(base>.004f){
     if(style==BARS){if(!bars(c,w,h,base))edge(c,w,h,base*.6f);}
     else if(style==BURST)burst(c,w,h,base,age,atX[i]*w,atY[i]*h,power[i]*strength*(tracks[i]!=null?env:1f)*(shape?SignatureLooks.BASE_SHARE:1f),Math.min(800f,lifeOf(i)));
     else edge(c,w,h,base);
    }
    if(shape)signature(c,w,h,i,age,env);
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

 /** Chooses the four side colours and the ring colour of event [i]. A side with no picture colour takes the colour of the effect. */
 private void hues(int i,GlowFx.Look look){
  for(int k=0;k<4;k++){
   int col=picture[i]?sideColor[i][k]:0;
   outerC[k]=col!=0?col:look.outer();
   coreC[k]=col!=0?PictureColors.lighten(col,.5f):look.core();
  }
  int ringCol=picture[i]?ringColor[i]:0;
  ringOuterC=ringCol!=0?ringCol:look.outer();
  ringCoreC=ringCol!=0?PictureColors.lighten(ringCol,.5f):look.core();
  ringOn=look.ring();
 }

 /** Light along the four edges: a wide soft layer and a thin bright core. Each edge has its own colour and, for a sound with a known side, its own share of the light. */
 private void edge(Canvas c,int w,int h,float level){
  for(int k=0;k<4;k++){
   float u=sideW[k];if(u<=.01f)continue;
   paint.setAlpha(alpha(level*.95f*u));
   paint.setColorFilter(tint(outerC[k]));edgeBand(c,edgeOuter[k],k,w,h,depthOuter);
   // The side the sound came from gets a second soft layer, so it reads clearly stronger than a centred sound.
   if(directional&&u>=.99f){paint.setAlpha(alpha(level*.5f));edgeBand(c,edgeOuter[k],k,w,h,depthOuter);}
  }
  for(int k=0;k<4;k++){
   float u=sideW[k];if(u<=.01f)continue;
   paint.setAlpha(alpha(level*.9f*u));
   paint.setColorFilter(tint(coreC[k]));edgeBand(c,edgeCore[k],k,w,h,depthCore);
  }
 }
 /** Draws one edge band: [k] is the edge in the order of PictureColors.TOP, BOTTOM, LEFT and RIGHT, and [depth] how far it reaches into the screen. */
 private void edgeBand(Canvas c,Shader s,int k,int w,int h,float depth){
  if(k==PictureColors.TOP)band(c,s,0,0,w,depth);
  else if(k==PictureColors.BOTTOM)band(c,s,0,h-depth,w,h);
  else if(k==PictureColors.LEFT)band(c,s,0,0,depth,h);
  else band(c,s,w-depth,0,w,h);
 }

 /** Light in the black bars beside a 16:9 picture. Returns false when there are no bars to light, as on a portrait screen. */
 private boolean bars(Canvas c,int w,int h,float level){
  if(barOuterLeft==null)return false;
  float l=sideW[PictureColors.LEFT],r=sideW[PictureColors.RIGHT];
  if(l>.01f){
   paint.setAlpha(alpha(level*l));paint.setColorFilter(tint(outerC[PictureColors.LEFT]));band(c,barOuterLeft,0,0,barWidth,h);
   paint.setAlpha(alpha(level*.7f*l));paint.setColorFilter(tint(coreC[PictureColors.LEFT]));band(c,barCoreLeft,0,0,barWidth,h);
  }
  if(r>.01f){
   paint.setAlpha(alpha(level*r));paint.setColorFilter(tint(outerC[PictureColors.RIGHT]));band(c,barOuterRight,w-barWidth,0,w,h);
   paint.setAlpha(alpha(level*.7f*r));paint.setColorFilter(tint(coreC[PictureColors.RIGHT]));band(c,barCoreRight,w-barWidth,0,w,h);
  }
  return true;
 }

 /** Rings that spread from the impact point, and a short flash around the rim. With the picture colours on, the rings start at the brightest place. */
 private void burst(Canvas c,int w,int h,float level,float age,float x,float y,float full,float ringMs){
  edge(c,w,h,level*.55f);
  paint.setShader(null);
  ring.setShader(null);ring.setStrokeWidth(Math.max(1f,3*d));ring.setColorFilter(tint(ringOuterC));ring.setAlpha(alpha(level));
  float inset=1.5f*d;c.drawRect(inset,inset,w-inset,h-inset,ring);
  if(!ringOn)return;
  float base=.4f*Math.min(w,h);
  for(int k=0;k<2;k++){
   float f=(age-140f*k)/ringMs;
   if(f<=0f||f>=1f)continue;
   float eased=1f-(1f-f)*(1f-f),radius=base*(.15f+1.35f*eased),fade=(1f-f)*.9f*full;
   if(k==0){
    ring.setColorFilter(tint(ringOuterC));ring.setStrokeWidth(16*d);ring.setAlpha(alpha(fade*.3f));c.drawCircle(x,y,radius,ring);
    ring.setColorFilter(tint(ringCoreC));ring.setStrokeWidth(4*d);ring.setAlpha(alpha(fade));c.drawCircle(x,y,radius,ring);
   }else{
    ring.setColorFilter(tint(ringOuterC));ring.setStrokeWidth(2*d);ring.setAlpha(alpha(fade*.8f));c.drawCircle(x,y,radius,ring);
   }
  }
 }


 // ---- Signature looks ----

 private static float unit(float v){return v<0f?0f:v>1f?1f:v;}
 private static int mix(int a,int b,float t){
  float u=1f-unit(t);t=1f-u;
  return 0xff000000|(Math.round(Color.red(a)*u+Color.red(b)*t)<<16)|(Math.round(Color.green(a)*u+Color.green(b)*t)<<8)|Math.round(Color.blue(a)*u+Color.blue(b)*t);
 }

 /** A round-capped line in one colour. */
 private void stroke(Canvas c,float x0,float y0,float x1,float y1,float width,int color,float a){
  if(a<=.004f)return;
  ring.setShader(null);ring.setColorFilter(null);ring.setStrokeCap(Paint.Cap.ROUND);
  ring.setColor(color);ring.setAlpha(alpha(a));ring.setStrokeWidth(width);
  c.drawLine(x0,y0,x1,y1,ring);
  ring.setStrokeCap(Paint.Cap.BUTT);
 }
 /** A filled circle in one colour. */
 private void disc(Canvas c,float x,float y,float r,int color,float a){
  if(a<=.004f)return;
  paint.setShader(null);paint.setColorFilter(null);paint.setColor(color);paint.setAlpha(alpha(a));
  c.drawCircle(x,y,r,paint);
 }
 /** A soft round glow of radius [r], brightest in the middle. */
 private void glow(Canvas c,float x,float y,float r,int color,float a){
  if(a<=.004f||r<=0f)return;
  int save=c.save();
  c.translate(x,y);c.scale(r/100f,r/100f);
  paint.setShader(glowDot);paint.setColorFilter(tint(color));paint.setAlpha(alpha(a));
  c.drawCircle(0,0,100,paint);
  c.restoreToCount(save);
  paint.setShader(null);
 }
 private void circle(Canvas c,float x,float y,float r,float width,int color,float a){
  if(a<=.004f||r<=0f)return;
  ring.setShader(null);ring.setColorFilter(null);ring.setColor(color);ring.setAlpha(alpha(a));ring.setStrokeWidth(width);
  c.drawCircle(x,y,r,ring);
 }

 private float pulseStrength(int i){return unit((power[i]-.35f)/.65f);}

 /** Draws the shape that belongs to the effect of event [i] on top of the base glow. [env] is the brightness of the event, which follows the sound when it can. */
 private void signature(Canvas c,int w,int h,int i,float age,float env){
  float k=power[i]*strength;
  switch(kinds[i]){
   case SWISH:slash(c,w,h,i,age,k);break;
   case THUNDER:lightning(c,w,h,i,age,k);break;
   case EXPLOSION:embers(c,w,h,i,age,env,k);break;
   case ENERGY:gather(c,w,h,i,age,env,k);break;
   case BASS:rumble(c,w,h,i,age,env,k);break;
   case IMPACT:impactLines(c,w,h,i,age,k);break;
   default:star(c,w,h,i,age,k);
  }
 }

 /** A thin bright streak that crosses the screen on a slant. Each new slash starts on the other side. With reduced motion it fades in place. */
 private void slash(Canvas c,int w,int h,int i,float age,float k){
  float a=(reduced?unit(1f-age/SignatureLooks.SLASH_END_MS):SignatureLooks.slashAlpha(age))*k;
  if(a<=.004f)return;
  float[] p=SignatureLooks.slashPath((side[i]&1)==1);
  float head=reduced?1f:SignatureLooks.slashHead(age),tail=reduced?0f:SignatureLooks.slashTail(age);
  float x0=p[0]*w,y0=p[1]*h,dx=(p[2]-p[0])*w,dy=(p[3]-p[1])*h;
  int outer=outerC[PictureColors.TOP],core=coreC[PictureColors.TOP];
  final int parts=6;
  for(int s=0;s<parts;s++){
   float f0=tail+(head-tail)*s/parts,f1=tail+(head-tail)*(s+1)/parts,fade=reduced?1f:(s+1f)/parts;
   float ax=x0+dx*f0,ay=y0+dy*f0,bx=x0+dx*f1,by=y0+dy*f1;
   stroke(c,ax,ay,bx,by,10*d,outer,a*.26f*fade);
   stroke(c,ax,ay,bx,by,3.6f*d,outer,a*.7f*fade);
   stroke(c,ax,ay,bx,by,1.6f*d,core,a*fade);
  }
 }

 /** A jagged bolt from the top edge at each of the three flashes. The rougher the sound, the more forks. With reduced motion only the first bolt is drawn. */
 private void lightning(Canvas c,int w,int h,int i,float age,float k){
  int b=SignatureLooks.boltAt(age);
  if(b<0||(reduced&&b>0))return;
  float a=SignatureLooks.boltAlpha(age,b)*k;
  if(a<=.004f)return;
  float[] seg=SignatureLooks.bolt(seedOf[i],SignatureLooks.forks(rough[i]),b);
  int outer=outerC[PictureColors.TOP],core=coreC[PictureColors.TOP];
  for(int pass=0;pass<3;pass++){
   float width=pass==0?10*d:pass==1?3.6f*d:1.5f*d;
   int col=pass==2?core:outer;
   float aa=pass==0?a*.22f:pass==1?a*.7f:a;
   for(int j=0;j<seg.length;j+=4){
    boolean fork=j>=9*4;
    stroke(c,seg[j]*w,seg[j+1]*h,seg[j+2]*w,seg[j+3]*h,fork?width*.6f:width,col,fork?aa*.75f:aa);
   }
  }
 }

 /** A ring flare, then sparks that fly up, cool from gold to red and fall. A long explosion keeps dropping embers. Left out with reduced motion. */
 private void embers(Canvas c,int w,int h,int i,float age,float env,float k){
  float m=Math.min(w,h),x=atX[i]*w,y=atY[i]*h;
  float f=unit(age/350f);
  if(f<1f&&style!=BURST){
   float eased=1f-(1f-f)*(1f-f),radius=m*(reduced?.18f:.04f+.26f*eased),fade=(1f-f)*k;
   circle(c,x,y,radius,14*d,ringOuterC,fade*.3f);
   circle(c,x,y,radius,3.5f*d,ringCoreC,fade);
  }
  if(reduced)return;
  boolean follows=tracks[i]!=null;
  float cover=follows?Math.min(1f,env*2f):1f,lifeScale=follows?2.2f:1f,st=pulseStrength(i);
  int cool=picture[i]?ringOuterC:COOL_RED;
  int n=SignatureLooks.sparks(st);
  for(int s=0;s<n;s++){
   if(!SignatureLooks.ember(seedOf[i],s,age,st,lifeScale,spark))continue;
   float sx=x+spark[0]*m,sy=y+spark[1]*m,a=spark[2]*cover*k;
   int col=mix(ringCoreC,cool,spark[3]);
   float r=SignatureLooks.emberSize(seedOf[i],s,bassOf[i])*d;
   disc(c,sx,sy,r*2.6f,col,a*.22f);
   disc(c,sx,sy,r,col,a);
  }
 }

 /** An oval ring that closes in as the sound swells and opens out again as it dies away, a second thin ring that follows a little behind, and an orb in the middle. */
 private void gather(Canvas c,int w,int h,int i,float age,float env,float k){
  float m=Math.min(w,h),cx=w/2f,cy=h/2f;
  long t=starts[i]+(long)age;
  float dt=lagAt[i]==0L?16f:Math.max(0f,t-lagAt[i]);
  lagAt[i]=t;
  lag[i]+=(env-lag[i])*Math.min(1f,dt/160f);
  float scale=reduced?.6f:SignatureLooks.ringScale(env),scale2=reduced?.6f:SignatureLooks.ringScale(lag[i]);
  float a=k*unit(env),a2=k*unit(lag[i]);
  float rx=.44f*w*scale,ry=.30f*h*scale;
  box.set(cx-rx,cy-ry,cx+rx,cy+ry);
  ring.setShader(null);ring.setColorFilter(null);
  if(a>.004f){
   ring.setColor(ringOuterC);ring.setAlpha(alpha(a*.22f));ring.setStrokeWidth(16*d);c.drawOval(box,ring);
   ring.setColor(ringOuterC);ring.setAlpha(alpha(a*.85f));ring.setStrokeWidth(4*d);c.drawOval(box,ring);
   ring.setColor(ringCoreC);ring.setAlpha(alpha(a));ring.setStrokeWidth(1.5f*d);c.drawOval(box,ring);
  }
  if(!reduced&&a2>.004f){
   float rx2=.44f*w*scale2,ry2=.30f*h*scale2;
   box.set(cx-rx2,cy-ry2,cx+rx2,cy+ry2);
   ring.setColor(ringOuterC);ring.setAlpha(alpha(a2*.6f));ring.setStrokeWidth(2*d);c.drawOval(box,ring);
  }
  glow(c,cx,cy,SignatureLooks.orbRadius(env)*m*2.4f,ringOuterC,a*.8f);
  glow(c,cx,cy,SignatureLooks.orbRadius(env)*m,ringCoreC,a);
 }

 /** A wavy band that rises from the bottom edge. Its height follows the loudness. With reduced motion the top is flat. */
 private void rumble(Canvas c,int w,int h,int i,float age,float env,float k){
  float top=floorMax*unit(env)*(.55f+.45f*power[i]);
  if(top<=2*d||floorShader==null)return;
  float amp=reduced?0f:Math.min(top*.18f,10*d);
  final int steps=24;
  floor.reset();crest.reset();
  floor.moveTo(0,h);
  for(int s=0;s<=steps;s++){
   float fx=s/(float)steps,y=h-top+amp*SignatureLooks.floorWave(fx,age);
   floor.lineTo(fx*w,y);
   if(s==0)crest.moveTo(0,y);else crest.lineTo(fx*w,y);
  }
  floor.lineTo(w,h);floor.close();
  float a=k*Math.min(1f,env*1.2f);
  paint.setShader(floorShader);paint.setColorFilter(tint(outerC[PictureColors.BOTTOM]));paint.setAlpha(alpha(a*.9f));
  c.drawPath(floor,paint);
  paint.setShader(null);
  ring.setShader(null);ring.setColorFilter(null);ring.setColor(coreC[PictureColors.BOTTOM]);ring.setAlpha(alpha(a*.7f));ring.setStrokeWidth(1.6f*d);
  c.drawPath(crest,ring);
 }

 /** Lines that shoot outward from the point of impact. More lines for a harder hit, longer lines for a sharper one. */
 private void impactLines(Canvas c,int w,int h,int i,float age,float k){
  if(age>=SignatureLooks.LINES_MS)return;
  float m=Math.min(w,h),x=atX[i]*w,y=atY[i]*h;
  int n=SignatureLooks.lines(pulseStrength(i));
  for(int s=0;s<n;s++){
   if(!SignatureLooks.line(seedOf[i],s,n,reduced?150f:age,rough[i],spoke))continue;
   float a=(reduced?unit(1f-age/SignatureLooks.LINES_MS):spoke[4])*k;
   float x0=x+spoke[0]*spoke[2]*m,y0=y+spoke[1]*spoke[2]*m,x1=x+spoke[0]*spoke[3]*m,y1=y+spoke[1]*spoke[3]*m;
   stroke(c,x0,y0,x1,y1,4*d,ringOuterC,a*.35f);
   stroke(c,x0,y0,x1,y1,1.7f*d,ringCoreC,a);
  }
 }

 /** A four-point star and a small glow at the muzzle, for a very short time. */
 private void star(Canvas c,int w,int h,int i,float age,float k){
  float m=Math.min(w,h),x=atX[i]*w,y=atY[i]*h;
  float r=SignatureLooks.starRadius(age,pulseStrength(i))*m,a=SignatureLooks.starAlpha(age)*k;
  if(r<=0f||a<=.004f)return;
  glow(c,x,y,r*2.4f,ringOuterC,a*.8f);
  float rot=(SignatureLooks.rand(seedOf[i],7)-.5f)*.5f;
  starPath.reset();
  for(int s=0;s<8;s++){
   float ang=rot+s*(float)(Math.PI/4),rr=(s&1)==0?r:r*.16f,px=x+rr*(float)Math.cos(ang),py=y+rr*(float)Math.sin(ang);
   if(s==0)starPath.moveTo(px,py);else starPath.lineTo(px,py);
  }
  starPath.close();
  paint.setShader(null);paint.setColorFilter(null);paint.setColor(ringCoreC);paint.setAlpha(alpha(a));
  c.drawPath(starPath,paint);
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
  float blast=demoKind==DEMO_KIND?GlowFx.envelope(DEMO_KIND,now-lastDemo)*strength:0f;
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
