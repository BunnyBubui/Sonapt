package com.app.sonapt;

/**
 * The shapes of the signature looks: a slash for a sword, a bolt for thunder, sparks for an explosion, a gathering ring for energy,
 * a rising floor for bass, lines for an impact and a star for a gunshot. Plain maths, no Android classes, so a unit test can check it.
 * Positions are fractions of the screen unless a comment says otherwise. A distance given "in units" is a fraction of the shorter screen side.
 */
public final class SignatureLooks {
 private SignatureLooks(){}

 /** The share of its normal brightness that the chosen glow style keeps while a signature shape is drawn on top. */
 public static final float BASE_SHARE=.45f;
 public static final float SLASH_MS=300f,SLASH_END_MS=420f,STAR_MS=170f,LINES_MS=300f,BOLT_MS=170f;
 /** When the three bolts of a thunder strike, in milliseconds after it starts. They match the three flashes of the thunder light, and one bolt is gone before the next strikes. */
 public static final float[] BOLT_AT={55f,225f,505f};

 private static float clamp(float v){return v<0f?0f:v>1f?1f:v;}

 /** A repeatable pseudo random number from 0 up to, but not including, 1. The same [seed] and [k] always give the same number. */
 public static float rand(int seed,int k){
  int h=seed*0x9E3779B1+k*0x85EBCA6B;
  h^=h>>>15;h*=0x2C1B3C6D;h^=h>>>12;h*=0x297A2D39;h^=h>>>15;
  return (h>>>8)/16777216f;
 }

 /** How many sparks an explosion throws, from 6 for a weak one to 16 for a strong one. */
 public static int sparks(float strength){return 6+Math.round(10f*clamp(strength));}
 /** How many forks a lightning bolt has, from 1 for a smooth sound to 4 for a rough one. */
 public static int forks(float roughness){return 1+Math.round(3f*clamp(roughness));}
 /** How many lines an impact throws, from 5 for a soft hit to 9 for a hard one. */
 public static int lines(float strength){return 5+Math.round(4f*clamp(strength));}

 /** Size of the gathering ring, from 1 (full size) when the light is off to 0.2 when it is at its brightest. */
 public static float ringScale(float brightness){return 1f-.8f*clamp(brightness);}
 /** Radius of the orb in the middle of the gathering ring, in units. It grows as the light gets brighter. */
 public static float orbRadius(float brightness){return .02f+.07f*clamp(brightness);}

 /** The path of a sword slash as {x0,y0,x1,y1}. A mirrored slash runs from the top right to the bottom left. */
 public static float[] slashPath(boolean mirrored){
  return mirrored?new float[]{.90f,.20f,.10f,.80f}:new float[]{.10f,.20f,.90f,.80f};
 }
 /** How far along its path the front of the slash is, from 0 to 1. It starts fast and slows down. */
 public static float slashHead(float ms){float t=clamp(ms/SLASH_MS);return 1f-(1f-t)*(1f-t)*(1f-t);}
 /** How far along its path the back of the slash is. The streak is half a path long and then waits at the end. */
 public static float slashTail(float ms){return Math.max(0f,slashHead(ms)-.5f);}
 /** Brightness of the slash: full while it travels, then gone by 0.42 s. */
 public static float slashAlpha(float ms){
  if(ms<=SLASH_MS)return 1f;
  return clamp(1f-(ms-SLASH_MS)/(SLASH_END_MS-SLASH_MS));
 }

