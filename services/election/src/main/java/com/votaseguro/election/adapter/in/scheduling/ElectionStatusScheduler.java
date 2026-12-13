package com.votaseguro.election.adapter.in.scheduling;

import com.votaseguro.election.application.port.in.AdvanceElectionStatusUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Opens and closes elections on time. Every application host runs it; the conditional update in the database
 * makes sure each change happens once. Turned off in tests with votaseguro.election.scheduler-enabled=false.
 */
@Component
@ConditionalOnProperty(name = "votaseguro.election.scheduler-enabled", havingValue = "true", matchIfMissing = true)
class ElectionStatusScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(ElectionStatusScheduler.class);

    private final AdvanceElectionStatusUseCase advanceStatus;

    ElectionStatusScheduler(AdvanceElectionStatusUseCase advanceStatus) {
        this.advanceStatus = advanceStatus;
    }

    @Scheduled(fixedDelayString = "${votaseguro.election.scheduler-interval:30s}", initialDelayString = "10s")
    void advance() {
        try {
            int changed = advanceStatus.advance();
            if (changed > 0) {
                LOG.info("Election scheduler changed the status of {} election(s)", changed);
            }
        } catch (RuntimeException ex) {
            // The next run tries again; a database hiccup must not stop the scheduler.
            LOG.warn("Election scheduler run failed: {}", ex.getMessage());
        }
    }
}
