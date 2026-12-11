import com.app.sonapt.Detector;
import com.app.sonapt.ModePolicy;
import com.app.sonapt.ModePolicy.Level;
public class ModeTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 public static void main(String[] args){
  Detector.Mode[] modes=Detector.Mode.values();
  check(modes.length==4&&modes[0]==Detector.Mode.ADAPTIVE&&modes[1]==Detector.Mode.WUXIA_CINEMA&&modes[2]==Detector.Mode.GAMING&&modes[3]==Detector.Mode.MUSIC,"four modes in tile order");
  // Saved names from older builds all land on the merged film mode.
  for(String old:new String[]{"WUXIA","CINEMA","BASS","BLOCKBUSTER","WUXIAMATIC"})check(Detector.Mode.parse(old)==Detector.Mode.WUXIA_CINEMA,old+" becomes Wuxia Cinema");
  check(Detector.Mode.parse("GAMING")==Detector.Mode.GAMING&&Detector.Mode.parse("ADAPTIVE")==Detector.Mode.ADAPTIVE&&Detector.Mode.parse("MUSIC")==Detector.Mode.MUSIC,"kept names stay, and Music parses");
  check(Detector.Mode.parse("WUXIA_CINEMA")==Detector.Mode.WUXIA_CINEMA,"new name parses");
  check(Detector.Mode.parse(null)==Detector.Mode.WUXIA_CINEMA&&Detector.Mode.parse("nonsense")==Detector.Mode.WUXIA_CINEMA,"unknown becomes Wuxia Cinema");
  // The table, row by row, as drawn in the design: Adaptive, Wuxia Cinema, Gaming, Music.
  Detector.Kind[] kinds=Detector.Kind.values();
  Level S=Level.STRICT,N=Level.NORMAL,G=Level.STRONG,X=Level.OFF;
  Level[][] want={
   {N,G,N,X},{N,G,G,X},{S,G,S,X},{S,G,X,X},{N,G,G,G},{N,G,X,X},{S,G,X,G}};
  check(kinds.length==want.length,"one row per effect");
  for(int k=0;k<kinds.length;k++)for(int m=0;m<modes.length;m++)
   check(ModePolicy.level(modes[m],kinds[k])==want[k][m],kinds[k]+" in "+modes[m]);
  // Impacts are strong in the film mode too, so a hit under a score needs a little less evidence.
  check(ModePolicy.level(Detector.Mode.WUXIA_CINEMA,Detector.Kind.IMPACT)==Level.STRONG&&ModePolicy.rescues(Detector.Mode.WUXIA_CINEMA,Detector.Kind.IMPACT),"film impacts are strong");
  // One film mode carries swords and blasts together: both are strong there.
  Detector.Mode film=Detector.Mode.WUXIA_CINEMA;
  check(ModePolicy.level(film,Detector.Kind.SWISH)==Level.STRONG&&ModePolicy.level(film,Detector.Kind.ENERGY)==Level.STRONG&&ModePolicy.level(film,Detector.Kind.EXPLOSION)==Level.STRONG,"swords and blasts both strong in the film mode");
  // Sword swish is reachable everywhere, easiest in the film mode.
  for(Detector.Mode m:modes)if(m!=Detector.Mode.MUSIC)check(ModePolicy.allows(m,Detector.Kind.SWISH),"swish allowed in "+m);
  // Music mode is about the beat: only impacts and bass pulses are on, and every named effect is off.
  Detector.Mode music=Detector.Mode.MUSIC;
  for(Detector.Kind k:kinds)check(ModePolicy.allows(music,k)==(k==Detector.Kind.IMPACT||k==Detector.Kind.BASS),"music allows only beats: "+k);
  check(ModePolicy.rumbleShare(music)<=1f&&ModePolicy.rumbleShare(music)==ModePolicy.rumbleShare(film)||ModePolicy.rumbleShare(music)<1f,"music has a kick rumble");
  check(!ModePolicy.rescues(music,Detector.Kind.EXPLOSION)&&!ModePolicy.rescues(music,Detector.Kind.ENERGY),"no second chance for named effects in music");
  check(ModePolicy.offset(ModePolicy.level(film,Detector.Kind.SWISH))<ModePolicy.offset(ModePolicy.level(Detector.Mode.ADAPTIVE,Detector.Kind.SWISH)),"film swish easier than adaptive swish");
  // Off effects stay off, and cannot take the lenient second chance either.
  check(!ModePolicy.allows(Detector.Mode.GAMING,Detector.Kind.THUNDER)&&!ModePolicy.allows(Detector.Mode.GAMING,Detector.Kind.ENERGY)&&!ModePolicy.allows(Detector.Mode.GAMING,Detector.Kind.BASS),"off stays off");
  check(ModePolicy.rescues(film,Detector.Kind.ENERGY)&&!ModePolicy.rescues(Detector.Mode.ADAPTIVE,Detector.Kind.ENERGY)&&!ModePolicy.rescues(Detector.Mode.ADAPTIVE,Detector.Kind.SWISH)&&!ModePolicy.rescues(Detector.Mode.GAMING,Detector.Kind.ENERGY),"second chance only where the effect is normal or strong");
  // Strong asks for less than normal, normal for less than strict.
  check(ModePolicy.offset(G)<ModePolicy.offset(N)&&ModePolicy.offset(N)<ModePolicy.offset(S),"offset order");
  // Rumble: the film mode accepts it at a lower low-band share than Adaptive, and Gaming never.
  check(ModePolicy.rumbleShare(film)<ModePolicy.rumbleShare(Detector.Mode.ADAPTIVE),"film mode rumbles easier");
  check(ModePolicy.rumbleShare(Detector.Mode.GAMING)>1f,"no rumble in gaming");
  // Only Gaming repeats faster. The result never drops under the engine floor of 65 ms.
  check(ModePolicy.gap(film,80)==80&&ModePolicy.gap(film,200)==200&&ModePolicy.gap(Detector.Mode.ADAPTIVE,80)==80,"others keep the chosen gap");
  check(ModePolicy.gap(Detector.Mode.GAMING,80)==65&&ModePolicy.gap(Detector.Mode.GAMING,200)==150,"gaming repeats faster, not below 65");
  // Beats are at least 170 ms apart in Music, and never closer than the user chose.
  check(ModePolicy.gap(music,80)==ModePolicy.MUSIC_GAP&&ModePolicy.gap(music,300)==300&&ModePolicy.MUSIC_GAP>=150,"music gap has a floor");
  System.out.println("Sonapt mode policy tests passed");
 }
}
