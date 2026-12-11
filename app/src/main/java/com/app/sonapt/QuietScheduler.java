package com.app.sonapt;
/** A slower hop only when a complete YAMNet window is already below its
 * existing silence cutoff. Any non-silent frame immediately restores normal work. */
public final class QuietScheduler {
 public static final float SILENCE_RMS=.0025f;
 public static final int QUIET_HOP_MS=400;
 private int elapsed;
 private boolean quiet;
 public boolean tick(int frameSamples,int normalHop,boolean complete,float windowRms,float frameRms,boolean enabled){
  elapsed=Math.min(16000,elapsed+frameSamples);
  if(!complete)return false;
  boolean next=enabled&&windowRms<SILENCE_RMS&&frameRms<SILENCE_RMS;
  boolean waking=quiet&&!next,entering=!quiet&&next;
  quiet=next;
  int hop=quiet?Math.max(normalHop,QUIET_HOP_MS*16):normalHop;
  if(waking||entering||elapsed>=hop){elapsed=0;return true;}
  return false;
 }
 public boolean quiet(){return quiet;}
}
