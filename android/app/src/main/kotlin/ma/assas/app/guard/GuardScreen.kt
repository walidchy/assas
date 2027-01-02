package ma.assas.app.guard

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ma.assas.app.R
import ma.assas.app.ui.Alley
import ma.assas.app.ui.AssasColors
import ma.assas.app.ui.Door
import ma.assas.app.ui.GuardMood
import ma.assas.app.ui.PinPad
import ma.assas.app.ui.clockText
import ma.assas.app.util.Clock
import ma.assas.core.model.Subject
import ma.assas.core.quiz.Outcome

@Composable
fun GuardScreen(
    ui: GuardUi,
    onStart: () -> Unit,
    onAnswer: (Int) -> Unit,
    onNext: () -> Unit,
    onPin: (String) -> Unit,
    onParent: () -> Unit,
    onExtra: (Int) -> Unit,
    onLeave: () -> Unit,
) {
    val mood = when (ui) {
        is GuardUi.Asking -> when (ui.quiz.outcome) {
            Outcome.Correct -> GuardMood.HAPPY
            is Outcome.Wrong -> GuardMood.NO
            null -> GuardMood.ASKING
        }
        is GuardUi.Passed -> GuardMood.LAUGH
        is GuardUi.ParentPin -> if (ui.accepted) GuardMood.HAPPY else GuardMood.ASKING
        GuardUi.ExtraTime -> GuardMood.HAPPY
        is GuardUi.Night -> GuardMood.SLEEPY
        else -> GuardMood.STERN
    }

    val sky = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    // Questions and the number pad need the room more than the alley does.
    val alley by animateDpAsState(
        when {
            ui is GuardUi.ParentPin && !ui.accepted -> 190.dp
            ui is GuardUi.Asking -> 236.dp
            else -> 290.dp
        },
        label = "alley",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(AssasColors.Night)
            .drawBehind { drawRect(AssasColors.Street, topLeft = Offset(0f, size.height / 2)) }
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Alley(
            mood = mood,
            door = doorOf(ui),
            modifier = Modifier
                .fillMaxWidth()
                .height(sky + alley),
            statusBar = sky,
        )

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .background(AssasColors.Street)
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp)
                .fillMaxWidth()
                .widthIn(max = 520.dp),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    stringResource(R.string.guard_name),
                    color = AssasColors.Cream,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AssasColors.Green)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                )
                when (ui) {
                    GuardUi.Loading -> Unit
                    is GuardUi.Intro -> {
                        Intro(ui, onStart, onLeave)
                        ParentLink(onParent)
                    }
                    is GuardUi.Asking -> Asking(ui, onAnswer, onNext)
                    is GuardUi.Passed ->
                        Speech(stringResource(if (ui.fromParent) R.string.guard_extra_pass else R.string.guard_pass, ui.minutes))
                    is GuardUi.CapReached -> {
                        Speech(stringResource(R.string.guard_cap, ui.earnedMinutes))
                        PrimaryButton(stringResource(R.string.action_ok), onLeave)
                        ParentLink(onParent)
                    }
                    is GuardUi.Night -> {
                        Speech(stringResource(R.string.guard_night, clockText(ui.untilMinute)))
                        PrimaryButton(stringResource(R.string.action_ok), onLeave)
                        ParentLink(onParent)
                    }
                    is GuardUi.ParentPin -> ParentPin(ui, onPin, onLeave)
                    GuardUi.ExtraTime -> ExtraTime(onExtra, onLeave)
                }
            }
        }
    }
}

/** The door behind him: a bolt for each question, off one by one as the answers come. */
private fun doorOf(ui: GuardUi): Door = when (ui) {
    is GuardUi.Intro -> Door(ui.questions)
    is GuardUi.Asking -> Door(ui.quiz.needed, ui.quiz.correct)
    is GuardUi.Passed -> Door(SHUT, SHUT, open = true)
    is GuardUi.ParentPin -> if (ui.accepted) Door(SHUT, SHUT, open = true) else Door(SHUT)
    else -> Door(SHUT)
}

private const val SHUT = 3

/** What the guard says. Announced by screen readers each time it changes. */
@Composable
private fun Speech(text: String) {
    Text(
        text,
        fontSize = 20.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = AssasColors.Led,
            contentColor = AssasColors.OnLed,
            disabledContainerColor = AssasColors.Soft,
            disabledContentColor = AssasColors.Ink,
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
    ) { Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun QuietButton(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = AssasColors.Ink),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) { Text(label, fontSize = 16.sp) }
}

/** A small way in for a parent who stands next to the child. */
@Composable
private fun ParentLink(onParent: () -> Unit) {
    TextButton(
        onClick = onParent,
        colors = ButtonDefaults.textButtonColors(contentColor = AssasColors.Stripe),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) { Text(stringResource(R.string.guard_parent)) }
}

