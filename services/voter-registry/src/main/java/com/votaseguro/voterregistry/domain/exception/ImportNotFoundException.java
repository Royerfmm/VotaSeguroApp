package com.votaseguro.voterregistry.domain.exception;

public class ImportNotFoundException extends RuntimeException {

    public ImportNotFoundException() {
        super("Import not found");
    }
}
