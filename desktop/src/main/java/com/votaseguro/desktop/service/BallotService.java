package com.votaseguro.desktop.service;

import com.votaseguro.desktop.api.ApiException;
import com.votaseguro.desktop.api.ElectionApi;
import com.votaseguro.desktop.api.dto.BallotResponse;
import com.votaseguro.desktop.api.dto.ElectionSummary;
import com.votaseguro.desktop.session.Session;
import java.util.function.Function;

/**
 * Finds the open election and its ballot for the signed-in officer. A rejected token (401) ends the session.
 */
public class BallotService {

    private final ElectionApi electionApi;
    private final Session session;

    public BallotService(ElectionApi electionApi, Session session) {
        this.electionApi = electionApi;
        this.session = session;
    }

    /**
     * The ballot of the election open right now.
     *
     * @throws NoOpenElectionException when no election is open
     */
    public BallotResponse openBallot() {
        ElectionSummary open = withToken(token -> electionApi.currentElections(token)).stream()
                .filter(ElectionSummary::isOpen)
                .findFirst()
                .orElseThrow(NoOpenElectionException::new);
        return withToken(token -> electionApi.ballot(open.id(), token));
    }

    private <T> T withToken(Function<String, T> call) {
        Session.Current current = session.current().orElseThrow(NotSignedInException::new);
        try {
            return call.apply(current.accessToken());
        } catch (ApiException ex) {
            if (ex.status() == 401) {
                session.end();
            }
            throw ex;
        }
    }
}
