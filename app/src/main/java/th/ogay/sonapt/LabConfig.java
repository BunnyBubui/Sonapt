package th.ogay.sonapt;

/** Immutable user tuning snapshot; all percentages clamped. Balanced + 50 is v0.6 behavior. */
public record LabConfig(Response response,int impact,int bass,int sharpness,int range,int decay,int transientSensitivity,boolean speechFilter,boolean musicFilter) {
 public enum Response {
  PRECISION("Precision",140,220,260,.10f,.60f,false),
  BALANCED("Balanced",100,300,260,0f,.45f,true),
  IMMERSIVE("Immersive",100,300,260,-.06f,.40f,true),
  ULTRA_FAST("Ultra Fast",80,220,180,-.03f,.42f,true);
  public final String title;
  public final int hopMs,contextMs,pendingMs;
  public final float thresholdOffset,fastScore;
  public final boolean fast;
  Response(String title,int hop,int context,int pending,float offset,float score,boolean fast){this.title=title;hopMs=hop;contextMs=context;pendingMs=pending;thresholdOffset=offset;fastScore=score;this.fast=fast;}
  public static Response parse(String name){try{return valueOf(name);}catch(Exception e){return BALANCED;}}
 }
 public static final LabConfig DEFAULT=new LabConfig(Response.BALANCED,50,50,50,50,50,50,true,true);
 public LabConfig {
  if(response==null)response=Response.BALANCED;
  impact=clamp(impact);bass=clamp(bass);sharpness=clamp(sharpness);range=clamp(range);decay=clamp(decay);transientSensitivity=clamp(transientSensitivity);
 }
 public static int clamp(int n){return Math.max(0,Math.min(100,n));}
 public int dspSensitivity(int current){return clamp(current+(transientSensitivity-50)/2);}
 public float thresholdOffset(){return response.thresholdOffset;}
 public int effectiveGap(int requested){return Math.max(response==Response.PRECISION?120:65,requested);}
 public int hopSamples(){return response.hopMs*16;}
 public float impactGain(){return .65f+.007f*impact;}
 public float bassGain(){return .65f+.007f*bass;}
 public boolean customEnvelope(){return sharpness!=50||decay!=50;}
}
