package com.example.vicecity

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

class GameView(context: Context) : GLSurfaceView(context) {
    private val renderer: CityRenderer

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        renderer = CityRenderer()
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setDrivingMode(enabled: Boolean) {
        renderer.setDrivingMode(enabled)
    }

    fun toggleVehicle(): Boolean = renderer.toggleVehicle()
    fun fire() = renderer.fire()
    fun cycleWeapon() = renderer.cycleWeapon()
    fun spawnNextVehicle() = renderer.getSimulation().spawnNextVehicle()
    fun upgradeVehicle(): Boolean = renderer.getSimulation().upgradeCurrentVehicle()
    fun getSimulation(): SandboxSimulation = renderer.getSimulation()

    override fun onTouchEvent(event: MotionEvent): Boolean = renderer.onTouchEvent(event)
}
