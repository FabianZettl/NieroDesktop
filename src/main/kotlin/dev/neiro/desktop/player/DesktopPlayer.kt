package dev.neiro.desktop.player

import dev.neiro.desktop.data.api.SongDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import uk.co.caprica.vlcj.player.component.AudioPlayerComponent

data class PlayerState(
    val currentSong: SongDto? = null,
    val queue: List<SongDto> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 80
)

class DesktopPlayer {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state

    private var streamUrlProvider: ((String) -> String)? = null
    private val vlcPlayer: AudioPlayerComponent? = runCatching {
        AudioPlayerComponent()
    }.getOrNull()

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
            isPlaying = true
        )
        playCurrentTrack()
    }

    fun playNext() {
        val s = _state.value
        if (s.queueIndex + 1 < s.queue.size) {
            val next = s.queueIndex + 1
            _state.value = s.copy(queueIndex = next, currentSong = s.queue[next])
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
            _state.value = s.copy(queueIndex = prev, currentSong = s.queue[prev])
            playCurrentTrack()
        }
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

    fun release() = vlcPlayer?.release()
}
