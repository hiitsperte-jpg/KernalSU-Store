package com.example.data.remote

import com.example.data.model.ParsedRepositoryManifest
import com.example.data.security.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed interface FetchManifestResult {
    data class Success(
        val manifest: ParsedRepositoryManifest,
        val httpStatus: Int,
        val finalUrl: String
    ) : FetchManifestResult

    data class Error(
        val message: String,
        val httpStatus: Int? = null
    ) : FetchManifestResult
}

/**
 * Fetches GitHub raw and custom HTTPS JSON repository manifests directly from Android.
 * Never fakes success on failure and strictly caps manifest size to protect memory.
 */
class RepositoryFetcher(private val httpClient: OkHttpClient) {
    private companion object {
        const val MAX_MANIFEST_BYTES = 10L * 1024L * 1024L // 10 MB safety ceiling
    }

    suspend fun fetch(url: String, requireHttps: Boolean = true): FetchManifestResult =
        withContext(Dispatchers.IO) {
            val validation = SecurityUtils.validateAndNormalizeUrl(url, requireHttps = requireHttps)
            if (!validation.isValid || validation.normalizedUrl == null) {
                return@withContext FetchManifestResult.Error(
                    validation.error ?: "Invalid repository URL."
                )
            }

            val request = Request.Builder()
                .url(validation.normalizedUrl)
                .header("Accept", "application/json, text/plain;q=0.8")
                .header("User-Agent", "KSU-Store-Android/1.0")
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val status = response.code
                    val finalUrl = response.request.url.toString()

                    // Reject redirects to non-HTTPS when HTTPS is required
                    val redirectValidation = SecurityUtils.validateAndNormalizeUrl(finalUrl, requireHttps)
                    if (!redirectValidation.isValid) {
                        return@withContext FetchManifestResult.Error(
                            "Redirect blocked for security: ${redirectValidation.error}",
                            httpStatus = status
                        )
                    }

                    if (!response.isSuccessful) {
                        val message = when (status) {
                            401, 403 -> "Access denied (HTTP $status). Ensure the repository is public."
                            404 -> "Repository manifest not found (HTTP 404). Check the URL path."
                            429 -> {
                                val retryAfter = response.header("Retry-After")
                                if (!retryAfter.isNullOrBlank()) {
                                    "Rate limit reached (HTTP 429). Retry after $retryAfter seconds."
                                } else {
                                    "Rate limit reached (HTTP 429). Wait and try refreshing again."
                                }
                            }
                            in 500..599 -> "Remote host error (HTTP $status). Try again later."
                            else -> "Request failed with HTTP $status (${response.message})."
                        }
                        return@withContext FetchManifestResult.Error(message, httpStatus = status)
                    }

                    val body = response.body
                        ?: return@withContext FetchManifestResult.Error("Server returned an empty response.", status)

                    val contentLength = body.contentLength()
                    if (contentLength > MAX_MANIFEST_BYTES) {
                        return@withContext FetchManifestResult.Error(
                            "Manifest exceeds maximum allowed size (${SecurityUtils.formatBytes(MAX_MANIFEST_BYTES)}).",
                            httpStatus = status
                        )
                    }

                    val text = body.source().use { source ->
                        val buffer = okio.Buffer()
                        var total = 0L
                        while (true) {
                            val read = source.read(buffer, 16_384L)
                            if (read == -1L) break
                            total += read
                            if (total > MAX_MANIFEST_BYTES) {
                                return@withContext FetchManifestResult.Error(
                                    "Manifest stream exceeded maximum allowed size.",
                                    httpStatus = status
                                )
                            }
                        }
                        buffer.readUtf8()
                    }

                    when (val parsed = RepositoryParser.parse(text, requireHttps = requireHttps, sourceUrl = finalUrl)) {
                        is ParseResult.Success -> FetchManifestResult.Success(
                            manifest = parsed.manifest,
                            httpStatus = status,
                            finalUrl = finalUrl
                        )
                        is ParseResult.Error -> FetchManifestResult.Error(
                            message = parsed.message,
                            httpStatus = status
                        )
                    }
                }
            } catch (_: UnknownHostException) {
                FetchManifestResult.Error("Unable to resolve host. Check your internet connection or repository URL.")
            } catch (_: SocketTimeoutException) {
                FetchManifestResult.Error("Connection timed out while fetching repository manifest.")
            } catch (e: SSLException) {
                FetchManifestResult.Error("TLS/SSL verification failed: ${e.message ?: "untrusted certificate"}")
            } catch (e: IOException) {
                FetchManifestResult.Error("Network error: ${e.message ?: "could not reach repository"}")
            } catch (e: Exception) {
                FetchManifestResult.Error("Unexpected error: ${e.message ?: "failed to load repository"}")
            }
        }
}
