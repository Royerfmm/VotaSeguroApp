package com.votaseguro.auth.adapter.out.security;

import com.votaseguro.auth.application.port.out.TokenIssuerPort;
import com.votaseguro.auth.config.JwtProperties;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.UserAccount;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues HS256-signed JWTs. Claims: sub (account id), username, roles, sid (session id), pcr (true while the
 * user must replace a temporary password) and txn (transaction id of the login).
 */
@Component
public class JwtTokenIssuer implements TokenIssuerPort {

    public static final String ROLES_CLAIM = "roles";
    public static final String USERNAME_CLAIM = "username";
    public static final String SESSION_CLAIM = "sid";
    public static final String PASSWORD_CHANGE_REQUIRED_CLAIM = "pcr";
    static final String TRANSACTION_ID_CLAIM = "txn";

    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtTokenIssuer(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public AccessToken issue(UserAccount account, UUID sessionId, String transactionId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(account.id().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(USERNAME_CLAIM, account.username())
                .claim(ROLES_CLAIM, account.roles().stream().map(Enum::name).sorted().toList())
                .claim(SESSION_CLAIM, sessionId.toString())
                .claim(PASSWORD_CHANGE_REQUIRED_CLAIM, account.mustChangePassword())
                .claim(TRANSACTION_ID_CLAIM, transactionId)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt);
    }
}
