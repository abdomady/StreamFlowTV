package com.streamflow.iptv.data.security

/**
 * Encrypts/decrypts the stored server-profile password.
 *
 * A null result always means "unavailable or unreadable": callers must fail closed and must never
 * fall back to persisting the plaintext secret.
 */
interface ProfileCredentialCipher {
    fun encrypt(plain: String): String?
    fun decrypt(value: String): String?
}

object NoOpProfileCredentialCipher : ProfileCredentialCipher {
    override fun encrypt(plain: String): String? = plain
    override fun decrypt(value: String): String? = value
}
