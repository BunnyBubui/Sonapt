package th.ogay.sonapt;
import android.content.SharedPreferences;

final class LabPreferences {
 private LabPreferences(){}
 static LabConfig read(SharedPreferences p){
  return new LabConfig(LabConfig.Response.parse(p.getString("response","BALANCED")),p.getInt("lab_impact",50),p.getInt("lab_bass",50),p.getInt("lab_sharpness",50),p.getInt("lab_range",50),p.getInt("lab_decay",50),p.getInt("lab_transient",50),p.getBoolean("lab_speech",true),p.getBoolean("lab_music",true));
 }
 static void reset(SharedPreferences p){
  p.edit().putString("response","BALANCED").putInt("lab_impact",50).putInt("lab_bass",50).putInt("lab_sharpness",50).putInt("lab_range",50).putInt("lab_decay",50).putInt("lab_transient",50).putBoolean("lab_speech",true).putBoolean("lab_music",true).putInt("intensity",65).putInt("sensitivity",65).putInt("cooldown",80).apply();
 }
}