 /**
  * A lightning bolt as flat segments x0,y0,x1,y1. [bolt] is 0, 1 or 2: the second is mirrored left to right and the third does not reach as far down.
  * Every bolt starts on the top edge (y is 0). [forks] side branches leave the main stroke. The same [seed] always gives the same bolts.
  */
 public static float[] bolt(int seed,int forks,int bolt){
  int s=seed*31+bolt*7919;
  final int n=9;
  int f=Math.max(0,Math.min(4,forks));
  float reach=bolt==2?.52f:.70f+.12f*rand(s,50);
  float[] px=new float[n+1],py=new float[n+1];
  px[0]=.2f+.6f*rand(s,0);py[0]=0f;
  for(int i=1;i<=n;i++){px[i]=clamp(px[i-1]+(rand(s,i)-.5f)*.16f);py[i]=reach*i/n;}
  float[] seg=new float[(n+3*f)*4];
  int o=0;
  for(int i=0;i<n;i++){seg[o++]=px[i];seg[o++]=py[i];seg[o++]=px[i+1];seg[o++]=py[i+1];}
  for(int k=0;k<f;k++){
   int at=2+(int)(rand(s,20+k)*(n-3));
   float dir=rand(s,30+k)<.5f?-1f:1f,x=px[at],y=py[at],step=reach/n;
   for(int j=0;j<3;j++){
    float nx=clamp(x+dir*(.04f+.05f*rand(s,40+k*3+j))),ny=y+step*(.9f-.2f*j);
    seg[o++]=x;seg[o++]=y;seg[o++]=nx;seg[o++]=ny;
    x=nx;y=ny;
   }
  }
  if(bolt==1)for(int i=0;i<seg.length;i+=2)seg[i]=1f-seg[i];
  return seg;
 }
 /** Which bolt (0, 1 or 2) is on screen [ms] milliseconds after the thunder started, or -1 when none is. */
 public static int boltAt(float ms){
  for(int i=0;i<BOLT_AT.length;i++)if(ms>=BOLT_AT[i]&&ms<BOLT_AT[i]+BOLT_MS)return i;
  return -1;
 }
 /** Brightness of bolt [i]: full at its strike, then fading to nothing. Zero when it is not on screen. */
 public static float boltAlpha(float ms,int i){
  float t=(ms-BOLT_AT[i])/BOLT_MS;
  if(t<0f||t>=1f)return 0f;
  return t<.15f?1f:1f-(t-.15f)/.85f;
 }

 /**
  * One spark of an explosion, [ageMs] after it started. Fills [out] with {dx, dy, alpha, cool} and returns true while the spark is alive.
  * dx and dy are the distance from the blast point in units (down is positive). cool goes from 0 (gold) to 1 (red).
  * [lifeScale] makes every spark live longer or shorter, so a long explosion drops embers for longer. The sparks leave 60 ms after the ring.
  */
 public static boolean ember(int seed,int k,float ageMs,float strength,float lifeScale,float[] out){
  float t=(ageMs-60f)/1000f,life=(.8f+.9f*rand(seed,100+k))*Math.max(.3f,lifeScale);
  if(t<0f||t>=life)return false;
  float angle=-(float)Math.PI*(.15f+.70f*rand(seed,200+k));
  float speed=(.35f+.55f*rand(seed,300+k))*(.6f+.4f*clamp(strength));
  float fall=.55f;
  out[0]=speed*(float)Math.cos(angle)*t;
  out[1]=speed*(float)Math.sin(angle)*t+.5f*fall*t*t;
  float left=1f-t/life;
  out[2]=left*left;
  out[3]=t/life;
  return true;
 }
 /** Size of a spark in dp. A blast with a lot of low sound throws bigger, heavier sparks. */
 public static float emberSize(int seed,int k,float bass){return (1.5f+2.5f*rand(seed,400+k))*(.7f+.6f*clamp(bass));}

 /**
  * One line of an impact, [ageMs] after the hit. Fills [out] with {cos, sin, inner, outer, alpha}: the direction, the two distances from the point
  * of impact in units, and the brightness. [sharpness] (0 to 1) makes the lines longer. Returns false when the lines are gone.
  */
 public static boolean line(int seed,int k,int n,float ageMs,float sharpness,float[] out){
  if(ageMs<0f||ageMs>=LINES_MS)return false;
  float angle=(float)(2*Math.PI)*(k+.5f*(rand(seed,500+k)-.5f))/n;
  float length=(.06f+.10f*clamp(sharpness))*(.8f+.4f*rand(seed,600+k));
  float p=clamp(ageMs/LINES_MS),grow=1f-(1f-p)*(1f-p);
  out[0]=(float)Math.cos(angle);out[1]=(float)Math.sin(angle);
  out[2]=.03f+length*.25f*grow;out[3]=.03f+length*grow;out[4]=1f-p;
  return true;
 }

 /** Radius of the gunshot star in units, [ms] after the shot. It opens in a few milliseconds and stays. Zero when it is gone. */
 public static float starRadius(float ms,float strength){
  if(ms<0f||ms>=STAR_MS)return 0f;
  return .09f*(.8f+.2f*clamp(strength))*(ms<40f?ms/40f:1f);
 }
 /** Brightness of the gunshot star. */
 public static float starAlpha(float ms){return ms<0f||ms>=STAR_MS?0f:1f-ms/STAR_MS;}

 /** The wave on top of the rumbling floor, from -1 to 1. [x] is the place across the screen (0 to 1). */
 public static float floorWave(float x,float ageMs){return (float)Math.sin(x*13.8f+ageMs*.011f);}
}
