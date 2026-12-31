// android/app/src/main/java/app/orbit/widget/LaterAction.kt
//
// WIDGET-17, WIDGET-18: what the widget's Later and Undo buttons run. Glance
// starts them from its own unexported broadcast receiver, by class name (kept
// in proguard-rules.pro), so a tap never opens Orbit. The writes themselves are
// WidgetLaterUseCase.
package app.orbit.widget

import android.content.Context
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import app.orbit.R
import app.orbit.data.AppPrefs
import app.orbit.domain.usecase.WidgetLaterUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Who the tapped widget was showing: an id, never a name (rules.md Code 4). */
val LaterContactIdKey = ActionParameters.Key<Long>("orbit_later_contact_id")

/** Which Later the tapped Undo takes back (WidgetLaterUseCase.undoToken). */
val UndoTokenKey = ActionParameters.Key<Long>("orbit_undo_token")

/**
 * The widget's writes, behind their own door: [WidgetEntryPoint] stays
 * read-only (WIDGET-03). A render comes here only to ask whether there is an
 * Undo to draw.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetLaterEntryPoint {
    fun widgetLaterUseCase(): WidgetLaterUseCase

    /** The tapped widget's own list (WIDGET-12). */
    fun appPrefs(): AppPrefs
}

internal fun laterEntryPoint(context: Context): WidgetLaterEntryPoint =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetLaterEntryPoint::class.java)

/** WIDGET-17: moves the lead person to later, then redraws the tapped widget at once. */
class LaterAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val contactId = parameters[LaterContactIdKey] ?: return
        val message = saidOnFailure("widget_later_failed", R.string.card_later_failed_unnamed) {
            val entry = laterEntryPoint(context)
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val source = entry.appPrefs().widgetSettings(appWidgetId).first().source
            laterMessage(entry.widgetLaterUseCase()(appWidgetId, source, contactId))
        }
        // Every outcome redraws: a stale tap means the widget was behind.
        WidgetUpdateScheduler.redrawTapped(context, glanceId)
        WidgetUpdateScheduler.scheduleUndoExpiry(context)
        say(context, message)
    }
}

/** WIDGET-18: takes the widget's last Later back, then redraws it at once. */
class UndoLaterAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val token = parameters[UndoTokenKey] ?: return
        val message = saidOnFailure("widget_undo_failed", R.string.card_undo_failed) {
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            undoMessage(laterEntryPoint(context).widgetLaterUseCase().undo(appWidgetId, token))
        }
        WidgetUpdateScheduler.redrawTapped(context, glanceId)
        say(context, message)
    }
}

/** Runs a tap's write; one that throws is logged as [event] and answered with [failure]. */
@StringRes
private suspend fun saidOnFailure(
    event: String,
    @StringRes failure: Int,
    write: suspend () -> Int?,
): Int? = try {
    write()
} catch (ce: CancellationException) {
    throw ce
} catch (t: Throwable) {
    Timber.tag("widget").w(t, event)
    failure
}

/** A toast, as a widget has no snackbar. */
private suspend fun say(context: Context, @StringRes message: Int?) {
    if (message == null) return
    withContext(Dispatchers.Main) {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}

/**
 * What a tap on Later says, or null when the widget says it by showing someone
 * else: only where the same face would otherwise look like a tap that did
 * nothing. It names no one: the widget may be hiding names (WIDGET-15).
 */
@StringRes
internal fun laterMessage(result: WidgetLaterUseCase.Result): Int? = when (result) {
    WidgetLaterUseCase.Result.MOVED, WidgetLaterUseCase.Result.STALE -> null
    WidgetLaterUseCase.Result.STILL_LEADS -> R.string.widget_later_still_leads
    WidgetLaterUseCase.Result.FAILED -> R.string.card_later_failed_unnamed
}

/** What a tap on Undo says: nothing when it worked, as the person is back on the widget. */
@StringRes
internal fun undoMessage(result: WidgetLaterUseCase.UndoResult): Int? = when (result) {
    WidgetLaterUseCase.UndoResult.UNDONE, WidgetLaterUseCase.UndoResult.ALREADY_UNDONE -> null
    WidgetLaterUseCase.UndoResult.TOO_LATE -> R.string.widget_undo_too_late
}
