package com.votaseguro.desktop.api;

import com.votaseguro.desktop.api.dto.BallotResponse;
import com.votaseguro.desktop.api.dto.ElectionSummary;
import java.net.URI;
import java.util.List;

/**
 * The election and candidate services, through the gateway: the current elections and the ballot of one of them.
 */
public class ElectionApi {

    private final ApiClient client;
    private final URI baseUrl;

    public ElectionApi(ApiClient client, URI baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public List<ElectionSummary> currentElections(String token) {
        return List.of(client.get(baseUrl.resolve("/v1/elections/current"), token, ElectionSummary[].class));
    }

    public BallotResponse ballot(String electionId, String token) {
        return client.get(baseUrl.resolve("/v1/ballots/" + electionId), token, BallotResponse.class);
    }
}
