package com.votaseguro.mobile.core.api

import com.votaseguro.mobile.core.api.dto.Ballot
import com.votaseguro.mobile.core.api.dto.ElectionSummary
import kotlinx.serialization.builtins.ListSerializer

/**
 * Calls to the election and candidate services (through the gateway) for the voter's screens.
 */
open class ElectionApi(private val http: HttpClient, baseUrl: String) {

    private val base = baseUrl.trimEnd('/')

    open fun currentElections(token: String): List<ElectionSummary> =
        http.get("$base/v1/elections/current", token, ListSerializer(ElectionSummary.serializer()))

    open fun ballot(token: String, electionId: String): Ballot =
        http.get("$base/v1/ballots/$electionId", token, Ballot.serializer())
}
