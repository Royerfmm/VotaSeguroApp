package com.votaseguro.desktop.api;

import java.util.List;

/**
 * A non-2xx response. Carries the stable error code, the invalid fields and the transaction id
 * from the RFC 9457 problem body so the UI can translate the error and support can trace it.
 */
public class ApiException extends RuntimeException {

    private final int status;
    private final String code;
    private final List<String> fields;
    private final String transactionId;

    public ApiException(int status, String code, String detail, List<String> fields, String transactionId) {
        super(detail != null ? detail : "Request failed with status " + status);
        this.status = status;
        this.code = code;
        this.fields = fields == null ? List.of() : List.copyOf(fields);
        this.transactionId = transactionId;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public List<String> fields() {
        return fields;
    }

    public String transactionId() {
        return transactionId;
    }
}
