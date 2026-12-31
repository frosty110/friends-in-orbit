package app.orbit.update

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** Where dev builds come from. An interface so [AppUpdater]'s tests need no network. */
interface ReleaseSource {
    /** GitHub's release list, as JSON. Blocking; throws [IOException] when it can't be read. */
    fun releasesJson(): String

    /** Opens a published APK. Blocking; the caller closes it. */
    fun open(url: String): InputStream
}

/**
 * The public Releases page, read without an account. The two requests carry
 * nothing about the person or their data: no id, no token, no version.
 */
class GitHubReleaseSource @Inject constructor() : ReleaseSource {

    override fun releasesJson(): String =
        open(RELEASES_URL).bufferedReader().use { it.readText() }

    override fun open(url: String): InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "Orbit")
        // Never a cached list: the question is what is newest right now.
        connection.useCaches = false
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) throw IOException("HTTP $status")
            return connection.inputStream
        } catch (e: IOException) {
            connection.disconnect()
            throw e
        }
    }

    private companion object {
        const val RELEASES_URL =
            "https://api.github.com/repos/frosty110/friends-in-orbit/releases?per_page=30"
        const val TIMEOUT_MS = 20_000
    }
}
