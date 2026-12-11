package com.app.sonapt;
/** Streaming DSP at 16 kHz, 20 ms frames. Labels are heuristic estimates. */
public final class Detector {
 /** Four profiles. The order here is the order of the tiles and of the notification buttons. */
 public enum Mode {
  ADAPTIVE,WUXIA_CINEMA,GAMING,MUSIC;
  /** Reads a saved name. Wuxia, Cinema and Bass, from before the profiles were merged, and the short-lived test names Blockbuster and Wuxiamatic, become Wuxia Cinema. Anything unknown becomes Wuxia Cinema too. */
  public static Mode parse(String name){
   if(name==null)return WUXIA_CINEMA;
   try{return valueOf(name);}catch(IllegalArgumentException e){return WUXIA_CINEMA;}
  }
 }
 public enum Kind { EXPLOSION, SHOT, SWISH, ENERGY, IMPACT, THUNDER, BASS }
 public record Hit(Kind kind,float strength) {}
 private double low,noise=.004,previous,prevSample,slow;
 private int frames,quiet=20,sustained;
 private long last=-10000;
 public float level;
 public Hit process(short[] pcm,int n,long now,int sensitivity,Mode mode) {
  if(n<=0||n>pcm.length)return null;
  double energy=0, bassEnergy=0, diffEnergy=0, peak=0;
  for(int i=0;i<n;i++){
   double x=pcm[i]/32768.0; low+=.065*(x-low);
   energy+=x*x; bassEnergy+=low*low;
   double d=x-prevSample; diffEnergy+=d*d;prevSample=x;peak=Math.max(peak,Math.abs(x));
  }
  double rms=Math.sqrt(energy/n), bass=bassEnergy/(energy+1e-9), high=diffEnergy/(energy+1e-9);
  double prior=previous;previous=rms;slow=.85*slow+.15*rms;
  level=(float)Math.min(1,rms*4);
  if(frames++<12){noise=Math.max(.002,.8*noise+.2*rms);return null;}
  double s=Math.max(0,Math.min(100,sensitivity))/100.0;
  double threshold=Math.max(.009+(.018*(1-s)),noise*(4.5-2.8*s));
  if(rms<threshold){quiet++;sustained=0;noise=Math.max(.002,.98*noise+.02*rms);return null;}
  boolean onset=rms>Math.max(prior*1.65,prior+.012)||quiet>=3;
  quiet=0;sustained++;noise=Math.max(.002,.999*noise+.001*Math.min(rms,noise*2));
  Kind kind=null;int gap=100;
  if(onset){
   if(bass>.42&&rms>.055){kind=Kind.EXPLOSION;gap=400;}
   else if(peak/(rms+1e-6)>3.5&&high>.45){kind=Kind.SHOT;gap=mode==Mode.GAMING?70:110;}
   else if(mode==Mode.WUXIA_CINEMA&&high>.65){kind=Kind.SWISH;gap=100;}
   else if(rms>.03){kind=Kind.IMPACT;gap=mode==Mode.GAMING?75:130;}
  }else if(mode==Mode.WUXIA_CINEMA&&sustained==12&&bass>.14){kind=Kind.ENERGY;gap=450;}
  else if(mode==Mode.WUXIA_CINEMA&&sustained==22&&bass>.5&&slow>.06){kind=Kind.THUNDER;gap=550;}
  else if(mode==Mode.ADAPTIVE&&bass>.35&&sustained%15==0){kind=Kind.BASS;gap=300;}
  if(kind==null||now-last<gap)return null;
  last=now;return new Hit(kind,(float)Math.max(.25,Math.min(1,rms*5)));
 }
}
