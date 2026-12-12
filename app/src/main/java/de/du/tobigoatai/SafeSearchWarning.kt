package de.du.tobigoatai

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

@Composable
fun SafeSearchOffDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var secondsLeft by remember { mutableIntStateOf(5) }
    val en = AppLang.code == "en"

    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(tr("Filter wirklich ausschalten?")) },
        text = {
            Text(
                if (en) {
                    "The filter hides videos whose title or channel suggests explicit content " +
                        "and uses YouTube's strict safe search.\n\n" +
                        "Without the filter, videos with sexual or graphic content can appear in " +
                        "the feed. This is not suitable for minors.\n\n" +
                        "You can turn the filter back on at any time."
                } else {
                    "Der Filter blendet Videos aus, deren Titel oder Kanal auf anstößige Inhalte " +
                        "hindeuten, und nutzt die strenge Jugendschutz-Einstellung von YouTube.\n\n" +
                        "Ohne Filter können Videos mit sexuellen oder drastischen Inhalten im Feed " +
                        "erscheinen. Das ist nicht für Minderjährige geeignet.\n\n" +
                        "Du kannst den Filter jederzeit wieder einschalten."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = secondsLeft == 0) {
                Text(if (secondsLeft > 0) tr("Ausschalten") + " ($secondsLeft)" else tr("Ausschalten"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Abbrechen")) }
        }
    )
}
