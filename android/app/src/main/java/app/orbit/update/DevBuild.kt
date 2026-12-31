package app.orbit.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A dev build published on the GitHub Releases page by `release-apk.yml`. */
data class DevBuild(
    /** The run number: the `N` in the `dev-N` tag, and the APK's versionCode. */
    val number: Int,
    val apkUrl: String,
    val sizeBytes: Long,
    /** The signing fingerprint from the release notes, or null when they carry none. */
    val certSha256: String?,
)

private const val TAG_PREFIX = "dev-"
private const val DOWNLOAD_PREFIX = "https://github.com/frosty110/friends-in-orbit/releases/download/"
private val CERT_LINE = Regex("""Signing certificate SHA-256: `([0-9a-fA-F]{64})`""")

@Serializable
private data class ReleaseDto(
    @SerialName("tag_name") val tag: String,
    val draft: Boolean = false,
    val body: String? = null,
    val assets: List<AssetDto> = emptyList(),
)

@Serializable
private data class AssetDto(
    val name: String,
    val size: Long,
    @SerialName("browser_download_url") val url: String,
)

private val feedJson = Json { ignoreUnknownKeys = true }

/**
 * The newest installable dev build in GitHub's release list, or null when it
 * holds none. Newest by build number, not by list order, and only a release
 * that has its APK: a release exists for a moment before its file is attached.
 * Tags other than `dev-N` (the signed store builds) are skipped, since they are
 * a different app id and cannot update this one.
 */
fun newestDevBuild(releasesJson: String): DevBuild? =
    feedJson.decodeFromString<List<ReleaseDto>>(releasesJson)
        .filter { !it.draft && it.tag.startsWith(TAG_PREFIX) }
        .mapNotNull { release ->
            val number = release.tag.removePrefix(TAG_PREFIX).toIntOrNull()
            val apk = release.assets.firstOrNull {
                it.name.endsWith(".apk") && it.url.startsWith(DOWNLOAD_PREFIX)
            }
            if (number == null || apk == null) return@mapNotNull null
            DevBuild(
                number = number,
                apkUrl = apk.url,
                sizeBytes = apk.size,
                certSha256 = release.body?.let { CERT_LINE.find(it)?.groupValues?.get(1)?.lowercase() },
            )
        }
        .maxByOrNull { it.number }
