package ma.assas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.assas.app.R
import ma.assas.core.security.Pin
import ma.assas.core.security.RescueCode

/**
 * A number pad for a parent's code. Digits never appear on screen, only dots.
 * [onComplete] fires when OK is tapped with as many digits as [lengths] allows; the pad then clears itself.
 */
@Composable
fun PinPad(
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lengths: IntRange = Pin.LENGTHS,
) {
    var typed by rememberSaveable { mutableStateOf("") }
    val dotsLabel = stringResource(R.string.pin_prompt)

    Column(modifier.widthIn(max = 320.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier
                .height(28.dp)
                .semantics { contentDescription = "$dotsLabel: ${typed.length}" },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(lengths.last) { i ->
                val filled = i < typed.length
                Box(
                    Modifier
                        .size(if (filled) 16.dp else 12.dp)
                        .clip(CircleShape)
                        .background(if (filled) AssasColors.Green else AssasColors.Stripe.copy(alpha = 0.3f)),
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        // A phone keypad reads left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in listOf("123", "456", "789")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (digit in row) {
                            Key(digit.toString(), enabled && typed.length < lengths.last, Modifier.weight(1f)) {
                                typed += digit
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { typed = typed.dropLast(1) },
                        enabled = enabled && typed.isNotEmpty(),
                        colors = ButtonDefaults.textButtonColors(contentColor = AssasColors.Green),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.pin_delete)) }

                    Key("0", enabled && typed.length < lengths.last, Modifier.weight(1f)) { typed += "0" }

                    TextButton(
                        onClick = {
                            val pin = typed
                            typed = ""
                            onComplete(pin)
                        },
                        enabled = enabled && typed.length in lengths,
                        colors = ButtonDefaults.textButtonColors(contentColor = AssasColors.Green),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.action_ok), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

/**
 * Choosing a code: typed once, then once more, because the digits never show.
 * [heading] says which of the two rounds it is.
 */
@Composable
fun ColumnScope.NewPin(onChosen: (String) -> Unit, heading: @Composable (confirming: Boolean) -> Unit) {
    var first by rememberSaveable { mutableStateOf<String?>(null) }
    var mismatch by rememberSaveable { mutableStateOf(false) }

    heading(first != null)
    if (mismatch) Text(stringResource(R.string.ob_pin_mismatch), color = MaterialTheme.colorScheme.error)
    PinPad(
        onComplete = { pin ->
            when (first) {
                null -> { first = pin; mismatch = false }
                pin -> onChosen(pin)
                else -> { first = null; mismatch = true }
            }
        },
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
}

/** The digits of a rescue code, in two groups so that they are easy to copy by hand. */
@Composable
fun RescueDigits(digits: String?) {
    Text(
        digits?.chunked(RescueCode.LENGTH / 2)?.joinToString("  ").orEmpty(),
        style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Ltr),
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AssasColors.Soft)
            .padding(vertical = 16.dp),
    )
}

@Composable
private fun Key(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = AssasColors.Soft, contentColor = AssasColors.Ink),
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.6f),
    ) {
        Text(label, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}
