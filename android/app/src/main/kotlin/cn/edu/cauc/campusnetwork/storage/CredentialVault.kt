package cn.edu.cauc.campusnetwork.storage

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cn.edu.cauc.campusnetwork.core.AccountProfile
import cn.edu.cauc.campusnetwork.core.CachedCampusQuota
import cn.edu.cauc.campusnetwork.core.CampusQuota
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.vaultDataStore by preferencesDataStore(name = "cauc_campus_vault")

class CredentialVault(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val profilesFlow: Flow<List<AccountProfile>> = context.vaultDataStore.data.map { prefs ->
        val encrypted = prefs[KEY_ENCRYPTED_PROFILES] ?: return@map emptyList()
        decodeProfiles(encrypted)
    }

    val cachedQuotaFlow: Flow<CachedCampusQuota?> = context.vaultDataStore.data.map { prefs ->
        val raw = prefs[KEY_CACHED_QUOTA] ?: return@map null
        val decoded = runCatching { json.decodeFromString<CachedCampusQuota>(raw) }.getOrNull()
            ?: return@map null
        val ageMillis = System.currentTimeMillis() - decoded.updatedAtEpochMillis
        if (ageMillis in 0..SEVEN_DAYS_MILLIS) decoded else null
    }

    suspend fun getProfilesSnapshot(): List<AccountProfile> = profilesFlow.first()

    suspend fun getDefaultProfile(): AccountProfile? {
        val list = getProfilesSnapshot()
        return list.firstOrNull { it.isDefault } ?: list.firstOrNull()
    }

    suspend fun saveProfile(profile: AccountProfile) {
        val sanitized = profile.copy(
            label = profile.label.trim().ifEmpty { "校园网账号" },
            username = profile.username.trim(),
            portalUrl = profile.normalizedPortalUrl(),
        )
        updateProfiles { current ->
            val exists = current.any { it.id == sanitized.id }
            val shouldBeDefault = sanitized.isDefault || current.isEmpty() ||
                (exists && current.firstOrNull { it.id == sanitized.id }?.isDefault == true)
            val normalizedTarget = sanitized.copy(isDefault = shouldBeDefault)

            val updated = if (exists) {
                current.map { item ->
                    when {
                        item.id == normalizedTarget.id -> normalizedTarget
                        shouldBeDefault -> item.copy(isDefault = false)
                        else -> item
                    }
                }
            } else {
                val base = if (shouldBeDefault) current.map { it.copy(isDefault = false) } else current
                base + normalizedTarget
            }
            ensureSingleDefault(updated)
        }
    }

    suspend fun deleteProfile(profileId: String) {
        updateProfiles { current ->
            ensureSingleDefault(current.filterNot { it.id == profileId })
        }
    }

    suspend fun setDefault(profileId: String) {
        updateProfiles { current ->
            ensureSingleDefault(current.map { it.copy(isDefault = it.id == profileId) })
        }
    }

    suspend fun saveCachedQuota(quota: CampusQuota) {
        val cached = CachedCampusQuota(
            quota = quota,
            updatedAtEpochMillis = System.currentTimeMillis(),
        )
        val encoded = json.encodeToString(cached)
        context.vaultDataStore.edit { prefs ->
            prefs[KEY_CACHED_QUOTA] = encoded
        }
    }

    suspend fun clearCachedQuota() {
        context.vaultDataStore.edit { prefs ->
            prefs.remove(KEY_CACHED_QUOTA)
        }
    }

    private suspend fun updateProfiles(transform: (List<AccountProfile>) -> List<AccountProfile>) {
        context.vaultDataStore.edit { prefs ->
            val current = prefs[KEY_ENCRYPTED_PROFILES]?.let(::decodeProfiles).orEmpty()
            val next = transform(current)
            val plainJson = json.encodeToString(next)
            prefs[KEY_ENCRYPTED_PROFILES] = encryptString(plainJson)
        }
    }

    private fun ensureSingleDefault(profiles: List<AccountProfile>): List<AccountProfile> {
        if (profiles.isEmpty()) return emptyList()
        val firstDefaultIdx = profiles.indexOfFirst { it.isDefault }
        val activeIdx = if (firstDefaultIdx >= 0) firstDefaultIdx else 0
        return profiles.mapIndexed { index, profile ->
            profile.copy(isDefault = index == activeIdx)
        }
    }

    private fun decodeProfiles(payload: String): List<AccountProfile> {
        val plain = decryptString(payload) ?: return emptyList()
        return runCatching { json.decodeFromString<List<AccountProfile>>(plain) }.getOrDefault(emptyList())
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptString(plainText: String): String {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherText.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptString(encoded: String): String? = runCatching {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        if (combined.size <= GCM_IV_LENGTH) return@runCatching null
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val cipherText = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(128, iv))
        cipher.doFinal(cipherText).decodeToString()
    }.getOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "cauc_campus_network_vault_aes256"
        const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val SEVEN_DAYS_MILLIS = 7L * 24L * 3600L * 1000L

        val KEY_ENCRYPTED_PROFILES = stringPreferencesKey("encrypted_profiles")
        val KEY_CACHED_QUOTA = stringPreferencesKey("cached_quota")
    }
}
