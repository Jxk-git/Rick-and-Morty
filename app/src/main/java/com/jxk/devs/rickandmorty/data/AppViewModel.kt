package com.jxk.devs.rickandmorty.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AppViewModel(
    private val dao: AppDao,
    private val api: RickAndMortyApi = RickAndMortyApi()
) : ViewModel() {
    var user: String? by mutableStateOf(null)
        private set
    var characters: List<Character> by mutableStateOf(emptyList())
        private set
    var favorites: List<Character> by mutableStateOf(emptyList())
        private set
    var episodes: List<Episode> by mutableStateOf(emptyList())
        private set
    var favoriteIds: Set<Int> by mutableStateOf(emptySet())
        private set
    var watchedIds: Set<Int> by mutableStateOf(emptySet())
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(true)
        private set
    var error: String? by mutableStateOf(null)
        private set
    var authError: String? by mutableStateOf(null)
        private set

    private var page = 1
    private var query = ""
    private var status = "Todos"
    private var species = "Todas"
    private var filterJob: kotlinx.coroutines.Job? = null
    private var filterGeneration = 0
    private var pendingReset = false

    fun login(username: String, password: String, create: Boolean, done: (Boolean) -> Unit) {
        viewModelScope.launch {
            val cleanName = username.trim()
            if (cleanName.length < 3 || password.length < 4) {
                authError = "Usa un usuario de 3 caracteres y una contraseña de 4 o más."
                done(false)
                return@launch
            }
            val existingUser = dao.findUser(cleanName)
            if (create) {
                if (existingUser != null) {
                    authError = "Ese usuario ya existe."
                    done(false)
                    return@launch
                }
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                val hash = withContext(Dispatchers.Default) { password.deriveKey(salt).toHex() }
                runCatching {
                    dao.addUser(LocalUser(cleanName, hash, salt.toHex()))
                }.onFailure {
                    authError = "No se pudo crear el usuario."
                    done(false)
                    return@launch
                }
            } else {
                val valid = existingUser?.let { localUser ->
                    withContext(Dispatchers.Default) {
                        MessageDigest.isEqual(
                            localUser.passwordHash.hexToBytes(),
                            password.deriveKey(localUser.passwordSalt.hexToBytes())
                        )
                    }
                } ?: false
                if (!valid) {
                    authError = "Usuario o contraseña incorrectos."
                    done(false)
                    return@launch
                }
            }
            user = cleanName
            authError = null
            refreshSaved()
            load(reset = true)
            done(true)
        }
    }

    fun logout() {
        user = null
        characters = emptyList()
        favorites = emptyList()
    }

    fun setFilters(search: String = query, newStatus: String = status, newSpecies: String = species) {
        query = search
        status = newStatus
        species = newSpecies
        filterGeneration += 1
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            delay(300)
            load(reset = true)
        }
    }

    fun load(reset: Boolean = false) {
        if (loading || loadingMore) {
            if (reset) pendingReset = true
            return
        }
        if (reset) {
            page = 1
            hasMore = true
            characters = emptyList()
        } else if (!hasMore) return
        loading = reset
        loadingMore = !reset
        error = null
        val requestGeneration = filterGeneration
        val requestPage = page
        val requestQuery = query
        val requestStatus = status
        val requestSpecies = species
        viewModelScope.launch {
            runCatching { api.characters(requestPage, requestQuery, requestStatus, requestSpecies) }
                .onSuccess { result ->
                    if (requestGeneration == filterGeneration) {
                        characters = if (reset) result.characters else characters + result.characters
                        if (result.nextPage != null) page = result.nextPage
                        hasMore = result.nextPage != null
                    }
                }
                .onFailure {
                    if (requestGeneration == filterGeneration) error = it.message ?: "No se pudo conectar con el servidor."
                }
            loading = false
            loadingMore = false
            if (pendingReset) {
                pendingReset = false
                load(reset = true)
            }
        }
    }

    fun loadDetail(character: Character) {
        episodes = emptyList()
        viewModelScope.launch {
            runCatching { api.episodes(character) }
                .onSuccess { episodes = it }
                .onFailure { error = it.message }
        }
    }

    fun toggleFavorite(character: Character) {
        val username = user ?: return
        viewModelScope.launch {
            if (dao.isFavorite(username, character.id)) dao.removeFavorite(username, character.id)
            else dao.addFavorite(FavoriteEntity(username, character.id))
            refreshSaved()
        }
    }

    fun toggleWatched(episode: Episode) {
        val username = user ?: return
        viewModelScope.launch {
            if (dao.isWatched(username, episode.id)) dao.unmarkWatched(username, episode.id)
            else dao.markWatched(WatchedEpisodeEntity(username, episode.id))
            watchedIds = dao.watchedIds(username).toSet()
        }
    }

    fun refreshSaved() {
        val username = user ?: return
        viewModelScope.launch {
            favoriteIds = dao.favoriteIds(username).toSet()
            watchedIds = dao.watchedIds(username).toSet()
            favorites = favoriteIds.mapNotNull { id -> runCatching { api.character(id) }.getOrNull() }
        }
    }

    private fun String.deriveKey(salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
