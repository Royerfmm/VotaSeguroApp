package com.votaseguro.election.application.port.in;

import com.votaseguro.election.domain.model.Election;
import com.votaseguro.election.domain.model.ElectionStatus;
import java.util.List;
import java.util.UUID;

/**
 * Read operations: the web console lists and filters elections; every app reads the current ones.
 */
public interface QueryElectionsUseCase {

    PageResult<Election> search(ElectionStatus status, String text, int page, int size);

    Election get(UUID id);

    /** Elections that are SCHEDULED or OPEN, the soonest first. */
    List<Election> current();
}
