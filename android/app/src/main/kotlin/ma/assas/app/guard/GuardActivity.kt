package ma.assas.app.guard

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ma.assas.app.container
import ma.assas.app.ui.GuardTheme
import ma.assas.app.util.goHome
import ma.assas.core.rules.GateDecision

/**
 * The guard in front of a locked app. It closes only when the child has passed the quiz
 * (or a parent typed the code); any other way out leads to the home screen, never into the app.
 */
class GuardActivity : AppCompatActivity() {

    private val viewModel: GuardViewModel by viewModels {
        viewModelFactory { initializer { GuardViewModel(container) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // It is always night in the alley: light icons, whatever the phone's theme.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        viewModel.show(decisionOf(intent))

        setContent {
            GuardTheme {
                val ui by viewModel.ui.collectAsStateWithLifecycle()
                val release by viewModel.release.collectAsStateWithLifecycle()

                LaunchedEffect(release) { if (release) finish() }
                BackHandler { stepBack() }

                GuardScreen(
                    ui = ui,
                    onStart = viewModel::startQuiz,
                    onAnswer = viewModel::answer,
                    onNext = viewModel::nextQuestion,
                    onPin = viewModel::submitPin,
                    onParent = viewModel::askParent,
                    onExtra = viewModel::giveExtra,
                    onLeave = ::stepBack,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.show(decisionOf(intent))
    }

    // What a parent opened with the code closes when he leaves. The stop alone comes too late: a child
    // can be back before it. The service calling again is no leaving, its intent says so.
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        viewModel.backToDoor()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.backToDoor()
    }

    /** From the parents' pad back to the door, and from the door to the home screen. */
    private fun stepBack() {
        if (viewModel.backToDoor()) return
        goHome()
        finish()
    }

    private fun decisionOf(intent: Intent): GateDecision =
        intent.getStringExtra(EXTRA_DECISION)
            ?.let { name -> GateDecision.entries.firstOrNull { it.name == name } }
            ?: GateDecision.ASK_QUESTIONS

    companion object {
        private const val EXTRA_DECISION = "decision"
        private const val EXTRA_PACKAGE = "package"

        fun intent(context: Context, lockedPackage: String, decision: GateDecision): Intent =
            Intent(context, GuardActivity::class.java)
                // The child did not choose to leave the app. Without this flag a video app would think so
                // and shrink into a floating window that goes on playing beside the guard.
                .addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                .putExtra(EXTRA_PACKAGE, lockedPackage)
                .putExtra(EXTRA_DECISION, decision.name)
    }
}
