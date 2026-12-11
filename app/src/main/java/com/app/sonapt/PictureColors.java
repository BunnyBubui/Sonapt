package com.app.sonapt;

/**
 * Turns a tiny copy of the screen into a few light colours for the glow. Plain Java, no Android classes, so it can be tested on a computer.
 * The picture is never stored. Each frame is reduced to six colours and one point, and the pixels are dropped.
 * Colours are packed as 0xAARRGGBB. The value 0 means "no usable colour here".
 */
public final class PictureColors {
 private PictureColors(){}
 public static final int TOP=0,BOTTOM=1,LEFT=2,RIGHT=3;
 /** A frame whose brightest channel never passes this value is treated as black. Protected video arrives as pure black. */
 static final int BLACK=10;
 private static final float VIDEO_RATIO=16f/9f;

 /**
  * What one frame says. [sides] holds the colour just inside each screen edge (top, bottom, left, right),
  * [centre] the middle of the picture, and [spot] the brightest place, found at [spotX], [spotY] (0 to 1 across and down).
  * [readable] is false for a black frame.
  */
 public record Scene(int[] sides,int centre,int spot,float spotX,float spotY,boolean readable){}

 public static final Scene NONE=new Scene(new int[4],0,0,.5f,.5f,false);

 /**
  * Reads one frame of [w] by [h] pixels (0xAARRGGBB, row by row).
  * The side zones start just inside the glow, so the glow does not read its own light. On a wide landscape frame the zones for the
  * left and right edges start at the edge of a 16:9 picture, because the bars beside it are dark (or lit by the glow itself).
  */
 public static Scene analyse(int[] px,int w,int h){
  if(px==null||w<8||h<8||px.length<w*h)return NONE;
  int peak=0;
  for(int i=0;i<w*h;i++){
   int c=px[i];
   peak=Math.max(peak,Math.max((c>>16)&255,Math.max((c>>8)&255,c&255)));
   if(peak>BLACK)break;
  }
  if(peak<=BLACK)return NONE;
  int min=Math.min(w,h);
  int margin=Math.max(1,Math.round(.11f*min*1.15f)),thick=Math.max(2,Math.round(min*.14f));
  int bar=w>h?Math.max(0,Math.round((w-h*VIDEO_RATIO)/2f)):0;
  int xa=Math.round(w*.12f),xb=Math.round(w*.88f),ya=Math.round(h*.12f),yb=Math.round(h*.88f);
  int[] sides=new int[4];
  sides[TOP]=zone(px,w,h,xa,margin,xb,margin+thick);
  sides[BOTTOM]=zone(px,w,h,xa,h-margin-thick,xb,h-margin);
  sides[LEFT]=zone(px,w,h,bar+margin,ya,bar+margin+thick,yb);
  sides[RIGHT]=zone(px,w,h,w-bar-margin-thick,ya,w-bar-margin,yb);
  int centre=zone(px,w,h,Math.round(w*.3f),Math.round(h*.25f),Math.round(w*.7f),Math.round(h*.75f));
  // Brightest place: the brightest 4 by 4 block.
  float best=-1f;int bx=0,by=0;
  for(int y=0;y+4<=h;y+=4)for(int x=0;x+4<=w;x+=4){
   float sum=0;
   for(int j=0;j<4;j++)for(int i=0;i<4;i++)sum+=luma(px[(y+j)*w+x+i]);
   if(sum>best){best=sum;bx=x;by=y;}
  }
  boolean lit=best/16f>=.25f;
  int spot=lit?zone(px,w,h,bx,by,bx+4,by+4):0;
  if(spot==0){spot=centre;lit=false;}
  return new Scene(sides,centre,spot,lit?(bx+2f)/w:.5f,lit?(by+2f)/h:.5f,true);
 }

 private static float luma(int c){return (.299f*((c>>16)&255)+.587f*((c>>8)&255)+.114f*(c&255))/255f;}

