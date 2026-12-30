package ma.assas.app

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ma.assas.app.data.InstalledApps
import ma.assas.app.data.QuestionRepository
import ma.assas.app.data.StateStore

/** The few long-lived objects of the app, built once and shared by the service and the screens. */
class AppContainer(context: Context) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val store = StateStore(context, appScope)
    val questions = QuestionRepository(context)
    val installedApps = InstalledApps(context)
}

class AssasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer
    get() = (applicationContext as AssasApp).container
