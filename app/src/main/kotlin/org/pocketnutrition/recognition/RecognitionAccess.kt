// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.recognition

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

// Whether the recognition server takes this account's captures (website#232). The project's server only queues
// captures from vault accounts on its allow-list: the app asks first (`GET /access`) so a person not on it is
// told before recording or photographing, and a capture refused anyway at upload (403 `account_not_allowed`)
// ends for good. Pure, so both answers are classified in unit tests. As iOS `RecognitionAccess`.

/** What the app does with a capture tap, from the server's answer to `GET /access`. */
enum class RecognitionAccess {
    /** Capture as usual. Every answer but an explicit "no" means this: the check is advisory. */
    OPEN,

    /** The server said this account may not use it: nothing is recorded, photographed or sent. */
    CLOSED,
}

/** The `code` of the server's 403 for an account that is not on its allow-list. */
const val ACCOUNT_NOT_ALLOWED_CODE = "account_not_allowed"

/**
 * The answer to `GET /access`: only a 200 whose JSON says `"allowed": false` closes. Any other status (404 on a
 * server without the route, 401, 422, 429, 5xx), `"allowed": true`, or a body that is not that JSON goes ahead,
 * as does a failure that never produced an answer (the caller's part).
 */
fun classifyAccessCheck(status: Int, body: String): RecognitionAccess {
    if (status != HTTP_OK) return RecognitionAccess.OPEN
    val allowed = jsonObjectOrNull(body)?.get("allowed") as? JsonPrimitive
    val isExplicitNo = allowed != null && !allowed.isString && allowed.booleanOrNull == false
    return if (isExplicitNo) RecognitionAccess.CLOSED else RecognitionAccess.OPEN
}

/** A refusal of `POST /captures` for this account: the 403 AND its code, never the text of `detail`. */
fun isAccountNotAllowed(status: Int, body: String): Boolean {
    if (status != HTTP_FORBIDDEN) return false
    val code = jsonObjectOrNull(body)?.get("code") as? JsonPrimitive
    return code != null && code.isString && code.content == ACCOUNT_NOT_ALLOWED_CODE
}

/** A server with a shared key is never subject to the allow-list, so there is nothing to ask. */
fun needsAccessCheck(config: RecognitionConfig): Boolean = config.apiKey == null

private fun jsonObjectOrNull(body: String): JsonObject? = try {
    recognitionJson.parseToJsonElement(body) as? JsonObject
} catch (e: SerializationException) {
    null
} catch (e: IllegalArgumentException) {
    null
}

private const val HTTP_OK = 200
private const val HTTP_FORBIDDEN = 403
