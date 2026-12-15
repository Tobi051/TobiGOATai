package de.du.tobigoatai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object LikedVideosStore {
    lateinit var prefs: SharedPreferences
    val likedIds = mutableStateOf<Set<String>>(emptySet())
    val syncError = mutableStateOf<String?>(null)
    val isSyncing = mutableStateOf(false)
    val likedVideosVersion = mutableStateOf(0L)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val operations = Mutex()

    @Volatile private var sessionToken: String? = null
    @Volatile private var generation = 0L
    private var activeUserId: String? = null

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return

        prefs = context.applicationContext.getSharedPreferences(
            "tobigoatai",
            Context.MODE_PRIVATE
        )

        if (!prefs.contains("videoLikesLegacyBackupV1")) {
            val legacy = prefs.getStringSet("likedIds", emptySet())
                ?.toSet().orEmpty()
            prefs.edit()
                .putStringSet("videoLikesLegacyBackupV1", legacy)
                .apply()
        }
    }

    private fun key(userId: String) = "videoLikes.account.$userId"

    private fun current(token: String, version: Long): Boolean {
        return sessionToken == token &&
            ServerApi.authToken == token &&
            generation == version
    }

    private fun saveLocal(userId: String, entries: Set<String>) {
        prefs.edit().putStringSet(key(userId), entries.toSet()).apply()
    }

    fun isLiked(id: String): Boolean {
        return likedIds.value.any { it.startsWith("$id|") }
    }

    fun syncFromServer(token: String) {
        sessionToken = token
        val version = ++generation

        scope.launch {
            if (!current(token, version)) return@launch

            activeUserId = null
            likedIds.value = emptySet()
            syncError.value = null
            isSyncing.value = true

            try {
                check(::prefs.isInitialized) {
                    "Likes-Speicher wurde nicht initialisiert."
                }

                val profile = withContext(Dispatchers.IO) {
                    ServerApi.getProfile(token)
                }
                if (!current(token, version)) return@launch

                val userId = profile.getString("id")
                check(userId.isNotBlank()) { "Benutzer-ID fehlt." }

                activeUserId = userId
                likedIds.value = prefs.getStringSet(
                    key(userId),
                    emptySet()
                )?.toSet().orEmpty()

                operations.withLock {
                    val response = withContext(Dispatchers.IO) {
                        ServerApi.getLikes(token)
                    }
                    if (!current(token, version)) return@withLock

                    val videos = response.getJSONArray("videos")
                    val cached = likedIds.value
                    val entries = linkedSetOf<String>()

                    for (i in 0 until videos.length()) {
                        val video = videos.getJSONObject(i)
                        val id = video.optString("id")
                        if (id.isBlank()) continue

                        val local = cached.firstOrNull {
                            it.startsWith("$id|")
                        }?.split("|")

                        fun field(name: String, position: Int): String {
                            val remote = video.optString(name, "")
                            val value = if (
                                remote.isNotBlank() &&
                                remote != "null" &&
                                remote != "synced"
                            ) {
                                remote
                            } else {
                                local?.getOrNull(position).orEmpty()
                            }
                            return if (value == "synced") "" else {
                                value.replace("|", " ")
                            }
                        }

                        val artist = field("artist", 1)
                        val views = field("views", 2)
                        val date = field("releaseDate", 3)
                        entries.add("$id|$artist|$views|$date")
                    }

                    val now = System.currentTimeMillis().toString()
                    val migrated = entries.map { entry ->
                        if (entry.split("|").size < 5) "$entry|$now" else entry
                    }.toSet()
                    saveLocal(userId, migrated)
                    likedIds.value = migrated.toSet()
                }
            } catch (e: Exception) {
                if (current(token, version)) {
                    syncError.value = "Likes konnten nicht geladen werden: ${e.message}"
                }
            } finally {
                if (current(token, version)) isSyncing.value = false
            }
        }
    }

    fun clearSession() {
        sessionToken = null
        val version = ++generation

        scope.launch {
            if (generation != version) return@launch
            activeUserId = null
            likedIds.value = emptySet()
            syncError.value = null
            isSyncing.value = false
        }
    }

    fun allLikedVideos(): List<VideoItem> {
        return likedIds.value.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 4) return@mapNotNull null
            VideoItem(
                videoId = parts[0],
                artist = parts[1],
                releaseDate = parts[3],
                views = parts[2]
            )
        }
    }

    fun recentLikedVideos(maxAgeDays: Long = 7): List<VideoItem> {
        val cutoff = System.currentTimeMillis() - maxAgeDays * 24 * 60 * 60 * 1000
        return likedIds.value.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size < 5) return@mapNotNull null
            val likedAt = parts[4].toLongOrNull() ?: return@mapNotNull null
            if (likedAt < cutoff) return@mapNotNull null
            VideoItem(
                videoId = parts[0],
                artist = parts[1],
                releaseDate = parts[3],
                views = parts[2]
            )
        }
    }

    fun toggle(item: VideoItem) {
        change(item.videoId, item, false)
    }

    fun remove(id: String) {
        change(id, null, true)
    }

    private fun change(id: String, item: VideoItem?, removeOnly: Boolean) {
        val token = sessionToken ?: return
        val version = generation

        scope.launch {
            if (!current(token, version)) return@launch

            if (isSyncing.value || activeUserId == null) {
                syncError.value = "Bitte warten, bis die Likes geladen sind."
                return@launch
            }

            val userId = activeUserId ?: return@launch

            operations.withLock {
                if (!current(token, version)) return@withLock

                val remove = removeOnly || isLiked(id)
                syncError.value = null

                try {
                    withContext(Dispatchers.IO) {
                        if (remove) {
                            ServerApi.removeLike(token, "video", id)
                        } else {
                            val video = requireNotNull(item)
                            ServerApi.addLike(
                                token = token,
                                type = "video",
                                id = id,
                                title = "",
                                thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                artist = video.artist,
                                views = video.views,
                                releaseDate = video.releaseDate
                            )
                        }
                    }

                    if (!current(token, version)) return@withLock

                    val updated = likedIds.value.filterNot {
                        it.startsWith("$id|")
                    }.toMutableSet()

                    if (!remove) {
                        val video = requireNotNull(item)
                        val artist = video.artist.replace("|", " ")
                        val views = video.views.replace("|", " ")
                        val date = video.releaseDate.replace("|", " ")
                        updated.add("$id|$artist|$views|$date|${System.currentTimeMillis()}")
                    }

                    saveLocal(userId, updated)
                    likedIds.value = updated.toSet()
                    if (!remove) likedVideosVersion.value++
                } catch (e: Exception) {
                    if (current(token, version)) {
                        syncError.value =
                            "Like wurde nicht geaendert: ${e.message}"
                    }
                }
            }
        }
    }
}
