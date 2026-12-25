package com.example.game.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(
    vertices: FloatArray, // interleaved: x,y,z, nx,ny,nz, u,v (stride = 8 floats)
    indices: ShortArray,
) {
    val indexCount: Int = indices.size
    private val vertexBuffer: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply { put(vertices); position(0) }

    private val indexBuffer: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
        .order(ByteOrder.nativeOrder())
        .asShortBuffer()
        .apply { put(indices); position(0) }

    fun draw(shader: ShaderProgram) {
        val stride = 8 * 4
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(shader.aPos)
        GLES20.glVertexAttribPointer(shader.aPos, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        vertexBuffer.position(6)
        GLES20.glEnableVertexAttribArray(shader.aUv)
        GLES20.glVertexAttribPointer(shader.aUv, 2, GLES20.GL_FLOAT, false, stride, vertexBuffer)

        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

        GLES20.glDisableVertexAttribArray(shader.aPos)
        GLES20.glDisableVertexAttribArray(shader.aNormal)
        GLES20.glDisableVertexAttribArray(shader.aUv)
    }
}

object MeshFactory {

    /**
     * Unit cube centered at origin (-0.5..0.5) with clean outward normals and per-face UVs.
     */
    fun createBox(): Mesh {
        val v = floatArrayOf(
            // Front (+Z)
            -0.5f, -0.5f,  0.5f,  0f, 0f, 1f,  0f, 1f,
             0.5f, -0.5f,  0.5f,  0f, 0f, 1f,  1f, 1f,
             0.5f,  0.5f,  0.5f,  0f, 0f, 1f,  1f, 0f,
            -0.5f,  0.5f,  0.5f,  0f, 0f, 1f,  0f, 0f,
            // Back (-Z)
             0.5f, -0.5f, -0.5f,  0f, 0f,-1f,  0f, 1f,
            -0.5f, -0.5f, -0.5f,  0f, 0f,-1f,  1f, 1f,
            -0.5f,  0.5f, -0.5f,  0f, 0f,-1f,  1f, 0f,
             0.5f,  0.5f, -0.5f,  0f, 0f,-1f,  0f, 0f,
            // Left (-X)
            -0.5f, -0.5f, -0.5f, -1f, 0f, 0f,  0f, 1f,
            -0.5f, -0.5f,  0.5f, -1f, 0f, 0f,  1f, 1f,
            -0.5f,  0.5f,  0.5f, -1f, 0f, 0f,  1f, 0f,
            -0.5f,  0.5f, -0.5f, -1f, 0f, 0f,  0f, 0f,
            // Right (+X)
             0.5f, -0.5f,  0.5f,  1f, 0f, 0f,  0f, 1f,
             0.5f, -0.5f, -0.5f,  1f, 0f, 0f,  1f, 1f,
             0.5f,  0.5f, -0.5f,  1f, 0f, 0f,  1f, 0f,
             0.5f,  0.5f,  0.5f,  1f, 0f, 0f,  0f, 0f,
            // Top (+Y)
            -0.5f,  0.5f,  0.5f,  0f, 1f, 0f,  0f, 1f,
             0.5f,  0.5f,  0.5f,  0f, 1f, 0f,  1f, 1f,
             0.5f,  0.5f, -0.5f,  0f, 1f, 0f,  1f, 0f,
            -0.5f,  0.5f, -0.5f,  0f, 1f, 0f,  0f, 0f,
            // Bottom (-Y)
            -0.5f, -0.5f, -0.5f,  0f,-1f, 0f,  0f, 1f,
             0.5f, -0.5f, -0.5f,  0f,-1f, 0f,  1f, 1f,
             0.5f, -0.5f,  0.5f,  0f,-1f, 0f,  1f, 0f,
            -0.5f, -0.5f,  0.5f,  0f,-1f, 0f,  0f, 0f,
        )
        val idx = ShortArray(36)
        for (f in 0 until 6) {
            val base = (f * 4).toShort()
            val o = f * 6
            idx[o] = base
            idx[o + 1] = (base + 1).toShort()
            idx[o + 2] = (base + 2).toShort()
            idx[o + 3] = base
            idx[o + 4] = (base + 2).toShort()
            idx[o + 5] = (base + 3).toShort()
        }
        return Mesh(v, idx)
    }

    /**
     * Vertical quad facing +Z (useful for signs, billboards, light cones, faces).
     */
    fun createQuad(): Mesh {
        val v = floatArrayOf(
            -0.5f, -0.5f, 0f,  0f, 0f, 1f,  0f, 1f,
             0.5f, -0.5f, 0f,  0f, 0f, 1f,  1f, 1f,
             0.5f,  0.5f, 0f,  0f, 0f, 1f,  1f, 0f,
            -0.5f,  0.5f, 0f,  0f, 0f, 1f,  0f, 0f,
        )
        val idx = shortArrayOf(0, 1, 2, 0, 2, 3)
        return Mesh(v, idx)
    }

    /**
     * Horizontal floor plane facing +Y.
     */
    fun createPlane(): Mesh {
        val v = floatArrayOf(
            -0.5f, 0f,  0.5f,  0f, 1f, 0f,  0f, 1f,
             0.5f, 0f,  0.5f,  0f, 1f, 0f,  1f, 1f,
             0.5f, 0f, -0.5f,  0f, 1f, 0f,  1f, 0f,
            -0.5f, 0f, -0.5f,  0f, 1f, 0f,  0f, 0f,
        )
        val idx = shortArrayOf(0, 1, 2, 0, 2, 3)
        return Mesh(v, idx)
    }

    /**
     * Cylinder along Y axis (radius 0.5, height 1.0).
     */
    fun createCylinder(segments: Int = 12): Mesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()

        for (i in 0..segments) {
            val a = 2.0 * PI * i / segments
            val cx = cos(a).toFloat()
            val cz = sin(a).toFloat()
            val u = i.toFloat() / segments
            // Bottom
            verts.addAll(listOf(cx * 0.5f, -0.5f, cz * 0.5f, cx, 0f, cz, u, 1f))
            // Top
            verts.addAll(listOf(cx * 0.5f,  0.5f, cz * 0.5f, cx, 0f, cz, u, 0f))
        }
        for (i in 0 until segments) {
            val b = (i * 2).toShort()
            inds.addAll(listOf(b, (b + 2).toShort(), (b + 3).toShort(), b, (b + 3).toShort(), (b + 1).toShort()))
        }
        // Caps
        val topCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, 0.5f, 0f, 0f, 1f, 0f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = 2.0 * PI * i / segments
            verts.addAll(listOf(cos(a).toFloat() * 0.5f, 0.5f, sin(a).toFloat() * 0.5f, 0f, 1f, 0f, 0.5f, 0.5f))
        }
        for (i in 0 until segments) {
            inds.addAll(listOf(topCenter, (topCenter + 1 + i + 1).toShort(), (topCenter + 1 + i).toShort()))
        }
        val botCenter = (verts.size / 8).toShort()
        verts.addAll(listOf(0f, -0.5f, 0f, 0f, -1f, 0f, 0.5f, 0.5f))
        for (i in 0..segments) {
            val a = 2.0 * PI * i / segments
            verts.addAll(listOf(cos(a).toFloat() * 0.5f, -0.5f, sin(a).toFloat() * 0.5f, 0f, -1f, 0f, 0.5f, 0.5f))
        }
        for (i in 0 until segments) {
            inds.addAll(listOf(botCenter, (botCenter + 1 + i).toShort(), (botCenter + 1 + i + 1).toShort()))
        }

        return Mesh(verts.toFloatArray(), inds.toShortArray())
    }

    /**
     * Smooth UV sphere (radius 0.5) for heads, lamps, kulhad cups, etc.
     */
    fun createSphere(stacks: Int = 10, slices: Int = 14): Mesh {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Short>()
        for (y in 0..stacks) {
            val v = y.toFloat() / stacks
            val phi = PI * v
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (x in 0..slices) {
                val u = x.toFloat() / slices
                val theta = 2.0 * PI * u
                val nx = sinP * cos(theta).toFloat()
                val ny = cosP
                val nz = sinP * sin(theta).toFloat()
                verts.addAll(listOf(nx * 0.5f, ny * 0.5f, nz * 0.5f, nx, ny, nz, u, v))
            }
        }
        val row = slices + 1
        for (y in 0 until stacks) {
            for (x in 0 until slices) {
                val a = (y * row + x).toShort()
                val b = (a + 1).toShort()
                val c = (a + row).toShort()
                val d = (c + 1).toShort()
                inds.addAll(listOf(a, c, b, b, c, d))
            }
        }
        return Mesh(verts.toFloatArray(), inds.toShortArray())
    }
}
