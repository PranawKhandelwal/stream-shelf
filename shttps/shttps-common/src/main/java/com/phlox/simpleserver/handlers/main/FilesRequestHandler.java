package com.phlox.simpleserver.handlers.main;

import com.phlox.server.request.Request;
import com.phlox.server.request.RequestContext;
import com.phlox.server.responses.HTMLTemplateResponse;
import com.phlox.server.responses.Response;
import com.phlox.server.responses.StandardResponses;
import com.phlox.server.utils.Utils;
import com.phlox.server.utils.docfile.DocumentFile;
import com.phlox.simpleserver.SHTTPSApp;
import com.phlox.simpleserver.SHTTPSConfig;
import com.phlox.simpleserver.auth.AuthManager;
import com.phlox.simpleserver.auth.User;
import com.phlox.simpleserver.auth.UserStore;
import com.phlox.simpleserver.auth.web.WebAuthManager;
import com.phlox.simpleserver.handlers.files.FileListRequestHandler;
import com.phlox.simpleserver.handlers.files.StaticFileRequestHandler;
import com.phlox.simpleserver.handlers.files.webdav.LockManager;
import com.phlox.simpleserver.handlers.files.webdav.WebDavCopyMoveHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavDeleteHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavLockHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavMkColHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavPropFindHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavPropPatchHelper;
import com.phlox.simpleserver.handlers.files.webdav.WebDavPutHelper;
import com.phlox.simpleserver.utils.DocumentFileUtils;
import com.phlox.simpleserver.utils.SHTTPSPlatformUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class FilesRequestHandler extends StaticFileRequestHandler {
    public static volatile String nearbyShelfHosts;
    public static final String EDITING_NOT_ALLOWED = "Editing not allowed";
    final String template, library;

    private final SHTTPSPlatformUtils platformUtils = SHTTPSApp.getInstance().platformUtils;
    private final List<String> allowedMethods =
            List.of(Request.METHOD_GET, Request.METHOD_HEAD, Request.METHOD_OPTIONS);
    private final List<String> allowedMethodsIfWebDav =
            List.of(Request.METHOD_GET, Request.METHOD_HEAD, Request.METHOD_OPTIONS,
                    Request.METHOD_PROP_FIND, Request.METHOD_MKCOL, Request.METHOD_DELETE,
                    Request.METHOD_COPY, Request.METHOD_MOVE, Request.METHOD_PUT,
                    Request.METHOD_PROP_PATCH, Request.METHOD_LOCK, Request.METHOD_UNLOCK);

    private final WebDavPropFindHelper propFindHelper;
    private final WebDavPropPatchHelper propPatchHelper;
    private final WebDavMkColHelper mkColHelper;
    private final WebDavDeleteHelper deleteHelper;
    private final WebDavCopyMoveHelper copyMoveHelper;
    private final WebDavPutHelper putHelper;
    private final WebDavLockHelper lockHelper;

    public FilesRequestHandler(SHTTPSConfig config, AuthManager authManager, UserStore userStore, LockManager locks) {
        super(config, authManager, userStore, locks);
        propFindHelper = new WebDavPropFindHelper(platformUtils, userStore, locks);
        propPatchHelper = new WebDavPropPatchHelper(platformUtils, userStore, locks);
        mkColHelper = new WebDavMkColHelper(platformUtils, userStore, locks);
        deleteHelper = new WebDavDeleteHelper(platformUtils, userStore, locks);
        copyMoveHelper = new WebDavCopyMoveHelper(platformUtils, userStore, locks, config.isAtomicUploadsEnabled());
        putHelper = new WebDavPutHelper(platformUtils, userStore, locks, config.isAtomicUploadsEnabled());
        lockHelper = new WebDavLockHelper(platformUtils, userStore, locks);

        try (InputStream stream = platformUtils.openAssetStream("library.html")) {
            library = new String(Utils.readAllBytes(stream),StandardCharsets.UTF_8);
        } catch(IOException e){ throw new RuntimeException(e); }
        try (InputStream is = platformUtils.openAssetStream("file-browser.html")) {
            template = new String(Utils.readAllBytes(is), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Can not read assets");
        }
    }

    @Override
    public Response handleRequest(RequestContext context, Request request) throws Exception {
        if (config.getWebDavSupport()) {
            if (!allowedMethodsIfWebDav.contains(request.method)) {
                return StandardResponses.METHOD_NOT_ALLOWED(allowedMethodsIfWebDav.toArray(new String[0]));
            }
        } else {
            if (!allowedMethods.contains(request.method)) {
                return StandardResponses.METHOD_NOT_ALLOWED(allowedMethods.toArray(new String[0]));
            }
        }

        if (Request.METHOD_GET.equals(request.method) && "/.well-known/stream-shelf".equals(request.path)) {
            String directory=nearbyShelfHosts;
            boolean list=request.queryParams.containsKey("peers") && directory!=null
                && "https://shelfhost.netlify.app".equals(request.headers.get("origin"));
            byte[] marker=(list?directory:"stream-shelf-v1").getBytes(StandardCharsets.UTF_8);
            Response reply=new Response("text/plain",marker.length,new java.io.ByteArrayInputStream(marker));
            reply.headers.add("Access-Control-Allow-Origin","https://shelfhost.netlify.app");
            reply.headers.add("Cache-Control","no-store");
            return reply;
        }
        String destPath = request.path;
        DocumentFile root = config.getRootDir();
        User user = checkUser(context);
        DocumentFile file = DocumentFileUtils.findChildByPath(root, destPath, user);
        DocumentFile userRoot = (user != null && user.rootDir != null) ?
                DocumentFileUtils.checkOrCreateUserDir(root, user.rootDir) : root;
        if (userRoot == null) throw new IllegalStateException("Can not locate user root dir");

        switch (request.method) {
            case Request.METHOD_OPTIONS:
                return prepareOptionsResponse(file, config);
            case Request.METHOD_PROP_FIND:
                return propFindHelper.handlePropFind(this, context, request, userRoot, file,
                        destPath, user);
            case Request.METHOD_PROP_PATCH:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return propPatchHelper.handlePropPatch(this, context, request, userRoot, file,
                        destPath, user);
            case Request.METHOD_MKCOL:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return mkColHelper.handleMkcolRequest(this, request, userRoot, file, user);
            case Request.METHOD_DELETE:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return deleteHelper.handleDeleteRequest(this, request, userRoot, file, user);
            case Request.METHOD_COPY:
            case Request.METHOD_MOVE:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return copyMoveHelper.handleCopyMoveRequest(this, request, userRoot, file, user);
            case Request.METHOD_PUT:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return putHelper.handlePutRequest(context, this, request, userRoot, file, user);
            case Request.METHOD_LOCK:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return lockHelper.handleLockRequest(context, this, request, userRoot, file, user);
            case Request.METHOD_UNLOCK:
                if (!config.getAllowEditing())
                    return StandardResponses.FORBIDDEN(EDITING_NOT_ALLOWED);
                return lockHelper.handleUnlockRequest(this, request, userRoot, file, user);
        }

        if (file == null) {
            return StandardResponses.NOT_FOUND();
        }
        boolean forceShowContents = request.queryParams.containsKey("forceContents") || request.queryParams.containsKey("plain");
        boolean canRedirectToIndex = !forceShowContents &&
                config.getRedirectToIndex() &&
                file.isDirectory() &&
                file.findFile("index.html") != null;
        //read per request rather than cached at startup, so toggling these in a running
        //server takes effect without a restart
        if (file.isDirectory() && config.getRenderFolders() && !canRedirectToIndex) {
            if (checkIsForbidden(user,
                    destPath, FileListRequestHandler.LIST_CONTENTS_OPERATION, Map.of(
                            "sort", "default",
                            "search", "",
                            "sort-reversed", "false"
                    ),
                    User.FileSystemRights.LIST_CONTENTS))
                return StandardResponses.FORBIDDEN();
            if (request.queryParams.containsKey("plain")) return basicFolder(request,destPath,file);
            boolean manager=request.queryParams.containsKey("manager");
            String initial="";
            StringBuilder links=new StringBuilder();
            int count=0;
            if (Request.METHOD_GET.equals(request.method)) {
                try {
                    JSONArray list=FileListRequestHandler.prepareFileListJson(destPath,"default","false","",user,config);
                    if(list==null)return basicFolder(request,destPath,file);
                    if(manager) initial=list.toString();
                    String base=folderUrl(destPath);
                    if(!manager && !base.equals("/")){
                        String parent=base.substring(0,base.lastIndexOf('/'));
                        links.append("<a class=parent href='").append(parent.isEmpty()?"/":parent).append("?forceContents=1'>← Parent folder</a>");
                    }
                    if(!manager)for(int i=0;i<list.length();i++){
                        JSONObject item=list.getJSONObject(i);
                        String name=item.optString("name","");
                        if(name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.indexOf(92)>=0)continue;
                        boolean folder=item.optBoolean("directory");
                        String href=(base.equals("/")?"":base)+folderUrl(name);
                        links.append("<article data-time='").append(item.optLong("modified")).append("' class='")
                            .append(folder?"folder":"file").append("'><a class=entry href='").append(href)
                            .append(folder?"?forceContents=1":"").append("'><i>").append(folder?"Folder":"File")
                            .append("</i><b>").append(escape(name)).append("</b><small>")
                            .append(folder?"Open folder":escape(item.optString("length",""))).append("</small></a>");
                        if(!folder) links.append("<footer><button hidden>Copy link</button><a download href='").append(href).append("'>Download</a></footer>");
                        links.append("</article>");
                        count++;
                    }
                    if(!manager){
                        if(count==0)links.append("<p>This folder is empty.</p>");
                        StringBuilder nav=new StringBuilder();
                        if(config.getAllowEditing()){
                            nav.append("<label id=send hidden>↑ Upload<input type=file hidden multiple></label>");
                            if(user!=null && user.isGuest() && config.getBoolean("shelf_editor",false))
                                nav.append("<a href='?editor=1&amp;forceContents=1'>Editor sign-in</a>");
                        }
                        if(config.isDatabaseEnabled())nav.append("<a href='/shttps-static-public/db-browser/index.html'>Database</a>");
                        if(config.isScreenShareEnabled())nav.append("<a href='/shttps-static-public/screen/index.html'>Screen</a>");
                        if(authManager instanceof WebAuthManager && user!=null && !user.isGuest())nav.append("<button id=logout>Sign out</button>");
                        String page=library.replace("<!--tools-->",nav.toString())
                            .replace("<!--size-->",count+(count==1?" item":" items"))
                            .replace("<!--thumbs-->",SHTTPSApp.getInstance().platformUtils.isThumbnailsSupported()?"yes":"no")
                            .replace("<!--path-->",escape(destPath))
                            .replace("<!--entries-->",links.toString());
                        return pageResponse(request,page);
                    }
                } catch(Exception e) {return basicFolder(request,destPath,file);}
            }
            final String seed=initial;
            final String total=count+(count==1?" item":" items");
            try {
            boolean needAuthBlock = authManager instanceof WebAuthManager && user != null;

            boolean allowEditing = config.getAllowEditing();
            String rendered = new com.phlox.server.utils.HTMLTemplate(template).process( new HashMap<String, Object>() {{
                put("current_path", request.path);
                //the build token the bundled pages carry too, see SHTTPSApp.getWebAssetsVersion
                put("v", SHTTPSApp.getInstance().getWebAssetsVersion());
                put("allowEditing",allowEditing);
                put("uploadOnly",allowEditing && user!=null && user.isGuest());
                put("editorAvailable",allowEditing && user!=null && user.isGuest() && config.getBoolean("shelf_editor",false));
                put("thumbnails_support", SHTTPSApp.getInstance().platformUtils.isThumbnailsSupported());
                put("initial",seed); put("total",total);
                put("mediastore", root.getUri().startsWith("mediastore://"));
                put("needAuthBlock", needAuthBlock);
                put("hasUser", user != null && !user.isGuest());
                put("dbConnected", config.isDatabaseEnabled());
                put("screenShare", config.isScreenShareEnabled());
            }});

            return pageResponse(request,rendered.replace("<!--folder-links-->",links.toString()));
            } catch(RuntimeException failure){return basicFolder(request,destPath,file);}
        } else if (canRedirectToIndex) {
            if (!destPath.endsWith("/")) {
                destPath += "/";
                return StandardResponses.REDIRECT(destPath, 301);
            } else {
                destPath += "index.html";
                request.path = destPath;
            }
        }

        if ((Request.METHOD_GET.equals(request.method) || Request.METHOD_HEAD.equals(request.method)) && !file.isDirectory() && !request.queryParams.containsKey("path")) {
            return serveResolved(request, destPath, user, file);
        }
        return super.handleRequest(context, request);
    }

    public static Response prepareOptionsResponse(DocumentFile fileOrDirectory, SHTTPSConfig config) {
        Response response = new Response(200, StandardResponses.PHRASE_OK);
        String allowedMethods = "OPTIONS";
        if (config.getWebDavSupport()) {
            if (fileOrDirectory == null) {
                allowedMethods += ", MKCOL, PUT, LOCK, UNLOCK";
            } else if (fileOrDirectory.isDirectory()) {
                allowedMethods += ", GET, HEAD, PROPFIND, MKCOL, DELETE, COPY, MOVE, PROPPATCH, LOCK, UNLOCK";
            } else {
                allowedMethods += ", GET, HEAD, PROPFIND, DELETE, COPY, MOVE, PUT, PROPPATCH, LOCK, UNLOCK";
            }
        } else {
            if (fileOrDirectory != null) {
                allowedMethods += ", GET, HEAD";
            }
        }
        response.headers.add("Allow", allowedMethods);

        if (config.getWebDavSupport()) {
            response.headers.add("DAV", "1, 2");
            response.headers.add("MS-Author-Via", "DAV");
        }
        return response;
    }

    private static String escape(String s) {
        return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");
    }
    private static String folderUrl(String input) throws Exception {
        StringBuilder url = new StringBuilder();
        for(String part : input.split("/")) {
            if(part.isEmpty() || part.equals(".")) continue;
            url.append('/').append(java.net.URLEncoder.encode(part,"UTF-8").replace("+","%20"));
        }
        return url.length()==0 ? "/" : url.toString();
    }
    private Response basicFolder(Request req, String path, DocumentFile dir) throws Exception {
        String current=folderUrl(path);
        StringBuilder html=new StringBuilder("<!doctype html><html><head><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><link rel=icon href='data:,'><title>Stream Shelf · Files</title><style>body{font:16px system-ui;background:#f1f1ff;color:#202449;max-width:900px;margin:auto;padding:20px}a{display:block;background:white;color:#253583;margin:6px 0;padding:15px;border-radius:16px;text-decoration:none;overflow-wrap:anywhere}h2{overflow-wrap:anywhere}</style></head><body><strong>Stream Shelf · Basic view</strong><h2>");
        html.append(escape(path)).append("</h2><a href=\"").append(current).append("?forceContents=1\">Open full browser</a>");
        if(!current.equals("/")){
            String parent=current.substring(0,current.lastIndexOf('/'));
            html.append("<a href=\"").append(parent.isEmpty()?"/":parent).append("?plain=1&amp;forceContents=1\">← Parent folder</a>");
        }
        DocumentFile[] children=dir.listFiles();
        int shown=0;
        if(children!=null)for(DocumentFile child:children){
            try{
                String name=child.getName();
                if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||name.contains("\\"))continue;
                boolean folder=child.isDirectory();
                String link=(current.equals("/")?"":current)+folderUrl(name);
                html.append("<a href=\"").append(link).append(folder?"?plain=1&amp;forceContents=1":"").append("\">").append(folder?"Folder · ":"").append(escape(name)).append("</a>");shown++;
            }catch(RuntimeException ignored){}
        }
        if(shown==0)html.append("<p>No readable items. Check the folder selection and Android storage permission on Host.</p>");
        html.append("</body></html>");
        return pageResponse(req,html.toString());
    }
    private static Response pageResponse(Request req,String page){
        byte[] b=page.getBytes(StandardCharsets.UTF_8);
        Response r=new Response("text/html; charset=utf-8",b.length,Request.METHOD_HEAD.equals(req.method)?null:new java.io.ByteArrayInputStream(b));
        r.headers.add("Cache-Control","private, no-store");
        return r;
    }

}
