package com.votaseguro.voterregistry.adapter.out.persistence;

import com.votaseguro.voterregistry.application.port.out.PollingPlaceRepositoryPort;
import com.votaseguro.voterregistry.domain.model.PollingPlace;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class PollingPlacePersistenceAdapter implements PollingPlaceRepositoryPort {

    private final PollingPlaceJpaRepository repository;

    PollingPlacePersistenceAdapter(PollingPlaceJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<PollingPlace> findByCode(String code) {
        return repository.findByCode(code).map(PollingPlacePersistenceAdapter::toDomain);
    }

    @Override
    public List<PollingPlace> findAll() {
        return repository.findAllByOrderByCodeAsc().stream().map(PollingPlacePersistenceAdapter::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code) {
        return repository.existsByCode(code);
    }

    @Override
    public PollingPlace save(PollingPlace place) {
        return toDomain(repository.save(toEntity(place)));
    }

    static PollingPlace toDomain(PollingPlaceEntity entity) {
        return new PollingPlace(entity.getId(), entity.getCode(), entity.getName(), entity.getAddress(),
                entity.getCanton(), entity.getProvince());
    }

    static PollingPlaceEntity toEntity(PollingPlace place) {
        return new PollingPlaceEntity(place.id(), place.code(), place.name(), place.address(), place.canton(),
                place.province());
    }
}
