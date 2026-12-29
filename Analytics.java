package local.stream.shelf;
import android.app.*;
import android.os.*;
import android.view.*;
import android.graphics.*;
import android.widget.*;
import android.content.*;
import android.net.Uri;
import com.phlox.server.Traffic;
import com.phlox.server.Traffic.Snapshot;
import com.phlox.server.Traffic.Row;
import java.util.*;
import java.io.*;
import org.json.*;

final class Analytics {
 final Host h;int seconds=60,tab=0;LinearLayout stats;String export;
 final String[] sections={"Overview","Clients","Files","History","Errors"};
 final String[] types={"Upload requests","Folder lists","File requests","Browser assets","Other"};
 Analytics(Host host){h=host;}
 static String size(long bytes){double n=bytes;String[] u={"B","KB","MB","GB","TB"};int i=0;while(n>=1000&&i<4){n/=1000;i++;}return String.format(Locale.US,n>=100||i==0?"%.0f %s":"%.1f %s",n,u[i]);}
 static String duration(long seconds){return String.format(Locale.US,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);}
 static String when(long t){return new java.text.SimpleDateFormat("MMM d, HH:mm",Locale.getDefault()).format(new Date(t));}
 static String percent(long x,long n){return n==0?"—":String.format(Locale.US,"%.1f%%",100.0*x/n);}
 static synchronized void record(Context c,String pref,Snapshot s){
  if(s.requests==0)return;
  try{SharedPreferences p=c.getSharedPreferences(pref,0);JSONArray old=new JSONArray(p.getString("sessionStats","[]")),list=new JSONArray();
   JSONObject j=new JSONObject().put("start",s.start).put("duration",s.elapsed).put("sent",s.sent).put("received",s.received).put("requests",s.requests).put("failed",s.failed).put("uploads",s.uploads).put("clients",s.clients);
   list.put(j);for(int i=0;i<old.length()&&list.length()<30;i++)if(old.getJSONObject(i).getLong("start")!=s.start)list.put(old.getJSONObject(i));
   p.edit().putString("sessionStats",list.toString()).apply();
  }catch(Exception ignored){}
 }
 LinearLayout strip(){HorizontalScrollView sc=new HorizontalScrollView(h);sc.setHorizontalScrollBarEnabled(false);h.root.addView(sc,-1,-2);LinearLayout r=h.layout(true);sc.addView(r);return r;}
 void show(){
  LinearLayout nav=strip();
  for(int j=0;j<sections.length;j++){int i=j;h.pill(nav,sections[i],tab==i?h.accent:h.soft,tab==i?h.white:h.ink,()->{tab=i;h.go(3);});h.gap(nav,5);}
  h.gap(h.root,10);
  if(tab==0){LinearLayout r=strip();for(int n:new int[]{60,300,3600}){h.pill(r,n==60?"1 min":n==300?"5 min":"1 hour",n==seconds?h.ink:h.soft,n==seconds?h.white:h.ink,()->{seconds=n;h.go(3);});h.gap(r,5);}
   h.pill(r,"Export CSV",h.colors[3],h.ink,this::save);
  }
  stats=h.line(h.root,false);refresh();
 }
 void metric(LinearLayout parent,String label,String value,String hint,int color){
  LinearLayout a=h.card(parent,color);h.flex(a);h.txt(a,label,14,h.sub,true);h.txt(a,value,h.wide?24:19,h.ink,true);h.txt(a,hint,12,h.sub,false);
 }
 void row(String left,String value,String info,String right,String value2,String info2,int x,int y){
  h.gap(stats,10);LinearLayout a=h.row(stats);a.setGravity(48);metric(a,left,value,info,h.colors[x]);h.gap(a,9);metric(a,right,value2,info2,h.colors[y]);
 }
 void entry(LinearLayout list,String name,String value,long qty,long total,int color){
  LinearLayout r=h.row(list);TextView t=h.txt(r,name,14,h.ink,true);h.flex(t);h.trim(t,2);h.txt(r,value,13,h.sub,true);
  ProgressBar b=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);b.setMax(1000);b.setProgress(total==0?0:(int)Math.min(1000,qty*1000.0/total));b.setProgressTintList(android.content.res.ColorStateList.valueOf(color));list.addView(b,-1,h.dp(12));h.gap(list,5);
 }
 void refresh(){
  if(stats==null||h.page!=3)return;stats.removeAllViews();
  if(tab==3){history();return;}
  Snapshot s=Traffic.current.snapshot(seconds);boolean active=Host.running!=null;
  h.gap(stats,8);h.txt(stats,(active?"Live":"Last session")+"   ·   "+duration(s.elapsed)+"   ·   "+s.requests+" requests",14,h.sub,true);
  if(!active&&s.requests==0){h.txt(stats,"Start sharing to collect data. Completed sessions are in History.",16,h.sub,false);return;}
  if(tab==4){
   row("Server errors",percent(s.status[4],s.responded),s.status[4]+" replies (5xx)","Client errors",percent(s.status[3],s.responded),s.status[3]+" replies (4xx)",2,0);
   h.section(stats,"HTTP errors by request");
   LinearLayout box=h.card(stats,h.soft);
   if(s.issues.isEmpty())h.txt(box,"No HTTP errors for this session.",16,h.ink,true);
   ArrayList<Map.Entry<String,Long>> reasons=new ArrayList<>(s.issues.entrySet());
   reasons.sort((a,b)->Long.compare(b.getValue(),a.getValue()));
   for(Map.Entry<String,Long> issue:reasons){
    String key=issue.getKey();long n=issue.getValue();
    entry(box,key,n+"  ·  "+percent(n,s.failed),n,s.failed,key.startsWith("5")?0xffac3254:h.accent);
    String hint;
    switch(key.substring(0,3)){
     case "401":hint="Sign-in requested. The first upload prompt can generate this.";break;
     case "403":hint="Permission denied. Check access settings and folder permissions.";break;
     case "404":hint="Missing page, moved file or folder no longer accessible.";break;
     case "405":hint="The server does not accept that request method.";break;
     case "415":hint="Unsupported preview or media type.";break;
     case "416":hint="Requested byte range is outside the file.";break;
     case "429":hint="Request limit reached. Review the rate limit in Host settings.";break;
     default:hint=key.startsWith("5")?"Host could not complete the request. See Activity log.":"Client request rejected.";
    }
    h.txt(box,hint,13,h.sub,false);h.gap(box,8);
   }
   h.txt(stats,"Shares of this session’s HTTP errors, including sign-in challenges. Browser JavaScript failures and interrupted streams are separate.",14,h.sub,false);
   h.txt(stats,s.aborted+" interrupted requests",15,h.ink,true);return;
  }
  if(tab==1||tab==2){boolean clients=tab==1;List<Row> data=clients?s.hosts:s.files;
   h.section(stats,clients?"Traffic by client IP":"Most transferred files");
   h.txt(stats,clients?"Each IP is counted once per session. Multiple people may share an IP.":"Ranked by outgoing bytes. Seeks count as separate requests. Matching filenames are grouped.",14,h.sub,false);
   LinearLayout panel=h.card(stats,h.soft);int n=0;long max=data.isEmpty()?0:data.get(0).sent+data.get(0).received;
   for(Row r:data){if(++n>15)break;entry(panel,r.name,size(r.sent+r.received),r.sent+r.received,max,h.accent);h.txt(panel,r.requests+" requests"+(clients?"   ·   "+size(r.received)+" in   ·   "+r.errors+" errors":""),13,h.sub,false);h.gap(panel,9);}
   if(data.isEmpty())h.txt(panel,"No transfers yet",15,h.sub,false);
   h.txt(stats,"Top 15 shown. IPs and filenames stay in memory until the next session or process exit.",13,h.sub,false);return;
  }
  if(s.failed>0){h.gap(stats,10);h.pill(stats,"See error details · "+s.failed,h.colors[2],h.ink,()->{tab=4;h.go(3);});}
  row("Sent",size(s.sent),active?size(s.currentOut)+"/s":"Session total","Received",size(s.received),active?size(s.currentIn)+"/s":"Session total",1,3);
  h.gap(stats,11);LinearLayout card=h.card(stats,h.soft);
  h.txt(card,"Network throughput",18,h.ink,true);LinearLayout tags=h.row(card);h.txt(tags,"●  Sent   ",14,h.accent,true);h.txt(tags,"●  Received",14,0xff087358,true);
  long max=1;for(int i=0;i<60;i++)max=Math.max(max,Math.max(s.out[i],s.in[i]));final long high=max;
  h.txt(card,size(high/(seconds/60))+"/s",12,h.sub,false);
  card.addView(new View(h){Paint pen=new Paint(1);protected void onDraw(Canvas c){
   float w=getWidth(),height=getHeight()-6;pen.setStrokeWidth(2);pen.setColor(0xffdadcee);
   for(int j=0;j<5;j++)c.drawLine(0,3+height*j/4,w,3+height*j/4,pen);
   for(int j=0;j<2;j++){long[] cells=j==0?s.out:s.in;Path path=new Path();for(int k=0;k<60;k++){float x=w*k/59f,y=3+height*(1-cells[k]/(float)high);if(k==0)path.moveTo(x,y);else path.lineTo(x,y);}
    pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(h.dp(2));pen.setStrokeJoin(Paint.Join.ROUND);pen.setColor(j==0?h.accent:0xff087358);c.drawPath(path,pen);}}
  },-1,h.dp(126));
  h.txt(card,"Last "+(seconds/60)+" min   ·   "+(seconds/60)+" s averages   ·   "+(active?"live":"stopped"),12,h.sub,false);
  row("Client IPs",""+s.clients,s.active+" connected","Connections",""+s.open,"Peak "+s.peak,0,4);
  row("Uploads",""+s.uploads,"Successful requests","Range replies",""+s.partial,"HTTP 206",3,1);
  row("Response time",s.responded==0?"—":s.mean+" ms","Mean to headers","HTTP 4xx + 5xx",percent(s.failed,s.responded),s.failed+" HTTP errors",4,2);
  
  h.section(stats,"Session breakdown");LinearLayout b=h.card(stats,h.soft);
  for(int i=0;i<types.length;i++)entry(b,types[i],""+s.types[i],s.types[i],s.requests,h.accent);
  h.section(stats,"Response codes");b=h.card(stats,h.soft);for(int i=0;i<5;i++)if(s.status[i]>0)entry(b,(i+1)+"xx",""+s.status[i],s.status[i],s.responded,i>=3?0xffb33856:0xff087358);
  h.txt(b,s.denied+" login challenges or denials   ·   "+s.aborted+" interrupted requests",14,h.sub,false);h.txt(b,"Peak outgoing rate   "+size(s.peakRate)+"/s",14,h.ink,true);
  h.txt(stats,"Traffic includes HTTP headers and partial transfers. Counts represent requests, not completed plays. Time filters apply to the chart.",13,h.sub,false);
 }
 void history(){
  h.txt(stats,"Last 30 completed sessions on this tablet. History keeps totals only.",14,h.sub,false);
  try{JSONArray items=new JSONArray(h.prefs.getString("sessionStats","[]"));if(items.length()==0){h.txt(stats,"No sessions recorded yet.",16,h.ink,true);return;}
   h.pill(stats,"Clear history",h.soft,h.ink,()->new AlertDialog.Builder(h).setTitle("Clear saved session totals?").setPositiveButton("Clear",(d,w)->{h.prefs.edit().remove("sessionStats").apply();refresh();}).setNegativeButton("Cancel",null).show());
   for(int i=0;i<items.length();i++){JSONObject j=items.getJSONObject(i);h.gap(stats,9);LinearLayout b=h.card(stats,h.soft);h.txt(b,when(j.getLong("start"))+"   ·   "+duration(j.getLong("duration")),17,h.ink,true);
    h.txt(b,size(j.getLong("sent"))+" sent   ·   "+size(j.getLong("received"))+" received",15,h.ink,false);h.txt(b,j.getLong("clients")+" IPs   ·   "+j.getLong("requests")+" requests   ·   "+j.getLong("uploads")+" uploads   ·   "+j.getLong("failed")+" errors",13,h.sub,false);}
  }catch(Exception ignored){}
 }
 void save(){Snapshot s=Traffic.current.snapshot(seconds);StringBuilder out=new StringBuilder("session_start_ms,duration_s,sent_bytes,received_bytes,client_ips,requests,uploads,http_errors,range_responses,peak_out_bytes_s,mean_response_ms\n");
  out.append(s.start+","+s.elapsed+","+s.sent+","+s.received+","+s.clients+","+s.requests+","+s.uploads+","+s.failed+","+s.partial+","+s.peakRate+","+s.mean+"\n\nseconds_before_end,interval_s,sent_bytes,received_bytes\n");
  for(int i=0;i<60;i++)out.append((60-i)*(seconds/60)+","+(seconds/60)+","+s.out[i]+","+s.in[i]+"\n");out.append("\nstatus_and_route,count\n");for(Map.Entry<String,Long> issue:s.issues.entrySet())out.append(issue.getKey()+","+issue.getValue()+"\n");export=out.toString();
  h.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE,"Shelf-"+s.start+".csv"),812);
 }
 void write(Uri dest){if(export==null){h.toast("Export again to save this session");return;}String csv=export;export=null;new Thread(()->{try(OutputStream o=h.getContentResolver().openOutputStream(dest,"wt")){o.write(csv.getBytes("UTF-8"));h.runOnUiThread(()->h.toast("CSV exported"));}catch(Exception e){h.runOnUiThread(()->h.toast("Unable to save CSV"));}}).start();}
}
