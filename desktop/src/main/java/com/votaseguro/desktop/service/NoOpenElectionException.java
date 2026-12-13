package com.votaseguro.desktop.service;

/**
 * Thrown when the officer tries to show the ballot and no election is open (outside 07:00 to 17:00 of the voting
 * day, or closed early).
 */
public class NoOpenElectionException extends RuntimeException {

    public NoOpenElectionException() {
        super("No election is open right now");
    }
}
