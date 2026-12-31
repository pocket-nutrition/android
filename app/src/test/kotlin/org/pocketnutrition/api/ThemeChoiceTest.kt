// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.api

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.pocketnutrition.core.design.PnTheme

/**
 * The theme kept on the device: what a first launch wears, what a choice leaves for the next launch, and what
 * an id this build does not know falls back to. [ThemeChoice] is tested with preferences held in memory, since
 * these are plain JVM tests with no Android runtime.
 */
class ThemeChoiceTest {

    @Test
    fun `nothing stored is the default theme, white and green`() {
        val choice = ThemeChoice(MemoryPreferences())

        assertSame(PnTheme.Default, choice.current)
        assertEquals("whiteGreen", choice.current.id)
    }

    @Test
    fun `a stored id is the theme of the launch`() {
        val prefs = MemoryPreferences().apply { values[PnTheme.StorageKey] = "cream" }

        assertSame(PnTheme.Cream, ThemeChoice(prefs).current)
    }

    @Test
    fun `an id this build does not have is the default theme`() {
        val prefs = MemoryPreferences().apply { values[PnTheme.StorageKey] = "midnight" }

        assertSame(PnTheme.Default, ThemeChoice(prefs).current)
    }

    @Test
    fun `a choice applies at once and is kept under the shared key`() {
        val prefs = MemoryPreferences()
        val choice = ThemeChoice(prefs)

        choice.choose(PnTheme.Cream)

        assertSame(PnTheme.Cream, choice.current)
        assertEquals("cream", prefs.values[PnTheme.StorageKey])
        assertEquals("appTheme", PnTheme.StorageKey)
    }

    @Test
    fun `a choice survives the next launch`() {
        val prefs = MemoryPreferences()
        ThemeChoice(prefs).choose(PnTheme.Cream)

        assertSame(PnTheme.Cream, ThemeChoice(prefs).current)

        ThemeChoice(prefs).choose(PnTheme.WhiteGreen)

        assertSame(PnTheme.WhiteGreen, ThemeChoice(prefs).current)
    }

    @Test
    fun `every theme can be chosen and read back`() {
        PnTheme.All.forEach { theme ->
            val prefs = MemoryPreferences()
            ThemeChoice(prefs).choose(theme)

            assertSame(theme.id, theme, ThemeChoice(prefs).current)
        }
    }
}

/** String preferences held in a map: all [ThemeChoice] uses. */
private class MemoryPreferences : SharedPreferences {
    val values = mutableMapOf<String, String>()

    override fun getString(key: String, defValue: String?): String? = values[key] ?: defValue

    override fun edit(): SharedPreferences.Editor = Editor()

    override fun contains(key: String): Boolean = key in values

    override fun getAll(): Map<String, *> = values.toMap()

    override fun getStringSet(key: String, defValues: Set<String>?): Set<String>? = unused()

    override fun getInt(key: String, defValue: Int): Int = unused()

    override fun getLong(key: String, defValue: Long): Long = unused()

    override fun getFloat(key: String, defValue: Float): Float = unused()

    override fun getBoolean(key: String, defValue: Boolean): Boolean = unused()

    override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?): Unit = unused()

    override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?): Unit = unused()

    private fun unused(): Nothing = throw UnsupportedOperationException("not used by ThemeChoice")

    private inner class Editor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, String>()

        override fun putString(key: String, value: String?): SharedPreferences.Editor = apply {
            if (value != null) pending[key] = value
        }

        override fun apply() {
            values.putAll(pending)
        }

        override fun commit(): Boolean {
            apply()
            return true
        }

        override fun putStringSet(key: String, values: Set<String>?): SharedPreferences.Editor = unused()

        override fun putInt(key: String, value: Int): SharedPreferences.Editor = unused()

        override fun putLong(key: String, value: Long): SharedPreferences.Editor = unused()

        override fun putFloat(key: String, value: Float): SharedPreferences.Editor = unused()

        override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = unused()

        override fun remove(key: String): SharedPreferences.Editor = unused()

        override fun clear(): SharedPreferences.Editor = unused()
    }
}
