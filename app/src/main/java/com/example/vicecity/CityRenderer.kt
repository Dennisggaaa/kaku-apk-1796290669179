package com.example.vicecity

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * First playable native 3D city prototype.
 * All geometry is original procedural geometry rendered with OpenGL ES 2.0.
 */
class CityRenderer : GLSurfaceView.Renderer {
    private var program = 0
    private var aPos = 0
    private var uMvp = 0
    private var uColor = 0
    private lateinit var cube: FloatBuffer
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)

    private var carX = 0f
    private var carZ = 0f
    private var cameraAngle = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var screenWidth = 1f
    private var screenHeight = 1f
    private var drivingTouch = false

    private val vertexShaderCode = """
        uniform mat4 uMVPMatrix;
        attribute vec4 vPosition;
        void main() { gl_Position = uMVPMatrix * vPosition; }
    """.trimIndent()

    private val fragmentShaderCode = """
        precision mediump float;
        uniform vec4 uColor;
        void main() { gl_FragColor = uColor; }
    """.trimIndent()

    // 36 vertices: six correctly wound cube faces.
    private val vertices = floatArrayOf(
        -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
         0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
         0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f,
         0.5f,-0.5f, 0.5f,  0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
         0.5f,-0.5f, 0.5f,  0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,
        -0.5f, 0.5f, 0.5f,  0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
        -0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
        -0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f
    )

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.38f, 0.68f, 0.82f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        program = buildProgram(vertexShaderCode, fragmentShaderCode)
        aPos = GLES20.glGetAttribLocation(program, "vPosition")
        uMvp = GLES20.glGetUniformLocation(program, "uMVPMatrix")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        cube = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        cube.put(vertices).position(0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.toFloat().coerceAtLeast(1f)
        screenHeight = height.toFloat().coerceAtLeast(1f)
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 58f, screenWidth / screenHeight, 0.1f, 180f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val distance = 10f
        val eyeX = carX + sin(cameraAngle) * distance
        val eyeZ = carZ + cos(cameraAngle) * distance
        Matrix.setLookAtM(view, 0, eyeX, 8.5f, eyeZ, carX, 0f, carZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0)

        // Grass base and a compact, traversable street grid.
        box(0f, -0.22f, 0f, 90f, 0.35f, 90f, 0.20f, 0.43f, 0.25f)
        for (i in -4..4) {
            val p = i * 9f
            box(p, -0.02f, 0f, 4.1f, 0.08f, 90f, 0.17f, 0.18f, 0.21f)
            box(0f, -0.01f, p, 90f, 0.08f, 4.1f, 0.17f, 0.18f, 0.21f)
            // Dashed center markings.
            for (j in -8..8) {
                val q = j * 5f
                box(p, 0.035f, q, 0.10f, 0.025f, 1.8f, 0.92f, 0.78f, 0.42f)
                box(q, 0.035f, p, 1.8f, 0.025f, 0.10f, 0.92f, 0.78f, 0.42f)
            }
        }

        // Procedural city blocks with varied heights and colors.
        for (x in -4..4) for (z in -4..4) {
            if ((x + z) % 2 == 0) continue
            val bx = x * 9f + if (x >= 0) 3.8f else -3.8f
            val bz = z * 9f + if (z >= 0) 3.8f else -3.8f
            val h = 2.5f + ((x * x + z * z + 3) % 5) * 1.15f
            val palette = when ((x - z + 12) % 4) {
                0 -> floatArrayOf(0.78f, 0.48f, 0.35f)
                1 -> floatArrayOf(0.72f, 0.72f, 0.64f)
                2 -> floatArrayOf(0.35f, 0.57f, 0.68f)
                else -> floatArrayOf(0.83f, 0.70f, 0.43f)
            }
            box(bx, h / 2f, bz, 4.1f, h, 4.1f, palette[0], palette[1], palette[2])
            box(bx, h + 0.08f, bz, 4.25f, 0.16f, 4.25f, 0.22f, 0.25f, 0.29f)
        }

        // Player vehicle: bright sports-car body, cabin and wheels.
        box(carX, 0.48f, carZ, 1.35f, 0.48f, 2.35f, 0.86f, 0.12f, 0.10f)
        box(carX, 0.86f, carZ - 0.12f, 1.02f, 0.42f, 1.05f, 0.16f, 0.34f, 0.48f)
        for (side in listOf(-1f, 1f)) for (end in listOf(-1f, 1f)) {
            box(carX + side * 0.68f, 0.27f, carZ + end * 0.72f,
                0.22f, 0.42f, 0.48f, 0.055f, 0.06f, 0.07f)
        }
        box(carX, 0.46f, carZ - 1.20f, 0.85f, 0.16f, 0.12f, 1f, 0.88f, 0.58f)

        // Simple skyline landmark.
        box(-38f, 7f, -38f, 5f, 14f, 5f, 0.30f, 0.40f, 0.52f)
    }

    private fun box(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float,
                    r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES20.glUniform4f(uColor, r, g, b, 1f)
        cube.position(0)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, cube)
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
    }

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                drivingTouch = event.x < screenWidth * 0.52f
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.x - lastX) / screenWidth
                val dy = (event.y - lastY) / screenHeight
                if (drivingTouch) {
                    val forward = -dy * 34f
                    val strafe = dx * 25f
                    carX += cos(cameraAngle) * strafe + sin(cameraAngle) * forward
                    carZ += -sin(cameraAngle) * strafe + cos(cameraAngle) * forward
                } else {
                    cameraAngle -= dx * 3.4f
                }
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> drivingTouch = false
        }
        return true
    }

    private fun buildProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        return GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }
}