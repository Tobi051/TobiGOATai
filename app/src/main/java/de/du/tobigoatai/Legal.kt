package de.du.tobigoatai

import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val TERMS_TEXT = """NUTZUNGSBEDINGUNGEN FÜR TobE
Stand: Dezember 2026

1. Geltungsbereich
Diese Nutzungsbedingungen gelten für die Nutzung der App TobE. Mit der Installation und Nutzung der App erklärst du dich mit diesen Bedingungen einverstanden. Wenn du nicht einverstanden bist, darfst du die App nicht nutzen.

2. Anbieter
Anbieter der App ist:
Tobi :)
TikTok: @tobi64113
tobisgimpressum@gmail.com

3. Leistungsbeschreibung
Die App ermöglicht es, mit anderen Nutzern Nachrichten auszutauschen, Freunde hinzuzufügen sowie Feedback und Wünsche an den Anbieter zu senden. Die App wird unentgeltlich bereitgestellt. Ein Anspruch auf eine bestimmte Verfügbarkeit oder ständige Weiterentwicklung besteht nicht.

4. Nutzerkonto
Für die Nutzung ist ein Konto erforderlich. Du bist verpflichtet, deine Zugangsdaten geheim zu halten und uns bei Missbrauch zu informieren. Du darfst kein Konto einer anderen Person ohne deren Zustimmung verwenden.

5. Verbotene Inhalte und Verhalten
Du verpflichtest dich, keine Inhalte zu verbreiten, die gegen geltendes Recht verstoßen, beleidigend, bedrohend, belästigend oder diskriminierend sind, Rechte Dritter verletzen oder Spam, Schadsoftware oder betrügerische Inhalte enthalten. Der Anbieter darf Inhalte entfernen und Konten bei Verstößen sperren oder löschen.

6. Inhalte der Nutzer
Für die von dir erstellten Inhalte bist du selbst verantwortlich. Du räumst dem Anbieter das Recht ein, diese Inhalte ausschließlich zum Zweck der Bereitstellung der App zu speichern und zu verarbeiten.

7. Verfügbarkeit und Änderungen
Der Anbieter bemüht sich um eine störungsfreie Verfügbarkeit, kann diese aber nicht garantieren. Wartungsarbeiten, technische Störungen oder Änderungen der App sind möglich. Der Anbieter darf die App jederzeit weiterentwickeln, einschränken oder einstellen.

8. Haftung
Der Anbieter haftet unbeschränkt bei Vorsatz und grober Fahrlässigkeit sowie bei Verletzung von Leben, Körper oder Gesundheit. Bei leichter Fahrlässigkeit haftet der Anbieter nur für die Verletzung wesentlicher Vertragspflichten und begrenzt auf den vorhersehbaren Schaden. Im Übrigen ist die Haftung ausgeschlossen.

9. Kündigung und Löschung
Du kannst die Nutzung jederzeit beenden, indem du dein Konto löschst oder die App deinstallierst. Der Anbieter kann Konten bei Verstößen gegen diese Bedingungen sperren oder löschen.

10. Änderungen dieser Bedingungen
Der Anbieter kann diese Nutzungsbedingungen anpassen, wenn dies aus rechtlichen oder technischen Gründen erforderlich ist. Über wesentliche Änderungen wird in der App informiert.

11. Streitbeilegung
Es gilt das Recht der Bundesrepublik Deutschland. Der Anbieter ist nicht verpflichtet und nicht bereit, an Streitbeilegungsverfahren vor einer Verbraucherschlichtungsstelle teilzunehmen.

12. Schlussbestimmungen
Sollte eine Bestimmung unwirksam sein, bleibt die Wirksamkeit der übrigen Bestimmungen unberührt. An die Stelle der unwirksamen Regelung tritt die gesetzliche Regelung."""

