package com.phlox.server;

import java.io.*;
import java.util.*;
import com.phlox.server.request.Request;

/** Local counters. No request bodies, headers, credentials or raw queries are retained. */
public final class Traffic {
    public static volatile Traffic current = new Traffic();
    public static long tick(){return System.nanoTime()/1000000000L;}
    public static class Row {
        public String name;
        public long sent, received, requests, errors;
        Row(String key){name=key;}
        Row(Row r){name=r.name;sent=r.sent;received=r.received;requests=r.requests;errors=r.errors;}
    }
    public static class Snapshot {
        public long currentOut,currentIn; public long start, elapsed, requests, sent, received, uploads, partial, failed, denied, open, peak, clients, active, aborted, mean, responded, peakRate;
        public Map<String,Long> issues;public long[] out=new long[60],in=new long[60],status,types;
        public ArrayList<Row> hosts,files;
    }
    public final long start=System.currentTimeMillis(),begin=tick();
    private long end=-1,requests,sent,received,uploads,partial,failed,denied,open,peak,aborted,totalMs,responded,peakRate;
    private final Map<String,Long> issues=new LinkedHashMap<>();
    private final Map<String,Row> hosts=new LinkedHashMap<>(),files=new LinkedHashMap<>();
    private final long[] status=new long[5],types=new long[5];
    private final long[] times=new long[3660],out=new long[3660],in=new long[3660];
    private final HashMap<String,Integer> live=new HashMap<>();
    public synchronized void finish(){end=tick();}
    private static Row row(Map<String,Row> table,String name,int max){
        Row r=table.get(name);if(r!=null)return r;
        if(table.size()>=max)name="Other";
        r=table.get(name);if(r==null){r=new Row(name);table.put(name,r);}return r;
    }
    private static ArrayList<Row> copy(Map<String,Row> data){
        ArrayList<Row> list=new ArrayList<>();for(Row r:data.values())list.add(new Row(r));return list;
    }
    public Snapshot snapshot(int seconds){
        Snapshot s=new Snapshot();
        synchronized(this){
            long now=end<0?tick():end;
            s.start=start;s.elapsed=Math.max(0,now-begin);s.requests=requests;s.sent=sent;s.received=received;s.uploads=uploads;s.partial=partial;
            s.failed=failed;s.denied=denied;s.open=open;s.peak=peak;s.active=live.size();s.clients=hosts.size();s.aborted=aborted;
            s.issues=new LinkedHashMap<>(issues);s.peakRate=peakRate;s.responded=responded;s.mean=responded==0?0:totalMs/responded;s.status=status.clone();s.types=types.clone();
            s.hosts=copy(hosts);s.files=copy(files);
            for(int i=0;i<seconds;i++){
                long second=now-1-i;if(second<0)break;
                int idx=(int)(second%times.length);
                if(times[idx]==second){if(i==0){s.currentOut=out[idx];s.currentIn=in[idx];}int x=59-i/(seconds/60);s.out[x]+=out[idx];s.in[x]+=in[idx];}
            }
        }
        Comparator<Row> rank=(a,b)->Long.compare(b.sent+b.received,a.sent+a.received);
        s.hosts.sort(rank);s.files.sort(rank);return s;
    }
    public final class Meter {
        private final String ip;
        private Row client,resource;
        private boolean pending,upload; private String route="Other";
        private long began;
        Meter(String address){ip=address;synchronized(Traffic.this){open++;peak=Math.max(peak,open);live.put(ip,live.getOrDefault(ip,0)+1);}}
        void request(Request r){
            String p=r.path==null?"":r.path;
            upload="PUT".equals(r.method)||"POST".equals(r.method)&&p.equals("/api/file/upload");
            boolean isFile="GET".equals(r.method)&&(p.equals("/api/file/download")||(!p.startsWith("/api/")&&!p.startsWith("/shttps-static-public/")&&!p.endsWith("/")));
            route = p.equals("/api/file/thumbnail")?"Thumbnail":p.equals("/api/file/list")?"Folder list":
                p.equals("/api/file/download")?"File stream":p.startsWith("/api/user/")?"Sign-in":
                p.startsWith("/shttps-static-public/auth/")?"Login page":
                p.startsWith("/shttps-static-public/")?"Browser assets":upload?"Upload":
                p.startsWith("/api/")?"Other API":p.equals("/favicon.ico")?"Site icon":
                p.equals("/")?"Home page":"Folder or file";
            String path=p.equals("/api/file/download")?r.queryParams.get("path"):p;
            synchronized(Traffic.this){
                pending=true;began=System.nanoTime();client=row(hosts,ip,512);requests++;client.requests++;
                int type=upload?0:p.equals("/api/file/list")?1:isFile?2:p.startsWith("/shttps-static-public/")?3:4;
                types[type]++;
                if(isFile&&path!=null&&path.length()>0){
                    String name=path.substring(path.lastIndexOf('/')+1);
                    if(!name.isEmpty()){resource=row(files,name.substring(0,Math.min(name.length(),120)),1024);resource.requests++;}
                }
            }
        }
        void answer(int code,String mime){
            synchronized(Traffic.this){
                totalMs+=Math.max(0,(System.nanoTime()-began)/1000000);responded++;
                status[Math.max(0,Math.min(4,code/100-1))]++;
                if(code>=400){String label=code+" · "+route;issues.put(label,issues.getOrDefault(label,0L)+1);failed++;client.errors++;if(code==401||code==403)denied++;}
                if(code==206)partial++;
                if(code<200||code>=300||mime!=null&&mime.startsWith("text/html"))resource=null;
            }
        }
        void complete(int code){synchronized(Traffic.this){if(upload&&code>=200&&code<300)uploads++;resource=null;pending=false;}}
        void close(){synchronized(Traffic.this){
            if(pending)aborted++;open--;int count=live.getOrDefault(ip,1)-1;if(count<=0)live.remove(ip);else live.put(ip,count);
        }}
        void bytes(int n,boolean send){
            if(n<=0)return;
            synchronized(Traffic.this){
                long t=tick();int i=(int)(t%times.length);
                if(times[i]!=t){times[i]=t;out[i]=0;in[i]=0;}
                if(client==null)client=row(hosts,ip,512);
                if(send){sent+=n;client.sent+=n;out[i]+=n;if(resource!=null)resource.sent+=n;peakRate=Math.max(peakRate,out[i]);}
                else{received+=n;client.received+=n;in[i]+=n;}
            }
        }
        InputStream input(InputStream src){return new FilterInputStream(src){
            public int read()throws IOException{int v=super.read();if(v!=-1)bytes(1,false);return v;}
            public int read(byte[] a,int off,int len)throws IOException{int n=super.read(a,off,len);bytes(n,false);return n;}
        };}
        OutputStream output(OutputStream dest){return new FilterOutputStream(dest){
            public void write(int v)throws IOException{out.write(v);bytes(1,true);}
            public void write(byte[] a,int off,int len)throws IOException{out.write(a,off,len);bytes(len,true);}
        };}
    }
    Meter attach(String address){return new Meter(address);}
}
