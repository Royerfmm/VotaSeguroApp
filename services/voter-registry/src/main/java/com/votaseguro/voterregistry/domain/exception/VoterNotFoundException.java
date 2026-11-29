package com.votaseguro.voterregistry.domain.exception;

public class VoterNotFoundException extends RuntimeException {

    public VoterNotFoundException() {
        super("Voter not found");
    }
}
