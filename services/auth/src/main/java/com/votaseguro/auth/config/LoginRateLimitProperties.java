package com.votaseguro.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Login rate limit, bound from "votaseguro.login.*".
 *
 * @param attemptsPerMinute login attempts allowed per client address in one minute; 0 turns the limit off (local
 *                          development, where the api-gateway microservice already limits logins)
 * @param clientIpHeader    header that carries the client address, set by the proxy in front of the service
 *                          (Amazon API Gateway overwrites it on every request); empty to use the peer address
 */
@ConfigurationProperties(prefix = "votaseguro.login")
public record LoginRateLimitProperties(int attemptsPerMinute, String clientIpHeader) {

    public LoginRateLimitProperties {
        if (attemptsPerMinute < 0) {
            attemptsPerMinute = 0;
        }
        if (clientIpHeader == null) {
            clientIpHeader = "";
        }
    }
}
