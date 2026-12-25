// android/app/src/main/java/app/orbit/widget/LaterAction.kt
//
// WIDGET-17: what the widget's Later button runs. Glance starts it from its own
// unexported broadcast receiver, by class name (kept in proguard-rules.pro), so
// a tap never opens Orbit. The move itself is WidgetLaterUseCase.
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

/**
 * The widget's one write, behind its own door: [WidgetEntryPoint], which every
 * render goes through, stays read-only (WIDGET-03).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetLaterEntryPoint {
    fun widgetLaterUseCase(): WidgetLaterUseCase

    /** The tapped widget's own list (WIDGET-12). */
    fun appPrefs(): AppPrefs
}

/** WIDGET-17: moves the lead person to later, then redraws the tapped widget at once. */
class LaterAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val contactId = parameters[LaterContactIdKey] ?: return
        val result = try {
            val entry = EntryPointAccessors.fromApplication(
                context.applicationContext,
                WidgetLaterEntryPoint::class.java,
            )
            val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
            val source = entry.appPrefs().widgetSettings(appWidgetId).first().source
            entry.widgetLaterUseCase()(source, contactId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.tag("widget").w(t, "widget_later_failed")
            WidgetLaterUseCase.Result.FAILED
        }
        // Every outcome redraws: a stale tap means the widget was behind.
        WidgetUpdateScheduler.redrawTapped(context, glanceId)
        laterMessage(result)?.let { message ->
            withContext(Dispatchers.Main) {
                Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/**
 * What a tap on Later says, or null when the widget says it by showing someone
 * else. A toast, as a widget has no snackbar, and only where the same face
 * would otherwise look like a tap that did nothing. It names no one: the
 * widget may be hiding names (WIDGET-15).
 */
@StringRes
internal fun laterMessage(result: WidgetLaterUseCase.Result): Int? = when (result) {
    WidgetLaterUseCase.Result.MOVED, WidgetLaterUseCase.Result.STALE -> null
    WidgetLaterUseCase.Result.STILL_LEADS -> R.string.widget_later_still_leads
    WidgetLaterUseCase.Result.FAILED -> R.string.card_later_failed_unnamed
}
