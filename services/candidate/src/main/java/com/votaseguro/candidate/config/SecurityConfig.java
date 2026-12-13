package com.votaseguro.candidate.config;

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
                        // The ballot is read by every app; voters and officers see it once it is published.
                        .requestMatchers(HttpMethod.GET, "/v1/ballots/*")
                        .hasAnyRole(VOTER, POLLING_OFFICER, ANALYST, ADMINISTRATOR, AUDITOR)
                        .requestMatchers(HttpMethod.GET, "/v1/candidate-lists", "/v1/candidate-lists/**")
                        .hasAnyRole(ADMINISTRATOR, ANALYST, AUDITOR)
                        .requestMatchers("/v1/candidate-lists", "/v1/candidate-lists/**", "/v1/candidates/**")
                        .hasRole(ADMINISTRATOR)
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
