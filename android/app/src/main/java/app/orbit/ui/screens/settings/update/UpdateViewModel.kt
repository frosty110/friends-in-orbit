package app.orbit.ui.screens.settings.update

import androidx.lifecycle.ViewModel
import app.orbit.BuildConfig
import app.orbit.update.AppUpdater
import app.orbit.update.UpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * SET-19: hands [AppUpdater] to Settings. The state is the updater's own, not a
 * copy, because a download outlives this screen. Null in a build that cannot
 * update itself (the store build), where Settings shows no update card.
 */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
) : ViewModel() {

    val uiState: StateFlow<UpdateState?> =
        if (BuildConfig.SELF_UPDATE) updater.state else MutableStateFlow(null)

    fun onUpdate() = updater.start()

    fun onCancel() = updater.cancel()

    fun onConfirm() = updater.confirm()

    fun onResumed() = updater.onResumed()
}
