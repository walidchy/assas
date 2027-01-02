package ma.assas.app.parent

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ma.assas.app.R
import ma.assas.app.data.AppEntry
import ma.assas.app.guard.PinError
import ma.assas.app.guard.rememberSecondsLeft
import ma.assas.app.guard.textDirection
import ma.assas.app.ui.AppIcon
import ma.assas.app.ui.AppPickerList
import ma.assas.app.ui.AssasColors
import ma.assas.app.ui.LanguageChips
import ma.assas.app.ui.NewPin
import ma.assas.app.ui.PinPad
import ma.assas.app.ui.RescueDigits
import ma.assas.app.ui.ScreenScaffold
import ma.assas.app.ui.SectionCard
import ma.assas.app.ui.StepperRow
import ma.assas.app.ui.TimeRow
import ma.assas.app.util.AppLanguage
import ma.assas.app.util.Clock
import ma.assas.app.util.PhoneMaker
import ma.assas.app.util.isGuardServiceEnabled
import ma.assas.app.util.openAccessibilitySettings
import ma.assas.app.util.openAppDetails
import ma.assas.app.util.setAppLanguage
import ma.assas.core.model.Grade
import ma.assas.core.model.Subject
import ma.assas.core.security.Pin
import ma.assas.core.security.RescueCode
import ma.assas.core.state.AssasState
import ma.assas.core.state.Rules
import ma.assas.core.state.onDay
import ma.assas.core.state.week

@Composable
private fun Body(padding: PaddingValues, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** What a parent does at the gate. */
enum class GateStep { CODE, RESCUE, NEW_CODE }

/** Asks for the parents' code before anything else is shown, and lets in a parent who forgot it. */
@Composable
fun PinGate(
    step: GateStep,
    error: PinError?,
    canRescue: Boolean,
    onStep: (GateStep) -> Unit,
    onCode: (String) -> Unit,
) {
    BackHandler(enabled = step != GateStep.CODE) { onStep(GateStep.CODE) }

    ScreenScaffold(title = stringResource(R.string.parent_title)) { padding ->
        val secondsLeft = rememberSecondsLeft((error as? PinError.Locked)?.untilMs ?: 0L)
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (step == GateStep.NEW_CODE) {
                NewPin(onChosen = onCode) { confirming -> GateTitle(if (confirming) R.string.ob_pin_confirm else R.string.ob_pin_title) }
                return@Column
            }

            val rescuing = step == GateStep.RESCUE
            GateTitle(if (rescuing) R.string.rescue_title else R.string.pin_prompt)
            if (rescuing) Text(stringResource(R.string.rescue_prompt), textAlign = TextAlign.Center)
            when {
                secondsLeft > 0 -> Text(stringResource(R.string.pin_locked, secondsLeft), color = MaterialTheme.colorScheme.error)
                error is PinError.Wrong -> Text(stringResource(R.string.pin_wrong), color = MaterialTheme.colorScheme.error)
            }
            // Digits typed on one pad must not stay behind on the other.
            key(step) {
                PinPad(
                    onComplete = onCode,
                    enabled = secondsLeft == 0,
                    lengths = if (rescuing) RescueCode.LENGTH..RescueCode.LENGTH else Pin.LENGTHS,
                )
            }
            when {
                rescuing -> TextButton(onClick = { onStep(GateStep.CODE) }) { Text(stringResource(R.string.action_back)) }
                canRescue -> TextButton(onClick = { onStep(GateStep.RESCUE) }) { Text(stringResource(R.string.rescue_forgot)) }
            }
        }
    }
}

