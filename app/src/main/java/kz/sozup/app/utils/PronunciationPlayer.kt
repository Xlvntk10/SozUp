package kz.sozup.app.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.util.Locale
import javax.inject.Inject

enum class PlaybackState { IDLE, LOADING, PLAYING, ERROR }

interface PronunciationPlayer {
    val state: StateFlow<PlaybackState>

    /** Проигрывает запись из [audioUrl], а без неё или без сети читает слово синтезатором. */
    fun play(word: String, audioUrl: String?)
    fun stop()

    /** Освобождает MediaPlayer и синтезатор. После вызова объект не используется. */
    fun release()
}

/** Хранит только applicationContext, поэтому не удерживает Activity. */
class AndroidPronunciationPlayer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : PronunciationPlayer {

    private val _state = MutableStateFlow(PlaybackState.IDLE)
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var speech: TextToSpeech? = null
    private var isSpeechReady = false
    private var pendingWord: String? = null

    override fun play(word: String, audioUrl: String?) {
        stop()
        _state.value = PlaybackState.LOADING
        if (audioUrl.isNullOrBlank()) speak(word) else playRecording(word, audioUrl)
    }

    override fun stop() {
        releaseMediaPlayer()
        pendingWord = null
        speech?.stop()
        _state.value = PlaybackState.IDLE
    }

    override fun release() {
        stop()
        speech?.shutdown()
        speech = null
        isSpeechReady = false
    }

    private fun playRecording(word: String, audioUrl: String) {
        val player = MediaPlayer()
        mediaPlayer = player
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        player.setOnPreparedListener {
            it.start()
            _state.value = PlaybackState.PLAYING
        }
        player.setOnCompletionListener {
            releaseMediaPlayer()
            _state.value = PlaybackState.IDLE
        }
        player.setOnErrorListener { _, _, _ ->
            releaseMediaPlayer()
            speak(word)
            true
        }
        try {
            player.setDataSource(audioUrl)
            player.prepareAsync()
        } catch (_: IOException) {
            releaseMediaPlayer()
            speak(word)
        } catch (_: IllegalArgumentException) {
            releaseMediaPlayer()
            speak(word)
        }
    }

    private fun speak(word: String) {
        val engine = speech
        when {
            engine == null -> {
                pendingWord = word
                speech = TextToSpeech(context, ::onSpeechInitialized)
            }
            isSpeechReady -> startSpeaking(engine, word)
            else -> pendingWord = word
        }
    }

    private fun onSpeechInitialized(status: Int) {
        val engine = speech
        val language = if (status == TextToSpeech.SUCCESS) engine?.setLanguage(Locale.US) else null
        isSpeechReady = language != null &&
            language != TextToSpeech.LANG_MISSING_DATA &&
            language != TextToSpeech.LANG_NOT_SUPPORTED
        val word = pendingWord
        pendingWord = null
        if (engine == null || !isSpeechReady) {
            engine?.shutdown()
            speech = null
            _state.value = PlaybackState.ERROR
            return
        }
        engine.setOnUtteranceProgressListener(speechListener)
        if (word != null) startSpeaking(engine, word)
    }

    private fun startSpeaking(engine: TextToSpeech, word: String) {
        val result = engine.speak(word, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
        _state.value = if (result == TextToSpeech.SUCCESS) PlaybackState.PLAYING else PlaybackState.ERROR
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private val speechListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) {
            _state.value = PlaybackState.IDLE
        }

        @Deprecated("Вызывается только на старых версиях Android")
        override fun onError(utteranceId: String?) {
            _state.value = PlaybackState.ERROR
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            _state.value = PlaybackState.ERROR
        }
    }

    private companion object {
        const val UTTERANCE_ID = "pronunciation"
    }
}
