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
import kotlin.math.*

/**
 * Procedural third-person open-city prototype.
 * Geometry, pedestrians, traffic and lighting are generated locally.
 */
class CityRenderer : GLSurfaceView.Renderer {
    private val simulation = SandboxSimulation()
    private var program = 0
    private var aPos = 0
    private var aNormal = 0
    private var uMvp = 0
    private var uModel = 0
    private var uColor = 0
    private var uEye = 0
    private lateinit var cube: FloatBuffer
    private lateinit var sphere: FloatBuffer
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val vp = FloatArray(16)
    private val mvp = FloatArray(16)
    private val temp = FloatArray(16)

    @Volatile private var driving = false
    private var playerX = 0f
    private var playerZ = 0f
    private var playerYaw = 0f
    private var cameraYaw = 0f
    private var cameraPitch = 13f
    private var speed = 0f
    private var steer = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var leftPointerId = -1
    private var rightPointerId = -1
    private var rightLastX = 0f
    private var rightLastY = 0f
    private var screenWidth = 1f
    private var screenHeight = 1f
    private var leftTouch = false
    private var moveX = 0f
    private var moveY = 0f
    private var lastFrame = 0L
    private var elapsed = 0f

    private data class Pedestrian(var x: Float, var z: Float, var yaw: Float, val phase: Float, val pace: Float)
    private data class TrafficCar(var x: Float, var z: Float, var yaw: Float, val color: FloatArray, val lane: Float)
    private val pedestrians = mutableListOf<Pedestrian>()
    private val traffic = mutableListOf<TrafficCar>()

