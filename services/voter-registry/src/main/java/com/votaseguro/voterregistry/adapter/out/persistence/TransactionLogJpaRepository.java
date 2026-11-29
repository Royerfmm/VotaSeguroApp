package com.votaseguro.voterregistry.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionLogJpaRepository extends JpaRepository<TransactionLogEntity, Long> {

    List<TransactionLogEntity> findByTransactionId(String transactionId);
}
