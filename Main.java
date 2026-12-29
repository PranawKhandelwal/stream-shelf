package local.stream.shelf;
import android.os.*;
import android.widget.*;
import android.content.*;
import android.net.*;
import android.app.*;
import android.view.*;
import java.util.*;
import java.net.*;
import java.util.concurrent.*;
import org.json.*;
public class Main extends Frame {
 LinearLayout list;TextView status;ProgressBar progress;int epoch;ExecutorService pool;String base,path;
 String[] tabs(){return new String[]{"Nearby","Saved","Recent","Settings"};}
 public void onCreate(Bundle b){super.onCreate(b);go(0);}
 void go(int i){
  stopSearch();base=null;
  if(i==1||i==2){library(i,read(i==1?"saved":"recent"));return;}
  screen(i,i==0?"Nearby servers":"Settings",true);
  if(i==3){LinearLayout a=card(root,colors[1]);txt(a,"Discovery port",20,ink,true);txt(a,"Use the port shown in your server app.",15,sub,false);gap(a,10);pill(a,"Edit port   ·   "+port,white,accent,this::portDialog);
   section(root,"Local history");txt(root,"Saved and recent links stay on this device. They work while the same address and folder are shared.",15,sub,false);gap(root,10);pill(root,"Clear recent files",soft,ink,()->{prefs.edit().remove("recent").apply();toast("History cleared");});return;}
  LinearLayout hero=card(root,colors[1]);hero.setBackground(new Art(colors[1]));hero.setPadding(dp(18),dp(16),dp(wide?150:65),dp(16));
  txt(hero,"Wi-Fi & hotspot",22,ink,true);status=txt(hero,"",15,sub,false);
  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));hero.addView(progress,-1,dp(21));
  LinearLayout r=row(hero);pill(r,"Rescan",accent,white,this::scan);gap(r,6);pill(r,"Port "+port,white,ink,this::portDialog);
  gap(root,10);pill(root,"Open local file",soft,accent,()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),511));section(root,"Available devices");list=line(root,false);scan();
 }
 void server(String url){LinearLayout a=card(list,soft);LinearLayout l=row(a);icon(l,"Nearby",ink,colors[3],42);gap(l,10);LinearLayout column=line(l,false);flex(column);txt(column,Uri.parse(url).getAuthority(),18,ink,true);txt(column,"Online",14,0xff147245,false);gap(a,9);LinearLayout r=row(a);pill(r,"Browse files",accent,white,()->browse(url,"/"));gap(r,8);pill(r,"Browser",white,ink,()->external(url));gap(list,9);}
 boolean uploads;
 String targetServer,targetDir;
 void pickUpload(){
  targetServer=base;targetDir=path;
  startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),512);
 }
 void upload(Uri u,String file){
  String url=targetServer,dir=targetDir;
  if(url==null||dir==null){toast("Open the folder and select the file again");return;}
  if(file.isEmpty()||file.contains("..")||file.contains("/")||file.contains("\\")||file.contains("\"")||file.contains("\n")||file.contains("\r")){renameUpload(u,file);return;}
  ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setIndeterminate(true);bar.setMax(100);
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Uploading "+file).setMessage(Uri.parse(url).getAuthority()+dir).setView(bar).setCancelable(false).setNegativeButton("Cancel",null).show();
  java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean();
  java.util.concurrent.atomic.AtomicReference<HttpURLConnection> current=new java.util.concurrent.atomic.AtomicReference<>();
  dialog.getButton(-2).setOnClickListener(v->{cancelled.set(true);dialog.dismiss();new Thread(()->{HttpURLConnection c=current.get();if(c!=null)c.disconnect();}).start();});
  new Thread(()->{
   HttpURLConnection c=null;int result=0;
   try{
    long size=-1;
    try(android.database.Cursor cur=getContentResolver().query(u,new String[]{android.provider.OpenableColumns.SIZE},null,null,null)){if(cur!=null&&cur.moveToFirst()&&!cur.isNull(0))size=cur.getLong(0);}
    String edge="Shelf"+UUID.randomUUID().toString().replace("-","");
    byte[] head=("--"+edge+"\r\nContent-Disposition: form-data; name=\"files[]\"; filename=\""+file+"\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes("UTF-8");
    byte[] tail=("\r\n--"+edge+"--\r\n").getBytes("UTF-8");
    c=(HttpURLConnection)new URL(url+"api/file/upload?path="+Uri.encode(dir)).openConnection(java.net.Proxy.NO_PROXY);current.set(c);
    c.setConnectTimeout(8000);c.setReadTimeout(60000);c.setInstanceFollowRedirects(false);c.setRequestMethod("PUT");c.setDoOutput(true);c.setRequestProperty("Content-Type","multipart/form-data; boundary="+edge);
    if(size>=0)c.setFixedLengthStreamingMode(size+head.length+tail.length);else c.setChunkedStreamingMode(65536);
    if(cancelled.get())return;
    try(java.io.InputStream in=getContentResolver().openInputStream(u);java.io.OutputStream out=c.getOutputStream()){
     out.write(head);byte[] buffer=new byte[131072];long written=0;int n,last=-1;
     while((n=in.read(buffer))!=-1){if(cancelled.get())throw new java.io.InterruptedIOException();out.write(buffer,0,n);written+=n;
      if(size>0){int percent=(int)(written*100/size);if(percent!=last){last=percent;runOnUiThread(()->{bar.setIndeterminate(false);bar.setProgress(percent);});}}}
     out.write(tail);
    }
    result=c.getResponseCode();
   }catch(Exception e){if(c!=null&&!cancelled.get())try{result=c.getResponseCode();}catch(Exception ignored){}}
   finally{if(c!=null)c.disconnect();}
   int code=result;runOnUiThread(()->{
    if(cancelled.get()||isDestroyed()||isFinishing())return;dialog.dismiss();
    if(code>=200&&code<300){toast("Uploaded "+file);if(url.equals(base)&&dir.equals(path))browse(url,dir);}
    else if(code==409)renameUpload(u,file);
    else toast(code==403||code==401?"Enable Allow uploads on Host":code==0?"Upload interrupted. Check the connection and file name.":"Upload failed · HTTP "+code);
   });
  }).start();
 }
 void renameUpload(Uri u,String file){
  EditText e=new EditText(this);e.setText(file);e.selectAll();new AlertDialog.Builder(this).setTitle("Choose another filename").setMessage("This name is unavailable or already in use.").setView(e).setPositiveButton("Upload",(d,w)->upload(u,e.getText().toString().trim())).setNegativeButton("Cancel",null).show();
 }

 protected void onActivityResult(int req,int result,Intent d){if(req==512&&result==RESULT_OK&&d!=null&&d.getData()!=null){Uri u=d.getData();upload(u,Formats.name(this,u));return;}if(req==511&&result==RESULT_OK&&d!=null&&d.getData()!=null)Formats.view(this,d.getData(),Formats.name(this,d.getData()));} void stopSearch(){epoch++;if(pool!=null)pool.shutdownNow();}
 protected void onDestroy(){stopSearch();super.onDestroy();}
 void scan(){
  stopSearch();int id=epoch;list.removeAllViews();progress.setProgress(0);
  try{getSystemService(ConnectivityManager.class).bindProcessToNetwork(null);}catch(Exception ignored){}
  ArrayList<LocalLinks.Link> links=LocalLinks.all(this);
  if(links.isEmpty()){status.setText("Connect to Wi-Fi or start a hotspot, then tap Rescan.");return;}
  LinkedHashMap<String,LocalLinks.Link> targets=new LinkedHashMap<>();
  HashSet<String> self=new HashSet<>();for(LocalLinks.Link l:links)self.add(l.ip);
  for(LocalLinks.Link l:links)if(l.gateway!=null&&!self.contains(l.gateway))targets.put(l.gateway,l);
  for(LocalLinks.Link l:links){
   String prefix=l.ip.substring(0,l.ip.lastIndexOf('.')+1);int mine=Integer.parseInt(l.ip.substring(prefix.length()));
   int span=1<<(32-Math.max(24,l.bits)),first=mine/span*span;
   for(int x=first+1;x<first+span-1;x++){
    String dest=prefix+x;if(!self.contains(dest)&&!targets.containsKey(dest))targets.put(dest,l);
   }
  }
  if(targets.isEmpty()){status.setText("No other addresses on this network.");return;}
  int total=targets.size();progress.setMax(total);status.setText("Looking on "+links.size()+" local network"+(links.size()>1?"s":"")+" · port "+port);
  pool=Executors.newFixedThreadPool(16);
  for(Map.Entry<String,LocalLinks.Link> target:targets.entrySet()){
   LocalLinks.Link link=target.getValue();String url="http://"+target.getKey()+":"+port+"/";
   pool.execute(()->{
    boolean found=matches(link.network,url);
    runOnUiThread(()->{
     if(epoch!=id)return;if(found)server(url);
     progress.incrementProgressBy(1);
     if(progress.getProgress()==total)status.setText(list.getChildCount()==0?"No server found. Check the port and make sure both devices use the same Wi-Fi or hotspot.":"Choose a server below.");
    });
   });
  }
  pool.shutdown();
 }
 boolean matches(Network n,String url){
  HttpURLConnection h=null;
  try{
   h=(HttpURLConnection)(n==null?new URL(url).openConnection(java.net.Proxy.NO_PROXY):n.openConnection(new URL(url),java.net.Proxy.NO_PROXY));h.setConnectTimeout(950);h.setReadTimeout(1300);
   h.setInstanceFollowRedirects(false);h.setRequestProperty("Connection","close");h.getResponseCode();
   String name=h.getHeaderField("Server");return name!=null&&(name.startsWith("ShelfHost")||name.toLowerCase(java.util.Locale.ROOT).startsWith("shttps"));
  }catch(Exception e){return false;}finally{if(h!=null)h.disconnect();}
 }
 void external(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("No browser available");}}


 ArrayList<JSONObject> read(String key){ArrayList<JSONObject> a=new ArrayList<>();try{JSONArray j=new JSONArray(prefs.getString(key,"[]"));for(int i=0;i<j.length();i++)a.add(j.getJSONObject(i));}catch(Exception ignored){}return a;}
 boolean contains(JSONObject o){for(JSONObject k:read("saved"))if(k.optString("url").equals(o.optString("url")))return true;return false;}
 void remember(String k,JSONObject o,boolean add){ArrayList<JSONObject> a=read(k);for(int i=a.size()-1;i>=0;i--)if(a.get(i).optString("url").equals(o.optString("url")))a.remove(i);if(add)a.add(0,o);if(k.equals("recent")&&a.size()>50)a.remove(a.size()-1);prefs.edit().putString(k,new JSONArray(a).toString()).apply();}
 void browse(String url,String dir){
  stopSearch();LocalLinks.route(this,url);int id=epoch;base=url;path=dir;screen(0,"Loading files…",true);pill(root,"Back",soft,ink,this::onBackPressed);
  new Thread(()->{HttpURLConnection h=null;try{
   h=(HttpURLConnection)new URL(url+"api/file/list?path="+Uri.encode(dir)).openConnection();h.setConnectTimeout(4000);h.setReadTimeout(9000);h.setInstanceFollowRedirects(false);
   Scanner input=new Scanner(h.getInputStream(),"UTF-8").useDelimiter("\\A");boolean canSend="1".equals(h.getHeaderField("X-Shelf-Uploads"));JSONArray data=new JSONArray(input.next());input.close();
   ArrayList<JSONObject> files=new ArrayList<>();for(int i=0;i<data.length();i++){JSONObject o=data.getJSONObject(i);String n=o.optString("name");if(n.equals("..")||n.equals("."))continue;String p=(dir.equals("/")?"":dir)+"/"+n;o.put("path",p).put("base",url).put("url",url+"api/file/download?path="+Uri.encode(p));files.add(o);}
   runOnUiThread(()->{if(epoch==id){uploads=canSend;library(0,files);}});
  }catch(Exception e){runOnUiThread(()->{if(epoch==id){screen(0,"Folder unavailable",true);txt(root,"Check your connection or open the server in a browser to sign in.",16,sub,false);LinearLayout r=row(root);pill(r,"Back",soft,ink,this::onBackPressed);gap(r,8);pill(r,"Browser",accent,white,()->external(url));}});}finally{if(h!=null)h.disconnect();}}).start();
 }
 String kind(JSONObject o){return o.optBoolean("directory")?"Folders":Formats.group(o.optString("name"));}
 ArrayList<JSONObject> siblings=new ArrayList<>(); void open(JSONObject o){
  if(o.optBoolean("directory")){browse(o.optString("base"),o.optString("path"));return;}
  LocalLinks.route(this,o.optString("url"));String name=o.optString("name"),link=o.optString("url"),subtitle=null;
  if(kind(o).equals("Videos")&&name.lastIndexOf('.')>0){String stem=name.substring(0,name.lastIndexOf('.'));for(JSONObject side:siblings){String sideName=side.optString("name");if(!side.optBoolean("directory")&&side.optString("base").equals(o.optString("base"))&&side.optString("path").lastIndexOf('/')==o.optString("path").lastIndexOf('/')&&side.optString("path").startsWith(o.optString("path").substring(0,Math.max(0,o.optString("path").lastIndexOf('/')+1)))&&(sideName.equalsIgnoreCase(stem+".srt")||sideName.equalsIgnoreCase(stem+".vtt")||sideName.equalsIgnoreCase(stem+".ass"))){subtitle=side.optString("url");break;}}}
  if(subtitle!=null)startActivity(new Intent(this,Viewer.class).setData(Uri.parse(link)).putExtra("name",name).putExtra("subtitle",subtitle));else Formats.view(this,Uri.parse(link),name);remember("recent",o,true);
 }
 void menu(JSONObject o){boolean saved=contains(o);boolean folder=o.optBoolean("directory");
  String[] options=folder?new String[]{"Open folder",saved?"Remove from saved":"Save folder"}:new String[]{"Copy link",saved?"Remove from saved":"Save file","Open in browser","Open with…"};
  new AlertDialog.Builder(this).setTitle(o.optString("name")).setItems(options,(d,i)->{String url=o.optString("url");if(i==0){if(folder)open(o);else copy(url);}if(i==1){remember("saved",o,!saved);toast(saved?"Removed":"Saved");if(page==1)go(1);}if(i==2){external(url);remember("recent",o,true);}if(i==3){LocalLinks.route(this,url);Formats.choose(this,Uri.parse(url),o.optString("name"));remember("recent",o,true);}}).show();
 }
 class Files extends BaseAdapter{
  ArrayList<JSONObject> data=new ArrayList<>(),all;String query="",filter="All";boolean compact=prefs.getBoolean("compact",false);int sort=0;GridView grid;TextView count,empty;
  public int getCount(){return data.size();}public JSONObject getItem(int i){return data.get(i);}public long getItemId(int i){return i;}
  void refresh(){data.clear();for(JSONObject o:all)if((filter.equals("All")||kind(o).equals(filter))&&o.optString("name").toLowerCase(Locale.ROOT).contains(query))data.add(o);
   if(sort!=0)Collections.sort(data,(a,b)->{if(a.optBoolean("directory")!=b.optBoolean("directory"))return a.optBoolean("directory")?-1:1;if(sort==3)return Long.compare(b.optLong("modified"),a.optLong("modified"));return (sort==2?-1:1)*a.optString("name").compareToIgnoreCase(b.optString("name"));});
   count.setText(data.size()==1?"1 item":data.size()+" items");empty.setText(!all.isEmpty()?"No matches":page==1?"Use the ⋮ menu to save a file or folder.":page==2?"Files you open will appear here.":"This folder is empty.");
   grid.setNumColumns(compact?1:Math.max(2,(getResources().getConfiguration().screenWidthDp-(wide?240:30))/165));notifyDataSetChanged();grid.setSelection(0);
  }
  public View getView(int i,View old,ViewGroup p){
   JSONObject o=data.get(i);String type=kind(o);int color=colors[i%5];LinearLayout tile=layout(compact);tile.setBackground(box(compact?soft:color,22));pad(tile,compact?11:12,compact?8:10);
   LinearLayout top=compact?tile:row(tile);icon(top,type,ink,compact?color:0xaaffffff,40);
   if(compact)gap(tile,11);else{flex(txt(top,"",12,ink,false));more(top,o);}
   LinearLayout content=line(tile,false);if(compact)flex(content);else gap(content,7);
   TextView name=txt(content,o.optString("name"),15,ink,true);trim(name,compact?1:2);if(!compact)name.setMinLines(2);
   String hint=type.equals("Folders")?"Folder   ›":(type.equals("Videos")||type.equals("Audio")?"Play   ·   ":"")+o.optString("length","File");
   trim(txt(content,hint,13,sub,false),1);if(compact)more(tile,o);
   click(tile,()->open(o));tile.setOnLongClickListener(v->{menu(o);return true;});return tile;
  }
  void more(LinearLayout r,JSONObject o){View v=icon(r,"More",ink,0,42);click(v,()->menu(o));}
 }
 void library(int i,ArrayList<JSONObject> data){
  siblings=data;screen(i,null,false);Files f=new Files();f.all=data;f.sort=i==0?1:0;LinearLayout top=row(root);
  if(i==0){click(icon(top,"Back",ink,soft,44),this::onBackPressed);gap(top,8);}
  LinearLayout title=line(top,false);flex(title);TextView t=txt(title,i==0?(path.equals("/")?"Shared files":path.substring(path.lastIndexOf('/')+1)):i==1?"Saved":"Recent",wide?26:21,ink,true);trim(t,1);f.count=txt(title,"",13,sub,false);
  if(i==0&&uploads){pill(top,"Upload",accent,white,this::pickUpload);gap(top,6);}if(i==0&&wide){pill(top,"Browser",soft,ink,()->external(base));gap(top,8);}
  click(icon(top,"Settings",ink,soft,44),()->new AlertDialog.Builder(this).setTitle("Sort files").setSingleChoiceItems(new String[]{"Original order","Name A–Z","Name Z–A","Modified date"},f.sort,(d,v)->{f.sort=v;f.refresh();d.dismiss();}).show());gap(top,6);
  LinearLayout toggle=layout(true);top.addView(toggle);Runnable draw=new Runnable(){public void run(){toggle.removeAllViews();click(icon(toggle,f.compact?"Grid":"List",white,accent,44),()->{f.compact=!f.compact;prefs.edit().putBoolean("compact",f.compact).apply();f.refresh();run();});}};draw.run();
  gap(root,9);EditText search=new EditText(this);search.setSingleLine();search.setHint("Search files and folders");search.setTextSize(15);search.setHintTextColor(sub);search.setTextColor(ink);search.setBackground(box(soft,24));pad(search,17,6);root.addView(search,-1,dp(46));top.setFocusableInTouchMode(true);top.requestFocus();
  HorizontalScrollView sc=new HorizontalScrollView(this);sc.setHorizontalScrollBarEnabled(false);LinearLayout chips=layout(true);sc.addView(chips);root.addView(sc,-1,dp(60));ArrayList<TextView> choices=new ArrayList<>();
  for(String k:new String[]{"All","Folders","Videos","Audio","Images","Documents","Text","Archives","Other"}){TextView chip=pill(chips,k,k.equals("All")?accent:soft,k.equals("All")?white:ink,()->{f.filter=k;for(TextView c:choices){boolean on=k.contentEquals(c.getText());c.setTextColor(on?white:ink);c.setBackground(box(on?accent:soft,24));}f.refresh();});choices.add(chip);gap(chips,6);}
  f.empty=txt(root,"",16,sub,false);f.grid=new GridView(this);f.grid.setHorizontalSpacing(dp(10));f.grid.setVerticalSpacing(dp(10));f.grid.setEmptyView(f.empty);root.addView(f.grid,new LinearLayout.LayoutParams(-1,0,1));f.grid.setAdapter(f);f.refresh();
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(android.text.Editable e){}public void onTextChanged(CharSequence s,int a,int b,int c){f.query=s.toString().toLowerCase(Locale.ROOT);f.refresh();}});
 }
 public void onBackPressed(){if(base!=null&&!path.equals("/"))browse(base,path.substring(0,Math.max(1,path.lastIndexOf('/'))));else if(page!=0||base!=null)go(0);else super.onBackPressed();}
}