    private val vertexShader = """
        #version 300 es
        precision highp float;
        uniform mat4 uMVP;
        uniform mat4 uModel;
        in vec3 aPosition;
        in vec3 aNormal;
        out vec3 vNormal;
        out vec3 vWorld;
        void main() {
            vec4 world = uModel * vec4(aPosition, 1.0);
            vWorld = world.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """.trimIndent()
    private val fragmentShader = """
        #version 300 es
        precision mediump float;
        uniform vec4 uColor;
        uniform vec3 uEye;
        in vec3 vNormal;
        in vec3 vWorld;
        out vec4 fragColor;
        void main() {
            vec3 n = normalize(vNormal);
            vec3 lightDir = normalize(vec3(-0.42, 0.82, 0.36));
            float diffuse = max(dot(n, lightDir), 0.0);
            float light = 0.42 + diffuse * 0.68;
            float fog = clamp((length(vWorld - uEye) - 38.0) / 100.0, 0.0, 0.72);
            vec3 fogColor = vec3(0.56, 0.72, 0.80);
            vec3 lit = uColor.rgb * light;
            fragColor = vec4(mix(lit, fogColor, fog), uColor.a);
        }
    """.trimIndent()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.56f, 0.72f, 0.80f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        program = buildProgram(vertexShader, fragmentShader)
        aPos = GLES20.glGetAttribLocation(program, "aPosition")
        aNormal = GLES20.glGetAttribLocation(program, "aNormal")
        uMvp = GLES20.glGetUniformLocation(program, "uMVP")
        uModel = GLES20.glGetUniformLocation(program, "uModel")
        uColor = GLES20.glGetUniformLocation(program, "uColor")
        uEye = GLES20.glGetUniformLocation(program, "uEye")
        cube = makeCube()
        sphere = makeSphere()
        if (pedestrians.isEmpty()) {
            for (i in 0 until 18) {
                val side = if (i % 2 == 0) -1f else 1f
                pedestrians.add(Pedestrian(side * (5.7f + (i % 3) * 0.8f), (i - 9) * 4.4f, if (side < 0) 0f else PI.toFloat(), i * 0.73f, 0.45f + (i % 4) * 0.12f))
            }
            val colors = listOf(floatArrayOf(0.08f,0.32f,0.78f), floatArrayOf(0.78f,0.16f,0.10f), floatArrayOf(0.82f,0.72f,0.16f), floatArrayOf(0.12f,0.48f,0.34f))
            for (i in 0 until 8) traffic.add(TrafficCar(if (i % 2 == 0) -2.6f else 2.6f, (i - 4) * 18f, if (i % 2 == 0) 0f else PI.toFloat(), colors[i % colors.size], if (i % 2 == 0) -2.6f else 2.6f))
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenWidth = width.toFloat().coerceAtLeast(1f)
        screenHeight = height.toFloat().coerceAtLeast(1f)
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 62f, screenWidth / screenHeight, 0.1f, 240f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0.016f else ((now - lastFrame) / 1e9).toFloat().coerceIn(0.001f, 0.05f)
        lastFrame = now
        elapsed += dt
        updateWorld(dt)
        val minute = simulation.gameMinutes
        val daylight = (sin((minute - 360f) / 1440f * (Math.PI * 2.0)).toFloat() * 0.5f + 0.5f).coerceIn(0.12f, 1f)
        val sunset = (1f - abs(minute - 19f * 60f) / 210f).coerceIn(0f, 1f)
        GLES20.glClearColor(0.10f + daylight * 0.48f + sunset * 0.20f, 0.12f + daylight * 0.57f + sunset * 0.12f, 0.18f + daylight * 0.60f - sunset * 0.08f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)

        val followDistance = if (driving) 10.5f else 7.2f
        val eyeX = playerX + sin(cameraYaw) * followDistance
        val eyeZ = playerZ + cos(cameraYaw) * followDistance
        val eyeY = (if (driving) 6.1f else 4.5f) + cameraPitch * 0.055f
        val targetY = if (driving) 0.8f else 1.25f
        Matrix.setLookAtM(view, 0, eyeX, eyeY, eyeZ, playerX, targetY, playerZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0)
        GLES20.glUniform3f(uEye, eyeX, eyeY, eyeZ)

        drawWorld()
        for (car in simulation.traffic) drawCar(car.x, car.z, car.yaw,
            floatArrayOf(car.kind.r, car.kind.g, car.kind.b), false)
        for (car in simulation.police) {
            drawCar(car.x, car.z, car.yaw, floatArrayOf(0.82f,0.84f,0.82f), false)
            val flash = sin(car.sirenPhase) > 0f
            boxRot(car.x - sin(car.yaw) * 0.43f, 1.36f, car.z + cos(car.yaw) * 0.18f,
                0.34f, 0.12f, 0.18f, if (flash) 0.95f else 0.12f, 0.08f, 0.08f, car.yaw)
            boxRot(car.x + sin(car.yaw) * 0.43f, 1.36f, car.z + cos(car.yaw) * 0.18f,
                0.34f, 0.12f, 0.18f, 0.08f, 0.18f, if (flash) 0.95f else 0.12f, car.yaw)
        }
        for (ped in simulation.pedestrians) drawHuman(ped.x, ped.z, ped.yaw, ped.phase + elapsed * 4f, false)
        for (shot in simulation.projectiles) sphereAt(shot.x, shot.y, shot.z, 0.10f, 0.10f, 0.10f,
            1f, if (shot.explosive) 0.42f else 0.82f, 0.18f)
        if (driving) drawCar(playerX, playerZ, playerYaw, floatArrayOf(0.88f,0.12f,0.075f), true)
        else drawHuman(playerX, playerZ, playerYaw, elapsed * 7f, true)
    }

    private fun updateWorld(dt: Float) {
        simulation.update(dt, moveX, moveY)
        playerX = simulation.playerX
        playerZ = simulation.playerZ
        playerYaw = if (simulation.driving) simulation.vehicleYaw else simulation.playerYaw
        speed = simulation.vehicleSpeed
        driving = simulation.driving
        elapsed += dt
    }

