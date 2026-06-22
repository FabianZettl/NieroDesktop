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
import java.io.File

// ── Progress model ────────────────────────────────────────────────────────────

sealed class SyncProgress {
    data object Idle : SyncProgress()
    data class Scanning(val found: Int) : SyncProgress()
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

    fun start(scope: CoroutineScope, client: SubsonicClient, prefs: DesktopPrefs) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            runSync(client, prefs)
        }
    }

    // ── Lossless file extensions ──────────────────────────────────────────────
    private val losslessExts = setOf("flac", "wav", "alac", "aiff", "aif", "ape", "wv", "dsf", "dff")

    private suspend fun CoroutineScope.runSync(client: SubsonicClient, prefs: DesktopPrefs) {
        val deviceDir = File(prefs.devicePath)
        if (prefs.devicePath.isBlank() || !deviceDir.isDirectory) {
            _progress.value = SyncProgress.Failed("Device path not found: \"${prefs.devicePath}\"")
            return
        }

        val http = HttpClient(CIO) { engine { requestTimeout = 0 } }
        try {
            // ── 1. Collect all songs via paginated album list ─────────────────
            _progress.value = SyncProgress.Scanning(0)
            val songs = mutableListOf<SongDto>()
            var offset = 0
            while (isActive) {
                val albums = client.getAlbumList(type = "alphabeticalByName", size = 500, offset = offset)
                if (albums.isEmpty()) break
                for (stub in albums) {
                    if (!isActive) break
                    val album = client.getAlbum(stub.id) ?: continue
                    songs.addAll(album.song)
                    _progress.value = SyncProgress.Scanning(songs.size)
                }
                if (albums.size < 500) break
                offset += 500
            }

            if (!isActive) return

            // ── 2. Build destination map (path → song) for fast lookup ────────
            val total = songs.size
            var synced = 0
            var skipped = 0
            var errors = 0

            for (song in songs) {
                if (!isActive) break

                val (destRelPath, downloadUrl) = resolveDestination(song, prefs, client)
                val destFile = File(deviceDir, destRelPath)

                _progress.value = SyncProgress.Syncing(
                    done = synced + skipped + errors,
                    total = total,
                    currentTrack = "${song.albumArtist ?: song.artist ?: ""} — ${song.title}",
                    synced = synced,
                    skipped = skipped,
                    errors = errors
                )

                if (destFile.exists()) {
                    skipped++
                    continue
                }

                destFile.parentFile?.mkdirs()
                val ok = downloadToFile(http, downloadUrl, destFile)

                // Cover art: save folder.jpg in the album directory
                if (ok && prefs.deviceCoverArt == "folder" && song.coverArt != null) {
                    val coverFile = File(destFile.parentFile, "folder.jpg")
                    if (!coverFile.exists()) {
                        downloadToFile(http, client.coverArtUrl(song.coverArt, size = 600), coverFile)
                    }
                }

                if (ok) synced++ else { destFile.delete(); errors++ }
            }

            if (!isActive) return

            // ── 3. Sync playlists as M3U files ────────────────────────────────
            if (prefs.deviceSyncPlaylists) {
                val playlistDir = File(deviceDir, "Playlists").also { it.mkdirs() }
                val playlists = client.getPlaylists()
                for (stub in playlists) {
                    if (!isActive) break
                    val pl = client.getPlaylist(stub.id) ?: continue
                    val lines = mutableListOf("#EXTM3U")
                    for (entry in pl.entry) {
                        val (trackPath, _) = resolveDestination(entry, prefs, client)
                        // Relative from Playlists/ → go up one level
                        lines.add("#EXTINF:${entry.duration},${entry.artist ?: ""} - ${entry.title}")
                        lines.add("../${trackPath.replace(File.separator, "/")}")
                    }
                    File(playlistDir, "${sanitizeName(pl.name)}.m3u")
                        .writeText(lines.joinToString("\n"))
                }
            }

            _progress.value = SyncProgress.Done(synced, skipped, errors)
        } catch (e: kotlinx.coroutines.CancellationException) {
            _progress.value = SyncProgress.Idle
        } catch (e: Exception) {
            _progress.value = SyncProgress.Failed(e.message ?: "Unknown error")
        } finally {
            http.close()
        }
    }

    /**
     * Returns (relativePath, downloadUrl) for a song given the current prefs.
     *
     * Transcoding logic:
     * - format == "original"  → no transcoding, use song.suffix
     * - onlyLossless == true  → only transcode if source is lossless; otherwise copy original
     * - otherwise             → always transcode to target format
     */
    private fun resolveDestination(
        song: SongDto,
        prefs: DesktopPrefs,
        client: SubsonicClient
    ): Pair<String, String> {
        val srcExt = song.suffix.lowercase()
        val isLossless = srcExt in losslessExts

        val (ext, url) = when {
            prefs.deviceConvertFormat == "original" -> {
                val e = srcExt.ifBlank { "mp3" }
                e to client.streamUrl(song.id)
            }
            prefs.deviceConvertOnlyLossless && !isLossless -> {
                // Keep original — download without transcoding
                val e = srcExt.ifBlank { "mp3" }
                e to client.streamUrl(song.id)
            }
            else -> {
                val fmt = prefs.deviceConvertFormat
                fmt to client.streamUrl(song.id, maxBitRate = prefs.deviceConvertBitrate, format = fmt)
            }
        }

        val relPath = buildRelativePath(song, prefs.deviceFolderTemplate, ext)
        return relPath to url
    }

    private fun buildRelativePath(song: SongDto, template: String, ext: String): String {
        val albumArtist = sanitizeName(song.albumArtist ?: song.artist ?: "Unknown Artist")
        val artist = sanitizeName(song.artist ?: "Unknown Artist")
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

        // Normalize to OS separator
        path = path.replace("\\", File.separator).replace("/", File.separator)
        return "$path.$ext"
    }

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
