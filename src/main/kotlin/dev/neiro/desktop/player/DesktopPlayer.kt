package dev.neiro.desktop.player

import dev.neiro.desktop.data.api.SongDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
                    _state.value = _state.value.copy(positionMs = newTime)
                }
                override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                    if (newLength > 0) _state.value = _state.value.copy(durationMs = newLength)
                }
                override fun playing(mediaPlayer: MediaPlayer) {
                    _state.value = _state.value.copy(isPlaying = true)
                }
                override fun paused(mediaPlayer: MediaPlayer) {
                    _state.value = _state.value.copy(isPlaying = false)
                }
                override fun stopped(mediaPlayer: MediaPlayer) {
                    _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                }
                override fun finished(mediaPlayer: MediaPlayer) {
                    // Must dispatch off the VLC event thread — calling media().play()
                    // from within a VLC event callback causes a native deadlock.
                    Thread {
                        val s = _state.value
                        when {
                            s.repeatMode == 1 -> {
                                // Repeat one — restart current
                                _state.value = s.copy(positionMs = 0L)
                                playCurrentTrack()
                            }
                            s.queueIndex + 1 < s.queue.size -> {
                                val next = s.queueIndex + 1
                                _state.value = s.copy(queueIndex = next, currentSong = s.queue[next], positionMs = 0L)
                                playCurrentTrack()
                            }
                            s.repeatMode == 2 && s.queue.isNotEmpty() -> {
                                // Repeat all — wrap to start
                                _state.value = s.copy(queueIndex = 0, currentSong = s.queue[0], positionMs = 0L)
                                playCurrentTrack()
                            }
                            else -> {
                                _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                            }
                        }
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
        _state.value = _state.value.copy(
            queue = songs,
            queueIndex = idx,
            currentSong = songs[idx],
            isPlaying = true,
            positionMs = 0L,
            durationMs = 0L
        )
        playCurrentTrack()
    }

    /** Appends tracks to the end of the current queue without interrupting playback (used by AutoDJ). */
    fun appendToQueue(songs: List<SongDto>) {
        if (songs.isEmpty()) return
        _state.value = _state.value.copy(queue = _state.value.queue + songs)
    }

    fun playNext() {
        val s = _state.value
        if (s.queueIndex + 1 < s.queue.size) {
            val next = s.queueIndex + 1
            _state.value = s.copy(queueIndex = next, currentSong = s.queue[next], positionMs = 0L, durationMs = 0L)
            playCurrentTrack()
        }
    }

    fun playPrev() {
        val s = _state.value
        if (s.positionMs > 3000L) {
            seekTo(0)
            return
        }
        if (s.queueIndex > 0) {
            val prev = s.queueIndex - 1
            _state.value = s.copy(queueIndex = prev, currentSong = s.queue[prev], positionMs = 0L, durationMs = 0L)
            playCurrentTrack()
        }
    }

    /** Moves the track at [from] to [to] within the queue, keeping the currently playing track "current". */
    fun reorderQueue(from: Int, to: Int) {
        val s = _state.value
        if (from == to || from !in s.queue.indices || to !in s.queue.indices) return
        val list = s.queue.toMutableList()
        val moved = list.removeAt(from)
        list.add(to, moved)

        val newIndex = when {
            s.queueIndex == from -> to
            from < s.queueIndex && to >= s.queueIndex -> s.queueIndex - 1
            from > s.queueIndex && to <= s.queueIndex -> s.queueIndex + 1
            else -> s.queueIndex
        }

        _state.value = s.copy(queue = list, queueIndex = newIndex)
    }

    fun togglePlayPause() {
        val playing = !_state.value.isPlaying
        _state.value = _state.value.copy(isPlaying = playing)
        if (playing) vlcPlayer?.mediaPlayer()?.controls()?.play()
        else vlcPlayer?.mediaPlayer()?.controls()?.pause()
    }

    fun seekTo(ms: Long) {
        vlcPlayer?.mediaPlayer()?.controls()?.setTime(ms)
        _state.value = _state.value.copy(positionMs = ms)
    }

    fun setVolume(vol: Int) {
        val v = vol.coerceIn(0, 100)
        vlcPlayer?.mediaPlayer()?.audio()?.setVolume(v)
        _state.value = _state.value.copy(volume = v)
    }

    private fun playCurrentTrack() {
        val song = _state.value.currentSong ?: return
        val url = streamUrlProvider?.invoke(song.id) ?: return
        vlcPlayer?.mediaPlayer()?.media()?.play(url)
    }

    /** Play a raw URL (e.g. internet radio stream, podcast episode) without going through the streamUrlProvider. */
    fun playUrl(url: String, title: String, artist: String? = null, album: String? = null) {
        val fake = SongDto(id = url, title = title, artist = artist, album = album)
        _state.value = _state.value.copy(
            currentSong = fake,
            queue = listOf(fake),
            queueIndex = 0,
            isPlaying = true,
            positionMs = 0L,
            durationMs = 0L
        )
        vlcPlayer?.mediaPlayer()?.media()?.play(url)
    }

    fun toggleShuffle() {
        _state.value = _state.value.copy(isShuffled = !_state.value.isShuffled)
    }

    fun cycleRepeat() {
        val next = (_state.value.repeatMode + 1) % 3
        _state.value = _state.value.copy(repeatMode = next)
    }

    fun release() = vlcPlayer?.release()
}