    private fun drawWorld() {
        box(0f, -0.32f, 0f, 190f, 0.5f, 190f, 0.20f, 0.42f, 0.24f)
        // Asphalt grid, sidewalks and painted lane markings.
        for (i in -7..7) {
            val p = i * 18f
            box(p, -0.035f, 0f, 7.4f, 0.10f, 190f, 0.13f, 0.15f, 0.17f)
            box(0f, -0.035f, p, 190f, 0.10f, 7.4f, 0.13f, 0.15f, 0.17f)
            box(p - 4.1f, 0.02f, 0f, 0.75f, 0.16f, 190f, 0.48f, 0.49f, 0.47f)
            box(p + 4.1f, 0.02f, 0f, 0.75f, 0.16f, 190f, 0.48f, 0.49f, 0.47f)
            box(0f, 0.02f, p - 4.1f, 190f, 0.16f, 0.75f, 0.48f, 0.49f, 0.47f)
            box(0f, 0.02f, p + 4.1f, 190f, 0.16f, 0.75f, 0.48f, 0.49f, 0.47f)
            for (j in -17..17) {
                val q = j * 5.2f
                box(p, 0.025f, q, 0.12f, 0.025f, 2.2f, 0.88f, 0.78f, 0.48f)
                box(q, 0.025f, p, 2.2f, 0.025f, 0.12f, 0.88f, 0.78f, 0.48f)
            }
        }
        // City blocks with facade bands, glass windows and rooftop details.
        for (x in -5..5) for (z in -5..5) {
            if ((x + z) % 2 == 0) continue
            val bx = x * 18f + if (x >= 0) 7.4f else -7.4f
            val bz = z * 18f + if (z >= 0) 7.4f else -7.4f
            val h = 5.5f + ((x * x + z * z + 5) % 7) * 1.75f
            val palette = when (abs(x * 3 + z * 5) % 5) {
                0 -> floatArrayOf(0.60f,0.48f,0.39f)
                1 -> floatArrayOf(0.48f,0.58f,0.62f)
                2 -> floatArrayOf(0.72f,0.66f,0.54f)
                3 -> floatArrayOf(0.39f,0.49f,0.52f)
                else -> floatArrayOf(0.68f,0.55f,0.43f)
            }
            box(bx, h/2f, bz, 7.8f, h, 7.8f, palette[0], palette[1], palette[2])
            box(bx, h + 0.12f, bz, 8.0f, 0.24f, 8.0f, 0.19f,0.22f,0.24f)
            box(bx, 0.55f, bz - 3.94f, 7.5f, 0.9f, 0.12f, 0.28f,0.30f,0.31f)
            val floors = (h / 2.15f).toInt().coerceAtMost(7)
            for (floor in 0 until floors) for (window in -2..2) {
                val wy = 1.55f + floor * 2.1f
                box(bx + window * 1.35f, wy, bz - 3.96f, 0.82f, 1.12f, 0.07f,
                    if ((floor + window + x) % 4 == 0) 0.78f else 0.20f,
                    if ((floor + window + x) % 4 == 0) 0.68f else 0.47f,
                    if ((floor + window + x) % 4 == 0) 0.36f else 0.57f)
            }
            // Trees along selected sidewalks.
            if ((x - z) % 3 == 0) {
                tree(bx + 5.4f, bz + 5.2f)
                tree(bx - 5.4f, bz - 5.2f)
            }
        }
        // Street lights on a repeating boulevard.
        for (i in -6..6) {
            val z = i * 18f + 5.4f
            box(5.25f, 2.2f, z, 0.13f, 4.4f, 0.13f, 0.22f,0.24f,0.25f)
            box(4.85f, 4.35f, z, 0.95f, 0.12f, 0.16f, 0.96f,0.82f,0.52f)
        }
    }

    private fun tree(x: Float, z: Float) {
        box(x, 1.05f, z, 0.34f, 2.1f, 0.34f, 0.31f,0.20f,0.10f)
        sphereAt(x, 2.45f, z, 1.45f, 1.75f, 1.45f, 0.12f,0.36f,0.18f)
        sphereAt(x - 0.55f, 2.05f, z + 0.25f, 0.9f,1.0f,0.9f, 0.16f,0.42f,0.20f)
    }

    private fun drawHuman(x: Float, z: Float, yaw: Float, phase: Float, isPlayer: Boolean) {
        val swing = sin(phase) * 0.34f
        val shirt = if (isPlayer) floatArrayOf(0.10f,0.30f,0.82f) else floatArrayOf(0.72f,0.26f,0.16f)
        val skin = floatArrayOf(0.72f,0.52f,0.38f)
        val pants = floatArrayOf(0.12f,0.14f,0.18f)
        boxRot(x, 1.15f, z, 0.72f,0.95f,0.38f, shirt[0],shirt[1],shirt[2], yaw)
        sphereAt(x, 1.92f, z, 0.27f,0.30f,0.27f, skin[0],skin[1],skin[2])
        boxRot(x - sin(yaw)*0.23f, 0.58f, z - cos(yaw)*0.23f, 0.25f,0.78f,0.27f, pants[0],pants[1],pants[2], swing*55f)
        boxRot(x + sin(yaw)*0.23f, 0.58f, z + cos(yaw)*0.23f, 0.25f,0.78f,0.27f, pants[0],pants[1],pants[2], -swing*55f)
        boxRot(x - 0.48f, 1.18f, z, 0.22f,0.78f,0.23f, skin[0],skin[1],skin[2], swing*42f)
        boxRot(x + 0.48f, 1.18f, z, 0.22f,0.78f,0.23f, skin[0],skin[1],skin[2], -swing*42f)
        box(x, 0.15f, z, 0.62f,0.18f,0.42f, 0.08f,0.08f,0.09f)
    }

