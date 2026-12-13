package com.votaseguro.voterregistry.adapter.out.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CachedPollingPlacesTest {

    private static final Instant START = Instant.parse("2026-12-13T12:00:00Z");

    private final FakePollingPlaces repository = new FakePollingPlaces();

    @Test
    void readsTheListOnceWhileItIsFresh() {
        CachedPollingPlaces cached = cachedAt(START);

        cached.findAll();
        cached.findAll();

        assertThat(repository.findAllCalls).isEqualTo(1);
    }

    @Test
    void readsTheListAgainOnceItExpires() {
        cachedAt(START).findAll();
        CachedPollingPlaces later = new CachedPollingPlaces(repository,
                Clock.fixed(START.plusSeconds(61), ZoneOffset.UTC), Duration.ofMinutes(1));

        later.findAll();
        later.findAll();

        assertThat(repository.findAllCalls).isEqualTo(2);
    }

    @Test
    void savingAPollingPlaceShowsItRightAway() {
        CachedPollingPlaces cached = cachedAt(START);
        cached.findAll();

        cached.save(place("FICA"));

        assertThat(cached.findAll()).extracting(PollingPlace::code).containsExactly("FICA");
    }

    private CachedPollingPlaces cachedAt(Instant now) {
        return new CachedPollingPlaces(repository, Clock.fixed(now, ZoneOffset.UTC), Duration.ofMinutes(1));
    }

    private static PollingPlace place(String code) {
        return new PollingPlace(UUID.randomUUID(), code, "Recinto " + code, "Av. Universitaria", "Quito",
                "Pichincha");
    }

    private static final class FakePollingPlaces implements PollingPlaceRepositoryPort {

        private final List<PollingPlace> places = new ArrayList<>();
        private int findAllCalls;

        @Override
        public Optional<PollingPlace> findByCode(String code) {
            return places.stream().filter(place -> place.code().equals(code)).findFirst();
        }

        @Override
        public List<PollingPlace> findAll() {
            findAllCalls++;
            return List.copyOf(places);
        }

        @Override
        public boolean existsByCode(String code) {
            return findByCode(code).isPresent();
        }

        @Override
        public PollingPlace save(PollingPlace pollingPlace) {
            places.add(pollingPlace);
            return pollingPlace;
        }
    }
}
