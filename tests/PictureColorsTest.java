import th.ogay.sonapt.FlashLimiter;
import th.ogay.sonapt.PictureColors;
import th.ogay.sonapt.PictureColors.Scene;
public class PictureColorsTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static int rgb(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
 static int[] fill(int w,int h,int c){int[] p=new int[w*h];java.util.Arrays.fill(p,c);return p;}
 static void rect(int[] p,int w,int x0,int y0,int x1,int y1,int c){for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++)p[y*w+x]=c;}
 static int red(int c){return (c>>16)&255;}static int green(int c){return (c>>8)&255;}static int blue(int c){return c&255;}
 public static void main(String[] args){
  int w=96,h=54;
  // A black frame, as protected video arrives, carries no colour.
  Scene black=PictureColors.analyse(fill(w,h,rgb(0,0,0)),w,h);
  check(!black.readable(),"black frame is not readable");
  check(!PictureColors.analyse(fill(w,h,rgb(6,5,7)),w,h).readable(),"almost black is not readable either");
  check(!PictureColors.analyse(null,w,h).readable()&&!PictureColors.analyse(new int[4],w,h).readable(),"bad input is not readable");
  // A dark picture with an orange blast at the right of the middle.
  int[] blast=fill(w,h,rgb(8,10,30));
  rect(blast,w,60,16,80,36,rgb(255,150,40));
  Scene s=PictureColors.analyse(blast,w,h);
  check(s.readable(),"blast frame is readable");
  check(s.spotX()>.62f&&s.spotX()<.88f&&s.spotY()>.28f&&s.spotY()<.68f,"bright spot found where the blast is: "+s.spotX()+","+s.spotY());
  check(red(s.spot())>200&&red(s.spot())>blue(s.spot())+80,"spot colour is orange");
  // Sides of that frame are dark, so they carry no colour and the glow will use the effect colour there.
  check(s.sides()[PictureColors.TOP]==0&&s.sides()[PictureColors.LEFT]==0,"dark sides carry no colour");
  // A blue sky above a dark ground: the top side is blue, the bottom has nothing.
  int[] sky=fill(w,h,rgb(6,6,8));
  rect(sky,w,0,0,w,27,rgb(70,110,230));
  s=PictureColors.analyse(sky,w,h);
  int top=s.sides()[PictureColors.TOP];
  check(top!=0&&blue(top)>red(top)+60,"top zone is blue");
  check(s.sides()[PictureColors.BOTTOM]==0,"dark bottom zone has no colour");
  // A flash wins over the background around it: a few white pixels in a dark zone still pull the colour up.
  int[] flash=fill(w,h,rgb(20,20,60));
  rect(flash,w,30,6,60,10,rgb(255,255,255));
  s=PictureColors.analyse(flash,w,h);
  check(s.sides()[PictureColors.TOP]!=0&&red(s.sides()[PictureColors.TOP])>200,"a flash in the top zone makes it light");
  // Left and right zones start at the edge of the 16:9 picture on a wide frame, not at the dark bars.
  int ww=128,hh=54;
  int[] wide=fill(ww,hh,rgb(0,0,0));
  int bars=Math.round((ww-hh*16f/9f)/2f);
  rect(wide,ww,bars,0,ww-bars,hh,rgb(220,60,40));
  s=PictureColors.analyse(wide,ww,hh);
  check(s.sides()[PictureColors.LEFT]!=0&&red(s.sides()[PictureColors.LEFT])>blue(s.sides()[PictureColors.LEFT])+60,"left zone reads the picture, not the bar");
  check(s.sides()[PictureColors.RIGHT]!=0,"right zone reads the picture");
  // Lifting: grey becomes soft white, a dull colour becomes bright.
  int grey=PictureColors.analyse(fill(w,h,rgb(90,90,90)),w,h).centre();
  check(red(grey)>230&&green(grey)>230&&blue(grey)>230,"grey becomes soft white");
  int dull=PictureColors.analyse(fill(w,h,rgb(60,20,20)),w,h).centre();
  check(red(dull)>=215&&red(dull)>green(dull)+80,"dull red is lifted to a bright red");
  check(blue(PictureColors.lighten(rgb(10,10,200),.5f))>220,"lighten moves towards white");
  // History: the brightest recent colour wins, old frames are dropped.
  PictureColors.History hist=new PictureColors.History();
  check(!hist.readable(1000,1500)&&!hist.recent(1000,250).readable(),"empty history");
  Scene dim=new Scene(new int[]{rgb(120,60,60),0,0,0},rgb(100,50,50),rgb(100,50,50),.2f,.3f,true);
  Scene bright=new Scene(new int[]{rgb(255,200,80),0,0,0},rgb(255,200,80),rgb(255,230,120),.7f,.5f,true);
  hist.add(1000,bright);hist.add(1100,dim);
  Scene r=hist.recent(1150,250);
  check(r.readable()&&red(r.sides()[PictureColors.TOP])==255&&r.spotX()==.7f,"brightest recent frame wins");
  check(!hist.recent(1500,250).readable(),"old frames are not used");
  check(hist.readable(1500,1500)&&!hist.readable(3000,1500),"readable window");
  hist.add(1600,PictureColors.NONE);
  check(!hist.recent(1650,250).readable(),"a black frame does not make the colour readable");
  hist.clear();check(!hist.readable(1600,5000),"clear forgets");
  // Flash limit: three flashes a second, the fourth is skipped, and the count recovers.
  FlashLimiter lim=new FlashLimiter();
  check(lim.allow(0)&&lim.allow(100)&&lim.allow(200),"three flashes pass");
  check(!lim.allow(300)&&!lim.allow(900),"the fourth in a second is skipped");
  check(lim.allow(1000),"a slot frees one second after the first flash");
  check(!lim.allow(1050),"and then the limit holds again");
  check(lim.allow(1100)&&lim.allow(2300)&&lim.allow(2400)&&lim.allow(2500),"slow flashes always pass");
  System.out.println("Sonapt picture colour tests passed");
 }
}
