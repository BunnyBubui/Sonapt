package th.ogay.sonapt;

/**
 * Keeps the glow from flashing more than three times in any one second, which is the usual limit for avoiding trouble for people who are
 * sensitive to flashing light. A flash that would be the fourth is skipped. The haptic pulse for it still plays.
 * Plain Java. Safe to call from several threads.
 */
public final class FlashLimiter {
 public static final int MAX_PER_SECOND=3;
 private final long[] starts=new long[MAX_PER_SECOND];
 private int count,oldest;

 /** Asks to start a flash at time [now] in milliseconds. Returns true and remembers it when allowed. */
 public synchronized boolean allow(long now){
  if(count==MAX_PER_SECOND){
   if(now-starts[oldest]<1000)return false;
   starts[oldest]=now;oldest=(oldest+1)%MAX_PER_SECOND;
   return true;
  }
  starts[(oldest+count)%MAX_PER_SECOND]=now;count++;
  return true;
 }

 public synchronized void reset(){count=0;oldest=0;}
}
