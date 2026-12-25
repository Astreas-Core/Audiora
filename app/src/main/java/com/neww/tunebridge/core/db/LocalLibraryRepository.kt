package com.neww.tunebridge.core.db

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.neww.tunebridge.core.models.PlaylistModel
import com.neww.tunebridge.core.models.TrackModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val Context.dataStore by preferencesDataStore(name = "library_prefs")

class LocalLibraryRepository(private val context: Context, private val gson: Gson) {

    private val LIKED_SONGS_KEY = stringPreferencesKey("saved_songs")
    private val PLAYLISTS_KEY = stringPreferencesKey("saved_playlists")
    private val RECENT_SONGS_KEY = stringPreferencesKey("recent_songs")
    private val SEARCH_HISTORY_KEY = stringPreferencesKey("search_history")

    private val trackListType = object : TypeToken<MutableList<TrackModel>>() {}.type
    private val playlistListType = object : TypeToken<MutableList<PlaylistModel>>() {}.type
    private val stringListType = object : TypeToken<MutableList<String>>() {}.type

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val likedSongsState: StateFlow<List<TrackModel>> = context.dataStore.data
        .map { preferences -> preferences[LIKED_SONGS_KEY] ?: "[]" }
        .distinctUntilChanged()
        .map { json -> gson.fromJson<List<TrackModel>>(json, trackListType) ?: emptyList() }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val playlistsState: StateFlow<List<PlaylistModel>> = context.dataStore.data
        .map { preferences -> preferences[PLAYLISTS_KEY] ?: "[]" }
        .distinctUntilChanged()
        .map { json -> gson.fromJson<List<PlaylistModel>>(json, playlistListType) ?: emptyList() }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val recentTracksState: StateFlow<List<TrackModel>> = context.dataStore.data
        .map { preferences -> preferences[RECENT_SONGS_KEY] ?: "[]" }
        .distinctUntilChanged()
        .map { json -> gson.fromJson<List<TrackModel>>(json, trackListType) ?: emptyList() }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val searchHistoryState: StateFlow<List<String>> = context.dataStore.data
        .map { preferences -> preferences[SEARCH_HISTORY_KEY] ?: "[]" }
        .distinctUntilChanged()
        .map { json ->
            (gson.fromJson<List<String>>(json, stringListType) ?: emptyList())
                .asSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .toList()
        }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun getLikedSongs(): StateFlow<List<TrackModel>> = likedSongsState

    suspend fun saveLikedSong(song: TrackModel) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[LIKED_SONGS_KEY] ?: "[]"
            val currentList: MutableList<TrackModel> = gson.fromJson(currentJson, trackListType) ?: mutableListOf()

            if (currentList.none { it.id == song.id }) {
                currentList.add(0, song)
                preferences[LIKED_SONGS_KEY] = gson.toJson(currentList)
            }
        }
    }

    suspend fun removeLikedSong(songId: String) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[LIKED_SONGS_KEY] ?: "[]"
            val currentList: MutableList<TrackModel> = gson.fromJson(currentJson, trackListType) ?: mutableListOf()

            currentList.removeAll { it.id == songId }
            preferences[LIKED_SONGS_KEY] = gson.toJson(currentList)
        }
    }

    fun getPlaylists(): StateFlow<List<PlaylistModel>> = playlistsState

    suspend fun savePlaylist(playlist: PlaylistModel) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PLAYLISTS_KEY] ?: "[]"
            val currentList: MutableList<PlaylistModel> = gson.fromJson(currentJson, playlistListType) ?: mutableListOf()

            currentList.removeAll { it.id == playlist.id }
            currentList.add(0, playlist)
            preferences[PLAYLISTS_KEY] = gson.toJson(currentList)
        }
    }

    suspend fun removePlaylist(playlistId: String) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[PLAYLISTS_KEY] ?: "[]"
            val currentList: MutableList<PlaylistModel> = gson.fromJson(currentJson, playlistListType) ?: mutableListOf()

            currentList.removeAll { it.id == playlistId }
            preferences[PLAYLISTS_KEY] = gson.toJson(currentList)
        }
    }

    fun getRecentTracks(): StateFlow<List<TrackModel>> = recentTracksState

    suspend fun saveToHistory(song: TrackModel) {
        context.dataStore.edit { preferences ->
            val currentJson = preferences[RECENT_SONGS_KEY] ?: "[]"
            val currentList: MutableList<TrackModel> = gson.fromJson(currentJson, trackListType) ?: mutableListOf()

            currentList.removeAll { it.id == song.id }
            currentList.add(0, song)

            if (currentList.size > 50) {
                currentList.removeLast()
            }

            preferences[RECENT_SONGS_KEY] = gson.toJson(currentList)
        }
    }

    fun getSearchHistory(): StateFlow<List<String>> = searchHistoryState

    suspend fun saveSearchQuery(query: String) {
        val normalized = query.trim()
        if (normalized.isEmpty()) return
        context.dataStore.edit { preferences ->
            val currentJson = preferences[SEARCH_HISTORY_KEY] ?: "[]"
            val currentList: MutableList<String> = gson.fromJson(currentJson, stringListType) ?: mutableListOf()

            currentList.removeAll { it.trim().equals(normalized, ignoreCase = true) }
            currentList.add(0, normalized)

            while (currentList.size > 15) {
                currentList.removeLast()
            }

            preferences[SEARCH_HISTORY_KEY] = gson.toJson(currentList)
        }
    }

    suspend fun clearSearchHistory() {
        context.dataStore.edit { preferences ->
            preferences[SEARCH_HISTORY_KEY] = "[]"
        }
    }
}
