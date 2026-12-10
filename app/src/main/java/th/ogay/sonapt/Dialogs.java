package th.ogay.sonapt;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Question and report dialogs in the app's own look. Cards spring in and fade out. */
final class Dialogs {
 interface Pick{void at(int index);}
 private Dialogs(){}

 /** Cancel on the left, the main action on the right. [onOk] runs after the card has closed. */
 static Dialog ask(Activity a,Palette p,String title,String message,String ok,String cancel,Runnable onOk){
  return show(a,p,title,message,false,new String[]{cancel,ok},1,i->{if(i==1&&onOk!=null)onOk.run();});
 }

 /**
  * Two or fewer buttons sit side by side in the given order; more are stacked, first on top.
  * [primary] is the index drawn as the filled accent button. [mono] shows the message in a fixed-width font.
  */
 static Dialog show(Activity a,Palette p,String title,String message,boolean mono,String[] labels,int primary,Pick pick){
  float d=a.getResources().getDisplayMetrics().density;
  Dialog dialog=new Dialog(a);
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

  LinearLayout box=new LinearLayout(a);box.setOrientation(LinearLayout.VERTICAL);
  box.setPadding(Math.round(20*d),Math.round(20*d),Math.round(20*d),Math.round(16*d));
  GradientDrawable bg=new GradientDrawable();bg.setColor(p.surface);bg.setCornerRadius(28*d);bg.setStroke(Math.max(1,Math.round(d)),p.line);
  box.setBackground(bg);

  TextView head=new TextView(a);head.setText(title);head.setTextColor(p.fg);head.setTextSize(19);head.setIncludeFontPadding(false);
  head.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  box.addView(head,new LinearLayout.LayoutParams(-1,-2));

  TextView body=new TextView(a);body.setText(message);body.setTextColor(mono?p.fg:p.muted);body.setTextSize(mono?12:13.5f);body.setLineSpacing(Math.round(2*d),1f);
  if(mono)body.setTypeface(Typeface.MONOSPACE);
  ScrollView scroll=new ScrollView(a);scroll.setVerticalScrollBarEnabled(false);scroll.addView(body);
  LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2,1f);sp.topMargin=Math.round(12*d);
  box.addView(scroll,sp);

  boolean stacked=labels.length>2;
  LinearLayout row=new LinearLayout(a);row.setOrientation(stacked?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
  boolean[] closing={false};
  for(int i=0;i<labels.length;i++){
   final int index=i;
   boolean main=i==primary;
   TextView b=new TextView(a);b.setText(labels[i]);b.setTextSize(15);b.setIncludeFontPadding(false);b.setGravity(Gravity.CENTER);
   b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
   b.setTextColor(main?p.onAccent:p.accent);
   GradientDrawable fill=new GradientDrawable();fill.setColor(main?p.accent:p.selected);fill.setCornerRadius(18*d);
   b.setBackground(fill);b.setClickable(true);b.setFocusable(true);b.setContentDescription(labels[i]);
   Motion.press(b,true);
   b.setOnClickListener(v->{
    if(closing[0])return;closing[0]=true;
    Runnable done=()->{dialog.dismiss();if(pick!=null)pick.at(index);};
    if(Motion.reduced(a)){done.run();return;}
    Motion.anim(box).alpha(0f).scaleX(.97f).scaleY(.97f).setInterpolator(Motion.EASE).setDuration(140).withEndAction(done).start();
   });
   LinearLayout.LayoutParams bp=stacked?new LinearLayout.LayoutParams(-1,Math.round(48*d)):new LinearLayout.LayoutParams(0,Math.round(48*d),1f);
   if(i>0){if(stacked)bp.topMargin=Math.round(8*d);else bp.leftMargin=Math.round(10*d);}
   row.addView(b,bp);
  }
  LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=Math.round(18*d);
  box.addView(row,rp);

  FrameLayout pad=new FrameLayout(a);pad.setPadding(Math.round(12*d),Math.round(20*d),Math.round(12*d),Math.round(20*d));
  pad.setClipChildren(false);pad.setClipToPadding(false);
  pad.addView(box,new FrameLayout.LayoutParams(-1,-2));
  dialog.setContentView(pad);
  Window w=dialog.getWindow();
  if(w!=null){
   w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   int width=Math.min(a.getResources().getDisplayMetrics().widthPixels,Math.min(Math.round(a.getResources().getDisplayMetrics().widthPixels*.92f)+Math.round(24*d),Math.round(460*d)));
   w.setLayout(width,WindowManager.LayoutParams.WRAP_CONTENT);
   w.setDimAmount(.55f);
  }
  dialog.setOnShowListener(x->{
   if(Motion.reduced(a))return;
   box.setAlpha(0f);box.setScaleX(.94f);box.setScaleY(.94f);box.setTranslationY(16*d);
   Motion.anim(box).alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setInterpolator(Motion.SPRING).setDuration(380).start();
  });
  dialog.show();
  return dialog;
 }
}
