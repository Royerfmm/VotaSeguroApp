package com.votaseguro.voterregistry.adapter.out.http;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Reads the caller's access token so calls to other services run with the same identity and permissions.
 * Background account creation keeps the security context of the request that queued it.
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
