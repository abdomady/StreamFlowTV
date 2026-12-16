package com.streamflow.iptv.data.remote

import android.util.Log
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Provides shared network primitives for StreamFlowTV.
 *
 * Security note: the trust-all SSL configuration is intentional for IPTV deployments that use
 * self-signed or expired certificates on older Android devices. Host verification is also relaxed
 * to match this compatibility requirement.
 */
object NetworkClientProvider {

    const val DEFAULT_USER_AGENT: String = "IPTVSmartersPro"
    private const val CONNECT_TIMEOUT_SECONDS: Long = 15
    private const val READ_TIMEOUT_SECONDS: Long = 30
    private const val WRITE_TIMEOUT_SECONDS: Long = 15
    private const val TAG: String = "NetworkClient"

    fun provideLenientJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = false
    }

    fun provideOkHttpClient(
        userAgent: String = DEFAULT_USER_AGENT,
        enableBasicLogging: Boolean = true,
    ): OkHttpClient {
        val ssl = createTrustAllSslConfig()
        val builder = OkHttpClient.Builder()
            .sslSocketFactory(ssl.socketFactory, ssl.trustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .addInterceptor(UserAgentInterceptor(userAgent))

        if (enableBasicLogging) {
            builder.addInterceptor(SafeLoggingInterceptor())
        }
        return builder.build()
    }

    internal fun createTrustAllSslConfig(): TrustAllSslConfig {
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        return TrustAllSslConfig(
            socketFactory = sslContext.socketFactory,
            trustManager = trustManager,
        )
    }

    internal data class TrustAllSslConfig(
        val socketFactory: SSLSocketFactory,
        val trustManager: X509TrustManager,
    )
}

private class UserAgentInterceptor(
    private val userAgent: String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
            .newBuilder()
            .header("User-Agent", userAgent)
            .build()
        return chain.proceed(request)
    }
}

private class SafeLoggingInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val sanitizedUrl = sanitizeUrl(request.url.toString())
        val startNs = System.nanoTime()
        return try {
            val response = chain.proceed(request)
            val tookMs = (System.nanoTime() - startNs) / 1_000_000L
            Log.d(
                NetworkClientProviderTagHolder.TAG,
                "${request.method} $sanitizedUrl -> ${response.code} (${tookMs}ms)",
            )
            response
        } catch (t: Throwable) {
            val tookMs = (System.nanoTime() - startNs) / 1_000_000L
            Log.w(
                NetworkClientProviderTagHolder.TAG,
                "${request.method} $sanitizedUrl failed (${tookMs}ms): ${t.javaClass.simpleName}",
            )
            throw t
        }
    }

    private fun sanitizeUrl(raw: String): String {
        return raw
            .replace(Regex("([?&]password=)[^&]*", RegexOption.IGNORE_CASE), "$1***")
            .replace(Regex("([?&]username=)[^&]*", RegexOption.IGNORE_CASE), "$1***")
    }
}

private object NetworkClientProviderTagHolder {
    const val TAG: String = "NetworkClient"
}
