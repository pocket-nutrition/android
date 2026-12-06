// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import org.pocketnutrition.R
import org.pocketnutrition.BuildConfig
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius

/**
 * What the app owes the person holding it.
 *
 * Not a polish item — four separate obligations land on this one screen, each a shipping blocker:
 *
 * 1. **MPL-2.0 §3.2.** The licence covers the *executable*, not only the repository. Someone who
 *    installed the app from a store is a recipient of covered software and must be told how to obtain
 *    its source. A LICENSE file in a Gitea repo reaches developers; it does not reach them.
 * 2. **The data sources' attributions.** Each source asks for its own: the Open Database License a
 *    notice that the content comes from Open Food Facts and is available under that licence, with links
 *    (§4.3); CC BY-SA a credit and the licence link for the product photos; the Open Government Licence
 *    its statement and a link; the Licence Ouverte the source and its date; USDA and EFSA to be named.
 * 3. **The third-party notices.** Apache-2.0 §4(a) asks that recipients get a copy of the licence, so
 *    its text is bundled and opens from here, and §4(d) that the NOTICE files of the components carry
 *    on; the ISC (libsodium), MIT (libffi, inside JNA) and BSD (libyuv, inside CameraX; the ThreeTen
 *    backport, inside Kotlin) licences ask for their notice in all copies; MPL-2.0 (Lazysodium, the
 *    Public Suffix List inside OkHttp) that the source is said to be available; CC BY 3.0 US the author,
 *    title and licence link of the wordlist. See [BundledText] for where each text comes from.
 * 4. **A reachable privacy policy.** Play Console refuses a listing without one.
 *
 * WHAT THIS SCREEN MUST NOT DO
 * The copy is a *summary* of the hosted policy; if the two disagree, the app is making a privacy
 * claim nobody reviewed. [Strings.active.ABOUT_PRIVACY_SUMMARY] is deliberately shown with
 * [Strings.active.ABOUT_PRIVACY_NETWORK] and [Strings.active.ABOUT_PRIVACY_VAULT]: the first paragraph
 * alone reads as "nothing ever leaves the phone", which is false — searching and analysing both make
 * requests, and with a vault account recordings, photos and an encrypted journal copy leave it too.
 * Ship the three or none.
 *
 * The language switcher and server override used to live here too; contract 2.1.0 split them into
 * [SettingsScreen], and About is now that tab's last row.
 *
 * The iOS client (`AboutView.swift`) shows the same sections in the same order, with the same words.
 */
@Composable
fun AboutScreen(onClose: () -> Unit) {
    // The Apache text opens over the screen rather than replacing it, so closing it returns to the
    // same scroll position. Saved as the enum, so a rotation keeps it open.
    var openText by rememberSaveable { mutableStateOf<BundledText?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        AboutContent(onClose = onClose, onOpenApacheText = { openText = BundledText.APACHE_2_0 })
        openText?.let { text ->
            BackHandler { openText = null }
            LicenceTextScreen(title = APACHE_NAME, text = text, onClose = { openText = null })
        }
    }
}

@Composable
private fun AboutContent(onClose: () -> Unit, onOpenApacheText: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(PnColor.SurfacePaper),
    ) {
        ScreenHeader(title = Strings.active.ABOUT_TITLE, onClose = onClose)

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AppIcon(modifier = Modifier.padding(bottom = 8.dp).size(72.dp))
                Text(
                    text = Strings.active.BRAND,
                    color = PnColor.InkDefault,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                // From BuildConfig rather than a literal, so it cannot disagree with what Play shows.
                Text(
                    text = Strings.active.aboutVersion(BuildConfig.VERSION_NAME),
                    color = PnColor.InkSoft,
                    fontSize = 13.sp,
                )
            }

            Section(Strings.active.ABOUT_PRIVACY_TITLE) {
                Paragraph(Strings.active.ABOUT_PRIVACY_SUMMARY)
                Paragraph(Strings.active.ABOUT_PRIVACY_NETWORK)
                Paragraph(Strings.active.ABOUT_PRIVACY_VAULT)
                LinkRow(Strings.active.ABOUT_PRIVACY_LINK, PRIVACY_POLICY_URL)
            }

            ContactSection()

            Section(Strings.active.ABOUT_SOURCES_TITLE) {
                Paragraph(Strings.active.ABOUT_SOURCES_INTRO)
                Strings.active.ABOUT_SOURCES.forEach { RichParagraph(it) }
                Paragraph(Strings.active.ABOUT_SOURCES_NO_ENDORSEMENT)
            }

            Section(Strings.active.ABOUT_LICENCE_TITLE) {
                RichParagraph(Strings.active.ABOUT_LICENCE_BODY)
                LinkRow(Strings.active.ABOUT_SOURCE_LINK, SOURCE_URL)
                RichParagraph(Strings.active.ABOUT_LICENCE_SERVERS)
            }

            ThirdPartySection(onOpenApacheText)
        }
    }
}

