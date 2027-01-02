package ma.assas.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import ma.assas.app.onboarding.OnboardingFlow
import ma.assas.app.parent.AppsScreen
import ma.assas.app.parent.GateStep
import ma.assas.app.parent.HomeScreen
import ma.assas.app.parent.PinGate
import ma.assas.app.parent.ReportScreen
import ma.assas.app.parent.RulesScreen
import ma.assas.app.ui.ParentTheme
import ma.assas.core.state.AssasState

@Serializable private object HomeRoute
@Serializable private object AppsRoute
@Serializable private object RulesRoute
@Serializable private object ReportRoute

/** The parents' side of the app. The child only ever meets [ma.assas.app.guard.GuardActivity]. */
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(container) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The title bar is dark red and the page is sand, whatever the phone's theme.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            ParentTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                // Nothing is drawn until the saved state is read, so setup never flashes for a returning parent.
                state?.let { Root(it) }
            }
        }
    }

    @Composable
    private fun Root(state: AssasState) {
        // The code is asked again each time the app comes back from the background.
        var unlocked by rememberSaveable { mutableStateOf(false) }
        var step by rememberSaveable { mutableStateOf(GateStep.CODE) }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
            if (!isChangingConfigurations) {
                unlocked = false
                step = GateStep.CODE
            }
        }
        // Checking a code takes a moment. A parent who left meanwhile must not leave the door open.
        fun ifStillHere(open: () -> Unit) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) open()
        }

        val apps by viewModel.apps.collectAsStateWithLifecycle()
        val pinError by viewModel.pinError.collectAsStateWithLifecycle()
        val rescueCode by viewModel.rescueCode.collectAsStateWithLifecycle()

        when {
            !state.onboarded -> OnboardingFlow(
                state = state,
                apps = apps,
                rescueCode = rescueCode,
                onLoadApps = viewModel::loadApps,
                onPin = viewModel::setPin,
                onMakeRescue = viewModel::makeRescueCode,
                onGrade = viewModel::setGrade,
                onToggleApp = viewModel::toggleApp,
                onFinish = {
                    unlocked = true
                    viewModel.hideRescueCode()
                    viewModel.finishOnboarding()
                },
            )

            !unlocked -> PinGate(
                step = step,
                error = pinError,
                canRescue = state.rescue != null,
                onStep = {
                    step = it
                    viewModel.forgetMiss()
                },
                onCode = { digits ->
                    when (step) {
                        GateStep.CODE -> viewModel.checkPin(digits) { ifStillHere { unlocked = true } }
                        GateStep.RESCUE -> viewModel.checkRescue(digits) { ifStillHere { step = GateStep.NEW_CODE } }
                        GateStep.NEW_CODE -> {
                            viewModel.setPin(digits)
                            step = GateStep.CODE
                            unlocked = true
                        }
                    }
                },
            )

            else -> ParentNav(state)
        }
    }

    @Composable
    private fun ParentNav(state: AssasState) {
        val nav = rememberNavController()
        val apps by viewModel.apps.collectAsStateWithLifecycle()
        val rescueCode by viewModel.rescueCode.collectAsStateWithLifecycle()
        val back: () -> Unit = { nav.popBackStack() }

        NavHost(nav, startDestination = HomeRoute) {
            composable<HomeRoute> {
                // The names of the new apps come from the list of installed ones.
                LaunchedEffect(state.newPackages) { if (state.newPackages.isNotEmpty()) viewModel.loadApps() }
                HomeScreen(
                    state = state,
                    apps = apps,
                    onSettle = viewModel::settleNewApp,
                    onAwake = viewModel::setKeptAwake,
                    onEnabled = viewModel::setEnabled,
                    onApps = { nav.navigate(AppsRoute) },
                    onRules = { nav.navigate(RulesRoute) },
                    onReport = { nav.navigate(ReportRoute) },
                )
            }
            composable<AppsRoute> {
                LaunchedEffect(Unit) { viewModel.loadApps() }
                AppsScreen(apps, state.lockedPackages, viewModel::toggleApp, back)
            }
            composable<RulesRoute> {
                RulesScreen(
                    state = state,
                    onRules = viewModel::setRules,
                    onProtect = viewModel::setProtectSettings,
                    onLockNew = viewModel::setLockNewApps,
                    onGrade = viewModel::setGrade,
                    onNewPin = viewModel::setPin,
                    rescueCode = rescueCode,
                    onMakeRescue = viewModel::makeRescueCode,
                    onRescueWritten = viewModel::hideRescueCode,
                    onBack = back,
                )
            }
            composable<ReportRoute> { ReportScreen(state, back) }
        }
    }
}
