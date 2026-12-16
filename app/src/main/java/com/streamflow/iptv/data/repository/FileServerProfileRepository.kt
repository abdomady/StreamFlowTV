package com.streamflow.iptv.data.repository

import android.content.Context
import androidx.core.util.AtomicFile
import com.streamflow.iptv.data.security.AndroidKeystoreCredentialCipher
import com.streamflow.iptv.data.security.NoOpProfileCredentialCipher
import com.streamflow.iptv.data.security.ProfileCredentialCipher
import com.streamflow.iptv.domain.model.RemoteConfig
import com.streamflow.iptv.domain.model.ServerProfile
import com.streamflow.iptv.domain.repository.ServerProfileRepository
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FileServerProfileRepository(
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val profileFile: File,
    private val credentialCipher: ProfileCredentialCipher = NoOpProfileCredentialCipher,
) : ServerProfileRepository {

    constructor(
        context: Context,
        json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ) : this(
        json = json,
        ioDispatcher = ioDispatcher,
        profileFile = File(context.applicationContext.filesDir, FILE_NAME),
        credentialCipher = AndroidKeystoreCredentialCipher(),
    )

    override suspend fun loadActiveProfile(): ServerProfile? = withContext(ioDispatcher) {
        val atomicBackup = File(profileFile.path + ".bak")
        if (!profileFile.exists() && !atomicBackup.exists()) return@withContext null
        val decoded = try {
            val raw = AtomicFile(profileFile).openRead().use { input ->
                input.readBytes().toString(StandardCharsets.UTF_8)
            }
            if (raw.isBlank()) null else json.decodeFromString(StoredProfile.serializer(), raw).toDomain()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            null
        }
        if (decoded == null) quarantineUnreadableProfile()
        decoded
    }

    override suspend fun saveActiveProfile(profile: ServerProfile) = withContext(ioDispatcher) {
        val normalized = profile.normalized() ?: error("Invalid server profile")
        val stored = normalized.toStored() ?: error("Credential encryption unavailable; profile was not saved")
        val parent = profileFile.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists()) {
            error("Unable to create profile directory")
        }
        val payload = json.encodeToString(StoredProfile.serializer(), stored)
        val atomicFile = AtomicFile(profileFile)
        var output: FileOutputStream? = null
        try {
            output = atomicFile.startWrite()
            output.write(payload.toByteArray(StandardCharsets.UTF_8))
            output.flush()
            output.fd.sync()
            atomicFile.finishWrite(output)
            output = null
        } catch (t: Throwable) {
            output?.let { atomicFile.failWrite(it) }
            throw t
        }
    }

    /**
     * Bad bytes must not wedge restore forever. Move the unreadable file aside (replacing an older
     * quarantine); only delete it if the rename itself fails, so recovery is never stuck on bad bytes.
     */
    private fun quarantineUnreadableProfile() {
        val quarantine = File(profileFile.parentFile, "$FILE_NAME.corrupt")
        runCatching {
            if (quarantine.exists() && !quarantine.delete()) return@runCatching
            if (profileFile.exists() && !profileFile.renameTo(quarantine)) profileFile.delete()
            File(profileFile.path + ".bak").delete()
            File(profileFile.path + ".tmp").delete()
        }
    }

    override suspend fun clearActiveProfile() = withContext(ioDispatcher) {
        if (profileFile.exists()) profileFile.delete()
        File(profileFile.path + ".bak").delete()
        val tmp = File(profileFile.parentFile, "$FILE_NAME.tmp")
        if (tmp.exists()) tmp.delete()
        val quarantine = File(profileFile.parentFile, "$FILE_NAME.corrupt")
        if (quarantine.exists()) quarantine.delete()
    }

    @Serializable
    private data class StoredProfile(
        val playlistName: String = "",
        val host: String = "",
        val username: String = "",
        val password: String = "",
        val allowedFormats: List<String> = emptyList(),
        val lastUsedEpochMs: Long = 0L,
    )

    private fun StoredProfile.toDomain(): ServerProfile? {
        val decryptedPassword = credentialCipher.decrypt(password) ?: return null
        return ServerProfile(
            playlistName = playlistName,
            host = host,
            username = username,
            password = decryptedPassword,
            allowedFormats = allowedFormats,
            lastUsedEpochMs = lastUsedEpochMs,
        ).normalized()
    }

    private fun ServerProfile.toStored(): StoredProfile? {
        val encrypted = credentialCipher.encrypt(password) ?: return null
        return StoredProfile(
            playlistName = playlistName,
            host = host,
            username = username,
            password = encrypted,
            allowedFormats = allowedFormats,
            lastUsedEpochMs = lastUsedEpochMs,
        )
    }

    private companion object {
        const val FILE_NAME: String = "server_profile.json"
    }
}

private fun ServerProfile.normalized(): ServerProfile? {
    val safeHost = RemoteConfig.normalizeHostUrl(host) ?: return null
    val safeUser = username.trim()
    val safePass = password.trim()
    if (safeUser.isBlank() || safePass.isBlank()) return null
    return copy(
        playlistName = playlistName.trim(),
        host = safeHost,
        username = safeUser,
        password = safePass,
        allowedFormats = allowedFormats.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
    )
}
