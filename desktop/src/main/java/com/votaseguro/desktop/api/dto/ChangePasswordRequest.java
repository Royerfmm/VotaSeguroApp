package com.votaseguro.desktop.api.dto;

public record ChangePasswordRequest(String currentPassword, String newPassword) {

    @Override
    public String toString() {
        return "ChangePasswordRequest[***]";
    }
}
