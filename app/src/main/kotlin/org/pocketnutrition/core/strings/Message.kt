// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.core.strings

/**
 * One text of the copy deck, read from its ICU MessageFormat source: text, `{name}` and
 * `{count, plural, …}`, with ICU's apostrophe quoting. That is all the deck uses, and its check refuses the rest.
 *
 * Pinned by `contract/data/strings/test/messages.json`, which iOS's reader passes too.
 */
internal class Message(private val parts: List<Part>) {

    sealed interface Part {
        data class Text(val text: String) : Part
        data class Argument(val name: String) : Part

        /** `#`, the counted number. */
        data object Count : Part
        class Plural(val argument: String, val branches: List<Pair<String, Message>>) : Part
    }

    fun format(arguments: Map<String, Any>, plural: (Int) -> PluralCategory, counted: Int? = null): String =
        parts.joinToString("") { part ->
            when (part) {
                is Part.Text -> part.text
                Part.Count -> counted?.toString() ?: "#"
                is Part.Argument -> arguments[part.name]?.toString() ?: "{${part.name}}"
                is Part.Plural -> {
                    val number = arguments[part.argument] as? Int
                    val branches = part.branches.toMap()
                    val branch = number?.let {
                        branches["=$it"] ?: branches[plural(it).selector] ?: branches[PluralCategory.OTHER.selector]
                    }
                    branch?.format(arguments, plural, number) ?: "{${part.argument}}"
                }
            }
        }

    companion object {
        /** Null when [source] is not a message. The contract's check makes that impossible for a shipped text. */
        fun parse(source: String): Message? {
            val reader = MessageReader(source)
            return reader.message(inPlural = false)?.takeIf { reader.isAtEnd }
        }
    }
}

/** CLDR's plural cases; [selector] spells them as ICU does. */
enum class PluralCategory(val selector: String) {
    ZERO("zero"), ONE("one"), TWO("two"), FEW("few"), MANY("many"), OTHER("other")
}

private class MessageReader(private val source: String) {
    private var at = 0

    val isAtEnd: Boolean get() = at == source.length
    private val current: Char? get() = source.getOrNull(at)
    private val following: Char? get() = source.getOrNull(at + 1)

    /** Reads up to the end or to the brace that closes the branch this message is in. */
    fun message(inPlural: Boolean): Message? {
        val parts = mutableListOf<Message.Part>()
        val text = StringBuilder()
        fun isSyntax(char: Char?) = char == '{' || char == '}' || (inPlural && char == '#')
        while (true) {
            val char = current ?: break
            if (char == '}') break
            if (char == '\'' && isSyntax(following)) {
                text.append(quotation() ?: return null)
            } else if (char == '\'') {
                text.append('\'')
                at += if (following == '\'') 2 else 1
            } else if (isSyntax(char)) {
                if (text.isNotEmpty()) parts += Message.Part.Text(text.toString())
                text.clear()
                at += 1
                parts += if (char == '#') Message.Part.Count else argument() ?: return null
            } else {
                text.append(char)
                at += 1
            }
        }
        if (text.isNotEmpty()) parts += Message.Part.Text(text.toString())
        return Message(parts)
    }

    private fun quotation(): String? {
        val quoted = StringBuilder()
        at += 1
        while (true) {
            val char = current ?: return null
            if (char != '\'') {
                quoted.append(char)
                at += 1
            } else if (following == '\'') {
                quoted.append('\'')
                at += 2
            } else {
                at += 1
                return quoted.toString()
            }
        }
    }

    private fun argument(): Message.Part? {
        val name = word() ?: return null
        if (take('}')) return Message.Part.Argument(name)
        if (!take(',') || word() != "plural" || !take(',')) return null
        val branches = mutableListOf<Pair<String, Message>>()
        while (!take('}')) {
            val selector = word() ?: return null
            if (!take('{')) return null
            val branch = message(inPlural = true) ?: return null
            if (!take('}')) return null
            branches += selector to branch
        }
        return Message.Part.Plural(name, branches)
    }

    /** An argument name, a keyword or a plural selector such as `one` or `=0`. */
    private fun word(): String? {
        skipSpaces()
        val start = at
        while (current?.let { it.isLetterOrDigit() || it == '=' } == true) at += 1
        return source.substring(start, at).ifEmpty { null }
    }

    private fun take(char: Char): Boolean {
        skipSpaces()
        if (current != char) return false
        at += 1
        return true
    }

    private fun skipSpaces() {
        while (current?.isWhitespace() == true) at += 1
    }
}