    private fun drawCar(x: Float, z: Float, yaw: Float, color: FloatArray, player: Boolean) {
        boxRot(x, 0.58f, z, 1.85f,0.58f,3.7f, color[0],color[1],color[2], yaw)
        boxRot(x, 1.03f, z + cos(yaw)*0.18f, 1.48f,0.58f,1.85f, 0.12f,0.23f,0.29f, yaw)
        for (side in listOf(-1f,1f)) for (end in listOf(-1f,1f)) {
            boxRot(x + side*0.91f, 0.35f, z + end*1.22f, 0.25f,0.58f,0.72f, 0.045f,0.05f,0.06f, yaw)
            sphereAt(x + side*0.94f, 0.36f, z + end*1.22f, 0.23f,0.23f,0.23f, 0.08f,0.08f,0.09f)
        }
        boxRot(x, 0.62f, z - cos(yaw)*1.88f, 1.2f,0.18f,0.08f, 1f,0.86f,0.60f, yaw)
        if (player) {
            boxRot(x - sin(yaw)*0.72f,0.55f,z + cos(yaw)*1.55f,0.12f,0.16f,0.12f,1f,0.12f,0.08f,yaw)
            boxRot(x + sin(yaw)*0.72f,0.55f,z + cos(yaw)*1.55f,0.12f,0.16f,0.12f,1f,0.12f,0.08f,yaw)
        }
    }

    private fun box(x: Float,y: Float,z: Float,sx: Float,sy: Float,sz: Float,r: Float,g: Float,b: Float) =
        boxRot(x,y,z,sx,sy,sz,r,g,b,0f)

