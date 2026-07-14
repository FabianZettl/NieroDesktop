package dev.neiro.desktop.sync

import dev.neiro.desktop.data.api.LastFmClient
import dev.neiro.desktop.data.api.ScrobbleEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant

// ── Rockbox .scrobbler.log parsing ──────────────────────────────────────────────
//
// Format (AUDIOSCROBBLER/1.1, tab-separated):
//   artist  album  title  tracknum  duration_secs  rating  timestamp  mbid
// Older logs (1.0) omit the rating/mbid columns. Lines starting with '#' are
// header/comment lines. rating == "S" means the track was skipped and must not
// be scrobbled; "L" (or a missing rating column, for 1.0 logs) means it was
// listened to past the scrobble threshold.

data class ParsedScrobbleLog(val toSubmit: List<ScrobbleEntry>, val skippedCount: Int)

private fun parseScrobblerLog(file: File): ParsedScrobbleLog {
    if (!file.isFile) return ParsedScrobbleLog(emptyList(), 0)
    val entries = mutableListOf<ScrobbleEntry>()
    var skipped = 0
    runCatching {
        file.forEachLine { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachLine
            val f = line.split("\t")
            if (f.size < 6) { skipped++; return@forEachLine }

            val hasRatingColumn = f.size >= 7
            val rating = if (hasRatingColumn) f[5] else "L"
            if (rating == "S") { skipped++; return@forEachLine }

            val timestamp = (if (hasRatingColumn) f.getOrNull(6) else f.getOrNull(5))?.toLongOrNull()
            val title = f.getOrNull(2)?.trim()
            val artist = f.getOrNull(0)?.trim()

            if (timestamp == null || title.isNullOrBlank() || artist.isNullOrBlank()) {
                skipped++
                return@forEachLine
            }

            entries.add(
                ScrobbleEntry(
                    trackName    = title,
                    artistName   = artist,
                    albumName    = f.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() },
                    timestamp    = timestamp,
                    durationSecs = f.getOrNull(4)?.toIntOrNull()?.takeIf { it > 0 }
                )
            )
        }
    }
    return ParsedScrobbleLog(entries, skipped)
}

// ── Import engine ────────────────────────────────────────────────────────────────

sealed class ScrobbleImportProgress {
    data object Idle : ScrobbleImportProgress()
    data class Submitting(val done: Int, val total: Int) : ScrobbleImportProgress()
    data class Done(val submitted: Int, val skipped: Int, val errors: Int) : ScrobbleImportProgress()
    data class Failed(val message: String) : ScrobbleImportProgress()
}

object ScrobbleImportEngine {
    private val _progress = MutableStateFlow<ScrobbleImportProgress>(ScrobbleImportProgress.Idle)
    val progress: StateFlow<ScrobbleImportProgress> = _progress

    private var job: Job? = null
    val isRunning: Boolean get() = job?.isActive == true

    private const val BATCH_SIZE = 50

    fun dismiss() {
        _progress.value = ScrobbleImportProgress.Idle
    }

    fun cancel() {
        job?.cancel()
        _progress.value = ScrobbleImportProgress.Idle
    }

    /** Parses without submitting anything — used by the UI to preview how many plays are pending. */
    fun peek(file: File): ParsedScrobbleLog = parseScrobblerLog(file)

    fun start(scope: CoroutineScope, file: File, sessionKey: String) {
        if (job?.isActive == true) return
        job = scope.launch(Dispatchers.IO) {
            runImport(file, sessionKey)
        }
    }

    private suspend fun CoroutineScope.runImport(file: File, sessionKey: String) {
        if (!file.isFile) {
            _progress.value = ScrobbleImportProgress.Failed("Scrobbler log not found: \"${file.path}\"")
            return
        }

        val parsed = parseScrobblerLog(file)
        if (parsed.toSubmit.isEmpty()) {
            _progress.value = ScrobbleImportProgress.Done(0, parsed.skippedCount, 0)
            return
        }

        val client = LastFmClient()
        var submitted = 0
        var errors = 0
        try {
            for (batch in parsed.toSubmit.chunked(BATCH_SIZE)) {
                if (!isActive) break
                _progress.value = ScrobbleImportProgress.Submitting(submitted + errors, parsed.toSubmit.size)
                if (client.scrobbleBatch(batch, sessionKey)) submitted += batch.size else errors += batch.size
            }
        } finally {
            client.close()
        }

        // Only archive + clear the log once every entry made it through — a partial
        // failure leaves the original file untouched so a retry doesn't lose plays.
        if (errors == 0) {
            runCatching {
                val archive = File(file.parentFile, "${file.name}.imported-${Instant.now().epochSecond}")
                file.copyTo(archive, overwrite = true)
                file.writeText("#AUDIOSCROBBLER/1.1\n#TZ/UNKNOWN\n#CLIENT/Rockbox\n")
            }
        }

        _progress.value = ScrobbleImportProgress.Done(submitted, parsed.skippedCount, errors)
    }
}
