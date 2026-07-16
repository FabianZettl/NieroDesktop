package dev.neiro.desktop.data.podcast

import dev.neiro.desktop.data.prefs.DesktopPreferences
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

/**
 * Podcasts have no server-side support (Navidrome returns 501 for getPodcasts), so this
 * is entirely client-side: subscriptions are just RSS feed URLs, parsed directly and
 * played by streaming the episode's own enclosure URL (see DesktopPlayer.playUrl).
 */
object PodcastRepository {
    private val http = HttpClient(CIO)
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(PodcastSubscription.serializer())

    // feedUrl -> (subscription, episodes), TTL 20 min
    private data class CacheEntry(val at: Long, val sub: PodcastSubscription, val episodes: List<PodcastEpisode>)
    private val cache = mutableMapOf<String, CacheEntry>()
    private const val CACHE_TTL_MS = 20 * 60_000L

    // ── Subscriptions ────────────────────────────────────────────────────────────

    fun loadSubscriptions(): List<PodcastSubscription> {
        val raw = DesktopPreferences.prefs.value.podcastSubscriptionsJson
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString(listSerializer, raw) }.getOrElse { emptyList() }
    }

    private fun persist(subs: List<PodcastSubscription>) {
        val cur = DesktopPreferences.prefs.value
        DesktopPreferences.save(cur.copy(podcastSubscriptionsJson = json.encodeToString(listSerializer, subs)))
    }

    suspend fun addSubscription(feedUrl: String): Result<PodcastSubscription> = runCatching {
        val subs = loadSubscriptions().toMutableList()
        require(subs.none { it.feedUrl == feedUrl }) { "Already subscribed" }
        val (sub, _) = fetchAndParse(feedUrl)
        subs.add(sub)
        persist(subs)
        sub
    }

    fun removeSubscription(id: String) {
        persist(loadSubscriptions().filter { it.id != id })
    }

    // ── OPML import/export ──────────────────────────────────────────────────────

    /** Standard OPML 2.0 podcast outline — importable by any podcast app. */
    fun exportOpml(): String {
        val subs = loadSubscriptions()
        val items = subs.joinToString("\n") { sub ->
            "    <outline text=\"${xmlEscape(sub.title)}\" title=\"${xmlEscape(sub.title)}\" type=\"rss\" xmlUrl=\"${xmlEscape(sub.feedUrl)}\"/>"
        }
        return """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<opml version="2.0">
            |  <head>
            |    <title>Neiro Podcast Subscriptions</title>
            |  </head>
            |  <body>
            |$items
            |  </body>
            |</opml>
        """.trimMargin()
    }

    data class OpmlImportResult(val added: Int, val alreadySubscribed: Int, val failed: Int)

    /** Adds every feed URL found in an OPML file's <outline xmlUrl="..."> entries. */
    suspend fun importOpml(xml: String): OpmlImportResult = withContext(Dispatchers.IO) {
        val urls = extractOpmlFeedUrls(xml)
        val existing = loadSubscriptions().map { it.feedUrl }.toSet()
        var added = 0
        var alreadySubscribed = 0
        var failed = 0
        for (url in urls) {
            if (url in existing) {
                alreadySubscribed++
                continue
            }
            addSubscription(url).onSuccess { added++ }.onFailure { failed++ }
        }
        OpmlImportResult(added, alreadySubscribed, failed)
    }

    private fun extractOpmlFeedUrls(xml: String): List<String> = runCatching {
        val factory = XMLInputFactory.newInstance().apply {
            setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, false)
            setProperty(XMLInputFactory.SUPPORT_DTD, false)
        }
        val reader = factory.createXMLStreamReader(xml.byteInputStream())
        val urls = mutableListOf<String>()
        while (reader.hasNext()) {
            if (reader.next() == XMLStreamConstants.START_ELEMENT && reader.localName == "outline") {
                reader.getAttributeValue(null, "xmlUrl")?.takeIf { it.isNotBlank() }?.let { urls.add(it) }
            }
        }
        reader.close()
        urls.distinct()
    }.getOrElse { emptyList() }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    // ── Episodes ──────────────────────────────────────────────────────────────────

    suspend fun fetchEpisodes(subscription: PodcastSubscription): List<PodcastEpisode> =
        runCatching { fetchAndParseOrCached(subscription.feedUrl).episodes }.getOrElse { emptyList() }

    /** Latest few episodes across all subscriptions, newest first — for the Home "Podcasts" section. */
    suspend fun getLatestEpisodes(limit: Int = 20): List<Pair<PodcastEpisode, PodcastSubscription>> {
        val subs = loadSubscriptions()
        return subs.flatMap { sub ->
            runCatching {
                fetchAndParseOrCached(sub.feedUrl).episodes.take(3).map { it to sub }
            }.getOrElse { emptyList() }
        }.sortedByDescending { it.first.pubDateMs ?: 0L }.take(limit)
    }

    // ── HTTP + parsing ────────────────────────────────────────────────────────────

    private suspend fun fetchAndParseOrCached(feedUrl: String): CacheEntry {
        cache[feedUrl]?.let { if (System.currentTimeMillis() - it.at < CACHE_TTL_MS) return it }
        val (sub, episodes) = fetchAndParse(feedUrl)
        val entry = CacheEntry(System.currentTimeMillis(), sub, episodes)
        cache[feedUrl] = entry
        return entry
    }

    private suspend fun fetchAndParse(feedUrl: String): Pair<PodcastSubscription, List<PodcastEpisode>> =
        withContext(Dispatchers.IO) {
            val bytes: ByteArray = http.get(feedUrl).body()
            bytes.inputStream().use { parseRss(feedUrl, it) }
        }

    private fun parseRss(feedUrl: String, stream: InputStream): Pair<PodcastSubscription, List<PodcastEpisode>> {
        val factory = XMLInputFactory.newInstance().apply {
            // Non-namespace-aware so tag names come through as-is, e.g. "itunes:image" —
            // matches how these feeds are conventionally parsed without needing namespace URIs.
            setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, false)
            setProperty(XMLInputFactory.SUPPORT_DTD, false)
        }
        val reader = factory.createXMLStreamReader(stream)

        var inItem = false
        var inChannelImage = false

        var chTitle = ""; var chDesc: String? = null
        var chImage: String? = null; var chAuthor: String? = null

        var epTitle = ""; var epDesc: String? = null; var epAudio = ""
        var epGuid = ""; var epImage: String? = null; var epDur: Long? = null
        var epDate: Long? = null; var epMime: String? = null

        val episodes = mutableListOf<PodcastEpisode>()

        fun resetEpisode() {
            epTitle = ""; epDesc = null; epAudio = ""; epGuid = ""
            epImage = null; epDur = null; epDate = null; epMime = null
        }

        while (reader.hasNext()) {
            val ev = reader.next()
            when (ev) {
                XMLStreamConstants.START_ELEMENT -> {
                    val tag = reader.localName
                    when {
                        tag == "item" -> inItem = true
                        tag == "image" && !inItem -> inChannelImage = true
                        tag == "title" && !inItem && !inChannelImage -> chTitle = reader.elementText
                        tag == "description" && !inItem -> if (chDesc == null) chDesc = reader.elementText
                        tag == "url" && inChannelImage -> if (chImage == null) chImage = reader.elementText
                        tag == "itunes:image" && !inItem -> if (chImage == null) chImage = reader.getAttributeValue(null, "href")
                        tag == "itunes:author" && !inItem -> if (chAuthor == null) chAuthor = reader.elementText
                        tag == "managingEditor" && !inItem -> if (chAuthor == null) chAuthor = reader.elementText
                        tag == "title" && inItem -> epTitle = reader.elementText
                        tag == "description" && inItem -> if (epDesc == null) epDesc = reader.elementText
                        tag == "itunes:summary" && inItem -> if (epDesc == null) epDesc = reader.elementText
                        tag == "content:encoded" && inItem -> if (epDesc == null) epDesc = reader.elementText
                        tag == "guid" && inItem -> epGuid = reader.elementText
                        tag == "pubDate" && inItem -> epDate = parseDate(reader.elementText)
                        tag == "enclosure" && inItem -> {
                            val url = reader.getAttributeValue(null, "url") ?: ""
                            val mime = reader.getAttributeValue(null, "type") ?: ""
                            if (url.isNotBlank() && (epAudio.isBlank() || mime.startsWith("audio"))) {
                                epAudio = url
                                epMime = mime.ifBlank { null }
                            }
                        }
                        tag == "itunes:image" && inItem -> epImage = reader.getAttributeValue(null, "href")
                        tag == "itunes:duration" && inItem -> epDur = parseDuration(reader.elementText)
                        tag == "media:content" && inItem && epAudio.isBlank() -> {
                            val url = reader.getAttributeValue(null, "url") ?: ""
                            val mime = reader.getAttributeValue(null, "type") ?: ""
                            if (url.isNotBlank() && mime.startsWith("audio")) epAudio = url
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> {
                    when (reader.localName) {
                        "image" -> inChannelImage = false
                        "item" -> {
                            if (epAudio.isNotBlank()) {
                                episodes.add(
                                    PodcastEpisode(
                                        guid = epGuid.ifBlank { epAudio },
                                        title = epTitle.ifBlank { "Untitled" },
                                        description = epDesc,
                                        audioUrl = epAudio,
                                        imageUrl = epImage,
                                        durationSeconds = epDur,
                                        pubDateMs = epDate,
                                        mimeType = epMime
                                    )
                                )
                            }
                            resetEpisode(); inItem = false
                        }
                    }
                }
            }
        }
        reader.close()

        val sub = PodcastSubscription(
            id = UUID.nameUUIDFromBytes(feedUrl.toByteArray()).toString(),
            feedUrl = feedUrl,
            title = chTitle.ifBlank { feedUrl },
            description = chDesc,
            imageUrl = chImage,
            author = chAuthor
        )
        return sub to episodes
    }

    private val DATE_FORMATS = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z",
        "EEE, dd MMM yyyy HH:mm:ss z",
        "dd MMM yyyy HH:mm:ss Z",
        "yyyy-MM-dd'T'HH:mm:ssZ",
        "yyyy-MM-dd'T'HH:mm:ss.SSSZ"
    )

    private fun parseDate(str: String): Long? {
        val trimmed = str.trim()
        for (fmt in DATE_FORMATS) {
            runCatching { return SimpleDateFormat(fmt, Locale.ENGLISH).parse(trimmed)?.time }
        }
        return null
    }

    /** "HH:MM:SS", "MM:SS", or plain seconds. */
    private fun parseDuration(str: String): Long? {
        if (str.isBlank()) return null
        return runCatching {
            val parts = str.trim().split(":")
            when (parts.size) {
                1 -> parts[0].toLong()
                2 -> parts[0].toLong() * 60 + parts[1].toLong()
                3 -> parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toLong()
                else -> null
            }
        }.getOrNull()
    }
}
