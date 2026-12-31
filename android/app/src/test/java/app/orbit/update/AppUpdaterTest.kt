package app.orbit.update

import java.io.IOException
import java.io.InputStream
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test

/** SET-19: what one tap on Update leads to, with GitHub and Android's installer faked. */
class AppUpdaterTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun tearDown() = scope.cancel()

    private class FakeSource(var newest: Int = 33, var cert: String = OURS) : ReleaseSource {
        var failWith: IOException? = null

        override fun releasesJson(): String {
            failWith?.let { throw it }
            return """[{"tag_name":"dev-$newest","body":"Signing certificate SHA-256: `$cert`","assets":[
                {"name":"orbit.apk","size":82000000,"browser_download_url":
                "https://github.com/frosty110/friends-in-orbit/releases/download/dev-$newest/orbit.apk"}]}]"""
        }

        override fun open(url: String): InputStream = "apk".byteInputStream()
    }

    private class FakeInstaller(
        var allowed: Boolean = true,
        val body: suspend FakeInstaller.() -> InstallResult = { InstallResult.Done },
    ) : UpdateInstaller {
        override val installedBuild = 32
        var installs = 0
        lateinit var progress: (Long) -> Unit
        lateinit var askToConfirm: (() -> Unit) -> Unit

        override fun installedCertSha256() = OURS
        override fun mayInstall() = allowed
        override suspend fun install(
            build: DevBuild,
            open: () -> InputStream,
            onProgress: (bytes: Long) -> Unit,
            onCommit: () -> Unit,
            onConfirm: (showDialog: () -> Unit) -> Unit,
        ): InstallResult {
            installs++
            progress = onProgress
            askToConfirm = onConfirm
            return body()
        }
    }

    private fun AppUpdater.await(expected: UpdateState) = runBlocking {
        withTimeout(5_000) { state.first { it == expected } }
    }

    @Test
    fun a_newer_build_is_downloaded_and_installed_from_one_tap() {
        val finish = CompletableDeferred<InstallResult>()
        val installer = FakeInstaller { progress(12_400_000L); finish.await() }
        val updater = AppUpdater(FakeSource(), installer, scope)

        updater.start()
        updater.await(UpdateState.Downloading(build = 33, doneMb = 12, totalMb = 82))
        // A second tap does not start a second download.
        updater.start()
        finish.complete(InstallResult.Done)

        updater.await(UpdateState.UpToDate)
        assertEquals(1, installer.installs)
    }

    @Test
    fun the_newest_build_is_not_installed_again() {
        val installer = FakeInstaller()
        val updater = AppUpdater(FakeSource(newest = 32), installer, scope)

        updater.start()

        updater.await(UpdateState.UpToDate)
        assertEquals(0, installer.installs)
    }

    @Test
    fun a_build_signed_with_another_key_is_refused_before_the_download() {
        val installer = FakeInstaller()
        val updater = AppUpdater(FakeSource(cert = "b".repeat(64)), installer, scope)

        updater.start()

        updater.await(UpdateState.DifferentKey(33))
        assertEquals(0, installer.installs)
    }

    @Test
    fun without_the_install_permission_it_waits_and_carries_on_once_allowed() {
        val installer = FakeInstaller(allowed = false)
        val updater = AppUpdater(FakeSource(), installer, scope)
        updater.start()
        updater.await(UpdateState.NeedsPermission(33))

        updater.onResumed()
        assertEquals(UpdateState.NeedsPermission(33), updater.state.value)

        // The run that asked may still be finishing; a real return from the
        // phone's settings comes seconds later.
        installer.allowed = true
        runBlocking {
            withTimeout(5_000) {
                while (installer.installs == 0) {
                    updater.onResumed()
                    delay(10)
                }
            }
        }
        updater.await(UpdateState.UpToDate)
    }

    @Test
    fun each_failure_says_which_it_was_and_a_dismissed_dialog_is_not_one() {
        val unreachable = AppUpdater(FakeSource().apply { failWith = IOException() }, FakeInstaller(), scope)
        unreachable.start()
        unreachable.await(UpdateState.Failed(UpdateFailure.Check))

        fun endOf(body: suspend FakeInstaller.() -> InstallResult, expected: UpdateState) {
            val updater = AppUpdater(FakeSource(), FakeInstaller(body = body), scope)
            updater.start()
            updater.await(expected)
        }
        endOf({ throw IOException("cut off") }, UpdateState.Failed(UpdateFailure.Download))
        endOf({ throw SecurityException() }, UpdateState.Failed(UpdateFailure.Install))
        endOf({ InstallResult.NoSpace }, UpdateState.Failed(UpdateFailure.NoSpace))
        endOf({ InstallResult.Failed }, UpdateState.Failed(UpdateFailure.Install))
        endOf({ InstallResult.DifferentKey }, UpdateState.DifferentKey(33))
    }

    @Test
    fun a_cancelled_download_cannot_write_over_the_idle_card() {
        val reading = CompletableDeferred<Unit>()
        val lateRead = CompletableDeferred<Unit>()
        val wrote = CompletableDeferred<Unit>()
        val installer = FakeInstaller {
            progress(1_000_000L)
            reading.complete(Unit)
            // A blocking read does not notice the cancel until it returns.
            withContext(NonCancellable) { lateRead.await() }
            progress(2_000_000L)
            wrote.complete(Unit)
            throw IOException("closed")
        }
        val updater = AppUpdater(FakeSource(), installer, scope)
        updater.start()
        runBlocking { reading.await() }

        updater.cancel()
        assertEquals(UpdateState.Idle, updater.state.value)
        lateRead.complete(Unit)
        runBlocking { withTimeout(5_000) { wrote.await() } }

        assertEquals(UpdateState.Idle, updater.state.value)
    }

    @Test
    fun androids_dialog_opens_at_once_and_again_from_the_button() {
        var shown = 0
        val answer = CompletableDeferred<InstallResult>()
        val installer = FakeInstaller { askToConfirm { shown++ }; answer.await() }
        val updater = AppUpdater(FakeSource(), installer, scope)
        updater.start()
        updater.await(UpdateState.NeedsConfirm(33))

        // Once Android has the build, Cancel no longer applies.
        updater.cancel()
        assertEquals(UpdateState.NeedsConfirm(33), updater.state.value)
        updater.confirm()
        answer.complete(InstallResult.Cancelled)

        updater.await(UpdateState.Idle)
        assertEquals(2, shown)
    }

    private companion object {
        val OURS = "a".repeat(64)
    }
}
