package com.example.buildtemplate

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TextView(this).apply {
            text = "Android Gradle build is working"
            textSize = 20f
            setPadding(32, 32, 32, 32)
            setContentView(this)
        }
    }
}