/**
 * The support address (website#142). Play asks for a contact email on the listing; this is where someone
 * who already has the app finds one without leaving it.
 */
@Composable
private fun ContactSection() {
    val context = LocalContext.current
    // Saved, so a rotation after the fallback still says where the address went.
    var isAddressCopied by rememberSaveable { mutableStateOf(false) }
    Section(Strings.active.ABOUT_CONTACT_TITLE) {
        Paragraph(Strings.active.ABOUT_CONTACT_BODY)
        ActionRow(SUPPORT_ADDRESS, trailingIcon = R.drawable.ic_mail) {
            if (!writeToSupport(context)) isAddressCopied = true
        }
        if (isAddressCopied) Paragraph(Strings.active.ABOUT_CONTACT_COPIED)
    }
}

/**
 * Opens a new message to [SUPPORT_ADDRESS] in a mail app. ACTION_SENDTO with a `mailto:` URI only matches
 * mail apps; on a phone with none, the address goes to the clipboard instead and this returns false, so
 * the row is never a dead tap.
 */
private fun writeToSupport(context: Context): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:$SUPPORT_ADDRESS".toUri()))
        true
    } catch (_: ActivityNotFoundException) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(SUPPORT_ADDRESS, SUPPORT_ADDRESS))
        false
    }

/** What, other than our own code, is in the binary, and the notices its licences ask to carry. */
@Composable
private fun ThirdPartySection(onOpenApacheText: () -> Unit) {
    Section(Strings.active.ABOUT_THIRD_PARTY_TITLE) {
        Paragraph(Strings.active.ABOUT_THIRD_PARTY_INTRO)
        thirdPartyLines(Strings.active).forEach { line ->
            Text(text = line, color = PnColor.InkDefault, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
        }
        ActionRow(Strings.active.ABOUT_APACHE_TEXT_LINK, onClick = onOpenApacheText)
        RichParagraph(Strings.active.ABOUT_LAZYSODIUM_SOURCE)
        RichParagraph(Strings.active.ABOUT_WORDLIST_CREDIT)

        Text(
            text = Strings.active.ABOUT_NOTICES_TITLE,
            color = PnColor.InkDefault,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
        )
        SHOWN_NOTICES.forEach { notice -> NoticeBox(notice) }
    }
}

/** One component's notice, as legal text: not translated, selectable, on the cream of a quoted block. */
@Composable
private fun NoticeBox(notice: ShownNotice) {
    val text = remember(notice) { notice.text.read()?.let(::licenceDisplayText).orEmpty() }
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PnColor.SurfaceCream, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(notice.heading, color = PnColor.InkDefault, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(text, color = PnColor.InkSoft, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

/** A bundled licence text over the whole screen, reflowed for the phone's width. */
@Composable
private fun LicenceTextScreen(title: String, text: BundledText, onClose: () -> Unit) {
    val body = remember(text) { text.read()?.let(::licenceDisplayText).orEmpty() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PnColor.SurfacePaper)
            .safeDrawingPadding(),
    ) {
        ScreenHeader(title = title, onClose = onClose)
        SelectionContainer {
            Text(
                text = body,
                color = PnColor.InkSoft,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun ScreenHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = PnColor.InkDefault,
            fontFamily = FontFamily.Serif,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClose) {
            Text(Strings.active.ABOUT_CLOSE, color = PnColor.BrandLeafDeep, fontSize = 14.sp)
        }
    }
}

@Composable
internal fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PnColor.SurfaceCard, RoundedCornerShape(PnRadius.Default))
            // The border is not decoration: SurfaceCard is #FFFFFF over SurfacePaper #FAF7F0, a
            // contrast ratio of 1.07:1. Without it the card has no perceivable edge.
            .border(1.dp, PnColor.InkLine, RoundedCornerShape(PnRadius.Default))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            color = PnColor.BrandLeafDeep,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        content()
    }
}

@Composable
internal fun Paragraph(text: String) {
    Text(text = text, color = PnColor.InkSoft, fontSize = 13.sp, lineHeight = 19.sp)
}

/** Whole row is the target, so it clears the 48 dp minimum without the caller thinking about it. */
@Composable
private fun LinkRow(label: String, url: String) {
    val context = LocalContext.current
    ActionRow(label, trailingIcon = R.drawable.ic_open_in_new) { openInBrowser(context, url) }
}

@Composable
private fun ActionRow(label: String, @DrawableRes trailingIcon: Int? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = label, color = PnColor.BrandLeafDeep, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        trailingIcon?.let { PnIcon(it, tint = PnColor.BrandLeafDeep, size = 16.dp) }
    }
}

