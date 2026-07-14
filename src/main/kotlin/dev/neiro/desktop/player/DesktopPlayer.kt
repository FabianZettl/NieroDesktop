package dev.neiro.desktop.player

import dev.neiro.desktop.data.api.SongDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.component.AudioPlayerComponent

data class PlayerState(
    val currentSong: SongDto? = null,
    val queue: List<SongDto> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 80,
    val isShuffled: Boolean = false,
    val repeatMode: Int = 0  // 0=off, 1=one, 2=all
)

class DesktopPlayer {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state

    private var streamUrlProvider: ((String) -> String)? = null
    private val vlcPlayer: AudioPlayerComponent? = runCatching {
        AudioPlayerComponent()
    }.getOrNull()

    init {
        vlcPlayer?.mediaPlayer()?.events()?.addMediaPlayerEventListener(
            object : MediaPlayerEventAdapter() {
                override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                    _state.update { it.copy(positionMs = newTime) }
                }
                override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                    if (newLength > 0) _state.update { it.copy(durationMs = newLength) }
                }
                override fun playing(mediaPlayer: MediaPlayer) {
                    _state.update { it.copy(isPlaying = true) }
                }
                override fun paused(mediaPlayer: MediaPlayer) {
                    _state.update { it.copy(isPlaying = false) }
                }
                override fun stopped(mediaPlayer: MediaPlayer) {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
                override fun finished(mediaPlayer: MediaPlayer) {
                    // Must dispatch off the VLC event thread — calling media().play()
                    // from within a VLC event callback causes a native deadlock.
                    Thread {
                        // The branch taken (and thus whether to (re)start playback) is decided
                        // fresh on every CAS retry inside update{}, so a concurrent queue mutation
                        // (e.g. AutoDJ appending tracks) can never be clobbered by a stale read here.
                        var shouldPlay = false
                        _state.update { s ->
                            when {
                                s.repeatMode == 1 -> {
                                    // Repeat one — restart current
                                    shouldPlay = true
                                    s.copy(positionMs = 0L)
                                }
                                s.queueIndex + 1 < s.queue.size -> {
                                    shouldPlay = true
                                    val next = s.queueIndex + 1
                                    s.copy(queueIndex = next, currentSong = s.queue[next], positionMs = 0L)
                                }
                                s.repeatMode == 2 && s.queue.isNotEmpty() -> {
                                    // Repeat all — wrap to start
                                    shouldPlay = true
                                    s.copy(queueIndex = 0, currentSong = s.queue[0], positionMs = 0L)
                                }
                                else -> {
                                    shouldPlay = false
                                    s.copy(isPlaying = false, positionMs = 0L)
                                }
                            }
                        }
                        if (shouldPlay) playCurrentTrack()
                    }.start()
                }
            }
        )
    }

    fun setStreamUrlProvider(provider: (songId: String) -> String) {
        streamUrlProvider = provider
    }

    fun playQueue(songs: List<SongDto>, startIndex: Int = 0) {
        if (songs.isEmpty()) return
        val idx = startIndex.coerceIn(songs.indices)
        _state.update {
            it.copy(
                queue = songs,
                queueIndex = idx,
                currentSong = songs[idx],
                isPlaying = true,
                positionMs = 0L,
                durationMs = 0L
            )
        }
        playCurrentTrack()
    }

    /** Appends tracks to the end of the current queue without interrupting playback (used by AutoDJ). */
    fun appendToQueue(songs: List<SongDto>) {
        if (songs.isEmpty()) return
        _state.update { it.copy(queue = it.queue + songs) }
    }

    fun playNext() {
        var advanced = false
        _state.update { s ->
            if (s.queueIndex + 1 < s.queue.size) {
                advanced = true
                val next = s.queueIndex + 1
                s.copy(queueIndex = next, currentSong = s.queue[next], positionMs = 0L, durationMs = 0L)
            } else s
        }
        if (advanced) playCurrentTrack()
    }

    fun playPrev() {
        val s = _state.value
        if (s.positionMs > 3000L) {
            seekTo(0)
            return
        }
        var moved = false
        _state.update { cur ->
            if (cur.queueIndex > 0) {
                moved = true
                val prev = cur.queueIndex - 1
                cur.copy(queueIndex = prev, currentSong = cur.queue[prev], positionMs = 0L, durationMs = 0L)
            } else cur
        }
        if (moved) playCurrentTrack()
    }

    /** Moves the track at [from] to [to] within the queue, keeping the currently playing track "current". */
    fun reorderQueue(from: Int, to: Int) {
        _state.update { s ->
            if (from == to || from !in s.queue.indices || to !in s.queue.indices) return@update s
            val list = s.queue.toMutableList()
            val moved = list.removeAt(from)
            list.add(to, moved)

            val newIndex = when {
                s.queueIndex == from -> to
                from < s.queueIndex && to >= s.queueIndex -> s.queueIndex - 1
                from > s.queueIndex && to <= s.queueIndex -> s.queueIndex + 1
                else -> s.queueIndex
            }

            s.copy(queue = list, queueIndex = newIndex)
        }
    }

    fun togglePlayPause() {
        val playing = !_state.value.isPlaying
        _state.update { it.copy(isPlaying = playing) }
        if (playing) vlcPlayer?.mediaPlayer()?.controls()?.play()
        else vlcPlayer?.mediaPlayer()?.controls()?.pause()
    }

    fun seekTo(ms: Long) {
        vlcPlayer?.mediaPlayer()?.controls()?.setTime(ms)
        _state.update { it.copy(positionMs = ms) }
    }

    fun setVolume(vol: Int) {
        val v = vol.coerceIn(0, 100)
        vlcPlayer?.mediaPlayer()?.audio()?.setVolume(v)
        _state.update { it.copy(volume = v) }
    }

    private fun playCurrentTrack() {
        val song = _state.value.currentSong ?: return
        val url = streamUrlProvider?.invoke(song.id) ?: return
        vlcPlayer?.mediaPlayer()?.media()?.play(url)
    }

    /** Play a raw URL (e.g. internet radio stream, podcast episode) without going through the streamUrlProvider. */
    fun playUrl(url: String, title: String, artist: String? = null, album: String? = null) {
        val fake = SongDto(id = url, title = title, artist = artist, album = album)
        _state.update {
            it.copy(
                currentSong = fake,
                queue = listOf(fake),
                queueIndex = 0,
                isPlaying = true,
                positionMs = 0L,
                durationMs = 0L
            )
        }
        vlcPlayer?.mediaPlayer()?.media()?.play(url)
    }

    fun toggleShuffle() {
        _state.update { it.copy(isShuffled = !it.isShuffled) }
    }

    fun cycleRepeat() {
        _state.update { it.copy(repeatMode = (it.repeatMode + 1) % 3) }
    }

    fun release() = vlcPlayer?.release()
}
