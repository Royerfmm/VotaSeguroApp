package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.VoterRegistryApi;
import com.votaseguro.desktop.api.dto.VoterResponse;
import com.votaseguro.desktop.session.Session;
import com.votaseguro.desktop.util.NationalIdValidator;

/**
 * Looks up a voter by national id for the signed-in officer.
 */
public class VoterLookupService {

    private final VoterRegistryApi voterRegistryApi;
    private final Session session;

    public VoterLookupService(VoterRegistryApi voterRegistryApi, Session session) {
        this.voterRegistryApi = voterRegistryApi;
        this.session = session;
    }

    public VoterResponse findByNationalId(String rawNationalId) {
        String nationalId = rawNationalId == null ? "" : rawNationalId.trim();
        if (!NationalIdValidator.isValid(nationalId)) {
            throw new InvalidNationalIdException(nationalId);
        }
        Session.Current current = session.current().orElseThrow(NotSignedInException::new);
        try {
            return voterRegistryApi.findByNationalId(nationalId, current.accessToken());
        } catch (ApiException ex) {
            if (ex.status() == 401) {
                session.end();
            }
            throw ex;
        }
    }
}
