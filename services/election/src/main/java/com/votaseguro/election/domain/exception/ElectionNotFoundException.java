package com.votaseguro.election.domain.exception;

public class ElectionNotFoundException extends RuntimeException {

    public ElectionNotFoundException(String id) {
        super("Election " + id + " does not exist");
    }
}
