// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The expiry rules are iOS `VaultSecurityTests`' cases; the guard's are this app's port of `VaultSessionGuard`. */
class VaultSessionGuardTest {

    private val now = 10_000_000L
    private val fourMinutesAgo = now - 240_000

    @Test
    fun `a session expires after its time in the background, or at a restart`() {
        assertFalse(isVaultSessionExpired(VaultSessionTimeout.NEVER, 0, now, isColdLaunch = true))
        assertTrue(isVaultSessionExpired(VaultSessionTimeout.ON_RESTART, now, now, isColdLaunch = true))
        assertFalse(isVaultSessionExpired(VaultSessionTimeout.ON_RESTART, 0, now, isColdLaunch = false))
        assertTrue(isVaultSessionExpired(VaultSessionTimeout.IMMEDIATELY, now, now, isColdLaunch = false))
        assertFalse(isVaultSessionExpired(VaultSessionTimeout.FIVE_MINUTES, fourMinutesAgo, now, isColdLaunch = false))
        assertTrue(isVaultSessionExpired(VaultSessionTimeout.ONE_MINUTE, fourMinutesAgo, now, isColdLaunch = false))
        assertTrue(isVaultSessionExpired(VaultSessionTimeout.FIVE_MINUTES, null, now, isColdLaunch = true))
        assertFalse(isVaultSessionExpired(VaultSessionTimeout.FIVE_MINUTES, null, now, isColdLaunch = false))
    }

    @Test
    fun `a lock without the biometric lock does nothing instead of logging out`() {
        assertEquals(VaultTimeoutAction.LOCK, effectiveVaultTimeoutAction(VaultSessionTimeout.ONE_HOUR, VaultTimeoutAction.LOCK, true))
        assertNull(effectiveVaultTimeoutAction(VaultSessionTimeout.ONE_HOUR, VaultTimeoutAction.LOCK, false))
        assertEquals(VaultTimeoutAction.LOG_OUT, effectiveVaultTimeoutAction(VaultSessionTimeout.ONE_HOUR, VaultTimeoutAction.LOG_OUT, false))
        assertNull(effectiveVaultTimeoutAction(VaultSessionTimeout.NEVER, VaultTimeoutAction.LOG_OUT, true))
    }

    @Test
    fun `the stored names are the ones iOS stores`() {
        assertEquals(
            listOf("immediately", "oneMinute", "fiveMinutes", "fifteenMinutes", "thirtyMinutes", "oneHour", "fourHours", "onRestart", "never"),
            VaultSessionTimeout.entries.map { it.rawValue },
        )
        assertEquals(listOf("lock", "logOut"), VaultTimeoutAction.entries.map { it.rawValue })
    }

    @Test
    fun `defaults are never and log out, with the lock off`() {
        val guard = VaultSessionGuard(FakePrefs())
        assertEquals(VaultSessionTimeout.NEVER, guard.timeout)
        assertEquals(VaultTimeoutAction.LOG_OUT, guard.action)
        assertFalse(guard.isBiometricLockEnabled)
        assertEquals(listOf(VaultTimeoutAction.LOG_OUT), guard.availableActions)
    }

    @Test
    fun `turning the lock on needs a passed check and makes lock the action`() = runBlocking {
        val prefs = FakePrefs()
        val guard = VaultSessionGuard(prefs)
        guard.setBiometricLock(true) { false }
        assertFalse(guard.isBiometricLockEnabled)

        guard.setBiometricLock(true) { true }
        assertTrue(guard.isBiometricLockEnabled)
        assertEquals(VaultTimeoutAction.LOCK, guard.action)
        assertEquals(listOf(VaultTimeoutAction.LOCK, VaultTimeoutAction.LOG_OUT), guard.availableActions)
        // Kept across a restart.
        assertTrue(VaultSessionGuard(prefs).isBiometricLockEnabled)
    }

    @Test
    fun `turning the lock off drops a lock action and the timeout, so it never becomes a logout`() = runBlocking {
        val guard = VaultSessionGuard(FakePrefs())
        guard.setBiometricLock(true) { true }
        guard.timeout = VaultSessionTimeout.FIVE_MINUTES
        guard.setBiometricLock(false) { error("no check to turn it off") }
        assertFalse(guard.isBiometricLockEnabled)
        assertEquals(VaultTimeoutAction.LOG_OUT, guard.action)
        assertEquals(VaultSessionTimeout.NEVER, guard.timeout)
    }

