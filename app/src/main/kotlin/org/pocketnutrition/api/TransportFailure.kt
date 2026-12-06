// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * The [ApiException] for a request that failed in transport, before any status came back (website#212).
 *
 * Without a network permission the app cannot ask the system whether it is online, so the exception says it:
 * a name that does not resolve, no route, or a network the system reports unreachable mean the phone has no
 * connection ([ApiException.Offline]); a host that refused the connection is online but not serving
 * ([ApiException.Unreachable]); a connection or read that ran out of time is [ApiException.TimedOut]. Any other
 * I/O failure stays [ApiException.Offline], as before this split.
 */
internal fun transportFailure(failure: IOException): ApiException = when (failure) {
    is UnknownHostException, is NoRouteToHostException -> ApiException.Offline
    is ConnectException -> if (failure.isNetworkUnreachable) ApiException.Offline else ApiException.Unreachable
    is SocketTimeoutException -> ApiException.TimedOut
    else -> ApiException.Offline
}

/** `ENETUNREACH`: the system has no network to reach the host through, as Android words it in the message. */
private val ConnectException.isNetworkUnreachable: Boolean
    get() = message.orEmpty().let { it.contains("ENETUNREACH") || it.contains("Network is unreachable", ignoreCase = true) }
