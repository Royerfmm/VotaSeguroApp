package com.votaseguro.auth.adapter.in.web;

import com.votaseguro.auth.adapter.in.web.ProblemResponses.ErrorCode;
import com.votaseguro.auth.adapter.out.security.JwtTokenIssuer;
import com.votaseguro.auth.application.port.in.ManageSessionUseCase;
import com.votaseguro.auth.domain.exception.SessionEndedException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs after the bearer token is validated. Rejects tokens whose session is no longer active (401
 * SESSION_ENDED) and, while the user still has a temporary password, allows only the endpoints needed to
 * change it (403 PASSWORD_CHANGE_REQUIRED). Created by SecurityConfig, never registered as a servlet filter.
 */
public class SessionValidationFilter extends OncePerRequestFilter {

    static final Set<String> ALLOWED_WITH_TEMPORARY_PASSWORD = Set.of(
            "/v1/auth/me", "/v1/auth/password", "/v1/auth/logout",
            "/v1/auth/sessions/current", "/v1/auth/sessions/current/heartbeat",
            "/v1/auth/sessions/current/refresh");

    private final ManageSessionUseCase sessions;
    private final JsonMapper jsonMapper;

    public SessionValidationFilter(ManageSessionUseCase sessions, JsonMapper jsonMapper) {
        this.sessions = sessions;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            String sid = token.getToken().getClaimAsString(JwtTokenIssuer.SESSION_CLAIM);
            try {
                sessions.requireActive(UUID.fromString(sid));
            } catch (SessionEndedException | IllegalArgumentException | NullPointerException ex) {
                write(response, ProblemResponses.problem(HttpStatus.UNAUTHORIZED, ErrorCode.SESSION_ENDED,
                        "Session ended", "The session has ended; sign in again"));
                return;
            }
            boolean temporaryPassword = Boolean.TRUE.equals(
                    token.getToken().getClaimAsBoolean(JwtTokenIssuer.PASSWORD_CHANGE_REQUIRED_CLAIM));
            if (temporaryPassword && !ALLOWED_WITH_TEMPORARY_PASSWORD.contains(request.getRequestURI())) {
                write(response, ProblemResponses.problem(HttpStatus.FORBIDDEN, ErrorCode.PASSWORD_CHANGE_REQUIRED,
                        "Password change required", "Replace the temporary password before continuing"));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), problem);
    }
}
