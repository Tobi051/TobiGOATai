package de.du.tobigoatai
import androidx.compose.ui.graphics.luminance

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val lt: Boolean @Composable get() = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() > 0.5f
private val BgC: Color @Composable get() = ThemeStore.custom("background") ?: (if (lt) Color(0xFFF4F4F8) else Color(0xFF0B0B10))
private val CardC: Color @Composable get() = ThemeStore.custom("surface") ?: (if (lt) Color(0xFFFFFFFF) else Color(0xFF16161D))
private val LineC: Color @Composable get() = ThemeStore.custom("outline") ?: (if (lt) Color(0xFFE2E2EA) else Color(0xFF262633))
private val TextC: Color @Composable get() = ThemeStore.custom("text") ?: (if (lt) Color(0xFF14141A) else Color(0xFFF4F4F8))
private val SubC: Color @Composable get() = ThemeStore.custom("muted") ?: (if (lt) Color(0xFF5E5E6E) else Color(0xFF9A9AAA))
private val OffC: Color @Composable get() = if (lt) Color(0xFFC9C9D4) else Color(0xFF3A3A46)
private val violetC: Color @Composable get() = if (lt) Color(0xFF6D28D9) else Color(0xFFA78BFA)
private val pinkC: Color @Composable get() = if (lt) Color(0xFFBE185D) else Color(0xFFF472B6)
private val amberC: Color @Composable get() = if (lt) Color(0xFFB45309) else Color(0xFFFBBF24)
private val tealC: Color @Composable get() = if (lt) Color(0xFF0F766E) else Color(0xFF2DD4BF)
private val skyC: Color @Composable get() = if (lt) Color(0xFF0369A1) else Color(0xFF38BDF8)
private val greenC: Color @Composable get() = if (lt) Color(0xFF15803D) else Color(0xFF4ADE80)
private val redC: Color @Composable get() = if (lt) Color(0xFFDC2626) else Color(0xFFF87171)
private val redSoftC: Color @Composable get() = if (lt) Color(0xFFB91C1C) else Color(0xFFFCA5A5)
private val redBgC: Color @Composable get() = if (lt) Color(0xFFFEE2E2) else Color(0xFF2A1215)
private val redLineC: Color @Composable get() = if (lt) Color(0xFFFCA5A5) else Color(0xFF7F1D1D)
private val blueTxtC: Color @Composable get() = if (lt) Color(0xFF1D4ED8) else Color(0xFF93C5FD)

private fun prefs(c: Context) = c.getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)

@Composable
private fun pref(key: String, def: Boolean): MutableState<Boolean> {
    val ctx = LocalContext.current
    return remember { mutableStateOf(prefs(ctx).getBoolean(key, def)) }
}

@Composable
private fun Section(title: String, color: Color, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(top = 24.dp)) {
        Text(tr(title), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardC)
            .border(1.dp, LineC, RoundedCornerShape(20.dp)), content = content)
    }
}

@Composable
private fun Row2(
    icon: String, accent: Color, title: String, sub: String? = null, first: Boolean = false,
    onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = {}
) {
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(LineC))
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center) { Text(icon, fontSize = 16.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(tr(title), color = TextC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (sub != null) Text(sub, color = SubC, fontSize = 13.sp, lineHeight = 17.sp)
        }
        trailing()
    }
}

@Composable
private fun Chevron() = Text("\u203A", color = Color(0xFF8A8A99), fontSize = 22.sp)

@Composable
private fun Toggle(state: MutableState<Boolean>, key: String, color: Color, onChange: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    Switch(
        checked = state.value,
        onCheckedChange = {
            state.value = it
            prefs(ctx).edit().putBoolean(key, it).apply()
            onChange(it)
        },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = color, checkedBorderColor = color,
            uncheckedThumbColor = Color.White, uncheckedTrackColor = OffC, uncheckedBorderColor = OffC
        )
    )
}

@Composable
private fun ToggleV(checked: Boolean, color: Color, onChange: (Boolean) -> Unit) {
    Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White, checkedTrackColor = color, checkedBorderColor = color,
        uncheckedThumbColor = Color.White, uncheckedTrackColor = OffC, uncheckedBorderColor = OffC))
}

