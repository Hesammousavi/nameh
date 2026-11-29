package org.fossify.messages.activities

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.viewBinding
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivityOnboardingBinding
import org.fossify.messages.extensions.config
import org.fossify.messages.helpers.OnboardingChoices

/**
 * Four short screens shown once, on a fresh install, before Android asks to make Nameh the default messages app.
 * People who already used the app never see it (see [SplashActivity]).
 */
class OnboardingActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityOnboardingBinding::inflate)
    private var step = 0
    private val choices by lazy {
        OnboardingChoices(this, binding.onboardingLanguageOptions, binding.onboardingCalendarOptions)
    }

    private val titles = intArrayOf(
        R.string.onboarding_title_0, R.string.onboarding_title_1, R.string.onboarding_title_2,
        R.string.onboarding_title_3
    )
    private val bodies = intArrayOf(
        R.string.onboarding_body_0, R.string.onboarding_body_1, R.string.onboarding_body_2,
        R.string.onboarding_body_3
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.onboardingRoot) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(view.paddingLeft, bars.top, view.paddingRight, bars.bottom)
            insets
        }
        step = savedInstanceState?.getInt(KEY_STEP) ?: 0

        binding.onboardingNext.setOnClickListener { if (isLastStep()) finishOnboarding() else show(step + 1) }
        binding.onboardingSkip.setOnClickListener { finishOnboarding() }
        onBackPressedDispatcher.addCallback(this) {
            if (step > 0) show(step - 1) else finish()
        }
        show(step)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_STEP, step)
    }

    private fun isLastStep() = step == titles.lastIndex

    private fun show(newStep: Int) {
        step = newStep
        val primary = getProperPrimaryColor()
        val text = getProperTextColor()
        binding.apply {
            onboardingRoot.setBackgroundColor(getProperBackgroundColor())
            onboardingTitle.setText(titles[step])
            onboardingTitle.setTextColor(text)
            onboardingBody.setText(bodies[step])
            onboardingBody.setTextColor(text.adjustAlpha(BODY_ALPHA))
            onboardingSkip.setTextColor(text.adjustAlpha(BODY_ALPHA))
            onboardingSkip.visibility = if (isLastStep()) View.INVISIBLE else View.VISIBLE
            onboardingNext.setText(if (isLastStep()) R.string.onboarding_start else R.string.onboarding_next)
            onboardingNext.setTextColor(primary.getContrastColor())
            onboardingNext.background = GradientDrawable().apply {
                cornerRadius = BUTTON_RADIUS_DP * resources.displayMetrics.density
                setColor(primary)
            }
        }
        drawDots(primary)
        showChoices(primary, text)
    }

    /** The language and calendar choices belong to the first screen only. */
    private fun showChoices(primary: Int, text: Int) {
        val first = step == 0
        binding.onboardingChoices.visibility = if (first) View.VISIBLE else View.GONE
        // the logo would crowd the choices, so the first screen goes without it
        binding.onboardingLogo.visibility = if (first) View.GONE else View.VISIBLE
        // and the lists explain themselves, so the first screen keeps only its title
        binding.onboardingBody.visibility = if (first) View.GONE else View.VISIBLE
        binding.onboardingLanguageLabel.setTextColor(text.adjustAlpha(BODY_ALPHA))
        binding.onboardingCalendarLabel.setTextColor(text.adjustAlpha(BODY_ALPHA))
        if (first) choices.render(primary, text)
    }

    private fun drawDots(primary: Int) {
        val density = resources.displayMetrics.density
        val size = (DOT_SIZE_DP * density).toInt()
        val margin = (DOT_MARGIN_DP * density).toInt()
        binding.onboardingDots.removeAllViews()
        titles.indices.forEach { index ->
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(margin, 0, margin, 0) }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (index == step) primary else primary.adjustAlpha(INACTIVE_DOT_ALPHA))
                }
            }
            binding.onboardingDots.addView(dot)
        }
    }

    private fun finishOnboarding() {
        config.onboardingDone = true
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private companion object {
        const val KEY_STEP = "step"
        const val BODY_ALPHA = 0.75f
        const val INACTIVE_DOT_ALPHA = 0.25f
        const val BUTTON_RADIUS_DP = 26
        const val DOT_SIZE_DP = 8
        const val DOT_MARGIN_DP = 4
    }
}
