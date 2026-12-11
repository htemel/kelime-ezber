package com.ornek.kelimeezber.domain.tts

import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class TtsHelper(private val context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    private val _isLanguageSupported = MutableStateFlow(true)
    val isLanguageSupported: StateFlow<Boolean> = _isLanguageSupported.asStateFlow()

    private var isInitialized = false

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                _isLanguageSupported.value = false
                isInitialized = false
            } else {
                _isLanguageSupported.value = true
                isInitialized = true
            }
        } else {
            _isLanguageSupported.value = false
            isInitialized = false
        }
    }

    /**
     * Yalnızca İngilizce kelimeyi seslendirir (okunuş veya Türkçe anlam seslendirilmez).
     * @return Seslendirme başarılıysa true, dil desteği yoksa false döner.
     */
    fun speakEnglishWord(englishWord: String): Boolean {
        if (!isInitialized || !_isLanguageSupported.value) {
            return false
        }
        tts?.speak(
            englishWord.trim(),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "word_utterance_${System.currentTimeMillis()}"
        )
        return true
    }

    /**
     * Cihazda İngilizce TTS verisi eksikse kullanıcıyı Android TTS ayarlarına yönlendirir.
     */
    fun openTtsSettings(activityContext: Context) {
        val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching {
            activityContext.startActivity(intent)
        }.onFailure {
            val installIntent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { activityContext.startActivity(installIntent) }
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
