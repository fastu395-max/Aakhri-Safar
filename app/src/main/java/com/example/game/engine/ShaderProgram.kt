package com.example.game.engine

import android.opengl.GLES20

/**
 * Lit atmospheric OpenGL ES 2.0 shader supporting:
 * - Textured Blinn-Phong + rim lighting
 * - Directional sun/moon key light
 * - Up to 3 dynamic flickering point lights (station tube lights, canteen lamp, coach bulbs)
 * - Exponential atmospheric fog (day haze -> thick midnight mist)
 * - Horror desaturation & crimson mood shift
 * - Unlit emissive bypass for glowing tube bulbs, train headlights, windows, and smartphone screen
 */
class ShaderProgram {

    val programId: Int

    val uMVP: Int
    val uModel: Int
    val uTexture: Int
    val uColorTint: Int
    val uCameraPos: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uLightDir: Int
    val uLightColor: Int
    val uAmbientColor: Int
    val uEmissive: Int
    val uPointPos0: Int
    val uPointColor0: Int
    val uPointPos1: Int
    val uPointColor1: Int
    val uPointPos2: Int
    val uPointColor2: Int
    val uDesaturate: Int
    val uRedShift: Int
    val uUvScale: Int

    val aPos: Int
    val aNormal: Int
    val aUv: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
            val status = IntArray(1)
            GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(prog)
                GLES20.glDeleteProgram(prog)
                throw RuntimeException("Shader link failed: $log")
            }
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")

        uMVP = GLES20.glGetUniformLocation(programId, "uMVP")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uTexture = GLES20.glGetUniformLocation(programId, "uTexture")
        uColorTint = GLES20.glGetUniformLocation(programId, "uColorTint")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(programId, "uLightColor")
        uAmbientColor = GLES20.glGetUniformLocation(programId, "uAmbientColor")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uPointPos0 = GLES20.glGetUniformLocation(programId, "uPointPos0")
        uPointColor0 = GLES20.glGetUniformLocation(programId, "uPointColor0")
        uPointPos1 = GLES20.glGetUniformLocation(programId, "uPointPos1")
        uPointColor1 = GLES20.glGetUniformLocation(programId, "uPointColor1")
        uPointPos2 = GLES20.glGetUniformLocation(programId, "uPointPos2")
        uPointColor2 = GLES20.glGetUniformLocation(programId, "uPointColor2")
        uDesaturate = GLES20.glGetUniformLocation(programId, "uDesaturate")
        uRedShift = GLES20.glGetUniformLocation(programId, "uRedShift")
        uUvScale = GLES20.glGetUniformLocation(programId, "uUvScale")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw RuntimeException("Shader compile error ($type): $log")
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            uniform vec2 uUvScale;

            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;

            void main() {
                vec4 world = uModel * vec4(aPos, 1.0);
                vWorldPos = world.xyz;
                vWorldNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv * uUvScale;
                gl_Position = uMVP * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;

            uniform sampler2D uTexture;
            uniform vec4 uColorTint;
            uniform vec3 uCameraPos;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uAmbientColor;
            uniform float uEmissive;

            uniform vec3 uPointPos0;
            uniform vec3 uPointColor0;
            uniform vec3 uPointPos1;
            uniform vec3 uPointColor1;
            uniform vec3 uPointPos2;
            uniform vec3 uPointColor2;

            uniform float uDesaturate;
            uniform float uRedShift;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;

            vec3 evalPoint(vec3 lightPos, vec3 lightCol, vec3 normal, vec3 viewDir) {
                vec3 toLight = lightPos - vWorldPos;
                float dist = length(toLight);
                vec3 lDir = toLight / max(dist, 0.001);
                float att = 1.0 / (1.0 + 0.09 * dist + 0.032 * dist * dist);
                float diff = max(dot(normal, lDir), 0.0);
                vec3 halfVec = normalize(lDir + viewDir);
                float spec = pow(max(dot(normal, halfVec), 0.0), 22.0) * 0.25;
                return lightCol * (diff + spec) * att;
            }

            void main() {
                vec4 tex = texture2D(uTexture, vUv) * uColorTint;
                if (tex.a < 0.05) discard;

                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);

                float diff = max(dot(N, normalize(uLightDir)), 0.0);
                vec3 hemi = uAmbientColor * (0.65 + 0.35 * N.y);

                vec3 halfDir = normalize(normalize(uLightDir) + V);
                float spec = pow(max(dot(N, halfDir), 0.0), 24.0) * 0.14;

                vec3 pointSum = evalPoint(uPointPos0, uPointColor0, N, V)
                              + evalPoint(uPointPos1, uPointColor1, N, V)
                              + evalPoint(uPointPos2, uPointColor2, N, V);

                // Subtle rim light for figure readability in dark fog
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.16;
                vec3 lit = tex.rgb * (hemi + uLightColor * diff + pointSum) + uLightColor * spec + uFogColor * rim;

                vec3 col = mix(lit, tex.rgb * (1.0 + uEmissive * 0.35), clamp(uEmissive, 0.0, 1.0));

                // Exponential squared atmospheric fog
                float camDist = length(vWorldPos - uCameraPos);
                float fogFactor = clamp(1.0 - exp(-pow(camDist * uFogDensity, 1.85)), 0.0, 1.0);
                col = mix(col, uFogColor, fogFactor);

                // Horror grading: desaturation + subtle crimson undertone
                float luma = dot(col, vec3(0.299, 0.587, 0.114));
                col = mix(col, vec3(luma), uDesaturate);
                col = mix(col, vec3(luma * 1.35 + 0.05, luma * 0.38, luma * 0.38), uRedShift);

                gl_FragColor = vec4(col, tex.a);
            }
        """
    }
}
