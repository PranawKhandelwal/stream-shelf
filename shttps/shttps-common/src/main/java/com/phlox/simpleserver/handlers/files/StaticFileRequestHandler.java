package com.phlox.simpleserver.handlers.files;

import com.phlox.server.platform.MimeTypeMap;
import com.phlox.server.request.Request;
import com.phlox.server.request.RequestContext;
import com.phlox.server.responses.Response;
import com.phlox.server.responses.StandardResponses;
import com.phlox.server.utils.HTTPUtils;
import com.phlox.server.utils.SHTTPSLoggerProxy;
import com.phlox.server.utils.docfile.DocumentFile;
import com.phlox.simpleserver.SHTTPSApp;
import com.phlox.simpleserver.SHTTPSConfig;
import com.phlox.simpleserver.auth.AuthManager;
import com.phlox.simpleserver.auth.User;
import com.phlox.simpleserver.auth.UserStore;
import com.phlox.simpleserver.handlers.files.webdav.LockManager;
import com.phlox.simpleserver.utils.DocumentFileUtils;
import com.phlox.simpleserver.utils.SHTTPSPlatformUtils;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;

public class StaticFileRequestHandler extends BaseFileRequestHandler {
    public static final String DOWNLOAD_OPERATION = "DOWNLOAD";

    private static final SHTTPSLoggerProxy.Logger logger = SHTTPSLoggerProxy.getLogger(StaticFileRequestHandler.class);

    protected final List<String> allowedMethods =
            List.of(Request.METHOD_GET, Request.METHOD_HEAD);

    public StaticFileRequestHandler(SHTTPSConfig config, AuthManager authManager, UserStore userStore, LockManager locks) {
        super(config, authManager, userStore, locks);
    }

    @Override
    public Response handleRequest(RequestContext context, Request request) throws Exception {
        if (!allowedMethods.contains(request.method)) {
            return StandardResponses.METHOD_NOT_ALLOWED(allowedMethods.toArray(new String[0]));
        }

        String queryPath = request.queryParams.get("path");
        String destPath = queryPath != null ? queryPath : request.path;
        if (!destPath.startsWith("/"))  {
            destPath = "/"+destPath;
        }
        DocumentFile root = config.getRootDir();
        User user = checkUser(context);
        DocumentFile file = DocumentFileUtils.findChildByPath(root, destPath, user);
        return serveResolved(request, destPath, user, file);
    }

    // Stream Shelf: reuse a resolution made by the browser route in this same request.
    protected Response serveResolved(Request request, String destPath, User user, DocumentFile file) throws Exception {
        if (file == null || file.isDirectory()) {
            return null;
        }

        if (checkIsForbidden(user, destPath, DOWNLOAD_OPERATION, null, User.FileSystemRights.READ))
            return StandardResponses.FORBIDDEN();

        String ifModifiedSinceStr = request.headers.get(Request.HEADER_IF_MODIFIED_SINCE);
        if (ifModifiedSinceStr != null) {
            Date date = null;
            try {
                date = HTTPUtils.getHTTPDateFormat().parse(ifModifiedSinceStr);
            } catch (Exception e) { logger.stackTrace(e); }

            if (date != null && (file.lastModified() / 1000) <= (date.getTime() / 1000)) {//comparing skipping milliseconds
                return StandardResponses.NOT_MODIFIED(file.lastModified());
            }
        }
        String type = "application/octet-stream";
        if (file.getType() != null) {
            type = file.getType();
        } else {
            String extension = MimeTypeMap.getInstance().getFileExtensionFromUrl(file.getUri());
            if (extension != null) {
                String mimeTypeFromExtension = MimeTypeMap.getInstance().getMimeTypeFromExtension(extension);
                if (mimeTypeFromExtension != null) {
                    type = mimeTypeFromExtension;
                }
            }
        }
        if (HTTPUtils.isTextContentType(type)) {
            String charset = config.getDefaultTextCharset();
            if (charset == null || charset.isEmpty()) {
                charset = StandardCharsets.UTF_8.name();
            }
            type += "; charset=" + charset;
        }
        Response response;
        if (request.method.equals(Request.METHOD_HEAD)) {
            response = new Response(type, file.length(), null);
        } else {
            response = makeFileResponse(file, type, request);
        }

        response.headers.add(Response.HEADER_ACCEPT_RANGES, "bytes");
        response.headers.add(Response.HEADER_LAST_MODIFIED, HTTPUtils.getHTTPDateFormat().format(new Date( file.lastModified() )));

        return response;
    }

    private InputStream openFile(DocumentFile file) throws IOException {
        if (file instanceof com.phlox.server.utils.docfile.RawDocumentFile) return file.openInputStream();
        return SHTTPSApp.getInstance().platformUtils.openInputStream(file.getUri());
    }

    private Response makeFileResponse(DocumentFile file, String type, Request request) throws IOException {
        Response response;
        String rangesHeader = request.headers.get(Request.HEADER_RANGE);
        List<HTTPUtils.Range> ranges = null;
        if (rangesHeader != null) {
            try {
                ranges = HTTPUtils.parseRangeHeader(rangesHeader, file.length());
            } catch (Exception e) {}
        }


        if (ranges != null) {
            //currently only single-range requests supported
            response = new RangedFileResponse(type, ranges.get(0).length, openFile(file));
            response.code = 206;
            response.phrase = "Partial Content";
            response.headers.add(Response.HEADER_CONTENT_RANGE, "bytes " + ranges.get(0).start + "-" + ranges.get(0).end + "/" + file.length());
            ((RangedFileResponse)response).ranges = ranges;
        } else {
            response = new Response(type, file.length(), openFile(file));
        }

        if (request.queryParams.containsKey("download")) {
            response.headers.add(Response.HEADER_CONTENT_DISPOSITION, "attachment; filename=\"" + file.getName() + "\"");
        }
        return response;
    }

    public static class RangedFileResponse extends Response {
        public List<HTTPUtils.Range> ranges;

        public RangedFileResponse(String contentType, long contentLength, InputStream stream) {
            super(contentType, contentLength, stream);
        }

        @Override
        public void writeOut(OutputStream output) throws IOException {
            String header = makeResponseHeader();
            try (InputStream input = getStream()) {
                output.write(header.getBytes(StandardCharsets.UTF_8));
                output.flush();
                long offset = ranges.get(0).start;
                while (offset > 0) {
                    long skipped = input.skip(offset);
                    if (skipped > 0) offset -= skipped;
                    else if (input.read() < 0) throw new IOException("Unexpected EOF during seek");
                    else offset--;
                }
                long remaining = ranges.get(0).length;
                byte[] buffer = new byte[(int)Math.min(131072L, remaining)];
                while (remaining > 0) {
                    int n = input.read(buffer, 0, (int)Math.min(remaining, buffer.length));
                    if (n <= 0) throw new IOException("Incomplete byte range");
                    output.write(buffer, 0, n);
                    remaining -= n;
                }
            }
        }
    }
}

