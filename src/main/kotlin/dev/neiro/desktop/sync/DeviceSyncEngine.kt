package dev.neiro.desktop.sync

import dev.neiro.desktop.data.api.SongDto
import dev.neiro.desktop.data.api.SubsonicClient
import dev.neiro.desktop.data.prefs.DesktopPrefs
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.utils.io.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

// ── Progress model ────────────────────────────────────────────────────────────

sealed class SyncProgress {
    data object Idle : SyncProgress()
    data class Scanning(val found: Int) : SyncProgress()
    data class IndexingDevice(val found: Int) : SyncProgress()
    data class Syncing(
        val done: Int,
        val total: Int,
        val currentTrack: String,
        val synced: Int,
        val skipped: Int,
        val errors: Int
    ) : SyncProgress()
    data class Done(val synced: Int, val skipped: Int, val errors: Int) : SyncProgress()
    data class Failed(val message: String) : SyncProgress()
}

/** Snapshot of what's currently on the device — surfaced in the UI, no sync required to compute. */
data class DeviceStats(
    val songCount: Int,
    val albumCount: Int,
    val libraryBytes: Long,
    val totalBytes: Long,
    val usableBytes: Long
)

// ── Engine ────────────────────────────────────────────────────────────────────

object DeviceSyncEngine {
    private val _progress = MutableStateFlow<SyncProgress>(SyncProgress.Idle)
    val progress: StateFlow<SyncProgress> = _progress

    private var job: Job? = null

    val isRunning: Boolean get() = job?.isActive == true

    fun cancel() {
        job?.cancel()
        _progress.value = SyncProgress.Idle
    }

    /**
     * Walks the device folder to report what's currently on it — song/album counts,
     * space used by the library, and free/total space on the volume. Cheap enough to
     * call on screen load and after each sync; not run continuously.
     */
    suspend fun computeDeviceStats(deviceDir: File): DeviceStats? = withContext(Dispatchers.IO) {
        if (!deviceDir.isDirectory) return@withContext null
        runCatching {
            var songCount = 0
            var libraryBytes = 0L
            val albumDirs = mutableSetOf<String>()
            deviceDir.walkTopDown().forEach { file ->
                if (file.isFile && file.extension.lowercase() in audioExts) {
                    songCount++
                    libraryBytes += file.length()
                    file.parentFile?.let { albumDirs.add(it.relativeTo(deviceDir).invariantSeparatorsPath) }
                }
            }
            val store = java.nio.file.Files.getFileStore(deviceDir.toPath())
            DeviceStats(
                songCount    = songCount,
                albumCount   = albumDirs.size,
                libraryBytes = libraryBytes,
                totalBytes   = store.totalSpace,
                usableBytes  = store.usableSpace
            )
        }.getOrNull()
    }

    /** Below this, refuse to start a sync — almost certain to fail partway through anyway. */
    private const val MIN_FREE_BYTES = 100L * 1024 * 1024

