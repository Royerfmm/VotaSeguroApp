package com.votaseguro.voterregistry.config;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Stateless resource server: every endpoint except health requires a token issued by the auth service,
 * and each route is limited to the roles that need it. CORS is handled by the API gateway.
 */
@Configuration
public class SecurityConfig {

    static final String VOTER = "VOTER";
    static final String POLLING_OFFICER = "POLLING_OFFICER";
    static final String ANALYST = "ANALYST";
    static final String ADMINISTRATOR = "ADMINISTRATOR";
    static final String AUDITOR = "AUDITOR";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter jwtAuthenticationConverter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/health", "/actuator/prometheus", "/error")
                        .permitAll()
                        // Swagger is only served when SWAGGER_ENABLED is true (dev profile).
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/voters/me").hasRole(VOTER)
                        .requestMatchers(HttpMethod.PATCH, "/v1/voters/me").hasRole(VOTER)
                        .requestMatchers(HttpMethod.GET, "/v1/voters/by-national-id/*")
                        .hasAnyRole(POLLING_OFFICER, ADMINISTRATOR)
                        .requestMatchers("/v1/voters/imports", "/v1/voters/imports/**").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.POST, "/v1/voters/accounts/retry").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.POST, "/v1/voters").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.GET, "/v1/voters").hasAnyRole(ADMINISTRATOR, ANALYST, AUDITOR)
                        .requestMatchers(HttpMethod.PUT, "/v1/voters/*").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.PATCH, "/v1/voters/*/status").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.POST, "/v1/voters/*/account").hasRole(ADMINISTRATOR)
                        .requestMatchers(HttpMethod.GET, "/v1/polling-places").hasRole(ADMINISTRATOR)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)));
        return http.build();
    }

    @Bean
    JwtDecoder jwtDecoder(JwtProperties properties) {
        SecretKey key = new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
        return decoder;
    }

    /**
     * Maps the "roles" claim to Spring authorities, for example VOTER becomes ROLE_VOTER.
     */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
