package com.app.sonapt;

import android.Manifest;
import android.animation.ValueAnimator;
import android.app.Activity;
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
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class MainActivity extends Activity {
 private static final int LISTEN=0,HAPTICS=1,GLOW=2,SETTINGS=3,TABS=4;
 private static final String SPACER="space";
 private int page=LISTEN,pageToken;
 private Palette pal;
 private int bg,surface,subtle,accent,onAccent,fg,muted,line,selected,pulse,onPulse;
 private boolean dark,internal=true,pending=false,starting=false,powerOn=false,aiOn=false;
 private long startAt;
 private SharedPreferences prefs;
 private Haptics haptics;
 private Updater updater;
 private LinearLayout shell,body;
 private FrameLayout dockHost,dock;
 private View indicator;
 private final ImageView[] navIcons=new ImageView[TABS];
 private final TextView[] navCaps=new TextView[TABS];
 private final float[] navT=new float[TABS];
 private ValueAnimator navAnim,powerAnim,aiAnim;
 private ScrollView scroll;
 private TextView status,detail,event,sourceStatus,aiStatus,pulseStatus,levelLabel,power;
 private GradientDrawable powerBg,aiBg;
 private SignalView signal;
 private LinearLayout sourceChoices;
 private GlowView glowPreview;
 private TextView previewNote;
 private TextView glowAllow,pictureNote;
 private Boolean glowAllowShown;
 private List<ChoiceView> profileTiles;
 private Detector.Mode[] profileModes;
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
  palette();buildShell();selectNav(page,false);
  if(saved==null)handler.postDelayed(()->{if(!isFinishing()&&!isDestroyed())updater.autoCheck(prefs);},3000);
  boolean wipe=ThemeWipe.pending();
  if(saved==null&&!wipe&&!Motion.reduced(this)){
   Intro.play(this,pal,()->{if(isDestroyed())return;buildPage(0,0,true);Motion.rise(dockHost,60,dp(24));});
  }else{
   buildPage(0,0,saved==null&&!wipe);
   if(wipe)ThemeWipe.play(this);
  }
 }
 private boolean resolveDark(){
  String appearance=prefs.getString("appearance",prefs.contains("dark")?(prefs.getBoolean("dark",true)?"dark":"light"):"system");
  if("dark".equals(appearance))return true;
  if("light".equals(appearance))return false;
  return (getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
 }
 private void palette(){
  pal=Palette.of(dark);
  bg=pal.bg;surface=pal.surface;subtle=pal.subtle;accent=pal.accent;onAccent=pal.onAccent;fg=pal.fg;muted=pal.muted;line=pal.line;selected=pal.selected;pulse=pal.pulse;onPulse=pal.onPulse;
 }
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private GradientDrawable outlined(int color,int radius){GradientDrawable d=shape(color,radius);d.setStroke(Math.max(1,dp(1)),line);return d;}
 private RippleDrawable ripple(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(dark?0x26FFFFFF:0x14006B84),shape(color,radius),shape(Color.WHITE,radius));}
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
 private void space(LinearLayout p,int size){View v=new View(this);v.setTag(SPACER);p.addView(v,lp(-1,dp(size)));}
 private void divider(LinearLayout p){View v=new View(this);v.setBackgroundColor(line);p.addView(v,lp(-1,dp(1)));}
 private ImageView icon(int res,int color,int size){
  ImageView i=new ImageView(this);i.setImageResource(res);i.setColorFilter(color);i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  i.setScaleType(ImageView.ScaleType.FIT_CENTER);i.setLayoutParams(lp(dp(size),dp(size)));return i;
 }

 // ---------- Shell, bottom dock, page changes ----------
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
  buildDock();
  shell.requestApplyInsets();
 }
 /** Floating bottom bar. One capsule slides under the chosen tab instead of the tabs being redrawn. */
 private void buildDock(){
  dockHost=new FrameLayout(this);dockHost.setPadding(dp(14),dp(4),dp(14),dp(10));
  dock=new FrameLayout(this);dock.setBackground(outlined(surface,32));
  // A bare View fills whatever space it is offered, so a match-parent indicator would stretch this wrap-content dock
  // over the whole screen. It reports zero size until the dock's own height is known, then takes it.
  indicator=new View(this){@Override protected void onMeasure(int widthSpec,int heightSpec){
   setMeasuredDimension(MeasureSpec.getMode(widthSpec)==MeasureSpec.EXACTLY?MeasureSpec.getSize(widthSpec):0,MeasureSpec.getMode(heightSpec)==MeasureSpec.EXACTLY?MeasureSpec.getSize(heightSpec):0);
  }};
  indicator.setBackground(shape(selected,26));
  FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(0,-1);ip.setMargins(dp(6),dp(6),0,dp(6));dock.addView(indicator,ip);
  LinearLayout items=horizontal();items.setPadding(dp(6),dp(6),dp(6),dp(6));
  String[] names={"Listen","Haptics","Glow","Settings"};int[] icons={R.drawable.ic_listen,R.drawable.ic_tune,R.drawable.ic_glow,R.drawable.ic_settings};
  for(int i=0;i<TABS;i++){
   final int tab=i;
   LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setMinimumHeight(dp(56));item.setPadding(dp(3),dp(6),dp(3),dp(6));
   navIcons[i]=icon(icons[i],muted,23);item.addView(navIcons[i]);space(item,3);
   navCaps[i]=label(names[i],12,muted,true);navCaps[i].setGravity(Gravity.CENTER);item.addView(navCaps[i],lp(-1,-2));
   item.setContentDescription(names[i]);item.setFocusable(true);item.setOnClickListener(v->switchPage(tab));Motion.press(item,true);
   item.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setSelected(page==tab);}});
   items.addView(item,new LinearLayout.LayoutParams(0,-2,1f));
  }
  dock.addView(items,new FrameLayout.LayoutParams(-1,-2));
  dockHost.addView(dock,new FrameLayout.LayoutParams(-1,-2));
  shell.addView(dockHost,lp(-1,-2));
  dock.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol)placeIndicator(page);});
 }
 private float itemWidth(){return (dock.getWidth()-dp(12))/(float)TABS;}
 private void placeIndicator(int tab){
  if(dock.getWidth()<=0)return;
  FrameLayout.LayoutParams ip=(FrameLayout.LayoutParams)indicator.getLayoutParams();
  int w=Math.round(itemWidth());
  if(ip.width!=w){ip.width=w;indicator.setLayoutParams(ip);}
  indicator.setTranslationX(itemWidth()*tab);
 }
 private void applyNav(){
  for(int i=0;i<TABS;i++){int c=Palette.mix(muted,accent,navT[i]);navIcons[i].setColorFilter(c);navCaps[i].setTextColor(c);}
 }
 private void selectNav(int tab,boolean animate){
  float[] from=navT.clone(),to=new float[TABS];to[tab]=1f;
  if(navAnim!=null)navAnim.cancel();
  if(!animate||Motion.reduced(this)||dock.getWidth()<=0){
   for(int i=0;i<TABS;i++)navT[i]=to[i];
   applyNav();placeIndicator(tab);return;
  }
  float fromX=indicator.getTranslationX(),toX=itemWidth()*tab;
  navAnim=ValueAnimator.ofFloat(0f,1f);navAnim.setDuration(460);navAnim.setInterpolator(new LinearInterpolator());
  navAnim.addUpdateListener(a->{
   float f=a.getAnimatedFraction();
   indicator.setTranslationX(fromX+(toX-fromX)*Motion.POP.getInterpolation(f));
   indicator.setScaleX(1f+.1f*(float)Math.sin(Math.PI*f));
   float c=Motion.EASE.getInterpolation(Math.min(1f,f*1.4f));
   for(int i=0;i<TABS;i++)navT[i]=from[i]+(to[i]-from[i])*c;
   applyNav();
  });
  navAnim.start();
  Motion.pop(navIcons[tab],1.22f);
 }
 private void detachLive(){status=detail=event=sourceStatus=aiStatus=pulseStatus=levelLabel=power=null;signal=null;sourceChoices=null;powerBg=aiBg=null;powerOn=false;aiOn=false;glowPreview=null;previewNote=null;glowAllow=null;pictureNote=null;glowAllowShown=null;profileTiles=null;profileModes=null;}
 private void inflate(){
  detachLive();
  scroll.removeAllViews();body=vertical();body.setPadding(dp(20),dp(18),dp(20),dp(24));scroll.addView(body,lp(-1,-2));
  switch(page){case HAPTICS:buildHaptics();break;case GLOW:buildGlow();break;case SETTINGS:buildSettings();break;default:buildListen();}
 }
 /** Builds the current page. With [animate] the page slides in a little and its blocks rise one after another. */
 private void buildPage(int dir,long delay,boolean animate){
  inflate();scroll.scrollTo(0,0);
  if(animate&&!Motion.reduced(this)){
   body.setTranslationX(dir*dp(18));Motion.anim(body).translationX(0f).setInterpolator(Motion.SOFT).setDuration(480).start();
   int n=0;
   for(int i=0;i<body.getChildCount()&&n<12;i++){
    View v=body.getChildAt(i);
    if(SPACER.equals(v.getTag()))continue;
    Motion.rise(v,delay+Math.min(n*38L,360L),dp(18));n++;
   }
  }
  updateLive();
 }
 private void switchPage(int next){
  if(next==page)return;
  final int dir=next>page?1:-1,token=++pageToken;
  page=next;selectNav(next,true);detachLive();
  View old=body;
  Runnable build=()->{if(token==pageToken)buildPage(dir,0,true);};
  if(old==null||Motion.reduced(this)){build.run();return;}
  Motion.anim(old).alpha(0f).translationX(-dir*dp(16)).setInterpolator(Motion.EASE).setDuration(110).withEndAction(build).start();
 }
 /** Rebuilds the page in place (after a reset, say), keeping the scroll position. */
 private void rebuildPage(){
  int y=scroll.getScrollY();
  inflate();
  body.setAlpha(0f);Motion.anim(body).alpha(1f).setInterpolator(Motion.EASE).setDuration(240).start();
  scroll.post(()->scroll.scrollTo(0,y));
  updateLive();
 }

 // ---------- Building blocks ----------
 private void header(String title,String sub,boolean brand){
  LinearLayout row=horizontal();LinearLayout left=vertical();row.addView(left,new LinearLayout.LayoutParams(0,-2,1f));
  if(brand){
   LinearLayout mark=horizontal();
   mark.addView(new SonaptLogoView(this,pal,11f,1.45f),lp(dp(26),dp(26)));
   TextView word=label("SONAPT",13,accent,true);word.setLetterSpacing(.2f);word.setPadding(dp(8),0,0,0);mark.addView(word,lp(-2,-2));
   left.addView(mark,lp(-1,-2));space(left,9);
  }
  TextView headline=add(left,title,32,fg,true);headline.setLetterSpacing(-.01f);space(left,5);add(left,sub,13,muted,false);
  if(brand){
   TextView v=label("v"+updater.version(),12,accent,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(11),dp(7),dp(11),dp(7));v.setBackground(shape(selected,18));row.addView(v,lp(-2,-2));
  }
  body.addView(row,lp(-1,-2));space(body,20);
 }
 private LinearLayout card(LinearLayout parent){
  LinearLayout c=vertical();c.setPadding(dp(16),dp(16),dp(16),dp(16));c.setBackground(outlined(surface,24));
  parent.addView(c,lp(-1,-2));return c;
 }
 private void sectionTitle(String title,String sub){
  LinearLayout block=vertical();add(block,title,19,fg,true);
  if(sub!=null&&!sub.isEmpty()){space(block,4);add(block,sub,13,muted,false);}
  body.addView(block,lp(-1,-2));space(body,11);
 }
 private TextView action(LinearLayout parent,String title,boolean primary,Runnable run){
  TextView t=label(title,15,primary?onAccent:accent,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(12),dp(13),dp(12),dp(13));t.setMinHeight(dp(50));
  t.setBackground(ripple(primary?accent:selected,18));t.setFocusable(true);t.setOnClickListener(v->run.run());Motion.press(t,true);parent.addView(t,lp(-1,-2));return t;
 }
 /** Changes text with a short fade. Skipped when nothing changed, or while the view is hidden. */
 private void swap(TextView t,String s){
  if(s.equals(t.getTag()))return;
  t.setTag(s);
  if(s.contentEquals(t.getText()))return;
  if(Motion.reduced(this)||!t.isShown()){t.setText(s);return;}
  Motion.anim(t).alpha(0f).setInterpolator(Motion.EASE).setDuration(70).withEndAction(()->{
   if(!s.equals(t.getTag()))return;
   t.setText(s);Motion.anim(t).alpha(1f).setInterpolator(Motion.SOFT).setDuration(180).start();
  }).start();
 }
 /** For text that changes many times a second: no fade out, just a soft flash in. */
 private void flash(TextView t,String s){
  if(s.equals(t.getText().toString()))return;
  t.setText(s);
  if(Motion.reduced(this)||!t.isShown())return;
  t.setAlpha(.4f);Motion.anim(t).alpha(1f).setInterpolator(Motion.SOFT).setDuration(260).start();
 }
 private void setPowerStyle(boolean stop){
  if(powerOn==stop||powerBg==null||power==null)return;
  powerOn=stop;
  int fromBg=stop?accent:pulse,toBg=stop?pulse:accent,fromText=stop?onAccent:onPulse,toText=stop?onPulse:onAccent;
  if(powerAnim!=null)powerAnim.cancel();
  powerAnim=Motion.run(this,300,f->{if(powerBg!=null&&power!=null){powerBg.setColor(Palette.mix(fromBg,toBg,f));power.setTextColor(Palette.mix(fromText,toText,f));}});
 }
 private void setAiStyle(boolean on){
  if(aiOn==on||aiBg==null||aiStatus==null)return;
  aiOn=on;
  int fromBg=on?selected:accent,toBg=on?accent:selected,fromText=on?accent:onAccent,toText=on?onAccent:accent;
  if(aiAnim!=null)aiAnim.cancel();
  aiAnim=Motion.run(this,300,f->{if(aiBg!=null&&aiStatus!=null){aiBg.setColor(Palette.mix(fromBg,toBg,f));aiStatus.setTextColor(Palette.mix(fromText,toText,f));}});
 }

 // ---------- Listen ----------
 private void buildListen(){
  header("Feel the sound","Audio-driven haptics",true);
  LinearLayout hero=card(body);
  LinearLayout top=horizontal();status=label("Ready",16,fg,true);top.addView(status,new LinearLayout.LayoutParams(0,-2,1f));
  aiStatus=label("AI standby",11,accent,true);aiStatus.setGravity(Gravity.CENTER);aiStatus.setPadding(dp(9),dp(6),dp(9),dp(6));aiBg=shape(selected,20);aiStatus.setBackground(aiBg);top.addView(aiStatus,lp(-2,-2));hero.addView(top,lp(-1,-2));space(hero,7);
  detail=add(hero,"Start a listening session",13,muted,false);space(hero,12);
  signal=new SignalView(this,pal);hero.addView(signal,lp(-1,dp(214)));
  levelLabel=label("Input level 0%",12,muted,true);levelLabel.setGravity(Gravity.CENTER);hero.addView(levelLabel,lp(-1,-2));space(hero,14);
  power=action(hero,"Start listening",true,this::toggleCapture);
  powerBg=(GradientDrawable)((RippleDrawable)power.getBackground()).getDrawable(0);
  if(CaptureService.active){powerOn=true;powerBg.setColor(pulse);power.setTextColor(onPulse);aiOn=CaptureService.modelReady;if(aiOn){aiBg.setColor(accent);aiStatus.setTextColor(onAccent);}}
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
  LinearLayout profiles=vertical();body.addView(profiles,lp(-1,-2));profileGrid(profiles);
  space(body,18);
  LinearLayout privacy=horizontal();privacy.addView(icon(R.drawable.ic_shield,accent,20));
  TextView p=label("Offline AI, speech "+(prefs.getBoolean("lab_speech",true)?"on":"relaxed")+", music "+(prefs.getBoolean("lab_music",true)?"on":"relaxed"),12,muted,true);p.setPadding(dp(8),0,0,0);privacy.addView(p,new LinearLayout.LayoutParams(0,-2,1f));body.addView(privacy,lp(-1,-2));
 }
 private void renderSources(){
  if(sourceChoices==null)return;
  sourceChoices.removeAllViews();
  List<ChoiceView> group=new ArrayList<>();
  option(sourceChoices,group,"Internal audio","Sound from apps and videos",R.drawable.ic_headphones,internal,()->chooseSource(true));
  space(sourceChoices,8);
  option(sourceChoices,group,"Microphone","Sound around the phone",R.drawable.ic_mic,!internal,()->chooseSource(false));
  space(sourceChoices,10);
 }
 private boolean chooseSource(boolean wantInternal){
  if(CaptureService.active||starting||pending){toast("Stop listening before changing the source.");return false;}
  internal=wantInternal;prefs.edit().putBoolean("internal",internal).apply();updateLive();return true;
 }
 /** One choice in a group. A tap fades this one to selected and the others back, without rebuilding the page. */
 private ChoiceView option(LinearLayout parent,List<ChoiceView> group,String title,String subtitle,int drawable,boolean chosen,BooleanSupplier run){
  ChoiceView row=new ChoiceView(this,pal,16,subtle,false);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
  row.setPadding(dp(12),dp(11),dp(12),dp(11));row.setMinimumHeight(dp(62));
  ImageView ic=icon(drawable,muted,24);row.addView(ic);
  LinearLayout txt=vertical();txt.setPadding(dp(12),0,dp(8),0);row.addView(txt,new LinearLayout.LayoutParams(0,-2,1f));
  add(txt,title,14,fg,true);space(txt,4);add(txt,subtitle,12,muted,false);
  ChoiceView.Mark mark=new ChoiceView.Mark(this,pal,true);row.addView(mark,lp(dp(20),dp(20)));
  row.bind(ic,mark);row.describe(title);row.setChosen(chosen,false);group.add(row);
  row.setOnClickListener(v->{
   if(row.chosen())return;
   if(run.getAsBoolean())for(ChoiceView c:group)c.setChosen(c==row,true);
  });
  Motion.press(row,true);parent.addView(row,lp(-1,-2));return row;
 }
 private void profileGrid(LinearLayout parent){
  Detector.Mode[] modes=Detector.Mode.values();String current=Detector.Mode.parse(prefs.getString("mode","WUXIA_CINEMA")).name();
  List<ChoiceView> tiles=new ArrayList<>();profileTiles=tiles;profileModes=modes;
  for(int i=0;i<modes.length;i+=2){
   LinearLayout row=horizontal();
   for(int j=i;j<i+2;j++){
    if(j>=modes.length)break;
    Detector.Mode mode=modes[j];boolean active=mode.name().equals(current);
    ChoiceView tile=new ChoiceView(this,pal,20,surface,true);tile.setOrientation(LinearLayout.VERTICAL);tile.setPadding(dp(13),dp(13),dp(13),dp(13));tile.setMinimumHeight(dp(107));
    LinearLayout tr=horizontal();ImageView ic=icon(modeIcon(mode),muted,24);tr.addView(ic);tr.addView(new View(this),new LinearLayout.LayoutParams(0,1,1f));
    ChoiceView.Mark mark=new ChoiceView.Mark(this,pal,false);tr.addView(mark,lp(dp(19),dp(19)));tile.addView(tr,lp(-1,-2));
    space(tile,9);add(tile,modeTitle(mode),15,fg,true);space(tile,4);add(tile,modeDescription(mode),11,muted,false);
    tile.bind(ic,mark);tile.describe(modeTitle(mode));tile.setChosen(active,false);tiles.add(tile);
    tile.setOnClickListener(v->{
     if(tile.chosen())return;
     prefs.edit().putString("mode",mode.name()).apply();
     for(ChoiceView c:tiles)c.setChosen(c==tile,true);
    });
    Motion.press(tile,true);
    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);boolean alone=i+1>=modes.length;p.setMargins(alone||j==i?0:dp(5),0,alone||j!=i?0:dp(5),0);row.addView(tile,p);
   }
   parent.addView(row,lp(-1,-2));space(parent,9);
  }
 }
 private int modeIcon(Detector.Mode m){switch(m){case WUXIA_CINEMA:return R.drawable.ic_film;case GAMING:return R.drawable.ic_game;case MUSIC:return R.drawable.ic_music;default:return R.drawable.ic_listen;}}
 private String modeTitle(Detector.Mode m){return ListenNotification.title(m);}
 private String modeDescription(Detector.Mode m){switch(m){case WUXIA_CINEMA:return "Swords, blasts, thunder";case GAMING:return "Fast game effects";case MUSIC:return "Beats and bass";default:return "Mixed content";}}

 // ---------- Haptics ----------
 private void buildHaptics(){
  header("Haptic Lab","Tune your audio-haptic response.",false);
  sectionTitle("Response mode","Choose how quickly and conservatively effects are detected.");
  LinearLayout response=card(body);
  LabConfig config=LabPreferences.read(prefs);
  List<ChoiceView> modes=new ArrayList<>();
  for(LabConfig.Response r:LabConfig.Response.values()){
   String desc;
   switch(r){case PRECISION:desc="AI confirmation first, stricter filter";break;case IMMERSIVE:desc="More effects, relaxed threshold";break;case ULTRA_FAST:desc="80 ms AI hop, drops late effects";break;default:desc="Balanced accuracy and response";}
   option(response,modes,r.title,desc,R.drawable.ic_wave,config.response()==r,()->{prefs.edit().putString("response",r.name()).apply();return true;});space(response,8);
  }
  space(body,20);
  sectionTitle("Catch every hit","When the AI is unsure under music, a loud sharp jump in the sound can still count as a hit.");
  LinearLayout catching=card(body);
  List<ChoiceView> catches=new ArrayList<>();
  String chosenCatch=HybridEngine.Catch.parse(prefs.getString("catch_hits","normal")).name().toLowerCase(java.util.Locale.ROOT);
  String[] catchKeys={"off","normal","high"},catchNames={"Off","Normal","High"},catchSubs={"Only hits the AI confirms","Strong jumps only. Skips very musical scenes.","Also clear but weaker jumps. More false hits."};
  for(int i=0;i<catchKeys.length;i++){
   String key=catchKeys[i];
   option(catching,catches,catchNames[i],catchSubs[i],R.drawable.ic_wave,chosenCatch.equals(key),()->{prefs.edit().putString("catch_hits",key).apply();return true;});space(catching,8);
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
  toggleRow(filters,"Speech suppression",null,"lab_speech",true);space(filters,8);divider(filters);space(filters,8);
  toggleRow(filters,"Music suppression",null,"lab_music",true);space(filters,12);
  add(filters,"Even when relaxed, effects still require AI evidence. Strong dialogue and music retain a safety veto.",12,muted,false);
  space(body,12);action(body,"Reset Haptic Lab",false,()->Dialogs.ask(this,pal,"Reset Haptic Lab?","Restore Balanced mode, 50% shaping, 65% intensity and AI sensitivity, 80 ms interval and both filters.","Reset","Cancel",()->{LabPreferences.reset(prefs);rebuildPage();}));
  space(body,22);sectionTitle("Effect preview","Tap to preview the adaptive effect on your motor.");
  LinearLayout preview=card(body);
  for(Detector.Kind k:Detector.Kind.values()){
   LinearLayout row=horizontal();row.setPadding(dp(4),dp(12),dp(4),dp(12));row.setMinimumHeight(dp(57));row.setBackground(ripple(surface,14));row.addView(icon(R.drawable.ic_wave,accent,23));
   LinearLayout desc=vertical();desc.setPadding(dp(13),0,dp(8),0);row.addView(desc,new LinearLayout.LayoutParams(0,-2,1f));add(desc,effectTitle(k),15,fg,true);space(desc,3);add(desc,effectDescription(k),12,muted,false);
   ImageView play=icon(R.drawable.ic_play,accent,23);row.addView(play);row.setFocusable(true);row.setContentDescription("Preview "+effectTitle(k));row.setOnClickListener(v->{
    if(CaptureService.active){toast("Stop listening to preview an effect.");return;}
    int strength=prefs.getInt("intensity",65);if(strength==0){toast("Increase intensity to preview.");return;}
    Motion.pop(play,1.35f);
    haptics.preview(k,strength,LabPreferences.read(prefs));
   });
   Motion.press(row,false);
   preview.addView(row,lp(-1,-2));if(k!=Detector.Kind.BASS)divider(preview);
  }
  space(body,14);add(body,haptics.capabilities()+". Preview depends on your device vibration settings.",12,muted,false);
 }
 /** A settings row with a spring switch. The whole row is the touch target. */
 private PillSwitch toggleRow(LinearLayout parent,String title,String sub,String key,boolean def){
  LinearLayout row=horizontal();row.setMinimumHeight(dp(52));row.setPadding(dp(2),dp(6),dp(2),dp(6));row.setBackground(ripple(Color.TRANSPARENT,14));
  LinearLayout txt=vertical();txt.setPadding(0,0,dp(12),0);row.addView(txt,new LinearLayout.LayoutParams(0,-2,1f));
  add(txt,title,15,fg,true);if(sub!=null){space(txt,3);add(txt,sub,12,muted,false);}
  PillSwitch sw=new PillSwitch(this,pal);sw.setChecked(prefs.getBoolean(key,def),false);row.addView(sw,lp(dp(50),dp(30)));
  row.setContentDescription(title);row.setFocusable(true);
  row.setAccessibilityDelegate(new View.AccessibilityDelegate(){@Override public void onInitializeAccessibilityNodeInfo(View host,AccessibilityNodeInfo info){super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName("android.widget.Switch");info.setCheckable(true);info.setChecked(sw.isChecked());}});
  row.setOnClickListener(v->{boolean on=!sw.isChecked();sw.setChecked(on,true);prefs.edit().putBoolean(key,on).apply();if("glow_color".equals(key)&&glowPreview!=null)glowPreview.setByEffect(on);if("glow_video".equals(key)&&glowPreview!=null)glowPreview.setFollowPicture(on);if("glow_direction".equals(key)&&glowPreview!=null)glowPreview.setDirection(on);if("glow_signature".equals(key)&&glowPreview!=null){glowPreview.setSignature(on);if(previewNote!=null)previewNote.setText(on?"Preview plays each effect in turn":"Preview with an explosion");}});
  Motion.press(row,true);parent.addView(row,lp(-1,-2));return sw;
 }
 private String effectTitle(Detector.Kind k){switch(k){case EXPLOSION:return "Explosion";case SHOT:return "Gunshot";case SWISH:return "Sword swish";case ENERGY:return "Energy surge";case IMPACT:return "Impact";case THUNDER:return "Thunder";default:return "Bass pulse";}}
 private String effectDescription(Detector.Kind k){switch(k){case EXPLOSION:return "Strong impact, fading tail";case SHOT:return "Short and sharp";case SWISH:return "Quick rising pulse";case ENERGY:return "Build-up and release";case IMPACT:return "Compact strike";case THUNDER:return "Rolling pulses";default:return "Deep rhythmic pulse";}}
 private void slider(LinearLayout parent,String title,String description,String key,int def,int min,int max,String suffix){
  int saved=Math.max(min,Math.min(max,prefs.getInt(key,def)));
  if(prefs.getInt(key,def)!=saved)prefs.edit().putInt(key,saved).apply();
  LinearLayout row=horizontal();row.addView(label(title,16,fg,true),new LinearLayout.LayoutParams(0,-2,1f));TextView value=label(saved+suffix,16,accent,true);row.addView(value,lp(-2,-2));parent.addView(row,lp(-1,-2));space(parent,5);add(parent,description,12,muted,false);space(parent,8);
  GlideSlider bar=new GlideSlider(this,pal,min,max,saved);bar.setContentDescription(title);
  parent.addView(bar,lp(-1,dp(44)));
  bar.setListener((v,user)->{
   value.setText(v+suffix);
   if(user){prefs.edit().putInt(key,v).apply();if("glow_strength".equals(key)&&glowPreview!=null)glowPreview.setStrength(v/100f);value.setPivotX(value.getWidth());value.setPivotY(value.getHeight()/2f);Motion.pop(value,1.08f);}
  });
  space(parent,8);
 }

 // ---------- Glow ----------
 private void buildGlow(){
  header("Screen glow","Light that follows the sound.",false);
  LinearLayout stage=card(body);stage.setPadding(dp(12),dp(12),dp(12),dp(12));
  glowPreview=new GlowView(this,pal);glowPreview.configure(prefs);
  stage.addView(glowPreview,lp(-1,dp(142)));space(stage,8);previewNote=add(stage,prefs.getBoolean("glow_signature",false)?"Preview plays each effect in turn":"Preview with an explosion",12,muted,false);
  space(body,12);
  LinearLayout access=card(body);
  LinearLayout row=horizontal();row.addView(icon(R.drawable.ic_glow,accent,24));
  LinearLayout info=vertical();info.setPadding(dp(12),0,0,0);row.addView(info,new LinearLayout.LayoutParams(0,-2,1f));
  add(info,"Draw over other apps",15,fg,true);space(info,3);add(info,"Lets the glow appear on top of your video app.",12,muted,false);
  access.addView(row,lp(-1,-2));space(access,12);
  glowAllow=action(access,"Allow",true,this::askOverlay);glowAllowShown=null;
  space(body,22);sectionTitle("Style",null);glowStyles(body);
  space(body,13);sectionTitle("Strength",null);LinearLayout strength=card(body);
  slider(strength,"Brightness","How bright the light gets.","glow_strength",70,10,100,"%");
  space(body,16);LinearLayout toggles=card(body);
  toggleRow(toggles,"Show glow while listening",null,"glow_on",true);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Colour by effect","Each effect gets its own colour.","glow_color",true);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Light follows the sound","A short hit blinks briefly. A long swell stays lit as long as it lasts.","glow_follow",true);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Signature looks","Each sound draws its own shape on top of the style: a slash for a sword, a bolt for thunder, sparks for a blast. The style stays as a soft base.","glow_signature",false);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Sound direction","In Gaming mode with internal audio, a sound from the left lights the left edge and a sound from the right lights the right edge. Sounds from the middle light every edge. Needs stereo sound.","glow_direction",true);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Follow the picture","Takes the light colour from the video on screen. Needs internal audio.","glow_video",true);space(toggles,4);
  pictureNote=add(toggles,CaptureService.pictureStatus(prefs),12,accent,false);pictureNote.setPadding(dp(2),0,dp(2),0);space(toggles,8);divider(toggles);space(toggles,8);
  toggleRow(toggles,"Hide in the Sonapt app","Turns the overlay off while this app is open.","glow_hide",true);
  space(body,14);add(body,"The sound decides when the glow lights and how strong it is. With Follow the picture on, the video decides the colour. Bar glow needs black bars, so it suits widescreen video in landscape. In portrait it falls back to a soft edge glow.",12,muted,false);
 }
 private void glowStyles(LinearLayout parent){
  String[] keys={"edge","bars","burst"},names={"Edge glow","Bar glow","Burst"},subs={"Whole screen","Black bars","From impact"};
  int[] icons={R.drawable.ic_glow_edge,R.drawable.ic_glow_bars,R.drawable.ic_glow_burst};
  String current=prefs.getString("glow_style","edge");
  List<ChoiceView> tiles=new ArrayList<>();
  LinearLayout row=horizontal();
  for(int i=0;i<keys.length;i++){
   String key=keys[i];
   ChoiceView tile=new ChoiceView(this,pal,20,surface,true);tile.setOrientation(LinearLayout.VERTICAL);tile.setPadding(dp(12),dp(12),dp(12),dp(12));tile.setMinimumHeight(dp(104));
   LinearLayout top=horizontal();ImageView ic=icon(icons[i],muted,24);top.addView(ic);top.addView(new View(this),new LinearLayout.LayoutParams(0,1,1f));
   ChoiceView.Mark mark=new ChoiceView.Mark(this,pal,false);top.addView(mark,lp(dp(19),dp(19)));tile.addView(top,lp(-1,-2));
   space(tile,9);add(tile,names[i],14,fg,true);space(tile,4);add(tile,subs[i],11,muted,false);
   tile.bind(ic,mark);tile.describe(names[i]);tile.setChosen(current.equals(key),false);tiles.add(tile);
   tile.setOnClickListener(v->{
    if(tile.chosen())return;
    prefs.edit().putString("glow_style",key).apply();
    for(ChoiceView c:tiles)c.setChosen(c==tile,true);
    if(glowPreview!=null){glowPreview.setStyle(GlowView.styleIndex(key));glowPreview.fire(Detector.Kind.EXPLOSION,1f);}
   });
   Motion.press(tile,true);
   LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1f);p.setMargins(i==0?0:dp(4),0,i==keys.length-1?0:dp(4),0);row.addView(tile,p);
  }
  parent.addView(row,lp(-1,-2));
 }
 private void askOverlay(){
  try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+getPackageName())));}
  catch(Exception e){toast("Allow Sonapt to draw over other apps in system settings");}
 }
 /** Keeps the permission button in step with the system setting, which the user changes in another screen. */
 private void updateGlow(){
  if(pictureNote!=null)swap(pictureNote,CaptureService.pictureStatus(prefs));
  if(glowAllow==null)return;
  boolean ok=GlowOverlay.allowed(this);
  if(glowAllowShown!=null&&glowAllowShown==ok)return;
  glowAllowShown=ok;
  glowAllow.setText(ok?"Allowed":"Allow");glowAllow.setTextColor(ok?accent:onAccent);glowAllow.setBackground(ripple(ok?selected:accent,18));
 }
 /** Moves the profile tiles when the mode was changed from the notification. */
 private void syncProfile(){
  if(profileTiles==null||profileModes==null)return;
  String current=Detector.Mode.parse(prefs.getString("mode","WUXIA_CINEMA")).name();
  for(int i=0;i<profileTiles.size()&&i<profileModes.length;i++){
   boolean on=profileModes[i].name().equals(current);
   if(profileTiles.get(i).chosen()!=on)profileTiles.get(i).setChosen(on,true);
  }
 }

 // ---------- Settings ----------
 private void buildSettings(){
  header("Settings","Your Sonapt experience.",false);
  sectionTitle("Appearance",null);LinearLayout appearance=card(body);
  String current=prefs.getString("appearance",prefs.contains("dark")?(prefs.getBoolean("dark",true)?"dark":"light"):"system");
  String[] keys={"system","light","dark"},names={"Follow system","Light","Dark"},subs={"Match ColorOS appearance","Bright, clean surfaces","Low-light comfort"};
  int[] icons={R.drawable.ic_settings,R.drawable.ic_sun,R.drawable.ic_moon};
  List<ChoiceView> looks=new ArrayList<>();
  for(int i=0;i<keys.length;i++){
   String k=keys[i];
   ChoiceView row=option(appearance,looks,names[i],subs[i],icons[i],current.equals(k),()->true);
   row.setOnClickListener(v->{
    if(row.chosen())return;
    prefs.edit().putString("appearance",k).apply();
    ThemeWipe.capture(this,row);recreate();
   });
   if(i<2)space(appearance,8);
  }
  space(body,22);sectionTitle("Motion and touch","Animations and button vibration inside the app.");LinearLayout feel=card(body);
  toggleRow(feel,"Reduce motion","Skip animations and the opening screen.","reduce_motion",false);space(feel,8);divider(feel);space(feel,8);
  toggleRow(feel,"Touch feedback","A soft tap on buttons. Off while Sonapt is listening.","ui_haptics",true);
  space(body,22);sectionTitle("Audio intelligence",null);LinearLayout ai=card(body);
  settingLine(ai,R.drawable.ic_shield,"Speech & music filtering","Speech "+(prefs.getBoolean("lab_speech",true)?"on":"relaxed")+", music "+(prefs.getBoolean("lab_music",true)?"on":"relaxed"));
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_wave,"Hybrid DSP + YAMNet","10 ms DSP, "+LabPreferences.read(prefs).response().hopMs+" ms AI hop, offline");
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_tune,"Dynamic Haptic Engine",haptics.capabilities());
  space(ai,12);divider(ai);space(ai,12);settingLine(ai,R.drawable.ic_wave,"ImpactNet prototype","80 ms, synthetic-trained, "+CaptureService.impactStatus);
  if(Build.VERSION.SDK_INT>=36){
   space(body,22);sectionTitle("Notification",null);LinearLayout note=card(body);
   toggleRow(note,"Live alert","Shows the mode in the status bar chip, with a button for the next mode. Turn off to get a row of four mode buttons in the notification instead.","live_alert",true);
  }
  space(body,22);sectionTitle("Performance","Local diagnostics for the current or last session.");LinearLayout perf=card(body);
  toggleRow(perf,"Adaptive idle economy",null,"adaptive_idle",true);
  space(perf,8);add(perf,"Reduces AI window scheduling only during near-silence. Normal audio wakes the engine immediately.",12,muted,false);space(perf,12);
  action(perf,"Session benchmark",true,this::showBenchmark);space(perf,8);add(perf,"CPU, RAM, inference, dispatch and dropped work. No audio is recorded.",12,muted,false);
  space(body,22);sectionTitle("Software update",null);LinearLayout updates=card(body);
  settingLine(updates,R.drawable.ic_update,"Sonapt "+updater.version(),"Installed version");space(updates,13);
  action(updates,"Check for updates",true,()->updater.check());space(updates,8);action(updates,"Install downloaded update",false,()->updater.installDownloaded());space(updates,10);
  if(updater.official()){space(updates,12);divider(updates);space(updates,12);toggleRow(updates,"Check when Sonapt opens","Looks for a new version at most twice a day. Nothing is downloaded until you agree.","auto_update",true);space(updates,10);}
  add(updates,updater.official()?"Android confirms installation. In-place updates require the same package and signing certificate.":"This is the test build. To update it, install a newer test APK over it. Updates inside the app are for the official release.",12,muted,false);
  space(body,22);sectionTitle("About",null);LinearLayout about=card(body);
  settingLine(about,R.drawable.ic_listen,"Sonapt","Don't just hear it. Feel it.");space(about,12);divider(about);space(about,12);
  action(about,"GitHub repository",false,()->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/BunnyBubui/Sonapt")));}catch(Exception e){toast("Browser unavailable");}});space(about,10);
  add(about,"Audio is processed in memory. No recordings or analytics. Internet is used only when checking or downloading updates.",12,muted,false);
 }
 private void showBenchmark(){
  String report=CaptureService.performanceReport(updater.version());
  Dialogs.show(this,pal,"Session benchmark",report,true,new String[]{"Copy report","Refresh","Close"},0,i->{
   if(i==0){android.content.ClipboardManager cb=getSystemService(android.content.ClipboardManager.class);if(cb!=null){cb.setPrimaryClip(android.content.ClipData.newPlainText("Sonapt benchmark",report));toast("Benchmark copied");}}
   else if(i==1)showBenchmark();
  });
 }
 private void settingLine(LinearLayout parent,int res,String title,String subtitle){
  LinearLayout r=horizontal();r.addView(icon(res,accent,24));LinearLayout info=vertical();info.setPadding(dp(12),0,0,0);r.addView(info,new LinearLayout.LayoutParams(0,-2,1f));add(info,title,15,fg,true);space(info,4);add(info,subtitle,12,muted,false);parent.addView(r,lp(-1,-2));
 }

 // ---------- Live state ----------
 private void updateLive(){
  boolean active=CaptureService.active;if(active)starting=false;if(starting&&SystemClock.elapsedRealtime()-startAt>3500)starting=false;
  if(page==GLOW){updateGlow();return;}
  if(page!=LISTEN||status==null)return;
  syncProfile();
  swap(status,active?"Listening":starting?"Starting":"Ready");
  boolean error=CaptureService.status.startsWith("Error")||CaptureService.status.startsWith("Capture ended");
  swap(detail,active?(CaptureService.internalSource?"Internal audio":"Microphone")+", "+modeTitle(Detector.Mode.parse(prefs.getString("mode","WUXIA_CINEMA")))+", "+LabPreferences.read(prefs).response().title:error?CaptureService.status:starting?"Connecting audio capture":"Start a listening session");
  swap(aiStatus,active?(CaptureService.modelReady?"AI active":"Loading AI"):"AI standby");
  setAiStyle(active&&CaptureService.modelReady);
  flash(event,String.valueOf(CaptureService.event));
  pulseStatus.setText(CaptureService.pulseCount+" vibration requests this session"+(CaptureService.lastDecisionMs>=0?"\nLast dispatch: "+CaptureService.lastDecisionMs+" ms (software)":"")+(CaptureService.lastInferenceMs>=0?", AI "+CaptureService.lastInferenceMs+" ms":"")+"\nOutput: "+CaptureService.hapticBackend+"\nImpactNet: "+CaptureService.impactHint+", "+CaptureService.impactRescues+" assisted"+"\nScheduler: "+CaptureService.powerState);
  float level=active?CaptureService.level:0f;levelLabel.setText("Input level "+Math.round(level*100)+"%");
  signal.setReading(level,active,CaptureService.lastHaptic);
  String text=active?"Stop listening":starting?"Starting":"Start listening";
  if(!text.contentEquals(power.getText()))power.setText(text);
  setPowerStyle(active);
  power.setEnabled(!starting&&!pending);power.setAlpha(power.isEnabled()?1f:.65f);
  sourceStatus.setText(active?"Stop the session to change audio source.":"Some protected media apps may block capture.");
 }
 private void toggleCapture(){
  if(CaptureService.active){stopService(new Intent(this,CaptureService.class));return;}
  if(!starting)ask();
 }
 private void toast(String s){Toaster.show(this,s);}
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
 @Override protected void onResume(){super.onResume();GlowOverlay.appVisible=true;handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){GlowOverlay.appVisible=false;handler.removeCallbacks(refresh);super.onPause();}
}
