package com.votaseguro.candidate.adapter.out.http;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Reads the caller's access token so calls to other services run with the same identity and permissions.
 * Only used inside a request: the background scheduler never calls other services.
 */
final class BearerTokenRelay {

    private BearerTokenRelay() {
    }

    static String currentBearer() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token) {
            return "Bearer " + token.getToken().getTokenValue();
        }
        throw new IllegalStateException("No access token in the security context");
    }
}
