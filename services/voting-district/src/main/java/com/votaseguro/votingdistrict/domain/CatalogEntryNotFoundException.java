package com.votaseguro.votingdistrict.domain;

/**
 * The requested catalog entry (province, canton, parish, faculty or building) does not exist.
 */
public class CatalogEntryNotFoundException extends RuntimeException {

    private final String entryType;
    private final String code;

    public CatalogEntryNotFoundException(String entryType, String code) {
        super(entryType + " " + code + " does not exist");
        this.entryType = entryType;
        this.code = code;
    }

    public String entryType() {
        return entryType;
    }

    public String code() {
        return code;
    }
}
