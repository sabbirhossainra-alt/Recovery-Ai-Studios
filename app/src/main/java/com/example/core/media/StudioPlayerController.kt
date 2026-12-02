package com.example.core.media

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.model.AudioClip
import com.example.core.model.TimelineClip
import com.example.core.model.TimelineTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlayerSnapshot(
    val isPlaying: Boolean = false,
    val currentTimelineMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1f,
    val activeClipIndex: Int = 0,
    val activeVideoClip: TimelineClip? = null,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class StudioPlayerController(
    context: Context,
    private val scope: CoroutineScope
) {
    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()
    private val voiceoverPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    private val _snapshot = MutableStateFlow(PlayerSnapshot())
    val snapshot: StateFlow<PlayerSnapshot> = _snapshot.asStateFlow()

    private var activeVideoClips: List<TimelineClip> = emptyList()
    private var activeAudioClips: List<AudioClip> = emptyList()
    private var activeTracks: List<TimelineTrack> = emptyList()
    private var clipOffsetsMs: List<Long> = emptyList()
    private var positionJob: Job? = null
    private var lastVideoKey: String = ""
    private var lastAudioKey: String = ""
    private var lastAppliedEffectClipKey: String = ""
    private var userSpeedOverride: Float = 1f

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _snapshot.value = _snapshot.value.copy(isPlaying = isPlaying)
            if (isPlaying) {
                syncAudioOverlayPlayback(true)
                startPositionTicker()
            } else {
                syncAudioOverlayPlayback(false)
                stopPositionTicker()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            applyEffectsForCurrentClip()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _snapshot.value = _snapshot.value.copy(
                isBuffering = playbackState == Player.STATE_BUFFERING
            )
            if (playbackState == Player.STATE_ENDED) {
                voiceoverPlayer.pause()
                _snapshot.value = _snapshot.value.copy(
                    isPlaying = false,
                    currentTimelineMs = _snapshot.value.totalDurationMs
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _snapshot.value = _snapshot.value.copy(
                isPlaying = false,
                errorMessage = error.localizedMessage ?: "Unable to decode source media"
            )
        }
    }

    init {
        player.addListener(listener)
    }

    fun syncTimeline(
        videoClips: List<TimelineClip>,
        audioClips: List<AudioClip>,
        tracks: List<TimelineTrack> = emptyList(),
        totalDurationOverrideMs: Long? = null
    ) {
        val mainVideo = videoClips.filter { it.trackId == "track_v1" }
        activeTracks = tracks
        activeAudioClips = audioClips

        val totalDuration = totalDurationOverrideMs ?: maxOf(
            mainVideo.maxOfOrNull { it.timelineEndMs } ?: 0L,
            audioClips.maxOfOrNull { it.timelineEndMs } ?: 0L
        )

        val videoKey = mainVideo.joinToString("|") {
            "${it.id}:${it.sourceUri}:${it.trimStartMs}:${it.trimEndMs}:${it.speed}:${it.isFreezeFrame}:${it.freezeFrameSourceMs}:${it.crop}:${it.rotationDegrees}:${it.flipHorizontal}:${it.flipVertical}:${it.effects}:${it.volume}"
        }

        val audioKey = audioClips.joinToString("|") {
            "${it.id}:${it.trackId}:${it.sourceUri}:${it.trimStartMs}:${it.trimEndMs}:${it.timelineStartMs}:${it.syncOffsetMs}:${it.volume}"
        }

        _snapshot.value = _snapshot.value.copy(
            totalDurationMs = totalDuration,
            errorMessage = null
        )

        if (videoKey != lastVideoKey) {
            lastVideoKey = videoKey
            activeVideoClips = mainVideo
            val offsets = mutableListOf<Long>()
            var cursor = 0L
            mainVideo.forEach { clip ->
                offsets.add(cursor)
                cursor += clip.effectiveDurationMs
            }
            clipOffsetsMs = offsets

            val mediaItems = mainVideo.map { clip ->
                val startMs = if (clip.isFreezeFrame) {
                    (clip.freezeFrameSourceMs ?: clip.trimStartMs).coerceAtLeast(0L)
                } else {
                    clip.trimStartMs.coerceAtLeast(0L)
                }
                val endMs = if (clip.isFreezeFrame) {
                    (startMs + 250L).coerceAtMost(clip.sourceDurationMs.coerceAtLeast(startMs + 100L))
                } else {
                    clip.trimEndMs.coerceAtLeast(startMs + 100L)
                }
                MediaItem.Builder()
                    .setMediaId(clip.id)
                    .setUri(Uri.parse(clip.sourceUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(startMs)
                            .setEndPositionMs(endMs)
                            .build()
                    )
                    .build()
            }

            val currentPos = _snapshot.value.currentTimelineMs.coerceIn(0L, totalDuration)
            if (mediaItems.isEmpty()) {
                player.clearMediaItems()
                _snapshot.value = _snapshot.value.copy(
                    currentTimelineMs = if (audioClips.isEmpty()) 0L else currentPos,
                    isPlaying = false,
                    activeVideoClip = null
                )
            } else {
                player.setMediaItems(mediaItems)
                player.prepare()
                seekToTimelineMs(currentPos)
                applyEffectsForCurrentClip(force = true)
            }
        } else {
            applyEffectsForCurrentClip()
        }

        if (audioKey != lastAudioKey) {
            lastAudioKey = audioKey
            val firstAudio = audioClips.firstOrNull()
            if (firstAudio == null) {
                voiceoverPlayer.clearMediaItems()
            } else {
                val items = audioClips.map { audio ->
                    MediaItem.Builder()
                        .setMediaId(audio.id)
                        .setUri(Uri.parse(audio.sourceUri))
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(audio.trimStartMs.coerceAtLeast(0L))
                                .setEndPositionMs(audio.trimEndMs.coerceAtLeast(audio.trimStartMs + 100L))
                                .build()
                        )
                        .build()
                }
                voiceoverPlayer.setMediaItems(items)
                voiceoverPlayer.prepare()
                updateAudioVolumeForTimelineMs(_snapshot.value.currentTimelineMs)
            }
        } else {
            updateAudioVolumeForTimelineMs(_snapshot.value.currentTimelineMs)
        }
    }

    fun togglePlayPause() {
        val total = _snapshot.value.totalDurationMs
        if (player.mediaItemCount == 0 && voiceoverPlayer.mediaItemCount == 0) return

        if (player.playbackState == Player.STATE_ENDED) {
            seekToTimelineMs(0L)
            if (player.mediaItemCount > 0) player.play()
            syncAudioOverlayPlayback(true)
            return
        }

        if (_snapshot.value.isPlaying) {
            if (player.mediaItemCount > 0) player.pause()
            voiceoverPlayer.pause()
            _snapshot.value = _snapshot.value.copy(isPlaying = false)
            stopPositionTicker()
        } else {
            if (_snapshot.value.currentTimelineMs >= total && total > 0L) {
                seekToTimelineMs(0L)
            }
            if (player.mediaItemCount > 0) {
                player.play()
            } else if (voiceoverPlayer.mediaItemCount > 0) {
                voiceoverPlayer.play()
                _snapshot.value = _snapshot.value.copy(isPlaying = true)
                startPositionTicker()
            }
        }
    }

    fun pause() {
        if (player.isPlaying) player.pause()
        if (voiceoverPlayer.isPlaying) voiceoverPlayer.pause()
        _snapshot.value = _snapshot.value.copy(isPlaying = false)
        stopPositionTicker()
    }

    fun seekToTimelineMs(targetMs: Long) {
        val total = _snapshot.value.totalDurationMs
        val clamped = targetMs.coerceIn(0L, total.coerceAtLeast(0L))
        _snapshot.value = _snapshot.value.copy(currentTimelineMs = clamped)

        if (activeVideoClips.isNotEmpty() && player.mediaItemCount > 0) {
            var targetIndex = 0
            var localOffset = clamped
            for (i in activeVideoClips.indices) {
                val start = clipOffsetsMs.getOrElse(i) { 0L }
                val end = start + activeVideoClips[i].effectiveDurationMs
                if (clamped <= end || i == activeVideoClips.lastIndex) {
                    targetIndex = i
                    localOffset = (clamped - start).coerceAtLeast(0L)
                    break
                }
            }
            val clip = activeVideoClips.getOrNull(targetIndex)
            val sourceSeek = if (clip != null && clip.isFreezeFrame) 0L else {
                (localOffset * (clip?.speed ?: 1f)).toLong()
            }
            player.seekTo(targetIndex, sourceSeek)
            _snapshot.value = _snapshot.value.copy(
                activeClipIndex = targetIndex,
                activeVideoClip = clip
            )
            applyEffectsForCurrentClip()
        }

        seekAudioPlayerToTimelineMs(clamped)
        updateAudioVolumeForTimelineMs(clamped)
    }

    fun stepFrame(forward: Boolean, fps: Int) {
        pause()
        val frameMs = (1000.0 / fps.coerceAtLeast(1)).toLong().coerceAtLeast(16L)
        val delta = if (forward) frameMs else -frameMs
        seekToTimelineMs(_snapshot.value.currentTimelineMs + delta)
    }

    fun toggleMute() {
        val nextMuted = !_snapshot.value.isMuted
        _snapshot.value = _snapshot.value.copy(isMuted = nextMuted)
        updateAudioVolumeForTimelineMs(_snapshot.value.currentTimelineMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val safeSpeed = speed.coerceIn(0.25f, 4.0f)
        userSpeedOverride = safeSpeed
        val clipSpeed = _snapshot.value.activeVideoClip?.speed ?: 1f
        player.playbackParameters = PlaybackParameters((safeSpeed * clipSpeed).coerceIn(0.25f, 4f))
        _snapshot.value = _snapshot.value.copy(playbackSpeed = safeSpeed)
    }

    private fun applyEffectsForCurrentClip(force: Boolean = false) {
        if (activeVideoClips.isEmpty()) return
        val index = player.currentMediaItemIndex.coerceIn(0, activeVideoClips.lastIndex)
        val clip = activeVideoClips[index]
        _snapshot.value = _snapshot.value.copy(
            activeClipIndex = index,
            activeVideoClip = clip
        )

        val clipKey = "${clip.id}:${clip.crop}:${clip.rotationDegrees}:${clip.flipHorizontal}:${clip.flipVertical}:${clip.effects}:${clip.speed}"
        if (force || clipKey != lastAppliedEffectClipKey) {
            lastAppliedEffectClipKey = clipKey
            val effects = MediaEffectsBuilder.buildVideoEffectsForClip(clip)
            player.setVideoEffects(effects)
            player.playbackParameters = PlaybackParameters((userSpeedOverride * clip.speed).coerceIn(0.25f, 4f))
        }
        updateAudioVolumeForTimelineMs(_snapshot.value.currentTimelineMs)
    }

    private fun seekAudioPlayerToTimelineMs(timelineMs: Long) {
        if (activeAudioClips.isEmpty() || voiceoverPlayer.mediaItemCount == 0) return
        val matchIdx = activeAudioClips.indexOfFirst { audio ->
            val start = (audio.timelineStartMs + audio.syncOffsetMs).coerceAtLeast(0L)
            timelineMs in start..audio.timelineEndMs
        }
        if (matchIdx >= 0) {
            val clip = activeAudioClips[matchIdx]
            val start = (clip.timelineStartMs + clip.syncOffsetMs).coerceAtLeast(0L)
            val localPos = (timelineMs - start).coerceAtLeast(0L)
            voiceoverPlayer.seekTo(matchIdx, localPos)
        }
    }

    private fun syncAudioOverlayPlayback(shouldPlay: Boolean) {
        if (activeAudioClips.isEmpty() || voiceoverPlayer.mediaItemCount == 0) return
        if (shouldPlay) {
            seekAudioPlayerToTimelineMs(_snapshot.value.currentTimelineMs)
            voiceoverPlayer.play()
        } else {
            voiceoverPlayer.pause()
        }
    }

    private fun updateAudioVolumeForTimelineMs(timelineMs: Long) {
        val globalMuted = _snapshot.value.isMuted
        val v1Muted = activeTracks.firstOrNull { it.id == "track_v1" }?.isMuted == true
        val activeVideo = _snapshot.value.activeVideoClip
        player.volume = if (globalMuted || v1Muted) 0f else (activeVideo?.volume ?: 1f).coerceIn(0f, 1f)

        val currentAudioIdx = voiceoverPlayer.currentMediaItemIndex
        val audioClip = activeAudioClips.getOrNull(currentAudioIdx)
        if (audioClip == null || globalMuted) {
            voiceoverPlayer.volume = 0f
            return
        }
        val trackMuted = activeTracks.firstOrNull { it.id == audioClip.trackId }?.isMuted == true
        if (trackMuted) {
            voiceoverPlayer.volume = 0f
            return
        }
        val start = (audioClip.timelineStartMs + audioClip.syncOffsetMs).coerceAtLeast(0L)
        val end = audioClip.timelineEndMs
        if (timelineMs < start || timelineMs > end) {
            voiceoverPlayer.volume = 0f
            return
        }

        // Compute fade-in / fade-out envelope
        val intoClip = (timelineMs - start).coerceAtLeast(0L)
        val remaining = (end - timelineMs).coerceAtLeast(0L)
        var gain = audioClip.volume.coerceIn(0f, 1.5f)
        if (audioClip.fadeInMs > 0L && intoClip < audioClip.fadeInMs) {
            gain *= (intoClip.toFloat() / audioClip.fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        if (audioClip.fadeOutMs > 0L && remaining < audioClip.fadeOutMs) {
            gain *= (remaining.toFloat() / audioClip.fadeOutMs.toFloat()).coerceIn(0f, 1f)
        }
        voiceoverPlayer.volume = gain.coerceIn(0f, 1f)
    }

    private fun startPositionTicker() {
        stopPositionTicker()
        positionJob = scope.launch(Dispatchers.Main.immediate) {
            while (true) {
                val timelinePos = if (activeVideoClips.isNotEmpty()) {
                    val index = player.currentMediaItemIndex
                    val baseOffset = clipOffsetsMs.getOrElse(index) { 0L }
                    val clip = activeVideoClips.getOrNull(index)
                    val speed = clip?.speed ?: 1f
                    val posInClip = (player.currentPosition.coerceAtLeast(0L) / speed).toLong()
                    (baseOffset + posInClip).coerceAtMost(_snapshot.value.totalDurationMs)
                } else {
                    val idx = voiceoverPlayer.currentMediaItemIndex
                    val audio = activeAudioClips.getOrNull(idx)
                    val base = audio?.let { (it.timelineStartMs + it.syncOffsetMs).coerceAtLeast(0L) } ?: 0L
                    (base + voiceoverPlayer.currentPosition.coerceAtLeast(0L))
                        .coerceAtMost(_snapshot.value.totalDurationMs)
                }
                _snapshot.value = _snapshot.value.copy(
                    currentTimelineMs = timelinePos,
                    activeClipIndex = player.currentMediaItemIndex
                )
                updateAudioVolumeForTimelineMs(timelinePos)
                delay(33L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionJob?.cancel()
        positionJob = null
    }

    fun release() {
        stopPositionTicker()
        player.removeListener(listener)
        player.release()
        voiceoverPlayer.release()
    }
}
