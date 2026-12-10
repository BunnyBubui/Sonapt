package th.ogay.sonapt;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Path;
import android.view.View;
import android.view.ViewGroup;

/**
 * Light/dark switch: the old look is kept as a picture on top and a circle of the new look grows out of
 * the option that was tapped. [capture] runs before the activity is recreated, [play] after.
 */
@android.annotation.SuppressLint("ViewConstructor")
final class ThemeWipe extends View {
 private static Bitmap snap;
 private static float sx,sy;
 private final Bitmap old;
 private final Path hole=new Path();
 private final float max;
 private float radius;

 private ThemeWipe(Context c,Bitmap old){
  super(c);this.old=old;
  max=(float)Math.hypot(Math.max(sx,old.getWidth()-sx),Math.max(sy,old.getHeight()-sy));
 }

 static boolean pending(){return snap!=null;}

 static void capture(Activity a,View from){
  try{
   View root=a.getWindow().getDecorView();
   Bitmap b=Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
   root.draw(new Canvas(b));
   int[] at=new int[2];from.getLocationInWindow(at);
   sx=at[0]+from.getWidth()/2f;sy=at[1]+from.getHeight()/2f;
   snap=b;
  }catch(Throwable t){snap=null;}
 }

 static void play(Activity a){
  Bitmap b=snap;snap=null;
  if(b==null)return;
  ViewGroup root=(ViewGroup)a.getWindow().getDecorView();
  ThemeWipe w=new ThemeWipe(a,b);w.setClickable(true);
  root.addView(w,new ViewGroup.LayoutParams(-1,-1));
  ValueAnimator v=ValueAnimator.ofFloat(0f,1f);
  v.setDuration(Motion.reduced(a)?0:640);v.setInterpolator(Motion.EASE);
  v.addUpdateListener(x->{w.radius=w.max*x.getAnimatedFraction();w.invalidate();});
  v.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator an){root.removeView(w);b.recycle();}});
  v.start();
 }

 @Override protected void onDraw(Canvas c){
  c.save();
  hole.reset();hole.addCircle(sx,sy,radius,Path.Direction.CW);
  c.clipOutPath(hole);
  c.drawBitmap(old,0f,0f,null);
  c.restore();
 }
}
