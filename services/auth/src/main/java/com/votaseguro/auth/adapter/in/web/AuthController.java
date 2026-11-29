package com.votaseguro.auth.adapter.in.web;

import com.votaseguro.auth.adapter.in.web.dto.ChangePasswordRequest;
import com.votaseguro.auth.adapter.in.web.dto.CurrentUserResponse;
import com.votaseguro.auth.adapter.in.web.dto.LoginRequest;
import com.votaseguro.auth.adapter.in.web.dto.LoginResponse;
import com.votaseguro.auth.adapter.in.web.dto.SessionStatusResponse;
import com.votaseguro.auth.adapter.in.web.dto.TokenResponse;
import com.votaseguro.auth.adapter.out.security.JwtTokenIssuer;
import com.votaseguro.auth.application.port.in.ChangePasswordUseCase;
import com.votaseguro.auth.application.port.in.LoginUseCase;
import com.votaseguro.auth.application.port.in.LoginUseCase.LoginResult;
import com.votaseguro.auth.application.port.in.ManageSessionUseCase;
import com.votaseguro.auth.domain.model.AccessToken;
import com.votaseguro.auth.domain.model.Credentials;
import com.votaseguro.auth.domain.model.UserSession;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in, session and password endpoints used by the three apps.
 */
@RestController
@RequestMapping("/v1/auth")
public class AuthController {

    private final LoginUseCase loginUseCase;
    private final ManageSessionUseCase sessionUseCase;
    private final ChangePasswordUseCase changePasswordUseCase;

    public AuthController(LoginUseCase loginUseCase, ManageSessionUseCase sessionUseCase,
                          ChangePasswordUseCase changePasswordUseCase) {
        this.loginUseCase = loginUseCase;
        this.sessionUseCase = sessionUseCase;
        this.changePasswordUseCase = changePasswordUseCase;
    }

    /**
     * Validates credentials, opens the session and returns a signed access token.
     * Answers 409 SESSION_ALREADY_ACTIVE when the account is already signed in from another device.
     */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request,
                               @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId) {
        LoginResult result = loginUseCase.login(new Credentials(request.username(), request.password()),
                request.clientTypeOrDefault(), request.deviceLabel(), transactionId);
        return new LoginResponse(result.accessToken(), "Bearer", result.expiresAt(), result.userId(),
                result.username(), result.roles().stream().map(Enum::name).sorted().toList(), result.sessionId(),
                result.mustChangePassword());
    }

    /**
     * Returns the identity contained in the bearer token. Lets clients confirm that a token is valid.
     */
    @GetMapping("/me")
    public CurrentUserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new CurrentUserResponse(jwt.getSubject(), jwt.getClaimAsString(JwtTokenIssuer.USERNAME_CLAIM),
                jwt.getClaimAsStringList(JwtTokenIssuer.ROLES_CLAIM), jwt.getClaimAsString(JwtTokenIssuer.SESSION_CLAIM),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean(JwtTokenIssuer.PASSWORD_CHANGE_REQUIRED_CLAIM)),
                jwt.getExpiresAt());
    }

    /**
     * Confirms that the session of the token is still active. The API gateway calls it before routing a request.
     */
    @GetMapping("/sessions/current")
    public SessionStatusResponse currentSession(@AuthenticationPrincipal Jwt jwt) {
        UserSession session = sessionUseCase.requireActive(sessionId(jwt));
        return new SessionStatusResponse(session.id(), session.clientType().name(), true, session.lastSeenAt());
    }

    /**
     * Sent by the apps every minute while they are open; without it the session ends after the idle timeout.
     */
    @PostMapping("/sessions/current/heartbeat")
    public ResponseEntity<Void> heartbeat(@AuthenticationPrincipal Jwt jwt) {
        sessionUseCase.heartbeat(sessionId(jwt));
        return ResponseEntity.noContent().build();
    }

    /**
     * Returns a new access token for the same session. The apps call it when the token has a few minutes left.
     */
    @PostMapping("/sessions/current/refresh")
    public TokenResponse refresh(@AuthenticationPrincipal Jwt jwt,
                                 @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId) {
        AccessToken token = sessionUseCase.refresh(UUID.fromString(jwt.getSubject()), sessionId(jwt), transactionId);
        return new TokenResponse(token.value(), "Bearer", token.expiresAt());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt,
                                       @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId) {
        sessionUseCase.logout(sessionId(jwt), transactionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Replaces the password of the signed-in user and returns a new token for the same session.
     */
    @PostMapping("/password")
    public TokenResponse changePassword(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ChangePasswordRequest request,
                                        @RequestAttribute(TransactionIdFilter.ATTRIBUTE) String transactionId) {
        AccessToken token = changePasswordUseCase.changePassword(UUID.fromString(jwt.getSubject()), sessionId(jwt),
                request.currentPassword(), request.newPassword(), transactionId);
        return new TokenResponse(token.value(), "Bearer", token.expiresAt());
    }

    static UUID sessionId(Jwt jwt) {
        return UUID.fromString(jwt.getClaimAsString(JwtTokenIssuer.SESSION_CLAIM));
    }
}
