// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A transport failure tells "Hors ligne" from "Serveur injoignable" without a network permission (website#212):
 * the phone has no connection when the name does not resolve or no route exists; it is online when the host
 * refuses or does not answer in time. The messages are Android's own.
 */
class TransportFailureTest {

    @Test
    fun `each transport failure maps to the case the retry line words`() {
        val cases = listOf<Pair<IOException, ApiException>>(
            UnknownHostException("Unable to resolve host \"api.pocketnutrition.org\"") to ApiException.Offline,
            NoRouteToHostException("Host unreachable") to ApiException.Offline,
            ConnectException("failed to connect to /10.0.2.2 (port 9): connect failed: ENETUNREACH (Network is unreachable)")
                to ApiException.Offline,
            ConnectException("Network is unreachable") to ApiException.Offline,
            ConnectException("failed to connect to /10.0.2.2 (port 9): connect failed: ECONNREFUSED (Connection refused)")
                to ApiException.Unreachable,
            ConnectException() to ApiException.Unreachable,
            SocketTimeoutException("failed to connect to /10.255.255.1 (port 80) after 15000ms") to ApiException.TimedOut,
            EOFException() to ApiException.Offline,
            IOException("unexpected end of stream") to ApiException.Offline,
        )
        cases.forEach { (failure, expected) -> assertEquals("$failure", expected, transportFailure(failure)) }
    }
}
