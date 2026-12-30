package ma.assas.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.assas.app.R
import ma.assas.core.security.Pin

/**
 * A number pad for the parents' code. Digits never appear on screen, only dots.
 * [onComplete] fires when OK is tapped with a code of valid length; the pad then clears itself.
 */
@Composable
fun PinPad(
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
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
            repeat(Pin.MAX_LENGTH) { i ->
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
                            Key(digit.toString(), enabled && typed.length < Pin.MAX_LENGTH, Modifier.weight(1f)) {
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

                    Key("0", enabled && typed.length < Pin.MAX_LENGTH, Modifier.weight(1f)) { typed += "0" }

                    TextButton(
                        onClick = {
                            val pin = typed
                            typed = ""
                            onComplete(pin)
                        },
                        enabled = enabled && Pin.isValidFormat(typed),
                        colors = ButtonDefaults.textButtonColors(contentColor = AssasColors.Green),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.action_ok), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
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
