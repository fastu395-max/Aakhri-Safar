package com.example.game.engine

import android.opengl.Matrix
import kotlin.math.atan2
import kotlin.math.sin

enum class CharacterArchetype {
    UNCLE,
    AUNTY,
    TEA_VENDOR,
    SHOPKEEPER,
    PASSENGER_BLUE,
    PASSENGER_RED,
    PORTER,
    FAMILIAR_SHADOW,
}

/**
 * Draws articulated, consistent 3D Indian human characters with recognizable clothing,
 * hairstyles, spectacles, saree/shawl, walking animations, breathing, and lip-sync.
 * The same Uncle, Aunty, Vendor, and Shopkeeper stay visually consistent across every chapter;
 * only their facial texture transitions in supernatural sequences!
 */
class CharacterRenderer(
    private val box: Mesh,
    private val cylinder: Mesh,
    private val sphere: Mesh,
    private val quad: Mesh,
    private val textures: ProceduralTextures,
) {
    private val m = FloatArray(16)

    fun drawCharacter(
        drawFn: (Mesh, FloatArray, Int, FloatArray, Float, Float, Float) -> Unit,
        archetype: CharacterArchetype,
        x: Float,
        y: Float,
        z: Float,
        yawDeg: Float,
        seated: Boolean = false,
        ghostMode: Boolean = false,
        creepySmile: Boolean = false,
        walkPhase: Float = 0f,
        time: Float = 0f,
        talking: Boolean = false,
        faceCameraX: Float? = null,
        faceCameraZ: Float? = null,
    ) {
        val yaw = if (faceCameraX != null && faceCameraZ != null) {
            Math.toDegrees(atan2((faceCameraX - x).toDouble(), (faceCameraZ - z).toDouble())).toFloat()
        } else {
            yawDeg
        }

        val skin = if (ghostMode) floatArrayOf(0.72f, 0.74f, 0.70f, 1f) else floatArrayOf(0.72f, 0.54f, 0.39f, 1f)
        val (topCol, bottomCol, accentCol) = when (archetype) {
            CharacterArchetype.UNCLE -> Triple(
                floatArrayOf(0.84f, 0.80f, 0.72f, 1f), // cream kurta
                floatArrayOf(0.42f, 0.36f, 0.30f, 1f), // brown trousers
                floatArrayOf(0.48f, 0.36f, 0.24f, 1f), // shawl
            )
            CharacterArchetype.AUNTY -> Triple(
                floatArrayOf(0.68f, 0.24f, 0.28f, 1f), // deep maroon saree
                floatArrayOf(0.58f, 0.18f, 0.22f, 1f),
                floatArrayOf(0.82f, 0.64f, 0.26f, 1f), // gold saree border
            )
            CharacterArchetype.TEA_VENDOR -> Triple(
                floatArrayOf(0.32f, 0.44f, 0.58f, 1f),
                floatArrayOf(0.24f, 0.26f, 0.30f, 1f),
                floatArrayOf(0.78f, 0.76f, 0.70f, 1f),
            )
            CharacterArchetype.SHOPKEEPER -> Triple(
                floatArrayOf(0.76f, 0.70f, 0.56f, 1f),
                floatArrayOf(0.22f, 0.24f, 0.28f, 1f),
                floatArrayOf(0.62f, 0.28f, 0.18f, 1f),
            )
            CharacterArchetype.PASSENGER_BLUE -> Triple(
                floatArrayOf(0.22f, 0.38f, 0.58f, 1f),
                floatArrayOf(0.18f, 0.22f, 0.28f, 1f),
                floatArrayOf(0.14f, 0.14f, 0.16f, 1f),
            )
            CharacterArchetype.PASSENGER_RED -> Triple(
                floatArrayOf(0.56f, 0.26f, 0.22f, 1f),
                floatArrayOf(0.20f, 0.20f, 0.24f, 1f),
                floatArrayOf(0.32f, 0.32f, 0.36f, 1f),
            )
            CharacterArchetype.PORTER -> Triple(
                floatArrayOf(0.78f, 0.16f, 0.16f, 1f), // iconic Indian red coolie kurta
                floatArrayOf(0.86f, 0.84f, 0.78f, 1f),
                floatArrayOf(0.88f, 0.68f, 0.22f, 1f),
            )
            CharacterArchetype.FAMILIAR_SHADOW -> Triple(
                floatArrayOf(0.12f, 0.16f, 0.24f, 1f), // dark denim jacket matching Sooraj silhouette
                floatArrayOf(0.10f, 0.11f, 0.14f, 1f),
                floatArrayOf(0.08f, 0.08f, 0.10f, 1f),
            )
        }

        val faceTex = when (archetype) {
            CharacterArchetype.UNCLE -> if (ghostMode) textures.faceUncleGhost else textures.faceUncleNormal
            CharacterArchetype.AUNTY -> if (ghostMode) textures.faceAuntyGhost else textures.faceAuntyNormal
            CharacterArchetype.TEA_VENDOR -> if (ghostMode) textures.faceVendorGhost else textures.faceVendorNormal
            CharacterArchetype.SHOPKEEPER -> if (ghostMode || creepySmile) textures.faceShopCreepy else textures.faceShopNormal
            else -> if (ghostMode) textures.facePassengerGhost else textures.facePassengerNormal
        }

        val breath = sin(time * 1.9f + x) * 0.012f
        val swing = if (seated) 0f else sin(walkPhase) * 26f
        val bob = if (seated) 0f else kotlin.math.abs(sin(walkPhase)) * 0.03f
        val headNod = if (talking) sin(time * 9.5f) * 4f else if (ghostMode) sin(time * 1.4f + z) * 6f else 0f
        val hipY = if (seated) 0.46f else 0.86f + bob

        val baseX = x
        val baseY = y
        val baseZ = z

        fun part(
            mesh: Mesh,
            lx: Float, ly: Float, lz: Float,
            sx: Float, sy: Float, sz: Float,
            rotX: Float = 0f, rotZ: Float = 0f,
            tex: Int = textures.white,
            color: FloatArray,
            emissive: Float = 0f,
        ) {
            Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, baseX, baseY, baseZ)
            Matrix.rotateM(m, 0, yaw, 0f, 1f, 0f)
            Matrix.translateM(m, 0, lx, ly, lz)
            if (rotX != 0f) Matrix.rotateM(m, 0, rotX, 1f, 0f, 0f)
            if (rotZ != 0f) Matrix.rotateM(m, 0, rotZ, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, sx, sy, sz)
            drawFn(mesh, m, tex, color, emissive, 1f, 1f)
        }

        // Legs
        if (seated) {
            part(cylinder, -0.11f, hipY - 0.04f, 0.22f, 0.14f, 0.44f, 0.14f, rotX = 90f, color = bottomCol)
            part(cylinder, 0.11f, hipY - 0.04f, 0.22f, 0.14f, 0.44f, 0.14f, rotX = 90f, color = bottomCol)
            part(cylinder, -0.11f, hipY - 0.26f, 0.42f, 0.12f, 0.40f, 0.12f, color = bottomCol)
            part(cylinder, 0.11f, hipY - 0.26f, 0.42f, 0.12f, 0.40f, 0.12f, color = bottomCol)
        } else {
            part(cylinder, -0.11f, 0.42f, 0f, 0.14f, 0.80f, 0.14f, rotX = swing, color = bottomCol)
            part(cylinder, 0.11f, 0.42f, 0f, 0.14f, 0.80f, 0.14f, rotX = -swing, color = bottomCol)
            // Shoes
            part(box, -0.11f, 0.05f, 0.05f, 0.13f, 0.09f, 0.22f, color = floatArrayOf(0.10f, 0.09f, 0.08f, 1f))
            part(box, 0.11f, 0.05f, 0.05f, 0.13f, 0.09f, 0.22f, color = floatArrayOf(0.10f, 0.09f, 0.08f, 1f))
        }

        // Torso
        val torsoY = hipY + 0.30f + breath
        if (archetype == CharacterArchetype.AUNTY) {
            // Saree drape
            part(cylinder, 0f, hipY + 0.06f, 0f, 0.38f, 0.50f, 0.28f, color = bottomCol)
            part(box, 0f, torsoY, 0f, 0.38f, 0.48f, 0.22f, color = topCol)
            // Pallu/border across shoulder
            part(box, 0.05f, torsoY + 0.04f, 0.12f, 0.22f, 0.46f, 0.04f, rotZ = 24f, color = accentCol)
        } else {
            part(box, 0f, torsoY, 0f, 0.40f, 0.54f, 0.23f, color = topCol)
            if (archetype == CharacterArchetype.UNCLE) {
                // Warm draped shawl
                part(box, -0.02f, torsoY + 0.10f, 0.12f, 0.36f, 0.24f, 0.06f, rotZ = -10f, color = accentCol)
            }
        }

        // Arms
        val armY = torsoY + 0.02f
        part(cylinder, -0.26f, armY - 0.10f, 0f, 0.10f, 0.46f, 0.10f, rotX = if (seated) -35f else -swing * 0.7f, rotZ = 8f, color = topCol)
        part(cylinder, 0.26f, armY - 0.10f, 0f, 0.10f, 0.46f, 0.10f, rotX = if (seated) -35f else swing * 0.7f, rotZ = -8f, color = topCol)
        // Hands
        part(sphere, -0.28f, armY - 0.30f, if (seated) 0.18f else 0f, 0.09f, 0.09f, 0.09f, color = skin)
        part(sphere, 0.28f, armY - 0.30f, if (seated) 0.18f else 0f, 0.09f, 0.09f, 0.09f, color = skin)

        // Tea kettle prop for Tea Vendor!
        if (archetype == CharacterArchetype.TEA_VENDOR) {
            part(cylinder, 0.30f, armY - 0.36f, 0.18f, 0.18f, 0.24f, 0.18f, color = floatArrayOf(0.68f, 0.70f, 0.72f, 1f))
        }
        // Luggage bundle for Porter
        if (archetype == CharacterArchetype.PORTER) {
            part(box, 0f, torsoY + 0.70f, 0f, 0.46f, 0.24f, 0.32f, color = floatArrayOf(0.28f, 0.20f, 0.16f, 1f))
        }

        // Neck + Head
        val headY = torsoY + 0.44f
        part(cylinder, 0f, torsoY + 0.30f, 0f, 0.11f, 0.10f, 0.11f, color = skin)
        part(sphere, 0f, headY, 0f, 0.24f, 0.28f, 0.24f, rotX = headNod, color = skin)
        // Hair cap
        val hairCol = when (archetype) {
            CharacterArchetype.UNCLE, CharacterArchetype.AUNTY -> floatArrayOf(0.76f, 0.76f, 0.74f, 1f)
            else -> floatArrayOf(0.08f, 0.07f, 0.06f, 1f)
        }
        part(sphere, 0f, headY + 0.06f, -0.02f, 0.255f, 0.20f, 0.255f, rotX = headNod, color = hairCol)

        // Expressive textured Face Quad on front of head (slight emissive in ghost mode so creepy smiles pop in darkness!)
        val faceEmissive = if (ghostMode) 0.42f else if (creepySmile) 0.18f else 0f
        part(quad, 0f, headY, 0.128f, 0.18f, 0.21f, 1f, rotX = headNod, tex = faceTex, color = floatArrayOf(1f, 1f, 1f, 1f), emissive = faceEmissive)
    }
}
