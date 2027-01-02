package ma.assas.core.rules

import ma.assas.core.state.AssasState
import ma.assas.core.state.Bedtime
import ma.assas.core.state.onDay

/** What the guard does when an app comes to the front. */
enum class GateDecision {
    /** Nothing to do. */
    ALLOW,

    /** A locked app: ask school questions before it opens. */
    ASK_QUESTIONS,

    /** A locked app, but today's play time is used up. */
    DAILY_CAP_REACHED,

    /** A locked app at night: no answer opens it before the morning. */
    BEDTIME,

    /** A protected system screen: only the parent PIN opens it. */
    REQUIRE_PIN,
}

/** The single place that decides whether an app may be used right now. */
object Gate {

    fun decide(
        state: AssasState,
        packageName: String,
        nowMs: Long,
        date: String,
        minuteOfDay: Int,
        ownPackage: String,
        protectedPackages: Set<String>,
        neverLocked: Set<String>,
    ): GateDecision {
        if (!state.onboarded || !state.enabled) return GateDecision.ALLOW
        if (packageName == ownPackage) return GateDecision.ALLOW

        if (state.protectSettings && packageName in protectedPackages) {
            return if (state.isParentSession(nowMs)) GateDecision.ALLOW else GateDecision.REQUIRE_PIN
        }

        // Whatever the list says: a child can always call, and always walk away to the home screen.
        if (packageName !in state.lockedPackages || packageName in neverLocked) return GateDecision.ALLOW
        if (state.isExtraTime(nowMs)) return GateDecision.ALLOW
        // The night ends play time that was earned before it.
        if (state.rules.bedtime.covers(minuteOfDay)) return GateDecision.BEDTIME
        if (state.isUnlocked(nowMs)) return GateDecision.ALLOW

        return if (state.onDay(date).canEarnMore()) GateDecision.ASK_QUESTIONS else GateDecision.DAILY_CAP_REACHED
    }

    /**
     * Whether the guard sends the phone to its home screen when he takes his place. After a restart the system
     * calls him some seconds late and cannot say which app was opened meanwhile: from the home screen on,
     * whoever opens it again meets him.
     */
    fun startsFromHome(state: AssasState, nowMs: Long, sinceStartMs: Long): Boolean =
        sinceStartMs < JUST_STARTED_MS && state.onboarded && state.enabled &&
            state.lockedPackages.isNotEmpty() && !state.isParentSession(nowMs)

    private const val JUST_STARTED_MS = 5 * 60_000L

    /**
     * How long until the answer of [decide] can change by itself, or null when it cannot:
     * the end of earned or given minutes or of a parent's session, and the start of the night.
     */
    fun msUntilChange(state: AssasState, nowMs: Long, msOfDay: Long): Long? {
        val ends = listOf(state.unlockedUntilMs, state.extraUntilMs, state.parentUntilMs).map { it - nowMs }.filter { it > 0 }
        val bedtime = state.rules.bedtime
        val night = if (bedtime.enabled) (bedtime.fromMinute * MINUTE_MS - msOfDay).mod(Bedtime.DAY_MINUTES * MINUTE_MS) else null
        return (ends + listOfNotNull(night?.takeIf { it > 0 })).minOrNull()
    }

    private const val MINUTE_MS = 60_000L
}
