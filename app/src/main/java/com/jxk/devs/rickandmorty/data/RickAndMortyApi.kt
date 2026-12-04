package com.jxk.devs.rickandmorty.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Character(
    val id: Int,
    val name: String,
    val status: String,
    val species: String,
    val gender: String,
    val image: String,
    val location: String,
    val origin: String
)
data class Episode(val id: Int, val name: String, val code: String)
data class CharacterPage(val characters: List<Character>, val nextPage: Int?)

class RickAndMortyApi {
    suspend fun characters(page: Int, name: String = "", status: String = "", species: String = ""): CharacterPage =
        withContext(Dispatchers.IO) {
            val params = listOf(
                "page=" + page,
                name.takeIf { it.isNotBlank() }?.let { "name=" + enc(it) },
                status.takeIf { it.isNotBlank() && it != "Todos" }?.let { "status=" + enc(it.lowercase()) },
                species.takeIf { it.isNotBlank() && it != "Todas" }?.let { "species=" + enc(it) }
            ).filterNotNull().joinToString("&")
            val json = request("https://rickandmortyapi.com/api/character?$params")
            val info = json.optJSONObject("info")
            val results = json.optJSONArray("results")
            val items = (0 until (results?.length() ?: 0)).mapNotNull { i ->
                results?.optJSONObject(i)?.toCharacter()
            }
            val next = info?.optString("next").orEmpty()
            CharacterPage(items, Regex("[?&]page=(\\d+)").find(next)?.groupValues?.get(1)?.toIntOrNull())
        }

    suspend fun character(id: Int): Character = withContext(Dispatchers.IO) {
        request("https://rickandmortyapi.com/api/character/" + id).toCharacter()
    }

    suspend fun episodes(character: Character): List<Episode> = withContext(Dispatchers.IO) {
        val characterJson = request("https://rickandmortyapi.com/api/character/" + character.id)
        val urls = characterJson.optJSONArray("episode") ?: return@withContext emptyList()
        val ids = (0 until urls.length()).mapNotNull { index ->
            Regex("/episode/(\\d+)$").find(urls.optString(index))?.groupValues?.get(1)
        }
        if (ids.isEmpty()) return@withContext emptyList()
        val result = if (ids.size == 1) {
            listOf(request("https://rickandmortyapi.com/api/episode/" + ids.single()))
        } else {
            requestArray("https://rickandmortyapi.com/api/episode/" + ids.joinToString(","))
        }
        result.map { Episode(it.optInt("id"), it.optString("name"), it.optString("episode")) }
    }

    private fun JSONObject.toCharacter() = Character(
        id = optInt("id"),
        name = optString("name", "Desconocido"),
        status = optString("status", "Unknown"),
        species = optString("species", "Unknown"),
        gender = optString("gender", "Unknown"),
        image = optString("image"),
        location = optJSONObject("location")?.optString("name").orEmpty(),
        origin = optJSONObject("origin")?.optString("name").orEmpty()
    )

    private fun requestArray(url: String): List<JSONObject> {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val code = connection.responseCode
            if (code !in 200..299) error(if (code == 404) "No se encontraron resultados" else "Error de red ($code)")
            val array = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            (0 until array.length()).map { array.getJSONObject(it) }
        } finally {
            connection.disconnect()
        }
    }

    private fun request(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 12_000
        connection.readTimeout = 12_000
        connection.setRequestProperty("Accept", "application/json")
        return try {
            val code = connection.responseCode
            if (code !in 200..299) error(if (code == 404) "No se encontraron resultados" else "Error de red ($code)")
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")
}
