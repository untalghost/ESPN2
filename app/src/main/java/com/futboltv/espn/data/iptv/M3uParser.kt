package com.futboltv.espn.data.iptv

import com.futboltv.espn.data.model.Channel
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.UUID

object M3uParser {

    fun parse(content: String, playlistId: String): List<Channel> {
        if (content.isBlank()) return emptyList()
        val channels = ArrayList<Channel>(256)
        parseLines(content.lineSequence(), playlistId, channels)
        return channels
    }

    fun parseFromStream(inputStream: InputStream, playlistId: String): List<Channel> {
        val channels = ArrayList<Channel>(1024)
        BufferedReader(InputStreamReader(inputStream), 32 * 1024).use { reader ->
            parseLines(reader.lineSequence(), playlistId, channels)
        }
        return channels
    }

    private fun parseLines(lines: Sequence<String>, playlistId: String, outChannels: MutableList<Channel>) {
        var currentTvgId: String? = null
        var currentTvgName: String? = null
        var currentLogoUrl: String? = null
        var currentGroupTitle = "General"
        var currentChannelName: String? = null
        var currentUserAgent: String? = null
        var currentReferer: String? = null
        var currentHeaders: MutableMap<String, String>? = null
        var orderIndex = 0

        for (rawLine in lines) {
            val line = rawLine.trim().trimStart('\uFEFF')
            if (line.isEmpty()) continue

            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val attributeSection: String
                    val nameSection: String
                    val commaIndex = line.indexOf(',')
                    if (commaIndex != -1) {
                        attributeSection = line.substring(8, commaIndex)
                        nameSection = line.substring(commaIndex + 1).trim()
                    } else {
                        attributeSection = line.substring(8)
                        nameSection = "Channel ${outChannels.size + 1}"
                    }

                    currentChannelName = nameSection
                    currentTvgId = extractAttribute(attributeSection, "tvg-id")
                    currentTvgName = extractAttribute(attributeSection, "tvg-name")
                    currentLogoUrl = extractAttribute(attributeSection, "tvg-logo")
                    val parsedGroup = extractAttribute(attributeSection, "group-title")
                    currentGroupTitle = if (!parsedGroup.isNullOrBlank()) parsedGroup.trim() else "General"
                }
                line.startsWith("#EXTGRP:", ignoreCase = true) -> {
                    val grp = line.substring(8).trim()
                    if (grp.isNotBlank()) {
                        currentGroupTitle = grp
                    }
                }
                line.startsWith("#EXTVLCOPT:", ignoreCase = true) -> {
                    val opt = line.substring(11).trim()
                    if (opt.startsWith("http-user-agent=", ignoreCase = true)) {
                        val ua = opt.substring(16).trim()
                        currentUserAgent = ua
                        val map = currentHeaders ?: mutableMapOf<String, String>().also { currentHeaders = it }
                        map["User-Agent"] = ua
                    } else if (opt.startsWith("http-referrer=", ignoreCase = true) || opt.startsWith("http-referer=", ignoreCase = true)) {
                        val ref = opt.substring(opt.indexOf('=') + 1).trim()
                        currentReferer = ref
                        val map = currentHeaders ?: mutableMapOf<String, String>().also { currentHeaders = it }
                        map["Referer"] = ref
                    }
                }
                !line.startsWith("#") -> {
                    val streamUrl = line
                    val channelName = currentChannelName ?: "Channel ${outChannels.size + 1}"
                    val group = currentGroupTitle.ifBlank { "General" }

                    if (ChannelCategoryHelper.isSportsChannel(channelName, group)) {
                        val isFootball = ChannelCategoryHelper.isFootballChannel(channelName, group)
                        val category = ChannelCategoryHelper.classifyNameAndGroup(channelName, group)

                        val channel = Channel(
                            id = UUID.nameUUIDFromBytes("$playlistId-$streamUrl-$orderIndex".toByteArray()).toString(),
                            playlistId = playlistId,
                            name = channelName,
                            logoUrl = currentLogoUrl,
                            groupTitle = group,
                            tvgId = currentTvgId,
                            tvgName = currentTvgName ?: currentChannelName,
                            streamUrl = streamUrl,
                            headers = currentHeaders?.toMap() ?: emptyMap(),
                            userAgent = currentUserAgent,
                            referer = currentReferer,
                            isFavorite = false,
                            orderIndex = orderIndex,
                            isFootballChannel = isFootball,
                            category = category
                        )
                        outChannels.add(channel)
                    }
                    orderIndex++

                    // Reset for next entry
                    currentChannelName = null
                    currentTvgId = null
                    currentTvgName = null
                    currentLogoUrl = null
                    currentGroupTitle = "General"
                    currentUserAgent = null
                    currentReferer = null
                    currentHeaders = null
                }
            }
        }
    }

    /**
     * Zero-Regex fast attribute extractor supporting quoted (`key="value"`) and unquoted (`key=value`).
     */
    private fun extractAttribute(source: String, attributeName: String): String? {
        var searchFrom = 0
        val attrLen = attributeName.length
        while (searchFrom < source.length) {
            val idx = source.indexOf(attributeName, startIndex = searchFrom, ignoreCase = true)
            if (idx == -1) return null

            // Ensure boundary before attribute name
            if (idx > 0 && !source[idx - 1].isWhitespace() && source[idx - 1] != ',') {
                searchFrom = idx + attrLen
                continue
            }

            val eqIdx = idx + attrLen
            if (eqIdx >= source.length || source[eqIdx] != '=') {
                searchFrom = idx + attrLen
                continue
            }

            val valStart = eqIdx + 1
            if (valStart >= source.length) return null

            return if (source[valStart] == '"') {
                val closeQuote = source.indexOf('"', startIndex = valStart + 1)
                if (closeQuote != -1) source.substring(valStart + 1, closeQuote) else null
            } else {
                var end = valStart
                while (end < source.length && !source[end].isWhitespace() && source[end] != ',') {
                    end++
                }
                if (end > valStart) source.substring(valStart, end) else null
            }
        }
        return null
    }
}
