package dev.hub.app.github

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * The only network code in Hub: GitHub releases and the store JSON file.
 * Every failure is translated into a [HubException] with a message that can go straight into
 * the UI, so callers never have to interpret HTTP status codes.
 */
class GitHubClient(private val tokenProvider: suspend () -> String) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun latestRelease(repo: RepoRef): GitHubRelease = withContext(Dispatchers.IO) {
        val request = request("https://api.github.com/repos/${repo.owner}/${repo.repo}/releases/latest").build()
        execute(request, repo) { body ->
            try {
                json.decodeFromString(GitHubRelease.serializer(), body)
            } catch (e: Exception) {
                throw HubException("GitHub returned a release Hub could not read.", e)
            }
        }
    }

    /** Downloads a release asset. [maxBytes] guards against a repository shipping something huge. */
    suspend fun download(
        url: String,
        destination: File,
        maxBytes: Long = MAX_PLUGIN_BYTES,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val request = request(url).header("Accept", "application/octet-stream").build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw httpError(response, null)
                val body = response.body
                val total = body.contentLength()
                if (total > maxBytes) {
                    throw HubException("That download is too large (${total / 1_048_576} MB). Hub limits plugins to ${maxBytes / 1_048_576} MB.")
                }
                destination.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    destination.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            if (downloaded > maxBytes) {
                                destination.delete()
                                throw HubException("That download is larger than Hub's ${maxBytes / 1_048_576} MB limit for plugins.")
                            }
                            output.write(buffer, 0, read)
                            onProgress(downloaded, if (total > 0) total else -1L)
                        }
                    }
                }
                destination
            }
        } catch (e: HubException) {
            destination.delete()
            throw e
        } catch (e: IOException) {
            destination.delete()
            throw HubException("Could not download the plugin. Check your internet connection and try again.", e)
        }
    }

    /** Reads a small text file over HTTPS, used for `manifest.json` and the store index. */
    suspend fun fetchText(url: String, maxBytes: Long = MAX_TEXT_BYTES): String = withContext(Dispatchers.IO) {
        val request = request(url).build()
        execute(request, null) { body ->
            if (body.toByteArray().size > maxBytes) {
                throw HubException("That file is larger than Hub expects.")
            }
            body
        }
    }

    private fun request(url: String): Request.Builder {
        return Request.Builder()
            .url(url)
            .header("User-Agent", "Hub-Android")
            .header("X-GitHub-Api-Version", "2022-11-28")
    }

    private fun applyToken(builder: Request.Builder, token: String): Request.Builder =
        if (token.isBlank()) builder else builder.header("Authorization", "Bearer $token")

    private suspend fun <T> execute(
        base: Request,
        repo: RepoRef?,
        parse: (String) -> T,
    ): T {
        val token = try {
            tokenProvider()
        } catch (_: Exception) {
            ""
        }
        val request = applyToken(base.newBuilder(), token).build()
        val text: String = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw httpError(response, repo)
                response.body.string()
            }
        } catch (e: HubException) {
            throw e
        } catch (e: IOException) {
            throw HubException("No internet connection. Connect to a network and try again.", e)
        }
        return parse(text)
    }

    private fun httpError(response: Response, repo: RepoRef?): HubException {
        val target = repo?.slug ?: "that file"
        val rateLimited = response.header("X-RateLimit-Remaining") == "0"
        return when {
            response.code == 404 && repo != null -> HubException(
                "No releases found for $target.\n\n" +
                    "The repository must have a published release that contains a manifest.json and an .apk file.",
            )
            response.code == 404 -> HubException("That file is not available (HTTP 404).")
            response.code == 403 && rateLimited -> HubException(
                "GitHub's rate limit was reached. Add a GitHub token in Settings → Network to raise the limit, or try again in an hour.",
            )
            response.code == 403 -> HubException("GitHub refused the request (HTTP 403). The repository may be private.")
            response.code == 401 -> HubException("GitHub rejected the token in Settings → Network.")
            response.code == 410 -> HubException("That release asset is no longer downloadable (HTTP 410). Publish a new release.")
            response.code >= 500 -> HubException("GitHub is having trouble right now (HTTP ${response.code}). Try again later.")
            else -> HubException("GitHub returned HTTP ${response.code} for $target.")
        }
    }

    companion object {
        const val MAX_PLUGIN_BYTES = 40L * 1024 * 1024
        const val MAX_TEXT_BYTES = 512L * 1024
    }
}
