package com.app.sonapt;
import android.app.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.content.res.Configuration;
public final class CaptureService extends Service {
 static final String START="com.app.sonapt.START",STOP="com.app.sonapt.STOP",MODE="com.app.sonapt.MODE",NEXT="com.app.sonapt.NEXT";
 static volatile boolean active=false;
 static volatile String status="Ready",event="No event";
 static volatile float level=0;
 static volatile boolean internalSource=true,modelReady=false;
 static volatile int pulseCount=0;
 static volatile long lastHaptic=0;
 private volatile boolean running;
 /** Which side each hit came from. Filled only while the stereo internal audio is read. */
 private volatile SoundDirection direction=new SoundDirection();
 private volatile boolean directionOn=true;
 private volatile int channels=1;
 private AudioRecord record; private MediaProjection projection; private MediaProjection.Callback callback;
 private Thread worker,modelWorker,hapticWorker,impactWorker;private Haptics haptics;
 private final java.util.concurrent.ArrayBlockingQueue<AudioWindow> modelQueue=new java.util.concurrent.ArrayBlockingQueue<>(1);
 private final Object pulseLock=new Object();
 private final java.util.concurrent.ArrayBlockingQueue<ImpactJob> impactQueue=new java.util.concurrent.ArrayBlockingQueue<>(1);
 private final java.util.concurrent.ArrayBlockingQueue<short[]> freeClips=new java.util.concurrent.ArrayBlockingQueue<>(3);
 private volatile boolean impactReady;
 private volatile boolean adaptiveIdle=true;
 private static volatile PerfStats performance=new PerfStats();
 private static volatile long sessionStart,sessionCpuStart,sessionEnd,sessionCpuEnd;
 static volatile String modelStorage="Standby",powerState="Standby";
 private record ImpactJob(short[] pcm,TransientDetector.Onset onset,LabConfig lab,Detector.Mode mode){}
 private static String metric(double mean,long p95){
  if(mean<0)return "n/a";
  return String.format(java.util.Locale.ROOT,"%.1f ms avg / %s p95 bucket",mean,p95>=1000?"1000+ ms":p95+" ms");
 }
 private static String pictureLine(){
  PictureReader r=pictureReader;
  String line=r!=null?r.report():lastPictureReport;
  return line==null?"":"\n"+line;
 }
 static String performanceReport(String version){
  PerfStats.Snapshot p=performance.snapshot();
  long end=sessionEnd!=0?sessionEnd:SystemClock.elapsedRealtime(),cpuEnd=sessionEnd!=0?sessionCpuEnd:android.os.Process.getElapsedCpuTime();
  long elapsed=sessionStart==0?0:Math.max(0,end-sessionStart);
  String cpu=elapsed<1000?"n/a":String.format(java.util.Locale.ROOT,"%.1f%% of one CPU core",100.0*Math.max(0,cpuEnd-sessionCpuStart)/elapsed);
  return "Sonapt "+version+", local session\nDuration: "+elapsed/1000+" s\nProcess CPU average: "+cpu+"\nProcess PSS now: "+String.format(java.util.Locale.ROOT,"%.1f MiB",android.os.Debug.getPss()/1024.0)+"\nModel: "+modelStorage+"\nScheduler: "+powerState+"\nYAMNet: "+p.aiCount()+" runs, "+metric(p.aiMean(),p.aiP95())+"\nSilent bypasses: "+p.silent()+"\nImpactNet: "+p.impactCount()+" runs, "+metric(p.impactMean(),p.impactP95())+"\nDispatch: "+p.dispatchCount()+" requests, "+metric(p.dispatchMean(),p.dispatchP95())+"\nDropped AI windows: "+p.windowDrops()+"\nDropped ImpactNet jobs: "+p.impactDrops()+"\nDropped haptic jobs: "+p.pulseDrops()+"\nHits added by the jump rule: "+caughtHits+pictureLine()+"\n\nCPU includes UI and other app work; PSS is a point sample. Dispatch begins at observed onset frame, not physical sound or motor onset. No battery or hardware-latency measurement.";
 }
 private final HybridEngine hybrid=new HybridEngine();
 /** The last few seconds of loudness, so the glow can last as long as the sound does. The audio loop writes it, the glow reads it. */
 private final SoundFollow follow=new SoundFollow();
 private final java.util.concurrent.ArrayBlockingQueue<float[]> freeWindows=new java.util.concurrent.ArrayBlockingQueue<>(3);
 private final java.util.concurrent.ArrayBlockingQueue<HybridEngine.Pulse> pulses=new java.util.concurrent.ArrayBlockingQueue<>(3);
 static volatile long lastDecisionMs=-1,lastInferenceMs=-1;
 static volatile String hapticBackend="Standby";
 static volatile String impactStatus="Standby",impactHint="none";
 static volatile int impactRescues=0;
 /** How many hits the jump rule added in this session. Shown in the performance report. */
 static volatile int caughtHits=0;
 private volatile int sensitivity=65,intensity=65,gap=80;
 private volatile HybridEngine.Catch catchHits=HybridEngine.Catch.NORMAL;
 private volatile Detector.Mode mode=Detector.Mode.WUXIA_CINEMA;
 private volatile LabConfig lab=LabConfig.DEFAULT;
 private SharedPreferences settings;
 private volatile GlowOverlay glow;
 private static final PictureColors.History pictureHistory=new PictureColors.History();
 private static volatile PictureReader pictureReader;
 private static volatile String lastPictureReport;
 private volatile long lastNotify;
 private final Runnable endFlash=()->refreshNotification(null);
 private final SharedPreferences.OnSharedPreferenceChangeListener settingsListener=(p,k)->{readSettings();onSettingChanged(k);};
 private void readSettings(){sensitivity=settings.getInt("sensitivity",65);intensity=settings.getInt("intensity",65);gap=Math.max(65,settings.getInt("cooldown",80));mode=Detector.Mode.parse(settings.getString("mode","WUXIA_CINEMA"));lab=LabPreferences.read(settings);catchHits=HybridEngine.Catch.parse(settings.getString("catch_hits","normal"));adaptiveIdle=settings.getBoolean("adaptive_idle",true);directionOn=settings.getBoolean("glow_direction",true);hybrid.configure(lab,mode);}
 private void onSettingChanged(String key){
  if(key==null||"mode".equals(key)||"response".equals(key)||"live_alert".equals(key))refreshNotification(null);
  if(key==null||key.startsWith("glow_"))refreshGlow();
 }
 /** Rebuilds the notification so it shows the current mode. [flash] is a short effect name for the chip, or null. */
 private void refreshNotification(String flash){
  if(!running)return;
  lastNotify=SystemClock.elapsedRealtime();
  try{getSystemService(NotificationManager.class).notify(7,ListenNotification.build(this,internalSource,flash));}catch(Exception ignored){}
 }
 /** Briefly shows the effect name in the status bar chip. Limited to about one update a second so Android does not throttle the notification. */
 private void flashChip(Detector.Kind kind){
  SharedPreferences s=settings;
  if(s==null||!ListenNotification.live(s)||SystemClock.elapsedRealtime()-lastNotify<700)return;
  refreshNotification(GlowFx.look(kind,true).chip());
  main.removeCallbacks(endFlash);main.postDelayed(endFlash,1100);
 }
 /** Puts the glow window up or takes it down to match the settings and the draw-over-apps permission. Main thread only. */
 private void refreshGlow(){
  if(!running||settings==null)return;
  boolean want=GlowOverlay.wanted(settings)&&GlowOverlay.allowed(this);
  if(want&&glow==null){GlowOverlay g=new GlowOverlay(this,pictureHistory,follow);g.show();if(g.shown())glow=g;}
  else if(!want&&glow!=null){GlowOverlay g=glow;glow=null;g.hide();}
  else if(glow!=null)glow.refresh();
  refreshPicture();
 }
 /**
  * Starts or pauses the small screen copy that the glow takes its colours from. It runs only when Sonapt has the screen capture permission
  * (internal audio), the glow is on and allowed, and "Follow the picture" is on. With the microphone there is nothing to read, so the effect colours are used.
  */
 private void refreshPicture(){
  if(!running||settings==null||projection==null)return;
  boolean need=settings.getBoolean("glow_video",true)&&GlowOverlay.wanted(settings)&&GlowOverlay.allowed(this);
  PictureReader r=pictureReader;
  if(need){
   if(r==null){r=new PictureReader(this,projection,pictureHistory);pictureReader=r;}
   if(r.start())r.setActive(true);
  }else if(r!=null)r.setActive(false);
 }
 /** A short line for the Glow page: where the glow takes its colour from right now. */
 static String pictureStatus(SharedPreferences p){
  if(!p.getBoolean("glow_video",true))return "Off. The glow uses the effect colours.";
  if(!active)return "Works while Sonapt listens to internal audio.";
  if(!internalSource)return "Not available with the microphone. The glow uses the effect colours.";
  PictureReader r=pictureReader;
  if(r==null)return "Starts when the glow is on and allowed.";
  if(r.failed())return "Android did not allow screen colours. The glow uses the effect colours.";
  switch(pictureHistory.lastState()){
   case 1:return "Following the picture.";
   case 2:return "The picture is black or protected. The glow uses the effect colours.";
   default:return "Waiting for the first picture frame.";
  }
 }
 @Override public void onConfigurationChanged(Configuration config){
  super.onConfigurationChanged(config);
  PictureReader r=pictureReader;if(r!=null)r.reshape();
 }
 private void onEffect(HybridEngine.Pulse p){
  // Only Gaming mode with stereo internal audio lights the side a sound came from. Other modes keep the light on every edge.
  float pan=directionOn&&channels==2&&mode==Detector.Mode.GAMING?direction.pan(p.onset()):Float.NaN;
  GlowOverlay g=glow;if(g!=null)g.fire(p.kind(),p.strength(),p.onset(),p.roughness(),p.bass(),HybridEngine.BEAT_PATH.equals(p.path()),pan);
  flashChip(p.kind());
 }
 /** Switches mode from the notification. The settings listener then updates the engine and the notification. */
 private void changeMode(String name){
  if(settings==null||name==null)return;
  try{Detector.Mode.valueOf(name);}catch(IllegalArgumentException e){return;}
  settings.edit().putString("mode",name).apply();
 }
 private record AudioWindow(float[] pcm,long timestamp){}
 private final Handler main=new Handler(Looper.getMainLooper());
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&(MODE.equals(i.getAction())||NEXT.equals(i.getAction()))){
   if(!running||settings==null){stopSelf();return START_NOT_STICKY;}
   changeMode(MODE.equals(i.getAction())?i.getStringExtra("mode"):ListenNotification.after(ListenNotification.parse(settings.getString("mode","WUXIA_CINEMA"))).name());
   return START_NOT_STICKY;
  }
  if(i==null||STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  boolean internal=i.getBooleanExtra("internal",true);
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel(ListenNotification.CHANNEL,"Sonapt listening",NotificationManager.IMPORTANCE_LOW));
   Notification notif=ListenNotification.build(this,internal,null);
   if(Build.VERSION.SDK_INT>=30)startForeground(7,notif,internal?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION:ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   else startForeground(7,notif,internal?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION:0);
   AudioPlaybackCaptureConfiguration playback=null;
   if(internal){
    Intent consent=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("consent",Intent.class):i.getParcelableExtra("consent");
    if(consent==null)throw new IllegalStateException("Capture consent required");
    projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
    if(projection==null)throw new IllegalStateException("Projection denied");
    callback=new MediaProjection.Callback(){@Override public void onStop(){status="Capture ended by Android";stopSelf();}};
    projection.registerCallback(callback,main);
    playback=new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build();
   }
   if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Audio permission denied");
   // Internal audio is read as stereo so the side of each hit is known. If this phone cannot capture stereo, it falls back to mono and the glow keeps every edge.
   record=null;channels=1;
   if(internal){
    try{
     AudioRecord stereo=makeRecord(playback,AudioFormat.CHANNEL_IN_STEREO);
     if(stereo.getState()==AudioRecord.STATE_INITIALIZED){record=stereo;channels=2;}else stereo.release();
    }catch(RuntimeException ignored){record=null;}
   }
   if(record==null)record=makeRecord(playback,AudioFormat.CHANNEL_IN_MONO);
   if(record.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("AudioRecord initialization failed");
   if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Audio permission revoked");
   record.startRecording();
   if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Recording failed");
   haptics=new Haptics(this);internalSource=internal;modelReady=false;pulseCount=0;lastHaptic=0;direction=new SoundDirection();running=true;active=true;status=internal?"Listening to internal audio":"Listening to the microphone";event="Loading offline AI";
   settings=getSharedPreferences("settings",MODE_PRIVATE);readSettings();settings.registerOnSharedPreferenceChangeListener(settingsListener);refreshGlow();
   lastDecisionMs=-1;lastInferenceMs=-1;hapticBackend="Standby";impactStatus="Loading";impactHint="none";impactRescues=0;caughtHits=0;modelStorage="Loading";powerState="Active";performance=new PerfStats();lastPictureReport=null;pictureHistory.clear();follow.clear();sessionStart=SystemClock.elapsedRealtime();sessionCpuStart=android.os.Process.getElapsedCpuTime();sessionEnd=0;sessionCpuEnd=0;impactReady=false;impactQueue.clear();freeClips.clear();for(int j=0;j<3;j++)freeClips.offer(new short[ImpactNet.SAMPLES]);modelQueue.clear();pulses.clear();freeWindows.clear();
   for(int j=0;j<3;j++)freeWindows.offer(new float[Yamnet.WINDOW]);
   impactWorker=new Thread(this::impactLoop,"sonapt-impact");impactWorker.start();
   hapticWorker=new Thread(this::hapticLoop,"sonapt-haptics");hapticWorker.start();
   modelWorker=new Thread(this::classifyLoop,"sonapt-ai");modelWorker.start();
   final AudioRecord source=record;worker=new Thread(()->loop(source),"sonapt-dsp");worker.start();
  }catch(Exception ex){status="Error: "+ex.getMessage();stopSelf();}
  return START_NOT_STICKY;
 }
 private void submit(HybridEngine.Pulse p){
  if(p==null||!running)return;
  if(!pulses.offer(p)){if(pulses.poll()!=null)performance.pulseDrop();if(!pulses.offer(p))performance.pulseDrop();}
 }
 /** Builds the recorder for the given channel mask: playback capture for internal audio, or the microphone. */
 private AudioRecord makeRecord(AudioPlaybackCaptureConfiguration playback,int channelMask){
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Audio permission denied");
  AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(channelMask).build();
  int size=AudioRecord.getMinBufferSize(16000,channelMask,AudioFormat.ENCODING_PCM_16BIT);
  if(size<=0)throw new IllegalStateException("Audio format unavailable");
  int frameBytes=channelMask==AudioFormat.CHANNEL_IN_STEREO?4:2;
  AudioRecord.Builder builder=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(Math.max(size,640*frameBytes));
  if(playback!=null)builder.setAudioPlaybackCaptureConfig(playback);else builder.setAudioSource(MediaRecorder.AudioSource.MIC);
  return builder.build();
 }
 /** Turns one stereo frame into the mono frame the detectors read, and records how much energy each side had. */
 private void downmix(short[] raw,short[] mono,long now){
  double el=0,er=0;
  for(int k=0;k<mono.length;k++){
   int l=raw[2*k],r=raw[2*k+1];
   mono[k]=(short)((l+r)>>1);
   float lf=l/32768f,rf=r/32768f;el+=lf*lf;er+=rf*rf;
  }
  direction.push(now,(float)(el/mono.length),(float)(er/mono.length));
 }
 private void loop(AudioRecord source){
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
  short[] samples=new short[160];short[] raw=channels==2?new short[320]:null;float[] ring=new float[Yamnet.WINDOW];int filled=0,pos=0,count=0;double ringEnergy=0;
  QuietScheduler scheduler=new QuietScheduler();
  TransientDetector detector=new TransientDetector();
  BeatDetector kicks=new BeatDetector();
  short[] shortRing=new short[ImpactNet.SAMPLES];
  int shortPos=0,shortCount=0,frame=0,due=0;
  TransientDetector.Onset shortPending=null;
  LabConfig shortLab=null;Detector.Mode shortMode=null;
  try{
   while(running){
    int n=raw==null?source.read(samples,filled,samples.length-filled,AudioRecord.READ_BLOCKING):source.read(raw,filled,raw.length-filled,AudioRecord.READ_BLOCKING);
    if(n<0){if(running)throw new IllegalStateException("Audio read "+n);break;}
    if(n==0)continue;filled+=n;if(filled<(raw==null?samples.length:raw.length))continue;filled=0;
    long now=SystemClock.elapsedRealtime();
    if(raw!=null)downmix(raw,samples,now);
    TransientDetector.Onset onset=detector.process(samples,now,lab.dspSensitivity(sensitivity));level=detector.level;follow.push(now,detector.level);
    frame++;
    for(short sample:samples){shortRing[shortPos]=sample;shortPos=(shortPos+1)%shortRing.length;}
    shortCount=Math.min(shortRing.length,shortCount+samples.length);
    if(impactReady&&shortPending!=null&&frame>=due){
     if(shortCount==shortRing.length&&shortMode==mode&&shortLab.equals(lab)){
      short[] clip=freeClips.poll();
      if(clip==null){ImpactJob old=impactQueue.poll();if(old!=null){clip=old.pcm();performance.impactDrop();}}
      if(clip!=null){
       System.arraycopy(shortRing,shortPos,clip,0,clip.length-shortPos);
       System.arraycopy(shortRing,0,clip,clip.length-shortPos,shortPos);
       ImpactJob old=impactQueue.poll();if(old!=null){freeClips.offer(old.pcm());performance.impactDrop();}
       if(!impactQueue.offer(new ImpactJob(clip,shortPending,shortLab,shortMode))){freeClips.offer(clip);performance.impactDrop();}
      }else performance.impactDrop();
     }
     shortPending=null;
    }
    // Music mode listens to the low band for kicks and bass hits, and it does not wait for the AI model to load.
    if(mode==Detector.Mode.MUSIC){TransientDetector.Onset kick=kicks.process(samples,now,sensitivity);if(kick!=null)submit(hybrid.kick(kick,now,gap));}
    if((modelReady||mode==Detector.Mode.MUSIC)&&onset!=null){
     HybridEngine.Pulse pulse=hybrid.onset(onset,now,gap,mode,sensitivity);submit(pulse);
     if(pulse==null&&impactReady&&mode!=Detector.Mode.MUSIC){shortPending=onset;due=frame+4;shortLab=lab;shortMode=mode;}
    }
    if(modelReady){HybridEngine.Pulse added=hybrid.catchMissed(now,gap,mode,catchHits);if(added!=null){caughtHits++;submit(added);}}
    double frameEnergy=0;
    for(short s:samples){float x=s/32768f,old=ring[pos];ringEnergy+=(double)x*x-(double)old*old;frameEnergy+=(double)x*x;ring[pos]=x;pos=(pos+1)%ring.length;}
    count=Math.min(ring.length,count+samples.length);
    float windowRms=(float)Math.sqrt(Math.max(0,ringEnergy)/ring.length),frameRms=(float)Math.sqrt(frameEnergy/samples.length);
    if(scheduler.tick(samples.length,lab.hopSamples(),count==ring.length,windowRms,frameRms,adaptiveIdle)){
     float[] pcm=freeWindows.poll();
     if(pcm==null){AudioWindow old=modelQueue.poll();if(old!=null){pcm=old.pcm();performance.windowDrop();}}
     if(pcm==null){performance.windowDrop();continue;}
     System.arraycopy(ring,pos,pcm,0,ring.length-pos);System.arraycopy(ring,0,pcm,ring.length-pos,pos);
     AudioWindow window=new AudioWindow(pcm,now);
     AudioWindow old=modelQueue.poll();if(old!=null){freeWindows.offer(old.pcm());performance.windowDrop();}
     if(!modelQueue.offer(window)){freeWindows.offer(pcm);performance.windowDrop();}
    }
   powerState=scheduler.quiet()?"Quiet economy":"Active";
   }
  }catch(Exception e){if(running){status="Error: "+e.getMessage();main.post(this::stopSelf);}}
 }
 private void impactLoop(){
  try{
   ImpactNet model=ImpactNet.load(getAssets().open("impactnet.bin"));
   if(!running)return;
   impactReady=true;impactStatus="Synthetic v1, active";
   while(running&&!Thread.currentThread().isInterrupted()){
    ImpactJob j=impactQueue.take();
    try{
     long before=SystemClock.elapsedRealtime();
     if(before-j.onset().time()>j.lab().response().pendingMs||j.mode()!=mode||!j.lab().equals(lab)){performance.impactDrop();continue;}
     ImpactNet.Prediction hint=model.predict(j.pcm());long now=SystemClock.elapsedRealtime();performance.impact(now-before);
     if(running&&j.mode()==mode&&j.lab().equals(lab)&&now-j.onset().time()<=j.lab().response().pendingMs){
      impactHint=hint.type().name()+" "+Math.round(hint.confidence()*100)+"% (prototype)";
      submit(hybrid.refine(j.onset(),hint,now,gap,mode,sensitivity));
     }else performance.impactDrop();
    }finally{freeClips.offer(j.pcm());}
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(Exception|LinkageError e){if(running)impactStatus="Unavailable, hybrid fallback";}
  finally{impactReady=false;}
 }
 private void classifyLoop(){
  try(Yamnet model=new Yamnet(this)){
   if(running){modelReady=true;modelStorage=model.storage;event="Hybrid ready";}
   HybridEngine.LabelIndex index=new HybridEngine.LabelIndex(model.labels);
   float[] silence=new float[model.labels.length];
   while(running&&!Thread.currentThread().isInterrupted()){
    AudioWindow window=modelQueue.take();
    try{
     long before=SystemClock.elapsedRealtime();if(before-window.timestamp()>180){performance.windowDrop();continue;}
     float rms=0;for(float x:window.pcm())rms+=x*x;rms=(float)Math.sqrt(rms/window.pcm().length);
     Detector.Mode current=mode;LabConfig currentLab=lab;
     boolean quiet=rms<QuietScheduler.SILENCE_RMS;
     long inferStart=SystemClock.elapsedRealtime();float[] scores=quiet?silence:model.classify(window.pcm());
     long now=SystemClock.elapsedRealtime();
     if(quiet){performance.silent();lastInferenceMs=-1;}else{lastInferenceMs=now-inferStart;performance.ai(lastInferenceMs);}
     if(!running||now-window.timestamp()>currentLab.response().contextMs||current!=mode||!currentLab.equals(lab)){performance.windowDrop();continue;}
     HybridEngine.Context context=index.classify(scores,window.timestamp(),current);
     submit(hybrid.update(context,now,gap,current,sensitivity,rms));
     event=hybrid.message();
    }finally{freeWindows.offer(window.pcm());}
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(Exception|LinkageError e){if(running){status="Error: offline AI unavailable";event=String.valueOf(e.getMessage());main.post(this::stopSelf);}}
 }
 private void hapticLoop(){
  try{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DISPLAY);
   while(running&&!Thread.currentThread().isInterrupted()){
    HybridEngine.Pulse p=pulses.take();long now=SystemClock.elapsedRealtime();
    if(now-p.onset()>lab.response().pendingMs){performance.pulseDrop();continue;}
    onEffect(p);
    synchronized(pulseLock){
     if(running&&intensity>0){
      if(haptics.play(p.kind(),intensity,p.strength(),p.bass(),p.roughness(),lab)){pulseCount++;if("ImpactNet + YAMNet".equals(p.path()))impactRescues++;lastHaptic=SystemClock.elapsedRealtime();lastDecisionMs=lastHaptic-p.onset();performance.dispatch(lastDecisionMs);hapticBackend=haptics.backend();}
     }
    }
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(Exception e){if(running){status="Error: haptic output";event=String.valueOf(e.getMessage());main.post(this::stopSelf);}}
 }
 @Override public void onDestroy(){
  synchronized(pulseLock){running=false;active=false;modelReady=false;impactReady=false;sessionEnd=SystemClock.elapsedRealtime();sessionCpuEnd=android.os.Process.getElapsedCpuTime();powerState="Standby";if(haptics!=null)haptics.stop();}
  if(settings!=null)settings.unregisterOnSharedPreferenceChangeListener(settingsListener);
  main.removeCallbacks(endFlash);
  GlowOverlay overlay=glow;glow=null;if(overlay!=null)overlay.hide();
  if(impactWorker!=null)impactWorker.interrupt();impactQueue.clear();if(modelWorker!=null)modelWorker.interrupt();if(hapticWorker!=null)hapticWorker.interrupt();modelQueue.clear();pulses.clear();
  if(record!=null){try{record.stop();}catch(Exception ignored){}}
  if(worker!=null){try{worker.join(750);}catch(InterruptedException ignored){Thread.currentThread().interrupt();}}
  if(record!=null){record.release();record=null;}
  PictureReader picture=pictureReader;pictureReader=null;
  if(picture!=null){lastPictureReport=picture.report();picture.stop();}
  if(projection!=null){if(callback!=null)projection.unregisterCallback(callback);projection.stop();projection=null;}
  level=0;
  if(!status.startsWith("Error")&&!status.startsWith("Capture ended"))status="Ready";
  stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}
