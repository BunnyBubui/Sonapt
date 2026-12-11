import com.app.sonapt.*;
/** Stereo scenes made of numbers: a music bed in the middle with a hit on one side, a hit with nothing else, and quiet or missing sound. */
public class SoundDirectionTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 /** Pushes [frames] frames of 10 ms starting at [from]. Amplitudes are RMS values per channel. */
 static void play(SoundDirection d,long from,int frames,double left,double right){
  for(int i=0;i<frames;i++)d.push(from+i*10L,(float)(left*left),(float)(right*right));
 }
 public static void main(String[] a){
  SoundDirection d=new SoundDirection();
  check(Float.isNaN(d.pan(1000)),"no history, no direction");
  // Silence with a hit only on the right.
  play(d,0,20,.001,.001);play(d,200,8,.001,.2);play(d,280,20,.001,.001);
  float p=d.pan(200);check(p>.95f,"a hit only on the right reads as right, got "+p);
  d=new SoundDirection();play(d,0,20,.001,.001);play(d,200,8,.3,.002);play(d,280,20,.001,.001);
  p=d.pan(200);check(p<-.95f,"a hit only on the left reads as left, got "+p);
  d=new SoundDirection();play(d,0,40,.05,.05);play(d,400,8,.3,.3);play(d,480,10,.05,.05);
  p=d.pan(400);check(Math.abs(p)<.05f,"a hit in the middle reads as centred, got "+p);
  // A loud middle bed with a hit on the left: the bed is taken away, so the side still shows.
  d=new SoundDirection();play(d,0,30,.1,.1);
  for(int i=0;i<8;i++)d.push(300+i*10L,(float)(Math.pow(.1+.25,2)),(float)(Math.pow(.1+.03,2)));
  play(d,380,10,.1,.1);
  p=d.pan(300);check(p<-.5f,"a hit on the left over a music bed reads as left, got "+p);
  // The same scene without taking the bed away would only lean slightly, which is why it is removed.
  float plain=(float)((Math.sqrt(8*Math.pow(.13,2))-Math.sqrt(8*Math.pow(.35,2)))/(Math.sqrt(8*Math.pow(.13,2))+Math.sqrt(8*Math.pow(.35,2))));
  check(Math.abs(plain)<Math.abs(p),"removing the bed shows more direction than the raw mix");
  // A hit later than the history, or one that is too faint, has no direction.
  d=new SoundDirection();play(d,0,20,.002,.001);
  check(Float.isNaN(d.pan(100)),"a faint sound has no direction");
  check(Float.isNaN(d.pan(100000)),"a time with no frames has no direction");
  // Old frames are overwritten, and a hit still on record reads right after the buffer wraps.
  d=new SoundDirection();play(d,0,400,.001,.001);play(d,4000,8,.001,.25);
  p=d.pan(4000);check(p>.9f,"the history wraps without breaking, got "+p);
  System.out.println("Sonapt sound direction tests passed");
 }
}
