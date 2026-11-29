package com.votaseguro.voterregistry.application.port.in;

import com.votaseguro.voterregistry.domain.model.AccountStatus;
import com.votaseguro.voterregistry.domain.model.Voter;

public interface SearchVotersUseCase {

    /**
     * Lists voters page by page, optionally filtered.
     *
     * @param criteria text matches the start of the national id or any part of the name; null values are ignored
     */
    PageResult<Voter> search(VoterSearchCriteria criteria, int page, int size);

    record VoterSearchCriteria(String text, String facultyCode, AccountStatus accountStatus) {

        public static final VoterSearchCriteria ALL = new VoterSearchCriteria(null, null, null);
    }
}
