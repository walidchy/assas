package ma.assas.app.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ma.assas.app.R
import ma.assas.app.data.AppEntry
import ma.assas.app.ui.AppPickerList
import ma.assas.app.ui.GuardFigure
import ma.assas.app.ui.GuardMood
import ma.assas.app.ui.LanguageChips
import ma.assas.app.ui.NewPin
import ma.assas.app.ui.RescueDigits
import ma.assas.app.ui.ScreenScaffold
import ma.assas.app.ui.SectionCard
import ma.assas.app.util.AppLanguage
import ma.assas.app.util.isGuardServiceEnabled
import ma.assas.app.util.mayBeRestricted
import ma.assas.app.util.openAccessibilitySettings
import ma.assas.app.util.openAppDetails
import ma.assas.app.util.setAppLanguage
import ma.assas.core.model.Grade
import ma.assas.core.state.AssasState

private const val STEP_WELCOME = 0
private const val STEP_PIN = 1
private const val STEP_RESCUE = 2
private const val STEP_GRADE = 3
private const val STEP_APPS = 4
private const val STEP_ACCESS = 5

/** First run, for the parent: language, code, rescue code, class, apps, then the one permission the guard needs. */
@Composable
fun OnboardingFlow(
    state: AssasState,
    apps: List<AppEntry>?,
    rescueCode: String?,
    onLoadApps: () -> Unit,
    onPin: (String) -> Unit,
    onMakeRescue: () -> Unit,
    onGrade: (Grade) -> Unit,
    onToggleApp: (String) -> Unit,
    onFinish: () -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(STEP_WELCOME) }
    BackHandler(enabled = step > STEP_WELCOME) { step-- }

    ScreenScaffold(
        title = stringResource(R.string.app_name),
        onBack = if (step > STEP_WELCOME) ({ step-- }) else null,
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (step) {
                STEP_WELCOME -> Welcome(onNext = { step = STEP_PIN })
                STEP_PIN -> ChoosePin(onChosen = { onPin(it); step = STEP_RESCUE })
                STEP_RESCUE -> Rescue(rescueCode, onMakeRescue, onNext = { step = STEP_GRADE })
                STEP_GRADE -> ChooseGrade(state.grade, onGrade, onNext = { step = STEP_APPS })
                STEP_APPS -> {
                    LaunchedEffect(Unit) { onLoadApps() }
                    ChooseApps(apps, state.lockedPackages, onToggleApp, onNext = { step = STEP_ACCESS })
                }
                else -> Access(onFinish)
            }
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

@Composable
private fun Heading(title: String, body: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
    Text(body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun NextButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(label, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Welcome(onNext: () -> Unit) = Page {
    GuardFigure(GuardMood.HAPPY, Modifier.height(200.dp))
    Heading(stringResource(R.string.ob_welcome_title), stringResource(R.string.ob_welcome_body))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.ob_language), fontWeight = FontWeight.Bold)
        LanguageChips(AppLanguage.current(), ::setAppLanguage)
    }
    NextButton(stringResource(R.string.action_next), onClick = onNext)
}

@Composable
private fun ChoosePin(onChosen: (String) -> Unit) = Page {
    NewPin(onChosen) { confirming ->
        Heading(
            stringResource(if (confirming) R.string.ob_pin_confirm else R.string.ob_pin_title),
            stringResource(R.string.ob_pin_body),
        )
    }
}

/** There is no account to reset the code from, so the way back in gets a page of its own. */
@Composable
private fun Rescue(digits: String?, onMake: () -> Unit, onNext: () -> Unit) = Page {
    LaunchedEffect(Unit) { if (digits == null) onMake() }
    Heading(stringResource(R.string.rescue_title), stringResource(R.string.rescue_body))
    RescueDigits(digits)
    NextButton(stringResource(R.string.rescue_written), enabled = digits != null, onClick = onNext)
}

@Composable
private fun ChooseGrade(current: Grade, onGrade: (Grade) -> Unit, onNext: () -> Unit) {
    val names = stringArrayResource(R.array.grade_names)
    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        item {
            Column(Modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Heading(stringResource(R.string.ob_grade_title), stringResource(R.string.ob_grade_body))
            }
        }
        itemsIndexed(Grade.entries) { i, grade ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = grade == current, role = Role.RadioButton) { onGrade(grade) }
                    .heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = grade == current, onClick = null)
                Text(names[i], Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        item {
            Box(Modifier.padding(vertical = 20.dp)) { NextButton(stringResource(R.string.action_next), onClick = onNext) }
        }
    }
}

@Composable
private fun ChooseApps(
    apps: List<AppEntry>?,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onNext: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading(stringResource(R.string.ob_apps_title), stringResource(R.string.ob_apps_body))
        }
        AppPickerList(apps, selected, onToggle, Modifier.weight(1f))
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (selected.isEmpty()) Text(stringResource(R.string.ob_apps_none), style = MaterialTheme.typography.bodyMedium)
            NextButton(stringResource(R.string.action_next), enabled = selected.isNotEmpty(), onClick = onNext)
        }
    }
}

/**
 * The disclosure Google Play asks for before an app uses the Accessibility service:
 * what it is for, what it never does, and an explicit "I agree" before the settings open.
 */
@Composable
private fun Access(onFinish: () -> Unit) = Page {
    val context = LocalContext.current
    var enabled by rememberSaveable { mutableStateOf(context.isGuardServiceEnabled()) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { enabled = context.isGuardServiceEnabled() }

    GuardFigure(if (enabled) GuardMood.HAPPY else GuardMood.ASKING, Modifier.height(140.dp))
    Heading(stringResource(R.string.ob_access_title), stringResource(R.string.ob_access_body))
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (point in listOf(R.string.ob_access_point_1, R.string.ob_access_point_2, R.string.ob_access_point_3)) {
            Text("•  " + stringResource(point), style = MaterialTheme.typography.bodyLarge)
        }
    }

    if (enabled) {
        Text(stringResource(R.string.ob_access_enabled), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        NextButton(stringResource(R.string.ob_finish), onClick = onFinish)
    } else {
        if (asked) Text(stringResource(R.string.ob_access_howto), style = MaterialTheme.typography.bodyMedium)
        if (asked && context.mayBeRestricted()) RestrictedHelp(onOpen = context::openAppDetails)
        NextButton(stringResource(R.string.ob_access_agree)) {
            asked = true
            context.openAccessibilitySettings()
        }
        TextButton(onClick = onFinish) { Text(stringResource(R.string.ob_finish)) }
    }
}

/** Android greys the switch out for an app installed from a file, and says little about the way out. */
@Composable
internal fun RestrictedHelp(onOpen: () -> Unit) {
    SectionCard(title = stringResource(R.string.restricted_title)) {
        Text(stringResource(R.string.restricted_body))
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.restricted_open)) }
    }
}
