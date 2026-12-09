package th.ogay.sonapt;
/** Allocation-free analysis on 160 samples (10 ms) at 16 kHz. An onset is a
 * candidate, not permission to vibrate. Strength represents acoustic energy. */
public final class TransientDetector {
 public record Onset(long time,float strength,float bass,float roughness,float crest,boolean strong){}
 private double low,prev,floor=.004,avg=.004,lastRms,previousFlux;
 private int frames; private long last=-10000;
 public float level;
 public Onset process(short[] pcm,long now,int sensitivity){
  if(pcm.length!=160)throw new IllegalArgumentException("160 samples required");
  double energy=0,lowEnergy=0,diffEnergy=0,peak=0;
  for(short sample:pcm){
   double x=sample/32768.0;low+=.095*(x-low);
   double d=x-prev;prev=x;
   energy+=x*x;lowEnergy+=low*low;diffEnergy+=d*d;peak=Math.max(peak,Math.abs(x));
  }
  double rms=Math.sqrt(energy/160),bass=lowEnergy/(energy+1e-9),rough=diffEnergy/(energy+1e-9),crest=peak/(rms+1e-8);
  double prior=lastRms,background=avg,flux=Math.abs(rough-previousFlux);
  lastRms=rms;previousFlux=rough;avg=.90*avg+.10*rms;
  floor=.99*floor+.01*Math.min(rms,floor*2+.001);
  level=(float)Math.min(1,rms*4);
  if(frames++<12)return null;
  double sens=Math.max(0,Math.min(100,sensitivity))/100.0;
  double threshold=Math.max(.017+.022*(1-sens),floor*3.0);
  boolean rise=rms>Math.max(prior*1.65,prior+.013)&&rms>background*1.45;
  boolean texture=(crest>2.1&&rough>.12)||(bass>.30&&rough>.025&&crest>1.6)||(rough>.65&&flux>.25);
  if(!rise||!texture||rms<threshold||now-last<45)return null;
  last=now;
  boolean strong=rms>threshold*1.7&&(crest>2.8||rough>.65||(bass>.30&&crest>2.0));
  float strength=(float)Math.max(.30,Math.min(1,Math.sqrt(Math.max(rms,peak*.32)*3.0)));
  return new Onset(now,strength,(float)bass,(float)rough,(float)crest,strong);
 }
}
