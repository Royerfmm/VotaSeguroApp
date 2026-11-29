package com.votaseguro.voterregistry.application.port.out;

/**
 * Records every business operation under its transaction id, so a request can be traced across services.
 */
public interface TransactionLogPort {

    void record(String transactionId, String operation, String outcome, String subject, String performedBy);
}
