package com.vision.player

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class Creds(val server: String, val user: String, val pass: String)
data class Cat(val id: String, val name: String)
data class Channel(val id: String, val name: String, val logo: String, val cat: String, val url: String)
data class Movie(val id: String, val name: String, val poster: String, val cat: String, val url: String)
data class Show(val id: String, val name: String, val poster: String, val cat: String)
data class Episode(val title: String, val season: Int, val num: Int, val url: String)
data class Account(
    val status: String, val expiry: Long, val maxConn: String, val activeConn: String,
    val trial: Boolean, val user: String, val server: String
)

class Store(ctx: Context) {
    private val p = ctx.getSharedPreferences("vision", Context.MODE_PRIVATE)

    fun creds(): Creds? {
        val s = p.getString("server", null) ?: return null
        return Creds(s, p.getString("user", "") ?: "", p.getString("pass", "") ?: "")
    }

    fun save(c: Creds) {
        p.edit().putString("server", c.server).putString("user", c.user).putString("pass", c.pass).apply()
    }

    fun logout() {
        p.edit().remove("server").remove("user").remove("pass").remove("lastLive").apply()
    }

    var lastLive: String?
        get() = p.getString("lastLive", null)
        set(v) { p.edit().putString("lastLive", v).apply() }

    var liveExt: String
        get() = p.getString("ext", "m3u8") ?: "m3u8"
        set(v) { p.edit().putString("ext", v).apply() }

    fun favs(): Set<String> = (p.getStringSet("favs", emptySet()) ?: emptySet()).toSet()
    fun setFavs(s: Set<String>) { p.edit().putStringSet("favs", s).apply() }

    fun pos(url: String): Long = p.getLong("pos:" + url.hashCode(), 0L)
    fun setPos(url: String, v: Long) { p.edit().putLong("pos:" + url.hashCode(), v).apply() }
}

private fun JSONObject.s(k: String): String {
    val v = opt(k)
    return if (v == null || v == JSONObject.NULL) "" else v.toString()
}

class Api(private val c: Creds, private val ext: String) {
    private val base = c.server.trim().trimEnd('/').let { if (it.startsWith("http")) it else "http://$it" }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(action: String?, extra: String = ""): String {
        val q = "$base/player_api.php?username=${enc(c.user)}&password=${enc(c.pass)}" +
            (if (action != null) "&action=$action" else "") + extra
        val con = URL(q).openConnection() as HttpURLConnection
        con.connectTimeout = 15000
        con.readTimeout = 90000
        con.setRequestProperty("User-Agent", "VisionPlayer/1.0")
        return con.inputStream.bufferedReader().use { it.readText() }
    }

    fun account(): Account {
        val ui = JSONObject(get(null)).getJSONObject("user_info")
        if (ui.s("auth") != "1") error("Usuário ou senha incorretos")
        return Account(
            ui.s("status"), ui.s("exp_date").toLongOrNull() ?: 0L,
            ui.s("max_connections").ifEmpty { "-" }, ui.s("active_cons").ifEmpty { "-" },
            ui.s("is_trial") == "1", c.user, base
        )
    }

    private fun objs(text: String): List<JSONObject> {
        val a = JSONArray(text)
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    fun cats(action: String): List<Cat> =
        objs(get(action)).map { Cat(it.s("category_id"), it.s("category_name")) }

    fun live(): List<Channel> = objs(get("get_live_streams")).map {
        val id = it.s("stream_id")
        Channel(id, it.s("name"), it.s("stream_icon"), it.s("category_id"), "$base/live/${c.user}/${c.pass}/$id.$ext")
    }

    fun movies(): List<Movie> = objs(get("get_vod_streams")).map {
        val id = it.s("stream_id")
        val e = it.s("container_extension").ifEmpty { "mp4" }
        Movie(id, it.s("name"), it.s("stream_icon"), it.s("category_id"), "$base/movie/${c.user}/${c.pass}/$id.$e")
    }

    fun shows(): List<Show> = objs(get("get_series")).map {
        Show(it.s("series_id"), it.s("name"), it.s("cover"), it.s("category_id"))
    }

    fun episodes(seriesId: String): List<Episode> {
        val e = JSONObject(get("get_series_info", "&series_id=$seriesId")).opt("episodes") as? JSONObject
            ?: return emptyList()
        val out = mutableListOf<Episode>()
        for (k in e.keys()) {
            val arr = e.getJSONArray(k)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val x = o.s("container_extension").ifEmpty { "mp4" }
                out += Episode(
                    o.s("title"),
                    o.s("season").toIntOrNull() ?: k.toIntOrNull() ?: 1,
                    o.s("episode_num").toIntOrNull() ?: (i + 1),
                    "$base/series/${c.user}/${c.pass}/${o.s("id")}.$x"
                )
            }
        }
        return out.sortedWith(compareBy({ it.season }, { it.num }))
    }
}
