-- One row per business operation, keyed by the X-Transaction-Id that travels across services.
CREATE TABLE transaction_log (
    id             BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    transaction_id VARCHAR(64)   NOT NULL,
    operation      VARCHAR(50)   NOT NULL,
    outcome        VARCHAR(20)   NOT NULL,
    subject        VARCHAR(100),
    performed_by   VARCHAR(100),
    created_at     DATETIME(6)   NOT NULL
);

CREATE INDEX idx_transaction_log_transaction_id ON transaction_log (transaction_id);
