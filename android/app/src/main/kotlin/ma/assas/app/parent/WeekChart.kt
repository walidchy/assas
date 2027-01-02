package ma.assas.app.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ma.assas.app.R
import ma.assas.app.ui.AssasColors
import ma.assas.core.state.DayLog
import java.time.LocalDate
import java.time.format.TextStyle

private val TALL = 96.dp

/**
 * Seven days as seven columns: the minutes the child earned, and on top of them the ones a parent gave.
 * The newest day stands at the end of the line, left in Darija and right in French and English.
 */
@Composable
fun WeekChart(days: List<DayLog>, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val most = days.maxOf { it.earnedMinutes + it.extraMinutes }.coerceAtLeast(30)

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            for (day in days) {
                val name = LocalDate.parse(day.date).dayOfWeek
                val played = day.earnedMinutes + day.extraMinutes
                val spoken = name.getDisplayName(TextStyle.FULL, locale) + ", " +
                    stringResource(R.string.report_day_row, day.date, played, day.right, day.asked)
                Column(
                    Modifier
                        .weight(1f)
                        .clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(if (played > 0) "$played" else "", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp)),
                    ) {
                        Part(day.extraMinutes, most, AssasColors.Gold)
                        Part(day.earnedMinutes, most, AssasColors.Green)
                        if (played == 0) Box(Modifier.fillMaxWidth().height(4.dp).background(AssasColors.Soft))
                    }
                    Text(name.getDisplayName(TextStyle.NARROW_STANDALONE, locale), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (days.any { it.extraMinutes > 0 }) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Key(AssasColors.Green, stringResource(R.string.report_earned))
                Key(AssasColors.Gold, stringResource(R.string.report_given))
            }
        }
    }
}

@Composable
private fun Part(minutes: Int, most: Int, color: Color) {
    if (minutes > 0) Box(Modifier.fillMaxWidth().height(TALL * minutes / most).background(color))
}

@Composable
private fun Key(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.padding(start = 6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