/** The same URL the Play listing declares. */
private const val PRIVACY_POLICY_URL = "https://pocketnutrition.org/privacy.html"

private const val SOURCE_URL = "https://github.com/pocket-nutrition/android"

/** The same address the website's support page gives (pocketnutrition.org/support). */
private const val SUPPORT_ADDRESS = "support@pocketnutrition.org"

private const val APACHE_NAME = "Apache License 2.0"

/**
 * One bundled component, or a family of them, and the licence it ships under. [including] names a
 * member of the family worth spelling out; [partOf] the component a library is built into.
 */
internal class ThirdPartyComponent(
    val names: List<String>,
    val licence: String,
    val including: String? = null,
    val partOf: String? = null,
)

/**
 * Component names and licence identifiers are proper nouns, not translatable copy, so they live here
 * rather than in the string tables. iOS keeps its own list the same way, in `AboutView.swift`. The few
 * words that join them ("et", "dont", "dans") do belong to a language: [thirdPartyLines] takes them from
 * the strings.
 *
 * Everything the release build packages, read from `./gradlew :app:dependencies --configuration
 * releaseRuntimeClasspath` and from the native libraries inside the AARs. Most of it is Apache-2.0,
 * whose §4(a) asks that recipients get a copy of the licence: the full text ships in the app
 * ([BundledText.APACHE_2_0]) and opens from this screen. The notices the licences ask to reproduce are
 * in [SHOWN_NOTICES]. JNA is dual-licensed (Apache-2.0 OR LGPL-2.1-or-later); the app takes Apache-2.0.
 * Keep this list in step with the dependency report — `AboutScreenTest` asserts every runtime
 * dependency group in `gradle/libs.versions.toml` is represented here, but a transitive one only shows
 * up in the report.
 */
internal val THIRD_PARTY_COMPONENTS = listOf(
    ThirdPartyComponent(listOf("AndroidX", "Jetpack Compose"), APACHE_NAME, including = "CameraX"),
    ThirdPartyComponent(listOf("Kotlin", "kotlinx.coroutines", "kotlinx.serialization"), APACHE_NAME),
    ThirdPartyComponent(listOf("Compose Multiplatform", "JetBrains Java Annotations"), APACHE_NAME),
    ThirdPartyComponent(listOf("Coil", "Accompanist Drawable Painter"), APACHE_NAME),
    ThirdPartyComponent(listOf("OkHttp", "Okio"), APACHE_NAME),
    ThirdPartyComponent(listOf("ZXing"), APACHE_NAME),
    // The icons in res/drawable/ic_*.xml, copied as vector drawables (see PnIcon).
    ThirdPartyComponent(listOf("Material Symbols"), APACHE_NAME),
    ThirdPartyComponent(listOf("JNA (Java Native Access)"), APACHE_NAME),
    ThirdPartyComponent(listOf("Guava ListenableFuture", "AutoValue Annotations", "JSpecify"), APACHE_NAME),
    ThirdPartyComponent(listOf("Lazysodium"), "Mozilla Public License 2.0"),
    ThirdPartyComponent(listOf("Public Suffix List"), "Mozilla Public License 2.0", partOf = "OkHttp"),
    ThirdPartyComponent(listOf("libsodium 1.0.20"), "ISC License", partOf = "Lazysodium"),
    ThirdPartyComponent(listOf("libffi"), "MIT License", partOf = "JNA"),
    ThirdPartyComponent(listOf("libyuv"), "BSD 3-Clause License", partOf = "CameraX"),
    ThirdPartyComponent(listOf("ThreeTen Backport"), "BSD 3-Clause License", partOf = "Kotlin"),
    ThirdPartyComponent(listOf("EFF Long Wordlist"), "Creative Commons Attribution 3.0 United States License"),
)

/** The third-party list as shown, one line per component, in the language of [strings]. */
internal fun thirdPartyLines(strings: AppStrings): List<String> =
    THIRD_PARTY_COMPONENTS.map { strings.aboutThirdParty(it.names, it.including, it.partOf, it.licence) }
