import com.app.sonapt.*;

/** The light that follows the sound: how long it lasts for a short hit, a long swell, an echo and a music bed. */
public final class SoundFollowTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}

 /** Feeds [ms] milliseconds of a constant [level] into the follower, one frame every 10 ms, starting at [from]. Returns the time after the last frame. */
 static long feed(SoundFollow f,long from,long ms,float level){
  long t=from;
  for(long k=0;k<ms/10;k++){t+=10;f.push(t,level);}
  return t;
 }

 /** Walks a track in 8 ms steps until it ends. Returns how long it lasted, or -1 when it never ended inside [limit] ms. */
 static long lastsMs(SoundFollow.Track tr,long limit){
  for(long age=0;age<=limit;age+=8){
   tr.at(age);
   if(tr.finished())return age;
  }
  return -1;
 }

 public static void main(String[] args){
  // Which effects follow the sound.
  check(SoundFollow.follows(Detector.Kind.SHOT)&&SoundFollow.follows(Detector.Kind.EXPLOSION)&&SoundFollow.follows(Detector.Kind.IMPACT)&&SoundFollow.follows(Detector.Kind.ENERGY),"hit, blast and energy effects follow the sound");
  check(!SoundFollow.follows(Detector.Kind.SWISH)&&!SoundFollow.follows(Detector.Kind.THUNDER)&&!SoundFollow.follows(Detector.Kind.BASS),"swish, thunder and bass keep their own shape");

  // A gunshot: 60 ms loud, then silence. The pulse is only decided 200 ms later, but the blink is still short.
  SoundFollow f=new SoundFollow();
  long t=feed(f,0,500,.02f);
  long onset=t;
  t=feed(f,t,60,.9f);
  t=feed(f,t,300,.02f);
  long shot=lastsMs(f.begin(onset,Detector.Kind.SHOT),3000);
  check(shot>=SoundFollow.MIN_MS,"a very short hit still blinks long enough to see, got "+shot);
  check(shot>0&&shot<=300,"a 60 ms gunshot gives a light of a few tenths of a second, got "+shot);

  // A blast that rings for 400 ms lights longer than a gunshot but not for the whole cap.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  t=feed(f,t,400,.8f);
  t=feed(f,t,600,.02f);
  long blast=lastsMs(f.begin(onset,Detector.Kind.EXPLOSION),5000);
  check(blast>shot,"a longer blast lights longer than a gunshot: "+blast+" against "+shot);
  check(blast>=400&&blast<=1100,"the blast light is about as long as the sound, got "+blast);

  // A swell that grows over 2 s and holds for 1 s gives a light of about 3 s.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  for(int k=0;k<200;k++){t+=10;f.push(t,.1f+.8f*k/200f);}
  t=feed(f,t,1000,.9f);
  t=feed(f,t,1500,.02f);
  long swell=lastsMs(f.begin(onset,Detector.Kind.ENERGY),7000);
  check(swell>=2500&&swell<=4200,"energy light follows a 3 s swell, got "+swell);

  // The light brightens as the swell builds.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  for(int k=0;k<200;k++){t+=10;f.push(t,.1f+.8f*k/200f);}
  t=feed(f,t,1000,.9f);
  SoundFollow.Track tr=f.begin(onset,Detector.Kind.ENERGY);
  float early=0,late=0;
  for(long age=0;age<=2900;age+=8){float b=tr.at(age);if(age==400)early=b;if(age==2800)late=b;}
  check(late>early+.2f,"the light grows with the sound: "+early+" then "+late);

  // A quiet echo after a hit does not hold the light.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  t=feed(f,t,80,.9f);
  t=feed(f,t,1500,.04f);
  long echo=lastsMs(f.begin(onset,Detector.Kind.EXPLOSION),5000);
  check(echo>0&&echo<=500,"an echo at a few percent does not keep the light on, got "+echo);

  // A music bed under a hit does not keep the light on either.
  f=new SoundFollow();
  t=feed(f,0,800,.20f);onset=t;
  t=feed(f,t,80,.9f);
  t=feed(f,t,1500,.20f);
  long bed=lastsMs(f.begin(onset,Detector.Kind.SHOT),3000);
  check(bed>0&&bed<=500,"a hit over a steady music bed ends with the hit, got "+bed);

  // A steady loud sound does not light the screen past its cap, and does light it for most of the cap.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  t=feed(f,t,2500,.9f);
  long cap=lastsMs(f.begin(onset,Detector.Kind.SHOT),3000);
  check(cap>=SoundFollow.capMs(Detector.Kind.SHOT)-16&&cap<=SoundFollow.capMs(Detector.Kind.SHOT)+16,"a steady sound lasts until the cap, got "+cap);

  // Brightness stays between 0 and 1 and the rise is quick for a hit.
  f=new SoundFollow();
  t=feed(f,0,500,.02f);onset=t;
  t=feed(f,t,200,1f);
  tr=f.begin(onset,Detector.Kind.IMPACT);
  float first=tr.at(8),later=tr.at(40);
  check(first>=0f&&first<=1f&&later>=0f&&later<=1f,"brightness stays within 0 and 1");
  check(later>=.9f,"a hit is at full light within about 40 ms, got "+later);

  // A track made before anything was recorded does not crash and ends.
  SoundFollow empty=new SoundFollow();
  long none=lastsMs(empty.begin(1000,Detector.Kind.SHOT),3000);
  check(none>=0,"a track with no recording still ends");

  // Old frames are overwritten without breaking a new track.
  f=new SoundFollow();
  t=feed(f,0,20000,.02f);onset=t;
  t=feed(f,t,100,.9f);
  t=feed(f,t,400,.02f);
  long wrapped=lastsMs(f.begin(onset,Detector.Kind.SHOT),3000);
  check(wrapped>0&&wrapped<=400,"the ring buffer keeps working after it has wrapped, got "+wrapped);

  System.out.println("Sound follow tests passed");
 }
}
