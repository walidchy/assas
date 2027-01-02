package ma.assas.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.assas.app.data.AppEntry
import ma.assas.app.data.checkPin
import ma.assas.app.data.checkRescue
import ma.assas.app.guard.PinError
import ma.assas.app.util.Clock
import ma.assas.core.model.Grade
import ma.assas.core.security.Pin
import ma.assas.core.security.PinRecord
import ma.assas.core.security.RescueCode
import ma.assas.core.state.AssasState
import ma.assas.core.state.PinResult
import ma.assas.core.state.Rules
import ma.assas.core.state.settleNew

/** The gate of the parents' side: a code, or the way around a forgotten one, and then it is open. */
enum class GateStep { CODE, RESCUE, NEW_CODE, OPEN }

/** State and actions for the parents' side: first setup, the code gate, rules and report. */
class MainViewModel(private val container: AppContainer) : ViewModel() {

    /** Null until the saved state has been read from disk. */
    val state: StateFlow<AssasState?> =
        container.store.loaded.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps.asStateFlow()

    private val _pinError = MutableStateFlow<PinError?>(null)
    val pinError: StateFlow<PinError?> = _pinError.asStateFlow()

    fun loadApps() {
        if (_apps.value != null) return
        viewModelScope.launch { _apps.value = container.installedApps.launchable() }
    }

    private fun change(transform: (AssasState) -> AssasState) {
        viewModelScope.launch { container.store.update(transform) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            // Hashing is slow on purpose: keep it off the main thread.
            val record = withContext(Dispatchers.Default) { Pin.create(pin) }
            container.store.update { it.copy(pin = record, pinFailures = 0, pinLockedUntilMs = 0) }
        }
    }

    fun setGrade(grade: Grade) = change { it.copy(grade = grade) }

    fun toggleApp(packageName: String) = change {
        val locked = it.lockedPackages
        it.copy(lockedPackages = if (packageName in locked) locked - packageName else locked + packageName)
    }

    fun finishOnboarding() {
        hideRescueCode()
        goTo(GateStep.OPEN)
        change { it.copy(onboarded = true, enabled = true) }
    }

    fun setEnabled(enabled: Boolean) = change { it.copy(enabled = enabled) }

    fun setProtectSettings(protect: Boolean) = change { it.copy(protectSettings = protect) }

    fun setKeptAwake() = change { it.copy(keptAwake = true) }

    fun setLockNewApps(lock: Boolean) = change { it.copy(lockNewApps = lock) }

    fun settleNewApp(packageName: String, locked: Boolean) = change { it.settleNew(packageName, locked) }

    fun setRules(rules: Rules) = change { it.copy(rules = rules.normalized()) }

    private val _rescueCode = MutableStateFlow<String?>(null)

    /** The digits of a new rescue code while they are on the screen. Only their hash is saved. */
    val rescueCode: StateFlow<String?> = _rescueCode.asStateFlow()

    fun makeRescueCode() {
        viewModelScope.launch {
            val digits = RescueCode.create()
            val record = withContext(Dispatchers.Default) { PinRecord.of(digits) }
            container.store.update { it.copy(rescue = record) }
            _rescueCode.value = digits
        }
    }

    /** The parent has written the digits down. */
    fun hideRescueCode() {
        _rescueCode.value = null
    }

    private val _gate = MutableStateFlow(GateStep.CODE)

    /** How far a parent has come. In memory only: whenever the app starts again, it starts closed. */
    val gate: StateFlow<GateStep> = _gate.asStateFlow()
    private var checking: Job? = null

    /** The parent leaves. A code that is still being checked opens nothing any more. */
    fun closeGate() {
        checking?.cancel()
        goTo(GateStep.CODE)
    }

    /** To another pad. A wait still counts there, a wrong code does not. */
    fun goTo(step: GateStep) {
        _gate.value = step
        _pinError.update { error -> error.takeIf { it is PinError.Locked } }
    }

    /** What the digits mean depends on the pad they were typed on. */
    fun submitAtGate(digits: String) {
        when (_gate.value) {
            GateStep.CODE -> check(thenTo = GateStep.OPEN) { container.store.checkPin(digits, Clock.nowMs()) }
            GateStep.RESCUE -> check(thenTo = GateStep.NEW_CODE) { container.store.checkRescue(digits, Clock.nowMs()) }
            GateStep.NEW_CODE -> {
                setPin(digits)
                goTo(GateStep.OPEN)
            }
            GateStep.OPEN -> Unit
        }
    }

    private fun check(thenTo: GateStep, attempt: suspend () -> PinResult) {
        checking = viewModelScope.launch {
            when (val verdict = attempt()) {
                PinResult.Ok, PinResult.NoPinSet -> {
                    _pinError.value = null
                    goTo(thenTo)
                }
                PinResult.Wrong -> _pinError.value = PinError.Wrong
                is PinResult.Locked -> _pinError.value = PinError.Locked(verdict.untilMs)
            }
        }
    }
}
