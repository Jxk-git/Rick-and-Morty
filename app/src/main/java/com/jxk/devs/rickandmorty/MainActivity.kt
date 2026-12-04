package com.jxk.devs.rickandmorty

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.jxk.devs.rickandmorty.data.AppViewModel
import com.jxk.devs.rickandmorty.data.Character
import com.jxk.devs.rickandmorty.data.Episode
import com.jxk.devs.rickandmorty.data.LocalDatabase
import com.jxk.devs.rickandmorty.ui.theme.RickAndMortyTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : FragmentActivity() {
    private lateinit var model: AppViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = LocalDatabase.get(applicationContext).dao()
        model = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(dao) as T
        })[AppViewModel::class.java]

        setContent {
            RickAndMortyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (model.user == null) {
                        LoginScreen(model)
                    } else {
                        ExplorerScreen(
                            model = model,
                            onFavorites = { authenticateForFavorites() },
                            onLogout = { MainActivity.favoritesUnlocked = false; model.logout() }
                        )
                    }
                }
            }
        }
    }

    private fun authenticateForFavorites() {
        val manager = BiometricManager.from(this)
        if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
            != BiometricManager.BIOMETRIC_SUCCESS
        ) {
            android.widget.Toast.makeText(this, "Configura una huella o biometría en el dispositivo para entrar a favoritos.", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    favoritesUnlocked = true
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Tus favoritos")
                .setSubtitle("Confirma tu identidad para continuar")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText("Cancelar")
                .build()
        )
    }

    companion object {
        var favoritesUnlocked by mutableStateOf(false)
    }
}

