package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.example.game.model.LocationMode
import com.example.game.model.StationId
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Self-contained procedural stereo PCM spatial audio engine + TTS railway PA announcer.
 * Zero external audio asset risk — all authentic Indian railway sounds and horror ambience
 * are synthesized cleanly in real time on a low-latency background thread.
 */
class SpatialAudioEngine(private val context: Context) {

    @Volatile private var running = false
    @Volatile private var enabled = true
    @Volatile private var paused = false

    @Volatile var horrorIntensity: Float = 0f
    @Volatile var trainSpeed: Float = 0f // 0..1
    @Volatile var rainIntensity: Float = 0f // 0..1
    @Volatile var crowdLevel: Float = 0f // 0..1
    @Volatile var heartbeatLevel: Float = 0f // 0..1
    @Volatile var whisperLevel: Float = 0f // 0..1
    @Volatile var locationMode: LocationMode = LocationMode.STATION_PLATFORM
    @Volatile var panHint: Float = 0f // -1 left .. +1 right

    @Volatile private var hornTrigger = 0f
    @Volatile private var chimeTrigger = 0f
    @Volatile private var phonePingTrigger = 0f
    @Volatile private var doorTrigger = 0f
    @Volatile private var scareTrigger = 0f
    @Volatile private var footstepTrigger = 0f
    @Volatile private var footstepIsMetal = false
    @Volatile private var footstepPan = 0f

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false

