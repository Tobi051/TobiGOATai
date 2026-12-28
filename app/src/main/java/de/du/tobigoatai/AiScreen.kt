package de.du.tobigoatai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun AiScreen(viewModel: ChatViewModel) {
    AiThemed { UsageScreenContent() }
}

@Composable
fun AiScreenContent(viewModel: ChatViewModel) {
    UsageScreenContent()
}

private fun fmtTime(ms: Long): String {
    val m = ms / 60000
    return if (m >= 60) "${m / 60} Std ${m % 60} Min" else "$m Min"
}

@Composable
fun UsageScreenContent() {
    val context = LocalContext.current
    var s by remember { mutableStateOf(UsageTracker.Snapshot()) }

    LaunchedEffect(Unit) {
        UsageTracker.init(context)
        while (true) {
            s = UsageTracker.snapshot()
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Nutzungszeit", style = MaterialTheme.typography.headlineSmall)

        if (s.streak >= UsageTracker.BREAK_AFTER_MS) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Zeit für eine Pause", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Du bist seit ${fmtTime(s.streak)} am Stück in der App. " +
                            "Steh kurz auf, trink etwas und gönn deinen Augen eine Pause."
                    )
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("App", style = MaterialTheme.typography.titleMedium)
                Text("Heute: ${fmtTime(s.appToday)}")
                Text("Diese Woche: ${fmtTime(s.appWeek)}")
                Text("Videos heute angesehen: ${s.videosToday}")
                Text("Am Stück: ${fmtTime(s.streak)}")
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Musik (zählt nicht zur App-Zeit)", style = MaterialTheme.typography.titleMedium)
                Text("Heute gehört: ${fmtTime(s.musicToday)}")
                Text("Diese Woche gehört: ${fmtTime(s.musicWeek)}")
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Heute gehört", style = MaterialTheme.typography.titleMedium)
                if (s.tracks.isEmpty()) {
                    Text("Noch keine Titel heute.")
                } else {
                    s.tracks.forEach { Text("${it.first} – ${it.second}") }
                }
            }
        }

        com.tobigoatai.ui.music.ListeningStatsCards(androidx.lifecycle.viewmodel.compose.viewModel())
    }
}
