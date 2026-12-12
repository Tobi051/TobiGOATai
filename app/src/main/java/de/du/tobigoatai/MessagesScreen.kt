package de.du.tobigoatai

import android.util.Base64
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

private const val BASE_URL = "https://tobigoatai-server.onrender.com"

private data class FriendUser(
    val id: String,
    val displayName: String,
    val username: String,
    val unreadCount: Int = 0
)

private data class FriendRequest(
    val id: String,
    val userId: String,
    val displayName: String,
    val username: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(viewModel: ChatViewModel) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val ownerId = remember(state.authToken) {
        try {
            val payload = state.authToken.orEmpty().split(".").getOrNull(1).orEmpty()
            val decoded = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(decoded, Charsets.UTF_8)).optString("id")
        } catch (_: Exception) {
            ""
        }
    }

    var unreadCounts by remember { mutableStateOf(mapOf<String, Int>()) }

    var showUserSearch by remember { mutableStateOf(false) }
    var userQuery by remember { mutableStateOf("") }
    var userResults by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var openUserId by remember { mutableStateOf("") }
    var selectedChatUserId by remember { mutableStateOf(LastChat.peerId) }

    LaunchedEffect(selectedChatUserId) {
        MessageSyncer.activePeerId = selectedChatUserId.ifBlank { null }
    }

    LaunchedEffect(Unit) {
        PendingChat.peerId.collect { peer ->
            if (!peer.isNullOrBlank()) {
                selectedChatUserId = peer
                viewModel.setTab("CHAT")
            }
        }
    }
    var selectedChatName by remember { mutableStateOf(LastChat.name) }
    var chatNotice by remember { mutableStateOf("") }

    LaunchedEffect(selectedChatUserId, selectedChatName) {
        if (selectedChatUserId.isNotBlank()) {
            LastChat.peerId = selectedChatUserId
            if (selectedChatName.isNotBlank()) LastChat.name = selectedChatName
        }
    }

    LaunchedEffect(selectedChatUserId) {
        if (selectedChatUserId.isNotBlank() && selectedChatName.isBlank()) {
            val token = state.authToken.orEmpty()
            if (token.isNotBlank()) {
                try {
                    val json = withContext(Dispatchers.IO) {
                        httpGet("$BASE_URL/api/users/$selectedChatUserId", token)
                    }
                    val obj = JSONObject(json)
                    val nm = obj.optString("displayName").ifBlank { obj.optString("username") }
                    if (nm.isNotBlank()) {
                        selectedChatName = nm
                        LastChat.name = nm
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    var friends by remember { mutableStateOf(listOf<FriendUser>()) }
    var incomingRequests by remember { mutableStateOf(listOf<FriendRequest>()) }
    var outgoingRequests by remember { mutableStateOf(listOf<FriendRequest>()) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf("") }

    if (selectedChatUserId.isNotBlank()) {
        ContactCheckedChatScreen(
            viewModel = viewModel,
            peerId = selectedChatUserId,
            name = selectedChatName,
            onBack = {
                selectedChatUserId = String()
                selectedChatName = String()
                chatNotice = String()
            }
        )
        return
    }
    if (openUserId.isNotBlank()) {
        return PublicProfileScreen(viewModel, openUserId)
    }

    LaunchedEffect(userQuery, state.authToken) {
        val q = userQuery.trim()
        val token = state.authToken.orEmpty()
        if (q.isBlank() || token.isBlank()) {
            userResults = emptyList()
            return@LaunchedEffect
        }
        try {
            userResults = withContext(Dispatchers.IO) {
                val url = URL("$BASE_URL/api/people/search?q=" + URLEncoder.encode(q, "UTF-8"))
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.setRequestProperty("Authorization", "Bearer $token")
                val text = conn.inputStream.bufferedReader().readText()
                val arr = JSONObject(text).optJSONArray("users")
                val out = mutableListOf<Pair<String, String>>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        out.add(item.optString("id") to item.optString("displayName"))
                    }
                }
                out
            }
        } catch (e: Exception) {
            userResults = emptyList()
        }
    }

    LaunchedEffect(ownerId, state.authToken, friends) {
        val token = state.authToken.orEmpty()
        if (ownerId.isBlank() || token.isBlank() || friends.isEmpty()) {
            return@LaunchedEffect
        }

        while (true) {
            for (friend in friends) {
                try {
                    withContext(Dispatchers.IO) {
                        ChatTransport.sync(
                            context,
                            ownerId,
                            friend.id,
                            token,
                            activePeerId = selectedChatUserId
                        )

                        LocalChatStore(context, ownerId).use { store ->
                            unreadCounts = store.unreadCounts()
                        }
                    }
                } catch (_: Exception) {
                    // Nächster Sync-Versuch folgt.
                }
            }

            delay(10000L)
        }
    }

    LaunchedEffect(refreshKey, state.authToken) {
        val token = state.authToken.orEmpty()
        if (token.isBlank()) return@LaunchedEffect

        try {
            val friendsJson = withContext(Dispatchers.IO) {
                httpGet("$BASE_URL/api/friends", token)
            }

            val friendsArray = JSONObject(friendsJson).optJSONArray("friends")
            val loadedFriends = mutableListOf<FriendUser>()

            if (friendsArray != null) {
                for (i in 0 until friendsArray.length()) {
                    val item = friendsArray.optJSONObject(i) ?: continue
                    loadedFriends.add(
                        FriendUser(
                            id = item.optString("id"),
                            displayName = item.optString("displayName"),
                            username = item.optString("username")
                        )
                    )
                }
            }

            friends = loadedFriends

            val requestsJson = withContext(Dispatchers.IO) {
                httpGet("$BASE_URL/api/friends/requests", token)
            }

            val requestsObject = JSONObject(requestsJson)
            val incomingArray = requestsObject.optJSONArray("incoming")
            val outgoingArray = requestsObject.optJSONArray("outgoing")

            val loadedIncoming = mutableListOf<FriendRequest>()
            val loadedOutgoing = mutableListOf<FriendRequest>()

            if (incomingArray != null) {
                for (i in 0 until incomingArray.length()) {
                    val item = incomingArray.optJSONObject(i) ?: continue
                    loadedIncoming.add(
                        FriendRequest(
                            id = item.optString("id"),
                            userId = item.optString("userId"),
                            displayName = item.optString("displayName"),
                            username = item.optString("username")
                        )
                    )
                }
            }

            if (outgoingArray != null) {
                for (i in 0 until outgoingArray.length()) {
                    val item = outgoingArray.optJSONObject(i) ?: continue
                    loadedOutgoing.add(
                        FriendRequest(
                            id = item.optString("id"),
                            userId = item.optString("userId"),
                            displayName = item.optString("displayName"),
                            username = item.optString("username")
                        )
                    )
                }
            }

            incomingRequests = loadedIncoming
            outgoingRequests = loadedOutgoing
        } catch (e: Exception) {
            statusMessage = "Freunde konnten nicht geladen werden."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Nachrichten",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )

            IconButton(onClick = { showUserSearch = true }) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = tr("Person suchen")
                )
            }
        }

        if (statusMessage.isNotBlank()) {
            Text(
                text = statusMessage,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        var selectedMessagesTab by remember { mutableStateOf(0) }
        val messagesUi by viewModel.state.collectAsState()
        val isAdmin = Admin.isAdmin(messagesUi.username)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.weight(1f)
                ) {
                    MessagesTab(
                        label = tr("Freunde"),
                        selected = selectedMessagesTab == 0,
                        onClick = { selectedMessagesTab = 0 }
                    )
                }

                Box(
                    modifier = Modifier.weight(1f)
                ) {
                    MessagesTab(
                        label = tr("Anfragen"),
                        selected = selectedMessagesTab == 1,
                        onClick = { selectedMessagesTab = 1 }
                    )
                }

                if (isAdmin) {
                    Box(
                        modifier = Modifier.weight(1f)
                    ) {
                        MessagesTab(
                            label = "Feedback",
                            selected = selectedMessagesTab == 2,
                            onClick = { selectedMessagesTab = 2 }
                        )
                    }
                }
            }
        }

        if (selectedMessagesTab == 2) {
            item {
                Box(Modifier.fillParentMaxHeight()) {
                    AdminInboxScreen(onBack = { selectedMessagesTab = 0 })
                }
            }
        } else if (selectedMessagesTab == 0) {
            if (friends.isEmpty()) {
                item {
                    Text(
                        text = "Noch keine Freunde.",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            items(friends) { friend ->
                val unread = unreadCounts[friend.id] ?: 0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        LocalChatStore(context, ownerId).use { store ->
                                            store.clearUnread(friend.id)
                                        }
                                    }
                                }

                                unreadCounts = unreadCounts + (friend.id to 0)
                                selectedChatName = friend.displayName
                                chatNotice = ""
                                selectedChatUserId = friend.id
                            }
                            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f))
                                .clickable { openUserId = friend.id },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = friend.displayName.take(1).uppercase(),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )

                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data("$BASE_URL/api/users/${friend.id}/photo")
                                    .addHeader("Authorization", "Bearer " + state.authToken.orEmpty())
                                    .crossfade(true)
                                    .build(),
                                contentDescription = tr("Profilbild von") + " ${friend.displayName}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = friend.displayName,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )

                            Text(
                                text = "@" + friend.username,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }

                        if (unread > 0) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFE53935)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = unread.toString(),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (incomingRequests.isEmpty() && outgoingRequests.isEmpty()) {
                item {
                    Text(
                        text = "Keine offenen Anfragen.",
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            items(incomingRequests) { request ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = request.displayName.take(1).uppercase(),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = request.displayName,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )

                            Text(
                                text = "@" + request.username,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    statusMessage = ""
                                    val result = withContext(Dispatchers.IO) {
                                        httpPost(
                                            "$BASE_URL/api/friends/accept/${request.id}",
                                            token = state.authToken.orEmpty()
                                        )
                                    }
                                    statusMessage = result
                                    refreshKey++
                                }
                            }
                        ) {
                            Text(tr("Annehmen"))
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    statusMessage = ""
                                    val result = withContext(Dispatchers.IO) {
                                        httpPost(
                                            "$BASE_URL/api/friends/decline/${request.id}",
                                            token = state.authToken.orEmpty()
                                        )
                                    }
                                    statusMessage = result
                                    refreshKey++
                                }
                            }
                        ) {
                            Text(tr("Ablehnen"), color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                        }
                    }
                }
            }

            items(outgoingRequests) { request ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = request.displayName.take(1).uppercase(),
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = request.displayName,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )

                            Text(
                                text = "Anfrage gesendet",
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.65f),
                                fontSize = 12.sp
                            )
                        }

                        TextButton(
                            onClick = {
                                scope.launch {
                                    statusMessage = ""
                                    val result = withContext(Dispatchers.IO) {
                                        httpDelete(
                                            "$BASE_URL/api/friends/request/${request.id}",
                                            token = state.authToken.orEmpty()
                                        )
                                    }
                                    statusMessage = result
                                    refreshKey++
                                }
                            }
                        ) {
                            Text(tr("Zurückziehen"), color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f))
                        }
                    }
                }
            }
        }
    }

    }

    if (showUserSearch) {
        Dialog(onDismissRequest = { showUserSearch = false }) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = MaterialTheme.shapes.large
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Person suchen"), style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = userQuery,
                        onValueChange = { userQuery = it },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        singleLine = true,
                        placeholder = { Text(tr("Name oder @name")) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { }),
                        trailingIcon = {
                            IconButton(onClick = { }) {
                                Icon(Icons.Filled.Search, contentDescription = tr("Suchen"))
                            }
                        }
                    )

                    if (userResults.isEmpty()) {
                        Text(
                            tr("Keine Nutzer gefunden."),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        for (user in userResults) {
                            TextButton(
                                onClick = {
                                    openUserId = user.first
                                    showUserSearch = false
                                }
                            ) {
                                Text(user.second)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FriendRequestButton(
    viewModel: ChatViewModel,
    userId: String
) {
    val state by viewModel.state.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val ownerId = remember(state.authToken) {
        try {
            val payload = state.authToken.orEmpty().split(".").getOrNull(1).orEmpty()
            val decoded = Base64.decode(
                payload,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(decoded, Charsets.UTF_8)).optString("id")
        } catch (_: Exception) {
            ""
        }
    }

    var unreadCounts by remember { mutableStateOf(mapOf<String, Int>()) }

    var friends by remember { mutableStateOf(false) }
    var request by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(userId, state.authToken, refreshKey) {
        val token = state.authToken.orEmpty()
        if (token.isBlank() || userId.isBlank()) return@LaunchedEffect

        try {
            loading = true
            val json = withContext(Dispatchers.IO) {
                httpGet("$BASE_URL/api/friends/status/$userId", token)
            }

            val objectJson = JSONObject(json)
            friends = objectJson.optBoolean("friends", false)

            val requestObject = objectJson.optJSONObject("request")
            request = if (requestObject != null) {
                requestObject.optString("id") to requestObject.optBoolean("sentByMe", false)
            } else {
                null
            }
        } catch (e: Exception) {
            message = "Status konnte nicht geladen werden."
        } finally {
            loading = false
        }
    }

    Column {
        when {
            friends -> {
                Button(
                    onClick = {
                        PendingChat.peerId.value = userId
                        viewModel.setTab("CHAT")
                    }
                ) {
                    Text(tr("Nachricht"))
                }
            }

            request != null && request!!.second -> {
                TextButton(
                    onClick = {
                        scope.launch {
                            message = ""
                            val result = withContext(Dispatchers.IO) {
                                httpDelete(
                                    "$BASE_URL/api/friends/request/${request!!.first}",
                                    token = state.authToken.orEmpty()
                                )
                            }
                            message = result
                            refreshKey++
                        }
                    }
                ) {
                    Text(tr("Anfrage zurückziehen"))
                }
            }

            request != null && !request!!.second -> {
                Text(tr("Anfrage erhalten"))
            }

            else -> {
                Button(
                    enabled = !loading,
                    onClick = {
                        scope.launch {
                            message = ""
                            val result = withContext(Dispatchers.IO) {
                                httpPost(
                                    "$BASE_URL/api/friends/request/$userId",
                                    token = state.authToken.orEmpty()
                                )
                            }
                            message = result
                            refreshKey++
                        }
                    }
                ) {
                    Text(tr("Freund hinzufügen"))
                }
            }
        }

        if (message.isNotBlank()) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

private fun httpGet(url: String, token: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "GET"
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("Authorization", "Bearer $token")

    return if (connection.responseCode in 200..299) {
        connection.inputStream.bufferedReader().readText()
    } else {
        connection.errorStream?.bufferedReader()?.readText() ?: ""
    }
}

private fun httpPost(url: String, token: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("Authorization", "Bearer $token")
    connection.setRequestProperty("Content-Type", "application/json")
    connection.doOutput = true
    connection.outputStream.write("{}".toByteArray())

    return if (connection.responseCode in 200..299) {
        connection.inputStream.bufferedReader().readText()
    } else {
        connection.errorStream?.bufferedReader()?.readText() ?: ""
    }
}

private fun httpDelete(url: String, token: String): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.requestMethod = "DELETE"
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("Authorization", "Bearer $token")

    return if (connection.responseCode in 200..299) {
        connection.inputStream.bufferedReader().readText()
    } else {
        connection.errorStream?.bufferedReader()?.readText() ?: ""
    }
}

@Composable
private fun MessagesTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.16f)
                else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f)
            )
            .border(
                width = 1.dp,
                color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f)
                else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) androidx.compose.material3.MaterialTheme.colorScheme.onBackground else androidx.compose.material3.MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 15.sp
        )
    }
}
