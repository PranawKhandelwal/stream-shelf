package local.stream.shelf;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.database.*;
import android.webkit.MimeTypeMap;
import android.widget.Toast;
import java.io.*;
import java.net.*;
import java.util.*;

public class Formats {
 static String ext(String n){int k=n.lastIndexOf('.');return k<0?"":n.substring(k+1).toLowerCase(Locale.ROOT);}
 static String group(String name){
  String x=ext(name);
  if(x.matches("mp4|webm|mov|mkv|m4v|avi|flv|ts|wmv|3gp|mpeg|mpg|m2ts|mts|ogv|vob|asf|divx|f4v|mxf|rmvb|3g2|mpe|m2v|hevc|h264|h265"))return "Videos";
  if(x.matches("mp3|flac|ogg|m4a|aac|wav|opus|ac3|aiff|alac|wma|ape|dts|mka|amr|oga|aif|m4b|eac3|wv"))return "Audio";
  if(x.matches("jpg|jpeg|png|webp|gif|bmp|heic|heif|avif|ico"))return "Images";
  if(x.matches("pdf|docx|xlsx|pptx|odt|ods|odp"))return "Documents";
  if(x.matches("zip|cbz|jar|epub"))return "Archives";
  if(x.matches("txt|log|md|srt|vtt|ass|ssa|csv|tsv|json|xml|html|htm|css|js|jsx|java|py|c|h|cpp|kt|yaml|yml|ini|conf|sql|sh|toml|rs|go|php|tsx|vue|svg|properties"))return "Text";
  return "Other";
 }
 static String mime(String n){
  String x=ext(n),t=MimeTypeMap.getSingleton().getMimeTypeFromExtension(x);
  if(t!=null)return t;
  switch(x){case "mkv":return "video/x-matroska";case "avi":return "video/x-msvideo";case "flac":return "audio/flac";case "srt":return "application/x-subrip";case "docx":return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "xlsx":return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";case "pptx":return "application/vnd.openxmlformats-officedocument.presentationml.presentation";}
  switch(group(n)){case "Images":return "image/*";case "Videos":return "video/*";case "Audio":return "audio/*";case "Text":return "text/plain";case "Archives":return "application/zip";default:return "application/octet-stream";}
 }
 static String name(Context ctx,Uri u){
  try(Cursor c=ctx.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}
  return u.getLastPathSegment()==null?"File":u.getLastPathSegment();
 }
 static void view(Activity a,Uri u,String name){
  if(group(name).equals("Other")){choose(a,u,name);return;}
  a.startActivity(new Intent(a,Viewer.class).setData(u).putExtra("name",name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
 }
 static void choose(Activity a,Uri u,String name){
  try{
   Uri target=u;String type=mime(name);
   if("content".equals(u.getScheme())){String t=a.getContentResolver().getType(u);if(t!=null&&!t.equals("application/octet-stream"))type=t;}
   else if(Build.VERSION.SDK_INT>=26)target=StreamProvider.grant(a,u,name);
   Intent open=new Intent(Intent.ACTION_VIEW).setDataAndType(target,type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   Intent chooser=Intent.createChooser(open,"Open with…");
   a.startActivity(chooser);
  }catch(Exception e){Toast.makeText(a,"Could not open the app chooser",Toast.LENGTH_SHORT).show();}
 }
 static HttpURLConnection connect(Uri u)throws IOException{
  HttpURLConnection h=(HttpURLConnection)new URL(u.toString()).openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(6500);h.setReadTimeout(16000);h.setRequestProperty("Accept-Encoding","identity");return h;
 }
 static InputStream input(Context c,Uri u)throws IOException{
  if("content".equals(u.getScheme()))return c.getContentResolver().openInputStream(u);
  HttpURLConnection h=connect(u);if(h.getResponseCode()!=200){h.disconnect();throw new IOException("File unavailable");}
  return new FilterInputStream(h.getInputStream()){public void close()throws IOException{try{super.close();}finally{h.disconnect();}}};
 }
}
