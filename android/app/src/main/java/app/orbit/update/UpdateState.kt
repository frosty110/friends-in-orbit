package app.orbit.update

import androidx.compose.runtime.Immutable

/** SET-19: where an update stands. Owned by [AppUpdater], drawn by Settings' update card. */
@Immutable
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState

    /** Android has not yet been told that Orbit may install apps. */
    data class NeedsPermission(val build: Int) : UpdateState

    /**
     * [build] is signed with another key, so Android would refuse it over this
     * install. The only way across is export, uninstall, install, import.
     */
    data class DifferentKey(val build: Int) : UpdateState

    data class Downloading(val build: Int, val doneMb: Int, val totalMb: Int) : UpdateState

    data class Installing(val build: Int) : UpdateState

    /** Android wants the person to confirm; its dialog is up, or was missed. */
    data class NeedsConfirm(val build: Int) : UpdateState

    data class Failed(val reason: UpdateFailure) : UpdateState
}

enum class UpdateFailure { Check, Download, NoSpace, Install }
