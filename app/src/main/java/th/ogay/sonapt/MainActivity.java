package th.ogay.sonapt;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;

public final class MainActivity extends Activity {
 private static final int LISTEN=0,HAPTICS=1,SETTINGS=2;
 private int page=LISTEN,bg,surface,subtle,accent,onAccent,fg,muted,line,selected;
 private boolean dark,internal=true,pending=false,starting=false;
 private long startAt;
 private SharedPreferences prefs;
 private Haptics haptics;
 private Updater updater;
 private LinearLayout shell,body,nav;
 private ScrollView scroll;
 private TextView status,detail,event,sourceStatus,aiStatus,pulseStatus,levelLabel,power;
 private SignalView signal;
 private LinearLayout sourceChoices;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable refresh=new Runnable(){@Override public void run(){updateLive();handler.postDelayed(this,CaptureService.active&&page==LISTEN?100:500);}};

 @Override public void onCreate(Bundle saved){
  prefs=getSharedPreferences("settings",MODE_PRIVATE);
  if(!prefs.getBoolean("hybrid_v05",false)){int previous=prefs.getInt("cooldown",220);prefs.edit().putInt("cooldown",previous==220||previous==100?80:Math.max(65,previous)).putBoolean("hybrid_v05",true).apply();}
  dark=resolveDark();
  setTheme(dark?R.style.SonaptDark:R.style.SonaptLight);
  super.onCreate(saved);
  haptics=new Haptics(this);updater=new Updater(this);
  internal=prefs.getBoolean("internal",true);
  if(saved!=null){page=saved.getInt("page",LISTEN);pending=saved.getBoolean("pending",false);starting=saved.getBoolean("starting",false);startAt=saved.getLong("startAt",0);}
  if(page<LISTEN||page>SETTINGS)page=LISTEN;
  palette();buildShell();showPage(page);
 }
 private boolean resolveDark(){
  String appearance=prefs.getString("appearance",prefs.contains("dark")?(prefs.getBoolean("dark",true)?"dark":"light"):"system");
  if("dark".equals(appearance))return true;
  if("light".equals(appearance))return false;
  return (getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
 }
 private void palette(){
  bg=dark?0xff101619:0xffF3F6F5;surface=dark?0xff1B2327:0xffFFFFFF;
  subtle=dark?0xff263238:0xffEEF3F1;accent=dark?0xff8CE7C4:0xff087B59;
  onAccent=dark?0xff10352A:Color.WHITE;fg=dark?0xffEFF5F3:0xff182822;
  muted=dark?0xffA3B6B2:0xff536A61;line=dark?0xff303D40:0xffDFE8E3;
  selected=dark?0xff204438:0xffDDF2E8;
 }
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private RippleDrawable ripple(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(dark?0x26FFFFFF:0x140D5D43),shape(color,radius),shape(Color.WHITE,radius));}
 private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
 private TextView label(String value,int sp,int color,boolean medium){
  TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setIncludeFontPadding(false);
  t.setTypeface(Typeface.create(medium?"sans-serif-medium":"sans-serif",Typeface.NORMAL));t.setLineSpacing(dp(2),1f);return t;
 }
 private TextView add(LinearLayout p,String value,int sp,int color,boolean medium){
  TextView t=label(value,sp,color,medium);p.addView(t,lp(-1,-2));return t;
 }
 private void space(LinearLayout p,int size){View v=new View(this);p.addView(v,lp(-1,dp(size)));}
 private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(line);p.addView(v,lp(-1,dp(1)));}
 private ImageView icon(int res,int color,int size){
  ImageView i=new ImageView(this);i.setImageResource(res);i.setColorFilter(color);i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  i.setScaleType(ImageView.ScaleType.FIT_CENTER);i.setLayoutParams(lp(dp(size),dp(size)));return i;
 }
 private void buildShell(){
  if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
  int flags=(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  if(Build.VERSION.SDK_INT<30)flags|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
  getWindow().getDecorView().setSystemUiVisibility(flags);
  getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(Color.TRANSPARENT);
  getWindow().setNavigationBarContrastEnforced(false);
  shell=vertical();shell.setBackgroundColor(bg);setContentView(shell);
  shell.setOnApplyWindowInsetsListener((v,insets)->{
   android.graphics.Insets bars=Build.VERSION.SDK_INT>=30?insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()):insets.getSystemWindowInsets();
   shell.setPadding(bars.left,bars.top,bars.right,bars.bottom);return Build.VERSION.SDK_INT>=30?WindowInsets.CONSUMED:insets.consumeSystemWindowInsets();
  });
  scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
  nav=horizontal();nav.setBackgroundColor(surface);nav.setPadding(dp(10),dp(7),dp(10),dp(7));nav.setMinimumHeight(dp(70));
  divider(shell);shell.addView(nav,lp(-1,-2));
  shell.requestApplyInsets();
 }
 private void showPage(int next){
  page=next;status=detail=event=sourceStatus=aiStatus=pulseStatus=levelLabel=power=null;signal=null;sourceChoices=null;
  scroll.removeAllViews();body=vertical();body.setPadding(dp(20),dp(18),dp(20),dp(24));scroll.addView(body,lp(-1,-2));
  switch(page){case HAPTICS:buildHaptics();break;case SETTINGS:buildSettings();break;default:buildListen();}
  rebuildNav();scroll.scrollTo(0,0);updateLive();
 }
 private void rebuildNav(){
  nav.removeAllViews();
  String[] names={"Listen","Haptics","Settings"};int[] icons={R.drawable.ic_listen,R.drawable.ic_tune,R.drawable.ic_settings};
  for(int i=0;i<3;i++){
   final int tab=i;boolean active=i==page;
   LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setPadding(dp(3),dp(5),dp(3),dp(5));
   item.setBackground(ripple(active?selected:surface,19));
   item.addView(icon(icons[i],active?accent:muted,23));space(item,4);
   TextView caption=label(names[i],12,active?accent:muted,true);caption.setGravity(Gravity.CENTER);item.addView(caption,lp(-1,-2));
   item.setContentDescription(names[i]+(active?", selected":""));item.setSelected(active);item.setFocusable(true);item.setOnClickListener(v->{if(page!=tab)showPage(tab);});
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);p.setMargins(dp(3),0,dp(3),0);nav.addView(item,p);
  }
 }
 private void header(String title,String sub,boolean brand){
  LinearLayout row=horizontal();LinearLayout left=vertical();row.addView(left,new LinearLayout.LayoutParams(0,-2,1f));
  if(brand){add(left,"SONAPT",13,accent,true);space(left,7);}
  add(left,title,32,fg,true);space(left,5);add(left,sub,13,muted,false);
  if(brand){
   TextView v=label("v"+updater.version(),12,accent,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(11),dp(7),dp(11),dp(7));v.setBackground(shape(selected,18));row.addView(v,lp(-2,-2));
  }
  body.addView(row,lp(-1,-2));space(body,20);
 }
 private LinearLayout card(LinearLayout parent){
  LinearLayout c=vertical();c.setPadding(dp(16),dp(16),dp(16),dp(16));c.setBackground(shape(surface,24));
  parent.addView(c,lp(-1,-2));return c;
 }
 private void sectionTitle(String title,String sub){
  add(body,title,19,fg,true);if(sub!=null&&!sub.isEmpty()){space(body,4);add(body,sub,13,muted,false);}space(body,11);
 }
 private TextView action(LinearLayout parent,String title,boolean primary,Runnable run){
  TextView t=label(title,15,primary?onAccent:accent,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(13),dp(12),dp(13));t.setMinHeight(dp(50));
  t.setBackground(ripple(primary?accent:selected,18));t.setFocusable(true);t.setOnClickListener(v->run.run());parent.addView(t,lp(-1,-2));return t;
 }
 private void buildListen(){
  header("Feel the sound","Audio-driven haptics",true);
  LinearLayout hero=card(body);
  LinearLayout top=horizontal();status=label("Ready",16,fg,true);top.addView(status,new LinearLayout.LayoutParams(0,-2,1f));
  aiStatus=label("AI standby",11,accent,true);aiStatus.setGravity(Gravity.CENTER);aiStatus.setPadding(dp(9),dp(6),dp(9),dp(6));aiStatus.setBackground(shape(selected,20));top.addView(aiStatus,lp(-2,-2));hero.addView(top,lp(-1,-2));space(hero,7);
  detail=add(hero,"Start a listening session",13,muted,false);space(hero,12);
  signal=new SignalView(this,accent,fg,muted,line,subtle);hero.addView(signal,lp(-1,dp(214)));
  levelLabel=label("Input level · 0%",12,muted,true);levelLabel.setGravity(Gravity.CENTER);hero.addView(levelLabel,lp(-1,-2));space(hero,14);
  power=action(hero,"Start listening",true,this::toggleCapture);
  space(body,12);
  LinearLayout summary=card(body);
  LinearLayout rr=horizontal();rr.addView(icon(R.drawable.ic_wave,accent,23));LinearLayout info=vertical();info.setPadding(dp(10),0,0,0);rr.addView(info,new LinearLayout.LayoutParams(0,-2,1f));
  add(info,"Latest AI result",12,muted,true);space(info,4);event=add(info,"No event",17,fg,true);event.setMaxLines(3);
  summary.addView(rr,lp(-1,-2));space(summary,12);divider(summary);space(summary,12);
  pulseStatus=add(summary,"0 vibration requests",13,muted,false);
  space(body,22);sectionTitle("Audio source","Choose how Sonapt receives sound.");
  LinearLayout source=card(body);sourceChoices=vertical();source.addView(sourceChoices,lp(-1,-2));renderSources();
  sourceStatus=add(source,"",12,muted,false);
  space(body,22);sectionTitle("Sound profile","Choose a profile for your content.");
  profileGrid();
  space(body,18);
  LinearLayout privacy=horizontal();privacy.addView(icon(R.drawable.ic_shield,accent,20));
  TextView p=label("Offline AI · Speech "+(prefs.getBoolean("lab_speech",true)?"on":"relaxed")+" · Music "+(prefs.getBoolean("lab_music",true)?"on":"relaxed"),12,muted,true);p.setPadding(dp(8),0,0,0);privacy.addView(p,new LinearLayout.LayoutParams(0,-2,1f));body.addView(privacy,lp(-1,-2));
 }
 private void renderSources(){
  if(sourceChoices==null)return;
  sourceChoices.removeAllViews();
  option(sourceChoices,"Internal audio","Sound from apps and videos",R.drawable.ic_headphones,internal,()->chooseSource(true));
  space(sourceChoices,8);
  option(sourceChoices,"Microphone","Sound around the phone",R.drawable.ic_mic,!internal,()->chooseSource(false));
  space(sourceChoices,10);
 }
 private void chooseSource(boolean wantInternal){
  if(CaptureService.active||starting||pending){toast("Stop listening before changing the source.");return;}
  internal=wantInternal;prefs.edit().putBoolean("internal",internal).apply();renderSources();updateLive();
 }
 private void option(LinearLayout parent,String title,String subtitle,int drawable,boolean chosen,Runnable run){
  LinearLayout row=horizontal();row.setPadding(dp(12),dp(11),dp(12),dp(11));row.setMinimumHeight(dp(62));row.setBackground(ripple(chosen?selected:subtle,16));
  row.addView(icon(drawable,chosen?accent:muted,24));LinearLayout txt=vertical();txt.setPadding(dp(12),0,dp(8),0);row.addView(txt,new LinearLayout.LayoutParams(0,-2,1f));
  add(txt,title,14,fg,true);space(txt,4);add(txt,subtitle,12,muted,false);
  row.addView(icon(chosen?R.drawable.ic_checked:R.drawable.ic_circle,chosen?accent:muted,20));
  row.setFocusable(true);row.setSelected(chosen);row.setContentDescription(title+(chosen?", selected":""));row.setOnClickListener(v->run.run());parent.addView(row,lp(-1,-2));
 }
 private void profileGrid(){
  Detector.Mode[] modes=Detector.Mode.values();String current=prefs.getString("mode","WUXIA");
  for(int i=0;i<modes.length;i+=2){
   LinearLayout row=horizontal();
   for(int j=i;j<i+2;j++){
    if(j>=modes.length){row.addView(new View(this),new LinearLayout.LayoutParams(0,dp(100),1f));break;}
    Detector.Mode mode=modes[j];boolean active=mode.name().equals(current);
    LinearLayout tile=vertical();tile.setPadding(dp(13),dp(13),dp(13),dp(13));tile.setBackground(ripple(active?selected:surface,20));tile.setMinimumHeight(dp(107));
    LinearLayout tr=horizontal();tr.addView(icon(modeIcon(mode),active?accent:muted,24));View spacer=new View(this);tr.addView(spacer,new LinearLayout.LayoutParams(0,1,1f));
    if(active)tr.addView(icon(R.drawable.ic_checked,accent,19));tile.addView(tr,lp(-1,-2));
    space(tile,9);add(tile,modeTitle(mode),15,fg,true);space(tile,4);add(tile,modeDescription(mode),11,muted,false);
    tile.setSelected(active);tile.setContentDescription(modeTitle(mode)+(active?", selected":""));tile.setFocusable(true);tile.setOnClickListener(v->{prefs.edit().putString("mode",mode.name()).apply();int y=scroll.getScrollY();showPage(LISTEN);scroll.post(()->scroll.scrollTo(0,y));});
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);p.setMargins(j==i?0:dp(5),0,j==i?dp(5):0,0);row.addView(tile,p);
   }
   body.addView(row,lp(-1,-2));space(body,9);
  }
 }
 private int modeIcon(Detector.Mode m){switch(m){case CINEMA:return R.drawable.ic_film;case WUXIA:return R.drawable.ic_spark;case GAMING:return R.drawable.ic_game;case BASS:return R.drawable.ic_wave;default:return R.drawable.ic_listen;}}
 private String modeTitle(Detector.Mode m){switch(m){case CINEMA:return "Cinema";case WUXIA:return "Wuxia";case GAMING:return "Gaming";case BASS:return "Bass";default:return "Adaptive";}}
 private String modeDescription(Detector.Mode m){switch(m){case CINEMA:return "Action & thunder";case WUXIA:return "Swords & energy";case GAMING:return "Game effects";case BASS:return "Confirmed impacts";default:return "Mixed content";}}
 private void buildHaptics(){
  header("Haptic Lab","Tune your audio-haptic response.",false);
  sectionTitle("Response mode","Choose how quickly and conservatively effects are detected.");
  LinearLayout response=card(body);
  LabConfig config=LabPreferences.read(prefs);
  for(LabConfig.Response r:LabConfig.Response.values()){
   String desc;
   switch(r){case PRECISION:desc="AI confirmation first · stricter filter";break;case IMMERSIVE:desc="More effects · relaxed threshold";break;case ULTRA_FAST:desc="80 ms AI hop · drops late effects";break;default:desc="Balanced accuracy and response";}
   option(response,r.title,desc,R.drawable.ic_wave,config.response()==r,()->{prefs.edit().putString("response",r.name()).apply();showPage(HAPTICS);});space(response,8);
  }
  space(body,20);
  sectionTitle("Tuning",null);LinearLayout tuning=card(body);
  slider(tuning,"Intensity","Dynamic vibration strength","intensity",65,0,100,"%");
  divider(tuning);space(tuning,16);
  slider(tuning,"AI sensitivity","Higher detects more effects, with more false positives.","sensitivity",65,0,100,"%");
  divider(tuning);space(tuning,16);
  slider(tuning,"Minimum interval","Shorter intervals allow rapid combat impacts.","cooldown",80,65,500," ms");
  space(body,20);sectionTitle("Advanced shaping","50% is the original v0.6 response.");LinearLayout advanced=card(body);
  slider(advanced,"Impact boost","Increase or soften punches, shots and explosions.","lab_impact",50,0,100,"%");
  divider(advanced);space(advanced,12);
  slider(advanced,"Bass boost","Adjust low-frequency weight.","lab_bass",50,0,100,"%");
  divider(advanced);space(advanced,12);
  slider(advanced,"Sharpness","Shorter, crisper attack at higher values.","lab_sharpness",50,0,100,"%");
  divider(advanced);space(advanced,12);
  slider(advanced,"Dynamic range","Higher values distinguish weak and strong effects more.","lab_range",50,0,100,"%");
  divider(advanced);space(advanced,12);
  slider(advanced,"Decay / sustain","Adjust the length and strength of the tail.","lab_decay",50,0,100,"%");
  divider(advanced);space(advanced,12);
  slider(advanced,"Transient sensitivity","Adjust DSP onset detection independently.","lab_transient",50,0,100,"%");
  space(body,20);sectionTitle("Suppression","Disabling a filter may allow dialogue or music to trigger effects.");
  LinearLayout filters=card(body);
  labSwitch(filters,"Speech suppression","lab_speech");space(filters,8);divider(filters);space(filters,8);
  labSwitch(filters,"Music suppression","lab_music");space(filters,12);
  add(filters,"Even when relaxed, effects still require AI evidence. Strong dialogue and music retain a safety veto.",12,muted,false);
  space(body,12);action(body,"Reset Haptic Lab",false,()->new AlertDialog.Builder(this).setTitle("Reset Haptic Lab?").setMessage("Restore Balanced mode, 50% shaping, 65% intensity and AI sensitivity, 80 ms interval and both filters.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{LabPreferences.reset(prefs);showPage(HAPTICS);}).show());
  space(body,22);sectionTitle("Effect preview","Tap to preview the adaptive effect on your motor.");
  LinearLayout preview=card(body);
  for(Detector.Kind k:Detector.Kind.values()){
   LinearLayout row=horizontal();row.setPadding(dp(4),dp(12),dp(4),dp(12));row.setMinimumHeight(dp(57));row.setBackground(ripple(surface,14));row.addView(icon(R.drawable.ic_wave,accent,23));
   LinearLayout desc=vertical();desc.setPadding(dp(13),0,dp(8),0);row.addView(desc,new LinearLayout.LayoutParams(0,-2,1f));add(desc,effectTitle(k),15,fg,true);space(desc,3);add(desc,effectDescription(k),12,muted,false);
   row.addView(icon(R.drawable.ic_play,accent,23));row.setFocusable(true);row.setContentDescription("Preview "+effectTitle(k));row.setOnClickListener(v->{
    if(CaptureService.active){toast("Stop listening to preview an effect.");return;}
    int strength=prefs.getInt("intensity",65);if(strength==0){toast("Increase intensity to preview.");return;}
    haptics.preview(k,strength,LabPreferences.read(prefs));
   });preview.addView(row,lp(-1,-2));if(k!=Detector.Kind.BASS)divider(preview);
  }
  space(body,14);add(body,haptics.capabilities()+" · Preview depends on your device vibration settings.",12,muted,false);
 }
 private void labSwitch(LinearLayout parent,String title,String key){
  Switch toggle=new Switch(this);toggle.setText(title);toggle.setTextColor(fg);toggle.setTextSize(15);toggle.setMinHeight(dp(48));toggle.setChecked(prefs.getBoolean(key,true));parent.addView(toggle,lp(-1,-2));toggle.setOnCheckedChangeListener((b,on)->prefs.edit().putBoolean(key,on).apply());
 }
 private String effectTitle(Detector.Kind k){switch(k){case EXPLOSION:return "Explosion";case SHOT:return "Gunshot";case SWISH:return "Sword swish";case ENERGY:return "Energy surge";case IMPACT:return "Impact";case THUNDER:return "Thunder";default:return "Bass pulse";}}
 private String effectDescription(Detector.Kind k){switch(k){case EXPLOSION:return "Strong impact, fading tail";case SHOT:return "Short and sharp";case SWISH:return "Quick rising pulse";case ENERGY:return "Build-up and release";case IMPACT:return "Compact strike";case THUNDER:return "Rolling pulses";default:return "Deep rhythmic pulse";}}
 private void slider(LinearLayout parent,String title,String description,String key,int def,int min,int max,String suffix){
  int saved=Math.max(min,Math.min(max,prefs.getInt(key,def)));
  if(prefs.getInt(key,def)!=saved)prefs.edit().putInt(key,saved).apply();
  LinearLayout row=horizontal();row.addView(label(title,16,fg,true),new LinearLayout.LayoutParams(0,-2,1f));TextView value=label(saved+suffix,16,accent,true);row.addView(value,lp(-2,-2));parent.addView(row,lp(-1,-2));space(parent,5);add(parent,description,12,muted,false);space(parent,8);
  SeekBar bar=new SeekBar(this);bar.setMax(max-min);bar.setProgress(saved-min);bar.setProgressTintList(ColorStateList.valueOf(accent));bar.setProgressBackgroundTintList(ColorStateList.valueOf(line));bar.setThumbTintList(ColorStateList.valueOf(accent));bar.setContentDescription(title);
  parent.addView(bar,lp(-1,dp(40)));bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   @Override public void onStartTrackingTouch(SeekBar b){}
   @Override public void onStopTrackingTouch(SeekBar b){}
   @Override public void onProgressChanged(SeekBar b,int n,boolean user){int v=n+min;value.setText(v+suffix);if(user)prefs.edit().putInt(key,v).apply();}
  });space(parent,8);
 }
 private void buildSettings(){
  header("Settings","Your Sonapt experience.",false);
  sectionTitle("Appearance",null);LinearLayout appearance=card(body);
  String current=prefs.getString("appearance",prefs.contains("dark")?(prefs.getBoolean("dark",true)?"dark":"light"):"system");
  String[] keys={"system","light","dark"},names={"Follow system","Light","Dark"},subs={"Match ColorOS appearance","Bright, clean surfaces","Low-light comfort"};
  int[] icons={R.drawable.ic_settings,R.drawable.ic_sun,R.drawable.ic_moon};
  for(int i=0;i<keys.length;i++){String k=keys[i];option(appearance,names[i],subs[i],icons[i],current.equals(k),()->{prefs.edit().putString("appearance",k).apply();recreate();});if(i<2)space(appearance,8);}
  space(body,22);sectionTitle("Audio intelligence",null);LinearLayout ai=card(body);
  settingLine(ai,R.drawable.ic_shield,"Speech & music filtering","Speech "+(prefs.getBoolean("lab_speech",true)?"on":"relaxed")+" · Music "+(prefs.getBoolean("lab_music",true)?"on":"relaxed"));
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_wave,"Hybrid DSP + YAMNet","10 ms DSP · "+LabPreferences.read(prefs).response().hopMs+" ms AI hop · offline");
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_tune,"Dynamic Haptic Engine",haptics.capabilities());
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_wave,"ImpactNet prototype","80 ms · synthetic-trained · "+CaptureService.impactStatus);
  space(body,22);sectionTitle("Performance","Local diagnostics for the current or last session.");LinearLayout perf=card(body);
  Switch economy=new Switch(this);economy.setText("Adaptive idle economy");economy.setTextColor(fg);economy.setTextSize(15);economy.setChecked(prefs.getBoolean("adaptive_idle",true));perf.addView(economy,lp(-1,-2));economy.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("adaptive_idle",on).apply());
  space(perf,8);add(perf,"Reduces AI window scheduling only during near-silence. Normal audio wakes the engine immediately.",12,muted,false);space(perf,12);
  action(perf,"Session benchmark",true,this::showBenchmark);space(perf,8);add(perf,"CPU, RAM, inference, dispatch and dropped work. No audio is recorded.",12,muted,false);
  space(body,22);sectionTitle("Software update",null);LinearLayout updates=card(body);
  settingLine(updates,R.drawable.ic_update,"Sonapt "+updater.version(),"Installed version");space(updates,13);
  action(updates,"Check for updates",true,()->updater.check());space(updates,8);action(updates,"Install downloaded update",false,()->updater.installDownloaded());space(updates,10);
  add(updates,"Android confirms installation. In-place updates require the same package and signing certificate.",12,muted,false);
  space(body,22);sectionTitle("About",null);LinearLayout about=card(body);
  settingLine(about,R.drawable.ic_listen,"Sonapt","Don't just hear it. Feel it.");space(about,12);divider(about);space(about,12);
  action(about,"GitHub repository",false,()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/BunnyBubui/Sonapt")));}catch(Exception e){toast("Browser unavailable");}});space(about,10);
  add(about,"Audio is processed in memory. No recordings or analytics. Internet is used only when checking or downloading updates.",12,muted,false);
 }
 private void showBenchmark(){
  String report=CaptureService.performanceReport();
  new AlertDialog.Builder(this).setTitle("Session benchmark").setMessage(report).setNegativeButton("Close",null).setNeutralButton("Refresh",(d,w)->showBenchmark()).setPositiveButton("Copy report",(d,w)->{android.content.ClipboardManager cb=getSystemService(android.content.ClipboardManager.class);if(cb!=null){cb.setPrimaryClip(android.content.ClipData.newPlainText("Sonapt benchmark",report));toast("Benchmark copied");}}).show();
 }
 private void settingLine(LinearLayout parent,int res,String title,String subtitle){
  LinearLayout r=horizontal();r.addView(icon(res,accent,24));LinearLayout info=vertical();info.setPadding(dp(12),0,0,0);r.addView(info,new LinearLayout.LayoutParams(0,-2,1f));add(info,title,15,fg,true);space(info,4);add(info,subtitle,12,muted,false);parent.addView(r,lp(-1,-2));
 }
 private void updateLive(){
  boolean active=CaptureService.active;if(active)starting=false;if(starting&&SystemClock.elapsedRealtime()-startAt>3500)starting=false;
  if(page!=LISTEN||status==null)return;
  status.setText(active?"Listening":starting?"Starting…":"Ready");
  boolean error=CaptureService.status.startsWith("Error")||CaptureService.status.startsWith("Capture ended");
  detail.setText(active?(CaptureService.internalSource?"Internal audio":"Microphone")+" · "+modeTitle(Detector.Mode.valueOf(prefs.getString("mode","WUXIA")))+" · "+LabPreferences.read(prefs).response().title:error?CaptureService.status:starting?"Connecting audio capture":"Start a listening session");
  aiStatus.setText(active?(CaptureService.modelReady?"AI active":"Loading AI"):"AI standby");
  event.setText(CaptureService.event);pulseStatus.setText(CaptureService.pulseCount+" vibration requests this session"+(CaptureService.lastDecisionMs>=0?"\nLast dispatch: "+CaptureService.lastDecisionMs+" ms (software)":"")+(CaptureService.lastInferenceMs>=0?" · AI "+CaptureService.lastInferenceMs+" ms":"")+"\nOutput: "+CaptureService.hapticBackend+"\nImpactNet: "+CaptureService.impactHint+" · "+CaptureService.impactRescues+" assisted"+"\nScheduler: "+CaptureService.powerState);
  float level=active?CaptureService.level:0f;levelLabel.setText("Input level · "+Math.round(level*100)+"%");
  signal.setReading(level,active,CaptureService.lastHaptic);
  String text=active?"Stop listening":starting?"Starting…":"Start listening";
  if(!text.contentEquals(power.getText()))power.setText(text);
  power.setEnabled(!starting&&!pending);power.setAlpha(power.isEnabled()?1f:.65f);
  sourceStatus.setText(active?"Stop the session to change audio source.":"Some protected media apps may block capture.");
 }
 private void toggleCapture(){
  if(CaptureService.active){stopService(new Intent(this,CaptureService.class));return;}
  if(!starting)ask();
 }
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 private void ask(){
  if(pending)return;pending=true;
  if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},10);return;}proceed();
 }
 private void proceed(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},11);return;}choose();}
 private void choose(){
  try{if(internal)startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),20);else launch(null);}
  catch(Exception e){pending=false;toast("Capture permission unavailable");}
 }
 private void launch(Intent data){
  pending=false;starting=true;startAt=SystemClock.elapsedRealtime();
  Intent i=new Intent(this,CaptureService.class).setAction(CaptureService.START).putExtra("internal",data!=null);if(data!=null)i.putExtra("consent",data);
  try{startForegroundService(i);}catch(Exception e){starting=false;toast("Unable to start: "+e.getMessage());}
 }
 @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(code==10){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)proceed();else{pending=false;toast("Audio permission required");}}else if(code==11)choose();}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==20){if(result==RESULT_OK&&data!=null)launch(data);else pending=false;}}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("page",page);b.putBoolean("pending",pending);b.putBoolean("starting",starting);b.putLong("startAt",startAt);}
 @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}
