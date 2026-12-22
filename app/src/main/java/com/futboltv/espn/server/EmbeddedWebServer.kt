package com.futboltv.espn.server

import android.content.Context
import com.futboltv.espn.data.model.Channel
import com.futboltv.espn.data.model.FootballMatch
import com.futboltv.espn.data.model.Playlist
import com.futboltv.espn.data.model.PlaylistType
import com.futboltv.espn.data.model.ServerConfig
import com.futboltv.espn.data.repository.IPTVRepository
import com.futboltv.espn.utils.NetworkUtils
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ServerStatusResponse(
    val isServerRunning: Boolean,
    val localIp: String,
    val port: Int,
    val playlistCount: Int,
    val channelCount: Int,
    val matchCount: Int
)

@Serializable
data class AddPlaylistRequest(
    val name: String,
    val type: PlaylistType = PlaylistType.M3U,
    val url: String? = null,
    val xtreamServerUrl: String? = null,
    val xtreamUsername: String? = null,
    val xtreamPassword: String? = null,
    val rawContent: String? = null
)

@Serializable
data class ToggleFavoriteRequest(
    val channelId: String,
    val isFavorite: Boolean
)

@Serializable
data class CustomServerRequest(
    val url: String
)

class EmbeddedWebServer(private val context: Context) {

    private val repository = IPTVRepository(context)
    private var serverEngine: EmbeddedServer<*, *>? = null
    private val scope = CoroutineScope(Dispatchers.IO)

    fun startServer(customPort: Int? = null) {
        if (serverEngine != null) return

        scope.launch {
            val config = repository.getServerConfig()
            val port = customPort ?: config.port

            val engine = embeddedServer(CIO, port = port) {
                install(ContentNegotiation) {
                    json(Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        prettyPrint = true
                    })
                }

                install(CORS) {
                    allowMethod(HttpMethod.Options)
                    allowMethod(HttpMethod.Get)
                    allowMethod(HttpMethod.Post)
                    allowMethod(HttpMethod.Put)
                    allowMethod(HttpMethod.Delete)
                    allowHeader(HttpHeaders.ContentType)
                    allowHeader(HttpHeaders.Authorization)
                    anyHost()
                }

                routing {
                    // Dashboard HTML
                    get("/") {
                        call.respondText(
                            text = WebDashboardHtml.getDashboardHtml(),
                            contentType = ContentType.Text.Html
                        )
                    }

                    // Status API
                    get("/api/status") {
                        val localIp = NetworkUtils.getLocalIpAddress(context)
                        val playlists = repository.getAllPlaylists()
                        val channelCount = repository.getChannelCount()
                        val matches = repository.getAllMatchesFlow().first()

                        call.respond(
                            ServerStatusResponse(
                                isServerRunning = true,
                                localIp = localIp,
                                port = port,
                                playlistCount = playlists.size,
                                channelCount = channelCount,
                                matchCount = matches.size
                            )
                        )
                    }

                    // Playlists API
                    get("/api/playlists") {
                        call.respond(repository.getAllPlaylists())
                    }

                    post("/api/playlists") {
                        val req = call.receive<AddPlaylistRequest>()
                        val playlist = when (req.type) {
                            PlaylistType.M3U -> repository.addM3uPlaylist(req.name, req.url, req.rawContent)
                            PlaylistType.XTREAM -> {
                                if (req.xtreamServerUrl.isNullOrBlank() || req.xtreamUsername.isNullOrBlank() || req.xtreamPassword.isNullOrBlank()) {
                                    call.respond(HttpStatusCode.BadRequest, "Missing Xtream details")
                                    return@post
                                }
                                repository.addXtreamPlaylist(req.name, req.xtreamServerUrl, req.xtreamUsername, req.xtreamPassword)
                            }
                            PlaylistType.CUSTOM_SERVER -> {
                                if (req.url.isNullOrBlank()) {
                                    call.respond(HttpStatusCode.BadRequest, "Missing Custom Server URL")
                                    return@post
                                }
                                repository.addCustomServerPlaylist(req.name, req.url)
                            }
                        }
                        call.respond(HttpStatusCode.Created, playlist)
                    }

                    delete("/api/playlists/{id}") {
                        val id = call.parameters["id"]
                        if (id.isNullOrBlank()) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid ID")
                            return@delete
                        }
                        repository.deletePlaylist(id)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "deleted"))
                    }

