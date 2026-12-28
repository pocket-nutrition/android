// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core.strings

/** One language of the copy deck: its texts and what the language setting needs to know about it. */
class MessageLanguage(
    val code: String,
    /** The language's own name, "Deutsch": it is what the language list shows, in every language. */
    val name: String,
    /** Every text is translated today. A language that is not complete is shown with a beta badge. */
    val isComplete: Boolean,
    /**
     * It was complete once. Automatic follows the phone's language from then on, even when newer texts are not
     * translated yet.
     */
    val hasBeenComplete: Boolean,
    internal val plural: (Int) -> PluralCategory,
    internal val texts: Map<String, String>,
)

/**
 * The texts of every language, and the two rules they share: a missing text is shown in English, and Automatic
 * follows the phone only to a language that has been complete.
 */
class MessageCatalog(val languages: List<MessageLanguage>) {
    private val byCode = languages.associateBy { it.code }

    fun language(code: String): MessageLanguage? = byCode[code]

    /** The text of [key] in [language], else in English, else the key itself. */
    fun text(key: String, language: String, arguments: Map<String, Any> = emptyMap()): String {
        val found = languageOf(key, language) ?: return key
        val text = found.texts.getValue(key)
        if ('{' !in text && '\'' !in text) return text
        return Message.parse(text)?.format(arguments, found.plural) ?: text
    }

    /** The language [key] answers in: [language], or English when it does not have the text. */
    fun languageOfText(key: String, language: String): String = languageOf(key, language)?.code ?: SOURCE_LANGUAGE

    /**
     * The language the app shows. [chosen] is the person's own choice, null for Automatic; [device] the phone's, as a
     * tag such as "de-AT": the closest language of the deck answers, "de-AT" before "de".
     * A choice this build does not have, such as a language a later version withdrew, counts as Automatic.
     */
    fun effectiveLanguage(chosen: String?, device: String?): String {
        if (chosen != null && chosen in byCode) return chosen
        return generateSequence(device) { tag -> tag.substringBeforeLast('-', "").ifEmpty { null } }
            .firstOrNull { byCode[it]?.hasBeenComplete == true }
            ?: SOURCE_LANGUAGE
    }

    private fun languageOf(key: String, code: String): MessageLanguage? =
        listOf(code, SOURCE_LANGUAGE).firstNotNullOfOrNull { byCode[it]?.takeIf { language -> key in language.texts } }

    companion object {
        /** The language texts fall back to. */
        const val SOURCE_LANGUAGE = "en"
    }
}
