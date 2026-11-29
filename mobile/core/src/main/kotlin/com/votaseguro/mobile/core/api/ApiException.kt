package com.votaseguro.mobile.core.api

/**
 * Error answered by a service (RFC 9457 problem details). [code] is the stable error code the
 * services return (for example INVALID_CREDENTIALS); the app translates it to Spanish.
 */
class ApiException(
    val status: Int,
    val code: String?,
    val detail: String?,
    val fields: List<String>,
    val transactionId: String?,
) : RuntimeException("HTTP $status ${code ?: ""} ${detail ?: ""}".trim())

/**
 * The service could not be reached (no network, server down, timeout).
 */
class ConnectionException(cause: Throwable) : RuntimeException("Could not reach the service", cause)
