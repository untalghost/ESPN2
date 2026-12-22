package com.futboltv.espn.data.iptv

import com.futboltv.espn.data.model.Channel

object ChannelCategoryHelper {

    const val CATEGORY_ALL = "Todos"
    const val CATEGORY_FAVORITES = "Favoritos"
    const val CATEGORY_EVENTS = "Partidos en Vivo"
    const val CATEGORY_ESPN = "ESPN"
    const val CATEGORY_FOX_SPORTS = "FOX Sports"
    const val CATEGORY_TNT_TYC = "TNT & TyC"
    const val CATEGORY_DSPORTS_CLARO = "DSports & Claro"
    const val CATEGORY_LATAM_FOOTBALL = "Fútbol Latino"
    const val CATEGORY_EURO_FOOTBALL = "Fútbol Europeo"
    const val CATEGORY_WORLD_FOOTBALL = "Fútbol General"
    const val CATEGORY_OTHER_SPORTS = "Otros Deportes"
    const val CATEGORY_GENERAL = "General"

    val SPORTS_CATEGORIES = listOf(
        CATEGORY_EVENTS,
        CATEGORY_ESPN,
        CATEGORY_FOX_SPORTS,
        CATEGORY_TNT_TYC,
        CATEGORY_DSPORTS_CLARO,
        CATEGORY_LATAM_FOOTBALL,
        CATEGORY_EURO_FOOTBALL,
        CATEGORY_WORLD_FOOTBALL,
        CATEGORY_OTHER_SPORTS
    )

    private val SPORTS_CATEGORIES_SET = SPORTS_CATEGORIES.toSet()

    private val PRIORITY_ORDER = listOf(
        CATEGORY_ALL,
        CATEGORY_FAVORITES,
        CATEGORY_EVENTS,
        CATEGORY_ESPN,
        CATEGORY_FOX_SPORTS,
        CATEGORY_TNT_TYC,
        CATEGORY_DSPORTS_CLARO,
        CATEGORY_LATAM_FOOTBALL,
        CATEGORY_EURO_FOOTBALL,
        CATEGORY_WORLD_FOOTBALL,
        CATEGORY_OTHER_SPORTS
    )

    private val PRIORITY_SET = PRIORITY_ORDER.toSet()