@Composable
private fun GateTitle(@StringRes title: Int) {
    Text(stringResource(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
fun HomeScreen(
    state: AssasState,
    apps: List<AppEntry>?,
    onSettle: (String, Boolean) -> Unit,
    onAwake: () -> Unit,
    onEnabled: (Boolean) -> Unit,
    onApps: () -> Unit,
    onRules: () -> Unit,
    onReport: () -> Unit,
    maker: PhoneMaker = PhoneMaker.of(),
    service: Boolean? = null,
) {
    val context = LocalContext.current
    var seenOn by rememberSaveable { mutableStateOf(context.isGuardServiceEnabled()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { seenOn = context.isGuardServiceEnabled() }
    val serviceOn = service ?: seenOn
    val today = state.onDay(Clock.today()).today

    ScreenScaffold(title = stringResource(R.string.parent_title)) { padding ->
        Body(padding) {
            SectionCard {
                Row(
                    Modifier.toggleable(value = state.enabled, role = Role.Switch, onValueChange = onEnabled),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(if (state.enabled) R.string.status_on else R.string.status_off),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Switch(checked = state.enabled, onCheckedChange = null)
                }
            }

            if (!serviceOn) {
                SectionCard(title = stringResource(R.string.service_off_title)) {
                    Text(stringResource(R.string.service_off_body))
                    Button(onClick = { context.openAccessibilitySettings() }) {
                        Text(stringResource(R.string.service_off_action))
                    }
                }
            }

            if (serviceOn && !state.keptAwake) AwakeCard(maker, onAwake)

            val fresh = state.newPackages.mapNotNull { pkg -> apps?.firstOrNull { it.packageName == pkg } }
            if (fresh.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.new_apps_title)) {
                    Text(stringResource(R.string.new_apps_body))
                    for (app in fresh) NewAppRow(app, onSettle)
                }
            }

            SectionCard(title = stringResource(R.string.today_title)) {
                val cap = state.rules.dailyCapMinutes
                Text(stringResource(R.string.today_minutes, today.earnedMinutes, cap))
                LinearProgressIndicator(
                    progress = { (today.earnedMinutes.toFloat() / cap).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp),
                    color = AssasColors.Green,
                    trackColor = AssasColors.Soft,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                )
                Text(stringResource(R.string.today_answers, today.right, today.asked))
                if (today.extraMinutes > 0) Text(stringResource(R.string.today_extra, today.extraMinutes))
            }

            NavCard(
                stringResource(R.string.nav_apps),
                stringResource(R.string.nav_apps_count, state.lockedPackages.size),
                onApps,
            )
            NavCard(stringResource(R.string.nav_rules), null, onRules)
            NavCard(stringResource(R.string.nav_report), null, onReport)
        }
    }
}

/** Once, after the setup: what this maker's phone needs so that it does not put the guard to sleep. */
@Composable
private fun AwakeCard(maker: PhoneMaker, onAwake: () -> Unit) {
    val context = LocalContext.current
    SectionCard(title = stringResource(R.string.awake_title)) {
        Text(stringResource(R.string.awake_body))
        stringArrayResource(maker.steps).forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i + 1}", fontWeight = FontWeight.Bold, color = AssasColors.Green)
                Text(step, Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { context.openAppDetails() }, Modifier.weight(1f)) { Text(stringResource(R.string.awake_open)) }
            OutlinedButton(onClick = onAwake, Modifier.weight(1f)) { Text(stringResource(R.string.awake_done)) }
        }
    }
}

@Composable
private fun NewAppRow(app: AppEntry, onSettle: (String, Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIcon(app)
            Text(app.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onSettle(app.packageName, true) }, Modifier.weight(1f)) {
                Text(stringResource(R.string.new_apps_keep))
            }
            OutlinedButton(onClick = { onSettle(app.packageName, false) }, Modifier.weight(1f)) {
                Text(stringResource(R.string.new_apps_free))
            }
        }
    }
}

@Composable
private fun NavCard(title: String, detail: String?, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun AppsScreen(apps: List<AppEntry>?, selected: Set<String>, onToggle: (String) -> Unit, onBack: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.nav_apps), onBack = onBack) { padding ->
        AppPickerList(apps, selected, onToggle, Modifier.fillMaxSize(), contentPadding = padding)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    state: AssasState,
    onRules: (Rules) -> Unit,
    onProtect: (Boolean) -> Unit,
    onLockNew: (Boolean) -> Unit,
    onGrade: (Grade) -> Unit,
    onNewPin: (String) -> Unit,
    rescueCode: String?,
    onMakeRescue: () -> Unit,
    onRescueWritten: () -> Unit,
    onBack: () -> Unit,
) {
    val rules = state.rules
    ScreenScaffold(title = stringResource(R.string.nav_rules), onBack = onBack) { padding ->
        Body(padding) {
            SectionCard {
                StepperRow(stringResource(R.string.rules_questions), rules.questionsPerUnlock, Rules.QUESTIONS_RANGE, 1) {
                    onRules(rules.copy(questionsPerUnlock = it))
                }
                StepperRow(stringResource(R.string.rules_minutes), rules.minutesPerUnlock, Rules.MINUTES_RANGE, 5) {
                    onRules(rules.copy(minutesPerUnlock = it))
                }
                StepperRow(stringResource(R.string.rules_cap), rules.dailyCapMinutes, Rules.CAP_RANGE, 15) {
                    onRules(rules.copy(dailyCapMinutes = it))
                }
            }

            SectionCard {
                SwitchRow(R.string.rules_protect, R.string.rules_protect_hint, state.protectSettings, onProtect)
                SwitchRow(R.string.rules_new, R.string.rules_new_hint, state.lockNewApps, onLockNew)
            }

            SectionCard {
                val night = rules.bedtime
                SwitchRow(R.string.rules_night, R.string.rules_night_hint, night.enabled) {
                    onRules(rules.copy(bedtime = night.copy(enabled = it)))
                }
                if (night.enabled) {
                    TimeRow(stringResource(R.string.rules_night_from), night.fromMinute) {
                        onRules(rules.copy(bedtime = night.copy(fromMinute = it)))
                    }
                    TimeRow(stringResource(R.string.rules_night_to), night.toMinute) {
                        onRules(rules.copy(bedtime = night.copy(toMinute = it)))
                    }
                }
            }

            SectionCard(title = stringResource(R.string.rules_grade)) {
                val names = stringArrayResource(R.array.grade_names)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Grade.entries.forEachIndexed { i, grade ->
                        FilterChip(selected = grade == state.grade, onClick = { onGrade(grade) }, label = { Text(names[i]) })
                    }
                }
            }

            SectionCard(title = stringResource(R.string.rules_language)) {
                LanguageChips(AppLanguage.current(), ::setAppLanguage)
            }

            ChangePinCard(onNewPin)
            RescueCard(rescueCode, onMakeRescue, onRescueWritten)
        }
    }
}

