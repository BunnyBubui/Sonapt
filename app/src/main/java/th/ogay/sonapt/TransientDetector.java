package th.ogay.sonapt;
/** Allocation-free analysis on 160 samples (10 ms) at 16 kHz. An onset is a
 * candidate, not permission to vibrate. Strength represents acoustic energy.
 * Two paths find candidates. The loudness path watches the whole sound and fits a hit in a quiet scene.
 * The band path watches the low band and the high band against their own recent averages, because a hit
 * inside a loud score barely changes the total loudness but lifts both bands at once. */
public final class TransientDetector {
 public record Onset(long time,float strength,float bass,float roughness,float crest,boolean strong){}
 private static final double LOW_A=.07,HIGH_A=.37,LOW_FLOOR=.003,HIGH_FLOOR=.002;
 /** A sharp frame this many times louder than the scene around it counts as a strong hit, whatever the scene level is (about 8 dB). */
 static final double STRONG_JUMP=2.6;
 private double low,prev,floor=.004,avg=.004,lastRms,previousFlux;
 private double b1,b2,hp,meanLow=.003,meanHigh=.002,lowBefore1,lowBefore2,highBefore1,highBefore2,bed=.004;
 private int frames,lowAge=99,highAge=99;
 private long last=-10000,lastBand=-10000,lastLoud=-10000;
 private boolean lastLoudStrong;
 public float level;
 public Onset process(short[] pcm,long now,int sensitivity){
  if(pcm.length!=160)throw new IllegalArgumentException("160 samples required");
  double energy=0,lowEnergy=0,diffEnergy=0,peak=0,bandLow=0,bandHigh=0;
  for(short sample:pcm){
   double x=sample/32768.0;low+=.095*(x-low);
   b1+=LOW_A*(x-b1);b2+=LOW_A*(b1-b2);hp+=HIGH_A*(x-hp);
   double d=x-prev;prev=x;
   energy+=x*x;lowEnergy+=low*low;diffEnergy+=d*d;peak=Math.max(peak,Math.abs(x));
   bandLow+=b2*b2;double h=x-hp;bandHigh+=h*h;
  }
  double rms=Math.sqrt(energy/160),bass=lowEnergy/(energy+1e-9),rough=diffEnergy/(energy+1e-9),crest=peak/(rms+1e-8);
  double lowBand=Math.sqrt(bandLow/160),highBand=Math.sqrt(bandHigh/160);
  double prior=lastRms,background=avg,flux=Math.abs(rough-previousFlux);
  lastRms=rms;previousFlux=rough;avg=.90*avg+.10*rms;
  floor=.99*floor+.01*Math.min(rms,floor*2+.001);
  level=(float)Math.min(1,rms*4);
  double sens=Math.max(0,Math.min(100,sensitivity))/100.0;
  // The band path. Each band is compared with its own slow average, which a hit cannot pull up quickly.
  double needLow=2.2-.9*sens,needHigh=3.5-.9*sens;
  double jumpLow=lowBand/Math.max(meanLow,LOW_FLOOR),jumpHigh=highBand/Math.max(meanHigh,HIGH_FLOOR);
  boolean lowUp=lowBand>.0035&&jumpLow>=needLow&&lowBand>Math.min(lowBefore1,lowBefore2)*1.3+.0015;
  boolean highUp=highBand>.0025&&jumpHigh>=needHigh&&highBand>Math.min(highBefore1,highBefore2)*1.3+.0012;
  // How far this frame stands above the scene. The scene level is a slow average that a hit cannot pull up quickly.
  double jumpAll=rms/Math.max(bed,.004);
  bed+=(Math.min(rms,bed*1.6+.002)-bed)*(frames<12?.3:.03);
  lowAge=lowUp?0:Math.min(99,lowAge+1);highAge=highUp?0:Math.min(99,highAge+1);
  double rate=frames<12?.3:.03;
  meanLow+=(Math.min(lowBand,meanLow*1.6+.001)-meanLow)*rate;meanHigh+=(Math.min(highBand,meanHigh*1.6+.001)-meanHigh)*rate;
  lowBefore2=lowBefore1;lowBefore1=lowBand;highBefore2=highBefore1;highBefore1=highBand;
  if(frames++<12)return null;
  double threshold=Math.max(.017+.022*(1-sens),floor*3.0);
  boolean rise=rms>Math.max(prior*1.65,prior+.013)&&rms>background*1.45;
  boolean texture=(crest>2.1&&rough>.12)||(bass>.30&&rough>.025&&crest>1.6)||(rough>.65&&flux>.25);
  if(rise&&texture&&rms>=threshold&&now-last>=45){
   last=now;lastLoud=now;
   boolean strong=(rms>threshold*1.7&&(crest>2.8||rough>.65||(bass>.30&&crest>2.0)))||(jumpAll>=STRONG_JUMP&&crest>2.2);
   lastLoudStrong=strong;
   float strength=(float)Math.max(.30,Math.min(1,Math.sqrt(Math.max(rms,peak*.32)*3.0)));
   return new Onset(now,strength,(float)bass,(float)rough,(float)crest,strong);
  }
  // A hit that lifts the low band and the high band together. A loud first report from the loudness path is not repeated.
  if(lowAge<=3&&highAge<=3&&crest>2.1&&rms>.02&&now-lastBand>=45&&!(now-lastLoud<60&&lastLoudStrong)){
   lastBand=now;
   boolean strong=(jumpLow>=needLow*1.5&&jumpHigh>=needHigh*1.5&&crest>2.2)||(jumpAll>=STRONG_JUMP&&crest>2.2);
   float strength=(float)Math.max(.30,Math.min(1,Math.sqrt(Math.max(rms,peak*.32)*3.0)));
   return new Onset(now,strength,(float)bass,(float)rough,(float)crest,strong);
  }
  return null;
 }
}
