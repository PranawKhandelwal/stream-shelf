package com.phlox.simpleserver.auth;
import com.phlox.server.request.Request;
import com.phlox.server.request.RequestContext;
public final class SharedFiles {
 public static User guest(RequestContext ctx,Request r,String key){
  String p=r.path;if(p==null||r.queryParams.containsKey("editor")||p.startsWith("/shttps-static-public/auth/"))return null;
  boolean upload="PUT".equals(r.method)&&"/api/file/upload".equals(p);
  boolean read="GET".equals(r.method)||"HEAD".equals(r.method)||"PROPFIND".equals(r.method)||"OPTIONS".equals(r.method);
  if(p.startsWith("/api/"))read=read&&(p.equals("/api/file/download")||p.equals("/api/file/list")||p.equals("/api/file/thumbnail"))||"POST".equals(r.method)&&p.equals("/api/file/zip");
  if(!upload&&!read)return null;
  User u=new User(User.GUEST_IDENTITY,"");u.dbRights.clear();u.systemRights.clear();u.channelRights.clear();
  if(upload){u.fsRights.add(User.FileSystemRights.CREATE);u.fsRights.add(User.FileSystemRights.UPDATE);}
  ctx.data.put(key,u);return u;
 }
}
