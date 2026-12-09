package th.ogay.sonapt;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.view.*;
import android.widget.*;
public final class MainActivity extends Activity {
 private int bg,surface,accent,fg,muted;
 private Updater updater;
 private LinearLayout root;private TextView state,event,power;private ProgressBar meter;
 private SharedPreferences prefs;private Haptics haptics;private boolean internal=true,pending=false;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){public void run(){
  state.setText(CaptureService.status);event.setText(CaptureService.event);meter.setProgress((int)(CaptureService.level*100));
  power.setText(CaptureService.active?"■  Stop listening":"▶  Start listening");
  handler.postDelayed(this,150);
 }};
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);prefs=getSharedPreferences("settings",MODE_PRIVATE);haptics=new Haptics(this);updater=new Updater(this);
  if(saved!=null){internal=saved.getBoolean("internal",true);pending=saved.getBoolean("pending",false);}
  else internal=prefs.getBoolean("internal",true);
  build();
 }
 private void build(){
  boolean dark=prefs.getBoolean("dark",true);
  bg=dark?0xff101917:0xffF2F6F4;surface=dark?0xff1D2B28:Color.WHITE;accent=dark?0xff82E6B9:0xff087B57;fg=dark?0xffEDF8F2:0xff142C25;muted=dark?0xffA7B9B3:0xff526760;
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(bg);scroll.setFillViewport(true);
  root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  root.setPadding(dp(20),dp(18),dp(20),dp(28));scroll.addView(root);setContentView(scroll);
  scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getSystemWindowInsets();scroll.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});
  text(root,"SONAPT  "+updater.version(),32,fg);text(root,"Don't just hear it. Feel it.",14,muted);
  LinearLayout live=section("LIVE HAPTICS");
  state=text(live,CaptureService.status,22,fg);event=text(live,CaptureService.event,14,muted);
  meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);meter.setMax(100);meter.setProgressTintList(ColorStateList.valueOf(accent));live.addView(meter,new LinearLayout.LayoutParams(-1,dp(18)));
  power=button(live,CaptureService.active?"■  Stop listening":"▶  Start listening",()->{if(CaptureService.active){stopService(new Intent(this,CaptureService.class));}else ask();},true);
  LinearLayout source=section("AUDIO SOURCE");
  RadioGroup rg=new RadioGroup(this);rg.setOrientation(RadioGroup.VERTICAL);
  RadioButton direct=new RadioButton(this),mic=new RadioButton(this);direct.setId(View.generateViewId());mic.setId(View.generateViewId());
  direct.setText("Internal audio");mic.setText("Microphone");direct.setTextColor(fg);mic.setTextColor(fg);rg.addView(direct);rg.addView(mic);rg.check(internal?direct.getId():mic.getId());source.addView(rg);
  rg.setOnCheckedChangeListener((g,id)->{internal=id==direct.getId();prefs.edit().putBoolean("internal",internal).apply();});
  text(source,"Stop and restart to change source. Protected apps can block capture.",12,muted);
  LinearLayout profile=section("SOUND PROFILE");
  for(Detector.Mode mode:Detector.Mode.values()){
   String current=prefs.getString("mode","WUXIA");
   button(profile,(current.equals(mode.name())?"✓  ":"")+mode.name(),()->{prefs.edit().putString("mode",mode.name()).apply();build();},current.equals(mode.name()));
  }
  LinearLayout tuning=section("HAPTIC SETTINGS");
  text(tuning,"Offline AI • Speech and music suppression always active. Bass mode also requires a confirmed effect.",12,muted);
  slider(tuning,"Intensity","intensity",65,100,"%");slider(tuning,"AI sensitivity","sensitivity",65,100,"%");slider(tuning,"Minimum interval","cooldown",100,500," ms");
  Switch theme=new Switch(this);theme.setText("Dark appearance");theme.setTextColor(fg);theme.setChecked(dark);tuning.addView(theme);theme.setOnCheckedChangeListener((b,c)->{prefs.edit().putBoolean("dark",c).apply();build();});
  LinearLayout preview=section("HAPTIC PREVIEW");text(preview,haptics.capabilities(),13,muted);
  for(Detector.Kind k:Detector.Kind.values())button(preview,k.name(),()->haptics.play(k,prefs.getInt("intensity",65),1),false);
  LinearLayout updates=section("APP UPDATE");
  text(updates,"Installed: "+updater.version(),14,fg);
  button(updates,"Check for updates",()->updater.check(),true);
  button(updates,"Install downloaded update",()->updater.installDownloaded(),false);
  text(updates,"Updates use GitHub Releases. Android may ask for installation permission and confirmation. Settings are retained with the same signing key.",12,muted);
  text(root,"On-device YAMNet AI. No audio storage or upload. Internet is used only for app updates. Labels are estimates.",12,muted);
 }
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));return d;}
 private TextView text(LinearLayout p,String s,int size,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);t.setPadding(0,dp(5),0,dp(5));p.addView(t);return t;}
 private LinearLayout section(String name){LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(16),dp(14),dp(16),dp(14));p.setBackground(shape(surface,24));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(14);root.addView(p,lp);text(p,name,12,accent);return p;}
 private TextView button(LinearLayout p,String label,Runnable action,boolean selected){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(selected?(prefs.getBoolean("dark",true)?bg:Color.WHITE):fg);b.setBackground(shape(selected?accent:(prefs.getBoolean("dark",true)?0xff30423C:0xffE8F0EB),22));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(47));lp.topMargin=dp(7);p.addView(b,lp);b.setOnClickListener(v->action.run());return b;}
 private void slider(LinearLayout p,String name,String key,int def,int max,String unit){int value=prefs.getInt(key,def);TextView title=text(p,name+"  "+value+unit,14,fg);SeekBar bar=new SeekBar(this);bar.setMax(max);bar.setProgress(value);bar.setProgressTintList(ColorStateList.valueOf(accent));bar.setThumbTintList(ColorStateList.valueOf(accent));p.addView(bar);bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int v,boolean user){title.setText(name+"  "+v+unit);if(user)prefs.edit().putInt(key,v).apply();}});}
 private void ask(){
  if(pending)return;pending=true;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);return;}proceed();
 }
 private void proceed(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);return;}choose();}
 private void choose(){if(internal)startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),20);else launch(null);}
 private void launch(Intent data){pending=false;Intent i=new Intent(this,CaptureService.class).setAction(CaptureService.START).putExtra("internal",data!=null);if(data!=null)i.putExtra("consent",data);try{startForegroundService(i);}catch(Exception e){Toast.makeText(this,"Unable to start: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(code==10){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)proceed();else{pending=false;Toast.makeText(this,"Audio permission required",Toast.LENGTH_SHORT).show();}}else if(code==11)choose();}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==20){if(result==RESULT_OK&&data!=null)launch(data);else pending=false;}}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("internal",internal);b.putBoolean("pending",pending);}
 @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