                    post("/api/playlists/{id}/sync") {
                        val id = call.parameters["id"]
                        if (id.isNullOrBlank()) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid ID")
                            return@post
                        }
                        repository.syncPlaylist(id)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "synced"))
                    }

                    // Channels API (CursorWindow-safe paged/capped)
                    get("/api/channels") {
                        val playlistId = call.request.queryParameters["playlistId"]
                        val group = call.request.queryParameters["group"]
                        val search = call.request.queryParameters["search"]
                        val favoriteOnly = call.request.queryParameters["favoriteOnly"]?.toBooleanStrictOrNull() ?: false
                        val limit = call.request.queryParameters["limit"]?.toIntOrNull()?.coerceIn(1, 500) ?: 500
                        val offset = call.request.queryParameters["offset"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0

                        var channels: List<Channel> = if (!search.isNullOrBlank()) {
                            repository.searchChannels(search)
                        } else if (!playlistId.isNullOrBlank()) {
                            repository.getChannelsByPlaylistPaged(playlistId, limit, offset)
                        } else if (favoriteOnly) {
                            repository.getFavoriteChannelsFlow().first()
                        } else {
                            repository.getAllChannelsPaged(limit, offset)
                        }

                        if (!group.isNullOrBlank()) {
                            channels = channels.filter { it.groupTitle.equals(group, ignoreCase = true) }
                        }
                        if (favoriteOnly) {
                            channels = channels.filter { it.isFavorite }
                        }

                        call.respond(channels)
                    }

                    post("/api/channels/favorite") {
                        val req = call.receive<ToggleFavoriteRequest>()
                        repository.toggleChannelFavorite(req.channelId, req.isFavorite)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "updated"))
                    }

                    delete("/api/channels/{id}") {
                        val id = call.parameters["id"]
                        if (id.isNullOrBlank()) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid Channel ID")
                            return@delete
                        }
                        repository.deleteChannel(id)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "deleted"))
                    }

                    // Football Matches API
                    get("/api/matches") {
                        call.respond(repository.getAllMatchesFlow().first())
                    }

                    post("/api/matches") {
                        val match = call.receive<FootballMatch>()
                        repository.saveMatch(match)
                        call.respond(HttpStatusCode.OK, match)
                    }

                    delete("/api/matches/{id}") {
                        val id = call.parameters["id"]
                        if (id.isNullOrBlank()) {
                            call.respond(HttpStatusCode.BadRequest, "Invalid Match ID")
                            return@delete
                        }
                        repository.deleteMatch(id)
                        call.respond(HttpStatusCode.OK, mapOf("status" to "deleted"))
                    }

                    // Server Config API
                    get("/api/configs") {
                        call.respond(repository.getServerConfig())
                    }

                    post("/api/configs/custom-servers") {
                        val req = call.receive<CustomServerRequest>()
                        repository.addCustomPluginUrl(req.url)
                        call.respond(HttpStatusCode.OK, repository.getServerConfig())
                    }
                }
            }

            try {
                engine.start(wait = false)
                serverEngine = engine
            } catch (e: Exception) {
                e.printStackTrace()
                serverEngine = null
            }
        }
    }

    fun stopServer() {
        try {
            serverEngine?.stop(500, 1000)
        } catch (_: Exception) {
        }
        serverEngine = null
    }

    fun isRunning(): Boolean = serverEngine != null
}