    fun start(scope: CoroutineScope, client: SubsonicClient, prefs: DesktopPrefs, forceResync: Boolean = false) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            runSync(client, prefs, forceResync)
        }
    }

    // ── Known audio extensions ────────────────────────────────────────────────
    private val audioExts = setOf("mp3", "flac", "ogg", "opus", "aac", "m4a", "wav", "alac", "aiff", "aif", "ape", "wv")
    private val losslessExts = setOf("flac", "wav", "alac", "aiff", "aif", "ape", "wv", "dsf", "dff")

    // Bounded parallelism: album metadata fetches are cheap, so more of them can
    // run at once; downloads involve server-side transcoding, so fewer at a time
    // to avoid overloading a modest home media server.
    private const val ALBUM_FETCH_CONCURRENCY = 10
    private const val DOWNLOAD_CONCURRENCY = 4

    // Tracks which (format, bitrate) a track was last synced with, so changing
    // the conversion settings correctly triggers a re-download instead of being
    // silently skipped because a file already exists at the target path.
    private const val MANIFEST_NAME = ".neiro_sync_manifest.tsv"

    private fun loadManifest(deviceDir: File): MutableMap<String, String> =
        runCatching {
            File(deviceDir, MANIFEST_NAME).takeIf { it.exists() }?.readLines()
                ?.mapNotNull { line ->
                    val i = line.indexOf('\t')
                    if (i <= 0) null else line.substring(0, i) to line.substring(i + 1)
                }
                ?.toMap()
                ?.toMutableMap()
        }.getOrNull() ?: mutableMapOf()

    private fun saveManifest(deviceDir: File, manifest: Map<String, String>) {
        runCatching {
            File(deviceDir, MANIFEST_NAME).writeText(
                manifest.entries.joinToString("\n") { "${it.key}\t${it.value}" }
            )
        }
    }

    private suspend fun CoroutineScope.runSync(client: SubsonicClient, prefs: DesktopPrefs, forceResync: Boolean) {
        val deviceDir = File(prefs.devicePath)
        if (prefs.devicePath.isBlank() || !deviceDir.isDirectory) {
            _progress.value = SyncProgress.Failed("Device path not found: \"${prefs.devicePath}\"")
            return
        }

        val usableBytes = runCatching { java.nio.file.Files.getFileStore(deviceDir.toPath()).usableSpace }.getOrDefault(Long.MAX_VALUE)
        if (usableBytes < MIN_FREE_BYTES) {
            val freeMb = usableBytes / (1024 * 1024)
            _progress.value = SyncProgress.Failed("Only ${freeMb}MB free on device — free up space before syncing")
            return
        }

        val http = HttpClient(CIO) { engine { requestTimeout = 0 } }
        try {
            // ── 1. Index what's already on the device ─────────────────────────
            _progress.value = SyncProgress.IndexingDevice(0)
            val deviceIndex = buildDeviceIndex(deviceDir)

            // ── 2. Collect all songs via paginated album list ─────────────────
            // Every track in an album is tagged with ONE canonical album artist
            // (the album's own artist field), instead of each track's own,
            // possibly inconsistent, albumArtist tag — so a record never splits
            // across multiple artist folders because of messy per-track tags.
            // Album details are fetched with bounded concurrency since this is
            // otherwise one HTTP round-trip per album, sequentially.
            _progress.value = SyncProgress.Scanning(0)
            val songs = mutableListOf<SongDto>()
            val albumArtistByAlbumId = mutableMapOf<String, String>()
            val scanMutex = Mutex()
            var offset = 0
            while (isActive) {
                val albumStubs = client.getAlbumList(type = "alphabeticalByName", size = 500, offset = offset)
                if (albumStubs.isEmpty()) break
                coroutineScope {
                    val gate = Semaphore(ALBUM_FETCH_CONCURRENCY)
                    albumStubs.map { stub ->
                        async {
                            gate.withPermit {
                                if (!isActive) return@withPermit
                                val album = client.getAlbum(stub.id) ?: return@withPermit
                                val canonicalArtist = primaryArtist(album.artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist")
                                val tagged = album.song.map { it.copy(albumArtist = canonicalArtist) }
                                scanMutex.withLock {
                                    albumArtistByAlbumId[album.id] = canonicalArtist
                                    songs.addAll(tagged)
                                    _progress.value = SyncProgress.Scanning(songs.size)
                                }
                            }
                        }
                    }.awaitAll()
                }
                if (albumStubs.size < 500) break
                offset += 500
            }

            if (!isActive) return

            // ── 3. Sync each song ─────────────────────────────────────────────
            // Downloads (with server-side transcoding) run with bounded concurrency
            // too — enough to hide network/transcode latency without overwhelming
            // the media server.
            val manifest = loadManifest(deviceDir)
            val manifestMutex = Mutex()
            val indexMutex = Mutex()
            val total = songs.size
            val synced = AtomicInteger(0)
            val skipped = AtomicInteger(0)
            val errors = AtomicInteger(0)

            coroutineScope {
                val gate = Semaphore(DOWNLOAD_CONCURRENCY)
                songs.map { song ->
                    async {
                        gate.withPermit {
                            if (!isActive) return@withPermit

                            val (destRelPath, downloadUrl, tag) = resolveDestination(song, prefs, client)
                            val destFile = File(deviceDir, destRelPath)

                            _progress.value = SyncProgress.Syncing(
                                done = synced.get() + skipped.get() + errors.get(),
                                total = total,
                                currentTrack = "${song.albumArtist ?: song.artist ?: ""} — ${song.title}",
                                synced = synced.get(),
                                skipped = skipped.get(),
                                errors = errors.get()
                            )

                            // Up to date: exact target file exists and either matches the manifest tag
                            // for the current settings, or predates the manifest entirely (no entry yet —
                            // adopted as-is rather than forcing a one-time full re-download). A real
                            // mismatch (tag present but different) always means the format/bitrate
                            // changed since the last sync, so it's never treated as up to date.
                            val existingTag = manifestMutex.withLock { manifest[destRelPath] }
                            val upToDate = !forceResync && destFile.exists() && (existingTag == tag || existingTag == null)
                            // Present elsewhere on the device under a different path (e.g. synced
                            // via MusicBee previously) — only meaningful when our own target path
                            // doesn't exist, otherwise every already-synced track would "match itself".
                            val presentElsewhere = !forceResync && !destFile.exists() &&
                                indexMutex.withLock { songFingerprint(song) in deviceIndex }

                            if (upToDate || presentElsewhere) {
                                if (destFile.exists()) manifestMutex.withLock { manifest[destRelPath] = tag }
                                skipped.incrementAndGet()
                                return@withPermit
                            }

                            // Bail out before writing anything once the device is nearly full —
                            // a clear stop beats letting dozens of downloads fail one by one.
                            val freeNow = runCatching { java.nio.file.Files.getFileStore(deviceDir.toPath()).usableSpace }.getOrDefault(Long.MAX_VALUE)
                            if (freeNow < MIN_FREE_BYTES) {
                                throw java.io.IOException("Device ran out of space during sync (${freeNow / (1024 * 1024)}MB free)")
                            }

                            destFile.parentFile?.mkdirs()
                            val ok = downloadToFile(http, downloadUrl, destFile)

                            // Cover art
                            if (ok && prefs.deviceCoverArt == "folder" && song.coverArt != null) {
                                val coverFile = File(destFile.parentFile, "cover.jpg")
                                if (!coverFile.exists()) {
                                    downloadToFile(http, client.coverArtUrl(song.coverArt, size = 600), coverFile)
                                }
                            }

                            if (ok) {
                                // Add to index so duplicates later in the list are also skipped
                                indexMutex.withLock { deviceIndex.add(songFingerprint(song)) }
                                val syncedCount = synced.incrementAndGet()
                                manifestMutex.withLock {
                                    manifest[destRelPath] = tag
                                    // Save incrementally so a crash or kill mid-sync doesn't lose every
                                    // manifest update made so far in this run — only the last <20 would be redone.
                                    if (syncedCount % 20 == 0) saveManifest(deviceDir, manifest)
                                }
                            } else {
                                destFile.delete()
                                errors.incrementAndGet()
                            }
                        }
                    }
                }.awaitAll()
            }

            saveManifest(deviceDir, manifest)

            if (!isActive) return

            // ── 4. Sync playlists as M3U files ────────────────────────────────
            if (prefs.deviceSyncPlaylists) {
                val playlistDir = File(deviceDir, "Playlists").also { it.mkdirs() }
                val playlists = client.getPlaylists()
                for (stub in playlists) {
                    if (!isActive) break
                    val pl = client.getPlaylist(stub.id) ?: continue
                    val lines = mutableListOf("#EXTM3U")
                    for (entry in pl.entry) {
                        // Apply the same canonical album artist used during the main sync
                        // pass so the M3U path matches the file actually written to disk.
                        val canonicalArtist = entry.albumId?.let { albumArtistByAlbumId[it] }
                        val effectiveEntry = if (canonicalArtist != null) entry.copy(albumArtist = canonicalArtist) else entry
                        val (trackPath, _, _) = resolveDestination(effectiveEntry, prefs, client)
                        lines.add("#EXTINF:${entry.duration},${entry.artist ?: ""} - ${entry.title}")
                        lines.add("../${trackPath.replace(File.separator, "/")}")
                    }
                    File(playlistDir, "${sanitizeName(pl.name)}.m3u")
                        .writeText(lines.joinToString("\n"))
                }
            }

            _progress.value = SyncProgress.Done(synced.get(), skipped.get(), errors.get())
        } catch (e: kotlinx.coroutines.CancellationException) {
            _progress.value = SyncProgress.Idle
        } catch (e: Exception) {
            _progress.value = SyncProgress.Failed(e.message ?: "Unknown error")
        } finally {
            http.close()
        }
    }

    /**
     * Scans the device directory and builds a set of fingerprints for all
     * existing audio files. The fingerprint is derived from the folder structure:
     * [artist_folder]/[album_folder]/[filename_without_extension], all normalized.
     *
     * This lets us recognize tracks that were synced via other tools (e.g. MusicBee)
     * even if the filenames differ slightly from what this engine would produce.
     */
    private fun buildDeviceIndex(deviceDir: File): MutableSet<String> {
        val index = mutableSetOf<String>()
        var count = 0
        deviceDir.walkTopDown().forEach { file ->
            if (file.isFile && file.extension.lowercase() in audioExts) {
                val rel = file.relativeTo(deviceDir)
                val parts = rel.invariantSeparatorsPath.split("/")
                // Expect at least artist/album/title structure
                if (parts.size >= 3) {
                    val artist = normalizeForIndex(parts[0])
                    val album  = normalizeForIndex(parts[1])
                    val title  = normalizeForIndex(file.nameWithoutExtension)
                    index.add("$artist\u0000$album\u0000$title")
                }
                count++
                if (count % 100 == 0) {
                    _progress.value = SyncProgress.IndexingDevice(count)
                }
            }
        }
        return index
    }

    /** Stable fingerprint for a server-side song, matching the device index format. */
    private fun songFingerprint(song: SongDto): String {
        val artist = normalizeForIndex(song.albumArtist ?: song.artist ?: "Unknown Artist")
        val album  = normalizeForIndex(song.album ?: "Unknown Album")
        val title  = normalizeForIndex(song.title)
        return "$artist\u0000$album\u0000$title"
    }

    /** Strips everything except lowercase letters and digits for fuzzy matching. */
    private fun normalizeForIndex(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]"), "")

    /**
     * Returns (relativePath, downloadUrl, syncTag) for a song given the current prefs.
     * `syncTag` identifies the exact encode settings used (format + bitrate, or "copy"
     * for an untouched original) so a later settings change can be detected even if a
     * file already exists at the target path.
     */
    private fun resolveDestination(
        song: SongDto,
        prefs: DesktopPrefs,
        client: SubsonicClient
    ): Triple<String, String, String> {
        val srcExt = song.suffix.lowercase()
        val isLossless = srcExt in losslessExts

        val (ext, url, tag) = when {
            prefs.deviceConvertFormat == "original" -> {
                val e = srcExt.ifBlank { "mp3" }
                Triple(e, client.streamUrl(song.id), "copy:$e")
            }
            prefs.deviceConvertOnlyLossless && !isLossless -> {
                val e = srcExt.ifBlank { "mp3" }
                Triple(e, client.streamUrl(song.id), "copy:$e")
            }
            else -> {
                val fmt = prefs.deviceConvertFormat
                val u = client.streamUrl(song.id, maxBitRate = prefs.deviceConvertBitrate, format = fmt)
                Triple(fmt, u, "$fmt:${prefs.deviceConvertBitrate}")
            }
        }

        val relPath = buildRelativePath(song, prefs.deviceFolderTemplate, ext)
        return Triple(relPath, url, tag)
    }

    private fun buildRelativePath(song: SongDto, template: String, ext: String): String {
        val albumArtist = sanitizeName(primaryArtist(song.albumArtist ?: song.artist ?: "Unknown Artist"))
        val artist = sanitizeName(primaryArtist(song.artist ?: "Unknown Artist"))
        val album  = sanitizeName(song.album  ?: "Unknown Album")
        val title  = sanitizeName(song.title)
        val track  = song.track ?: 0
        val year   = song.year?.toString() ?: ""

        var path = template
            .replace("{albumArtist}", albumArtist)
            .replace("{artist}", artist)
            .replace("{album}",  album)
            .replace("{title}",  title)
            .replace("{track:02d}", "%02d".format(track))
            .replace("{track}",  track.toString())
            .replace("{year}",   year)

        path = path.replace("\\", File.separator).replace("/", File.separator)
        return "$path.$ext"
    }

    /** Returns only the first artist from a multi-artist string like "A • B" or "A & B". */
    private fun primaryArtist(name: String): String =
        name.split(Regex("""\s*[•&,/]\s*|\s+feat\.?\s+|\s+ft\.?\s+|\s+featuring\s+""", RegexOption.IGNORE_CASE))
            .first()
            .trim()
            .ifBlank { name.trim() }

    private fun sanitizeName(name: String): String =
        name.replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()

    private suspend fun downloadToFile(http: HttpClient, url: String, file: File): Boolean =
        runCatching {
            http.prepareGet(url).execute { response ->
                val channel: ByteReadChannel = response.bodyAsChannel()
                file.outputStream().use { out ->
                    val buf = ByteArray(65_536)
                    while (!channel.isClosedForRead) {
                        val read = channel.readAvailable(buf)
                        if (read > 0) out.write(buf, 0, read)
                    }
                }
            }
            true
        }.getOrElse { false }
}
