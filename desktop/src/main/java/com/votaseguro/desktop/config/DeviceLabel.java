package com.votaseguro.desktop.config;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Name of this computer, sent at sign in so administrators can see where a desktop session is open.
 */
public final class DeviceLabel {

    static final int MAX_LENGTH = 100;

    private DeviceLabel() {
    }

    public static String current() {
        String name = System.getenv("COMPUTERNAME");
        if (name == null || name.isBlank()) {
            try {
                name = InetAddress.getLocalHost().getHostName();
            } catch (UnknownHostException ex) {
                name = "Escritorio";
            }
        }
        return name.length() > MAX_LENGTH ? name.substring(0, MAX_LENGTH) : name;
    }
}
