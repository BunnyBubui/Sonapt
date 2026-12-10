import th.ogay.sonapt.*;
public final class AudioGateTest{
 static final String[] names=new String[521];
 static{java.util.Arrays.fill(names,"Other");names[0]="Speech";names[2]="Conversation";names[10]="Children shouting";names[140]="Music";names[420]="Explosion";names[421]="Gunshot, gunfire";names[453]="Whoosh, swoosh, swish";names[454]="Thump, thud";}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static AudioGate.Decision eval(AudioGate g,float speech,float music,float exp,float shot,float swish,float thud){
  float[] s=new float[521];s[0]=speech;s[140]=music;s[420]=exp;s[421]=shot;s[453]=swish;s[454]=thud;
  return g.evaluate(names,s,65,Detector.Mode.WUXIA_CINEMA);
 }
 public static void main(String[] a){
  AudioGate g=new AudioGate();
  check(eval(g,.95f,0,0,0,0,.70f).kind()==null,"speech + false thud");
  check(eval(g,.80f,0,0,.60f,0,0).kind()==null,"speech + false shot");
  check(eval(g,0,.85f,.60f,0,0,0).kind()==null,"music");
  check(eval(g,0,0,.25f,0,0,0).kind()==null,"low confidence");
  check(eval(g,0,0,.85f,0,0,0).kind()==Detector.Kind.EXPLOSION,"explosion");
  check(eval(g,0,0,.85f,0,0,0).kind()==null,"overlapping window");
  eval(g,0,0,0,0,0,0);eval(g,0,0,0,0,0,0);
  check(eval(g,0,0,.85f,0,0,0).kind()==Detector.Kind.EXPLOSION,"rearmed");
  check(eval(g,.35f,0,0,.91f,0,0).kind()==Detector.Kind.SHOT,"strong effect during dialogue");
  check(eval(g,0,0,0,0,.70f,0).kind()==Detector.Kind.SWISH,"swish");
  check(eval(g,.95f,0,0,0,.90f,0).kind()==null,"speech veto");
  check(eval(g,0,0,0,0,0,0).kind()==null,"silence");
  System.out.println("AI gate regression tests passed");
 }
}
