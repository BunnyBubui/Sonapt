package th.ogay.sonapt;
import android.app.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.media.projection.*;
import android.os.*;
public final class CaptureService extends Service {
 static final String START="th.ogay.sonapt.START",STOP="th.ogay.sonapt.STOP";
 static volatile boolean active=false;
 static volatile String status="Ready",event="No event";
 static volatile float level=0;
 static volatile boolean internalSource=true,modelReady=false;
 static volatile int pulseCount=0;
 static volatile long lastHaptic=0;
 private volatile boolean running;
 private AudioRecord record; private MediaProjection projection; private MediaProjection.Callback callback;
 private Thread worker,modelWorker;private Haptics haptics;
 private final java.util.concurrent.ArrayBlockingQueue<AudioWindow> modelQueue=new java.util.concurrent.ArrayBlockingQueue<>(1);
 private final Object pulseLock=new Object();
 private record AudioWindow(float[] pcm,long timestamp){}
 private final Handler main=new Handler(Looper.getMainLooper());
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int id){
  if(i==null||STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  boolean internal=i.getBooleanExtra("internal",true);
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("sonapt","Sonapt listening",NotificationManager.IMPORTANCE_LOW));
   PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,CaptureService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Notification notif=new Notification.Builder(this,"sonapt").setSmallIcon(R.drawable.ic_sonapt).setContentTitle("Sonapt • Listening").setContentText(internal?"Internal audio":"Microphone").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
   if(Build.VERSION.SDK_INT>=30)startForeground(7,notif,internal?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION:ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   else startForeground(7,notif,internal?ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION:0);
   AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build();
   int size=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
   if(size<=0)throw new IllegalStateException("Audio format unavailable");
   AudioRecord.Builder builder=new AudioRecord.Builder().setAudioFormat(format).setBufferSizeInBytes(Math.max(size,3840));
   if(internal){
    Intent consent=Build.VERSION.SDK_INT>=33?i.getParcelableExtra("consent",Intent.class):i.getParcelableExtra("consent");
    if(consent==null)throw new IllegalStateException("Capture consent required");
    projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,consent);
    if(projection==null)throw new IllegalStateException("Projection denied");
    callback=new MediaProjection.Callback(){@Override public void onStop(){status="Capture ended by Android";stopSelf();}};
    projection.registerCallback(callback,main);
    builder.setAudioPlaybackCaptureConfig(new AudioPlaybackCaptureConfiguration.Builder(projection).addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME).addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build());
   }else builder.setAudioSource(MediaRecorder.AudioSource.MIC);
   if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Audio permission denied");
   record=builder.build();
   if(record.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("AudioRecord initialization failed");
   if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Audio permission revoked");
   record.startRecording();
   if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Recording failed");
   haptics=new Haptics(this);internalSource=internal;modelReady=false;pulseCount=0;lastHaptic=0;running=true;active=true;status=internal?"Listening • Internal audio":"Listening • Microphone";event="Loading offline AI…";
   modelQueue.clear();modelWorker=new Thread(this::classifyLoop,"sonapt-ai");modelWorker.start();
   final AudioRecord source=record;worker=new Thread(()->loop(source),"sonapt-dsp");worker.start();
  }catch(Exception ex){status="Error: "+ex.getMessage();stopSelf();}
  return START_NOT_STICKY;
 }
 private void loop(AudioRecord source){
  android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
  short[] samples=new short[320];float[] ring=new float[Yamnet.WINDOW];int filled=0,pos=0,count=0,hop=0;
  try{
   while(running){
    int n=source.read(samples,filled,samples.length-filled,AudioRecord.READ_BLOCKING);
    if(n<0){if(running)throw new IllegalStateException("Audio read "+n);break;}
    if(n==0)continue;filled+=n;if(filled<samples.length)continue;filled=0;
    double energy=0;
    for(short s:samples){float x=s/32768f;ring[pos]=x;pos=(pos+1)%ring.length;energy+=x*x;}
    level=(float)Math.min(1,Math.sqrt(energy/samples.length)*4);
    count=Math.min(ring.length,count+samples.length);hop+=samples.length;
    if(count==ring.length&&hop>=3200){
     hop=0;float[] pcm=new float[ring.length];
     System.arraycopy(ring,pos,pcm,0,ring.length-pos);System.arraycopy(ring,0,pcm,ring.length-pos,pos);
     AudioWindow window=new AudioWindow(pcm,SystemClock.elapsedRealtime());
     if(!modelQueue.offer(window)){modelQueue.poll();modelQueue.offer(window);}
    }
   }
  }catch(Exception e){if(running){status="Error: "+e.getMessage();main.post(this::stopSelf);}}
 }
 private void classifyLoop(){
  SharedPreferences p=getSharedPreferences("settings",MODE_PRIVATE);
  AudioGate gate=new AudioGate();long lastPulse=-10000;
  try(Yamnet model=new Yamnet(this)){
   if(running){modelReady=true;event="AI ready • speech filter on";}
   while(running&&!Thread.currentThread().isInterrupted()){
    AudioWindow window=modelQueue.take();
    if(SystemClock.elapsedRealtime()-window.timestamp()>600)continue;
    float rms=0;for(float x:window.pcm())rms+=x*x;rms=(float)Math.sqrt(rms/window.pcm().length);
    Detector.Mode mode=Detector.Mode.valueOf(p.getString("mode","WUXIA"));
    AudioGate.Decision d=gate.evaluate(model.labels, rms<.0025f?new float[model.labels.length]:model.classify(window.pcm()),p.getInt("sensitivity",65),mode);
    long now=SystemClock.elapsedRealtime();
    if(now-window.timestamp()>700)continue;
    event=d.message();
    if(d.kind()!=null&&now-lastPulse>=Math.max(220,p.getInt("cooldown",100))){
     synchronized(pulseLock){if(running){int intensity=p.getInt("intensity",65);if(intensity>0){haptics.play(d.kind(),intensity,d.strength());pulseCount++;lastHaptic=now;}lastPulse=now;}}
    }
   }
  }catch(InterruptedException e){Thread.currentThread().interrupt();}
  catch(Exception|LinkageError e){if(running){status="Error: offline AI unavailable";event=String.valueOf(e.getMessage());main.post(this::stopSelf);}}
 }
 @Override public void onDestroy(){
  synchronized(pulseLock){running=false;active=false;modelReady=false;if(haptics!=null)haptics.stop();}
  if(modelWorker!=null)modelWorker.interrupt();modelQueue.clear();
  if(record!=null){try{record.stop();}catch(Exception ignored){}}
  if(worker!=null){try{worker.join(750);}catch(InterruptedException ignored){Thread.currentThread().interrupt();}}
  if(record!=null){record.release();record=null;}
  if(projection!=null){if(callback!=null)projection.unregisterCallback(callback);projection.stop();projection=null;}
  level=0;
  if(!status.startsWith("Error")&&!status.startsWith("Capture ended"))status="Ready";
  stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();
 }
}
