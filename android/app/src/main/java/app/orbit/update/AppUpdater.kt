package app.orbit.update

import app.orbit.di.ApplicationScope
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * SET-19: the Update button in Settings, dev builds only. One tap looks at the
 * GitHub Releases page and, when a newer build is there, downloads and installs
 * it. Nothing is contacted until the tap.
 *
 * Runs on the application scope (rules.md Code 6): leaving Settings must not
 * throw away most of an 80 MB download. The state lives here for the same
 * reason, so Settings shows the running download when it is opened again.
 */
@Singleton
class AppUpdater @Inject constructor(
    private val source: ReleaseSource,
    private val installer: UpdateInstaller,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val lock = Any()
    private var job: Job? = null
    private var showConfirm: (() -> Unit)? = null

    // Which run may still write the state. A cancelled run can sit in a
    // blocking read for seconds; without this its last progress line or its
    // error would land over Idle, or over the run started after it.
    private var run = 0

    /** The button. Does nothing while an update is already under way. */
    fun start() {
        synchronized(lock) {
            if (job?.isActive == true) return
            val mine = ++run
            showConfirm = null
            _state.value = UpdateState.Checking
            job = scope.launch { publish(mine, update(mine)) }
        }
    }

    /** Stops a check or a download. Once Android has the build it is no longer ours to stop. */
    fun cancel() {
        synchronized(lock) {
            if (_state.value !is UpdateState.Checking && _state.value !is UpdateState.Downloading) return
            run++
            job?.cancel()
            _state.value = UpdateState.Idle
        }
    }

    /** Opens Android's install dialog again, for someone who left it. */
    fun confirm() {
        synchronized(lock) { showConfirm }?.invoke()
    }

    /** Back from the phone's settings with the switch on: carry on without a second tap. */
    fun onResumed() {
        if (_state.value is UpdateState.NeedsPermission && installer.mayInstall()) start()
    }

    private fun publish(mine: Int, next: UpdateState) {
        synchronized(lock) { if (mine == run) _state.value = next }
    }

    /** Runs one update and returns the state it ends in. */
    private suspend fun update(mine: Int): UpdateState {
        val build = try {
            withContext(Dispatchers.IO) { newestDevBuild(source.releasesJson()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No connection, GitHub refusing, or an answer that isn't a release list.
            return UpdateState.Failed(UpdateFailure.Check)
        } ?: return UpdateState.Failed(UpdateFailure.Check)

        if (build.number <= installer.installedBuild) return UpdateState.UpToDate

        // Before the download, not after: Android would refuse it only once all
        // 80 MB were here, and with a line that doesn't say what to do.
        val installedCert = installer.installedCertSha256()
        if (build.certSha256 != null && installedCert != null && build.certSha256 != installedCert) {
            return UpdateState.DifferentKey(build.number)
        }
        if (!installer.mayInstall()) return UpdateState.NeedsPermission(build.number)

        val totalMb = build.sizeBytes.toMb()
        publish(mine, UpdateState.Downloading(build.number, 0, totalMb))
        return try {
            val result = installer.install(
                build = build,
                open = { source.open(build.apkUrl) },
                // Whole megabytes, so the state changes about 80 times, not
                // once per buffer.
                onProgress = { publish(mine, UpdateState.Downloading(build.number, it.toMb(), totalMb)) },
                onCommit = { publish(mine, UpdateState.Installing(build.number)) },
                onConfirm = { showDialog ->
                    synchronized(lock) { showConfirm = showDialog }
                    publish(mine, UpdateState.NeedsConfirm(build.number))
                    showDialog()
                },
            )
            when (result) {
                InstallResult.Done -> UpdateState.UpToDate
                InstallResult.Cancelled -> UpdateState.Idle
                InstallResult.DifferentKey -> UpdateState.DifferentKey(build.number)
                InstallResult.NoSpace -> UpdateState.Failed(UpdateFailure.NoSpace)
                InstallResult.Failed -> UpdateState.Failed(UpdateFailure.Install)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            UpdateState.Failed(UpdateFailure.Download)
        } catch (e: Exception) {
            // Android refusing the session itself (SecurityException, IllegalStateException).
            UpdateState.Failed(UpdateFailure.Install)
        }
    }

    private fun Long.toMb(): Int = (this / BYTES_PER_MB).toInt()

    private companion object {
        const val BYTES_PER_MB = 1_000_000L
    }
}
