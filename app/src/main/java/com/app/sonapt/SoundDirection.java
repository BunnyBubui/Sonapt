package com.app.sonapt;

/**
 * Tells whether a hit came from the left or the right side of a stereo sound.
 * The audio thread writes how much energy each channel had in every 10 ms frame. [pan] then compares the two channels over the 80 ms that start at the hit.
 * The sound that was already playing in the 100 ms before the hit is taken away first, so a loud music bed in the middle does not hide a gunshot on one side.
 * Plain Java. One writer thread, any number of reader threads.
 */
public final class SoundDirection {
 public static final int FRAME_MS=10,CAPACITY=128;
 /** Frames counted from the hit: its own frame is one frame before the hit and seven after it. */
 static final int AFTER_FRAMES=7,BEFORE_FRAMES=10;
 /** A hit quieter than this (the square root of the summed channel energy) is too faint to place. */
 static final double MIN_AMPLITUDE=.02;
 /** If taking the earlier sound away leaves less than this share of the energy, the earlier sound is not removed. */
 static final double MIN_NEW_SHARE=.25;

 private final float[] left=new float[CAPACITY],right=new float[CAPACITY];
 private final long[] stamp=new long[CAPACITY];
 private volatile long written;

 /** Stores one frame. [leftEnergy] and [rightEnergy] are the mean of the squared samples of each channel, with samples scaled to -1 to 1. */
 public void push(long now,float leftEnergy,float rightEnergy){
  int i=(int)(written%CAPACITY);
  left[i]=leftEnergy;right[i]=rightEnergy;stamp[i]=now;
  written++;
 }

 /**
  * Where the hit that started at [onsetMs] came from: -1 is fully left, 0 is the middle, +1 is fully right.
  * Returns NaN when the direction cannot be told: there is no stereo history for that moment, or the sound is too faint.
  * [onsetMs] is on the same clock as the times given to [push].
  */
 public float pan(long onsetMs){
  long w=written;
  if(w==0)return Float.NaN;
  double winL=0,winR=0,preL=0,preR=0;int nWin=0,nPre=0;
  for(long k=Math.max(0,w-CAPACITY);k<w;k++){
   int i=(int)(k%CAPACITY);long t=stamp[i];
   if(t>=onsetMs-FRAME_MS&&t<onsetMs+AFTER_FRAMES*FRAME_MS){winL+=left[i];winR+=right[i];nWin++;}
   else if(t>=onsetMs-(BEFORE_FRAMES+1)*FRAME_MS&&t<onsetMs-FRAME_MS){preL+=left[i];preR+=right[i];nPre++;}
  }
  if(nWin<3)return Float.NaN;
  double hitL=winL,hitR=winR;
  if(nPre>0){
   double newL=Math.max(0,winL-preL/nPre*nWin),newR=Math.max(0,winR-preR/nPre*nWin);
   if(newL+newR>=MIN_NEW_SHARE*(winL+winR)){hitL=newL;hitR=newR;}
  }
  double a=Math.sqrt(hitL),b=Math.sqrt(hitR);
  if(a+b<MIN_AMPLITUDE)return Float.NaN;
  return (float)((b-a)/(a+b));
 }
}