    @Test
    fun `an expired session locks, and a passed check unlocks it`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.ONE_MINUTE, lock = true)
        guard.appDidEnterBackground(fourMinutesAgo)
        guard.appDidBecomeActive(now, isLinked = true) { error("must not log out") }
        assertTrue(guard.isLocked)

        guard.unlock { false }
        assertTrue(guard.isLocked)
        guard.unlock { true }
        assertFalse(guard.isLocked)
    }

    @Test
    fun `an expired session without the lock logs out`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.ONE_MINUTE, lock = false)
        var logouts = 0
        guard.appDidEnterBackground(fourMinutesAgo)
        guard.appDidBecomeActive(now, isLinked = true) { logouts += 1 }
        assertEquals(1, logouts)
        assertEquals(1, guard.timeoutLogouts)
        assertFalse(guard.isLocked)
    }

    @Test
    fun `a session within its time, or with no account, is left alone`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.FIVE_MINUTES, lock = true)
        guard.appDidEnterBackground(fourMinutesAgo)
        guard.appDidBecomeActive(now, isLinked = true) { error("must not log out") }
        assertFalse(guard.isLocked)

        val unlinked = linkedGuard(VaultSessionTimeout.IMMEDIATELY, lock = false)
        unlinked.appDidEnterBackground(now)
        unlinked.appDidBecomeActive(now, isLinked = false) { error("nothing to log out") }
        assertEquals(0, unlinked.timeoutLogouts)
    }

    @Test
    fun `a return to the foreground with no new trip to the background does not expire again`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.IMMEDIATELY, lock = true)
        guard.appDidEnterBackground(now)
        guard.appDidBecomeActive(now, isLinked = true) {}
        assertTrue(guard.isLocked)
        guard.unlock { true }
        // The activity is recreated, or comes back from the system prompt: no background was recorded.
        guard.appDidBecomeActive(now + 1_000, isLinked = true) {}
        assertFalse(guard.isLocked)
    }

    @Test
    fun `leaving the app for the system unlock prompt is not a trip to the background`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.IMMEDIATELY, lock = true)
        guard.appDidBecomeActive(now, isLinked = true) {} // the launch itself, which expires it
        guard.unlock { true }
        guard.authenticating { guard.appDidEnterBackground(now) }
        guard.appDidBecomeActive(now, isLinked = true) {}
        assertFalse(guard.isLocked)
    }

    @Test
    fun `a restart expires an on-restart session, from the time stored by the previous process`() = runBlocking {
        val prefs = FakePrefs()
        val before = VaultSessionGuard(prefs)
        before.setBiometricLock(true) { true }
        before.timeout = VaultSessionTimeout.ON_RESTART
        before.appDidBecomeActive(now, isLinked = true) {} // the first launch expires it too
        before.unlock { true }
        before.appDidEnterBackground(now)
        before.appDidBecomeActive(now + 60_000, isLinked = true) {}
        assertFalse(before.isLocked)

        before.appDidEnterBackground(now)
        val restarted = VaultSessionGuard(prefs)
        restarted.appDidBecomeActive(now + 60_000, isLinked = true) {}
        assertTrue(restarted.isLocked)
    }

    @Test
    fun `logging out forgets the lock`() = runBlocking {
        val guard = linkedGuard(VaultSessionTimeout.IMMEDIATELY, lock = true)
        guard.appDidEnterBackground(now)
        guard.appDidBecomeActive(now, isLinked = true) {}
        guard.signedOut()
        assertFalse(guard.isLocked)
    }

    private fun linkedGuard(timeout: VaultSessionTimeout, lock: Boolean): VaultSessionGuard = runBlocking {
        VaultSessionGuard(FakePrefs()).also { guard ->
            if (lock) guard.setBiometricLock(true) { true }
            guard.timeout = timeout
            guard.action = if (lock) VaultTimeoutAction.LOCK else VaultTimeoutAction.LOG_OUT
        }
    }

    private class FakePrefs : VaultSessionPrefs {
        private val values = mutableMapOf<String, Any>()
        override fun getString(key: String) = values[key] as? String
        override fun putString(key: String, value: String) { values[key] = value }
        override fun getLong(key: String) = values[key] as? Long
        override fun putLong(key: String, value: Long) { values[key] = value }
        override fun getBoolean(key: String) = values[key] as? Boolean ?: false
        override fun putBoolean(key: String, value: Boolean) { values[key] = value }
        override fun remove(key: String) { values.remove(key) }
    }
}
