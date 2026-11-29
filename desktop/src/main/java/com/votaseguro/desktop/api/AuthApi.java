package com.votaseguro.desktop.api;

import com.votaseguro.desktop.api.dto.ChangePasswordRequest;
import com.votaseguro.desktop.api.dto.LoginRequest;
import com.votaseguro.desktop.api.dto.LoginResponse;
import com.votaseguro.desktop.api.dto.TokenResponse;
import java.net.URI;

/**
 * Calls to the auth service through the API gateway. The desktop app always signs in as client type DESKTOP,
 * so the auth service allows one desktop session per officer.
 */
public class AuthApi {

    static final String CLIENT_TYPE = "DESKTOP";

    private final ApiClient client;
    private final URI baseUrl;

    public AuthApi(ApiClient client, URI baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public LoginResponse login(String username, String password, String deviceLabel) {
        return client.post(baseUrl.resolve("/v1/auth/login"),
                new LoginRequest(username, password, CLIENT_TYPE, deviceLabel), null, LoginResponse.class);
    }

    public void heartbeat(String token) {
        client.postWithoutBody(baseUrl.resolve("/v1/auth/sessions/current/heartbeat"), token, Void.class);
    }

    public TokenResponse refresh(String token) {
        return client.postWithoutBody(baseUrl.resolve("/v1/auth/sessions/current/refresh"), token,
                TokenResponse.class);
    }

    public TokenResponse changePassword(String token, String currentPassword, String newPassword) {
        return client.post(baseUrl.resolve("/v1/auth/password"),
                new ChangePasswordRequest(currentPassword, newPassword), token, TokenResponse.class);
    }

    public void logout(String token) {
        client.postWithoutBody(baseUrl.resolve("/v1/auth/logout"), token, Void.class);
    }
}