    // Pre-compiled Regexes (never allocate inside per-channel loops!)
    private val SYMBOLS_REGEX = Regex("[★☆•►▶◆◇■□●○※☑⭐✓✔▫◘\uFE0F]+")
    private val LEADING_TV_PREFIX_REGEX = Regex("""^\s*TV\s*[|\-:/]*\s*""", RegexOption.IGNORE_CASE)
    private val LEADING_PUNCT_REGEX = Regex("""^\s*[\[(|/\-:]+\s*""")
    private val TRAILING_PUNCT_REGEX = Regex("""\s*[\])|/\-:]+\s*$""")
    private val PIPE_REGEX = Regex("""\s*\|\s*""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val COUNTRY_PREFIX_REGEX = Regex(
        """^(ES|LAT|LA|MX|AR|CO|CL|PE|US|USA|VIP|HD|FHD|SD|4K)\s*[-:|]?\s+""",
        RegexOption.IGNORE_CASE
    )
    private val VS_REGEX = Regex("""\bvs\.?\b""", RegexOption.IGNORE_CASE)
    private val TIME_EVENT_REGEX = Regex("""^\d{1,2}:\d{2}\s*[◘|\-]""")
    private val BOXING_WORD_REGEX = Regex("""\bbox(?:eo|ing)?\b""", RegexOption.IGNORE_CASE)

    private val ADULT_KEYWORDS = listOf(
        "adult", "adulto", "adultos", "xxx", "+18", "18+", "porn", "erotic", "playboy",
        "venus", "sextreme", "penthouse", "hustler"
    )

    private val NON_SPORTS_GROUP_KEYWORDS = listOf(
        "cine", "pelicula", "películas", "peliculas", "movie", "movies", "film",
        "series", "novela", "novelas", "telenovela", "infantil", "infantiles", "kids",
        "niños", "ninos", "cartoon", "anime", "noticias", "noticiero", "noticieros",
        "news", "documental", "documentales", "docu", "cultura", "ciencia",
        "musica", "música", "music", "radio", "religion", "religión", "religioso",
        "cristian", "iglesia", "catol", "catól", "variedades", "entretenimiento",
        "entertainment", "cocina", "hogar", "24/7", "24-7", "24 horas", "vod", "estrenos"
    )

    private val NON_SPORTS_NAME_KEYWORDS = listOf(
        "fox news", "cnn", "bbc news", "bbc world", "sky news", "tnt cine", "tnt series",
        "tnt novelas", "hbo", "cinemax", "starz", "cinecanal", "multipremier",
        "de película", "de pelicula", "paramount", "studio universal", "amc", "axn",
        "syfy", "warner", "universal tv", "sony channel", "disney channel",
        "disney jr", "disney junior", "nickelodeon", "nick jr", "cartoon network",
        "discovery kids", "boomerang", "tooncast", "baby tv", "babytv",
        "discovery channel", "nat geo", "national geographic", "animal planet",
        "history", "hgtv", "tlc", "mtv", "vh1", "htv", "telehit", "bandamax",
        "ewtn", "enlace", "tlnovelas", "las estrellas", "pasiones", "telenovela",
        "novelas", "noticias", "noticiero", "xbox", "jukebox", "boombox"
    )

    private val EXPLICIT_SPORTS_OVERRIDE_KEYWORDS = listOf(
        "deporte", "deportes", "sport", "sports", "futbol", "fútbol", "football",
        "soccer", "espn", "fox sports", "fox deportes", "tnt sports", "tyc sports",
        "dsports", "directv sports", "win sports", "goltv", "gol tv", "golperu",
        "gol peru", "tudn", "claro sports", "dazn", "bein", "sky sports", "ufc",
        "boxeo", "boxing", "nba", "nfl", "mlb", "nhl", "f1", "motogp", "wwe", "ppv"
    )

    private val EVENT_KEYWORDS = listOf(
        "evento", "eventos", "event", "events", "ppv", "enfrentamiento",
        "live event", "matchday", "jornada", "partido",
        "nba league pass", "nfl sunday", "mlb extra"
    )

    private val ESPN_KEYWORDS = listOf(
        "espn", "espndeportes", "star+ deportes", "disney+ deportes"
    )

    private val FOX_SPORTS_KEYWORDS = listOf(
        "fox sports", "foxsports", "fox deportes", "fs1", "fs2"
    )

    private val TNT_TYC_KEYWORDS = listOf(
        "tnt sports", "tntsports", "tyc sports", "tyc"
    )

    private val DSPORTS_CLARO_KEYWORDS = listOf(
        "dsports", "directv sports", "dirctv", "claro sports", "marca claro"
    )

    private val LATAM_FOOTBALL_KEYWORDS = listOf(
        "tudn", "win sports", "winsports", "gol tv", "goltv", "golperu", "gol peru",
        "gol caracol", "liga 1 max", "liga1 max", "vix deportes", "afizzionados",
        "adrenalina", "tigo sports", "vtv plus", "vtv+", "el canal del futbol",
        "ecdf", "cdf", "sportv", "premiere", "caze tv", "cazétv", "fanatiz",
        "liga mx", "liga pro", "ligapro", "liga betplay", "liga argentina",
        "liga profesional", "brasileirao", "brasileirão", "libertadores",
        "sudamericana", "conmebol", "concacaf", "copa america", "copa américa",
        "eliminatorias", "univision deportes", "telemundo deportes",
        "azteca deportes", "deportv", "tv pública deportes"
    )

    private val EURO_FOOTBALL_KEYWORDS = listOf(
        "dazn", "movistar laliga", "movistar liga", "m+ laliga", "m. laliga",
        "m+ liga", "bein", "sky sports", "bt sport", "eleven sports", "arena sport",
        "super sport", "supersport", "optus sport", "viaplay", "laliga", "la liga",
        "premier league", "premier", "champions", "europa league", "conference league",
        "serie a", "bundesliga", "ligue 1", "uefa", "eurocopa", "real madrid tv",
        "barca tv", "barça tv", "mutv", "lfctv"
    )

    private val WORLD_FOOTBALL_KEYWORDS = listOf(
        "futbol", "fútbol", "football", "soccer", "mls", "usl", "nwsl", "fifa",
        "mundial", "copa del mundo", "world cup", "futsal", "onefootball", "gol "
    )

    private val OTHER_SPORTS_KEYWORDS = listOf(
        "deporte", "deportes", "sport", "sports", "movistar deportes", "m+ deportes",
        "m. deportes", "eurosport", "teledeporte", "match tv", "px sports",
        "universal sports", "cbs sports", "nbc sports", "fubo sports",
        "zapping sports", "tv deportes", "cable deportes", "canal 11 deportes",
        "nba", "wnba", "nfl", "mlb", "nhl", "lidom", "beisbol", "béisbol",
        "tenis", "tennis", "atp", "wta", "padel", "pádel", "rugby", "golf",
        "ncaa", "ciclismo", "esport", "ufc", "wwe", "aew", "mma", "bellator",
        "wrestling", "wrestlemania", "boxeo", "boxing", "f1", "formula 1",
        "fórmula 1", "motogp", "nascar", "indycar", "automovilismo"
    )

    fun cleanGroupName(rawGroup: String?): String {
        if (rawGroup.isNullOrBlank()) return CATEGORY_GENERAL
        var cleaned = rawGroup
            .replace(SYMBOLS_REGEX, " ")
            .replace(LEADING_PUNCT_REGEX, "")
            .replace(LEADING_TV_PREFIX_REGEX, "")
            .replace(TRAILING_PUNCT_REGEX, "")
            .replace(PIPE_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

        cleaned = cleaned.replace(COUNTRY_PREFIX_REGEX, "").trim()

        return if (cleaned.isBlank() ||
            cleaned.equals("undefined", ignoreCase = true) ||
            cleaned.equals("uncategorized", ignoreCase = true)
        ) {
            CATEGORY_GENERAL
        } else {
            cleaned
        }
    }

    fun isSportsChannel(name: String, groupTitle: String?): Boolean {
        val nameLower = name.lowercase()
        val groupRawLower = (groupTitle ?: "").lowercase()

        if (isExcludedNonSports(nameLower, groupRawLower)) {
            return false
        }

        if (isLiveEvent(nameLower, groupRawLower)) {
            return true
        }

        return matchesAny(ESPN_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(FOX_SPORTS_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(TNT_TYC_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(DSPORTS_CLARO_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(LATAM_FOOTBALL_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(EURO_FOOTBALL_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(WORLD_FOOTBALL_KEYWORDS, groupRawLower, nameLower) ||
            matchesAny(OTHER_SPORTS_KEYWORDS, groupRawLower, nameLower) ||
            BOXING_WORD_REGEX.containsMatchIn(nameLower) ||
            BOXING_WORD_REGEX.containsMatchIn(groupRawLower)
    }

    private val NON_FOOTBALL_EVENT_KEYWORDS = listOf(
        "ufc", "wwe", "aew", "mma", "bellator", "boxeo", "boxing",
        "f1", "formula 1", "motogp", "nba", "nfl", "mlb", "nhl"
    )

    private val FOOTBALL_EVENT_KEYWORDS = listOf(
        "futbol", "fútbol", "football", "soccer", "vs", "liga",
        "copa", "champions", "libertadores", "sudamericana", "concacaf"
    )

    fun isFootballChannel(name: String, groupTitle: String?): Boolean {
        if (!isSportsChannel(name, groupTitle)) return false
        return when (classifyNameAndGroup(name, groupTitle)) {
            CATEGORY_ESPN,
            CATEGORY_FOX_SPORTS,
            CATEGORY_TNT_TYC,
            CATEGORY_DSPORTS_CLARO,
            CATEGORY_LATAM_FOOTBALL,
            CATEGORY_EURO_FOOTBALL,
            CATEGORY_WORLD_FOOTBALL -> true
            CATEGORY_EVENTS -> {
                val combined = "${name.lowercase()} ${(groupTitle ?: "").lowercase()}"
                !NON_FOOTBALL_EVENT_KEYWORDS.any { combined.contains(it) } ||
                    FOOTBALL_EVENT_KEYWORDS.any { combined.contains(it) }
            }
            else -> false
        }
    }

    private fun isExcludedNonSports(nameLower: String, groupRawLower: String): Boolean {
        if (matchesAny(ADULT_KEYWORDS, groupRawLower, nameLower)) {
            return true
        }
        if (matchesAny(NON_SPORTS_NAME_KEYWORDS, "", nameLower)) {
            return true
        }
        val groupHasNonSports = matchesAny(NON_SPORTS_GROUP_KEYWORDS, groupRawLower, "")
        if (groupHasNonSports && !matchesAny(EXPLICIT_SPORTS_OVERRIDE_KEYWORDS, groupRawLower, nameLower)) {
            return true
        }
        return false
    }

    fun classifyChannel(channel: Channel): String {
        if (channel.category.isNotBlank() && channel.category in SPORTS_CATEGORIES_SET) {
            return channel.category
        }
        return classifyNameAndGroup(channel.name, channel.groupTitle)
    }

    fun classifyNameAndGroup(name: String, groupTitle: String?): String {
        val nameLower = name.lowercase()
        val groupRawLower = (groupTitle ?: "").lowercase()

        // 1. Partidos y Eventos en vivo / PPV
        if (isLiveEvent(nameLower, groupRawLower)) {
            return CATEGORY_EVENTS
        }

        // 2. ESPN
        if (matchesAny(ESPN_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_ESPN
        }

        // 3. FOX Sports
        if (matchesAny(FOX_SPORTS_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_FOX_SPORTS
        }

        // 4. TNT Sports & TyC Sports
        if (matchesAny(TNT_TYC_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_TNT_TYC
        }

        // 5. DSports & Claro Sports
        if (matchesAny(DSPORTS_CLARO_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_DSPORTS_CLARO
        }

        // 6. Fútbol Latino
        if (matchesAny(LATAM_FOOTBALL_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_LATAM_FOOTBALL
        }

        // 7. Fútbol Europeo
        if (matchesAny(EURO_FOOTBALL_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_EURO_FOOTBALL
        }

        // 8. Fútbol General
        if (matchesAny(WORLD_FOOTBALL_KEYWORDS, groupRawLower, nameLower)) {
            return CATEGORY_WORLD_FOOTBALL
        }

        // 9. Otros Deportes (Motor, Combate, Baloncesto, Deportes generales)
        return CATEGORY_OTHER_SPORTS
    }

    private fun matchesAny(keywords: List<String>, groupLower: String, nameLower: String): Boolean {
        for (i in keywords.indices) {
            val kw = keywords[i]
            if ((groupLower.isNotEmpty() && groupLower.contains(kw)) ||
                (nameLower.isNotEmpty() && nameLower.contains(kw))
            ) {
                return true
            }
        }
        return false
    }

    fun isLiveEvent(nameLower: String, groupLower: String): Boolean {
        if (VS_REGEX.containsMatchIn(nameLower) || TIME_EVENT_REGEX.containsMatchIn(nameLower)) {
            return true
        }
        if (matchesAny(EVENT_KEYWORDS, groupLower, nameLower)) {
            return true
        }
        return false
    }

    fun buildOrderedCategories(channels: List<Channel>): List<String> {
        val discovered = HashSet<String>()
        for (ch in channels) {
            if (isSportsChannel(ch.name, ch.groupTitle)) {
                discovered.add(classifyChannel(ch))
            }
        }
        return orderDiscoveredCategories(discovered)
    }

    fun buildOrderedCategoriesFromCounts(counts: Map<String, Int>): List<String> {
        val discovered = counts.keys.filter { it in SPORTS_CATEGORIES_SET && (counts[it] ?: 0) > 0 }.toSet()
        return orderDiscoveredCategories(discovered)
    }

    private fun orderDiscoveredCategories(discovered: Set<String>): List<String> {
        val extraCategories = discovered
            .filter { it !in PRIORITY_SET }
            .sortedBy { it.lowercase() }

        val result = ArrayList<String>(discovered.size + 2)
        result.add(CATEGORY_ALL)
        result.add(CATEGORY_FAVORITES)
        for (i in 2 until PRIORITY_ORDER.size) {
            val cat = PRIORITY_ORDER[i]
            if (cat in discovered) {
                result.add(cat)
            }
        }
        result.addAll(extraCategories)
        return result
    }

    fun filterChannels(channels: List<Channel>, category: String): List<Channel> {
        return when (category) {
            CATEGORY_ALL -> channels
            CATEGORY_FAVORITES -> channels.filter { it.isFavorite }
            else -> channels.filter { classifyChannel(it).equals(category, ignoreCase = true) }
        }
    }
}
