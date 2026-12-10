package th.ogay.sonapt;
import java.util.Locale;
/** All decision timestamps share the monotonic elapsedRealtime clock.
 * AI is context, not the amplitude source. Each onset is consumed at most once. */
public final class HybridEngine {
 public record Context(long at,float speech,float music,Detector.Kind kind,float score,String label){}
 public record Pulse(long onset,Detector.Kind kind,float strength,float bass,float roughness,String path){}
 private Context context;
 private LabConfig lab=LabConfig.DEFAULT;
 private Detector.Mode profile;
 public synchronized void configure(LabConfig next,Detector.Mode mode){if(!next.equals(lab)||profile!=mode){lab=next;profile=mode;context=null;java.util.Arrays.fill(pending,null);java.util.Arrays.fill(hints,null);slowKind=null;}}
 private final TransientDetector.Onset[] pending=new TransientDetector.Onset[8];
 private final ImpactNet.Prediction[] hints=new ImpactNet.Prediction[8];
 private int cursor;private long lastPulse=-10000,lastSlow=-10000;
 private Detector.Kind slowKind;
 public static final int CONTEXT_MAX_MS=300,PENDING_MAX_MS=260,MIN_GAP_MS=65;
 /** Immutable label lookup, constructed once per model load. */
 public static final class LabelIndex {
  private final String[] labels;
  private final boolean[] speech,music;
  private final Detector.Kind[] effects;
  public LabelIndex(String[] names){
   labels=names.clone();speech=new boolean[names.length];music=new boolean[names.length];effects=new Detector.Kind[names.length];
   for(int i=0;i<names.length;i++){
    String n=names[i],l=n.toLowerCase(Locale.ROOT);
    speech[i]=i<44||l.contains("speech")||l.contains("conversation")||l.contains("chatter")||l.contains("narration")||l.contains("shout")||l.contains("scream")||l.contains("laughter")||l.contains("singing");
    music[i]=l.contains("music")||l.contains("drum")||l.contains("musical instrument")||l.equals("percussion")||l.equals("song");
    effects[i]=kind(n);
   }
  }
  public Context classify(float[] scores,long time,Detector.Mode mode){
   float sp=0,mu=0,best=0;Detector.Kind k=null;String label="";
   if(labels.length!=scores.length)return new Context(time,1,1,null,0,"Invalid labels");
   for(int i=0;i<scores.length;i++){
    float v=scores[i];if(!Float.isFinite(v)||v<0||v>1)continue;
    if(speech[i])sp=Math.max(sp,v);if(music[i])mu=Math.max(mu,v);
    Detector.Kind effect=effects[i];
    if(effect!=null&&!ModePolicy.allows(mode,effect))continue;
    if(effect!=null&&v>best){best=v;k=effect;label=labels[i];}
   }
   return new Context(time,sp,mu,k,best,label);
  }
 }
 public static Context classify(String[] labels,float[] scores,long time,Detector.Mode mode){
  return new LabelIndex(labels).classify(scores,time,mode);
 }
 private static Detector.Kind kind(String n){
  switch(n){
   case "Explosion":case "Boom":case "Artillery fire":case "Eruption":return Detector.Kind.EXPLOSION;
   case "Gunshot, gunfire":case "Machine gun":case "Fusillade":case "Cap gun":case "Firecracker":case "Fireworks":return Detector.Kind.SHOT;
   case "Thunder":return Detector.Kind.THUNDER;
   case "Whoosh, swoosh, swish":case "Whip":return Detector.Kind.SWISH;
   case "Thump, thud":case "Thunk":case "Bang":case "Slap, smack":case "Whack, thwack":case "Smash, crash":case "Shatter":case "Crash":case "Clang":case "Clink, chink":case "Crack":case "Crushing":case "Breaking":case "Pop":case "Punch":case "Clatter":return Detector.Kind.IMPACT;
   default:return null;
  }
 }
 private boolean permitted(Context c,TransientDetector.Onset o,int sensitivity,Detector.Mode mode){
  if(c==null||c.kind()==null)return false;
  ModePolicy.Level level=ModePolicy.level(mode,c.kind());
  if(level==ModePolicy.Level.OFF)return false;
  float threshold=.47f-.22f*Math.max(0,Math.min(100,sensitivity))/100f;
  if(c.kind()==Detector.Kind.IMPACT||c.kind()==Detector.Kind.SWISH)threshold+=.04f;
  threshold+=ModePolicy.offset(level);
  if(!o.strong())threshold+=.10f;
  threshold=Math.max(.25f,threshold+lab.thresholdOffset());
  if(c.score()<threshold)return false;
  // Speech and music are vetoes unless there is strong independent effect evidence.
  if(c.speech()>=(lab.speechFilter()?.22f:.70f)&&(!o.strong()||c.score()<.55f||c.score()<c.speech()+.12f))return false;
  if(c.music()>=(lab.musicFilter()?.30f:.75f)&&(!o.strong()||c.score()<.52f||c.score()<c.music()+.10f))return false;
  return true;
 }
 private boolean rescue(Context c,TransientDetector.Onset o,ImpactNet.Prediction hint,Detector.Mode mode){
  if(c==null||c.kind()==null||hint==null||!o.strong()||lab.response()==LabConfig.Response.PRECISION)return false;
  if(c.speech()>=.16f||c.music()>=.24f||c.score()<.20f||hint.confidence()<.80f)return false;
  return switch(hint.type()){
   case IMPACT,METAL -> c.kind()==Detector.Kind.IMPACT&&ModePolicy.rescues(mode,Detector.Kind.IMPACT);
   case SWISH -> ModePolicy.rescues(mode,Detector.Kind.SWISH)&&(c.kind()==Detector.Kind.SWISH||c.kind()==Detector.Kind.IMPACT);
   case ENERGY -> ModePolicy.rescues(mode,Detector.Kind.ENERGY)&&(c.kind()==Detector.Kind.SWISH||c.kind()==Detector.Kind.IMPACT);
   case EXPLOSION -> c.kind()==Detector.Kind.EXPLOSION&&ModePolicy.rescues(mode,Detector.Kind.EXPLOSION);
   case SHOT -> c.kind()==Detector.Kind.SHOT&&ModePolicy.rescues(mode,Detector.Kind.SHOT);
   default -> false;
  };
 }
 private Pulse emit(TransientDetector.Onset o,Context c,long now,int gap,Detector.Mode mode,int sensitivity,String path){
  return emit(o,c,now,gap,mode,sensitivity,path,null);
 }
 private Pulse emit(TransientDetector.Onset o,Context c,long now,int gap,Detector.Mode mode,int sensitivity,String path,ImpactNet.Prediction hint){
  boolean normal=permitted(c,o,sensitivity,mode),extra=rescue(c,o,hint,mode);
  if(now-lastPulse<lab.effectiveGap(ModePolicy.gap(mode,gap))||(!normal&&!extra))return null;
  Detector.Kind k=c.kind();
  if(extra&&(k==Detector.Kind.IMPACT||k==Detector.Kind.SWISH)){
   if(hint.type()==ImpactNet.Type.ENERGY&&hint.confidence()>=.85f&&ModePolicy.rescues(mode,Detector.Kind.ENERGY))k=Detector.Kind.ENERGY;
   else if(hint.type()==ImpactNet.Type.SWISH&&ModePolicy.rescues(mode,Detector.Kind.SWISH))k=Detector.Kind.SWISH;
  }
  if(!normal)path="ImpactNet + YAMNet";
  // A thud that is almost all low rumble is played as a bass rumble, in the modes that have one.
  if(k==Detector.Kind.IMPACT&&o.bass()>=ModePolicy.rumbleShare(mode))k=Detector.Kind.BASS;
  lastPulse=now;lastSlow=now;slowKind=c.kind();return new Pulse(o.time(),k,o.strength(),o.bass(),o.roughness(),path);
 }
 public synchronized Pulse onset(TransientDetector.Onset o,long now,int gap,Detector.Mode mode,int sensitivity){
  if(o==null)return null;
  if(mode==Detector.Mode.MUSIC)return beat(o,now,gap,sensitivity);
  // Fast path requires a recent positive AI context and a strong fresh onset.
  if(lab.response().fast&&o.strong()&&context!=null&&now-context.at()>=0&&now-context.at()<=lab.response().contextMs
     &&context.speech()<.22f&&context.music()<.30f&&context.score()>=lab.response().fastScore){
   Pulse p=emit(o,context,now,gap,mode,sensitivity,"Fast DSP + AI");if(p!=null)return p;
  }
  pending[cursor]=o;hints[cursor]=null;cursor=(cursor+1)%pending.length;return null;
 }
 /**
  * Music mode. The music is the content, so an onset does not wait for the AI to name it and the music filter is off.
  * A hit with a lot of low-band energy (a kick drum) plays as a bass pulse, any other clear hit as an impact.
  * Talking with no music under it is skipped when the AI has heard it lately.
  * A faint, bright onset (a hi-hat) is skipped, and two beats are at least ModePolicy.MUSIC_GAP apart.
  */
 private Pulse beat(TransientDetector.Onset o,long now,int gap,int sensitivity){
  Context c=context;
  if(c!=null&&now-c.at()<=800&&c.speech()>=.50f&&c.music()<.30f)return null;
  float need=.52f-.22f*Math.max(0,Math.min(100,sensitivity))/100f;
  if(o.strength()<need)return null;
  boolean clear=o.strong()||o.bass()>=.35f||o.strength()>=.55f;
  if(!clear)return null;
  if(now-lastPulse<lab.effectiveGap(ModePolicy.gap(Detector.Mode.MUSIC,gap)))return null;
  Detector.Kind k=o.bass()>=ModePolicy.rumbleShare(Detector.Mode.MUSIC)?Detector.Kind.BASS:Detector.Kind.IMPACT;
  lastPulse=now;lastSlow=now;
  return new Pulse(o.time(),k,o.strength(),o.bass(),o.roughness(),BEAT_PATH);
 }
 /**
  * A kick or bass hit found by BeatDetector, for Music mode. It plays as a bass pulse at once. It is skipped when the AI has lately heard
  * speech with no music under it, and it keeps the Music gap to the last pulse.
  */
 public synchronized Pulse kick(TransientDetector.Onset o,long now,int gap){
  Context c=context;
  if(c!=null&&now-c.at()<=800&&c.speech()>=.50f&&c.music()<.30f)return null;
  if(now-lastPulse<lab.effectiveGap(ModePolicy.gap(Detector.Mode.MUSIC,gap)))return null;
  lastPulse=now;lastSlow=now;
  return new Pulse(o.time(),Detector.Kind.BASS,o.strength(),o.bass(),o.roughness(),BEAT_PATH);
 }