/** A rule that is on or off, with a line that says what it is for. */
@Composable
private fun SwitchRow(@StringRes title: Int, @StringRes hint: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.toggleable(value = on, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), fontWeight = FontWeight.Bold)
            Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium)
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

/** Changing the code happens in place: the pad opens inside the card, twice, then closes. */
@Composable
private fun ChangePinCard(onNewPin: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var changed by rememberSaveable { mutableStateOf(false) }

    SectionCard {
        if (open) {
            NewPin(onChosen = { onNewPin(it); open = false; changed = true }) { confirming ->
                Text(stringResource(if (confirming) R.string.ob_pin_confirm else R.string.ob_pin_title), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { open = false }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_cancel))
            }
        } else {
            OutlinedButton(onClick = { open = true; changed = false }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.rules_change_pin))
            }
            if (changed) Text(stringResource(R.string.rules_pin_changed))
        }
    }
}

/** A new rescue code, for a parent who lost the old one. It also shows in place, until it is written down. */
@Composable
private fun RescueCard(digits: String?, onMake: () -> Unit, onWritten: () -> Unit) {
    SectionCard(title = stringResource(R.string.rescue_title)) {
        Text(stringResource(R.string.rescue_body))
        if (digits == null) {
            OutlinedButton(onClick = onMake, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rescue_new)) }
        } else {
            RescueDigits(digits)
            Button(onClick = onWritten, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rescue_written)) }
        }
    }
}

@Composable
fun ReportScreen(state: AssasState, onBack: () -> Unit) {
    val current = state.onDay(Clock.today())
    ScreenScaffold(title = stringResource(R.string.nav_report), onBack = onBack) { padding ->
        Body(padding) {
            SectionCard(title = stringResource(R.string.report_days)) {
                val week = state.week(Clock.today())
                val asked = week.sumOf { it.asked }
                WeekChart(week)
                if (asked > 0) Text(stringResource(R.string.today_answers, week.sumOf { it.right }, asked))
            }

            SectionCard(title = stringResource(R.string.report_today)) {
                val labels = mapOf(
                    Subject.MATH to R.string.subject_math,
                    Subject.FRENCH to R.string.subject_french,
                    Subject.ARABIC to R.string.subject_arabic,
                    Subject.SCIENCE to R.string.subject_science,
                )
                if (current.today.asked == 0) Text(stringResource(R.string.report_empty))
                for ((subject, label) in labels) {
                    val tally = current.today.bySubject[subject] ?: continue
                    Row {
                        Text(stringResource(label), Modifier.weight(1f))
                        Text(stringResource(R.string.report_tally, tally.right, tally.asked), fontWeight = FontWeight.Bold)
                    }
                }
            }

            SectionCard(title = stringResource(R.string.report_mistakes)) {
                if (current.mistakes.isEmpty()) Text(stringResource(R.string.report_empty))
                for (mistake in current.mistakes.take(12)) {
                    // Shown as asked: Arabic, French or figures, each in its own direction.
                    val direction = mistake.subject.textDirection()
                    Column {
                        Text(
                            mistake.prompt,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = direction),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            mistake.answer,
                            fontWeight = FontWeight.Bold,
                            color = AssasColors.Green,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = direction),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

        }
    }
}
