package th.ogay.sonapt;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public final class UpdateProvider extends ContentProvider {
 @Override public boolean onCreate(){return true;}
 private File file(Uri u)throws FileNotFoundException{
  if(getContext()==null||!("/sonapt.apk".equals(u.getPath()))||!(getContext().getPackageName()+".updates").equals(u.getAuthority()))throw new FileNotFoundException("Invalid update URI");
  File f=new File(new File(getContext().getCacheDir(),"updates"),"sonapt.apk");if(!f.isFile())throw new FileNotFoundException("No APK");return f;
 }
 @Override public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 @Override public String getType(Uri u){return "application/vnd.android.package-archive";}
 @Override public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){
  String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
  MatrixCursor c=new MatrixCursor(cols);try{File f=file(u);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]="Sonapt.apk";else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();}c.addRow(row);}catch(FileNotFoundException ignored){}return c;
 }
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] args){throw new UnsupportedOperationException();}
}
