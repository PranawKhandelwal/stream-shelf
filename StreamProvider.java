package local.stream.shelf;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.os.storage.StorageManager;
import android.provider.OpenableColumns;
import android.system.*;
import java.io.*;
import java.net.*;
import java.util.*;
public class StreamProvider extends ContentProvider {
 static final Map<String,Uri> links=Collections.synchronizedMap(new LinkedHashMap<String,Uri>(){protected boolean removeEldestEntry(Map.Entry<String,Uri> x){return size()>128;}});
 static Uri grant(Context c,Uri u,String name){
  Uri id=new Uri.Builder().scheme("content").authority(c.getPackageName()+".stream").appendPath(UUID.randomUUID().toString()).appendPath(name).build();
  links.put(id.toString(),u);return id;
 }
 public boolean onCreate(){return true;}
 public String getType(Uri id){return Formats.mime(id.getLastPathSegment());}
 public Cursor query(Uri id,String[] cols,String sel,String[] args,String order){
  if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
  MatrixCursor c=new MatrixCursor(cols);Uri src=links.get(id.toString());if(src==null)return c;
  MatrixCursor.RowBuilder r=c.newRow();for(String key:cols){Object value=null;if(OpenableColumns.DISPLAY_NAME.equals(key))value=id.getLastPathSegment();else if(OpenableColumns.SIZE.equals(key))try{value=size(src);}catch(Exception ignored){}r.add(value);}return c;
 }
 static long size(Uri u)throws IOException{HttpURLConnection h=Formats.connect(u);try{h.setRequestMethod("HEAD");if(h.getResponseCode()!=200||h.getContentLengthLong()<0)throw new IOException();return h.getContentLengthLong();}finally{h.disconnect();}}
 public ParcelFileDescriptor openFile(Uri id,String mode)throws FileNotFoundException{
  Uri src=links.get(id.toString());if(src==null||!"r".equals(mode)||Build.VERSION.SDK_INT<26)throw new FileNotFoundException();
  return openRemote(src);
 }
 ParcelFileDescriptor openRemote(Uri src)throws FileNotFoundException{
  HandlerThread worker=new HandlerThread("File stream");worker.start();
  try{long len=size(src);return getContext().getSystemService(StorageManager.class).openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY,new ProxyFileDescriptorCallback(){
   long pos=-1;HttpURLConnection h;InputStream in;
   void closeStream(){if(h!=null)h.disconnect();if(in!=null)try{in.close();}catch(Exception ignored){}in=null;h=null;pos=-1;}
   public long onGetSize(){return len;}
   public int onRead(long offset,int count,byte[] out)throws ErrnoException{
    if(offset>=len)return 0;
    try{if(pos!=offset||in==null){closeStream();h=Formats.connect(src);if(offset!=0)h.setRequestProperty("Range","bytes="+offset+"-");if(h.getResponseCode()!=(offset==0?200:206))throw new IOException();in=new BufferedInputStream(h.getInputStream(),131072);pos=offset;}
     int n=(int)Math.min(len-offset,count),done=0;while(done<n){int r=in.read(out,done,n-done);if(r<=0)throw new EOFException();done+=r;pos+=r;}return done;
    }catch(Exception e){closeStream();throw new ErrnoException("read",OsConstants.EIO);}
   }
   public void onRelease(){closeStream();worker.quitSafely();}
  },new Handler(worker.getLooper()));}catch(Exception e){worker.quitSafely();throw new FileNotFoundException("Stream unavailable");}
 }
 public Uri insert(Uri id,ContentValues v){throw new UnsupportedOperationException();}
 public int update(Uri id,ContentValues v,String a,String[] b){throw new UnsupportedOperationException();}
 public int delete(Uri id,String a,String[] b){throw new UnsupportedOperationException();}
}