@Composable
fun NewSettingsScreen(
    userName: String = "[Dein Name]",
    userHandle: String = "@benutzername",
    userPhoto: androidx.compose.ui.graphics.ImageBitmap? = null,
    onBack: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    language: String = "de",
    darkMode: Boolean = true,
    onLanguageChange: (String) -> Unit = {},
    onDarkModeChange: (Boolean) -> Unit = {},
    onChatBackground: () -> Unit = {},
    onAppColors: () -> Unit = {},
    onChangePassword: () -> Unit = {},
    onBlockedUsers: () -> Unit = {},
    onHelp: () -> Unit = {},
    onFeedback: () -> Unit = {},
    onTerms: () -> Unit = {},
    onAbout: () -> Unit = {},
    onLogout: () -> Unit = {},
    onDeleteAccount: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version = remember {
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Throwable) { "" }
    }
    val lang = language
    val dark = pref("dark_mode", true)
    val filter = pref("filter_videos", true)
    val autoplay = pref("autoplay", true)
    val dataSaver = pref("data_saver", false)
    val push = pref("push", true)
    val msgs = pref("messages", true)
    val priv = pref("private_account", false)
    var showBlocked by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showPriv by remember { mutableStateOf(false) }
    var privVis by remember { mutableStateOf("private") }
    val accountToken = ServerApi.authToken ?: ""
    LaunchedEffect(accountToken) {
        try { val p = withContext(Dispatchers.IO) { ServerApi.getProfile(accountToken) }; priv.value = p.optBoolean("profilePrivate", false); privVis = p.optString("likesVisibility", "private") } catch (_: Exception) {}
    }

    var checking by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var latest by remember { mutableStateOf<ReleaseInfo?>(null) }
    var dl by remember { mutableStateOf<ReleaseInfo?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var openColors by remember { mutableStateOf<String?>(null) }
    var showSafeOff by remember { mutableStateOf(false) }
    var legal by remember { mutableStateOf<String?>(null) }
    if (legal == "terms") { TermsScreen { legal = null }; return }
    if (legal == "privacy") { PrivacyScreen { legal = null }; return }
    if (legal == "help") { HelpScreen { legal = null }; return }
    if (legal == "about") { AboutScreen { legal = null }; return }

    Column(Modifier.fillMaxSize().background(BgC).verticalScroll(rememberScrollState())
        .statusBarsPadding().padding(horizontal = 16.dp).padding(bottom = 32.dp)) {

        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("\u2190", color = TextC, fontSize = 26.sp,
                modifier = Modifier.clickable { onBack() }.padding(end = 14.dp, top = 6.dp, bottom = 6.dp))
            Text(tr("Einstellungen"), color = TextC, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }

        Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardC)
            .border(1.dp, LineC, RoundedCornerShape(20.dp)).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color(0xFF6D28D9)), contentAlignment = Alignment.Center) {
                if (userPhoto != null) androidx.compose.foundation.Image(bitmap = userPhoto, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()) else
                Text(userName.removePrefix("[").firstOrNull()?.uppercase() ?: "T", color = TextC,
                    fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(userName, color = TextC, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(userHandle, color = SubC, fontSize = 13.sp)
            }
            OutlinedButton(onClick = onEditProfile, shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OffC),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TextC)) {
                Text(tr("Bearbeiten"), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Column(Modifier.padding(top = 24.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardC)
            .border(1.dp, LineC, RoundedCornerShape(20.dp)).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("TobE"), color = TextC, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Text(tr("v $version"), color = blueTxtC, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0x333B82F6))
                        .padding(horizontal = 9.dp, vertical = 3.dp))
            }
            if (checked) {
                val cur = latest
                Spacer(Modifier.height(14.dp))
                when {
                    cur == null -> Text(tr("Kein Update gefunden oder Server nicht erreichbar."), color = SubC, fontSize = 14.sp)
                    !UpdateChecker.isUpdateAvailable(ctx, cur) ->
                        Text(tr("\u2713  Du hast bereits die neueste Version."), color = greenC,
                            fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    else -> {
                        Text(tr("Neue Version verf\u00fcgbar: ${cur.tag}"), color = amberC,
                            fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { dl = cur }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))) {
                            Text(tr("Jetzt installieren"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { scope.launch { checking = true; latest = UpdateChecker.fetchLatestThrottled(ctx, 0L); checking = false; checked = true } },
                enabled = !checking, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB), contentColor = Color.White)
            ) { Text(if (checking) tr("Suche nach Update \u2026") else tr("\u21BB  Nach Update suchen"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        }

        val violet = violetC
        Section("ALLGEMEIN", violet) {
            Row2("\uD83C\uDF10", Color(0xFF8B5CF6), "Sprache", first = true) {
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(BgC).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("de" to "Deutsch", "en" to "English").forEach { (code, label) ->
                        Text(tr(label), color = if (lang == code) Color.White else SubC, fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(10.dp))
                                .background(if (lang == code) Color(0xFF6D28D9) else Color.Transparent)
                                .clickable { onLanguageChange(code) }
                                .padding(horizontal = 14.dp, vertical = 9.dp))
                    }
                }
            }
            Row2("\uD83C\uDF19", Color(0xFF8B5CF6), "Dunkelmodus", "Schont Augen und Akku") {
                Text(if (darkMode) tr("An") else tr("Aus"), color = violet, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(8.dp))
                ToggleV(darkMode, Color(0xFF7C3AED), onDarkModeChange)
            }
        }

        val pink = pinkC
        Section("DARSTELLUNG", pink) {
            Row2("\uD83D\uDCAC", Color(0xFFEC4899), "Hintergrundfarbe Nutzungszeit", "Hintergrund, Karte, Text und Buttons", true, { openColors = "ai" }) { Chevron() }
            Row2("\uD83C\uDFA8", Color(0xFFEC4899), "App-Farben", "Allgemein, Video-Feed und privater Chat", onClick = { openColors = "app" }) { Chevron() }
        }

        val amber = amberC
        Section("INHALT & FEED", amber) {
            Row2("\uD83D\uDEAB", Color(0xFFF59E0B), "Anst\u00f6\u00dfige Videos filtern", "Blendet unpassende Inhalte aus", true) { ToggleV(SafeSearchStore.enabled.value, Color(0xFFD97706)) { want -> if (want) { SafeSearchStore.setEnabled(true); FeedRefresh.pendingRefresh.value = true } else showSafeOff = true } }
            Row2("\u25B6", Color(0xFFF59E0B), "Autoplay", "N\u00e4chstes Video startet automatisch") { Toggle(autoplay, "autoplay", Color(0xFFD97706)) }
            Row2("\uD83D\uDCBE", Color(0xFFF59E0B), "Datensparmodus", "Weniger mobile Daten verbrauchen") { Toggle(dataSaver, "data_saver", Color(0xFFD97706)) }
        }

        val teal = tealC
        Section("MUSIK", skyC) {
            val lyricsOn = pref("lyrics_enabled", true)
            Row2("\uD83C\uDFA4", skyC, "Songtexte", "Tippe im Player auf den Titel, um den Text zu sehen", true) { Toggle(lyricsOn, "lyrics_enabled", Color(0xFF0284C7)) }
        }
        Section("BENACHRICHTIGUNGEN", teal) {
            Row2("\uD83D\uDD14", Color(0xFF14B8A6), "Push-Mitteilungen", "Neue Follower, Likes und Updates", true) { Toggle(push, "push", Color(0xFF0D9488)) }
            Row2("\u2709", Color(0xFF14B8A6), "Nachrichten", "Privater Chat und AI-Chat") { Toggle(msgs, "messages", Color(0xFF0D9488)) }
        }

        val green = greenC
        Section("DATENSCHUTZ & SICHERHEIT", green) {
            Row2("\uD83D\uDD12", Color(0xFF22C55E), "Privates Konto", "Wer deine Likes sieht", onClick = { showPriv = true }) { Chevron() }
            if (showPriv) {
                AlertDialog(
                    onDismissRequest = { showPriv = false },
                    title = { Text(tr("Privates Konto")) },
                    text = {
                        Column {
                            listOf(
                                "private" to "Privat / nur ich",
                                "friends" to "Freund*innen",
                                "public" to "Öffentlich / alle"
                            ).forEach { (value, label) ->
                                Row(verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        privVis = value
                                        showPriv = false
                                        scope.launch { try { withContext(Dispatchers.IO) {
                                            val conn = java.net.URL(ServerApi.baseUrl + "/api/profile").openConnection() as java.net.HttpURLConnection
                                            conn.requestMethod = "PATCH"
                                            conn.connectTimeout = 15000; conn.readTimeout = 60000; conn.doOutput = true
                                            conn.setRequestProperty("Content-Type", "application/json")
                                            conn.setRequestProperty("Authorization", "Bearer $accountToken")
                                            conn.outputStream.write(org.json.JSONObject().put("likesVisibility", value).toString().toByteArray())
                                            conn.responseCode
                                        } } catch (_: Exception) {} }
                                    }) {
                                    RadioButton(selected = privVis == value, onClick = null)
                                    Text(tr(label), modifier = Modifier.padding(start = 8.dp))
                                }
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showPriv = false }) { Text(tr("Schließen")) } }
                )
            }

            Row2("\uD83D\uDD11", Color(0xFF22C55E), "Passwort \u00e4ndern", onClick = { showPassword = true }) { Chevron() }
            Row2("\uD83D\uDEE1", Color(0xFF22C55E), "Blockierte Nutzer", "Wen du blockiert hast", onClick = { showBlocked = true }) { Chevron() }
        }

        val sky = skyC
        Section("HILFE & INFO", sky) {
            Row2("\u2753", sky, "Hilfe & Support", first = true, onClick = { legal = "help" }) { Chevron() }
            Row2("\uD83D\uDCDD", sky, "Feedback senden", "Fehler melden oder Ideen teilen", onClick = onFeedback) { Chevron() }
            Row2("\uD83D\uDCC4", sky, "Nutzungsbedingungen", onClick = { legal = "terms" }) { Chevron() }
            Row2("\uD83D\uDCC4", sky, "Datenschutz", onClick = { legal = "privacy" }) { Chevron() }
            Row2("\u2139", sky, "\u00dcber TobE", onClick = { legal = "about" }) { Chevron() }
        }

        Column(Modifier.padding(top = 24.dp)) {
            Text(tr("KONTO"), color = redC, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 6.dp, bottom = 10.dp))
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, OffC),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = CardC, contentColor = TextC)
            ) { Text(tr("Abmelden"), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(redBgC)
                .border(1.dp, redLineC, RoundedCornerShape(16.dp))
                .clickable { showDelete = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tr("Konto l\u00f6schen"), color = redSoftC, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(tr("Alle Daten werden dauerhaft gel\u00f6scht"), color = redC, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }

        Text(tr("TobE v $version"), color = Color(0xFF7A7A8A), fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 28.dp))
    }

    if (openColors == "ai") ColorSettingsDialog(darkMode, "Hintergrundfarbe Nutzungszeit", listOf("ai")) { openColors = null }
    if (openColors == "app") ColorSettingsDialog(darkMode, "App-Farben", listOf("nav", "app", "feed", "chat")) { openColors = null }
    if (showSafeOff) SafeSearchOffDialog(
        onConfirm = { SafeSearchStore.setEnabled(false); FeedRefresh.pendingRefresh.value = true; showSafeOff = false },
        onDismiss = { showSafeOff = false })
    dl?.let { UpdateDownloadDialog(ctx, it) { dl = null } }

    if (showPassword) ChangePasswordDialog(token = accountToken, onDismiss = { showPassword = false })
    if (showBlocked) BlockedUsersDialog(token = accountToken, onDismiss = { showBlocked = false })
    if (showDelete) DeleteAccountDialog(token = accountToken, onDismiss = { showDelete = false }, onDeleted = { showDelete = false; onLogout() })

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Konto wirklich l\u00f6schen?")) },
            text = { Text(tr("Alle Daten werden dauerhaft gel\u00f6scht. Das kann nicht r\u00fcckg\u00e4ngig gemacht werden.")) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDeleteAccount() }) { Text(tr("L\u00f6schen"), color = redC) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Abbrechen")) } }
        )
    }
}
