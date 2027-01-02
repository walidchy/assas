package ma.assas.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ma.assas.app.data.AppEntry
import ma.assas.app.guard.PinError
import ma.assas.app.util.Clock
import ma.assas.core.model.Grade
import ma.assas.core.security.Pin
import ma.assas.core.state.AssasState
import ma.assas.core.state.PinResult
import ma.assas.core.state.Rules
import ma.assas.core.state.settleNew
import ma.assas.core.state.tryPin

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

    /** Checks the code typed at the parents' gate; [onOk] runs when it is right. */
    fun checkPin(pin: String, onOk: () -> Unit) {
        viewModelScope.launch {
            var verdict: PinResult = PinResult.Wrong
            container.store.update { state ->
                val (next, result) = state.tryPin(pin, Clock.nowMs())
                verdict = result
                next
            }
            when (val v = verdict) {
                PinResult.Ok, PinResult.NoPinSet -> {
                    _pinError.value = null
                    onOk()
                }
                PinResult.Wrong -> _pinError.value = PinError.Wrong
                is PinResult.Locked -> _pinError.value = PinError.Locked(v.untilMs)
            }
        }
    }
}
