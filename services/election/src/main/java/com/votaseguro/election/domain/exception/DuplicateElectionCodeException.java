package com.votaseguro.election.domain.exception;

public class DuplicateElectionCodeException extends RuntimeException {

    public DuplicateElectionCodeException(String code) {
        super("An election with code " + code + " already exists");
    }
}
