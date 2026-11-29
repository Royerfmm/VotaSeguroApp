package com.votaseguro.voterregistry.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "transaction_log")
public class TransactionLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 64)
    private String transactionId;

    @Column(nullable = false, length = 50)
    private String operation;

    @Column(nullable = false, length = 20)
    private String outcome;

    @Column(length = 100)
    private String subject;

    @Column(name = "performed_by", length = 100)
    private String performedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected TransactionLogEntity() {
    }

    public TransactionLogEntity(String transactionId, String operation, String outcome, String subject,
                                String performedBy) {
        this.transactionId = transactionId;
        this.operation = operation;
        this.outcome = outcome;
        this.subject = subject;
        this.performedBy = performedBy;
        this.createdAt = Instant.now();
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getOperation() {
        return operation;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getSubject() {
        return subject;
    }

    public String getPerformedBy() {
        return performedBy;
    }
}
