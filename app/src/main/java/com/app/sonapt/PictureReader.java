package com.app.sonapt;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import java.nio.ByteBuffer;

/**
 * Watches a tiny copy of the screen (about 96 pixels on the long side, up to 15 frames a second) and keeps only the colours in it.
 * It uses the screen capture permission that Sonapt already holds for internal audio. Pixels live in memory for the moment of one
 * frame. They are never saved and never sent anywhere. If the picture is protected, Android hands over a black frame and Sonapt
 * falls back to the effect colour. Nothing here tries to get around that protection.
 */
final class PictureReader {
 private static final int LONG_SIDE=96,MIN_INTERVAL_MS=66;
 private final Resources resources;
 private final MediaProjection projection;
 private final PictureColors.History history;
 private final HandlerThread thread=new HandlerThread("sonapt-picture");
 private Handler handler;
 private ImageReader reader;
 private VirtualDisplay display;
 private int[] pixels;
 private long lastFrame;
 private volatile boolean paused,failed,stopped;
 private volatile int frames;
 private volatile long analysisNanos;

 /** Keeps only the app resources, not the Context, because the service holds this object in a static field. */
 PictureReader(Context c,MediaProjection p,PictureColors.History h){resources=c.getResources();projection=p;history=h;}

 /** Starts the capture. Returns false if Android refuses. Call from any thread. */
 synchronized boolean start(){
  if(handler!=null)return !failed;
  thread.start();handler=new Handler(thread.getLooper());
  return build();
 }

 /** True after Android refused to create the small display. */
 boolean failed(){return failed;}

 /** Pauses or resumes the copy. While paused the display has no surface, so Android does no work for it. */
 synchronized void setActive(boolean on){
  if(stopped||failed||handler==null||paused==!on)return;
  paused=!on;
  if(!on)history.clear();
  try{if(display!=null)display.setSurface(on&&reader!=null?reader.getSurface():null);}catch(RuntimeException e){failed=true;}
 }

 /** Called when the screen turns, so the copy keeps the right shape. */
 void reshape(){Handler h=handler;if(h!=null&&!stopped)h.post(()->{synchronized(PictureReader.this){if(!stopped&&!failed)build();}});}

 private boolean build(){
  DisplayMetrics m=resources.getDisplayMetrics();
  if(m.widthPixels<=0||m.heightPixels<=0){failed=true;return false;}
  int w,h;
  if(m.widthPixels>=m.heightPixels){w=LONG_SIDE;h=Math.max(16,Math.round(LONG_SIDE*(float)m.heightPixels/m.widthPixels));}
  else{h=LONG_SIDE;w=Math.max(16,Math.round(LONG_SIDE*(float)m.widthPixels/m.heightPixels));}
  ImageReader old=reader;
  try{
   ImageReader next=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
   next.setOnImageAvailableListener(this::onImage,handler);
   if(display==null){
    display=projection.createVirtualDisplay("sonapt-picture",w,h,m.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,paused?null:next.getSurface(),null,handler);
    if(display==null){next.close();failed=true;return false;}
   }else{
    display.resize(w,h,m.densityDpi);
    display.setSurface(paused?null:next.getSurface());
   }
   reader=next;pixels=null;
   if(old!=null)old.close();
   return true;
  }catch(RuntimeException e){
   // Android 14 and later allows one display for each capture permission, and it can refuse for other reasons too.
   failed=true;history.clear();
   return false;
  }
 }

 private void onImage(ImageReader source){
  Image image=null;
  try{
   image=source.acquireLatestImage();
   if(image==null)return;
   long now=SystemClock.uptimeMillis();
   if(paused||now-lastFrame<MIN_INTERVAL_MS)return;
   lastFrame=now;
   long begin=System.nanoTime();
   Image.Plane plane=image.getPlanes()[0];
   ByteBuffer buffer=plane.getBuffer();
   int rowStride=plane.getRowStride(),pixelStride=plane.getPixelStride(),w=image.getWidth(),h=image.getHeight();
   if(pixels==null||pixels.length!=w*h)pixels=new int[w*h];
   for(int y=0;y<h;y++){
    int offset=y*rowStride;
    for(int x=0;x<w;x++){
     pixels[y*w+x]=0xff000000|((buffer.get(offset)&255)<<16)|((buffer.get(offset+1)&255)<<8)|(buffer.get(offset+2)&255);
     offset+=pixelStride;
    }
   }
   history.add(now,PictureColors.analyse(pixels,w,h));
   analysisNanos+=System.nanoTime()-begin;frames++;
  }catch(RuntimeException ignored){
  }finally{
   if(image!=null)image.close();
  }
 }

 /** One line for the benchmark report. */
 String report(){
  int n=frames;
  return n==0?"Picture colour: no frames read":String.format(java.util.Locale.ROOT,"Picture colour: %d frames, %.2f ms average to read and analyse each",n,analysisNanos/1e6/n);
 }

 /** Stops the capture and frees everything. */
 synchronized void stop(){
  if(stopped)return;
  stopped=true;paused=true;
  try{if(display!=null)display.release();}catch(RuntimeException ignored){}
  display=null;
  try{if(reader!=null)reader.close();}catch(RuntimeException ignored){}
  reader=null;
  if(handler!=null)thread.quitSafely();
  history.clear();
 }
}
