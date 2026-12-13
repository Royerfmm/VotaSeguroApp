package com.votaseguro.mobile

import android.os.Build
import com.votaseguro.mobile.core.api.AuthApi
import com.votaseguro.mobile.core.api.ElectionApi
import com.votaseguro.mobile.core.api.HttpClient
import com.votaseguro.mobile.core.api.VoterApi
import com.votaseguro.mobile.core.service.AuthService
import com.votaseguro.mobile.core.service.ElectionService
import com.votaseguro.mobile.core.service.ProfileService
import com.votaseguro.mobile.core.service.SessionKeeper
import com.votaseguro.mobile.core.session.Session
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

/**
 * Builds the shared objects once for the whole app (manual dependency injection).
 * The gateway URL comes from BuildConfig, set in gradle.properties.
 */
class AppContainer {

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val httpClient = HttpClient(okHttp)
    private val session = Session()
    private val authApi = AuthApi(httpClient, BuildConfig.API_URL)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val authService = AuthService(authApi, session, deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".take(100))
    val profileService = ProfileService(VoterApi(httpClient, BuildConfig.API_URL), session)
    val electionService = ElectionService(ElectionApi(httpClient, BuildConfig.API_URL), session)

    /** Sends the heartbeat and renews the token while the voter is signed in. */
    val sessionKeeper = SessionKeeper(authApi, session, appScope)
}
