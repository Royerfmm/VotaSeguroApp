package com.votaseguro.voterregistry.application.port.out;

import com.votaseguro.voterregistry.domain.model.PollingPlace;
import java.util.List;
import java.util.Optional;

public interface PollingPlaceRepositoryPort {

    Optional<PollingPlace> findByCode(String code);

    List<PollingPlace> findAll();

    boolean existsByCode(String code);

    PollingPlace save(PollingPlace pollingPlace);
}
