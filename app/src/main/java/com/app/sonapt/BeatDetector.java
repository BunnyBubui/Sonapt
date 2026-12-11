package com.app.sonapt;

/**
 * Finds the kick drum and the bass hits of a song for Music mode. It listens only to the low sounds (below about 120 Hz), because in a loud
 * mix the kick barely changes the loudness of the whole sound, but it clearly lifts the low band. An onset is reported when the low band jumps
 * well above its own recent average and is still rising, with at least 120 ms between two reports. A steady bass note gives one report at its
 * start and none while it holds. Allocation free, works on 160 samples (10 ms) at 16 kHz like TransientDetector.
 */
public final class BeatDetector {
 /** Coefficient of each of two one-pole low-pass filters. Together they pass sounds below about 120 Hz. */
 private static final double A=.07;
 /** The quietest low-band level (as a fraction of full scale) that can count as a beat. It keeps room noise from triggering. */
 static final double FLOOR=.004;
 static final long REFRACTORY_MS=120;
 private double l1,l2,prev1,prev2,avg;
 private int frames;
 private long last=-10000;

 /** The jump over the recent low-band average that a beat needs. A higher sensitivity (0 to 100) asks for less. */
 static double jump(int sensitivity){return 2.2-.9*Math.max(0,Math.min(100,sensitivity))/100.0;}

 /** Returns the beat found in this frame, or null. The onset is marked strong, with a bass share of at least 0.6, so the engine plays it as bass. */
 public TransientDetector.Onset process(short[] pcm,long now,int sensitivity){
  if(pcm.length!=160)throw new IllegalArgumentException("160 samples required");
  double energy=0,lowEnergy=0,peak=0;
  for(short sample:pcm){
   double x=sample/32768.0;
   l1+=A*(x-l1);l2+=A*(l1-l2);
   energy+=x*x;lowEnergy+=l2*l2;peak=Math.max(peak,Math.abs(x));
  }
  double rms=Math.sqrt(energy/160),low=Math.sqrt(lowEnergy/160);
  double before=Math.min(prev1,prev2),mean=avg;
  prev2=prev1;prev1=low;
  avg+=(low-avg)*.03;
  if(frames++<20)return null;
  double need=jump(sensitivity);
  boolean beat=low>FLOOR&&low>mean*need&&low>before*1.25+.002&&now-last>=REFRACTORY_MS;
  if(!beat)return null;
  last=now;
  double excess=low/Math.max(mean,FLOOR);
  float strength=(float)Math.max(.30,Math.min(1,.5*Math.sqrt(Math.min(1,low*3))+.5*Math.min(1,(excess-1)/3)));
  float share=(float)Math.min(1,Math.max(.60,1.5*lowEnergy/(energy+1e-9)));
  return new TransientDetector.Onset(now,strength,share,.2f,(float)(peak/(rms+1e-8)),true);
 }
}
