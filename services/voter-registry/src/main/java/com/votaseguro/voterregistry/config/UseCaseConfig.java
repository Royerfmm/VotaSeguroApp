package com.votaseguro.voterregistry.config;

import com.votaseguro.voterregistry.adapter.out.cache.CachedPollingPlaces;
import com.votaseguro.voterregistry.application.port.out.AccountServicePort;
import com.votaseguro.voterregistry.application.port.out.DistrictCatalogPort;
import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.TransactionLogPort;
import com.votaseguro.voterregistry.application.port.out.VoterImportRepositoryPort;
import com.votaseguro.voterregistry.application.port.out.VoterRepositoryPort;
import com.votaseguro.voterregistry.application.service.AccountProvisioner;
import com.votaseguro.voterregistry.application.service.VoterImportService;
import com.votaseguro.voterregistry.application.service.VoterService;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;

/**
 * Wires the framework-free application services to their adapters.
 */
@Configuration
public class UseCaseConfig {

    /**
     * Background account creation after an import: a few virtual threads at a time so the auth service is not
     * flooded. Closed on shutdown; queued work that did not run stays PENDING and can be retried.
     */
    @Bean(destroyMethod = "shutdownNow")
    ExecutorService accountCreationExecutor(ImportProperties properties) {
        return Executors.newFixedThreadPool(properties.accountCreationParallel(),
                Thread.ofVirtual().name("account-creation-", 0).factory());
    }

    @Bean
    AccountProvisioner accountProvisioner(VoterRepositoryPort voters, AccountServicePort accountService,
                                          TransactionLogPort transactionLog, ExecutorService accountCreationExecutor,
                                          Clock clock) {
        // Each queued task keeps the security context (the administrator's token) of the request that queued it.
        return new AccountProvisioner(voters, accountService, transactionLog,
                new DelegatingSecurityContextExecutor(accountCreationExecutor), clock);
    }

    @Bean
    VoterService voterService(VoterRepositoryPort voters, PollingPlaceRepositoryPort pollingPlaces,
                              TransactionLogPort transactionLog, DistrictCatalogPort catalog,
                              AccountServicePort accountService, AccountProvisioner accountProvisioner, Clock clock) {
        // Polling places are read on every client screen, so the list is kept in memory for a minute.
        PollingPlaceRepositoryPort cachedPollingPlaces = new CachedPollingPlaces(pollingPlaces, clock,
                Duration.ofMinutes(1));
        return new VoterService(voters, cachedPollingPlaces, transactionLog, catalog, accountService, accountProvisioner,
                clock);
    }

    @Bean
    VoterImportService voterImportService(VoterRepositoryPort voters, VoterImportRepositoryPort imports,
                                          DistrictCatalogPort catalog, AccountProvisioner accountProvisioner,
                                          TransactionLogPort transactionLog, Clock clock,
                                          ImportProperties properties) {
        return new VoterImportService(voters, imports, catalog, accountProvisioner, transactionLog, clock,
                properties.maxRows());
    }
}
