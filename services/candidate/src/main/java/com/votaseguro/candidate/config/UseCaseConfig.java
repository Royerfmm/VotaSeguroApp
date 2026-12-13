package com.votaseguro.candidate.config;

import com.votaseguro.candidate.application.port.out.CandidateListRepositoryPort;
import com.votaseguro.candidate.application.port.out.CandidateRepositoryPort;
import com.votaseguro.candidate.application.port.out.ElectionPort;
import com.votaseguro.candidate.application.port.out.TransactionLogPort;
import com.votaseguro.candidate.application.port.out.VoterRegistryPort;
import com.votaseguro.candidate.application.service.CandidateService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the framework-free application service to its adapters.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    CandidateService candidateService(CandidateListRepositoryPort lists, CandidateRepositoryPort candidates,
                                      ElectionPort elections, VoterRegistryPort voterRegistry,
                                      TransactionLogPort transactionLog, Clock clock) {
        return new CandidateService(lists, candidates, elections, voterRegistry, transactionLog, clock);
    }
}
