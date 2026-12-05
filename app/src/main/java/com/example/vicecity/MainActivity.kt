package com.example.vicecity

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var game: GameView
    private lateinit var modeButton: Button
    private lateinit var status: TextView
    private var driving = false
    private var tone: ToneGenerator? = null
    private lateinit var hud: HudOverlayView
    private val handler = Handler(Looper.getMainLooper())
    private val hudRefresh = object : Runnable { override fun run() { if (::hud.isInitialized) hud.invalidate(); handler.postDelayed(this, 100L) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tone = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
        game = GameView(this)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(game, FrameLayout.LayoutParams(-1, -1))
        hud = HudOverlayView(this, game.getSimulation())
        root.addView(hud, FrameLayout.LayoutParams(-1, -1))

        status = TextView(this).apply {
            text = "SUNSET DISTRICT   •   FREE ROAM"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            letterSpacing = 0.12f
            setPadding(22, 14, 22, 14)
            background = panel()
        }
        root.addView(status, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
            leftMargin = 18; topMargin = 18
        })

        val hint = TextView(this).apply {
            text = "LEFT: MOVE / DRIVE     RIGHT: LOOK"
            setTextColor(0xFFE8EDF2.toInt())
            textSize = 10f
            letterSpacing = 0.08f
            setPadding(16, 10, 16, 10)
            background = panel()
        }
        root.addView(hint, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply {
            leftMargin = 18; bottomMargin = 18
        })

        modeButton = Button(this).apply {
            text = "ENTER VEHICLE"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = buttonBackground(0xFFB94B32.toInt())
            setOnClickListener {
                driving = game.toggleVehicle()
                text = if (driving) "EXIT VEHICLE" else "ENTER VEHICLE"
                status.text = if (driving) "SUNSET DISTRICT   •   DRIVING" else "SUNSET DISTRICT   •   ON FOOT"
                tone?.startTone(ToneGenerator.TONE_PROP_ACK, 100)
            }
        }
        root.addView(modeButton, FrameLayout.LayoutParams(180, 58, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = 20; bottomMargin = 20
        })

        val horn = Button(this).apply {
            text = "HORN"
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            background = buttonBackground(0xDD263442.toInt())
            setOnClickListener { tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420) }
        }
        root.addView(horn, FrameLayout.LayoutParams(112, 52, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = 214; bottomMargin = 23
        })
        val fire = Button(this).apply {
            text = "FIRE"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            background = buttonBackground(0xDD9F352B.toInt())
            setOnClickListener { game.fire(); tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 65) }
        }
        root.addView(fire, FrameLayout.LayoutParams(112, 58, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = 20; bottomMargin = 92
        })

        val weapon = Button(this).apply {
            text = "WEAPON  ↻"
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            background = buttonBackground(0xDD263442.toInt())
            setOnClickListener { game.cycleWeapon(); hud.invalidate() }
        }
        root.addView(weapon, FrameLayout.LayoutParams(132, 48, Gravity.TOP or Gravity.END).apply {
            rightMargin = 20; topMargin = 154
        })
        val spawn = Button(this).apply {
            text = "SPAWN CAR"
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            background = buttonBackground(0xDD345A4A.toInt())
            setOnClickListener { game.spawnNextVehicle(); tone?.startTone(ToneGenerator.TONE_PROP_ACK, 80) }
        }
        root.addView(spawn, FrameLayout.LayoutParams(136, 48, Gravity.TOP or Gravity.START).apply {
            leftMargin = 18; topMargin = 76
        })

        val upgrade = Button(this).apply {
            text = "UPGRADE  \\$500"
            isAllCaps = false
            textSize = 10f
            setTextColor(Color.WHITE)
            background = buttonBackground(0xDD8C6935.toInt())
            setOnClickListener {
                val ok = game.upgradeVehicle()
                status.text = if (ok) "VEHICLE UPGRADED" else "ENTER A VEHICLE • \\$500"
            }
        }
        root.addView(upgrade, FrameLayout.LayoutParams(136, 48, Gravity.TOP or Gravity.START).apply {
            leftMargin = 18; topMargin = 132
        })
        setContentView(root)
        handler.post(hudRefresh)
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
    }

    private fun panel() = GradientDrawable().apply {
        setColor(0xB9152029.toInt())
        cornerRadius = 18f
        setStroke(1, 0x557F9BAA)
    }

    private fun buttonBackground(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = 18f
        setStroke(1, 0x88FFFFFF.toInt())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = game.onTouchEvent(event)

    override fun onDestroy() {
        handler.removeCallbacks(hudRefresh)
        tone?.release()
        tone = null
        super.onDestroy()
    }
}
