package com.votaseguro.auth.adapter.in.web.dto;

import com.votaseguro.auth.domain.model.ClientType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param clientType  app that signs in (WEB, DESKTOP or MOBILE); WEB when omitted
 * @param deviceLabel optional description of the device, shown to administrators (for example "Mesa 12 - PC 3")
 */
public record LoginRequest(
        @NotBlank @Size(max = 100) String username,
        @NotBlank @Size(max = 128) String password,
        ClientType clientType,
        @Size(max = 100) String deviceLabel) {

    public ClientType clientTypeOrDefault() {
        return clientType == null ? ClientType.WEB : clientType;
    }

    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=***, clientType=" + clientType + "]";
    }
}
