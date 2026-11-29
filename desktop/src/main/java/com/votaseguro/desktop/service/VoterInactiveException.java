package com.votaseguro.desktop.service;

/**
 * The voter was deactivated by an administrator and cannot vote.
 */
public class VoterInactiveException extends RuntimeException {

    public VoterInactiveException(String nationalId) {
        super("Voter " + nationalId + " is inactive");
    }
}
