package com.votaseguro.mobile.core.api

import com.votaseguro.mobile.core.api.dto.UpdateContactRequest
import com.votaseguro.mobile.core.api.dto.VoterProfile

/**
 * Calls to the voter-registry service for the signed-in voter.
 */
open class VoterApi(private val http: HttpClient, baseUrl: String) {

    private val meUrl = baseUrl.trimEnd('/') + "/v1/voters/me"

    open fun getMe(token: String): VoterProfile = http.get(meUrl, token, VoterProfile.serializer())

    open fun updateMyContact(token: String, request: UpdateContactRequest): VoterProfile =
        http.patch(meUrl, token, request, UpdateContactRequest.serializer(), VoterProfile.serializer())
}
