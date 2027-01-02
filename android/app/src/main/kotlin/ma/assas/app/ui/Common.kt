package ma.assas.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import ma.assas.app.R
import ma.assas.app.data.AppEntry
import ma.assas.app.util.AppLanguage
import ma.assas.core.state.Bedtime
import java.util.Locale

/** A page of the parents' side: coloured bar with a title, and an optional way back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (onBack != null) {
                        TextButton(onClick = onBack) {
                            Text(stringResource(R.string.action_back), color = AssasColors.Cream)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AssasColors.Wall,
                    titleContentColor = AssasColors.Cream,
                ),
            )
        },
        content = content,
    )
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = AssasColors.Card, contentColor = AssasColors.Ink),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

/** The list of installed apps with a tick for each one the guard watches. */
@Composable
fun AppPickerList(
    apps: List<AppEntry>?,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    if (apps == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    LazyColumn(modifier, contentPadding = contentPadding) {
        items(apps, key = { it.packageName }) { app ->
            val checked = app.packageName in selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .toggleable(value = checked, role = Role.Checkbox) { onToggle(app.packageName) }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app)
                Spacer(Modifier.width(14.dp))
                Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Checkbox(checked = checked, onCheckedChange = null)
            }
        }
    }
}

@Composable
fun AppIcon(app: AppEntry) {
    val icon = remember(app.packageName) { app.icon?.toBitmap(96, 96)?.asImageBitmap() }
    if (icon != null) Image(icon, contentDescription = null, Modifier.size(40.dp)) else Spacer(Modifier.size(40.dp))
}

/** A number with minus and plus buttons, kept between [range] bounds. */
@Composable
fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalButton(onClick = { onChange(value - step) }, enabled = value - step >= range.first) {
            Text("−", fontWeight = FontWeight.Bold)
        }
        Text(
            value.toString(),
            Modifier.padding(horizontal = 14.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalButton(onClick = { onChange(value + step) }, enabled = value + step <= range.last) {
            Text("+", fontWeight = FontWeight.Bold)
        }
    }
}

/** An hour of the day as a clock shows it, 21:30, from minutes since midnight. */
fun clockText(minuteOfDay: Int): String = "%02d:%02d".format(Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60)

/** An hour of the day that moves by half hours and goes on past midnight. */
@Composable
fun TimeRow(label: String, minuteOfDay: Int, onChange: (Int) -> Unit) {
    fun moved(by: Int) = (minuteOfDay + by).mod(Bedtime.DAY_MINUTES)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalButton(onClick = { onChange(moved(-HALF_HOUR)) }) { Text("−", fontWeight = FontWeight.Bold) }
        Text(
            clockText(minuteOfDay),
            Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalButton(onClick = { onChange(moved(HALF_HOUR)) }) { Text("+", fontWeight = FontWeight.Bold) }
    }
}

private const val HALF_HOUR = 30

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LanguageChips(current: AppLanguage, onPick: (AppLanguage) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val labels = mapOf(
            AppLanguage.DARIJA to R.string.lang_darija,
            AppLanguage.FRENCH to R.string.lang_fr,
            AppLanguage.ENGLISH to R.string.lang_en,
        )
        for ((language, label) in labels) {
            FilterChip(
                selected = language == current,
                onClick = { onPick(language) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}