private const val PRIVACY_TEXT = """DATENSCHUTZERKLÄRUNG FÜR TobE
Stand: Dezember 2026

1. Verantwortlicher
Verantwortlich für die Datenverarbeitung ist:
Tobi :)
TikTok: @tobi64113
tobisgimpressum@gmail.com

2. Welche Daten wir verarbeiten
- Bestandsdaten: Benutzername und Anmeldedaten, die du bei der Registrierung angibst.
- Inhaltsdaten: Nachrichten an andere Nutzer sowie Feedback und Wünsche an den Anbieter.
- Nutzungsdaten: technische Informationen, die für den Betrieb der App erforderlich sind.

3. Zwecke und Rechtsgrundlagen
Die Verarbeitung erfolgt, um dir die Funktionen der App bereitzustellen (Art. 6 Abs. 1 lit. b DSGVO), zur Wahrung berechtigter Interessen am sicheren Betrieb (Art. 6 Abs. 1 lit. f DSGVO) sowie auf Grundlage deiner Einwilligung (Art. 6 Abs. 1 lit. a DSGVO).

4. Speicherung und Speicherdauer
Nachrichten zwischen Nutzern werden auf einem Server gespeichert, bis sie gelöscht werden. Feedback-Nachrichten werden gespeichert, bis der Anbieter sie bearbeitet oder löscht. Nach Löschung werden die Daten entfernt, sofern keine gesetzlichen Aufbewahrungspflichten entgegenstehen.

5. Empfänger und Auftragsverarbeiter
Zur Speicherung und zum Betrieb nutzen wir Dienste von Google (Firebase / Cloud Firestore), Google Ireland Limited, Gordon House, Barrow Street, Dublin 4, Irland. Google verarbeitet die Daten in unserem Auftrag auf Grundlage eines Auftragsverarbeitungsvertrags.

6. Übermittlung in Drittländer
Eine Übermittlung in die USA kann im Rahmen der Google-Dienste erfolgen. Sie erfolgt auf Grundlage der Standardvertragsklauseln der EU-Kommission bzw. einer sonstigen geeigneten Garantie nach Art. 45 ff. DSGVO.

7. Keine Weitergabe zu Werbezwecken
Wir verkaufen keine Daten und geben sie nicht zu Werbezwecken an Dritte weiter.

8. Deine Rechte
Du hast das Recht auf Auskunft (Art. 15), Berichtigung (Art. 16), Löschung (Art. 17), Einschränkung (Art. 18), Datenübertragbarkeit (Art. 20) und Widerspruch (Art. 21 DSGVO). Eine erteilte Einwilligung kannst du jederzeit mit Wirkung für die Zukunft widerrufen.

9. Beschwerderecht
Du hast das Recht, dich bei einer Datenschutz-Aufsichtsbehörde zu beschweren, insbesondere in dem Bundesland deines Wohnsitzes.

10. Mindestalter
Die App richtet sich an Personen ab 13 Jahren. Jüngere Personen dürfen die App nur mit Zustimmung eines Erziehungsberechtigten nutzen.

11. Änderungen
Wir behalten uns vor, diese Datenschutzerklärung anzupassen, wenn sich die Datenverarbeitung ändert. Die aktuelle Fassung ist jederzeit in der App abrufbar."""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(title: String, text: String, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
            Text(text = text, fontSize = 14.sp, lineHeight = 21.sp)
        }
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) = LegalScreen("Nutzungsbedingungen", TERMS_TEXT, onBack)

@Composable
fun PrivacyScreen(onBack: () -> Unit) = LegalScreen("Datenschutz", PRIVACY_TEXT, onBack)
private const val ABOUT_TEXT = """TobE

Musik, Videos und Chat in einer App. Gebaut von Tobi.

Was TobE kann
- Musik hören, Playlists anlegen und Titel liken
- Videos im Feed ansehen, liken und selbst zuschneiden
- Mit anderen Nutzern chatten, die Nachrichten sind verschlüsselt
- Deinen Hörverlauf mit Statistik ansehen: Woche, Monat und Gesamt, dazu deine Top-Titel und Top-Künstler
- Neue Versionen der App erkennen und aktualisieren

Quellen
Die Musik kommt von Audius, die Videos von YouTube. Die Inhalte gehören den jeweiligen Urhebern und Anbietern.

Deine Daten
Dein Hörverlauf und deine Likes bleiben auf deinem Gerät. Was an Server geht, steht in der Datenschutzerklärung.

Feedback und Ideen
Sende ein Feedback in der App oder melde dich auf TikTok, wenn dir etwas fehlt oder nicht funktioniert.

Kontakt
Tobi :)
TikTok: @tobi64113"""

@Composable
fun AboutScreen(onBack: () -> Unit) = LegalScreen("Über TobE", ABOUT_TEXT, onBack)
