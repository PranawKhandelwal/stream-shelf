package local.stream.shelf;
import android.app.*;
import com.phlox.server.Traffic;
import com.phlox.simpleserver.handlers.main.FilesRequestHandler;
import android.os.*;
import android.content.*;
import android.net.*;
import android.widget.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.database.Cursor;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
import com.phlox.simpleserver.*;import com.phlox.simpleserver.auth.User;import com.phlox.simpleserver.utils.*;
public class Host extends Frame {
 static volatile Web running;static volatile String error="";
 String chosen="";
 String ip(Context ctx){if(running!=null)return running.addr;LocalLinks.Link l=LocalLinks.selected(ctx,chosen);return l==null?"":l.ip;}
 String networks="";
 String linksNow(){StringBuilder s=new StringBuilder();for(LocalLinks.Link l:LocalLinks.all(this))s.append(l.iface).append(l.ip);return s.toString();}
 void selectLink(){ArrayList<LocalLinks.Link> all=LocalLinks.all(this);String[] labels=new String[all.size()];for(int i=0;i<labels.length;i++)labels[i]=all.get(i).label()+"   ("+all.get(i).iface+")";
  new AlertDialog.Builder(this).setTitle("Share on").setItems(labels,(d,i)->{chosen=all.get(i).ip;go(0);}).show();}
 final Analytics analytics=new Analytics(this);
 String[] tabs(){return new String[]{"Share","Folders","Settings","Analytics"};}
 String displayedError="";boolean active;Web shown;String lastIp;
 Runnable update=new Runnable(){public void run(){if(!active)return;if(!error.equals(displayedError)||shown!=running||!linksNow().equals(networks))go(page);else if(page==3&&analytics.tab!=3)analytics.refresh();body.postDelayed(this,2000);}};
 protected void onResume(){super.onResume();init(this);active=true;go(page);body.postDelayed(update,2000);}
 protected void onPause(){active=false;body.removeCallbacks(update);super.onPause();}
 static final String WHOLE="shelf:internal";
 static boolean allowed(Context c){return Build.VERSION.SDK_INT>=30?Environment.isExternalStorageManager():c.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)==0;}
 void selectWhole(){
  if(running!=null)return;
  if(!allowed(this)){if(Build.VERSION.SDK_INT<30)requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},41);
   else try{startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())),42);}
   catch(Exception ex){try{startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),42);}catch(Exception e){toast("Enable All files access in Android settings");}}
   return;
  }
  String old=prefs.getString("folder","");
  if(!old.isEmpty()&&!WHOLE.equals(old))try{getContentResolver().releasePersistableUriPermission(Uri.parse(old),3);}catch(Exception ignored){}
  prefs.edit().putString("folder",WHOLE).apply();go(0);
 }
 public void onRequestPermissionsResult(int request,String[] names,int[] results){super.onRequestPermissionsResult(request,names,results);if(request==77){if(results.length>0&&results[0]==0){prefs.edit().putBoolean("uploads",true).apply();go(page);toast("Uploads enabled");}return;}if(request==41){if(allowed(this))selectWhole();else toast("Storage permission is required for internal storage");}}
 void pick(){
  if(running!=null)return;
  new AlertDialog.Builder(this).setTitle("What do you want to share?").setItems(new String[]{"Entire internal storage","Choose one folder"},(d,i)->{if(i==0)selectWhole();else pickFolder();}).setNegativeButton("Cancel",null).show();
 }
 void pickFolder(){if(running!=null){toast("Stop sharing to change folders");return;}startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(3|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),1);}
 protected void onActivityResult(int request,int result,Intent data){
  if(request==812){if(result==RESULT_OK&&data!=null&&data.getData()!=null)analytics.write(data.getData());return;}if(request==511){if(result==RESULT_OK&&data!=null&&data.getData()!=null)Formats.view(this,data.getData(),Formats.name(this,data.getData()));return;}if(request==91){if(result==RESULT_OK&&data!=null)certificate(data.getData());return;}if(request==42){if(allowed(this))selectWhole();else toast("All files access is off");return;}if(result!=RESULT_OK||data==null)return;
  try{Uri u=data.getData();getContentResolver().takePersistableUriPermission(u,data.getFlags()&3);
   String old=getPreferences(0).getString("folder","");
   getPreferences(0).edit().putString("folder",u.toString()).apply();
   if(!old.isEmpty()&&!WHOLE.equals(old)&&!old.equals(u.toString()))getContentResolver().releasePersistableUriPermission(Uri.parse(old),3);
  }catch(Exception e){toast("Choose a readable local folder");}
 }

 void license(String file){try{new AlertDialog.Builder(this).setMessage(new Scanner(getAssets().open(file)).useDelimiter("\\A").next()).setPositiveButton("Close",null).show();}catch(Exception ignored){}}
 void folder(LinearLayout p,String uri){
  LinearLayout a=card(p,colors[0]);LinearLayout r=row(a);icon(r,"Folders",ink,0xaaffffff,44);gap(r,10);txt(r,"Shared folder",16,ink,true);gap(a,7);
  String name=WHOLE.equals(uri)?"Entire internal storage":uri.isEmpty()?"Choose a folder":DocumentsContract.getTreeDocumentId(Uri.parse(uri));trim(txt(a,name,20,ink,true),3);gap(a,9);
  if(running==null)pill(a,uri.isEmpty()?"Select folder":"Change folder",white,ink,this::pick);else txt(a,"Stop sharing to change folders.",14,sub,false);
 }
 void safety(LinearLayout p){LinearLayout b=card(p,colors[2]);txt(b,on("uploads")?"Uploads open · No login":"Read-only sharing",18,ink,true);txt(b,"Devices on the selected network can browse and download files"+(on("uploads")?" and add new files without a password. Existing files require editor access.":".")+(on("tls")?" HTTPS enabled.":" HTTP is unencrypted."),15,ink,false);}
 void qr(String url){
  try{com.google.zxing.common.BitMatrix m=new com.google.zxing.qrcode.QRCodeWriter().encode(url,com.google.zxing.BarcodeFormat.QR_CODE,512,512);
   android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(512,512,android.graphics.Bitmap.Config.ARGB_8888);int[] pixels=new int[512*512];for(int j=0;j<pixels.length;j++)pixels[j]=m.get(j%512,j/512)?ink:white;b.setPixels(pixels,0,512,0,0,512,512);
   ImageView image=new ImageView(this);image.setImageBitmap(b);image.setAdjustViewBounds(true);image.setMaxHeight(dp(300));new AlertDialog.Builder(this).setTitle("Open in a browser").setView(image).setMessage(url).setPositiveButton("Done",null).show();
  }catch(Exception ex){toast("QR code unavailable");}
 }
 void begin(String uri){if(running!=null||starting)return;error="";startForegroundService(new Intent(this,Share.class).putExtra("address",lastIp).putExtra("prefs",getLocalClassName()).putExtra("folder",uri).putExtra("port",port));body.postDelayed(()->go(page),550);} void go(int i){
  networks=linksNow();displayedError=error;Web w=shown=running;boolean live=w!=null;String addr=lastIp=ip(this),uri=prefs.getString("folder","");
  screen(i,i==0?"Sharing overview":i==1?"Folder access":i==3?"Analytics":"Host settings",true);
  if(live&&on("awake"))getWindow().addFlags(128);else getWindow().clearFlags(128);if(i==3){analytics.show();return;}if(i==1){folder(root,uri);gap(root,14);safety(root);gap(root,12);if(!live&&!uri.isEmpty())pill(root,"Forget folder",soft,ink,()->{try{getContentResolver().releasePersistableUriPermission(Uri.parse(uri),3);}catch(Exception ignored){}prefs.edit().remove("folder").apply();go(1);});return;}
  if(i==2){LinearLayout a=card(root,colors[1]);txt(a,(on("tls")?"HTTPS":"HTTP")+" port   ·   "+port,20,ink,true);txt(a,"Use the same port on both devices.",15,sub,false);gap(a,9);if(!live&&!starting)pill(a,"Edit port",white,ink,this::portDialog);else txt(a,"Stop sharing to edit the port.",14,sub,false);
   options(live||starting);section(root,"Sharing behavior");txt(root,"Sharing continues when you leave the app. It stops when you tap Stop sharing or lose the selected Wi-Fi or hotspot address.",16,sub,false);section(root,"Open-source licenses");LinearLayout r=row(root);pill(r,"SHTTPS",soft,ink,()->license("shttps.txt"));gap(r,8);pill(r,"LGPL",soft,ink,()->license("lgpl.txt"));gap(r,6);pill(r,"ZXing",soft,ink,()->license("zxing.txt"));return;}
  LinearLayout local=row(root);pill(local,"Open local file",accent,white,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),511));gap(local,7);LinearLayout tools=local;pill(tools,"Activity log",soft,accent,()->new AlertDialog.Builder(this).setTitle("Host activity").setMessage(history()).setPositiveButton("Close",null).show());gap(tools,6);if(live)pill(row(root),"Open browser",soft,accent,()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(w.url))));gap(root,10);LinearLayout banner=card(root,colors[1]);banner.setBackground(new Art(live?colors[3]:colors[1]));
  LinearLayout state=row(banner);icon(state,"Share",ink,0xccffffff,38);gap(state,9);txt(state,live?"Sharing now":addr.isEmpty()?"No local connection":"Sharing off",16,ink,true);
  gap(banner,7);txt(banner,live?w.url:addr.isEmpty()?"Join Wi-Fi or start a hotspot":uri.isEmpty()?"Select a folder":"Ready to share",wide?27:21,ink,true);
  if(live&&w.url.startsWith("http:"))txt(banner,"PC finder  ·  shelfhost.netlify.app",14,ink,false);
  if(live){Chronometer timer=new Chronometer(this);timer.setBase(w.started);timer.setFormat("Live for %s");timer.setTextColor(ink);timer.start();banner.addView(timer);}
  else txt(banner,addr.isEmpty()?"Join the same network as the player.":"Port "+port+"   ·   "+addr,15,ink,false);
  if(!live&&!addr.isEmpty()){LocalLinks.Link chosenLink=LocalLinks.selected(this,addr);if(chosenLink!=null){gap(banner,8);pill(banner,"Network  ·  "+chosenLink.iface+"   ▾",white,accent,this::selectLink);}}gap(banner,12);LinearLayout r=row(banner);
  if(live){pill(r,"Stop sharing",ink,white,()->stopService(new Intent(this,Share.class)));gap(r,7);pill(r,"QR code",white,ink,()->qr(w.url));}
  else pill(r,uri.isEmpty()?"Choose folder":"Start sharing",accent,white,()->{
   if(uri.isEmpty()){pick();return;}if(addr.isEmpty()){toast("Join Wi-Fi or turn on the hotspot");return;}
   if(WHOLE.equals(uri)){if(on("uploads")&&Build.VERSION.SDK_INT<30&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=0){requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},77);return;}if(!allowed(this)){selectWhole();return;}new AlertDialog.Builder(this).setTitle("Share entire internal storage?").setMessage("All accessible pictures, downloads and documents will be shared. Check access and editing permissions before continuing.").setNegativeButton("Cancel",null).setPositiveButton("Start sharing",(d,v)->begin(uri)).show();}else begin(uri);});
  if(!error.isEmpty())txt(root,error,16,0xff962146,false);
  gap(root,14);LinearLayout pair=line(root,wide);pair.setGravity(48);LinearLayout left=line(pair,false);gap(pair,12);LinearLayout right=line(pair,false);if(wide){flex(left);flex(right);}
  folder(left,uri);LinearLayout network=card(right,soft);txt(network,"Connect a device",18,ink,true);txt(network,live?(on("tls")?"Scan the QR code or open the HTTPS address in your browser.":"Open Nearby in Stream Shelf or scan the QR code with a camera."):"Start sharing, then open Nearby in the player on the same Wi-Fi or hotspot.",15,sub,false);gap(network,10);
  if(live)pill(network,"Copy address",white,accent,()->copy(w.url));else pill(network,"Port settings",white,accent,()->go(2));
  gap(root,14);safety(root);
 }
 public void onBackPressed(){if(page==0)super.onBackPressed();else go(0);}
 public static class Share extends Service {
  public IBinder onBind(Intent i){return null;}
  Handler timer=new Handler(Looper.getMainLooper());
  Runnable watch=new Runnable(){public void run(){if(running!=null&&engine.isServerRunning()&&LocalLinks.present(Share.this,running.iface,running.addr))timer.postDelayed(this,3000);else stopSelf();}};
  public int onStartCommand(Intent i,int flags,int id){
   if(running!=null||starting)return START_NOT_STICKY;
   getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("share","Folder sharing",2));
   PendingIntent p=PendingIntent.getActivity(this,0,new Intent(this,Host.class),PendingIntent.FLAG_IMMUTABLE);
   startForeground(2,new Notification.Builder(this,"share").setSmallIcon(getApplicationInfo().icon).setContentTitle("Stream Shelf Host").setContentText("Sharing files. Tap to manage.").setContentIntent(p).setOngoing(true).build());
   starting=true;new Thread(()->{try{String a=i.getStringExtra("address");LocalLinks.Link link=LocalLinks.selected(this,a);if(link==null||!link.ip.equals(a))throw new IOException("Select an active Wi-Fi or hotspot address");if(WHOLE.equals(i.getStringExtra("folder"))&&!allowed(this))throw new IOException();Web w=new Web(this,a,i.getIntExtra("port",8080),i.getStringExtra("folder"),getSharedPreferences(i.getStringExtra("prefs"),0));w.prefName=i.getStringExtra("prefs");running=w;timer.post(watch);}
   catch(Exception|LinkageError ex){error="Start failed. "+ex.getMessage();log(error);stopSelf();}finally{starting=false;}}).start();
   return START_NOT_STICKY;
  }
  public void onDestroy(){timer.removeCallbacks(watch);Web w=running;running=null;if(w!=null){starting=true;new Thread(()->{try{w.stop();}finally{starting=false;}}).start();}super.onDestroy();}
 }
 static SHTTPSConfigAndroid cfg;static SHTTPSApp engine;
 static final LinkedList<String> events=new LinkedList<>();
 static synchronized void log(String text){events.addFirst(new java.text.SimpleDateFormat("HH:mm:ss   ",Locale.US).format(new Date())+text);if(events.size()>120)events.removeLast();}
 static synchronized String history(){return events.isEmpty()?"No activity yet":android.text.TextUtils.join("\n",events);}
 static synchronized void init(Context c){
  if(engine!=null)return;
  com.phlox.server.utils.SHTTPSLoggerProxy.setFactory(tag->new com.phlox.server.utils.SHTTPSLoggerProxy.EmptyLogger(){
   public void i(String m){log(m);}public void w(String m){log(m);}public void e(String m){log(m);}public void e(String m,Throwable t){log(m);}public void w(String m,Throwable t){log(m);}
  });
  Context ctx=c.getApplicationContext();PlatformUtilsAndroid platform=new PlatformUtilsAndroid(ctx);
  cfg=new SHTTPSConfigAndroid(ctx,"shelfEngine",platform);cfg.setRootDir(ctx.getFilesDir().getAbsolutePath());
  engine=SHTTPSApp.init(cfg,platform,new com.phlox.simpleserver.database.DatabaseFabricAndroid(ctx,platform));
 }
 boolean on(String k){return prefs.getBoolean(k,k.equals("listing")||k.equals("atomic"));}
 void option(LinearLayout p,String key,String name,String desc){
  LinearLayout r=row(p);pad(r,0,6);LinearLayout t=line(r,false);flex(t);txt(t,name,16,ink,true);txt(t,desc,13,sub,false);
  Switch sw=new Switch(this);sw.setContentDescription(name);sw.setChecked(on(key));sw.setEnabled(running==null&&!starting);r.addView(sw);
  sw.setOnCheckedChangeListener((v,b)->{
   if(b&&key.equals("uploads")&&WHOLE.equals(prefs.getString("folder",""))&&Build.VERSION.SDK_INT<30&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=0){sw.setChecked(false);requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},77);return;}
   prefs.edit().putBoolean(key,b).apply();if(key.equals("uploads")&&b&&!WHOLE.equals(prefs.getString("folder","")))toast("Choose a writable folder to accept uploads");
  });
 }
 void login(){
  LinearLayout f=layout(false);pad(f,22,4);EditText u=new EditText(this),p=new EditText(this);u.setHint("Username");u.setSingleLine();u.setText(prefs.getString("user","shelf"));p.setHint("New password");p.setInputType(129);f.addView(u);f.addView(p);
  new AlertDialog.Builder(this).setTitle("Optional editor login").setView(f).setMessage("This is for managing existing files. New uploads never require a login. Use HTTPS for credentials.").setPositiveButton("Save",(d,w)->{
   String name=u.getText().toString().trim(),pass=p.getText().toString();if(!name.matches("[a-zA-Z0-9_.-]{1,40}")||name.equalsIgnoreCase("guest")||pass.length()<8||pass.contains(":")){toast("Use a simple username and 8+ password characters without a colon");return;}
   prefs.edit().putString("user",name).putString("hash",Utils.sha256(Utils.hashFNV1a32(pass))).apply();go(2);
  }).setNeutralButton("Remove login",(d,w)->{prefs.edit().remove("hash").putBoolean("db",false).apply();go(2);}).setNegativeButton("Cancel",null).show();
 }
 void textSetting(String k,String name,String hint){
  EditText e=new EditText(this);e.setText(prefs.getString(k,""));e.setHint(hint);
  new AlertDialog.Builder(this).setTitle(name).setView(e).setMessage(hint).setPositiveButton("Apply",(d,w)->{String s=e.getText().toString().trim();if(k.equals("limit")&&!s.isEmpty()&&!s.matches("[0-9]{1,6}")){toast("Enter a number");return;}prefs.edit().putString(k,s).apply();go(2);}).setNegativeButton("Cancel",null).show();
 }
 void certificate(Uri uri){
  EditText p=new EditText(this);p.setInputType(129);new AlertDialog.Builder(this).setTitle("PKCS#12 password").setMessage("Use the same password for the key and certificate store.").setView(p).setPositiveButton("Import",(d,w)->{
   try(InputStream in=getContentResolver().openInputStream(uri)){String pass=p.getText().toString();ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))>0){out.write(buf,0,n);if(out.size()>1048576)throw new IOException();}
    byte[] bytes=out.toByteArray();java.security.KeyStore ks=java.security.KeyStore.getInstance("PKCS12");ks.load(new ByteArrayInputStream(bytes),pass.toCharArray());boolean valid=false;for(String alias:Collections.list(ks.aliases()))if(ks.isKeyEntry(alias)&&ks.getKey(alias,pass.toCharArray()) instanceof java.security.PrivateKey)valid=true;if(!valid)throw new IOException();
    cfg.setTLSCert(bytes);cfg.setTLSKeystorePassword(pass);cfg.setTLSKeyPassword(pass);prefs.edit().putBoolean("tls",true).apply();go(2);
   }catch(Exception x){toast("Could not import this certificate and key");}
  }).setNegativeButton("Cancel",null).show();
 }
 void profiles(boolean locked){
  section(root,"Sharing profiles");
  LinearLayout a=card(root,colors[1]);txt(a,"Save a setup",18,ink,true);
  txt(a,"Profiles remember the folder, port, listing, WebDAV, rate limit and IP list. Login and HTTPS stay global. Loading a profile turns editing off.",14,sub,false);
  if(locked)return;
  gap(a,8);pill(a,"Save current setup",white,accent,()->{
   EditText e=new EditText(this);e.setHint("Profile name");
   new AlertDialog.Builder(this).setTitle("Save setup").setView(e).setPositiveButton("Save",(d,w)->{
    String name=e.getText().toString().trim();if(name.isEmpty())return;
    try{JSONObject j=new JSONObject();j.put("folder",prefs.getString("folder",""));j.put("port",port);for(String k:new String[]{"index","listing","dav","atomic","awake"})j.put(k,on(k));for(String k:new String[]{"ips","limit"})j.put(k,prefs.getString(k,""));prefs.edit().putString("setup."+name,j.toString()).apply();go(2);}catch(Exception x){toast("Could not save profile");}
   }).setNegativeButton("Cancel",null).show();
  });
  for(String k:new TreeSet<String>(prefs.getAll().keySet()))if(k.startsWith("setup.")){gap(a,7);pill(a,k.substring(6),white,ink,()->new AlertDialog.Builder(this).setTitle(k.substring(6)).setMessage("Folder access may need to be granted again.").setPositiveButton("Load",(d,w)->{
   try{JSONObject o=new JSONObject(prefs.getString(k,""));SharedPreferences.Editor e=prefs.edit().putBoolean("uploads",false);port=o.getInt("port");e.putInt("port",port);for(String field:new String[]{"index","listing","dav","atomic","awake"})e.putBoolean(field,o.getBoolean(field));for(String field:new String[]{"folder","ips","limit"})e.putString(field,o.getString(field));e.apply();go(0);}catch(Exception x){toast("Could not load profile");}
  }).setNeutralButton("Delete",(d,w)->{prefs.edit().remove(k).apply();go(2);}).setNegativeButton("Cancel",null).show());}
 }

 void options(boolean locked){section(root,"File transfers");option(card(root,colors[3]),"uploads","Allow uploads","No login required. Anyone allowed on this network can add new files. Use a trusted network.");profiles(locked);
  section(root,"Access & privacy");LinearLayout a=card(root,soft);String user=prefs.getString("hash","").isEmpty()?"No login":prefs.getString("user","");
  txt(a,"Editor   ·   "+user,17,ink,true);txt(a,"No login for browsing or new uploads. Set an optional login to replace, move or delete files when uploads are on.",14,sub,false);
  if(!locked){gap(a,7);pill(a,"Editor login",white,accent,this::login);gap(a,7);pill(a,on("tls")?"Switch to HTTP":"Import HTTPS certificate",white,accent,()->{if(on("tls")){prefs.edit().putBoolean("tls",false).apply();go(2);}else startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),91);});}
  option(a,"web","Web login","Use the login page instead of HTTP Basic when a login is set.");
  
  option(a,"atomic","Atomic uploads","Finish a transfer before replacing the old file.");
  section(root,"Files & web hosting");a=card(root,colors[3]);
  option(a,"listing","Directory listing","Let visitors browse folders. Direct file URLs still work when off.");
  option(a,"index","Serve index pages","Open index.html in place of the folder view.");
  option(a,"dav","WebDAV","Connect a file manager. Use Basic for protected shares.");
  option(a,"awake","Keep screen on","While this dashboard is visible and sharing.");
  section(root,"Network & services");a=card(root,soft);
  option(a,"db","SQLite browser","Private host database. Requires login. Remote SQL is off.");
  option(a,"channels","WebSocket channels","Enable the SHTTPS channel API and dynamic rooms.");
  if(!locked){gap(a,6);pill(a,"Allowed IPs",white,accent,()->textSetting("ips","Allowed IP addresses","Comma-separated addresses. Leave empty for all local clients."));gap(a,6);pill(a,"Request limit",white,accent,()->textSetting("limit","Requests per minute","Leave blank or enter 0 for unlimited."));}
  txt(a,"Allowed IPs  ·  "+(prefs.getString("ips","").isEmpty()?"All on this network":prefs.getString("ips","")),14,sub,false);txt(a,"Requests/min  ·  "+(prefs.getString("limit","").isEmpty()?"Unlimited":prefs.getString("limit","")),14,sub,false);
 }
 static volatile boolean starting;
 static class Web{
  private javax.jmdns.JmDNS dns;
  private android.net.wifi.WifiManager.MulticastLock multicast;
  private volatile boolean stopped;
  private void publishNearby(javax.jmdns.JmDNS local,int port) throws Exception {
   while(!stopped){
    JSONArray peers=new JSONArray();
    for(javax.jmdns.ServiceInfo service:local.list("_streamshelf._tcp.local.",1200)){
     String server=service.getServer();
     if(server==null||!server.matches("(?i)streamshelf(-[0-9]+)?[.]local[.]?")||service.getPort()<1||service.getPort()>65535)continue;
     if(service.getInet4Addresses().length==0)continue;
     peers.put(new JSONObject().put("name",server.replaceFirst("[.]$","")).put("port",service.getPort()));
     if(peers.length()>=128)break;
    }
    String data=new JSONObject().put("service","stream-shelf-v1").put("ip",addr).put("peers",peers).toString();
    synchronized(this){if(stopped)return;FilesRequestHandler.nearbyShelfHosts=data;}
    Thread.sleep(5000);
   }
  }
  private void advertise(int port){
   new Thread(()->{
    try{
     synchronized(this){
      if(stopped)return;
      android.net.wifi.WifiManager wifi=(android.net.wifi.WifiManager)app.getSystemService(Context.WIFI_SERVICE);
      if(wifi!=null){multicast=wifi.createMulticastLock("StreamShelf");multicast.acquire();}
     }
     javax.jmdns.JmDNS local=javax.jmdns.JmDNS.create(java.net.InetAddress.getByName(addr),"streamshelf");
     synchronized(this){
      if(stopped){local.close();return;}
      dns=local;
     }
     local.registerService(javax.jmdns.ServiceInfo.create("_streamshelf._tcp.local.","Stream Shelf",port,"version=1"));
     try{publishNearby(local,port);}catch(Exception ignored){if(!stopped)log("Nearby list unavailable");}
    }catch(Exception|LinkageError e){closeDiscovery();log("Local name unavailable. Use the IP address.");}
   },"Shelf discovery").start();
  }
  private synchronized void closeDiscovery(){
   stopped=true;
   FilesRequestHandler.nearbyShelfHosts=null;
   if(multicast!=null && multicast.isHeld())multicast.release();
   if(dns!=null)try{dns.close();}catch(Exception ignored){}
   dns=null;
  }
  long started=SystemClock.elapsedRealtime();String addr,url,iface;Context app;String prefName;Traffic traffic;
  Web(Context ctx,String ip,int port,String dir,SharedPreferences p)throws Exception{
   init(ctx);app=ctx.getApplicationContext();addr=ip;boolean tls=p.getBoolean("tls",false);url=(tls?"https":"http")+"://"+ip+":"+port+"/";
   String hash=p.getString("hash","");boolean auth=!hash.isEmpty(),edit=p.getBoolean("uploads",false);
   String folder=WHOLE.equals(dir)?Environment.getExternalStorageDirectory().getAbsolutePath():dir;
   cfg.setRootDir(folder);if(cfg.getRootDir()==null||!cfg.getRootDir().canRead())throw new IOException("Select a readable folder again");
   if(edit&&!cfg.getRootDir().canWrite())throw new IOException("Select the folder again to allow changes");
   LocalLinks.Link link=LocalLinks.selected(ctx,ip);if(link==null||!link.ip.equals(ip))throw new IOException("Network unavailable");iface=link.iface;cfg.setPort(port);cfg.setAllowedNetworkInterfaces(new String[]{iface});
   cfg.setRenderFolders(p.getBoolean("listing",true));cfg.setRedirectToIndex(p.getBoolean("index",false));cfg.setAllowEditing(edit);cfg.setBoolean("shelf_editor",auth);cfg.setWebDavSupport(p.getBoolean("dav",false));cfg.setAtomicUploadsEnabled(p.getBoolean("atomic",true));
   cfg.setUseTLS(tls);if(tls&&cfg.getTLSCert()==null)throw new IOException("Import the HTTPS certificate again");
   cfg.setStoreUsersInDatabase(false);cfg.setAllowedUserRegistration(false);
   cfg.setAuthMode(!auth&&!edit?SHTTPSConfig.AuthMode.NONE:!auth?SHTTPSConfig.AuthMode.BASIC_AUTH:p.getBoolean("web",false)?SHTTPSConfig.AuthMode.WEB:SHTTPSConfig.AuthMode.BASIC_AUTH);
   User user=new User(p.getString("user","shelf"),hash);if(edit)user.fsRights=EnumSet.allOf(User.FileSystemRights.class);user.dbRights.add(User.DBRights.READ_SCHEMA);cfg.setUsers(auth?Collections.singletonList(user):Collections.emptyList());
   String ips=p.getString("ips","");Set<String> allowed=new HashSet<>();for(String x:ips.split(","))if(!x.trim().isEmpty())allowed.add(x.trim());
   cfg.setWhiteList(allowed);cfg.setWhiteListMode(allowed.isEmpty()?EnumSet.noneOf(SHTTPSConfig.WhiteListMode.class):EnumSet.of(SHTTPSConfig.WhiteListMode.PREDEFINED));
   String limit=p.getString("limit","");cfg.setGlobalRateLimit(limit.isEmpty()?0:Integer.parseInt(limit));cfg.setRateLimiterTrustToIPHeaders(false);
   cfg.setDatabaseEnabled(auth&&p.getBoolean("db",false));cfg.setDatabasePath(new File(ctx.getFilesDir(),"shelf.sqlite").getAbsolutePath());cfg.setAllowDatabaseCustomSqlRemoteApi(false);cfg.setAllowDatabaseTableDataEditingApi(false);
   cfg.setChannelsEnabled(p.getBoolean("channels",false));cfg.setAllowDynamicChannelCreation(p.getBoolean("channels",false));
   engine.notifyConfigChanged();engine=SHTTPSApp.getInstance();engine.initIO();Traffic previous=Traffic.current;traffic=new Traffic();Traffic.current=traffic;try{engine.startServer();}catch(Exception ex){Traffic.current=previous;throw ex;}log("Started "+url);if(!tls)advertise(port);
  }
  void stop(){engine.stopServer();closeDiscovery();traffic.finish();Analytics.record(app,prefName,traffic.snapshot(60));engine.setDatabase(null);log("Sharing stopped");}
 }
}
