package com.slightsmash.truchoiosplay

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The widget's (very simple) settings: background opacity + button style.
 * Opens when you add the widget, and from the ⚙ on the widget.
 */
class WidgetSettingsActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)      // backing out = widget is not added

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val initial = WidgetPrefs.settings(this, widgetId)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    SettingsScreen(initial, onDone = { save(it) })
                }
            }
        }
    }

    private fun save(settings: WidgetSettings) {
        WidgetPrefs.saveSettings(this, widgetId, settings)
        WidgetUpdater.updateOne(this, widgetId)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}

private enum class Section { OPACITY, BUTTONS }

@Composable
private fun SettingsScreen(initial: WidgetSettings, onDone: (WidgetSettings) -> Unit) {
    var opacity by remember { mutableIntStateOf(initial.opacityPercent) }
    var style by remember { mutableStateOf(initial.buttonStyle) }
    var open by remember { mutableStateOf<Section?>(null) }     // nothing is expanded at first

    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Widget settings", style = MaterialTheme.typography.headlineSmall)

        // live preview (colourful background so the transparency is visible)
        Box(
            Modifier.fillMaxWidth().height(110.dp)
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFF3B82F6), Color(0xFFEC4899))),
                    RoundedCornerShape(12.dp)
                )
                .padding(12.dp)
        ) {
            Row(
                Modifier.fillMaxSize()
                    .background(Color(0xFF1C1B1F).copy(alpha = opacity / 100f), RoundedCornerShape(20.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text("Song title", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Playlist: My Mix", color = Color.White.copy(alpha = 0.7f))
                }
                PreviewButton("⏮", style)
                PreviewButton("▶", style)
                PreviewButton("⏭", style)
            }
        }

        // Tap a row to open it; the slider / options only show while a row is open.
        SettingRow(
            title = "Background opacity",
            value = "$opacity%",
            expanded = open == Section.OPACITY,
            onToggle = { open = if (open == Section.OPACITY) null else Section.OPACITY }
        ) {
            Slider(
                value = opacity.toFloat(),
                onValueChange = { opacity = it.roundToInt() },
                valueRange = 0f..100f
            )
        }

        SettingRow(
            title = "Button style",
            value = when (style) {
                ButtonStyle.ROUND -> "Round"
                ButtonStyle.SQUARE -> "Square"
                ButtonStyle.PLAIN -> "Plain"
            },
            expanded = open == Section.BUTTONS,
            onToggle = { open = if (open == Section.BUTTONS) null else Section.BUTTONS }
        ) {
            StyleOption("Round", style == ButtonStyle.ROUND) { style = ButtonStyle.ROUND }
            StyleOption("Square", style == ButtonStyle.SQUARE) { style = ButtonStyle.SQUARE }
            StyleOption("Plain (no background)", style == ButtonStyle.PLAIN) { style = ButtonStyle.PLAIN }
        }

        Button(
            onClick = { onDone(WidgetSettings(opacity, style)) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text("Done") }
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (expanded) "  ▲" else "  ▼", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (expanded) content()
    }
}

@Composable
private fun StyleOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(label)
    }
}

@Composable
private fun PreviewButton(symbol: String, style: ButtonStyle) {
    val base = Modifier.padding(start = 4.dp).size(40.dp)
    val shaped = when (style) {
        ButtonStyle.ROUND -> base.background(Color.White.copy(alpha = 0.2f), CircleShape)
        ButtonStyle.SQUARE -> base.background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
        ButtonStyle.PLAIN -> base
    }
    Box(shaped, contentAlignment = Alignment.Center) { Text(symbol, color = Color.White) }
}
