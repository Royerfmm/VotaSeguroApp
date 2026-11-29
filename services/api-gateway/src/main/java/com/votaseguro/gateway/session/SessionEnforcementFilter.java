package com.votaseguro.gateway.session;

import com.votaseguro.gateway.session.SessionVerifier.SessionStatus;
import com.votaseguro.gateway.web.Problems;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Applies the single-session rule to every microservice: a token is forwarded only while its session is active
 * in the auth service, and a user with a temporary password can reach nothing but the auth endpoints.
 * Requests to /v1/auth/** are checked by the auth service itself, so they skip the extra call.
 */
public class SessionEnforcementFilter extends OncePerRequestFilter {

    private final SessionVerifier sessionVerifier;
    private final JsonMapper jsonMapper;

    public SessionEnforcementFilter(SessionVerifier sessionVerifier, JsonMapper jsonMapper) {
        this.sessionVerifier = sessionVerifier;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            chain.doFilter(request, response);
            return;
        }
        Jwt jwt = token.getToken();
        String sessionId = jwt.getClaimAsString("sid");
        String path = request.getRequestURI();
        if (path.startsWith("/v1/auth/")) {
            if (path.equals("/v1/auth/logout") && sessionId != null) {
                sessionVerifier.forget(sessionId);
            }
            chain.doFilter(request, response);
            return;
        }
        if (sessionId == null) {
            Problems.write(response, jsonMapper, Problems.problem(HttpStatus.UNAUTHORIZED, "SESSION_ENDED",
                    "Session ended", "The token is not bound to a session; sign in again"));
            return;
        }
        if (Boolean.TRUE.equals(jwt.getClaimAsBoolean("pcr"))) {
            Problems.write(response, jsonMapper, Problems.problem(HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED",
                    "Password change required", "Replace the temporary password before continuing"));
            return;
        }
        SessionStatus status = sessionVerifier.verify(sessionId, jwt.getTokenValue());
        if (status == SessionStatus.ENDED) {
            Problems.write(response, jsonMapper, Problems.problem(HttpStatus.UNAUTHORIZED, "SESSION_ENDED",
                    "Session ended", "The session has ended; sign in again"));
            return;
        }
        if (status == SessionStatus.UNKNOWN) {
            Problems.write(response, jsonMapper, Problems.problem(HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICE_UNAVAILABLE", "Service unavailable", "Sessions cannot be verified right now"));
            return;
        }
        chain.doFilter(request, response);
    }
}
