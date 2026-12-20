package app.shutterproof

import android.app.Application
import android.content.Context
import kotlinx.coroutines.launch

class ShutterproofApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.housekeeping.ensureSafetyNetScheduled()
        // Re-arms the deletion alarm (a force stop cancels it) and removes anything overdue.
        container.appScope.launch { container.housekeeping.runCleanup() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as ShutterproofApp).container
