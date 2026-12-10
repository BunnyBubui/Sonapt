package th.ogay.sonapt;

/** Session-local bounded histograms. All timestamps are software durations. */
public final class PerfStats {
 private static final int BUCKET=5,LAST=200;
 private final long[] ai=new long[LAST+1],dispatch=new long[LAST+1],impact=new long[LAST+1];
 private long aiCount,aiSum,dispatchCount,dispatchSum,impactCount,impactSum,silent,windowDrops,impactDrops,pulseDrops;
 public record Snapshot(long aiCount,double aiMean,long aiP95,long dispatchCount,double dispatchMean,long dispatchP95,long impactCount,double impactMean,long impactP95,long silent,long windowDrops,long impactDrops,long pulseDrops){}
 private static void put(long[] h,long ms){h[(int)Math.min(LAST,Math.max(0,ms)/BUCKET)]++;}
 private static long p95(long[] h,long count){
  if(count==0)return -1;
  long goal=(long)Math.ceil(count*.95),n=0;
  for(int i=0;i<h.length;i++){n+=h[i];if(n>=goal)return i==LAST?1000:(i+1)*BUCKET;}
  return -1;
 }
 public synchronized void ai(long ms){aiCount++;aiSum+=Math.max(0,ms);put(ai,ms);}
 public synchronized void impact(long ms){impactCount++;impactSum+=Math.max(0,ms);put(impact,ms);}
 public synchronized void dispatch(long ms){dispatchCount++;dispatchSum+=Math.max(0,ms);put(dispatch,ms);}
 public synchronized void silent(){silent++;}
 public synchronized void windowDrop(){windowDrops++;}
 public synchronized void impactDrop(){impactDrops++;}
 public synchronized void pulseDrop(){pulseDrops++;}
 private static double mean(long n,long s){return n==0?-1:(double)s/n;}
 public synchronized Snapshot snapshot(){return new Snapshot(aiCount,mean(aiCount,aiSum),p95(ai,aiCount),dispatchCount,mean(dispatchCount,dispatchSum),p95(dispatch,dispatchCount),impactCount,mean(impactCount,impactSum),p95(impact,impactCount),silent,windowDrops,impactDrops,pulseDrops);}
}
