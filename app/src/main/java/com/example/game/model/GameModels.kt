package com.example.game.model

import kotlin.math.sqrt

data class Vec3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun distanceXZ(o: Vec3): Float {
        val dx = x - o.x
        val dz = z - o.z
        return sqrt(dx * dx + dz * dz)
    }
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-5f) Vec3(x / len, y / len, z / len) else Vec3()
    }
}

enum class StationId(
    val code: String,
    val englishName: String,
    val hindiName: String,
    val platformNo: String,
) {
    NEW_DELHI("NDLS", "NEW DELHI", "नई दिल्ली", "PF 04"),
    KANPUR("CNB", "KANPUR CENTRAL", "कानपुर सेंट्रल", "PF 02"),
    PRAYAGRAJ("PRYJ", "PRAYAGRAJ JN", "प्रयागराज जं.", "PF 07"),
    VARANASI("BSB", "VARANASI JN", "वाराणसी जं.", "PF 03"),
    PATNA("PNBE", "PATNA JN", "पटना जं.", "PF 01"),
}

enum class LocationMode {
    STATION_PLATFORM,
    TRAIN_COACH,
}

enum class ChapterId(
    val number: Int,
    val title: String,
    val station: StationId,
    val timeLabel: String,
    val defaultLocation: LocationMode,
) {
    CH1_NEW_DELHI(1, "A Normal Journey", StationId.NEW_DELHI, "04:15 PM", LocationMode.STATION_PLATFORM),
    CH2_KANPUR(2, "Kanpur Central", StationId.KANPUR, "09:42 PM", LocationMode.TRAIN_COACH),
    CH3_YOUTUBE(3, "The Mysterious Video", StationId.KANPUR, "10:08 PM", LocationMode.TRAIN_COACH),
    CH4_PRAYAGRAJ(4, "First Supernatural Incident", StationId.PRAYAGRAJ, "12:14 AM", LocationMode.TRAIN_COACH),
    CH5_VARANASI(5, "Prayagraj to Varanasi", StationId.VARANASI, "01:28 AM", LocationMode.TRAIN_COACH),
    CH6_FINAL_JOURNEY(6, "The Final Journey", StationId.VARANASI, "01:55 AM", LocationMode.TRAIN_COACH),
    CH7_PATNA_TWIST(7, "The Biggest Twist", StationId.PATNA, "02:17 AM", LocationMode.TRAIN_COACH),
}

enum class AppScreen {
    TITLE,
    PLAYING,
    PAUSED,
    ENDING,
}

enum class HeldProp {
    NONE,
    TEA_CUP,
    PHONE,
    SNACK_BAG_FULL,
    SNACK_BAG_EMPTY,
    NEWSPAPER,
}

enum class CutsceneType {
    NONE,
    DAY_TO_NIGHT_TRANSITION,
    FLASHBACK_GHOSTS,
    PATNA_SURROUND_FALL,
    STATION_TRANSITION,
}

data class DialogueLine(
    val speaker: String,
    val text: String,
    val speakerMood: SpeakerMood = SpeakerMood.NORMAL,
)

enum class SpeakerMood {
    NORMAL,
    FRIENDLY,
    UNSETTLING,
    GHOST,
    NARRATOR,
    PA_SYSTEM,
    SOORAJ,
}

data class InteractTarget(
    val id: String,
    val label: String,
    val position: Vec3,
    val radius: Float = 2.6f,
    val location: LocationMode,
)

data class MarkerProjection(
    val screenX: Float, // 0..1
    val screenY: Float, // 0..1
    val visible: Boolean,
    val inFront: Boolean,
    val distanceMeters: Int,
    val label: String,
)

data class GameUiState(
    val screen: AppScreen = AppScreen.TITLE,
    val chapter: ChapterId = ChapterId.CH1_NEW_DELHI,
    val location: LocationMode = LocationMode.STATION_PLATFORM,
    val station: StationId = StationId.NEW_DELHI,
    val timeText: String = "04:15 PM",
    val objectiveText: String = "",
    val activeDialogue: DialogueLine? = null,
    val interactPrompt: String? = null,
    val interactId: String? = null,
    val showPhoneButton: Boolean = false,
    val showYouTubeOverlay: Boolean = false,
    val youTubeTranscript: String = "",
    val youTubeProgress: Float = 0f,
    val showNewspaperOverlay: Boolean = false,
    val chapterBannerTitle: String? = null,
    val chapterBannerSub: String? = null,
    val isRunning: Boolean = false,
    val heldProp: HeldProp = HeldProp.NONE,
    val horrorIntensity: Float = 0f, // 0..1
    val flashAlpha: Float = 0f,
    val blackFadeAlpha: Float = 0f,
    val visionBlurAlpha: Float = 0f,
    val redTintAlpha: Float = 0f,
    val isHeartbeatActive: Boolean = false,
    val cutscene: CutsceneType = CutsceneType.NONE,
    val flashbackCaption: String? = null,
    val markerProjection: MarkerProjection? = null,
    val soundEnabled: Boolean = true,
    val savedChapter: ChapterId? = null,
    val dialogueQueueRemaining: Int = 0,
    val showBagEmptyToast: Boolean = false,
    val isSitting: Boolean = false,
)

data class ChapterSnapshot(
    val chapter: ChapterId,
    val location: LocationMode,
    val stage: Int,
)
