package app.orbit.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import app.orbit.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

enum class InstallResult { Done, Cancelled, DifferentKey, NoSpace, Failed }

/** What [AppUpdater] needs from Android. An interface so its tests need no device. */
interface UpdateInstaller {
    val installedBuild: Int

    /** SHA-256 of the key this install is signed with, lowercase hex; null when unreadable. */
    fun installedCertSha256(): String?

    /** Whether Android lets Orbit install apps ("Install unknown apps"). */
    fun mayInstall(): Boolean

    /**
     * Streams [build] into an install and commits it. When it succeeds Android
     * closes the app, so [InstallResult.Done] is rarely seen. Throws
     * [IOException] when the download breaks off.
     *
     * [onConfirm] is called if Android wants the person to confirm; what it is
     * handed opens Android's dialog.
     */
    suspend fun install(
        build: DevBuild,
        open: () -> InputStream,
        onProgress: (bytes: Long) -> Unit,
        onCommit: () -> Unit,
        onConfirm: (showDialog: () -> Unit) -> Unit,
    ): InstallResult
}

/**
 * [UpdateInstaller] over [PackageInstaller]. The APK is written straight into
 * the install session, so there is no file of ours to clean up or to share.
 *
 * What makes the update safe is Android's own rule: it installs over this app
 * only an APK signed with the same key, whatever the download turned out to be.
 */
class SystemUpdateInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
) : UpdateInstaller {

    override val installedBuild: Int = BuildConfig.VERSION_CODE

    override fun installedCertSha256(): String? {
        val info = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        val cert = info.signingInfo?.apkContentsSigners?.firstOrNull() ?: return null
        return MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    override fun mayInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    override suspend fun install(
        build: DevBuild,
        open: () -> InputStream,
        onProgress: (bytes: Long) -> Unit,
        onCommit: () -> Unit,
        onConfirm: (showDialog: () -> Unit) -> Unit,
    ): InstallResult = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        // A download cut short by the process dying leaves its session, and up
        // to 80 MB, behind.
        installer.mySessions.forEach { stale ->
            runCatching { installer.abandonSession(stale.sessionId) }
        }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(build.sizeBytes)
            // An app updating itself may skip Android's dialog. A request, not
            // a promise: Android can still ask, which is what onConfirm is for.
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessionId = try {
            installer.createSession(params)
        } catch (e: IOException) {
            // Documented for a size the phone has no room for.
            return@withContext InstallResult.NoSpace
        }
        var committed = false
        try {
            installer.openSession(sessionId).use { session ->
                open().use { input ->
                    session.openWrite("orbit.apk", 0, build.sizeBytes).use { output ->
                        val buffer = ByteArray(BUFFER_BYTES)
                        var written = 0L
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            onProgress(written)
                        }
                        if (written != build.sizeBytes) throw IOException("short download")
                        session.fsync(output)
                    }
                }
                ensureActive()
                onCommit()
                committed = true
                session.commitAndAwait(sessionId, onConfirm)
            }
        } finally {
            if (!committed) runCatching { installer.abandonSession(sessionId) }
        }
    }

    private suspend fun PackageInstaller.Session.commitAndAwait(
        sessionId: Int,
        onConfirm: (showDialog: () -> Unit) -> Unit,
    ): InstallResult = suspendCancellableCoroutine { continuation ->
        val action = "${context.packageName}.UPDATE_STATUS.$sessionId"
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                val status = intent.getIntExtra(
                    PackageInstaller.EXTRA_STATUS,
                    PackageInstaller.STATUS_FAILURE,
                )
                val dialog = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)
                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION && dialog != null) {
                    dialog.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    onConfirm { context.startActivity(dialog) }
                    return
                }
                context.unregisterReceiver(this)
                if (continuation.isActive) continuation.resume(status.toInstallResult())
            }
        }
        // Registered here rather than in the manifest: the answer only matters
        // to this running install, and a successful one ends the process.
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(action),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        continuation.invokeOnCancellation { context.unregisterReceiver(receiver) }
        // Mutable because Android fills in the status; the package is set, so
        // only this app can receive it.
        val callback = PendingIntent.getBroadcast(
            context,
            sessionId,
            Intent(action).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        try {
            commit(callback.intentSender)
        } catch (e: SecurityException) {
            // No answer will come for a commit Android refused outright.
            context.unregisterReceiver(receiver)
            if (continuation.isActive) continuation.resume(InstallResult.Failed)
        }
    }

    private fun Int.toInstallResult(): InstallResult = when (this) {
        PackageInstaller.STATUS_SUCCESS -> InstallResult.Done
        PackageInstaller.STATUS_FAILURE_ABORTED -> InstallResult.Cancelled
        PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallResult.DifferentKey
        PackageInstaller.STATUS_FAILURE_STORAGE -> InstallResult.NoSpace
        else -> InstallResult.Failed
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
