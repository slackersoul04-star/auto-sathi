package com.autosarathi.driver

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Environment
import java.io.File

object AutoMusicManager {
    private var mediaPlayer: MediaPlayer? = null
    private var playlist: List<File> = emptyList()
    private var currentIndex = 0
    var isPlaying = false
        private set

    fun loadSongs(): List<File> {
        val musicDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "AutoSathi"
        )
        if (!musicDir.exists()) {
            musicDir.mkdirs()
        }
        playlist = musicDir.listFiles { file ->
            file.isFile && (file.extension.equals("mp3", true) || file.extension.equals("m4a", true))
        }?.sortedBy { it.name } ?: emptyList()
        return playlist
    }

    fun playNextOrStart(context: Context) {
        if (playlist.isEmpty()) loadSongs()
        if (playlist.isEmpty()) return

        requestAudioFocus(context)
        playTrack(context, currentIndex)
    }

    private fun playTrack(context: Context, index: Int) {
        stop()
        if (playlist.isEmpty()) return
        currentIndex = index % playlist.size
        val file = playlist[currentIndex]

        try {
            mediaPlayer = MediaPlayer.create(context.applicationContext, Uri.fromFile(file))?.apply {
                setOnCompletionListener {
                    playTrack(context, currentIndex + 1)
                }
                start()
            }
            isPlaying = true
        } catch (e: Exception) {
            e.printStackTrace()
            isPlaying = false
        }
    }

    fun togglePlayPause(context: Context): Boolean {
        val player = mediaPlayer
        return if (player != null && player.isPlaying) {
            player.pause()
            isPlaying = false
            false
        } else if (player != null) {
            requestAudioFocus(context)
            player.start()
            isPlaying = true
            true
        } else {
            playNextOrStart(context)
            isPlaying
        }
    }

    fun nextTrack(context: Context) {
        if (playlist.isEmpty()) loadSongs()
        if (playlist.isNotEmpty()) {
            playTrack(context, currentIndex + 1)
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        isPlaying = false
    }

    private fun requestAudioFocus(context: Context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                        focusChange == AudioManager.AUDIOFOCUS_LOSS
                    ) {
                        mediaPlayer?.pause()
                        isPlaying = false
                    } else if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                        mediaPlayer?.start()
                        isPlaying = true
                    }
                }
                .build()
            audioManager.requestAudioFocus(focusRequest)
        }
    }
}
