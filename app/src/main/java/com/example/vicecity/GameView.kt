package com.example.vicecity

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

class GameView(context: Context) : GLSurfaceView(context) {
    private val renderer: CityRenderer

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        renderer = CityRenderer()
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setDrivingMode(enabled: Boolean) {
        renderer.setDrivingMode(enabled)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = renderer.onTouchEvent(event)
}
