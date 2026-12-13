package com.votaseguro.election.config;

import com.votaseguro.election.application.port.out.ElectionRepositoryPort;
import com.votaseguro.election.application.port.out.FacultyCatalogPort;
import com.votaseguro.election.application.port.out.TransactionLogPort;
import com.votaseguro.election.application.service.ElectionService;
import com.votaseguro.election.application.service.VotingDay;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the framework-free application service to its adapters.
 */
@Configuration
public class UseCaseConfig {

    @Bean
    ElectionService electionService(ElectionRepositoryPort elections, FacultyCatalogPort faculties,
                                    TransactionLogPort transactionLog, Clock clock, ElectionProperties properties) {
        return new ElectionService(elections, faculties, transactionLog, clock,
                new VotingDay(properties.votingDayStart(), properties.votingDayEnd(), properties.timeZone()));
    }
}
