package com.streamflow.iptv.data.remote

import android.content.Context
import com.streamflow.iptv.domain.model.RemoteConfig
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

interface RemoteConfigDataSource : com.streamflow.iptv.domain.repository.RemoteConfigDataSource

class RemoteConfigRepository(
    context: Context,
    private val okHttpClient: OkHttpClient = NetworkClientProvider.provideOkHttpClient(),
    private val json: Json = NetworkClientProvider.provideLenientJson(),
    private val remoteConfigUrl: String = RemoteConfig.REMOTE_CONFIG_URL_PLACEHOLDER,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RemoteConfigDataSource {

    private val appContext = context.applicationContext
    private val cacheFile: File = File(appContext.filesDir, CACHE_FILE_NAME)

    @Volatile
    private var cachedConfig: RemoteConfig? = null

    override suspend fun getActiveConfig(forceRefresh: Boolean): RemoteConfig = withContext(ioDispatcher) {
        val inMemory = cachedConfig
        if (!forceRefresh && inMemory != null) {
            return@withContext inMemory
        }

        val diskConfig = readCachedConfig()
        if (!forceRefresh && diskConfig != null) {
            cachedConfig = diskConfig
            return@withContext diskConfig
        }

        val remoteConfig = fetchRemoteConfig()
        if (remoteConfig != null) {
            val normalized = remoteConfig.normalized()
            writeCachedConfig(normalized)
            cachedConfig = normalized
            return@withContext normalized
        }

        val fallback = diskConfig ?: RemoteConfig.fallback()
        cachedConfig = fallback
        fallback
    }

    private fun fetchRemoteConfig(): RemoteConfig? {
        val url = remoteConfigUrl.trim()
        if (url.isBlank() || url == RemoteConfig.REMOTE_CONFIG_URL_PLACEHOLDER) {
            return null
        }
        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()
        return try {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isBlank()) return null
                json.decodeFromString<RemoteConfig>(body).normalized()
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readCachedConfig(): RemoteConfig? {
        if (!cacheFile.exists()) return null
        return try {
            val raw = cacheFile.readText()
            if (raw.isBlank()) return null
            json.decodeFromString<RemoteConfig>(raw).normalized()
        } catch (_: Exception) {
            null
        }
    }

    private fun writeCachedConfig(config: RemoteConfig) {
        try {
            val parent = cacheFile.parentFile
            if (parent != null && !parent.exists()) {
                parent.mkdirs()
            }
            cacheFile.writeText(json.encodeToString(RemoteConfig.serializer(), config))
        } catch (_: Exception) {
            // Cache write failure is non-fatal; remote/default fallback remains available.
        }
    }

    companion object {
        private const val CACHE_FILE_NAME: String = "remote_config.json"
    }
}
