package com.streamflow.iptv.data.repository

import com.streamflow.iptv.data.security.ProfileCredentialCipher
import com.streamflow.iptv.domain.model.ServerProfile
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FileServerProfileRepositoryTest {
    @Test
    fun saveLoadAndClearRoundTrip() = runBlocking {
        val dir = createTempDirectory().toFile()
        val repo = FileServerProfileRepository(profileFile = File(dir, "server_profile.json"))
        val profile = ServerProfile(
            playlistName = "Home",
            host = "http://panel.example.com:8080",
            username = "u1",
            password = "p1",
            allowedFormats = listOf("m3u8", "ts"),
            lastUsedEpochMs = 123L,
        )

        repo.saveActiveProfile(profile)
        assertEquals(profile, repo.loadActiveProfile())

        repo.clearActiveProfile()
        assertNull(repo.loadActiveProfile())
    }

    @Test
    fun loadReturnsNullForMalformedOrMissingFile() = runBlocking {
        val dir = createTempDirectory().toFile()
        val repo = FileServerProfileRepository(profileFile = File(dir, "server_profile.json"))
        assertNull(repo.loadActiveProfile())

        File(dir, "server_profile.json").writeText("{not-json")
        assertNull(repo.loadActiveProfile())
    }

    @Test
    fun saveEncryptsPasswordAndLoadDecryptsIt() = runBlocking {
        val dir = createTempDirectory().toFile()
        val cipher = object : ProfileCredentialCipher {
            override fun encrypt(plain: String): String = "enc:$plain"
            override fun decrypt(value: String): String? = value.removePrefix("enc:")
        }
        val repo = FileServerProfileRepository(profileFile = File(dir, "server_profile.json"), credentialCipher = cipher)
        val profile = ServerProfile("Home", "http://panel.example.com:8080", "u1", "secret-pass", lastUsedEpochMs = 1L)

        repo.saveActiveProfile(profile)
        val raw = File(dir, "server_profile.json").readText()
        assertTrue(raw.contains("\"password\":\"enc:secret-pass\""))
        assertFalse(raw.contains("\"password\":\"secret-pass\""))
        assertEquals("secret-pass", repo.loadActiveProfile()?.password)
    }

    @Test
    fun loadReturnsNullWhenCipherCannotDecryptStoredPassword() = runBlocking {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "server_profile.json")
        file.writeText(
            """{"playlistName":"Home","host":"http://panel.example.com:8080","username":"u1","password":"enc:secret","allowedFormats":[],"lastUsedEpochMs":1}"""
        )
        val cipher = object : ProfileCredentialCipher {
            override fun encrypt(plain: String): String = "enc:$plain"
            override fun decrypt(value: String): String? = null
        }
        val repo = FileServerProfileRepository(profileFile = file, credentialCipher = cipher)
        assertNull(repo.loadActiveProfile())
    }

    @Test
    fun loadSupportsLegacyPlaintextPassword() = runBlocking {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "server_profile.json")
        file.writeText(
            """{"playlistName":"Legacy","host":"http://panel.example.com:8080","username":"u1","password":"plain-pass","allowedFormats":["m3u8"],"lastUsedEpochMs":5}"""
        )
        val repo = FileServerProfileRepository(
            profileFile = file,
            credentialCipher = object : ProfileCredentialCipher {
                override fun encrypt(plain: String): String = "enc:$plain"
                override fun decrypt(value: String): String? = if (value.startsWith("enc:")) value.removePrefix("enc:") else value
            },
        )
        val loaded = repo.loadActiveProfile()
        assertEquals("plain-pass", loaded?.password)
        assertEquals("Legacy", loaded?.playlistName)
    }

    @Test
    fun loadQuarantinesUnreadableBytesAndCanRecoverAfterResave() = runBlocking {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "server_profile.json")
        val quarantine = File(dir, "server_profile.json.corrupt")
        val repo = FileServerProfileRepository(profileFile = file)

        file.writeText("{not-json")
        assertNull(repo.loadActiveProfile())
        assertFalse(file.exists())
        assertTrue(quarantine.exists())
        assertEquals("{not-json", quarantine.readText())

        // A fresh save must load normally; the old quarantine must not block recovery.
        repo.saveActiveProfile(ServerProfile("Home", "http://panel.example.com:8080", "u", "p"))
        assertEquals("Home", repo.loadActiveProfile()?.playlistName)

        // A second bad file replaces the previous quarantine instead of accumulating files.
        file.writeText("garbage-again")
        assertNull(repo.loadActiveProfile())
        assertEquals("garbage-again", quarantine.readText())

        // Explicit clear removes every profile artifact, including the quarantine slot.
        repo.clearActiveProfile()
        assertFalse(quarantine.exists())
        assertNull(repo.loadActiveProfile())
    }

    @Test
    fun loadQuarantinesProfileWhosePasswordCannotBeDecrypted() = runBlocking {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "server_profile.json")
        val cipher = object : ProfileCredentialCipher {
            override fun encrypt(plain: String): String? = "enc:$plain"
            override fun decrypt(value: String): String? = null
        }
        val repo = FileServerProfileRepository(profileFile = file, credentialCipher = cipher)
        file.writeText(
            """{"playlistName":"Home","host":"http://panel.example.com:8080","username":"u","password":"enc:old-key","allowedFormats":[],"lastUsedEpochMs":1}""",
        )

        assertNull(repo.loadActiveProfile())
        assertFalse(file.exists())
        assertTrue(File(dir, "server_profile.json.corrupt").exists())
    }

    @Test
    fun saveFailsClosedWhenEncryptionIsUnavailable() {
        val dir = createTempDirectory().toFile()
        val file = File(dir, "server_profile.json")
        val cipher = object : ProfileCredentialCipher {
            override fun encrypt(plain: String): String? = null
            override fun decrypt(value: String): String? = value
        }
        val repo = FileServerProfileRepository(profileFile = file, credentialCipher = cipher)
        val profile = ServerProfile("Home", "http://panel.example.com:8080", "u", "super-secret")

        assertThrows(IllegalStateException::class.java) { runBlocking { repo.saveActiveProfile(profile) } }
        assertFalse(file.exists())
        assertFalse(File(dir, "server_profile.json.tmp").exists())
        assertEquals(emptyList<String>(), dir.listFiles()?.map { it.name }.orEmpty())
    }
}
