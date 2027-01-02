package ma.assas.core.state

import kotlinx.serialization.Serializable
import ma.assas.core.model.Grade
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import ma.assas.core.security.Pin
import ma.assas.core.security.PinLockout
import ma.assas.core.security.PinRecord
import ma.assas.core.security.RescueCode
import java.time.LocalDate

/** The hours of the night, in minutes since midnight. The end may come after midnight, and usually does. */
@Serializable
data class Bedtime(
    val enabled: Boolean = false,
    val fromMinute: Int = 21 * 60,
    val toMinute: Int = 7 * 60,
) {
    fun covers(minuteOfDay: Int): Boolean = enabled && when {
        fromMinute == toMinute -> false
        fromMinute < toMinute -> minuteOfDay in fromMinute until toMinute
        else -> minuteOfDay >= fromMinute || minuteOfDay < toMinute
    }

    fun normalized(): Bedtime = copy(fromMinute = fromMinute.mod(DAY_MINUTES), toMinute = toMinute.mod(DAY_MINUTES))

    companion object {
        const val DAY_MINUTES = 24 * 60
    }
}

/** The rules a parent sets. Values are kept inside sane bounds by [normalized]. */
@Serializable
data class Rules(
    val questionsPerUnlock: Int = 3,
    val minutesPerUnlock: Int = 15,
    val dailyCapMinutes: Int = 60,
    val bedtime: Bedtime = Bedtime(),
) {
    fun normalized(): Rules = copy(
        questionsPerUnlock = questionsPerUnlock.coerceIn(QUESTIONS_RANGE),
        minutesPerUnlock = minutesPerUnlock.coerceIn(MINUTES_RANGE),
        dailyCapMinutes = dailyCapMinutes.coerceIn(CAP_RANGE),
        bedtime = bedtime.normalized(),
    )

    companion object {
        val QUESTIONS_RANGE = 1..10
        val MINUTES_RANGE = 5..60
        val CAP_RANGE = 15..240
    }
}

@Serializable
data class Tally(val asked: Int = 0, val right: Int = 0)

/** What happened on one calendar day. [date] is ISO (2026-12-30); empty means "no day yet". */
@Serializable
data class DayLog(
    val date: String,
    val earnedMinutes: Int = 0,
    val unlocks: Int = 0,
    val bySubject: Map<Subject, Tally> = emptyMap(),
    /** Minutes a parent gave at the door, on top of the earned ones. */
    val extraMinutes: Int = 0,
) {
    val asked: Int get() = bySubject.values.sumOf { it.asked }
    val right: Int get() = bySubject.values.sumOf { it.right }
}

/** A question the child got wrong, kept so the parent knows what to revise. */
@Serializable
data class Mistake(
    val subject: Subject,
    val prompt: String,
    val answer: String,
    val atMs: Long,
)

/**
 * Everything the app remembers, in one value saved on the phone and nowhere else.
 * All changes go through the functions below so the service, the guard screen and
 * the parent screens can never disagree.
 */
@Serializable
data class AssasState(
    val schema: Int = 1,
    val onboarded: Boolean = false,
    val enabled: Boolean = true,
    val pin: PinRecord? = null,
    /** Lets a parent who forgot the PIN choose a new one. */
    val rescue: PinRecord? = null,
    val pinFailures: Int = 0,
    val pinLockedUntilMs: Long = 0,
    /** A parent who just typed the PIN may use protected system screens until this time. */
    val parentUntilMs: Long = 0,
    val grade: Grade = Grade.P4,
    val lockedPackages: Set<String> = emptySet(),
    /** Lock what gets installed after the setup until a parent has looked at it. */
    val lockNewApps: Boolean = true,
    /** New apps that no parent has looked at yet, newest first. */
    val newPackages: List<String> = emptyList(),
    /** Also ask the PIN before system settings and uninstall screens. */
    val protectSettings: Boolean = true,
    val rules: Rules = Rules(),
    /** The locked apps stay open until this time. */
    val unlockedUntilMs: Long = 0,
    /** A parent opened the door until this time, whatever the day's limit and the night say. */
    val extraUntilMs: Long = 0,
    val today: DayLog = DayLog(date = ""),
    /** Past days, newest first. */
    val history: List<DayLog> = emptyList(),
    /** Newest first. */
    val mistakes: List<Mistake> = emptyList(),
    val recentQuestionIds: List<String> = emptyList(),
    /** The parent followed the steps that keep the phone from putting the guard to sleep. */
    val keptAwake: Boolean = false,
) {
    fun isUnlocked(nowMs: Long): Boolean = nowMs < unlockedUntilMs

    fun isExtraTime(nowMs: Long): Boolean = nowMs < extraUntilMs

    fun isParentSession(nowMs: Long): Boolean = nowMs < parentUntilMs

    fun minutesLeftToday(): Int = (rules.dailyCapMinutes - today.earnedMinutes).coerceAtLeast(0)

    fun canEarnMore(): Boolean = today.earnedMinutes + rules.minutesPerUnlock <= rules.dailyCapMinutes

    companion object {
        const val HISTORY_DAYS = 14
        const val MAX_MISTAKES = 30
        const val MAX_RECENT_QUESTIONS = 40
        const val MAX_NEW_PACKAGES = 20
        const val PARENT_SESSION_MS = 5 * 60_000L
    }
}

