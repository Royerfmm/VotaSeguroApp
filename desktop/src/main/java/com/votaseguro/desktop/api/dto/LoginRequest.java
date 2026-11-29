package com.votaseguro.desktop.api.dto;

/**
 * @param clientType  always DESKTOP for this app
 * @param deviceLabel name of the computer, shown to administrators in the list of open sessions
 */
public record LoginRequest(String username, String password, String clientType, String deviceLabel) {

    @Override
    public String toString() {
        return "LoginRequest[username=" + username + ", password=***, clientType=" + clientType + "]";
    }
}
