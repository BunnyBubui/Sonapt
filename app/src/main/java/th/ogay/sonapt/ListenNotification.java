package th.ogay.sonapt;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.Locale;

/**
 * The notification shown while Sonapt listens.
 * On Android 16 and later it asks to be a Live Update: the status bar shows a chip with the mode, and the
 * shade offers a button for the next mode. A Live Update may not use custom views, so everywhere else
 * (and when the user turns Live alert off) the shade gets a row of five mode buttons instead.
 */
final class ListenNotification {
 static final String CHANNEL="sonapt";
 /** The order of the five modes in the notification. */
 static final Detector.Mode[] ORDER={Detector.Mode.ADAPTIVE,Detector.Mode.CINEMA,Detector.Mode.WUXIA,Detector.Mode.GAMING,Detector.Mode.BASS};
 private static final int ACCENT=0xff1AAFC9,PULSE=0xffFF6F61;
 private static final int[] TILE={R.id.nm_t0,R.id.nm_t1,R.id.nm_t2,R.id.nm_t3,R.id.nm_t4},ICON={R.id.nm_i0,R.id.nm_i1,R.id.nm_i2,R.id.nm_i3,R.id.nm_i4},LABEL={R.id.nm_l0,R.id.nm_l1,R.id.nm_l2,R.id.nm_l3,R.id.nm_l4};
 private static final int[] ICON_ON={R.drawable.ic_nm_adaptive_on,R.drawable.ic_nm_cinema_on,R.drawable.ic_nm_wuxia_on,R.drawable.ic_nm_gaming_on,R.drawable.ic_nm_bass_on};
 private static final int[] ICON_OFF={R.drawable.ic_nm_adaptive_off,R.drawable.ic_nm_cinema_off,R.drawable.ic_nm_wuxia_off,R.drawable.ic_nm_gaming_off,R.drawable.ic_nm_bass_off};
 private ListenNotification(){}

 /** True when the notification is built as a Live Update. Needs Android 16 and the user's Live alert switch. */
 static boolean live(SharedPreferences p){return Build.VERSION.SDK_INT>=36&&p.getBoolean("live_alert",true);}

 static Detector.Mode parse(String name){try{return Detector.Mode.valueOf(name);}catch(Exception e){return Detector.Mode.WUXIA;}}
 static String title(Detector.Mode m){switch(m){case CINEMA:return "Cinema";case WUXIA:return "Wuxia";case GAMING:return "Gaming";case BASS:return "Bass";default:return "Adaptive";}}
 /** Chip text. The status bar shows the whole text only when it is under seven characters. */
 static String chip(Detector.Mode m){return m==Detector.Mode.ADAPTIVE?"Auto":title(m);}
 private static int index(Detector.Mode m){for(int i=0;i<ORDER.length;i++)if(ORDER[i]==m)return i;return 0;}
 static Detector.Mode after(Detector.Mode m){return ORDER[(index(m)+1)%ORDER.length];}

 private static PendingIntent service(Context c,int code,Intent i){return PendingIntent.getService(c,code,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}

 /** Builds the notification. [flash] is a short effect name for the chip, or null for the plain mode text. */
 static Notification build(Context c,boolean internal,String flash){
  SharedPreferences p=c.getSharedPreferences("settings",Context.MODE_PRIVATE);
  Detector.Mode mode=parse(p.getString("mode","WUXIA"));
  String source=internal?"Internal audio":"Microphone";
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent stop=service(c,1,new Intent(c,CaptureService.class).setAction(CaptureService.STOP));
  Notification.Builder b=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_stat_sonapt).setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setCategory(Notification.CATEGORY_SERVICE);
  if(live(p)){
   Detector.Mode next=after(mode);
   String response=LabConfig.Response.parse(p.getString("response","BALANCED")).title;
   PendingIntent cycle=service(c,2,new Intent(c,CaptureService.class).setAction(CaptureService.NEXT));
   b.setColor(flash!=null?PULSE:ACCENT).setContentTitle(title(mode)).setContentText(source+", "+response+" response").setSubText("Listening")
    .addAction(new Notification.Action.Builder(null,"Switch to "+title(next),cycle).build())
    .addAction(new Notification.Action.Builder(null,"Stop",stop).build());
   promote(b,flash!=null?flash:chip(mode));
  }else{
   b.setColor(ACCENT).setContentTitle("Sonapt is listening").setContentText(title(mode)+" mode, "+source.toLowerCase(Locale.ROOT))
    .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomBigContentView(tiles(c,mode,source))
    .addAction(new Notification.Action.Builder(null,"Open",open).build())
    .addAction(new Notification.Action.Builder(null,"Stop listening",stop).build());
  }
  return b.build();
 }

 /** The row of five mode buttons for the expanded notification. The chosen mode is filled. */
 private static RemoteViews tiles(Context c,Detector.Mode mode,String source){
  RemoteViews rv=new RemoteViews(c.getPackageName(),R.layout.notif_modes);
  rv.setTextViewText(R.id.nm_line,title(mode)+" mode, "+source.toLowerCase(Locale.ROOT));
  for(int i=0;i<ORDER.length;i++){
   boolean on=ORDER[i]==mode;
   rv.setTextViewText(LABEL[i],title(ORDER[i]));
   rv.setImageViewResource(ICON[i],on?ICON_ON[i]:ICON_OFF[i]);
   rv.setInt(TILE[i],"setBackgroundResource",on?R.drawable.notif_tile_on:R.drawable.notif_tile_off);
   if(on)rv.setTextColor(LABEL[i],0xff3CD9F0);
   rv.setContentDescription(TILE[i],title(ORDER[i])+(on?", selected":""));
   rv.setOnClickPendingIntent(TILE[i],service(c,20+i,new Intent(c,CaptureService.class).setAction(CaptureService.MODE).putExtra("mode",ORDER[i].name())));
  }
  return rv;
 }

 /**
  * Asks Android to treat this as a Live Update and sets the chip text. The calls need SDK 36, which the build does not compile against,
  * so they go through reflection. If a method is missing the same request is written as its extra instead.
  */
 private static void promote(Notification.Builder b,String chip){
  try{Notification.Builder.class.getMethod("setRequestPromotedOngoing",boolean.class).invoke(b,true);}
  catch(Exception e){Bundle x=new Bundle();x.putBoolean("android.requestPromotedOngoing",true);b.addExtras(x);}
  try{Notification.Builder.class.getMethod("setShortCriticalText",String.class).invoke(b,chip);}
  catch(Exception e){Bundle x=new Bundle();x.putString("android.shortCriticalText",chip);b.addExtras(x);}
 }
}