/** Starts a new day's log when the date changed, filing the old one in history. */
fun AssasState.onDay(date: String): AssasState {
    if (today.date == date) return this
    val past = if (today.date.isEmpty()) history else (listOf(today) + history).take(AssasState.HISTORY_DAYS)
    return copy(today = DayLog(date = date), history = past)
}

/** An app was installed. Without this, a child who finds his games locked installs another one. */
fun AssasState.onInstalled(packageName: String): AssasState {
    if (!onboarded || !lockNewApps || packageName in lockedPackages) return this
    return copy(
        lockedPackages = lockedPackages + packageName,
        newPackages = (listOf(packageName) + newPackages).distinct().take(AssasState.MAX_NEW_PACKAGES),
    )
}

/** An app left the phone: forget it, so that it counts as new if it comes back. */
fun AssasState.onRemoved(packageName: String): AssasState =
    copy(lockedPackages = lockedPackages - packageName, newPackages = newPackages - packageName)

/** A parent has looked at a new app and decides whether it stays locked. */
fun AssasState.settleNew(packageName: String, locked: Boolean): AssasState = copy(
    newPackages = newPackages - packageName,
    lockedPackages = if (locked) lockedPackages + packageName else lockedPackages - packageName,
)

/** The last seven days up to [date], oldest first. A day without play is there too, and empty. */
fun AssasState.week(date: String): List<DayLog> {
    val now = onDay(date)
    val known = (now.history + now.today).associateBy { it.date }
    val last = LocalDate.parse(date)
    return (6L downTo 0L).map { back ->
        val day = last.minusDays(back).toString()
        known[day] ?: DayLog(date = day)
    }
}

fun AssasState.recordAnswer(date: String, question: Question, correct: Boolean, nowMs: Long): AssasState {
    val s = onDay(date)
    val old = s.today.bySubject[question.subject] ?: Tally()
    val tally = old.copy(asked = old.asked + 1, right = old.right + if (correct) 1 else 0)
    val newMistakes = if (correct) s.mistakes else {
        val m = Mistake(question.subject, question.prompt, question.answer, nowMs)
        (listOf(m) + s.mistakes.filterNot { it.prompt == m.prompt }).take(AssasState.MAX_MISTAKES)
    }
    return s.copy(
        today = s.today.copy(bySubject = s.today.bySubject + (question.subject to tally)),
        mistakes = newMistakes,
        recentQuestionIds = (listOf(question.id) + s.recentQuestionIds.filterNot { it == question.id })
            .take(AssasState.MAX_RECENT_QUESTIONS),
    )
}

/** The child passed the quiz: open the locked apps for the agreed minutes. */
fun AssasState.grantUnlock(date: String, nowMs: Long): AssasState {
    val s = onDay(date)
    val minutes = s.rules.minutesPerUnlock
    return s.copy(
        unlockedUntilMs = nowMs + minutes * 60_000L,
        today = s.today.copy(earnedMinutes = s.today.earnedMinutes + minutes, unlocks = s.today.unlocks + 1),
    )
}

/** A parent at the door gives [minutes] more. It counts for the report, not for the day's limit. */
fun AssasState.grantExtra(date: String, minutes: Int, nowMs: Long): AssasState {
    val s = onDay(date)
    return s.copy(
        extraUntilMs = nowMs + minutes * 60_000L,
        today = s.today.copy(extraMinutes = s.today.extraMinutes + minutes),
    )
}

sealed interface PinResult {
    data object Ok : PinResult
    data object Wrong : PinResult
    data class Locked(val untilMs: Long) : PinResult
    data object NoPinSet : PinResult
}

/**
 * Checks a typed PIN and returns the new state together with the verdict. With [openSession] the
 * protected system screens open for a while too; at the door of an app they stay shut.
 */
fun AssasState.tryPin(typed: String, nowMs: Long, openSession: Boolean = true): Pair<AssasState, PinResult> {
    val record = pin ?: return this to PinResult.NoPinSet
    val (next, result) = trySecret(nowMs) { Pin.matches(typed, record) }
    val opened = result == PinResult.Ok && openSession
    return (if (opened) next.copy(parentUntilMs = nowMs + AssasState.PARENT_SESSION_MS) else next) to result
}

/** Checks a typed rescue code. It opens nothing by itself: the parent then chooses a new PIN. */
fun AssasState.tryRescue(typed: String, nowMs: Long): Pair<AssasState, PinResult> =
    trySecret(nowMs) { rescue != null && RescueCode.matches(typed, rescue) }

/** One try. Misses count together whichever secret was typed, so the second one is no way around the wait. */
private inline fun AssasState.trySecret(nowMs: Long, matches: () -> Boolean): Pair<AssasState, PinResult> {
    if (nowMs < pinLockedUntilMs) return this to PinResult.Locked(pinLockedUntilMs)
    if (matches()) return copy(pinFailures = 0, pinLockedUntilMs = 0) to PinResult.Ok
    val failures = pinFailures + 1
    val lockMs = PinLockout.lockDurationMs(failures)
    val next = copy(pinFailures = failures, pinLockedUntilMs = if (lockMs > 0) nowMs + lockMs else 0)
    return next to if (lockMs > 0) PinResult.Locked(next.pinLockedUntilMs) else PinResult.Wrong
}
