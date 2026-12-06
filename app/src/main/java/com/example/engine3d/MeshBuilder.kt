package com.example.engine3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Vertex format: [x, y, z, nx, ny, nz, r, g, b] = 9 floats (36 bytes) per vertex.
 * Pre-bakes directional sun + sky hemisphere + ground ambient occlusion into static geometry
 * for ultra-fast 90 FPS rendering in a single draw call.
 */
class StaticMesh(val vertexBuffer: FloatBuffer, val vertexCount: Int) {
    companion object {
        const val FLOATS_PER_VERTEX = 9
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

class MeshBuilder {
    private val data = FloatArray(120_000)
    private var cursor = 0

    fun addBox(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float,
        aoBottom: Float = 0.62f,
        aoTop: Float = 1.0f
    ) {
        // Front (+Z)
        addQuad(
            minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ,
            0f, 0f, 1f, r, g, b, aoBottom, aoTop
        )
        // Back (-Z)
        addQuad(
            maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ,
            0f, 0f, -1f, r, g, b, aoBottom, aoTop
        )
        // Left (-X)
        addQuad(
            minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ,
            -1f, 0f, 0f, r, g, b, aoBottom, aoTop
        )
        // Right (+X)
        addQuad(
            maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ,
            1f, 0f, 0f, r, g, b, aoBottom, aoTop
        )
        // Top (+Y)
        addQuad(
            minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ,
            0f, 1f, 0f, r * 1.06f, g * 1.06f, b * 1.06f, aoTop, aoTop
        )
        // Bottom (-Y)
        addQuad(
            minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ,
            0f, -1f, 0f, r * 0.5f, g * 0.5f, b * 0.5f, aoBottom, aoBottom
        )
    }

    fun addFloorGrid(halfSize: Float, tileSize: Float) {
        val steps = ((halfSize * 2f) / tileSize).toInt()
        for (ix in 0 until steps) {
            for (iz in 0 until steps) {
                val x0 = -halfSize + ix * tileSize
                val z0 = -halfSize + iz * tileSize
                val x1 = x0 + tileSize
                val z1 = z0 + tileSize
                val checker = ((ix + iz) and 1) == 0
                val border = (ix == 0 || iz == 0 || ix == steps - 1 || iz == steps - 1)
                val baseR = when {
                    border -> 0.24f
                    checker -> 0.27f
                    else -> 0.23f
                }
                val baseG = when {
                    border -> 0.22f
                    checker -> 0.26f
                    else -> 0.225f
                }
                val baseB = when {
                    border -> 0.19f
                    checker -> 0.23f
                    else -> 0.20f
                }
                addQuad(
                    x0, 0f, z1, x1, 0f, z1, x1, 0f, z0, x0, 0f, z0,
                    0f, 1f, 0f, baseR, baseG, baseB, 1f, 1f
                )
            }
        }
    }

    fun addGroundShadow(minX: Float, minZ: Float, maxX: Float, maxZ: Float, pad: Float = 0.45f) {
        addQuad(
            minX - pad, 0.012f, maxZ + pad,
            maxX + pad, 0.012f, maxZ + pad,
            maxX + pad, 0.012f, minZ - pad,
            minX - pad, 0.012f, minZ - pad,
            0f, 1f, 0f,
            0.11f, 0.11f, 0.12f, 1f, 1f
        )
    }

    private fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        aoLow: Float, aoHigh: Float
    ) {
        // Two triangles: (0,1,2) and (0,2,3)
        putVertex(x0, y0, z0, nx, ny, nz, r * aoLow, g * aoLow, b * aoLow)
        putVertex(x1, y1, z1, nx, ny, nz, r * aoLow, g * aoLow, b * aoLow)
        putVertex(x2, y2, z2, nx, ny, nz, r * aoHigh, g * aoHigh, b * aoHigh)

        putVertex(x0, y0, z0, nx, ny, nz, r * aoLow, g * aoLow, b * aoLow)
        putVertex(x2, y2, z2, nx, ny, nz, r * aoHigh, g * aoHigh, b * aoHigh)
        putVertex(x3, y3, z3, nx, ny, nz, r * aoHigh, g * aoHigh, b * aoHigh)
    }

    private fun putVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ) {
        if (cursor + 9 >= data.size) return
        data[cursor++] = x
        data[cursor++] = y
        data[cursor++] = z
        data[cursor++] = nx
        data[cursor++] = ny
        data[cursor++] = nz
        data[cursor++] = r.coerceIn(0f, 1f)
        data[cursor++] = g.coerceIn(0f, 1f)
        data[cursor++] = b.coerceIn(0f, 1f)
    }

    fun build(): StaticMesh {
        val buf = ByteBuffer.allocateDirect(cursor * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        buf.put(data, 0, cursor)
        buf.position(0)
        return StaticMesh(buf, cursor / StaticMesh.FLOATS_PER_VERTEX)
    }

    companion object {
        fun buildUnitCube(): StaticMesh {
            val mb = MeshBuilder()
            mb.addBox(-0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 1f, 1f, 1f, aoBottom = 0.85f, aoTop = 1.0f)
            return mb.build()
        }
    }
}

class TacticalShaderProgram {
    val programId: Int
    val uMvpMatrixLoc: Int
    val uModelMatrixLoc: Int
    val uColorTintLoc: Int
    val uUnlitLoc: Int
    val uFogColorLoc: Int
    val aPosLoc: Int
    val aNormalLoc: Int
    val aColorLoc: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        uMvpMatrixLoc = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrixLoc = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColorTintLoc = GLES20.glGetUniformLocation(programId, "uColorTint")
        uUnlitLoc = GLES20.glGetUniformLocation(programId, "uUnlit")
        uFogColorLoc = GLES20.glGetUniformLocation(programId, "uFogColor")
        aPosLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormalLoc = GLES20.glGetAttribLocation(programId, "aNormal")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
                vNormal = (uModelMatrix * vec4(aNormal, 0.0)).xyz;
                vColor = aColor;
                vDist = gl_Position.w;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uColorTint;
            uniform float uUnlit;
            uniform vec3 uFogColor;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying float vDist;
            void main() {
                float nLen = length(vNormal);
                vec3 n = nLen > 0.001 ? (vNormal / nLen) : vec3(0.0, 1.0, 0.0);
                vec3 sunDir = normalize(vec3(0.55, 0.80, 0.35));
                float ndotl = max(dot(n, sunDir), 0.0);
                float hemi = 0.5 + 0.5 * n.y;
                vec3 lit = vColor * uColorTint * mix(0.45 + 0.32 * hemi + 0.52 * ndotl, 1.0, uUnlit);
                float fogFactor = clamp((vDist - 24.0) / 56.0, 0.0, 0.72);
                vec3 finalRgb = mix(lit, uFogColor, fogFactor * (1.0 - uUnlit));
                gl_FragColor = vec4(finalRgb, 1.0);
            }
        """
    }
}
