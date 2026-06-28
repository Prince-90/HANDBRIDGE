package com.example.gesturetest

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.AnimationSet
import android.view.animation.TranslateAnimation
import androidx.appcompat.app.AppCompatActivity

class HomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        val btnGetStarted = findViewById<View>(R.id.btnGetStarted)
        val centerContent = findViewById<View>(R.id.centerContent)

        // Entrance animation for center content
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 600 }
        val slideUp = TranslateAnimation(0f, 0f, 60f, 0f).apply { duration = 600 }
        val animSet = AnimationSet(true).apply {
            addAnimation(fadeIn)
            addAnimation(slideUp)
            fillAfter = true
        }
        centerContent.startAnimation(animSet)

        // Get Started button — navigate to MainActivity
        btnGetStarted.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }
}
