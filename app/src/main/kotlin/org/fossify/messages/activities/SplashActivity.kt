package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import org.fossify.messages.extensions.config

/**
 * Decides what to open first. It does not extend Fossify's BaseSplashActivity: that class runs the upstream
 * "is this the official build" check and shows the "fake version" dialog, which would flag every fork.
 */
class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MainActivity counts the first launch, so a run count of 0 means a fresh install.
        val firstRun = config.appRunCount == 0 && !config.onboardingDone
        val target = if (firstRun) OnboardingActivity::class.java else MainActivity::class.java
        startActivity(Intent(this, target))
        finish()
    }
}
