package com.example.data

import android.content.Context
import com.example.data.compat.DeviceCompatibilityEngine
import com.example.data.download.ModuleDownloadManager
import com.example.data.local.KsuStoreDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.RepositoryFetcher
import com.example.data.security.SecurityUtils
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Lightweight constructor-injection container keeping dependencies cleanly scoped
 * without adding a heavy DI framework.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val safeDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val addresses = Dns.SYSTEM.lookup(hostname)
            val safe = addresses.filter { SecurityUtils.isSafeResolvedAddress(it) }
            if (safe.isEmpty()) {
                throw IOException("Blocked connection to local, private, or reserved IP address for host: $hostname")
            }
            return safe
        }
    }

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(safeDns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    val database: KsuStoreDatabase by lazy {
        KsuStoreDatabase.getInstance(appContext)
    }

    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val compatibilityEngine: DeviceCompatibilityEngine by lazy {
        DeviceCompatibilityEngine(appContext)
    }

    val downloadManager: ModuleDownloadManager by lazy {
        ModuleDownloadManager(appContext, httpClient, database.downloadDao()).also {
            it.ensureNotificationChannel()
        }
    }

    val repositoryFetcher: RepositoryFetcher by lazy {
        RepositoryFetcher(httpClient)
    }

    val storeRepository: KsuStoreRepository by lazy {
        KsuStoreRepository(
            repositoryDao = database.repositoryDao(),
            moduleDao = database.moduleDao(),
            downloadDao = database.downloadDao(),
            favoriteDao = database.favoriteDao(),
            recentlyViewedDao = database.recentlyViewedDao(),
            trackedInstalledDao = database.trackedInstalledDao(),
            fetcher = repositoryFetcher,
            downloadManager = downloadManager
        )
    }
}
