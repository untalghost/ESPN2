package com.futboltv.espn.data.iptv.xtream

import com.futboltv.espn.data.iptv.ChannelCategoryHelper
import com.futboltv.espn.data.model.Channel
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.channels.UnresolvedAddressException
import java.util.UUID

class XtreamCodesClient {

    private val client = HttpClient(CIO) {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 45_000
            socketTimeoutMillis = 45_000
        }
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                coerceInputValues = true
            })
        }
    }

    private fun sanitizeServerUrl(url: String): String {
        var clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "http://$clean"
        }
        return clean.trimEnd('/')
    }

    suspend fun authenticate(
        serverUrl: String,
        username: String,
        password: String
    ): XtreamAuthResponse {
        val baseUrl = sanitizeServerUrl(serverUrl)
        val endpoint = "$baseUrl/player_api.php"
        return client.get(endpoint) {
            header("User-Agent", "IPTVSmartersPro")
            parameter("username", username)
            parameter("password", password)
        }.body()
    }

    suspend fun getCategories(
        serverUrl: String,
        username: String,
        password: String
    ): List<XtreamCategory> {
        val baseUrl = sanitizeServerUrl(serverUrl)
        val endpoint = "$baseUrl/player_api.php"
        return try {
            client.get(endpoint) {
                header("User-Agent", "IPTVSmartersPro")
                parameter("username", username)
                parameter("password", password)
                parameter("action", "get_live_categories")
            }.body()
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            throw e
        } catch (e: UnresolvedAddressException) {
            throw e
        } catch (e: ConnectException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun getLiveStreams(
        serverUrl: String,
        username: String,
        password: String,
        categoryId: String? = null
    ): List<XtreamStream> {
        val baseUrl = sanitizeServerUrl(serverUrl)
        val endpoint = "$baseUrl/player_api.php"
        return client.get(endpoint) {
            header("User-Agent", "IPTVSmartersPro")
            parameter("username", username)
            parameter("password", password)
            parameter("action", "get_live_streams")
            if (!categoryId.isNullOrBlank()) {
                parameter("category_id", categoryId)
            }
        }.body()
    }

    suspend fun fetchAsChannels(
        playlistId: String,
        serverUrl: String,
        username: String,
        password: String
    ): List<Channel> {
        val baseUrl = sanitizeServerUrl(serverUrl)
        val categories = getCategories(baseUrl, username, password).associateBy { it.categoryId }
        val streams = getLiveStreams(baseUrl, username, password)

        val channels = ArrayList<Channel>(streams.size / 4)
        streams.forEachIndexed { index, stream ->
            val groupName = categories[stream.categoryId]?.categoryName ?: "General"
            val channelName = stream.name
            if (!ChannelCategoryHelper.isSportsChannel(channelName, groupName)) {
                return@forEachIndexed
            }

            val streamUrl = "$baseUrl/live/$username/$password/${stream.streamId}.m3u8"
            val isFootball = ChannelCategoryHelper.isFootballChannel(channelName, groupName)
            val category = ChannelCategoryHelper.classifyNameAndGroup(channelName, groupName)

            channels.add(
                Channel(
                    id = UUID.nameUUIDFromBytes("$playlistId-${stream.streamId}".toByteArray()).toString(),
                    playlistId = playlistId,
                    name = channelName,
                    logoUrl = stream.streamIcon,
                    groupTitle = groupName,
                    tvgId = stream.epgChannelId,
                    tvgName = channelName,
                    streamUrl = streamUrl,
                    backupUrls = listOf(
                        "$baseUrl/live/$username/$password/${stream.streamId}.ts",
                        "$baseUrl/$username/$password/${stream.streamId}"
                    ),
                    isFavorite = false,
                    orderIndex = index,
                    isFootballChannel = isFootball,
                    category = category
                )
            )
        }

        return channels
    }
}
