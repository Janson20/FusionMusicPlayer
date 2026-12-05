package com.fusionlab.fusionmusic.playback

import android.content.Context
import android.content.Intent
import com.fusionlab.fusionmusic.FusionApplication
import com.fusionlab.fusionmusic.core.model.Track

object PlaybackController {
    fun playTracks(context: Context, tracks: List<Track>, index: Int) {
        container(context).playbackRepository.setTracks(tracks, index)
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_PLAY_INDEX)
            .putExtra(PlaybackService.EXTRA_INDEX, index)
        context.startService(intent)
    }

    fun playIndex(context: Context, index: Int) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_PLAY_INDEX)
            .putExtra(PlaybackService.EXTRA_INDEX, index)
        context.startService(intent)
    }

    fun toggle(context: Context) {
        send(context, PlaybackService.ACTION_TOGGLE)
    }

    fun next(context: Context) {
        send(context, PlaybackService.ACTION_NEXT)
    }

    fun previous(context: Context) {
        send(context, PlaybackService.ACTION_PREVIOUS)
    }

    fun seek(context: Context, positionMs: Long) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_SEEK)
            .putExtra(PlaybackService.EXTRA_POSITION, positionMs)
        context.startService(intent)
    }

    fun setVolume(context: Context, volume: Int) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_SET_VOLUME)
            .putExtra(PlaybackService.EXTRA_VOLUME, volume)
        context.startService(intent)
    }

    fun toggleMute(context: Context) {
        send(context, PlaybackService.ACTION_TOGGLE_MUTE)
    }

    fun stop(context: Context) {
        send(context, PlaybackService.ACTION_STOP)
    }

    /** 设置倍速（0.5 - 2.0）。Media3 会保持音高，只改速度。 */
    fun setPlaybackRate(context: Context, rate: Float) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_SET_RATE)
            .putExtra(PlaybackService.EXTRA_RATE, rate)
        context.startService(intent)
    }

    fun startSleepTimer(context: Context, minutes: Int) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_SLEEP_TIMER)
            .putExtra(PlaybackService.EXTRA_MINUTES, minutes)
        context.startService(intent)
    }

    fun sleepAfterCurrent(context: Context) {
        send(context, PlaybackService.ACTION_SLEEP_AFTER_TRACK)
    }

    fun cancelSleepTimer(context: Context) {
        send(context, PlaybackService.ACTION_CANCEL_SLEEP)
    }

    // ── 歌词：换源与校准 ────────────────────────────────────

    fun searchLyrics(context: Context) {
        send(context, PlaybackService.ACTION_LYRIC_SEARCH)
    }

    fun nudgeLyricOffset(context: Context, deltaMs: Int) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_LYRIC_OFFSET)
            .putExtra(PlaybackService.EXTRA_DELTA, deltaMs)
        context.startService(intent)
    }

    fun resetLyricOffset(context: Context) {
        send(context, PlaybackService.ACTION_LYRIC_RESET_OFFSET)
    }

    fun useLyricCandidate(context: Context, index: Int) {
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_LYRIC_USE_CANDIDATE)
            .putExtra(PlaybackService.EXTRA_INDEX, index)
        context.startService(intent)
    }

    fun clearLyricOverride(context: Context) {
        send(context, PlaybackService.ACTION_LYRIC_CLEAR_OVERRIDE)
    }

    fun reloadLyricOverrides(context: Context) {
        send(context, PlaybackService.ACTION_RELOAD_LYRIC_OVERRIDES)
    }

    private fun send(context: Context, action: String) {
        context.startService(Intent(context, PlaybackService::class.java).setAction(action))
    }

    private fun container(context: Context) =
        (context.applicationContext as FusionApplication).container
}
