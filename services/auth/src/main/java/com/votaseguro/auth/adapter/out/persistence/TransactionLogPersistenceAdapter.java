package com.votaseguro.auth.adapter.out.persistence;

import com.votaseguro.auth.application.port.out.TransactionLogPort;
import org.springframework.stereotype.Component;

@Component
class TransactionLogPersistenceAdapter implements TransactionLogPort {

    private final TransactionLogJpaRepository repository;

    TransactionLogPersistenceAdapter(TransactionLogJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public void record(String transactionId, String operation, String outcome, String subject) {
        repository.save(new TransactionLogEntity(transactionId, operation, outcome, subject));
    }
}