 /** Brightness-weighted average colour of a rectangle, lifted so it reads as light. 0 when the area is too dark to carry a colour. */
 private static int zone(int[] px,int w,int h,int x0,int y0,int x1,int y1){
  x0=Math.max(0,x0);y0=Math.max(0,y0);x1=Math.min(w,x1);y1=Math.min(h,y1);
  if(x1<=x0||y1<=y0)return 0;
  double weight=0,r=0,g=0,b=0,lumSum=0;
  int n=0;
  for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){
   int c=px[y*w+x];
   int cr=(c>>16)&255,cg=(c>>8)&255,cb=c&255;
   double l=(.299*cr+.587*cg+.114*cb)/255.0;
   // A flash must win over the background around it, so bright pixels count much more than dark ones.
   double k=l*l+.002;
   weight+=k;r+=k*cr;g+=k*cg;b+=k*cb;lumSum+=l;n++;
  }
  if(n==0||lumSum/n<.06)return 0;
  return lift((float)(r/weight),(float)(g/weight),(float)(b/weight));
 }

 /** Makes a colour fit for light: grey becomes soft white, other colours get a little more colour and are brought up to a bright level. */
 static int lift(float r,float g,float b){
  float max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
  float v=max/255f,s=max<=0f?0f:(max-min)/max;
  if(s<.12f)return 0xffF4F7FF;
  float hue;
  float d=max-min;
  if(max==r)hue=((g-b)/d)%6f;else if(max==g)hue=(b-r)/d+2f;else hue=(r-g)/d+4f;
  hue*=60f;if(hue<0)hue+=360f;
  return hsv(hue,Math.min(1f,s*1.2f+.08f),Math.max(v,.85f));
 }

 private static int hsv(float hue,float s,float v){
  float c=v*s,x=c*(1f-Math.abs((hue/60f)%2f-1f)),m=v-c;
  float r,g,b;
  int sector=(int)(hue/60f)%6;
  switch(sector){
   case 0:r=c;g=x;b=0;break;
   case 1:r=x;g=c;b=0;break;
   case 2:r=0;g=c;b=x;break;
   case 3:r=0;g=x;b=c;break;
   case 4:r=x;g=0;b=c;break;
   default:r=c;g=0;b=x;break;
  }
  return 0xff000000|(Math.round((r+m)*255f)<<16)|(Math.round((g+m)*255f)<<8)|Math.round((b+m)*255f);
 }

 /** A colour mixed towards white by [t] (0 to 1). Used for the bright core of the glow. */
 public static int lighten(int color,float t){
  int r=(color>>16)&255,g=(color>>8)&255,b=color&255;
  r+=Math.round((255-r)*t);g+=Math.round((255-g)*t);b+=Math.round((255-b)*t);
  return 0xff000000|(r<<16)|(g<<8)|b;
 }

 /** Relative brightness of a colour from 0 to 1. 0 for "no colour". */
 public static float brightness(int color){return color==0?0f:luma(color);}

 /**
  * The last few frames, so the glow can use the brightest recent colour instead of one single frame.
  * The sound reaches Sonapt a little before or after the picture changes, and a flash lasts only a few frames.
  * Safe to call from several threads.
  */
 public static final class History {
  private static final int SIZE=6;
  private final long[] at=new long[SIZE];
  private final Scene[] scenes=new Scene[SIZE];
  private int next;
  private long newestReadable=Long.MIN_VALUE;
  private int lastState;

  public synchronized void add(long now,Scene s){
   at[next]=now;scenes[next]=s;next=(next+1)%SIZE;
   if(s.readable())newestReadable=now;
   lastState=s.readable()?1:2;
  }
  public synchronized void clear(){java.util.Arrays.fill(scenes,null);newestReadable=Long.MIN_VALUE;lastState=0;}

  /** What the newest frame was: 0 when none has arrived, 1 when it had colour, 2 when it was black. A still picture sends no new frames, so this does not time out. */
  public synchronized int lastState(){return lastState;}

  /** True when a readable frame arrived within [windowMs] before [now]. */
  public synchronized boolean readable(long now,long windowMs){return newestReadable!=Long.MIN_VALUE&&now-newestReadable<=windowMs;}

  /** For each zone the brightest colour among the frames of the last [windowMs]. Returns NONE when there is no readable frame in that time. */
  public synchronized Scene recent(long now,long windowMs){
   int[] sides=new int[4];int centre=0,spot=0;float sx=.5f,sy=.5f,spotLight=-1f;boolean any=false;
   for(int i=0;i<SIZE;i++){
    Scene s=scenes[i];
    if(s==null||!s.readable()||now-at[i]>windowMs||now-at[i]<0)continue;
    any=true;
    for(int k=0;k<4;k++)if(brightness(s.sides()[k])>brightness(sides[k]))sides[k]=s.sides()[k];
    if(brightness(s.centre())>brightness(centre))centre=s.centre();
    float light=brightness(s.spot());
    if(s.spot()!=0&&light>spotLight){spotLight=light;spot=s.spot();sx=s.spotX();sy=s.spotY();}
   }
   return any?new Scene(sides,centre,spot,sx,sy,true):NONE;
  }
 }
}
