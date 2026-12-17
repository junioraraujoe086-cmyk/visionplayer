package com.vision.player

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

class AppVM(app: Application) : AndroidViewModel(app) {
    val store = Store(app)
    var creds by mutableStateOf(store.creds()); private set
    var account by mutableStateOf<Account?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var busy by mutableStateOf(false); private set
    var liveExt by mutableStateOf(store.liveExt); private set
    var liveCats by mutableStateOf(emptyList<Cat>()); private set
    var channels by mutableStateOf(emptyList<Channel>()); private set
    var movieCats by mutableStateOf(emptyList<Cat>()); private set
    var movies by mutableStateOf(emptyList<Movie>()); private set
    var seriesCats by mutableStateOf(emptyList<Cat>()); private set
    var shows by mutableStateOf(emptyList<Show>()); private set
    var favs by mutableStateOf(store.favs()); private set

    private var api: Api? = null
    private var loadingMovies = false
    private var loadingShows = false

    init { creds?.let { connect(it, false) } }

    fun connect(c: Creds, save: Boolean = true) {
        busy = true
        error = null
        viewModelScope.launch {
            try {
                val a = Api(c, store.liveExt)
                val acc = withContext(Dispatchers.IO) { a.account() }
                if (save) store.save(c)
                api = a
                creds = c
                account = acc
                loadLive()
            } catch (e: JSONException) {
                error = "Resposta inválida. Confira a URL do servidor (ex: http://servidor.com:8080)."
                busy = false
            } catch (e: Exception) {
                error = e.message ?: "Falha ao conectar"
                busy = false
            }
        }
    }

    fun loadLive() {
        val a = api ?: return
        busy = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { a.cats("get_live_categories") to a.live() }
                liveCats = r.first
                channels = r.second
            } catch (e: Exception) {
                error = e.message ?: "Erro ao carregar canais"
            }
            busy = false
        }
    }

    fun ensureMovies() {
        val a = api ?: return
        if (movies.isNotEmpty() || loadingMovies) return
        loadingMovies = true
        busy = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { a.cats("get_vod_categories") to a.movies() }
                movieCats = r.first
                movies = r.second
            } catch (e: Exception) {
                error = e.message ?: "Erro ao carregar filmes"
            }
            loadingMovies = false
            busy = false
        }
    }

    fun ensureShows() {
        val a = api ?: return
        if (shows.isNotEmpty() || loadingShows) return
        loadingShows = true
        busy = true
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { a.cats("get_series_categories") to a.shows() }
                seriesCats = r.first
                shows = r.second
            } catch (e: Exception) {
                error = e.message ?: "Erro ao carregar séries"
            }
            loadingShows = false
            busy = false
        }
    }

    suspend fun episodes(id: String): List<Episode> = withContext(Dispatchers.IO) { api!!.episodes(id) }

    fun toggleFav(key: String) {
        favs = if (key in favs) favs - key else favs + key
        store.setFavs(favs)
    }

    fun clearFavs() { favs = emptySet(); store.setFavs(favs) }

    fun setLiveExt(e: String) {
        store.liveExt = e
        liveExt = e
        creds?.let { api = Api(it, e) }
        loadLive()
    }

    fun reload() {
        movies = emptyList(); shows = emptyList()
        creds?.let { connect(it, false) }
    }

    fun logout() {
        store.logout()
        creds = null; account = null; api = null
        channels = emptyList(); movies = emptyList(); shows = emptyList()
    }
}