@Composable
private fun LoginScreen(model: AppViewModel) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (creating) "Crea tu acceso" else "Bienvenido", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(username, { username = it }, label = { Text("Usuario") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            password, { password = it }, label = { Text("Contraseña") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        model.authError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp)) }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                busy = true
                model.login(username, password, creating) { busy = false }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(if (busy) "Un momento…" else if (creating) "Crear cuenta local" else "Entrar") }
        TextButton(onClick = { creating = !creating }) {
            Text(if (creating) "Ya tengo una cuenta · Iniciar sesión" else "Crear una cuenta local")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExplorerScreen(model: AppViewModel, onFavorites: () -> Unit, onLogout: () -> Unit) {
    var tab by remember { mutableStateOf("personajes") }
    var selected by remember { mutableStateOf<Character?>(null) }
    var search by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Todos") }
    var species by remember { mutableStateOf("Todas") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected != null) selected!!.name else "Rick and Morty", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (selected != null) TextButton(onClick = { selected = null }) { Text("← Atrás") }
                },
                actions = {
                    if (selected == null) IconButton(onClick = onLogout) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                    }
                }
            )
        },
        bottomBar = {
            if (selected == null) NavigationBar {
                NavigationBarItem(
                    selected = tab == "personajes",
                    onClick = { tab = "personajes" },
                    icon = { Icon(Icons.Default.Home, null) },
                    label = { Text("Personajes") }
                )
                NavigationBarItem(
                    selected = tab == "favoritos",
                    onClick = { tab = "favoritos"; onFavorites() },
                    icon = { Icon(Icons.Default.Favorite, null) },
                    label = { Text("Favoritos") }
                )
            }
        }
    ) { padding ->
        when {
            selected != null -> CharacterDetail(
                character = selected!!,
                episodes = model.episodes,
                watched = model.watchedIds,
                favorite = model.favoriteIds.contains(selected!!.id),
                onFavorite = { model.toggleFavorite(selected!!) },
                onWatched = model::toggleWatched,
                modifier = Modifier.padding(padding)
            )
            tab == "favoritos" -> {
                if (!MainActivity.favoritesUnlocked) {
                    Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Favoritos protegidos", style = MaterialTheme.typography.titleLarge)
                        Text("Usa tu huella para ver tu colección.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = onFavorites, modifier = Modifier.padding(top = 16.dp)) { Text("Autenticar") }
                    }
                } else {
                    CharacterList(
                        characters = model.favorites,
                        loading = false,
                        loadingMore = false,
                        error = null,
                        emptyMessage = "Aún no tienes personajes favoritos.",
                        onRefresh = model::refreshSaved,
                        onLoadMore = {},
                        onSelect = { selected = it; model.loadDetail(it) },
                        isFavorite = { true },
                        onFavorite = model::toggleFavorite,
                        modifier = Modifier.padding(padding)
                    )
                }
            }
            else -> {
                Column(Modifier.fillMaxSize().padding(padding)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it; model.setFilters(search = it, newStatus = status, newSpecies = species) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        placeholder = { Text("Buscar personaje…") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true
                    )
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(selected = status != "Todos", onClick = {
                            status = when (status) { "Todos" -> "Alive"; "Alive" -> "Dead"; "Dead" -> "Unknown"; else -> "Todos" }
                            model.setFilters(search, status, species)
                        }, label = { Text("Estado: $status") })
                        FilterChip(selected = species != "Todas", onClick = {
                            species = when (species) { "Todas" -> "Human"; "Human" -> "Alien"; "Alien" -> "Robot"; else -> "Todas" }
                            model.setFilters(search, status, species)
                        }, label = { Text("Especie: $species") })
                    }
                    CharacterList(
                        characters = model.characters,
                        loading = model.loading,
                        loadingMore = model.loadingMore,
                        error = model.error,
                        emptyMessage = "No encontramos personajes con esos filtros.",
                        onRefresh = { model.load(reset = true) },
                        onLoadMore = { model.load() },
                        onSelect = { selected = it; model.loadDetail(it) },
                        isFavorite = { model.favoriteIds.contains(it.id) },
                        onFavorite = model::toggleFavorite,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CharacterList(
    characters: List<Character>,
    loading: Boolean,
    loadingMore: Boolean,
    error: String?,
    emptyMessage: String,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onSelect: (Character) -> Unit,
    isFavorite: (Character) -> Boolean,
    onFavorite: (Character) -> Unit,
    modifier: Modifier = Modifier
) {
    val state = rememberLazyListState()
    LaunchedEffect(state, characters.size, loadingMore, loading, error) {
        snapshotFlow { state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collectLatest { index ->
                if (characters.isNotEmpty() && index >= characters.size - 3 && !loadingMore && !loading && error == null) onLoadMore()
            }
    }
    PullToRefreshBox(isRefreshing = loading, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        when {
            characters.isEmpty() && loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            characters.isEmpty() && error != null -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = onRefresh) { Text("Reintentar") }
                }
            }
            characters.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(emptyMessage) }
            else -> LazyColumn(state = state, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(characters, key = { it.id }) { character ->
                    CharacterCard(character, isFavorite(character), { onSelect(character) }, { onFavorite(character) })
                }
                if (loadingMore) item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                if (error != null) item { TextButton(onClick = onLoadMore) { Text("Error de conexión · Reintentar") } }
            }
        }
    }
}

@Composable
private fun CharacterCard(character: Character, favorite: Boolean, onClick: () -> Unit, onFavorite: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = character.image,
                contentDescription = "Foto de ${character.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(86.dp).clip(RoundedCornerShape(14.dp))
            )
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(character.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(character.species, style = MaterialTheme.typography.bodyMedium)
                Text("● ${character.status}", style = MaterialTheme.typography.labelMedium, color = if (character.status == "Alive") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onFavorite) {
                Icon(if (favorite) Icons.Default.Favorite else Icons.Default.Star, contentDescription = if (favorite) "Quitar de favoritos" else "Marcar favorito", tint = if (favorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CharacterDetail(
    character: Character,
    episodes: List<Episode>,
    watched: Set<Int>,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onWatched: (Episode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            AsyncImage(
                model = character.image,
                contentDescription = "Imagen de ${character.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(300.dp)
            )
            Column(Modifier.padding(20.dp)) {
                Text(character.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${character.status} · ${character.species} · ${character.gender}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Origen: ${character.origin}", modifier = Modifier.padding(top = 12.dp))
                Text("Última ubicación: ${character.location}")
                Button(onClick = onFavorite, modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Icon(if (favorite) Icons.Default.Favorite else Icons.Default.Star, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (favorite) "Quitar de favoritos" else "Añadir a favoritos")
                }
                Text("Episodios", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
            }
        }
        if (episodes.isEmpty()) {
            item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
        } else {
            items(episodes, key = { it.id }) { episode ->
                ListItem(
                    headlineContent = { Text(episode.name) },
                    supportingContent = { Text(episode.code) },
                    trailingContent = {
                        Checkbox(checked = watched.contains(episode.id), onCheckedChange = { onWatched(episode) })
                    }
                )
                HorizontalDivider()
            }
        }
    }
}
