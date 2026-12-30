package ma.assas.core.rules

import ma.assas.core.state.AssasState
import ma.assas.core.state.onDay

/** What the guard does when an app comes to the front. */
enum class GateDecision {
    /** Nothing to do. */
    ALLOW,

    /** A locked app: ask school questions before it opens. */
    ASK_QUESTIONS,

    /** A locked app, but today's play time is used up. */
    DAILY_CAP_REACHED,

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
        ownPackage: String,
        protectedPackages: Set<String>,
    ): GateDecision {
        if (!state.onboarded || !state.enabled) return GateDecision.ALLOW
        if (packageName == ownPackage) return GateDecision.ALLOW

        if (state.protectSettings && packageName in protectedPackages) {
            return if (state.isParentSession(nowMs)) GateDecision.ALLOW else GateDecision.REQUIRE_PIN
        }

        if (packageName !in state.lockedPackages) return GateDecision.ALLOW
        if (state.isUnlocked(nowMs)) return GateDecision.ALLOW

        return if (state.onDay(date).canEarnMore()) GateDecision.ASK_QUESTIONS else GateDecision.DAILY_CAP_REACHED
    }
}
