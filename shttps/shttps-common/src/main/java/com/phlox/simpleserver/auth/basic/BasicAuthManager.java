package com.phlox.simpleserver.auth.basic;

import com.phlox.server.platform.Base64;
import com.phlox.server.request.Request;
import com.phlox.server.request.RequestContext;
import com.phlox.simpleserver.auth.AuthManager;
import com.phlox.simpleserver.auth.GuestUserCache;
import com.phlox.simpleserver.auth.User;
import com.phlox.simpleserver.auth.UserRightsEvaluator;
import com.phlox.simpleserver.auth.UserStore;
import com.phlox.simpleserver.utils.Utils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import com.phlox.simpleserver.auth.LoginThrottle;

public class BasicAuthManager implements AuthManager {
    public static final String CONTEXT_KEY_BASIC_AUTH_USER = "basic_auth_user";
    private final LoginThrottle throttle = new LoginThrottle();
    
    private final UserStore userStore;

    private final GuestUserCache guestCache;

    public BasicAuthManager(UserStore userStore) {
        this(userStore, new GuestUserCache(userStore));
    }

    public BasicAuthManager(UserStore userStore, GuestUserCache guestCache) {
        this.userStore = userStore;
        this.guestCache = guestCache;
    }

    /** A guest added or removed since the server started becomes visible within the cache's TTL. */
    private @Nullable User guestUser() {
        return guestCache.get();
    }

    @Override
    public @Nullable User getAuthenticatedUser(@NotNull RequestContext context) {
        Object user = context.data.get(CONTEXT_KEY_BASIC_AUTH_USER);
        return user instanceof User ? (User) user : null;
    }

    @Override
    public void logout(@NotNull RequestContext context, @NotNull Request request) {
        //Unimplementable for basic auth
    }

    @Override
    public synchronized User authenticate(RequestContext context, Request request) {
        String authorization = request.headers.get(Request.HEADER_AUTHORIZATION);
        if (authorization == null || !authorization.toLowerCase().startsWith("basic")) {
            User guestUser = guestUser();
            if (guestUser != null) {
                context.data.put(CONTEXT_KEY_BASIC_AUTH_USER, guestUser);
                return guestUser;
            }
            return null;
        }

        throttle.check(request.hostAddress);
        try {
            String base64Credentials = authorization.substring("Basic".length()).trim();
            byte[] credDecoded = Base64.decode(base64Credentials);
            String credentials = new String(credDecoded, StandardCharsets.UTF_8);
            
            // credentials = username:password
            final String[] values = credentials.split(":", 2);
            if (values.length != 2) {
                return null;
            }

            String username = values[0];
            String password = values[1];
            String passwordHash = Utils.sha256(Utils.hashFNV1a32(password));

            assert passwordHash != null;
            User user = userStore.authenticate(username, passwordHash);
            if (user != null) {
                throttle.succeeded(request.hostAddress);
                context.data.put(CONTEXT_KEY_BASIC_AUTH_USER, user);
                return user;
            }

            throttle.failed(request.hostAddress);
            return null;
        } catch (Exception e) {
            throttle.failed(request.hostAddress);
            return null;
        }
    }

    @Override
    public @NotNull UserRightsEvaluator getUserRightsEvaluator() {
        return userStore.provideUserRightsEvaluator();
    }
}
