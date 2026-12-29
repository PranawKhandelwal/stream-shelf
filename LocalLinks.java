package local.stream.shelf;
import android.content.Context;
import android.net.*;
import java.net.*;
import java.util.*;

final class LocalLinks {
 static final class Link {
  final String iface,ip;final int bits;final Network network;String gateway;
  Link(String iface,InetAddress a,int bits,Network network){this.iface=iface;this.ip=a.getHostAddress();this.bits=bits;this.network=network;}
  String label(){return (network==null?"Hotspot / local":"Wi-Fi")+"   ·   "+ip;}
  boolean contains(String host){
   try{byte[] a=InetAddress.getByName(ip).getAddress(),b=InetAddress.getByName(host).getAddress();if(b.length!=4)return false;
    for(int j=0;j<bits;j++)if(((a[j/8]^b[j/8])&(128>>(j%8)))!=0)return false;return true;
   }catch(Exception e){return false;}
  }
 }
 static boolean local(InetAddress a){return a instanceof Inet4Address&&a.isSiteLocalAddress();}
 static ArrayList<Link> all(Context ctx){
  LinkedHashMap<String,Link> links=new LinkedHashMap<>();
  ConnectivityManager cm=ctx.getSystemService(ConnectivityManager.class);
  try{
   for(Network n:cm.getAllNetworks()){
    NetworkCapabilities c=cm.getNetworkCapabilities(n);LinkProperties lp=cm.getLinkProperties(n);
    if(c==null||lp==null||lp.getInterfaceName()==null||!c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))continue;
    for(LinkAddress a:lp.getLinkAddresses())if(local(a.getAddress())){
     Link l=new Link(lp.getInterfaceName(),a.getAddress(),a.getPrefixLength(),n);
     for(RouteInfo route:lp.getRoutes())if(route.isDefaultRoute()&&local(route.getGateway())&&l.contains(route.getGateway().getHostAddress()))l.gateway=route.getGateway().getHostAddress();
     links.put(l.ip,l);
    }
   }
  }catch(Exception ignored){}
  try{
   Enumeration<NetworkInterface> nets=NetworkInterface.getNetworkInterfaces();
   while(nets!=null&&nets.hasMoreElements()){
    NetworkInterface ni=nets.nextElement();String name=ni.getName();
    if(!name.toLowerCase(Locale.ROOT).matches("(wlan|swlan|wifi|softap|ap|sap|wl|uap|br|bridge|hotspot|wlp|wlanap)[0-9._-].*"))continue;
    try{if(!ni.isUp()||ni.isLoopback())continue;
     for(InterfaceAddress a:ni.getInterfaceAddresses())if(local(a.getAddress())&&!links.containsKey(a.getAddress().getHostAddress())){
      int mask=a.getNetworkPrefixLength();Link l=new Link(name,a.getAddress(),mask>0&&mask<=32?mask:24,null);links.put(l.ip,l);
     }
    }catch(Exception ignored){}
   }
  }catch(Exception ignored){}
  return new ArrayList<>(links.values());
 }
 static Link selected(Context ctx,String address){ArrayList<Link> list=all(ctx);for(Link l:list)if(l.ip.equals(address))return l;return list.isEmpty()?null:list.get(0);}
 static boolean present(Context ctx,String iface,String ip){for(Link l:all(ctx))if(l.ip.equals(ip)&&l.iface.equals(iface))return true;return false;}
 static void route(Context ctx,String url){
  String addr=Uri.parse(url).getHost();if(addr==null||!addr.matches("[0-9.]+"))return;
  try{ConnectivityManager cm=ctx.getSystemService(ConnectivityManager.class);for(Link l:all(ctx))if(l.contains(addr)){cm.bindProcessToNetwork(l.network);return;}cm.bindProcessToNetwork(null);}catch(Exception ignored){}
 }
}
