package com.example.game.story

import com.example.game.audio.SpatialAudioEngine
import com.example.game.data.CheckpointStore
import com.example.game.model.AppScreen
import com.example.game.model.ChapterId
import com.example.game.model.CutsceneType
import com.example.game.model.DialogueLine
import com.example.game.model.GameUiState
import com.example.game.model.HeldProp
import com.example.game.model.InteractTarget
import com.example.game.model.LocationMode
import com.example.game.model.SpeakerMood
import com.example.game.model.StationId
import com.example.game.model.Vec3
import kotlin.math.abs

/**
 * Orchestrates the entire 7-chapter psychological horror narrative,
 * player coordinates/boundaries, NPC visibility, supernatural vanishing events,
 * lighting/horror progression, dialogues (in Hinglish), and checkpoints.
 */
class StoryDirector(
    private val audio: SpatialAudioEngine,
    private val checkpoints: CheckpointStore,
) {
    var uiState: GameUiState = GameUiState(savedChapter = checkpoints.getSavedChapter())
        private set

    // Camera / Player transform (single source of truth shared with GL renderer)
    var playerX: Float = 0f
    var playerY: Float = 0f
    var playerZ: Float = 14f
    var yawDeg: Float = 180f // 180 looks toward -Z (into station / train)
    var pitchDeg: Float = 0f
    var headBobPhase: Float = 0f
    var walkDistAccum: Float = 0f
    var camShake: Float = 0f
    var cameraHeightOverride: Float? = null

    // World dynamic flags read by GameRenderer
    var canteenVisible: Boolean = true
    var shopkeeperCreepy: Boolean = false
    var familiarPassengerVisible: Boolean = false
    var ghostModeActive: Boolean = false
    var allPassengersInCircle: Boolean = false
    var circleCloseFactor: Float = 0f // 0..1 closing in around Sooraj
    var coachEmpty: Boolean = false
    var uncleAuntyVisible: Boolean = true
    var uncleAuntySeated: Boolean = true
    var uncleAuntyStandingInAisle: Boolean = false
    var uncleAuntyGhostPos: Vec3 = Vec3(0f, 0f, -3.2f)
    var teaVendorInCoach: Boolean = false
    var teaVendorX: Float = 0f
    var teaVendorZ: Float = -5f
    var newspaperOnSeat: Boolean = false
    var trainMoving: Boolean = false
    var dayFactor: Float = 1.0f // 1 = bright New Delhi daytime, 0 = pitch midnight
    var lightFlicker: Float = 0f
    var crowdDensity: Int = 10
    var activeTalkingNpc: String? = null
    var coachApproachDoor: Float = 0f
    var doorOpenProgress: Float = 0f

    // Internal chapter stage machine
    var stage: Int = 0
        private set
    private var stageTimer: Float = 0f
    private var bannerTimer: Float = 0f
    private var flashTimer: Float = 0f
    private var bagEmptyToastTimer: Float = 0f
    private var ytTimer: Float = 0f
    private var transitionTarget: (() -> Unit)? = null
    private var transitionDuration: Float = 0f
    private var transitionElapsed: Float = 0f
    private var transitionSwapped: Boolean = false
    private val dialogueQueue = ArrayDeque<DialogueLine>()
    private var onDialogueComplete: (() -> Unit)? = null
    private var autoDialogueTimer: Float = 0f

    private var savedBeforeEnding = false
    private var currentObjectiveTarget: Vec3? = null
    private var currentObjectiveLabel: String = ""
    private var currentObjectiveLocation: LocationMode = LocationMode.STATION_PLATFORM

    // Input from UI touch controls
    @Volatile var moveInputX: Float = 0f // -1..1
    @Volatile var moveInputY: Float = 0f // -1..1 (positive forward)
    @Volatile var runningInput: Boolean = false
    private var lookDeltaX: Float = 0f
    private var lookDeltaY: Float = 0f

    // Listener for Compose state sync (throttled ~15Hz)
    var onUiUpdated: ((GameUiState) -> Unit)? = null
    private var uiSyncAccum = 0f

    init {
        uiState = uiState.copy(
            soundEnabled = checkpoints.isSoundEnabled(),
            savedChapter = checkpoints.getSavedChapter(),
        )
        audio.setSoundEnabled(uiState.soundEnabled)
    }

    fun addLookDelta(dx: Float, dy: Float) {
        lookDeltaX += dx
        lookDeltaY += dy
    }

    fun startNewGame() {
        savedBeforeEnding = false
        audio.start()
        audio.setPaused(false)
        checkpoints.saveCheckpoint(ChapterId.CH1_NEW_DELHI)
        enterChapter(ChapterId.CH1_NEW_DELHI)
    }

    fun continueGame() {
        audio.start()
        audio.setPaused(false)
        val ch = checkpoints.getSavedChapter() ?: ChapterId.CH1_NEW_DELHI
        enterChapter(ch)
    }

    fun jumpToChapter(chapter: ChapterId) {
        audio.start()
        audio.setPaused(false)
        checkpoints.saveCheckpoint(chapter)
        enterChapter(chapter)
    }

    fun pauseGame() {
        if (uiState.screen == AppScreen.PLAYING) {
            uiState = uiState.copy(screen = AppScreen.PAUSED)
            audio.setPaused(true)
            pushUi()
        }
    }

    fun resumeGame() {
        if (uiState.screen == AppScreen.PAUSED) {
            uiState = uiState.copy(screen = AppScreen.PLAYING)
            audio.setPaused(false)
            pushUi()
        }
    }

    fun restartCheckpoint() {
        audio.setPaused(false)
        enterChapter(uiState.chapter)
    }

    fun returnToTitle() {
        audio.setPaused(true)
        uiState = uiState.copy(
            screen = AppScreen.TITLE,
            savedChapter = checkpoints.getSavedChapter(),
            showYouTubeOverlay = false,
            showNewspaperOverlay = false,
            activeDialogue = null,
            cutscene = CutsceneType.NONE,
        )
        pushUi()
    }

    fun toggleSound() {
        val next = !uiState.soundEnabled
        checkpoints.setSoundEnabled(next)
        audio.setSoundEnabled(next)
        uiState = uiState.copy(soundEnabled = next)
        pushUi()
    }

    fun getCurrentTargetWorldPos(): Pair<Vec3, String>? {
        if (uiState.screen != AppScreen.PLAYING) return null
        if (uiState.cutscene != CutsceneType.NONE || uiState.showYouTubeOverlay || uiState.showNewspaperOverlay) return null
        if (uiState.activeDialogue != null) return null
        val t = currentObjectiveTarget ?: return null
        if (currentObjectiveLocation != uiState.location) return null
        return t to currentObjectiveLabel
    }

    fun enterChapter(chapter: ChapterId) {
        dialogueQueue.clear()
        onDialogueComplete = null
        transitionTarget = null
        canteenVisible = true
        shopkeeperCreepy = false
        familiarPassengerVisible = false
        ghostModeActive = false
        allPassengersInCircle = false
        circleCloseFactor = 0f
        coachEmpty = false
        uncleAuntyVisible = true
        uncleAuntySeated = true
        uncleAuntyStandingInAisle = false
        teaVendorInCoach = false
        newspaperOnSeat = false
        trainMoving = false
        cameraHeightOverride = null
        camShake = 0f
        stage = 0
        stageTimer = 0f
        ytTimer = 0f
        audio.heartbeatLevel = 0f
        audio.whisperLevel = 0f
        audio.playDoorSound()

        checkpoints.saveCheckpoint(chapter)

        uiState = uiState.copy(
            screen = AppScreen.PLAYING,
            chapter = chapter,
            station = chapter.station,
            location = chapter.defaultLocation,
            timeText = chapter.timeLabel,
            activeDialogue = null,
            showPhoneButton = false,
            showYouTubeOverlay = false,
            showNewspaperOverlay = false,
            cutscene = CutsceneType.NONE,
            flashbackCaption = null,
            blackFadeAlpha = 0f,
            visionBlurAlpha = 0f,
            redTintAlpha = 0f,
            isHeartbeatActive = false,
            isSitting = false,
            heldProp = HeldProp.NONE,
            savedChapter = chapter,
        )

        showBanner("CHAPTER ${chapter.number}", "${chapter.station.englishName}  •  ${chapter.timeLabel}")

        when (chapter) {
            ChapterId.CH1_NEW_DELHI -> {
                dayFactor = 1.0f
                lightFlicker = 0f
                crowdDensity = 11
                playerX = -4.0f; playerY = 0f; playerZ = 14.0f
                yawDeg = 12f; pitchDeg = 0f
                setHorror(0f)
                setObjective(
                    "New Delhi Railway Station par S-3 coach dhoondo aur train mein chado.",
                    Vec3(-1.8f, 1.3f, 2.5f),
                    "Coach S-3",
                    LocationMode.STATION_PLATFORM,
                )
                audio.speakAnnouncement(
                    "Yatri kripya dhyan dein. Gaadi sankhya 12394, New Delhi se Patna Express, platform number chaar par khadi hai.",
                    creepy = false,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Oho! Late ho gaya... jaldi se Coach S-3 mein chadhna padega!", SpeakerMood.SOORAJ),
                    ),
                )
            }
            ChapterId.CH2_KANPUR -> {
                dayFactor = 0.08f
                lightFlicker = 0.06f
                crowdDensity = 4
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 18f; pitchDeg = -4f
                setHorror(0.12f)
                uiState = uiState.copy(isSitting = true)
                audio.speakAnnouncement("Agla station... Kanpur Central. Platform number do.", creepy = false)
                setObjective(
                    "Train Kanpur Central pahunch chuki hai. Bahar utro aur snacks kharido.",
                    Vec3(0f, 1.2f, 6.0f),
                    "Bahar Utro",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Raat ho gayi... Kanpur Central aa gaya. Thodi bhookh lagi hai, chips aur Kurkure le aata hoon.", SpeakerMood.SOORAJ),
                    ),
                )
            }
            ChapterId.CH3_YOUTUBE -> {
                dayFactor = 0.05f
                lightFlicker = 0.08f
                crowdDensity = 2
                trainMoving = true
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 20f; pitchDeg = -8f
                setHorror(0.22f)
                uiState = uiState.copy(isSitting = true, showPhoneButton = true, heldProp = HeldProp.PHONE)
                audio.playPhonePing()
                setObjective(
                    "Apna smartphone kholo aur YouTube recommendation dekho.",
                    null,
                    "",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Phone mein ek ajeeb notification aaya hai... YouTube khol kar dekhta hoon.", SpeakerMood.SOORAJ),
                    ),
                )
            }
            ChapterId.CH4_PRAYAGRAJ -> {
                dayFactor = 0.02f
                lightFlicker = 0.25f
                crowdDensity = 1
                canteenVisible = true
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 22f; pitchDeg = -4f
                setHorror(0.38f)
                uiState = uiState.copy(isSitting = true)
                audio.playTrainHorn()
                setObjective(
                    "Prayagraj Junction... platform bahut khaali hai. Bahar jakar snacks kharido.",
                    Vec3(0f, 1.2f, 6.0f),
                    "Platform Gate",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Hmm... train ruk gayi. Prayagraj Junction lag raha hai... itna sannata kyun hai?", SpeakerMood.SOORAJ),
                    ),
                )
            }
            ChapterId.CH5_VARANASI -> {
                dayFactor = 0.01f
                lightFlicker = 0.52f
                crowdDensity = 0
                familiarPassengerVisible = true
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 22f; pitchDeg = -2f
                setHorror(0.62f)
                uiState = uiState.copy(isSitting = true)
                audio.playTrainHorn()
                setObjective(
                    "Varanasi Junction par bahar dekho... kohre mein koi khada hai.",
                    Vec3(0f, 1.2f, 6.0f),
                    "Train Door",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Neend nahi aa rahi... woh Prayagraj wali canteen... ab Varanasi aa gaya.", SpeakerMood.SOORAJ),
                    ),
                )
            }
            ChapterId.CH6_FINAL_JOURNEY -> {
                dayFactor = 0.0f
                lightFlicker = 0.60f
                crowdDensity = 0
                trainMoving = true
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 24f; pitchDeg = -4f
                setHorror(0.72f)
                uiState = uiState.copy(isSitting = true)
                setObjective(
                    "Uncle aur Aunty se baat karo.",
                    Vec3(0.5f, 1.2f, -1.6f),
                    "Uncle & Aunty",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("AUNTY", "Beta... neend nahi aa rahi kya?", SpeakerMood.UNSETTLING),
                        DialogueLine("SOORAJ", "Nahi aunty... bas thodi ghabrahat si ho rahi hai.", SpeakerMood.SOORAJ),
                        DialogueLine("UNCLE", "Ghabrahat kaisi beta? Tumne toh kaha tha tum Patna tak akele ja rahe ho...", SpeakerMood.UNSETTLING),
                        DialogueLine("SOORAJ", "Ji uncle... par aap log mere baare mein itna kaise jaante ho?", SpeakerMood.SOORAJ),
                        DialogueLine("AUNTY", "Hum sab jaante hain Sooraj... har musafir ko yaad rakhte hain.", SpeakerMood.UNSETTLING),
                    ),
                ) {
                    stage = 1
                    setObjective(
                        "Train Patna Junction ki taraf badh rahi hai... thoda intezaar karo.",
                        null,
                        "",
                        LocationMode.TRAIN_COACH,
                    )
                    stageTimer = 3.2f
                }
            }
            ChapterId.CH7_PATNA_TWIST -> {
                dayFactor = 0.0f
                lightFlicker = 0.78f
                crowdDensity = 0
                coachEmpty = true
                uncleAuntyVisible = false
                newspaperOnSeat = true
                playerX = 0.0f; playerY = 0f; playerZ = 0.0f
                yawDeg = 24f; pitchDeg = -4f
                setHorror(0.86f)
                audio.playTrainHorn()
                audio.heartbeatLevel = 0.35f
                uiState = uiState.copy(isHeartbeatActive = true)
                setObjective(
                    "Patna Junction aa gaya... sab log kahan gaye? Bahar platform check karo.",
                    Vec3(0f, 1.2f, 6.0f),
                    "Bahar Niklo",
                    LocationMode.TRAIN_COACH,
                )
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Yeh kya... poora coach khaali hai?! Sab passengers kahan gaye? Uncle... Aunty?!", SpeakerMood.SOORAJ),
                    ),
                )
            }
        }
        syncAudio()
        pushUi()
    }

    private fun setHorror(level: Float) {
        uiState = uiState.copy(horrorIntensity = level.coerceIn(0f, 1f))
        syncAudio()
    }

    private fun syncAudio() {
        audio.updateSceneAmbience(
            station = uiState.station,
            location = uiState.location,
            horror = uiState.horrorIntensity,
            moving = trainMoving,
        )
    }

    private fun setObjective(text: String, target: Vec3?, label: String, location: LocationMode) {
        currentObjectiveTarget = target
        currentObjectiveLabel = label
        currentObjectiveLocation = location
        uiState = uiState.copy(objectiveText = text)
    }

    private fun showBanner(title: String, sub: String) {
        bannerTimer = 3.2f
        uiState = uiState.copy(chapterBannerTitle = title, chapterBannerSub = sub)
    }

    private fun enqueueDialogues(lines: List<DialogueLine>, onDone: (() -> Unit)? = null) {
        dialogueQueue.clear()
        dialogueQueue.addAll(lines)
        onDialogueComplete = onDone
        advanceDialogue()
    }

    fun advanceDialogue() {
        if (dialogueQueue.isNotEmpty()) {
            val next = dialogueQueue.removeFirst()
            activeTalkingNpc = when (next.speaker) {
                "UNCLE" -> "UNCLE"
                "AUNTY" -> "AUNTY"
                "CHAI WALA" -> "VENDOR"
                "SHOPKEEPER" -> "SHOP"
                else -> null
            }
            uiState = uiState.copy(
                activeDialogue = next,
                dialogueQueueRemaining = dialogueQueue.size,
            )
            // Short auto-advance timer for narrator/PA, player can also tap to advance anytime
            autoDialogueTimer = (2.2f + next.text.length * 0.045f).coerceIn(2.6f, 6.0f)
            pushUi()
        } else {
            activeTalkingNpc = null
            uiState = uiState.copy(activeDialogue = null, dialogueQueueRemaining = 0)
            val cb = onDialogueComplete
            onDialogueComplete = null
            cb?.invoke()
            pushUi()
        }
    }

    fun openPhoneYouTube() {
        if (uiState.showYouTubeOverlay) return
        audio.playPhonePing()
        ytTimer = 0f
        uiState = uiState.copy(
            showYouTubeOverlay = true,
            heldProp = HeldProp.PHONE,
            youTubeProgress = 0f,
            youTubeTranscript = "Narrator: \"Dosto, aaj ki kahani hai uttar Bharat ke ek aise railway station ki... jahan raat 12 baje ke baad...\"",
        )
        pushUi()
    }

    fun closePhoneYouTube() {
        if (!uiState.showYouTubeOverlay) return
        uiState = uiState.copy(showYouTubeOverlay = false)
        if (uiState.chapter == ChapterId.CH3_YOUTUBE) {
            enqueueDialogues(
                listOf(
                    DialogueLine("SOORAJ", "Yaar, aajkal YouTube par kuch bhi viral kar dete hain... chalo so jaata hoon.", SpeakerMood.SOORAJ),
                ),
            ) {
                triggerFadeTransition(1.8f) {
                    enterChapter(ChapterId.CH4_PRAYAGRAJ)
                }
            }
        }
        pushUi()
    }

    fun closeNewspaperAndTriggerTwist() {
        if (!uiState.showNewspaperOverlay) return
        uiState = uiState.copy(showNewspaperOverlay = false)
        // Chapter 7 cinematic flashback revealing the elderly couple's ghost truth!
        stage = 4
        stageTimer = 0f
        ghostModeActive = true
        uncleAuntyVisible = true
        uncleAuntySeated = false
        uncleAuntyStandingInAisle = true
        uncleAuntyGhostPos = Vec3(0f, 0f, -2.5f)
        playerX = 0f; playerZ = 0.8f; yawDeg = 0f; pitchDeg = 0f
        audio.playHorrorSting(280L)
        audio.heartbeatLevel = 0.9f
        audio.whisperLevel = 0.55f
        uiState = uiState.copy(
            cutscene = CutsceneType.FLASHBACK_GHOSTS,
            redTintAlpha = 0.45f,
            visionBlurAlpha = 0.35f,
            isHeartbeatActive = true,
            flashbackCaption = "12 OCT 1971 • 2:17 AM — WOH DONO KABHI ZINDA NAHI THE...",
            heldProp = HeldProp.NONE,
        )
        enqueueDialogues(
            listOf(
                DialogueLine("AUNTY", "Beta... humne kaha tha na... chai mat lena...", SpeakerMood.GHOST),
                DialogueLine("UNCLE", "Ab tum hamare saath Patna se aage jaoge... Sooraj.", SpeakerMood.GHOST),
            ),
        )
        pushUi()
    }

    fun triggerInteract() {
        if (uiState.screen != AppScreen.PLAYING) return
        if (uiState.activeDialogue != null) {
            advanceDialogue()
            return
        }
        val id = uiState.interactId ?: return

        when (id) {
            // === CHAPTER 1: NEW DELHI ===
            "board_s3_ch1" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.2f) {
                    uiState = uiState.copy(location = LocationMode.TRAIN_COACH)
                    playerX = 0f; playerZ = 4.6f; yawDeg = 4f; pitchDeg = 0f
                    stage = 1
                    crowdDensity = 7
                    setObjective(
                        "Coach S-3 ke andar apni seat par baitho aur saamne wale Uncle-Aunty se baat karo.",
                        Vec3(0.5f, 1.0f, -1.6f),
                        "Uncle & Aunty",
                        LocationMode.TRAIN_COACH,
                    )
                    syncAudio()
                }
            }
            "talk_couple_ch1" -> {
                stage = 2
                uiState = uiState.copy(isSitting = true)
                playerX = 0f; playerZ = 0f; yawDeg = 24f; pitchDeg = -3f
                enqueueDialogues(
                    listOf(
                        DialogueLine("AUNTY", "Beta, kahan tak ja rahe ho?", SpeakerMood.FRIENDLY),
                        DialogueLine("SOORAJ", "Ji aunty, Patna tak.", SpeakerMood.SOORAJ),
                        DialogueLine("UNCLE", "Achha, Bihar se ho?", SpeakerMood.FRIENDLY),
                        DialogueLine("SOORAJ", "Ji uncle, wahi ja raha hoon.", SpeakerMood.SOORAJ),
                        DialogueLine("AUNTY", "Achha beta, akele safar kar rahe ho?", SpeakerMood.FRIENDLY),
                        DialogueLine("SOORAJ", "Ji aunty, chhutti mein ghar ja raha hoon.", SpeakerMood.SOORAJ),
                    ),
                ) {
                    teaVendorInCoach = true
                    teaVendorX = 0f; teaVendorZ = 4.2f
                    stage = 3
                    setObjective(
                        "Chai wala aa gaya hai... chai lene ke liye baat karo.",
                        Vec3(0f, 1.2f, 2.2f),
                        "Chai Wala",
                        LocationMode.TRAIN_COACH,
                    )
                    enqueueDialogues(
                        listOf(
                            DialogueLine("CHAI WALA", "Garam chai... garam chai... kulhad chai!", SpeakerMood.NORMAL),
                        ),
                    )
                }
            }
            "tea_event_ch1" -> {
                stage = 4
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Bhaiya, ek chai dena.", SpeakerMood.SOORAJ),
                        DialogueLine("AUNTY", "Are beta, inse chai mat lena. Pata nahi kaisi chai banate hain. Tum meri chai le lo.", SpeakerMood.FRIENDLY),
                        DialogueLine("SOORAJ", "Arre thank you aunty, aapne bahut achhi chai banayi hai!", SpeakerMood.SOORAJ),
                        DialogueLine("UNCLE", "Chalo beta, ab train chal padi hai. Aaram se safar karo.", SpeakerMood.FRIENDLY),
                    ),
                ) {
                    teaVendorInCoach = false
                    trainMoving = true
                    audio.playTrainHorn()
                    uiState = uiState.copy(heldProp = HeldProp.TEA_CUP)
                    stage = 5
                    stageTimer = 0f
                    uiState = uiState.copy(cutscene = CutsceneType.DAY_TO_NIGHT_TRANSITION)
                    setObjective("Shaam dhal rahi hai... headphones lagao aur gaadi Patna ki taraf chal rahi hai.", null, "", LocationMode.TRAIN_COACH)
                    syncAudio()
                }
            }

            // === CHAPTER 2: KANPUR CENTRAL ===
            "exit_train_ch2" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.0f) {
                    uiState = uiState.copy(location = LocationMode.STATION_PLATFORM, isSitting = false)
                    playerX = -1.6f; playerZ = 3.0f; yawDeg = -36f; pitchDeg = 0f
                    stage = 1
                    setObjective(
                        "Platform par food stall par jao aur chips / Kurkure kharido.",
                        Vec3(-5.8f, 1.3f, -2.5f),
                        "Snacks Stall",
                        LocationMode.STATION_PLATFORM,
                    )
                    syncAudio()
                }
            }
            "buy_snacks_ch2" -> {
                stage = 2
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Bhaiya, ek packet chips aur ek Kurkure dena.", SpeakerMood.SOORAJ),
                        DialogueLine("SHOPKEEPER", "Yeh lo beta, tees rupaye.", SpeakerMood.NORMAL),
                        DialogueLine("SOORAJ", "Shukriya bhaiya.", SpeakerMood.SOORAJ),
                    ),
                ) {
                    uiState = uiState.copy(heldProp = HeldProp.SNACK_BAG_FULL)
                    setObjective(
                        "Apni train Coach S-3 mein wapas jao.",
                        Vec3(-1.8f, 1.3f, 2.5f),
                        "Coach S-3",
                        LocationMode.STATION_PLATFORM,
                    )
                }
            }
            "board_train_ch2" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.2f) {
                    enterChapter(ChapterId.CH3_YOUTUBE)
                }
            }

            // === CHAPTER 4: PRAYAGRAJ JUNCTION ===
            "exit_train_ch4" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.0f) {
                    uiState = uiState.copy(location = LocationMode.STATION_PLATFORM, isSitting = false)
                    playerX = -1.6f; playerZ = 3.0f; yawDeg = -36f; pitchDeg = 0f
                    stage = 1
                    setObjective(
                        "Platform par us chhoti canteen ke paas jao aur shopkeeper se baat karo.",
                        Vec3(-5.8f, 1.3f, -2.5f),
                        "Canteen",
                        LocationMode.STATION_PLATFORM,
                    )
                    syncAudio()
                }
            }
            "canteen_talk_ch4" -> {
                stage = 2
                shopkeeperCreepy = true
                enqueueDialogues(
                    listOf(
                        DialogueLine("SOORAJ", "Bhaiya, kaise ho? Kuch chips aur Kurkure milenge?", SpeakerMood.SOORAJ),
                        DialogueLine("SHOPKEEPER", "Haan beta, mil jayega.", SpeakerMood.NORMAL),
                        DialogueLine("SOORAJ", "Bhaiya, ek baat puchun? Yahan is station ke baare mein kuch ajeeb incidents hote hain kya?", SpeakerMood.SOORAJ),
                        DialogueLine("SHOPKEEPER", "Nahi beta, aisa kuch nahi hai. Bas log afwaah failate rehte hain.", SpeakerMood.UNSETTLING),
                    ),
                ) {
                    uiState = uiState.copy(heldProp = HeldProp.SNACK_BAG_FULL)
                    stage = 3
                    setObjective(
                        "Snacks lekar apni train ki taraf wapas jao.",
                        Vec3(-1.8f, 1.3f, 2.5f),
                        "Coach S-3",
                        LocationMode.STATION_PLATFORM,
                    )
                }
            }
            "board_train_ch4" -> {
                // Ensure the disappearance scare happened even if player didn't turn around!
                canteenVisible = false
                audio.playDoorSound()
                triggerFadeTransition(1.0f) {
                    uiState = uiState.copy(
                        location = LocationMode.TRAIN_COACH,
                        heldProp = HeldProp.SNACK_BAG_EMPTY,
                        showBagEmptyToast = true,
                    )
                    bagEmptyToastTimer = 4.0f
                    playerX = 0f; playerZ = 1.0f; yawDeg = 18f; pitchDeg = -8f
                    stage = 5
                    audio.playHorrorSting(220L)
                    lightFlicker = 0.55f
                    setObjective(
                        "Apne bag mein check karo... snacks kahan gaye?!",
                        Vec3(0.5f, 1.1f, -1.6f),
                        "Uncle & Aunty",
                        LocationMode.TRAIN_COACH,
                    )
                    enqueueDialogues(
                        listOf(
                            DialogueLine("SOORAJ", "Yeh kya?! Chips aur Kurkure kahan gaye? Bag bilkul khaali hai!", SpeakerMood.SOORAJ),
                            DialogueLine("UNCLE", "Beta, tum abhi kisse baat kar rahe the?", SpeakerMood.UNSETTLING),
                            DialogueLine("SOORAJ", "Ji uncle?", SpeakerMood.SOORAJ),
                            DialogueLine("AUNTY", "Humne dekha tum platform par akele khade baat kar rahe the.", SpeakerMood.UNSETTLING),
                            DialogueLine("UNCLE", "Wahan toh koi dukaan bhi nahi thi beta.", SpeakerMood.UNSETTLING),
                            DialogueLine("SOORAJ", "Ji... main theek hoon. Shayad mera waham tha...", SpeakerMood.SOORAJ),
                        ),
                    ) {
                        trainMoving = true
                        syncAudio()
                        triggerFadeTransition(1.9f) {
                            enterChapter(ChapterId.CH5_VARANASI)
                        }
                    }
                }
            }

            // === CHAPTER 5: VARANASI JUNCTION ===
            "exit_train_ch5" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.0f) {
                    uiState = uiState.copy(location = LocationMode.STATION_PLATFORM, isSitting = false)
                    playerX = -1.6f; playerZ = 3.0f; yawDeg = -8f; pitchDeg = 0f
                    stage = 1
                    familiarPassengerVisible = true
                    setObjective(
                        "Platform ke aakhiri sire par koi jaana-pehchana insaan khada hai... uske paas jao.",
                        Vec3(-3.5f, 1.4f, -11.5f),
                        "Mystery Figure",
                        LocationMode.STATION_PLATFORM,
                    )
                    syncAudio()
                }
            }
            "board_train_ch5" -> {
                audio.playDoorSound()
                triggerFadeTransition(1.4f) {
                    enterChapter(ChapterId.CH6_FINAL_JOURNEY)
                }
            }

            // === CHAPTER 7: PATNA JUNCTION ===
            "exit_train_ch7_check" -> {
                audio.playDoorSound()
                triggerFadeTransition(0.9f) {
                    uiState = uiState.copy(location = LocationMode.STATION_PLATFORM, isSitting = false)
                    playerX = -1.8f; playerZ = 3.0f; yawDeg = -10f; pitchDeg = 0f
                    stage = 1
                    setObjective(
                        "Platform bilkul khaali hai! Wapas Coach S-3 mein jaakar Uncle-Aunty ki seat check karo.",
                        Vec3(-1.8f, 1.3f, 2.5f),
                        "Coach S-3",
                        LocationMode.STATION_PLATFORM,
                    )
                    enqueueDialogues(
                        listOf(
                            DialogueLine("SOORAJ", "Koi staff nahi... koi passenger nahi... Patna Junction itna veeraan kyun hai?!", SpeakerMood.SOORAJ),
                        ),
                    )
                    syncAudio()
                }
            }
            "board_train_ch7_search" -> {
                audio.playDoorSound()
                triggerFadeTransition(0.9f) {
                    uiState = uiState.copy(location = LocationMode.TRAIN_COACH)
                    playerX = 0f; playerZ = 2.6f; yawDeg = 14f; pitchDeg = -8f
                    stage = 2
                    newspaperOnSeat = true
                    setObjective(
                        "Uncle aur Aunty ki seat par koi purana akhbaar pada hai... use uthao.",
                        Vec3(0.75f, 0.7f, -1.6f),
                        "Old Clipping",
                        LocationMode.TRAIN_COACH,
                    )
                    syncAudio()
                }
            }
            "inspect_newspaper_ch7" -> {
                stage = 3
                audio.playHorrorSting(200L)
                uiState = uiState.copy(
                    showNewspaperOverlay = true,
                    heldProp = HeldProp.NEWSPAPER,
                )
                pushUi()
            }
            "escape_coach_ch7" -> {
                audio.playDoorSound()
                triggerFadeTransition(0.6f) {
                    startFinalCircleSequence()
                }
            }
        }
        pushUi()
    }

    private fun startFinalCircleSequence() {
        uiState = uiState.copy(
            location = LocationMode.STATION_PLATFORM,
            cutscene = CutsceneType.PATNA_SURROUND_FALL,
            isHeartbeatActive = true,
            redTintAlpha = 0.25f,
            visionBlurAlpha = 0.2f,
        )
        allPassengersInCircle = true
        ghostModeActive = true
        uncleAuntyVisible = true
        circleCloseFactor = 0f
        playerX = -3.8f; playerY = 0f; playerZ = 0f
        yawDeg = 0f; pitchDeg = -4f
        cameraHeightOverride = 1.5f
        stage = 6
        stageTimer = 0f
        audio.heartbeatLevel = 1.0f
        audio.whisperLevel = 0.85f
        audio.playHorrorSting(350L)
        setObjective("...", null, "", LocationMode.STATION_PLATFORM)
        enqueueDialogues(
            listOf(
                DialogueLine("EVERYONE", "Sooraj... yeh tumhara aakhri safar tha...", SpeakerMood.GHOST),
                DialogueLine("UNCLE & AUNTY", "Hum kabhi Patna nahi pahunche beta... aur ab tum bhi nahi.", SpeakerMood.GHOST),
            ),
        )
        syncAudio()
        pushUi()
    }

    private fun triggerFadeTransition(durationSec: Float, onMidpoint: () -> Unit) {
        transitionDuration = durationSec
        transitionElapsed = 0f
        transitionSwapped = false
        transitionTarget = onMidpoint
    }

    fun update(dt: Float) {
        val clampedDt = dt.coerceIn(0f, 0.05f)
        if (uiState.screen != AppScreen.PLAYING) return

        // Timers
        if (bannerTimer > 0f) {
            bannerTimer -= clampedDt
            if (bannerTimer <= 0f) {
                uiState = uiState.copy(chapterBannerTitle = null, chapterBannerSub = null)
            }
        }
        if (flashTimer > 0f) {
            flashTimer = (flashTimer - clampedDt * 2.5f).coerceAtLeast(0f)
            uiState = uiState.copy(flashAlpha = flashTimer)
        }
        if (bagEmptyToastTimer > 0f) {
            bagEmptyToastTimer -= clampedDt
            if (bagEmptyToastTimer <= 0f) {
                uiState = uiState.copy(showBagEmptyToast = false)
            }
        }
        if (camShake > 0f) {
            camShake = (camShake - clampedDt * 1.4f).coerceAtLeast(0f)
        }

        // Auto-advance dialogue gracefully
        if (uiState.activeDialogue != null && !uiState.showYouTubeOverlay && !uiState.showNewspaperOverlay) {
            autoDialogueTimer -= clampedDt
            if (autoDialogueTimer <= 0f) {
                advanceDialogue()
            }
        }

        // Fade transition handling
        transitionTarget?.let { swap ->
            transitionElapsed += clampedDt
            val half = transitionDuration * 0.5f
            if (transitionElapsed >= half && !transitionSwapped) {
                transitionSwapped = true
                swap.invoke()
            }
            val fade = if (transitionElapsed < half) {
                (transitionElapsed / half).coerceIn(0f, 1f)
            } else {
                (1f - (transitionElapsed - half) / half).coerceIn(0f, 1f)
            }
            uiState = uiState.copy(blackFadeAlpha = fade)
            if (transitionElapsed >= transitionDuration) {
                transitionTarget = null
                uiState = uiState.copy(blackFadeAlpha = 0f)
            }
        }

        // Chapter-specific scripted sequences
        updateStoryBeats(clampedDt)

        // Player look & movement (only when not locked in full cutscene or overlay)
        val canControl = uiState.cutscene == CutsceneType.NONE &&
            !uiState.showYouTubeOverlay &&
            !uiState.showNewspaperOverlay &&
            transitionTarget == null

        if (canControl) {
            // Apply right-side camera drag
            yawDeg += lookDeltaX * 0.22f
            pitchDeg = (pitchDeg - lookDeltaY * 0.18f).coerceIn(-50f, 50f)
            lookDeltaX = 0f
            lookDeltaY = 0f

            val mx = moveInputX
            val my = moveInputY
            val mag = kotlin.math.sqrt(mx * mx + my * my).coerceAtMost(1f)
            if (mag > 0.08f) {
                if (uiState.isSitting) {
                    uiState = uiState.copy(isSitting = false)
                }
                val running = runningInput
                val speed = if (running) 4.4f else 2.55f
                val yawRad = Math.toRadians(yawDeg.toDouble())
                val forwardX = kotlin.math.sin(yawRad).toFloat()
                val forwardZ = -kotlin.math.cos(yawRad).toFloat()
                val rightX = kotlin.math.cos(yawRad).toFloat()
                val rightZ = kotlin.math.sin(yawRad).toFloat()

                val nx = playerX + (forwardX * my + rightX * mx) * speed * clampedDt
                val nz = playerZ + (forwardZ * my + rightZ * mx) * speed * clampedDt

                // Clamp to explorable coach or station platform bounds
                if (uiState.location == LocationMode.TRAIN_COACH) {
                    playerX = nx.coerceIn(-0.48f, 0.48f)
                    playerZ = nz.coerceIn(-3.6f, 6.2f)
                } else {
                    playerX = nx.coerceIn(-6.2f, -1.4f)
                    playerZ = nz.coerceIn(-16.5f, 17.0f)
                }

                val stepDelta = speed * clampedDt
                headBobPhase += stepDelta * (if (running) 4.6f else 3.8f)
                walkDistAccum += stepDelta
                val stride = if (running) 0.95f else 1.25f
                if (walkDistAccum >= stride) {
                    walkDistAccum = 0f
                    audio.playFootstep(isMetal = uiState.location == LocationMode.TRAIN_COACH)
                }
                uiState = uiState.copy(isRunning = running)
            } else {
                uiState = uiState.copy(isRunning = false)
            }
        } else {
            lookDeltaX = 0f
            lookDeltaY = 0f
        }

        // Update contextual interact button
        updateInteractTarget()

        // Throttled Compose UI push (~15Hz)
        uiSyncAccum += clampedDt
        if (uiSyncAccum >= 0.065f) {
            uiSyncAccum = 0f
            pushUi()
        }
    }

    private fun updateStoryBeats(dt: Float) {
        when (uiState.chapter) {
            ChapterId.CH1_NEW_DELHI -> {
                if (stage == 3 && teaVendorInCoach) {
                    teaVendorZ = (teaVendorZ - dt * 1.1f).coerceAtLeast(1.8f)
                }
                // Day-to-night transition cutscene!
                if (stage == 5) {
                    stageTimer += dt
                    val p = (stageTimer / 5.5f).coerceIn(0f, 1f)
                    dayFactor = 1f - p * 0.94f
                    if (stageTimer > 5.8f) {
                        triggerFadeTransition(1.5f) {
                            enterChapter(ChapterId.CH2_KANPUR)
                        }
                        stage = 6
                    }
                }
            }
            ChapterId.CH3_YOUTUBE -> {
                if (uiState.showYouTubeOverlay) {
                    ytTimer += dt
                    val p = (ytTimer / 11f).coerceIn(0f, 1f)
                    val line = when {
                        ytTimer < 3.5f -> "Narrator: \"Dosto, yeh video 2 saal purani hai... Prayagraj Junction ke baare mein...\""
                        ytTimer < 7.0f -> "Narrator: \"Raat 12 baje ke baad yahan ek ajeeb canteen dikhti hai... jo subah gayab ho jaati hai...\""
                        else -> "Narrator: \"Kehte hain jo wahan se saman kharidta hai, uske haath khaali reh jaate hain...\""
                    }
                    uiState = uiState.copy(youTubeProgress = p, youTubeTranscript = line)
                }
            }
            ChapterId.CH4_PRAYAGRAJ -> {
                // THE ICONIC DISAPPEARING CANTEEN MOMENT!
                if (stage == 3 && canteenVisible) {
                    val distFromCanteen = kotlin.math.sqrt((playerX + 5.8f) * (playerX + 5.8f) + (playerZ + 2.5f) * (playerZ + 2.5f))
                    // Once Sooraj walks away from the canteen, it vanishes completely!
                    if (distFromCanteen > 3.5f) {
                        canteenVisible = false
                        stage = 4
                        flashTimer = 0.6f
                        camShake = 0.45f
                        lightFlicker = 0.72f
                        audio.playHorrorSting(260L)
                        audio.heartbeatLevel = 0.65f
                        uiState = uiState.copy(isHeartbeatActive = true, visionBlurAlpha = 0.16f)
                        setObjective(
                            "Canteen gayab ho gayi!! Jaldi daud kar train Coach S-3 mein chado!",
                            Vec3(-1.8f, 1.3f, 2.5f),
                            "RUN TO TRAIN",
                            LocationMode.STATION_PLATFORM,
                        )
                        enqueueDialogues(
                            listOf(
                                DialogueLine("SOORAJ", "Yeh... yeh kya hua?! Canteen aur shopkeeper kahan gaye?! Bhaago train ki taraf!", SpeakerMood.SOORAJ),
                            ),
                        )
                    }
                }
            }
            ChapterId.CH5_VARANASI -> {
                if (stage == 1 && familiarPassengerVisible) {
                    // When Sooraj walks near the familiar passenger at the far end of Varanasi platform, THEY VANISH!
                    if (playerZ < -6.2f) {
                        familiarPassengerVisible = false
                        stage = 2
                        flashTimer = 0.75f
                        camShake = 0.6f
                        audio.playHorrorSting(300L)
                        audio.heartbeatLevel = 0.75f
                        audio.speakAnnouncement(
                            "Yatri Sooraj... kripya dhyan dein... Sooraj... aapki gaadi kabhi nahi jayegi.",
                            creepy = true,
                        )
                        uiState = uiState.copy(isHeartbeatActive = true, redTintAlpha = 0.18f)
                        setObjective(
                            "Announcement mein mera naam...!! Jaldi train ke andar bhaago!",
                            Vec3(-1.8f, 1.3f, 2.5f),
                            "Coach S-3",
                            LocationMode.STATION_PLATFORM,
                        )
                        enqueueDialogues(
                            listOf(
                                DialogueLine("ANNOUNCEMENT", "Yatri Sooraj... kripya dhyan dein... Sooraj... peeche mat dekho.", SpeakerMood.PA_SYSTEM),
                                DialogueLine("SOORAJ", "Mera naam?! Is station ko mera naam kaise pata?! Bhaago!!", SpeakerMood.SOORAJ),
                            ),
                        )
                    }
                }
            }
            ChapterId.CH6_FINAL_JOURNEY -> {
                if (stage == 1) {
                    stageTimer -= dt
                    if (stageTimer <= 0f) {
                        stage = 2
                        triggerFadeTransition(1.8f) {
                            enterChapter(ChapterId.CH7_PATNA_TWIST)
                        }
                    }
                }
            }
            ChapterId.CH7_PATNA_TWIST -> {
                // Flashback reveal inside coach: ghosts slowly approach Sooraj!
                if (stage == 4) {
                    stageTimer += dt
                    val approach = (stageTimer / 5.5f).coerceIn(0f, 1f)
                    uncleAuntyGhostPos = Vec3(0f, 0f, -2.5f + approach * 1.9f)
                    camShake = 0.15f + approach * 0.4f
                    uiState = uiState.copy(
                        visionBlurAlpha = 0.25f + approach * 0.35f,
                        redTintAlpha = 0.35f + approach * 0.25f,
                    )
                    if (stageTimer > 5.8f) {
                        stage = 5
                        uiState = uiState.copy(
                            cutscene = CutsceneType.NONE,
                            flashbackCaption = null,
                        )
                        setObjective(
                            "DARWAZE KI TARAF BHAAGO! Train se bahar niklo!",
                            Vec3(-1.1f, 1.2f, 5.8f),
                            "ESCAPE",
                            LocationMode.TRAIN_COACH,
                        )
                        enqueueDialogues(
                            listOf(
                                DialogueLine("SOORAJ", "Nahi... nahi... yeh sach nahi ho sakta! Bahar bhaago!!", SpeakerMood.SOORAJ),
                            ),
                        )
                    }
                }
                // Final circle surround & low-angle fall sequence on Patna platform!
                if (stage == 6) {
                    stageTimer += dt
                    val t = stageTimer
                    // Drop camera onto wet platform (low-angle fallen perspective looking up!)
                    val fallProgress = ((t - 1.2f) / 1.4f).coerceIn(0f, 1f)
                    cameraHeightOverride = 1.5f - fallProgress * 1.15f
                    pitchDeg = -fallProgress * 22f // tilt upward looking at looming ghost ring!
                    yawDeg += dt * 16f // dizzy turning looking at everyone surrounding Sooraj
                    circleCloseFactor = ((t - 0.5f) / 7.5f).coerceIn(0f, 1f)
                    camShake = 0.22f + circleCloseFactor * 0.35f

                    val blurPulse = 0.35f + 0.3f * kotlin.math.sin(t * 2.8f).toFloat().coerceAtLeast(0f)
                    val fadeEnd = ((t - 6.0f) / 3.8f).coerceIn(0f, 1f)
                    uiState = uiState.copy(
                        visionBlurAlpha = blurPulse,
                        redTintAlpha = 0.22f + circleCloseFactor * 0.3f,
                        blackFadeAlpha = fadeEnd,
                    )

                    if (t > 10.2f && !savedBeforeEnding) {
                        savedBeforeEnding = true
                        audio.heartbeatLevel = 0f
                        audio.whisperLevel = 0f
                        audio.horrorIntensity = 0f
                        uiState = uiState.copy(
                            screen = AppScreen.ENDING,
                            cutscene = CutsceneType.NONE,
                            blackFadeAlpha = 0f,
                            visionBlurAlpha = 0f,
                            redTintAlpha = 0f,
                            activeDialogue = null,
                        )
                        pushUi()
                    }
                }
            }
            ChapterId.CH2_KANPUR -> Unit
        }
    }

    private fun updateInteractTarget() {
        val targets = buildInteractTargets()
        val p = Vec3(playerX, playerY, playerZ)
        var best: InteractTarget? = null
        var bestDist = Float.MAX_VALUE
        for (t in targets) {
            if (t.location != uiState.location) continue
            val d = p.distanceXZ(t.position)
            if (d <= t.radius && d < bestDist) {
                bestDist = d
                best = t
            }
        }
        uiState = uiState.copy(
            interactId = best?.id,
            interactPrompt = best?.label,
        )
    }

    private fun buildInteractTargets(): List<InteractTarget> = when (uiState.chapter) {
        ChapterId.CH1_NEW_DELHI -> when (stage) {
            0 -> listOf(InteractTarget("board_s3_ch1", "Coach S-3 Mein Chado", Vec3(-1.8f, 0f, 2.5f), 3.6f, LocationMode.STATION_PLATFORM))
            1 -> listOf(InteractTarget("talk_couple_ch1", "Baat Karo", Vec3(0.4f, 0f, -1.6f), 4.0f, LocationMode.TRAIN_COACH))
            3 -> listOf(InteractTarget("tea_event_ch1", "Chai Maango", Vec3(0f, 0f, 2.0f), 4.2f, LocationMode.TRAIN_COACH))
            else -> emptyList()
        }
        ChapterId.CH2_KANPUR -> when (stage) {
            0 -> listOf(InteractTarget("exit_train_ch2", "Platform Par Utro", Vec3(-0.3f, 0f, 5.8f), 3.4f, LocationMode.TRAIN_COACH))
            1 -> listOf(InteractTarget("buy_snacks_ch2", "Snacks Kharido", Vec3(-5.5f, 0f, -2.5f), 3.4f, LocationMode.STATION_PLATFORM))
            2 -> listOf(InteractTarget("board_train_ch2", "Train Mein Chado", Vec3(-1.8f, 0f, 2.5f), 3.4f, LocationMode.STATION_PLATFORM))
            else -> emptyList()
        }
        ChapterId.CH4_PRAYAGRAJ -> when (stage) {
            0 -> listOf(InteractTarget("exit_train_ch4", "Platform Par Utro", Vec3(-0.3f, 0f, 5.8f), 3.4f, LocationMode.TRAIN_COACH))
            1 -> listOf(InteractTarget("canteen_talk_ch4", "Canteen Wale Se Baat Karo", Vec3(-5.5f, 0f, -2.5f), 3.4f, LocationMode.STATION_PLATFORM))
            3, 4 -> listOf(InteractTarget("board_train_ch4", "Train Mein Chado", Vec3(-1.8f, 0f, 2.5f), 3.8f, LocationMode.STATION_PLATFORM))
            else -> emptyList()
        }
        ChapterId.CH5_VARANASI -> when (stage) {
            0 -> listOf(InteractTarget("exit_train_ch5", "Platform Par Utro", Vec3(-0.3f, 0f, 5.8f), 3.4f, LocationMode.TRAIN_COACH))
            2 -> listOf(InteractTarget("board_train_ch5", "Train Mein Bhaago", Vec3(-1.8f, 0f, 2.5f), 3.8f, LocationMode.STATION_PLATFORM))
            else -> emptyList()
        }
        ChapterId.CH7_PATNA_TWIST -> when (stage) {
            0 -> listOf(InteractTarget("exit_train_ch7_check", "Platform Check Karo", Vec3(-0.3f, 0f, 5.8f), 3.4f, LocationMode.TRAIN_COACH))
            1 -> listOf(InteractTarget("board_train_ch7_search", "Coach S-3 Check Karo", Vec3(-1.8f, 0f, 2.5f), 3.6f, LocationMode.STATION_PLATFORM))
            2 -> listOf(InteractTarget("inspect_newspaper_ch7", "Newspaper Uthao", Vec3(0.4f, 0f, -1.6f), 4.0f, LocationMode.TRAIN_COACH))
            5 -> listOf(InteractTarget("escape_coach_ch7", "BAHAR BHAAGO!", Vec3(-0.3f, 0f, 5.8f), 4.2f, LocationMode.TRAIN_COACH))
            else -> emptyList()
        }
        else -> emptyList()
    }

    private fun pushUi() {
        onUiUpdated?.invoke(uiState)
    }

    // Distance helper exposed cleanly for HUD
    fun distanceToObjective(): Int {
        val t = currentObjectiveTarget ?: return 0
        return abs(Vec3(playerX, 0f, playerZ).distanceXZ(t)).toInt()
    }
}
