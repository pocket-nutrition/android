// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import org.pocketnutrition.EN_TEXTS
import org.pocketnutrition.FR_TEXTS

/**
 * The refusal of the recognition server ends on the way to its setting: a renamed screen must not leave the path
 * pointing at nothing. A no-break space before each ›, so the path never breaks before one.
 */
class SettingsPathTest {
    @Test
    fun `the closed message ends on the labels of the real screens`() {
        for (texts in listOf(FR_TEXTS, EN_TEXTS)) {
            val path = listOf(texts.tabsSettings, texts.serversTitle, texts.serversRecognitionTitle).joinToString("\u00A0› ")
            assertTrue(texts.recognitionClosedBody, texts.recognitionClosedBody.endsWith("$path."))
        }
    }
}