 /** The path name of a pulse made by Music mode. The glow uses it to draw a short beat pulse instead of the long effect shape. */
 public static final String BEAT_PATH="Beat";

 /** A short prediction attaches only to the exact still-pending onset. */
 public synchronized Pulse refine(TransientDetector.Onset o,ImpactNet.Prediction hint,long now,int gap,Detector.Mode mode,int sensitivity){
  for(int i=0;i<pending.length;i++){
   if(pending[i]!=o)continue;
   if(now-o.time()>lab.response().pendingMs||o.time()<=lastPulse){pending[i]=null;hints[i]=null;return null;}
   hints[i]=hint;
   Context c=context;
   if(c==null||c.at()<o.time()||now-c.at()>lab.response().contextMs)return null;
   Pulse p=emit(o,c,now,gap,mode,sensitivity,"AI-confirmed onset",hint);
   if(p!=null){pending[i]=null;hints[i]=null;}
   return p;
  }
  return null;
 }
 public synchronized Pulse update(Context c,long now,int gap,Detector.Mode mode,int sensitivity,float rms){
  if(context!=null&&c.at()<context.at())return null;
  context=c;
  if(now-c.at()>lab.response().contextMs)return null;
  TransientDetector.Onset chosen=null;int slot=-1;
  for(int i=0;i<pending.length;i++){
   TransientDetector.Onset o=pending[i];if(o==null)continue;
   if(now-o.time()>lab.response().pendingMs||o.time()<=lastPulse){pending[i]=null;hints[i]=null;continue;}
   // A classification window must actually contain the onset to confirm it.
   if(o.time()>c.at()||(!permitted(c,o,sensitivity,mode)&&!rescue(c,o,hints[i],mode)))continue;
   if(chosen==null||o.time()>chosen.time()){chosen=o;slot=i;}
  }
  if(chosen!=null){
   Pulse p=emit(chosen,c,now,gap,mode,sensitivity,"AI-confirmed onset",hints[slot]);
   if(p!=null){pending[slot]=null;hints[slot]=null;return p;}
  }
  // Slow rolling effects do not need a discrete transient. No loudness-only fallback.
  boolean rolling=c.kind()==Detector.Kind.THUNDER||c.kind()==Detector.Kind.EXPLOSION;
  if(c.kind()==null||c.score()<.30f){slowKind=null;return null;}
  if(rolling&&ModePolicy.allows(mode,c.kind())&&c.score()>=.70f+ModePolicy.offset(ModePolicy.level(mode,c.kind()))&&c.speech()<.22f&&c.music()<.30f&&rms>.025f
     &&now-lastPulse>=lab.effectiveGap(ModePolicy.gap(mode,gap))&&(slowKind!=c.kind()||now-lastSlow>=700)){
   Detector.Kind k=c.kind();
   lastPulse=now;lastSlow=now;slowKind=c.kind();
   return new Pulse(c.at(),k,Math.max(.35f,Math.min(1f,(float)Math.sqrt(rms*3))),.65f,.15f,"AI rolling effect");
  }
  return null;
 }

