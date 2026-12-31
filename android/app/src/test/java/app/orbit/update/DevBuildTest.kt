package app.orbit.update

import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test

/** SET-19: reading GitHub's release list, in the shape `release-apk.yml` publishes. */
class DevBuildTest {

    private val cert = "9cc8be7f90127fd74540532539042382b94484a5705816e16f7722ebf98482dd"

    private fun release(tag: String, assets: String, body: String = "", draft: Boolean = false) =
        """{"tag_name":"$tag","draft":$draft,"prerelease":true,"body":"$body","assets":[$assets]}"""

    private fun apk(tag: String, host: String = "https://github.com/frosty110/friends-in-orbit") =
        """{"name":"orbit-$tag.apk","size":82939786,"digest":"sha256:00",""" +
            """"browser_download_url":"$host/releases/download/$tag/orbit-$tag.apk"}"""

    @Test
    fun the_highest_build_number_wins_whatever_the_order() {
        val json = "[" + listOf("dev-9", "dev-32", "dev-31").joinToString { release(it, apk(it)) } + "]"

        val build = newestDevBuild(json)

        assertEquals(32, build?.number)
        assertEquals(82_939_786L, build?.sizeBytes)
        assertEquals(
            "https://github.com/frosty110/friends-in-orbit/releases/download/dev-32/orbit-dev-32.apk",
            build?.apkUrl,
        )
    }

    @Test
    fun the_signing_fingerprint_is_read_from_the_notes() {
        val body = "Signed.\\nSigning certificate SHA-256: `${cert.uppercase()}`\\n"

        assertEquals(cert, newestDevBuild("[${release("dev-32", apk("dev-32"), body)}]")?.certSha256)
        assertNull(newestDevBuild("[${release("dev-32", apk("dev-32"))}]")?.certSha256)
    }

    @Test
    fun a_draft_a_store_release_and_a_release_with_no_apk_yet_are_skipped() {
        val json = "[" + listOf(
            release("dev-40", apk("dev-40"), draft = true),
            release("v1.2.0", apk("v1.2.0")),
            release("release-41", apk("release-41")),
            release("dev-39", assets = ""),
            release("dev-32", apk("dev-32")),
        ).joinToString() + "]"

        assertEquals(32, newestDevBuild(json)?.number)
    }

    @Test
    fun an_apk_hosted_anywhere_else_is_not_a_build() {
        assertNull(newestDevBuild("[${release("dev-32", apk("dev-32", host = "https://example.com"))}]"))
        assertNull(newestDevBuild("[]"))
    }
}
