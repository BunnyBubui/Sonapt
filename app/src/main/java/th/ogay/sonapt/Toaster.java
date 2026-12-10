package th.ogay.sonapt;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;

/** Short notices drawn by the app itself, in its own colours, instead of the system toast. */
final class Toaster {
 private static WeakReference<TextView> current=new WeakReference<>(null);
 private Toaster(){}

 static void show(Activity a,String text){show(a,text,2400);}

 static void show(Activity a,String text,long holdMs){
  if(a==null||a.isFinishing()||a.isDestroyed())return;
  Palette p=Palette.current!=null?Palette.current:Palette.of(true);
  float d=a.getResources().getDisplayMetrics().density;
  ViewGroup root=(ViewGroup)a.getWindow().getDecorView();
  TextView shown=current.get();
  if(shown!=null&&shown.getParent()!=null)((ViewGroup)shown.getParent()).removeView(shown);

  TextView t=new TextView(a);
  t.setText(text);t.setTextColor(p.fg);t.setTextSize(14);t.setIncludeFontPadding(false);t.setLineSpacing(Math.round(2*d),1f);
  t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setGravity(Gravity.CENTER);
  t.setPadding(Math.round(18*d),Math.round(12*d),Math.round(18*d),Math.round(12*d));
  t.setMaxWidth(Math.round(a.getResources().getDisplayMetrics().widthPixels*.86f));
  GradientDrawable bg=new GradientDrawable();bg.setColor(Palette.mix(p.surface,p.fg,.1f));bg.setCornerRadius(22*d);bg.setStroke(Math.max(1,Math.round(d)),p.line);
  t.setBackground(bg);
  t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
  int inset=0;
  WindowInsets wi=root.getRootWindowInsets();
  if(wi!=null)inset=wi.getSystemWindowInsetBottom();
  FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
  lp.bottomMargin=inset+Math.round(104*d);
  root.addView(t,lp);current=new WeakReference<>(t);

  if(!Motion.reduced(a)){
   t.setAlpha(0f);t.setTranslationY(16*d);t.setScaleX(.96f);t.setScaleY(.96f);
   Motion.anim(t).alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setInterpolator(Motion.SPRING).setDuration(360).start();
  }
  t.postDelayed(()->{
   Motion.anim(t).alpha(0f).translationY(8*d).setInterpolator(Motion.EASE).setDuration(Motion.reduced(a)?0:220).withEndAction(()->{
    ViewGroup g=(ViewGroup)t.getParent();
    if(g!=null)g.removeView(t);
    if(current.get()==t)current.clear();
   }).start();
  },holdMs);
 }
}
