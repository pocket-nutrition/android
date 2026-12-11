// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.vault

import org.pocketnutrition.recognition.SecretStore

/**
 * An in-memory vault with the server's rules (pocket-nutrition-vault `app/routes.py`, `app/accounts.py`):
 * per-account `seq`, revision = current + 1 or 409, tombstones, 404 on deleting an unknown record, paged
 * sync, device keys, prelogin with stable fake settings, and two-factor at login.
 */
class FakeVaultServer(
    var registrationOpen: Boolean = true,
    private val pageSize: Int = 200,
) : VaultServer {

    class Account(val id: String, val username: String, var kdf: VaultKdf, var authHash: String, var keyring: String) {
        var totpCode: String? = null
        var pendingSecret: String? = null
        val recoveryCodes = mutableListOf<String>()
        var keyringVersion = 1
        var seq = 0L
        val records = linkedMapOf<String, StoredRecord>()
    }

    data class StoredRecord(
        val id: String,
        val type: String,
        val revision: Int,
        val keyId: String,
        val ciphertext: String,
        val deleted: Boolean,
        val seq: Long,
        /** What sync reports as `updated_at`; null like an older server. */
        val updatedAt: String? = null,
    )

    val accounts = mutableMapOf<String, Account>()
    /** api key -> account id; revoked keys are removed. */
    val keys = mutableMapOf<String, String>()
    val logouts = mutableListOf<String>()
    var offline = false
    /** Lets a test override what prelogin answers (a downgrade attempt). */
    var preloginOverride: VaultKdf? = null
    /** Lets a test tamper with the keyring a login returns. */
    var keyringOverride: String? = null
    /** Called before a write is applied, to simulate another device writing first. */
    var beforeWrite: ((String) -> Unit)? = null
    var putCount = 0
    private var nextId = 0

    private fun outcome(o: VaultHttpOutcome): Nothing = throw VaultException.Outcome(o)

    private fun online() {
        if (offline) throw VaultException.Offline
    }

    private fun owner(apiKey: String): Account {
        online()
        val id = keys[apiKey] ?: outcome(VaultHttpOutcome.Unauthorized)
        return accounts.values.first { it.id == id }
    }

    /** Every device key issued, by key id; revoked ones stay listed with their revocation time. */
    val devices = linkedMapOf<String, Device>()

    class Device(val id: String, val accountId: String, val apiKey: String, val label: String, var revokedAt: String? = null)

    private fun issueKey(account: Account, label: String): VaultSession {
        val key = "pnv_key_${nextId++}"
        keys[key] = account.id
        val keyId = "kid-$nextId"
        devices[keyId] = Device(keyId, account.id, key, label)
        return VaultSession(account.id, key, keyId, VaultKeyring(keyringOverride ?: account.keyring, account.keyringVersion))
    }

    override suspend fun serverInfo(): VaultServerInfo {
        online()
        return VaultServerInfo("Test vault", "1.0", if (registrationOpen) "open" else "closed", 1_000_000)
    }

    override suspend fun prelogin(username: String): VaultKdf {
        online()
        preloginOverride?.let { return it }
        return accounts[username]?.kdf ?: VaultKdf(salt = ByteArray(16) { username.hashCode().toByte() }.toBase64(), opslimit = 3, memlimit = 64L shl 20)
    }

    override suspend fun register(request: VaultRegisterRequest): VaultSession {
        online()
        if (!registrationOpen) outcome(classifyVaultHttp(403, "registration_closed"))
        if (request.username in accounts) outcome(classifyVaultHttp(409, "username_taken"))
        val account = Account("acc-${nextId++}", request.username, request.kdf, request.authHash, request.keyring)
        accounts[request.username] = account
        return issueKey(account, request.deviceLabel)
    }

    override suspend fun login(request: VaultLoginRequest): VaultSession {
        online()
        val account = accounts[request.username]
        if (account == null || account.authHash != request.authHash) outcome(classifyVaultHttp(401, "invalid_credentials", isLogin = true))
        val code = account.totpCode
        if (code != null) {
            if (request.totpCode == null && request.recoveryCode == null) outcome(classifyVaultHttp(401, "two_factor_required", isLogin = true))
            if (request.totpCode != code) outcome(classifyVaultHttp(401, "invalid_two_factor", isLogin = true))
        }
        return issueKey(account, request.deviceLabel)
    }

    override suspend fun logout(apiKey: String) {
        owner(apiKey)
        keys.remove(apiKey)
        logouts += apiKey
    }

    override suspend fun deleteAccount(apiKey: String, authHash: String) {
        val account = owner(apiKey)
        if (account.authHash != authHash) outcome(classifyVaultHttp(401, "invalid_credentials"))
        accounts.remove(account.username)
        keys.entries.removeAll { it.value == account.id }
    }

    /** How many upcoming resets find the keyring changed by another device first (a stale base_version). */
    var keyringChangesBeforeReset = 0
    val resetRequests = mutableListOf<VaultResetPassphraseRequest>()

    override suspend fun keyring(apiKey: String): VaultKeyring {
        val account = owner(apiKey)
        return VaultKeyring(account.keyring, account.keyringVersion)
    }

    override suspend fun resetPassphrase(apiKey: String, request: VaultResetPassphraseRequest): VaultPassphraseChanged {
        val account = owner(apiKey)
        resetRequests += request
        val code = account.totpCode
        if (code != null) {
            if (request.totpCode == null && request.recoveryCode == null) outcome(classifyVaultHttp(401, "two_factor_required"))
            if (request.totpCode != code) outcome(classifyVaultHttp(401, "invalid_two_factor"))
        }
        if (keyringChangesBeforeReset > 0) {
            keyringChangesBeforeReset -= 1
            account.keyringVersion += 1
        }
        if (request.baseVersion != account.keyringVersion) outcome(classifyVaultHttp(409, "keyring_conflict"))
        account.authHash = request.newAuthHash
        account.kdf = request.kdf
        account.keyring = request.keyring
        account.keyringVersion += 1
        val others = keys.filter { it.value == account.id && it.key != apiKey }.keys
        others.forEach(keys::remove)
        return VaultPassphraseChanged(account.keyringVersion, others.size)
    }

    /** Drop tokens issued: token -> (account id, request). */
    val drops = mutableMapOf<String, Pair<String, VaultDropRequest>>()

    override suspend fun createDrop(apiKey: String, request: VaultDropRequest): VaultDropToken {
        val account = owner(apiKey)
        if (account.records.containsKey(request.recordId)) outcome(classifyVaultHttp(409, "record_exists"))
        val token = "pnv_drop_${nextId++}"
        drops[token] = account.id to request
        return VaultDropToken("drop-$nextId", token, "2099-01-01T00:00:00Z")
    }

    /** `PUT /v1/drop` as the worker does it: [plaintext] sealed to [inboxPublicKey] with a drop token. */
    fun depositAsDropHolder(token: String, inboxPublicKey: ByteArray, plaintext: String) {
        val (accountId, request) = drops.getValue(token)
        val account = accounts.values.first { it.id == accountId }
        val revision = (account.records[request.recordId]?.revision ?: 0) + 1
        account.seq += 1
        account.records[request.recordId] = StoredRecord(
            request.recordId, request.type, revision, request.keyId,
            testCrypto.seal(plaintext.toByteArray(), inboxPublicKey), false, account.seq,
        )
    }

    override suspend fun sync(apiKey: String, since: Long): VaultSyncPage {
        val account = owner(apiKey)
        val rows = account.records.values.filter { it.seq > since }.sortedBy { it.seq }
        val page = rows.take(pageSize)
        return VaultSyncPage(
            records = page.map { VaultRecord(it.id, it.type, null, it.revision, it.keyId, it.ciphertext, it.deleted, it.seq, it.updatedAt) },
            cursor = page.lastOrNull()?.seq ?: since,
            hasMore = rows.size > pageSize,
        )
    }

    override suspend fun putRecord(apiKey: String, id: String, write: VaultRecordWrite) {
        val account = owner(apiKey)
        require(VaultProtocol.isValidRecordId(id)) { "422" }
        beforeWrite?.invoke(id)
        val current = account.records[id]?.revision ?: 0
        if (write.revision != current + 1) outcome(classifyVaultHttp(409, "revision_conflict"))
        account.seq += 1
        putCount += 1
        account.records[id] = StoredRecord(id, write.type, write.revision, write.keyId, write.ciphertext, false, account.seq)
    }

    override suspend fun deleteRecord(apiKey: String, id: String, revision: Int) {
        val account = owner(apiKey)
        beforeWrite?.invoke(id)
        val record = account.records[id] ?: outcome(VaultHttpOutcome.Other(404))
        if (revision != record.revision + 1) outcome(classifyVaultHttp(409, "revision_conflict"))
        account.seq += 1
        account.records[id] = record.copy(revision = revision, ciphertext = "", deleted = true, seq = account.seq)
    }

    override suspend fun listDevices(apiKey: String): List<VaultDevice> {
        val account = owner(apiKey)
        return devices.values.filter { it.accountId == account.id }.mapIndexed { i, d ->
            VaultDevice(d.id, "owner", d.label, "2026-11-30T10:0$i:00.123456Z", d.revokedAt)
        }
    }

    override suspend fun revokeDevice(apiKey: String, id: String) {
        val account = owner(apiKey)
        val device = devices[id]?.takeIf { it.accountId == account.id } ?: outcome(VaultHttpOutcome.Other(404))
        device.revokedAt = device.revokedAt ?: "2026-11-30T12:00:00+00:00"
        keys.remove(device.apiKey)
    }

    override suspend fun twoFactorStatus(apiKey: String): VaultTwoFactorStatus {
        val account = owner(apiKey)
        return VaultTwoFactorStatus(enabled = account.totpCode != null, recoveryCodesLeft = account.recoveryCodes.size)
    }

    override suspend fun setUpTwoFactor(apiKey: String, authHash: String): VaultTwoFactorSetup {
        val account = owner(apiKey)
        if (account.authHash != authHash) outcome(classifyVaultHttp(401, "invalid_credentials"))
        if (account.totpCode != null) outcome(classifyVaultHttp(409, "two_factor_enabled"))
        account.pendingSecret = TOTP_SECRET
        return VaultTwoFactorSetup(TOTP_SECRET, "otpauth://totp/Pocket%20Nutrition:${account.username}?secret=$TOTP_SECRET&issuer=Pocket%20Nutrition")
    }

    override suspend fun enableTwoFactor(apiKey: String, code: String): VaultRecoveryCodes {
        val account = owner(apiKey)
        if (account.totpCode != null) outcome(classifyVaultHttp(409, "two_factor_enabled"))
        if (account.pendingSecret == null) outcome(classifyVaultHttp(409, "no_pending_setup"))
        if (code != TOTP_CODE) outcome(classifyVaultHttp(400, "invalid_code"))
        account.totpCode = TOTP_CODE
        account.pendingSecret = null
        account.recoveryCodes.clear()
        account.recoveryCodes += listOf("aaaa-bbbb-cccc", "dddd-eeee-ffff", "gggg-hhhh-iiii")
        return VaultRecoveryCodes(account.recoveryCodes.toList())
    }

    override suspend fun disableTwoFactor(apiKey: String, authHash: String, code: String) {
        val account = owner(apiKey)
        if (account.totpCode == null) outcome(classifyVaultHttp(409, "two_factor_disabled"))
        if (account.authHash != authHash) outcome(classifyVaultHttp(401, "invalid_credentials"))
        // Recovery codes arrive without their dashes, as the server normalises them.
        val recovery = account.recoveryCodes.firstOrNull { it.replace("-", "") == code }
        if (code != account.totpCode && recovery == null) outcome(classifyVaultHttp(401, "invalid_two_factor"))
        recovery?.let { account.recoveryCodes.remove(it) }
        account.totpCode = null
        account.recoveryCodes.clear()
    }

    /** Writes a record as another device of [accountId] would, encrypting [plaintext] under [userKey]. */
    fun writeAsOtherDevice(accountId: String, userKey: ByteArray, id: String, type: String, plaintext: String) {
        val account = accounts.values.first { it.id == accountId }
        val revision = (account.records[id]?.revision ?: 0) + 1
        val aad = vaultRecordAad(account.id, id, type, null, revision, VaultProtocol.USER_KEY_ID)
        val ciphertext = testCrypto.encrypt(plaintext.toByteArray(), userKey, aad)
        account.seq += 1
        account.records[id] = StoredRecord(id, type, revision, VaultProtocol.USER_KEY_ID, ciphertext, false, account.seq)
    }

    /**
     * A `capture` record as the worker leaves it ([keyId] inbox) or as a phone re-saves it ([keyId] user). The
     * ciphertext is a placeholder: the cleanup never opens one.
     */
    fun writeCapture(accountId: String, id: String, keyId: String, updatedAt: String? = null) {
        val account = accounts.values.first { it.id == accountId }
        val revision = (account.records[id]?.revision ?: 0) + 1
        account.seq += 1
        account.records[id] = StoredRecord(id, VaultProtocol.CAPTURE_RECORD_TYPE, revision, keyId, "c2VhbGVk", false, account.seq, updatedAt)
    }

    fun deleteAsOtherDevice(accountId: String, id: String) {
        val account = accounts.values.first { it.id == accountId }
        val record = account.records.getValue(id)
        account.seq += 1
        account.records[id] = record.copy(revision = record.revision + 1, ciphertext = "", deleted = true, seq = account.seq)
    }

    /** Opens a stored record with [userKey], checking its AAD the way a client must. */
    fun plaintextOf(accountId: String, userKey: ByteArray, id: String): String? {
        val account = accounts.values.first { it.id == accountId }
        val record = account.records[id]?.takeIf { !it.deleted } ?: return null
        val aad = vaultRecordAad(account.id, id, record.type, null, record.revision, record.keyId)
        return testCrypto.decrypt(record.ciphertext, userKey, aad).decodeToString()
    }
}

/** A [SecretStore] in memory, standing in for the Keystore-backed one. */
class MemorySecretStore(var failWrites: Boolean = false) : SecretStore {
    var value: String? = null
    override fun read(): String? = value
    override fun write(value: String): Boolean {
        if (failWrites) return false
        this.value = value
        return true
    }
    override fun clear() {
        value = null
    }
}

/** The fake's authenticator: one secret, one code that is always "current". */
const val TOTP_SECRET = "JBSWY3DPEHPK3PXPJBSWY3DPEHPK3PXP"
const val TOTP_CODE = "123456"
