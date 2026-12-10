import th.ogay.sonapt.Detector;
import th.ogay.sonapt.ModePolicy;
import th.ogay.sonapt.ModePolicy.Level;
public class ModeTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  Detector.Mode[] modes=Detector.Mode.values();
  check(modes.length==4&&modes[0]==Detector.Mode.ADAPTIVE&&modes[1]==Detector.Mode.BLOCKBUSTER&&modes[2]==Detector.Mode.WUXIA&&modes[3]==Detector.Mode.GAMING,"four modes in tile order");
  check(Detector.Mode.parse("CINEMA")==Detector.Mode.BLOCKBUSTER,"old Cinema becomes Blockbuster");
  check(Detector.Mode.parse("BASS")==Detector.Mode.BLOCKBUSTER,"old Bass becomes Blockbuster");
  check(Detector.Mode.parse("GAMING")==Detector.Mode.GAMING&&Detector.Mode.parse("ADAPTIVE")==Detector.Mode.ADAPTIVE,"kept names stay");
  check(Detector.Mode.parse("WUXIA")==Detector.Mode.WUXIA&&Detector.Mode.parse("BLOCKBUSTER")==Detector.Mode.BLOCKBUSTER,"new names parse");
  check(Detector.Mode.parse(null)==Detector.Mode.WUXIA&&Detector.Mode.parse("nonsense")==Detector.Mode.WUXIA,"unknown becomes Wuxia");
  // The table, row by row, as drawn in the design.
  Detector.Kind[] kinds=Detector.Kind.values();
  Level S=Level.STRICT,N=Level.NORMAL,G=Level.STRONG,X=Level.OFF;
  Level[][] want={
   {N,G,N,N},{N,G,S,G},{S,S,G,S},{S,S,G,X},{N,N,N,G},{N,G,S,X},{S,G,X,X}};
  check(kinds.length==want.length,"one row per effect");
  for(int k=0;k<kinds.length;k++)for(int m=0;m<modes.length;m++)
   check(ModePolicy.level(modes[m],kinds[k])==want[k][m],kinds[k]+" in "+modes[m]);
  // Sword swish is reachable everywhere, easiest in Wuxia.
  for(Detector.Mode m:modes)check(ModePolicy.allows(m,Detector.Kind.SWISH),"swish allowed in "+m);
  check(ModePolicy.offset(ModePolicy.level(Detector.Mode.WUXIA,Detector.Kind.SWISH))<ModePolicy.offset(ModePolicy.level(Detector.Mode.BLOCKBUSTER,Detector.Kind.SWISH)),"wuxia swish easier than blockbuster swish");
  // Off effects stay off, and cannot take the lenient second chance either.
  check(!ModePolicy.allows(Detector.Mode.GAMING,Detector.Kind.THUNDER)&&!ModePolicy.allows(Detector.Mode.GAMING,Detector.Kind.ENERGY)&&!ModePolicy.allows(Detector.Mode.WUXIA,Detector.Kind.BASS),"off stays off");
  check(ModePolicy.rescues(Detector.Mode.WUXIA,Detector.Kind.ENERGY)&&!ModePolicy.rescues(Detector.Mode.BLOCKBUSTER,Detector.Kind.ENERGY)&&!ModePolicy.rescues(Detector.Mode.ADAPTIVE,Detector.Kind.SWISH),"second chance only where the effect is normal or strong");
  // Strong asks for less than normal, normal for less than strict.
  check(ModePolicy.offset(G)<ModePolicy.offset(N)&&ModePolicy.offset(N)<ModePolicy.offset(S),"offset order");
  // Rumble: Blockbuster accepts it at a lower low-band share than Adaptive, and Wuxia and Gaming never.
  check(ModePolicy.rumbleShare(Detector.Mode.BLOCKBUSTER)<ModePolicy.rumbleShare(Detector.Mode.ADAPTIVE),"blockbuster rumbles easier");
  check(ModePolicy.rumbleShare(Detector.Mode.WUXIA)>1f&&ModePolicy.rumbleShare(Detector.Mode.GAMING)>1f,"no rumble in wuxia or gaming");
  // Only Gaming repeats faster. The result never drops under the engine floor of 65 ms.
  check(ModePolicy.gap(Detector.Mode.WUXIA,80)==80&&ModePolicy.gap(Detector.Mode.BLOCKBUSTER,200)==200&&ModePolicy.gap(Detector.Mode.ADAPTIVE,80)==80,"others keep the chosen gap");
  check(ModePolicy.gap(Detector.Mode.GAMING,80)==65&&ModePolicy.gap(Detector.Mode.GAMING,200)==150,"gaming repeats faster, not below 65");
  System.out.println("Sonapt mode policy tests passed");
 }
}