 /** How eagerly a loud jump in the sound is accepted as a hit when the AI did not confirm it in time. */
 public enum Catch {
  OFF,NORMAL,HIGH;
  public static Catch parse(String s){
   if(s==null)return NORMAL;
   switch(s.toLowerCase(Locale.ROOT)){case "off":return OFF;case "high":return HIGH;default:return NORMAL;}
  }
 }
 /** The least time between two hits added by the jump rule, so a run of loud drum beats cannot turn into a run of impacts. */
 public static final int CATCH_GAP_MS=400;
 private long lastCaught=-10000;
 private int caughtCount;

 /** How many hits the jump rule has added since this engine was made. */
 public synchronized int caught(){return caughtCount;}

 /**
  * The last chance for a hit that the AI did not confirm. Call about every 10 ms from the audio loop.
  * A pending onset that has waited long enough and jumped clearly above the recent level is played as a plain impact (or a bass rumble when it is mostly low).
  * It is skipped in Precision response, in modes that have no impact effect, in Music mode (which never waits for the AI), and while the AI hears speech.
  * Normal accepts only strong jumps and also skips a very musical scene. High also accepts a clear but weaker jump.
  */
 public synchronized Pulse catchMissed(long now,int gap,Detector.Mode mode,Catch level){
  if(level==null||level==Catch.OFF||lab.response()==LabConfig.Response.PRECISION||mode==Detector.Mode.MUSIC||!ModePolicy.allows(mode,Detector.Kind.IMPACT))return null;
  Context c=context;
  if(c!=null&&(c.speech()>=.45f||(level==Catch.NORMAL&&c.music()>=.80f)))return null;
  if(now-lastPulse<lab.effectiveGap(ModePolicy.gap(mode,gap))||now-lastCaught<CATCH_GAP_MS)return null;
  int pendingMs=lab.response().pendingMs;
  long minAge=Math.min(level==Catch.HIGH?140:200,pendingMs-40);
  TransientDetector.Onset best=null;int slot=-1;
  for(int i=0;i<pending.length;i++){
   TransientDetector.Onset o=pending[i];
   if(o==null||o.time()<=lastPulse)continue;
   long age=now-o.time();
   if(age<minAge||age>pendingMs)continue;
   boolean clear=o.strong()||(level==Catch.HIGH&&o.strength()>=.45f&&o.crest()>=2.2f);
   if(!clear)continue;
   if(best==null||o.strength()>best.strength()){best=o;slot=i;}
  }
  if(best==null)return null;
  pending[slot]=null;hints[slot]=null;
  lastPulse=now;lastSlow=now;lastCaught=now;caughtCount++;
  Detector.Kind k=best.bass()>=ModePolicy.rumbleShare(mode)?Detector.Kind.BASS:Detector.Kind.IMPACT;
  return new Pulse(best.time(),k,best.strength(),best.bass(),best.roughness(),"Caught by jump rule");
 }
 public synchronized String message(){
  if(context==null)return "Waiting for AI context";
  if(context.speech()>=(lab.speechFilter()?.22f:.70f)&&(context.kind()==null||context.score()<context.speech()+.12f))return "Speech blocked";
  if(context.music()>=(lab.musicFilter()?.30f:.75f)&&(context.kind()==null||context.score()<context.music()+.10f))return "Music blocked";
  return context.kind()==null||context.score()<.25f?"No confirmed effect":context.label()+" "+Math.round(context.score()*100)+"%";
 }
}
