import com.app.sonapt.SignatureLooks;
public class SignatureLooksTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  // Counts stay in the range of the design.
  check(SignatureLooks.sparks(0f)==6&&SignatureLooks.sparks(1f)==16&&SignatureLooks.sparks(2f)==16&&SignatureLooks.sparks(-1f)==6,"sparks 6 to 16");
  check(SignatureLooks.forks(0f)==1&&SignatureLooks.forks(1f)==4&&SignatureLooks.forks(.5f)>=2&&SignatureLooks.forks(.5f)<=3,"forks 1 to 4");
  check(SignatureLooks.lines(0f)==5&&SignatureLooks.lines(1f)==9,"lines 5 to 9");
  for(float s=0;s<=1f;s+=.1f)check(SignatureLooks.sparks(s)<=SignatureLooks.sparks(s+.1f)&&SignatureLooks.lines(s)<=SignatureLooks.lines(s+.1f),"more strength, not fewer shapes");
  // The gathering ring shrinks as the light grows and reaches one fifth of its size.
  check(SignatureLooks.ringScale(0f)==1f&&Math.abs(SignatureLooks.ringScale(1f)-.2f)<1e-6f&&SignatureLooks.ringScale(.5f)<1f&&SignatureLooks.ringScale(.5f)>.2f,"ring scale 1 to 0.2");
  check(SignatureLooks.orbRadius(1f)>SignatureLooks.orbRadius(0f),"orb grows");
  // The random numbers repeat, stay inside [0,1) and are not all the same.
  float lo=1,hi=0;
  for(int k=0;k<2000;k++){
   float r=SignatureLooks.rand(7,k);
   check(r>=0f&&r<1f,"rand range");
   check(r==SignatureLooks.rand(7,k),"rand repeats");
   lo=Math.min(lo,r);hi=Math.max(hi,r);
  }
  check(lo<.05f&&hi>.95f&&SignatureLooks.rand(7,1)!=SignatureLooks.rand(8,1),"rand spreads");
  // Slash: travels along its path, fades out by 0.42 s, and the mirrored path runs the other way.
  float[] a=SignatureLooks.slashPath(false),b=SignatureLooks.slashPath(true);
  check(a[0]<a[2]&&b[0]>b[2]&&a[1]==b[1]&&a[3]==b[3],"mirrored slash");
  check(SignatureLooks.slashHead(0f)==0f&&SignatureLooks.slashHead(300f)==1f&&SignatureLooks.slashHead(150f)>.5f,"slash starts fast");
  float last=-1;
  for(float ms=0;ms<=300;ms+=10){float h=SignatureLooks.slashHead(ms);check(h>=last,"slash head never goes back");last=h;check(SignatureLooks.slashTail(ms)<=h,"tail behind head");}
  check(SignatureLooks.slashAlpha(100f)==1f&&SignatureLooks.slashAlpha(300f)==1f&&SignatureLooks.slashAlpha(360f)>0f&&SignatureLooks.slashAlpha(360f)<1f&&SignatureLooks.slashAlpha(420f)==0f&&SignatureLooks.slashAlpha(900f)==0f,"slash fades by 0.42 s");
  // Lightning: starts at the top edge, stays on screen, has more segments with more forks, repeats for one seed, mirrors and falls short.
  for(int seed=0;seed<60;seed++)for(int f=1;f<=4;f++)for(int bolt=0;bolt<3;bolt++){
   float[] s=SignatureLooks.bolt(seed,f,bolt);
   check(s.length==(9+3*f)*4,"segment count "+f);
   float topY=1;
   for(int i=0;i<s.length;i+=2){check(s[i]>=0f&&s[i]<=1f&&s[i+1]>=0f&&s[i+1]<=1f,"bolt on screen");if(i%4==1)topY=Math.min(topY,s[i]);}
   check(s[1]==0f||s[3]==0f,"bolt starts at the top");
   check(java.util.Arrays.equals(s,SignatureLooks.bolt(seed,f,bolt)),"bolt repeats");
  }
  float[] one=SignatureLooks.bolt(5,2,0),two=SignatureLooks.bolt(5,2,1),three=SignatureLooks.bolt(5,2,2);
  check(one.length==two.length,"mirror keeps size");
  // Mirrored bolt is not the same as the first, and the third reaches less far than the first.
  check(!java.util.Arrays.equals(one,two)&&!java.util.Arrays.equals(one,three),"three different bolts");
  float reachOne=0,reachThree=0;
  for(int i=1;i<one.length;i+=2)reachOne=Math.max(reachOne,one[i]);
  for(int i=1;i<three.length;i+=2)reachThree=Math.max(reachThree,three[i]);
  check(reachThree<reachOne,"third bolt is shorter");
  // The bolts follow the three flashes, one at a time, each fading out.
  check(SignatureLooks.boltAt(0f)==-1&&SignatureLooks.boltAt(60f)==0&&SignatureLooks.boltAt(230f)==1&&SignatureLooks.boltAt(510f)==2&&SignatureLooks.boltAt(400f)==-1&&SignatureLooks.boltAt(900f)==-1,"bolt times");
  check(SignatureLooks.boltAlpha(55f,0)==1f&&SignatureLooks.boltAlpha(150f,0)<1f&&SignatureLooks.boltAlpha(150f,0)>0f&&SignatureLooks.boltAlpha(300f,0)==0f&&SignatureLooks.boltAlpha(20f,0)==0f,"bolt fades");
  // Embers: wait for the ring, rise first, then fall, fade out, and cool from gold to red.
  float[] e=new float[4];
  check(!SignatureLooks.ember(3,0,30f,.8f,1f,e),"no spark before the ring");
  boolean sawRise=false,sawFall=false;
  for(int k=0;k<16;k++){
   check(SignatureLooks.ember(3,k,100f,.8f,1f,e)&&e[2]>.5f&&e[3]<.2f,"spark alive and gold at 100 ms");
   float y100=e[1];
   check(SignatureLooks.ember(3,k,500f,.8f,1f,e),"spark alive at 500 ms");
   if(e[1]<y100)sawRise=true;
   float y500=e[1];
   if(SignatureLooks.ember(3,k,900f,.8f,1f,e)&&e[1]>y500)sawFall=true;
   check(!SignatureLooks.ember(3,k,4000f,.8f,1f,e),"every spark is gone by 4 s");
  }
  check(sawRise&&sawFall,"sparks fly up and then fall");
  float[] longer=new float[4];
  boolean any=false;
  for(int k=0;k<16;k++){
   boolean shortLife=SignatureLooks.ember(3,k,1500f,.8f,1f,e),longLife=SignatureLooks.ember(3,k,1500f,.8f,2.5f,longer);
   check(!shortLife||longLife,"a longer sound never ends a spark sooner");
   if(!shortLife&&longLife)any=true;
  }
  check(any,"a longer sound keeps sparks falling longer");
  check(SignatureLooks.emberSize(3,0,1f)>SignatureLooks.emberSize(3,0,0f),"bass makes bigger sparks");
  // Impact lines: grow outward, fade, longer for a sharp hit, gone after 0.3 s.
  float[] l=new float[5];
  check(SignatureLooks.line(9,0,7,10f,.5f,l)&&l[3]>l[2]&&l[4]>.9f,"line at the start");
  float outer10=l[3];
  check(SignatureLooks.line(9,0,7,200f,.5f,l)&&l[3]>outer10&&l[4]<.5f,"line grows and fades");
  float outerSoft=0,outerSharp=0;
  SignatureLooks.line(9,2,7,200f,0f,l);outerSoft=l[3];
  SignatureLooks.line(9,2,7,200f,1f,l);outerSharp=l[3];
  check(outerSharp>outerSoft,"sharp hit has longer lines");
  check(!SignatureLooks.line(9,0,7,300f,.5f,l)&&!SignatureLooks.line(9,0,7,-5f,.5f,l),"lines gone after 0.3 s");
  for(int k=0;k<9;k++){SignatureLooks.line(1,k,9,100f,.5f,l);check(Math.abs(l[0]*l[0]+l[1]*l[1]-1f)<1e-4f,"unit direction");}
  // Gunshot star: opens fast, fades, gone at 0.17 s.
  check(SignatureLooks.starRadius(0f,1f)==0f&&SignatureLooks.starRadius(40f,1f)>0f&&SignatureLooks.starRadius(100f,1f)>=SignatureLooks.starRadius(40f,1f)&&SignatureLooks.starRadius(170f,1f)==0f,"star timing");
  check(SignatureLooks.starAlpha(0f)==1f&&SignatureLooks.starAlpha(85f)<1f&&SignatureLooks.starAlpha(170f)==0f,"star fades");
  check(SignatureLooks.starRadius(100f,1f)>SignatureLooks.starRadius(100f,0f),"stronger shot, bigger star");
  // Floor wave stays between -1 and 1 and moves with time.
  for(float x=0;x<=1f;x+=.05f)check(Math.abs(SignatureLooks.floorWave(x,123f))<=1f,"wave range");
  check(SignatureLooks.floorWave(.3f,0f)!=SignatureLooks.floorWave(.3f,200f),"wave moves");
  check(SignatureLooks.BASE_SHARE>.4f&&SignatureLooks.BASE_SHARE<.5f,"base share is about 45 percent");
  System.out.println("Sonapt signature look tests passed");
 }
}
