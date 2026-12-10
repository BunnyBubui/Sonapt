package th.ogay.sonapt;

import android.graphics.Color;

/** Every colour in the app. Cyan is sound coming in, coral is vibration going out. */
final class Palette {
 /** The palette of the screen on show, for views (toasts, dialogs) that are created far from the activity. */
 static Palette current;
 final boolean dark;
 final int bg,surface,subtle,line,fg,muted,accent,accentHi,violet,pulse,onAccent,onPulse,selected;

 private Palette(boolean dark){
  this.dark=dark;
  bg=dark?0xff090B11:0xffF3F6FB;
  surface=dark?0xff12151E:0xffFFFFFF;
  subtle=dark?0xff1A1F2B:0xffE9EEF7;
  line=dark?0xff262C3B:0xffDCE2EE;
  fg=dark?0xffF1F4FA:0xff0F1626;
  muted=dark?0xff8F99B0:0xff556078;
  accent=dark?0xff3CD9F0:0xff006B84;
  accentHi=dark?0xff5BE8F7:0xff008AA8;
  violet=dark?0xff9B8CFF:0xff6A5BE0;
  pulse=dark?0xffFF6F61:0xffD23B2F;
  onAccent=dark?0xff04222A:0xffFFFFFF;
  onPulse=dark?0xff2B0905:0xffFFFFFF;
  selected=dark?0xff193440:0xffD6E7EB;
 }

 static Palette of(boolean dark){current=new Palette(dark);return current;}

 /** Linear blend of two ARGB colours, t clamped to 0..1. */
 static int mix(int a,int b,float t){
  t=Math.max(0f,Math.min(1f,t));
  return Color.argb(
   Math.round(Color.alpha(a)+(Color.alpha(b)-Color.alpha(a))*t),
   Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),
   Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),
   Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));
 }

 /** The same colour with its alpha replaced by a (0..1). */
 static int alpha(int c,float a){
  return (c&0x00ffffff)|(Math.round(255f*Math.max(0f,Math.min(1f,a)))<<24);
 }
}
