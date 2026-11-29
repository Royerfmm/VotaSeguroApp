package com.votaseguro.desktop.service;

import java.util.List;

public class RoleNotAllowedException extends RuntimeException {

    public RoleNotAllowedException(List<String> roles) {
        super("Roles " + roles + " are not allowed in the desktop app");
    }
}
