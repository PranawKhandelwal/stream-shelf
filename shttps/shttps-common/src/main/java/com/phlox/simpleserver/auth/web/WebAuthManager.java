package com.phlox.simpleserver.auth.web;

import com.phlox.server.request.Request;
import com.phlox.server.request.RequestContext;
import com.phlox.simpleserver.auth.AuthManager;
import com.phlox.simpleserver.auth.GuestUserCache;
import com.phlox.simpleserver.auth.User;
import com.phlox.simpleserver.auth.UserRightsEvaluator;
import com.phlox.simpleserver.auth.UserStore;
import com.phlox.simpleserver.auth.basic.AuthenticationException;
import com.phlox.simpleserver.utils.Utils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import com.phlox.simpleserver.auth.LoginThrottle;

public class WebAuthManager implements AuthManager {
    public static final String CONTEXT_KEY_WEB_AUTH_USER = "web_auth_user";
    public static final String COOKIE_KEY_SESSION_ID = "SESSION_ID";

    private final LoginThrottle throttle = new LoginThrottle();
    private final @NotNull UserStore userStore;
    protected @NotNull SessionManager sessionManager;


    private final @NotNull GuestUserCache guestCache;

    public WebAuthManager(@NotNull UserStore userStore, @NotNull SessionManager sessionManager) {
        this(userStore, sessionManager, new GuestUserCache(userStore));
    }

    public WebAuthManager(@NotNull UserStore userStore, @NotNull SessionManager sessionManager,
                          @NotNull GuestUserCache guestCache) {
        this.userStore = userStore;
        this.sessionManager = sessionManager;
        this.guestCache = guestCache;
    }

    /** A guest added, removed or edited since the server started becomes visible within the cache's TTL. */
    private @Nullable User guestUser() {
        return guestCache.get();
    }

    @Override
    public @Nullable User getAuthenticatedUser(@NotNull RequestContext context) {
        Object user = context.data.get(CONTEXT_KEY_WEB_AUTH_USER);
        return user instanceof User ? (User) user : null;
    }

    @Override
    public User authenticate(RequestContext context, Request request) {
        String sessionId = request.cookies.get(COOKIE_KEY_SESSION_ID);
        User user = null;
        if (sessionId != null) {
            String username = sessionManager.getUsernameBySessionId(sessionId);
            if (username != null) {
                user = userStore.find(username);
            }
        }
        if (user == null) {
            user = guestUser();
        }
        if (user != null) {
            context.data.put(CONTEXT_KEY_WEB_AUTH_USER, user);
            return user;
        }

        return null;
    }

    public synchronized User login(RequestContext context, Request request) {
        String username = request.urlEncodedPostParams.get("username");
        String passwordHash = request.urlEncodedPostParams.get("password");
        if (username == null || passwordHash == null) {
            return null;
        }

        throttle.check(request.hostAddress);
        try {
            User user = userStore.authenticate(username, Objects.requireNonNull(Utils.sha256(passwordHash)));
            if (user != null) {
                throttle.succeeded(request.hostAddress);
                user.lastLogin = System.currentTimeMillis();
                userStore.update(user.identity, User.FIELD_LAST_LOGIN, user.lastLogin);
                context.data.put(CONTEXT_KEY_WEB_AUTH_USER, user);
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
    public void logout(@NotNull RequestContext context, @NotNull Request request) {
        String sessionId = request.cookies.get(COOKIE_KEY_SESSION_ID);
        if (sessionId != null) {
            sessionManager.invalidateSession(sessionId);
        }
        sessionManager.cleanupExpiredSessions();
    }

    @Override
    public @NotNull UserRightsEvaluator getUserRightsEvaluator() {
        return userStore.provideUserRightsEvaluator();
    }

    /**
     * Validates and registers user with given identity and password.
     * @param identity desired user identity
     * @param password desired user password
     * @return validation result with error message if invalid, null if user registered successfully
     */
    public @Nullable String registerUser(@NotNull String identity, @NotNull String password) {
        // Validate identity
        if (identity.length() < 5) {
            return "Identity must be at least 5 characters long";
        }
        if (identity.length() > 50) {
            return "Identity must be no more than 50 characters long";
        }
        if (!identity.matches("^[a-zA-Z0-9_-]+$")) {
            return "Identity can only contain letters, numbers, underscores, and hyphens";
        }

        if (userStore.isIdentityUsed(identity)) {
            return "Identity is already in use";
        }

        try {
            String passwordHash = Utils.sha256(password);
            User newUser = userStore.registerNewUser(identity, passwordHash);
            if (newUser == null) {
                return "Failed to create user account";
            }
            return null; // Success
        } catch (Exception e) {
            return "Error during registration: " + e.getMessage();
        }
    }
}
