package com.votaseguro.desktop.support;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.AuthApi;
import com.votaseguro.desktop.api.dto.LoginResponse;
import com.votaseguro.desktop.api.dto.TokenResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Auth service double that records the calls and answers with configurable results.
 */
public class FakeAuthApi extends AuthApi {

    public final List<String> calls = new ArrayList<>();
    public List<String> roles = List.of("VOTER", "POLLING_OFFICER");
    public boolean mustChangePassword;
    public Instant expiresAt = Instant.now().plusSeconds(1800);
    public RuntimeException failure;
    public String lastDeviceLabel;

    public FakeAuthApi() {
        super(null, null);
    }

    @Override
    public LoginResponse login(String username, String password, String deviceLabel) {
        calls.add("login:" + username);
        lastDeviceLabel = deviceLabel;
        throwIfFailing();
        return new LoginResponse("jwt-1", "Bearer", expiresAt, "u1", username, roles, "s1", mustChangePassword);
    }

    @Override
    public void heartbeat(String token) {
        calls.add("heartbeat:" + token);
        throwIfFailing();
    }

    @Override
    public TokenResponse refresh(String token) {
        calls.add("refresh:" + token);
        throwIfFailing();
        return new TokenResponse("jwt-refreshed", "Bearer", Instant.now().plusSeconds(1800));
    }

    @Override
    public TokenResponse changePassword(String token, String currentPassword, String newPassword) {
        calls.add("password:" + token);
        throwIfFailing();
        return new TokenResponse("jwt-changed", "Bearer", Instant.now().plusSeconds(1800));
    }

    @Override
    public void logout(String token) {
        calls.add("logout:" + token);
        throwIfFailing();
    }

    public static ApiException status(int status, String code) {
        return new ApiException(status, code, code, List.of(), "txn-1");
    }

    private void throwIfFailing() {
        if (failure != null) {
            throw failure;
        }
    }
}