@Composable
private fun ExtraTime(onExtra: (Int) -> Unit, onLeave: () -> Unit) {
    Speech(stringResource(R.string.guard_extra_title))
    for (minutes in EXTRA_MINUTES) {
        PrimaryButton(stringResource(R.string.guard_extra_minutes, minutes), { onExtra(minutes) })
    }
    QuietButton(stringResource(R.string.action_back), onLeave)
}

private val EXTRA_MINUTES = listOf(15, 30, 60)

@Composable
private fun Intro(ui: GuardUi.Intro, onStart: () -> Unit, onLeave: () -> Unit) {
    val stops = stringArrayResource(R.array.guard_stop)
    val pick by remember { mutableIntStateOf(stops.indices.random()) }
    val first = if (ui.timeUp) stringResource(R.string.guard_time_up, ui.minutes) else stops[pick]
    Speech(first + " " + stringResource(R.string.guard_intro, ui.questions, ui.minutes))
    PrimaryButton(stringResource(R.string.guard_start), onStart)
    QuietButton(stringResource(R.string.guard_not_now), onLeave)
}

@Composable
private fun Asking(ui: GuardUi.Asking, onAnswer: (Int) -> Unit, onNext: () -> Unit) {
    val quiz = ui.quiz
    val q = quiz.current
    val outcome = quiz.outcome
    val direction = q.subject.textDirection()
    val praise = stringArrayResource(R.array.guard_praise)

    Speech(
        when (outcome) {
            null -> stringResource(R.string.guard_progress, (quiz.correct + 1).coerceAtMost(quiz.needed), quiz.needed)
            Outcome.Correct -> praise[quiz.correct % praise.size]
            is Outcome.Wrong -> stringResource(R.string.guard_wrong, isolate(q.answer))
        },
    )

    Text(
        q.prompt,
        fontSize = 26.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineSmall.copy(textDirection = direction),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in q.choices.indices.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (i in row) {
                    val isRight = i == q.answerIndex
                    val picked = (outcome as? Outcome.Wrong)?.pickedIndex == i
                    val colors = when {
                        outcome != null && isRight -> AssasColors.Led to AssasColors.OnLed
                        picked -> AssasColors.Wrong to Color.White
                        else -> AssasColors.Green to AssasColors.Cream
                    }
                    Button(
                        onClick = { onAnswer(i) },
                        enabled = outcome == null,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.first,
                            contentColor = colors.second,
                            disabledContainerColor = colors.first,
                            disabledContentColor = colors.second,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 60.dp),
                    ) {
                        Text(
                            q.choices[i],
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = direction),
                        )
                    }
                }
            }
        }
    }

    if (outcome is Outcome.Wrong) {
        q.explanation?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = direction),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val secondsLeft = rememberSecondsLeft(ui.nextAtMs)
        PrimaryButton(
            if (secondsLeft > 0) stringResource(R.string.guard_read, secondsLeft) else stringResource(R.string.guard_continue),
            onNext,
            enabled = secondsLeft == 0,
        )
    }
}

@Composable
private fun ParentPin(ui: GuardUi.ParentPin, onPin: (String) -> Unit, onLeave: () -> Unit) {
    if (ui.accepted) {
        Speech(stringResource(R.string.guard_pin_ok))
        return
    }
    val lockedUntil = (ui.error as? PinError.Locked)?.untilMs ?: 0L
    val secondsLeft = rememberSecondsLeft(lockedUntil)

    Speech(stringResource(R.string.guard_pin_title))
    Text(
        when {
            secondsLeft > 0 -> stringResource(R.string.pin_locked, secondsLeft)
            ui.error is PinError.Wrong -> stringResource(R.string.pin_wrong)
            else -> stringResource(if (ui.atDoor) R.string.guard_pin_extra else R.string.guard_pin_body)
        },
        color = if (ui.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        PinPad(onComplete = onPin, enabled = secondsLeft == 0)
    }
    QuietButton(stringResource(R.string.action_back), onLeave)
}

/**
 * Questions are written in the language they are taught in, so the text picks its own direction.
 * Arithmetic has no letters to go by and must always read left to right: 7 × 8 = ?
 */
fun Subject.textDirection(): TextDirection =
    if (this == Subject.MATH) TextDirection.Ltr else TextDirection.Content

/** Keeps a French or numeric answer in one piece when it sits inside an Arabic sentence. */
private fun isolate(text: String) = "\u2068$text\u2069"

/** Counts down to [untilMs], one tick per second; 0 when the wait is over. */
@Composable
fun rememberSecondsLeft(untilMs: Long): Int {
    var now by remember { mutableLongStateOf(Clock.nowMs()) }
    LaunchedEffect(untilMs) {
        now = Clock.nowMs()
        while (now < untilMs) {
            delay(500)
            now = Clock.nowMs()
        }
    }
    return if (untilMs > now) ((untilMs - now + 999) / 1000).toInt() else 0
}