    private fun boxRot(x: Float,y: Float,z: Float,sx: Float,sy: Float,sz: Float,r: Float,g: Float,b: Float,angle: Float) {
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,x,y,z)
        if (angle != 0f) Matrix.rotateM(model,0,angle,0f,1f,0f)
        Matrix.scaleM(model,0,sx,sy,sz)
        drawMesh(cube,36,r,g,b)
    }

    private fun sphereAt(x: Float,y: Float,z: Float,sx: Float,sy: Float,sz: Float,r: Float,g: Float,b: Float) {
        Matrix.setIdentityM(model,0)
        Matrix.translateM(model,0,x,y,z)
        Matrix.scaleM(model,0,sx,sy,sz)
        drawMesh(sphere, (20*20*6),r,g,b)
    }

    private fun drawMesh(buffer: FloatBuffer,count: Int,r: Float,g: Float,b: Float) {
        Matrix.multiplyMM(mvp,0,vp,0,model,0)
        GLES20.glUniformMatrix4fv(uMvp,1,false,mvp,0)
        GLES20.glUniformMatrix4fv(uModel,1,false,model,0)
        GLES20.glUniform4f(uColor,r,g,b,1f)
        buffer.position(0)
        GLES20.glVertexAttribPointer(aPos,3,GLES20.GL_FLOAT,false,24,buffer)
        GLES20.glEnableVertexAttribArray(aPos)
        buffer.position(3)
        GLES20.glVertexAttribPointer(aNormal,3,GLES20.GL_FLOAT,false,24,buffer)
        GLES20.glEnableVertexAttribArray(aNormal)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,count)
    }

    fun setDrivingMode(enabled: Boolean) {
        simulation.setDrivingMode(enabled)
        driving = simulation.driving
        speed = simulation.vehicleSpeed
    }

    fun toggleVehicle(): Boolean {
        driving = simulation.toggleVehicle()
        speed = simulation.vehicleSpeed
        return driving
    }

    fun fire() = simulation.fire()
    fun cycleWeapon() = simulation.cycleWeapon()
    fun getSimulation(): SandboxSimulation = simulation

    fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                val id = event.getPointerId(index)
                val x = event.getX(index)
                val y = event.getY(index)
                if (x < screenWidth * 0.48f && leftPointerId == -1) {
                    leftPointerId = id
                    leftTouch = true
                } else if (rightPointerId == -1) {
                    rightPointerId = id
                    rightLastX = x
                    rightLastY = y
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (index in 0 until event.pointerCount) {
                    val id = event.getPointerId(index)
                    val x = event.getX(index)
                    val y = event.getY(index)
                    if (id == leftPointerId) {
                        moveX = ((x / screenWidth - 0.24f) * 4.2f).coerceIn(-1f, 1f)
                        moveY = ((y / screenHeight - 0.68f) * 3.0f).coerceIn(-1f, 1f)
                    } else if (id == rightPointerId) {
                        val dx = (x - rightLastX) / screenWidth
                        val dy = (y - rightLastY) / screenHeight
                        cameraYaw -= dx * 3.2f
                        cameraPitch = (cameraPitch - dy * 40f).coerceIn(5f, 25f)
                        rightLastX = x
                        rightLastY = y
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    leftPointerId = -1
                    rightPointerId = -1
                    leftTouch = false
                    moveX = 0f
                    moveY = 0f
                } else {
                    val id = event.getPointerId(event.actionIndex)
                    if (id == leftPointerId) {
                        leftPointerId = -1
                        leftTouch = false
                        moveX = 0f
                        moveY = 0f
                    }
                    if (id == rightPointerId) rightPointerId = -1
                }
            }
        }
        return true
    }

    private fun makeCube(): FloatBuffer {
        val data = ArrayList<Float>(36*6)
        fun face(nx:Float,ny:Float,nz:Float,vararg v:Float) {
            for (i in v.indices step 3) { data.add(v[i]);data.add(v[i+1]);data.add(v[i+2]);data.add(nx);data.add(ny);data.add(nz) }
        }
        face(0f,0f,1f, -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f)
        face(0f,0f,-1f, 0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f)
        face(-1f,0f,0f, -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f)
        face(1f,0f,0f, 0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f)
        face(0f,1f,0f, -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f)
        face(0f,-1f,0f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f)
        return ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data.toFloatArray()); position(0) }
    }

    private fun makeSphere(): FloatBuffer {
        val data = ArrayList<Float>()
        val rings = 20; val sectors = 20
        for (i in 0 until rings) for (j in 0 until sectors) {
            val lat0 = PI * (-0.5 + i.toDouble()/rings)
            val lat1 = PI * (-0.5 + (i+1).toDouble()/rings)
            val lon0 = 2*PI*j.toDouble()/sectors
            val lon1 = 2*PI*(j+1).toDouble()/sectors
            val pts = arrayOf(
                point(lat0,lon0),point(lat1,lon0),point(lat1,lon1),
                point(lat0,lon0),point(lat1,lon1),point(lat0,lon1)
            )
            for (p in pts) { data.add(p[0]);data.add(p[1]);data.add(p[2]);data.add(p[0]);data.add(p[1]);data.add(p[2]) }
        }
        return ByteBuffer.allocateDirect(data.size*4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(data.toFloatArray()); position(0) }
    }
    private fun point(lat: Double,lon: Double) = floatArrayOf((cos(lat)*cos(lon)).toFloat(),sin(lat).toFloat(),(cos(lat)*sin(lon)).toFloat())

    private fun buildProgram(vs: String, fs: String): Int {
        val v=compileShader(GLES20.GL_VERTEX_SHADER,vs); val f=compileShader(GLES20.GL_FRAGMENT_SHADER,fs)
        return GLES20.glCreateProgram().also { GLES20.glAttachShader(it,v);GLES20.glAttachShader(it,f);GLES20.glLinkProgram(it) }
    }
    private fun compileShader(type:Int,source:String):Int {
        val shader=GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader,source);GLES20.glCompileShader(shader)
        val status=IntArray(1);GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,status,0)
        if(status[0]==0) throw IllegalStateException("OpenGL shader compile failed: "+GLES20.glGetShaderInfoLog(shader))
        return shader
    }
}
