package ma.assas.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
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

    fun finishOnboarding() = change { it.copy(onboarded = true, enabled = true) }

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

    /** Checks the code typed at the parents' gate; [onOk] runs when it is right. */
    fun checkPin(pin: String, onOk: () -> Unit) = atTheGate(onOk) { container.store.checkPin(pin, Clock.nowMs()) }

    /** Checks the digits of a parent who forgot the code; [onOk] runs when they are right. */
    fun checkRescue(digits: String, onOk: () -> Unit) =
        atTheGate(onOk) { container.store.checkRescue(digits, Clock.nowMs()) }

    private fun atTheGate(onOk: () -> Unit, attempt: suspend () -> PinResult) {
        viewModelScope.launch {
            when (val verdict = attempt()) {
                PinResult.Ok, PinResult.NoPinSet -> {
                    _pinError.value = null
                    onOk()
                }
                PinResult.Wrong -> _pinError.value = PinError.Wrong
                is PinResult.Locked -> _pinError.value = PinError.Locked(verdict.untilMs)
            }
        }
    }

    /** The parent goes on to another pad. A wait still counts there, a wrong code does not. */
    fun forgetMiss() {
        _pinError.update { error -> error.takeIf { it is PinError.Locked } }
    }
}
