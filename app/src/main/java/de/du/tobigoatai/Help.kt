package de.du.tobigoatai

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class HelpArticle(val title: String, val body: String)

private val HELP_ARTICLES = listOf(
    HelpArticle(
        "Der Video-Feed lädt nicht oder sehr lange",
        "Die Videos laufen über den Server von TobE. Wenn länger niemand die App benutzt hat, schläft der Server ein. Der erste Aufruf danach kann bis zu einer Minute dauern.\n\nSo gehst du vor:\n• Warte etwa eine Minute, ohne mehrfach zu tippen.\n• Lade den Feed danach noch einmal.\n• Prüfe, ob du Internet hast, am besten WLAN.\n• Hilft das nicht, schließe die App und öffne sie neu.\n\nSobald der Server wach ist, lädt der Feed wieder schnell."
    ),
    HelpArticle(
        "Der Feed ist leer oder zeigt einen Fehler",
        "Die Videos kommen von YouTube. YouTube erlaubt pro Tag nur eine bestimmte Menge an Abfragen. Ist dieses Tageslimit erreicht, kann der Feed leer bleiben oder eine Fehlermeldung zeigen.\n\nIn dem Fall hilft nur Abwarten: Am nächsten Tag geht es wieder. Bleibt der Fehler auch dann, melde dich bei @admin und beschreibe kurz, was du siehst."
    ),
    HelpArticle(
        "Musik spielt nicht ab oder bricht ab",
        "Meistens liegt es an der Verbindung oder an der Quelle des Titels.\n\n• Prüfe deine Internetverbindung und wechsle probeweise zwischen WLAN und mobilen Daten.\n• Probiere einen anderen Titel. Nicht jeder Titel ist bei jeder Quelle verfügbar.\n• Starte die App neu, wenn gar nichts mehr abspielt.\n• Prüfe, ob die Lautstärke und der Stumm-Modus deines Handys stimmen.\n\nBricht derselbe Titel immer wieder ab, ist der Stream vermutlich gerade gestört. Versuche es später noch einmal."
    ),
    HelpArticle(
        "Zwischen den Titeln gibt es Pausen",
        "Die Musik wird gestreamt, also beim Abspielen geladen. Bei einer schwachen Verbindung kann der nächste Titel deshalb einen Moment brauchen. Mit stabilem WLAN passiert das deutlich seltener. Außerdem lädt der erste Titel nach längerer Pause manchmal etwas langsamer."
    ),
    HelpArticle(
        "Was ist „Als Nächstes spielen“?",
        "Mit dieser Funktion reihst du einen Titel direkt nach dem aktuellen Song ein, ohne die laufende Wiedergabe zu unterbrechen. Du findest sie in deinen Listen und im Playlist-Viewer. So baust du dir spontan eine Warteschlange, ohne eine Playlist anzulegen."
    ),
    HelpArticle(
        "Wo finde ich meinen Hörverlauf?",
        "Deinen Hörverlauf findest du in den Nutzungsdaten. Dort siehst du:\n• die Zeiträume Woche, Monat und Gesamt\n• deine Top-10-Titel und Top-10-Künstler\n• die 15 zuletzt gespielten Titel\n\nDie App speichert bis zu 5000 Einträge. Ist die Grenze erreicht, fallen die ältesten Einträge weg."
    ),
    HelpArticle(
        "Mein Hörverlauf ist plötzlich leer",
        "Der Hörverlauf liegt nur auf deinem Handy, nicht auf einem Server. Deshalb ist er weg, wenn du die App deinstallierst oder in den Android-Einstellungen die App-Daten oder den Speicher der App löschst. Auf einem neuen Handy fängt die Statistik bei null an. Ein Update der App ändert daran nichts."
    ),
    HelpArticle(
        "Meine Nachrichten kommen nicht an",
        "Prüfe zuerst deine Internetverbindung. Nachrichten laufen über den Server. Wenn der gerade aufwacht, kann es einen Moment dauern, bis sie ankommen.\n\n• Warte kurz und schau dann noch einmal in den Chat.\n• Prüfe, ob der Empfänger die App geöffnet hat und online ist.\n• Starte die App neu, wenn der Chat hängt.\n\nKommen Nachrichten trotzdem dauerhaft nicht an, schreib @admin."
    ),
    HelpArticle(
        "Sind meine Nachrichten sicher?",
        "Chat-Nachrichten sind verschlüsselt. Sie liegen auf dem Server, bis sie gelöscht werden. Feedback-Nachrichten bleiben gespeichert, bis sie bearbeitet oder gelöscht werden. Welche Daten genau verarbeitet werden, steht in der Datenschutzerklärung in den Einstellungen."
    ),
    HelpArticle(
        "Ich finde meinen Freund nicht",
        "Achte darauf, den Benutzernamen genau so zu schreiben, wie er angelegt wurde, inklusive Groß- und Kleinschreibung und Sonderzeichen. Hat dein Freund noch kein Konto, kann er nicht gefunden werden. Er muss sich zuerst in der App registrieren."
    ),
    HelpArticle(
        "Wie blockiere ich jemanden?",
        "In den Einstellungen findest du die Liste der blockierten Nutzer. Dort kannst du sie verwalten und bei Bedarf wieder freigeben. Wer blockiert ist, soll dir nicht mehr schreiben können. Wenn dich jemand belästigt, melde das zusätzlich bei @admin."
    ),
    HelpArticle(
        "Wie ändere ich mein Passwort?",
        "Öffne die Einstellungen und wähle die Passwort-Änderung. Gib dein altes Passwort und dann das neue ein. Wähle ein Passwort, das du nirgendwo sonst benutzt. Hast du dein Passwort vergessen, melde dich bei @admin."
    ),
    HelpArticle(
        "Wie lösche ich mein Konto?",
        "Das geht in den Einstellungen ganz unten über das Löschen des Kontos. Dabei werden deine Daten entfernt, soweit keine gesetzlichen Aufbewahrungspflichten entgegenstehen. Das Löschen kannst du nicht rückgängig machen."
    ),
    HelpArticle(
        "Wie kommt eine neue Version auf mein Handy?",
        "Wenn es eine neue Version gibt, zeigt dir die App einen Hinweis. Lade die neue Version herunter und installiere sie über die alte. Deine Daten und dein Konto bleiben erhalten. Android fragt eventuell, ob du die Installation aus dieser Quelle erlauben willst. Bestätige das."
    ),
    HelpArticle(
        "Die App hängt oder stürzt ab",
        "Probiere der Reihe nach:\n• Schließe die App ganz und öffne sie neu.\n• Starte dein Handy neu.\n• Prüfe, ob du die neueste Version hast.\n• Sorge für genug freien Speicherplatz.\n\nPassiert es weiter, schreib ein Feedback. Hilfreich sind: Was hast du gemacht, kurz bevor es passierte? Bei welchem Bildschirm? Wie oft tritt es auf?"
    ),
    HelpArticle(
        "Wie sende ich Feedback oder einen Wunsch?",
        "Öffne die Einstellungen und wähle Feedback. Beschreibe dort, was dir fehlt oder nicht funktioniert. Je genauer du schreibst, desto schneller lässt sich etwas ändern. Du erreichst Tobi außerdem auf TikTok unter @tobi64113."
    ),
    HelpArticle(
        "Wie viele mobile Daten verbraucht die App?",
        "Musik und Videos werden gestreamt, das verbraucht Daten. Besonders der Video-Feed kann bei mobilen Daten schnell ins Volumen gehen. Nutze die App unterwegs mit begrenztem Datenvolumen sparsam und streame am besten im WLAN."
    ),
    HelpArticle(
        "Kann ich das Aussehen der App ändern?",
        "In den Einstellungen kannst du die Farben anpassen. Wähle dort die Bereiche und Farben, die dir gefallen. Die Änderung gilt sofort."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Hilfe & Support")) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(tr("Antworten auf häufige Fragen"), fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            HELP_ARTICLES.forEach { HelpItem(it) }
        }
    }
}

@Composable
private fun HelpItem(article: HelpArticle) {
    var open by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<Boolean?>(null) }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                tr(article.title),
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Text(if (open) "▲" else "▼", fontSize = 12.sp)
        }
        if (open) {
            Text(tr(article.body), fontSize = 14.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(10.dp))
            Text(tr("Könnte dir der Artikel weiterhelfen?"), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row {
                TextButton(onClick = { answer = true }) { Text(tr("Ja")) }
                TextButton(onClick = { answer = false }) { Text(tr("Nein")) }
            }
            if (answer == true) Text(tr("Schön, dass es geholfen hat."), fontSize = 13.sp)
            if (answer == false) Text(tr("Dann melde dich in der App bei @admin."), fontSize = 13.sp)
        }
    }
}
