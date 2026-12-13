package com.votaseguro.voterregistry.adapter.out.cache;

import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Keeps the list of polling places in memory for a short time, because every client screen asks for it and
 * it almost never changes. Saving a polling place on this instance clears the list at once; other instances
 * see the change when their copy expires.
 */
public class CachedPollingPlaces implements PollingPlaceRepositoryPort {

    private final PollingPlaceRepositoryPort delegate;
    private final Clock clock;
    private final Duration timeToLive;
    private volatile Snapshot snapshot;

    public CachedPollingPlaces(PollingPlaceRepositoryPort delegate, Clock clock, Duration timeToLive) {
        this.delegate = delegate;
        this.clock = clock;
        this.timeToLive = timeToLive;
    }

    @Override
    public List<PollingPlace> findAll() {
        Snapshot current = snapshot;
        Instant now = clock.instant();
        if (current == null || now.isAfter(current.expiresAt())) {
            current = new Snapshot(List.copyOf(delegate.findAll()), now.plus(timeToLive));
            snapshot = current;
        }
        return current.places();
    }

    @Override
    public Optional<PollingPlace> findByCode(String code) {
        return delegate.findByCode(code);
    }

    @Override
    public boolean existsByCode(String code) {
        return delegate.existsByCode(code);
    }

    @Override
    public PollingPlace save(PollingPlace pollingPlace) {
        PollingPlace saved = delegate.save(pollingPlace);
        snapshot = null;
        return saved;
    }

    private record Snapshot(List<PollingPlace> places, Instant expiresAt) {
    }
}
