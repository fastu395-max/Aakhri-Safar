package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.model.StationId
import kotlin.random.Random

/**
 * Generates crisp, realistic procedural Indian Railways textures uploaded to OpenGL ES with mipmaps.
 */
class ProceduralTextures {
    var white: Int = 0; private set
    var platformConcrete: Int = 0; private set
    var platformConcreteWet: Int = 0; private set
    var coachExterior: Int = 0; private set
    var coachInteriorWall: Int = 0; private set
    var coachFloor: Int = 0; private set
    var berthBlue: Int = 0; private set
    var woodPanel: Int = 0; private set
    var railBallast: Int = 0; private set
    var corrugatedRoof: Int = 0; private set
    var stationWall: Int = 0; private set
    var snackRack: Int = 0; private set
    var canteenSign: Int = 0; private set
    var teaStallSign: Int = 0; private set
    var coachS3Board: Int = 0; private set
    var windowGlass: Int = 0; private set
    var phoneScreen: Int = 0; private set
    var newspaperTex: Int = 0; private set

    // Station yellow nameboards
    private val stationBoards = HashMap<StationId, Int>()

    // Realistic character face textures (normal & creepy supernatural variants — same person identity!)
    var faceUncleNormal: Int = 0; private set
    var faceUncleGhost: Int = 0; private set
    var faceAuntyNormal: Int = 0; private set
    var faceAuntyGhost: Int = 0; private set
    var faceVendorNormal: Int = 0; private set
    var faceVendorGhost: Int = 0; private set
    var faceShopNormal: Int = 0; private set
    var faceShopCreepy: Int = 0; private set
    var facePassengerNormal: Int = 0; private set
    var facePassengerGhost: Int = 0; private set

    private val allIds = ArrayList<Int>()

    fun initAll() {
        white = upload(solidBitmap(4, 4, Color.WHITE), repeat = true)
        platformConcrete = upload(makePlatformConcrete(wet = false), repeat = true)
        platformConcreteWet = upload(makePlatformConcrete(wet = true), repeat = true)
        coachExterior = upload(makeCoachExterior(), repeat = false)
        coachInteriorWall = upload(makeCoachInteriorWall(), repeat = true)
        coachFloor = upload(makeCoachFloor(), repeat = true)
        berthBlue = upload(makeBerthVinyl(), repeat = true)
        woodPanel = upload(makeWoodTable(), repeat = true)
        railBallast = upload(makeBallast(), repeat = true)
        corrugatedRoof = upload(makeCorrugatedRoof(), repeat = true)
        stationWall = upload(makeStationWall(), repeat = true)
        snackRack = upload(makeSnackRack(), repeat = false)
        canteenSign = upload(makeSign("JANATA CANTEEN & SNACKS", "CHIPS • KURKURE • CHAI • WATER", Color.rgb(155, 36, 30), Color.rgb(255, 224, 140)), repeat = false)
        teaStallSign = upload(makeSign("GARAM CHAI STALL", "KULHAD CHAI • BISCUIT • SAMOSA", Color.rgb(28, 72, 118), Color.rgb(255, 232, 160)), repeat = false)
        coachS3Board = upload(makeCoachNumberBoard(), repeat = false)
        windowGlass = upload(makeWindowGlass(), repeat = false)
        phoneScreen = upload(makePhoneScreenTex(), repeat = false)
        newspaperTex = upload(makeNewspaperPropTex(), repeat = false)

        for (st in StationId.entries) {
            stationBoards[st] = upload(makeStationNameboard(st), repeat = false)
        }

        faceUncleNormal = upload(makeFace(isFemale = false, isElderly = true, glasses = true, mustache = true, mood = 0, seed = 11), repeat = false)
        faceUncleGhost = upload(makeFace(isFemale = false, isElderly = true, glasses = true, mustache = true, mood = 2, seed = 11), repeat = false)
        faceAuntyNormal = upload(makeFace(isFemale = true, isElderly = true, glasses = false, bindi = true, mood = 0, seed = 23), repeat = false)
        faceAuntyGhost = upload(makeFace(isFemale = true, isElderly = true, glasses = false, bindi = true, mood = 2, seed = 23), repeat = false)
        faceVendorNormal = upload(makeFace(isFemale = false, isElderly = false, mustache = true, mood = 0, seed = 37), repeat = false)
        faceVendorGhost = upload(makeFace(isFemale = false, isElderly = false, mustache = true, mood = 2, seed = 37), repeat = false)
        faceShopNormal = upload(makeFace(isFemale = false, isElderly = false, mustache = true, mood = 0, seed = 53), repeat = false)
        faceShopCreepy = upload(makeFace(isFemale = false, isElderly = false, mustache = true, mood = 1, seed = 53), repeat = false)
        facePassengerNormal = upload(makeFace(isFemale = false, isElderly = false, mustache = false, mood = 0, seed = 71), repeat = false)
        facePassengerGhost = upload(makeFace(isFemale = false, isElderly = false, mustache = false, mood = 2, seed = 71), repeat = false)
    }

