package com.app.sonapt;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Opening screen: the mark draws itself, the name tightens in, then everything fades to the app. */
final class Intro {
 private Intro(){}

 /** [reveal] runs as the cover starts to fade, so the first screen can rise in underneath it. */
 static void play(Activity a,Palette p,Runnable reveal){
  float d=a.getResources().getDisplayMetrics().density;
  ViewGroup root=(ViewGroup)a.getWindow().getDecorView();
  FrameLayout layer=new FrameLayout(a);layer.setBackgroundColor(p.bg);layer.setClickable(true);
  layer.setContentDescription("Sonapt is opening");
  LinearLayout column=new LinearLayout(a);column.setOrientation(LinearLayout.VERTICAL);column.setGravity(Gravity.CENTER_HORIZONTAL);
  SonaptLogoView logo=new SonaptLogoView(a,p,9f,1f);logo.setProgress(0f);
  column.addView(logo,new LinearLayout.LayoutParams(Math.round(132*d),Math.round(132*d)));
  TextView name=new TextView(a);name.setText("Sonapt");name.setTextColor(p.fg);name.setTextSize(34);name.setIncludeFontPadding(false);
  name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));name.setLetterSpacing(.4f);name.setAlpha(0f);name.setGravity(Gravity.CENTER);
  LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-2,-2);np.topMargin=Math.round(8*d);column.addView(name,np);
  TextView tag=new TextView(a);tag.setText("Don't just hear it. Feel it.");tag.setTextColor(p.muted);tag.setTextSize(13);tag.setIncludeFontPadding(false);
  tag.setLetterSpacing(.04f);tag.setAlpha(0f);tag.setGravity(Gravity.CENTER);
  LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-2,-2);tp.topMargin=Math.round(10*d);column.addView(tag,tp);
  layer.addView(column,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
  root.addView(layer,new ViewGroup.LayoutParams(-1,-1));

  boolean[] done={false};
  Runnable finish=()->{
   if(done[0])return;done[0]=true;
   if(reveal!=null)reveal.run();
   logo.animate().scaleX(1.1f).scaleY(1.1f).setStartDelay(0).setDuration(380).setInterpolator(Motion.EASE).start();
   layer.animate().alpha(0f).setStartDelay(0).setDuration(380).setInterpolator(new PathInterpolator(.4f,0f,.2f,1f))
    .withEndAction(()->root.removeView(layer)).start();
  };
  ValueAnimator draw=ValueAnimator.ofFloat(0f,1f);
  draw.setDuration(900);draw.setInterpolator(new PathInterpolator(.3f,0f,.3f,1f));
  draw.addUpdateListener(v->{
   float f=v.getAnimatedFraction();
   logo.setProgress(f);logo.setRings(Math.max(0f,(f-.6f)/.4f));
   float n=Math.max(0f,Math.min(1f,(f-.45f)/.55f));
   name.setAlpha(n);name.setLetterSpacing(.4f-.36f*n);name.setTranslationY((1f-n)*12f*d);
   tag.setAlpha(Math.max(0f,Math.min(1f,(f-.75f)/.25f)));
  });
  draw.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator an){layer.postDelayed(finish,160);}});
  layer.setOnClickListener(v->{draw.cancel();finish.run();});
  draw.start();
 }
}
