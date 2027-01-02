package ma.assas.app.guard

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ma.assas.app.AppContainer
import ma.assas.app.container
import ma.assas.app.util.Clock
import ma.assas.core.rules.Gate
import ma.assas.core.rules.GateDecision
import ma.assas.core.state.AssasState
import ma.assas.core.state.onInstalled
import ma.assas.core.state.onRemoved

/**
 * Watches which app comes to the front and calls the guard when it is a locked one.
 *
 * It listens to window changes only: it never reads what is on the screen.
 * All decisions are made by [Gate] in the core module.
 */
class GuardAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable(::lookAgain)
    private val activityCache = HashMap<ComponentName, Boolean>()

    /** A sleeping phone stops the timer of [recheck], and a new date or hour makes it wrong. */
    private val wake = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = lookAgain()
    }

    /** Apps that come and go, so that a new game does not stay open just because nobody has seen it yet. */
    private val installs = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val pkg = intent.data?.schemeSpecificPart ?: return
            // An update removes an app and adds it again: nothing new for the parents.
            if (pkg == packageName || intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
            val opensFromHome = packageManager.getLaunchIntentForPackage(pkg) != null
            scope.launch {
                when (intent.action) {
                    Intent.ACTION_PACKAGE_ADDED -> if (opensFromHome) appContainer.store.update { it.onInstalled(pkg) }
                    Intent.ACTION_PACKAGE_REMOVED -> appContainer.store.update { it.onRemoved(pkg) }
                }
            }
        }
    }
    private val installMoments = IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addDataScheme("package")
    }

    private val wakeMoments = IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_USER_PRESENT)
        addAction(Intent.ACTION_TIME_CHANGED)
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    private var watching = false

    private lateinit var appContainer: AppContainer

    /** The app in front, also while the guard stands before it. */
    private var foreground: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        appContainer = container
        scope.launch { appContainer.store.state.collect(::scheduleRecheck) }
        // Right after a restart an app may come to the front before the rules are read: judge it again then.
        scope.launch {
            val saved = appContainer.store.loaded.first()
            val seen = foreground
            when {
                seen != null -> evaluate(seen, saved)
                Gate.startsFromHome(saved, Clock.nowMs(), SystemClock.elapsedRealtime()) -> performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
        ContextCompat.registerReceiver(this, wake, wakeMoments, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, installs, installMoments, ContextCompat.RECEIVER_NOT_EXPORTED)
        watching = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !::appContainer.isInitialized) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: return
        // Keyboards, floating heads and the notification shade also raise this event: only real screens count,
        // and the questions of an app that the guard watches, which may come before its screen.
        if (!isActivity(ComponentName(pkg, cls)) && !(isDialog(cls) && isWatched(pkg))) return
        // The guard stands in front of an app, he is not the app: when he steps aside no new event is sure to come.
        if (cls == GuardActivity::class.java.name) return
        foreground = pkg
        evaluate(pkg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(recheck)
        if (watching) {
            unregisterReceiver(wake)
            unregisterReceiver(installs)
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun evaluate(pkg: String, state: AssasState = appContainer.store.state.value) {
        val decision = Gate.decide(
            state = state,
            packageName = pkg,
            nowMs = Clock.nowMs(),
            date = Clock.today(),
            minuteOfDay = Clock.minuteOfDay(),
            ownPackage = packageName,
            protectedPackages = ProtectedPackages.ALL,
            neverLocked = appContainer.installedApps.neverLocked(),
        )
        if (decision != GateDecision.ALLOW) startActivity(GuardActivity.intent(this, pkg, decision))
    }

    /** Judges the app in front once more, then waits for the next moment that can change the answer. */
    private fun lookAgain() {
        foreground?.let(::evaluate)
        scheduleRecheck(appContainer.store.state.value)
    }

    /** Looks again at the app in front the moment time runs out or the night begins. */
    private fun scheduleRecheck(state: AssasState) {
        handler.removeCallbacks(recheck)
        val wait = Gate.msUntilChange(state, Clock.nowMs(), Clock.msOfDay()) ?: return
        handler.postDelayed(recheck, wait + 250)
    }

    private fun isDialog(className: String) = className.endsWith("Dialog")

    private fun isWatched(pkg: String) =
        pkg in ProtectedPackages.ALL || pkg in appContainer.store.state.value.lockedPackages

    private fun isActivity(component: ComponentName): Boolean = activityCache.getOrPut(component) {
        try {
            packageManager.getActivityInfo(component, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
