package app.orbit.testutil

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.junit.rules.TemporaryFolder

/**
 * A store that can hold its writes back: while [writesOpen] is false a write
 * waits, and writes still land one at a time in the order they were made
 * (a fair lock), as DataStore's own do. It lets a test make a save that is
 * still due when the next one is made.
 */
class HeldWritesDataStore(
    private val inner: DataStore<Preferences>,
) : DataStore<Preferences> {
    val writesOpen = MutableStateFlow(true)
    private val order = Mutex()

    override val data: Flow<Preferences> get() = inner.data

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        order.withLock {
            writesOpen.first { it }
            inner.updateData(transform)
        }
}

fun TemporaryFolder.newHeldWritesStore(scope: CoroutineScope): HeldWritesDataStore =
    HeldWritesDataStore(
        PreferenceDataStoreFactory.create(scope = scope) {
            File(root, "orbit_prefs_held_writes.preferences_pb")
        }
    )