    fun getStationBoard(st: StationId): Int = stationBoards[st] ?: white

    fun release() {
        if (allIds.isNotEmpty()) {
            GLES20.glDeleteTextures(allIds.size, allIds.toIntArray(), 0)
            allIds.clear()
        }
    }

    private fun upload(bitmap: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR_MIPMAP_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR,
        )
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bitmap.recycle()
        allIds.add(id)
        return id
    }

    private fun solidBitmap(w: Int, h: Int, color: Int): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun makePlatformConcrete(wet: Boolean): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(if (wet) 99 else 42)
        c.drawColor(if (wet) Color.rgb(58, 62, 66) else Color.rgb(112, 110, 104))

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Tile grid
        val step = 64
        for (y in 0 until size step step) {
            for (x in 0 until size step step) {
                val shade = rng.nextInt(-14, 15)
                val base = if (wet) 60 else 112
                p.color = Color.rgb(
                    (base + shade).coerceIn(30, 180),
                    (base + shade + if (wet) 2 else -2).coerceIn(30, 180),
                    (base + shade + if (wet) 6 else -7).coerceIn(30, 180),
                )
                c.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), p)
                p.color = Color.argb(120, 26, 26, 28)
                p.strokeWidth = 2f
                p.style = Paint.Style.STROKE
                c.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), p)
                p.style = Paint.Style.FILL
            }
        }
        // Subtle weathering specks
        for (i in 0..900) {
            val alpha = rng.nextInt(15, 55)
            p.color = if (rng.nextBoolean()) Color.argb(alpha, 20, 18, 16) else Color.argb(alpha, 190, 185, 175)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 3.5f + 0.5f, p)
        }
        if (wet) {
            // Damp reflective puddles
            for (i in 0..6) {
                val px = rng.nextFloat() * size
                val py = rng.nextFloat() * size
                val rad = rng.nextFloat() * 75f + 35f
                p.shader = RadialGradient(px, py, rad, Color.argb(115, 130, 155, 175), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(px, py, rad, p)
            }
            p.shader = null
        }
        return bmp
    }

    private fun makeCoachExterior(): Bitmap {
        val w = 1024; val h = 512
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Classic Indian Railways ICF deep blue & sky blue band
        val p = Paint()
        c.drawColor(Color.rgb(22, 62, 118))
        p.color = Color.rgb(122, 166, 206)
        c.drawRect(0f, 155f, w.toFloat(), 325f, p)
        // Thin cream & rust pinstripes
        p.color = Color.rgb(222, 214, 190)
        c.drawRect(0f, 148f, w.toFloat(), 156f, p)
        c.drawRect(0f, 324f, w.toFloat(), 332f, p)
        // Weathering streaks below windows
        p.shader = LinearGradient(0f, 330f, 0f, h.toFloat(), Color.argb(80, 18, 22, 28), Color.argb(165, 10, 12, 16), Shader.TileMode.CLAMP)
        c.drawRect(0f, 330f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        // Rivet lines & coach doors
        p.color = Color.argb(90, 10, 22, 42)
        p.strokeWidth = 3f
        for (i in 0..7) {
            val wx = 60f + i * 116f
            // Window recess with Indian sleeper bars
            p.color = Color.rgb(14, 22, 30)
            c.drawRoundRect(RectF(wx, 180f, wx + 86f, 290f), 8f, 8f, p)
            p.color = Color.rgb(58, 72, 86)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 4f
            c.drawRoundRect(RectF(wx, 180f, wx + 86f, 290f), 8f, 8f, p)
            // Horizontal bars
            p.strokeWidth = 2.5f
            for (b in 1..4) {
                val by = 180f + b * 22f
                c.drawLine(wx + 2f, by, wx + 84f, by, p)
            }
            p.style = Paint.Style.FILL
        }
        // Subtle grime & Hindi/English lettering
        p.color = Color.rgb(240, 212, 120)
        p.textSize = 26f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("भारतीय रेल  •  INDIAN RAILWAYS   S3  12394", 190f, 375f, p)
        return bmp
    }

    private fun makeCoachInteriorWall(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(188, 184, 168))
        val p = Paint()
        p.shader = LinearGradient(0f, 0f, 0f, size.toFloat(), Color.rgb(164, 162, 148), Color.rgb(112, 124, 134), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), p)
        p.shader = null
        // Lower laminate panel
        p.color = Color.rgb(92, 118, 134)
        c.drawRect(0f, 280f, size.toFloat(), size.toFloat(), p)
        p.color = Color.rgb(70, 74, 78)
        c.drawRect(0f, 274f, size.toFloat(), 284f, p)
        // Vertical panel seams
        p.color = Color.argb(65, 35, 38, 40)
        p.strokeWidth = 3f
        for (x in 0..size step 128) c.drawLine(x.toFloat(), 0f, x.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun makeCoachFloor(): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 68, 74))
        val p = Paint()
        val rng = Random(7)
        for (i in 0..1600) {
            p.color = if (rng.nextBoolean()) Color.argb(40, 200, 198, 190) else Color.argb(55, 25, 26, 28)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 3f + 0.6f, p)
        }
        p.color = Color.argb(60, 20, 20, 24)
        p.strokeWidth = 2f
        for (y in 0..size step 64) c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        return bmp
    }

    private fun makeBerthVinyl(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 82, 136))
        val p = Paint()
        val rng = Random(12)
        // Subtle leatherette grain & stitched channels
        for (y in 0..size step 42) {
            p.color = Color.argb(75, 10, 24, 48)
            p.strokeWidth = 3f
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
            p.color = Color.argb(30, 120, 170, 220)
            p.strokeWidth = 1.5f
            c.drawLine(0f, (y + 3).toFloat(), size.toFloat(), (y + 3).toFloat(), p)
        }
        for (i in 0..600) {
            p.color = Color.argb(22, 10, 18, 30)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, 1.5f, p)
        }
        return bmp
    }

    private fun makeWoodTable(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 96, 72))
        val p = Paint()
        for (y in 0 until size step 4) {
            val d = ((y * 7) % 18) - 9
            p.color = Color.rgb(122 + d, 96 + d / 2, 72 + d / 2)
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        }
        return bmp
    }

    private fun makeBallast(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(52, 48, 44))
        val p = Paint()
        val rng = Random(31)
        for (i in 0..2200) {
            val s = rng.nextInt(30, 95)
            p.color = Color.rgb(s + rng.nextInt(-6, 8), s, s - rng.nextInt(0, 8))
            val x = rng.nextFloat() * size
            val y = rng.nextFloat() * size
            val r = rng.nextFloat() * 4.5f + 1.5f
            c.drawOval(RectF(x, y, x + r, y + r * 0.75f), p)
        }
        return bmp
    }

    private fun makeCorrugatedRoof(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        for (x in 0 until size step 16) {
            p.shader = LinearGradient(x.toFloat(), 0f, (x + 16).toFloat(), 0f, Color.rgb(52, 58, 66), Color.rgb(88, 92, 98), Shader.TileMode.CLAMP)
            c.drawRect(x.toFloat(), 0f, (x + 16).toFloat(), size.toFloat(), p)
        }
        p.shader = null
        // Rust patches
        val rng = Random(5)
        for (i in 0..18) {
            val px = rng.nextFloat() * size
            val py = rng.nextFloat() * size
            p.shader = RadialGradient(px, py, 32f, Color.argb(95, 118, 62, 34), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(px, py, 32f, p)
        }
        return bmp
    }

    private fun makeStationWall(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(176, 152, 112))
        val p = Paint()
        val rng = Random(64)
        for (i in 0..700) {
            val a = rng.nextInt(15, 45)
            p.color = Color.argb(a, 70, 56, 42)
            c.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, rng.nextFloat() * 6f, p)
        }
        // Lower dado stripe (authentic Indian Railway ochre/red band)
        p.color = Color.rgb(112, 42, 38)
        c.drawRect(0f, 180f, size.toFloat(), size.toFloat(), p)
        p.color = Color.rgb(225, 186, 86)
        c.drawRect(0f, 172f, size.toFloat(), 182f, p)
        return bmp
    }

    private fun makeStationNameboard(st: StationId): Bitmap {
        val w = 1024; val h = 384
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Iconic Indian Railways bright yellow board
        c.drawColor(Color.rgb(242, 198, 28))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Slight grime border
        p.color = Color.rgb(24, 24, 22)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 18f
        c.drawRect(14f, 14f, (w - 14).toFloat(), (h - 14).toFloat(), p)
        p.style = Paint.Style.FILL

        // Hindi text
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        p.color = Color.rgb(16, 16, 18)
        p.textSize = 98f
        c.drawText(st.hindiName, w / 2f, 168f, p)

        // English text
        p.textSize = 86f
        c.drawText(st.englishName, w / 2f, 292f, p)

        // Station code pill
        p.textSize = 36f
        p.color = Color.rgb(138, 26, 22)
        c.drawText("${st.code}  •  ${st.platformNo}", w / 2f, 348f, p)
        return bmp
    }

    private fun makeSign(top: String, bottom: String, bg: Int, fg: Int): Bitmap {
        val w = 512; val h = 192
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(bg)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 8f
        p.color = fg
        c.drawRect(8f, 8f, (w - 8).toFloat(), (h - 8).toFloat(), p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        p.textSize = 34f
        c.drawText(top, w / 2f, 82f, p)
        p.textSize = 22f
        p.color = Color.WHITE
        c.drawText(bottom, w / 2f, 134f, p)
        return bmp
    }

    private fun makeSnackRack(): Bitmap {
        val w = 512; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 28, 26))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = intArrayOf(
            Color.rgb(225, 168, 28), // masala chips
            Color.rgb(208, 48, 36),  // kurkure orange-red
            Color.rgb(38, 128, 72),  // mint/cream chips
            Color.rgb(36, 98, 182),  // blue chips
        )
        for (row in 0..2) {
            val y = 16f + row * 78f
            for (col in 0..7) {
                val x = 14f + col * 62f
                p.color = colors[(row * 3 + col) % colors.size]
                c.drawRoundRect(RectF(x, y, x + 50f, y + 60f), 6f, 6f, p)
                p.color = Color.argb(185, 255, 255, 255)
                c.drawRect(x + 6f, y + 20f, x + 44f, y + 34f, p)
            }
        }
        return bmp
    }

    private fun makeCoachNumberBoard(): Bitmap {
        val w = 256; val h = 128
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(22, 42, 78))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(245, 212, 82)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        c.drawRect(6f, 6f, 250f, 122f, p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER
        p.textSize = 62f
        p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        c.drawText("S-3", 128f, 76f, p)
        p.textSize = 20f
        p.color = Color.WHITE
        c.drawText("NDLS → PNBE", 128f, 108f, p)
        return bmp
    }

    private fun makeWindowGlass(): Bitmap {
        val w = 256; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.argb(150, 22, 34, 46))
        val p = Paint()
        p.color = Color.argb(95, 160, 185, 210)
        p.strokeWidth = 10f
        for (i in 1..4) {
            val y = i * 51f
            c.drawLine(0f, y, w.toFloat(), y, p)
        }
        return bmp
    }

    private fun makePhoneScreenTex(): Bitmap {
        val w = 128; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 18, 22))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(210, 32, 32)
        c.drawRect(0f, 0f, w.toFloat(), 28f, p)
        p.color = Color.rgb(38, 48, 58)
        c.drawRect(8f, 40f, 120f, 118f, p)
        p.color = Color.rgb(215, 215, 215)
        c.drawRect(10f, 130f, 108f, 144f, p)
        c.drawRect(10f, 154f, 84f, 164f, p)
        return bmp
    }

    private fun makeNewspaperPropTex(): Bitmap {
        val w = 256; val h = 256
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(212, 194, 146))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(42, 36, 30)
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.SERIF
        p.textSize = 24f
        c.drawText("THE CHRONICLE", 128f, 34f, p)
        c.drawLine(16f, 44f, 240f, 44f, p)
        p.textSize = 22f
        p.color = Color.rgb(112, 24, 22)
        c.drawText("2:17 AM MYSTERY", 128f, 74f, p)
        // Tiny dark sepia photo box
        p.color = Color.rgb(58, 50, 40)
        c.drawRect(44f, 88f, 212f, 182f, p)
        p.color = Color.rgb(168, 152, 122)
        c.drawCircle(96f, 126f, 18f, p)
        c.drawCircle(158f, 128f, 18f, p)
        p.color = Color.rgb(42, 36, 30)
        for (y in 196..238 step 10) c.drawLine(24f, y.toFloat(), 232f, y.toFloat(), p)
        return bmp
    }

    /**
     * Generates realistic human face textures.
     * mood 0 = normal friendly, mood 1 = subtly creepy smile, mood 2 = supernatural ghost state
     * Keeps identical facial structure/glasses/mustache/bindi so characters remain unmistakable!
     */
    private fun makeFace(
        isFemale: Boolean,
        isElderly: Boolean,
        glasses: Boolean = false,
        mustache: Boolean = false,
        bindi: Boolean = false,
        mood: Int,
        seed: Int,
    ): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rng = Random(seed)

        // Base skin tone (normal warm wheatish Indian tone vs drained eerie pale)
        val skinColor = when (mood) {
            2 -> Color.rgb(166, 168, 162) // pale corpse-like tint
            1 -> Color.rgb(176, 138, 112)
            else -> Color.rgb(186 + rng.nextInt(-10, 10), 140 + rng.nextInt(-8, 8), 104 + rng.nextInt(-6, 8))
        }
        c.drawColor(skinColor)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Subtle facial shading & cheeks
        p.shader = RadialGradient(s / 2f, s / 2f, 130f, Color.TRANSPARENT, Color.argb(95, 28, 18, 14), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null

        // Hairline / forehead shadow
        p.color = if (isElderly) Color.rgb(168, 168, 164) else Color.rgb(22, 18, 16)
        c.drawRect(0f, 0f, s.toFloat(), 54f, p)

        // Wrinkles for elderly couple
        if (isElderly) {
            p.color = Color.argb(80, 62, 42, 34)
            p.strokeWidth = 2.5f
            c.drawLine(82f, 70f, 174f, 70f, p)
            c.drawLine(88f, 82f, 168f, 82f, p)
        }

        // Traditional bindi for Aunty
        if (bindi) {
            p.color = if (mood == 2) Color.rgb(92, 10, 10) else Color.rgb(188, 28, 28)
            c.drawCircle(128f, 92f, 6.5f, p)
        }

        // Eyebrows
        p.color = if (isElderly) Color.rgb(122, 122, 118) else Color.rgb(20, 18, 16)
        p.strokeWidth = if (isFemale) 5f else 7f
        p.strokeCap = Paint.Cap.ROUND
        val browOffset = if (mood == 2) -8f else if (mood == 1) -3f else 0f
        c.drawLine(72f, 106f + browOffset, 108f, 104f, p)
        c.drawLine(148f, 104f, 184f, 106f + browOffset, p)

        // Eyes
        val lx = 90f; val rx = 166f; val ey = 126f
        if (mood == 2) {
            // Hollow dark sunken sockets with faint eerie white pinpoint pupils
            p.color = Color.rgb(14, 10, 12)
            c.drawOval(RectF(lx - 22f, ey - 18f, lx + 22f, ey + 18f), p)
            c.drawOval(RectF(rx - 22f, ey - 18f, rx + 22f, ey + 18f), p)
            p.color = Color.argb(210, 225, 220, 200)
            c.drawCircle(lx, ey, 4f, p)
            c.drawCircle(rx, ey, 4f, p)
            // Dark shadow veins under eyes
            p.color = Color.argb(120, 28, 20, 28)
            c.drawOval(RectF(lx - 24f, ey + 10f, lx + 24f, ey + 30f), p)
            c.drawOval(RectF(rx - 24f, ey + 10f, rx + 24f, ey + 30f), p)
        } else {
            p.color = Color.rgb(235, 232, 224)
            c.drawOval(RectF(lx - 15f, ey - 9f, lx + 15f, ey + 9f), p)
            c.drawOval(RectF(rx - 15f, ey - 9f, rx + 15f, ey + 9f), p)
            p.color = Color.rgb(34, 24, 18)
            c.drawCircle(lx, ey, 6.5f, p)
            c.drawCircle(rx, ey, 6.5f, p)
            p.color = Color.BLACK
            c.drawCircle(lx, ey, 3.2f, p)
            c.drawCircle(rx, ey, 3.2f, p)
        }

        // Glasses for Uncle (kept consistent in BOTH normal and ghost states!)
        if (glasses) {
            p.style = Paint.Style.STROKE
            p.strokeWidth = 4.5f
            p.color = Color.rgb(52, 48, 42)
            c.drawRoundRect(RectF(lx - 24f, ey - 17f, lx + 24f, ey + 17f), 6f, 6f, p)
            c.drawRoundRect(RectF(rx - 24f, ey - 17f, rx + 24f, ey + 17f), 6f, 6f, p)
            c.drawLine(lx + 24f, ey, rx - 24f, ey, p)
            p.style = Paint.Style.FILL
        }

        // Nose
        p.color = Color.argb(95, 72, 46, 36)
        c.drawLine(128f, 126f, 124f, 160f, p)
        c.drawCircle(122f, 162f, 4f, p)
        c.drawCircle(134f, 162f, 4f, p)

        // Mustache for Uncle / Vendor / Shopkeeper
        if (mustache) {
            p.color = if (isElderly) Color.rgb(122, 122, 118) else Color.rgb(24, 20, 18)
            c.drawOval(RectF(96f, 168f, 160f, 184f), p)
        }

        // Mouth / Smile
        when (mood) {
            0 -> {
                p.style = Paint.Style.STROKE
                p.strokeWidth = 5f
                p.color = Color.rgb(112, 54, 48)
                val path = Path().apply {
                    moveTo(104f, 190f)
                    quadTo(128f, 204f, 152f, 190f)
                }
                c.drawPath(path, p)
                p.style = Paint.Style.FILL
            }
            1 -> {
                // Uncomfortably wide knowing smile
                p.style = Paint.Style.STROKE
                p.strokeWidth = 6f
                p.color = Color.rgb(74, 24, 24)
                val path = Path().apply {
                    moveTo(86f, 188f)
                    quadTo(128f, 222f, 170f, 188f)
                }
                c.drawPath(path, p)
                p.style = Paint.Style.FILL
            }
            2 -> {
                // Disturbing wide unnatural supernatural grin
                p.color = Color.rgb(18, 6, 8)
                val grin = Path().apply {
                    moveTo(64f, 182f)
                    quadTo(128f, 244f, 192f, 182f)
                    quadTo(128f, 206f, 64f, 182f)
                    close()
                }
                c.drawPath(grin, p)
                // Faint uncanny teeth line
                p.color = Color.argb(180, 210, 202, 184)
                p.strokeWidth = 2.5f
                c.drawLine(82f, 196f, 174f, 196f, p)
                for (tx in 90..166 step 12) {
                    c.drawLine(tx.toFloat(), 192f, tx.toFloat(), 202f, p)
                }
            }
        }
        return bmp
    }
}
