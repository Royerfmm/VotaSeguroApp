package com.votaseguro.candidate.adapter.out.persistence;

import com.votaseguro.candidate.application.port.out.TransactionLogPort;
import org.springframework.stereotype.Component;

@Component
class TransactionLogPersistenceAdapter implements TransactionLogPort {

    private final TransactionLogJpaRepository repository;

    TransactionLogPersistenceAdapter(TransactionLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void record(String transactionId, String operation, String outcome, String subject,
                       String performedBy) {
        repository.save(new TransactionLogEntity(transactionId, operation, outcome, subject, performedBy));
    }
}
