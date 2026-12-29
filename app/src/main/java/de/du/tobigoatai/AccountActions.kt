package de.du.tobigoatai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

@Composable
fun AccountExtrasSection(token: String, onAccountDeleted: () -> Unit) {
    var showBlocked by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var isPrivate by remember { mutableStateOf(false) }
    var privateBusy by remember { mutableStateOf(false) }
    var privateError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(token) {
        try {
            val profile = withContext(Dispatchers.IO) { ServerApi.getProfile(token) }
            isPrivate = profile.optBoolean("profilePrivate", false)
        } catch (_: Exception) {}
    }

    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(tr("Konto"), fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(tr("Privates Konto"))
                Text(tr("Profil nur für Freunde sichtbar"), fontSize = 12.sp)
            }
            Switch(
                checked = isPrivate,
                enabled = !privateBusy,
                onCheckedChange = { desired ->
                    privateBusy = true
                    privateError = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { ServerApi.setPrivateAccount(token, desired) }
                            isPrivate = desired
                        } catch (e: Exception) {
                            privateError = e.message ?: "Fehler"
                        } finally {
                            privateBusy = false
                        }
                    }
                }
            )
        }
        if (privateError != null) {
            Text(privateError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        HorizontalDivider()
        OutlinedButton(onClick = { showBlocked = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(tr("Blockierte Nutzer"))
        }
        OutlinedButton(onClick = { showDelete = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(tr("Konto löschen"))
        }
    }

    if (showBlocked) BlockedUsersDialog(token = token, onDismiss = { showBlocked = false })
    if (showDelete) DeleteAccountDialog(token = token, onDismiss = { showDelete = false }, onDeleted = {
        showDelete = false
        onAccountDeleted()
    })
}

@Composable
fun DeleteAccountDialog(token: String, onDismiss: () -> Unit, onDeleted: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(tr("Konto löschen")) },
        text = {
            Column {
                Text(tr("Dieser Schritt ist endgültig. Gib dein Passwort ein, um dein Konto zu löschen."))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(tr("Passwort")) }, singleLine = true)
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && password.isNotBlank(), onClick = {
                busy = true
                error = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { ServerApi.deleteAccount(token, password) }
                        onDeleted()
                    } catch (e: Exception) {
                        error = e.message ?: "Fehler"
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "Lösche..." else "Löschen") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text(tr("Abbrechen")) } }
    )
}

@Composable
fun BlockedUsersDialog(token: String, onDismiss: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var users by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun reload() {
        scope.launch {
            loading = true
            error = null
            try {
                val json = withContext(Dispatchers.IO) { ServerApi.getBlocked(token) }
                val arr: JSONArray = json.optJSONArray("blocked") ?: JSONArray()
                val list = ArrayList<Pair<String, String>>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val id = o.optString("id")
                    val name = o.optString("displayName").ifBlank { o.optString("username") }
                    list.add(id to name)
                }
                users = list
            } catch (e: Exception) {
                android.util.Log.w("BlockedUsers", "Blockliste laden fehlgeschlagen", e)
                error = "Blockliste konnte nicht geladen werden. Bitte später erneut versuchen."
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(token) { reload() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Blockierte Nutzer")) },
        text = {
            Column {
                if (loading) {
                    Text(tr("Lädt..."))
                } else if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                } else if (users.isEmpty()) {
                    Text(tr("Niemand blockiert."))
                } else {
                    LazyColumn {
                        items(users) { entry ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(entry.second, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) { ServerApi.unblockUser(token, entry.first) }
                                            reload()
                                        } catch (_: Exception) {}
                                    }
                                }) { Text(tr("Entsperren")) }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Schließen")) } }
    )
}

@Composable
fun ChangePasswordDialog(token: String, onDismiss: () -> Unit) {
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(tr("Passwort ändern")) },
        text = {
            Column {
                if (done) {
                    Text(tr("Passwort geändert."))
                } else {
                    OutlinedTextField(value = oldPassword, onValueChange = { oldPassword = it }, label = { Text(tr("Aktuelles Passwort")) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = newPassword, onValueChange = { newPassword = it }, label = { Text(tr("Neues Passwort")) }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = repeatPassword, onValueChange = { repeatPassword = it }, label = { Text(tr("Neues Passwort wiederholen")) }, singleLine = true)
                    if (error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(error!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            if (done) {
                TextButton(onClick = onDismiss) { Text(tr("Schließen")) }
            } else {
                TextButton(enabled = !busy && oldPassword.isNotBlank() && newPassword.length >= 6 && newPassword == repeatPassword, onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { ServerApi.changePassword(token, oldPassword, newPassword) }
                            done = true
                        } catch (e: Exception) {
                            error = e.message ?: "Fehler"
                        } finally {
                            busy = false
                        }
                    }
                }) { Text(if (busy) "Speichere..." else "Speichern") }
            }
        },
        dismissButton = { if (!done) TextButton(enabled = !busy, onClick = onDismiss) { Text(tr("Abbrechen")) } }
    )
}
