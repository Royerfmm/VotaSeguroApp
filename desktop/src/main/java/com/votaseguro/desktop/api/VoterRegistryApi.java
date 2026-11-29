package com.votaseguro.desktop.api;

import com.votaseguro.desktop.api.dto.VoterResponse;
import java.net.URI;

public class VoterRegistryApi {

    private final ApiClient client;
    private final URI baseUrl;

    public VoterRegistryApi(ApiClient client, URI baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public VoterResponse findByNationalId(String nationalId, String token) {
        return client.get(baseUrl.resolve("/v1/voters/by-national-id/" + nationalId), token, VoterResponse.class);
    }
}
