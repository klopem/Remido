package app.shutterproof

import android.content.Context
import android.util.Log
import app.shutterproof.data.AppDatabase
import app.shutterproof.data.CheckRepository
import app.shutterproof.data.PhotoStore
import app.shutterproof.data.SettingsRepository
import app.shutterproof.domain.SystemTimeSource
import app.shutterproof.domain.TimeSource
import app.shutterproof.housekeeping.Housekeeping
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Creates the app's long-lived objects once. Manual dependency injection keeps the app small. */
class AppContainer(context: Context) {
    private val app = context.applicationContext

    /** For work that must finish even if the screen that started it closes. */
    val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> Log.e(TAG, "Background work failed", e) },
    )

    val time: TimeSource = SystemTimeSource
    val settings: SettingsRepository by lazy { SettingsRepository(app) }
    val photos: PhotoStore by lazy { PhotoStore(app) }
    val database: AppDatabase by lazy { AppDatabase.build(app) }

    val repository: CheckRepository by lazy {
        CheckRepository(database, photos, settings, time) { checkpointsChanged ->
            appScope.launch { housekeeping.refresh(checkpointsChanged) }
        }
    }

    val housekeeping: Housekeeping by lazy { Housekeeping(app) { repository } }

    companion object {
        const val TAG = "Shutterproof"
    }
}
