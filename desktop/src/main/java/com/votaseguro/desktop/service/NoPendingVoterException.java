package com.votaseguro.desktop.service;

/**
 * Thrown when the officer confirms or rejects an identity before looking up a voter.
 */
public class NoPendingVoterException extends RuntimeException {

    public NoPendingVoterException() {
        super("No voter is waiting for identity verification");
    }
}
