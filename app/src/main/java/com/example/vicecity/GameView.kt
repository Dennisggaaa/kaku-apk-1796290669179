package com.example.vicecity

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

class GameView(context: Context) : GLSurfaceView(context) {
    private val renderer: CityRenderer

    init {
        setEGLContextClientVersion(2)
        renderer = CityRenderer()
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return renderer.onTouchEvent(event)
    }
}