package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.HeldProp
import com.example.game.model.LocationMode
import com.example.game.model.MarkerProjection
import com.example.game.model.StationId
import com.example.game.model.Vec3
import com.example.game.story.StoryDirector
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GameRenderer(
    private val director: StoryDirector,
) : GLSurfaceView.Renderer {

    private lateinit var shader: ShaderProgram
    private lateinit var box: Mesh
    private lateinit var quad: Mesh
    private lateinit var plane: Mesh
    private lateinit var cylinder: Mesh
    private lateinit var sphere: Mesh
    private lateinit var textures: ProceduralTextures
    private lateinit var characters: CharacterRenderer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportW = 1280
    private var viewportH = 720
    private var lastFrameNs = 0L
    private var elapsedTime = 0f

    // Rain particle positions (relative to camera)
    private val rainDrops = Array(90) {
        val r = Random(it + 55)
        floatArrayOf(r.nextFloat() * 14f - 7f, r.nextFloat() * 7f, r.nextFloat() * 14f - 7f, 4.5f + r.nextFloat() * 3.5f)
    }

    // Platform background pedestrian descriptors (for crowded New Delhi & sparse Kanpur)
    private data class Walker(val x: Float, val zStart: Float, val speed: Float, val dir: Float, val type: CharacterArchetype)
    private val walkers = listOf(
        Walker(-2.8f, -12f, 1.3f, 1f, CharacterArchetype.PASSENGER_BLUE),
        Walker(-3.6f, 8f, 1.1f, -1f, CharacterArchetype.PORTER),
        Walker(-4.4f, -4f, 0.9f, 1f, CharacterArchetype.PASSENGER_RED),
        Walker(-2.6f, 14f, 1.4f, -1f, CharacterArchetype.TEA_VENDOR),
        Walker(-4.9f, 6f, 0.8f, -1f, CharacterArchetype.PASSENGER_BLUE),
        Walker(-3.1f, -16f, 1.2f, 1f, CharacterArchetype.PORTER),
        Walker(-4.0f, 11f, 0.7f, -1f, CharacterArchetype.PASSENGER_RED),
        Walker(-5.2f, -9f, 1.0f, 1f, CharacterArchetype.PASSENGER_BLUE),
        Walker(-2.4f, -2f, 0.6f, 1f, CharacterArchetype.PASSENGER_RED),
        Walker(-4.6f, 15f, 1.1f, -1f, CharacterArchetype.PORTER),
        Walker(-3.3f, 3f, 1.25f, 1f, CharacterArchetype.PASSENGER_BLUE),
    )

    // Reusable color arrays to avoid GC churn per frame
    private val cWhite = floatArrayOf(1f, 1f, 1f, 1f)
    private val cSteelDark = floatArrayOf(0.18f, 0.21f, 0.25f, 1f)
    private val cSteelMid = floatArrayOf(0.38f, 0.42f, 0.46f, 1f)
    private val cRustIron = floatArrayOf(0.32f, 0.22f, 0.18f, 1f)
    private val cCoachRoof = floatArrayOf(0.76f, 0.76f, 0.72f, 1f)
    private val cWood = floatArrayOf(0.86f, 0.78f, 0.66f, 1f)
    private val cBulbWarm = floatArrayOf(1.0f, 0.90f, 0.65f, 1f)
    private val cBulbCold = floatArrayOf(0.78f, 0.96f, 0.96f, 1f)
    private val cBulbRed = floatArrayOf(0.95f, 0.22f, 0.18f, 1f)
    private val cBag = floatArrayOf(0.88f, 0.62f, 0.18f, 1f)
    private val cJacket = floatArrayOf(0.14f, 0.22f, 0.34f, 1f)
    private val cSkinSooraj = floatArrayOf(0.72f, 0.54f, 0.38f, 1f)
    private val cKulhad = floatArrayOf(0.68f, 0.38f, 0.22f, 1f)
    private val cRain = floatArrayOf(0.72f, 0.80f, 0.90f, 0.48f)

    @Volatile var markerCallback: ((MarkerProjection?) -> Unit)? = null
    private var markerTick = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0.03f, 0.04f, 0.06f, 1f)

        shader = ShaderProgram()
        box = MeshFactory.createBox()
        quad = MeshFactory.createQuad()
        plane = MeshFactory.createPlane()
        cylinder = MeshFactory.createCylinder(12)
        sphere = MeshFactory.createSphere(8, 12)
        textures = ProceduralTextures().apply { initAll() }
        characters = CharacterRenderer(box, cylinder, sphere, quad, textures)
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val fov = 62f
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.1f, 95f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0f).coerceIn(0f, 0.05f)
        lastFrameNs = now
        elapsedTime += dt

        // Advance simulation + story state
        director.update(dt)

        val state = director.uiState
        val station = state.station
        val horror = state.horrorIntensity
        val day = director.dayFactor

        // Dynamic atmospheric sky/fog palette per station & time-of-day
        val fogR: Float; val fogG: Float; val fogB: Float; val fogDensity: Float
        val ambR: Float; val ambG: Float; val ambB: Float
        val keyR: Float; val keyG: Float; val keyB: Float

        when {
            day > 0.5f -> {
                // Bright warm New Delhi afternoon
                val d = ((day - 0.5f) * 2f).coerceIn(0f, 1f)
                fogR = lerp(0.56f, 0.72f, d); fogG = lerp(0.38f, 0.78f, d); fogB = lerp(0.32f, 0.86f, d)
                fogDensity = lerp(0.028f, 0.014f, d)
                ambR = lerp(0.45f, 0.62f, d); ambG = lerp(0.36f, 0.60f, d); ambB = lerp(0.34f, 0.58f, d)
                keyR = lerp(0.95f, 1.0f, d); keyG = lerp(0.62f, 0.94f, d); keyB = lerp(0.42f, 0.82f, d)
            }
            station == StationId.KANPUR -> {
                // Subtle warm-cool Indian railway night
                fogR = 0.06f; fogG = 0.08f; fogB = 0.13f; fogDensity = 0.036f
                ambR = 0.24f; ambG = 0.26f; ambB = 0.34f
                keyR = 0.36f; keyG = 0.38f; keyB = 0.46f
            }
            station == StationId.PRAYAGRAJ -> {
                // Eerie greenish midnight fog
                fogR = 0.05f; fogG = 0.09f; fogB = 0.10f; fogDensity = 0.056f
                ambR = 0.16f; ambG = 0.22f; ambB = 0.23f
                keyR = 0.22f; keyG = 0.34f; keyB = 0.34f
            }
            station == StationId.VARANASI -> {
                // Heavy haunting blue-grey mist & rain
                fogR = 0.04f; fogG = 0.06f; fogB = 0.09f; fogDensity = 0.072f
                ambR = 0.12f; ambG = 0.16f; ambB = 0.22f
                keyR = 0.18f; keyG = 0.24f; keyB = 0.32f
            }
            else -> {
                // Patna 2:17 AM pitch-dark void with sickly crimson-slate rim
                fogR = 0.03f; fogG = 0.03f; fogB = 0.04f; fogDensity = 0.082f
                ambR = 0.11f; ambG = 0.09f; ambB = 0.12f
                keyR = 0.16f; keyG = 0.12f; keyB = 0.14f
            }
        }

        GLES20.glClearColor(fogR, fogG, fogB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Subtle dynamic tube-light flicker driven by horror intensity
        val flickerRoll = sin(elapsedTime * 31f) * sin(elapsedTime * 17f + 1.3f)
        val flickerMul = if (director.lightFlicker > 0.05f && flickerRoll > (1f - director.lightFlicker * 0.9f)) {
            0.22f
        } else {
            1f - director.lightFlicker * 0.12f * (sin(elapsedTime * 9f) * 0.5f + 0.5f)
        }

        // Camera setup with subtle headbob & horror shake
        val shake = director.camShake
        val shakeX = if (shake > 0.01f) sin(elapsedTime * 47f) * shake * 0.07f else 0f
        val shakeY = if (shake > 0.01f) cos(elapsedTime * 53f) * shake * 0.06f else 0f
        val bobY = if (director.cameraHeightOverride == null) sin(director.headBobPhase) * 0.04f else 0f
        val baseEyeY = director.cameraHeightOverride ?: if (state.isSitting) 1.24f else 1.56f
        val camX = director.playerX + shakeX
        val camY = baseEyeY + bobY + shakeY
        val camZ = director.playerZ

        val yawRad = Math.toRadians(director.yawDeg.toDouble())
        val pitchRad = Math.toRadians(director.pitchDeg.toDouble())
        val lookX = camX + (sin(yawRad) * cos(pitchRad)).toFloat()
        val lookY = camY - sin(pitchRad).toFloat()
        val lookZ = camZ - (cos(yawRad) * cos(pitchRad)).toFloat()

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        shader.use()
        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform3f(shader.uFogColor, fogR, fogG, fogB)
        GLES20.glUniform1f(shader.uFogDensity, fogDensity)
        GLES20.glUniform3f(shader.uLightDir, 0.35f, 0.88f, 0.30f)
        GLES20.glUniform3f(shader.uLightColor, keyR, keyG, keyB)
        GLES20.glUniform3f(shader.uAmbientColor, ambR, ambG, ambB)
        GLES20.glUniform1f(shader.uDesaturate, horror * 0.42f)
        GLES20.glUniform1f(shader.uRedShift, if (state.redTintAlpha > 0.1f) state.redTintAlpha * 0.6f else 0f)

        // Setup 3 dynamic scene point lights
        if (state.location == LocationMode.TRAIN_COACH) {
            val lCol = if (director.coachEmpty) {
                floatArrayOf(1.1f * flickerMul, 0.25f * flickerMul, 0.22f * flickerMul)
            } else if (day > 0.35f) {
                floatArrayOf(1.25f, 1.1f, 0.82f)
            } else {
                floatArrayOf(0.88f * flickerMul, 0.96f * flickerMul, 0.92f * flickerMul)
            }
            setPointLight(0, 0f, 2.35f, -1.6f, lCol[0], lCol[1], lCol[2])
            setPointLight(1, 0f, 2.35f, 2.6f, lCol[0] * 0.9f, lCol[1] * 0.9f, lCol[2] * 0.9f)
            setPointLight(2, 0f, 2.0f, -4.5f, 0.45f * flickerMul, 0.50f * flickerMul, 0.55f * flickerMul)
            drawCoachInterior(station, day, flickerMul)
        } else {
            val warmLamp = if (station == StationId.NEW_DELHI || station == StationId.KANPUR) {
                floatArrayOf(1.35f, 1.05f, 0.62f)
            } else {
                floatArrayOf(0.75f * flickerMul, 1.05f * flickerMul, 0.98f * flickerMul)
            }
            setPointLight(0, -3.5f, 4.1f, 2.0f, warmLamp[0], warmLamp[1], warmLamp[2])
            setPointLight(1, -5.8f, 3.0f, -2.5f, 1.45f * flickerMul, 1.02f * flickerMul, 0.55f * flickerMul)
            setPointLight(2, -3.5f, 4.1f, -11.5f, warmLamp[0] * 0.9f, warmLamp[1] * 0.9f, warmLamp[2] * 0.9f)
            drawStationPlatform(station, day, flickerMul)
        }

        // First-person rain streaks on Varanasi & Patna platforms
        if (state.location == LocationMode.STATION_PLATFORM && (station == StationId.VARANASI || station == StationId.PATNA)) {
            drawRain(camX, camY, camZ, dt)
        }

        // Draw first-person Sooraj hands & held prop cleanly in view-space
        if (state.heldProp != HeldProp.NONE && director.cameraHeightOverride == null) {
            drawFirstPersonHand(state.heldProp, horror)
        }

        // Project objective marker onto 2D screen space periodically
        markerTick++
        if (markerTick % 3 == 0) {
            val targetPair = director.getCurrentTargetWorldPos()
            if (targetPair != null) {
                val (tp, label) = targetPair
                val worldVec = floatArrayOf(tp.x, tp.y, tp.z, 1f)
                val clip = FloatArray(4)
                Matrix.multiplyMV(clip, 0, vpMatrix, 0, worldVec, 0)
                val inFront = clip[3] > 0.1f
                if (inFront) {
                    val ndcX = clip[0] / clip[3]
                    val ndcY = clip[1] / clip[3]
                    val sx = (ndcX * 0.5f + 0.5f).coerceIn(0.08f, 0.92f)
                    val sy = (0.5f - ndcY * 0.5f).coerceIn(0.14f, 0.80f)
                    val dist = Vec3(director.playerX, 0f, director.playerZ).distanceXZ(tp).toInt()
                    markerCallback?.invoke(MarkerProjection(sx, sy, true, true, dist, label))
                } else {
                    markerCallback?.invoke(MarkerProjection(0.5f, 0.18f, false, false, director.distanceToObjective(), label))
                }
            } else {
                markerCallback?.invoke(null)
            }
        }
    }

    private fun drawCoachInterior(station: StationId, day: Float, flickerMul: Float) {
        val len = 13.0f
        val halfW = 1.48f
        val h = 2.65f

        // Floor
        drawScaled(plane, 0f, 0f, 1.0f, 3.0f, 1f, len, textures.coachFloor, cWhite, 0f, 2f, 6f)
        // Ceiling
        drawScaled(box, 0f, h, 1.0f, 3.0f, 0.12f, len, textures.coachInteriorWall, cCoachRoof, 0f, 2f, 6f)

        // Side walls
        drawScaled(box, -halfW, h / 2f, 1.0f, 0.10f, h, len, textures.coachInteriorWall, cWhite, 0f, 4f, 1f)
        drawScaled(box, halfW, h / 2f, 1.0f, 0.10f, h, len, textures.coachInteriorWall, cWhite, 0f, 4f, 1f)

        // End walls with compartment sliding door
        drawScaled(box, 0f, h / 2f, -5.2f, 3.0f, h, 0.12f, textures.coachInteriorWall, cWhite, 0f, 2f, 1f)
        drawScaled(box, -0.95f, h / 2f, 6.6f, 1.1f, h, 0.12f, textures.coachInteriorWall, cWhite)
        drawScaled(box, 0.95f, h / 2f, 6.6f, 1.1f, h, 0.12f, textures.coachInteriorWall, cWhite)
        drawScaled(box, 0f, 2.35f, 6.6f, 1.0f, 0.65f, 0.12f, textures.coachInteriorWall, cWhite)
        // Exit steel door
        drawScaled(box, 0f, 1.02f, 6.65f, 0.88f, 2.02f, 0.06f, textures.white, cSteelMid)
        drawScaled(box, 0f, 1.38f, 6.62f, 0.42f, 0.52f, 0.08f, textures.windowGlass, cWhite, if (day > 0.4f) 0.55f else 0.12f)

        // Barred Indian railway windows along left & right walls with scrolling outside view
        val outsideGlow = if (day > 0.4f) {
            floatArrayOf(0.86f, 0.90f, 0.96f, 1f)
        } else if (director.trainMoving) {
            val passLamp = if ((elapsedTime * 1.4f) % 1.0f < 0.08f) 0.85f else 0.08f
            floatArrayOf(0.25f + passLamp * 0.7f, 0.28f + passLamp * 0.55f, 0.34f + passLamp * 0.2f, 1f)
        } else {
            floatArrayOf(0.14f, 0.22f, 0.26f, 1f)
        }
        val winEmissive = if (day > 0.4f) 0.95f else 0.45f
        for (wz in listOf(-3.4f, -1.6f, 0.2f, 2.0f, 3.8f)) {
            drawScaled(quad, -halfW + 0.06f, 1.42f, wz, 1.05f, 0.82f, 1f, textures.windowGlass, outsideGlow, winEmissive, rotY = 90f)
            drawScaled(quad, halfW - 0.06f, 1.42f, wz, 1.05f, 0.82f, 1f, textures.windowGlass, outsideGlow, winEmissive, rotY = -90f)
        }

        // Authentic Sleeper/3AC blue berth bays & side tables
        for (bz in listOf(-3.4f, -1.6f, 0.2f, 2.6f, 4.4f)) {
            // Left lower & upper berths
            drawScaled(box, -0.96f, 0.46f, bz, 0.86f, 0.14f, 0.62f, textures.berthBlue, cWhite)
            drawScaled(box, -0.96f, 0.86f, bz - 0.28f, 0.86f, 0.62f, 0.08f, textures.berthBlue, cWhite)
            drawScaled(box, -0.96f, 1.98f, bz, 0.86f, 0.10f, 0.62f, textures.berthBlue, cWhite)
            // Right lower & upper berths (Uncle & Aunty sit on right bay at z = -1.6f)
            drawScaled(box, 0.94f, 0.46f, bz, 0.88f, 0.14f, 0.62f, textures.berthBlue, cWhite)
            drawScaled(box, 0.94f, 0.86f, bz - 0.28f, 0.88f, 0.62f, 0.08f, textures.berthBlue, cWhite)
            drawScaled(box, 0.94f, 1.98f, bz, 0.88f, 0.10f, 0.62f, textures.berthBlue, cWhite)
            // Overhead metallic luggage rack & suitcases
            drawScaled(box, -1.05f, 2.10f, bz + 0.2f, 0.62f, 0.04f, 0.90f, textures.white, cSteelMid)
            drawScaled(box, 1.05f, 2.10f, bz + 0.2f, 0.62f, 0.04f, 0.90f, textures.white, cSteelMid)
            if (!director.coachEmpty && bz < 3f) {
                drawScaled(box, -1.02f, 2.25f, bz, 0.42f, 0.26f, 0.34f, textures.white, cRustIron)
                drawScaled(box, 1.02f, 2.26f, bz + 0.1f, 0.46f, 0.24f, 0.36f, textures.white, cSteelDark)
            }
        }

        // Foldable wood laminate snack tables
        drawScaled(box, -1.16f, 0.78f, -0.7f, 0.56f, 0.05f, 0.48f, textures.woodPanel, cWood)
        drawScaled(box, 1.16f, 0.78f, -0.7f, 0.56f, 0.05f, 0.48f, textures.woodPanel, cWood)

        // Rotating Indian Railways ceiling fans
        val fanRot = elapsedTime * 420f
        for (fz in listOf(-2.4f, 0.8f, 4.0f)) {
            drawScaled(cylinder, 0f, h - 0.18f, fz, 0.08f, 0.32f, 0.08f, textures.white, cSteelDark)
            drawScaled(cylinder, 0f, h - 0.34f, fz, 0.20f, 0.08f, 0.20f, textures.white, cSteelMid)
            for (b in 0..2) {
                drawScaled(box, 0f, h - 0.34f, fz, 0.92f, 0.02f, 0.12f, textures.white, cCoachRoof, rotY = fanRot + b * 120f)
            }
        }

        // Overhead glowing fluorescent tubes / emergency red bulb
        val bulbColor = when {
            director.coachEmpty -> cBulbRed
            day > 0.35f -> cBulbWarm
            else -> cBulbCold
        }
        val bulbEm = (0.35f + 0.65f * flickerMul)
        for (lz in listOf(-2.0f, 1.8f, 4.8f)) {
            drawScaled(box, 0f, h - 0.08f, lz, 0.90f, 0.06f, 0.12f, textures.white, bulbColor, bulbEm)
        }

        // Old yellowed newspaper clipping glowing faintly on Uncle & Aunty's abandoned seat (Chapter 7!)
        if (director.newspaperOnSeat) {
            val pulse = 0.55f + 0.35f * sin(elapsedTime * 3.5f)
            drawScaled(box, 0.88f, 0.54f, -1.6f, 0.42f, 0.015f, 0.30f, textures.newspaperTex, cWhite, emissive = pulse, rotY = -14f)
        }

        // Uncle & Aunty (consistent throughout the entire journey!)
        if (director.uncleAuntyVisible) {
            val ghost = director.ghostModeActive
            val creepy = director.uiState.horrorIntensity > 0.65f
            if (director.uncleAuntyStandingInAisle) {
                val gx = director.uncleAuntyGhostPos.x
                val gz = director.uncleAuntyGhostPos.z
                characters.drawCharacter(
                    drawFn = ::drawEntityPart,
                    archetype = CharacterArchetype.UNCLE,
                    x = gx - 0.28f, y = 0f, z = gz,
                    yawDeg = 0f, seated = false, ghostMode = ghost, creepySmile = creepy,
                    time = elapsedTime, talking = director.activeTalkingNpc == "UNCLE",
                    faceCameraX = director.playerX, faceCameraZ = director.playerZ,
                )
                characters.drawCharacter(
                    drawFn = ::drawEntityPart,
                    archetype = CharacterArchetype.AUNTY,
                    x = gx + 0.28f, y = 0f, z = gz + 0.15f,
                    yawDeg = 0f, seated = false, ghostMode = ghost, creepySmile = creepy,
                    time = elapsedTime, talking = director.activeTalkingNpc == "AUNTY",
                    faceCameraX = director.playerX, faceCameraZ = director.playerZ,
                )
            } else {
                characters.drawCharacter(
                    drawFn = ::drawEntityPart,
                    archetype = CharacterArchetype.UNCLE,
                    x = 0.72f, y = 0f, z = -1.6f,
                    yawDeg = -18f, seated = director.uncleAuntySeated, ghostMode = ghost, creepySmile = creepy,
                    time = elapsedTime, talking = director.activeTalkingNpc == "UNCLE",
                )
                characters.drawCharacter(
                    drawFn = ::drawEntityPart,
                    archetype = CharacterArchetype.AUNTY,
                    x = 1.08f, y = 0f, z = -1.45f,
                    yawDeg = -28f, seated = director.uncleAuntySeated, ghostMode = ghost, creepySmile = creepy,
                    time = elapsedTime, talking = director.activeTalkingNpc == "AUNTY",
                )
            }
        }

        // Other co-passengers in crowded Chapter 1–6 coach (vanish completely in Chapter 7!)
        if (!director.coachEmpty) {
            characters.drawCharacter(::drawEntityPart, CharacterArchetype.PASSENGER_BLUE, -0.82f, 0f, -1.6f, 20f, seated = true, time = elapsedTime)
            characters.drawCharacter(::drawEntityPart, CharacterArchetype.PASSENGER_RED, -0.82f, 0f, -3.4f, 15f, seated = true, time = elapsedTime)
            characters.drawCharacter(::drawEntityPart, CharacterArchetype.PASSENGER_BLUE, 0.85f, 0f, -3.4f, -15f, seated = true, time = elapsedTime)
            if (director.crowdDensity >= 6) {
                characters.drawCharacter(::drawEntityPart, CharacterArchetype.PASSENGER_RED, 0.85f, 0f, 2.6f, -170f, seated = true, time = elapsedTime)
                characters.drawCharacter(::drawEntityPart, CharacterArchetype.PASSENGER_BLUE, -0.82f, 0f, 2.6f, 170f, seated = true, time = elapsedTime)
            }
        }

        // Tea Vendor walking down aisle in Chapter 1
        if (director.teaVendorInCoach) {
            characters.drawCharacter(
                ::drawEntityPart,
                CharacterArchetype.TEA_VENDOR,
                director.teaVendorX, 0f, director.teaVendorZ,
                yawDeg = 180f, seated = false,
                walkPhase = elapsedTime * 4f,
                time = elapsedTime,
                talking = director.activeTalkingNpc == "VENDOR",
            )
        }
    }

    private fun drawStationPlatform(station: StationId, day: Float, flickerMul: Float) {
        val isWet = station == StationId.KANPUR || station == StationId.PRAYAGRAJ || station == StationId.VARANASI || station == StationId.PATNA
        val floorTex = if (isWet) textures.platformConcreteWet else textures.platformConcrete

        // Wide Indian Railway concrete platform
        drawScaled(plane, -4.6f, 0f, 0f, 9.2f, 1f, 44f, floorTex, cWhite, 0f, 4f, 16f)
        // Iconic yellow platform edge tactile safety line
        drawScaled(box, -0.35f, 0.015f, 0f, 0.24f, 0.03f, 44f, textures.white, floatArrayOf(0.88f, 0.72f, 0.14f, 1f))

        // Railway track bed, wooden sleepers & steel rails beside platform
        drawScaled(plane, 2.5f, -0.92f, 0f, 6.2f, 1f, 48f, textures.railBallast, cWhite, 0f, 3f, 20f)
        drawScaled(box, 1.45f, -0.84f, 0f, 0.12f, 0.12f, 48f, textures.white, cSteelMid)
        drawScaled(box, 2.95f, -0.84f, 0f, 0.12f, 0.12f, 48f, textures.white, cSteelMid)
        for (sz in -20..20 step 2) {
            drawScaled(box, 2.2f, -0.88f, sz.toFloat(), 2.3f, 0.08f, 0.24f, textures.woodPanel, cRustIron)
        }

        // Authentic parked Indian Railways blue passenger train (multiple coaches)
        for (cz in listOf(-13.5f, 0f, 13.5f)) {
            drawScaled(box, 2.2f, 1.55f, cz, 3.05f, 2.85f, 12.8f, textures.coachExterior, cWhite, emissive = if (day < 0.2f && !director.coachEmpty) 0.14f else 0f)
            drawScaled(box, 2.2f, 3.04f, cz, 3.08f, 0.22f, 12.8f, textures.corrugatedRoof, cSteelDark)
            // Coach bogie wheels
            for (wz in listOf(-4.2f, -2.8f, 2.8f, 4.2f)) {
                drawScaled(cylinder, 0.85f, -0.45f, cz + wz, 0.82f, 0.16f, 0.82f, textures.white, cSteelDark, rotZ = 90f)
            }
        }
        // Bright S-3 boarding coach sign beside open entry doorway
        drawScaled(quad, 0.65f, 2.15f, 2.5f, 1.0f, 0.50f, 1f, textures.coachS3Board, cWhite, emissive = 0.25f, rotY = -90f)
        // Open dark entry vestibule glow on Coach S-3
        drawScaled(box, 0.68f, 1.15f, 2.5f, 0.08f, 2.1f, 0.92f, textures.white, floatArrayOf(0.08f, 0.06f, 0.05f, 1f))
        if (!director.coachEmpty) {
            drawScaled(box, 0.64f, 1.95f, 2.5f, 0.06f, 0.12f, 0.56f, textures.white, cBulbWarm, emissive = 0.85f * flickerMul)
        }

        // Back station building wall with classic Indian Railway ochre/maroon dado
        drawScaled(box, -9.2f, 2.4f, 0f, 0.45f, 4.8f, 44f, textures.stationWall, cWhite, 0f, 10f, 1f)

        // Overhead corrugated steel platform shed roof & riveted support pillars
        drawScaled(box, -4.6f, 4.65f, 0f, 9.8f, 0.18f, 42f, textures.corrugatedRoof, cWhite, 0f, 4f, 14f)
        for (pz in listOf(-15f, -8f, -1f, 6f, 13f)) {
            drawScaled(cylinder, -2.4f, 2.3f, pz, 0.26f, 4.6f, 0.26f, textures.white, cSteelDark)
            drawScaled(cylinder, -7.2f, 2.3f, pz, 0.26f, 4.6f, 0.26f, textures.white, cSteelDark)
            // Hanging tube lights under shed
            val tubeCol = if (station == StationId.NEW_DELHI || station == StationId.KANPUR) cBulbWarm else cBulbCold
            drawScaled(box, -3.4f, 4.45f, pz, 1.4f, 0.07f, 0.12f, textures.white, tubeCol, emissive = 0.85f * flickerMul)
        }

        // Iconic Yellow Indian Railways Station Nameboard (Hindi + English!)
        val boardTex = textures.getStationBoard(station)
        for (bz in listOf(-10.5f, 4.5f)) {
            drawScaled(cylinder, -4.8f, 1.45f, bz - 1.35f, 0.12f, 2.9f, 0.12f, textures.white, cSteelDark)
            drawScaled(cylinder, -4.8f, 1.45f, bz + 1.35f, 0.12f, 2.9f, 0.12f, textures.white, cSteelDark)
            drawScaled(box, -4.8f, 2.65f, bz, 0.12f, 1.12f, 2.95f, textures.white, cSteelDark)
            drawScaled(quad, -4.72f, 2.65f, bz, 2.86f, 1.04f, 1f, boardTex, cWhite, emissive = if (day > 0.4f) 0.15f else 0.55f * flickerMul, rotY = 90f)
        }

        // Metal platform benches
        for (benz in listOf(-6.2f, 8.5f)) {
            drawScaled(box, -7.6f, 0.48f, benz, 0.56f, 0.08f, 2.0f, textures.white, cSteelMid)
            drawScaled(box, -7.85f, 0.82f, benz, 0.08f, 0.62f, 2.0f, textures.white, cSteelMid)
        }

        // Distant Varanasi temple shikhara skyline silhouette for station authenticity!
        if (station == StationId.VARANASI) {
            drawScaled(cylinder, 16f, 6.0f, -18f, 3.8f, 12f, 3.8f, textures.white, floatArrayOf(0.06f, 0.07f, 0.10f, 1f))
            drawScaled(sphere, 16f, 12.2f, -18f, 3.2f, 4.2f, 3.2f, textures.white, floatArrayOf(0.06f, 0.07f, 0.10f, 1f))
            drawScaled(cylinder, 18f, 4.5f, -12f, 2.8f, 9f, 2.8f, textures.white, floatArrayOf(0.06f, 0.07f, 0.10f, 1f))
        }

        // === CANTEEN / SNACK STALL (physically VANISHES in Chapter 4 Prayagraj!) ===
        if (director.canteenVisible && station != StationId.PATNA && station != StationId.VARANASI) {
            val isTea = station == StationId.NEW_DELHI
            val signTex = if (isTea) textures.teaStallSign else textures.canteenSign
            val sx = -7.2f; val sz = -2.5f
            drawScaled(box, sx, 1.45f, sz, 2.2f, 2.9f, 3.4f, textures.stationWall, floatArrayOf(0.75f, 0.70f, 0.62f, 1f))
            drawScaled(box, sx + 1.15f, 0.92f, sz, 0.65f, 0.10f, 3.3f, textures.woodPanel, cWood)
            drawScaled(quad, sx + 1.12f, 1.85f, sz, 2.8f, 1.2f, 1f, textures.snackRack, cWhite, emissive = 0.25f * flickerMul, rotY = 90f)
            drawScaled(quad, sx + 1.16f, 2.65f, sz, 3.2f, 0.85f, 1f, signTex, cWhite, emissive = 0.65f * flickerMul, rotY = 90f)

            // Shopkeeper / Vendor behind counter
            characters.drawCharacter(
                ::drawEntityPart,
                if (isTea) CharacterArchetype.TEA_VENDOR else CharacterArchetype.SHOPKEEPER,
                sx + 0.62f, 0f, sz,
                yawDeg = 90f, seated = false,
                creepySmile = director.shopkeeperCreepy,
                time = elapsedTime,
                talking = director.activeTalkingNpc == "SHOP",
            )
        }

        // === CHAPTER 5 VARANASI: Vanishing familiar silhouette at far end of platform ===
        if (director.familiarPassengerVisible && station == StationId.VARANASI) {
            characters.drawCharacter(
                ::drawEntityPart,
                CharacterArchetype.FAMILIAR_SHADOW,
                -3.5f, 0f, -11.5f,
                yawDeg = 180f, seated = false, ghostMode = true,
                time = elapsedTime,
            )
        }

        // === STATION CROWD (New Delhi busy, Kanpur sparse, Prayagraj/Varanasi/Patna silent!) ===
        if (!director.allPassengersInCircle && director.crowdDensity > 0) {
            val count = director.crowdDensity.coerceAtMost(walkers.size)
            for (i in 0 until count) {
                val w = walkers[i]
                val z = ((w.zStart + elapsedTime * w.speed * w.dir + 18f) % 36f) - 18f
                characters.drawCharacter(
                    ::drawEntityPart,
                    w.type,
                    w.x, 0f, z,
                    yawDeg = if (w.dir > 0) 0f else 180f,
                    walkPhase = elapsedTime * 4.5f + i,
                    time = elapsedTime,
                )
            }
        }

        // === CHAPTER 7 PATNA CLIMAX: ALL PASSENGERS SURROUNDING SOORAJ IN A 360° CIRCLE ===
        if (director.allPassengersInCircle) {
            val centerX = director.playerX
            val centerZ = director.playerZ
            val radius = lerp(3.4f, 1.35f, director.circleCloseFactor)
            val ringCast = listOf(
                CharacterArchetype.UNCLE,
                CharacterArchetype.AUNTY,
                CharacterArchetype.TEA_VENDOR,
                CharacterArchetype.SHOPKEEPER,
                CharacterArchetype.PASSENGER_BLUE,
                CharacterArchetype.PASSENGER_RED,
                CharacterArchetype.PORTER,
                CharacterArchetype.PASSENGER_BLUE,
            )
            for (i in ringCast.indices) {
                val angle = (2.0 * PI * i / ringCast.size) + PI // Uncle & Aunty right in front of camera!
                val px = centerX + sin(angle).toFloat() * radius
                val pz = centerZ + cos(angle).toFloat() * radius
                characters.drawCharacter(
                    ::drawEntityPart,
                    ringCast[i],
                    px, 0f, pz,
                    yawDeg = 0f, seated = false,
                    ghostMode = true,
                    time = elapsedTime,
                    faceCameraX = centerX,
                    faceCameraZ = centerZ,
                )
            }
        }
    }

    private fun drawRain(camX: Float, camY: Float, camZ: Float, dt: Float) {
        for (d in rainDrops) {
            d[1] -= d[3] * dt * 2.2f
            if (d[1] < -0.5f) {
                d[1] = 6.2f
            }
            drawScaled(
                box,
                camX + d[0], d[1], camZ + d[2],
                0.015f, 0.48f, 0.015f,
                textures.white, cRain, emissive = 0.6f,
            )
        }
    }

    private fun drawFirstPersonHand(prop: HeldProp, horror: Float) {
        // Compute camera-local right/forward basis so held props sit naturally in lower-right hand!
        val yawRad = Math.toRadians(director.yawDeg.toDouble())
        val fwdX = sin(yawRad).toFloat()
        val fwdZ = -cos(yawRad).toFloat()
        val rightX = cos(yawRad).toFloat()
        val rightZ = sin(yawRad).toFloat()

        val tremor = if (horror > 0.4f) sin(elapsedTime * 28f) * horror * 0.012f else 0f
        val baseY = (director.cameraHeightOverride ?: if (director.uiState.isSitting) 1.24f else 1.56f) - 0.28f + sin(director.headBobPhase) * 0.015f
        val handX = director.playerX + fwdX * 0.56f + rightX * 0.24f + tremor
        val handZ = director.playerZ + fwdZ * 0.56f + rightZ * 0.24f
        val handYaw = -director.yawDeg

        // Sooraj's consistent dark denim sleeve + hand
        drawScaled(cylinder, handX + rightX * 0.08f - fwdX * 0.12f, baseY - 0.06f, handZ + rightZ * 0.08f - fwdZ * 0.12f, 0.09f, 0.28f, 0.09f, textures.white, cJacket, rotY = handYaw, rotX = 68f)
        drawScaled(sphere, handX, baseY, handZ, 0.08f, 0.08f, 0.08f, textures.white, cSkinSooraj)

        when (prop) {
            HeldProp.TEA_CUP -> {
                drawScaled(cylinder, handX, baseY + 0.06f, handZ, 0.08f, 0.10f, 0.08f, textures.white, cKulhad)
            }
            HeldProp.PHONE -> {
                drawScaled(box, handX, baseY + 0.07f, handZ, 0.11f, 0.20f, 0.016f, textures.phoneScreen, cWhite, emissive = 0.9f, rotY = handYaw)
            }
            HeldProp.SNACK_BAG_FULL -> {
                drawScaled(box, handX, baseY + 0.02f, handZ, 0.18f, 0.22f, 0.11f, textures.white, cBag, rotY = handYaw)
            }
            HeldProp.SNACK_BAG_EMPTY -> {
                drawScaled(box, handX, baseY + 0.02f, handZ, 0.16f, 0.12f, 0.04f, textures.white, floatArrayOf(0.55f, 0.42f, 0.24f, 1f), rotY = handYaw)
            }
            HeldProp.NEWSPAPER -> {
                drawScaled(box, handX, baseY + 0.05f, handZ, 0.24f, 0.18f, 0.012f, textures.newspaperTex, cWhite, emissive = 0.4f, rotY = handYaw)
            }
            HeldProp.NONE -> Unit
        }
    }

    private fun setPointLight(index: Int, x: Float, y: Float, z: Float, r: Float, g: Float, b: Float) {
        when (index) {
            0 -> {
                GLES20.glUniform3f(shader.uPointPos0, x, y, z)
                GLES20.glUniform3f(shader.uPointColor0, r, g, b)
            }
            1 -> {
                GLES20.glUniform3f(shader.uPointPos1, x, y, z)
                GLES20.glUniform3f(shader.uPointColor1, r, g, b)
            }
            2 -> {
                GLES20.glUniform3f(shader.uPointPos2, x, y, z)
                GLES20.glUniform3f(shader.uPointColor2, r, g, b)
            }
        }
    }

    private fun drawScaled(
        mesh: Mesh,
        x: Float, y: Float, z: Float,
        sx: Float, sy: Float, sz: Float,
        tex: Int,
        color: FloatArray,
        emissive: Float = 0f,
        uvX: Float = 1f,
        uvY: Float = 1f,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
        if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
        if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawEntityPart(mesh, modelMatrix, tex, color, emissive, uvX, uvY)
    }

    private fun drawEntityPart(
        mesh: Mesh,
        model: FloatArray,
        tex: Int,
        color: FloatArray,
        emissive: Float,
        uvX: Float,
        uvY: Float,
    ) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModel, 1, false, model, 0)
        GLES20.glUniform4fv(shader.uColorTint, 1, color, 0)
        GLES20.glUniform1f(shader.uEmissive, emissive)
        GLES20.glUniform2f(shader.uUvScale, uvX, uvY)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glUniform1i(shader.uTexture, 0)

        mesh.draw(shader)
    }

    private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
}