    private val vibrator: Vibrator? = run {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun start() {
        if (running) return
        running = true
        initTts()

        val sampleRate = 22050
        val bufferSamples = 2048
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufBytes = maxOf(minBuf, bufferSamples * 4 * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(bufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack = track
        track.play()

        audioThread = thread(start = true, isDaemon = true, name = "AakhriSafarAudio") {
            val pcm = ShortArray(bufferSamples * 2)
            val rng = Random(217L)
            var t = 0.0
            val dt = 1.0 / sampleRate
            var railPhase = 0.0
            var heartPhase = 0.0
            var fanPhase = 0.0
            var lpRain = 0f
            var lpCrowd = 0f
            var lpWhisper = 0f
            var lpStep = 0f
            var crowdModPhase = 0.0
            var hornAge = 99f
            var chimeAge = 99f
            var pingAge = 99f
            var doorAge = 99f
            var scareAge = 99f
            var stepAge = 99f

            while (running) {
                if (!enabled || paused) {
                    java.util.Arrays.fill(pcm, 0.toShort())
                    try {
                        track.write(pcm, 0, pcm.size)
                    } catch (_: Exception) {
                        break
                    }
                    Thread.sleep(30)
                    continue
                }

                // Consume one-shot triggers
                if (hornTrigger > 0f) { hornAge = 0f; hornTrigger = 0f }
                if (chimeTrigger > 0f) { chimeAge = 0f; chimeTrigger = 0f }
                if (phonePingTrigger > 0f) { pingAge = 0f; phonePingTrigger = 0f }
                if (doorTrigger > 0f) { doorAge = 0f; doorTrigger = 0f }
                if (scareTrigger > 0f) { scareAge = 0f; scareTrigger = 0f }
                if (footstepTrigger > 0f) { stepAge = 0f; footstepTrigger = 0f }

                val h = horrorIntensity.coerceIn(0f, 1f)
                val spd = trainSpeed.coerceIn(0f, 1f)
                val rain = rainIntensity.coerceIn(0f, 1f)
                val crowd = crowdLevel.coerceIn(0f, 1f)
                val heart = heartbeatLevel.coerceIn(0f, 1f)
                val whisper = whisperLevel.coerceIn(0f, 1f)
                val inCoach = locationMode == LocationMode.TRAIN_COACH
                val pan = panHint.coerceIn(-1f, 1f)

                for (i in 0 until bufferSamples) {
                    t += dt
                    val noise = (rng.nextFloat() * 2f - 1f)

                    var left = 0f
                    var right = 0f

                    // 1. Train engine hum & authentic "dhak-dhak" rail joints
                    if (spd > 0.02f) {
                        val cadence = 0.85 + spd * 2.2
                        railPhase = (railPhase + dt * cadence) % 1.0
                        // Double wheel thump like Indian broad-gauge rail joints
                        val clack1 = exp(-abs(railPhase - 0.08) * 65.0).toFloat()
                        val clack2 = exp(-abs(railPhase - 0.22) * 70.0).toFloat()
                        val clack3 = exp(-abs(railPhase - 0.58) * 68.0).toFloat()
                        val clack4 = exp(-abs(railPhase - 0.72) * 74.0).toFloat()
                        val thumpEnv = (clack1 + clack2 * 0.8f + clack3 * 0.9f + clack4 * 0.75f)
                        val lowRumble = (sin(2.0 * PI * 42.0 * t) * 0.35 + sin(2.0 * PI * 68.0 * t) * 0.2).toFloat()
                        val wheelClack = (thumpEnv * (noise * 0.45f + sin(2.0 * PI * 92.0 * t).toFloat() * 0.55f))
                        val trainSig = (lowRumble * 0.14f + wheelClack * 0.22f) * spd * (if (inCoach) 1.0f else 0.55f)
                        left += trainSig
                        right += trainSig * 0.96f
                    }

                    // 2. Coach ceiling fan whir & fluorescent buzz
                    if (inCoach) {
                        fanPhase += dt * (5.2 + sin(t * 0.3) * 0.2)
                        val fanMod = 0.6f + 0.4f * sin(2.0 * PI * fanPhase).toFloat()
                        val buzz = (sin(2.0 * PI * 100.0 * t) * 0.015 + sin(2.0 * PI * 150.0 * t) * 0.008).toFloat()
                        val fanAir = noise * 0.018f * fanMod
                        left += fanAir + buzz * (0.4f + h * 0.6f)
                        right += fanAir * 0.9f + buzz * (0.4f + h * 0.6f)
                    }

                    // 3. Station crowd murmur (New Delhi / Kanpur)
                    if (crowd > 0.01f) {
                        crowdModPhase += dt * 1.8
                        lpCrowd = lpCrowd * 0.92f + noise * 0.08f
                        val chatter = lpCrowd * (0.65f + 0.35f * sin(crowdModPhase).toFloat()) * crowd * 0.22f
                        val vendorTone = sin(2.0 * PI * (260.0 + sin(t * 1.7) * 28.0) * t).toFloat() *
                            exp(-abs((t % 7.5) - 1.5) * 2.5).toFloat() * crowd * 0.025f
                        left += chatter * 0.95f + vendorTone * 0.4f
                        right += chatter * 1.05f + vendorTone * 0.9f
                    }

                    // 4. Rain patter & wind (Varanasi / Patna)
                    if (rain > 0.01f) {
                        lpRain = lpRain * 0.72f + noise * 0.28f
                        val droplet = if (rng.nextFloat() > 0.996f) noise * 0.35f else 0f
                        val rainSig = (lpRain * 0.16f + droplet * 0.25f) * rain * (if (inCoach) 0.45f else 1.0f)
                        left += rainSig
                        right += rainSig * (0.94f + sin(t * 0.5).toFloat() * 0.06f)
                    }

                    // 5. Psychological horror drone & dissonant bowing pad
                    if (h > 0.05f) {
                        val sub = sin(2.0 * PI * 36.7 * t).toFloat() * 0.5f +
                            sin(2.0 * PI * 55.0 * t + sin(t * 0.4)).toFloat() * 0.3f
                        // Minor-second eerie cluster fading in slowly with horror
                        val diss = (sin(2.0 * PI * 146.8 * t) + sin(2.0 * PI * 155.5 * t) * 0.7).toFloat()
                        val swell = (0.55f + 0.45f * sin(2.0 * PI * 0.11 * t).toFloat())
                        val drone = (sub * 0.18f + diss * 0.055f * h) * h * swell
                        val stereoShift = 0.85f + 0.15f * sin(t * 0.23).toFloat()
                        left += drone * stereoShift
                        right += drone * (1.7f - stereoShift)
                    }

                    // 6. Eerie whispers (final Patna circle sequence)
                    if (whisper > 0.02f) {
                        lpWhisper = lpWhisper * 0.55f + noise * 0.45f
                        val syll = abs(sin(2.0 * PI * 3.1 * t) * sin(2.0 * PI * 0.7 * t)).toFloat()
                        val wPan = sin(t * 0.9).toFloat()
                        val wSig = lpWhisper * syll * whisper * 0.22f
                        left += wSig * (0.5f - wPan * 0.45f)
                        right += wSig * (0.5f + wPan * 0.45f)
                    }

                    // 7. Heartbeat (lub-dub)
                    if (heart > 0.02f) {
                        val bpm = 68.0 + heart * 48.0
                        heartPhase = (heartPhase + dt * (bpm / 60.0)) % 1.0
                        val lub = exp(-abs(heartPhase - 0.10) * 55.0).toFloat()
                        val dub = exp(-abs(heartPhase - 0.28) * 65.0).toFloat() * 0.7f
                        val hb = (lub + dub) * sin(2.0 * PI * 54.0 * t).toFloat() * heart * 0.36f
                        left += hb
                        right += hb
                    }

                    // 8. One-shot: Indian Railways iconic two-tone horn
                    if (hornAge < 2.2f) {
                        val env = when {
                            hornAge < 0.14f -> hornAge / 0.14f
                            hornAge > 1.55f -> ((2.2f - hornAge) / 0.65f).coerceAtLeast(0f)
                            else -> 1f
                        }
                        val f1 = sin(2.0 * PI * 311.1 * t) + 0.4 * sin(2.0 * PI * 622.2 * t)
                        val f2 = sin(2.0 * PI * 392.0 * t) + 0.35 * sin(2.0 * PI * 784.0 * t)
                        val horn = ((f1 + f2) * 0.11 * env).toFloat()
                        left += horn * 0.9f
                        right += horn * 1.0f
                        hornAge += dt.toFloat()
                    }

                    // 9. One-shot: Railway PA chime (3-note classic chime)
                    if (chimeAge < 1.8f) {
                        val noteFreq = when {
                            chimeAge < 0.45f -> 523.25
                            chimeAge < 0.90f -> 659.25
                            else -> 783.99
                        }
                        val localT = chimeAge % 0.45f
                        val env = exp(-localT * 4.2f) * if (chimeAge > 1.3f) (1.8f - chimeAge) / 0.5f else 1f
                        val c = (sin(2.0 * PI * noteFreq * t) * 0.12 * env).toFloat()
                        left += c
                        right += c
                        chimeAge += dt.toFloat()
                    }

                    // 10. One-shot: Smartphone notification ping
                    if (pingAge < 0.6f) {
                        val freq = if (pingAge < 0.12f) 987.7 else 1318.5
                        val env = exp(-pingAge * 6.5f)
                        val p = (sin(2.0 * PI * freq * t) * 0.10 * env).toFloat()
                        left += p
                        right += p
                        pingAge += dt.toFloat()
                    }

                    // 11. One-shot: Metallic coach door slide
                    if (doorAge < 0.55f) {
                        val env = sin(PI * (doorAge / 0.55f)).toFloat()
                        val metal = (noise * 0.25f + sin(2.0 * PI * 140.0 * t).toFloat() * 0.2f) * env * 0.28f
                        left += metal
                        right += metal
                        doorAge += dt.toFloat()
                    }

                    // 12. One-shot: Subtle psychological horror sting
                    if (scareAge < 1.9f) {
                        val env = exp(-scareAge * 1.4f)
                        val sting = (sin(2.0 * PI * 73.4 * t) * 0.5 +
                            sin(2.0 * PI * 77.7 * t) * 0.4 +
                            sin(2.0 * PI * 554.0 * t) * 0.15 +
                            noise * 0.12).toFloat() * env * 0.34f
                        left += sting
                        right += sting * 0.92f
                        scareAge += dt.toFloat()
                    }

                    // 13. One-shot: Spatial Footstep
                    if (stepAge < 0.14f) {
                        val env = exp(-stepAge * 38f)
                        lpStep = lpStep * 0.65f + noise * 0.35f
                        val tone = if (footstepIsMetal) {
                            sin(2.0 * PI * 185.0 * t).toFloat() * 0.4f + lpStep * 0.6f
                        } else {
                            sin(2.0 * PI * 98.0 * t).toFloat() * 0.35f + lpStep * 0.65f
                        }
                        val stepSig = tone * env * 0.26f
                        val lp = (0.5f - footstepPan * 0.4f).coerceIn(0.1f, 0.9f)
                        val rp = (0.5f + footstepPan * 0.4f).coerceIn(0.1f, 0.9f)
                        left += stepSig * lp * 1.6f
                        right += stepSig * rp * 1.6f
                        stepAge += dt.toFloat()
                    }

                    // Slight spatial pan hint on ambient
                    val outL = (left * (1f - pan * 0.15f)).coerceIn(-0.98f, 0.98f)
                    val outR = (right * (1f + pan * 0.15f)).coerceIn(-0.98f, 0.98f)

                    pcm[i * 2] = (outL * 32000f).toInt().toShort()
                    pcm[i * 2 + 1] = (outR * 32000f).toInt().toShort()
                }

                try {
                    track.write(pcm, 0, pcm.size)
                } catch (_: Exception) {
                    break
                }
            }
        }
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val ind = Locale("en", "IN")
                    val res = tts?.setLanguage(ind)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale.ENGLISH)
                    }
                    tts?.setSpeechRate(0.9f)
                    tts?.setPitch(0.85f)
                    ttsReady = true
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun speakAnnouncement(text: String, creepy: Boolean = false) {
        playPaChime()
        if (!enabled || !ttsReady) return
        try {
            tts?.setPitch(if (creepy) 0.62f else 0.88f)
            tts?.setSpeechRate(if (creepy) 0.78f else 0.94f)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "pa_${System.currentTimeMillis()}")
        } catch (_: Exception) {
        }
    }

    fun updateSceneAmbience(station: StationId, location: LocationMode, horror: Float, moving: Boolean) {
        locationMode = location
        horrorIntensity = horror
        trainSpeed = if (moving) 0.75f else 0f
        crowdLevel = when {
            station == StationId.NEW_DELHI && horror < 0.15f -> if (location == LocationMode.STATION_PLATFORM) 0.9f else 0.45f
            station == StationId.KANPUR -> if (location == LocationMode.STATION_PLATFORM) 0.25f else 0.10f
            else -> 0f
        }
        rainIntensity = when (station) {
            StationId.VARANASI -> 0.45f
            StationId.PATNA -> 0.85f
            else -> 0f
        }
    }

    fun playTrainHorn() { hornTrigger = 1f }
    fun playPaChime() { chimeTrigger = 1f }
    fun playPhonePing() { phonePingTrigger = 1f }
    fun playDoorSound() { doorTrigger = 1f }

    fun playHorrorSting(vibrateMs: Long = 160L) {
        scareTrigger = 1f
        vibrate(vibrateMs)
    }

    fun playFootstep(isMetal: Boolean, pan: Float = 0f) {
        footstepIsMetal = isMetal
        footstepPan = pan
        footstepTrigger = 1f
    }

    fun vibrate(durationMs: Long) {
        if (!enabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    fun setSoundEnabled(value: Boolean) {
        enabled = value
        if (!value) {
            try { tts?.stop() } catch (_: Exception) {}
        }
    }

    fun setPaused(isPaused: Boolean) {
        paused = isPaused
        if (isPaused) {
            try { tts?.stop() } catch (_: Exception) {}
        }
    }

    fun release() {
        running = false
        try { audioThread?.join(300) } catch (_: Exception) {}
        try {
            audioTrack?.stop()
            audioTrack?.release()
        } catch (_: Exception) {}
        audioTrack = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        tts = null
    }
}
