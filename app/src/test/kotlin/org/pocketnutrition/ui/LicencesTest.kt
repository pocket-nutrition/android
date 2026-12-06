// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The licence texts the app ships, how they read on the About screen, and the Markdown of its copy. */
class LicencesTest {

    @Test
    fun `every bundled text is packaged and not empty`() {
        BundledText.entries.forEach { text ->
            val raw = text.read()
            assertNotNull("${text.fileName} is missing from the resources", raw)
            assertTrue("${text.fileName} is empty", raw!!.isNotBlank())
        }
    }

    @Test
    fun `the Apache License text is the full licence`() {
        val raw = BundledText.APACHE_2_0.read()!!
        assertTrue(raw.contains("TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION"))
        assertTrue(raw.contains("4. Redistribution."))
        assertTrue(raw.contains("END OF TERMS AND CONDITIONS"))
    }

    @Test
    fun `the libsodium notice shows its copyright and the ISC permission notice without the comment frame`() {
        val shown = licenceDisplayText(BundledText.LIBSODIUM_LICENSE.read()!!)
        assertTrue(shown.startsWith("ISC License"))
        assertTrue(shown.contains("Copyright (c) 2013-2024 Frank Denis <j at pureftpd dot org>"))
        assertTrue(
            shown.contains(
                "provided that the above copyright notice and this permission notice appear in all copies.",
            ),
        )
        assertFalse(shown.contains("/*"))
        assertFalse(shown.contains(" * "))
    }

    @Test
    fun `the libffi notice shows its copyright line and the MIT permission notice`() {
        val shown = licenceDisplayText(BundledText.LIBFFI_LICENSE.read()!!)
        assertTrue(shown.startsWith("libffi - Copyright (c) 1996-2022  Anthony Green, Red Hat, Inc and others."))
        assertTrue(shown.contains("The above copyright notice and this permission notice shall be included in all copies"))
    }

    @Test
    fun `a NOTICE banner keeps its words and loses its rules`() {
        val shown = licenceDisplayText(BundledText.KOTLIN_NOTICE.read()!!)
        assertEquals(
            "NOTICE file corresponding to the section 4 d of the Apache License, Version 2.0, in this case for " +
                "the Kotlin Compiler distribution.\n\nKotlin Compiler\n" +
                "Copyright 2010-2024 JetBrains s.r.o and respective authors and developers",
            shown,
        )
    }

    @Test
    fun `copyright lines and bullets keep their own line, wrapped lines are joined`() {
        val shown = licenceDisplayText(
            """
            Copyright 2002-2010 Jeremias Märki
            Copyright 2005-2006 Dietmar Bürkle

            Redistribution and use in source and binary forms, with or without
            modification, are permitted:

              * Redistributions of source code must retain the above copyright
                notice.
            """.trimIndent(),
        )
        assertEquals(
            "Copyright 2002-2010 Jeremias Märki\nCopyright 2005-2006 Dietmar Bürkle\n\n" +
                "Redistribution and use in source and binary forms, with or without modification, are permitted:\n\n" +
                "* Redistributions of source code must retain the above copyright notice.",
            shown,
        )
    }

    @Test
    fun `every shown notice has a bundled text`() {
        SHOWN_NOTICES.forEach { notice -> assertNotNull(notice.heading, notice.text.read()) }
        // Every text but the Apache licence itself, which opens on its own screen, is shown as a notice.
        assertEquals(BundledText.entries.toSet() - BundledText.APACHE_2_0, SHOWN_NOTICES.map { it.text }.toSet())
    }

    @Test
    fun `rich text reads bold and links and keeps anything else as written`() {
        val spans = parseRichText("**Ciqual**: [Anses](https://ciqual.anses.fr), 2025 [not a link]")
        assertEquals(
            listOf(
                RichSpan.Bold("Ciqual"),
                RichSpan.Plain(": "),
                RichSpan.Link("Anses", "https://ciqual.anses.fr"),
                RichSpan.Plain(", 2025 [not a link]"),
            ),
            spans,
        )
    }
}
