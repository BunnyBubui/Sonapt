package com.app.sonapt;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/** User-initiated, HTTPS-only APK updates. Android retains final install consent. */
final class Updater {
 private static final String BASE="https://github.com/BunnyBubui/Sonapt/releases/";
 private static final long LIMIT=100L*1024*1024;
 private final Activity a; private final AtomicBoolean busy=new AtomicBoolean();
 Updater(Activity a){this.a=a;}
 private PackageInfo installed() throws PackageManager.NameNotFoundException {
  return a.getPackageManager().getPackageInfo(a.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
 }
 String version(){try{return installed().versionName;}catch(Exception ex){return "Unknown";}}
 private boolean testBuild(){return a.getPackageName().endsWith(".debug");}
 /** True for the official release package, the only one that updates inside the app. */
 boolean official(){return !testBuild();}
 private File apk(){return new File(new File(a.getCacheDir(),"updates"),"sonapt.apk");}
 private void notice(String s){Toaster.show(a,s,4200);}
 private Palette pal(){return Palette.current!=null?Palette.current:Palette.of(true);}
 private void ui(Runnable r){a.runOnUiThread(()->{if(!a.isFinishing()&&!a.isDestroyed())r.run();});}
 private void work(Runnable r){if(!busy.compareAndSet(false,true)){notice("Update operation already running");return;}new Thread(()->{try{r.run();}finally{busy.set(false);}},"sonapt-update").start();}
 private static HttpURLConnection open(String url)throws Exception {
  URL current=new URL(url);
  for(int i=0;i<6;i++){
   String host=current.getHost().toLowerCase(java.util.Locale.ROOT);
   if(!"https".equals(current.getProtocol())||!(host.equals("github.com")||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com")))throw new IOException("Untrusted update host");
   HttpURLConnection c=(HttpURLConnection)current.openConnection();
   c.setConnectTimeout(15000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","Sonapt-Android");
   int status=c.getResponseCode();
   if(status>=300&&status<400){String next=c.getHeaderField("Location");c.disconnect();if(next==null)throw new IOException("Invalid redirect");current=new URL(current,next);continue;}
   if(status!=200){c.disconnect();throw new IOException("GitHub HTTP "+status);}
   return c;
  }
  throw new IOException("Too many redirects");
 }
 private static String json(String url)throws Exception {
  HttpURLConnection c=open(url);
  try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
   byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Metadata too large");out.write(b,0,n);}
   return new String(out.toByteArray(),StandardCharsets.UTF_8);
  }finally{c.disconnect();}
 }
 private static String hex(byte[] bytes){StringBuilder s=new StringBuilder();for(byte b:bytes)s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return s.toString();}
 void check(){check(false);}
 /** Quiet check when the app opens. It speaks up only when a newer official version exists, at most every 12 hours. */
 void autoCheck(SharedPreferences prefs){
  if(testBuild()||!prefs.getBoolean("auto_update",true))return;
  if(System.currentTimeMillis()-prefs.getLong("update_checked",0)<12L*3600*1000)return;
  check(true);
 }
 private void check(boolean quiet){
  if(testBuild()){if(!quiet)notice("This is the test build. Install a newer test APK over it, or use the official release to update inside the app.");return;}
  if(quiet&&busy.get())return;
  if(!quiet)notice("Checking GitHub Releases");
  work(()->{try{
   JSONObject m=new JSONObject(json(BASE+"latest/download/update.json"));
   long code=m.getLong("versionCode");String version=m.getString("versionName");String sha=m.getString("sha256");
   if(!version.matches("[0-9]+[.][0-9]+([.][0-9]+)?")||!sha.matches("[a-fA-F0-9]{64}"))throw new IOException("Invalid release metadata");
   a.getSharedPreferences("settings",Context.MODE_PRIVATE).edit().putLong("update_checked",System.currentTimeMillis()).apply();
   if(code<=installed().getLongVersionCode()){if(!quiet)ui(()->notice("You already have the latest version"));return;}
   ui(()->Dialogs.ask(a,pal(),"Sonapt "+version+" available","Download and install over your current version? Your settings will be preserved.","Download","Later",()->download(version,code,sha)));
  }catch(Exception ex){if(!quiet)ui(()->notice("Update check failed: "+ex.getMessage()));}});
 }
 private void download(String version,long code,String sha){
  notice("Downloading Sonapt "+version);
  work(()->{
   File dest=apk(),temp=new File(dest.getParentFile(),"download.tmp");
   try{
    if(!dest.getParentFile().isDirectory()&&!dest.getParentFile().mkdirs())throw new IOException("Cannot create update directory");
    MessageDigest digest=MessageDigest.getInstance("SHA-256");HttpURLConnection c=open(BASE+"download/v"+version+"/Sonapt-v"+version+".apk");
    try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(temp)){
     byte[] b=new byte[16384];int n;long total=0;while((n=in.read(b))!=-1){total+=n;if(total>LIMIT)throw new IOException("APK exceeds size limit");digest.update(b,0,n);out.write(b,0,n);}
    }finally{c.disconnect();}
    if(!hex(digest.digest()).equalsIgnoreCase(sha))throw new SecurityException("SHA-256 mismatch");
    verify(temp,code);
    if(dest.exists()&&!dest.delete())throw new IOException("Cannot replace cached update");
    if(!temp.renameTo(dest))throw new IOException("Cannot save update");
    ui(this::requestInstall);
   }catch(Exception ex){ui(()->notice("Download rejected: "+ex.getMessage()));}
   finally{temp.delete();}
  });
 }
 private void verify(File file,long expected)throws Exception{
  PackageInfo old=installed();
  PackageInfo next=a.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
  if(next==null||!a.getPackageName().equals(next.packageName))throw new SecurityException("Wrong package");
  long code=next.getLongVersionCode();
  if(code<=old.getLongVersionCode()||(expected>0&&code!=expected))throw new SecurityException("Not a newer version");
  if(old.signingInfo==null||next.signingInfo==null||!Arrays.equals(old.signingInfo.getApkContentsSigners(),next.signingInfo.getApkContentsSigners()))throw new SecurityException("Signing certificate mismatch");
 }
 void installDownloaded(){
  if(testBuild()){notice("Install the official signed release first");return;}
  work(()->{try{if(!apk().isFile())throw new IOException("No downloaded update");verify(apk(),0);ui(this::requestInstall);}catch(Exception ex){ui(()->notice("Cannot install: "+ex.getMessage()));}});
 }
 private void requestInstall(){
  try{
   if(!a.getPackageManager().canRequestPackageInstalls()){
    Dialogs.ask(a,pal(),"Allow Sonapt to install updates","Enable Allow from this source, return to Sonapt, then press Install downloaded update. Android will ask for confirmation.","Open settings","Cancel",()->{try{a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception ex){notice(ex.getMessage());}});return;
   }
   a.stopService(new Intent(a,CaptureService.class));
   Uri uri=Uri.parse("content://"+a.getPackageName()+".updates/sonapt.apk");
   Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   install.setClipData(ClipData.newRawUri("Sonapt update",uri));a.startActivity(install);
  }catch(Exception ex){notice("Installer unavailable: "+ex.getMessage());}
 }
}
